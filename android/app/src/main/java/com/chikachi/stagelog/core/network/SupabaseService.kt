package com.chikachi.stagelog.core.network

import android.content.Intent
import com.chikachi.stagelog.BuildConfig
import com.chikachi.stagelog.core.model.CloudEventDto
import com.chikachi.stagelog.core.model.CloudTicketDto
import com.chikachi.stagelog.core.model.EventRecord
import com.chikachi.stagelog.core.model.SeatInfo
import com.chikachi.stagelog.core.model.TicketApplication
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.handleDeeplinks
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.storage.Storage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class CloudProfileDto(
    val id: String = "",
    val email: String? = null,
    @SerialName("display_name") val displayName: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
)

@Serializable
data class CloudCustomVenueDto(
    val id: String = "",
    @SerialName("user_id") val userId: String = "",
    val name: String = "",
    val city: String? = null,
    val country: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val category: String? = null,
)

data class AuthUserState(
    val isConfigured: Boolean,
    val isSignedIn: Boolean = false,
    val userId: String? = null,
    val email: String? = null,
)

@Singleton
class SupabaseService @Inject constructor() {
    val isConfigured: Boolean =
        BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_ANON_KEY.isNotBlank()

    private val client: SupabaseClient? = if (isConfigured) {
        createSupabaseClient(
            supabaseUrl = BuildConfig.SUPABASE_URL,
            supabaseKey = BuildConfig.SUPABASE_ANON_KEY,
        ) {
            install(Auth) {
                scheme = "stagelog"
                host = "auth-callback"
            }
            install(Postgrest)
            install(Storage)
        }
    } else {
        null
    }

    val authState: Flow<AuthUserState> = client?.auth?.sessionStatus?.map { status ->
        when (status) {
            is SessionStatus.Authenticated -> {
                val user = status.session.user
                AuthUserState(
                    isConfigured = true,
                    isSignedIn = true,
                    userId = user?.id,
                    email = user?.email,
                )
            }
            else -> AuthUserState(isConfigured = true, isSignedIn = false)
        }
    } ?: flowOf(AuthUserState(isConfigured = false, isSignedIn = false))

    fun currentUserId(): String? = client?.auth?.currentUserOrNull()?.id

    fun handleDeepLink(intent: Intent?) {
        if (intent == null) return
        runCatching {
            client?.handleDeeplinks(intent)
        }
    }

    suspend fun signInWithGoogle(): Result<Unit> = runCatching {
        val supa = client ?: error("Supabase is not configured")
        supa.auth.signInWith(Google)
    }

    suspend fun signInWithPassword(emailInput: String, passwordInput: String): Result<Unit> = runCatching {
        val supa = client ?: error("Supabase is not configured")
        supa.auth.signInWith(Email) {
            email = emailInput.trim()
            password = passwordInput
        }
    }

    suspend fun signUpWithPassword(emailInput: String, passwordInput: String): Result<Unit> = runCatching {
        val supa = client ?: error("Supabase is not configured")
        supa.auth.signUpWith(Email) {
            email = emailInput.trim()
            password = passwordInput
        }
    }

    suspend fun signOut(): Result<Unit> = runCatching {
        client?.auth?.signOut()
    }

    suspend fun fetchCloudProfile(): Result<CloudProfileDto?> = runCatching {
        val supa = client ?: return@runCatching null
        val uid = currentUserId() ?: return@runCatching null
        supa.from("profiles")
            .select {
                filter { eq("id", uid) }
            }
            .decodeList<CloudProfileDto>()
            .firstOrNull()
    }

    suspend fun upsertCloudProfile(
        displayName: String? = null,
        avatarUrl: String? = null,
    ): Result<Unit> = runCatching {
        val supa = client ?: return@runCatching
        val user = supa.auth.currentUserOrNull() ?: return@runCatching
        val existing = fetchCloudProfile().getOrNull()
        val dto = CloudProfileDto(
            id = user.id,
            email = user.email ?: existing?.email,
            displayName = displayName ?: existing?.displayName,
            avatarUrl = avatarUrl ?: existing?.avatarUrl,
        )
        supa.from("profiles").upsert(dto)
    }

    suspend fun fetchCloudCustomVenues(): Result<List<CloudCustomVenueDto>> = runCatching {
        val supa = client ?: return@runCatching emptyList()
        val uid = currentUserId() ?: return@runCatching emptyList()
        supa.from("custom_venues")
            .select {
                filter { eq("user_id", uid) }
            }
            .decodeList<CloudCustomVenueDto>()
    }

    suspend fun upsertCloudCustomVenue(event: EventRecord): Result<Unit> = runCatching {
        val supa = client ?: return@runCatching
        val uid = currentUserId() ?: return@runCatching
        val lat = event.latitude ?: return@runCatching
        val lon = event.longitude ?: return@runCatching
        val venueId = event.venueId.ifBlank { "custom:${event.venueName.hashCode()}" }
        val dto = CloudCustomVenueDto(
            id = venueId,
            userId = uid,
            name = event.venueName,
            city = event.city.ifBlank { null },
            country = event.country.ifBlank { "Japan" },
            latitude = lat,
            longitude = lon,
            category = "other",
        )
        supa.from("custom_venues").upsert(dto)
    }

    suspend fun fetchCloudUserMetadata(): Result<Pair<String?, Map<String, String>>> = runCatching {
        val supa = client ?: return@runCatching (null to emptyMap())
        val user = runCatching { supa.auth.retrieveUserForCurrentSession(updateSession = true) }.getOrNull()
            ?: supa.auth.currentUserOrNull()
            ?: return@runCatching (null to emptyMap())
        val meta = user.userMetadata ?: return@runCatching (null to emptyMap())
        val bio = meta["bio"]?.jsonPrimitive?.contentOrNull
        val iconsObj = runCatching { meta["venue_icons"]?.jsonObject }.getOrNull()
        val icons = buildMap {
            iconsObj?.forEach { (k, v) ->
                val value = runCatching { v.jsonPrimitive.contentOrNull }.getOrNull()
                if (!value.isNullOrBlank()) put(k, value)
            }
        }
        bio to icons
    }

    suspend fun updateCloudUserMetadata(
        bio: String? = null,
        venueIcons: Map<String, String>? = null,
    ): Result<Unit> = runCatching {
        val supa = client ?: return@runCatching
        if (currentUserId() == null) return@runCatching
        supa.auth.updateUser {
            data = buildJsonObject {
                if (bio != null) {
                    put("bio", bio)
                }
                if (venueIcons != null) {
                    put(
                        "venue_icons",
                        JsonObject(venueIcons.mapValues { JsonPrimitive(it.value) }),
                    )
                }
            }
        }
    }

    suspend fun fetchCloudEvents(): Result<List<EventRecord>> = runCatching {
        val supa = client ?: return@runCatching emptyList()
        val uid = currentUserId() ?: return@runCatching emptyList()
        val rows = supa.from("events")
            .select {
                filter { eq("user_id", uid) }
            }
            .decodeList<CloudEventDto>()

        rows.map { it.toDomain() }
    }

    suspend fun upsertCloudEvent(event: EventRecord): Result<Unit> = runCatching {
        val supa = client ?: return@runCatching
        val uid = currentUserId() ?: return@runCatching
        val dto = CloudEventDto(
            id = event.id,
            userId = uid,
            title = event.title,
            artist = event.artist,
            date = event.date,
            doorsOpenTime = event.doorsOpenTime.ifBlank { null },
            startTime = event.startTime.ifBlank { null },
            venueId = event.venueId.ifBlank { "custom:${event.venueName}" },
            venueName = event.venueName,
            city = event.city.ifBlank { null },
            country = event.country.ifBlank { null },
            ticketType = event.ticketType.ifBlank { null },
            seat = event.seat,
            weather = event.weather,
            notes = event.notes.ifBlank { null },
            imageUrl = event.imageUrl,
            imagePath = event.imagePath,
            createdAt = event.createdAt.ifBlank { null },
            updatedAt = event.updatedAt.ifBlank { null },
        )
        supa.from("events").upsert(dto)
    }

    suspend fun deleteCloudEvent(id: String): Result<Unit> = runCatching {
        val supa = client ?: return@runCatching
        val uid = currentUserId() ?: return@runCatching
        supa.from("events").delete {
            filter {
                eq("id", id)
                eq("user_id", uid)
            }
        }
    }

    suspend fun fetchCloudTickets(): Result<List<TicketApplication>> = runCatching {
        val supa = client ?: return@runCatching emptyList()
        val uid = currentUserId() ?: return@runCatching emptyList()
        val rows = supa.from("ticket_applications")
            .select {
                filter { eq("user_id", uid) }
            }
            .decodeList<CloudTicketDto>()

        rows.map { it.toDomain() }
    }

    suspend fun upsertCloudTicket(ticket: TicketApplication): Result<Unit> = runCatching {
        val supa = client ?: return@runCatching
        val uid = currentUserId() ?: return@runCatching
        val dto = CloudTicketDto(
            id = ticket.id,
            userId = uid,
            ticketGroupKey = ticket.ticketGroupKey.ifBlank { null },
            eventTitle = ticket.eventTitle,
            artist = ticket.artist,
            venueId = ticket.venueId.ifBlank { null },
            venueName = ticket.venueName.ifBlank { null },
            city = ticket.city.ifBlank { null },
            country = ticket.country.ifBlank { null },
            eventDate = ticket.eventDate.ifBlank { null },
            platform = ticket.platform,
            roundName = ticket.roundName.ifBlank { null },
            roundType = ticket.roundType.ifBlank { null },
            status = ticket.status,
            applicationDate = ticket.applicationDate.ifBlank { null },
            resultDate = ticket.resultDate.ifBlank { null },
            paymentDeadline = ticket.paymentDeadline.ifBlank { null },
            issueDate = ticket.issueDate.ifBlank { null },
            ticketType = ticket.ticketType.ifBlank { null },
            appliedQuantity = ticket.appliedQuantity,
            wonQuantity = ticket.wonQuantity,
            paidQuantity = ticket.paidQuantity,
            currency = ticket.currency.ifBlank { "JPY" },
            displayCurrency = ticket.displayCurrency.ifBlank { "CNY" },
            amountOriginal = ticket.amountOriginal,
            exchangeRateToDisplay = ticket.exchangeRateToDisplay,
            amountDisplay = ticket.amountDisplay,
            companionName = ticket.companionName.ifBlank { null },
            memo = ticket.memo.ifBlank { null },
            linkedEventId = ticket.linkedEventId,
            createdAt = ticket.createdAt.ifBlank { null },
            updatedAt = ticket.updatedAt.ifBlank { null },
        )
        supa.from("ticket_applications").upsert(dto)
    }

    suspend fun deleteCloudTicket(id: String): Result<Unit> = runCatching {
        val supa = client ?: return@runCatching
        val uid = currentUserId() ?: return@runCatching
        supa.from("ticket_applications").delete {
            filter {
                eq("id", id)
                eq("user_id", uid)
            }
        }
    }
}

private fun CloudTicketDto.toDomain(): TicketApplication = TicketApplication(
    id = id,
    ticketGroupKey = ticketGroupKey.orEmpty().ifBlank { "${eventTitle.lowercase()}_${eventDate.orEmpty()}" },
    eventTitle = eventTitle,
    artist = artist,
    venueId = venueId.orEmpty(),
    venueName = venueName.orEmpty(),
    city = city.orEmpty(),
    country = country.orEmpty().ifBlank { "Japan" },
    eventDate = eventDate.orEmpty(),
    platform = platform,
    roundName = roundName.orEmpty(),
    roundType = roundType.orEmpty().ifBlank { "fc" },
    status = status,
    applicationDate = applicationDate.orEmpty(),
    resultDate = resultDate.orEmpty(),
    paymentDeadline = paymentDeadline.orEmpty(),
    issueDate = issueDate.orEmpty(),
    ticketType = ticketType.orEmpty(),
    appliedQuantity = appliedQuantity ?: 1,
    wonQuantity = wonQuantity ?: 0,
    paidQuantity = paidQuantity ?: 0,
    currency = currency.orEmpty().ifBlank { "JPY" },
    displayCurrency = displayCurrency.orEmpty().ifBlank { "CNY" },
    amountOriginal = amountOriginal ?: 0.0,
    exchangeRateToDisplay = exchangeRateToDisplay ?: 0.048,
    amountDisplay = amountDisplay ?: 0.0,
    companionName = companionName.orEmpty(),
    memo = memo.orEmpty(),
    linkedEventId = linkedEventId,
    createdAt = createdAt.orEmpty(),
    updatedAt = updatedAt.orEmpty(),
)

private fun CloudEventDto.toDomain(): EventRecord = EventRecord(
    id = id,
    title = title,
    artist = artist,
    date = date,
    doorsOpenTime = doorsOpenTime.orEmpty(),
    startTime = startTime.orEmpty(),
    venueId = venueId,
    venueName = venueName,
    city = city.orEmpty(),
    country = country.orEmpty().ifBlank { "Japan" },
    ticketType = ticketType.orEmpty(),
    seat = seat ?: SeatInfo(),
    imageUrl = imageUrl,
    imagePath = imagePath,
    weather = weather?.takeIf { it.isValid() },
    notes = notes.orEmpty(),
    createdAt = createdAt.orEmpty(),
    updatedAt = updatedAt.orEmpty(),
)
