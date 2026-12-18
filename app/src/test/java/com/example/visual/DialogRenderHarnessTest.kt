package com.example.visual

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.example.ui.ChallengeDialog
import com.example.ui.CrashDialog
import com.example.ui.MeetingAlertsDialog
import com.example.ui.components.AddDockNoteDialog
import com.example.ui.theme.MyApplicationTheme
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
 * Renders the restyled pop-ups. Dialogs live in their own window, so every window root is
 * drawn on top of the activity. Output: app/build/screenshots/dialogs/<name>.png
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w400dp-h860dp-port-xhdpi")
class DialogRenderHarnessTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun shoot(name: String, dialog: @Composable () -> Unit) {
        rule.setContent {
            MyApplicationTheme {
                Box(Modifier.fillMaxSize().background(Color(0xFF101012))) { dialog() }
            }
        }
        rule.mainClock.advanceTimeBy(800)
        rule.waitForIdle()
        val roots = windowRoots()
        assertTrue("dialog window not found", roots.size >= 2)
        val base = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(base.width, base.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread {
            val c = Canvas(bmp)
            roots.forEach { v ->
                val loc = IntArray(2).also { v.getLocationOnScreen(it) }
                if (v !== base) c.drawARGB(110, 0, 0, 0) // dim like the system scrim
                c.save()
                c.translate(loc[0].toFloat(), loc[1].toFloat())
                v.draw(c)
                c.restore()
            }
        }
        val out = File("build/screenshots/dialogs").apply { mkdirs() }
        FileOutputStream(File(out, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Suppress("UNCHECKED_CAST")
    private fun windowRoots(): List<View> {
        val wmg = Class.forName("android.view.WindowManagerGlobal")
        val inst = wmg.getMethod("getInstance").invoke(null)
        val f = wmg.getDeclaredField("mViews").apply { isAccessible = true }
        return (f.get(inst) as List<View>).toList()
    }

    @Test fun crash() = shoot("crash") {
        CrashDialog(report = "java.lang.IllegalStateException: boom\n at com.example.Foo\n at com.example.Bar", onShare = {}, onDismiss = {})
    }

    @Test fun challenge() = shoot("challenge") {
        ChallengeDialog(question = "17 + 25", onSubmit = { false }, onSnooze = {})
    }

    @Test fun meetingAlerts() = shoot("meeting_alerts") {
        MeetingAlertsDialog(enabled = true, leadMinutes = 5, hideTitles = false, onSave = { _, _, _ -> }, onDismiss = {})
    }

    @Test fun addNote() = shoot("add_note") {
        AddDockNoteDialog(onDismiss = {}, onConfirm = { _, _, _, _ -> })
    }
}
