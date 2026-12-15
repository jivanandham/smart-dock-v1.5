package com.example.wellness

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.local.DailyPriorityEntity
import com.example.data.local.DockDao
import com.example.data.local.WellnessLogEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.wellnessStore by preferencesDataStore(name = "wellness_prefs")

/** Wellness settings (DataStore) and logs/priorities (Room). Everything stays on the device. */
class WellnessRepository(private val context: Context, private val dao: DockDao) {

    private val settingsKey = stringPreferencesKey("wellness_settings_json")

    val settingsFlow: Flow<WellnessSettings> =
        context.wellnessStore.data.map { WellnessSettings.fromJson(it[settingsKey]) }

    suspend fun saveSettings(settings: WellnessSettings) {
        context.wellnessStore.edit { it[settingsKey] = settings.toJson() }
    }

    suspend fun log(type: String, now: Long = System.currentTimeMillis()) {
        dao.insertWellnessLog(WellnessLogEntity(type = type, atMillis = now, dayKey = WellnessDay.key(now)))
    }

    suspend fun removeLatestLog(types: Collection<String>, now: Long = System.currentTimeMillis()): Int {
        if (types.isEmpty()) return 0
        return dao.deleteLatestWellnessLogForTypes(
            dayKey = WellnessDay.key(now),
            types = types.toList()
        )
    }

    /** Logs from the last 60 days (enough for streaks and the weekly recap). */
    fun recentLogs(now: Long = System.currentTimeMillis()): Flow<List<WellnessLogEntity>> =
        dao.observeWellnessLogsSince(WellnessEngine.startOfDay(now) - 60L * 24 * 3_600_000L)

    fun prioritiesToday(now: Long = System.currentTimeMillis()): Flow<List<DailyPriorityEntity>> =
        dao.observePriorities(WellnessDay.key(now))

    suspend fun savePriorities(texts: List<String>, now: Long = System.currentTimeMillis()) {
        val day = WellnessDay.key(now)
        dao.clearPriorities(day)
        texts.map { it.trim() }.filter { it.isNotEmpty() }.take(3).forEachIndexed { i, text ->
            dao.upsertPriority(DailyPriorityEntity(dayKey = day, position = i, text = text))
        }
    }

    suspend fun setPriorityDone(id: Long, done: Boolean) = dao.setPriorityDone(id, done)

    suspend fun incrementHabit(habitId: String, now: Long = System.currentTimeMillis()) {
        if (habitId.isBlank()) return
        log(DailyHabitGoal.logTypeFor(habitId), now)
    }

    suspend fun decrementHabit(habitId: String, now: Long = System.currentTimeMillis()): Int {
        if (habitId.isBlank()) return 0
        return removeLatestLog(listOf(DailyHabitGoal.logTypeFor(habitId)), now)
    }

    companion object {
        val BREAK_TYPES = setOf("STRETCH", "EYE_REST", "WALK", "BREATH", "LUNCH")

        /**
         * Builds a full calendar-style grid snapshot for the month containing [now],
         * mapping every day (`1..daysInMonth`) to its habit completion status.
         */
        fun computeMonthHabitCalendar(
            logs: List<WellnessLogEntity>,
            dailyHabits: List<DailyHabitGoal>,
            now: Long = System.currentTimeMillis()
        ): HabitMonthCalendar {
            val nowCal = Calendar.getInstance().apply { timeInMillis = now }
            val year = nowCal.get(Calendar.YEAR)
            val monthZeroBased = nowCal.get(Calendar.MONTH)
            val todayDayOfMonth = nowCal.get(Calendar.DAY_OF_MONTH)
            val monthTitle = SimpleDateFormat("MMMM yyyy", Locale.US).format(Date(nowCal.timeInMillis))

            val firstOfMonthCal = Calendar.getInstance().apply {
                clear()
                set(year, monthZeroBased, 1, 12, 0, 0)
            }
            val leadingEmptyCells = (firstOfMonthCal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceIn(0, 6)
            val daysInMonth = firstOfMonthCal.getActualMaximum(Calendar.DAY_OF_MONTH)

            val habitLogs = logs.filter { it.type.startsWith(DailyHabitGoal.LOG_PREFIX) }
            val habitLogsByDayAndType = habitLogs
                .groupingBy { it.dayKey to it.type }
                .eachCount()
            val totalHabitLogsByDay = habitLogs
                .groupingBy { it.dayKey }
                .eachCount()

            fun isHabitMetOnDay(habit: DailyHabitGoal, dayKey: String): Boolean {
                val c = habitLogsByDayAndType[dayKey to habit.logType] ?: 0
                return c >= habit.targetCount.coerceAtLeast(1)
            }

            val cells = (1..daysInMonth).map { day ->
                val dayKey = "%04d-%02d-%02d".format(Locale.US, year, monthZeroBased + 1, day)
                val isToday = day == todayDayOfMonth
                val isFuture = day > todayDayOfMonth
                val completedHabits = if (isFuture) {
                    emptyList()
                } else {
                    dailyHabits.filter { isHabitMetOnDay(it, dayKey) }
                }
                val metCount = completedHabits.size
                val checkIns = if (isFuture) 0 else (totalHabitLogsByDay[dayKey] ?: 0)
                HabitMonthDayCell(
                    dayOfMonth = day,
                    dayKey = dayKey,
                    isToday = isToday,
                    isFuture = isFuture,
                    goalsMet = metCount,
                    totalGoals = dailyHabits.size,
                    allGoalsMet = !isFuture && dailyHabits.isNotEmpty() && metCount == dailyHabits.size,
                    totalCheckIns = checkIns,
                    completedHabitEmojis = completedHabits.map { it.emoji }
                )
            }

            return HabitMonthCalendar(
                year = year,
                monthZeroBased = monthZeroBased,
                monthTitle = monthTitle,
                leadingEmptyCells = leadingEmptyCells,
                daysInMonth = daysInMonth,
                days = cells
            )
        }

        fun computeStats(
            logs: List<WellnessLogEntity>,
            priorities: List<DailyPriorityEntity>,
            waterGoal: Int,
            dailyHabits: List<DailyHabitGoal> = emptyList(),
            now: Long = System.currentTimeMillis()
        ): WellnessStats {
            val today = WellnessDay.key(now)
            val weekStart = WellnessEngine.startOfDay(now) - 6L * 24 * 3_600_000L
            val todayLogs = logs.filter { it.dayKey == today }
            val weekLogs = logs.filter { it.atMillis >= weekStart }

            // Streak: consecutive days (ending today or yesterday) where the water goal was met.
            val waterByDay = logs.filter { it.type == "WATER" }.groupingBy { it.dayKey }.eachCount()
            var streak = 0
            val cal = Calendar.getInstance().apply { timeInMillis = now }
            if ((waterByDay[today] ?: 0) < waterGoal) cal.add(Calendar.DAY_OF_YEAR, -1)
            while ((waterByDay[WellnessDay.key(cal.timeInMillis)] ?: 0) >= waterGoal) {
                streak++
                cal.add(Calendar.DAY_OF_YEAR, -1)
            }

            // Daily habit completion counters
            val habitCountsToday = dailyHabits.associate { habit ->
                val count = todayLogs.count { it.type == habit.logType }
                habit.id to count
            }
            val habitsGoalMetToday = dailyHabits.count { habit ->
                (habitCountsToday[habit.id] ?: 0) >= habit.targetCount.coerceAtLeast(1)
            }
            val habitCompletionsToday = todayLogs.count { it.type.startsWith(DailyHabitGoal.LOG_PREFIX) }
            val habitCompletionsWeek = weekLogs.count { it.type.startsWith(DailyHabitGoal.LOG_PREFIX) }

            // Fast lookup map: (dayKey to logType) -> count
            val habitLogsByDayAndType = logs
                .filter { it.type.startsWith(DailyHabitGoal.LOG_PREFIX) }
                .groupingBy { it.dayKey to it.type }
                .eachCount()

            fun isHabitMetOnDay(habit: DailyHabitGoal, dayKey: String): Boolean {
                val c = habitLogsByDayAndType[dayKey to habit.logType] ?: 0
                return c >= habit.targetCount.coerceAtLeast(1)
            }

            fun areAllHabitsMetOnDay(dayKey: String): Boolean =
                dailyHabits.isNotEmpty() && dailyHabits.all { isHabitMetOnDay(it, dayKey) }

            // Overall habit goal streak: consecutive days (ending today or yesterday) where all daily habit goals were met
            var habitStreakDays = 0
            if (dailyHabits.isNotEmpty()) {
                val habitCal = Calendar.getInstance().apply { timeInMillis = now }
                if (!areAllHabitsMetOnDay(today)) {
                    habitCal.add(Calendar.DAY_OF_YEAR, -1)
                }
                var guard = 0
                while (guard < 365 && areAllHabitsMetOnDay(WellnessDay.key(habitCal.timeInMillis))) {
                    habitStreakDays++
                    habitCal.add(Calendar.DAY_OF_YEAR, -1)
                    guard++
                }
            }

            // Per-habit consecutive-day streaks
            val habitStreaksById = dailyHabits.associate { habit ->
                val hCal = Calendar.getInstance().apply { timeInMillis = now }
                if (!isHabitMetOnDay(habit, today)) {
                    hCal.add(Calendar.DAY_OF_YEAR, -1)
                }
                var hStreak = 0
                var guard = 0
                while (guard < 365 && isHabitMetOnDay(habit, WellnessDay.key(hCal.timeInMillis))) {
                    hStreak++
                    hCal.add(Calendar.DAY_OF_YEAR, -1)
                    guard++
                }
                habit.id to hStreak
            }

            // 7-day consistency timeline (6 days ago -> today)
            val dayLabels = arrayOf("S", "M", "T", "W", "T", "F", "S")
            val last7DaysHabitStatus = (6 downTo 0).map { daysBack ->
                val dCal = Calendar.getInstance().apply {
                    timeInMillis = now
                    add(Calendar.DAY_OF_YEAR, -daysBack)
                }
                val dKey = WellnessDay.key(dCal.timeInMillis)
                val dowIndex = (dCal.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)
                val metCount = dailyHabits.count { isHabitMetOnDay(it, dKey) }
                HabitDayStatus(
                    dayKey = dKey,
                    dayLabel = dayLabels[dowIndex],
                    isToday = daysBack == 0,
                    goalsMet = metCount,
                    totalGoals = dailyHabits.size,
                    allGoalsMet = dailyHabits.isNotEmpty() && metCount == dailyHabits.size
                )
            }

            val currentMonthHabitCalendar = computeMonthHabitCalendar(
                logs = logs,
                dailyHabits = dailyHabits,
                now = now
            )

            return WellnessStats(
                waterToday = todayLogs.count { it.type == "WATER" },
                breaksToday = todayLogs.count { it.type in BREAK_TYPES },
                waterGoal = waterGoal,
                waterWeek = weekLogs.count { it.type == "WATER" },
                breaksWeek = weekLogs.count { it.type in BREAK_TYPES },
                waterStreakDays = streak,
                top3Done = priorities.count { it.done },
                top3Total = priorities.size,
                habitCountsToday = habitCountsToday,
                habitsGoalMetToday = habitsGoalMetToday,
                habitsTotalGoals = dailyHabits.size,
                habitCompletionsToday = habitCompletionsToday,
                habitCompletionsWeek = habitCompletionsWeek,
                habitStreakDays = habitStreakDays,
                habitStreaksById = habitStreaksById,
                last7DaysHabitStatus = last7DaysHabitStatus,
                currentMonthHabitCalendar = currentMonthHabitCalendar
            )
        }
    }
}


