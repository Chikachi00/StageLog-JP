package com.chikachi.stagelog.feature.events

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Search
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.chikachi.stagelog.core.designsystem.LocalStageLogColors
import com.chikachi.stagelog.core.designsystem.StageLogTheme
import com.chikachi.stagelog.core.designsystem.StageLogThemeMode
import com.chikachi.stagelog.core.model.BuiltInVenue
import com.chikachi.stagelog.core.network.OnlineVenueResult

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventEditorScreen(
    state: EventEditorUiState,
    onBack: () -> Unit,
    onUpdateField: ((EventEditorUiState) -> EventEditorUiState) -> Unit,
    onVenueQueryChange: (String) -> Unit,
    onSelectVenue: (BuiltInVenue) -> Unit,
    onSelectOnlineVenue: (OnlineVenueResult) -> Unit = {},
    onSave: () -> Unit,
) {
    val colors = LocalStageLogColors.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var showVenueSheet by remember { mutableStateOf(false) }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var showFullScreenPhoto by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            isProcessingPhoto = true
            val dataUrl = withContext(Dispatchers.IO) {
                compressTicketPhotoToDataUrl(context, uri)
            }
            if (!dataUrl.isNullOrBlank()) {
                onUpdateField { it.copy(imageUrl = dataUrl) }
            }
            isProcessingPhoto = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = colors.canvas,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.canvas,
                    titleContentColor = colors.ink,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Text(
                        text = if (state.editingId == null) "新增参战记录" else "编辑参战记录",
                        style = MaterialTheme.typography.titleMedium,
                    )
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!state.errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                ) {
                    Text(
                        text = state.errorMessage,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            EditorSectionCard(title = "基本信息") {
                OutlinedTextField(
                    value = state.title,
                    onValueChange = { v -> onUpdateField { it.copy(title = v) } },
                    label = { Text("演出标题 *") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = state.artist,
                    onValueChange = { v -> onUpdateField { it.copy(artist = v) } },
                    label = { Text("艺人 / 团体 *") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = state.date,
                        onValueChange = { v -> onUpdateField { it.copy(date = v) } },
                        label = { Text("日期 (YYYY-MM-DD)") },
                        modifier = Modifier.weight(1.2f),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = state.doorsOpenTime,
                        onValueChange = { v -> onUpdateField { it.copy(doorsOpenTime = v) } },
                        label = { Text("开场") },
                        placeholder = { Text("16:30") },
                        modifier = Modifier.weight(0.9f),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = state.startTime,
                        onValueChange = { v -> onUpdateField { it.copy(startTime = v) } },
                        label = { Text("开演") },
                        placeholder = { Text("18:00") },
                        modifier = Modifier.weight(0.9f),
                        singleLine = true,
                    )
                }
            }

            EditorSectionCard(title = "会场与票种") {
                OutlinedButton(
                    onClick = { showVenueSheet = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Outlined.Place, contentDescription = null)
                    Text(
                        text = if (state.venueName.isBlank()) "搜索全球场馆（内置库 + 在线地图）" else "已选：${state.venueName}（点击更换）",
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
                OutlinedTextField(
                    value = state.venueName,
                    onValueChange = { v -> onUpdateField { it.copy(venueName = v, venueId = "") } },
                    label = { Text("会场名称 *") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = state.city,
                        onValueChange = { v -> onUpdateField { it.copy(city = v) } },
                        label = { Text("城市") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = state.ticketType,
                        onValueChange = { v -> onUpdateField { it.copy(ticketType = v) } },
                        label = { Text("票种") },
                        placeholder = { Text("FC 先行 / VIP") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                }
            }

            EditorSectionCard(title = "座位与备注") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.seatGate,
                        onValueChange = { v -> onUpdateField { it.copy(seatGate = v) } },
                        label = { Text("Gate") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = state.seatLevel,
                        onValueChange = { v -> onUpdateField { it.copy(seatLevel = v) } },
                        label = { Text("楼层/区域") },
                        modifier = Modifier.weight(1.3f),
                        singleLine = true,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.seatBlock,
                        onValueChange = { v -> onUpdateField { it.copy(seatBlock = v) } },
                        label = { Text("Block") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = state.seatRow,
                        onValueChange = { v -> onUpdateField { it.copy(seatRow = v) } },
                        label = { Text("排 Row") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = state.seatNumber,
                        onValueChange = { v -> onUpdateField { it.copy(seatNumber = v) } },
                        label = { Text("座号") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                }
                OutlinedTextField(
                    value = state.notes,
                    onValueChange = { v -> onUpdateField { it.copy(notes = v) } },
                    label = { Text("现场感想 / 备注") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp),
                    maxLines = 4,
                )
            }

            EditorSectionCard(title = "票根 / 现场打卡照（自动压缩并云端同步）") {
                if (state.imageUrl.isNotBlank()) {
                    AsyncImage(
                        model = state.imageUrl,
                        contentDescription = "Ticket or live photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showFullScreenPhoto = true },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        enabled = !isProcessingPhoto,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AddPhotoAlternate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (isProcessingPhoto) "压缩处理中..."
                            else if (state.imageUrl.isNotBlank()) "更换票根/现场照"
                            else "选择票根/现场照",
                        )
                    }
                    if (state.imageUrl.isNotBlank()) {
                        TextButton(
                            onClick = { onUpdateField { it.copy(imageUrl = "") } },
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Remove photo",
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("移除")
                        }
                    }
                }
            }

            Button(
                onClick = onSave,
                enabled = !state.isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.accentInk,
                ),
            ) {
                Text(
                    text = if (state.isSaving) "保存中..." else "保存票根记录",
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    // Edge-to-Edge root-window full-screen photo viewer (avoids HyperOS Dialog punch-hole clipping)
    BackHandler(enabled = showFullScreenPhoto) {
        showFullScreenPhoto = false
    }
    val lightboxEasing = remember { CubicBezierEasing(0.32f, 0.72f, 0f, 1f) }
    AnimatedVisibility(
        visible = showFullScreenPhoto && state.imageUrl.isNotBlank(),
        enter = fadeIn(tween(240, easing = lightboxEasing)) + scaleIn(tween(300, easing = lightboxEasing), initialScale = 0.94f),
        exit = fadeOut(tween(180, easing = lightboxEasing)) + scaleOut(tween(200, easing = lightboxEasing), targetScale = 0.96f),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.95f))
                .clickable { showFullScreenPhoto = false },
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = state.imageUrl,
                contentDescription = "Full-screen ticket photo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
            )
            Surface(
                onClick = { showFullScreenPhoto = false },
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.16f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(16.dp)
                    .size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
    }

    if (showVenueSheet) {
        ModalBottomSheet(
            onDismissRequest = { showVenueSheet = false },
            containerColor = colors.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "混合场馆搜索（内置库 + 在线地图）",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                )
                OutlinedTextField(
                    value = state.venueQuery,
                    onValueChange = onVenueQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    placeholder = { Text("输入任意场馆，如 Zepp Shinjuku / 东京巨蛋 / 梅奔...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(400.dp),
                ) {
                    if (state.matchingVenues.isNotEmpty()) {
                        item(key = "section-builtin") {
                            Text(
                                text = "内置核心日本会场（带坐标与座位图）",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accent,
                                modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
                            )
                        }
                        items(state.matchingVenues, key = { it.id }) { venue ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelectVenue(venue)
                                        showVenueSheet = false
                                    }
                                    .padding(vertical = 10.dp),
                            ) {
                                Text(
                                    text = listOfNotNull(venue.name, venue.nameZh).joinToString(" · "),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.ink,
                                )
                                Text(
                                    text = listOfNotNull(venue.nameJa, venue.city, venue.region).joinToString(" / "),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.muted,
                                )
                            }
                            HorizontalDivider(color = colors.line)
                        }
                    }

                    if (state.venueQuery.trim().length >= 2) {
                        item(key = "section-online") {
                            Text(
                                text = if (state.isSearchingOnline) {
                                    "在线地图搜索中 (OpenStreetMap)..."
                                } else {
                                    "在线地图检索结果（选中自动填入经纬度）"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accent,
                                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                            )
                        }
                        if (!state.onlineSearchError.isNullOrBlank()) {
                            item(key = "online-err") {
                                Text(
                                    text = state.onlineSearchError,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.muted,
                                    modifier = Modifier.padding(vertical = 8.dp),
                                )
                            }
                        } else if (!state.isSearchingOnline && state.onlineVenues.isEmpty()) {
                            item(key = "online-empty") {
                                Text(
                                    text = "未搜到在线结果，可直接在表单输入自定义会场名",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.muted,
                                    modifier = Modifier.padding(vertical = 8.dp),
                                )
                            }
                        } else {
                            items(state.onlineVenues, key = { it.id }) { place ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onSelectOnlineVenue(place)
                                            showVenueSheet = false
                                        }
                                        .padding(vertical = 10.dp),
                                ) {
                                    Text(
                                        text = place.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.ink,
                                    )
                                    Text(
                                        text = "${place.subtitle} (${"%.3f".format(place.latitude)}, ${"%.3f".format(place.longitude)})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.muted,
                                    )
                                }
                                HorizontalDivider(color = colors.line)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    val colors = LocalStageLogColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.line),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = colors.accent,
            )
            content()
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Event Editor")
@Composable
fun EventEditorScreenPreview() {
    StageLogTheme(mode = StageLogThemeMode.CLASSIC) {
        EventEditorScreen(
            state = EventEditorUiState(
                title = "Roselia LIVE TOUR 2026「Rosenchor」",
                artist = "Roselia",
                date = "2026-10-18",
                doorsOpenTime = "17:00",
                startTime = "18:00",
                venueName = "Tokyo Dome",
                city = "Tokyo",
                ticketType = "VIP 升级席",
                seatGate = "22",
                seatLevel = "Arena",
                seatBlock = "C4",
                seatRow = "5",
                seatNumber = "11",
            ),
            onBack = {},
            onUpdateField = {},
            onVenueQueryChange = {},
            onSelectVenue = {},
            onSave = {},
        )
    }
}

private fun compressTicketPhotoToDataUrl(context: android.content.Context, uri: Uri): String? = runCatching {
    val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
    val maxDim = 760
    var sampleSize = 1
    while (bounds.outWidth / sampleSize > maxDim * 2 || bounds.outHeight / sampleSize > maxDim * 2) {
        sampleSize *= 2
    }
    val decoded = BitmapFactory.decodeByteArray(
        rawBytes,
        0,
        rawBytes.size,
        BitmapFactory.Options().apply { inSampleSize = sampleSize },
    ) ?: return null

    val scale = minOf(maxDim.toFloat() / decoded.width.coerceAtLeast(1), maxDim.toFloat() / decoded.height.coerceAtLeast(1), 1f)
    val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
    val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
    val scaled = if (scale < 1f) Bitmap.createScaledBitmap(decoded, targetW, targetH, true) else decoded
    if (scaled !== decoded) decoded.recycle()

    val out = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG, 74, out)
    scaled.recycle()
    val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    "data:image/jpeg;base64,$b64"
}.getOrNull()
