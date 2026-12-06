package com.chikachi.stagelog.core.network

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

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
    val osm_value: String? = null,
)

@Singleton
class PhotonPlaceSearchClient @Inject constructor(
    private val httpClient: HttpClient,
    private val json: Json,
) {
    suspend fun searchVenues(query: String, limit: Int = 8): Result<List<OnlineVenueResult>> = runCatching {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@runCatching emptyList()

        val raw = httpClient.get("https://photon.komoot.io/api/") {
            parameter("q", trimmed)
            parameter("limit", limit)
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

            OnlineVenueResult(
                id = "osm:${props.osm_id ?: name.hashCode()}",
                name = name,
                subtitle = subtitle.ifBlank { "Online Map POI" },
                city = city,
                country = country.ifBlank { "Japan" },
                latitude = coords[1],
                longitude = coords[0],
            )
        }.distinctBy { "${it.name}_${it.city}" }
    }
}
