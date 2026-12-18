package com.example.data.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.core.DockLog
import com.example.data.preferences.DockPreferencesRepository
import com.example.data.weather.WeatherSource
import com.example.data.weather.WeatherSnapshotStore
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Hourly background refresh of both weather cities, saved to [WeatherSnapshotStore].
 * Runs only with a network and when the battery isn't low; retries with backoff on failure.
 */
@HiltWorker
class WeatherSyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val weather: WeatherSource,
    private val preferences: DockPreferencesRepository,
    private val snapshots: WeatherSnapshotStore
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val settings = preferences.settingsFlow.first()
        val fresh = weather.fetchDualCitiesWeather(settings.cityName, settings.secondaryCityName)
        if (fresh.primaryCity == null && fresh.secondaryCity == null) {
            DockLog.w("sync", "weather sync got nothing", null, "attempt" to runAttemptCount)
            return if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
        }
        val previous = snapshots.load()
        snapshots.save(previous?.mergePreservingLast(fresh, settings.cityName, settings.secondaryCityName) ?: fresh)
        DockLog.i("sync", "weather synced", "primary" to fresh.primaryCity?.cityName, "secondary" to fresh.secondaryCity?.cityName)
        return Result.success()
    }

    companion object {
        const val UNIQUE_NAME = "weather-sync"
        private const val MAX_ATTEMPTS = 3

        fun request() = PeriodicWorkRequestBuilder<WeatherSyncWorker>(1, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .setRequiresBatteryNotLow(true)
                    .build()
            )
            .build()

        fun schedule(context: Context) {
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(UNIQUE_NAME, ExistingPeriodicWorkPolicy.KEEP, request())
        }
    }
}
