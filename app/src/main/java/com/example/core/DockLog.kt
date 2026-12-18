package com.example.core

import android.util.Log
import java.util.concurrent.ConcurrentLinkedDeque

/**
 * Structured logging: `DockLog.w("weather", "fetch failed", e, "city" to name)` writes
 * `weather: fetch failed city=Poitiers` to Logcat under the tag `Dock/weather`, and keeps the
 * last [RING_SIZE] lines in memory so crash reports can include what happened just before.
 */
object DockLog {
    const val RING_SIZE = 200
    private val ring = ConcurrentLinkedDeque<String>()

    /** Switched off in unit tests, where android.util.Log is a stub. */
    @Volatile var logcatEnabled: Boolean = true

    fun d(area: String, message: String, vararg fields: Pair<String, Any?>) = write(Log.DEBUG, area, message, null, fields)
    fun i(area: String, message: String, vararg fields: Pair<String, Any?>) = write(Log.INFO, area, message, null, fields)
    fun w(area: String, message: String, error: Throwable? = null, vararg fields: Pair<String, Any?>) =
        write(Log.WARN, area, message, error, fields)
    fun e(area: String, message: String, error: Throwable? = null, vararg fields: Pair<String, Any?>) =
        write(Log.ERROR, area, message, error, fields)

    /** Recent log lines, oldest first. */
    fun recent(): List<String> = ring.toList()

    internal fun clear() = ring.clear()

    fun format(area: String, message: String, error: Throwable?, fields: Array<out Pair<String, Any?>>): String {
        val sb = StringBuilder(area).append(": ").append(message)
        fields.forEach { (k, v) -> sb.append(' ').append(k).append('=').append(v) }
        if (error != null) sb.append(" error=").append(error.javaClass.simpleName).append(": ").append(error.message)
        return sb.toString()
    }

    private fun write(priority: Int, area: String, message: String, error: Throwable?, fields: Array<out Pair<String, Any?>>) {
        val line = format(area, message, error, fields)
        val level = when (priority) { Log.ERROR -> "E"; Log.WARN -> "W"; Log.INFO -> "I"; else -> "D" }
        ring.addLast("${System.currentTimeMillis()} $level $line")
        while (ring.size > RING_SIZE) ring.pollFirst()
        if (!logcatEnabled) return
        try {
            val tag = "Dock/$area"
            when (priority) {
                Log.ERROR -> Log.e(tag, line, error)
                Log.WARN -> Log.w(tag, line, error)
                Log.INFO -> Log.i(tag, line)
                else -> Log.d(tag, line)
            }
        } catch (_: RuntimeException) {
            logcatEnabled = false // android.util.Log not mocked (plain JVM tests)
        }
    }
}
