package com.chikachi.stagelog.core.network

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

@Serializable
data class AppVersionInfo(
    val versionName: String = "2.2.0",
    val versionCode: Int = 0,
    val releaseNotes: String = "",
    val downloadUrl: String = "https://github.com/Chikachi00/StageLog-JP/releases/latest",
    val releasePageUrl: String = "https://github.com/Chikachi00/StageLog-JP/releases/latest",
)

object AppUpdateManager {
    private const val PRIMARY_VERSION_URL = "https://stage-log-jp.vercel.app/version.json"
    private const val GITHUB_LATEST_API = "https://api.github.com/repos/Chikachi00/StageLog-JP/releases/latest"
    private const val GITHUB_RELEASE_PAGE = "https://github.com/Chikachi00/StageLog-JP/releases/latest"

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchLatestVersion(): Result<AppVersionInfo> = withContext(Dispatchers.IO) {
        runCatching {
            // Primary: Vercel static version.json (fast, zero GitHub API rate limit)
            val primary = runCatching {
                val url = "$PRIMARY_VERSION_URL?t=${System.currentTimeMillis()}"
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("Cache-Control", "no-cache")
                    connectTimeout = 6000
                    readTimeout = 6000
                }
                try {
                    if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
                    val text = conn.inputStream.bufferedReader().readText()
                    json.decodeFromString<AppVersionInfo>(text)
                } finally {
                    conn.disconnect()
                }
            }
            if (primary.isSuccess) return@runCatching primary.getOrThrow()

            // Fallback: GitHub Releases latest API
            val conn = (URL(GITHUB_LATEST_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "StageLogJP-Android")
                connectTimeout = 7000
                readTimeout = 7000
            }
            try {
                if (conn.responseCode !in 200..299) error("检查更新失败 (HTTP ${conn.responseCode})")
                val obj = json.parseToJsonElement(conn.inputStream.bufferedReader().readText()).jsonObject
                val tag = obj["tag_name"]?.jsonPrimitive?.content?.removePrefix("v")?.removePrefix("V") ?: "2.2.0"
                val body = obj["body"]?.jsonPrimitive?.content ?: ""
                val htmlUrl = obj["html_url"]?.jsonPrimitive?.content ?: GITHUB_RELEASE_PAGE
                val apkAssetUrl = obj["assets"]?.jsonArray
                    ?.firstOrNull { it.jsonObject["name"]?.jsonPrimitive?.content?.endsWith(".apk") == true }
                    ?.jsonObject?.get("browser_download_url")?.jsonPrimitive?.content
                    ?: htmlUrl
                AppVersionInfo(
                    versionName = tag,
                    versionCode = 0,
                    releaseNotes = body.take(240),
                    downloadUrl = apkAssetUrl,
                    releasePageUrl = htmlUrl,
                )
            } finally {
                conn.disconnect()
            }
        }
    }

    fun isNewerVersion(
        remote: AppVersionInfo,
        currentVersionName: String,
        currentVersionCode: Int,
    ): Boolean {
        if (remote.versionCode > 0 && remote.versionCode > currentVersionCode) return true
        return compareSemver(remote.versionName, currentVersionName) > 0
    }

    private fun compareSemver(a: String, b: String): Int {
        val pa = a.removePrefix("v").removePrefix("V").split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val pb = b.removePrefix("v").removePrefix("V").split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(pa.size, pb.size)
        for (i in 0 until maxLen) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val tempFile = File(updatesDir, "stagelog-update.apk.tmp")
            val finalFile = File(updatesDir, "stagelog-update.apk")
            if (tempFile.exists()) tempFile.delete()

            var currentUrl = downloadUrl
            var conn: HttpURLConnection? = null
            try {
                // Follow up to 6 redirects (GitHub Releases -> objects.githubusercontent.com)
                var hops = 0
                while (hops < 6) {
                    coroutineContext.ensureActive()
                    val c = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        instanceFollowRedirects = false
                        setRequestProperty("User-Agent", "StageLogJP-Android")
                        connectTimeout = 12000
                        readTimeout = 20000
                    }
                    val code = c.responseCode
                    if (code in listOf(301, 302, 303, 307, 308)) {
                        val loc = c.getHeaderField("Location") ?: error("重定向缺少地址 ($code)")
                        c.disconnect()
                        currentUrl = URL(URL(currentUrl), loc).toString()
                        hops++
                        continue
                    }
                    if (code !in 200..299) {
                        c.disconnect()
                        error("下载失败 (HTTP $code)")
                    }
                    conn = c
                    break
                }

                val activeConn = conn ?: error("重定向次数过多")
                val totalBytes = activeConn.contentLengthLong
                var downloaded = 0L
                var lastEmit = 0L

                activeConn.inputStream.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmit >= 80L || (totalBytes > 0 && downloaded >= totalBytes)) {
                                lastEmit = now
                                onProgress(downloaded, totalBytes)
                            }
                        }
                        output.flush()
                    }
                }
                activeConn.disconnect()

                if (downloaded < 100_000L) {
                    tempFile.delete()
                    error("下载文件不完整，请尝试浏览器下载")
                }
                if (finalFile.exists()) finalFile.delete()
                if (!tempFile.renameTo(finalFile)) {
                    tempFile.copyTo(finalFile, overwrite = true)
                    tempFile.delete()
                }
                onProgress(downloaded, if (totalBytes > 0) totalBytes else downloaded)
                finalFile
            } catch (e: Throwable) {
                conn?.disconnect()
                if (tempFile.exists()) tempFile.delete()
                throw e
            }
        }
    }

    fun launchSystemInstaller(context: Context, apkFile: File): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
