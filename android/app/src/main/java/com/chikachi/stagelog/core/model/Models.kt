package com.chikachi.stagelog.core.model

import com.chikachi.stagelog.core.network.VenueQueryNormalizer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SeatInfo(
    val gate: String = "",
    val level: String = "",
    val block: String = "",
    val row: String = "",
    val number: String = "",
    val sectionLabel: String = "",
) {
    fun formatCompact(): String {
        val parts = listOfNotNull(
            gate.takeIf { it.isNotBlank() }?.let { "Gate $it" },
            level.takeIf { it.isNotBlank() },
            block.takeIf { it.isNotBlank() }?.let { "Block $it" },
            row.takeIf { it.isNotBlank() }?.let { "Row $it" },
            number.takeIf { it.isNotBlank() }?.let { "Seat $it" },
        )
        return parts.joinToString(" / ")
    }
}

@Serializable
data class WeatherInfo(
    val temperature: Double = 0.0,
    val precipitation: Double = 0.0,
    val windSpeed: Double = 0.0,
    val weatherCode: Int = -1,
    val fetchedAt: String = "",
) {
    fun isValid(): Boolean = weatherCode >= 0 || fetchedAt.isNotBlank()

    fun summaryLabel(): String {
        val condition = when (weatherCode) {
            0 -> "Clear"
            1, 2, 3 -> "Cloudy"
            45, 48 -> "Fog"
            51, 53, 55, 61, 63, 65, 80, 81, 82 -> "Rain"
            71, 73, 75, 85, 86 -> "Snow"
            95, 96, 99 -> "Storm"
            else -> "Weather"
        }
        return "${"%.1f".format(temperature)}°C · $condition · ${"%.1f".format(precipitation)}mm"
    }
}

@Serializable
data class EventRecord(
    val id: String,
    val title: String,
    val artist: String,
    val date: String,
    val doorsOpenTime: String = "",
    val startTime: String = "",
    val venueId: String = "",
    val venueName: String,
    val city: String = "",
    val country: String = "Japan",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val ticketType: String = "",
    val seat: SeatInfo = SeatInfo(),
    val imageUrl: String? = null,
    val imagePath: String? = null,
    val weather: WeatherInfo? = null,
    val notes: String = "",
    val createdAt: String = "",
    val updatedAt: String = "",
) {
    fun year(): String = date.take(4)

    fun timeLabel(): String = buildList {
        if (doorsOpenTime.isNotBlank()) add("OPEN $doorsOpenTime")
        if (startTime.isNotBlank()) add("START $startTime")
    }.joinToString(" · ")

    fun stubCode(): String =
        id.filter { it.isLetterOrDigit() }.take(6).uppercase().ifBlank { "STAGE1" }
}

@Serializable
data class BuiltInVenue(
    val id: String,
    val name: String,
    val nameJa: String? = null,
    val nameZh: String? = null,
    val aliases: List<String> = emptyList(),
    val city: String,
    val prefecture: String? = null,
    val country: String,
    val region: String? = null,
    val category: String = "other",
    val latitude: Double,
    val longitude: Double,
    val capacity: Int? = null,
    val supportedSeatMap: Boolean = false,
) {
    fun matches(query: String): Boolean {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return true
        val jaQ = VenueQueryNormalizer.toJapaneseVariant(q).lowercase()
        val compactQ = VenueQueryNormalizer.compactKey(q)
        val fields = listOfNotNull(name, nameJa, nameZh, city, prefecture, region) + aliases
        return fields.any { field ->
            val lower = field.lowercase()
            lower.contains(q) ||
                lower.contains(jaQ) ||
                VenueQueryNormalizer.compactKey(field).contains(compactQ)
        }
    }
}

@Serializable
data class BuiltInVenuesCatalog(
    val version: Int = 1,
    val regionOrder: List<String> = emptyList(),
    val categoryOrder: List<String> = emptyList(),
    val venues: List<BuiltInVenue> = emptyList(),
)

@Serializable
data class CloudEventDto(
    val id: String = "",
    @SerialName("user_id") val userId: String = "",
    val title: String = "",
    val artist: String = "",
    val date: String = "",
    @SerialName("doors_open_time") val doorsOpenTime: String? = null,
    @SerialName("start_time") val startTime: String? = null,
    @SerialName("venue_id") val venueId: String = "",
    @SerialName("venue_name") val venueName: String = "",
    val city: String? = null,
    val country: String? = null,
    @SerialName("ticket_type") val ticketType: String? = null,
    val seat: SeatInfo? = null,
    val weather: WeatherInfo? = null,
    val notes: String? = null,
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("image_path") val imagePath: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

object SampleEvents {
    val list: List<EventRecord> = listOf(
        EventRecord(
            id = "sample-001-td",
            title = "Aqours Finale LoveLive! ~Eikyuu Stage~ Day 1",
            artist = "Aqours",
            date = "2026-06-21",
            doorsOpenTime = "15:00",
            startTime = "17:00",
            venueId = "belluna-dome",
            venueName = "Belluna Dome",
            city = "Tokorozawa",
            country = "Japan",
            latitude = 35.7684,
            longitude = 139.4205,
            ticketType = "FC 最速先行 · 指定席",
            seat = SeatInfo(gate = "Main", level = "1F Stand", block = "B14", row = "12", number = "108"),
            weather = WeatherInfo(temperature = 24.6, precipitation = 0.0, windSpeed = 8.4, weatherCode = 1),
            notes = "安可曲全场蓝色荧光棒海，开场夕阳照进半开放巨蛋屋顶非常震撼。",
        ),
        EventRecord(
            id = "sample-002-ka",
            title = "Liella! 6th LoveLive! Tour ~Let's be ONE~ Yokohama",
            artist = "Liella!",
            date = "2026-03-14",
            doorsOpenTime = "16:30",
            startTime = "18:00",
            venueId = "k-arena-yokohama",
            venueName = "K-Arena Yokohama",
            city = "Yokohama",
            country = "Japan",
            latitude = 35.4646,
            longitude = 139.6305,
            ticketType = "CD 抽选 · Arena",
            seat = SeatInfo(level = "Level 3", block = "Middle", row = "8", number = "42"),
            weather = WeatherInfo(temperature = 14.2, precipitation = 0.4, windSpeed = 12.1, weatherCode = 3),
            notes = "K-Arena 的音响体验真的顶级，三层正中视角几乎无遮挡。",
        ),
        EventRecord(
            id = "sample-003-bd",
            title = "Roselia LIVE TOUR 2026「Rosenchor」Final",
            artist = "Roselia",
            date = "2026-10-18",
            doorsOpenTime = "17:00",
            startTime = "18:00",
            venueId = "tokyo-dome",
            venueName = "Tokyo Dome",
            city = "Tokyo",
            country = "Japan",
            latitude = 35.7056,
            longitude = 139.7519,
            ticketType = "VIP 升级席",
            seat = SeatInfo(gate = "22", level = "Arena", block = "C4", row = "5", number = "11"),
            weather = WeatherInfo(temperature = 18.8, precipitation = 0.0, windSpeed = 6.2, weatherCode = 0),
            notes = "压轴连唱三首经典曲目，现场贝斯和鼓点冲击力拉满。",
        ),
    )
}
