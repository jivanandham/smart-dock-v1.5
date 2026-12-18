package com.example.ui.components.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Nightlight
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.RemoveCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.local.DockAlarmEntity
import com.example.data.preferences.AccentTheme
import com.example.data.preferences.ClockFace
import com.example.data.preferences.DockSettings
import com.example.data.weather.CityPreset
import com.example.ui.components.CatCoat
import com.example.ui.components.ios.IosActionRow
import com.example.ui.components.ios.IosAlert
import com.example.ui.components.ios.IosAlertAction
import com.example.ui.components.ios.IosCellContent
import com.example.ui.components.ios.IosCheckRow
import com.example.ui.components.ios.IosColorSwatch
import com.example.ui.components.ios.IosColors
import com.example.ui.components.ios.IosGroupedSection
import com.example.ui.components.ios.IosLargeTitle
import com.example.ui.components.ios.IosNavigationBar
import com.example.ui.components.ios.IosPlainRowDividerInset
import com.example.ui.components.ios.IosRow
import com.example.ui.components.ios.IosSearchField
import com.example.ui.components.ios.IosSegmentedControl
import com.example.ui.components.ios.IosSheet
import com.example.ui.components.ios.IosSlider
import com.example.ui.components.ios.IosSwitch
import com.example.ui.components.ios.IosTextButton
import com.example.ui.components.ios.IosTextFieldRow
import com.example.ui.components.ios.IosTimeWheel
import com.example.ui.components.ios.IosToggleRow
import com.example.ui.components.ios.IosType
import com.example.ui.components.ios.iosSpring
import com.example.ui.theme.AccentCoral
import com.example.ui.theme.AccentGold
import com.example.ui.theme.AccentSky
import com.example.ui.theme.AccentViolet
import com.example.wellness.FestivalOutfit
import kotlinx.coroutines.delay

/**
 * Callbacks for the settings that the old control-centre did not expose. Every default is a
 * no-op so previews and tests can render the screen without a ViewModel.
 */
data class DockSettingsActions(
    val isPremium: Boolean = false,
    /** Readable reason the last weather refresh failed, shown on the Weather page. */
    val weatherNotice: String? = null,
    val onSaveCompanion: (useCat: Boolean, coat: String, name: String) -> Unit = { _, _, _ -> },
    val onSetFestivalOutfit: (String) -> Unit = {},
    val onSetCompanionSounds: (mode: String, volume: Float) -> Unit = { _, _ -> },
    val onSaveDisplayCare: (autoDim: Boolean, burnIn: Boolean, speakBriefing: Boolean) -> Unit = { _, _, _ -> },
    val onSetAdaptiveBrightness: (Boolean) -> Unit = {},
    val onSetScreensaverOnScreenOff: (Boolean) -> Unit = {},
    val onSetAutoReturnToCompanion: (Boolean) -> Unit = {},
    val onSetWeatherAnimationCity: (String) -> Unit = {},
    val onSaveMeetingAlerts: (enabled: Boolean, leadMinutes: Int, hideTitles: Boolean) -> Unit = { _, _, _ -> },
    val onSaveKidsMode: (enabled: Boolean, bedHour: Int, bedMinute: Int, wakeHour: Int, wakeMinute: Int) -> Unit = { _, _, _, _, _ -> },
    val onOpenWellness: () -> Unit = {},
    val onOpenTop3: () -> Unit = {},
    val onOpenHealthConnect: () -> Unit = {},
    val onOpenPetTwin: () -> Unit = {},
    val onOpenReliability: () -> Unit = {},
    val onOpenPaywall: () -> Unit = {}
)

/** Callbacks the settings screen shares with the original control centre. */
data class DockSettingsCoreActions(
    val onToggleLandscapeMode: () -> Unit = {},
    val onSelectClockStyle: (String) -> Unit = {},
    val onSelectAgentTheme: (String) -> Unit = {},
    val onToggle24Hour: () -> Unit = {},
    val onToggleKeepAwake: () -> Unit = {},
    val onToggleNightRed: () -> Unit = {},
    val onToggleNightTimeOnly: () -> Unit = {},
    val onUpdateNightTimeRange: (Int, Int, Int, Int) -> Unit = { _, _, _, _ -> },
    val onToggleShowPortHub: () -> Unit = {},
    val onToggleShowAgendaTicker: () -> Unit = {},
    val onChangeDimmer: (Float) -> Unit = {},
    val onSelectCity: (String) -> Unit = {},
    val onSelectSecondaryCity: (String) -> Unit = {},
    val onSearchWorldCities: (String) -> Unit = {},
    val onSaveLlmConfig: (String, String) -> Unit = { _, _ -> },
    val onRequestCalendarPermission: () -> Unit = {},
    val onAddAlarm: (Int, Int, String) -> Unit = { _, _, _ -> },
    val onToggleAlarm: (DockAlarmEntity) -> Unit = {},
    val onDeleteAlarm: (Long) -> Unit = {},
    val onToggleSunriseSimulation: () -> Unit = {},
    val onPreviewSunriseDemo: () -> Unit = {},
    val onToggleHaptics: () -> Unit = {},
    val onOpenChronoScreen: () -> Unit = {}
)

private val NavStackSaver = Saver<SettingsNavStack, List<String>>(
    save = { s -> s.pages.map { it.name } },
    restore = { names -> SettingsNavStack(names.mapNotNull { n -> SettingsPage.entries.firstOrNull { it.name == n } }.ifEmpty { listOf(SettingsPage.ROOT) }) }
)

/**
 * The iPhone-style Settings app: a searchable root list that pushes detail pages with the
 * iOS slide transition, an edge swipe or system back to pop, and a split view on wide screens.
 *
 * [assistantPanel], [accountsPanel] and [notesPanel] are the feature panels shown under the
 * settings of the Assistant, Calendar & Accounts and Notes pages.
 */
@Composable
fun IosSettingsScreen(
    settings: DockSettings,
    alarms: List<DockAlarmEntity>,
    calendarPermissionGranted: Boolean,
    worldCitySearchResults: List<CityPreset>,
    core: DockSettingsCoreActions,
    actions: DockSettingsActions,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    initialPage: SettingsPage = SettingsPage.ROOT,
    closeLabel: String = "Clock",
    presentedAsSheet: Boolean = false,
    assistantPanel: @Composable () -> Unit = {},
    accountsPanel: @Composable () -> Unit = {},
    notesPanel: @Composable () -> Unit = {}
) {
    var nav by rememberSaveable(stateSaver = NavStackSaver) { mutableStateOf(SettingsNavStack.startingAt(initialPage)) }
    var citySlot by rememberSaveable { mutableIntStateOf(0) }

    BackHandler(enabled = nav.canPop) { nav = nav.pop() }

    val pageContent: @Composable (SettingsPage, Boolean) -> Unit = { page, showBack ->
        SettingsPageHost(
            page = page,
            nav = nav,
            showBack = showBack,
            closeLabel = closeLabel,
            presentedAsSheet = presentedAsSheet,
            settings = settings,
            alarms = alarms,
            calendarPermissionGranted = calendarPermissionGranted,
            worldCitySearchResults = worldCitySearchResults,
            citySlot = citySlot,
            core = core,
            actions = actions,
            onNavigate = { target, slot ->
                if (slot != null) citySlot = slot
                nav = nav.push(target)
            },
            onOpenDirect = { target -> nav = nav.openDirect(target) },
            onBack = { if (nav.canPop) nav = nav.pop() else onClose() },
            onClose = onClose,
            assistantPanel = assistantPanel,
            accountsPanel = accountsPanel,
            notesPanel = notesPanel
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(IosColors.groupedBackground)
            .testTag("dock_settings_page")
    ) {
        val split = !presentedAsSheet && maxWidth >= 700.dp
        if (split) {
            // iPad-style split view: the root list stays on the left, detail pages on the right.
            val detail = if (nav.current == SettingsPage.ROOT) nav.push(SettingsPage.GENERAL) else nav
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.width(340.dp).fillMaxHeight()) {
                    SettingsPageHost(
                        page = SettingsPage.ROOT,
                        nav = detail,
                        showBack = true,
                        closeLabel = closeLabel,
                        presentedAsSheet = false,
                        settings = settings,
                        alarms = alarms,
                        calendarPermissionGranted = calendarPermissionGranted,
                        worldCitySearchResults = worldCitySearchResults,
                        citySlot = citySlot,
                        core = core,
                        actions = actions,
                        onNavigate = { target, _ -> nav = SettingsNavStack().push(target) },
                        onOpenDirect = { target -> nav = SettingsNavStack().openDirect(target) },
                        onBack = onClose,
                        onClose = onClose,
                        selectedTopLevel = detail.pages.getOrNull(1)
                    )
                }
                Box(
                    Modifier
                        .width(0.5.dp)
                        .fillMaxHeight()
                        .background(IosColors.separator)
                )
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    PushTransition(stack = detail) { page ->
                        pageContent(page, page.parent != SettingsPage.ROOT)
                    }
                }
            }
        } else {
            PushTransition(
                stack = nav,
                onSwipeBack = if (nav.canPop) ({ nav = nav.pop() }) else null
            ) { page ->
                pageContent(page, true)
            }
        }
    }
}

/** iOS push/pop: the new page slides over from the right, the old one parallaxes and dims. */
@Composable
private fun PushTransition(
    stack: SettingsNavStack,
    onSwipeBack: (() -> Unit)? = null,
    content: @Composable (SettingsPage) -> Unit
) {
    val density = LocalDensity.current
    val edge = with(density) { 28.dp.toPx() }
    val trigger = with(density) { 90.dp.toPx() }
    AnimatedContent(
        targetState = stack,
        contentKey = { it.current },
        transitionSpec = {
            val push = targetState.pages.size >= initialState.pages.size
            val spec = iosSpring<androidx.compose.ui.unit.IntOffset>(0.42f, 1f)
            val fade = tween<Float>(260)
            if (push) {
                (slideInHorizontally(spec) { it } togetherWith
                    (slideOutHorizontally(spec) { -it / 3 } + fadeOut(fade, targetAlpha = 0.4f)))
                    .apply { targetContentZIndex = 1f }
            } else {
                ((slideInHorizontally(spec) { -it / 3 } + fadeIn(fade, initialAlpha = 0.4f)) togetherWith
                    slideOutHorizontally(spec) { it })
                    .apply { targetContentZIndex = -1f }
            }
        },
        label = "settingsPush",
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (onSwipeBack != null) {
                    Modifier.pointerInput(stack.pages.size) {
                        var startX = 0f
                        var dragged = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { o -> startX = o.x; dragged = 0f },
                            onDragEnd = { if (startX <= edge && dragged > trigger) onSwipeBack() },
                            onHorizontalDrag = { change, delta ->
                                if (startX <= edge) {
                                    dragged += delta
                                    change.consume()
                                }
                            }
                        )
                    }
                } else Modifier
            )
    ) { s ->
        Box(Modifier.fillMaxSize().background(IosColors.groupedBackground)) {
            content(s.current)
        }
    }
}

@Composable
private fun SettingsPageHost(
    page: SettingsPage,
    nav: SettingsNavStack,
    showBack: Boolean,
    closeLabel: String,
    presentedAsSheet: Boolean,
    settings: DockSettings,
    alarms: List<DockAlarmEntity>,
    calendarPermissionGranted: Boolean,
    worldCitySearchResults: List<CityPreset>,
    citySlot: Int,
    core: DockSettingsCoreActions,
    actions: DockSettingsActions,
    onNavigate: (SettingsPage, Int?) -> Unit,
    onOpenDirect: (SettingsPage) -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit,
    selectedTopLevel: SettingsPage? = null,
    assistantPanel: @Composable () -> Unit = {},
    accountsPanel: @Composable () -> Unit = {},
    notesPanel: @Composable () -> Unit = {}
) {
    val scroll = rememberScrollState()
    var trailing: (@Composable () -> Unit)? = null
    var alarmEditing by remember { mutableStateOf(false) }
    if (page == SettingsPage.ROOT && presentedAsSheet) {
        trailing = { IosTextButton("Done", onClose, bold = true) }
    }
    if (page == SettingsPage.ALARMS && alarms.isNotEmpty()) {
        trailing = { IosTextButton(if (alarmEditing) "Done" else "Edit", { alarmEditing = !alarmEditing }, bold = alarmEditing) }
    }
    val isRoot = page == SettingsPage.ROOT
    val backLabel = when {
        isRoot -> closeLabel
        else -> page.parent?.title ?: "Settings"
    }
    val titleAlpha = if (isRoot) ((scroll.value - 40) / 40f).coerceIn(0f, 1f) else 1f

    Column(Modifier.fillMaxSize()) {
        IosNavigationBar(
            title = if (page == SettingsPage.WEATHER_CITY) (if (citySlot == 0) "Primary City" else "Secondary City") else page.title,
            backLabel = backLabel,
            onBack = when {
                isRoot && presentedAsSheet -> null
                isRoot || showBack -> onBack
                else -> null
            },
            titleAlpha = titleAlpha,
            trailing = trailing
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            when (page) {
                SettingsPage.ROOT -> RootPage(settings, calendarPermissionGranted, selectedTopLevel, onNavigate, onOpenDirect)
                SettingsPage.GENERAL -> GeneralPage(settings, core, actions)
                SettingsPage.DISPLAY -> DisplayPage(settings, core, actions)
                SettingsPage.NIGHT -> NightPage(settings, core, actions)
                SettingsPage.WEATHER -> WeatherPage(settings, actions) { slot -> onNavigate(SettingsPage.WEATHER_CITY, slot) }
                SettingsPage.WEATHER_CITY -> CityPickerPage(settings, citySlot, worldCitySearchResults, core, onDone = onBack)
                SettingsPage.COMPANION -> CompanionPage(settings, actions)
                SettingsPage.WELLNESS -> WellnessPage(actions)
                SettingsPage.ALARMS -> AlarmsPage(settings, alarms, alarmEditing, core, actions)
                SettingsPage.CALENDAR -> CalendarPage(settings, actions, accountsPanel)
                SettingsPage.NOTES -> notesPanel()
                SettingsPage.ASSISTANT -> AssistantPage(settings, core, actions, assistantPanel)
                SettingsPage.PRIVACY -> PrivacyPage(settings, calendarPermissionGranted, core, actions)
                SettingsPage.ABOUT -> AboutPage(settings)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Root
// ---------------------------------------------------------------------------------------------

private data class RootItem(val page: SettingsPage, val icon: androidx.compose.ui.graphics.vector.ImageVector, val tint: Color)

private val rootGroups = listOf(
    listOf(
        RootItem(SettingsPage.GENERAL, Icons.Default.Settings, IosColors.gray),
        RootItem(SettingsPage.DISPLAY, Icons.Default.BrightnessHigh, IosColors.tint),
        RootItem(SettingsPage.NIGHT, Icons.Default.Nightlight, IosColors.indigo),
        RootItem(SettingsPage.WEATHER, Icons.Default.Cloud, IosColors.teal)
    ),
    listOf(
        RootItem(SettingsPage.COMPANION, Icons.Default.Pets, IosColors.orange),
        RootItem(SettingsPage.WELLNESS, Icons.Default.Favorite, IosColors.pink),
        RootItem(SettingsPage.ALARMS, Icons.Default.Alarm, IosColors.orange)
    ),
    listOf(
        RootItem(SettingsPage.CALENDAR, Icons.Default.CalendarMonth, IosColors.red),
        RootItem(SettingsPage.NOTES, Icons.AutoMirrored.Filled.StickyNote2, IosColors.yellow),
        RootItem(SettingsPage.ASSISTANT, Icons.Default.AutoAwesome, IosColors.purple)
    ),
    listOf(
        RootItem(SettingsPage.PRIVACY, Icons.Default.PrivacyTip, IosColors.tint),
        RootItem(SettingsPage.ABOUT, Icons.Default.Info, IosColors.gray)
    )
)

private fun rootValue(page: SettingsPage, s: DockSettings, calendarGranted: Boolean): String? = when (page) {
    SettingsPage.NIGHT -> if (s.nightTimeOnlyEnabled) "On" else "Off"
    SettingsPage.WEATHER -> s.cityName
    SettingsPage.DISPLAY -> AccentTheme.fromKey(s.agentTheme).label
    SettingsPage.CALENDAR -> if (calendarGranted) null else "No access"
    else -> null
}

@Composable
private fun ColumnScope.RootPage(
    settings: DockSettings,
    calendarPermissionGranted: Boolean,
    selected: SettingsPage?,
    onNavigate: (SettingsPage, Int?) -> Unit,
    onOpenDirect: (SettingsPage) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    Column {
        IosLargeTitle("Settings", Modifier.padding(start = 0.dp))
        IosSearchField(query, { query = it }, Modifier.testTag("settings_search"))
    }
    if (query.isNotBlank()) {
        val results = SettingsSearchIndex.search(query)
        if (results.isEmpty()) {
            Text(
                "No results for “${query.trim()}”",
                style = IosType.body,
                color = IosColors.secondaryLabel,
                modifier = Modifier.fillMaxWidth().padding(top = 40.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        } else {
            IosGroupedSection(dividerInset = IosPlainRowDividerInset) {
                results.forEach { r ->
                    IosRow(
                        title = r.title,
                        subtitle = generateSequence(r.page) { it.parent }
                            .filter { it != SettingsPage.ROOT }
                            .toList().reversed()
                            .joinToString(" › ") { it.title },
                        showChevron = true,
                        onClick = { onOpenDirect(r.page) }
                    )
                }
            }
        }
        return
    }

    // Profile card: the companion, like the Apple ID card at the top of iPhone Settings.
    IosGroupedSection {
        val coat = CatCoat.fromKey(settings.catCoat)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 76.dp)
                .clickable(role = Role.Button) { onNavigate(SettingsPage.COMPANION, null) }
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("settings_profile_card"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(coat.light, coat.base, coat.dark))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Pets, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (settings.useCatCompanion) settings.catName.ifBlank { "Companion" } else "Robot companion",
                    style = IosType.title.copy(fontSize = IosType.largeTitle.fontSize * 0.66f),
                    color = IosColors.label
                )
                Text(
                    if (settings.useCatCompanion) "${coat.label} · Companion, sounds, outfits" else "Companion, sounds, outfits",
                    style = IosType.footnote,
                    color = IosColors.secondaryLabel
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = IosColors.tertiaryLabel, modifier = Modifier.size(22.dp))
        }
    }

    rootGroups.forEach { group ->
        IosGroupedSection {
            group.forEach { item ->
                IosRow(
                    title = item.page.title,
                    icon = item.icon,
                    iconBackground = item.tint,
                    value = rootValue(item.page, settings, calendarPermissionGranted),
                    showChevron = true,
                    onClick = { onNavigate(item.page, null) },
                    modifier = Modifier
                        .background(if (selected == item.page) IosColors.cellPressed else Color.Transparent)
                        .testTag("settings_row_${item.page.name.lowercase()}")
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Pages
// ---------------------------------------------------------------------------------------------

@Composable
private fun GeneralPage(s: DockSettings, core: DockSettingsCoreActions, a: DockSettingsActions) {
    val context = LocalContext.current
    IosGroupedSection(
        footer = "Shows hours from 00 to 23 on the clock, alarms and agenda.",
        dividerInset = IosPlainRowDividerInset
    ) {
        IosToggleRow("24-Hour Time", s.use24HourFormat, { core.onToggle24Hour() })
    }
    IosGroupedSection(dividerInset = IosPlainRowDividerInset) {
        IosToggleRow("Haptics", s.hapticsEnabled, { core.onToggleHaptics() }, subtitle = "Light taps when you swipe and toggle")
        IosToggleRow("Keep Screen On", s.keepScreenAwake, { core.onToggleKeepAwake() }, subtitle = "Stops the screen locking while docked")
        IosToggleRow("Lock Landscape", s.forceLandscapeMode, { core.onToggleLandscapeMode() }, subtitle = "Keeps the wide dock layout when the device is upright")
    }
    IosGroupedSection(header = "Home Screen", dividerInset = IosPlainRowDividerInset) {
        IosToggleRow("Agenda Ticker", s.showAgendaTicker, { core.onToggleShowAgendaTicker() }, subtitle = "Next event and briefing under the clock")
        IosToggleRow("Power Flow Bar", s.showPortHubTelemetry, { core.onToggleShowPortHub() }, subtitle = "Charging power, voltage and temperature")
        IosToggleRow("Return to Companion", s.autoReturnToCompanionEnabled, a.onSetAutoReturnToCompanion, subtitle = "Go back to the companion page when idle")
    }
    IosGroupedSection(
        header = "Screensaver",
        footer = "When the screen turns off while charging, Android can show the dock as a screensaver.",
        dividerInset = IosPlainRowDividerInset
    ) {
        IosToggleRow("Show When Screen Turns Off", s.screensaverOnScreenOff, a.onSetScreensaverOnScreenOff)
        IosRow("System Screensaver Settings", showChevron = true, onClick = {
            openFirst(context, Intent("android.settings.DREAM_SETTINGS"), Intent(android.provider.Settings.ACTION_DISPLAY_SETTINGS))
        })
    }
}

private val accentSwatches = listOf(
    AccentTheme.CORAL to AccentCoral,
    AccentTheme.SKY to AccentSky,
    AccentTheme.GOLD to AccentGold,
    AccentTheme.VIOLET to AccentViolet
)

@Composable
private fun DisplayPage(s: DockSettings, core: DockSettingsCoreActions, a: DockSettingsActions) {
    val current = AccentTheme.fromKey(s.agentTheme)
    IosGroupedSection(header = "Accent Colour") {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            accentSwatches.forEach { (theme, color) ->
                IosColorSwatch(color, theme == current, theme.label, { core.onSelectAgentTheme(theme.key) })
            }
        }
    }
    IosGroupedSection(header = "Clock Face", dividerInset = IosPlainRowDividerInset) {
        val face = ClockFace.fromKey(s.clockStyle)
        val subtitles = mapOf(
            ClockFace.STANDARD to "Flip clock with the companion stage",
            ClockFace.FLIP to "Large split-flap digits",
            ClockFace.MATRIX to "Digital dot-matrix",
            ClockFace.CHRONO to "Analogue dial"
        )
        ClockFace.entries.forEach { f ->
            IosCheckRow(f.label, f == face, { core.onSelectClockStyle(f.key) }, subtitle = subtitles[f])
        }
    }
    var brightness by remember(s.brightnessDimmer) { mutableFloatStateOf(s.brightnessDimmer) }
    IosGroupedSection(
        header = "Brightness",
        footer = "Adaptive Brightness follows the light sensor. Dim in the Dark lowers the screen further at night.",
        dividerInset = IosPlainRowDividerInset
    ) {
        IosCellContent {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.BrightnessHigh, null, tint = IosColors.secondaryLabel, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(10.dp))
                IosSlider(
                    value = brightness,
                    onValueChange = { brightness = it },
                    valueRange = 0.25f..1f,
                    tint = Color.White,
                    contentDescription = "Brightness",
                    onValueChangeFinished = { core.onChangeDimmer(brightness) },
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(10.dp))
                Icon(Icons.Default.BrightnessHigh, null, tint = IosColors.label, modifier = Modifier.size(24.dp))
            }
        }
        IosToggleRow("Adaptive Brightness", s.adaptiveBrightnessEnabled, a.onSetAdaptiveBrightness)
        IosToggleRow("Dim in the Dark", s.autoDimInDark, { a.onSaveDisplayCare(it, s.burnInProtection, s.speakMorningBriefing) })
    }
    IosGroupedSection(
        footer = "Moves the clock by a few pixels every minute so an OLED screen doesn't keep a ghost image.",
        dividerInset = IosPlainRowDividerInset
    ) {
        IosToggleRow("Burn-in Protection", s.burnInProtection, { a.onSaveDisplayCare(s.autoDimInDark, it, s.speakMorningBriefing) })
    }
}

/** Time row that expands an inline wheel, like the Starts/Ends rows of the iOS Calendar. */
@Composable
private fun ExpandingTimeRow(
    title: String,
    hour: Int,
    minute: Int,
    use24h: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    onChange: (Int, Int) -> Unit
) {
    Column {
        IosRow(
            title = title,
            onClick = onToggle,
            trailing = {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(IosColors.fill)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        formatSettingsTime(hour, minute, use24h),
                        style = IosType.body,
                        color = if (expanded) IosColors.tint else IosColors.label
                    )
                }
            }
        )
        AnimatedVisibility(visible = expanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            IosTimeWheel(hour, minute, use24h, onChange, label = title, modifier = Modifier.padding(bottom = 8.dp))
        }
    }
}

@Composable
private fun NightPage(s: DockSettings, core: DockSettingsCoreActions, a: DockSettingsActions) {
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    fun toggle(k: String) { expanded = if (expanded == k) null else k }

    IosGroupedSection(
        footer = "During the schedule the dock becomes an always-on display: a pure black screen with only the time in white, readable from across the room. The screen stays on, and the companion and weather are hidden.",
        dividerInset = IosPlainRowDividerInset
    ) {
        IosToggleRow("Night Clock", s.nightTimeOnlyEnabled, { core.onToggleNightTimeOnly() })
    }
    IosGroupedSection(header = "Schedule", dividerInset = IosPlainRowDividerInset) {
        ExpandingTimeRow("Starts", s.nightStartHour, s.nightStartMinute, s.use24HourFormat, expanded == "start", { toggle("start") }) { h, m ->
            core.onUpdateNightTimeRange(h, m, s.nightEndHour, s.nightEndMinute)
        }
        ExpandingTimeRow("Ends", s.nightEndHour, s.nightEndMinute, s.use24HourFormat, expanded == "end", { toggle("end") }) { h, m ->
            core.onUpdateNightTimeRange(s.nightStartHour, s.nightStartMinute, h, m)
        }
    }
    IosGroupedSection(
        footer = "Turns the whole display red so it doesn't light up a dark bedroom.",
        dividerInset = IosPlainRowDividerInset
    ) {
        IosToggleRow("Red Night Light", s.nightRedMode, { core.onToggleNightRed() })
    }
    IosGroupedSection(
        header = "Kids Mode",
        footer = "The companion sleeps at bedtime and wakes up when it's OK to get up.",
        dividerInset = IosPlainRowDividerInset
    ) {
        IosToggleRow("Kids Mode", s.kidsModeEnabled, {
            a.onSaveKidsMode(it, s.kidsBedHour, s.kidsBedMinute, s.kidsWakeHour, s.kidsWakeMinute)
        })
        if (s.kidsModeEnabled) {
            ExpandingTimeRow("Bedtime", s.kidsBedHour, s.kidsBedMinute, s.use24HourFormat, expanded == "bed", { toggle("bed") }) { h, m ->
                a.onSaveKidsMode(true, h, m, s.kidsWakeHour, s.kidsWakeMinute)
            }
            ExpandingTimeRow("OK to Wake", s.kidsWakeHour, s.kidsWakeMinute, s.use24HourFormat, expanded == "wake", { toggle("wake") }) { h, m ->
                a.onSaveKidsMode(true, s.kidsBedHour, s.kidsBedMinute, h, m)
            }
        }
    }
}

@Composable
private fun WeatherPage(s: DockSettings, a: DockSettingsActions, onPickCity: (Int) -> Unit) {
    if (a.weatherNotice != null) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(IosColors.orange.copy(alpha = 0.16f))
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("weather_notice"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Cloud, null, tint = IosColors.orange, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text(a.weatherNotice, style = IosType.subhead, color = IosColors.label)
        }
    }
    IosGroupedSection(header = "Locations", dividerInset = IosPlainRowDividerInset) {
        IosRow("Primary", value = s.cityName, showChevron = true, onClick = { onPickCity(0) }, modifier = Modifier.testTag("settings_city_primary"))
        IosRow("Secondary", value = s.secondaryCityName, showChevron = true, onClick = { onPickCity(1) })
    }
    IosGroupedSection(
        header = "Sky Animation",
        footer = "Rain, snow and daylight on the companion stage follow this city."
    ) {
        IosCellContent {
            IosSegmentedControl(
                options = listOf(s.cityName, s.secondaryCityName),
                selectedIndex = if (s.weatherAnimationCity == "SECONDARY") 1 else 0,
                onSelect = { a.onSetWeatherAnimationCity(if (it == 1) "SECONDARY" else "PRIMARY") }
            )
        }
    }
}

@Composable
private fun CityPickerPage(
    s: DockSettings,
    slot: Int,
    results: List<CityPreset>,
    core: DockSettingsCoreActions,
    onDone: () -> Unit
) {
    var query by rememberSaveable(slot) { mutableStateOf("") }
    LaunchedEffect(slot) { core.onSearchWorldCities("") }
    val current = if (slot == 0) s.cityName else s.secondaryCityName
    IosSearchField(query, { query = it; core.onSearchWorldCities(it) }, placeholder = "Search cities")
    if (results.isEmpty()) {
        Text("No cities found", style = IosType.body, color = IosColors.secondaryLabel, modifier = Modifier.padding(start = 16.dp))
    } else {
        IosGroupedSection(dividerInset = IosPlainRowDividerInset) {
            results.take(40).forEach { city ->
                IosCheckRow(
                    title = city.name,
                    subtitle = listOf(city.regionLabel, city.countryCode).filter { it.isNotBlank() }.joinToString(", "),
                    selected = city.name.equals(current, ignoreCase = true),
                    onClick = {
                        if (slot == 0) core.onSelectCity(city.name) else core.onSelectSecondaryCity(city.name)
                        onDone()
                    }
                )
            }
        }
    }
}

@Composable
private fun CompanionPage(s: DockSettings, a: DockSettingsActions) {
    var name by remember(s.catName) { mutableStateOf(s.catName) }
    LaunchedEffect(name) {
        val trimmed = name.trim()
        if (trimmed.isNotEmpty() && trimmed != s.catName) {
            delay(600)
            a.onSaveCompanion(s.useCatCompanion, s.catCoat, trimmed)
        }
    }
    IosGroupedSection(footer = "Turn off to show the original robot instead of the cat.", dividerInset = IosPlainRowDividerInset) {
        IosToggleRow("Cat Companion", s.useCatCompanion, { a.onSaveCompanion(it, s.catCoat, s.catName) })
        if (s.useCatCompanion) {
            IosTextFieldRow("Name", name, { name = it.take(24) }, placeholder = "Mochi")
        }
    }
    if (s.useCatCompanion) {
        val coat = CatCoat.fromKey(s.catCoat)
        IosGroupedSection(header = "Coat", footer = if (a.isPremium) null else "More coats come with Premium.", dividerInset = IosPlainRowDividerInset) {
            CatCoat.entries.forEach { option ->
                val locked = !a.isPremium && option != CatCoat.ORANGE_TABBY
                IosCheckRow(
                    title = option.label,
                    subtitle = if (locked) "Premium" else null,
                    selected = option == coat,
                    onClick = { if (locked) a.onOpenPaywall() else a.onSaveCompanion(true, option.name, s.catName) },
                    leading = {
                        Box(
                            Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(option.light, option.base, option.dark)))
                        )
                    }
                )
            }
        }
    }
    val outfit = s.effectiveFestivalOutfitOverride(System.currentTimeMillis()).uppercase()
    IosGroupedSection(
        header = "Holiday Outfit",
        footer = "Automatic dresses the companion for holidays on your calendar. A chosen outfit lasts until tomorrow.",
        dividerInset = IosPlainRowDividerInset
    ) {
        IosCheckRow("Automatic", outfit == "AUTO" || outfit.isBlank(), { a.onSetFestivalOutfit("AUTO") })
        IosCheckRow("None", outfit == "NONE" || outfit == "OFF", { a.onSetFestivalOutfit("NONE") })
        FestivalOutfit.entries.forEach { f ->
            IosCheckRow(
                title = "${f.emoji}  ${f.festivalName}",
                subtitle = f.outfitLabel,
                selected = outfit == f.key,
                onClick = { a.onSetFestivalOutfit(f.key) }
            )
        }
    }
    val modes = listOf("ALL" to "All", "REMINDERS" to "Reminders", "OFF" to "Off")
    var volume by remember(s.companionSoundsVolume) { mutableFloatStateOf(s.companionSoundsVolume) }
    IosGroupedSection(header = "Sounds", footer = "Reminders plays sounds only for alarms, timers and nudges.") {
        IosCellContent {
            IosSegmentedControl(
                options = modes.map { it.second },
                selectedIndex = modes.indexOfFirst { it.first == s.companionSoundsMode }.coerceAtLeast(0),
                onSelect = { a.onSetCompanionSounds(modes[it].first, volume) }
            )
            if (s.companionSoundsMode != "OFF") {
                IosSlider(
                    value = volume,
                    onValueChange = { volume = it },
                    contentDescription = "Companion volume",
                    onValueChangeFinished = { a.onSetCompanionSounds(s.companionSoundsMode, volume) }
                )
            }
        }
    }
    IosGroupedSection(dividerInset = IosPlainRowDividerInset) {
        IosRow("Pet Twin", subtitle = "Draw the companion from a photo of your pet", value = if (a.isPremium) null else "Premium", showChevron = true, onClick = a.onOpenPetTwin)
    }
}

@Composable
private fun WellnessPage(a: DockSettingsActions) {
    IosGroupedSection(footer = "Gentle nudges for water, movement and breaks, shown by the companion.") {
        IosRow("Wellness Reminders", icon = Icons.Default.Favorite, iconBackground = IosColors.pink, showChevron = true, onClick = a.onOpenWellness)
        IosRow("Today's Top 3", icon = Icons.Default.AutoAwesome, iconBackground = IosColors.orange, showChevron = true, onClick = a.onOpenTop3)
    }
    IosGroupedSection(footer = "Reads heart rate and sleep from Health Connect, for example from a Fitbit.") {
        IosRow("Health Connect", icon = Icons.Default.Favorite, iconBackground = IosColors.red, showChevron = true, onClick = a.onOpenHealthConnect)
    }
}

@Composable
private fun AlarmsPage(
    s: DockSettings,
    alarms: List<DockAlarmEntity>,
    editing: Boolean,
    core: DockSettingsCoreActions,
    a: DockSettingsActions
) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<DockAlarmEntity?>(null) }

    IosGroupedSection(dividerInset = IosPlainRowDividerInset) {
        IosRow("Alarms, Timers & Focus", subtitle = "Open the full clock screen", showChevron = true, onClick = core.onOpenChronoScreen)
    }
    IosGroupedSection(header = "Alarms", dividerInset = IosPlainRowDividerInset) {
        alarms.sortedBy { it.hour * 60 + it.minute }.forEach { alarm ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .padding(start = 16.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedVisibility(editing) {
                    Box(
                        Modifier
                            .size(40.dp)
                            .clickable(role = Role.Button) { pendingDelete = alarm }
                            .semantics { contentDescription = "Delete alarm ${formatSettingsTime(alarm.hour, alarm.minute, s.use24HourFormat)}" },
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Icon(Icons.Default.RemoveCircle, null, tint = IosColors.red, modifier = Modifier.size(22.dp))
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        formatSettingsTime(alarm.hour, alarm.minute, s.use24HourFormat),
                        style = IosType.largeTitle.copy(fontWeight = FontWeight.Light),
                        color = if (alarm.isEnabled) IosColors.label else IosColors.secondaryLabel
                    )
                    Text(
                        listOf(alarm.label.ifBlank { "Alarm" }, describeRepeatMask(alarm.repeatDaysMask)).joinToString(", "),
                        style = IosType.footnote,
                        color = IosColors.secondaryLabel
                    )
                }
                if (!editing) {
                    IosSwitch(
                        checked = alarm.isEnabled,
                        onCheckedChange = { core.onToggleAlarm(alarm) },
                        contentDescription = "Alarm ${formatSettingsTime(alarm.hour, alarm.minute, s.use24HourFormat)}"
                    )
                }
            }
        }
        IosActionRow("Add Alarm", { adding = true }, Modifier.testTag("settings_add_alarm"))
    }
    IosGroupedSection(
        header = "Wake-up",
        footer = "Brightens the screen and warms its colour over the 30 minutes before your next alarm.",
        dividerInset = IosPlainRowDividerInset
    ) {
        IosToggleRow("Sunrise Simulation", s.sunriseSimulationEnabled, { core.onToggleSunriseSimulation() })
        IosActionRow("Preview Sunrise", core.onPreviewSunriseDemo)
    }
    IosGroupedSection(
        footer = "Checks battery optimisation and exact-alarm permission so alarms ring on time.",
        dividerInset = IosPlainRowDividerInset
    ) {
        IosRow("Alarm Reliability", showChevron = true, onClick = a.onOpenReliability)
    }

    if (adding) {
        var hour by rememberSaveable { mutableIntStateOf(7) }
        var minute by rememberSaveable { mutableIntStateOf(0) }
        var label by rememberSaveable { mutableStateOf("") }
        IosSheet(
            title = "Add Alarm",
            onDismiss = { adding = false },
            confirmLabel = "Save",
            onConfirm = {
                core.onAddAlarm(hour, minute, label.trim().ifEmpty { "Alarm" })
                adding = false
            },
            startExpanded = true
        ) {
            IosTimeWheel(hour, minute, s.use24HourFormat, { h, m -> hour = h; minute = m }, label = "Alarm")
            Spacer(Modifier.height(16.dp))
            IosGroupedSection(modifier = Modifier.padding(horizontal = 16.dp), dividerInset = IosPlainRowDividerInset) {
                IosTextFieldRow("Label", label, { label = it.take(40) }, placeholder = "Alarm")
            }
        }
    }
    pendingDelete?.let { alarm ->
        IosAlert(
            title = "Delete Alarm?",
            message = "${formatSettingsTime(alarm.hour, alarm.minute, s.use24HourFormat)} · ${alarm.label.ifBlank { "Alarm" }}",
            onDismissRequest = { pendingDelete = null },
            actions = listOf(
                IosAlertAction("Cancel", { pendingDelete = null }, IosAlertAction.Style.Cancel),
                IosAlertAction("Delete", {
                    core.onDeleteAlarm(alarm.id)
                    pendingDelete = null
                }, IosAlertAction.Style.Destructive)
            )
        )
    }
}

@Composable
private fun CalendarPage(s: DockSettings, a: DockSettingsActions, accountsPanel: @Composable () -> Unit) {
    val leads = listOf(1, 5, 10, 15)
    IosGroupedSection(
        header = "Meeting Alerts",
        footer = "The companion taps its watch before each meeting on your calendar.",
        dividerInset = IosPlainRowDividerInset
    ) {
        IosToggleRow("Meeting Alerts", s.meetingAlertsEnabled, { a.onSaveMeetingAlerts(it, s.meetingAlertLeadMinutes, s.hideMeetingTitles) })
        if (s.meetingAlertsEnabled) {
            IosCellContent {
                Text("Alert before", style = IosType.footnote, color = IosColors.secondaryLabel)
                IosSegmentedControl(
                    options = leads.map { "$it min" },
                    selectedIndex = leads.indexOf(s.meetingAlertLeadMinutes).coerceAtLeast(0),
                    onSelect = { a.onSaveMeetingAlerts(true, leads[it], s.hideMeetingTitles) }
                )
            }
        }
    }
    Column {
        Text(
            "Accounts & Agenda",
            style = IosType.footnote,
            color = IosColors.secondaryLabel,
            modifier = Modifier.padding(start = 16.dp, bottom = 7.dp)
        )
        accountsPanel()
    }
}

@Composable
private fun AssistantPage(
    s: DockSettings,
    core: DockSettingsCoreActions,
    a: DockSettingsActions,
    assistantPanel: @Composable () -> Unit
) {
    val context = LocalContext.current
    var endpoint by remember(s.localLlmEndpoint) { mutableStateOf(s.localLlmEndpoint) }
    var model by remember(s.localLlmModelName) { mutableStateOf(s.localLlmModelName) }
    val changed = endpoint.trim() != s.localLlmEndpoint || model.trim() != s.localLlmModelName
    val endpointValid = endpoint.trim().let { it.startsWith("http://") || it.startsWith("https://") }
    IosGroupedSection(
        header = "On-Device Model",
        footer = if (endpointValid || endpoint.isBlank()) {
            "Any OpenAI-compatible server, such as PocketPal or llama.cpp, on this device or your network."
        } else {
            "The address must start with http:// or https://."
        },
        dividerInset = IosPlainRowDividerInset
    ) {
        IosTextFieldRow("Address", endpoint, { endpoint = it }, placeholder = "http://127.0.0.1:8080/v1/chat/completions",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
        IosTextFieldRow("Model", model, { model = it }, placeholder = "gemma-2-2b-it")
        IosActionRow("Save", {
            core.onSaveLlmConfig(endpoint.trim(), model.trim())
            Toast.makeText(context, "Assistant settings saved", Toast.LENGTH_SHORT).show()
        }, enabled = changed && endpointValid && model.isNotBlank())
    }
    IosGroupedSection(footer = "Reads the morning briefing aloud when you first wake the dock.", dividerInset = IosPlainRowDividerInset) {
        IosToggleRow("Speak Morning Briefing", s.speakMorningBriefing, { a.onSaveDisplayCare(s.autoDimInDark, s.burnInProtection, it) })
    }
    Column {
        Text("Conversation", style = IosType.footnote, color = IosColors.secondaryLabel, modifier = Modifier.padding(start = 16.dp, bottom = 7.dp))
        assistantPanel()
    }
}

@Composable
private fun PrivacyPage(
    s: DockSettings,
    calendarPermissionGranted: Boolean,
    core: DockSettingsCoreActions,
    a: DockSettingsActions
) {
    val context = LocalContext.current
    IosGroupedSection(
        footer = "Shows “Busy” instead of meeting names on the dock, so visitors can't read your calendar.",
        dividerInset = IosPlainRowDividerInset
    ) {
        IosToggleRow("Hide Meeting Titles", s.hideMeetingTitles, { a.onSaveMeetingAlerts(s.meetingAlertsEnabled, s.meetingAlertLeadMinutes, it) })
    }
    IosGroupedSection(header = "Permissions", dividerInset = IosPlainRowDividerInset) {
        IosRow(
            "Calendar",
            value = if (calendarPermissionGranted) "Allowed" else "Not Allowed",
            showChevron = true,
            onClick = {
                if (calendarPermissionGranted) openAppDetails(context) else core.onRequestCalendarPermission()
            }
        )
        IosRow("Alarm Reliability", showChevron = true, onClick = a.onOpenReliability)
        IosRow("App Permissions", showChevron = true, onClick = { openAppDetails(context) })
    }
    IosGroupedSection(
        footer = "The assistant runs on the model you set in Assistant. Messages are sent only to that address.",
        dividerInset = IosPlainRowDividerInset
    ) {
        IosRow("Assistant Server", value = Uri.parse(s.localLlmEndpoint).host ?: "Not set")
    }
}

@Composable
private fun AboutPage(s: DockSettings) {
    IosGroupedSection(dividerInset = IosPlainRowDividerInset) {
        IosRow("Version", value = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        IosRow("Android", value = Build.VERSION.RELEASE ?: "")
        IosRow("Device", value = listOfNotNull(Build.MANUFACTURER?.replaceFirstChar { it.uppercase() }, Build.MODEL).joinToString(" "))
        IosRow("Companion", value = if (s.useCatCompanion) s.catName else "Robot")
    }
}

// ---------------------------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------------------------

private fun openFirst(context: Context, vararg intents: Intent) {
    for (intent in intents) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (_: Exception) {
            // try the next one
        }
    }
    Toast.makeText(context, "This setting isn't available on this device", Toast.LENGTH_SHORT).show()
}

private fun openAppDetails(context: Context) = openFirst(
    context,
    Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
    Intent(android.provider.Settings.ACTION_SETTINGS)
)
