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
import com.chikachi.stagelog.core.model.TicketApplication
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

    @Query("SELECT * FROM events")
    suspend fun getAllSnapshot(): List<EventEntity>

    @Upsert
    suspend fun upsert(event: EventEntity)

    @Upsert
    suspend fun upsertAll(events: List<EventEntity>)

    @Query("DELETE FROM events WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM events")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM events")
    suspend fun count(): Int
}

@Entity(tableName = "ticket_applications")
data class TicketApplicationEntity(
    @PrimaryKey val id: String,
    val ticketGroupKey: String,
    val eventTitle: String,
    val artist: String,
    val venueId: String,
    val venueName: String,
    val city: String,
    val country: String,
    val eventDate: String,
    val platform: String,
    val roundName: String,
    val roundType: String,
    val status: String,
    val applicationDate: String,
    val resultDate: String,
    val paymentDeadline: String,
    val issueDate: String,
    val ticketType: String,
    val appliedQuantity: Int,
    val wonQuantity: Int,
    val paidQuantity: Int,
    val currency: String,
    val displayCurrency: String,
    val amountOriginal: Double,
    val exchangeRateToDisplay: Double,
    val amountDisplay: Double,
    val companionName: String,
    val memo: String,
    val linkedEventId: String?,
    val createdAt: String,
    val updatedAt: String,
)

fun TicketApplicationEntity.toDomain(): TicketApplication = TicketApplication(
    id = id,
    ticketGroupKey = ticketGroupKey,
    eventTitle = eventTitle,
    artist = artist,
    venueId = venueId,
    venueName = venueName,
    city = city,
    country = country,
    eventDate = eventDate,
    platform = platform,
    roundName = roundName,
    roundType = roundType,
    status = status,
    applicationDate = applicationDate,
    resultDate = resultDate,
    paymentDeadline = paymentDeadline,
    issueDate = issueDate,
    ticketType = ticketType,
    appliedQuantity = appliedQuantity,
    wonQuantity = wonQuantity,
    paidQuantity = paidQuantity,
    currency = currency,
    displayCurrency = displayCurrency,
    amountOriginal = amountOriginal,
    exchangeRateToDisplay = exchangeRateToDisplay,
    amountDisplay = amountDisplay,
    companionName = companionName,
    memo = memo,
    linkedEventId = linkedEventId,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun TicketApplication.toEntity(): TicketApplicationEntity = TicketApplicationEntity(
    id = id,
    ticketGroupKey = ticketGroupKey,
    eventTitle = eventTitle,
    artist = artist,
    venueId = venueId,
    venueName = venueName,
    city = city,
    country = country,
    eventDate = eventDate,
    platform = platform,
    roundName = roundName,
    roundType = roundType,
    status = status,
    applicationDate = applicationDate,
    resultDate = resultDate,
    paymentDeadline = paymentDeadline,
    issueDate = issueDate,
    ticketType = ticketType,
    appliedQuantity = appliedQuantity,
    wonQuantity = wonQuantity,
    paidQuantity = paidQuantity,
    currency = currency,
    displayCurrency = displayCurrency,
    amountOriginal = amountOriginal,
    exchangeRateToDisplay = exchangeRateToDisplay,
    amountDisplay = amountDisplay,
    companionName = companionName,
    memo = memo,
    linkedEventId = linkedEventId,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

@Dao
interface TicketApplicationDao {
    @Query("SELECT * FROM ticket_applications ORDER BY eventDate DESC, updatedAt DESC")
    fun observeAll(): Flow<List<TicketApplicationEntity>>

    @Query("SELECT * FROM ticket_applications WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TicketApplicationEntity?

    @Query("SELECT * FROM ticket_applications")
    suspend fun getAllSnapshot(): List<TicketApplicationEntity>

    @Upsert
    suspend fun upsert(ticket: TicketApplicationEntity)

    @Upsert
    suspend fun upsertAll(tickets: List<TicketApplicationEntity>)

    @Query("DELETE FROM ticket_applications WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM ticket_applications")
    suspend fun deleteAll()
}

@Database(
    entities = [EventEntity::class, TicketApplicationEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class StageLogDatabase : RoomDatabase() {
    abstract fun eventDao(): EventDao
    abstract fun ticketApplicationDao(): TicketApplicationDao
}
