package com.example.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.DockPreferencesRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DockPreferencesUpdateTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val repo = DockPreferencesRepository(context)

    @Test fun updateWritesOnlyChangedFieldsAndReadsBack() = runBlocking {
        val before = repo.settingsFlow.first()
        val after = repo.update { it.copy(hapticsEnabled = !it.hapticsEnabled, clockStyle = "FLIP") }
        assertEquals(!before.hapticsEnabled, after.hapticsEnabled)
        val read = repo.settingsFlow.first()
        assertEquals(after.hapticsEnabled, read.hapticsEnabled)
        assertEquals("FLIP", read.clockStyle)
        assertEquals(before.use24HourFormat, read.use24HourFormat)
    }

    @Test fun concurrentTogglesDoNotLoseWrites() = runBlocking {
        val start = repo.settingsFlow.first().keepScreenAwake
        // 10 toggles in parallel: each reads and writes inside one transaction,
        // so an even count must land back on the start value.
        (1..10).map { async { repo.update { it.copy(keepScreenAwake = !it.keepScreenAwake) } } }.awaitAll()
        assertEquals(start, repo.settingsFlow.first().keepScreenAwake)
    }
}
