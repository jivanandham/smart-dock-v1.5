package com.example.wellness

import com.example.data.calendar.UnifiedScheduleItem
import java.util.Calendar

/** Snapshot of everything the engine needs to decide on a nudge. */
data class WellnessContext(
    val now: Long,
    val settings: WellnessSettings,
    val schedule: List<UnifiedScheduleItem>,
    val focusRunning: Boolean,
    val alarmActive: Boolean,
    val nightActive: Boolean,
    val dndActive: Boolean,
    val weatherTempC: Double?,
    val weatherCode: Int?,
    val isDaytime: Boolean,
    /** When the current uninterrupted desk session started (app on screen). */
    val deskSessionStart: Long,
    val lastWater: Long,
    val lastStretch: Long,
    val lastEyeRest: Long,
    val lunchLoggedToday: Boolean,
    val prioritiesSetToday: Boolean
)

/**
 * Decides which (if any) gentle nudge to show. Pure logic, no Android calls, so it's unit-testable.
 *
 * Rules:
 *  - One nudge at a time, at least [MIN_GAP_MS] apart (except the pre-meeting breath).
 *  - Quiet during meetings, Focus sessions, ringing alarms, Do Not Disturb, and at night
 *    (only the wind-down reminder may appear in the evening).
 *  - Desk reminders (water, stretch, eyes, walk, lunch, top 3) only in active hours
 *    (and on weekdays when "weekdays only" is on).
 *  - Snoozed types wait; once-a-day nudges fire at most once per day.
 */
class WellnessEngine {
    private val lastShown = mutableMapOf<NudgeType, Long>()
    private val snoozedUntil = mutableMapOf<NudgeType, Long>()
    private val onceKeys = mutableSetOf<String>()
    private var lastAnyShown = 0L

    fun snooze(type: NudgeType, now: Long, minutes: Int = 10) {
        snoozedUntil[type] = now + minutes * 60_000L
    }

    fun markShown(type: NudgeType, now: Long, onceKey: String? = null) {
        lastShown[type] = now
        lastAnyShown = now
        if (onceKey != null) onceKeys += onceKey
    }

    fun evaluate(ctx: WellnessContext): Pair<Nudge, String?>? {
        val s = ctx.settings
        if (!s.enabled || ctx.alarmActive || ctx.dndActive || ctx.focusRunning) return null

        val cal = Calendar.getInstance().apply { timeInMillis = ctx.now }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minuteOfDay = hour * 60 + cal.get(Calendar.MINUTE)
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val weekday = dow != Calendar.SATURDAY && dow != Calendar.SUNDAY
        val day = WellnessDay.key(ctx.now)

        val timed = ctx.schedule.filter { !it.isAllDay && !it.isCompleted }
        val inMeeting = timed.any { it.startTimeMillis <= ctx.now && it.endTimeMillis > ctx.now }
        if (inMeeting) return null

        fun available(type: NudgeType) = (snoozedUntil[type] ?: 0L) <= ctx.now
        fun once(type: NudgeType, extra: String = "") = "${type.name}|$day|$extra"
        fun notDoneToday(type: NudgeType, extra: String = "") = once(type, extra) !in onceKeys
        val gapOk = ctx.now - lastAnyShown >= MIN_GAP_MS

        // 1. Calm breath 3–6 minutes before a meeting (once per meeting).
        if (s.breathingEnabled && !ctx.nightActive && available(NudgeType.PRE_MEETING_BREATH)) {
            val soon = timed.firstOrNull { it.startTimeMillis - ctx.now in (3 * 60_000L)..(6 * 60_000L) }
            if (soon != null && notDoneToday(NudgeType.PRE_MEETING_BREATH, soon.id)) {
                return Nudge(
                    type = NudgeType.PRE_MEETING_BREATH,
                    shownAtMillis = ctx.now,
                    detail = "\"${soon.title}\" starts in a few minutes. A calm breath first?",
                    expiresAtMillis = soon.startTimeMillis.coerceAtLeast(ctx.now + 30_000L)
                ) to once(NudgeType.PRE_MEETING_BREATH, soon.id)
            }
        }
        if (!gapOk) return null

        // 2. Wind-down, the only evening nudge allowed during night mode.
        if (s.windDownEnabled && available(NudgeType.WIND_DOWN) && notDoneToday(NudgeType.WIND_DOWN)) {
            val bed = s.bedtimeHour * 60 + s.bedtimeMinute
            val start = (bed - 60 + 1440) % 1440
            val delta = (minuteOfDay - start + 1440) % 1440
            if (delta in 0..10) return Nudge(NudgeType.WIND_DOWN, ctx.now) to once(NudgeType.WIND_DOWN)
        }
        if (ctx.nightActive) return null

        // 3. Meeting fatigue: over 3 hours of calls today.
        if (s.fatigueEnabled && available(NudgeType.MEETING_FATIGUE) && notDoneToday(NudgeType.MEETING_FATIGUE)) {
            if (meetingMinutesToday(timed, ctx.now) >= 180) {
                return Nudge(NudgeType.MEETING_FATIGUE, ctx.now) to once(NudgeType.MEETING_FATIGUE)
            }
        }

        // 4. End of workday (weekdays), within 30 minutes after the end hour.
        if (s.endOfDayEnabled && weekday && available(NudgeType.END_OF_DAY) && notDoneToday(NudgeType.END_OF_DAY)) {
            val end = s.workEndHour * 60
            if (minuteOfDay in end until end + 30) return Nudge(NudgeType.END_OF_DAY, ctx.now) to once(NudgeType.END_OF_DAY)
        }

        // 5. Friday celebration.
        if (s.celebrationsEnabled && dow == Calendar.FRIDAY && hour >= 17 && notDoneToday(NudgeType.FRIDAY)) {
            return Nudge(NudgeType.FRIDAY, ctx.now) to once(NudgeType.FRIDAY)
        }

        // 6. Birthdays in the calendar today.
        if (s.celebrationsEnabled && notDoneToday(NudgeType.BIRTHDAY)) {
            val bday = birthdayToday(ctx.schedule, ctx.now)
            if (bday != null) return Nudge(NudgeType.BIRTHDAY, ctx.now, "🎉 $bday") to once(NudgeType.BIRTHDAY)
        }

        // Desk reminders below only in active hours.
        val activeHours = hour >= s.workStartHour && hour < s.workEndHour && (!s.weekdaysOnly || weekday)
        if (!activeHours) return null

        // 7. Top 3 for today, once in the morning.
        if (s.top3Enabled && !ctx.prioritiesSetToday && available(NudgeType.TOP3) && notDoneToday(NudgeType.TOP3)) {
            return Nudge(NudgeType.TOP3, ctx.now) to once(NudgeType.TOP3)
        }

        // 8. Lunch (13:30–15:00) if there's no lunch on the calendar and none logged.
        if (s.lunchEnabled && !ctx.lunchLoggedToday && minuteOfDay in (13 * 60 + 30) until 15 * 60 &&
            available(NudgeType.LUNCH) && notDoneToday(NudgeType.LUNCH) && !hasMealEventToday(ctx.schedule, ctx.now)
        ) {
            return Nudge(NudgeType.LUNCH, ctx.now) to once(NudgeType.LUNCH)
        }

        val deskMinutes = (ctx.now - ctx.deskSessionStart) / 60_000L
        val freeFor20 = timed.none { it.startTimeMillis in ctx.now..(ctx.now + 20 * 60_000L) }

        // 9. A walk when it's nice out and the calendar is free (once a day).
        if (s.walkEnabled && ctx.isDaytime && (ctx.weatherCode ?: 99) <= 1 &&
            (ctx.weatherTempC ?: 0.0) in 8.0..30.0 && hour in 10..16 && freeFor20 && deskMinutes >= 90 &&
            available(NudgeType.WALK) && notDoneToday(NudgeType.WALK)
        ) {
            return Nudge(NudgeType.WALK, ctx.now) to once(NudgeType.WALK)
        }

        // 10. Stretch after a long sitting session.
        val sinceStretch = (ctx.now - maxOf(ctx.lastStretch, ctx.deskSessionStart)) / 60_000L
        if (s.stretchEnabled && sinceStretch >= s.stretchIntervalMin && available(NudgeType.STRETCH)) {
            return Nudge(NudgeType.STRETCH, ctx.now) to null
        }

        // 11. Water, more often on hot days.
        val heat = (ctx.weatherTempC ?: 20.0) >= 27.0
        val waterInterval = if (heat) (s.waterIntervalMin * 0.75).toInt() else s.waterIntervalMin
        val sinceWater = (ctx.now - maxOf(ctx.lastWater, ctx.deskSessionStart - 30 * 60_000L)) / 60_000L
        if (s.waterEnabled && sinceWater >= waterInterval && available(NudgeType.WATER)) {
            val detail = if (heat) "It's hot today. Your buddy is having a sip, join in?" else null
            return Nudge(NudgeType.WATER, ctx.now, detail) to null
        }

        // 12. Eye rest (20-20-20).
        val sinceEyes = (ctx.now - maxOf(ctx.lastEyeRest, ctx.deskSessionStart, lastShown[NudgeType.EYE_REST] ?: 0L)) / 60_000L
        if (s.eyeRestEnabled && sinceEyes >= s.eyeRestIntervalMin && available(NudgeType.EYE_REST)) {
            return Nudge(NudgeType.EYE_REST, ctx.now) to null
        }
        return null
    }

    companion object {
        const val MIN_GAP_MS = 10 * 60_000L
        private val MEAL_WORDS = Regex("""\b(lunch|déjeuner|dejeuner|brunch|meal|repas)\b""", RegexOption.IGNORE_CASE)
        private val BIRTHDAY_WORDS = Regex("""\b(birthday|bday|anniversaire)\b""", RegexOption.IGNORE_CASE)

        fun sortByPriority(nudges: List<Nudge>): List<Nudge> =
            nudges.sortedWith(
                compareByDescending<Nudge> { it.type.priority }
                    .thenBy { it.shownAtMillis }
            )

        fun startOfDay(now: Long): Long = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        /** Minutes of meetings already attended today (overlap of events with today, up to now). */
        fun meetingMinutesToday(timed: List<UnifiedScheduleItem>, now: Long): Long {
            val dayStart = startOfDay(now)
            return timed.sumOf { ev ->
                val start = maxOf(ev.startTimeMillis, dayStart)
                val end = minOf(ev.endTimeMillis, now)
                if (end > start) (end - start) / 60_000L else 0L
            }
        }

        fun hasMealEventToday(schedule: List<UnifiedScheduleItem>, now: Long): Boolean {
            val dayStart = startOfDay(now)
            val dayEnd = dayStart + 24 * 3_600_000L
            return schedule.any { it.startTimeMillis in dayStart until dayEnd && MEAL_WORDS.containsMatchIn(it.title) }
        }

        fun birthdayToday(schedule: List<UnifiedScheduleItem>, now: Long): String? {
            val dayStart = startOfDay(now)
            val dayEnd = dayStart + 24 * 3_600_000L
            return schedule.firstOrNull {
                it.startTimeMillis < dayEnd && it.endTimeMillis > dayStart && BIRTHDAY_WORDS.containsMatchIn(it.title)
            }?.title
        }

        private val DIWALI_WORDS = Regex("""\b(diwali|deepavali|bandi chhor|kali puja|dhanteras|bhai dooj|bhaidooj|govardhan|festival of lights)\b""", RegexOption.IGNORE_CASE)
        private val CHRISTMAS_WORDS = Regex("""\b(christmas|xmas|christmas eve|boxing day|noël|noel|heiligabend|yule|santa claus)\b""", RegexOption.IGNORE_CASE)
        private val HALLOWEEN_WORDS = Regex("""\b(halloween|all hallows|samhain|trick or treat|spooky|haunted|dia de los muertos|day of the dead)\b""", RegexOption.IGNORE_CASE)
        private val HOLI_WORDS = Regex("""\b(holi|dhulandi|rangwali|dol jatra|holika dahan|festival of colou?rs)\b""", RegexOption.IGNORE_CASE)
        private val EID_WORDS = Regex("""\b(eid|ramadan|ramazan|bairam|eid al-fitr|eid al-adha|eid mubarak|chand raat)\b""", RegexOption.IGNORE_CASE)
        private val LUNAR_NY_WORDS = Regex("""\b(lunar new year|chinese new year|spring festival|seollal|tet|lantern festival)\b""", RegexOption.IGNORE_CASE)
        private val VALENTINE_WORDS = Regex("""\b(valentine|valentine's|galentine|st\.?\s*valentine)\b""", RegexOption.IGNORE_CASE)
        private val ST_PATRICK_WORDS = Regex("""\b(st\.?\s*patrick|saint patrick|shamrock|paddy's day)\b""", RegexOption.IGNORE_CASE)
        private val EASTER_WORDS = Regex("""\b(easter|good friday|easter monday|pâques|paques|pasqua|ostern)\b""", RegexOption.IGNORE_CASE)
        private val THANKSGIVING_WORDS = Regex("""\b(thanksgiving|friendsgiving|harvest festival)\b""", RegexOption.IGNORE_CASE)
        private val HANUKKAH_WORDS = Regex("""\b(hanukkah|chanukah|menorah|festival of dedication)\b""", RegexOption.IGNORE_CASE)
        private val NEW_YEAR_WORDS = Regex("""\b(new year|new year's|nye|hogmanay|réveillon|reveillon|sylvester)\b""", RegexOption.IGNORE_CASE)
        private val GENERIC_HOLIDAY_CALENDAR_WORDS = Regex("""\b(holiday|holidays|festival|public holiday|bank holiday|national day|independence day|republic day)\b""", RegexOption.IGNORE_CASE)

        /** Start offset (minutes from now) of the first free 15-minute slot within the next 4 hours. */
        fun nextFreeSlotOffsetMinutes(schedule: List<UnifiedScheduleItem>, now: Long, lengthMin: Int = 15): Int {
            val timed = schedule.filter { !it.isAllDay && !it.isCompleted && it.endTimeMillis > now }
                .sortedBy { it.startTimeMillis }
            var t = now
            val len = lengthMin * 60_000L
            for (ev in timed) {
                if (ev.startTimeMillis >= t + len) break
                if (ev.endTimeMillis > t) t = ev.endTimeMillis
            }
            return ((t - now) / 60_000L).toInt().coerceIn(0, 240)
        }

        private fun endOfDay(now: Long): Long = Calendar.getInstance().apply {
            timeInMillis = startOfDay(now)
            add(Calendar.DAY_OF_MONTH, 1)
        }.timeInMillis

        /**
         * Resolves the active [HolidayOutfitResolution] for the companion based on:
         * 1. Manual outfit override ("AUTO", "NONE", or a specific [FestivalOutfit.key]) bounded to today's date
         * 2. Today's synced or local calendar events within their exact `[startMillis, endMillis)` window
         * 3. Built-in world holiday & festival [HolidayPeriod] ranges with precise start and end dates,
         *    reverting to `null` (default companion appearance) immediately once `now >= endMillis`.
         */
        fun resolveHolidayOutfit(
            schedule: List<UnifiedScheduleItem>,
            now: Long,
            enabled: Boolean = true,
            manualOverride: String = "AUTO"
        ): HolidayOutfitResolution? {
            val dayStart = startOfDay(now)
            val dayEnd = endOfDay(now)

            val normalizedOverride = manualOverride.trim().uppercase()
            if (normalizedOverride == "NONE" || normalizedOverride == "OFF") return null
            if (normalizedOverride != "AUTO" && normalizedOverride.isNotEmpty()) {
                FestivalOutfit.fromKey(normalizedOverride)?.let { outfit ->
                    return HolidayOutfitResolution(
                        outfit = outfit,
                        source = HolidayDetectionSource.MANUAL_OVERRIDE,
                        holidayTitle = outfit.festivalName,
                        calendarName = null,
                        startMillis = dayStart,
                        endMillis = dayEnd
                    )
                }
            }
            if (!enabled) return null

            // 1. Inspect today's active calendar events within their exact [periodStart, periodEnd) window
            val todaysEvents = schedule
                .filter { ev ->
                    if (ev.isCompleted || ev.endTimeMillis <= now) {
                        false
                    } else if (ev.isAllDay) {
                        val periodStart = maxOf(dayStart, ev.startTimeMillis)
                        val periodEnd = minOf(dayEnd, ev.endTimeMillis.takeIf { it > ev.startTimeMillis } ?: dayEnd)
                        now in periodStart until periodEnd && ev.startTimeMillis in dayStart until dayEnd
                    } else {
                        val periodStart = dayStart
                        val periodEnd = minOf(dayEnd, ev.endTimeMillis)
                        now in periodStart until periodEnd && ev.startTimeMillis < dayEnd && ev.endTimeMillis > dayStart
                    }
                }
                .sortedWith(
                    compareByDescending<UnifiedScheduleItem> {
                        GENERIC_HOLIDAY_CALENDAR_WORDS.containsMatchIn(it.calendarDisplayName)
                    }.thenByDescending { it.isAllDay }
                )

            for (ev in todaysEvents) {
                val text = "${ev.title} ${ev.description} ${ev.location}"
                val matchedOutfit: FestivalOutfit? = when {
                    DIWALI_WORDS.containsMatchIn(text) -> FestivalOutfit.DIWALI
                    CHRISTMAS_WORDS.containsMatchIn(text) -> FestivalOutfit.SANTA
                    HALLOWEEN_WORDS.containsMatchIn(text) -> FestivalOutfit.WITCH
                    HOLI_WORDS.containsMatchIn(text) -> FestivalOutfit.HOLI
                    EID_WORDS.containsMatchIn(text) -> FestivalOutfit.EID
                    LUNAR_NY_WORDS.containsMatchIn(text) -> FestivalOutfit.LUNAR_NEW_YEAR
                    VALENTINE_WORDS.containsMatchIn(text) -> FestivalOutfit.VALENTINES
                    ST_PATRICK_WORDS.containsMatchIn(text) -> FestivalOutfit.ST_PATRICKS
                    EASTER_WORDS.containsMatchIn(text) -> FestivalOutfit.EASTER
                    THANKSGIVING_WORDS.containsMatchIn(text) -> FestivalOutfit.THANKSGIVING
                    HANUKKAH_WORDS.containsMatchIn(text) -> FestivalOutfit.HANUKKAH
                    BIRTHDAY_WORDS.containsMatchIn(text) || NEW_YEAR_WORDS.containsMatchIn(text) -> FestivalOutfit.PARTY
                    GENERIC_HOLIDAY_CALENDAR_WORDS.containsMatchIn(ev.calendarDisplayName) ||
                        GENERIC_HOLIDAY_CALENDAR_WORDS.containsMatchIn(ev.title) -> FestivalOutfit.PARTY
                    else -> null
                }
                if (matchedOutfit != null) {
                    val eventPeriodStart = if (ev.isAllDay) maxOf(dayStart, ev.startTimeMillis) else dayStart
                    val eventPeriodEnd = minOf(dayEnd, ev.endTimeMillis.takeIf { it > ev.startTimeMillis } ?: dayEnd)
                    if (now in eventPeriodStart until eventPeriodEnd) {
                        return HolidayOutfitResolution(
                            outfit = matchedOutfit,
                            source = HolidayDetectionSource.CALENDAR_EVENT,
                            holidayTitle = ev.title.ifBlank { matchedOutfit.festivalName },
                            calendarName = ev.calendarDisplayName.takeIf { it.isNotBlank() },
                            startMillis = eventPeriodStart,
                            endMillis = eventPeriodEnd
                        )
                    }
                }
            }

            // 2. Check built-in holiday periods with explicit start and end dates/timestamps
            val activePeriod = activeHolidayPeriod(now)
            return activePeriod?.takeIf { it.isActiveAt(now) }?.let { period ->
                HolidayOutfitResolution(
                    outfit = period.outfit,
                    source = HolidayDetectionSource.HOLIDAY_DATE,
                    holidayTitle = period.holidayTitle,
                    calendarName = null,
                    startMillis = period.startMillis,
                    endMillis = period.endMillis
                )
            }
        }

        /**
         * Returns the active [HolidayPeriod] if [now] falls strictly within `[startMillis, endMillis)`,
         * or `null` immediately once the holiday period has ended.
         */
        fun activeHolidayPeriod(now: Long): HolidayPeriod? {
            val cal = Calendar.getInstance().apply { timeInMillis = now }
            val year = cal.get(Calendar.YEAR)
            return holidayPeriodsForYear(year).firstOrNull { it.isActiveAt(now) }
        }

        /**
         * Returns all built-in [HolidayPeriod] definitions for [year] with precise start and end dates.
         * Each period begins at `00:00:00.000` local time on `startMonth/startDay` and ends at
         * `00:00:00.000` on the day immediately following `endMonth/endDay`.
         */
        fun holidayPeriodsForYear(year: Int): List<HolidayPeriod> {
            val periods = mutableListOf<HolidayPeriod>()

            // 1. New Year's Day (Jan 1 – Jan 1)
            periods += createHolidayPeriod(
                year = year,
                startMonth = Calendar.JANUARY,
                startDay = 1,
                endMonth = Calendar.JANUARY,
                endDay = 1,
                outfit = FestivalOutfit.PARTY,
                holidayTitle = "New Year's Day"
            )

            // 2. Lunar New Year (exact single day per year)
            lunarNewYearMonthDay(year)?.let { (m, d) ->
                periods += createHolidayPeriod(
                    year = year,
                    startMonth = m,
                    startDay = d,
                    endMonth = m,
                    endDay = d,
                    outfit = FestivalOutfit.LUNAR_NEW_YEAR
                )
            }

            // 3. Valentine's Day (Feb 14 – Feb 14)
            periods += createHolidayPeriod(
                year = year,
                startMonth = Calendar.FEBRUARY,
                startDay = 14,
                endMonth = Calendar.FEBRUARY,
                endDay = 14,
                outfit = FestivalOutfit.VALENTINES
            )

            // 4. Holi (exact single day per year)
            holiMonthDay(year)?.let { (m, d) ->
                periods += createHolidayPeriod(
                    year = year,
                    startMonth = m,
                    startDay = d,
                    endMonth = m,
                    endDay = d,
                    outfit = FestivalOutfit.HOLI
                )
            }

            // 5. St. Patrick's Day (Mar 17 – Mar 17)
            periods += createHolidayPeriod(
                year = year,
                startMonth = Calendar.MARCH,
                startDay = 17,
                endMonth = Calendar.MARCH,
                endDay = 17,
                outfit = FestivalOutfit.ST_PATRICKS
            )

            // 6. Eid al-Fitr & Eid al-Adha (exact start & end dates per year)
            for ((startM, startD, endD) in eidDateRanges(year)) {
                periods += createHolidayPeriod(
                    year = year,
                    startMonth = startM,
                    startDay = startD,
                    endMonth = startM,
                    endDay = endD,
                    outfit = FestivalOutfit.EID
                )
            }

            // 7. Easter Sunday (exact single day per year)
            easterMonthDay(year)?.let { (m, d) ->
                periods += createHolidayPeriod(
                    year = year,
                    startMonth = m,
                    startDay = d,
                    endMonth = m,
                    endDay = d,
                    outfit = FestivalOutfit.EASTER
                )
            }

            // 8. Halloween (Oct 31 – Oct 31)
            periods += createHolidayPeriod(
                year = year,
                startMonth = Calendar.OCTOBER,
                startDay = 31,
                endMonth = Calendar.OCTOBER,
                endDay = 31,
                outfit = FestivalOutfit.WITCH
            )

            // 9. Diwali • Festival of Lights (exact single day per year; e.g. Nov 8, 2026)
            diwaliMonthDay(year)?.let { (m, d) ->
                periods += createHolidayPeriod(
                    year = year,
                    startMonth = m,
                    startDay = d,
                    endMonth = m,
                    endDay = d,
                    outfit = FestivalOutfit.DIWALI
                )
            }

            // 10. Thanksgiving (4th Thursday of November)
            val thanksgivingDay = thanksgivingDayOfMonth(year)
            periods += createHolidayPeriod(
                year = year,
                startMonth = Calendar.NOVEMBER,
                startDay = thanksgivingDay,
                endMonth = Calendar.NOVEMBER,
                endDay = thanksgivingDay,
                outfit = FestivalOutfit.THANKSGIVING
            )

            // 11. Hanukkah (exact start and end dates per year)
            hanukkahDateRange(year)?.let { (startM, startD, endD) ->
                periods += createHolidayPeriod(
                    year = year,
                    startMonth = startM,
                    startDay = startD,
                    endMonth = startM,
                    endDay = endD,
                    outfit = FestivalOutfit.HANUKKAH
                )
            }

            // 12. Christmas Eve & Christmas Day (Dec 24 – Dec 25)
            periods += createHolidayPeriod(
                year = year,
                startMonth = Calendar.DECEMBER,
                startDay = 24,
                endMonth = Calendar.DECEMBER,
                endDay = 25,
                outfit = FestivalOutfit.SANTA
            )

            // 13. New Year's Eve (Dec 31 – Dec 31)
            periods += createHolidayPeriod(
                year = year,
                startMonth = Calendar.DECEMBER,
                startDay = 31,
                endMonth = Calendar.DECEMBER,
                endDay = 31,
                outfit = FestivalOutfit.PARTY,
                holidayTitle = "New Year's Eve"
            )

            return periods
        }

        private fun createHolidayPeriod(
            year: Int,
            startMonth: Int,
            startDay: Int,
            endMonth: Int,
            endDay: Int,
            outfit: FestivalOutfit,
            holidayTitle: String = outfit.festivalName
        ): HolidayPeriod {
            val startMillis = Calendar.getInstance().apply {
                set(year, startMonth, startDay, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val endMillis = Calendar.getInstance().apply {
                set(year, endMonth, endDay, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.DAY_OF_MONTH, 1)
            }.timeInMillis
            return HolidayPeriod(
                outfit = outfit,
                holidayTitle = holidayTitle,
                year = year,
                startMonth = startMonth,
                startDay = startDay,
                endMonth = endMonth,
                endDay = endDay,
                startMillis = startMillis,
                endMillis = endMillis
            )
        }

        /**
         * Resolves the active [FestivalOutfit] for the companion.
         */
        fun resolveFestivalOutfit(
            schedule: List<UnifiedScheduleItem>,
            now: Long,
            enabled: Boolean = true,
            manualOverride: String = "AUTO"
        ): FestivalOutfit? = resolveHolidayOutfit(schedule, now, enabled, manualOverride)?.outfit

        /**
         * Seasonal / festival / birthday outfit key for the companion (e.g., "DIWALI", "SANTA",
         * "WITCH", "PARTY", "HOLI", "EID", "LUNAR_NEW_YEAR", "VALENTINES", "ST_PATRICKS",
         * "EASTER", "THANKSGIVING", "HANUKKAH", or null once the holiday period ends).
         */
        fun companionHat(
            schedule: List<UnifiedScheduleItem>,
            now: Long,
            enabled: Boolean,
            manualOverride: String = "AUTO"
        ): String? = resolveHolidayOutfit(schedule, now, enabled, manualOverride)?.outfit?.key

        private fun diwaliMonthDay(year: Int): Pair<Int, Int>? = when (year) {
            2024 -> Calendar.NOVEMBER to 1
            2025 -> Calendar.OCTOBER to 20
            2026 -> Calendar.NOVEMBER to 8
            2027 -> Calendar.OCTOBER to 29
            2028 -> Calendar.OCTOBER to 17
            2029 -> Calendar.NOVEMBER to 5
            2030 -> Calendar.OCTOBER to 26
            else -> Calendar.NOVEMBER to 8
        }

        private fun lunarNewYearMonthDay(year: Int): Pair<Int, Int>? = when (year) {
            2025 -> Calendar.JANUARY to 29
            2026 -> Calendar.FEBRUARY to 17
            2027 -> Calendar.FEBRUARY to 6
            2028 -> Calendar.JANUARY to 26
            2029 -> Calendar.FEBRUARY to 13
            2030 -> Calendar.FEBRUARY to 3
            else -> Calendar.FEBRUARY to 1
        }

        private fun holiMonthDay(year: Int): Pair<Int, Int>? = when (year) {
            2025 -> Calendar.MARCH to 14
            2026 -> Calendar.MARCH to 4
            2027 -> Calendar.MARCH to 22
            2028 -> Calendar.MARCH to 11
            2029 -> Calendar.FEBRUARY to 28
            else -> Calendar.MARCH to 4
        }

        private fun eidDateRanges(year: Int): List<Triple<Int, Int, Int>> = when (year) {
            2025 -> listOf(Triple(Calendar.MARCH, 30, 31), Triple(Calendar.JUNE, 6, 7))
            2026 -> listOf(Triple(Calendar.MARCH, 20, 20), Triple(Calendar.MAY, 27, 27))
            2027 -> listOf(Triple(Calendar.MARCH, 9, 9), Triple(Calendar.MAY, 16, 16))
            2028 -> listOf(Triple(Calendar.FEBRUARY, 26, 26), Triple(Calendar.MAY, 5, 5))
            else -> emptyList()
        }

        private fun easterMonthDay(year: Int): Pair<Int, Int>? = when (year) {
            2025 -> Calendar.APRIL to 20
            2026 -> Calendar.APRIL to 5
            2027 -> Calendar.MARCH to 28
            2028 -> Calendar.APRIL to 16
            2029 -> Calendar.APRIL to 1
            else -> Calendar.APRIL to 5
        }

        private fun thanksgivingDayOfMonth(year: Int): Int {
            val cal = Calendar.getInstance().apply {
                set(year, Calendar.NOVEMBER, 1, 12, 0, 0)
            }
            val firstDow = cal.get(Calendar.DAY_OF_WEEK)
            val offsetToThursday = (Calendar.THURSDAY - firstDow + 7) % 7
            return 1 + offsetToThursday + 21
        }

        private fun hanukkahDateRange(year: Int): Triple<Int, Int, Int>? = when (year) {
            2025 -> Triple(Calendar.DECEMBER, 14, 22)
            2026 -> Triple(Calendar.DECEMBER, 4, 12)
            2027 -> Triple(Calendar.DECEMBER, 24, 31)
            2028 -> Triple(Calendar.DECEMBER, 12, 20)
            else -> Triple(Calendar.DECEMBER, 10, 10)
        }
    }
}

/**
 * Defines a bounded calendar holiday period with exact start and end dates and millisecond timestamps.
 * Once `timeMillis >= endMillis`, [isActiveAt] returns `false` and the companion immediately reverts
 * to its default appearance.
 */
data class HolidayPeriod(
    val outfit: FestivalOutfit,
    val holidayTitle: String,
    val year: Int,
    val startMonth: Int,
    val startDay: Int,
    val endMonth: Int,
    val endDay: Int,
    /** Inclusive start timestamp (`00:00:00.000` local time on `startMonth/startDay`). */
    val startMillis: Long,
    /** Exclusive end timestamp (`00:00:00.000` local time on the day after `endMonth/endDay`). */
    val endMillis: Long
) {
    /** True only while [timeMillis] falls strictly within `[startMillis, endMillis)`. */
    fun isActiveAt(timeMillis: Long): Boolean = timeMillis in startMillis until endMillis

    /** True as soon as [timeMillis] reaches or passes [endMillis]. */
    fun hasEndedAt(timeMillis: Long): Boolean = timeMillis >= endMillis

    /** Remaining milliseconds until the holiday period ends (0 once ended or before start). */
    fun remainingMillis(timeMillis: Long): Long =
        if (timeMillis < startMillis || timeMillis >= endMillis) 0L else endMillis - timeMillis
}

/**
 * Festival outfits that the companion (Cat or Mecha Robot) wears during seasonal and cultural festivals.
 * Includes headwear, neck/body attire, and a stage prop.
 */
enum class FestivalOutfit(
    val key: String,
    val festivalName: String,
    val outfitLabel: String,
    val emoji: String,
    val badgeColorHex: Long
) {
    DIWALI("DIWALI", "Diwali", "Royal Mukut & Silk Sherwani", "🪔", 0xFFFFB703L),
    SANTA("SANTA", "Christmas", "Santa Hat & Cozy Scarf", "🎅", 0xFFEF4444L),
    WITCH("WITCH", "Halloween", "Witch Hat & Spooky Cape", "🎃", 0xFFA855F7L),
    PARTY("PARTY", "New Year & Birthday", "Party Crown & Festive Bowtie", "🎉", 0xFFEC4899L),
    LUNAR_NEW_YEAR("LUNAR_NEW_YEAR", "Lunar New Year", "Lion Cap & Red Tang Collar", "🧧", 0xFFF43F5EL),
    VALENTINES("VALENTINES", "Valentine's Day", "Cupid Halo & Heart Locket", "💘", 0xFFFB7185L),
    HOLI("HOLI", "Holi", "Gulal Cap & Rainbow Bandana", "🎨", 0xFF06B6D4L),
    ST_PATRICKS("ST_PATRICKS", "St. Patrick's Day", "Leprechaun Hat & Shamrock", "🍀", 0xFF10B981L),
    EASTER("EASTER", "Easter", "Bunny Ears & Spring Bow", "🐰", 0xFFC084FCL),
    EID("EID", "Eid", "Crescent Crown & Gold Sash", "🌙", 0xFF34D399L),
    THANKSGIVING("THANKSGIVING", "Thanksgiving", "Harvest Hat & Autumn Scarf", "🍂", 0xFFF97316L),
    HANUKKAH("HANUKKAH", "Hanukkah", "Silver Kippah & Star Scarf", "🕎", 0xFF38BDF8L);

    companion object {
        fun fromKey(key: String?): FestivalOutfit? {
            if (key.isNullOrBlank()) return null
            val clean = key.trim().uppercase()
            return entries.firstOrNull { it.key == clean || it.name == clean }
        }
    }
}

/**
 * Indicates how the active companion holiday outfit was determined.
 */
enum class HolidayDetectionSource {
    /** User explicitly chose a specific holiday outfit in settings or via the stage badge. */
    MANUAL_OVERRIDE,
    /** Automatically matched from a synced or local calendar event today (e.g., Holiday Calendar). */
    CALENDAR_EVENT,
    /** Automatically matched from the current calendar date window. */
    HOLIDAY_DATE
}

/**
 * Rich calendar-aware resolution of the companion's active holiday outfit and accessories,
 * bounded by [startMillis] (inclusive) and [endMillis] (exclusive).
 */
data class HolidayOutfitResolution(
    val outfit: FestivalOutfit,
    val source: HolidayDetectionSource,
    val holidayTitle: String,
    val calendarName: String? = null,
    val accessoriesSummary: String = outfit.outfitLabel,
    /** Inclusive start timestamp (ms) when this holiday outfit period begins. */
    val startMillis: Long = 0L,
    /** Exclusive end timestamp (ms) when this holiday outfit period ends and reverts to default. */
    val endMillis: Long = Long.MAX_VALUE
) {
    /** True only while [timeMillis] is strictly within `[startMillis, endMillis)`. */
    fun isActiveAt(timeMillis: Long): Boolean = timeMillis in startMillis until endMillis

    /** True immediately once [timeMillis] reaches or passes [endMillis]. */
    fun hasExpiredAt(timeMillis: Long): Boolean = timeMillis >= endMillis
}

