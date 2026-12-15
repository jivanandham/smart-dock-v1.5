package com.example.data.health

enum class HeartRateConnectionStatus {
    CHECKING,
    UNAVAILABLE,
    UPDATE_REQUIRED,
    PERMISSION_REQUIRED,
    CONNECTED_EMPTY,
    CONNECTED,
    ERROR
}

enum class HeartRateZone(val label: String) {
    RESTING("Resting"),
    LIGHT("Light"),
    FAT_BURN("Fat Burn"),
    CARDIO("Cardio"),
    PEAK("Peak")
}

data class HeartRateSamplePoint(
    val timestampMillis: Long,
    val bpm: Int
)

data class FitbitBpmUiState(
    val status: HeartRateConnectionStatus = HeartRateConnectionStatus.CHECKING,
    val latestBpm: Int? = null,
    val latestSampleTimeMillis: Long? = null,
    val restingBpm: Int? = null,
    val minBpmToday: Int? = null,
    val maxBpmToday: Int? = null,
    val avgBpmToday: Int? = null,
    val intradayPoints: List<HeartRateSamplePoint> = emptyList(),
    val sourceLabel: String? = null,
    val isTodayData: Boolean = true,
    val hasFitbitInstalled: Boolean = false,
    val diagnosticsHint: String? = null,
    val isRefreshing: Boolean = false,
    val lastRefreshedMillis: Long? = null,
    val errorMessage: String? = null
) {
    val zone: HeartRateZone?
        get() = (latestBpm ?: avgBpmToday)?.let { HeartRateAnalytics.classifyZone(it, restingBpm) }

    val hasAnyBpmReading: Boolean
        get() = latestBpm != null || restingBpm != null || avgBpmToday != null || minBpmToday != null || maxBpmToday != null
}

object HeartRateAnalytics {

    fun classifyZone(bpm: Int, restingBpm: Int? = null): HeartRateZone {
        val restingUpper = if (restingBpm != null && restingBpm in 35..110) {
            (restingBpm + 8).coerceAtLeast(65)
        } else {
            65
        }
        return when {
            bpm <= restingUpper -> HeartRateZone.RESTING
            bpm < 95 -> HeartRateZone.LIGHT
            bpm < 120 -> HeartRateZone.FAT_BURN
            bpm < 145 -> HeartRateZone.CARDIO
            else -> HeartRateZone.PEAK
        }
    }

    /**
     * Reduces dense Fitbit intraday samples into a clean chronological series
     * suitable for Sparkline rendering without losing daily contour.
     */
    fun downsampleIntradayPoints(
        points: List<HeartRateSamplePoint>,
        maxPoints: Int = 36
    ): List<HeartRateSamplePoint> {
        if (points.isEmpty() || maxPoints <= 0) return emptyList()
        val sorted = points.sortedBy { it.timestampMillis }
        if (sorted.size <= maxPoints) return sorted
        if (maxPoints == 1) return listOf(sorted.last())

        val result = ArrayList<HeartRateSamplePoint>(maxPoints)
        val bucketSize = sorted.size.toFloat() / maxPoints.toFloat()
        for (i in 0 until maxPoints) {
            val startIdx = (i * bucketSize).toInt().coerceIn(0, sorted.lastIndex)
            val endIdx = (((i + 1) * bucketSize).toInt() - 1).coerceIn(startIdx, sorted.lastIndex)
            when (i) {
                0 -> result.add(sorted.first())
                maxPoints - 1 -> result.add(sorted.last())
                else -> {
                    val slice = sorted.subList(startIdx, endIdx + 1)
                    val avgBpm = slice.map { it.bpm }.average().toInt().coerceIn(25, 240)
                    val midTs = slice[slice.size / 2].timestampMillis
                    result.add(HeartRateSamplePoint(timestampMillis = midTs, bpm = avgBpm))
                }
            }
        }
        return result
    }

    fun friendlySourceName(packageName: String?): String? {
        if (packageName.isNullOrBlank()) return null
        val lower = packageName.lowercase()
        return when {
            "fitbit" in lower -> "Fitbit"
            lower == "com.google.android.apps.fitness" || "fitness" in lower -> "Google Fit"
            "wear" in lower || "pixel" in lower -> "Wear OS"
            "shealth" in lower || "samsung" in lower -> "Samsung Health"
            "garmin" in lower -> "Garmin"
            else -> "Health Connect"
        }
    }

    /**
     * Converts live BPM into a calm, clamped animation cycle duration (in ms) for UI heart pulsing.
     */
    fun pulsePeriodMs(bpm: Int?): Int {
        if (bpm == null || bpm <= 0) return 1100
        return (60_000f / bpm.coerceIn(45, 160)).toInt().coerceIn(500, 1300)
    }

    fun formatRelativeSampleAge(sampleMillis: Long, nowMillis: Long): String {
        val diff = (nowMillis - sampleMillis).coerceAtLeast(0L)
        return when {
            diff < 60_000L -> "Just now"
            diff < 3_600_000L -> "${diff / 60_000L}m ago"
            diff < 86_400_000L -> "${diff / 3_600_000L}h ago"
            else -> "${diff / 86_400_000L}d ago"
        }
    }
}
