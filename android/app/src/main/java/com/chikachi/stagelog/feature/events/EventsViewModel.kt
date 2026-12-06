package com.chikachi.stagelog.feature.events

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chikachi.stagelog.core.model.EventRecord
import com.chikachi.stagelog.core.repository.EventRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

enum class EventsDisplayMode {
    CARDS,
    WALL,
}

data class EventsUiState(
    val allEvents: List<EventRecord> = emptyList(),
    val filteredEvents: List<EventRecord> = emptyList(),
    val years: List<String> = emptyList(),
    val selectedYear: String = "all",
    val searchQuery: String = "",
    val displayMode: EventsDisplayMode = EventsDisplayMode.CARDS,
    val totalCount: Int = 0,
    val thisYearCount: Int = 0,
    val uniqueVenueCount: Int = 0,
    val statusMessage: String? = null,
)

@HiltViewModel
class EventsViewModel @Inject constructor(
    private val repository: EventRepository,
) : ViewModel() {
    private val selectedYear = MutableStateFlow("all")
    private val searchQuery = MutableStateFlow("")
    private val displayMode = MutableStateFlow(EventsDisplayMode.CARDS)
    private val statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<EventsUiState> = combine(
        repository.events,
        selectedYear,
        searchQuery,
        displayMode,
        statusMessage,
    ) { events, year, query, mode, message ->
        val years = events.map { it.year() }.filter { it.length == 4 }.distinct().sortedDescending()
        val currentYear = LocalDate.now().year.toString()
        val trimmedQuery = query.trim().lowercase()

        val filtered = events.filter { event ->
            val matchesYear = year == "all" || event.year() == year
            val matchesQuery = trimmedQuery.isEmpty() ||
                event.title.lowercase().contains(trimmedQuery) ||
                event.artist.lowercase().contains(trimmedQuery) ||
                event.venueName.lowercase().contains(trimmedQuery) ||
                event.city.lowercase().contains(trimmedQuery)
            matchesYear && matchesQuery
        }

        EventsUiState(
            allEvents = events,
            filteredEvents = filtered,
            years = years,
            selectedYear = year,
            searchQuery = query,
            displayMode = mode,
            totalCount = events.size,
            thisYearCount = events.count { it.year() == currentYear },
            uniqueVenueCount = events.map { it.venueId.ifBlank { it.venueName } }.distinct().size,
            statusMessage = message,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = EventsUiState(),
    )

    fun onYearSelected(year: String) {
        selectedYear.value = year
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onDisplayModeChange(mode: EventsDisplayMode) {
        displayMode.value = mode
    }

    fun onLoadSampleData() {
        viewModelScope.launch {
            repository.loadSampleEvents()
            statusMessage.value = "已载入 3 条示例参战记录"
        }
    }

    fun onDeleteEvent(id: String) {
        viewModelScope.launch {
            repository.deleteEvent(id)
            statusMessage.value = "已删除参战记录"
        }
    }

    fun onFetchWeather(event: EventRecord) {
        viewModelScope.launch {
            statusMessage.value = "正在获取历史天气..."
            val result = repository.fetchAndAttachWeather(event)
            statusMessage.value = result.fold(
                onSuccess = { "已更新天气：${it.weather?.summaryLabel().orEmpty()}" },
                onFailure = { "天气获取失败：${it.message ?: "请检查网络或场馆坐标"}" },
            )
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }
}
