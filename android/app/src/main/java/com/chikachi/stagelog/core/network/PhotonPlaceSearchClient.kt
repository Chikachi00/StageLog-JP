package com.chikachi.stagelog.core.network

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.min

data class OnlineVenueResult(
    val id: String,
    val name: String,
    val subtitle: String,
    val city: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
)

@Serializable
private data class GoogleProxyResponse(
    val provider: String = "",
    val results: List<GoogleProxyPlace> = emptyList(),
)

@Serializable
private data class GoogleProxyPlace(
    val id: String = "",
    val name: String = "",
    val subtitle: String = "",
    val city: String = "",
    val country: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
)

@Serializable
private data class PhotonResponse(
    val features: List<PhotonFeature> = emptyList(),
)

@Serializable
private data class PhotonFeature(
    val geometry: PhotonGeometry? = null,
    val properties: PhotonProperties? = null,
)

@Serializable
private data class PhotonGeometry(
    val coordinates: List<Double> = emptyList(), // [lon, lat]
)

@Serializable
private data class PhotonProperties(
    val osm_id: Long? = null,
    val name: String? = null,
    val city: String? = null,
    val state: String? = null,
    val county: String? = null,
    val country: String? = null,
    val street: String? = null,
    val osm_key: String? = null,
    val osm_value: String? = null,
)

@Serializable
private data class NominatimPlace(
    val place_id: Long? = null,
    val osm_id: Long? = null,
    val name: String? = null,
    val display_name: String? = null,
    val lat: String? = null,
    val lon: String? = null,
    val category: String? = null,
    val type: String? = null,
    val address: NominatimAddress? = null,
)

@Serializable
private data class NominatimAddress(
    val city: String? = null,
    val town: String? = null,
    val village: String? = null,
    val county: String? = null,
    val state: String? = null,
    val country: String? = null,
    val road: String? = null,
)

object VenueQueryNormalizer {
    private val zhToJaPairs = listOf(
        "梅奔" to "梅赛德斯-奔驰文化中心",
        "东京国际论坛" to "東京国際フォーラム",
        "国立代代木" to "国立代々木競技場",
        "埼玉超级竞技场" to "さいたまスーパーアリーナ",
        "横滨体育馆" to "横浜アリーナ",
        "横滨竞技场" to "横浜アリーナ",
        "武道馆" to "日本武道館",
        "幕张" to "幕張メッセ",
        "东京巨蛋" to "東京ドーム",
        "大阪巨蛋" to "京セラドーム大阪",
        "西武巨蛋" to "ベルーナドーム",
        "贝尔纳巨蛋" to "ベルーナドーム",
        "巨蛋" to "ドーム",
        "竞技场" to "アリーナ",
        "体育馆" to "アリーナ",
        "剧场" to "劇場",
        "剧院" to "劇場",
        "会馆" to "会館",
        "音乐厅" to "ホール",
        "礼堂" to "ホール",
        "展览馆" to "展示場",
        "会展中心" to "メッセ",
        "东京" to "東京",
        "横滨" to "横浜",
        "涩谷" to "渋谷",
        "丰洲" to "豊洲",
        "千叶" to "千葉",
        "埼玉" to "さいたま",
        "福冈" to "福岡",
        "广岛" to "広島",
        "神户" to "神戸",
        "银座" to "銀座",
        "长崎" to "長崎",
        "爱知" to "愛知",
        "冲绳" to "沖縄",
        "静冈" to "静岡",
        "代代木" to "代々木",
        "台场" to "お台場",
        "秋叶原" to "秋葉原",
        "国技馆" to "国技館",
        "帝国" to "帝国",
        "国立" to "国立",
        "国际" to "国際",
        "东" to "東",
        "馆" to "館",
    )

    private val typoFixPairs = listOf(
        "diversity" to "divercity",
        "diver city" to "divercity",
        "budoukan" to "budokan",
        "shinjyuku" to "shinjuku",
        "yokohma" to "yokohama",
        "stellaball" to "stellar ball",
        "liquid room" to "liquidroom",
        "club citta" to "CLUB CITTA'",
        "o-east" to "Spotify O-EAST",
        "o-west" to "Spotify O-WEST",
        "tdc hall" to "TOKYO DOME CITY HALL",
        "ssa" to "Saitama Super Arena",
    )

    fun fixCommonTypos(raw: String): String {
        var result = raw.trim()
        for ((bad, good) in typoFixPairs) {
            if (result.contains(bad, ignoreCase = true)) {
                result = result.replace(bad, good, ignoreCase = true)
            }
        }
        return result
    }

    fun toJapaneseVariant(raw: String): String {
        var result = fixCommonTypos(raw)
        for ((zh, ja) in zhToJaPairs) {
            if (result.contains(zh, ignoreCase = true)) {
                result = result.replace(zh, ja, ignoreCase = true)
            }
        }
        return result
    }

    fun expandSearchQueries(raw: String): List<String> {
        val trimmed = raw.trim()
        val fixed = fixCommonTypos(trimmed)
        val jaVariant = toJapaneseVariant(trimmed)
        return buildList {
            if (jaVariant != trimmed) add(jaVariant)
            if (fixed != trimmed && fixed != jaVariant) add(fixed)
            add(trimmed)
        }.distinct()
    }

    fun compactKey(raw: String): String =
        toJapaneseVariant(raw)
            .lowercase()
            .replace(Regex("""[\s\-_・·（）()「」『』']"""), "")

    fun levenshteinDistance(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            curr.copyInto(prev)
        }
        return prev[b.length]
    }

    fun fuzzyMatchScore(query: String, candidate: String): Int {
        val qRaw = fixCommonTypos(query).trim().lowercase()
        if (qRaw.isEmpty()) return 1
        val cLower = candidate.lowercase()
        val qJa = toJapaneseVariant(qRaw).lowercase()
        val qCompact = compactKey(qRaw)
        val cCompact = compactKey(candidate)

        if (cLower == qRaw || cLower == qJa || cCompact == qCompact) return 100
        if (cLower.startsWith(qRaw) || cLower.startsWith(qJa) || cCompact.startsWith(qCompact)) return 85
        if (cLower.contains(qRaw) || cLower.contains(qJa) || (qCompact.length >= 2 && cCompact.contains(qCompact))) return 70

        val qTokens = qRaw.split(Regex("""[\s\-_/・·]+""")).filter { it.length >= 2 }
        if (qTokens.isEmpty()) return 0
        val cTokens = cLower.split(Regex("""[\s\-_/・·()（）]+""")).filter { it.isNotEmpty() }

        var matched = 0
        for (qt in qTokens) {
            val maxDist = when {
                qt.length >= 7 -> 2
                qt.length >= 4 -> 1
                else -> 0
            }
            val tokenMatched = cCompact.contains(qt) || cTokens.any { ct ->
                ct.contains(qt) || qt.contains(ct) ||
                    (maxDist > 0 && abs(ct.length - qt.length) <= maxDist && levenshteinDistance(qt, ct) <= maxDist)
            }
            if (tokenMatched) matched++
        }
        return when {
            matched == qTokens.size -> 55
            matched > 0 && qTokens.size >= 2 && matched.toFloat() / qTokens.size >= 0.6f -> 30
            qCompact.length >= 6 && abs(cCompact.length - qCompact.length) <= 2 &&
                levenshteinDistance(qCompact, cCompact) <= 2 -> 45
            else -> 0
        }
    }
}

@Singleton
class PhotonPlaceSearchClient @Inject constructor(
    private val httpClient: HttpClient,
    private val json: Json,
) {
    private val preferredVenueTypes = setOf(
        "theatre", "theater", "arts_centre", "stadium", "arena",
        "music_venue", "concert_hall", "events_venue", "hall",
        "community_centre", "convention_centre", "auditorium", "nightclub",
    )

    suspend fun searchVenues(query: String, limit: Int = 10): Result<List<OnlineVenueResult>> = runCatching {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@runCatching emptyList()

        // 1) Primary: Google Maps (Places API New) via StageLog Vercel proxy
        val googleResults = queryGooglePlacesProxy(trimmed, limit)
        if (googleResults.isNotEmpty()) {
            return@runCatching googleResults.take(limit)
        }

        // 2) Fallback: 3-engine free search (OSM Nominatim + Photon + Wikipedia GeoSearch)
        val queries = VenueQueryNormalizer.expandSearchQueries(trimmed)
        val primaryQuery = queries.first()
        val fallbackQuery = queries.getOrNull(1)

        coroutineScope {
            val photonPrimary = async { queryPhoton(primaryQuery, limit) }
            val nominatimPrimary = async { queryNominatim(primaryQuery, limit) }
            val nominatimFallback = async {
                if (fallbackQuery != null) queryNominatim(fallbackQuery, 6) else emptyList()
            }
            val wikiEn = async { queryWikipedia(primaryQuery, lang = "en", limit = 5) }
            val wikiJa = async {
                if (containsCjk(primaryQuery) || containsCjk(trimmed)) {
                    queryWikipedia(primaryQuery, lang = "ja", limit = 5)
                } else {
                    emptyList()
                }
            }

            val merged = buildList {
                addAll(nominatimPrimary.await())
                addAll(photonPrimary.await())
                addAll(wikiJa.await())
                addAll(wikiEn.await())
                addAll(nominatimFallback.await())
            }

            // Deduplicate by name + close coordinates (~150m) and prioritize real venue POIs
            val deduped = mutableListOf<Pair<OnlineVenueResult, Int>>()
            for ((item, score) in merged) {
                val duplicate = deduped.any { (existing, _) ->
                    existing.name.equals(item.name, ignoreCase = true) ||
                        (abs(existing.latitude - item.latitude) < 0.0015 &&
                            abs(existing.longitude - item.longitude) < 0.0015 &&
                            existing.city.equals(item.city, ignoreCase = true))
                }
                if (!duplicate) {
                    deduped.add(item to score)
                }
            }

            deduped
                .sortedByDescending { it.second }
                .map { it.first }
                .take(limit)
        }
    }

    private suspend fun queryGooglePlacesProxy(q: String, limit: Int): List<OnlineVenueResult> = runCatching {
        val raw = httpClient.get("https://stage-log-jp.vercel.app/api/search-venues") {
            parameter("q", q)
            parameter("lang", "ja")
            parameter("limit", limit.coerceIn(1, 10))
        }.bodyAsText()

        val parsed = json.decodeFromString<GoogleProxyResponse>(raw)
        if (parsed.provider != "google" || parsed.results.isEmpty()) return@runCatching emptyList()
        parsed.results.mapNotNull { item ->
            if (item.name.isBlank()) return@mapNotNull null
            OnlineVenueResult(
                id = item.id.ifBlank { "gplace:${item.name.hashCode()}" },
                name = item.name,
                subtitle = item.subtitle.ifBlank { "Google Maps" },
                city = item.city,
                country = item.country.ifBlank { "Japan" },
                latitude = item.latitude,
                longitude = item.longitude,
            )
        }
    }.getOrDefault(emptyList())

    private suspend fun queryPhoton(q: String, limit: Int): List<Pair<OnlineVenueResult, Int>> = runCatching {
        val raw = httpClient.get("https://photon.komoot.io/api/") {
            parameter("q", q)
            parameter("limit", limit)
            // Soft location bias toward Tokyo/Japan for Japanese/Chinese Live queries
            if (containsCjk(q) || q.contains("zepp", ignoreCase = true) || q.contains("arena", ignoreCase = true)) {
                parameter("lat", 35.6812)
                parameter("lon", 139.7671)
            }
        }.bodyAsText()

        val parsed = json.decodeFromString<PhotonResponse>(raw)
        parsed.features.mapNotNull { feature ->
            val props = feature.properties ?: return@mapNotNull null
            val coords = feature.geometry?.coordinates ?: return@mapNotNull null
            if (coords.size < 2) return@mapNotNull null
            val name = props.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val city = props.city ?: props.county ?: props.state ?: ""
            val country = props.country ?: ""
            val subtitle = listOfNotNull(
                props.street?.takeIf { it.isNotBlank() },
                city.takeIf { it.isNotBlank() },
                props.state?.takeIf { it.isNotBlank() && it != city },
                country.takeIf { it.isNotBlank() },
            ).joinToString(" · ")

            val score = scorePoi(name, props.osm_value, country)
            OnlineVenueResult(
                id = "osm:${props.osm_id ?: name.hashCode()}",
                name = name,
                subtitle = subtitle.ifBlank { "Online Map POI" },
                city = city,
                country = country.ifBlank { "Japan" },
                latitude = coords[1],
                longitude = coords[0],
            ) to score
        }
    }.getOrDefault(emptyList())

    private suspend fun queryWikipedia(q: String, lang: String, limit: Int): List<Pair<OnlineVenueResult, Int>> = runCatching {
        val raw = httpClient.get("https://$lang.wikipedia.org/w/api.php") {
            header("User-Agent", "StageLogJP/2.1 (Android; +https://stage-log-jp.vercel.app)")
            parameter("action", "query")
            parameter("generator", "search")
            parameter("gsrsearch", q)
            parameter("gsrlimit", limit)
            parameter("prop", "coordinates|description")
            parameter("format", "json")
        }.bodyAsText()

        val root = json.parseToJsonElement(raw).jsonObject
        val pages = root["query"]?.jsonObject?.get("pages")?.jsonObject ?: return@runCatching emptyList()
        pages.values.mapNotNull { elem ->
            val obj: JsonObject = elem.jsonObject
            val title = obj["title"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val coordObj = obj["coordinates"]?.jsonArray?.firstOrNull()?.jsonObject ?: return@mapNotNull null
            val lat = coordObj["lat"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val lon = coordObj["lon"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val desc = obj["description"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val isJapan = lat in 24.0..46.5 && lon in 122.0..154.0
            val score = scorePoi("$title $desc", null, if (isJapan) "Japan" else "") + 2
            OnlineVenueResult(
                id = "wiki:$lang:${obj["pageid"]?.jsonPrimitive?.contentOrNull ?: title.hashCode()}",
                name = title,
                subtitle = desc.ifBlank { "Wikipedia Geo POI" },
                city = if (isJapan) "Japan" else "",
                country = if (isJapan) "Japan" else "",
                latitude = lat,
                longitude = lon,
            ) to score
        }
    }.getOrDefault(emptyList())

    private suspend fun queryNominatim(q: String, limit: Int): List<Pair<OnlineVenueResult, Int>> = runCatching {
        val raw = httpClient.get("https://nominatim.openstreetmap.org/search") {
            header("User-Agent", "StageLogJP/2.1 (Android; +https://stage-log-jp.vercel.app)")
            header("Accept-Language", "ja,zh-CN;q=0.9,en;q=0.8")
            parameter("q", q)
            parameter("format", "jsonv2")
            parameter("addressdetails", 1)
            parameter("limit", limit)
        }.bodyAsText()

        val list = json.decodeFromString<List<NominatimPlace>>(raw)
        list.mapNotNull { place ->
            val lat = place.lat?.toDoubleOrNull() ?: return@mapNotNull null
            val lon = place.lon?.toDoubleOrNull() ?: return@mapNotNull null
            val name = place.name?.takeIf { it.isNotBlank() }
                ?: place.display_name?.substringBefore(",")?.trim()?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            val addr = place.address
            val city = addr?.city ?: addr?.town ?: addr?.village ?: addr?.county ?: addr?.state ?: ""
            val country = addr?.country ?: ""
            val subtitle = listOfNotNull(
                addr?.road?.takeIf { it.isNotBlank() },
                city.takeIf { it.isNotBlank() },
                addr?.state?.takeIf { it.isNotBlank() && it != city },
                country.takeIf { it.isNotBlank() },
            ).joinToString(" · ")

            val score = scorePoi(name, place.type, country) + 2
            OnlineVenueResult(
                id = "nom:${place.osm_id ?: place.place_id ?: name.hashCode()}",
                name = name,
                subtitle = subtitle.ifBlank { place.display_name.orEmpty().take(60) },
                city = city,
                country = country.ifBlank { "Japan" },
                latitude = lat,
                longitude = lon,
            ) to score
        }
    }.getOrDefault(emptyList())

    private fun scorePoi(name: String, osmType: String?, country: String): Int {
        var score = 0
        if (osmType != null && osmType.lowercase() in preferredVenueTypes) score += 10
        if (Regex("""ドーム|アリーナ|劇場|ホール|会館|メッセ|武道館|Zepp|Dome|Arena|Hall|Theater|Theatre|Live""", RegexOption.IGNORE_CASE).containsMatchIn(name)) {
            score += 8
        }
        if (country.contains("Japan", ignoreCase = true) || country.contains("日本")) {
            score += 3
        }
        return score
    }

    private fun containsCjk(text: String): Boolean =
        text.any { it.code in 0x3040..0x30FF || it.code in 0x4E00..0x9FFF }
}
