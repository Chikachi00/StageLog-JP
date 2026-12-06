package com.chikachi.stagelog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chikachi.stagelog.core.designsystem.LocalStageLogColors
import com.chikachi.stagelog.core.designsystem.StageLogTheme
import com.chikachi.stagelog.core.designsystem.StageLogThemeMode
import com.chikachi.stagelog.core.model.SampleEvents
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

private enum class MainTab(val label: String, val icon: ImageVector) {
    EVENTS("参战记录", Icons.Outlined.ConfirmationNumber),
    TICKETS("票务", Icons.AutoMirrored.Outlined.ReceiptLong),
    EXPLORE("足迹会场", Icons.Outlined.Map),
    INSIGHTS("洞察", Icons.Outlined.BarChart),
    SETTINGS("设置", Icons.Outlined.Settings),
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            StageLogRoot()
        }
    }
}

@Composable
private fun StageLogRoot(
    eventsViewModel: EventsViewModel = hiltViewModel(),
    editorViewModel: EventEditorViewModel = hiltViewModel(),
    ticketsViewModel: TicketsViewModel = hiltViewModel(),
    exploreViewModel: ExploreViewModel = hiltViewModel(),
    insightsViewModel: InsightsViewModel = hiltViewModel(),
    settingsViewModel: SettingsViewModel = hiltViewModel(),
) {
    val eventsState by eventsViewModel.uiState.collectAsStateWithLifecycle()
    val editorState by editorViewModel.uiState.collectAsStateWithLifecycle()
    val ticketsState by ticketsViewModel.uiState.collectAsStateWithLifecycle()
    val ticketEditorState by ticketsViewModel.editorState.collectAsStateWithLifecycle()
    val exploreState by exploreViewModel.uiState.collectAsStateWithLifecycle()
    val insightsState by insightsViewModel.uiState.collectAsStateWithLifecycle()
    val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(MainTab.EVENTS) }
    var isEditingEvent by rememberSaveable { mutableStateOf(false) }
    var isEditingTicket by rememberSaveable { mutableStateOf(false) }
    var isSharePosterOpen by rememberSaveable { mutableStateOf(false) }
    var posterFeedback by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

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

    StageLogTheme(mode = settingsState.themeMode) {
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
        } else {
            Scaffold(
                containerColor = colors.canvas,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                floatingActionButton = {
                    if (currentTab == MainTab.EVENTS || currentTab == MainTab.TICKETS) {
                        FloatingActionButton(
                            onClick = {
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
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = "Add")
                        }
                    }
                },
                bottomBar = {
                    NavigationBar(
                        containerColor = colors.surface,
                        tonalElevation = 0.dp,
                    ) {
                        MainTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = colors.accent,
                                    selectedTextColor = colors.accent,
                                    indicatorColor = colors.accentSoft,
                                    unselectedIconColor = colors.muted,
                                    unselectedTextColor = colors.muted,
                                ),
                            )
                        }
                    }
                },
            ) { innerPadding ->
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
                        modifier = Modifier.padding(innerPadding),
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
                        modifier = Modifier.padding(innerPadding),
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
                        modifier = Modifier.padding(innerPadding),
                    )

                    MainTab.INSIGHTS -> InsightsScreen(
                        state = insightsState,
                        onTabSelected = insightsViewModel::onTabSelected,
                        modifier = Modifier.padding(innerPadding),
                    )

                    MainTab.SETTINGS -> SettingsScreen(
                        state = settingsState,
                        onSelectTheme = settingsViewModel::setThemeMode,
                        onSelectLanguage = settingsViewModel::setLanguageCode,
                        onSignIn = settingsViewModel::signIn,
                        onSyncNow = settingsViewModel::syncNow,
                        onSignOut = settingsViewModel::signOut,
                        modifier = Modifier.padding(innerPadding),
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

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "App Shell with Bottom Nav")
@Composable
fun StageLogAppShellPreview() {
    StageLogTheme(mode = StageLogThemeMode.CLASSIC) {
        val colors = LocalStageLogColors.current
        Scaffold(
            containerColor = colors.canvas,
            floatingActionButton = {
                FloatingActionButton(
                    onClick = {},
                    containerColor = colors.accent,
                    contentColor = colors.accentInk,
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add event")
                }
            },
            bottomBar = {
                NavigationBar(
                    containerColor = colors.surface,
                    tonalElevation = 0.dp,
                ) {
                    MainTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = tab == MainTab.EVENTS,
                            onClick = {},
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = colors.accent,
                                selectedTextColor = colors.accent,
                                indicatorColor = colors.accentSoft,
                                unselectedIconColor = colors.muted,
                                unselectedTextColor = colors.muted,
                            ),
                        )
                    }
                }
            },
        ) { innerPadding ->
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
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}
