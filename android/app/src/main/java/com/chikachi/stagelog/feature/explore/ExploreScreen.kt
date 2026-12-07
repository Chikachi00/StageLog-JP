package com.chikachi.stagelog.feature.explore

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.view.MotionEvent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.chikachi.stagelog.core.designsystem.LocalStageLogColors
import com.chikachi.stagelog.core.designsystem.LocalStageLogStrings
import com.chikachi.stagelog.core.designsystem.StageLogTheme
import com.chikachi.stagelog.core.designsystem.StageLogThemeMode
import com.chikachi.stagelog.core.model.BuiltInVenue
import com.chikachi.stagelog.core.network.OnlineVenueResult
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.TilesOverlay
import java.io.File
import kotlin.math.roundToInt

private val GOOGLE_JA_TRANSIT_SOURCE: OnlineTileSourceBase =
    object : OnlineTileSourceBase(
        "Google-JA-Transit-2x",
        2,
        19,
        512,
        "",
        arrayOf(
            "https://mt0.google.com/vt/lyrs=m,transit&hl=ja&scale=2",
            "https://mt1.google.com/vt/lyrs=m,transit&hl=ja&scale=2",
            "https://mt2.google.com/vt/lyrs=m,transit&hl=ja&scale=2",
            "https://mt3.google.com/vt/lyrs=m,transit&hl=ja&scale=2",
        ),
        "© Google",
    ) {
        override fun getTileURLString(pMapTileIndex: Long): String {
            val z = MapTileIndex.getZoom(pMapTileIndex)
            val x = MapTileIndex.getX(pMapTileIndex)
            val y = MapTileIndex.getY(pMapTileIndex)
            return "$baseUrl&x=$x&y=$y&z=$z"
        }
    }

private fun esriCanvasTileSource(name: String, servicePath: String): OnlineTileSourceBase =
    object : OnlineTileSourceBase(
        name,
        2,
        16,
        256,
        "",
        arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/$servicePath/MapServer/tile/"),
        "© Esri",
    ) {
        override fun getTileURLString(pMapTileIndex: Long): String {
            val z = MapTileIndex.getZoom(pMapTileIndex)
            val x = MapTileIndex.getX(pMapTileIndex)
            val y = MapTileIndex.getY(pMapTileIndex)
            return "$baseUrl$z/$y/$x"
        }
    }

private val ESRI_LIGHT_BASE = esriCanvasTileSource("Esri-Light-Gray-Base", "Canvas/World_Light_Gray_Base")
private val ESRI_LIGHT_REF = esriCanvasTileSource("Esri-Light-Gray-Ref", "Canvas/World_Light_Gray_Reference")
private val ESRI_DARK_BASE = esriCanvasTileSource("Esri-Dark-Gray-Base", "Canvas/World_Dark_Gray_Base")
private val ESRI_DARK_REF = esriCanvasTileSource("Esri-Dark-Gray-Ref", "Canvas/World_Dark_Gray_Reference")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExploreScreen(
    state: ExploreUiState,
    onTabSelected: (ExploreSubTab) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onQuickAddAtBuiltInVenue: (BuiltInVenue) -> Unit,
    onQuickAddAtOnlineVenue: (OnlineVenueResult) -> Unit,
    onSetVenueIcon: (String, String?) -> Unit = { _, _ -> },
    onCalibratePin: (FootprintPin, (FootprintPin?) -> Unit) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val colors = LocalStageLogColors.current
    val strings = LocalStageLogStrings.current
    var focusedPin by remember { mutableStateOf<FootprintPin?>(null) }
    var showRouteLines by remember { mutableStateOf(true) }
    var useMinimalGrayMap by remember { mutableStateOf(false) }
    var selectedPrefCode by remember { mutableStateOf<String?>(null) }
    var iconEditingPin by remember { mutableStateOf<FootprintPin?>(null) }
    var customEmojiDraft by remember { mutableStateOf("") }

    iconEditingPin?.let { target ->
        val presetIcons = listOf(
            null to "默认",
            "🎤" to "Live",
            "🎭" to "舞台剧",
            "🎸" to "Livehouse",
            "⭐" to "本命",
            "🩷" to "最爱",
            "👑" to "巨蛋",
            "✨" to "纪念",
            "🎵" to "音乐会",
            "🚩" to "远征",
        )
        AlertDialog(
            onDismissRequest = { iconEditingPin = null },
            containerColor = colors.surface,
            title = {
                Text(
                    text = strings.customIconTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = target.venueName,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        presetIcons.forEach { (emoji, label) ->
                            val isSelected = target.customIcon == emoji
                            Surface(
                                onClick = {
                                    onSetVenueIcon(target.venueId, emoji)
                                    focusedPin = if (focusedPin?.venueId == target.venueId) {
                                        target.copy(customIcon = emoji)
                                    } else {
                                        focusedPin
                                    }
                                    iconEditingPin = null
                                },
                                shape = CircleShape,
                                color = if (isSelected) colors.accentSoft else colors.surfaceSubtle,
                                border = BorderStroke(
                                    width = if (isSelected) 1.2.dp else 0.8.dp,
                                    color = if (isSelected) colors.accent else colors.line,
                                ),
                            ) {
                                Text(
                                    text = if (emoji == null) "● $label" else "$emoji $label",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) colors.accent else colors.ink,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = customEmojiDraft,
                        onValueChange = { customEmojiDraft = it.take(4) },
                        singleLine = true,
                        label = { Text("或输入任意自定义 Emoji") },
                        placeholder = { Text("例如 🎀 / 🔥 / 🌙") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = customEmojiDraft.trim().takeIf { it.isNotBlank() }
                        if (trimmed != null) {
                            onSetVenueIcon(target.venueId, trimmed)
                            if (focusedPin?.venueId == target.venueId) {
                                focusedPin = target.copy(customIcon = trimmed)
                            }
                        }
                        iconEditingPin = null
                    },
                ) {
                    Text("应用", color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { iconEditingPin = null }) {
                    Text("取消", color = colors.muted)
                }
            },
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "sub-tabs") {
            ExploreModeSwitcher(
                activeTab = state.activeTab,
                onSelect = onTabSelected,
            )
        }

        when (state.activeTab) {
            ExploreSubTab.FOOTPRINT -> {
                item(key = "immersive-footprint-map") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = colors.surface,
                        border = BorderStroke(0.8.dp, colors.line),
                        shadowElevation = if (colors.isDark) 0.dp else 3.dp,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(400.dp),
                        ) {
                            FootprintInteractiveMap(
                                pins = state.pins,
                                routePins = if (showRouteLines) state.routePins else emptyList(),
                                focusedPin = focusedPin,
                                useMinimalGrayMap = useMinimalGrayMap,
                                onSelectPin = { focusedPin = it },
                                modifier = Modifier.fillMaxSize(),
                            )

                            // Floating top-left frosted stats HUD
                            Surface(
                                shape = CircleShape,
                                color = colors.surface.copy(alpha = 0.90f),
                                border = BorderStroke(0.8.dp, colors.line),
                                shadowElevation = 4.dp,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(colors.accent),
                                    )
                                    Text(
                                        text = "${state.unlockedCities.size} ${strings.citiesUnit} · ${state.pins.size} ${strings.venuesUnit} · ${state.mappedEventCount} ${strings.showsUnit}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.ink,
                                    )
                                }
                            }

                            // Floating top-right controls: map style + route toggle
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    onClick = { useMinimalGrayMap = !useMinimalGrayMap },
                                    shape = CircleShape,
                                    color = colors.surface.copy(alpha = 0.92f),
                                    border = BorderStroke(0.8.dp, colors.line),
                                    shadowElevation = 4.dp,
                                ) {
                                    Text(
                                        text = if (useMinimalGrayMap) "极简灰" else "电车图",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.ink,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                                Surface(
                                    onClick = { showRouteLines = !showRouteLines },
                                    shape = CircleShape,
                                    color = if (showRouteLines) colors.accent else colors.surface.copy(alpha = 0.90f),
                                    border = BorderStroke(
                                        width = 0.8.dp,
                                        color = if (showRouteLines) colors.accent else colors.line,
                                    ),
                                    shadowElevation = 4.dp,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Route,
                                            contentDescription = "Toggle route",
                                            tint = if (showRouteLines) colors.accentInk else colors.ink,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = strings.mapRouteToggle,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (showRouteLines) colors.accentInk else colors.ink,
                                        )
                                    }
                                }
                            }

                            // Floating bottom focused venue card with smooth slide + crossfade
                            var lastFocusedPin by remember { mutableStateOf<FootprintPin?>(null) }
                            if (focusedPin != null) {
                                lastFocusedPin = focusedPin
                            }
                            AnimatedVisibility(
                                visible = focusedPin != null,
                                enter = slideInVertically(tween(210, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(180)),
                                exit = slideOutVertically(tween(160, easing = FastOutSlowInEasing)) { it / 2 } + fadeOut(tween(130)),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(12.dp),
                            ) {
                                lastFocusedPin?.let { shownPin ->
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = colors.surface.copy(alpha = 0.96f),
                                        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.4f)),
                                        shadowElevation = 6.dp,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        AnimatedContent(
                                            targetState = shownPin,
                                            transitionSpec = {
                                                fadeIn(tween(150)) togetherWith fadeOut(tween(110))
                                            },
                                            label = "focused-pin-card",
                                        ) { selected ->
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = selected.venueName,
                                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                        color = colors.ink,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = "${selected.city}, ${selected.country}" +
                                                            if (selected.latestDate.isNotBlank()) " · ${selected.latestDate}" else "",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = colors.muted,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Surface(
                                                        onClick = {
                                                            onCalibratePin(selected) { updated ->
                                                                if (updated != null) {
                                                                    focusedPin = updated
                                                                }
                                                            }
                                                        },
                                                        shape = CircleShape,
                                                        color = colors.surfaceSubtle,
                                                        border = BorderStroke(0.8.dp, colors.line),
                                                    ) {
                                                        Text(
                                                            text = "校准",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = colors.ink,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                                        )
                                                    }
                                                    Surface(
                                                        onClick = {
                                                            customEmojiDraft = selected.customIcon.orEmpty()
                                                            iconEditingPin = selected
                                                        },
                                                        shape = CircleShape,
                                                        color = colors.surfaceSubtle,
                                                        border = BorderStroke(0.8.dp, colors.line),
                                                    ) {
                                                        Text(
                                                            text = if (selected.customIcon.isNullOrBlank()) strings.changeIcon else "${selected.customIcon}",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = colors.ink,
                                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                                        )
                                                    }
                                                    Surface(
                                                        onClick = { focusedPin = null },
                                                        shape = CircleShape,
                                                        color = colors.accentSoft,
                                                    ) {
                                                        Text(
                                                            text = "${selected.visitCount} ${strings.showsUnit} · ${strings.showAllOverview}",
                                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                            color = colors.accent,
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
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
                }

                if (state.unlockedCities.isNotEmpty()) {
                    item(key = "city-chips") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            state.unlockedCities.forEach { city ->
                                val matchingPin = state.pins.firstOrNull { it.city == city }
                                val isActive = focusedPin?.city == city
                                Surface(
                                    onClick = { focusedPin = if (isActive) null else matchingPin },
                                    shape = CircleShape,
                                    color = if (isActive) colors.accent else colors.surface,
                                    border = BorderStroke(0.8.dp, if (isActive) colors.accent else colors.line),
                                ) {
                                    Text(
                                        text = city,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                        color = if (isActive) colors.accentInk else colors.ink,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.pins.isEmpty()) {
                    item(key = "empty-pins") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = colors.surface,
                            border = BorderStroke(0.8.dp, colors.line),
                        ) {
                            Text(
                                text = "还没有带坐标的参战记录。切到「全网搜馆」搜索任意日本或海外场馆，选中后会自动写入精准经纬度。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.muted,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                } else {
                    items(state.pins, key = { it.venueId }, contentType = { "footprint-pin" }) { pin ->
                        val isFocused = focusedPin?.venueId == pin.venueId
                        Surface(
                            onClick = { focusedPin = if (isFocused) null else pin },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = colors.surface,
                            border = BorderStroke(
                                width = if (isFocused) 1.2.dp else 0.8.dp,
                                color = if (isFocused) colors.accent else colors.line,
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Surface(
                                        onClick = {
                                            customEmojiDraft = pin.customIcon.orEmpty()
                                            iconEditingPin = pin
                                        },
                                        shape = CircleShape,
                                        color = if (isFocused) colors.accent else colors.accentSoft,
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = pin.customIcon?.takeIf { it.isNotBlank() } ?: pin.visitCount.toString(),
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = if (isFocused) colors.accentInk else colors.accent,
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = pin.venueName,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            color = colors.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${pin.city}, ${pin.country} · ${"%.2f".format(pin.latitude)}, ${"%.2f".format(pin.longitude)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.muted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Text(
                                    text = "${pin.visitCount} 场",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.accent,
                                )
                            }
                        }
                    }
                }
            }

            ExploreSubTab.JAPAN_47 -> {
                item(key = "japan-47-card") {
                    Japan47PrefecturesCard(
                        prefectureCounts = state.prefectureCounts,
                        selectedCode = selectedPrefCode,
                        onSelectPrefecture = { code ->
                            selectedPrefCode = if (selectedPrefCode == code) null else code
                        },
                    )
                }

                val selectedPref = selectedPrefCode?.let { JapanPrefectureCatalog.byCode[it] }
                if (selectedPref != null) {
                    val prefPins = state.pins.filter { it.prefectureCode == selectedPref.code }
                    item(key = "selected-pref-detail") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.4f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${selectedPref.nameJa} (${selectedPref.nameZh})",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = colors.ink,
                                    )
                                    val count = state.prefectureCounts[selectedPref.code] ?: 0
                                    Surface(shape = CircleShape, color = colors.accentSoft) {
                                        Text(
                                            text = if (count > 0) "已参战 $count 场" else "尚未点亮",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = colors.accent,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                                if (prefPins.isEmpty()) {
                                    Text(
                                        text = "还没有在 ${selectedPref.nameZh} 的参战记录，期待下次远征点亮！",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.muted,
                                    )
                                } else {
                                    prefPins.forEach { pin ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = pin.venueName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = colors.ink,
                                            )
                                            Text(
                                                text = "${pin.visitCount} 场",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = colors.accent,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            ExploreSubTab.VENUES -> {
                item(key = "venue-search-box") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = state.searchQuery,
                            onValueChange = onSearchQueryChange,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            placeholder = { Text(strings.venueSearchPlaceholder) },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        )
                        Text(
                            text = strings.venueSearchHint,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.muted,
                        )
                    }
                }

                if (state.searchQuery.trim().length >= 2) {
                    item(key = "online-section-header") {
                        Text(
                            text = if (state.isSearchingOnline) "全网地图检索中..." else "全网检索结果 (Google Maps / OSM)",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accent,
                        )
                    }
                    if (state.onlineVenues.isNotEmpty()) {
                        item(key = "online-results-card") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = colors.surface,
                                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f)),
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                                    state.onlineVenues.forEachIndexed { idx, place ->
                                        if (idx > 0) HorizontalDivider(color = colors.line)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onQuickAddAtOnlineVenue(place) }
                                                .padding(vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = place.name,
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = colors.ink,
                                                )
                                                Text(
                                                    text = "${place.subtitle} (${"%.2f".format(place.latitude)}, ${"%.2f".format(place.longitude)})",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = colors.muted,
                                                )
                                            }
                                            Icon(
                                                imageVector = Icons.Outlined.AddLocationAlt,
                                                contentDescription = "Use online venue",
                                                tint = colors.accent,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "builtin-header") {
                    Text(
                        text = "内置核心日本会场（${state.builtInVenues.size} 所）",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.muted,
                    )
                }

                items(state.builtInVenues, key = { it.id }) { venue ->
                    val visits = state.visitCountByVenue[venue.id] ?: 0
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onQuickAddAtBuiltInVenue(venue) },
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surface,
                        border = BorderStroke(0.8.dp, colors.line),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                val primaryTitle = venue.displayName()
                                Text(
                                    text = primaryTitle,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.ink,
                                )
                                Text(
                                    text = listOfNotNull(
                                        venue.name.takeIf { it != primaryTitle },
                                        venue.nameZh?.takeIf { it != primaryTitle },
                                        venue.city,
                                        venue.category.uppercase(),
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.muted,
                                )
                            }
                            if (visits > 0) {
                                Surface(shape = RoundedCornerShape(999.dp), color = colors.accentSoft) {
                                    Text(
                                        text = "已去 $visits 次",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.accent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Place,
                                    contentDescription = null,
                                    tint = colors.muted,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExploreModeSwitcher(
    activeTab: ExploreSubTab,
    onSelect: (ExploreSubTab) -> Unit,
) {
    val colors = LocalStageLogColors.current
    val strings = LocalStageLogStrings.current
    val items: List<Triple<ExploreSubTab, String, ImageVector>> = listOf(
        Triple(ExploreSubTab.FOOTPRINT, strings.exploreRealMap, Icons.Outlined.Map),
        Triple(ExploreSubTab.JAPAN_47, strings.exploreJapan47, Icons.Outlined.GridView),
        Triple(ExploreSubTab.VENUES, strings.exploreSearchVenues, Icons.Outlined.Public),
    )
    Surface(
        shape = CircleShape,
        color = colors.surfaceSubtle,
        border = BorderStroke(0.8.dp, colors.line),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items.forEach { (tab, label, icon) ->
                val selected = activeTab == tab
                val bg by animateColorAsState(
                    targetValue = if (selected) colors.surface else colors.surfaceSubtle,
                    animationSpec = tween(180, easing = FastOutSlowInEasing),
                    label = "explore-seg-bg",
                )
                val fg by animateColorAsState(
                    targetValue = if (selected) colors.accent else colors.muted,
                    animationSpec = tween(180, easing = FastOutSlowInEasing),
                    label = "explore-seg-fg",
                )
                Surface(
                    onClick = { onSelect(tab) },
                    shape = CircleShape,
                    color = bg,
                    shadowElevation = if (selected && !colors.isDark) 2.dp else 0.dp,
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = fg,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Japan47PrefecturesCard(
    prefectureCounts: Map<String, Int>,
    selectedCode: String?,
    onSelectPrefecture: (String) -> Unit,
) {
    val colors = LocalStageLogColors.current
    val strings = LocalStageLogStrings.current
    val litCount = prefectureCounts.count { it.value > 0 }
    val progress = litCount / 47f

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colors.surface,
        border = BorderStroke(0.8.dp, colors.line),
        shadowElevation = if (colors.isDark) 0.dp else 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "JAPAN CONQUEST · 47 都道府县",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                        color = colors.accent,
                    )
                    Text(
                        text = strings.japan47Title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.ink,
                    )
                }
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = "$litCount",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.accent,
                    )
                    Text(
                        text = "/ 47",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.muted,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                color = colors.accent,
                trackColor = colors.surfaceSubtle,
            )

            // 13x12 Japanese Cartogram Grid
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
            ) {
                val cols = 13
                val rows = 12
                val gap = 3.dp
                val cellW = (maxWidth - gap * (cols - 1)) / cols
                val cellH = (maxHeight - gap * (rows - 1)) / rows

                JapanPrefectureCatalog.all.forEach { pref ->
                    val count = prefectureCounts[pref.code] ?: 0
                    val isSelected = selectedCode == pref.code
                    val tileBg = when {
                        count >= 4 -> colors.accent
                        count >= 2 -> colors.accent.copy(alpha = 0.62f)
                        count == 1 -> colors.accent.copy(alpha = 0.24f)
                        else -> colors.surfaceSubtle
                    }
                    val textColor = when {
                        count >= 2 -> colors.accentInk
                        count == 1 -> colors.accent
                        else -> colors.muted
                    }
                    val tileWidth = if (pref.code == "JP-01") cellW * 2 + gap else cellW
                    val tileHeight = if (pref.code == "JP-01") cellH * 2 + gap else cellH
                    val startCol = if (pref.code == "JP-01") pref.col - 1 else pref.col

                    Surface(
                        onClick = { onSelectPrefecture(pref.code) },
                        shape = RoundedCornerShape(6.dp),
                        color = tileBg,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 0.5.dp,
                            color = if (isSelected) colors.ink else colors.line.copy(alpha = 0.65f),
                        ),
                        modifier = Modifier
                            .offset(
                                x = (cellW + gap) * startCol,
                                y = (cellH + gap) * pref.row,
                            )
                            .width(tileWidth)
                            .height(tileHeight),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (pref.code == "JP-01") "北海道" else pref.nameJa.take(2),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = if (pref.code == "JP-01") 10.sp else 7.5.sp,
                                    fontWeight = if (count > 0) FontWeight.Bold else FontWeight.Normal,
                                    lineHeight = 9.sp,
                                ),
                                color = textColor,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // Legend strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = strings.japan47Hint,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.muted,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LegendDot(color = colors.surfaceSubtle, label = "未去")
                    LegendDot(color = colors.accent.copy(alpha = 0.24f), label = "1场")
                    LegendDot(color = colors.accent.copy(alpha = 0.62f), label = "2-3")
                    LegendDot(color = colors.accent, label = "4+")
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    val colors = LocalStageLogColors.current
    val strings = LocalStageLogStrings.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color),
        )
        Text(text = label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = colors.muted)
    }
}

@Composable
private fun FootprintInteractiveMap(
    pins: List<FootprintPin>,
    routePins: List<FootprintPin>,
    focusedPin: FootprintPin?,
    useMinimalGrayMap: Boolean = false,
    onSelectPin: (FootprintPin) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (LocalInspectionMode.current) {
        FootprintEditorialPreviewCanvas(
            pins = pins,
            showRoutes = routePins.size >= 2,
            modifier = modifier,
        )
        return
    }

    val context = LocalContext.current
    val colors = LocalStageLogColors.current
    val strings = LocalStageLogStrings.current
    val isDark = colors.isDark
    val accentArgb = colors.accent.toArgb()
    val surfaceArgb = colors.surface.toArgb()
    val inkArgb = colors.ink.toArgb()
    val lineArgb = colors.line.toArgb()

    val refProvider = remember(isDark) {
        MapTileProviderBasic(context, if (isDark) ESRI_DARK_REF else ESRI_LIGHT_REF)
    }
    val refOverlay = remember(refProvider) {
        TilesOverlay(refProvider, context).apply {
            loadingBackgroundColor = android.graphics.Color.TRANSPARENT
            loadingLineColor = android.graphics.Color.TRANSPARENT
        }
    }

    val darkTransitFilter = remember {
        ColorMatrixColorFilter(
            ColorMatrix(
                floatArrayOf(
                    -0.84f, 0f, 0f, 0f, 224f,
                    0f, -0.84f, 0f, 0f, 228f,
                    0f, 0f, -0.78f, 0f, 236f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            ),
        )
    }

    val mapView = remember {
        Configuration.getInstance().apply {
            userAgentValue = "Mozilla/5.0 (Linux; Android 14) StageLogJP/2.2"
            osmdroidBasePath = File(context.cacheDir, "osmdroid")
            osmdroidTileCache = File(context.cacheDir, "osmdroid/tiles")
        }
        MapView(context).apply {
            setTileSource(GOOGLE_JA_TRANSIT_SOURCE)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            isTilesScaledToDpi = false
            tilesScaleFactor = 1.0f
            minZoomLevel = 2.0
            maxZoomLevel = 19.0
            controller.setZoom(9.0)
            controller.setCenter(GeoPoint(35.6812, 139.7671))
            setOnTouchListener { view, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE ->
                        view.parent?.requestDisallowInterceptTouchEvent(true)
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                        view.parent?.requestDisallowInterceptTouchEvent(false)
                }
                false
            }
        }
    }

    DisposableEffect(mapView) {
        mapView.onResume()
        onDispose {
            mapView.onPause()
            mapView.onDetach()
        }
    }

    // Persistent overlay caches so tapping markers never tears down tiles or redraws unchanged pins
    val markerCache = remember { mutableMapOf<String, Marker>() }
    val drawableCache = remember { mutableMapOf<String, BitmapDrawable>() }
    var activeRefOverlay by remember { mutableStateOf<TilesOverlay?>(null) }
    var activeRouteOverlay by remember { mutableStateOf<Polyline?>(null) }
    var lastRouteSig by remember { mutableStateOf("") }
    var lastCameraKey by remember { mutableStateOf<String?>(null) }
    var lastThemeKey by remember { mutableStateOf("") }

    Box(
        modifier = modifier
            .background(if (isDark) Color(0xFF1A1C22) else Color(0xFFEFF1F4)),
    ) {
        AndroidView(
            factory = { mapView },
            update = { mv ->
                val density = context.resources.displayMetrics.density
                val themeSig = "$isDark|$accentArgb|$surfaceArgb"
                if (lastThemeKey != themeSig) {
                    drawableCache.clear()
                    lastThemeKey = themeSig
                }

                // 1) Base & reference tile layers (Google JA Transit default, or Esri Minimal Gray on toggle)
                val targetBase = when {
                    !useMinimalGrayMap -> GOOGLE_JA_TRANSIT_SOURCE
                    isDark -> ESRI_DARK_BASE
                    else -> ESRI_LIGHT_BASE
                }
                if (mv.tileProvider.tileSource.name() != targetBase.name()) {
                    mv.setTileSource(targetBase)
                    mv.tilesScaleFactor = if (useMinimalGrayMap) 1.2f else 1.0f
                    mv.maxZoomLevel = if (useMinimalGrayMap) 16.0 else 19.0
                }
                mv.overlayManager.tilesOverlay.setColorFilter(
                    if (!useMinimalGrayMap && isDark) darkTransitFilter else null,
                )
                if (useMinimalGrayMap) {
                    if (activeRefOverlay !== refOverlay) {
                        activeRefOverlay?.let { mv.overlays.remove(it) }
                        mv.overlays.add(0, refOverlay)
                        activeRefOverlay = refOverlay
                    }
                } else if (activeRefOverlay != null) {
                    mv.overlays.remove(activeRefOverlay)
                    activeRefOverlay = null
                }

                // 2) Route polyline (only rebuild when route points or theme actually change)
                val routeSig = routePins.joinToString("|") { "${it.venueId}:${it.latitude}:${it.longitude}" } + "|$accentArgb"
                if (routeSig != lastRouteSig) {
                    activeRouteOverlay?.let { mv.overlays.remove(it) }
                    activeRouteOverlay = if (routePins.size >= 2) {
                        Polyline(mv).apply {
                            setPoints(routePins.map { GeoPoint(it.latitude, it.longitude) })
                            outlinePaint.color = android.graphics.Color.argb(
                                135,
                                android.graphics.Color.red(accentArgb),
                                android.graphics.Color.green(accentArgb),
                                android.graphics.Color.blue(accentArgb),
                            )
                            outlinePaint.strokeWidth = 2.6f * density
                            outlinePaint.strokeCap = Paint.Cap.ROUND
                            outlinePaint.pathEffect = android.graphics.DashPathEffect(
                                floatArrayOf(10f * density, 7f * density),
                                0f,
                            )
                        }.also { line ->
                            val insertIdx = if (mv.overlays.isNotEmpty()) 1 else 0
                            mv.overlays.add(insertIdx, line)
                        }
                    } else {
                        null
                    }
                    lastRouteSig = routeSig
                }

                // 3) Incremental marker updates (reuse existing Marker objects & cached Bitmaps)
                val currentIds = pins.map { it.venueId }.toSet()
                val staleIds = markerCache.keys.filter { it !in currentIds }
                staleIds.forEach { staleId ->
                    markerCache.remove(staleId)?.let { mv.overlays.remove(it) }
                }

                var focusedMarkerToRaise: Marker? = null
                pins.forEach { pin ->
                    val isFocused = focusedPin?.venueId == pin.venueId
                    val cacheKey = "${pin.venueId}|${pin.venueName}|${pin.visitCount}|${pin.customIcon.orEmpty()}|$isFocused"
                    val pinDrawable = drawableCache.getOrPut(cacheKey) {
                        if (isFocused) {
                            createCapsulePinDrawable(
                                context = context,
                                label = pin.venueName,
                                count = pin.visitCount,
                                customIcon = pin.customIcon,
                                isFocused = true,
                                accentArgb = accentArgb,
                                surfaceArgb = surfaceArgb,
                                inkArgb = inkArgb,
                                lineArgb = lineArgb,
                            )
                        } else {
                            createCompactBadgePinDrawable(
                                context = context,
                                count = pin.visitCount,
                                customIcon = pin.customIcon,
                                accentArgb = accentArgb,
                                surfaceArgb = surfaceArgb,
                            )
                        }
                    }

                    val marker = markerCache.getOrPut(pin.venueId) {
                        Marker(mv).apply {
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                            mv.overlays.add(this)
                        }
                    }
                    marker.position = GeoPoint(pin.latitude, pin.longitude)
                    marker.title = pin.venueName
                    marker.snippet = "${pin.city} · ${pin.visitCount} 场"
                    if (marker.icon !== pinDrawable) {
                        marker.icon = pinDrawable
                    }
                    marker.setOnMarkerClickListener { _, _ ->
                        onSelectPin(pin)
                        true
                    }
                    if (isFocused) {
                        focusedMarkerToRaise = marker
                    }
                }

                // Bring focused marker to front so its capsule always renders above other dots
                focusedMarkerToRaise?.let { topMarker ->
                    if (mv.overlays.lastOrNull() !== topMarker) {
                        mv.overlays.remove(topMarker)
                        mv.overlays.add(topMarker)
                    }
                }

                // 4) Smooth camera glide ONLY when camera target actually changes
                val cameraKey = focusedPin?.let { "PIN:${it.venueId}" }
                    ?: "ALL:${pins.joinToString(",") { it.venueId }}"
                if (cameraKey != lastCameraKey) {
                    val isInitialCamera = lastCameraKey == null
                    lastCameraKey = cameraKey
                    when {
                        focusedPin != null -> {
                            val targetZoom = mv.zoomLevelDouble.coerceIn(11.8, 13.8)
                            mv.controller.animateTo(
                                GeoPoint(focusedPin.latitude, focusedPin.longitude),
                                targetZoom,
                                500L,
                            )
                        }
                        pins.size == 1 -> {
                            val pt = GeoPoint(pins.first().latitude, pins.first().longitude)
                            if (isInitialCamera) {
                                mv.controller.setZoom(12.2)
                                mv.controller.setCenter(pt)
                            } else {
                                mv.controller.animateTo(pt, 12.2, 480L)
                            }
                        }
                        pins.size > 1 -> {
                            val minLat = pins.minOf { it.latitude }
                            val maxLat = pins.maxOf { it.latitude }
                            val minLon = pins.minOf { it.longitude }
                            val maxLon = pins.maxOf { it.longitude }
                            val latPad = ((maxLat - minLat) * 0.42).coerceIn(0.06, 0.45)
                            val lonPad = ((maxLon - minLon) * 0.42).coerceIn(0.06, 0.45)
                            val bbox = BoundingBox(maxLat + latPad, maxLon + lonPad, minLat - latPad, minLon - lonPad)
                            mv.post {
                                runCatching {
                                    mv.zoomToBoundingBox(bbox, !isInitialCamera, (48 * density).toInt())
                                }
                            }
                        }
                    }
                }
                mv.invalidate()
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

private fun createCompactBadgePinDrawable(
    context: Context,
    count: Int,
    customIcon: String?,
    accentArgb: Int,
    surfaceArgb: Int,
): BitmapDrawable {
    val d = context.resources.displayMetrics.density
    val badgeSize = 26f * d
    val haloSize = 38f * d
    val bmpSize = haloSize.roundToInt().coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(bmpSize, bmpSize, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val cx = bmpSize / 2f
    val cy = bmpSize / 2f

    // Soft outer glow halo
    val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(
            48,
            android.graphics.Color.red(accentArgb),
            android.graphics.Color.green(accentArgb),
            android.graphics.Color.blue(accentArgb),
        )
    }
    canvas.drawCircle(cx, cy, haloSize / 2f - 1f * d, haloPaint)

    // Crisp white ring + accent core (or white card when showing custom emoji)
    val hasEmoji = !customIcon.isNullOrBlank()
    val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (hasEmoji) surfaceArgb else accentArgb
        setShadowLayer(2.5f * d, 0f, 1.2f * d, android.graphics.Color.argb(55, 0, 0, 0))
    }
    canvas.drawCircle(cx, cy, badgeSize / 2f, corePaint)

    val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * d
        color = if (hasEmoji) accentArgb else android.graphics.Color.WHITE
    }
    canvas.drawCircle(cx, cy, badgeSize / 2f, ringPaint)

    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = if (hasEmoji) 12.5f * d else 11f * d
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val label = if (hasEmoji) customIcon!! else count.toString()
    val fm = textPaint.fontMetrics
    val textY = cy - (fm.ascent + fm.descent) / 2f
    canvas.drawText(label, cx, textY, textPaint)

    return BitmapDrawable(context.resources, bitmap)
}

private fun createCapsulePinDrawable(
    context: Context,
    label: String,
    count: Int,
    customIcon: String? = null,
    isFocused: Boolean,
    accentArgb: Int,
    surfaceArgb: Int,
    inkArgb: Int,
    lineArgb: Int,
): BitmapDrawable {
    val d = context.resources.displayMetrics.density
    val shortName = if (label.length > 14) label.take(13) + "…" else label
    val prefix = customIcon?.takeIf { it.isNotBlank() }
    val displayText = if (prefix != null) "$prefix $shortName · $count" else "$shortName · $count"

    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isFocused) android.graphics.Color.WHITE else inkArgb
        textSize = 11f * d
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val textWidth = textPaint.measureText(displayText)
    val dotSize = if (prefix != null) 0f else 7f * d
    val padH = 9f * d
    val gap = if (prefix != null) 0f else 5f * d
    val pillH = 26f * d
    val pillW = padH + dotSize + gap + textWidth + padH
    val shadowPad = 4f * d

    val bmpW = (pillW + shadowPad * 2).roundToInt().coerceAtLeast(1)
    val bmpH = (pillH + shadowPad * 2).roundToInt().coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)

    val rect = RectF(shadowPad, shadowPad, shadowPad + pillW, shadowPad + pillH)
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isFocused) accentArgb else surfaceArgb
        setShadowLayer(3f * d, 0f, 1.5f * d, android.graphics.Color.argb(46, 0, 0, 0))
    }
    canvas.drawRoundRect(rect, pillH / 2f, pillH / 2f, bgPaint)

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f * d
        color = if (isFocused) accentArgb else lineArgb
    }
    canvas.drawRoundRect(rect, pillH / 2f, pillH / 2f, borderPaint)

    if (prefix == null) {
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isFocused) android.graphics.Color.WHITE else accentArgb
        }
        val dotCx = rect.left + padH + dotSize / 2f
        val dotCy = rect.centerY()
        canvas.drawCircle(dotCx, dotCy, dotSize / 2f, dotPaint)
    }

    val fm = textPaint.fontMetrics
    val textY = rect.centerY() - (fm.ascent + fm.descent) / 2f
    canvas.drawText(displayText, rect.left + padH + dotSize + gap, textY, textPaint)

    return BitmapDrawable(context.resources, bitmap)
}

@Composable
private fun FootprintEditorialPreviewCanvas(
    pins: List<FootprintPin>,
    showRoutes: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalStageLogColors.current
    val strings = LocalStageLogStrings.current
    val seaColor = if (colors.isDark) Color(0xFF151923) else Color(0xFFEAF0F6)
    val landColor = if (colors.isDark) Color(0xFF212633) else Color(0xFFF9F9FA)
    val roadColor = if (colors.isDark) Color(0xFF2E3546) else Color(0xFFE3E7EE)

    BoxWithConstraints(
        modifier = modifier.background(seaColor),
    ) {
        val wDp = maxWidth
        val hDp = maxHeight
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Subtle pale Japan archipelago silhouette for realistic GSI Pale preview
            val honshu = Path().apply {
                moveTo(size.width * 0.14f, size.height * 0.72f)
                cubicTo(size.width * 0.30f, size.height * 0.64f, size.width * 0.44f, size.height * 0.56f, size.width * 0.58f, size.height * 0.50f)
                cubicTo(size.width * 0.72f, size.height * 0.44f, size.width * 0.80f, size.height * 0.28f, size.width * 0.84f, size.height * 0.14f)
                lineTo(size.width * 0.90f, size.height * 0.18f)
                cubicTo(size.width * 0.86f, size.height * 0.36f, size.width * 0.78f, size.height * 0.54f, size.width * 0.66f, size.height * 0.64f)
                cubicTo(size.width * 0.52f, size.height * 0.72f, size.width * 0.34f, size.height * 0.78f, size.width * 0.18f, size.height * 0.80f)
                close()
            }
            drawPath(honshu, color = landColor)
            drawPath(honshu, color = roadColor, style = Stroke(width = 1.2.dp.toPx()))

            // Subtle Shinkansen / highway pale contour lines
            drawLine(
                color = roadColor.copy(alpha = 0.7f),
                start = Offset(size.width * 0.22f, size.height * 0.74f),
                end = Offset(size.width * 0.78f, size.height * 0.34f),
                strokeWidth = 1.dp.toPx(),
            )
            drawLine(
                color = roadColor.copy(alpha = 0.45f),
                start = Offset(0f, size.height * 0.52f),
                end = Offset(size.width, size.height * 0.52f),
                strokeWidth = 0.8.dp.toPx(),
            )
            drawLine(
                color = roadColor.copy(alpha = 0.45f),
                start = Offset(size.width * 0.58f, 0f),
                end = Offset(size.width * 0.58f, size.height),
                strokeWidth = 0.8.dp.toPx(),
            )

            if (pins.isEmpty()) return@Canvas

            val minLon = 134.4
            val maxLon = 141.0
            val minLat = 33.8
            val maxLat = 36.8

            val pts = pins.map { pin ->
                val nx = ((pin.longitude - minLon) / (maxLon - minLon)).toFloat().coerceIn(0.14f, 0.86f)
                val ny = (1.0 - (pin.latitude - minLat) / (maxLat - minLat)).toFloat().coerceIn(0.20f, 0.82f)
                Offset(size.width * nx, size.height * ny)
            }

            if (showRoutes && pts.size >= 2) {
                val routePath = Path().apply {
                    moveTo(pts.first().x, pts.first().y)
                    for (i in 1 until pts.size) {
                        val prev = pts[i - 1]
                        val curr = pts[i]
                        val midX = (prev.x + curr.x) / 2f
                        val midY = (prev.y + curr.y) / 2f - 18.dp.toPx()
                        quadraticTo(midX, midY, curr.x, curr.y)
                    }
                }
                drawPath(
                    path = routePath,
                    color = colors.accent.copy(alpha = 0.55f),
                    style = Stroke(
                        width = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)),
                    ),
                )
            }

            pts.forEach { pt ->
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.accent.copy(alpha = 0.28f), Color.Transparent),
                        center = pt,
                        radius = 22.dp.toPx(),
                    ),
                    radius = 22.dp.toPx(),
                    center = pt,
                )
            }
        }

        // Render real Compose capsule pills on preview canvas
        val minLon = 134.4
        val maxLon = 141.0
        val minLat = 33.8
        val maxLat = 36.8
        pins.forEachIndexed { idx, pin ->
            val nx = ((pin.longitude - minLon) / (maxLon - minLon)).toFloat().coerceIn(0.14f, 0.78f)
            val ny = (1.0 - (pin.latitude - minLat) / (maxLat - minLat)).toFloat().coerceIn(0.20f, 0.80f)
            val isLead = idx == 0
            val ySpreadOffset = when (idx) {
                0 -> (-24).dp
                1 -> 12.dp
                2 -> (-6).dp
                else -> (-13).dp
            }
            Surface(
                shape = CircleShape,
                color = if (isLead) colors.accent else colors.surface,
                border = BorderStroke(0.8.dp, if (isLead) colors.accent else colors.line),
                shadowElevation = 4.dp,
                modifier = Modifier.offset(
                    x = wDp * nx - 44.dp,
                    y = hDp * ny + ySpreadOffset,
                ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (isLead) colors.accentInk else colors.accent),
                    )
                    Text(
                        text = "${pin.venueName.take(14)} · ${pin.visitCount}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = if (isLead) colors.accentInk else colors.ink,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private val previewPins = listOf(
    FootprintPin("tokyo-dome", "Tokyo Dome", "Tokyo", "Japan", 35.7056, 139.7519, 4, "JP-13", "2026-10-18"),
    FootprintPin("k-arena-yokohama", "K-Arena", "Yokohama", "Japan", 35.4646, 139.6305, 2, "JP-14", "2026-03-14"),
    FootprintPin("belluna-dome", "Belluna Dome", "Tokorozawa", "Japan", 35.7684, 139.4205, 2, "JP-11", "2026-06-21"),
    FootprintPin("osaka-jo-hall", "Osaka-Jo Hall", "Osaka", "Japan", 34.6901, 135.5300, 1, "JP-27", "2026-01-25"),
)

private val previewPrefCounts = mapOf(
    "JP-13" to 5,
    "JP-14" to 3,
    "JP-11" to 2,
    "JP-12" to 2,
    "JP-27" to 2,
    "JP-23" to 1,
    "JP-40" to 1,
)

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Explore Footprint Pale Map")
@Composable
fun ExploreFootprintPreview() {
    StageLogTheme(mode = StageLogThemeMode.CLASSIC) {
        Surface(color = LocalStageLogColors.current.canvas) {
            ExploreScreen(
                state = ExploreUiState(
                    activeTab = ExploreSubTab.FOOTPRINT,
                    pins = previewPins,
                    routePins = previewPins.reversed(),
                    prefectureCounts = previewPrefCounts,
                    unlockedCities = listOf("Tokyo", "Yokohama", "Tokorozawa", "Osaka"),
                    mappedEventCount = 9,
                ),
                onTabSelected = {},
                onSearchQueryChange = {},
                onQuickAddAtBuiltInVenue = {},
                onQuickAddAtOnlineVenue = {},
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Explore Japan 47 Conquest")
@Composable
fun ExploreJapan47Preview() {
    StageLogTheme(mode = StageLogThemeMode.CLASSIC) {
        Surface(color = LocalStageLogColors.current.canvas) {
            ExploreScreen(
                state = ExploreUiState(
                    activeTab = ExploreSubTab.JAPAN_47,
                    pins = previewPins,
                    routePins = previewPins.reversed(),
                    prefectureCounts = previewPrefCounts,
                    unlockedCities = listOf("Tokyo", "Yokohama", "Tokorozawa", "Osaka"),
                    mappedEventCount = 9,
                ),
                onTabSelected = {},
                onSearchQueryChange = {},
                onQuickAddAtBuiltInVenue = {},
                onQuickAddAtOnlineVenue = {},
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Explore Footprint Night")
@Composable
fun ExploreFootprintNightPreview() {
    StageLogTheme(mode = StageLogThemeMode.NIGHT) {
        Surface(color = LocalStageLogColors.current.canvas) {
            ExploreScreen(
                state = ExploreUiState(
                    activeTab = ExploreSubTab.FOOTPRINT,
                    pins = previewPins,
                    routePins = previewPins.reversed(),
                    prefectureCounts = previewPrefCounts,
                    unlockedCities = listOf("Tokyo", "Yokohama", "Tokorozawa", "Osaka"),
                    mappedEventCount = 9,
                ),
                onTabSelected = {},
                onSearchQueryChange = {},
                onQuickAddAtBuiltInVenue = {},
                onQuickAddAtOnlineVenue = {},
            )
        }
    }
}
