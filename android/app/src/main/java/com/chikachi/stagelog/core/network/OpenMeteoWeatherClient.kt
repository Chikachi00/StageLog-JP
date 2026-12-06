package com.chikachi.stagelog.core.network

import com.chikachi.stagelog.core.model.WeatherInfo
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class OpenMeteoResponse(
    val hourly: HourlyData? = null,
)

@Serializable
private data class HourlyData(
    val time: List<String> = emptyList(),
    @SerialName("temperature_2m") val temperature2m: List<Double?> = emptyList(),
    val precipitation: List<Double?> = emptyList(),
    @SerialName("wind_speed_10m") val windSpeed10m: List<Double?> = emptyList(),
    @SerialName("weather_code") val weatherCode: List<Int?> = emptyList(),
)

@Singleton
class OpenMeteoWeatherClient @Inject constructor(
    private val httpClient: HttpClient,
    private val json: Json,
) {
    suspend fun fetchEventWeather(
        latitude: Double,
        longitude: Double,
        date: String,
        startTime: String,
    ): Result<WeatherInfo> = runCatching {
        val raw = httpClient.get("https://archive-api.open-meteo.com/v1/archive") {
            parameter("latitude", latitude)
            parameter("longitude", longitude)
            parameter("start_date", date)
            parameter("end_date", date)
            parameter("hourly", "temperature_2m,precipitation,wind_speed_10m,weather_code")
            parameter("timezone", "Asia/Tokyo")
        }.bodyAsText()

        val parsed = json.decodeFromString<OpenMeteoResponse>(raw)
        val hourly = parsed.hourly ?: error("No hourly weather returned")
        if (hourly.time.isEmpty()) error("Weather data unavailable for $date")

        val targetHour = startTime.take(2).toIntOrNull()?.coerceIn(0, 23) ?: 18
        val index = targetHour.coerceIn(0, hourly.time.lastIndex)

        WeatherInfo(
            temperature = hourly.temperature2m.getOrNull(index) ?: 0.0,
            precipitation = hourly.precipitation.getOrNull(index) ?: 0.0,
            windSpeed = hourly.windSpeed10m.getOrNull(index) ?: 0.0,
            weatherCode = hourly.weatherCode.getOrNull(index) ?: 0,
            fetchedAt = Instant.now().toString(),
        )
    }
}
