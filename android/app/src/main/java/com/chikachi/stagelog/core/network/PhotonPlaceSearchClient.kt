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
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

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

    fun toJapaneseVariant(raw: String): String {
        var result = raw.trim()
        for ((zh, ja) in zhToJaPairs) {
            if (result.contains(zh, ignoreCase = true)) {
                result = result.replace(zh, ja, ignoreCase = true)
            }
        }
        return result
    }

    fun expandSearchQueries(raw: String): List<String> {
        val trimmed = raw.trim()
        val jaVariant = toJapaneseVariant(trimmed)
        return buildList {
            if (jaVariant != trimmed) add(jaVariant)
            add(trimmed)
        }.distinct()
    }

    fun compactKey(raw: String): String =
        toJapaneseVariant(raw)
            .lowercase()
            .replace(Regex("""[\s\-_・·（）()「」『』]"""), "")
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

        val queries = VenueQueryNormalizer.expandSearchQueries(trimmed)
        val primaryQuery = queries.first()
        val fallbackQuery = queries.getOrNull(1)

        coroutineScope {
            val photonPrimary = async { queryPhoton(primaryQuery, limit) }
            val nominatimPrimary = async { queryNominatim(primaryQuery, limit) }
            val nominatimFallback = async {
                if (fallbackQuery != null) queryNominatim(fallbackQuery, 6) else emptyList()
            }

            val merged = buildList {
                addAll(nominatimPrimary.await())
                addAll(photonPrimary.await())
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
