package com.chikachi.stagelog.feature.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chikachi.stagelog.core.data.BuiltInVenueStore
import com.chikachi.stagelog.core.model.EventRecord
import com.chikachi.stagelog.core.model.TicketApplication
import com.chikachi.stagelog.core.network.ImportedEventDraft
import com.chikachi.stagelog.core.network.JapanEventUrlParser
import com.chikachi.stagelog.core.network.PhotonPlaceSearchClient
import com.chikachi.stagelog.core.repository.EventRepository
import com.chikachi.stagelog.core.repository.TicketRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import javax.inject.Inject

data class CalendarTicketMilestone(
    val id: String,
    val date: LocalDate,
    val kindLabel: String, // "开奖日" or "付款截止"
    val eventTitle: String,
    val detail: String,
    val ticket: TicketApplication,
)

data class CalendarDayMarkers(
    val hasAttended: Boolean = false,
    val hasUpcoming: Boolean = false,
    val hasTicketMilestone: Boolean = false,
)

data class CalendarUiState(
    val displayedMonth: YearMonth = YearMonth.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    val today: LocalDate = LocalDate.now(),
    val dayMarkers: Map<LocalDate, CalendarDayMarkers> = emptyMap(),
    val selectedDateEvents: List<EventRecord> = emptyList(),
    val selectedDateMilestones: List<CalendarTicketMilestone> = emptyList(),
    val upcomingEvents: List<Pair<EventRecord, Long>> = emptyList(),
    val monthEventCount: Int = 0,
    val isImportingUrl: Boolean = false,
    val importError: String? = null,
)

@HiltViewModel
class CalendarViewModel @Inject constructor(
    eventRepository: EventRepository,
    ticketRepository: TicketRepository,
    private val urlParser: JapanEventUrlParser,
    private val venueStore: BuiltInVenueStore,
    private val onlineSearchClient: PhotonPlaceSearchClient,
) : ViewModel() {
    private val displayedMonth = MutableStateFlow(YearMonth.now())
    private val selectedDate = MutableStateFlow(LocalDate.now())
    private val isImportingUrl = MutableStateFlow(false)
    private val importError = MutableStateFlow<String?>(null)

    val uiState: StateFlow<CalendarUiState> = combine(
        eventRepository.events,
        ticketRepository.tickets,
        displayedMonth,
        selectedDate,
        combine(isImportingUrl, importError) { importing, err -> importing to err },
    ) { events, tickets, month, selected, (importing, err) ->
        val today = LocalDate.now()
        val eventsByDate = mutableMapOf<LocalDate, MutableList<EventRecord>>()
        val upcomingList = mutableListOf<Pair<EventRecord, Long>>()

        events.forEach { event ->
            val parsed = runCatching { LocalDate.parse(event.date) }.getOrNull() ?: return@forEach
            eventsByDate.getOrPut(parsed) { mutableListOf() }.add(event)
            val daysLeft = ChronoUnit.DAYS.between(today, parsed)
            if (daysLeft >= 0) {
                upcomingList.add(event to daysLeft)
            }
        }

        val milestonesByDate = mutableMapOf<LocalDate, MutableList<CalendarTicketMilestone>>()
        tickets.forEach { ticket ->
            runCatching { LocalDate.parse(ticket.resultDate) }.getOrNull()?.let { d ->
                milestonesByDate.getOrPut(d) { mutableListOf() }.add(
                    CalendarTicketMilestone(
                        id = "res_${ticket.id}",
                        date = d,
                        kindLabel = "开奖日",
                        eventTitle = ticket.eventTitle,
                        detail = "${ticket.platformEnum().label} · ${ticket.roundName.ifBlank { ticket.roundTypeEnum().label }}",
                        ticket = ticket,
                    ),
                )
            }
            runCatching { LocalDate.parse(ticket.paymentDeadline) }.getOrNull()?.let { d ->
                milestonesByDate.getOrPut(d) { mutableListOf() }.add(
                    CalendarTicketMilestone(
                        id = "pay_${ticket.id}",
                        date = d,
                        kindLabel = "付款截止",
                        eventTitle = ticket.eventTitle,
                        detail = "${ticket.platformEnum().label} · ${ticket.roundName.ifBlank { ticket.roundTypeEnum().label }}",
                        ticket = ticket,
                    ),
                )
            }
        }

        val allDates = (eventsByDate.keys + milestonesByDate.keys)
        val markers = allDates.associateWith { date ->
            val dayEvents = eventsByDate[date].orEmpty()
            CalendarDayMarkers(
                hasAttended = dayEvents.any { !date.isAfter(today) },
                hasUpcoming = dayEvents.any { date.isAfter(today) },
                hasTicketMilestone = milestonesByDate[date].orEmpty().isNotEmpty(),
            )
        }

        val monthCount = eventsByDate.entries
            .filter { YearMonth.from(it.key) == month }
            .sumOf { it.value.size }

        CalendarUiState(
            displayedMonth = month,
            selectedDate = selected,
            today = today,
            dayMarkers = markers,
            selectedDateEvents = eventsByDate[selected].orEmpty(),
            selectedDateMilestones = milestonesByDate[selected].orEmpty(),
            upcomingEvents = upcomingList.sortedBy { it.second }.take(5),
            monthEventCount = monthCount,
            isImportingUrl = importing,
            importError = err,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CalendarUiState(),
    )

    fun previousMonth() {
        displayedMonth.value = displayedMonth.value.minusMonths(1)
    }

    fun nextMonth() {
        displayedMonth.value = displayedMonth.value.plusMonths(1)
    }

    fun jumpToToday() {
        val today = LocalDate.now()
        displayedMonth.value = YearMonth.from(today)
        selectedDate.value = today
    }

    fun selectDate(date: LocalDate) {
        selectedDate.value = date
        displayedMonth.value = YearMonth.from(date)
    }

    fun clearImportError() {
        importError.value = null
    }

    fun importFromUrl(
        rawUrl: String,
        onImported: (ImportedEventDraft, String, Double?, Double?) -> Unit,
    ) {
        viewModelScope.launch {
            isImportingUrl.value = true
            importError.value = null
            val parsed = urlParser.importFromUrl(rawUrl)
            parsed.fold(
                onSuccess = { draft ->
                    var matchedVenueId = draft.venueId
                    var lat: Double? = draft.latitude
                    var lon: Double? = draft.longitude
                    var city = draft.city
                    var finalVenueName = draft.venueName

                    if (draft.venueName.isNotBlank()) {
                        val builtIn = venueStore.search(draft.venueName).firstOrNull()
                        if (builtIn != null) {
                            matchedVenueId = builtIn.id
                            finalVenueName = builtIn.displayName()
                            lat = builtIn.latitude
                            lon = builtIn.longitude
                            if (city.isBlank()) city = builtIn.city
                        } else if (lat == null || lon == null) {
                            val online = onlineSearchClient.searchVenues(draft.venueName, limit = 1)
                                .getOrNull()?.firstOrNull()
                            if (online != null) {
                                matchedVenueId = online.id
                                finalVenueName = online.name
                                lat = online.latitude
                                lon = online.longitude
                                if (city.isBlank()) city = online.city
                            }
                        }
                    }

                    isImportingUrl.value = false
                    onImported(draft.copy(venueName = finalVenueName, city = city), matchedVenueId, lat, lon)
                },
                onFailure = { err ->
                    isImportingUrl.value = false
                    importError.value = err.message ?: "解析活动链接失败，请检查网址或网络"
                },
            )
        }
    }
}
