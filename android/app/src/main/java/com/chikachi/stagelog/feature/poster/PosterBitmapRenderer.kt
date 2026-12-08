package com.chikachi.stagelog.feature.poster

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.chikachi.stagelog.core.designsystem.StageLogThemeMode
import com.chikachi.stagelog.core.model.EventRecord
import com.chikachi.stagelog.feature.explore.JapanPrefectureCatalog
import java.io.File
import java.io.FileOutputStream

enum class PosterMode(val label: String) {
    SELECTED("精选票根墙"),
    YEARLY("年度参战报告"),
}

data class PosterOptions(
    val mode: PosterMode = PosterMode.SELECTED,
    val theme: StageLogThemeMode = StageLogThemeMode.CLASSIC,
    val showSeat: Boolean = false,
    val showWeather: Boolean = true,
)

private data class PosterPalette(
    val canvas: Int,
    val surface: Int,
    val subtle: Int,
    val line: Int,
    val ink: Int,
    val muted: Int,
    val accent: Int,
)

private fun paletteFor(mode: StageLogThemeMode): PosterPalette = when (mode) {
    StageLogThemeMode.CLASSIC -> PosterPalette(
        canvas = 0xFFF7F6F2.toInt(),
        surface = 0xFFFFFFFF.toInt(),
        subtle = 0xFFF1EFE9.toInt(),
        line = 0xFFE4E1D8.toInt(),
        ink = 0xFF1C1917.toInt(),
        muted = 0xFF57534E.toInt(),
        accent = 0xFFC84B31.toInt(),
    )
    StageLogThemeMode.SAKURA -> PosterPalette(
        canvas = 0xFFFDF7F8.toInt(),
        surface = 0xFFFFFFFF.toInt(),
        subtle = 0xFFF8EDF0.toInt(),
        line = 0xFFECDBE2.toInt(),
        ink = 0xFF2B1F27.toInt(),
        muted = 0xFF6E5866.toInt(),
        accent = 0xFFD94A76.toInt(),
    )
    StageLogThemeMode.OCEAN -> PosterPalette(
        canvas = 0xFFF4F8FA.toInt(),
        surface = 0xFFFFFFFF.toInt(),
        subtle = 0xFFEAF2F6.toInt(),
        line = 0xFFD4E3EC.toInt(),
        ink = 0xFF132634.toInt(),
        muted = 0xFF4C6678.toInt(),
        accent = 0xFF0F768E.toInt(),
    )
    StageLogThemeMode.NIGHT -> PosterPalette(
        canvas = 0xFF111113.toInt(),
        surface = 0xFF1B1B1F.toInt(),
        subtle = 0xFF242429.toInt(),
        line = 0xFF313138.toInt(),
        ink = 0xFFF4F3EF.toInt(),
        muted = 0xFFA09E98.toInt(),
        accent = 0xFFE8A84C.toInt(),
    )
}

object PosterBitmapRenderer {
    fun render(events: List<EventRecord>, options: PosterOptions): Bitmap {
        val width = 1080
        val height = 1920
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val p = paletteFor(options.theme)

        // Background
        canvas.drawColor(p.canvas)

        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.accent }
        val surfacePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.surface }
        val subtlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.subtle }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.line
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.line
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            pathEffect = DashPathEffect(floatArrayOf(14f, 10f), 0f)
        }

        val eyebrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.accent
            textSize = 28f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.ink
            textSize = 54f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.muted
            textSize = 30f
        }

        val pad = 64f
        var cursorY = 112f

        // Header
        canvas.drawText("STAGELOG JP · LIVE MEMORY BOARD", pad, cursorY, eyebrowPaint)
        cursorY += 72f
        val heading = if (options.mode == PosterMode.YEARLY) "年度参战票根报告" else "我的 Live 参战档案"
        canvas.drawText(heading, pad, cursorY, titlePaint)
        cursorY += 46f

        val cities = events.mapNotNull { it.city.takeIf { c -> c.isNotBlank() } }.distinct().size
        val venues = events.map { it.venueId.ifBlank { it.venueName } }.distinct().size
        val prefectures = events.mapNotNull { ev ->
            JapanPrefectureCatalog.resolvePrefectureCode(
                city = ev.city,
                prefecture = null,
                country = ev.country,
                lat = ev.latitude,
                lon = ev.longitude,
            )
        }.distinct().size
        val topArtist = events
            .filter { it.artist.isNotBlank() }
            .groupingBy { it.artist }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
            .orEmpty()
        val subtitleLine = buildList {
            add("${events.size} 场演出")
            add("日本 $prefectures/47 制霸")
            add("$venues 所会场")
            if (topArtist.isNotBlank()) add("最推 $topArtist")
        }.joinToString(" · ")
        canvas.drawText(
            if (subtitleLine.length > 42) "${subtitleLine.take(41)}…" else subtitleLine,
            pad,
            cursorY,
            subtitlePaint,
        )
        cursorY += 56f

        // Summary KPI Row
        val kpiGap = 20f
        val kpiW = (width - pad * 2 - kpiGap * 2) / 3f
        val kpiH = 132f
        val kpis = listOf(
            "TOTAL LIVES" to events.size.toString(),
            "JAPAN 47" to "$prefectures/47",
            "VENUES" to venues.toString(),
        )
        kpis.forEachIndexed { idx, (label, value) ->
            val left = pad + idx * (kpiW + kpiGap)
            val rect = RectF(left, cursorY, left + kpiW, cursorY + kpiH)
            canvas.drawRoundRect(rect, 24f, 24f, surfacePaint)
            canvas.drawRoundRect(rect, 24f, 24f, borderPaint)
            canvas.drawText(label, left + 24f, cursorY + 46f, Paint(eyebrowPaint).apply {
                color = p.muted
                textSize = 22f
            })
            canvas.drawText(value, left + 24f, cursorY + 106f, Paint(titlePaint).apply {
                textSize = 48f
            })
        }
        cursorY += kpiH + 44f

        // Ticket Stub Cards (up to 5 on poster)
        val shown = events.take(5)
        val cardH = 246f
        val cardGap = 24f
        shown.forEach { event ->
            val cardRect = RectF(pad, cursorY, width - pad, cursorY + cardH)
            canvas.drawRoundRect(cardRect, 28f, 28f, surfacePaint)
            canvas.drawRoundRect(cardRect, 28f, 28f, borderPaint)

            // Top accent bar
            canvas.drawRoundRect(RectF(pad, cursorY, width - pad, cursorY + 10f), 8f, 8f, accentPaint)

            // Date & Stub code
            canvas.drawText(event.date, pad + 32f, cursorY + 56f, eyebrowPaint)
            val codeText = "#${event.stubCode()}"
            val codeW = eyebrowPaint.measureText(codeText)
            canvas.drawText(codeText, width - pad - 32f - codeW, cursorY + 56f, Paint(eyebrowPaint).apply {
                color = p.muted
            })

            // Title & Artist
            val clippedTitle = if (event.title.length > 34) "${event.title.take(33)}…" else event.title
            canvas.drawText(clippedTitle, pad + 32f, cursorY + 108f, Paint(titlePaint).apply {
                textSize = 36f
            })
            canvas.drawText(
                "${event.artist}  ·  ${event.venueName}",
                pad + 32f,
                cursorY + 150f,
                Paint(subtitlePaint).apply { textSize = 27f },
            )

            // Perforation line
            val perfY = cursorY + 178f
            canvas.drawLine(pad + 22f, perfY, width - pad - 22f, perfY, dashPaint)
            canvas.drawCircle(pad, perfY, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.canvas })
            canvas.drawCircle(width - pad, perfY, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.canvas })

            // Bottom meta
            val metaParts = buildList {
                event.timeLabel().takeIf { it.isNotBlank() }?.let { add(it) }
                if (options.showSeat) {
                    event.seat.formatCompact().takeIf { it.isNotBlank() }?.let { add(it) }
                }
                if (options.showWeather) {
                    event.weather?.summaryLabel()?.let { add(it) }
                }
            }
            val metaLine = metaParts.joinToString("  ·  ").ifBlank { "${event.city}, ${event.country}" }
            val clippedMeta = if (metaLine.length > 56) "${metaLine.take(55)}…" else metaLine
            canvas.drawText(
                clippedMeta,
                pad + 32f,
                cursorY + 222f,
                Paint(subtitlePaint).apply {
                    textSize = 23f
                    typeface = Typeface.MONOSPACE
                },
            )

            cursorY += cardH + cardGap
        }

        // Footer
        val footerRect = RectF(pad, height - 130f, width - pad, height - 56f)
        canvas.drawRoundRect(footerRect, 18f, 18f, subtlePaint)
        canvas.drawText(
            "Generated by StageLog JP Android · github.com/Chikachi00/StageLog-JP",
            pad + 28f,
            height - 84f,
            Paint(subtitlePaint).apply {
                textSize = 23f
                typeface = Typeface.MONOSPACE
            },
        )

        return bitmap
    }

    fun saveToGallery(context: Context, bitmap: Bitmap): Result<String> = runCatching {
        val fileName = "StageLog_Poster_${System.currentTimeMillis()}.png"
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/StageLogJP")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("Unable to create MediaStore entry")

        resolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        } ?: error("Unable to write PNG output stream")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }

        fileName
    }

    fun sharePoster(context: Context, bitmap: Bitmap): Result<Unit> = runCatching {
        val dir = File(context.cacheDir, "posters").apply { mkdirs() }
        val file = File(dir, "stagelog_share_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "分享 StageLog JP 参战海报"))
    }
}
