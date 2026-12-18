package com.example.data.hardware

import com.example.core.DockLog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

data class BatteryTelemetry(
    val levelPercent: Int = 100,
    val isCharging: Boolean = false,
    val isDockedState: Boolean = false,
    val powerSource: String = "Discharging",
    val voltageMv: Int = 4100,
    val temperatureCelsius: Float = 28.5f,
    val currentMa: Int = 0,
    /** Estimated minutes until 100% full (when [isCharging]) or until 0% empty (when discharging). */
    val estimatedMinutesRemaining: Int = -1,
    val isEstimateToFull: Boolean = isCharging
) {
    /**
     * Resolved minutes until full (when charging) or empty (when on battery).
     * Falls back to physics-based estimation when [estimatedMinutesRemaining] is not explicitly set.
     */
    val resolvedEstimatedMinutes: Int
        get() = if (estimatedMinutesRemaining >= 0) {
            estimatedMinutesRemaining
        } else {
            BatteryTelemetryMonitor.estimateMinutesUntilFullOrEmpty(
                levelPercent = levelPercent,
                isCharging = isCharging,
                powerSource = powerSource,
                currentMa = currentMa,
                voltageMv = voltageMv
            )
        }

    /** Full human-readable status label for the dock telemetry bar (e.g., "~38m UNTIL FULL" or "~6h 15m UNTIL EMPTY"). */
    val etaStatusLabel: String
        get() = when {
            isCharging && levelPercent >= 100 -> "FULL • 100% CHARGED"
            isCharging -> "~${BatteryTelemetryMonitor.formatDurationHoursMinutes(resolvedEstimatedMinutes)} UNTIL FULL"
            levelPercent <= 0 -> "EMPTY • CONNECT DOCK"
            else -> "~${BatteryTelemetryMonitor.formatDurationHoursMinutes(resolvedEstimatedMinutes)} UNTIL EMPTY"
        }

    /** Compact badge text for the companion stage battery pill (e.g., "~38m to full" or "~6h 15m left"). */
    val compactEtaBadge: String
        get() = when {
            isCharging && levelPercent >= 100 -> "FULL"
            isCharging -> "~${BatteryTelemetryMonitor.formatDurationHoursMinutes(resolvedEstimatedMinutes)} to full"
            levelPercent <= 0 -> "0m left"
            else -> "~${BatteryTelemetryMonitor.formatDurationHoursMinutes(resolvedEstimatedMinutes)} left"
        }
}

class BatteryTelemetryMonitor(private val context: Context) {

    fun observeTelemetry(): Flow<BatteryTelemetry> = callbackFlow {
        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager

        fun parseBatteryIntent(intent: Intent?): BatteryTelemetry {
            if (intent == null) return BatteryTelemetry()
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            val percent = (if (level >= 0 && scale > 0) (level * 100) / scale else 100).coerceIn(0, 100)

            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL

            val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
            val powerSource = when (plugged) {
                BatteryManager.BATTERY_PLUGGED_AC -> "AC Fast Dock"
                BatteryManager.BATTERY_PLUGGED_USB -> "USB Hub Dock"
                BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Qi Wireless Stand"
                BatteryManager.BATTERY_PLUGGED_DOCK -> "Pixel Stand Dock"
                else -> if (isCharging) "Power Connected" else "On Battery"
            }

            val voltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 4050)
            val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 290)
            val tempC = tempTenths / 10f

            val rawCurrentUa = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0
            val currentMa = abs(rawCurrentUa / 1000)

            val osChargeTimeRemainingMs = if (isCharging && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                try {
                    batteryManager?.computeChargeTimeRemaining() ?: -1L
                } catch (_: Exception) {
                    -1L
                }
            } else {
                -1L
            }

            val safeVoltage = if (voltage > 0) voltage else 4050
            val etaMinutes = estimateMinutesUntilFullOrEmpty(
                levelPercent = percent,
                isCharging = isCharging,
                powerSource = powerSource,
                currentMa = currentMa,
                voltageMv = safeVoltage,
                osChargeTimeRemainingMs = osChargeTimeRemainingMs
            )

            return BatteryTelemetry(
                levelPercent = percent,
                isCharging = isCharging,
                isDockedState = isCharging || plugged != 0,
                powerSource = powerSource,
                voltageMv = safeVoltage,
                temperatureCelsius = if (tempC in -20f..80f) tempC else 29.0f,
                currentMa = currentMa,
                estimatedMinutesRemaining = etaMinutes,
                isEstimateToFull = isCharging
            )
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                trySend(parseBatteryIntent(intent))
            }
        }

        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val initialIntent = context.registerReceiver(receiver, filter)
        trySend(parseBatteryIntent(initialIntent))

        awaitClose {
            try {
                context.unregisterReceiver(receiver)
            } catch (e: Exception) {
                DockLog.d("battery", "Battery receiver already unregistered", "error" to e.toString())
            }
        }
    }

    companion object {
        private const val DEFAULT_BATTERY_CAPACITY_MAH = 4500

        /**
         * Computes the estimated minutes until full (when [isCharging] is true) or until empty
         * (when discharging). Uses Android's hardware [osChargeTimeRemainingMs] when available,
         * otherwise models Constant-Current / Constant-Voltage (CC/CV) charging taper or active dock drain.
         */
        fun estimateMinutesUntilFullOrEmpty(
            levelPercent: Int,
            isCharging: Boolean,
            powerSource: String = "Discharging",
            currentMa: Int = 0,
            voltageMv: Int = 4100,
            osChargeTimeRemainingMs: Long = -1L,
            batteryCapacityMah: Int = DEFAULT_BATTERY_CAPACITY_MAH
        ): Int {
            val clampedLevel = levelPercent.coerceIn(0, 100)
            val safeCapacity = batteryCapacityMah.coerceAtLeast(1500)

            if (isCharging) {
                if (clampedLevel >= 100) return 0
                if (osChargeTimeRemainingMs > 0L) {
                    return ((osChargeTimeRemainingMs + 59_999L) / 60_000L).toInt().coerceIn(1, 720)
                }
                val nominalCurrentMa = when {
                    currentMa >= 180 -> currentMa.coerceIn(250, 4500)
                    powerSource.contains("AC", ignoreCase = true) -> 2800
                    powerSource.contains("Pixel", ignoreCase = true) -> 2200
                    powerSource.contains("Wireless", ignoreCase = true) ||
                        powerSource.contains("Qi", ignoreCase = true) -> 1500
                    powerSource.contains("USB", ignoreCase = true) -> 1200
                    else -> 2000
                }
                // Li-ion CC phase (0..80%) charges at full rate; CV taper phase (80..100%) takes ~1.65x per %
                val ccPercentRemaining = (80 - clampedLevel).coerceAtLeast(0)
                val cvPercentRemaining = (100 - max(clampedLevel, 80)).coerceAtLeast(0)
                val weightedRemainingPercent = ccPercentRemaining + (cvPercentRemaining * 1.65f)
                val remainingMah = (weightedRemainingPercent / 100f) * safeCapacity
                val hours = remainingMah / nominalCurrentMa.toFloat()
                return (hours * 60f).roundToInt().coerceIn(1, 720)
            } else {
                if (clampedLevel <= 0) return 0
                val drainMa = if (currentMa in 80..2500) currentMa else 540
                val remainingMah = (clampedLevel / 100f) * safeCapacity
                val hours = remainingMah / drainMa.toFloat()
                return (hours * 60f).roundToInt().coerceIn(1, 2880)
            }
        }

        /**
         * Formats total minutes as a compact readable duration string: "0m", "42m", "1h 05m", "6h 40m".
         */
        fun formatDurationHoursMinutes(totalMinutes: Int): String {
            val safe = totalMinutes.coerceAtLeast(0)
            val hours = safe / 60
            val mins = safe % 60
            return when {
                hours <= 0 -> "${mins}m"
                mins == 0 -> "${hours}h 00m"
                else -> "${hours}h ${"%02d".format(mins)}m"
            }
        }
    }
}
