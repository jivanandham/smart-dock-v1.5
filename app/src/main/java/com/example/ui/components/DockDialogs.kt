package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.WatchLater
import androidx.compose.material.icons.filled.WbSunny
import com.example.ui.util.rememberDockHaptics
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.calendar.AccountProviderBadge
import com.example.data.calendar.UnifiedScheduleItem
import com.example.data.local.AgentMessageEntity
import com.example.data.local.ConnectedAccountEntity
import com.example.data.local.DockAlarmEntity
import com.example.data.local.DockNoteEntity
import com.example.data.preferences.DockSettings
import com.example.data.weather.CityPreset
import com.example.data.weather.WeatherRepository
import com.example.ui.theme.ChargingEmerald
import com.example.ui.theme.GmailCoral
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.AccentGold
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.OutlookBlue
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.AccentSky
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.AccentCoral
import com.example.ui.theme.appleGlassBorderBrush
import com.example.ui.theme.appleGlassCardBrush
import com.example.ui.theme.appleStandByBackgroundBrush
import java.util.Calendar
import com.example.ui.components.settings.DockSettingsActions
import com.example.ui.components.settings.DockSettingsCoreActions
import com.example.ui.components.settings.IosSettingsScreen
import com.example.ui.components.settings.SettingsPage

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DockControlCenterSheet(
    initialSection: Int = 0,
    settings: DockSettings,
    calendarPermissionGranted: Boolean,
    syncedAccounts: List<Pair<String, AccountProviderBadge>>,
    connectedAccounts: List<ConnectedAccountEntity> = emptyList(),
    alarms: List<DockAlarmEntity> = emptyList(),
    chronoState: ActiveChronoHudState = ActiveChronoHudState(),
    worldCitySearchResults: List<CityPreset> = WeatherRepository.CITY_PRESETS,
    scheduleItems: List<UnifiedScheduleItem>,
    selectedFilter: AccountProviderBadge?,
    notes: List<DockNoteEntity>,
    agentMessages: List<AgentMessageEntity>,
    isAgentThinking: Boolean,
    actions: DockSettingsActions = DockSettingsActions(),
    onDismiss: () -> Unit,
    onToggleLandscapeMode: () -> Unit = {},
    onOpenChronoScreen: () -> Unit = {},
    onSelectClockStyle: (String) -> Unit,
    onSelectAgentTheme: (String) -> Unit,
    onToggle24Hour: () -> Unit,
    onToggleKeepAwake: () -> Unit,
    onToggleNightRed: () -> Unit,
    onToggleNightTimeOnly: () -> Unit = {},
    onUpdateNightTimeRange: (Int, Int, Int, Int) -> Unit = { _, _, _, _ -> },
    onToggleShowPortHub: () -> Unit,
    onToggleShowAgendaTicker: () -> Unit,
    onChangeDimmer: (Float) -> Unit,
    onSelectCity: (String) -> Unit,
    onSelectSecondaryCity: (String) -> Unit = {},
    onSaveDualCities: (String, String) -> Unit = { _, _ -> },
    onSearchWorldCities: (String) -> Unit = {},
    onSaveLlmConfig: (endpoint: String, model: String) -> Unit,
    onSendAgentPrompt: (String) -> Unit,
    onLaunchPocketPalApp: (String) -> Unit,
    onClearAgentHistory: () -> Unit,
    onSelectFilter: (AccountProviderBadge?) -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onRefreshCalendars: () -> Unit,
    onOpenAccountSyncSettings: () -> Unit,
    onOpenAddAccountSettings: () -> Unit,
    onAddConnectedAccount: (String, String, String) -> Unit = { _, _, _ -> },
    onToggleConnectedAccountSync: (ConnectedAccountEntity) -> Unit = {},
    onRemoveConnectedAccount: (ConnectedAccountEntity) -> Unit = {},
    onAddAlarm: (Int, Int, String) -> Unit = { _, _, _ -> },
    onToggleAlarm: (DockAlarmEntity) -> Unit = {},
    onDeleteAlarm: (Long) -> Unit = {},
    onTriggerAlarmNow: (DockAlarmEntity?) -> Unit = {},
    onStartTimer: (Int, String) -> Unit = { _, _ -> },
    onPauseResumeTimer: () -> Unit = {},
    onStartPandoraTimer: (Int, PandoraPhase) -> Unit = { _, _ -> },
    onPauseResumePandoraTimer: () -> Unit = {},
    onSnoozeChrono: (AiToyActivity) -> Unit = {},
    onStopChrono: (AiToyActivity) -> Unit = {},
    onToggleSunriseSimulation: () -> Unit = {},
    onPreviewSunriseDemo: () -> Unit = {},
    onToggleHaptics: () -> Unit = {},
    onInsertNativeCalendarEvent: () -> Unit,
    onOpenAddDockItemDialog: () -> Unit,
    onToggleItemCompleted: (UnifiedScheduleItem) -> Unit,
    onDeleteCustomItem: (UnifiedScheduleItem) -> Unit,
    onOpenGmailApp: () -> Unit,
    onOpenOutlookApp: () -> Unit,
    onOpenNewNoteDialog: () -> Unit,
    onTogglePinNote: (DockNoteEntity) -> Unit,
    onDeleteNote: (Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Black,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    ) {
        DockControlCenterContent(
            initialSection = initialSection,
            isFullScreenPage = false,
            settings = settings,
            calendarPermissionGranted = calendarPermissionGranted,
            syncedAccounts = syncedAccounts,
            connectedAccounts = connectedAccounts,
            alarms = alarms,
            chronoState = chronoState,
            worldCitySearchResults = worldCitySearchResults,
            scheduleItems = scheduleItems,
            selectedFilter = selectedFilter,
            notes = notes,
            agentMessages = agentMessages,
            isAgentThinking = isAgentThinking,
            actions = actions,
            onBackOrDismiss = onDismiss,
            onOpenChronoScreen = {
                onDismiss()
                onOpenChronoScreen()
            },
            onToggleLandscapeMode = onToggleLandscapeMode,
            onSelectClockStyle = onSelectClockStyle,
            onSelectAgentTheme = onSelectAgentTheme,
            onToggle24Hour = onToggle24Hour,
            onToggleKeepAwake = onToggleKeepAwake,
            onToggleNightRed = onToggleNightRed,
            onToggleNightTimeOnly = onToggleNightTimeOnly,
            onUpdateNightTimeRange = onUpdateNightTimeRange,
            onToggleShowPortHub = onToggleShowPortHub,
            onToggleShowAgendaTicker = onToggleShowAgendaTicker,
            onChangeDimmer = onChangeDimmer,
            onSelectCity = onSelectCity,
            onSelectSecondaryCity = onSelectSecondaryCity,
            onSaveDualCities = onSaveDualCities,
            onSearchWorldCities = onSearchWorldCities,
            onSaveLlmConfig = onSaveLlmConfig,
            onSendAgentPrompt = onSendAgentPrompt,
            onLaunchPocketPalApp = onLaunchPocketPalApp,
            onClearAgentHistory = onClearAgentHistory,
            onSelectFilter = onSelectFilter,
            onRequestCalendarPermission = onRequestCalendarPermission,
            onRefreshCalendars = onRefreshCalendars,
            onOpenAccountSyncSettings = onOpenAccountSyncSettings,
            onOpenAddAccountSettings = onOpenAddAccountSettings,
            onAddConnectedAccount = onAddConnectedAccount,
            onToggleConnectedAccountSync = onToggleConnectedAccountSync,
            onRemoveConnectedAccount = onRemoveConnectedAccount,
            onAddAlarm = onAddAlarm,
            onToggleAlarm = onToggleAlarm,
            onDeleteAlarm = onDeleteAlarm,
            onTriggerAlarmNow = onTriggerAlarmNow,
            onStartTimer = onStartTimer,
            onPauseResumeTimer = onPauseResumeTimer,
            onStartPandoraTimer = onStartPandoraTimer,
            onPauseResumePandoraTimer = onPauseResumePandoraTimer,
            onSnoozeChrono = onSnoozeChrono,
            onStopChrono = onStopChrono,
            onToggleSunriseSimulation = onToggleSunriseSimulation,
            onPreviewSunriseDemo = onPreviewSunriseDemo,
            onToggleHaptics = onToggleHaptics,
            onInsertNativeCalendarEvent = onInsertNativeCalendarEvent,
            onOpenAddDockItemDialog = onOpenAddDockItemDialog,
            onToggleItemCompleted = onToggleItemCompleted,
            onDeleteCustomItem = onDeleteCustomItem,
            onOpenGmailApp = onOpenGmailApp,
            onOpenOutlookApp = onOpenOutlookApp,
            onOpenNewNoteDialog = onOpenNewNoteDialog,
            onTogglePinNote = onTogglePinNote,
            onDeleteNote = onDeleteNote
        )
    }
}

/**
 * Industry-Standard Full-Screen Settings & Control Hub Page accessed by swiping right from Clock.
 */
@Composable
fun DockSettingsStandByPage(
    settings: DockSettings,
    calendarPermissionGranted: Boolean,
    syncedAccounts: List<Pair<String, AccountProviderBadge>>,
    connectedAccounts: List<ConnectedAccountEntity> = emptyList(),
    alarms: List<DockAlarmEntity> = emptyList(),
    chronoState: ActiveChronoHudState = ActiveChronoHudState(),
    worldCitySearchResults: List<CityPreset> = WeatherRepository.CITY_PRESETS,
    scheduleItems: List<UnifiedScheduleItem>,
    selectedFilter: AccountProviderBadge?,
    notes: List<DockNoteEntity>,
    agentMessages: List<AgentMessageEntity>,
    isAgentThinking: Boolean,
    actions: DockSettingsActions = DockSettingsActions(),
    onBackToClock: () -> Unit,
    onOpenChronoScreen: () -> Unit = {},
    onToggleLandscapeMode: () -> Unit,
    onSelectClockStyle: (String) -> Unit,
    onSelectAgentTheme: (String) -> Unit,
    onToggle24Hour: () -> Unit,
    onToggleKeepAwake: () -> Unit,
    onToggleNightRed: () -> Unit,
    onToggleNightTimeOnly: () -> Unit = {},
    onUpdateNightTimeRange: (Int, Int, Int, Int) -> Unit = { _, _, _, _ -> },
    onToggleShowPortHub: () -> Unit,
    onToggleShowAgendaTicker: () -> Unit,
    onChangeDimmer: (Float) -> Unit,
    onSelectCity: (String) -> Unit,
    onSelectSecondaryCity: (String) -> Unit = {},
    onSaveDualCities: (String, String) -> Unit = { _, _ -> },
    onSearchWorldCities: (String) -> Unit = {},
    onSaveLlmConfig: (endpoint: String, model: String) -> Unit,
    onSendAgentPrompt: (String) -> Unit,
    onLaunchPocketPalApp: (String) -> Unit,
    onClearAgentHistory: () -> Unit,
    onSelectFilter: (AccountProviderBadge?) -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onRefreshCalendars: () -> Unit,
    onOpenAccountSyncSettings: () -> Unit,
    onOpenAddAccountSettings: () -> Unit,
    onAddConnectedAccount: (String, String, String) -> Unit = { _, _, _ -> },
    onToggleConnectedAccountSync: (ConnectedAccountEntity) -> Unit = {},
    onRemoveConnectedAccount: (ConnectedAccountEntity) -> Unit = {},
    onAddAlarm: (Int, Int, String) -> Unit = { _, _, _ -> },
    onToggleAlarm: (DockAlarmEntity) -> Unit = {},
    onDeleteAlarm: (Long) -> Unit = {},
    onTriggerAlarmNow: (DockAlarmEntity?) -> Unit = {},
    onStartTimer: (Int, String) -> Unit = { _, _ -> },
    onPauseResumeTimer: () -> Unit = {},
    onStartPandoraTimer: (Int, PandoraPhase) -> Unit = { _, _ -> },
    onPauseResumePandoraTimer: () -> Unit = {},
    onSnoozeChrono: (AiToyActivity) -> Unit = {},
    onStopChrono: (AiToyActivity) -> Unit = {},
    onToggleSunriseSimulation: () -> Unit = {},
    onPreviewSunriseDemo: () -> Unit = {},
    onToggleHaptics: () -> Unit = {},
    onInsertNativeCalendarEvent: () -> Unit,
    onOpenAddDockItemDialog: () -> Unit,
    onToggleItemCompleted: (UnifiedScheduleItem) -> Unit,
    onDeleteCustomItem: (UnifiedScheduleItem) -> Unit,
    onOpenGmailApp: () -> Unit,
    onOpenOutlookApp: () -> Unit,
    onOpenNewNoteDialog: () -> Unit,
    onTogglePinNote: (DockNoteEntity) -> Unit,
    onDeleteNote: (Long) -> Unit
) {
    DockControlCenterContent(
        initialSection = 0,
        isFullScreenPage = true,
        settings = settings,
        calendarPermissionGranted = calendarPermissionGranted,
        syncedAccounts = syncedAccounts,
        connectedAccounts = connectedAccounts,
        alarms = alarms,
        chronoState = chronoState,
        worldCitySearchResults = worldCitySearchResults,
        scheduleItems = scheduleItems,
        selectedFilter = selectedFilter,
        notes = notes,
        agentMessages = agentMessages,
        isAgentThinking = isAgentThinking,
        actions = actions,
        onBackOrDismiss = onBackToClock,
        onOpenChronoScreen = onOpenChronoScreen,
        onToggleLandscapeMode = onToggleLandscapeMode,
        onSelectClockStyle = onSelectClockStyle,
        onSelectAgentTheme = onSelectAgentTheme,
        onToggle24Hour = onToggle24Hour,
        onToggleKeepAwake = onToggleKeepAwake,
        onToggleNightRed = onToggleNightRed,
        onToggleNightTimeOnly = onToggleNightTimeOnly,
        onUpdateNightTimeRange = onUpdateNightTimeRange,
        onToggleShowPortHub = onToggleShowPortHub,
        onToggleShowAgendaTicker = onToggleShowAgendaTicker,
        onChangeDimmer = onChangeDimmer,
        onSelectCity = onSelectCity,
        onSelectSecondaryCity = onSelectSecondaryCity,
        onSaveDualCities = onSaveDualCities,
        onSearchWorldCities = onSearchWorldCities,
        onSaveLlmConfig = onSaveLlmConfig,
        onSendAgentPrompt = onSendAgentPrompt,
        onLaunchPocketPalApp = onLaunchPocketPalApp,
        onClearAgentHistory = onClearAgentHistory,
        onSelectFilter = onSelectFilter,
        onRequestCalendarPermission = onRequestCalendarPermission,
        onRefreshCalendars = onRefreshCalendars,
        onOpenAccountSyncSettings = onOpenAccountSyncSettings,
        onOpenAddAccountSettings = onOpenAddAccountSettings,
        onAddConnectedAccount = onAddConnectedAccount,
        onToggleConnectedAccountSync = onToggleConnectedAccountSync,
        onRemoveConnectedAccount = onRemoveConnectedAccount,
        onAddAlarm = onAddAlarm,
        onToggleAlarm = onToggleAlarm,
        onDeleteAlarm = onDeleteAlarm,
        onTriggerAlarmNow = onTriggerAlarmNow,
        onStartTimer = onStartTimer,
        onPauseResumeTimer = onPauseResumeTimer,
        onStartPandoraTimer = onStartPandoraTimer,
        onPauseResumePandoraTimer = onPauseResumePandoraTimer,
        onSnoozeChrono = onSnoozeChrono,
        onStopChrono = onStopChrono,
        onToggleSunriseSimulation = onToggleSunriseSimulation,
        onPreviewSunriseDemo = onPreviewSunriseDemo,
        onToggleHaptics = onToggleHaptics,
        onInsertNativeCalendarEvent = onInsertNativeCalendarEvent,
        onOpenAddDockItemDialog = onOpenAddDockItemDialog,
        onToggleItemCompleted = onToggleItemCompleted,
        onDeleteCustomItem = onDeleteCustomItem,
        onOpenGmailApp = onOpenGmailApp,
        onOpenOutlookApp = onOpenOutlookApp,
        onOpenNewNoteDialog = onOpenNewNoteDialog,
        onTogglePinNote = onTogglePinNote,
        onDeleteNote = onDeleteNote
    )
}

@Composable
private fun DockControlCenterContent(
    initialSection: Int = 0,
    isFullScreenPage: Boolean = false,
    settings: DockSettings,
    calendarPermissionGranted: Boolean,
    syncedAccounts: List<Pair<String, AccountProviderBadge>>,
    connectedAccounts: List<ConnectedAccountEntity>,
    alarms: List<DockAlarmEntity>,
    chronoState: ActiveChronoHudState,
    worldCitySearchResults: List<CityPreset>,
    scheduleItems: List<UnifiedScheduleItem>,
    selectedFilter: AccountProviderBadge?,
    notes: List<DockNoteEntity>,
    agentMessages: List<AgentMessageEntity>,
    isAgentThinking: Boolean,
    actions: DockSettingsActions,
    onBackOrDismiss: () -> Unit,
    onOpenChronoScreen: () -> Unit = {},
    onToggleLandscapeMode: () -> Unit,
    onSelectClockStyle: (String) -> Unit,
    onSelectAgentTheme: (String) -> Unit,
    onToggle24Hour: () -> Unit,
    onToggleKeepAwake: () -> Unit,
    onToggleNightRed: () -> Unit,
    onToggleNightTimeOnly: () -> Unit,
    onUpdateNightTimeRange: (Int, Int, Int, Int) -> Unit,
    onToggleShowPortHub: () -> Unit,
    onToggleShowAgendaTicker: () -> Unit,
    onChangeDimmer: (Float) -> Unit,
    onSelectCity: (String) -> Unit,
    onSelectSecondaryCity: (String) -> Unit,
    onSaveDualCities: (String, String) -> Unit,
    onSearchWorldCities: (String) -> Unit,
    onSaveLlmConfig: (endpoint: String, model: String) -> Unit,
    onSendAgentPrompt: (String) -> Unit,
    onLaunchPocketPalApp: (String) -> Unit,
    onClearAgentHistory: () -> Unit,
    onSelectFilter: (AccountProviderBadge?) -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onRefreshCalendars: () -> Unit,
    onOpenAccountSyncSettings: () -> Unit,
    onOpenAddAccountSettings: () -> Unit,
    onAddConnectedAccount: (String, String, String) -> Unit,
    onToggleConnectedAccountSync: (ConnectedAccountEntity) -> Unit,
    onRemoveConnectedAccount: (ConnectedAccountEntity) -> Unit,
    onAddAlarm: (Int, Int, String) -> Unit,
    onToggleAlarm: (DockAlarmEntity) -> Unit,
    onDeleteAlarm: (Long) -> Unit,
    onTriggerAlarmNow: (DockAlarmEntity?) -> Unit,
    onStartTimer: (Int, String) -> Unit,
    onPauseResumeTimer: () -> Unit,
    onStartPandoraTimer: (Int, PandoraPhase) -> Unit,
    onPauseResumePandoraTimer: () -> Unit,
    onSnoozeChrono: (AiToyActivity) -> Unit,
    onStopChrono: (AiToyActivity) -> Unit,
    onToggleSunriseSimulation: () -> Unit = {},
    onPreviewSunriseDemo: () -> Unit = {},
    onToggleHaptics: () -> Unit = {},
    onInsertNativeCalendarEvent: () -> Unit,
    onOpenAddDockItemDialog: () -> Unit,
    onToggleItemCompleted: (UnifiedScheduleItem) -> Unit,
    onDeleteCustomItem: (UnifiedScheduleItem) -> Unit,
    onOpenGmailApp: () -> Unit,
    onOpenOutlookApp: () -> Unit,
    onOpenNewNoteDialog: () -> Unit,
    onTogglePinNote: (DockNoteEntity) -> Unit,
    onDeleteNote: (Long) -> Unit
) {
    val core = DockSettingsCoreActions(
        onToggleLandscapeMode = onToggleLandscapeMode,
        onSelectClockStyle = onSelectClockStyle,
        onSelectAgentTheme = onSelectAgentTheme,
        onToggle24Hour = onToggle24Hour,
        onToggleKeepAwake = onToggleKeepAwake,
        onToggleNightRed = onToggleNightRed,
        onToggleNightTimeOnly = onToggleNightTimeOnly,
        onUpdateNightTimeRange = onUpdateNightTimeRange,
        onToggleShowPortHub = onToggleShowPortHub,
        onToggleShowAgendaTicker = onToggleShowAgendaTicker,
        onChangeDimmer = onChangeDimmer,
        onSelectCity = onSelectCity,
        onSelectSecondaryCity = onSelectSecondaryCity,
        onSearchWorldCities = onSearchWorldCities,
        onSaveLlmConfig = onSaveLlmConfig,
        onRequestCalendarPermission = onRequestCalendarPermission,
        onAddAlarm = onAddAlarm,
        onToggleAlarm = onToggleAlarm,
        onDeleteAlarm = onDeleteAlarm,
        onToggleSunriseSimulation = onToggleSunriseSimulation,
        onPreviewSunriseDemo = onPreviewSunriseDemo,
        onToggleHaptics = onToggleHaptics,
        onOpenChronoScreen = onOpenChronoScreen
    )

    IosSettingsScreen(
        settings = settings,
        alarms = alarms,
        calendarPermissionGranted = calendarPermissionGranted,
        worldCitySearchResults = worldCitySearchResults,
        core = core,
        actions = actions,
        onClose = onBackOrDismiss,
        initialPage = SettingsPage.fromLegacySection(initialSection),
        closeLabel = if (isFullScreenPage) "Clock" else "Close",
        presentedAsSheet = !isFullScreenPage,
        modifier = if (isFullScreenPage) Modifier.fillMaxSize() else Modifier.fillMaxWidth().heightIn(max = 760.dp),
        assistantPanel = {
            AgentCorePanel(
                modelName = settings.localLlmModelName,
                endpointUrl = settings.localLlmEndpoint,
                isThinking = isAgentThinking,
                messages = agentMessages,
                onSendPrompt = onSendAgentPrompt,
                onLaunchPocketPalApp = onLaunchPocketPalApp,
                onOpenLlmSettings = {},
                onClearHistory = onClearAgentHistory
            )
        },
        accountsPanel = {
            SyncBridgeAndWidgetsPanel(
                calendarPermissionGranted = calendarPermissionGranted,
                syncedAccounts = syncedAccounts,
                connectedAccounts = connectedAccounts,
                alarms = alarms,
                chronoState = chronoState,
                scheduleItems = scheduleItems,
                selectedFilter = selectedFilter,
                onSelectFilter = onSelectFilter,
                onRequestCalendarPermission = onRequestCalendarPermission,
                onRefreshCalendars = onRefreshCalendars,
                onOpenAccountSyncSettings = onOpenAccountSyncSettings,
                onOpenAddAccountSettings = onOpenAddAccountSettings,
                onAddConnectedAccount = onAddConnectedAccount,
                onToggleConnectedAccountSync = onToggleConnectedAccountSync,
                onRemoveConnectedAccount = onRemoveConnectedAccount,
                onAddAlarm = onAddAlarm,
                onToggleAlarm = onToggleAlarm,
                onDeleteAlarm = onDeleteAlarm,
                onTriggerAlarmNow = onTriggerAlarmNow,
                onStartTimer = onStartTimer,
                onPauseResumeTimer = onPauseResumeTimer,
                onStartPandoraTimer = onStartPandoraTimer,
                onPauseResumePandoraTimer = onPauseResumePandoraTimer,
                onSnoozeChrono = onSnoozeChrono,
                onStopChrono = onStopChrono,
                onInsertNativeCalendarEvent = onInsertNativeCalendarEvent,
                onOpenAddDockItemDialog = onOpenAddDockItemDialog,
                onToggleItemCompleted = onToggleItemCompleted,
                onDeleteCustomItem = onDeleteCustomItem,
                onOpenGmailApp = onOpenGmailApp,
                onOpenOutlookApp = onOpenOutlookApp
            )
        },
        notesPanel = {
            DockNotesPanel(
                notes = notes,
                onOpenNewNoteDialog = onOpenNewNoteDialog,
                onTogglePin = onTogglePinNote,
                onDeleteNote = onDeleteNote
            )
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddDockAgendaDialog(
    connectedAccounts: List<ConnectedAccountEntity> = emptyList(),
    onDismiss: () -> Unit,
    onConfirm: (
        title: String,
        subtitle: String,
        providerType: String,
        startOffsetMinutes: Int,
        durationMinutes: Int,
        locationOrSender: String
    ) -> Unit = { _, _, _, _, _, _ -> },
    onConfirmWithWindow: (
        title: String,
        subtitle: String,
        providerType: String,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int,
        locationOrSender: String
    ) -> Unit = { _, _, _, _, _, _, _, _ -> }
) {
    val nowCal = remember { Calendar.getInstance() }
    val initStartTotal = remember { nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE) }
    val initEndTotal = remember { (initStartTotal + 60) % 1440 }

    var title by remember { mutableStateOf("") }
    var subtitle by remember { mutableStateOf("") }
    var providerType by remember { mutableStateOf("GMAIL") }
    var locationOrSender by remember { mutableStateOf("") }
    var startHour by remember { mutableIntStateOf(initStartTotal / 60) }
    var startMinute by remember { mutableIntStateOf(initStartTotal % 60) }
    var endHour by remember { mutableIntStateOf(initEndTotal / 60) }
    var endMinute by remember { mutableIntStateOf(initEndTotal % 60) }

    com.example.ui.components.ios.IosAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Schedule Calendar / Activity Window",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Quick Activity Presets (Triggers StandBy Animation):",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        Triple("Lunch Time", "Lunch Time // Meal Refuel", 12 to 30 to (13 to 30)),
                        Triple("Gym Time", "Gym Time // Workout Session", 18 to 0 to (19 to 0)),
                        Triple("Sleep Time", "Sleep Time // Night Rest", 23 to 0 to (7 to 0)),
                        Triple("Meeting", "Team Sync Meeting", (initStartTotal / 60) to (initStartTotal % 60) to ((initEndTotal / 60) to (initEndTotal % 60)))
                    ).forEach { (presetChip, presetTitle, windowPair) ->
                        FilterChip(
                            selected = title == presetTitle,
                            onClick = {
                                title = presetTitle
                                subtitle = "Calendar Schedule • $presetChip"
                                locationOrSender = when (presetChip) {
                                    "Lunch Time" -> "Dining / Cafe"
                                    "Gym Time" -> "Fitness Center"
                                    "Sleep Time" -> "Bedside Standby"
                                    else -> "Conference Call"
                                }
                                startHour = windowPair.first.first
                                startMinute = windowPair.first.second
                                endHour = windowPair.second.first
                                endMinute = windowPair.second.second
                            },
                            label = { Text(presetChip, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("preset_schedule_${presetChip.lowercase().replace(" ", "_")}")
                        )
                    }
                }

                // Connected Account / Source Selector
                Text(
                    text = "Connected Account / Calendar Source:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (connectedAccounts.isNotEmpty()) {
                        connectedAccounts.forEach { acc ->
                            val isSelected = subtitle == acc.emailAddress && providerType == acc.providerType
                            val chipColor = if (acc.providerType == "OUTLOOK") OutlookBlue else GmailCoral
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    providerType = acc.providerType
                                    subtitle = acc.emailAddress
                                },
                                label = {
                                    Text(
                                        "${acc.providerType}: ${acc.emailAddress}",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = chipColor.copy(alpha = 0.22f),
                                    selectedLabelColor = chipColor
                                )
                            )
                        }
                    }
                    listOf("GMAIL" to "Gmail", "OUTLOOK" to "Outlook", "LOCAL" to "Dock Schedule").forEach { (key, label) ->
                        FilterChip(
                            selected = providerType == key && connectedAccounts.none { it.emailAddress == subtitle },
                            onClick = { providerType = key },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Event Title (e.g., Lunch Time, Gym Time, Sleep Time, Meeting)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_agenda_title")
                )

                // TIME WINDOW RANGE SELECTOR (Start Time – End Time)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF1E1E20), RoundedCornerShape(14.dp))
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .padding(12.dp)
                        .testTag("schedule_time_window_range_selector"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Time window",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentSky
                        )
                        Text(
                            text = "%02d:%02d – %02d:%02d".format(startHour, startMinute, endHour, endMinute),
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = AccentGold
                        )
                    }

                    NightTimeEndpointAdjusterRow(
                        label = "Start Time",
                        hour = startHour,
                        minute = startMinute,
                        onAdjustMinutes = { delta ->
                            val total = ((startHour * 60 + startMinute + delta) % 1440 + 1440) % 1440
                            startHour = total / 60
                            startMinute = total % 60
                        },
                        testTagPrefix = "agenda_window_start"
                    )

                    NightTimeEndpointAdjusterRow(
                        label = "End Time",
                        hour = endHour,
                        minute = endMinute,
                        onAdjustMinutes = { delta ->
                            val total = ((endHour * 60 + endMinute + delta) % 1440 + 1440) % 1440
                            endHour = total / 60
                            endMinute = total % 60
                        },
                        testTagPrefix = "agenda_window_end"
                    )

                    // Quick Time Window Presets
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            Triple("Now + 45m", (initStartTotal / 60) to (initStartTotal % 60), ((initStartTotal + 45) % 1440 / 60) to ((initStartTotal + 45) % 60)),
                            Triple("12:30–13:30", 12 to 30, 13 to 30),
                            Triple("18:00–19:00", 18 to 0, 19 to 0),
                            Triple("23:00–07:00", 23 to 0, 7 to 0)
                        ).forEach { (lbl, sPair, ePair) ->
                            FilterChip(
                                selected = startHour == sPair.first && startMinute == sPair.second &&
                                    endHour == ePair.first && endMinute == ePair.second,
                                onClick = {
                                    startHour = sPair.first
                                    startMinute = sPair.second
                                    endHour = ePair.first
                                    endMinute = ePair.second
                                },
                                label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text("Account / Summary Note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = locationOrSender,
                    onValueChange = { locationOrSender = it },
                    label = { Text("Room / Link / Sender") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (title.isNotBlank()) {
                        onConfirmWithWindow(
                            title,
                            subtitle.ifBlank { "$providerType Synced Schedule" },
                            providerType,
                            startHour,
                            startMinute,
                            endHour,
                            endMinute,
                            locationOrSender
                        )
                        onDismiss()
                    }
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("confirm_add_agenda_button")
            ) {
                Text("Pin Time Window")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        shape = RoundedCornerShape(24.dp)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddDockNoteDialog(
    onDismiss: () -> Unit,
    onConfirm: (title: String, content: String, category: String, isPinned: Boolean) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Quick Memo") }
    var isPinned by remember { mutableStateOf(true) }

    com.example.ui.components.ios.IosAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "New Offline Dock Note",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Quick Memo", "Action Item", "AI Draft").forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Note Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_note_title")
                )

                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Note Details / Markdown") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_note_content")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pin to StandBy Clock Screen",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    com.example.ui.components.ios.IosSwitch(
                        checked = isPinned,
                        onCheckedChange = { isPinned = it }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (title.isNotBlank() || content.isNotBlank()) {
                        onConfirm(
                            title.ifBlank { "Dock Memo" },
                            content,
                            category,
                            isPinned
                        )
                        onDismiss()
                    }
                },
                enabled = title.isNotBlank() || content.isNotBlank(),
                modifier = Modifier.testTag("confirm_add_note_button")
            ) {
                Text("Save Note")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
private fun NightTimeEndpointAdjusterRow(
    label: String,
    hour: Int,
    minute: Int,
    onAdjustMinutes: (Int) -> Unit,
    testTagPrefix: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "%02d:%02d".format(hour, minute),
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                "-1h" to -60,
                "-15m" to -15,
                "+15m" to 15,
                "+1h" to 60
            ).forEach { (btnLabel, deltaMins) ->
                OutlinedButton(
                    onClick = { onAdjustMinutes(deltaMins) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("${testTagPrefix}_${btnLabel.replace("+", "plus_").replace("-", "minus_")}")
                ) {
                    Text(
                        text = btnLabel,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}
