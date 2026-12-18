package com.example.visual

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.example.ui.components.AiToyActivity
import com.example.ui.components.companionTransitionBeat
import com.example.ui.components.drawOrangeCatCompanion
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Visual harness for the companion. Renders every activity at fixed times with a fixed
 * clock, so changes to the cat can be reviewed frame by frame.
 *
 * Output (not compared against goldens; for review):
 *   app/build/screenshots/cat/sheet_<activity>.png   six moments side by side
 *   app/build/screenshots/cat/clip_<activity>/f###.png  2 s at 30 fps (only with -DcatClips=true)
 *
 * The test also checks that every frame actually draws something, which catches
 * crashes and invisible-cat regressions.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class CompanionRenderHarnessTest {

    private val w = 560
    private val h = 300
    private val outDir = File("build/screenshots/cat").apply { mkdirs() }

    private fun render(activity: AiToyActivity, timeSec: Float, walkBlend: Float = 0f): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp.asImageBitmap())
        CanvasDrawScope().draw(Density(2f), LayoutDirection.Ltr, canvas, Size(w.toFloat(), h.toFloat())) {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF1A1D24), Color(0xFF0B0C10))))
            val u = minOf(h / 78f, w / 140f)
            val floorY = h - 6f * u
            val walking = activity == AiToyActivity.ROAMING
            drawOrangeCatCompanion(
                activity = activity,
                roamX = w / 2f,
                stageCenterX = w / 2f,
                floorY = floorY,
                u = u,
                facing = 1f,
                walkDistancePx = if (walking) timeSec * 60f * u else 0f,
                walkBlend = if (walking) 1f else walkBlend,
                timeSec = timeSec,
                blink = 0f,
                gazeX = 0.2f,
                gazeY = 0f,
                hopOffsetPx = 0f,
                squashX = 1f,
                squashY = 1f,
                tiltDeg = 0f,
                accent = activity.accentColor,
                sandProgress = (timeSec / 2.8f) % 1f
            )
        }
        return bmp
    }

    private fun Bitmap.save(f: File) = FileOutputStream(f).use { compress(Bitmap.CompressFormat.PNG, 100, it) }

    private fun Bitmap.hasCatPixels(): Boolean {
        // Count pixels that differ clearly from the dark backdrop.
        var n = 0
        for (y in 0 until height step 4) for (x in 0 until width step 4) {
            val p = getPixel(x, y)
            val l = ((p shr 16) and 0xFF) + ((p shr 8) and 0xFF) + (p and 0xFF)
            if (l > 160) n++
        }
        return n > 50
    }

    @Test
    fun renderContactSheets() {
        val times = listOf(0f, 0.35f, 0.7f, 1.1f, 1.6f, 2.4f)
        for (activity in AiToyActivity.entries) {
            val sheet = Bitmap.createBitmap(w * 3, h * 2, Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(sheet)
            times.forEachIndexed { i, t ->
                val frame = render(activity, t)
                assertTrue("$activity at $t drew nothing", frame.hasCatPixels())
                c.drawBitmap(frame, (i % 3) * w.toFloat(), (i / 3) * h.toFloat(), null)
            }
            sheet.save(File(outDir, "sheet_${activity.name.lowercase()}.png"))
        }
    }

    /** Roaming at the left edge -> curl up to sleep at the centre, the way the stage plays it. */
    @Test
    fun renderTransitionClip() {
        if (System.getProperty("catClips") != "true") return
        val dir = File(outDir, "clip_transition").apply { mkdirs() }
        val frames = 75 // 2.5 s: 0.4 s hold, 1.7 s transition, 0.4 s hold
        for (f in 0 until frames) {
            val time = f / 30f
            val p = ((time - 0.4f) / 1.7f).coerceIn(0f, 1f)
            val fromX = w * 0.25f
            val toX = w / 2f
            val beat = companionTransitionBeat(p, fromX, toX, outgoingIsStanding = true, incomingIsStanding = false)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            CanvasDrawScope().draw(Density(2f), LayoutDirection.Ltr, Canvas(bmp.asImageBitmap()), Size(w.toFloat(), h.toFloat())) {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF1A1D24), Color(0xFF0B0C10))))
                val u = minOf(h / 78f, w / 140f)
                val floorY = h - 6f * u
                fun cat(activity: AiToyActivity, x: Float, a: Float, facing: Float, blend: Float, walked: Float, settle: Float = 0f, crouch: Float = 0f) =
                    drawOrangeCatCompanion(
                        activity = activity, roamX = x, stageCenterX = w / 2f, floorY = floorY, u = u,
                        facing = facing, walkDistancePx = walked, walkBlend = blend, timeSec = time,
                        blink = 0f, gazeX = facing * 0.6f, gazeY = 0f, hopOffsetPx = 0f,
                        squashX = 1f + 0.06f * settle + 0.08f * crouch, squashY = 1f - 0.06f * settle - 0.32f * crouch, tiltDeg = 0f,
                        accent = AiToyActivity.SLEEPING.accentColor, sandProgress = 0f, alpha = a
                    )
                if (beat.standingAlpha > 0.01f) {
                    cat(AiToyActivity.ROAMING, beat.standingX, beat.standingAlpha, beat.facing, beat.walkBlend, beat.walkedPx, crouch = beat.crouch)
                }
                if (beat.incomingAlpha > 0.01f) {
                    cat(AiToyActivity.SLEEPING, toX, beat.incomingAlpha, 1f, 0f, 0f, beat.settle)
                }
            }
            bmp.save(File(dir, "f%03d.png".format(f)))
        }
    }

    /** Rough CPU cost of drawing one companion frame (software canvas; a phone GPU is faster). */
    @Test
    fun reportFrameCost() {
        for (a in listOf(AiToyActivity.ROAMING, AiToyActivity.WORKING, AiToyActivity.ALARM)) {
            repeat(20) { render(a, it / 30f) } // warm-up
            val n = 120
            val start = System.nanoTime()
            for (i in 0 until n) render(a, i / 30f)
            val ms = (System.nanoTime() - start) / 1e6 / n
            println("frame-cost ${a.name}: %.2f ms".format(ms))
        }
    }

    @Test
    fun renderClips() {
        if (System.getProperty("catClips") != "true") return
        val only = System.getProperty("catClipActivities")?.split(',')?.map { it.trim().uppercase() }
        for (activity in AiToyActivity.entries) {
            if (only != null && activity.name !in only) continue
            val dir = File(outDir, "clip_${activity.name.lowercase()}").apply { mkdirs() }
            for (f in 0 until 60) {
                render(activity, f / 30f).save(File(dir, "f%03d.png".format(f)))
            }
        }
    }
}
