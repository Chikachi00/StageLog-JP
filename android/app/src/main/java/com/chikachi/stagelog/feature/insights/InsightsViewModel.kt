package com.chikachi.stagelog.feature.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chikachi.stagelog.core.model.TicketStatus
import com.chikachi.stagelog.core.repository.EventRepository
import com.chikachi.stagelog.core.repository.TicketRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import javax.inject.Inject

enum class InsightsSubTab {
    OVERVIEW,
    CHARTS,
}

data class RankedBarItem(
    val label: String,
    val count: Int,
)

data class InsightsUiState(
    val activeTab: InsightsSubTab = InsightsSubTab.OVERVIEW,
    val totalLives: Int = 0,
    val unlockedCities: Int = 0,
    val averageTempC: Double? = null,
    val winRatePercent: Int? = null,
    val totalPaidCny: Double = 0.0,
    val heatmapYear: Int = LocalDate.now().year,
    val dailyCounts: Map<LocalDate, Int> = emptyMap(),
    val hottestLabel: String = "暂无天气数据",
    val coldestLabel: String = "暂无天气数据",
    val topArtists: List<RankedBarItem> = emptyList(),
    val topVenues: List<RankedBarItem> = emptyList(),
    val yearlyTrend: List<RankedBarItem> = emptyList(),
)

@HiltViewModel
class InsightsViewModel @Inject constructor(
    eventRepository: EventRepository,
    ticketRepository: TicketRepository,
) : ViewModel() {
    private val activeTab = MutableStateFlow(InsightsSubTab.OVERVIEW)

    val uiState: StateFlow<InsightsUiState> = combine(
        eventRepository.events,
        ticketRepository.tickets,
        activeTab,
    ) { events, tickets, tab ->
        val cities = events.mapNotNull { it.city.takeIf { c -> c.isNotBlank() } }.distinct().size
        val weatherEvents = events.mapNotNull { e -> e.weather?.let { e to it } }
        val avgTemp = weatherEvents.takeIf { it.isNotEmpty() }?.map { it.second.temperature }?.average()
        val hottest = weatherEvents.maxByOrNull { it.second.temperature }
            ?.let { "${"%.1f".format(it.second.temperature)}°C · ${it.first.title}" }
            ?: "暂无天气数据"
        val coldest = weatherEvents.minByOrNull { it.second.temperature }
            ?.let { "${"%.1f".format(it.second.temperature)}°C · ${it.first.title}" }
            ?: "暂无天气数据"

        val decidedTickets = tickets.filter {
            val s = it.statusEnum()
            s.isPositive || s == TicketStatus.LOST
        }
        val winRate = if (decidedTickets.isNotEmpty()) {
            (decidedTickets.count { it.statusEnum().isPositive } * 100) / decidedTickets.size
        } else {
            null
        }
        val paidCny = tickets.filter {
            val s = it.statusEnum()
            s == TicketStatus.PAID || s == TicketStatus.ISSUED || s == TicketStatus.ATTENDED
        }.sumOf { it.effectiveDisplayAmount() }

        val targetYear = events.mapNotNull { it.year().toIntOrNull() }.maxOrNull() ?: LocalDate.now().year
        val dailyCounts = events
            .mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }
            .filter { it.year == targetYear }
            .groupingBy { it }
            .eachCount()

        val topArtists = events
            .groupingBy { it.artist }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(5)
            .map { RankedBarItem(it.key, it.value) }

        val topVenues = events
            .groupingBy { it.venueName }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(5)
            .map { RankedBarItem(it.key, it.value) }

        val yearlyTrend = events
            .map { it.year() }
            .filter { it.length == 4 }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedBy { it.key }
            .map { RankedBarItem(it.key, it.value) }

        InsightsUiState(
            activeTab = tab,
            totalLives = events.size,
            unlockedCities = cities,
            averageTempC = avgTemp,
            winRatePercent = winRate,
            totalPaidCny = paidCny,
            heatmapYear = targetYear,
            dailyCounts = dailyCounts,
            hottestLabel = hottest,
            coldestLabel = coldest,
            topArtists = topArtists,
            topVenues = topVenues,
            yearlyTrend = yearlyTrend,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = InsightsUiState(),
    )

    fun onTabSelected(tab: InsightsSubTab) {
        activeTab.value = tab
    }
}
