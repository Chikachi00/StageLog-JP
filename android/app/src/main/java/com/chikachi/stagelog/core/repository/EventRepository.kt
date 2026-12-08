package com.chikachi.stagelog.core.repository

import android.content.Context
import com.chikachi.stagelog.core.data.BuiltInVenueStore
import com.chikachi.stagelog.core.database.EventDao
import com.chikachi.stagelog.core.database.toDomain
import com.chikachi.stagelog.core.database.toEntity
import com.chikachi.stagelog.core.model.EventRecord
import com.chikachi.stagelog.core.model.SampleEvents
import com.chikachi.stagelog.core.network.OpenMeteoWeatherClient
import com.chikachi.stagelog.core.network.SupabaseService
import com.chikachi.stagelog.widget.NextLiveWidget
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EventRepository @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val eventDao: EventDao,
    private val venueStore: BuiltInVenueStore,
    private val weatherClient: OpenMeteoWeatherClient,
    private val supabaseService: SupabaseService,
    private val json: Json,
) {
    val events: Flow<List<EventRecord>> = eventDao.observeAll().map { entities ->
        entities.map { entity ->
            val domain = entity.toDomain(json)
            if (domain.latitude == null && domain.venueId.isNotBlank()) {
                val builtIn = venueStore.findById(domain.venueId)
                if (builtIn != null) {
                    domain.copy(latitude = builtIn.latitude, longitude = builtIn.longitude)
                } else {
                    domain
                }
            } else {
                domain
            }
        }
    }

    suspend fun getById(id: String): EventRecord? = eventDao.getById(id)?.toDomain(json)

    suspend fun saveEvent(event: EventRecord): EventRecord {
        val now = Instant.now().toString()
        val resolved = event.copy(
            id = event.id.ifBlank { UUID.randomUUID().toString() },
            createdAt = event.createdAt.ifBlank { now },
            updatedAt = now,
        )
        eventDao.upsert(resolved.toEntity(json))
        supabaseService.upsertCloudEvent(resolved)
        if (resolved.latitude != null && resolved.longitude != null && venueStore.findById(resolved.venueId) == null) {
            supabaseService.upsertCloudCustomVenue(resolved)
        }
        NextLiveWidget.refreshAll(appContext)
        return resolved
    }

    suspend fun deleteEvent(id: String) {
        eventDao.deleteById(id)
        supabaseService.deleteCloudEvent(id)
        NextLiveWidget.refreshAll(appContext)
    }

    suspend fun updateVenueCoordinates(venueKey: String, latitude: Double, longitude: Double): Int {
        val all = eventDao.getAllSnapshot().map { it.toDomain(json) }
        val matching = all.filter {
            it.venueId == venueKey || it.venueName.equals(venueKey, ignoreCase = true)
        }
        matching.forEach { event ->
            val updated = event.copy(latitude = latitude, longitude = longitude)
            eventDao.upsert(updated.toEntity(json))
            supabaseService.upsertCloudCustomVenue(updated)
        }
        return matching.size
    }

    suspend fun loadSampleEvents() {
        val now = Instant.now().toString()
        val stamped = SampleEvents.list.map {
            it.copy(createdAt = now, updatedAt = now)
        }
        eventDao.upsertAll(stamped.map { it.toEntity(json) })
    }

    suspend fun fetchCloudEvents(): Result<List<EventRecord>> = supabaseService.fetchCloudEvents().map { events ->
        val customVenues = supabaseService.fetchCloudCustomVenues().getOrDefault(emptyList())
        if (customVenues.isEmpty()) {
            events
        } else {
            val byId = customVenues.associateBy { it.id }
            val byName = customVenues.associateBy { it.name.lowercase() }
            events.map { event ->
                if (event.latitude != null && event.longitude != null) {
                    event
                } else {
                    val cv = byId[event.venueId] ?: byName[event.venueName.lowercase()]
                    if (cv?.latitude != null && cv.longitude != null) {
                        event.copy(latitude = cv.latitude, longitude = cv.longitude)
                    } else {
                        event
                    }
                }
            }
        }
    }

    suspend fun countLocalOnlyRealEvents(cloudIds: Set<String>): Int {
        val local = eventDao.getAllSnapshot()
        return local.count { !it.id.startsWith("sample-") && it.id !in cloudIds }
    }

    suspend fun applyCloudOverwrite(cloudEvents: List<EventRecord>): Int {
        eventDao.deleteAll()
        if (cloudEvents.isNotEmpty()) {
            eventDao.upsertAll(cloudEvents.map { it.toEntity(json) })
        }
        NextLiveWidget.refreshAll(appContext)
        return cloudEvents.size
    }

    suspend fun applyCloudMergeUpload(cloudEvents: List<EventRecord>): Int {
        val cloudIds = cloudEvents.map { it.id }.toSet()
        val local = eventDao.getAllSnapshot().map { it.toDomain(json) }
        local.filter { it.id.startsWith("sample-") }.forEach { eventDao.deleteById(it.id) }
        val localOnlyReal = local.filter { !it.id.startsWith("sample-") && it.id !in cloudIds }
        localOnlyReal.forEach { supabaseService.upsertCloudEvent(it) }
        if (cloudEvents.isNotEmpty()) {
            eventDao.upsertAll(cloudEvents.map { it.toEntity(json) })
        }
        NextLiveWidget.refreshAll(appContext)
        return cloudEvents.size + localOnlyReal.size
    }

    suspend fun syncFromCloud(): Result<Int> = supabaseService.fetchCloudEvents().map { cloudEvents ->
        applyCloudOverwrite(cloudEvents)
    }

    suspend fun fetchAndAttachWeather(event: EventRecord): Result<EventRecord> {
        val venue = venueStore.findById(event.venueId)
        val lat = event.latitude ?: venue?.latitude
        val lon = event.longitude ?: venue?.longitude
        if (lat == null || lon == null) {
            return Result.failure(IllegalStateException("Venue coordinates unavailable"))
        }

        return weatherClient.fetchEventWeather(lat, lon, event.date, event.startTime).map { weather ->
            val updated = event.copy(weather = weather, latitude = lat, longitude = lon)
            saveEvent(updated)
        }
    }
}
