package com.chikachi.stagelog.feature.calendar

import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.chikachi.stagelog.core.designsystem.LocalStageLogColors
import com.chikachi.stagelog.core.designsystem.StageLogTheme
import com.chikachi.stagelog.core.designsystem.StageLogThemeMode
import com.chikachi.stagelog.core.model.EventRecord
import com.chikachi.stagelog.core.model.SampleEvents
import com.chikachi.stagelog.core.model.SampleTickets
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    state: CalendarUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToToday: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onPreRecordDate: (LocalDate) -> Unit,
    onEditEvent: (EventRecord) -> Unit,
    onImportUrl: (String, () -> Unit) -> Unit,
    onClearImportError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalStageLogColors.current
    val context = LocalContext.current
    var showImportSheet by rememberSaveable { mutableStateOf(false) }
    var urlInput by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header + Quick URL Import CTA
        item(key = "calendar-header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "LIVE SCHEDULE & PRE-RECORD",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accent,
                    )
                    Text(
                        text = "参战日历",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.ink,
                    )
                }

                Surface(
                    onClick = {
                        onClearImportError()
                        showImportSheet = true
                    },
                    shape = RoundedCornerShape(999.dp),
                    color = colors.accentSoft,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Link,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "链接导入活动",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.accent,
                        )
                    }
                }
            }
        }

        // Interactive Monthly Calendar Card
        item(key = "month-card") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.line),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onPreviousMonth, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Previous month", tint = colors.ink)
                            }
                            Text(
                                text = "${state.displayedMonth.year}年 ${state.displayedMonth.monthValue}月",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.ink,
                                modifier = Modifier.padding(horizontal = 6.dp),
                            )
                            IconButton(onClick = onNextMonth, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Next month", tint = colors.ink)
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "本月 ${state.monthEventCount} 场",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.muted,
                            )
                            TextButton(onClick = onJumpToToday) {
                                Text("今天")
                            }
                        }
                    }

                    // Weekday headers (Mon - Sun)
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("一", "二", "三", "四", "五", "六", "日").forEach { dayName ->
                            Text(
                                text = dayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.muted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    // Month grid
                    val firstOfMonth = state.displayedMonth.atDay(1)
                    val leadingBlanks = firstOfMonth.dayOfWeek.value - 1
                    val daysInMonth = state.displayedMonth.lengthOfMonth()
                    val cells: List<LocalDate?> = List(leadingBlanks) { null } +
                        (1..daysInMonth).map { state.displayedMonth.atDay(it) }
                    val rows = cells.chunked(7)

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        rows.forEach { week ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                for (i in 0 until 7) {
                                    val date = week.getOrNull(i)
                                    if (date == null) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    } else {
                                        val isSelected = date == state.selectedDate
                                        val isToday = date == state.today
                                        val marker = state.dayMarkers[date]

                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    when {
                                                        isSelected -> colors.accent
                                                        isToday -> colors.accentSoft
                                                        else -> Color.Transparent
                                                    },
                                                )
                                                .clickable { onSelectDate(date) },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center,
                                            ) {
                                                Text(
                                                    text = date.dayOfMonth.toString(),
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                                    ),
                                                    color = when {
                                                        isSelected -> colors.accentInk
                                                        isToday -> colors.accent
                                                        else -> colors.ink
                                                    },
                                                )
                                                Spacer(modifier = Modifier.height(3.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                    if (marker?.hasAttended == true) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(5.dp)
                                                                .clip(CircleShape)
                                                                .background(if (isSelected) colors.accentInk else colors.accent),
                                                        )
                                                    }
                                                    if (marker?.hasUpcoming == true) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(5.dp)
                                                                .clip(CircleShape)
                                                                .border(
                                                                    width = 1.2.dp,
                                                                    color = if (isSelected) colors.accentInk else Color(0xFFD97706),
                                                                    shape = CircleShape,
                                                                ),
                                                        )
                                                    }
                                                    if (marker?.hasTicketMilestone == true) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(5.dp)
                                                                .clip(CircleShape)
                                                                .background(if (isSelected) colors.accentInk else Color(0xFF0D9488)),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Legend
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LegendDot(color = colors.accent, filled = true, label = "已参战")
                        LegendDot(color = Color(0xFFD97706), filled = false, label = "未来预记录")
                        LegendDot(color = Color(0xFF0D9488), filled = true, label = "票务节点")
                    }
                }
            }
        }

        // Selected Day Agenda Header
        item(key = "selected-day-header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${state.selectedDate} · 当日行程",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                )
                OutlinedButton(
                    onClick = { onPreRecordDate(state.selectedDate) },
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("预记录当天", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        if (state.selectedDateEvents.isEmpty() && state.selectedDateMilestones.isEmpty()) {
            item(key = "day-empty") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.line),
                ) {
                    Text(
                        text = "这一天暂无演出或票务节点。可点右上角「预记录当天」，或直接粘贴日本活动链接一键导入。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.muted,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
        } else {
            items(state.selectedDateEvents, key = { "ev_${it.id}" }) { event ->
                val eventDate = runCatching { LocalDate.parse(event.date) }.getOrNull()
                val daysLeft = eventDate?.let { ChronoUnit.DAYS.between(state.today, it) }
                val isFuture = (daysLeft ?: -1L) > 0L

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEditEvent(event) },
                    shape = RoundedCornerShape(15.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.line),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (isFuture) Color(0x24D97706) else colors.accentSoft,
                                ) {
                                    Text(
                                        text = if (isFuture) "预记录 · D-$daysLeft" else "已参战",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isFuture) Color(0xFFD97706) else colors.accent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                                if (event.timeLabel().isNotBlank()) {
                                    Text(
                                        text = event.timeLabel(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.muted,
                                    )
                                }
                            }
                            Text(
                                text = event.title,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.ink,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${event.artist} · ${event.venueName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = { exportEventToSystemCalendar(context, event) },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EventAvailable,
                                contentDescription = "Add to system calendar",
                                tint = colors.accent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            items(state.selectedDateMilestones, key = { it.id }) { m ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, Color(0x400D9488)),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsActive,
                            contentDescription = null,
                            tint = Color(0xFF0D9488),
                            modifier = Modifier.size(18.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${m.kindLabel} · ${m.eventTitle}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = m.detail,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.muted,
                            )
                        }
                    }
                }
            }
        }

        // Upcoming Pre-Recorded Events Strip
        if (state.upcomingEvents.isNotEmpty()) {
            item(key = "upcoming-header") {
                Text(
                    text = "即将到来（未来预记录）",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.accent,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            items(state.upcomingEvents, key = { "up_${it.first.id}" }) { (event, days) ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEditEvent(event) },
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.line),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = event.title,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${event.date} · ${event.venueName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.muted,
                            )
                        }
                        Surface(shape = RoundedCornerShape(999.dp), color = Color(0x24D97706)) {
                            Text(
                                text = if (days == 0L) "TODAY" else "D-$days",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFFD97706),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showImportSheet) {
        ModalBottomSheet(
            onDismissRequest = { showImportSheet = false },
            containerColor = colors.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "从日本活动链接一键导入",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                )
                Text(
                    text = "支持 Eventernote、LivePocket、Zaiko、e+ / ぴあ 或艺人官网活动页，自动解析标题、日期、开场/开演时间、会场与坐标（也可在浏览器直接「分享 → StageLog JP」）。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.muted,
                )
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("活动页面 URL") },
                    placeholder = { Text("https://www.eventernote.com/events/...") },
                    singleLine = true,
                )
                if (!state.importError.isNullOrBlank()) {
                    Text(
                        text = state.importError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Button(
                    onClick = {
                        onImportUrl(urlInput) {
                            showImportSheet = false
                            urlInput = ""
                        }
                    },
                    enabled = !state.isImportingUrl && urlInput.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.accentInk,
                    ),
                ) {
                    Text(if (state.isImportingUrl) "正在解析日本活动页..." else "解析并预记录")
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun LegendDot(
    color: Color,
    filled: Boolean,
    label: String,
) {
    val colors = LocalStageLogColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .then(
                    if (filled) Modifier.background(color)
                    else Modifier.border(1.4.dp, color, CircleShape),
                ),
        )
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = colors.muted)
    }
}

private fun exportEventToSystemCalendar(context: Context, event: EventRecord) {
    val date = runCatching { LocalDate.parse(event.date) }.getOrNull() ?: return
    val hour = event.startTime.take(2).toIntOrNull()?.coerceIn(0, 23) ?: 18
    val minute = event.startTime.drop(3).take(2).toIntOrNull()?.coerceIn(0, 59) ?: 0
    val startMs = date.atTime(hour, minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val endMs = startMs + 3 * 60 * 60 * 1000L

    val intent = Intent(Intent.ACTION_INSERT).apply {
        data = CalendarContract.Events.CONTENT_URI
        putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMs)
        putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMs)
        putExtra(CalendarContract.Events.TITLE, "${event.title} (${event.artist})")
        putExtra(CalendarContract.Events.EVENT_LOCATION, listOf(event.venueName, event.city).filter { it.isNotBlank() }.joinToString(", "))
        putExtra(CalendarContract.Events.DESCRIPTION, event.notes)
    }
    runCatching { context.startActivity(intent) }
}

private val previewCalendarState = CalendarUiState(
    displayedMonth = YearMonth.of(2026, 6),
    selectedDate = LocalDate.of(2026, 6, 21),
    today = LocalDate.of(2026, 6, 10),
    dayMarkers = mapOf(
        LocalDate.of(2026, 6, 6) to CalendarDayMarkers(hasAttended = true),
        LocalDate.of(2026, 6, 15) to CalendarDayMarkers(hasTicketMilestone = true),
        LocalDate.of(2026, 6, 21) to CalendarDayMarkers(hasUpcoming = true, hasTicketMilestone = true),
        LocalDate.of(2026, 6, 22) to CalendarDayMarkers(hasUpcoming = true),
    ),
    selectedDateEvents = listOf(SampleEvents.list.first()),
    selectedDateMilestones = listOf(
        CalendarTicketMilestone(
            id = "preview-m1",
            date = LocalDate.of(2026, 6, 21),
            kindLabel = "付款截止",
            eventTitle = "Aqours Finale Day 2 · FC 一次抽选",
            detail = "e+ · 记得 21:00 JST 前完成付款",
            ticket = SampleTickets.list.first(),
        ),
    ),
    upcomingEvents = listOf(
        SampleEvents.list[0] to 11L,
        SampleEvents.list[2] to 130L,
    ),
    monthEventCount = 3,
)

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Calendar Classic")
@Composable
fun CalendarScreenClassicPreview() {
    StageLogTheme(mode = StageLogThemeMode.CLASSIC) {
        Surface(color = LocalStageLogColors.current.canvas) {
            CalendarScreen(
                state = previewCalendarState,
                onPreviousMonth = {},
                onNextMonth = {},
                onJumpToToday = {},
                onSelectDate = {},
                onPreRecordDate = {},
                onEditEvent = {},
                onImportUrl = { _, _ -> },
                onClearImportError = {},
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Calendar Night Vinyl")
@Composable
fun CalendarScreenNightPreview() {
    StageLogTheme(mode = StageLogThemeMode.NIGHT) {
        Surface(color = LocalStageLogColors.current.canvas) {
            CalendarScreen(
                state = previewCalendarState,
                onPreviousMonth = {},
                onNextMonth = {},
                onJumpToToday = {},
                onSelectDate = {},
                onPreRecordDate = {},
                onEditEvent = {},
                onImportUrl = { _, _ -> },
                onClearImportError = {},
            )
        }
    }
}
