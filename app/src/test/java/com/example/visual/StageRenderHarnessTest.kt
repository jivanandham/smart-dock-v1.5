package com.example.visual

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.example.ui.components.AiToyActivity
import com.example.ui.components.InteractiveAiToyTopStage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Renders the whole companion stage (camera, lighting, cat) for review, one image per
 * activity after the camera has settled into that activity's shot.
 * Output: app/build/screenshots/stage/<activity>.png
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w800dp-h400dp-land-xhdpi")
class StageRenderHarnessTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun renderStageShots() {
        rule.mainClock.autoAdvance = false
        val activity = mutableStateOf(AiToyActivity.ROAMING)
        rule.setContent {
            Box(Modifier.width(760.dp).height(300.dp).background(Color.Black)) {
                InteractiveAiToyTopStage(
                    currentTimeMillis = 1_766_000_000_000L,
                    schedule = emptyList(),
                    isAgentThinking = false,
                    manualActivity = activity.value,
                    onSelectManualActivity = {},
                    onQuickAddCalendarStatus = {},
                    fillAvailableHeight = true
                )
            }
        }
        val out = File("build/screenshots/stage").apply { mkdirs() }
        for (a in listOf(AiToyActivity.ROAMING, AiToyActivity.WORKING, AiToyActivity.SLEEPING, AiToyActivity.ALARM)) {
            activity.value = a
            rule.mainClock.advanceTimeBy(6000) // transition + camera dolly settle
            rule.waitForIdle()
            val v = rule.activity.window.decorView
            val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            rule.runOnUiThread { v.draw(android.graphics.Canvas(bmp)) }
            FileOutputStream(File(out, "${a.name.lowercase()}.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
