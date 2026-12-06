package com.chikachi.stagelog.feature.tickets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.chikachi.stagelog.core.designsystem.LocalStageLogColors
import com.chikachi.stagelog.core.designsystem.StageLogTheme
import com.chikachi.stagelog.core.designsystem.StageLogThemeMode
import com.chikachi.stagelog.core.model.SampleTickets
import com.chikachi.stagelog.core.model.TicketApplication
import com.chikachi.stagelog.core.model.TicketShowGroup
import com.chikachi.stagelog.core.model.TicketStatus

@Composable
fun TicketsScreen(
    state: TicketsUiState,
    onStatusSelected: (String) -> Unit,
    onAddTicket: () -> Unit,
    onAddRound: (TicketShowGroup) -> Unit,
    onEditTicket: (TicketApplication) -> Unit,
    onDeleteTicket: (String) -> Unit,
    onConvertToEvent: (TicketApplication) -> Unit,
    onLoadSampleTickets: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalStageLogColors.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header Summary Card
        item(key = "header") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.line),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "TICKET LOTTERY V2",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accent,
                            )
                            Text(
                                text = "多轮抽选与截止日提醒",
                                style = MaterialTheme.typography.headlineSmall,
                                color = colors.ink,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = colors.accentSoft,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsActive,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "自动提醒",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accent,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TicketMetricTile("申请轮次", state.totalRounds.toString(), Modifier.weight(1f))
                        TicketMetricTile("中选/已获", state.wonOrPaidCount.toString(), Modifier.weight(1f))
                        TicketMetricTile(
                            "实付 CNY",
                            "¥${state.totalPaidCny.toInt()}",
                            Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Status Filter Chips
        item(key = "status-filters") {
            val filters = listOf(
                "all" to "全部",
                TicketStatus.WAITING_RESULT.id to "待开奖",
                TicketStatus.WON.id to "中选待付款",
                TicketStatus.PAID.id to "已付款",
                TicketStatus.LOST.id to "落选",
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                filters.forEach { (id, label) ->
                    FilterChip(
                        selected = state.selectedStatus == id,
                        onClick = { onStatusSelected(id) },
                        label = { Text(label) },
                    )
                }
            }
        }

        if (state.groups.isEmpty()) {
            item(key = "empty") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.line),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = if (state.allTickets.isEmpty()) "还没有票务抽选记录" else "该状态下暂无记录",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.ink,
                        )
                        Text(
                            text = "同一场公演可按轮次分组追踪，保存付款截止日后将自动排期系统提醒。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.muted,
                        )
                        if (state.allTickets.isEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = onAddTicket,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.accent,
                                        contentColor = colors.accentInk,
                                    ),
                                ) {
                                    Text("新增抽选")
                                }
                                OutlinedButton(onClick = onLoadSampleTickets) {
                                    Icon(
                                        imageVector = Icons.Outlined.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("加载示例")
                                }
                            }
                        }
                    }
                }
            }
        } else {
            items(state.groups, key = { it.groupKey }) { group ->
                TicketGroupCard(
                    group = group,
                    onAddRound = { onAddRound(group) },
                    onEditTicket = onEditTicket,
                    onDeleteTicket = onDeleteTicket,
                    onConvertToEvent = onConvertToEvent,
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

@Composable
private fun TicketGroupCard(
    group: TicketShowGroup,
    onAddRound: () -> Unit,
    onEditTicket: (TicketApplication) -> Unit,
    onDeleteTicket: (String) -> Unit,
    onConvertToEvent: (TicketApplication) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalStageLogColors.current

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.line),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(if (group.hasWonOrPaid) colors.accent else colors.line),
            )
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = group.eventTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.ink,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = listOf(group.artist, group.venueName, group.eventDate)
                                .filter { it.isNotBlank() }
                                .joinToString(" · "),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(onClick = onAddRound) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Text("加一轮")
                    }
                }

                group.rounds.forEachIndexed { idx, round ->
                    if (idx > 0) {
                        HorizontalDivider(color = colors.line)
                    }
                    TicketRoundRow(
                        ticket = round,
                        onEdit = { onEditTicket(round) },
                        onDelete = { onDeleteTicket(round.id) },
                        onConvertToEvent = { onConvertToEvent(round) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TicketRoundRow(
    ticket: TicketApplication,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onConvertToEvent: () -> Unit,
) {
    val colors = LocalStageLogColors.current
    val status = ticket.statusEnum()
    val badgeBg = when (status) {
        TicketStatus.WON -> Color(0x26D97706)
        TicketStatus.PAID, TicketStatus.ISSUED, TicketStatus.ATTENDED -> Color(0x2416A34A)
        TicketStatus.LOST, TicketStatus.CANCELLED -> colors.surfaceSubtle
        else -> colors.accentSoft
    }
    val badgeFg = when (status) {
        TicketStatus.WON -> Color(0xFFD97706)
        TicketStatus.PAID, TicketStatus.ISSUED, TicketStatus.ATTENDED -> Color(0xFF16A34A)
        TicketStatus.LOST, TicketStatus.CANCELLED -> colors.muted
        else -> colors.accent
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Surface(shape = RoundedCornerShape(999.dp), color = badgeBg) {
                    Text(
                        text = status.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                Text(
                    text = ticket.roundName.ifBlank { ticket.roundTypeEnum().label },
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = ticket.platformEnum().label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.muted,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val qtyText = "申 ${ticket.appliedQuantity} / 中 ${ticket.wonQuantity} / 付 ${ticket.paidQuantity}"
                val priceText = if (ticket.amountOriginal > 0.0) {
                    " · ${ticket.currency} ${ticket.amountOriginal.toInt()} ≈ ¥${ticket.effectiveDisplayAmount().toInt()}"
                } else {
                    ""
                }
                Text(
                    text = qtyText + priceText,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.muted,
                )

                val deadlineLabel = when {
                    status == TicketStatus.WON && ticket.paymentDeadline.isNotBlank() ->
                        "付款截止 ${ticket.paymentDeadline}（已排期系统提醒）"
                    (status == TicketStatus.WAITING_RESULT || status == TicketStatus.APPLIED) && ticket.resultDate.isNotBlank() ->
                        "开奖日 ${ticket.resultDate}（已排期系统提醒）"
                    else -> ""
                }
                if (deadlineLabel.isNotBlank()) {
                    Text(
                        text = deadlineLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accent,
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (status.isPositive) {
                    IconButton(onClick = onConvertToEvent, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.ConfirmationNumber,
                            contentDescription = "Create event from ticket",
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Delete round",
                        tint = colors.muted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TicketMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalStageLogColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = colors.surfaceSubtle,
        border = BorderStroke(1.dp, colors.line),
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = colors.muted)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.ink,
            )
        }
    }
}

private val previewTicketGroups = SampleTickets.list
    .groupBy { it.ticketGroupKey }
    .map { (key, rounds) ->
        TicketShowGroup(
            groupKey = key,
            eventTitle = rounds.first().eventTitle,
            artist = rounds.first().artist,
            venueName = rounds.first().venueName,
            eventDate = rounds.first().eventDate,
            rounds = rounds,
        )
    }

private val previewTicketsState = TicketsUiState(
    allTickets = SampleTickets.list,
    groups = previewTicketGroups,
    totalRounds = 3,
    wonOrPaidCount = 1,
    totalPaidCny = 1184.0,
)

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Tickets Classic")
@Composable
fun TicketsScreenClassicPreview() {
    StageLogTheme(mode = StageLogThemeMode.CLASSIC) {
        Surface(color = LocalStageLogColors.current.canvas) {
            TicketsScreen(
                state = previewTicketsState,
                onStatusSelected = {},
                onAddTicket = {},
                onAddRound = {},
                onEditTicket = {},
                onDeleteTicket = {},
                onConvertToEvent = {},
                onLoadSampleTickets = {},
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Tickets Night Vinyl")
@Composable
fun TicketsScreenNightPreview() {
    StageLogTheme(mode = StageLogThemeMode.NIGHT) {
        Surface(color = LocalStageLogColors.current.canvas) {
            TicketsScreen(
                state = previewTicketsState,
                onStatusSelected = {},
                onAddTicket = {},
                onAddRound = {},
                onEditTicket = {},
                onDeleteTicket = {},
                onConvertToEvent = {},
                onLoadSampleTickets = {},
            )
        }
    }
}
