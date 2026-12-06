package com.chikachi.stagelog.feature.tickets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chikachi.stagelog.core.model.TicketApplication
import com.chikachi.stagelog.core.model.TicketPlatform
import com.chikachi.stagelog.core.model.TicketRoundType
import com.chikachi.stagelog.core.model.TicketShowGroup
import com.chikachi.stagelog.core.model.TicketStatus
import com.chikachi.stagelog.core.repository.TicketRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TicketsUiState(
    val allTickets: List<TicketApplication> = emptyList(),
    val groups: List<TicketShowGroup> = emptyList(),
    val selectedStatus: String = "all",
    val totalRounds: Int = 0,
    val wonOrPaidCount: Int = 0,
    val totalPaidCny: Double = 0.0,
    val statusMessage: String? = null,
)

data class TicketEditorUiState(
    val editingId: String? = null,
    val ticketGroupKey: String = "",
    val eventTitle: String = "",
    val artist: String = "",
    val venueName: String = "",
    val city: String = "",
    val eventDate: String = "",
    val platform: TicketPlatform = TicketPlatform.EPLUS,
    val roundName: String = "",
    val roundType: TicketRoundType = TicketRoundType.FC,
    val status: TicketStatus = TicketStatus.WAITING_RESULT,
    val resultDate: String = "",
    val paymentDeadline: String = "",
    val appliedQuantity: String = "1",
    val wonQuantity: String = "0",
    val paidQuantity: String = "0",
    val currency: String = "JPY",
    val amountOriginal: String = "",
    val exchangeRate: String = "0.048",
    val companionName: String = "",
    val memo: String = "",
    val errorMessage: String? = null,
    val isSaving: Boolean = false,
) {
    fun previewCnyAmount(): Double {
        val orig = amountOriginal.toDoubleOrNull() ?: 0.0
        val rate = exchangeRate.toDoubleOrNull() ?: 0.048
        return orig * rate
    }
}

@HiltViewModel
class TicketsViewModel @Inject constructor(
    private val repository: TicketRepository,
) : ViewModel() {
    private val selectedStatus = MutableStateFlow("all")
    private val statusMessage = MutableStateFlow<String?>(null)

    private val _editorState = MutableStateFlow(TicketEditorUiState())
    val editorState: StateFlow<TicketEditorUiState> = _editorState.asStateFlow()

    val uiState: StateFlow<TicketsUiState> = combine(
        repository.tickets,
        selectedStatus,
        statusMessage,
    ) { tickets, statusFilter, msg ->
        val filtered = if (statusFilter == "all") {
            tickets
        } else {
            tickets.filter { it.status == statusFilter }
        }

        val groups = filtered
            .groupBy { it.ticketGroupKey.ifBlank { "${it.eventTitle}_${it.eventDate}" } }
            .map { (key, rounds) ->
                val lead = rounds.first()
                TicketShowGroup(
                    groupKey = key,
                    eventTitle = lead.eventTitle,
                    artist = lead.artist,
                    venueName = lead.venueName,
                    eventDate = lead.eventDate,
                    rounds = rounds,
                )
            }
            .sortedByDescending { it.eventDate }

        val paidTotal = tickets.filter {
            val s = it.statusEnum()
            s == TicketStatus.PAID || s == TicketStatus.ISSUED || s == TicketStatus.ATTENDED
        }.sumOf { it.effectiveDisplayAmount() }

        TicketsUiState(
            allTickets = tickets,
            groups = groups,
            selectedStatus = statusFilter,
            totalRounds = tickets.size,
            wonOrPaidCount = tickets.count { it.statusEnum().isPositive },
            totalPaidCny = paidTotal,
            statusMessage = msg,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TicketsUiState(),
    )

    fun onStatusFilterSelected(status: String) {
        selectedStatus.value = status
    }

    fun onLoadSampleTickets() {
        viewModelScope.launch {
            repository.loadSampleTickets()
            statusMessage.value = "已载入示例抽选记录，并自动排期截止日提醒"
        }
    }

    fun onDeleteTicket(id: String) {
        viewModelScope.launch {
            repository.deleteTicket(id)
            statusMessage.value = "已删除该抽选轮次"
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }

    fun startNewTicket() {
        _editorState.value = TicketEditorUiState()
    }

    fun startAddRound(group: TicketShowGroup) {
        _editorState.value = TicketEditorUiState(
            ticketGroupKey = group.groupKey,
            eventTitle = group.eventTitle,
            artist = group.artist,
            venueName = group.venueName,
            eventDate = group.eventDate,
            roundType = TicketRoundType.SECOND_LOTTERY,
            status = TicketStatus.WAITING_RESULT,
        )
    }

    fun startEditing(ticket: TicketApplication) {
        _editorState.value = TicketEditorUiState(
            editingId = ticket.id,
            ticketGroupKey = ticket.ticketGroupKey,
            eventTitle = ticket.eventTitle,
            artist = ticket.artist,
            venueName = ticket.venueName,
            city = ticket.city,
            eventDate = ticket.eventDate,
            platform = ticket.platformEnum(),
            roundName = ticket.roundName,
            roundType = ticket.roundTypeEnum(),
            status = ticket.statusEnum(),
            resultDate = ticket.resultDate,
            paymentDeadline = ticket.paymentDeadline,
            appliedQuantity = ticket.appliedQuantity.toString(),
            wonQuantity = ticket.wonQuantity.toString(),
            paidQuantity = ticket.paidQuantity.toString(),
            currency = ticket.currency.ifBlank { "JPY" },
            amountOriginal = if (ticket.amountOriginal > 0.0) ticket.amountOriginal.toString() else "",
            exchangeRate = ticket.exchangeRateToDisplay.toString(),
            companionName = ticket.companionName,
            memo = ticket.memo,
        )
    }

    fun updateEditor(transform: (TicketEditorUiState) -> TicketEditorUiState) {
        _editorState.update { transform(it).copy(errorMessage = null) }
    }

    fun saveEditor(onSaved: () -> Unit) {
        val s = _editorState.value
        if (s.eventTitle.isBlank()) {
            _editorState.update { it.copy(errorMessage = "请填写公演名称") }
            return
        }
        if (s.artist.isBlank()) {
            _editorState.update { it.copy(errorMessage = "请填写艺人名称") }
            return
        }

        viewModelScope.launch {
            _editorState.update { it.copy(isSaving = true) }
            val orig = s.amountOriginal.toDoubleOrNull() ?: 0.0
            val rate = s.exchangeRate.toDoubleOrNull() ?: 0.048
            val ticket = TicketApplication(
                id = s.editingId.orEmpty(),
                ticketGroupKey = s.ticketGroupKey,
                eventTitle = s.eventTitle.trim(),
                artist = s.artist.trim(),
                venueName = s.venueName.trim(),
                city = s.city.trim(),
                eventDate = s.eventDate.trim(),
                platform = s.platform.id,
                roundName = s.roundName.trim(),
                roundType = s.roundType.id,
                status = s.status.id,
                resultDate = s.resultDate.trim(),
                paymentDeadline = s.paymentDeadline.trim(),
                appliedQuantity = s.appliedQuantity.toIntOrNull() ?: 1,
                wonQuantity = s.wonQuantity.toIntOrNull() ?: 0,
                paidQuantity = s.paidQuantity.toIntOrNull() ?: 0,
                currency = s.currency.trim().ifBlank { "JPY" },
                displayCurrency = "CNY",
                amountOriginal = orig,
                exchangeRateToDisplay = rate,
                amountDisplay = orig * rate,
                companionName = s.companionName.trim(),
                memo = s.memo.trim(),
            )
            repository.saveTicket(ticket)
            _editorState.update { it.copy(isSaving = false) }
            statusMessage.value = "已保存抽选轮次并更新截止日提醒"
            onSaved()
        }
    }
}
