package com.example.visual

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.data.calendar.AccountProviderBadge
import com.example.data.calendar.UnifiedScheduleItem
import com.example.data.local.DockAlarmEntity
import com.example.ui.MeetingSchedulesStandByPage
import com.example.ui.components.ActiveChronoHudState
import com.example.ui.components.AlarmTimerPandoraStandByPage
import com.example.ui.components.PandoraPhase
import com.example.ui.theme.MyApplicationTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar

/**
 * Renders the Alarms, Timer & Focus page and the Calendar & Schedule page in the states that matter.
 * Output: app/build/screenshots/chrono/<name>.png
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w900dp-h420dp-land-xhdpi")
class ChronoScheduleRenderHarnessTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val now: Long = Calendar.getInstance().apply {
        set(2026, Calendar.DECEMBER, 18, 10, 20, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    private val min = 60_000L

    private val alarms = listOf(
        DockAlarmEntity(id = 1, hour = 6, minute = 45, label = "Gym", repeatDaysMask = 0x1F),
        DockAlarmEntity(id = 2, hour = 7, minute = 30, label = "Work days", repeatDaysMask = 0x1F),
        DockAlarmEntity(id = 3, hour = 9, minute = 0, label = "", isEnabled = false, repeatDaysMask = 0x60)
    )

    private fun item(id: String, title: String, startMin: Long, lenMin: Long, badge: AccountProviderBadge, loc: String = "", join: String? = null, done: Boolean = false) =
        UnifiedScheduleItem(
            id = id, title = title, accountName = "me@example.com", calendarDisplayName = "Work",
            providerBadge = badge, startTimeMillis = now + startMin * min, endTimeMillis = now + (startMin + lenMin) * min,
            location = loc, joinUrl = join, isCompleted = done
        )

    private val schedule = listOf(
        item("a", "Design review", -10, 45, AccountProviderBadge.GMAIL, "Room 4B", "https://meet.google.com/abc"),
        item("b", "1:1 with Sam", 70, 30, AccountProviderBadge.OUTLOOK, join = "https://teams.microsoft.com/x"),
        item("c", "Lunch", 130, 60, AccountProviderBadge.SYSTEM, "Cafe"),
        item("d", "Ship v1.5", 300, 30, AccountProviderBadge.SYSTEM),
        item("e", "Standup", 24 * 60 - 60, 15, AccountProviderBadge.GMAIL)
    )

    private fun capture(name: String) {
        rule.mainClock.advanceTimeBy(1200)
        rule.waitForIdle()
        val v = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { v.draw(android.graphics.Canvas(bmp)) }
        val out = File("build/screenshots/chrono").apply { mkdirs() }
        FileOutputStream(File(out, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Composable
    private fun Chrono(landscape: Boolean, chrono: ActiveChronoHudState) {
        AlarmTimerPandoraStandByPage(
            isLandscape = landscape, currentTimeMillis = now, use24Hour = false, alarms = alarms,
            chronoState = chrono, scheduleItems = schedule, isAgentThinking = false,
            onBackToClock = {}, onOpenSchedules = {}, onOpenSettings = {},
            onAddAlarm = { _, _, _ -> }, onToggleAlarm = {}, onDeleteAlarm = {}, onTriggerAlarmNow = {},
            onStartTimer = { _, _ -> }, onPauseResumeTimer = {}, onStartPandoraTimer = { _, _ -> },
            onPauseResumePandoraTimer = {}, onSnoozeChrono = {}, onStopChrono = {},
            modifier = Modifier.fillMaxSize()
        )
    }

    @Composable
    private fun Schedule(landscape: Boolean, items: List<UnifiedScheduleItem>, granted: Boolean = true) {
        MeetingSchedulesStandByPage(
            isLandscape = landscape, currentTimeMillis = now, use24Hour = false,
            calendarPermissionGranted = granted, scheduleItems = items, selectedFilter = null,
            onSelectFilter = {}, onBackToClock = {}, onOpenAddMeeting = {}, onQuickStartMeetingNow = {},
            onQuickScheduleActivity = {}, onRequestOrRefreshCalendar = {}, onToggleCompleted = {},
            onDeleteItem = {}, onOpenSettings = {}
        )
    }

    private fun renderChrono(prefix: String, landscape: Boolean) {
        val chrono = mutableStateOf(ActiveChronoHudState())
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Box(Modifier.fillMaxSize()) { Chrono(landscape, chrono.value) } } }
        capture("${prefix}alarms")
        rule.onNodeWithTag("chrono_screen_tab_timer").performClick()
        capture("${prefix}timer_idle")
        chrono.value = ActiveChronoHudState(isTimerRunning = true, timerRemainingSeconds = 263, timerTotalSeconds = 600, timerLabel = "Tea")
        capture("${prefix}timer_running")
        rule.onNodeWithTag("chrono_screen_tab_pandora").performClick()
        chrono.value = ActiveChronoHudState()
        capture("${prefix}focus_idle")
        chrono.value = ActiveChronoHudState(isPandoraRunning = true, pandoraPhase = PandoraPhase.FOCUS, pandoraRemainingSeconds = 14 * 60 + 5, pandoraTotalSeconds = 25 * 60, pandoraCompletedCycles = 2)
        capture("${prefix}focus_running")
        chrono.value = ActiveChronoHudState(isAlarmRinging = true, ringingAlarmLabel = "Gym", ringingAlarmTimeText = "6:45 AM")
        capture("${prefix}alarm_ringing")
    }

    private fun renderSchedule(prefix: String, landscape: Boolean) {
        val state = mutableStateOf(Triple(schedule, true, 0))
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Box(Modifier.fillMaxSize()) { Schedule(landscape, state.value.first, state.value.second) } } }
        capture("${prefix}schedule")
        state.value = Triple(emptyList(), true, 1)
        capture("${prefix}schedule_empty")
        state.value = Triple(emptyList(), false, 2)
        capture("${prefix}schedule_no_access")
    }

    @Test fun chronoLandscape() = renderChrono("land_", true)
    @Test fun scheduleLandscape() = renderSchedule("land_", true)

    @Test @Config(qualifiers = "w400dp-h860dp-port-xhdpi")
    fun chronoPortrait() = renderChrono("port_", false)

    @Test @Config(qualifiers = "w400dp-h860dp-port-xhdpi")
    fun schedulePortrait() = renderSchedule("port_", false)
}
