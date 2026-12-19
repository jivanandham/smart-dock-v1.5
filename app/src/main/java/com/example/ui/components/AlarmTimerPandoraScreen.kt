package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.DockLog
import com.example.data.calendar.UnifiedScheduleItem
import com.example.data.local.DockAlarmEntity
import com.example.data.weather.WeatherStationData
import com.example.ui.SunriseState
import com.example.ui.components.chrono.CapsuleButton
import com.example.ui.components.chrono.ChronoTab
import com.example.ui.components.chrono.ClockDigits
import com.example.ui.components.chrono.CountdownRing
import com.example.ui.components.chrono.DockPageHeader
import com.example.ui.components.chrono.FocusPreset
import com.example.ui.components.chrono.FocusPresets
import com.example.ui.components.chrono.HeaderIconButton
import com.example.ui.components.chrono.PagePanel
import com.example.ui.components.chrono.RoundActionButton
import com.example.ui.components.chrono.RunState
import com.example.ui.components.chrono.TimerPresets
import com.example.ui.components.chrono.alarmSubtitle
import com.example.ui.components.chrono.chronoStatusLine
import com.example.ui.components.chrono.clockText
import com.example.ui.components.chrono.endsAtText
import com.example.ui.components.chrono.focusRunState
import com.example.ui.components.chrono.formatCountdownClock
import com.example.ui.components.chrono.friendlyPhase
import com.example.ui.components.chrono.nextAlarmLine
import com.example.ui.components.chrono.presetLabel
import com.example.ui.components.chrono.ringingTab
import com.example.ui.components.chrono.secondsToWheel
import com.example.ui.components.chrono.timerRunState
import com.example.ui.components.chrono.wheelToSeconds
import com.example.ui.components.ios.IosColors
import com.example.ui.components.ios.IosGroupedSection
import com.example.ui.components.ios.IosPlainRowDividerInset
import com.example.ui.components.ios.IosRow
import com.example.ui.components.ios.IosSegmentedControl
import com.example.ui.components.ios.IosSwitch
import com.example.ui.components.ios.IosTextButton
import com.example.ui.components.ios.IosTextFieldRow
import com.example.ui.components.ios.IosTimeWheel
import com.example.ui.components.ios.IosToggleRow
import com.example.ui.components.ios.IosType
import com.example.ui.components.ios.IosWheelPicker
import com.example.ui.components.settings.formatSettingsTime
import com.example.ui.util.DockHapticFeedback
import com.example.ui.util.rememberDockHaptics

private val AlarmTint = IosColors.orange
private val TimerTint = IosColors.orange
private val FocusTint = IosColors.indigo

/**
 * Full-screen Alarms, Timer & Focus page, laid out like the iOS Clock app: one segmented
 * control, the companion on the left (landscape) or on top (portrait), and the selected tool
 * beside it. Whatever is ringing takes over the tool area with large Snooze and Stop buttons.
 */
@Composable
fun AlarmTimerPandoraStandByPage(
    isLandscape: Boolean,
    currentTimeMillis: Long,
    use24Hour: Boolean,
    alarms: List<DockAlarmEntity>,
    chronoState: ActiveChronoHudState,
    scheduleItems: List<UnifiedScheduleItem>,
    isAgentThinking: Boolean,
    onBackToClock: () -> Unit,
    onOpenSchedules: () -> Unit,
    onOpenSettings: () -> Unit,
    onAddAlarm: (hour: Int, minute: Int, label: String) -> Unit,
    onToggleAlarm: (DockAlarmEntity) -> Unit,
    onDeleteAlarm: (Long) -> Unit,
    onTriggerAlarmNow: (DockAlarmEntity?) -> Unit,
    onStartTimer: (durationSeconds: Int, label: String) -> Unit,
    onPauseResumeTimer: () -> Unit,
    onStartPandoraTimer: (durationMinutes: Int, phase: PandoraPhase) -> Unit,
    onPauseResumePandoraTimer: () -> Unit,
    onSnoozeChrono: (AiToyActivity) -> Unit,
    onStopChrono: (AiToyActivity) -> Unit,
    sunriseState: SunriseState = SunriseState(),
    sunriseSimulationEnabled: Boolean = true,
    onToggleSunriseSimulation: () -> Unit = {},
    onPreviewSunriseDemo: () -> Unit = {},
    onCancelSunrisePreview: () -> Unit = {},
    hapticsEnabled: Boolean = true,
    currentWeather: WeatherStationData? = null,
    modifier: Modifier = Modifier
) {
    val haptics = rememberDockHaptics(hapticsEnabled)
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    val tab = ChronoTab.entries[tabIndex]

    // Whatever starts ringing comes to the front.
    val ringing = ringingTab(chronoState)
    LaunchedEffect(ringing) { if (ringing != null) tabIndex = ringing.ordinal }

    val stageActivity = when {
        chronoState.isAlarmRinging -> AiToyActivity.ALARM
        chronoState.isTimerRinging || chronoState.isTimerRunning -> AiToyActivity.TIMER
        chronoState.isPandoraRinging || chronoState.isPandoraRunning -> AiToyActivity.PANDORA_TIMER
        tab == ChronoTab.ALARMS -> AiToyActivity.ALARM
        tab == ChronoTab.TIMER -> AiToyActivity.TIMER
        else -> AiToyActivity.PANDORA_TIMER
    }
    val timerState = timerRunState(chronoState)
    val focusState = focusRunState(chronoState)
    val segments = listOf(
        "Alarms",
        if (timerState == RunState.RUNNING) "Timer ${formatCountdownClock(chronoState.timerRemainingSeconds)}" else "Timer",
        if (focusState == RunState.RUNNING) "Focus ${formatCountdownClock(chronoState.pandoraRemainingSeconds)}" else "Focus"
    )
    val segmented: @Composable () -> Unit = {
        Box {
            IosSegmentedControl(
                options = segments,
                selectedIndex = tabIndex,
                onSelect = { haptics.tick(); tabIndex = it },
                modifier = Modifier.testTag("chrono_screen_segments")
            )
            // Invisible per-tab handles, kept for tests and automation.
            Row(Modifier.matchParentSize()) {
                listOf("alarms", "timer", "pandora").forEachIndexed { i, name ->
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(role = Role.Tab, onClickLabel = segments[i]) { haptics.tick(); tabIndex = i }
                            .testTag("chrono_screen_tab_$name")
                    )
                }
            }
        }
    }

    Column(
        modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag("alarm_timer_pandora_page"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        DockPageHeader(
            title = "Alarms, Timer & Focus",
            clockText = clockText(currentTimeMillis, use24Hour),
            onBack = onBackToClock,
            isLandscape = isLandscape,
            backTag = "btn_back_to_clock_from_chrono",
            center = segmented
        ) {
            HeaderIconButton(Icons.Default.CalendarMonth, "Calendar & Schedule", onOpenSchedules, Modifier.testTag("btn_goto_schedules_from_chrono"))
            HeaderIconButton(Icons.Default.Tune, "Settings", onOpenSettings, Modifier.testTag("btn_goto_settings_from_chrono"))
        }

        val stage: @Composable (Modifier) -> Unit = { m ->
            CompanionStagePanel(
                currentTimeMillis = currentTimeMillis,
                scheduleItems = scheduleItems,
                isAgentThinking = isAgentThinking,
                activity = stageActivity,
                chronoState = chronoState,
                // On the Alarms tab the list already says what's next; don't repeat it on the stage.
                caption = chronoStatusLine(chronoState, alarms, currentTimeMillis, use24Hour)
                    .takeUnless { tab == ChronoTab.ALARMS && !chronoState.hasAnyActiveOrRinging },
                hapticsEnabled = hapticsEnabled,
                currentWeather = currentWeather,
                modifier = m
            )
        }
        val tool: @Composable (Modifier) -> Unit = { m ->
            Box(m) {
                AnimatedContent(
                    targetState = if (ringing != null) null else tab,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                    label = "chrono_tool"
                ) { shown ->
                    when (shown) {
                        null -> RingingPanel(chronoState, haptics, onSnoozeChrono, onStopChrono)
                        ChronoTab.ALARMS -> AlarmsPane(
                            alarms = alarms,
                            nowMillis = currentTimeMillis,
                            use24Hour = use24Hour,
                            chronoState = chronoState,
                            sunriseState = sunriseState,
                            sunriseSimulationEnabled = sunriseSimulationEnabled,
                            onToggleSunriseSimulation = onToggleSunriseSimulation,
                            onPreviewSunriseDemo = onPreviewSunriseDemo,
                            onCancelSunrisePreview = onCancelSunrisePreview,
                            haptics = haptics,
                            onAddAlarm = onAddAlarm,
                            onToggleAlarm = onToggleAlarm,
                            onDeleteAlarm = onDeleteAlarm,
                            onTriggerAlarmNow = onTriggerAlarmNow,
                            onCancelSnooze = { onStopChrono(AiToyActivity.ALARM) }
                        )
                        ChronoTab.TIMER -> TimerPane(
                            chronoState = chronoState,
                            state = timerState,
                            nowMillis = currentTimeMillis,
                            use24Hour = use24Hour,
                            isLandscape = isLandscape,
                            haptics = haptics,
                            onStartTimer = onStartTimer,
                            onPauseResume = onPauseResumeTimer,
                            onAddFive = { onSnoozeChrono(AiToyActivity.TIMER) },
                            onCancel = { onStopChrono(AiToyActivity.TIMER) }
                        )
                        ChronoTab.FOCUS -> FocusPane(
                            chronoState = chronoState,
                            state = focusState,
                            nowMillis = currentTimeMillis,
                            use24Hour = use24Hour,
                            isLandscape = isLandscape,
                            haptics = haptics,
                            onStart = onStartPandoraTimer,
                            onPauseResume = onPauseResumePandoraTimer,
                            onAddFive = { onSnoozeChrono(AiToyActivity.PANDORA_TIMER) },
                            onEnd = { onStopChrono(AiToyActivity.PANDORA_TIMER) }
                        )
                    }
                }
            }
        }

        if (isLandscape) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                stage(Modifier.weight(0.36f).fillMaxHeight())
                tool(Modifier.weight(0.64f).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                stage(Modifier.fillMaxWidth().height(190.dp))
                tool(Modifier.fillMaxWidth().weight(1f))
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Companion stage
// ---------------------------------------------------------------------------------------------

@Composable
private fun CompanionStagePanel(
    currentTimeMillis: Long,
    scheduleItems: List<UnifiedScheduleItem>,
    isAgentThinking: Boolean,
    activity: AiToyActivity,
    chronoState: ActiveChronoHudState,
    caption: String?,
    hapticsEnabled: Boolean,
    currentWeather: WeatherStationData?,
    modifier: Modifier = Modifier
) {
    Box(modifier.clip(RoundedCornerShape(22.dp)).background(Color(0xFF111113))) {
        InteractiveAiToyTopStage(
            currentTimeMillis = currentTimeMillis,
            schedule = scheduleItems,
            isAgentThinking = isAgentThinking,
            manualActivity = activity,
            onSelectManualActivity = {},
            onQuickAddCalendarStatus = {},
            chronoState = chronoState,
            fillAvailableHeight = true,
            hapticsEnabled = hapticsEnabled,
            currentWeather = currentWeather,
            showChronoControls = false,
            modifier = Modifier.fillMaxSize()
        )
        if (caption != null) Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))))
                .padding(start = 16.dp, end = 16.dp, top = 28.dp, bottom = 12.dp)
        ) {
            Text(
                caption,
                style = IosType.subhead.copy(fontWeight = FontWeight.Medium),
                color = IosColors.label,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("chrono_stage_caption")
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Ringing takeover
// ---------------------------------------------------------------------------------------------

private data class RingInfo(val activity: AiToyActivity, val title: String, val detail: String, val icon: ImageVector, val tint: Color)

@Composable
private fun RingingPanel(
    s: ActiveChronoHudState,
    haptics: DockHapticFeedback,
    onSnooze: (AiToyActivity) -> Unit,
    onStop: (AiToyActivity) -> Unit
) {
    val info = when {
        s.isAlarmRinging -> RingInfo(AiToyActivity.ALARM, s.ringingAlarmLabel.ifBlank { "Alarm" }, s.ringingAlarmTimeText, Icons.Default.Alarm, AlarmTint)
        s.isTimerRinging -> RingInfo(
            AiToyActivity.TIMER, "Timer done",
            "${formatCountdownClock(s.timerTotalSeconds)} timer", Icons.Default.Timer, TimerTint
        )
        else -> RingInfo(AiToyActivity.PANDORA_TIMER, "${friendlyPhase(s.pandoraPhase)} finished", "Session ${s.pandoraCompletedCycles + 1}", Icons.Default.SelfImprovement, FocusTint)
    }
    val snoozeText = if (info.activity == AiToyActivity.ALARM) "Snooze" else "+5 min"
    val stopText = if (info.activity == AiToyActivity.PANDORA_TIMER) "Done" else "Stop"
    PagePanel(Modifier.fillMaxSize().testTag("chrono_ringing_panel")) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
        ) {
            Box(Modifier.size(52.dp).clip(CircleShape).background(info.tint.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                Icon(info.icon, contentDescription = null, tint = info.tint, modifier = Modifier.size(28.dp))
            }
            Text(info.title, style = IosType.largeTitle, color = IosColors.label, textAlign = TextAlign.Center)
            Text(info.detail, style = IosType.title.copy(fontWeight = FontWeight.Normal), color = IosColors.secondaryLabel)
            Spacer(Modifier.height(2.dp))
            BigButton(snoozeText, info.tint, Color.Black, Modifier.testTag("screen_btn_snooze_chrono")) { haptics.click(); onSnooze(info.activity) }
            BigButton(stopText, IosColors.elevated, IosColors.label, Modifier.testTag("screen_btn_stop_chrono")) { haptics.toggle(); onStop(info.activity) }
        }
    }
}

@Composable
private fun BigButton(text: String, background: Color, content: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .fillMaxWidth(0.8f)
            .heightIn(min = 54.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(background)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = IosType.title, color = content)
    }
}

// ---------------------------------------------------------------------------------------------
// Alarms
// ---------------------------------------------------------------------------------------------

@Composable
private fun AlarmsPane(
    alarms: List<DockAlarmEntity>,
    nowMillis: Long,
    use24Hour: Boolean,
    chronoState: ActiveChronoHudState,
    sunriseState: SunriseState,
    sunriseSimulationEnabled: Boolean,
    onToggleSunriseSimulation: () -> Unit,
    onPreviewSunriseDemo: () -> Unit,
    onCancelSunrisePreview: () -> Unit,
    haptics: DockHapticFeedback,
    onAddAlarm: (hour: Int, minute: Int, label: String) -> Unit,
    onToggleAlarm: (DockAlarmEntity) -> Unit,
    onDeleteAlarm: (Long) -> Unit,
    onTriggerAlarmNow: (DockAlarmEntity?) -> Unit,
    onCancelSnooze: () -> Unit
) {
    val context = LocalContext.current
    var composing by rememberSaveable { mutableStateOf(false) }
    var expandedId by rememberSaveable { mutableLongStateOf(-1L) }

    PagePanel(Modifier.fillMaxSize()) {
        if (composing) {
            AlarmComposer(
                use24Hour = use24Hour,
                haptics = haptics,
                onCancel = { composing = false },
                onSave = { h, m, label ->
                    haptics.success()
                    onAddAlarm(h, m, label)
                    composing = false
                    Toast.makeText(context, "Alarm set for ${formatSettingsTime(h, m, use24Hour)}", Toast.LENGTH_SHORT).show()
                }
            )
            return@PagePanel
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Alarms", style = IosType.title.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold), color = IosColors.label)
                Text(
                    nextAlarmLine(alarms, nowMillis, use24Hour)?.let { "Next: $it" } ?: "No alarms on",
                    style = IosType.footnote,
                    color = IosColors.secondaryLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("next_alarm_line")
                )
            }
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(AlarmTint.copy(alpha = 0.2f))
                    .clickable(role = Role.Button) { haptics.tick(); composing = true }
                    .semantics { contentDescription = "Add alarm" }
                    .testTag("btn_toggle_add_alarm"),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = AlarmTint)
            }
        }
        Spacer(Modifier.height(12.dp))

        LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            val snoozedUntil = chronoState.snoozedAlarmUntilMillis
            if (snoozedUntil != null) {
                item(key = "snoozed") {
                    IosGroupedSection(dividerInset = IosPlainRowDividerInset) {
                        IosRow(
                            title = "${chronoState.snoozedAlarmLabel.ifBlank { "Alarm" }} snoozed",
                            subtitle = "Rings again in ${formatCountdownClock(((snoozedUntil - nowMillis) / 1000L).toInt())}",
                            icon = Icons.Default.Alarm,
                            iconBackground = AlarmTint,
                            trailing = { IosTextButton("Stop", onClick = { haptics.toggle(); onCancelSnooze() }, color = AlarmTint) }
                        )
                    }
                }
            }
            item(key = "list") {
                IosGroupedSection(dividerInset = IosPlainRowDividerInset) {
                    if (alarms.isEmpty()) {
                        IosRow(title = "No alarms", subtitle = "Tap + to add one.", titleColor = IosColors.secondaryLabel)
                    }
                    alarms.forEach { alarm ->
                        AlarmCell(
                            alarm = alarm,
                            use24Hour = use24Hour,
                            expanded = expandedId == alarm.id,
                            onExpand = { haptics.tick(); expandedId = if (expandedId == alarm.id) -1L else alarm.id },
                            onToggle = { haptics.toggle(); onToggleAlarm(alarm) },
                            onTest = { haptics.alert(); onTriggerAlarmNow(alarm) },
                            onDelete = { haptics.click(); onDeleteAlarm(alarm.id); expandedId = -1L }
                        )
                    }
                }
            }
            item(key = "sunrise") {
                IosGroupedSection(
                    header = "WAKE-UP",
                    footer = "The screen brightens slowly over the 30 minutes before an alarm that is on.",
                    dividerInset = IosPlainRowDividerInset,
                    modifier = Modifier.testTag("sunrise_simulation_card")
                ) {
                    IosToggleRow(
                        title = "Sunrise wake-up",
                        checked = sunriseSimulationEnabled,
                        onCheckedChange = { haptics.toggle(); onToggleSunriseSimulation() },
                        modifier = Modifier.testTag("toggle_sunrise_simulation")
                    )
                    val previewing = sunriseState.isPreview
                    IosRow(
                        title = if (previewing) "Stop preview" else "Preview sunrise",
                        titleColor = AlarmTint,
                        onClick = {
                            haptics.click()
                            if (previewing) onCancelSunrisePreview() else onPreviewSunriseDemo()
                        },
                        modifier = Modifier.testTag(if (previewing) "btn_cancel_sunrise_preview" else "btn_preview_sunrise")
                    )
                }
            }
        }
    }
}

@Composable
private fun AlarmCell(
    alarm: DockAlarmEntity,
    use24Hour: Boolean,
    expanded: Boolean,
    onExpand: () -> Unit,
    onToggle: () -> Unit,
    onTest: () -> Unit,
    onDelete: () -> Unit
) {
    val dim = if (alarm.isEnabled) IosColors.label else IosColors.secondaryLabel
    val time = formatSettingsTime(alarm.hour, alarm.minute, use24Hour)
    val digits = if (use24Hour) time else time.substringBefore(' ')
    val suffix = if (use24Hour) "" else time.substringAfter(' ')
    Column(Modifier.fillMaxWidth().testTag("alarm_row_${alarm.id}")) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = if (expanded) "Hide options" else "Show options", onClick = onExpand)
                .padding(start = 16.dp, end = 12.dp, top = 6.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(digits, style = ClockDigits.copy(fontSize = 44.sp, lineHeight = 50.sp), color = dim)
                    if (suffix.isNotEmpty()) {
                        Text(suffix, style = IosType.title.copy(fontWeight = FontWeight.Normal), color = dim, modifier = Modifier.padding(start = 3.dp, bottom = 8.dp))
                    }
                }
                Text(alarmSubtitle(alarm), style = IosType.subhead, color = dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IosSwitch(checked = alarm.isEnabled, onCheckedChange = { onToggle() }, modifier = Modifier.testTag("toggle_alarm_${alarm.id}"))
        }
        AnimatedVisibility(expanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column {
                AlarmOptionsRow(alarm = alarm)
                Row(
                    Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IosTextButton("Test ring", onClick = onTest, color = AlarmTint, modifier = Modifier.testTag("trigger_alarm_${alarm.id}"))
                    IosTextButton("Delete Alarm", onClick = onDelete, color = IosColors.red, modifier = Modifier.testTag("delete_alarm_${alarm.id}"))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlarmComposer(
    use24Hour: Boolean,
    haptics: DockHapticFeedback,
    onCancel: () -> Unit,
    onSave: (hour: Int, minute: Int, label: String) -> Unit
) {
    val context = LocalContext.current
    var hour by rememberSaveable { mutableIntStateOf(7) }
    var minute by rememberSaveable { mutableIntStateOf(0) }
    var label by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxSize().testTag("add_alarm_composer")) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IosTextButton("Cancel", onClick = onCancel, color = AlarmTint)
            Text("Add Alarm", style = IosType.title, color = IosColors.label, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            IosTextButton(
                "Save",
                onClick = { onSave(hour, minute, label.trim().ifBlank { "Alarm" }) },
                bold = true,
                color = AlarmTint,
                modifier = Modifier.testTag("confirm_save_alarm_button")
            )
        }
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            IosTimeWheel(
                hour = hour,
                minute = minute,
                use24h = use24Hour,
                onTimeChange = { h, m -> haptics.tick(); hour = h; minute = m },
                label = "Alarm",
                modifier = Modifier.testTag("alarm_time_wheel")
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf(6 to 30, 7 to 0, 7 to 30, 8 to 30).forEach { (h, m) ->
                    CapsuleButton(
                        formatSettingsTime(h, m, use24Hour),
                        onClick = { haptics.tick(); hour = h; minute = m },
                        selected = hour == h && minute == m,
                        color = AlarmTint
                    )
                }
            }
            IosGroupedSection(dividerInset = IosPlainRowDividerInset) {
                IosTextFieldRow(label = "Label", value = label, onValueChange = { label = it }, placeholder = "Alarm", modifier = Modifier.testTag("input_alarm_label"))
                IosRow(
                    title = "Also add to phone Clock app",
                    titleColor = IosColors.tint,
                    onClick = { haptics.click(); setSystemAndroidAlarm(context, hour, minute, label.ifBlank { "Alarm" }) }
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Timer
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimerPane(
    chronoState: ActiveChronoHudState,
    state: RunState,
    nowMillis: Long,
    use24Hour: Boolean,
    isLandscape: Boolean,
    haptics: DockHapticFeedback,
    onStartTimer: (durationSeconds: Int, label: String) -> Unit,
    onPauseResume: () -> Unit,
    onAddFive: () -> Unit,
    onCancel: () -> Unit
) {
    var wheelSeconds by rememberSaveable { mutableIntStateOf(5 * 60) }
    val (wh, wm, ws) = secondsToWheel(wheelSeconds)
    val active = state == RunState.RUNNING || state == RunState.PAUSED

    PagePanel(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
        ) {
            val leftButton: @Composable () -> Unit = {
                RoundActionButton("Cancel", IosColors.gray, onClick = { haptics.toggle(); onCancel() }, enabled = active, modifier = Modifier.testTag("btn_cancel_timer"))
            }
            val rightButton: @Composable () -> Unit = {
                when (state) {
                    RunState.RUNNING -> RoundActionButton("Pause", TimerTint, onClick = { haptics.click(); onPauseResume() }, modifier = Modifier.testTag("btn_pause_resume_timer"))
                    RunState.PAUSED -> RoundActionButton("Resume", IosColors.green, onClick = { haptics.click(); onPauseResume() }, modifier = Modifier.testTag("btn_pause_resume_timer"))
                    else -> RoundActionButton(
                        "Start",
                        IosColors.green,
                        enabled = wheelSeconds >= 5,
                        onClick = { haptics.success(); onStartTimer(wheelSeconds, "Timer") },
                        modifier = Modifier.testTag("btn_pause_resume_timer")
                    )
                }
            }
            val center: @Composable (Modifier) -> Unit = { m ->
                if (active) {
                    val total = chronoState.timerTotalSeconds.coerceAtLeast(1)
                    CountdownRing(chronoState.timerRemainingSeconds / total.toFloat(), TimerTint, m.size(if (isLandscape) 196.dp else 220.dp)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                formatCountdownClock(chronoState.timerRemainingSeconds),
                                style = ClockDigits.copy(fontSize = 46.sp, lineHeight = 52.sp),
                                color = IosColors.label,
                                modifier = Modifier.testTag("timer_remaining")
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = IosColors.secondaryLabel, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    if (state == RunState.PAUSED) "Paused" else endsAtText(nowMillis, chronoState.timerRemainingSeconds, use24Hour),
                                    style = IosType.subhead,
                                    color = IosColors.secondaryLabel
                                )
                            }
                        }
                    }
                } else {
                    DurationWheels(wh, wm, ws, onChange = { h, mm, s -> haptics.tick(); wheelSeconds = wheelToSeconds(h, mm, s) }, modifier = m)
                }
            }

            if (isLandscape) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    leftButton()
                    center(Modifier)
                    rightButton()
                }
            } else {
                center(Modifier)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { leftButton(); rightButton() }
            }

            if (active) {
                CapsuleButton("+5 min", onClick = { haptics.click(); onAddFive() }, color = TimerTint, modifier = Modifier.testTag("btn_timer_add_five"))
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TimerPresets.forEach { secs ->
                        CapsuleButton(
                            presetLabel(secs),
                            onClick = { haptics.success(); wheelSeconds = secs; onStartTimer(secs, "Timer") },
                            modifier = Modifier.testTag("timer_preset_${secs}s")
                        )
                    }
                }
            }
        }
    }
}

/** Hours / minutes / seconds wheels with their unit labels, as in the iOS Clock timer. */
@Composable
private fun DurationWheels(hours: Int, minutes: Int, seconds: Int, onChange: (Int, Int, Int) -> Unit, modifier: Modifier = Modifier) {
    val hourItems = remember { (0..23).map { "$it" } }
    val sixty = remember { (0..59).map { "$it" } }
    Box(modifier.height(170.dp).width(300.dp).testTag("timer_duration_wheels"), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(8.dp)).background(IosColors.fill))
        Row(verticalAlignment = Alignment.CenterVertically) {
            listOf(Triple(hourItems, hours, "hours"), Triple(sixty, minutes, "min"), Triple(sixty, seconds, "sec")).forEachIndexed { i, (items, value, unit) ->
                IosWheelPicker(
                    items = items,
                    selectedIndex = value,
                    onSelectedIndexChange = { v ->
                        when (i) {
                            0 -> onChange(v, minutes, seconds)
                            1 -> onChange(hours, v, seconds)
                            else -> onChange(hours, minutes, v)
                        }
                    },
                    contentDescription = "Timer $unit",
                    showSelectionBand = false,
                    modifier = Modifier.width(44.dp)
                )
                Text(unit, style = IosType.body.copy(fontWeight = FontWeight.SemiBold), color = IosColors.label, modifier = Modifier.width(52.dp).padding(start = 2.dp))
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Focus
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusPane(
    chronoState: ActiveChronoHudState,
    state: RunState,
    nowMillis: Long,
    use24Hour: Boolean,
    isLandscape: Boolean,
    haptics: DockHapticFeedback,
    onStart: (durationMinutes: Int, phase: PandoraPhase) -> Unit,
    onPauseResume: () -> Unit,
    onAddFive: () -> Unit,
    onEnd: () -> Unit
) {
    val context = LocalContext.current
    var presetIndex by rememberSaveable { mutableIntStateOf(0) }
    val preset: FocusPreset = FocusPresets[presetIndex]
    val active = state == RunState.RUNNING || state == RunState.PAUSED

    PagePanel(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)
        ) {
            val leftButton: @Composable () -> Unit = {
                RoundActionButton("End", IosColors.gray, onClick = { haptics.toggle(); onEnd() }, enabled = active, modifier = Modifier.testTag("btn_end_focus"))
            }
            val rightButton: @Composable () -> Unit = {
                when (state) {
                    RunState.RUNNING -> RoundActionButton("Pause", FocusTint, onClick = { haptics.click(); onPauseResume() }, modifier = Modifier.testTag("btn_pause_resume_pandora"))
                    RunState.PAUSED -> RoundActionButton("Resume", IosColors.green, onClick = { haptics.click(); onPauseResume() }, modifier = Modifier.testTag("btn_pause_resume_pandora"))
                    else -> RoundActionButton("Start", IosColors.green, onClick = { haptics.success(); onStart(preset.minutes, preset.phase) }, modifier = Modifier.testTag("btn_pause_resume_pandora"))
                }
            }
            val ring: @Composable () -> Unit = {
                val total = chronoState.pandoraTotalSeconds.coerceAtLeast(1)
                val remaining = if (active) chronoState.pandoraRemainingSeconds else preset.minutes * 60
                CountdownRing(
                    if (active) remaining / total.toFloat() else 1f,
                    if (active) FocusTint else FocusTint.copy(alpha = 0.35f),
                    Modifier.size(if (isLandscape) 196.dp else 220.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (active) friendlyPhase(chronoState.pandoraPhase) else preset.title,
                            style = IosType.subhead.copy(fontWeight = FontWeight.SemiBold),
                            color = FocusTint
                        )
                        Text(
                            formatCountdownClock(remaining),
                            style = ClockDigits.copy(fontSize = 46.sp, lineHeight = 52.sp),
                            color = IosColors.label,
                            modifier = Modifier.testTag("focus_remaining")
                        )
                        Text(
                            when (state) {
                                RunState.PAUSED -> "Paused"
                                RunState.RUNNING -> "Ends ${endsAtText(nowMillis, remaining, use24Hour)}"
                                else -> "Ready"
                            },
                            style = IosType.subhead,
                            color = IosColors.secondaryLabel
                        )
                    }
                }
            }

            if (isLandscape) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    leftButton(); ring(); rightButton()
                }
            } else {
                ring()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { leftButton(); rightButton() }
            }

            if (active) {
                CapsuleButton("+5 min", onClick = { haptics.click(); onAddFive() }, color = FocusTint, modifier = Modifier.testTag("btn_focus_add_five"))
            } else {
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FocusPresets.forEachIndexed { i, p ->
                        CapsuleButton(
                            "${p.title} ${p.minutes}m",
                            onClick = { haptics.tick(); presetIndex = i },
                            selected = i == presetIndex,
                            color = FocusTint,
                            modifier = Modifier.testTag("pandora_preset_${p.minutes}m")
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when (chronoState.pandoraCompletedCycles) {
                        0 -> "No sessions finished yet"
                        1 -> "1 session finished"
                        else -> "${chronoState.pandoraCompletedCycles} sessions finished"
                    },
                    style = IosType.footnote,
                    color = IosColors.secondaryLabel,
                    modifier = Modifier.weight(1f)
                )
                CapsuleButton(
                    "Music",
                    onClick = { haptics.click(); launchPandoraMusicApp(context) },
                    icon = Icons.Default.MusicNote,
                    color = FocusTint,
                    modifier = Modifier.testTag("btn_launch_pandora_app")
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// System helpers
// ---------------------------------------------------------------------------------------------

private fun setSystemAndroidAlarm(context: Context, hour: Int, minute: Int, label: String) {
    try {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Smart Dock Alarm" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (e: Exception) {
        DockLog.w("alarm", "No clock app accepted the alarm", e)
        Toast.makeText(context, "No Clock app found on this phone", Toast.LENGTH_SHORT).show()
    }
}

/** Opens Pandora for focus music, falling back to the website. */
private fun launchPandoraMusicApp(context: Context) {
    for (pkg in listOf("com.pandora.android", "com.pandora.android.atv")) {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg) ?: continue
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)
        return
    }
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.pandora.com")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        DockLog.w("focus", "Could not open music", e)
        Toast.makeText(context, "No music app available", Toast.LENGTH_SHORT).show()
    }
}
