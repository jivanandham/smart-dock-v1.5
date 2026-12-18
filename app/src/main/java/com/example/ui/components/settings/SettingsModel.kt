package com.example.ui.components.settings

/**
 * Pages of the iPhone-style Settings app. [parent] is the page the back button returns to;
 * top-level pages return to [ROOT].
 */
enum class SettingsPage(val title: String, val parent: SettingsPage? = null) {
    ROOT("Settings"),
    GENERAL("General", ROOT),
    DISPLAY("Display & Brightness", ROOT),
    NIGHT("Night Mode", ROOT),
    WEATHER("Weather", ROOT),
    WEATHER_CITY("Location", WEATHER),
    COMPANION("Companion", ROOT),
    WELLNESS("Wellness & Health", ROOT),
    ALARMS("Alarms & Timers", ROOT),
    CALENDAR("Calendar & Accounts", ROOT),
    NOTES("Notes", ROOT),
    ASSISTANT("Assistant", ROOT),
    PRIVACY("Privacy & Security", ROOT),
    ABOUT("About", ROOT);

    companion object {
        /** Maps the legacy tab index of the old control-centre sheet to a page. */
        fun fromLegacySection(section: Int): SettingsPage = when (section) {
            1 -> ASSISTANT
            2 -> CALENDAR
            3 -> NOTES
            else -> ROOT
        }
    }
}

/** Navigation stack of settings pages. Pure so it can be unit tested. */
data class SettingsNavStack(val pages: List<SettingsPage> = listOf(SettingsPage.ROOT)) {
    val current: SettingsPage get() = pages.last()
    val canPop: Boolean get() = pages.size > 1
    val backLabel: String get() = pages.getOrNull(pages.size - 2)?.title ?: "Clock"

    fun push(page: SettingsPage): SettingsNavStack =
        if (page == current) this else SettingsNavStack(pages + page)

    fun pop(): SettingsNavStack = if (canPop) SettingsNavStack(pages.dropLast(1)) else this

    /** Opens [page] directly, building the path through its parents (used by search). */
    fun openDirect(page: SettingsPage): SettingsNavStack {
        val chain = generateSequence(page) { it.parent }.toList().reversed()
        return SettingsNavStack(if (chain.first() == SettingsPage.ROOT) chain else listOf(SettingsPage.ROOT) + chain)
    }

    companion object {
        fun startingAt(page: SettingsPage) = SettingsNavStack().openDirect(page)
    }
}

/** One searchable setting: its label, where it lives, and extra words people might type. */
data class SettingsSearchEntry(
    val title: String,
    val page: SettingsPage,
    val keywords: List<String> = emptyList()
)

object SettingsSearchIndex {
    val entries: List<SettingsSearchEntry> = listOf(
        SettingsSearchEntry("24-Hour Time", SettingsPage.GENERAL, listOf("clock", "military", "format")),
        SettingsSearchEntry("Haptics", SettingsPage.GENERAL, listOf("vibration", "feedback")),
        SettingsSearchEntry("Keep Screen On", SettingsPage.GENERAL, listOf("awake", "lock", "sleep")),
        SettingsSearchEntry("Lock Landscape", SettingsPage.GENERAL, listOf("orientation", "rotate", "portrait")),
        SettingsSearchEntry("Agenda Ticker", SettingsPage.GENERAL, listOf("next event", "calendar", "briefing")),
        SettingsSearchEntry("Power Flow Bar", SettingsPage.GENERAL, listOf("usb", "charging", "watts", "port")),
        SettingsSearchEntry("Return to Companion", SettingsPage.GENERAL, listOf("idle", "home")),
        SettingsSearchEntry("Screensaver", SettingsPage.GENERAL, listOf("daydream", "dream", "screen off")),
        SettingsSearchEntry("Accent Colour", SettingsPage.DISPLAY, listOf("theme", "color", "coral", "sky", "gold", "violet")),
        SettingsSearchEntry("Clock Face", SettingsPage.DISPLAY, listOf("flip", "matrix", "chrono", "style")),
        SettingsSearchEntry("Brightness", SettingsPage.DISPLAY, listOf("dim", "oled", "luminance")),
        SettingsSearchEntry("Adaptive Brightness", SettingsPage.DISPLAY, listOf("light sensor", "auto")),
        SettingsSearchEntry("Dim in the Dark", SettingsPage.DISPLAY, listOf("auto dim", "night")),
        SettingsSearchEntry("Burn-in Protection", SettingsPage.DISPLAY, listOf("oled", "pixel shift")),
        SettingsSearchEntry("Night Clock", SettingsPage.NIGHT, listOf("20 ft", "bedside", "large clock")),
        SettingsSearchEntry("Night Schedule", SettingsPage.NIGHT, listOf("quiet hours", "start", "end", "bedtime")),
        SettingsSearchEntry("Red Night Light", SettingsPage.NIGHT, listOf("red mode", "dark room")),
        SettingsSearchEntry("Kids Mode", SettingsPage.NIGHT, listOf("children", "bedtime", "wake", "ok to wake")),
        SettingsSearchEntry("Primary City", SettingsPage.WEATHER, listOf("location", "weather", "city")),
        SettingsSearchEntry("Secondary City", SettingsPage.WEATHER, listOf("location", "weather", "world clock")),
        SettingsSearchEntry("Sky Animation", SettingsPage.WEATHER, listOf("weather animation", "rain", "snow")),
        SettingsSearchEntry("Cat Companion", SettingsPage.COMPANION, listOf("robot", "pet", "animal")),
        SettingsSearchEntry("Companion Name", SettingsPage.COMPANION, listOf("cat name", "rename")),
        SettingsSearchEntry("Coat", SettingsPage.COMPANION, listOf("fur", "tabby", "black", "cream", "colour")),
        SettingsSearchEntry("Holiday Outfit", SettingsPage.COMPANION, listOf("festival", "costume", "dress up", "hat")),
        SettingsSearchEntry("Companion Sounds", SettingsPage.COMPANION, listOf("meow", "volume", "audio", "mute")),
        SettingsSearchEntry("Pet Twin", SettingsPage.COMPANION, listOf("my pet", "photo")),
        SettingsSearchEntry("Wellness Reminders", SettingsPage.WELLNESS, listOf("water", "stretch", "posture", "nudges")),
        SettingsSearchEntry("Top 3 Priorities", SettingsPage.WELLNESS, listOf("focus", "tasks")),
        SettingsSearchEntry("Health Connect", SettingsPage.WELLNESS, listOf("heart rate", "fitbit", "steps", "sleep")),
        SettingsSearchEntry("Alarms", SettingsPage.ALARMS, listOf("wake", "ring", "add alarm")),
        SettingsSearchEntry("Timers & Focus", SettingsPage.ALARMS, listOf("countdown", "pomodoro", "focus")),
        SettingsSearchEntry("Sunrise Simulation", SettingsPage.ALARMS, listOf("dawn", "wake light")),
        SettingsSearchEntry("Alarm Reliability", SettingsPage.ALARMS, listOf("battery", "doze", "exact alarm")),
        SettingsSearchEntry("Meeting Alerts", SettingsPage.CALENDAR, listOf("reminder", "event", "notification")),
        SettingsSearchEntry("Accounts", SettingsPage.CALENDAR, listOf("gmail", "outlook", "google", "sync")),
        SettingsSearchEntry("Calendar Access", SettingsPage.PRIVACY, listOf("permission", "calendar")),
        SettingsSearchEntry("Hide Meeting Titles", SettingsPage.PRIVACY, listOf("private", "privacy")),
        SettingsSearchEntry("Notes", SettingsPage.NOTES, listOf("sticky", "memo", "pin")),
        SettingsSearchEntry("On-Device Model", SettingsPage.ASSISTANT, listOf("llm", "pocketpal", "llama", "endpoint", "ai")),
        SettingsSearchEntry("Morning Briefing", SettingsPage.ASSISTANT, listOf("speak", "voice", "tts")),
        SettingsSearchEntry("Version", SettingsPage.ABOUT, listOf("about", "build", "device"))
    )

    /**
     * Case-insensitive search. Title-prefix matches rank first, then other title matches,
     * then keyword matches. Every word of the query must match.
     */
    fun search(query: String): List<SettingsSearchEntry> {
        val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        return entries
            .mapNotNull { e ->
                val title = e.title.lowercase()
                val haystack = (listOf(title, e.page.title.lowercase()) + e.keywords).joinToString(" ")
                if (!words.all { haystack.contains(it) }) return@mapNotNull null
                val rank = when {
                    title.startsWith(words.first()) -> 0
                    words.all { title.contains(it) } -> 1
                    else -> 2
                }
                rank to e
            }
            .sortedWith(compareBy({ it.first }, { it.second.title }))
            .map { it.second }
    }
}

/** "22:00" in 24-hour time, "10:00 PM" otherwise. */
fun formatSettingsTime(hour: Int, minute: Int, use24h: Boolean): String =
    if (use24h) {
        "%02d:%02d".format(hour, minute)
    } else {
        val h = if (hour % 12 == 0) 12 else hour % 12
        "%d:%02d %s".format(h, minute, if (hour < 12) "AM" else "PM")
    }

/** Short repeat description for an alarm day mask (bit 0 = Monday … bit 6 = Sunday). */
fun describeRepeatMask(mask: Int): String {
    val m = mask and 0x7F
    return when (m) {
        0 -> "Once"
        0x7F -> "Every day"
        0x1F -> "Weekdays"
        0x60 -> "Weekends"
        else -> listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
            .filterIndexed { i, _ -> (m shr i) and 1 == 1 }
            .joinToString(" ")
    }
}
