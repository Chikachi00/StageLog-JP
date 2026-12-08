package com.chikachi.stagelog.feature.poster

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.chikachi.stagelog.core.designsystem.LocalStageLogColors
import com.chikachi.stagelog.core.designsystem.StageLogTheme
import com.chikachi.stagelog.core.designsystem.StageLogThemeMode
import com.chikachi.stagelog.core.model.EventRecord
import com.chikachi.stagelog.core.model.SampleEvents
import com.chikachi.stagelog.feature.explore.JapanPrefectureCatalog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharePosterScreen(
    events: List<EventRecord>,
    initialTheme: StageLogThemeMode,
    onBack: () -> Unit,
    onFeedback: (String) -> Unit,
) {
    val context = LocalContext.current
    val appColors = LocalStageLogColors.current
    var options by remember { mutableStateOf(PosterOptions(theme = initialTheme)) }

    Scaffold(
        containerColor = appColors.canvas,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = appColors.canvas,
                    titleContentColor = appColors.ink,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Text("分享海报工作台", style = MaterialTheme.typography.titleMedium)
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Controls Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = appColors.surface,
                border = BorderStroke(1.dp, appColors.line),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("海报模式与主题", style = MaterialTheme.typography.labelMedium, color = appColors.accent)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PosterMode.entries.forEach { mode ->
                            FilterChip(
                                selected = options.mode == mode,
                                onClick = { options = options.copy(mode = mode) },
                                label = { Text(mode.label) },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StageLogThemeMode.entries.forEach { theme ->
                            FilterChip(
                                selected = options.theme == theme,
                                onClick = { options = options.copy(theme = theme) },
                                label = { Text(theme.id.replaceFirstChar { it.uppercase() }) },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("隐私：显示具体座位号", style = MaterialTheme.typography.bodyMedium, color = appColors.ink)
                        Switch(
                            checked = options.showSeat,
                            onCheckedChange = { options = options.copy(showSeat = it) },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("显示历史天气摘要", style = MaterialTheme.typography.bodyMedium, color = appColors.ink)
                        Switch(
                            checked = options.showWeather,
                            onCheckedChange = { options = options.copy(showWeather = it) },
                        )
                    }
                }
            }

            // Live Poster Preview Card rendered in the selected Poster Theme
            StageLogTheme(mode = options.theme) {
                LivePosterPreviewBoard(events = events, options = options)
            }

            // Export Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        val bmp = PosterBitmapRenderer.render(events, options)
                        val res = PosterBitmapRenderer.saveToGallery(context, bmp)
                        bmp.recycle()
                        onFeedback(
                            res.fold(
                                onSuccess = { "高清海报已保存到相册：$it" },
                                onFailure = { "保存失败：${it.message}" },
                            ),
                        )
                    },
                    enabled = events.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = appColors.accent,
                        contentColor = appColors.accentInk,
                    ),
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("保存相册 PNG")
                }

                OutlinedButton(
                    onClick = {
                        val bmp = PosterBitmapRenderer.render(events, options)
                        val res = PosterBitmapRenderer.sharePoster(context, bmp)
                        bmp.recycle()
                        if (res.isFailure) {
                            onFeedback("分享失败：${res.exceptionOrNull()?.message}")
                        }
                    },
                    enabled = events.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("系统分享")
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun LivePosterPreviewBoard(
    events: List<EventRecord>,
    options: PosterOptions,
) {
    val colors = LocalStageLogColors.current
    val venues = events.map { it.venueId.ifBlank { it.venueName } }.distinct().size
    val prefectures = events.mapNotNull { ev ->
        JapanPrefectureCatalog.resolvePrefectureCode(
            city = ev.city,
            prefecture = null,
            country = ev.country,
            lat = ev.latitude,
            lon = ev.longitude,
        )
    }.distinct().size
    val topArtist = events
        .filter { it.artist.isNotBlank() }
        .groupingBy { it.artist }
        .eachCount()
        .maxByOrNull { it.value }
        ?.key
        .orEmpty()

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colors.canvas,
        border = BorderStroke(1.dp, colors.line),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "STAGELOG JP · LIVE MEMORY BOARD",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.accent,
                )
                Text(
                    text = if (options.mode == PosterMode.YEARLY) "年度参战票根报告" else "我的 Live 参战档案",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.ink,
                )
                val summaryMeta = buildList {
                    add("${events.size} 场演出")
                    add("日本 $prefectures/47 制霸")
                    add("$venues 所会场")
                    if (topArtist.isNotBlank()) add("最推 $topArtist")
                }.joinToString(" · ")
                Text(
                    text = summaryMeta,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.muted,
                )
            }

            events.take(4).forEach { event ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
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
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = event.date,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accent,
                                )
                                Text(
                                    text = "#${event.stubCode()}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.muted,
                                )
                            }
                            Text(
                                text = event.title,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${event.artist} · ${event.venueName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val extras = buildList {
                                if (options.showSeat) {
                                    event.seat.formatCompact().takeIf { it.isNotBlank() }?.let { add(it) }
                                }
                                if (options.showWeather) {
                                    event.weather?.summaryLabel()?.let { add(it) }
                                }
                            }
                            if (extras.isNotEmpty()) {
                                Text(
                                    text = extras.joinToString(" · "),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = colors.surfaceSubtle,
            ) {
                Text(
                    text = "StageLog JP Android · 1080×1920 高清导出",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.muted,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Share Poster Classic")
@Composable
fun SharePosterClassicPreview() {
    StageLogTheme(mode = StageLogThemeMode.CLASSIC) {
        SharePosterScreen(
            events = SampleEvents.list,
            initialTheme = StageLogThemeMode.CLASSIC,
            onBack = {},
            onFeedback = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Share Poster Night Vinyl")
@Composable
fun SharePosterNightPreview() {
    StageLogTheme(mode = StageLogThemeMode.NIGHT) {
        SharePosterScreen(
            events = SampleEvents.list,
            initialTheme = StageLogThemeMode.NIGHT,
            onBack = {},
            onFeedback = {},
        )
    }
}
