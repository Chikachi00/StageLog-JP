package com.chikachi.stagelog.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.EventSeat
import androidx.compose.material.icons.outlined.Photo
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chikachi.stagelog.core.model.EventRecord

@Composable
fun TicketStubCard(
    event: EventRecord,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit = {},
    onAddToCalendar: () -> Unit = {},
    onDelete: () -> Unit,
    onFetchWeather: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalStageLogColors.current
    val seatText = event.seat.formatCompact().ifBlank { "未记录座位" }
    val timeText = event.timeLabel()

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(0.8.dp, colors.line),
    ) {
        Column {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colors.accentSoft,
                    ) {
                        Text(
                            text = event.ticketType.ifBlank { "LIVE ARCHIVE" },
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (!event.imageUrl.isNullOrBlank()) {
                            Icon(
                                imageVector = Icons.Outlined.Photo,
                                contentDescription = "Has photo",
                                tint = colors.accent,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Text(
                            text = event.date,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.muted,
                        )
                    }
                }

                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Text(
                    text = event.artist,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                // Venue + Seat grid
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Place,
                                contentDescription = null,
                                tint = colors.muted,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "会场",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.muted,
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = event.venueName,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (event.city.isNotBlank()) {
                            Text(
                                text = "${event.city}, ${event.country}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EventSeat,
                                contentDescription = null,
                                tint = colors.muted,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "座位",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.muted,
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = seatText,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = colors.ink,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (event.notes.isNotBlank()) {
                    Text(
                        text = event.notes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.muted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Perforated Ticket Tear-Line with Semicircle Notches
            TicketPerforationDivider(
                notchColor = colors.canvas,
                lineColor = colors.line,
            )

            // Ticket Stub Footer: time, weather, stub code & quick actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceSubtle.copy(alpha = 0.55f))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (timeText.isNotBlank()) {
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = event.weather?.summaryLabel() ?: "#${event.stubCode()} · 点击拉取天气",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onFetchWeather, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.CloudQueue,
                            contentDescription = "Fetch weather",
                            tint = colors.muted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = onAddToCalendar, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.EventAvailable,
                            contentDescription = "Add to system calendar",
                            tint = colors.muted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = onDuplicate, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = "Duplicate event",
                            tint = colors.muted,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit event",
                            tint = colors.ink,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete event",
                            tint = colors.muted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TicketWallCompactCard(
    event: EventRecord,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalStageLogColors.current

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.line),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(colors.accent),
            )
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = event.date,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accent,
                    )
                    if (!event.imageUrl.isNullOrBlank()) {
                        Icon(
                            imageVector = Icons.Outlined.Photo,
                            contentDescription = "Has photo",
                            tint = colors.accent,
                            modifier = Modifier.size(13.dp),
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
                    text = event.artist,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = event.venueName,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "#${event.stubCode()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.muted,
                    )
                    BarcodeMiniStrip(
                        color = colors.muted.copy(alpha = 0.45f),
                        modifier = Modifier
                            .width(42.dp)
                            .height(12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TicketPerforationDivider(
    notchColor: androidx.compose.ui.graphics.Color,
    lineColor: androidx.compose.ui.graphics.Color,
) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(16.dp),
    ) {
        val y = size.height / 2f
        val notchRadius = 7.dp.toPx()

        drawLine(
            color = lineColor,
            start = Offset(notchRadius + 6.dp.toPx(), y),
            end = Offset(size.width - notchRadius - 6.dp.toPx(), y),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
        )
        drawCircle(
            color = notchColor,
            radius = notchRadius,
            center = Offset(0f, y),
        )
        drawCircle(
            color = notchColor,
            radius = notchRadius,
            center = Offset(size.width, y),
        )
    }
}

@Composable
private fun BarcodeMiniStrip(
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.clip(RoundedCornerShape(2.dp))) {
        val weights = floatArrayOf(2f, 1f, 3f, 1f, 1f, 2f, 1f, 3f, 2f, 1f, 2f)
        val total = weights.sum() + weights.size
        var x = 0f
        val unit = size.width / total
        weights.forEach { w ->
            val barWidth = w * unit
            drawLine(
                color = color,
                start = Offset(x + barWidth / 2f, 0f),
                end = Offset(x + barWidth / 2f, size.height),
                strokeWidth = barWidth,
            )
            x += barWidth + unit
        }
    }
}
