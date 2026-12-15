package com.example.data.health

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant
import java.util.Calendar

class HealthConnectHeartRateRepository(
    private val context: Context
) {
    companion object {
        const val HEALTH_CONNECT_PROVIDER_PACKAGE = "com.google.android.apps.healthdata"
        const val FITBIT_PACKAGE = "com.fitbit.FitbitMobile"
        const val GOOGLE_FIT_PACKAGE = "com.google.android.apps.fitness"

        val REQUIRED_PERMISSIONS: Set<String> = setOf(
            HealthPermission.getReadPermission(HeartRateRecord::class),
            HealthPermission.getReadPermission(RestingHeartRateRecord::class)
        )
    }

    fun getSdkStatus(): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return HealthConnectClient.SDK_UNAVAILABLE
        }
        return try {
            HealthConnectClient.getSdkStatus(context, HEALTH_CONNECT_PROVIDER_PACKAGE)
        } catch (_: Throwable) {
            HealthConnectClient.SDK_UNAVAILABLE
        }
    }

    fun isFitbitInstalled(): Boolean {
        return context.packageManager.getLaunchIntentForPackage(FITBIT_PACKAGE) != null
    }

    fun createOpenFitbitOrFitIntent(): Intent? {
        return context.packageManager.getLaunchIntentForPackage(FITBIT_PACKAGE)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: context.packageManager.getLaunchIntentForPackage(GOOGLE_FIT_PACKAGE)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createInstallOrUpdateIntent(): Intent {
        val uriString =
            "market://details?id=$HEALTH_CONNECT_PROVIDER_PACKAGE&url=healthconnect%3A%2F%2Fonboarding"
        return Intent(Intent.ACTION_VIEW).apply {
            setPackage("com.android.vending")
            data = Uri.parse(uriString)
            putExtra("overlay", true)
            putExtra("callerId", context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createWebFallbackPlayStoreIntent(): Intent {
        return Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/apps/details?id=$HEALTH_CONNECT_PROVIDER_PACKAGE")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createHealthConnectSettingsIntent(): Intent {
        return Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    suspend fun loadTodaySnapshot(nowMillis: Long = System.currentTimeMillis()): FitbitBpmUiState {
        val fitbitInstalled = isFitbitInstalled()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return FitbitBpmUiState(
                status = HeartRateConnectionStatus.UNAVAILABLE,
                hasFitbitInstalled = fitbitInstalled,
                lastRefreshedMillis = nowMillis
            )
        }

        val sdkStatus = getSdkStatus()
        if (sdkStatus == HealthConnectClient.SDK_UNAVAILABLE) {
            return FitbitBpmUiState(
                status = HeartRateConnectionStatus.UNAVAILABLE,
                hasFitbitInstalled = fitbitInstalled,
                lastRefreshedMillis = nowMillis
            )
        }
        if (sdkStatus == HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED) {
            return FitbitBpmUiState(
                status = HeartRateConnectionStatus.UPDATE_REQUIRED,
                hasFitbitInstalled = fitbitInstalled,
                lastRefreshedMillis = nowMillis
            )
        }

        return queryHealthConnectApi26(nowMillis, fitbitInstalled)
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private suspend fun queryHealthConnectApi26(
        nowMillis: Long,
        fitbitInstalled: Boolean
    ): FitbitBpmUiState {
        return try {
            val client = HealthConnectClient.getOrCreate(context)
            val granted = client.permissionController.getGrantedPermissions()
            val hrPermission = HealthPermission.getReadPermission(HeartRateRecord::class)
            val rhrPermission = HealthPermission.getReadPermission(RestingHeartRateRecord::class)
            val canReadHeartRate = hrPermission in granted
            val canReadRestingHr = rhrPermission in granted
            if (!canReadHeartRate && !canReadRestingHr) {
                return FitbitBpmUiState(
                    status = HeartRateConnectionStatus.PERMISSION_REQUIRED,
                    hasFitbitInstalled = fitbitInstalled,
                    lastRefreshedMillis = nowMillis
                )
            }

            val startOfDayMillis = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

            val startOfDayInstant = Instant.ofEpochMilli(startOfDayMillis)
            val nowInstant = Instant.ofEpochMilli(nowMillis + 60_000L)
            // Keep safely inside Android 14+ 30-day default read restriction window
            val lookback29dInstant = Instant.ofEpochMilli((nowMillis - 29L * 86_400_000L).coerceAtLeast(0L))

            // 1. Separate deduplicated aggregate queries so one type never blocks the other
            var minToday: Int? = null
            var maxToday: Int? = null
            var avgToday: Int? = null
            if (canReadHeartRate) {
                try {
                    val hrAggregate = client.aggregate(
                        AggregateRequest(
                            metrics = setOf(
                                HeartRateRecord.BPM_MIN,
                                HeartRateRecord.BPM_MAX,
                                HeartRateRecord.BPM_AVG
                            ),
                            timeRangeFilter = TimeRangeFilter.between(startOfDayInstant, nowInstant)
                        )
                    )
                    minToday = hrAggregate[HeartRateRecord.BPM_MIN]?.toInt()
                    maxToday = hrAggregate[HeartRateRecord.BPM_MAX]?.toInt()
                    avgToday = hrAggregate[HeartRateRecord.BPM_AVG]?.toInt()
                } catch (_: Exception) {
                    // Fall back to direct sample computation below
                }
            }

            var restingBpm: Int? = null
            if (canReadRestingHr) {
                try {
                    val rhrAggregate = client.aggregate(
                        AggregateRequest(
                            metrics = setOf(RestingHeartRateRecord.BPM_AVG),
                            timeRangeFilter = TimeRangeFilter.between(startOfDayInstant, nowInstant)
                        )
                    )
                    restingBpm = rhrAggregate[RestingHeartRateRecord.BPM_AVG]?.toInt()
                } catch (_: Exception) {
                    // Fall back to direct resting HR record query below
                }
            }

            // 2. Paginate today's heart rate records using TimeRangeFilter.after to avoid upper-clock-skew truncation
            val todaySamplesWithSource = mutableListOf<Triple<Long, Int, String>>()
            var todayRecordsCount = 0
            if (canReadHeartRate) {
                var pageToken: String? = null
                var pagesRead = 0
                do {
                    val response = client.readRecords(
                        ReadRecordsRequest(
                            recordType = HeartRateRecord::class,
                            timeRangeFilter = TimeRangeFilter.after(startOfDayInstant),
                            ascendingOrder = false,
                            pageSize = 1000,
                            pageToken = pageToken
                        )
                    )
                    todayRecordsCount += response.records.size
                    response.records.forEach { rec ->
                        val pkg = rec.metadata.dataOrigin.packageName
                        rec.samples.forEach { sample ->
                            val sampleTs = sample.time.toEpochMilli()
                            if (sampleTs >= startOfDayMillis) {
                                todaySamplesWithSource.add(
                                    Triple(sampleTs, sample.beatsPerMinute.toInt(), pkg)
                                )
                            }
                        }
                    }
                    pageToken = response.pageToken
                    pagesRead++
                } while (!pageToken.isNullOrEmpty() && pagesRead < 5)

                todaySamplesWithSource.sortBy { it.first }

                if (todaySamplesWithSource.isNotEmpty()) {
                    if (minToday == null) minToday = todaySamplesWithSource.minOf { it.second }
                    if (maxToday == null) maxToday = todaySamplesWithSource.maxOf { it.second }
                    if (avgToday == null) avgToday = todaySamplesWithSource.map { it.second }.average().toInt()
                }
            }

            // 3. Fallback across 29-day Health Connect window if today has 0 samples yet
            var isTodayData = todaySamplesWithSource.isNotEmpty()
            var latestTriple = todaySamplesWithSource.lastOrNull()
            var sparklineSamples: List<Triple<Long, Int, String>> = todaySamplesWithSource
            var recent29dRecordsCount = todayRecordsCount
            if (canReadHeartRate && latestTriple == null) {
                val recentRecords = client.readRecords(
                    ReadRecordsRequest(
                        recordType = HeartRateRecord::class,
                        timeRangeFilter = TimeRangeFilter.after(lookback29dInstant),
                        ascendingOrder = false,
                        pageSize = 100
                    )
                ).records
                recent29dRecordsCount = recentRecords.size
                val recentSamples = recentRecords.flatMap { rec ->
                    val pkg = rec.metadata.dataOrigin.packageName
                    rec.samples.map { sample ->
                        Triple(sample.time.toEpochMilli(), sample.beatsPerMinute.toInt(), pkg)
                    }
                }.sortedBy { it.first }

                latestTriple = recentSamples.lastOrNull()
                if (recentSamples.isNotEmpty()) {
                    sparklineSamples = recentSamples
                    isTodayData = false
                }
            }

            // 4. Resting heart rate baseline fallback from past 29 days
            var rhrSourcePkg: String? = null
            var rhrRecordsCount = 0
            if (canReadRestingHr && restingBpm == null) {
                val rhrRecords = client.readRecords(
                    ReadRecordsRequest(
                        recordType = RestingHeartRateRecord::class,
                        timeRangeFilter = TimeRangeFilter.after(lookback29dInstant),
                        ascendingOrder = false,
                        pageSize = 30
                    )
                ).records
                rhrRecordsCount = rhrRecords.size
                val newestRhr = rhrRecords.maxByOrNull { it.time }
                if (newestRhr != null) {
                    restingBpm = newestRhr.beatsPerMinute.toInt()
                    rhrSourcePkg = newestRhr.metadata.dataOrigin.packageName
                }
            }

            val intradayPoints = HeartRateAnalytics.downsampleIntradayPoints(
                sparklineSamples.map { HeartRateSamplePoint(it.first, it.second) },
                maxPoints = 36
            )

            val sourcePkg = latestTriple?.third ?: rhrSourcePkg
            val hasData = latestTriple != null ||
                restingBpm != null ||
                avgToday != null ||
                minToday != null ||
                maxToday != null

            val diagHint = buildString {
                append("HR perm: ${if (canReadHeartRate) "✓" else "✗"}")
                append(" · RHR perm: ${if (canReadRestingHr) "✓" else "✗"}")
                append(" · 29d records: $recent29dRecordsCount/$rhrRecordsCount")
            }

            FitbitBpmUiState(
                status = if (hasData) HeartRateConnectionStatus.CONNECTED else HeartRateConnectionStatus.CONNECTED_EMPTY,
                latestBpm = latestTriple?.second ?: avgToday,
                latestSampleTimeMillis = latestTriple?.first,
                restingBpm = restingBpm,
                minBpmToday = minToday,
                maxBpmToday = maxToday,
                avgBpmToday = avgToday,
                intradayPoints = intradayPoints,
                sourceLabel = HeartRateAnalytics.friendlySourceName(sourcePkg),
                isTodayData = isTodayData,
                hasFitbitInstalled = fitbitInstalled,
                diagnosticsHint = diagHint,
                isRefreshing = false,
                lastRefreshedMillis = nowMillis,
                errorMessage = null
            )
        } catch (_: SecurityException) {
            FitbitBpmUiState(
                status = HeartRateConnectionStatus.PERMISSION_REQUIRED,
                hasFitbitInstalled = fitbitInstalled,
                lastRefreshedMillis = nowMillis
            )
        } catch (e: Exception) {
            FitbitBpmUiState(
                status = HeartRateConnectionStatus.ERROR,
                hasFitbitInstalled = fitbitInstalled,
                diagnosticsHint = e.javaClass.simpleName,
                lastRefreshedMillis = nowMillis,
                errorMessage = e.localizedMessage ?: "Unable to read Health Connect heart rate"
            )
        }
    }
}
