package com.chikachi.stagelog

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.CalendarContract
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.material3.LinearProgressIndicator
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.SizeTransform
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.chikachi.stagelog.core.designsystem.FloatingNavItem
import com.chikachi.stagelog.core.designsystem.FloatingPillNavBar
import com.chikachi.stagelog.core.designsystem.LocalStageLogColors
import com.chikachi.stagelog.core.designsystem.LocalStageLogStrings
import com.chikachi.stagelog.core.designsystem.StageLogStrings
import com.chikachi.stagelog.core.designsystem.StageLogTheme
import com.chikachi.stagelog.core.designsystem.StageLogThemeMode
import com.chikachi.stagelog.core.model.SampleEvents
import com.chikachi.stagelog.core.network.ClipboardEventCandidate
import com.chikachi.stagelog.core.network.ImportedEventDraft
import com.chikachi.stagelog.core.network.JapanEventUrlParser
import com.chikachi.stagelog.core.network.SupabaseService
import com.chikachi.stagelog.feature.calendar.CalendarScreen
import com.chikachi.stagelog.feature.calendar.CalendarViewModel
import com.chikachi.stagelog.feature.events.EventEditorScreen
import com.chikachi.stagelog.feature.events.EventEditorViewModel
import com.chikachi.stagelog.feature.events.EventsScreen
import com.chikachi.stagelog.feature.events.EventsUiState
import com.chikachi.stagelog.feature.events.EventsViewModel
import com.chikachi.stagelog.feature.explore.ExploreScreen
import com.chikachi.stagelog.feature.explore.ExploreViewModel
import com.chikachi.stagelog.feature.insights.InsightsScreen
import com.chikachi.stagelog.feature.insights.InsightsViewModel
import com.chikachi.stagelog.feature.poster.SharePosterScreen
import com.chikachi.stagelog.feature.settings.AppIconSwitcher
import com.chikachi.stagelog.feature.settings.ProfileScreen
import com.chikachi.stagelog.feature.settings.SettingsScreen
import com.chikachi.stagelog.feature.settings.SettingsViewModel
import java.io.File
import javax.inject.Inject
import com.chikachi.stagelog.feature.tickets.TicketEditorScreen
import com.chikachi.stagelog.feature.tickets.TicketsScreen
import com.chikachi.stagelog.feature.tickets.TicketsViewModel
import dagger.hilt.android.AndroidEntryPoint
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class MainTab(
    val label: String,
    val icon: ImageVector,
    val activeIcon: ImageVector,
) {
    EVENTS("参战记录", Icons.Outlined.ConfirmationNumber, Icons.Filled.ConfirmationNumber),
    CALENDAR("日历", Icons.Outlined.CalendarMonth, Icons.Filled.CalendarMonth),
    TICKETS("票务", Icons.AutoMirrored.Outlined.ReceiptLong, Icons.AutoMirrored.Filled.ReceiptLong),
    EXPLORE("足迹", Icons.Outlined.Map, Icons.Filled.Map),
    INSIGHTS("洞察", Icons.Outlined.BarChart, Icons.Filled.BarChart);

    fun localizedLabel(strings: StageLogStrings): String = when (this) {
        EVENTS -> strings.tabEvents
        CALENDAR -> strings.tabCalendar
        TICKETS -> strings.tabTickets
        EXPLORE -> strings.tabExplore
        INSIGHTS -> strings.tabInsights
    }
}

private enum class RootRoute {
    SHELL,
    EDIT_EVENT,
    EDIT_TICKET,
    SHARE_POSTER,
    PROFILE,
    SETTINGS,
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var supabaseService: SupabaseService

    private var pendingSharedUrlState by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        supabaseService.handleDeepLink(intent)
        pendingSharedUrlState = extractSharedUrl(intent)
        setContent {
            StageLogRoot(
                initialSharedUrl = pendingSharedUrlState,
                onSharedUrlConsumed = { pendingSharedUrlState = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        supabaseService.handleDeepLink(intent)
        extractSharedUrl(intent)?.let { url ->
            pendingSharedUrlState = url
        }
    }

    private fun extractSharedUrl(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_SEND || intent.type != "text/plain") return null
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return null
        return JapanEventUrlParser.extractFirstUrl(text)
    }
}

private data class PendingMultiDayImport(
    val draft: ImportedEventDraft,
    val venueId: String,
    val lat: Double?,
    val lon: Double?,
)

private fun launchSystemCalendarInsert(
    context: Context,
    event: com.chikachi.stagelog.core.model.EventRecord,
    onFeedback: (String) -> Unit,
) {
    val parsedDate = runCatching { LocalDate.parse(event.date) }.getOrNull() ?: LocalDate.now()
    val timeStr = event.startTime.ifBlank { event.doorsOpenTime.ifBlank { "18:00" } }
    val parsedTime = runCatching { LocalTime.parse(timeStr) }.getOrNull() ?: LocalTime.of(18, 0)
    val tokyoZone = ZoneId.of("Asia/Tokyo")
    val startMillis = parsedDate.atTime(parsedTime).atZone(tokyoZone).toInstant().toEpochMilli()
    val endMillis = startMillis + 3 * 60 * 60 * 1000L

    val seatText = event.seat.formatCompact()
    val description = buildList {
        if (event.artist.isNotBlank()) add("出演: ${event.artist}")
        if (event.doorsOpenTime.isNotBlank()) add("開場: ${event.doorsOpenTime} / 開演: $timeStr")
        if (seatText.isNotBlank()) add("座席: $seatText")
        if (event.ticketType.isNotBlank()) add("票种: ${event.ticketType}")
        if (event.notes.isNotBlank()) add("备注: ${event.notes}")
    }.joinToString("\n")

    val location = listOf(event.venueName, event.city, event.country)
        .filter { it.isNotBlank() }
        .joinToString(", ")

    val intent = Intent(Intent.ACTION_INSERT).apply {
        data = CalendarContract.Events.CONTENT_URI
        putExtra(CalendarContract.Events.TITLE, event.title)
        putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
        putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMillis)
        putExtra(CalendarContract.Events.EVENT_TIMEZONE, "Asia/Tokyo")
        putExtra(CalendarContract.Events.EVENT_LOCATION, location)
        putExtra(CalendarContract.Events.DESCRIPTION, description)
    }

    runCatching {
        context.startActivity(intent)
    }.onFailure {
        onFeedback("未找到可用的系统日历应用")
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun StageLogRoot(
    initialSharedUrl: String? = null,
    onSharedUrlConsumed: () -> Unit = {},
    eventsViewModel: EventsViewModel = hiltViewModel(),
    editorViewModel: EventEditorViewModel = hiltViewModel(),
    calendarViewModel: CalendarViewModel = hiltViewModel(),
    ticketsViewModel: TicketsViewModel = hiltViewModel(),
    exploreViewModel: ExploreViewModel = hiltViewModel(),
    insightsViewModel: InsightsViewModel = hiltViewModel(),
    settingsViewModel: SettingsViewModel = hiltViewModel(),
) {
    val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
    val updateState by settingsViewModel.updateState.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(MainTab.EVENTS) }
    var isEditingEvent by rememberSaveable { mutableStateOf(false) }
    var isEditingTicket by rememberSaveable { mutableStateOf(false) }
    var isSharePosterOpen by rememberSaveable { mutableStateOf(false) }
    var isProfileOpen by rememberSaveable { mutableStateOf(false) }
    var isSettingsOpen by rememberSaveable { mutableStateOf(false) }
    var posterFeedback by remember { mutableStateOf<String?>(null) }
    var clipboardCandidate by remember { mutableStateOf<ClipboardEventCandidate?>(null) }
    var isClipboardImporting by remember { mutableStateOf(false) }
    var isAppResumed by remember { mutableStateOf(true) }
    var pendingMultiDayImport by remember { mutableStateOf<PendingMultiDayImport?>(null) }
    var lastDismissedClipboardSig by rememberSaveable { mutableStateOf("") }
    var toastMessage by remember { mutableStateOf<String?>(null) }
    var toastDismissJob by remember { mutableStateOf<Job?>(null) }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    fun openEditorWithDraft(
        draft: ImportedEventDraft,
        venueId: String,
        lat: Double?,
        lon: Double?,
        chosenDate: String = draft.date,
    ) {
        editorViewModel.startNew()
        editorViewModel.updateField {
            it.copy(
                title = draft.title,
                artist = draft.artist,
                date = chosenDate.ifBlank { it.date },
                doorsOpenTime = draft.doorsOpenTime,
                startTime = draft.startTime.ifBlank { it.startTime },
                venueId = venueId,
                venueName = draft.venueName,
                city = draft.city,
                latitude = lat,
                longitude = lon,
                notes = draft.notes,
            )
        }
        isEditingEvent = true
    }

    fun handleImportedDraft(draft: ImportedEventDraft, venueId: String, lat: Double?, lon: Double?) {
        if (draft.candidateDates.size > 1) {
            pendingMultiDayImport = PendingMultiDayImport(draft, venueId, lat, lon)
        } else {
            openEditorWithDraft(draft, venueId, lat, lon)
        }
    }

    val showSnackbar: (String) -> Unit = remember(coroutineScope) {
        { msg ->
            if (msg.isNotBlank()) {
                toastDismissJob?.cancel()
                toastMessage = msg
                val isLoadingMsg = msg.startsWith("正在") || msg.contains("同步中") || msg.contains("解析中")
                toastDismissJob = coroutineScope.launch {
                    delay(if (isLoadingMsg) 6000L else 2400L)
                    if (toastMessage == msg) {
                        toastMessage = null
                    }
                }
            }
        }
    }

    val latestAppIconId by rememberUpdatedState(settingsState.appIconId)

    DisposableEffect(lifecycleOwner, lastDismissedClipboardSig) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isAppResumed = true
                    settingsViewModel.silentCloudRefresh(force = true)
                    coroutineScope.launch {
                        delay(180L)
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val clipText = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }
                            ?.getItemAt(0)?.coerceToText(context)?.toString()
                            .orEmpty()
                        val candidate = JapanEventUrlParser.detectClipboardCandidate(clipText)
                        if (candidate != null && candidate.signature != lastDismissedClipboardSig) {
                            clipboardCandidate = candidate
                        }
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    isAppResumed = false
                }
                Lifecycle.Event.ON_STOP -> {
                    val targetIcon = latestAppIconId
                    coroutineScope.launch(Dispatchers.IO) {
                        AppIconSwitcher.applyIfNeeded(context.applicationContext, targetIcon)
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Active-foreground sync loop (stops automatically in background; reflects PC deletions within seconds)
    LaunchedEffect(settingsState.authState.isSignedIn, isAppResumed) {
        if (!settingsState.authState.isSignedIn || !isAppResumed) return@LaunchedEffect
        settingsViewModel.silentCloudRefresh(force = true)
        while (true) {
            delay(15_000L)
            settingsViewModel.silentCloudRefresh(force = false)
        }
    }

    LaunchedEffect(initialSharedUrl) {
        if (!initialSharedUrl.isNullOrBlank()) {
            onSharedUrlConsumed()
            currentTab = MainTab.CALENDAR
            showSnackbar("正在解析分享的活动链接...")
            calendarViewModel.importFromUrl(initialSharedUrl) { draft, venueId, lat, lon ->
                handleImportedDraft(draft, venueId, lat, lon)
            }
        }
    }

    // Silent once-per-launch update check (non-intrusive; only prompts if a newer release exists)
    LaunchedEffect(Unit) {
        delay(2200L)
        settingsViewModel.checkForUpdate(silent = true)
    }

    LaunchedEffect(posterFeedback) {
        val msg = posterFeedback
        if (!msg.isNullOrBlank()) {
            showSnackbar(msg)
            posterFeedback = null
        }
    }

    LaunchedEffect(settingsState.message) {
        val msg = settingsState.message
        if (!msg.isNullOrBlank() && !isSettingsOpen) {
            showSnackbar(msg)
        }
    }

    StageLogTheme(
        mode = settingsState.themeMode,
        dynamicColor = settingsState.dynamicColorEnabled,
        languageCode = settingsState.languageCode,
    ) {
        val colors = LocalStageLogColors.current
        val strings = LocalStageLogStrings.current
        pendingMultiDayImport?.let { pending ->
            AlertDialog(
                onDismissRequest = { pendingMultiDayImport = null },
                containerColor = colors.surface,
                title = {
                    Text(
                        text = "检测到多日公演（${pending.draft.candidateDates.size} 天）",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.ink,
                    )
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = pending.draft.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.ink,
                        )
                        if (pending.draft.artist.isNotBlank()) {
                            Text(
                                text = "出演：${pending.draft.artist}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.muted,
                            )
                        }
                        Text(
                            text = "请选择你要预记录的场次日期：",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accent,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            pending.draft.candidateDates.forEach { day ->
                                FilterChip(
                                    selected = day == pending.draft.date,
                                    onClick = {
                                        pendingMultiDayImport = null
                                        openEditorWithDraft(
                                            draft = pending.draft,
                                            venueId = pending.venueId,
                                            lat = pending.lat,
                                            lon = pending.lon,
                                            chosenDate = day,
                                        )
                                    },
                                    label = { Text(day) },
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            pendingMultiDayImport = null
                            openEditorWithDraft(
                                draft = pending.draft,
                                venueId = pending.venueId,
                                lat = pending.lat,
                                lon = pending.lon,
                            )
                        },
                    ) {
                        Text("使用默认日期", color = colors.accent)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingMultiDayImport = null }) {
                        Text("取消", color = colors.muted)
                    }
                },
            )
        }
        val rootRoute = when {
            isEditingEvent -> RootRoute.EDIT_EVENT
            isEditingTicket -> RootRoute.EDIT_TICKET
            isSharePosterOpen -> RootRoute.SHARE_POSTER
            isSettingsOpen -> RootRoute.SETTINGS
            isProfileOpen -> RootRoute.PROFILE
            else -> RootRoute.SHELL
        }

        // Intercept system edge-swipe / back button: Settings -> Profile -> Shell -> Events
        BackHandler(enabled = rootRoute != RootRoute.SHELL) {
            when (rootRoute) {
                RootRoute.EDIT_EVENT -> isEditingEvent = false
                RootRoute.EDIT_TICKET -> isEditingTicket = false
                RootRoute.SHARE_POSTER -> isSharePosterOpen = false
                RootRoute.SETTINGS -> isSettingsOpen = false
                RootRoute.PROFILE -> isProfileOpen = false
                RootRoute.SHELL -> Unit
            }
        }

        BackHandler(enabled = rootRoute == RootRoute.SHELL && currentTab != MainTab.EVENTS) {
            currentTab = MainTab.EVENTS
        }

        settingsState.pendingSyncConflict?.let { conflict ->
            AlertDialog(
                onDismissRequest = settingsViewModel::dismissSyncConflict,
                containerColor = colors.surface,
                title = {
                    Text(
                        text = "发现本地独有记录",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.ink,
                    )
                },
                text = {
                    Text(
                        text = "检测到本地有 ${conflict.localOnlyEventCount} 条演出、${conflict.localOnlyTicketCount} 条票务尚未在云端（云端共 ${conflict.cloudEvents.size} 条演出）。请选择同步方式：",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.muted,
                    )
                },
                confirmButton = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { settingsViewModel.resolveSyncConflict(true) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = colors.accentInk,
                            ),
                        ) {
                            Text("以云端为准（清空本地多余数据）")
                        }
                        OutlinedButton(
                            onClick = { settingsViewModel.resolveSyncConflict(false) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("保留本地并上传合并")
                        }
                        TextButton(
                            onClick = settingsViewModel::dismissSyncConflict,
                            modifier = Modifier.align(Alignment.End),
                        ) {
                            Text("取消", color = colors.muted)
                        }
                    }
                },
            )
        }

        updateState.availableUpdate?.let { updateInfo ->
            AlertDialog(
                onDismissRequest = settingsViewModel::dismissUpdateDialog,
                containerColor = colors.surface,
                shape = RoundedCornerShape(24.dp),
                title = {
                    Text(
                        text = if (updateState.isDownloading) {
                            "正在下载 v${updateInfo.versionName}"
                        } else {
                            "发现新版本 v${updateInfo.versionName}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.ink,
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "当前版本 v${BuildConfig.VERSION_NAME} → 最新版本 v${updateInfo.versionName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accent,
                        )
                        if (updateInfo.releaseNotes.isNotBlank()) {
                            Text(
                                text = updateInfo.releaseNotes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.muted,
                            )
                        }
                        if (updateState.isDownloading) {
                            val total = updateState.totalBytes
                            val downloaded = updateState.downloadedBytes
                            if (total > 0L) {
                                val progress = (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = colors.accent,
                                    trackColor = colors.surfaceSubtle,
                                )
                                Text(
                                    text = "${String.format("%.1f", downloaded / 1_048_576f)} MB / ${String.format("%.1f", total / 1_048_576f)} MB",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.muted,
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = colors.accent,
                                    trackColor = colors.surfaceSubtle,
                                )
                            }
                        }
                        if (!updateState.errorMessage.isNullOrBlank()) {
                            Text(
                                text = updateState.errorMessage.orEmpty(),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                },
                confirmButton = {
                    val readyApk = updateState.downloadedApk
                    Button(
                        onClick = {
                            if (readyApk != null && readyApk.exists()) {
                                settingsViewModel.installDownloadedApk()
                            } else {
                                settingsViewModel.startUpdateDownload()
                            }
                        },
                        enabled = !updateState.isDownloading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.accentInk,
                        ),
                    ) {
                        Text(
                            when {
                                updateState.isDownloading -> "下载中…"
                                readyApk != null && readyApk.exists() -> "立即安装"
                                else -> "下载并安装"
                            },
                        )
                    }
                },
                dismissButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = {
                                val fallbackUrl = updateInfo.releasePageUrl.ifBlank { updateInfo.downloadUrl }
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)))
                                }
                            },
                            enabled = !updateState.isDownloading,
                        ) {
                            Text("浏览器打开", color = colors.muted)
                        }
                        TextButton(
                            onClick = settingsViewModel::dismissUpdateDialog,
                            enabled = !updateState.isDownloading,
                        ) {
                            Text("稍后", color = colors.muted)
                        }
                    }
                },
            )
        }

        Box(modifier = Modifier.fillMaxSize()) {
            val continuityEasing = remember { CubicBezierEasing(0.32f, 0.72f, 0f, 1f) }
            AnimatedContent(
                targetState = rootRoute,
            transitionSpec = {
                val transition = if (targetState != RootRoute.SHELL) {
                    (slideInVertically(tween(380, easing = continuityEasing)) { it / 14 } +
                        fadeIn(tween(220, delayMillis = 80, easing = continuityEasing))) togetherWith
                        fadeOut(tween(110, easing = continuityEasing))
                } else {
                    fadeIn(tween(200, delayMillis = 60, easing = continuityEasing)) togetherWith
                        (slideOutVertically(tween(280, easing = continuityEasing)) { it / 16 } +
                            fadeOut(tween(140, easing = continuityEasing)))
                }
                transition using null
            },
            label = "root-route-transition",
        ) { route ->
            when (route) {
                RootRoute.EDIT_EVENT -> {
                    val editorState by editorViewModel.uiState.collectAsStateWithLifecycle()
                    EventEditorScreen(
                        state = editorState,
                        onBack = { isEditingEvent = false },
                        onUpdateField = editorViewModel::updateField,
                        onVenueQueryChange = editorViewModel::onVenueQueryChange,
                        onSelectVenue = editorViewModel::selectBuiltInVenue,
                        onSelectOnlineVenue = editorViewModel::selectOnlineVenue,
                        onSave = {
                            editorViewModel.save {
                                isEditingEvent = false
                            }
                        },
                    )
                }

                RootRoute.EDIT_TICKET -> {
                    val ticketEditorState by ticketsViewModel.editorState.collectAsStateWithLifecycle()
                    TicketEditorScreen(
                        state = ticketEditorState,
                        onBack = { isEditingTicket = false },
                        onUpdate = ticketsViewModel::updateEditor,
                        onSave = {
                            ticketsViewModel.saveEditor {
                                isEditingTicket = false
                            }
                        },
                    )
                }

                RootRoute.SHARE_POSTER -> {
                    val eventsState by eventsViewModel.uiState.collectAsStateWithLifecycle()
                    SharePosterScreen(
                        events = eventsState.allEvents,
                        initialTheme = settingsState.themeMode,
                        onBack = { isSharePosterOpen = false },
                        onFeedback = { msg -> posterFeedback = msg },
                    )
                }

                RootRoute.PROFILE -> ProfileScreen(
                    state = settingsState,
                    onBack = { isProfileOpen = false },
                    onOpenSettings = { isSettingsOpen = true },
                    onUpdateProfile = settingsViewModel::updateProfile,
                    onPickAvatarUri = settingsViewModel::saveAvatarFromUri,
                    onOpenSharePoster = {
                        isProfileOpen = false
                        isSharePosterOpen = true
                    },
                    onOpenExplore = {
                        isProfileOpen = false
                        currentTab = MainTab.EXPLORE
                    },
                    onSyncOrOpenSettings = {
                        if (settingsState.authState.isSignedIn) {
                            settingsViewModel.syncNow()
                            showSnackbar("正在同步云端数据…")
                        } else {
                            isSettingsOpen = true
                        }
                    },
                )

                RootRoute.SETTINGS -> Scaffold(
                    containerColor = colors.canvas,
                    topBar = {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = colors.canvas,
                                titleContentColor = colors.ink,
                            ),
                            navigationIcon = {
                                IconButton(onClick = { isSettingsOpen = false }) {
                                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                                }
                            },
                            title = { Text(strings.settingsTitle, style = MaterialTheme.typography.titleMedium) },
                        )
                    },
                ) { innerPadding ->
                    SettingsScreen(
                        state = settingsState,
                        onToggleDynamicColor = settingsViewModel::setDynamicColorEnabled,
                        onToggleAdvancedMaterial = settingsViewModel::setAdvancedMaterialEnabled,
                        onSelectTheme = settingsViewModel::setThemeMode,
                        onSelectAppIcon = settingsViewModel::setAppIcon,
                        onSelectLanguage = settingsViewModel::setLanguageCode,
                        onSignInWithGoogle = settingsViewModel::signInWithGoogle,
                        onSignIn = settingsViewModel::signIn,
                        onSyncNow = settingsViewModel::syncNow,
                        onResolveSyncConflict = settingsViewModel::resolveSyncConflict,
                        onDismissSyncConflict = settingsViewModel::dismissSyncConflict,
                        onSignOut = settingsViewModel::signOut,
                        isCheckingUpdate = updateState.isChecking,
                        onCheckForUpdate = { settingsViewModel.checkForUpdate(silent = false) },
                        modifier = Modifier.padding(innerPadding),
                    )
                }

                RootRoute.SHELL -> {
            var isChromeVisible by remember { mutableStateOf(true) }
            val hazeState = remember { HazeState() }
            val navItems = remember(strings) {
                MainTab.entries.map { FloatingNavItem(it, it.localizedLabel(strings), it.icon, it.activeIcon) }
            }
            val nestedScrollConnection = remember {
                object : NestedScrollConnection {
                    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                        if (available.y < -14f && isChromeVisible) {
                            isChromeVisible = false
                        } else if (available.y > 10f && !isChromeVisible) {
                            isChromeVisible = true
                        }
                        return Offset.Zero
                    }
                }
            }

            LaunchedEffect(currentTab) {
                isChromeVisible = true
            }

            Scaffold(
                containerColor = colors.canvas,
                topBar = {
                    StageLogTopChrome(
                        title = currentTab.localizedLabel(strings),
                        avatarPath = settingsState.profileAvatarPath,
                        nickname = settingsState.profileNickname,
                        onOpenProfile = { isProfileOpen = true },
                    )
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = innerPadding.calculateTopPadding())
                        .nestedScroll(nestedScrollConnection),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (settingsState.advancedMaterialEnabled && isChromeVisible) {
                                    Modifier.haze(state = hazeState)
                                } else {
                                    Modifier
                                },
                            ),
                    ) {
                        AnimatedContent(
                            targetState = currentTab,
                            transitionSpec = {
                                val forward = targetState.ordinal >= initialState.ordinal
                                val anim = (slideInHorizontally(tween(210, easing = FastOutSlowInEasing)) {
                                    if (forward) it / 12 else -it / 12
                                } + fadeIn(tween(180))) togetherWith
                                    (slideOutHorizontally(tween(120, easing = FastOutSlowInEasing)) {
                                        if (forward) -it / 16 else it / 16
                                    } + fadeOut(tween(100)))
                                anim using null
                            },
                            label = "main-tab-transition",
                        ) { tab ->
                            when (tab) {
                                MainTab.EVENTS -> {
                                    val eventsState by eventsViewModel.uiState.collectAsStateWithLifecycle()
                                    LaunchedEffect(eventsState.statusMessage) {
                                        val msg = eventsState.statusMessage
                                        if (!msg.isNullOrBlank()) {
                                            showSnackbar(msg)
                                            eventsViewModel.clearStatusMessage()
                                        }
                                    }
                                    EventsScreen(
                                        state = eventsState,
                                        onSearchQueryChange = eventsViewModel::onSearchQueryChange,
                                        onYearSelected = eventsViewModel::onYearSelected,
                                        onDisplayModeChange = eventsViewModel::onDisplayModeChange,
                                        onAddEvent = {
                                            editorViewModel.startNew()
                                            isEditingEvent = true
                                        },
                                        onOpenSharePoster = { isSharePosterOpen = true },
                                        onEditEvent = { event ->
                                            editorViewModel.startEditing(event)
                                            isEditingEvent = true
                                        },
                                        onDuplicateEvent = { event ->
                                            editorViewModel.startDuplicate(event)
                                            isEditingEvent = true
                                            showSnackbar("已复制场次，可修改日期或昼夜部时间后保存")
                                        },
                                        onAddToCalendar = { event ->
                                            launchSystemCalendarInsert(context, event) { msg ->
                                                showSnackbar(msg)
                                            }
                                        },
                                        onDeleteEvent = eventsViewModel::onDeleteEvent,
                                        onFetchWeather = eventsViewModel::onFetchWeather,
                                        onLoadSampleData = eventsViewModel::onLoadSampleData,
                                    )
                                }

                                MainTab.CALENDAR -> {
                                    val calendarState by calendarViewModel.uiState.collectAsStateWithLifecycle()
                                    CalendarScreen(
                                        state = calendarState,
                                        onPreviousMonth = calendarViewModel::previousMonth,
                                        onNextMonth = calendarViewModel::nextMonth,
                                        onJumpToToday = calendarViewModel::jumpToToday,
                                        onSelectDate = calendarViewModel::selectDate,
                                        onPreRecordDate = { date ->
                                            editorViewModel.startNew()
                                            editorViewModel.updateField { it.copy(date = date.toString()) }
                                            isEditingEvent = true
                                        },
                                        onEditEvent = { event ->
                                            editorViewModel.startEditing(event)
                                            isEditingEvent = true
                                        },
                                        onImportUrl = { rawUrl, onDone ->
                                            calendarViewModel.importFromUrl(rawUrl) { draft, venueId, lat, lon ->
                                                onDone()
                                                handleImportedDraft(draft, venueId, lat, lon)
                                            }
                                        },
                                        onClearImportError = calendarViewModel::clearImportError,
                                    )
                                }

                                MainTab.TICKETS -> {
                                    val ticketsState by ticketsViewModel.uiState.collectAsStateWithLifecycle()
                                    LaunchedEffect(ticketsState.statusMessage) {
                                        val msg = ticketsState.statusMessage
                                        if (!msg.isNullOrBlank()) {
                                            showSnackbar(msg)
                                            ticketsViewModel.clearStatusMessage()
                                        }
                                    }
                                    TicketsScreen(
                                        state = ticketsState,
                                        onStatusSelected = ticketsViewModel::onStatusFilterSelected,
                                        onAddTicket = {
                                            ticketsViewModel.startNewTicket()
                                            isEditingTicket = true
                                        },
                                        onAddRound = { group ->
                                            ticketsViewModel.startAddRound(group)
                                            isEditingTicket = true
                                        },
                                        onEditTicket = { ticket ->
                                            ticketsViewModel.startEditing(ticket)
                                            isEditingTicket = true
                                        },
                                        onDeleteTicket = ticketsViewModel::onDeleteTicket,
                                        onConvertToEvent = { ticket ->
                                            editorViewModel.startNew()
                                            editorViewModel.updateField {
                                                it.copy(
                                                    title = ticket.eventTitle,
                                                    artist = ticket.artist,
                                                    date = ticket.eventDate.ifBlank { it.date },
                                                    venueId = ticket.venueId,
                                                    venueName = ticket.venueName,
                                                    city = ticket.city,
                                                    ticketType = ticket.ticketType.ifBlank { ticket.roundName },
                                                )
                                            }
                                            isEditingEvent = true
                                        },
                                        onLoadSampleTickets = ticketsViewModel::onLoadSampleTickets,
                                    )
                                }

                                MainTab.EXPLORE -> {
                                    val exploreState by exploreViewModel.uiState.collectAsStateWithLifecycle()
                                    ExploreScreen(
                                        state = exploreState,
                                        onTabSelected = exploreViewModel::onTabSelected,
                                        onSearchQueryChange = exploreViewModel::onSearchQueryChange,
                                        onQuickAddAtBuiltInVenue = { venue ->
                                            editorViewModel.startNew()
                                            editorViewModel.selectBuiltInVenue(venue)
                                            isEditingEvent = true
                                        },
                                        onQuickAddAtOnlineVenue = { place ->
                                            editorViewModel.startNew()
                                            editorViewModel.selectOnlineVenue(place)
                                            isEditingEvent = true
                                        },
                                        onSetVenueIcon = exploreViewModel::setVenueIcon,
                                        onCalibratePin = { pin, onUpdated ->
                                            showSnackbar("正在用 Google Maps 校准坐标…")
                                            exploreViewModel.calibrateVenueCoordinates(pin) { updated, msg ->
                                                onUpdated(updated)
                                                showSnackbar(msg)
                                            }
                                        },
                                    )
                                }

                                MainTab.INSIGHTS -> {
                                    val insightsState by insightsViewModel.uiState.collectAsStateWithLifecycle()
                                    InsightsScreen(
                                        state = insightsState,
                                        onTabSelected = insightsViewModel::onTabSelected,
                                    )
                                }
                            }
                        }
                    }

                    if (currentTab == MainTab.EVENTS || currentTab == MainTab.TICKETS) {
                        AnimatedQuickAddFab(
                            visible = isChromeVisible,
                            onClick = {
                                if (currentTab == MainTab.EVENTS) {
                                    editorViewModel.startNew()
                                    isEditingEvent = true
                                } else {
                                    ticketsViewModel.startNewTicket()
                                    isEditingTicket = true
                                }
                            },
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 18.dp, bottom = 92.dp),
                        )
                    }

                    val activeCandidate = clipboardCandidate
                    AnimatedVisibility(
                        visible = activeCandidate != null,
                        enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(tween(180)),
                        exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(tween(150)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(start = 16.dp, end = 16.dp, bottom = 96.dp),
                    ) {
                        if (activeCandidate != null) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = colors.surface,
                                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
                                shadowElevation = 6.dp,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = colors.accentSoft,
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Outlined.Link,
                                                contentDescription = null,
                                                tint = colors.accent,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = "检测到 ${activeCandidate.sourceLabel} 活动",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = colors.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = activeCandidate.previewText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.muted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Surface(
                                        onClick = {
                                            if (isClipboardImporting) return@Surface
                                            isClipboardImporting = true
                                            lastDismissedClipboardSig = activeCandidate.signature
                                            calendarViewModel.importFromUrl(activeCandidate.rawInput) { draft, venueId, lat, lon ->
                                                isClipboardImporting = false
                                                clipboardCandidate = null
                                                handleImportedDraft(draft, venueId, lat, lon)
                                            }
                                        },
                                        shape = RoundedCornerShape(999.dp),
                                        color = colors.accent,
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            if (isClipboardImporting) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(13.dp),
                                                    strokeWidth = 2.dp,
                                                    color = colors.accentInk,
                                                )
                                            }
                                            Text(
                                                text = if (isClipboardImporting) "解析中" else "一键导入",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = colors.accentInk,
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            lastDismissedClipboardSig = activeCandidate.signature
                                            clipboardCandidate = null
                                        },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "Dismiss",
                                            tint = colors.muted,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    FloatingPillNavBar(
                        items = navItems,
                        selectedId = currentTab,
                        visible = isChromeVisible,
                        onSelect = { currentTab = it },
                        hazeState = hazeState,
                        advancedMaterialEnabled = settingsState.advancedMaterialEnabled,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
                }
            }
        }

            StageLogStatusPill(
                message = toastMessage,
                onDismiss = {
                    toastDismissJob?.cancel()
                    toastMessage = null
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 10.dp, start = 20.dp, end = 20.dp),
            )
        }
    }
}

@Composable
private fun StageLogStatusPill(
    message: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalStageLogColors.current
    var renderedMessage by remember { mutableStateOf("") }
    if (!message.isNullOrBlank()) {
        renderedMessage = message
    }
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = slideInVertically(
            animationSpec = spring(dampingRatio = 0.84f, stiffness = 420f),
            initialOffsetY = { -it - 32 },
        ) + fadeIn(tween(170)) + scaleIn(tween(170), initialScale = 0.94f),
        exit = slideOutVertically(
            animationSpec = tween(160, easing = FastOutSlowInEasing),
            targetOffsetY = { -it - 24 },
        ) + fadeOut(tween(130)),
        modifier = modifier,
    ) {
        val text = renderedMessage
        val isLoading = text.startsWith("正在") || text.contains("同步中") || text.contains("解析中")
        val isError = text.contains("失败") || text.contains("错误")
        Surface(
            onClick = onDismiss,
            shape = CircleShape,
            color = colors.surface.copy(alpha = 0.96f),
            border = BorderStroke(0.8.dp, colors.line),
            shadowElevation = 8.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 1.8.dp,
                        color = colors.accent,
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (isError) Color(0xFFE04B4B) else colors.accent),
                    )
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = colors.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PhasePlaceholderScreen(
    phaseTag: String,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalStageLogColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = phaseTag,
            style = MaterialTheme.typography.labelMedium,
            color = colors.accent,
        )
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = colors.ink,
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line),
        ) {
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.muted,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Composable
private fun AnimatedQuickAddFab(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalStageLogColors.current
    val fabScale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.72f,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "fab-scale",
    )
    val fabAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(160, easing = FastOutSlowInEasing),
        label = "fab-alpha",
    )
    if (fabAlpha > 0.01f) {
        FloatingActionButton(
            onClick = { if (visible) onClick() },
            containerColor = colors.accent,
            contentColor = colors.accentInk,
            shape = RoundedCornerShape(18.dp),
            modifier = modifier.graphicsLayer {
                scaleX = fabScale
                scaleY = fabScale
                alpha = fabAlpha
            },
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Add")
        }
    }
}

@Composable
private fun StageLogTopChrome(
    title: String = "参战记录",
    avatarPath: String = "",
    nickname: String = "S",
    onOpenProfile: () -> Unit = {},
) {
    val colors = LocalStageLogColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        AnimatedContent(
            targetState = title,
            transitionSpec = {
                fadeIn(tween(180)) togetherWith fadeOut(tween(120))
            },
            label = "top-title-transition",
            modifier = Modifier.align(Alignment.CenterStart),
        ) { currentTitle ->
            Text(
                text = currentTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.ink,
            )
        }

        Surface(
            onClick = onOpenProfile,
            shape = CircleShape,
            color = colors.surfaceSubtle,
            border = BorderStroke(0.8.dp, colors.line),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(36.dp),
        ) {
            val avatarFile = avatarPath.takeIf { it.isNotBlank() }?.let(::File)
            if (avatarFile != null && avatarFile.exists()) {
                AsyncImage(
                    model = avatarFile,
                    contentDescription = "Profile",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape),
                )
            } else {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = nickname.take(1).uppercase().ifBlank { "S" },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.ink,
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Floating Glass Nav Classic")
@Composable
fun StageLogAppShellPreview() {
    StageLogTheme(mode = StageLogThemeMode.CLASSIC) {
        val colors = LocalStageLogColors.current
        val hazeState = remember { HazeState() }
        val navItems = MainTab.entries.map { FloatingNavItem(it, it.label, it.icon) }
        Scaffold(
            containerColor = colors.canvas,
            topBar = { StageLogTopChrome(nickname = "くるす", onOpenProfile = {}) },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding()),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .haze(state = hazeState),
                ) {
                    EventsScreen(
                        state = EventsUiState(
                            allEvents = SampleEvents.list,
                            filteredEvents = SampleEvents.list,
                            years = listOf("2026"),
                            totalCount = 12,
                            thisYearCount = 5,
                            uniqueVenueCount = 7,
                        ),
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
                FloatingActionButton(
                    onClick = {},
                    containerColor = colors.accent,
                    contentColor = colors.accentInk,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 18.dp, bottom = 92.dp),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add event")
                }
                FloatingPillNavBar(
                    items = navItems,
                    selectedId = MainTab.EVENTS,
                    visible = true,
                    onSelect = {},
                    hazeState = hazeState,
                    advancedMaterialEnabled = true,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Floating Glass Nav Night")
@Composable
fun StageLogAppShellNightPreview() {
    StageLogTheme(mode = StageLogThemeMode.NIGHT) {
        val colors = LocalStageLogColors.current
        val hazeState = remember { HazeState() }
        val navItems = MainTab.entries.map { FloatingNavItem(it, it.label, it.icon) }
        Scaffold(
            containerColor = colors.canvas,
            topBar = { StageLogTopChrome(nickname = "くるす", onOpenProfile = {}) },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding()),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .haze(state = hazeState),
                ) {
                    EventsScreen(
                        state = EventsUiState(
                            allEvents = SampleEvents.list,
                            filteredEvents = SampleEvents.list,
                            years = listOf("2026"),
                            totalCount = 12,
                            thisYearCount = 5,
                            uniqueVenueCount = 7,
                        ),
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
                FloatingActionButton(
                    onClick = {},
                    containerColor = colors.accent,
                    contentColor = colors.accentInk,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 18.dp, bottom = 92.dp),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add event")
                }
                FloatingPillNavBar(
                    items = navItems,
                    selectedId = MainTab.EVENTS,
                    visible = true,
                    onSelect = {},
                    hazeState = hazeState,
                    advancedMaterialEnabled = true,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}
