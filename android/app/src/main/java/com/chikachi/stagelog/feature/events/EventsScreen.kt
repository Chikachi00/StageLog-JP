package com.chikachi.stagelog.feature.events

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.chikachi.stagelog.core.designsystem.LocalStageLogColors
import com.chikachi.stagelog.core.designsystem.StageLogTheme
import com.chikachi.stagelog.core.designsystem.StageLogThemeMode
import com.chikachi.stagelog.core.designsystem.TicketStubCard
import com.chikachi.stagelog.core.designsystem.TicketWallCompactCard
import com.chikachi.stagelog.core.model.EventRecord
import com.chikachi.stagelog.core.model.SampleEvents

@Composable
fun EventsScreen(
    state: EventsUiState,
    onSearchQueryChange: (String) -> Unit,
    onYearSelected: (String) -> Unit,
    onDisplayModeChange: (EventsDisplayMode) -> Unit,
    onAddEvent: () -> Unit,
    onOpenSharePoster: () -> Unit = {},
    onEditEvent: (EventRecord) -> Unit,
    onDuplicateEvent: (EventRecord) -> Unit = {},
    onAddToCalendar: (EventRecord) -> Unit = {},
    onDeleteEvent: (String) -> Unit,
    onFetchWeather: (EventRecord) -> Unit,
    onLoadSampleData: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalStageLogColors.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Compact Archive Hero Card
        item(key = "hero") {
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
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "LIVE CONCERT ARCHIVE",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accent,
                            )
                            Text(
                                text = "把每一次 Live 记成一张票根。",
                                style = MaterialTheme.typography.headlineSmall,
                                color = colors.ink,
                            )
                        }
                        Surface(
                            onClick = onOpenSharePoster,
                            shape = RoundedCornerShape(999.dp),
                            color = colors.accentSoft,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "分享海报",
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
                        MetricTile("累计参战", state.totalCount.toString(), Modifier.weight(1f))
                        MetricTile("今年参战", state.thisYearCount.toString(), Modifier.weight(1f))
                        MetricTile("解锁会场", state.uniqueVenueCount.toString(), Modifier.weight(1f))
                    }
                }
            }
        }

        // Search + Filter + View Mode Toggle
        item(key = "filters") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    placeholder = { Text("搜索演出、艺人、会场或城市...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = colors.muted,
                        )
                    },
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = state.selectedYear == "all",
                            onClick = { onYearSelected("all") },
                            label = { Text("全部年份") },
                        )
                        state.years.forEach { year ->
                            FilterChip(
                                selected = state.selectedYear == year,
                                onClick = { onYearSelected(year) },
                                label = { Text(year) },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.line),
                    ) {
                        Row(modifier = Modifier.padding(2.dp)) {
                            ModeTogglePill(
                                selected = state.displayMode == EventsDisplayMode.CARDS,
                                icon = Icons.Outlined.ViewAgenda,
                                contentDescription = "Detailed cards",
                                onClick = { onDisplayModeChange(EventsDisplayMode.CARDS) },
                            )
                            ModeTogglePill(
                                selected = state.displayMode == EventsDisplayMode.WALL,
                                icon = Icons.Outlined.GridView,
                                contentDescription = "Ticket wall",
                                onClick = { onDisplayModeChange(EventsDisplayMode.WALL) },
                            )
                        }
                    }
                }
            }
        }

        if (state.filteredEvents.isEmpty()) {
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
                        Icon(
                            imageVector = Icons.Outlined.ConfirmationNumber,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(34.dp),
                        )
                        Text(
                            text = if (state.allEvents.isEmpty()) "开始你的参战档案" else "没有匹配的参战记录",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.ink,
                        )
                        Text(
                            text = if (state.allEvents.isEmpty()) {
                                "记录第一场 Live，或一键加载示例数据体验原生票根卡片。"
                            } else {
                                "试试调整年份筛选或清空搜索关键词。"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.muted,
                        )
                        if (state.allEvents.isEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = onAddEvent,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.accent,
                                        contentColor = colors.accentInk,
                                    ),
                                ) {
                                    Text("新增参战")
                                }
                                OutlinedButton(onClick = onLoadSampleData) {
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
        } else if (state.displayMode == EventsDisplayMode.CARDS) {
            items(
                items = state.filteredEvents,
                key = { it.id },
                contentType = { "ticket-stub-card" },
            ) { event ->
                TicketStubCard(
                    event = event,
                    onEdit = { onEditEvent(event) },
                    onDuplicate = { onDuplicateEvent(event) },
                    onAddToCalendar = { onAddToCalendar(event) },
                    onDelete = { onDeleteEvent(event.id) },
                    onFetchWeather = { onFetchWeather(event) },
                    modifier = Modifier.animateItem(),
                )
            }
        } else {
            val rows = state.filteredEvents.chunked(2)
            items(
                items = rows,
                key = { pair -> pair.joinToString("-") { it.id } },
                contentType = { "ticket-wall-row" },
            ) { pair ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    pair.forEach { event ->
                        TicketWallCompactCard(
                            event = event,
                            onClick = { onEditEvent(event) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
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
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.muted,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.ink,
            )
        }
    }
}

@Composable
private fun ModeTogglePill(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val colors = LocalStageLogColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (selected) colors.accent else colors.surface,
    ) {
        AnimatedContent(targetState = selected, label = "mode-toggle") { isSelected ->
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (isSelected) colors.accentInk else colors.muted,
                modifier = Modifier
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .size(18.dp),
            )
        }
    }
}

private val previewEventsState = EventsUiState(
    allEvents = SampleEvents.list,
    filteredEvents = SampleEvents.list,
    years = listOf("2026"),
    totalCount = 12,
    thisYearCount = 5,
    uniqueVenueCount = 7,
)

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Events Classic")
@Composable
fun EventsScreenClassicPreview() {
    StageLogTheme(mode = StageLogThemeMode.CLASSIC) {
        Surface(color = LocalStageLogColors.current.canvas) {
            EventsScreen(
                state = previewEventsState,
                onSearchQueryChange = {},
                onYearSelected = {},
                onDisplayModeChange = {},
                onAddEvent = {},
                onEditEvent = {},
                onDeleteEvent = {},
                onFetchWeather = {},
                onLoadSampleData = {},
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Events Night Wall")
@Composable
fun EventsScreenNightWallPreview() {
    StageLogTheme(mode = StageLogThemeMode.NIGHT) {
        Surface(color = LocalStageLogColors.current.canvas) {
            EventsScreen(
                state = previewEventsState.copy(displayMode = EventsDisplayMode.WALL),
                onSearchQueryChange = {},
                onYearSelected = {},
                onDisplayModeChange = {},
                onAddEvent = {},
                onEditEvent = {},
                onDeleteEvent = {},
                onFetchWeather = {},
                onLoadSampleData = {},
            )
        }
    }
}
