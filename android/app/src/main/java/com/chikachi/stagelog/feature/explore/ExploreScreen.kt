package com.chikachi.stagelog.feature.explore

import android.graphics.drawable.GradientDrawable
import android.view.MotionEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.chikachi.stagelog.core.designsystem.LocalStageLogColors
import com.chikachi.stagelog.core.designsystem.StageLogTheme
import com.chikachi.stagelog.core.designsystem.StageLogThemeMode
import com.chikachi.stagelog.core.model.BuiltInVenue
import com.chikachi.stagelog.core.network.OnlineVenueResult
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.io.File

@Composable
fun ExploreScreen(
    state: ExploreUiState,
    onTabSelected: (ExploreSubTab) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onQuickAddAtBuiltInVenue: (BuiltInVenue) -> Unit,
    onQuickAddAtOnlineVenue: (OnlineVenueResult) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalStageLogColors.current
    var focusedPin by remember { mutableStateOf<FootprintPin?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "sub-tabs") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "足迹与会场",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.ink,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = state.activeTab == ExploreSubTab.FOOTPRINT,
                        onClick = { onTabSelected(ExploreSubTab.FOOTPRINT) },
                        leadingIcon = { Icon(Icons.Outlined.Map, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("足迹图") },
                    )
                    FilterChip(
                        selected = state.activeTab == ExploreSubTab.VENUES,
                        onClick = { onTabSelected(ExploreSubTab.VENUES) },
                        leadingIcon = { Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("全网搜馆") },
                    )
                }
            }
        }

        if (state.activeTab == ExploreSubTab.FOOTPRINT) {
            item(key = "footprint-map-card") {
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
                            Text(
                                text = "EAST ASIA FOOTPRINT · 参战坐标图",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accent,
                            )
                            Text(
                                text = "${state.unlockedCities.size} 城 · ${state.pins.size} 会场",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.muted,
                            )
                        }

                        FootprintInteractiveMap(
                            pins = state.pins,
                            focusedPin = focusedPin,
                            onSelectPin = { focusedPin = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(290.dp),
                        )

                        focusedPin?.let { selected ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.surfaceSubtle,
                                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = selected.venueName,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            color = colors.ink,
                                        )
                                        Text(
                                            text = "${selected.city}, ${selected.country}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.muted,
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = colors.accentSoft,
                                    ) {
                                        Text(
                                            text = "${selected.visitCount} 场",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = colors.accent,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                        }

                        if (state.unlockedCities.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                state.unlockedCities.forEach { city ->
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = colors.accentSoft,
                                    ) {
                                        Text(
                                            text = city,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.accent,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                }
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
                        border = BorderStroke(1.dp, colors.line),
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
                    Surface(
                        onClick = { focusedPin = pin },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surface,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (focusedPin?.venueId == pin.venueId) colors.accent else colors.line,
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pin.venueName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colors.ink,
                                )
                                Text(
                                    text = "${pin.city}, ${pin.country} · ${"%.2f".format(pin.latitude)}, ${"%.2f".format(pin.longitude)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.muted,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = colors.accentSoft,
                            ) {
                                Text(
                                    text = "${pin.visitCount} 场",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colors.accent,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Hybrid Venue Search Hub (Built-in + Online Map POI)
            item(key = "venue-search-box") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchQueryChange,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        placeholder = { Text("搜全球任意场馆：Zepp Shinjuku / 东京巨蛋 / 梅奔...") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    )
                    Text(
                        text = "0ms 本地匹配 38 所核心日本会场 + 实时检索全球 OpenStreetMap 场馆（免 Key 免费，选中自动填坐标）",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.muted,
                    )
                }
            }

            if (state.searchQuery.trim().length >= 2) {
                item(key = "online-section-header") {
                    Text(
                        text = if (state.isSearchingOnline) "在线地图检索中..." else "在线地图检索结果 (Photon / OSM)",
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
                    border = BorderStroke(1.dp, colors.line),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = listOfNotNull(venue.name, venue.nameZh).joinToString(" · "),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.ink,
                            )
                            Text(
                                text = listOfNotNull(venue.nameJa, venue.city, venue.category.uppercase()).joinToString(" / "),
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

@Composable
private fun FootprintInteractiveMap(
    pins: List<FootprintPin>,
    focusedPin: FootprintPin?,
    onSelectPin: (FootprintPin) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (LocalInspectionMode.current) {
        FootprintRadarCanvas(pins = pins, modifier = modifier)
        return
    }

    val context = LocalContext.current
    val colors = LocalStageLogColors.current
    val isDark = colors.isDark
    val accentArgb = colors.accent.toArgb()
    val strokeArgb = colors.surface.toArgb()

    val tileSource = remember(isDark) {
        if (isDark) {
            XYTileSource(
                "CartoDarkMatter",
                0,
                19,
                256,
                ".png",
                arrayOf(
                    "https://a.basemaps.cartocdn.com/dark_all/",
                    "https://b.basemaps.cartocdn.com/dark_all/",
                    "https://c.basemaps.cartocdn.com/dark_all/",
                ),
                "© OpenStreetMap contributors © CARTO",
            )
        } else {
            XYTileSource(
                "CartoVoyager",
                0,
                19,
                256,
                ".png",
                arrayOf(
                    "https://a.basemaps.cartocdn.com/rastertiles/voyager/",
                    "https://b.basemaps.cartocdn.com/rastertiles/voyager/",
                    "https://c.basemaps.cartocdn.com/rastertiles/voyager/",
                ),
                "© OpenStreetMap contributors © CARTO",
            )
        }
    }

    val mapView = remember {
        Configuration.getInstance().apply {
            userAgentValue = "StageLogJP/2.0 (Android)"
            osmdroidBasePath = File(context.cacheDir, "osmdroid")
            osmdroidTileCache = File(context.cacheDir, "osmdroid/tiles")
        }
        MapView(context).apply {
            setMultiTouchControls(true)
            isTilesScaledToDpi = true
            minZoomLevel = 3.0
            maxZoomLevel = 18.0
            controller.setZoom(5.6)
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

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceSubtle),
    ) {
        AndroidView(
            factory = { mapView },
            update = { mv ->
                if (mv.tileProvider.tileSource.name() != tileSource.name()) {
                    mv.setTileSource(tileSource)
                }
                mv.overlays.clear()
                val density = context.resources.displayMetrics.density
                pins.forEach { pin ->
                    val sizePx = ((16 + pin.visitCount.coerceAtMost(6) * 2) * density).toInt()
                    val pinDrawable = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(accentArgb)
                        setStroke((2.5f * density).toInt(), strokeArgb)
                        setSize(sizePx, sizePx)
                    }
                    val marker = Marker(mv).apply {
                        position = GeoPoint(pin.latitude, pin.longitude)
                        title = pin.venueName
                        snippet = "${pin.city} · ${pin.visitCount} 场"
                        icon = pinDrawable
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        setOnMarkerClickListener { _, _ ->
                            onSelectPin(pin)
                            true
                        }
                    }
                    mv.overlays.add(marker)
                }

                when {
                    focusedPin != null -> {
                        mv.controller.animateTo(GeoPoint(focusedPin.latitude, focusedPin.longitude), 13.5, 400L)
                    }
                    pins.size == 1 -> {
                        mv.controller.setZoom(12.5)
                        mv.controller.setCenter(GeoPoint(pins.first().latitude, pins.first().longitude))
                    }
                    pins.size > 1 -> {
                        val north = pins.maxOf { it.latitude } + 0.6
                        val south = pins.minOf { it.latitude } - 0.6
                        val east = pins.maxOf { it.longitude } + 0.6
                        val west = pins.minOf { it.longitude } - 0.6
                        mv.post {
                            runCatching {
                                mv.zoomToBoundingBox(BoundingBox(north, east, south, west), false, (32 * density).toInt())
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

@Composable
private fun FootprintRadarCanvas(
    pins: List<FootprintPin>,
    modifier: Modifier = Modifier,
) {
    val colors = LocalStageLogColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceSubtle),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Subtle coordinate graticule
            val cols = 6
            val rows = 4
            for (i in 1 until cols) {
                val x = size.width * i / cols
                drawLine(colors.line.copy(alpha = 0.6f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            }
            for (j in 1 until rows) {
                val y = size.height * j / rows
                drawLine(colors.line.copy(alpha = 0.6f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }

            if (pins.isEmpty()) return@Canvas

            val minLon = (pins.minOf { it.longitude } - 2.5).coerceAtMost(128.0)
            val maxLon = (pins.maxOf { it.longitude } + 2.5).coerceAtLeast(143.0)
            val minLat = (pins.minOf { it.latitude } - 1.5).coerceAtMost(31.0)
            val maxLat = (pins.maxOf { it.latitude } + 1.5).coerceAtLeast(43.0)

            val padX = 24.dp.toPx()
            val padY = 20.dp.toPx()
            val drawW = (size.width - padX * 2).coerceAtLeast(1f)
            val drawH = (size.height - padY * 2).coerceAtLeast(1f)

            val mapped = pins.map { pin ->
                val nx = ((pin.longitude - minLon) / (maxLon - minLon)).toFloat().coerceIn(0f, 1f)
                val ny = (1.0 - (pin.latitude - minLat) / (maxLat - minLat)).toFloat().coerceIn(0f, 1f)
                Offset(padX + nx * drawW, padY + ny * drawH) to pin
            }

            // Connect chronological/visited pins with subtle route lines
            for (i in 0 until mapped.lastIndex) {
                drawLine(
                    color = colors.accent.copy(alpha = 0.25f),
                    start = mapped[i].first,
                    end = mapped[i + 1].first,
                    strokeWidth = 2.dp.toPx(),
                )
            }

            mapped.forEach { (pt, pin) ->
                val radius = (5.dp + (pin.visitCount.coerceAtMost(5) * 1.4f).dp).toPx()
                drawCircle(color = colors.accent.copy(alpha = 0.22f), radius = radius * 1.9f, center = pt)
                drawCircle(color = colors.accent, radius = radius, center = pt)
                drawCircle(color = colors.surface, radius = radius * 0.35f, center = pt)
            }
        }
    }
}

private val previewPins = listOf(
    FootprintPin("tokyo-dome", "Tokyo Dome", "Tokyo", "Japan", 35.7056, 139.7519, 4),
    FootprintPin("k-arena-yokohama", "K-Arena Yokohama", "Yokohama", "Japan", 35.4646, 139.6305, 2),
    FootprintPin("belluna-dome", "Belluna Dome", "Tokorozawa", "Japan", 35.7684, 139.4205, 2),
    FootprintPin("osaka-jo-hall", "Osaka-Jo Hall", "Osaka", "Japan", 34.6901, 135.5300, 1),
)

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Explore Footprint")
@Composable
fun ExploreFootprintPreview() {
    StageLogTheme(mode = StageLogThemeMode.CLASSIC) {
        Surface(color = LocalStageLogColors.current.canvas) {
            ExploreScreen(
                state = ExploreUiState(
                    activeTab = ExploreSubTab.FOOTPRINT,
                    pins = previewPins,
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

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Explore Hybrid Venue Search")
@Composable
fun ExploreHybridSearchPreview() {
    StageLogTheme(mode = StageLogThemeMode.CLASSIC) {
        Surface(color = LocalStageLogColors.current.canvas) {
            ExploreScreen(
                state = ExploreUiState(
                    activeTab = ExploreSubTab.VENUES,
                    searchQuery = "Zepp",
                    onlineVenues = listOf(
                        OnlineVenueResult(
                            id = "osm:101",
                            name = "Zepp Shinjuku (TOKYO)",
                            subtitle = "Kabukicho · Shinjuku · Tokyo · Japan",
                            city = "Tokyo",
                            country = "Japan",
                            latitude = 35.6957,
                            longitude = 139.7005,
                        ),
                        OnlineVenueResult(
                            id = "osm:102",
                            name = "Zepp Haneda (TOKYO)",
                            subtitle = "Haneda Innovation City · Ota · Tokyo · Japan",
                            city = "Tokyo",
                            country = "Japan",
                            latitude = 35.5504,
                            longitude = 139.7544,
                        ),
                    ),
                    builtInVenues = listOf(
                        BuiltInVenue(
                            id = "zepp-divercity",
                            name = "Zepp DiverCity (TOKYO)",
                            nameJa = "Zepp DiverCity",
                            nameZh = "台场 Zepp",
                            city = "Tokyo",
                            country = "Japan",
                            category = "livehouse",
                            latitude = 35.6251,
                            longitude = 139.7755,
                        ),
                    ),
                    visitCountByVenue = mapOf("zepp-divercity" to 2),
                ),
                onTabSelected = {},
                onSearchQueryChange = {},
                onQuickAddAtBuiltInVenue = {},
                onQuickAddAtOnlineVenue = {},
            )
        }
    }
}
