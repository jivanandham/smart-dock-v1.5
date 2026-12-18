package com.example.settings

import com.example.data.preferences.AccentTheme
import com.example.data.preferences.ClockFace
import com.example.ui.components.ios.iosFrom12h
import com.example.ui.components.ios.iosHourLabels
import com.example.ui.components.ios.iosTo12h
import com.example.ui.components.ios.rubberBand
import com.example.ui.components.settings.SettingsNavStack
import com.example.ui.components.settings.SettingsPage
import com.example.ui.components.settings.SettingsSearchIndex
import com.example.ui.components.settings.describeRepeatMask
import com.example.ui.components.settings.formatSettingsTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsNavStackTest {
    @Test fun pushAndPop() {
        val s = SettingsNavStack().push(SettingsPage.WEATHER).push(SettingsPage.WEATHER_CITY)
        assertEquals(SettingsPage.WEATHER_CITY, s.current)
        assertEquals("Weather", s.backLabel)
        assertEquals(SettingsPage.WEATHER, s.pop().current)
        assertEquals(SettingsPage.ROOT, s.pop().pop().current)
        assertFalse(s.pop().pop().canPop)
        assertEquals(s.pop().pop(), s.pop().pop().pop())
    }

    @Test fun pushingCurrentPageIsNoOp() {
        val s = SettingsNavStack().push(SettingsPage.GENERAL)
        assertEquals(s, s.push(SettingsPage.GENERAL))
    }

    @Test fun openDirectBuildsParentChain() {
        val s = SettingsNavStack().push(SettingsPage.ALARMS).openDirect(SettingsPage.WEATHER_CITY)
        assertEquals(listOf(SettingsPage.ROOT, SettingsPage.WEATHER, SettingsPage.WEATHER_CITY), s.pages)
        assertEquals(listOf(SettingsPage.ROOT), SettingsNavStack.startingAt(SettingsPage.ROOT).pages)
    }

    @Test fun legacySectionsMapToPages() {
        assertEquals(SettingsPage.ROOT, SettingsPage.fromLegacySection(0))
        assertEquals(SettingsPage.ASSISTANT, SettingsPage.fromLegacySection(1))
        assertEquals(SettingsPage.CALENDAR, SettingsPage.fromLegacySection(2))
        assertEquals(SettingsPage.NOTES, SettingsPage.fromLegacySection(3))
        assertEquals(SettingsPage.ROOT, SettingsPage.fromLegacySection(99))
    }

    @Test fun everyPageButRootHasParent() {
        SettingsPage.entries.filter { it != SettingsPage.ROOT }.forEach { assertTrue(it.name, it.parent != null) }
    }
}

class SettingsSearchTest {
    @Test fun emptyQueryHasNoResults() {
        assertTrue(SettingsSearchIndex.search("   ").isEmpty())
    }

    @Test fun titlePrefixRanksFirst() {
        val r = SettingsSearchIndex.search("night")
        assertEquals("Night Clock", r.first().title)
        assertTrue(r.any { it.title == "Red Night Light" })
    }

    @Test fun keywordsMatch() {
        assertTrue(SettingsSearchIndex.search("fitbit").any { it.title == "Health Connect" })
        assertTrue(SettingsSearchIndex.search("POCKETPAL").any { it.page == SettingsPage.ASSISTANT })
    }

    @Test fun allWordsMustMatch() {
        assertTrue(SettingsSearchIndex.search("kids bedtime").any { it.title == "Kids Mode" })
        assertTrue(SettingsSearchIndex.search("kids zebra").isEmpty())
    }

    @Test fun everyPageIsSearchable() {
        val pages = SettingsSearchIndex.entries.map { it.page }.toSet()
        SettingsPage.entries.filter { it != SettingsPage.ROOT && it != SettingsPage.WEATHER_CITY }
            .forEach { assertTrue("${it.name} not searchable", it in pages) }
    }
}

class SettingsFormattingTest {
    @Test fun times() {
        assertEquals("22:05", formatSettingsTime(22, 5, true))
        assertEquals("10:05 PM", formatSettingsTime(22, 5, false))
        assertEquals("12:00 AM", formatSettingsTime(0, 0, false))
        assertEquals("12:30 PM", formatSettingsTime(12, 30, false))
    }

    @Test fun repeatMasks() {
        assertEquals("Once", describeRepeatMask(0))
        assertEquals("Every day", describeRepeatMask(127))
        assertEquals("Weekdays", describeRepeatMask(0x1F))
        assertEquals("Weekends", describeRepeatMask(0x60))
        assertEquals("Mon Wed", describeRepeatMask(0b101))
    }

    @Test fun twelveHourRoundTrip() {
        for (h in 0..23) {
            val (idx, pm) = iosTo12h(h)
            assertEquals(h, iosFrom12h(idx, pm))
        }
        assertEquals("12", iosHourLabels(false)[0])
        assertEquals(24, iosHourLabels(true).size)
    }

    @Test fun rubberBandIsBoundedAndSymmetric() {
        assertEquals(0f, rubberBand(0f, 100f), 0f)
        assertTrue(rubberBand(10_000f, 100f) < 100f)
        assertEquals(-rubberBand(40f, 100f), rubberBand(-40f, 100f), 1e-4f)
    }
}

class AccentThemeTest {
    @Test fun legacyKeysMigrate() {
        assertEquals("CORAL", AccentTheme.normalize("VALORANT"))
        assertEquals("SKY", AccentTheme.normalize("jett"))
        assertEquals("GOLD", AccentTheme.normalize("KILLJOY"))
        assertEquals("VIOLET", AccentTheme.normalize(" OMEN "))
        assertTrue(AccentTheme.isLegacy("OMEN"))
        assertFalse(AccentTheme.isLegacy("VIOLET"))
    }

    @Test fun currentAndUnknownKeys() {
        assertEquals("SKY", AccentTheme.normalize("SKY"))
        assertEquals("CORAL", AccentTheme.normalize(null))
        assertEquals("CORAL", AccentTheme.normalize("NEON"))
    }

    @Test fun clockFaceKeepsStoredKeys() {
        assertEquals(ClockFace.STANDARD, ClockFace.fromKey("NANO"))
        assertEquals("NANO", ClockFace.STANDARD.key)
        assertEquals(ClockFace.FLIP, ClockFace.fromKey("flip"))
        assertEquals(ClockFace.STANDARD, ClockFace.fromKey(null))
    }
}
