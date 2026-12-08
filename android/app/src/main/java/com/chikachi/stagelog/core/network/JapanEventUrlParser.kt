package com.chikachi.stagelog.core.network

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

data class ImportedEventDraft(
    val sourceUrl: String,
    val sourceSite: String,
    val title: String,
    val artist: String,
    val date: String,
    val candidateDates: List<String> = emptyList(),
    val doorsOpenTime: String,
    val startTime: String,
    val venueId: String = "",
    val venueName: String,
    val city: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val notes: String,
)

@Serializable
private data class ServerParseResponse(
    val url: String = "",
    val parsed: ServerParsedEvent? = null,
)

@Serializable
private data class ServerParsedEvent(
    val title: String = "",
    val artist: String = "",
    val date: String = "",
    val candidateDates: List<String> = emptyList(),
    val doorsOpenTime: String = "",
    val startTime: String = "",
    val venueId: String = "",
    val venueName: String = "",
    val city: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val parserMode: String = "",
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
        val sourceSite = detectSourceSite(url)

        // 1) Primary: StageLog Vercel smart parser (SPA Jina rendering + structured/Gemini AI + Google Places geo)
        val serverParsed = runCatching {
            val raw = httpClient.get("https://stage-log-jp.vercel.app/api/parse-event-url") {
                parameter("url", url)
            }.bodyAsText()
            json.decodeFromString<ServerParseResponse>(raw)
        }.getOrNull()

        val sp = serverParsed?.parsed
        if (sp != null && (sp.title.isNotBlank() || sp.venueName.isNotBlank() || sp.date.isNotBlank())) {
            val resolvedUrl = serverParsed.url.ifBlank { url }
            return@runCatching ImportedEventDraft(
                sourceUrl = resolvedUrl,
                sourceSite = sourceSite,
                title = sp.title.ifBlank { "Imported Live Event" },
                artist = sp.artist,
                date = sp.date,
                candidateDates = sp.candidateDates,
                doorsOpenTime = sp.doorsOpenTime,
                startTime = sp.startTime,
                venueId = sp.venueId,
                venueName = sp.venueName,
                city = sp.city,
                latitude = sp.latitude,
                longitude = sp.longitude,
                notes = "Imported from $sourceSite\n$resolvedUrl",
            )
        }

        // 2) Offline fallback: direct on-device HTML fetch & parse
        val html = httpClient.get(url) {
            header("User-Agent", "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 Chrome/131.0 Mobile Safari/537.36")
            header("Accept-Language", "ja,zh-CN;q=0.9,en;q=0.8")
        }.bodyAsText()
        val ldEvent = extractJsonLdEvent(html)
        val ogTitle = extractMeta(html, "og:title") ?: extractHtmlTitle(html) ?: ""
        val visibleText = stripHtmlToVisibleText(html)

        var title = ldEvent?.title?.takeIf { it.isNotBlank() } ?: cleanSiteSuffix(ogTitle)
        var artist = ldEvent?.artist.orEmpty()
        var date = ldEvent?.date.orEmpty()
        var doorsOpen = ldEvent?.doorsOpen.orEmpty()
        var startTime = ldEvent?.startTime.orEmpty()
        var venueName = ldEvent?.venueName.orEmpty()
        var city = ldEvent?.city.orEmpty()

        // Smart context-scored performance dates + multi-day expansion
        val extractedDates = extractPerformanceDates(visibleText)
        val allDates = buildList {
            if (date.isNotBlank()) add(date)
            addAll(extractedDates)
        }.distinct().sorted()
        if (date.isBlank() && allDates.isNotEmpty()) {
            val today = LocalDate.now().toString()
            date = allDates.firstOrNull { it >= today } ?: allDates.first()
        }

        // Multi-cast stage play / ensemble artist extraction
        if (artist.isBlank()) {
            artist = extractCastNames(visibleText)
        }

        if (doorsOpen.isBlank()) {
            doorsOpen = Regex("""(?:開場|OPEN|Open)\s*[:：]?\s*(\d{1,2}[:：時]\d{2})""").find(visibleText)?.groupValues?.get(1)?.replace('時', ':')?.replace('：', ':')?.let(::padHour)
                ?: Regex("""(\d{1,2}[:：時]\d{2})\s*分?\s*(?:開場|OPEN|Open)""").find(visibleText)?.groupValues?.get(1)?.replace('時', ':')?.replace('：', ':')?.let(::padHour)
                ?: ""
        }
        if (startTime.isBlank()) {
            startTime = Regex("""(?:開演|START|Start)\s*[:：]?\s*(\d{1,2}[:：時]\d{2})""").find(visibleText)?.groupValues?.get(1)?.replace('時', ':')?.replace('：', ':')?.let(::padHour)
                ?: Regex("""(\d{1,2}[:：時]\d{2})\s*分?\s*(?:開演|START|Start)""").find(visibleText)?.groupValues?.get(1)?.replace('時', ':')?.replace('：', ':')?.let(::padHour)
                ?: ""
        }
        if (venueName.isBlank()) {
            venueName = Regex("""(?:会場|劇場|場所|Place|Venue)\s*</[^>]+>\s*<[^>]+>\s*([^<]{2,60})""", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.get(1)?.trim().orEmpty()
                .ifBlank {
                    Regex("""(?:会場|劇場|場所|開催場所|Venue)\s*[:：]\s*([^\n\r。|｜]{2,55})""", RegexOption.IGNORE_CASE)
                        .find(visibleText)?.groupValues?.get(1)?.trim().orEmpty()
                }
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
            candidateDates = allDates,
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

            val performer = eventObj["performer"] ?: eventObj["actor"]
            val artist = when (performer) {
                is JsonObject -> performer["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                is JsonArray -> {
                    val names = performer.mapNotNull {
                        (it as? JsonObject)?.get("name")?.jsonPrimitive?.contentOrNull?.trim()
                            ?: (it as? JsonPrimitive)?.contentOrNull?.trim()
                    }.filter { it.isNotBlank() }.distinct()
                    formatCastSummary(names)
                }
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

        val candidateDates = extractPerformanceDates(normalized)
        val today = LocalDate.now().toString()
        val date = candidateDates.firstOrNull { it >= today } ?: candidateDates.firstOrNull().orEmpty()

        val doorsOpen = Regex("""(?:開場|OPEN|Open)\s*[:：]?\s*(\d{1,2}:\d{2})""")
            .find(normalized)?.groupValues?.get(1)?.let(::padHour).orEmpty()
        val startTime = Regex("""(?:開演|START|Start)\s*[:：]?\s*(\d{1,2}:\d{2})""")
            .find(normalized)?.groupValues?.get(1)?.let(::padHour).orEmpty()
        val venueName = Regex("""(?:会場|劇場|場所|開催場所|Venue|Place)\s*[:：]\s*([^\n\r。|｜]{2,60})""", RegexOption.IGNORE_CASE)
            .find(normalized)?.groupValues?.get(1)?.trim().orEmpty()
        val artist = extractCastNames(normalized)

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
            candidateDates = candidateDates,
            doorsOpenTime = doorsOpen,
            startTime = startTime,
            venueName = venueName,
            city = "",
            notes = "",
        )
    }

    private fun stripHtmlToVisibleText(html: String): String {
        val cleaned = html
            .replace(Regex("""<(script|style|noscript|svg|nav|footer)[^>]*>[\s\S]*?</\1>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""<(br|p|div|li|tr|dd|dt|h[1-6]|section|article)[^>]*>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""<[^>]+>"""), " ")
        return decodeHtmlEntities(cleaned)
            .lines()
            .map { it.replace(Regex("""[ \t]+"""), " ").trim() }
            .filter { it.isNotBlank() }
            .joinToString("\n")
    }

    private fun extractPerformanceDates(text: String): List<String> {
        val scored = mutableMapOf<String, Int>()
        val positiveCtx = Regex("""公演日程|開催日|公演期間|日程|スケジュール|Schedule|Day\s*\d|開場|開演|OPEN|START|劇場|会場""", RegexOption.IGNORE_CASE)
        val negativeCtx = Regex("""更新|発表|公開|受付|抽選|先行|発売|締切|Copyright|©|NEWS|お知らせ|記事|投稿""", RegexOption.IGNORE_CASE)
        val weekdayCtx = Regex("""[（(]\s*[月火水木金土日祝]\s*[）)]""")

        fun addDate(dateStr: String, score: Int) {
            val existing = scored[dateStr]
            if (existing == null || score > existing) {
                scored[dateStr] = score
            }
        }

        // 1. Multi-day ranges: e.g. 2026年5月1日(金)〜5月10日(日) or 2026/6/20(土)～21(日)
        val rangeRegex = Regex(
            """(20\d{2})\s*[/年.-]\s*(\d{1,2})\s*[/月.-]\s*(\d{1,2})\s*日?(?:\s*[（(][月火水木金土日祝][）)])?\s*[〜～\-–—・]\s*(?:(20\d{2})\s*[/年.-]\s*)?(?:(\d{1,2})\s*[/月.-]\s*)?(\d{1,2})\s*日?""",
        )
        for (m in rangeRegex.findAll(text)) {
            val ctxStart = (m.range.first - 50).coerceAtLeast(0)
            val ctxEnd = (m.range.last + 50).coerceAtMost(text.length)
            val ctx = text.substring(ctxStart, ctxEnd)
            var score = 4
            if (positiveCtx.containsMatchIn(ctx)) score += 5
            if (negativeCtx.containsMatchIn(ctx)) score -= 10
            if (score < 0) continue

            val y1 = m.groupValues[1].toIntOrNull() ?: continue
            val m1 = m.groupValues[2].toIntOrNull() ?: continue
            val d1 = m.groupValues[3].toIntOrNull() ?: continue
            val y2 = m.groupValues[4].toIntOrNull() ?: y1
            val m2 = m.groupValues[5].toIntOrNull() ?: m1
            val d2 = m.groupValues[6].toIntOrNull() ?: continue

            val startDate = runCatching { LocalDate.of(y1, m1, d1) }.getOrNull() ?: continue
            val endDate = runCatching { LocalDate.of(y2, m2, d2) }.getOrNull() ?: continue
            if (!endDate.isBefore(startDate)) {
                var cur = startDate
                var guard = 0
                while (!cur.isAfter(endDate) && guard < 14) {
                    addDate(cur.toString(), score)
                    cur = cur.plusDays(1)
                    guard++
                }
            }
        }

        // 2. Single dates with context scoring
        val singleRegex = Regex("""(20\d{2})\s*[/年.-]\s*(\d{1,2})\s*[/月.-]\s*(\d{1,2})\s*日?""")
        for (m in singleRegex.findAll(text)) {
            val y = m.groupValues[1].toIntOrNull() ?: continue
            val mo = m.groupValues[2].toIntOrNull() ?: continue
            val d = m.groupValues[3].toIntOrNull() ?: continue
            val parsed = runCatching { LocalDate.of(y, mo, d) }.getOrNull() ?: continue

            val ctxStart = (m.range.first - 55).coerceAtLeast(0)
            val ctxEnd = (m.range.last + 55).coerceAtMost(text.length)
            val ctx = text.substring(ctxStart, ctxEnd)
            var score = 0
            if (positiveCtx.containsMatchIn(ctx)) score += 5
            if (weekdayCtx.containsMatchIn(text.substring(m.range.first, (m.range.last + 10).coerceAtMost(text.length)))) score += 3
            if (negativeCtx.containsMatchIn(ctx)) score -= 10
            addDate(parsed.toString(), score)
        }

        val positive = scored.filterValues { it > 0 }.keys.sorted()
        return if (positive.isNotEmpty()) {
            positive.take(20)
        } else {
            scored.filterValues { it >= 0 }.keys.sorted().take(12)
        }
    }

    private fun extractCastNames(text: String): String {
        val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
        val headingRegex = Regex("""^(?:キャスト|CAST|出演者|出演|登壇|Starring|ARTIST|アーティスト)\s*[:：]?\s*(.*)$""", RegexOption.IGNORE_CASE)
        val stopRegex = Regex("""^(?:スタッフ|STAFF|チケット|TICKET|料金|会場|劇場|公演日程|日程|スケジュール|あらすじ|STORY|お問い合わせ|主催|企画|制作|NEWS)""", RegexOption.IGNORE_CASE)

        val collected = linkedSetOf<String>()
        var capturing = false
        var capturedLines = 0

        for (line in lines) {
            val head = headingRegex.find(line)
            if (head != null) {
                capturing = true
                capturedLines = 0
                val inlineRest = head.groupValues[1].trim()
                if (inlineRest.isNotBlank()) {
                    splitCastLine(inlineRest).forEach { collected.add(it) }
                }
                continue
            }
            if (capturing) {
                if (stopRegex.containsMatchIn(line) || capturedLines >= 14 || collected.size >= 12) {
                    capturing = false
                    if (collected.isNotEmpty()) break
                    continue
                }
                splitCastLine(line).forEach { collected.add(it) }
                capturedLines++
            }
        }

        if (collected.isEmpty()) {
            val inlineFallback = Regex("""(?:出演(?:者)?|キャスト|CAST|アーティスト|Artist)\s*[:：]\s*([^\n\r。]{2,80})""", RegexOption.IGNORE_CASE)
                .find(text)?.groupValues?.get(1)?.trim().orEmpty()
            if (inlineFallback.isNotBlank()) {
                splitCastLine(inlineFallback).forEach { collected.add(it) }
            }
        }

        return formatCastSummary(collected.toList())
    }

    private fun splitCastLine(rawLine: String): List<String> {
        val clean = rawLine
            .replace(Regex("""^[・•●◆■▶▷\-*]\s*"""), "")
            .replace(Regex("""（[^）]{1,20}）|\([^)]{1,20}\)"""), "")
            .trim()
        if (clean.length < 2 || clean.startsWith("http", ignoreCase = true)) return emptyList()
        if (Regex("""^\d{4}[/年.-]|^開場|^開演|^¥|^￥""").containsMatchIn(clean)) return emptyList()

        // Handle "角色名：演员名" or "角色名 / 演员名"
        val roleSplit = clean.split(Regex("""[:：]"""), limit = 2)
        val target = if (roleSplit.size == 2 && roleSplit[1].trim().length in 2..40) {
            roleSplit[1].trim()
        } else {
            clean
        }

        return target
            .split(Regex("""[、,/／・|｜]|\s{2,}"""))
            .map { it.trim().removeSuffix("ほか").removeSuffix("他").trim() }
            .filter { it.length in 2..28 && !it.all(Char::isDigit) }
    }

    private fun formatCastSummary(names: List<String>): String {
        val distinct = names.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (distinct.isEmpty()) return ""
        return if (distinct.size <= 4) {
            distinct.joinToString(" / ")
        } else {
            "${distinct.take(4).joinToString(" / ")} 等 ${distinct.size} 人"
        }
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
