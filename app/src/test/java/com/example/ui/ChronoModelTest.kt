package com.example.ui

import com.example.data.calendar.AccountProviderBadge
import com.example.data.calendar.UnifiedScheduleItem
import com.example.data.local.DockAlarmEntity
import com.example.ui.components.ActiveChronoHudState
import com.example.ui.components.PandoraPhase
import com.example.ui.components.chrono.ChronoTab
import com.example.ui.components.chrono.RunState
import com.example.ui.components.chrono.alarmSubtitle
import com.example.ui.components.chrono.chronoStatusLine
import com.example.ui.components.chrono.currentOrNext
import com.example.ui.components.chrono.formatCountdownClock
import com.example.ui.components.chrono.groupScheduleByDay
import com.example.ui.components.chrono.nextAlarmLine
import com.example.ui.components.chrono.relativeWhen
import com.example.ui.components.chrono.ringingTab
import com.example.ui.components.chrono.secondsToWheel
import com.example.ui.components.chrono.timeRange
import com.example.ui.components.chrono.timerRunState
import com.example.ui.components.chrono.wheelToSeconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ChronoModelTest {
    // Friday 18 Dec 2026, 10:20 local time.
    private val now = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 18, 10, 20, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
    private val min = 60_000L

    private fun item(id: String, startMin: Long, lenMin: Long, done: Boolean = false) = UnifiedScheduleItem(
        id = id, title = id, accountName = "", calendarDisplayName = "", providerBadge = AccountProviderBadge.SYSTEM,
        startTimeMillis = now + startMin * min, endTimeMillis = now + (startMin + lenMin) * min, location = "", isCompleted = done
    )

    @Test fun countdownClockMatchesIos() {
        assertEquals("0:05", formatCountdownClock(5))
        assertEquals("4:23", formatCountdownClock(263))
        assertEquals("1:04:05", formatCountdownClock(3845))
        assertEquals("0:00", formatCountdownClock(-3))
    }

    @Test fun wheelRoundTrips() {
        assertEquals(3845, wheelToSeconds(1, 4, 5))
        assertEquals(Triple(1, 4, 5), secondsToWheel(3845))
    }

    @Test fun timerStates() {
        assertEquals(RunState.IDLE, timerRunState(ActiveChronoHudState()))
        assertEquals(RunState.IDLE, timerRunState(ActiveChronoHudState(timerRemainingSeconds = 300, timerTotalSeconds = 300)))
        assertEquals(RunState.PAUSED, timerRunState(ActiveChronoHudState(timerRemainingSeconds = 120, timerTotalSeconds = 300)))
        assertEquals(RunState.RUNNING, timerRunState(ActiveChronoHudState(isTimerRunning = true, timerRemainingSeconds = 120)))
        assertEquals(RunState.RINGING, timerRunState(ActiveChronoHudState(isTimerRinging = true)))
    }

    @Test fun ringingPicksItsTab() {
        assertNull(ringingTab(ActiveChronoHudState()))
        assertEquals(ChronoTab.ALARMS, ringingTab(ActiveChronoHudState(isAlarmRinging = true, isTimerRinging = true)))
        assertEquals(ChronoTab.FOCUS, ringingTab(ActiveChronoHudState(isPandoraRinging = true)))
    }

    @Test fun alarmWording() {
        assertEquals("Gym, Weekdays", alarmSubtitle(DockAlarmEntity(id = 1, hour = 6, minute = 45, label = "Gym", repeatDaysMask = 0x1F)))
        assertEquals("Alarm", alarmSubtitle(DockAlarmEntity(id = 2, hour = 6, minute = 45, label = "", repeatDaysMask = 0)))
    }

    @Test fun nextAlarmUsesCountdownTodayAndDayNameLater() {
        val soon = DockAlarmEntity(id = 1, hour = 18, minute = 0, label = "Dinner", repeatDaysMask = 0)
        assertEquals("Dinner at 6:00 PM, in 7 h 40 min", nextAlarmLine(listOf(soon), now, use24h = false))
        val weekday = DockAlarmEntity(id = 2, hour = 6, minute = 45, label = "Gym", repeatDaysMask = 0x1F)
        assertEquals("Gym, Monday at 6:45 AM", nextAlarmLine(listOf(weekday), now, use24h = false))
        assertNull(nextAlarmLine(listOf(weekday.copy(isEnabled = false)), now, false))
    }

    @Test fun statusLinePrefersWhatIsHappening() {
        val s = ActiveChronoHudState(isPandoraRunning = true, pandoraPhase = PandoraPhase.SHORT_BREAK, pandoraRemainingSeconds = 125)
        assertEquals("Short break, 2:05 left", chronoStatusLine(s, emptyList(), now, false))
        assertEquals("No alarms on", chronoStatusLine(ActiveChronoHudState(), emptyList(), now, false))
    }

    @Test fun scheduleGroupsByDayInOrder() {
        val days = groupScheduleByDay(listOf(item("late", 300, 30), item("tomorrow", 24 * 60, 15), item("first", -10, 45), item("old", -48 * 60, 30)), now)
        assertEquals(listOf("Today", "Tomorrow"), days.map { it.title })
        assertEquals(listOf("first", "late"), days[0].items.map { it.title })
    }

    @Test fun upNextSkipsFinishedAndDone() {
        val items = listOf(item("over", -90, 30), item("done", -5, 30, done = true), item("next", 40, 30))
        assertEquals("next", currentOrNext(items, now)?.title)
    }

    @Test fun relativeAndRangeText() {
        assertEquals("Now, 35 min left", relativeWhen(item("live", -10, 45), now, false))
        assertEquals("In 1 h 10 min", relativeWhen(item("soon", 70, 30), now, false))
        assertTrue(relativeWhen(item("tmrw", 24 * 60, 30), now, false).startsWith("Tomorrow at"))
        assertEquals("10:10 – 10:55 AM", timeRange(item("r", -10, 45), false))
        assertEquals("11:30 AM – 12:00 PM", timeRange(item("r2", 70, 30), false))
    }
}
