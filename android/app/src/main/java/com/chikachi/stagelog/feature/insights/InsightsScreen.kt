package com.chikachi.stagelog.feature.insights

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.chikachi.stagelog.core.designsystem.LocalStageLogColors
import com.chikachi.stagelog.core.designsystem.StageLogTheme
import com.chikachi.stagelog.core.designsystem.StageLogThemeMode
import java.time.LocalDate

@Composable
fun InsightsScreen(
    state: InsightsUiState,
    onTabSelected: (InsightsSubTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalStageLogColors.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "insights-header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "数据洞察",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.ink,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = state.activeTab == InsightsSubTab.OVERVIEW,
                        onClick = { onTabSelected(InsightsSubTab.OVERVIEW) },
                        leadingIcon = { Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("热力概览") },
                    )
                    FilterChip(
                        selected = state.activeTab == InsightsSubTab.CHARTS,
                        onClick = { onTabSelected(InsightsSubTab.CHARTS) },
                        leadingIcon = { Icon(Icons.Outlined.BarChart, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("排行图表") },
                    )
                }
            }
        }

        // 4 KPI Cards
        item(key = "kpi-grid") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InsightKpiCard("累计参战", "${state.totalLives} 场", Modifier.weight(1f))
                    InsightKpiCard("解锁城市", "${state.unlockedCities} 城", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InsightKpiCard(
                        "平均气温",
                        state.averageTempC?.let { "${"%.1f".format(it)}°C" } ?: "--",
                        Modifier.weight(1f),
                    )
                    InsightKpiCard(
                        "票务当选率",
                        state.winRatePercent?.let { "$it%" } ?: "--",
                        Modifier.weight(1f),
                    )
                }
            }
        }

        if (state.activeTab == InsightsSubTab.OVERVIEW) {
            item(key = "heatmap") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.line),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${state.heatmapYear} 参战日历热力图",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.ink,
                            )
                            Text(
                                text = "${state.dailyCounts.values.sum()} 场",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accent,
                            )
                        }

                        LiveCalendarHeatmapCanvas(
                            year = state.heatmapYear,
                            dailyCounts = state.dailyCounts,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(102.dp),
                        )
                    }
                }
            }

            item(key = "weather-extremes") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.line),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "极端天气记忆",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accent,
                        )
                        Text(
                            text = "最热现场：${state.hottestLabel}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "最冷现场：${state.coldestLabel}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        } else {
            item(key = "top-artists") {
                RankedBarCard(title = "最常看艺人 TOP 5", items = state.topArtists)
            }
            item(key = "top-venues") {
                RankedBarCard(title = "最常去会场 TOP 5", items = state.topVenues)
            }
            item(key = "yearly-trend") {
                RankedBarCard(title = "年度参战趋势", items = state.yearlyTrend)
            }
        }
    }
}

@Composable
private fun InsightKpiCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalStageLogColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.line),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = colors.muted)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.ink,
            )
        }
    }
}

@Composable
private fun LiveCalendarHeatmapCanvas(
    year: Int,
    dailyCounts: Map<LocalDate, Int>,
    modifier: Modifier = Modifier,
) {
    val colors = LocalStageLogColors.current
    Canvas(modifier = modifier) {
        val weeks = 26 // Half-year / compact crisp mobile grid (26 cols x 7 rows)
        val rows = 7
        val gap = 3.dp.toPx()
        val cellW = (size.width - gap * (weeks - 1)) / weeks
        val cellH = (size.height - gap * (rows - 1)) / rows
        val cellSize = minOf(cellW, cellH)
        val startOffset = LocalDate.of(year, 1, 1)

        for (w in 0 until weeks) {
            for (d in 0 until rows) {
                val date = startOffset.plusDays((w * 7 + d).toLong())
                val count = dailyCounts[date] ?: 0
                val fill = when {
                    count >= 2 -> colors.accent
                    count == 1 -> colors.accent.copy(alpha = 0.58f)
                    else -> colors.surfaceSubtle
                }
                drawRoundRect(
                    color = fill,
                    topLeft = Offset(w * (cellSize + gap), d * (cellSize + gap)),
                    size = Size(cellSize, cellSize),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                )
            }
        }
    }
}

@Composable
private fun RankedBarCard(
    title: String,
    items: List<RankedBarItem>,
) {
    val colors = LocalStageLogColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.line),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.labelMedium, color = colors.accent)
            if (items.isEmpty()) {
                Text("暂无足够数据", style = MaterialTheme.typography.bodyMedium, color = colors.muted)
            } else {
                val maxCount = items.maxOf { it.count }.coerceAtLeast(1)
                items.forEach { item ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = colors.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${item.count} 场",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.muted,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(colors.surfaceSubtle),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(item.count.toFloat() / maxCount.toFloat())
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(colors.accent),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Insights Overview Heatmap")
@Composable
fun InsightsOverviewPreview() {
    StageLogTheme(mode = StageLogThemeMode.CLASSIC) {
        Surface(color = LocalStageLogColors.current.canvas) {
            InsightsScreen(
                state = InsightsUiState(
                    activeTab = InsightsSubTab.OVERVIEW,
                    totalLives = 12,
                    unlockedCities = 5,
                    averageTempC = 19.2,
                    winRatePercent = 64,
                    heatmapYear = 2026,
                    dailyCounts = mapOf(
                        LocalDate.of(2026, 1, 18) to 1,
                        LocalDate.of(2026, 2, 8) to 2,
                        LocalDate.of(2026, 3, 14) to 1,
                        LocalDate.of(2026, 4, 25) to 1,
                        LocalDate.of(2026, 5, 3) to 2,
                        LocalDate.of(2026, 6, 21) to 2,
                    ),
                    hottestLabel = "31.4°C · Summer Sonic Tokyo",
                    coldestLabel = "6.8°C · Winter Live Budokan",
                ),
                onTabSelected = {},
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Insights Charts Night")
@Composable
fun InsightsChartsNightPreview() {
    StageLogTheme(mode = StageLogThemeMode.NIGHT) {
        Surface(color = LocalStageLogColors.current.canvas) {
            InsightsScreen(
                state = InsightsUiState(
                    activeTab = InsightsSubTab.CHARTS,
                    totalLives = 12,
                    unlockedCities = 5,
                    averageTempC = 19.2,
                    winRatePercent = 64,
                    topArtists = listOf(
                        RankedBarItem("Aqours", 5),
                        RankedBarItem("Liella!", 3),
                        RankedBarItem("Roselia", 2),
                        RankedBarItem("MyGO!!!!!", 2),
                    ),
                    topVenues = listOf(
                        RankedBarItem("Tokyo Dome", 4),
                        RankedBarItem("K-Arena Yokohama", 3),
                        RankedBarItem("Belluna Dome", 3),
                        RankedBarItem("Nippon Budokan", 2),
                    ),
                    yearlyTrend = listOf(
                        RankedBarItem("2024", 4),
                        RankedBarItem("2025", 7),
                        RankedBarItem("2026", 12),
                    ),
                ),
                onTabSelected = {},
            )
        }
    }
}
