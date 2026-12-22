package com.example.visual

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.example.data.weather.WeatherStationData
import com.example.ui.components.AiToyActivity
import com.example.ui.components.CinematicSkyBackdrop
import com.example.ui.components.InteractiveAiToyTopStage
import com.example.ui.components.rememberWeatherScene
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/** Renders the stage in every kind of weather. Output: app/build/screenshots/sky/<name>.png */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w800dp-h400dp-land-xhdpi")
class WeatherSkyRenderHarnessTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun weather(code: Int, wind: Double = 14.0) = WeatherStationData(
        cityName = "Poitiers", countryCode = "FR", timeZoneId = "UTC", temperatureC = 12.0, highC = 15.0, lowC = 6.0,
        humidityPercent = 70, windKmh = wind, conditionLabel = "", weatherCode = code,
        sunriseMinuteOfDay = 8 * 60, sunsetMinuteOfDay = 18 * 60
    )

    @Test
    fun rendersLightning() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            Box(Modifier.width(760.dp).height(300.dp)) {
                // Reduced motion keeps the clock still, so the flash set below stays put.
                val scene = rememberWeatherScene(weather(95, 40.0), 1_770_681_600_000L + 21 * 3_600_000L, lowPower = false, reducedMotion = true)
                scene.boltSeed = 7
                scene.boltX = 0.62f
                CinematicSkyBackdrop(scene, Modifier.width(760.dp).height(300.dp))
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    kotlinx.coroutines.delay(100)
                    scene.flash = 1f
                }
            }
        }
        repeat(12) {
            rule.mainClock.advanceTimeBy(300)
            Thread.sleep(60)
        }
        val v = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { v.draw(android.graphics.Canvas(bmp)) }
        File("build/screenshots/sky").mkdirs()
        FileOutputStream(File("build/screenshots/sky/lightning.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun rendersEveryActivity() {
        rule.mainClock.autoAdvance = false
        var activity by mutableStateOf(AiToyActivity.WORKING)
        rule.setContent {
            Box(Modifier.width(760.dp).height(300.dp).background(Color.Black)) {
                InteractiveAiToyTopStage(
                    currentTimeMillis = 1_770_681_600_000L + 11 * 3_600_000L, schedule = emptyList(), isAgentThinking = false,
                    manualActivity = activity, onSelectManualActivity = {}, onQuickAddCalendarStatus = {},
                    fillAvailableHeight = true, currentWeather = weather(2)
                )
            }
        }
        val out = File("build/screenshots/activity").apply { mkdirs() }
        for (a in AiToyActivity.entries) {
            activity = a
            repeat(14) {
                rule.mainClock.advanceTimeBy(400)
                Thread.sleep(50)
            }
            rule.waitForIdle()
            val v = rule.activity.window.decorView
            val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            rule.runOnUiThread { v.draw(android.graphics.Canvas(bmp)) }
            FileOutputStream(File(out, "${a.name.lowercase()}.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test
    fun rendersEveryWeather() {
        rule.mainClock.autoAdvance = false
        val midnight = 1_770_681_600_000L // 10 February 2026 00:00 UTC
        fun at(hour: Double) = midnight + (hour * 3_600_000L).toLong()
        var weather by mutableStateOf(weather(0))
        var now by mutableStateOf(at(11.0))
        var activity by mutableStateOf(AiToyActivity.ROAMING)
        rule.setContent {
            Box(Modifier.width(760.dp).height(300.dp).background(Color.Black)) {
                InteractiveAiToyTopStage(
                    currentTimeMillis = now, schedule = emptyList(), isAgentThinking = false,
                    manualActivity = activity, onSelectManualActivity = {}, onQuickAddCalendarStatus = {},
                    fillAvailableHeight = true, currentWeather = weather
                )
            }
        }
        val out = File("build/screenshots/sky").apply { mkdirs() }
        val shots = listOf(
            Triple("clear_day", weather(0), at(10.5)) to AiToyActivity.ROAMING,
            Triple("partly_day", weather(2), at(14.5)) to AiToyActivity.PANDORA_TIMER,
            Triple("sunset", weather(1), at(17.6)) to AiToyActivity.ROAMING,
            Triple("overcast", weather(3), at(13.0)) to AiToyActivity.WORKING,
            Triple("fog", weather(45, 4.0), at(9.0)) to AiToyActivity.ROAMING,
            Triple("rain", weather(63, 26.0), at(15.0)) to AiToyActivity.ROAMING,
            Triple("storm", weather(95, 40.0), at(20.0)) to AiToyActivity.ROAMING,
            Triple("snow", weather(73, 10.0), at(12.0)) to AiToyActivity.PANDORA_TIMER,
            Triple("clear_night", weather(0), at(22.0)) to AiToyActivity.SLEEPING
        )
        for ((shot, act) in shots) {
            weather = shot.second
            now = shot.third
            activity = act
            // Textures and photos decode on real background threads; animation runs on the test clock.
            repeat(12) {
                rule.mainClock.advanceTimeBy(700)
                Thread.sleep(60)
            }
            rule.waitForIdle()
            val v = rule.activity.window.decorView
            val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            rule.runOnUiThread { v.draw(android.graphics.Canvas(bmp)) }
            FileOutputStream(File(out, "${shot.first}.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val sky = bmp.getPixel(300, 40)
            assertTrue("${shot.first} sky is drawn", android.graphics.Color.alpha(sky) == 255 && sky != android.graphics.Color.BLACK)
        }
    }
}
