package com.chikachi.stagelog.feature.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chikachi.stagelog.core.data.BuiltInVenueStore
import com.chikachi.stagelog.core.data.PreferencesStore
import com.chikachi.stagelog.core.model.BuiltInVenue
import com.chikachi.stagelog.core.network.OnlineVenueResult
import com.chikachi.stagelog.core.network.PhotonPlaceSearchClient
import com.chikachi.stagelog.core.network.SupabaseService
import com.chikachi.stagelog.core.repository.EventRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ExploreSubTab {
    FOOTPRINT,
    JAPAN_47,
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
    val prefectureCode: String? = null,
    val latestDate: String = "",
    val customIcon: String? = null,
)

data class ExploreUiState(
    val activeTab: ExploreSubTab = ExploreSubTab.FOOTPRINT,
    val pins: List<FootprintPin> = emptyList(),
    val routePins: List<FootprintPin> = emptyList(),
    val prefectureCounts: Map<String, Int> = emptyMap(),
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
    private val eventRepository: EventRepository,
    private val venueStore: BuiltInVenueStore,
    private val onlineSearchClient: PhotonPlaceSearchClient,
    private val preferencesStore: PreferencesStore,
    private val supabaseService: SupabaseService,
) : ViewModel() {
    private val activeTab = MutableStateFlow(ExploreSubTab.FOOTPRINT)
    private val searchQuery = MutableStateFlow("")
    private val onlineVenues = MutableStateFlow<List<OnlineVenueResult>>(emptyList())
    private val isSearchingOnline = MutableStateFlow(false)
    private var searchJob: Job? = null

    private data class SearchBundle(
        val query: String,
        val online: List<OnlineVenueResult>,
        val searching: Boolean,
    )

    val uiState: StateFlow<ExploreUiState> = combine(
        eventRepository.events,
        activeTab,
        preferencesStore.venueIcons,
        combine(searchQuery, onlineVenues, isSearchingOnline) { q, o, s -> SearchBundle(q, o, s) },
    ) { events, tab, venueIcons, search ->
        val query = search.query
        val online = search.online
        val searching = search.searching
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
                val builtIn = venueStore.findById(lead.first.venueId)
                val prefCode = JapanPrefectureCatalog.resolvePrefectureCode(
                    city = lead.first.city,
                    prefecture = builtIn?.prefecture,
                    country = lead.first.country,
                    lat = lead.second,
                    lon = lead.third,
                )
                FootprintPin(
                    venueId = key,
                    venueName = builtIn?.displayName() ?: lead.first.venueName,
                    city = lead.first.city,
                    country = lead.first.country,
                    latitude = lead.second,
                    longitude = lead.third,
                    visitCount = list.size,
                    prefectureCode = prefCode,
                    latestDate = list.maxOfOrNull { it.first.date }.orEmpty(),
                    customIcon = venueIcons[key],
                )
            }
            .sortedByDescending { it.visitCount }

        val pinByKey = pins.associateBy { it.venueId }
        val routePins = mappable
            .sortedBy { it.first.date }
            .mapNotNull { pinByKey[it.first.venueId.ifBlank { it.first.venueName }] }
            .fold(mutableListOf<FootprintPin>()) { acc, pin ->
                if (acc.lastOrNull()?.venueId != pin.venueId) acc.add(pin)
                acc
            }

        val prefCounts = mutableMapOf<String, Int>()
        mappable.forEach { (event, lat, lon) ->
            val builtIn = venueStore.findById(event.venueId)
            val code = JapanPrefectureCatalog.resolvePrefectureCode(
                city = event.city,
                prefecture = builtIn?.prefecture,
                country = event.country,
                lat = lat,
                lon = lon,
            )
            if (code != null) {
                prefCounts[code] = (prefCounts[code] ?: 0) + 1
            }
        }

        val cities = mappable.mapNotNull { it.first.city.takeIf { c -> c.isNotBlank() } }.distinct()
        val visitCounts = events.groupingBy { it.venueId.ifBlank { it.venueName } }.eachCount()

        ExploreUiState(
            activeTab = tab,
            pins = pins,
            routePins = routePins,
            prefectureCounts = prefCounts,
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

    fun setVenueIcon(venueId: String, icon: String?) {
        viewModelScope.launch {
            preferencesStore.setVenueIcon(venueId, icon)
            if (supabaseService.currentUserId() != null) {
                val latest = preferencesStore.venueIcons.first()
                supabaseService.updateCloudUserMetadata(venueIcons = latest)
            }
        }
    }

    fun calibrateVenueCoordinates(
        pin: FootprintPin,
        onResult: (FootprintPin?, String) -> Unit,
    ) {
        viewModelScope.launch {
            val query = "${pin.venueName} ${pin.city}".trim()
            val results = onlineSearchClient.searchVenues(query, limit = 3).getOrDefault(emptyList())
            val best = results.firstOrNull()
            if (best == null) {
                onResult(null, "未找到更精准的 Google Maps 坐标")
                return@launch
            }
            eventRepository.updateVenueCoordinates(pin.venueId, best.latitude, best.longitude)
            onResult(
                pin.copy(latitude = best.latitude, longitude = best.longitude),
                "已用 Google Maps 校准「${pin.venueName}」精准坐标",
            )
        }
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
