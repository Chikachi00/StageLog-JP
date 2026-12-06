package com.chikachi.stagelog.core.network

import com.chikachi.stagelog.BuildConfig
import com.chikachi.stagelog.core.model.CloudEventDto
import com.chikachi.stagelog.core.model.EventRecord
import com.chikachi.stagelog.core.model.SeatInfo
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.storage.Storage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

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
}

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
    weather = weather,
    notes = notes.orEmpty(),
    createdAt = createdAt.orEmpty(),
    updatedAt = updatedAt.orEmpty(),
)
