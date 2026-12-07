package com.chikachi.stagelog.core.network

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import javax.inject.Inject
import javax.inject.Singleton

data class ImportedEventDraft(
    val sourceUrl: String,
    val sourceSite: String,
    val title: String,
    val artist: String,
    val date: String,
    val doorsOpenTime: String,
    val startTime: String,
    val venueName: String,
    val city: String,
    val notes: String,
)

data class ClipboardEventCandidate(
    val rawInput: String,
    val sourceLabel: String,
    val previewText: String,
    val isUrl: Boolean,
    val signature: String,
)

@Singleton
class JapanEventUrlParser @Inject constructor(
    private val httpClient: HttpClient,
    private val json: Json,
) {
    suspend fun importFromUrl(rawInput: String): Result<ImportedEventDraft> = runCatching {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) {
            error("请粘贴活动链接或包含日期/时间/会场的活动文字")
        }
        val url = extractFirstUrl(trimmed)
        if (url == null) {
            return@runCatching parsePlainText(trimmed)
        }
        val html = httpClient.get(url) {
            header("User-Agent", "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 Chrome/131.0 Mobile Safari/537.36")
            header("Accept-Language", "ja,zh-CN;q=0.9,en;q=0.8")
        }.bodyAsText()

        val sourceSite = detectSourceSite(url)
        val ldEvent = extractJsonLdEvent(html)
        val ogTitle = extractMeta(html, "og:title") ?: extractHtmlTitle(html) ?: ""

        var title = ldEvent?.title?.takeIf { it.isNotBlank() } ?: cleanSiteSuffix(ogTitle)
        var artist = ldEvent?.artist.orEmpty()
        var date = ldEvent?.date.orEmpty()
        var doorsOpen = ldEvent?.doorsOpen.orEmpty()
        var startTime = ldEvent?.startTime.orEmpty()
        var venueName = ldEvent?.venueName.orEmpty()
        var city = ldEvent?.city.orEmpty()

        // Eventernote & Japanese event page fallback heuristics
        if (date.isBlank()) {
            val jpDate = Regex("""(20\d{2})[/年.-](\d{1,2})[/月.-](\d{1,2})""").find(html)
            if (jpDate != null) {
                val y = jpDate.groupValues[1]
                val m = jpDate.groupValues[2].padStart(2, '0')
                val d = jpDate.groupValues[3].padStart(2, '0')
                date = "$y-$m-$d"
            }
        }
        if (doorsOpen.isBlank()) {
            doorsOpen = Regex("""(?:開場|OPEN|Open)\s*[:：]?\s*(\d{1,2}:\d{2})""").find(html)?.groupValues?.get(1).orEmpty()
        }
        if (startTime.isBlank()) {
            startTime = Regex("""(?:開演|START|Start)\s*[:：]?\s*(\d{1,2}:\d{2})""").find(html)?.groupValues?.get(1).orEmpty()
        }
        if (venueName.isBlank()) {
            venueName = Regex("""(?:会場|場所|Place|Venue)\s*</[^>]+>\s*<[^>]+>\s*([^<]{2,60})""")
                .find(html)?.groupValues?.get(1)?.trim().orEmpty()
        }
        if (title.isBlank()) {
            title = "Imported Live Event"
        }

        ImportedEventDraft(
            sourceUrl = url,
            sourceSite = sourceSite,
            title = decodeHtmlEntities(title).trim(),
            artist = decodeHtmlEntities(artist).trim(),
            date = date,
            doorsOpenTime = doorsOpen,
            startTime = startTime,
            venueName = decodeHtmlEntities(venueName).trim(),
            city = decodeHtmlEntities(city).trim(),
            notes = "Imported from $sourceSite\n$url",
        )
    }

    private data class LdParsed(
        val title: String = "",
        val artist: String = "",
        val date: String = "",
        val doorsOpen: String = "",
        val startTime: String = "",
        val venueName: String = "",
        val city: String = "",
    )

    private fun extractJsonLdEvent(html: String): LdParsed? {
        val scriptRegex = Regex(
            """<script[^>]*type=["']application/ld\+json["'][^>]*>([\s\S]*?)</script>""",
            RegexOption.IGNORE_CASE,
        )
        for (match in scriptRegex.findAll(html)) {
            val raw = match.groupValues[1].trim()
            val root = runCatching { json.parseToJsonElement(raw) }.getOrNull() ?: continue
            val eventObj = findEventObject(root) ?: continue

            val title = eventObj["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val startRaw = eventObj["startDate"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val doorRaw = eventObj["doorTime"]?.jsonPrimitive?.contentOrNull.orEmpty()

            val date = Regex("""(\d{4}-\d{2}-\d{2})""").find(startRaw)?.groupValues?.get(1).orEmpty()
            val startTime = Regex("""T(\d{2}:\d{2})""").find(startRaw)?.groupValues?.get(1).orEmpty()
            val doorsOpen = Regex("""T(\d{2}:\d{2})""").find(doorRaw)?.groupValues?.get(1).orEmpty()

            val location = eventObj["location"]
            val venueName = when (location) {
                is JsonObject -> location["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                is JsonPrimitive -> location.contentOrNull.orEmpty()
                else -> ""
            }
            val city = (location as? JsonObject)
                ?.get("address")
                ?.let { addr -> (addr as? JsonObject)?.get("addressLocality")?.jsonPrimitive?.contentOrNull }
                .orEmpty()

            val performer = eventObj["performer"]
            val artist = when (performer) {
                is JsonObject -> performer["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                is JsonArray -> performer.mapNotNull {
                    (it as? JsonObject)?.get("name")?.jsonPrimitive?.contentOrNull
                }.take(3).joinToString(" / ")
                is JsonPrimitive -> performer.contentOrNull.orEmpty()
                else -> ""
            }

            if (title.isNotBlank() || date.isNotBlank()) {
                return LdParsed(title, artist, date, doorsOpen, startTime, venueName, city)
            }
        }
        return null
    }

    private fun findEventObject(element: JsonElement): JsonObject? {
        when (element) {
            is JsonObject -> {
                val type = element["@type"]?.toString().orEmpty()
                if (type.contains("Event", ignoreCase = true)) {
                    return element
                }
                element["@graph"]?.let { graph ->
                    findEventObject(graph)?.let { return it }
                }
            }
            is JsonArray -> {
                element.forEach { child ->
                    findEventObject(child)?.let { return it }
                }
            }
            else -> Unit
        }
        return null
    }

    private fun extractMeta(html: String, property: String): String? {
        val pattern = Regex(
            """<meta[^>]+(?:property|name)=["']$property["'][^>]+content=["']([^"']+)["']""",
            RegexOption.IGNORE_CASE,
        )
        return pattern.find(html)?.groupValues?.get(1)?.trim()
    }

    private fun extractHtmlTitle(html: String): String? =
        Regex("""<title[^>]*>([\s\S]*?)</title>""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)?.trim()

    private fun cleanSiteSuffix(raw: String): String =
        raw.replace(Regex("""\s*[|｜\-–—]\s*(イベンターノート|Eventernote|LivePocket|e\+|イープラス|チケットぴあ|ローチケ).*$"""), "").trim()

    private fun detectSourceSite(url: String): String = when {
        url.contains("eventernote.com", ignoreCase = true) -> "Eventernote"
        url.contains("livepocket.jp", ignoreCase = true) -> "LivePocket"
        url.contains("eplus.jp", ignoreCase = true) -> "e+"
        url.contains("pia.jp", ignoreCase = true) -> "チケットぴあ"
        url.contains("l-tike.com", ignoreCase = true) -> "L-tike"
        url.contains("zaiko.io", ignoreCase = true) -> "ZAIKO"
        else -> "Event Web"
    }

    private fun parsePlainText(rawText: String): ImportedEventDraft {
        val normalized = rawText.replace("\r", "")
        val lines = normalized.lines().map { it.trim() }.filter { it.isNotBlank() }

        val jpDate = Regex("""(20\d{2})[/年.-]\s*(\d{1,2})[/月.-]\s*(\d{1,2})""").find(normalized)
        val date = if (jpDate != null) {
            val y = jpDate.groupValues[1]
            val m = jpDate.groupValues[2].padStart(2, '0')
            val d = jpDate.groupValues[3].padStart(2, '0')
            "$y-$m-$d"
        } else {
            ""
        }

        val doorsOpen = Regex("""(?:開場|OPEN|Open)\s*[:：]?\s*(\d{1,2}:\d{2})""")
            .find(normalized)?.groupValues?.get(1)?.let(::padHour).orEmpty()
        val startTime = Regex("""(?:開演|START|Start)\s*[:：]?\s*(\d{1,2}:\d{2})""")
            .find(normalized)?.groupValues?.get(1)?.let(::padHour).orEmpty()
        val venueName = Regex("""(?:会場|場所|開催場所|Venue|Place)\s*[:：]\s*([^\n\r。|｜]{2,60})""", RegexOption.IGNORE_CASE)
            .find(normalized)?.groupValues?.get(1)?.trim().orEmpty()
        val artist = Regex("""(?:出演(?:者)?|アーティスト|Artist)\s*[:：]\s*([^\n\r。]{2,60})""", RegexOption.IGNORE_CASE)
            .find(normalized)?.groupValues?.get(1)?.trim().orEmpty()

        val firstTitle = lines.firstOrNull { !it.startsWith("http", ignoreCase = true) && it.length >= 3 }.orEmpty()
        if (firstTitle.isBlank() && date.isBlank() && venueName.isBlank()) {
            error("未能从文本中识别出日期、标题或会场，请补充后再试")
        }

        return ImportedEventDraft(
            sourceUrl = "",
            sourceSite = "剪贴板文本",
            title = cleanSiteSuffix(firstTitle).ifBlank { "Imported Live Event" },
            artist = artist,
            date = date,
            doorsOpenTime = doorsOpen,
            startTime = startTime,
            venueName = venueName,
            city = "",
            notes = "",
        )
    }

    private fun padHour(hhmm: String): String {
        val parts = hhmm.split(":")
        return if (parts.size == 2) "${parts[0].padStart(2, '0')}:${parts[1]}" else hhmm
    }

    private fun decodeHtmlEntities(input: String): String = input
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&nbsp;", " ")

    companion object {
        private val SUPPORTED_EVENT_DOMAINS = listOf(
            "eventernote.com" to "Eventernote",
            "livepocket.jp" to "LivePocket",
            "zaiko.io" to "ZAIKO",
            "eplus.jp" to "e+",
            "pia.jp" to "チケットぴあ",
            "l-tike.com" to "L-tike",
        )

        fun extractFirstUrl(text: String): String? =
            Regex("""https?://[^\s<>"']+""").find(text)?.value?.trimEnd(')', ',', '.', ';', '!', '?')

        fun detectClipboardCandidate(rawText: String): ClipboardEventCandidate? {
            val trimmed = rawText.trim()
            if (trimmed.length < 8 || trimmed.length > 4000) return null

            val url = extractFirstUrl(trimmed)
            if (url != null) {
                val matchedSite = SUPPORTED_EVENT_DOMAINS.firstOrNull { (domain, _) ->
                    url.contains(domain, ignoreCase = true)
                } ?: return null

                val compactPreview = url.removePrefix("https://").removePrefix("http://").take(46)
                return ClipboardEventCandidate(
                    rawInput = url,
                    sourceLabel = matchedSite.second,
                    previewText = compactPreview,
                    isUrl = true,
                    signature = url,
                )
            }

            // Fallback: detect copied Japanese Live event text (must have a 202x date + live schedule keywords)
            val hasDate = Regex("""20\d{2}[/年.-]\s*\d{1,2}[/月.-]\s*\d{1,2}""").containsMatchIn(trimmed)
            val hasLiveKeyword = Regex("""開場|開演|会場|開催場所|OPEN\s*\d|START\s*\d""", RegexOption.IGNORE_CASE)
                .containsMatchIn(trimmed)
            if (!hasDate || !hasLiveKeyword) return null

            val firstLine = trimmed.lines().firstOrNull { it.trim().length >= 3 }?.trim().orEmpty().take(38)
            return ClipboardEventCandidate(
                rawInput = trimmed,
                sourceLabel = "活动文本",
                previewText = firstLine.ifBlank { "已检测到含日期与场次的活动信息" },
                isUrl = false,
                signature = trimmed.hashCode().toString(),
            )
        }
    }
}
