package com.example.visual

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.example.ui.components.NightAodClock
import com.example.ui.components.aodPixelShift
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Night time-only always-on display: pure black, only the digits white, everything else dim.
 * Output: app/build/screenshots/night/<name>.png
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w900dp-h420dp-land-xhdpi")
class NightAodRenderTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun render(name: String, amPm: String?): Bitmap {
        rule.setContent {
            NightAodClock(
                hour = if (amPm == null) "23" else "11",
                minute = "48",
                amPm = amPm,
                dateText = "Friday, December 18",
                currentTimeMillis = 0L
            )
        }
        rule.waitForIdle()
        val v = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { v.draw(android.graphics.Canvas(bmp)) }
        val out = File("build/screenshots/night").apply { mkdirs() }
        FileOutputStream(File(out, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return bmp
    }

    private fun assertAod(bmp: Bitmap) {
        var white = 0
        var black = 0
        for (y in 0 until bmp.height step 2) for (x in 0 until bmp.width step 2) {
            val c = bmp.getPixel(x, y)
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            // No colour anywhere: every pixel is a neutral grey between black and white.
            assertTrue("coloured pixel at $x,$y", maxOf(r, g, b) - minOf(r, g, b) <= 8)
            if (r == 0 && g == 0 && b == 0) black++
            if (r >= 240) white++
        }
        val total = (bmp.width / 2) * (bmp.height / 2)
        assertTrue("background should be pure black", black > total * 0.6)
        assertTrue("digits should be white", white > total * 0.01)
        assertEquals("corner must be #000000", 0xFF000000.toInt(), bmp.getPixel(2, 2))
    }

    @Test fun landscape12h() = assertAod(render("land_aod_12h", "PM"))

    @Test fun landscape24h() = assertAod(render("land_aod_24h", null))

    @Test @Config(qualifiers = "w400dp-h860dp-port-xhdpi")
    fun portrait12h() = assertAod(render("port_aod_12h", "PM"))

    @Test fun pixelShiftStaysSmallAndMovesEachMinute() {
        val shifts = (0 until 9).map { aodPixelShift(it * 60_000L) }
        assertEquals(9, shifts.toSet().size)
        shifts.forEach { (x, y) -> assertTrue(kotlin.math.abs(x) <= 6f && kotlin.math.abs(y) <= 6f) }
        assertEquals(aodPixelShift(0L), aodPixelShift(59_999L))
    }
}
