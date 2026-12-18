package com.example.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.DockPreferencesRepository
import com.example.data.preferences.DockSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val repo = DockPreferencesRepository(context)
    private lateinit var vm: SettingsViewModel

    // viewModelScope runs on Main; an unconfined test dispatcher starts each launch right away
    // instead of waiting on Robolectric's paused main looper.
    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        vm = SettingsViewModel(repo)
    }

    @After fun tearDown() = Dispatchers.resetMain()

    private fun awaitSettings(predicate: (DockSettings) -> Boolean): DockSettings = runBlocking {
        withTimeout(5_000) {
            var s = repo.settingsFlow.first()
            while (!predicate(s)) {
                kotlinx.coroutines.delay(10)
                s = repo.settingsFlow.first()
            }
            s
        }
    }

    @Test fun rapidTogglesAllLand() {
        val start = runBlocking { repo.settingsFlow.first().hapticsEnabled }
        repeat(3) { vm.toggleHaptics() }
        // An odd number of toggles must flip the value; a lost write would leave it unchanged
        // or let a later toggle read stale state.
        assertEquals(!start, awaitSettings { it.hapticsEnabled != start }.hapticsEnabled)
        Thread.sleep(300) // let any straggling write land, then check it did not flip back
        assertEquals(!start, runBlocking { repo.settingsFlow.first().hapticsEnabled })
    }

    @Test fun cycleClockStyleWalksEveryFace() {
        val seen = mutableListOf<String>()
        repeat(4) {
            val before = runBlocking { repo.settingsFlow.first().clockStyle }
            vm.cycleClockStyle()
            seen += awaitSettings { it.clockStyle != before }.clockStyle
        }
        assertEquals(setOf("NANO", "FLIP", "MATRIX", "CHRONO"), seen.toSet())
    }

    @Test fun cycleThemeModeWrapsAround() {
        val modes = listOf("AUTO_SOLAR", "LIGHT", "DARK")
        val start = runBlocking { repo.settingsFlow.first().themeMode.uppercase() }
        val expected = modes[(modes.indexOf(start).coerceAtLeast(0) + 1) % modes.size]
        vm.cycleThemeMode()
        assertEquals(expected, awaitSettings { it.themeMode.uppercase() == expected }.themeMode.uppercase())
    }
}
