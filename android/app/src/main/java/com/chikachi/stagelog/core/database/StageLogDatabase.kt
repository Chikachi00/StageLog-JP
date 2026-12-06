package com.chikachi.stagelog.core.database

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import com.chikachi.stagelog.core.model.EventRecord
import com.chikachi.stagelog.core.model.SeatInfo
import com.chikachi.stagelog.core.model.WeatherInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Entity(tableName = "events")
data class EventEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val date: String,
    val doorsOpenTime: String,
    val startTime: String,
    val venueId: String,
    val venueName: String,
    val city: String,
    val country: String,
    val latitude: Double?,
    val longitude: Double?,
    val ticketType: String,
    val seatJson: String,
    val imageUrl: String?,
    val imagePath: String?,
    val weatherJson: String?,
    val notes: String,
    val createdAt: String,
    val updatedAt: String,
)

fun EventEntity.toDomain(json: Json): EventRecord = EventRecord(
    id = id,
    title = title,
    artist = artist,
    date = date,
    doorsOpenTime = doorsOpenTime,
    startTime = startTime,
    venueId = venueId,
    venueName = venueName,
    city = city,
    country = country,
    latitude = latitude,
    longitude = longitude,
    ticketType = ticketType,
    seat = runCatching { json.decodeFromString<SeatInfo>(seatJson) }.getOrDefault(SeatInfo()),
    imageUrl = imageUrl,
    imagePath = imagePath,
    weather = weatherJson?.let { raw -> runCatching { json.decodeFromString<WeatherInfo>(raw) }.getOrNull() },
    notes = notes,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun EventRecord.toEntity(json: Json): EventEntity = EventEntity(
    id = id,
    title = title,
    artist = artist,
    date = date,
    doorsOpenTime = doorsOpenTime,
    startTime = startTime,
    venueId = venueId,
    venueName = venueName,
    city = city,
    country = country,
    latitude = latitude,
    longitude = longitude,
    ticketType = ticketType,
    seatJson = json.encodeToString(seat),
    imageUrl = imageUrl,
    imagePath = imagePath,
    weatherJson = weather?.let { json.encodeToString(it) },
    notes = notes,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

@Dao
interface EventDao {
    @Query("SELECT * FROM events ORDER BY date DESC, startTime DESC")
    fun observeAll(): Flow<List<EventEntity>>

    @Query("SELECT * FROM events WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): EventEntity?

    @Upsert
    suspend fun upsert(event: EventEntity)

    @Upsert
    suspend fun upsertAll(events: List<EventEntity>)

    @Query("DELETE FROM events WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT COUNT(*) FROM events")
    suspend fun count(): Int
}

@Database(
    entities = [EventEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class StageLogDatabase : RoomDatabase() {
    abstract fun eventDao(): EventDao
}
