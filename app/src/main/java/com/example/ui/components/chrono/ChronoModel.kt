package com.example.ui.components.chrono

import com.example.alarm.AlarmScheduler
import com.example.data.calendar.UnifiedScheduleItem
import com.example.data.local.DockAlarmEntity
import com.example.ui.components.ActiveChronoHudState
import com.example.ui.components.PandoraPhase
import com.example.ui.components.settings.describeRepeatMask
import com.example.ui.components.settings.formatSettingsTime
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** The three tabs of the Alarms, Timer & Focus page. */
enum class ChronoTab { ALARMS, TIMER, FOCUS }

/** What a timer (countdown or focus) is doing, as the page shows it. */
enum class RunState { IDLE, RUNNING, PAUSED, RINGING }

internal fun timerRunState(s: ActiveChronoHudState): RunState = when {
    s.isTimerRinging -> RunState.RINGING
    s.isTimerRunning -> RunState.RUNNING
    s.timerRemainingSeconds in 1 until s.timerTotalSeconds -> RunState.PAUSED
    else -> RunState.IDLE
}

internal fun focusRunState(s: ActiveChronoHudState): RunState = when {
    s.isPandoraRinging -> RunState.RINGING
    s.isPandoraRunning -> RunState.RUNNING
    s.pandoraRemainingSeconds in 1 until s.pandoraTotalSeconds -> RunState.PAUSED
    else -> RunState.IDLE
}

/** The tab that should come to the front because something is ringing there, if any. */
internal fun ringingTab(s: ActiveChronoHudState): ChronoTab? = when {
    s.isAlarmRinging -> ChronoTab.ALARMS
    s.isTimerRinging -> ChronoTab.TIMER
    s.isPandoraRinging -> ChronoTab.FOCUS
    else -> null
}

/** "4:05" under an hour, "1:04:05" from an hour, like the iOS Clock timer. */
internal fun formatCountdownClock(totalSeconds: Int): String {
    val s = totalSeconds.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}

/** Wall-clock time a countdown with [remainingSeconds] left will finish. */
internal fun endsAtText(nowMillis: Long, remainingSeconds: Int, use24h: Boolean): String {
    val end = Calendar.getInstance().apply { timeInMillis = nowMillis + remainingSeconds * 1000L }
    return formatSettingsTime(end.get(Calendar.HOUR_OF_DAY), end.get(Calendar.MINUTE), use24h)
}

internal fun wheelToSeconds(hours: Int, minutes: Int, seconds: Int): Int = hours * 3600 + minutes * 60 + seconds

internal fun secondsToWheel(total: Int): Triple<Int, Int, Int> {
    val s = total.coerceIn(0, 23 * 3600 + 59 * 60 + 59)
    return Triple(s / 3600, (s % 3600) / 60, s % 60)
}

internal fun friendlyPhase(phase: PandoraPhase): String = when (phase) {
    PandoraPhase.FOCUS -> "Focus"
    PandoraPhase.SHORT_BREAK -> "Short break"
    PandoraPhase.LONG_BREAK -> "Long break"
}

/** A focus session the user can pick before starting. */
internal data class FocusPreset(val minutes: Int, val phase: PandoraPhase, val title: String)

internal val FocusPresets = listOf(
    FocusPreset(25, PandoraPhase.FOCUS, "Focus"),
    FocusPreset(50, PandoraPhase.FOCUS, "Deep focus"),
    FocusPreset(5, PandoraPhase.SHORT_BREAK, "Short break"),
    FocusPreset(15, PandoraPhase.LONG_BREAK, "Long break")
)

/** Quick timer lengths, in seconds. */
internal val TimerPresets = listOf(60, 180, 300, 600, 900, 1800)

internal fun presetLabel(seconds: Int): String =
    if (seconds % 3600 == 0) "${seconds / 3600} hr" else "${seconds / 60} min"

/** Second line of an alarm row: "Gym, Weekdays", or just "Gym" for a one-off. */
internal fun alarmSubtitle(alarm: DockAlarmEntity): String {
    val label = alarm.label.ifBlank { "Alarm" }
    return if (alarm.repeatDaysMask and 0x7F == 0) label else "$label, ${describeRepeatMask(alarm.repeatDaysMask)}"
}

/**
 * "Gym at 6:45 AM, in 8 h 25 min" within a day; "Gym, Monday at 6:45 AM" further out.
 * Null when no alarm is on.
 */
internal fun nextAlarmLine(alarms: List<DockAlarmEntity>, nowMillis: Long, use24h: Boolean): String? {
    val (alarm, at) = AlarmScheduler.nextAlarmSummary(alarms, nowMillis) ?: return null
    val name = alarm.label.ifBlank { "Alarm" }
    val time = formatSettingsTime(alarm.hour, alarm.minute, use24h)
    return if (at - nowMillis < 24 * 3_600_000L) {
        "$name at $time, in ${AlarmScheduler.formatCountdown(at - nowMillis)}"
    } else {
        val day = when (val t = dayTitle(at, nowMillis)) {
            "Tomorrow" -> t.lowercase()
            else -> SimpleDateFormat("EEEE", Locale.getDefault()).format(Date(at))
        }
        "$name, $day at $time"
    }
}

/** One line for the companion stage caption, describing whatever matters most right now. */
internal fun chronoStatusLine(
    s: ActiveChronoHudState,
    alarms: List<DockAlarmEntity>,
    nowMillis: Long,
    use24h: Boolean
): String = when {
    s.isAlarmRinging -> "${s.ringingAlarmLabel.ifBlank { "Alarm" }} is ringing"
    s.snoozedAlarmUntilMillis != null ->
        "Snoozed, rings again in ${formatCountdownClock(((s.snoozedAlarmUntilMillis - nowMillis) / 1000L).toInt())}"
    s.isTimerRinging -> "Timer done"
    s.isPandoraRinging -> "${friendlyPhase(s.pandoraPhase)} finished"
    s.isTimerRunning -> "Timer, ${formatCountdownClock(s.timerRemainingSeconds)} left"
    s.isPandoraRunning -> "${friendlyPhase(s.pandoraPhase)}, ${formatCountdownClock(s.pandoraRemainingSeconds)} left"
    else -> nextAlarmLine(alarms, nowMillis, use24h)?.let { "Next: $it" } ?: "No alarms on"
}

// ---------------------------------------------------------------------------------------------
// Schedule
// ---------------------------------------------------------------------------------------------

internal data class ScheduleDay(val title: String, val items: List<UnifiedScheduleItem>)

private fun dayStart(millis: Long): Long = Calendar.getInstance().apply {
    timeInMillis = millis
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

/** "Today", "Tomorrow", or "Sunday, Dec 20". */
internal fun dayTitle(dayMillis: Long, nowMillis: Long): String {
    val days = ((dayStart(dayMillis) - dayStart(nowMillis)) / 86_400_000L).toInt()
    return when (days) {
        0 -> "Today"
        1 -> "Tomorrow"
        -1 -> "Yesterday"
        else -> SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date(dayMillis))
    }
}

/**
 * Groups upcoming items by day in start order. Finished items from earlier days are dropped;
 * finished items from today stay so the day reads complete.
 */
internal fun groupScheduleByDay(items: List<UnifiedScheduleItem>, nowMillis: Long): List<ScheduleDay> {
    val today = dayStart(nowMillis)
    return items
        .filter { it.endTimeMillis >= today }
        .sortedWith(compareBy({ it.startTimeMillis }, { it.title }))
        .groupBy { dayStart(it.startTimeMillis) }
        .map { (day, list) -> ScheduleDay(dayTitle(day, nowMillis), list) }
}

/** The meeting happening now, else the next one that hasn't finished and isn't ticked off. */
internal fun currentOrNext(items: List<UnifiedScheduleItem>, nowMillis: Long): UnifiedScheduleItem? =
    items.filter { !it.isCompleted && it.endTimeMillis > nowMillis && !it.isAllDay }
        .minByOrNull { it.startTimeMillis }

internal fun isLive(item: UnifiedScheduleItem, nowMillis: Long): Boolean =
    nowMillis in item.startTimeMillis until item.endTimeMillis

/** "Now, 35 min left", "In 1 h 10 min", "Tomorrow at 9:00 AM". */
internal fun relativeWhen(item: UnifiedScheduleItem, nowMillis: Long, use24h: Boolean): String {
    if (isLive(item, nowMillis)) return "Now, ${AlarmScheduler.formatCountdown(item.endTimeMillis - nowMillis)} left"
    val delta = item.startTimeMillis - nowMillis
    if (delta < 0) return "Ended"
    if (dayStart(item.startTimeMillis) == dayStart(nowMillis) || delta < 6 * 3_600_000L) {
        return if (delta < 60_000L) "Starting now" else "In ${AlarmScheduler.formatCountdown(delta)}"
    }
    return "${dayTitle(item.startTimeMillis, nowMillis)} at ${clockText(item.startTimeMillis, use24h)}"
}

internal fun clockText(millis: Long, use24h: Boolean): String {
    val c = Calendar.getInstance().apply { timeInMillis = millis }
    return formatSettingsTime(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), use24h)
}

/** "10:10 – 10:55 AM" style range, or "All day". */
internal fun timeRange(item: UnifiedScheduleItem, use24h: Boolean): String {
    if (item.isAllDay) return "All day"
    val start = clockText(item.startTimeMillis, use24h)
    val end = clockText(item.endTimeMillis, use24h)
    // Drop a repeated AM/PM from the start ("10:10 – 10:55 AM").
    val sameHalf = !use24h && start.takeLast(2) == end.takeLast(2)
    return "${if (sameHalf) start.dropLast(3) else start} – $end"
}

