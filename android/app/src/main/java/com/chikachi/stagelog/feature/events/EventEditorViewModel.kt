package com.chikachi.stagelog.feature.events

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chikachi.stagelog.core.data.BuiltInVenueStore
import com.chikachi.stagelog.core.model.BuiltInVenue
import com.chikachi.stagelog.core.model.EventRecord
import com.chikachi.stagelog.core.model.SeatInfo
import com.chikachi.stagelog.core.network.OnlineVenueResult
import com.chikachi.stagelog.core.network.PhotonPlaceSearchClient
import com.chikachi.stagelog.core.repository.EventRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class EventEditorUiState(
    val editingId: String? = null,
    val title: String = "",
    val artist: String = "",
    val date: String = LocalDate.now().toString(),
    val doorsOpenTime: String = "",
    val startTime: String = "18:00",
    val venueId: String = "",
    val venueName: String = "",
    val city: String = "",
    val country: String = "Japan",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val ticketType: String = "",
    val seatGate: String = "",
    val seatLevel: String = "",
    val seatBlock: String = "",
    val seatRow: String = "",
    val seatNumber: String = "",
    val notes: String = "",
    val imageUrl: String = "",
    val venueQuery: String = "",
    val matchingVenues: List<BuiltInVenue> = emptyList(),
    val onlineVenues: List<OnlineVenueResult> = emptyList(),
    val isSearchingOnline: Boolean = false,
    val onlineSearchError: String? = null,
    val errorMessage: String? = null,
    val isSaving: Boolean = false,
)

@HiltViewModel
class EventEditorViewModel @Inject constructor(
    private val repository: EventRepository,
    private val venueStore: BuiltInVenueStore,
    private val onlineSearchClient: PhotonPlaceSearchClient,
) : ViewModel() {
    private var onlineSearchJob: Job? = null
    private val _uiState = MutableStateFlow(
        EventEditorUiState(matchingVenues = venueStore.getAll()),
    )
    val uiState: StateFlow<EventEditorUiState> = _uiState.asStateFlow()

    fun startNew() {
        _uiState.value = EventEditorUiState(matchingVenues = venueStore.getAll())
    }

    fun startEditing(event: EventRecord) {
        _uiState.value = EventEditorUiState(
            editingId = event.id,
            title = event.title,
            artist = event.artist,
            date = event.date,
            doorsOpenTime = event.doorsOpenTime,
            startTime = event.startTime,
            venueId = event.venueId,
            venueName = event.venueName,
            city = event.city,
            country = event.country,
            latitude = event.latitude,
            longitude = event.longitude,
            ticketType = event.ticketType,
            seatGate = event.seat.gate,
            seatLevel = event.seat.level,
            seatBlock = event.seat.block,
            seatRow = event.seat.row,
            seatNumber = event.seat.number,
            notes = event.notes,
            imageUrl = event.imageUrl.orEmpty(),
            matchingVenues = venueStore.getAll(),
        )
    }

    fun startDuplicate(event: EventRecord) {
        _uiState.value = EventEditorUiState(
            editingId = null,
            title = event.title,
            artist = event.artist,
            date = event.date,
            doorsOpenTime = event.doorsOpenTime,
            startTime = event.startTime,
            venueId = event.venueId,
            venueName = event.venueName,
            city = event.city,
            country = event.country,
            latitude = event.latitude,
            longitude = event.longitude,
            ticketType = event.ticketType,
            seatGate = event.seat.gate,
            seatLevel = event.seat.level,
            seatBlock = event.seat.block,
            seatRow = event.seat.row,
            seatNumber = event.seat.number,
            notes = event.notes,
            imageUrl = event.imageUrl.orEmpty(),
            matchingVenues = venueStore.getAll(),
        )
    }

    fun updateField(transform: (EventEditorUiState) -> EventEditorUiState) {
        _uiState.update { transform(it).copy(errorMessage = null) }
    }

    fun onVenueQueryChange(query: String) {
        _uiState.update {
            it.copy(
                venueQuery = query,
                matchingVenues = venueStore.search(query),
                onlineSearchError = null,
            )
        }

        onlineSearchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _uiState.update { it.copy(onlineVenues = emptyList(), isSearchingOnline = false) }
            return
        }

        onlineSearchJob = viewModelScope.launch {
            delay(400)
            _uiState.update { it.copy(isSearchingOnline = true, onlineSearchError = null) }
            val result = onlineSearchClient.searchVenues(trimmed)
            result.fold(
                onSuccess = { places ->
                    _uiState.update {
                        it.copy(onlineVenues = places, isSearchingOnline = false)
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSearchingOnline = false,
                            onlineSearchError = err.message ?: "在线地图搜索暂不可用",
                        )
                    }
                },
            )
        }
    }

    fun selectBuiltInVenue(venue: BuiltInVenue) {
        onlineSearchJob?.cancel()
        _uiState.update {
            it.copy(
                venueId = venue.id,
                venueName = venue.displayName(),
                city = venue.city,
                country = venue.country,
                latitude = venue.latitude,
                longitude = venue.longitude,
                venueQuery = "",
                matchingVenues = venueStore.getAll(),
                onlineVenues = emptyList(),
                isSearchingOnline = false,
                errorMessage = null,
            )
        }
    }

    fun selectOnlineVenue(place: OnlineVenueResult) {
        onlineSearchJob?.cancel()
        _uiState.update {
            it.copy(
                venueId = place.id,
                venueName = place.name,
                city = place.city,
                country = place.country,
                latitude = place.latitude,
                longitude = place.longitude,
                venueQuery = "",
                matchingVenues = venueStore.getAll(),
                onlineVenues = emptyList(),
                isSearchingOnline = false,
                errorMessage = null,
            )
        }
    }

    fun save(onSaved: () -> Unit) {
        val current = _uiState.value
        if (current.title.isBlank()) {
            _uiState.update { it.copy(errorMessage = "请填写演出标题") }
            return
        }
        if (current.artist.isBlank()) {
            _uiState.update { it.copy(errorMessage = "请填写艺人或团体名称") }
            return
        }
        if (current.venueName.isBlank()) {
            _uiState.update { it.copy(errorMessage = "请选择或填写会场名称") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            val existing = current.editingId?.let { repository.getById(it) }
            val record = EventRecord(
                id = current.editingId.orEmpty(),
                title = current.title.trim(),
                artist = current.artist.trim(),
                date = current.date.trim(),
                doorsOpenTime = current.doorsOpenTime.trim(),
                startTime = current.startTime.trim(),
                venueId = current.venueId.ifBlank { "custom:${current.venueName.trim()}" },
                venueName = current.venueName.trim(),
                city = current.city.trim(),
                country = current.country.trim().ifBlank { "Japan" },
                latitude = current.latitude,
                longitude = current.longitude,
                ticketType = current.ticketType.trim(),
                seat = SeatInfo(
                    gate = current.seatGate.trim(),
                    level = current.seatLevel.trim(),
                    block = current.seatBlock.trim(),
                    row = current.seatRow.trim(),
                    number = current.seatNumber.trim(),
                ),
                weather = existing?.weather,
                imageUrl = current.imageUrl.trim().ifBlank { null },
                imagePath = existing?.imagePath,
                notes = current.notes.trim(),
                createdAt = existing?.createdAt.orEmpty(),
                updatedAt = existing?.updatedAt.orEmpty(),
            )
            repository.saveEvent(record)
            _uiState.update { it.copy(isSaving = false) }
            onSaved()
        }
    }
}
