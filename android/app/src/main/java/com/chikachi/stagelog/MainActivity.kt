package com.chikachi.stagelog

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chikachi.stagelog.core.designsystem.FloatingNavItem
import com.chikachi.stagelog.core.designsystem.FloatingPillNavBar
import com.chikachi.stagelog.core.designsystem.LocalStageLogColors
import com.chikachi.stagelog.core.designsystem.StageLogTheme
import com.chikachi.stagelog.core.designsystem.StageLogThemeMode
import com.chikachi.stagelog.core.model.SampleEvents
import com.chikachi.stagelog.core.network.JapanEventUrlParser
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
import com.chikachi.stagelog.feature.settings.SettingsScreen
import com.chikachi.stagelog.feature.settings.SettingsViewModel
import com.chikachi.stagelog.feature.tickets.TicketEditorScreen
import com.chikachi.stagelog.feature.tickets.TicketsScreen
import com.chikachi.stagelog.feature.tickets.TicketsViewModel
import dagger.hilt.android.AndroidEntryPoint
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze

private enum class MainTab(val label: String, val icon: ImageVector) {
    EVENTS("参战记录", Icons.Outlined.ConfirmationNumber),
    CALENDAR("日历", Icons.Outlined.CalendarMonth),
    TICKETS("票务", Icons.AutoMirrored.Outlined.ReceiptLong),
    EXPLORE("足迹", Icons.Outlined.Map),
    INSIGHTS("洞察", Icons.Outlined.BarChart),
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val sharedUrl = extractSharedUrl(intent)
        setContent {
            StageLogRoot(initialSharedUrl = sharedUrl)
        }
    }

    private fun extractSharedUrl(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_SEND || intent.type != "text/plain") return null
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return null
        return JapanEventUrlParser.extractFirstUrl(text)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StageLogRoot(
    initialSharedUrl: String? = null,
    eventsViewModel: EventsViewModel = hiltViewModel(),
    editorViewModel: EventEditorViewModel = hiltViewModel(),
    calendarViewModel: CalendarViewModel = hiltViewModel(),
    ticketsViewModel: TicketsViewModel = hiltViewModel(),
    exploreViewModel: ExploreViewModel = hiltViewModel(),
    insightsViewModel: InsightsViewModel = hiltViewModel(),
    settingsViewModel: SettingsViewModel = hiltViewModel(),
) {
    val eventsState by eventsViewModel.uiState.collectAsStateWithLifecycle()
    val editorState by editorViewModel.uiState.collectAsStateWithLifecycle()
    val calendarState by calendarViewModel.uiState.collectAsStateWithLifecycle()
    val ticketsState by ticketsViewModel.uiState.collectAsStateWithLifecycle()
    val ticketEditorState by ticketsViewModel.editorState.collectAsStateWithLifecycle()
    val exploreState by exploreViewModel.uiState.collectAsStateWithLifecycle()
    val insightsState by insightsViewModel.uiState.collectAsStateWithLifecycle()
    val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(MainTab.EVENTS) }
    var isEditingEvent by rememberSaveable { mutableStateOf(false) }
    var isEditingTicket by rememberSaveable { mutableStateOf(false) }
    var isSharePosterOpen by rememberSaveable { mutableStateOf(false) }
    var isSettingsOpen by rememberSaveable { mutableStateOf(false) }
    var posterFeedback by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(initialSharedUrl) {
        if (!initialSharedUrl.isNullOrBlank()) {
            currentTab = MainTab.CALENDAR
            calendarViewModel.importFromUrl(initialSharedUrl) { draft, venueId, lat, lon ->
                editorViewModel.startNew()
                editorViewModel.updateField {
                    it.copy(
                        title = draft.title,
                        artist = draft.artist,
                        date = draft.date.ifBlank { it.date },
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
        }
    }

    LaunchedEffect(posterFeedback) {
        val msg = posterFeedback
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            posterFeedback = null
        }
    }

    LaunchedEffect(eventsState.statusMessage) {
        val msg = eventsState.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            eventsViewModel.clearStatusMessage()
        }
    }

    LaunchedEffect(ticketsState.statusMessage) {
        val msg = ticketsState.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            ticketsViewModel.clearStatusMessage()
        }
    }

    StageLogTheme(
        mode = settingsState.themeMode,
        dynamicColor = settingsState.dynamicColorEnabled,
    ) {
        val colors = LocalStageLogColors.current

        if (isEditingEvent) {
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
        } else if (isEditingTicket) {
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
        } else if (isSharePosterOpen) {
            SharePosterScreen(
                events = eventsState.allEvents,
                initialTheme = settingsState.themeMode,
                onBack = { isSharePosterOpen = false },
                onFeedback = { msg -> posterFeedback = msg },
            )
        } else if (isSettingsOpen) {
            Scaffold(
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
                        title = { Text("同步与设置", style = MaterialTheme.typography.titleMedium) },
                    )
                },
            ) { innerPadding ->
                SettingsScreen(
                    state = settingsState,
                    onToggleDynamicColor = settingsViewModel::setDynamicColorEnabled,
                    onToggleAdvancedMaterial = settingsViewModel::setAdvancedMaterialEnabled,
                    onSelectTheme = settingsViewModel::setThemeMode,
                    onSelectLanguage = settingsViewModel::setLanguageCode,
                    onSignIn = settingsViewModel::signIn,
                    onSyncNow = settingsViewModel::syncNow,
                    onSignOut = settingsViewModel::signOut,
                    modifier = Modifier.padding(innerPadding),
                )
            }
        } else {
            var isChromeVisible by remember { mutableStateOf(true) }
            val hazeState = remember { HazeState() }
            val navItems = remember {
                MainTab.entries.map { FloatingNavItem(it, it.label, it.icon) }
            }
            val nestedScrollConnection = remember {
                object : NestedScrollConnection {
                    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                        if (available.y < -12f) {
                            isChromeVisible = false
                        } else if (available.y > 8f) {
                            isChromeVisible = true
                        }
                        return Offset.Zero
                    }
                }
            }
            val fabScale by animateFloatAsState(
                targetValue = if (isChromeVisible) 1f else 0.72f,
                animationSpec = tween(220, easing = FastOutSlowInEasing),
                label = "fab-scale",
            )
            val fabAlpha by animateFloatAsState(
                targetValue = if (isChromeVisible) 1f else 0f,
                animationSpec = tween(180, easing = FastOutSlowInEasing),
                label = "fab-alpha",
            )

            LaunchedEffect(currentTab) {
                isChromeVisible = true
            }

            Scaffold(
                containerColor = colors.canvas,
                topBar = {
                    StageLogTopChrome(onOpenSettings = { isSettingsOpen = true })
                },
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.padding(bottom = 160.dp),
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
                            .haze(state = hazeState),
                    ) {
                        when (currentTab) {
                            MainTab.EVENTS -> EventsScreen(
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
                                onDeleteEvent = eventsViewModel::onDeleteEvent,
                                onFetchWeather = eventsViewModel::onFetchWeather,
                                onLoadSampleData = eventsViewModel::onLoadSampleData,
                            )

                            MainTab.CALENDAR -> CalendarScreen(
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
                                        editorViewModel.startNew()
                                        editorViewModel.updateField {
                                            it.copy(
                                                title = draft.title,
                                                artist = draft.artist,
                                                date = draft.date.ifBlank { it.date },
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
                                },
                                onClearImportError = calendarViewModel::clearImportError,
                            )

                            MainTab.TICKETS -> TicketsScreen(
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

                            MainTab.EXPLORE -> ExploreScreen(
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
                            )

                            MainTab.INSIGHTS -> InsightsScreen(
                                state = insightsState,
                                onTabSelected = insightsViewModel::onTabSelected,
                            )
                        }
                    }

                    if (currentTab == MainTab.EVENTS || currentTab == MainTab.TICKETS) {
                        FloatingActionButton(
                            onClick = {
                                if (!isChromeVisible) return@FloatingActionButton
                                if (currentTab == MainTab.EVENTS) {
                                    editorViewModel.startNew()
                                    isEditingEvent = true
                                } else {
                                    ticketsViewModel.startNewTicket()
                                    isEditingTicket = true
                                }
                            },
                            containerColor = colors.accent,
                            contentColor = colors.accentInk,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 18.dp, bottom = 92.dp)
                                .graphicsLayer {
                                    scaleX = fabScale
                                    scaleY = fabScale
                                    alpha = fabAlpha
                                },
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = "Add")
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
private fun StageLogTopChrome(
    onOpenSettings: () -> Unit,
) {
    val colors = LocalStageLogColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(colors.accent, CircleShape),
            )
            Text(
                text = "StageLog JP",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.ink,
            )
        }
        Surface(
            onClick = onOpenSettings,
            shape = CircleShape,
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line),
            modifier = Modifier.size(34.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "Settings",
                    tint = colors.muted,
                    modifier = Modifier.size(18.dp),
                )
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
            topBar = { StageLogTopChrome(onOpenSettings = {}) },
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
            topBar = { StageLogTopChrome(onOpenSettings = {}) },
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
