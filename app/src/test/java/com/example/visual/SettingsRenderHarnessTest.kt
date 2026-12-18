package com.example.visual

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.example.data.local.DockAlarmEntity
import com.example.data.preferences.DockSettings
import com.example.data.weather.WeatherRepository
import com.example.ui.components.settings.DockSettingsActions
import com.example.ui.components.settings.DockSettingsCoreActions
import com.example.ui.components.settings.IosSettingsScreen
import com.example.ui.components.settings.SettingsPage
import com.example.ui.theme.MyApplicationTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Renders each Settings page for review.
 * Output: app/build/screenshots/settings/<page>.png (phone) and split_<page>.png (wide).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w400dp-h860dp-port-xhdpi")
class SettingsRenderHarnessTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val settings = DockSettings(nightTimeOnlyEnabled = true, kidsModeEnabled = true)
    private val alarms = listOf(
        DockAlarmEntity(id = 1, hour = 6, minute = 45, label = "Gym", repeatDaysMask = 0x1F),
        DockAlarmEntity(id = 2, hour = 9, minute = 0, label = "", isEnabled = false, repeatDaysMask = 0x60)
    )

    private fun render(dir: String, pages: List<SettingsPage>) {
        val page = mutableStateOf(pages.first())
        rule.setContent {
            MyApplicationTheme {
                key(page.value) {
                    Box(Modifier.fillMaxSize()) {
                        IosSettingsScreen(
                            settings = settings,
                            alarms = alarms,
                            calendarPermissionGranted = false,
                            worldCitySearchResults = WeatherRepository.CITY_PRESETS,
                            core = DockSettingsCoreActions(),
                            actions = DockSettingsActions(),
                            onClose = {},
                            initialPage = page.value
                        )
                    }
                }
            }
        }
        val out = File("build/screenshots/settings").apply { mkdirs() }
        for (p in pages) {
            page.value = p
            rule.mainClock.advanceTimeBy(1500)
            rule.waitForIdle()
            val v = rule.activity.window.decorView
            val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            rule.runOnUiThread { v.draw(android.graphics.Canvas(bmp)) }
            FileOutputStream(File(out, "$dir${p.name.lowercase()}.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test
    fun renderPhonePages() {
        render(
            "",
            listOf(
                SettingsPage.ROOT, SettingsPage.GENERAL, SettingsPage.DISPLAY, SettingsPage.NIGHT,
                SettingsPage.WEATHER, SettingsPage.COMPANION, SettingsPage.ALARMS, SettingsPage.PRIVACY,
                SettingsPage.WEATHER_CITY, SettingsPage.ABOUT
            )
        )
    }

    @Test
    @Config(fontScale = 1.6f)
    fun renderLargeText() {
        render("large_text_", listOf(SettingsPage.ROOT, SettingsPage.DISPLAY, SettingsPage.WEATHER, SettingsPage.ALARMS))
    }

    @Test
    @Config(qualifiers = "w900dp-h420dp-land-xhdpi")
    fun renderSplitView() {
        render("split_", listOf(SettingsPage.DISPLAY, SettingsPage.NIGHT))
    }

    @Test
    fun renderTimeWheels() {
        rule.setContent {
            MyApplicationTheme {
                androidx.compose.foundation.layout.Column(
                    Modifier.fillMaxSize().androidx_background()
                ) {
                    com.example.ui.components.ios.IosTimeWheel(7, 30, use24h = false, onTimeChange = { _, _ -> })
                    com.example.ui.components.ios.IosTimeWheel(22, 5, use24h = true, onTimeChange = { _, _ -> })
                }
            }
        }
        rule.mainClock.advanceTimeBy(1000)
        rule.waitForIdle()
        val v = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(v.width, v.height / 2, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { v.draw(android.graphics.Canvas(bmp)) }
        val out = File("build/screenshots/settings").apply { mkdirs() }
        FileOutputStream(File(out, "time_wheels.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}

private fun Modifier.androidx_background() =
    this.then(Modifier.background(androidx.compose.ui.graphics.Color(0xFF1C1C1E)))
