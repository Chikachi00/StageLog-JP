package com.chikachi.stagelog.feature.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chikachi.stagelog.core.data.BuiltInVenueStore
import com.chikachi.stagelog.core.model.BuiltInVenue
import com.chikachi.stagelog.core.network.OnlineVenueResult
import com.chikachi.stagelog.core.network.PhotonPlaceSearchClient
import com.chikachi.stagelog.core.repository.EventRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ExploreSubTab {
    FOOTPRINT,
    VENUES,
}

data class FootprintPin(
    val venueId: String,
    val venueName: String,
    val city: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
    val visitCount: Int,
)

data class ExploreUiState(
    val activeTab: ExploreSubTab = ExploreSubTab.FOOTPRINT,
    val pins: List<FootprintPin> = emptyList(),
    val unlockedCities: List<String> = emptyList(),
    val mappedEventCount: Int = 0,
    val searchQuery: String = "",
    val builtInVenues: List<BuiltInVenue> = emptyList(),
    val onlineVenues: List<OnlineVenueResult> = emptyList(),
    val isSearchingOnline: Boolean = false,
    val visitCountByVenue: Map<String, Int> = emptyMap(),
)

@HiltViewModel
class ExploreViewModel @Inject constructor(
    eventRepository: EventRepository,
    private val venueStore: BuiltInVenueStore,
    private val onlineSearchClient: PhotonPlaceSearchClient,
) : ViewModel() {
    private val activeTab = MutableStateFlow(ExploreSubTab.FOOTPRINT)
    private val searchQuery = MutableStateFlow("")
    private val onlineVenues = MutableStateFlow<List<OnlineVenueResult>>(emptyList())
    private val isSearchingOnline = MutableStateFlow(false)
    private var searchJob: Job? = null

    val uiState: StateFlow<ExploreUiState> = combine(
        eventRepository.events,
        activeTab,
        searchQuery,
        onlineVenues,
        isSearchingOnline,
    ) { events, tab, query, online, searching ->
        val mappable = events.mapNotNull { event ->
            val builtIn = venueStore.findById(event.venueId)
            val lat = event.latitude ?: builtIn?.latitude
            val lon = event.longitude ?: builtIn?.longitude
            if (lat != null && lon != null) Triple(event, lat, lon) else null
        }

        val pins = mappable
            .groupBy { it.first.venueId.ifBlank { it.first.venueName } }
            .map { (key, list) ->
                val lead = list.first()
                FootprintPin(
                    venueId = key,
                    venueName = lead.first.venueName,
                    city = lead.first.city,
                    country = lead.first.country,
                    latitude = lead.second,
                    longitude = lead.third,
                    visitCount = list.size,
                )
            }
            .sortedByDescending { it.visitCount }

        val cities = mappable.mapNotNull { it.first.city.takeIf { c -> c.isNotBlank() } }.distinct()
        val visitCounts = events.groupingBy { it.venueId.ifBlank { it.venueName } }.eachCount()

        ExploreUiState(
            activeTab = tab,
            pins = pins,
            unlockedCities = cities,
            mappedEventCount = mappable.size,
            searchQuery = query,
            builtInVenues = venueStore.search(query),
            onlineVenues = online,
            isSearchingOnline = searching,
            visitCountByVenue = visitCounts,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ExploreUiState(builtInVenues = venueStore.getAll()),
    )

    fun onTabSelected(tab: ExploreSubTab) {
        activeTab.value = tab
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            onlineVenues.value = emptyList()
            isSearchingOnline.value = false
            return
        }
        searchJob = viewModelScope.launch {
            delay(400)
            isSearchingOnline.value = true
            onlineVenues.value = onlineSearchClient.searchVenues(trimmed).getOrDefault(emptyList())
            isSearchingOnline.value = false
        }
    }
}
