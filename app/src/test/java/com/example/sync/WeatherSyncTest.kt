package com.example.sync

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import com.example.core.DockLog
import com.example.data.preferences.DockPreferencesRepository
import com.example.data.sync.WeatherSyncWorker
import com.example.data.weather.DualCityWeather
import com.example.data.weather.WeatherSnapshotStore
import com.example.data.weather.WeatherSource
import com.example.data.weather.WeatherStore
import com.example.data.weather.WeatherStationData
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WeatherSyncTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var store: WeatherSnapshotStore

    @Before fun setUp() {
        DockLog.logcatEnabled = false
        store = WeatherSnapshotStore(File(context.cacheDir, "snap-${System.nanoTime()}.json"))
    }

    private fun station(city: String, temp: Double) = WeatherStationData(
        cityName = city, countryCode = "FR", timeZoneId = "Europe/Paris", temperatureC = temp,
        highC = temp + 3, lowC = temp - 4, humidityPercent = 60, windKmh = 9.0,
        conditionLabel = "Clear", weatherCode = 0, updatedAtMillis = 1_700_000_000_000L,
        sunriseMinuteOfDay = 470, sunsetMinuteOfDay = null, isDay = true
    )

    private fun worker(source: WeatherSource): WeatherSyncWorker =
        TestListenableWorkerBuilder<WeatherSyncWorker>(context)
            .setWorkerFactory(object : WorkerFactory() {
                override fun createWorker(c: Context, name: String, p: WorkerParameters): ListenableWorker =
                    WeatherSyncWorker(c, p, DockPreferencesRepository(c), WeatherStore(source, store) { true })
            })
            .build()

    @Test fun snapshotRoundTripsEveryField() {
        val w = DualCityWeather(station("Poitiers", 12.5), station("Pittsburgh", -3.0))
        store.save(w)
        assertEquals(w, store.load())
    }

    @Test fun emptyOrCorruptSnapshotIsIgnored() {
        store.save(DualCityWeather(null, null))
        assertNull(store.load())
        val f = File(context.cacheDir, "bad.json").apply { writeText("{not json") }
        assertNull(WeatherSnapshotStore(f).load())
    }

    @Test fun successfulSyncSavesSnapshot() = runBlocking {
        val result = worker(object : WeatherSource {
            override suspend fun fetchDualCitiesWeather(firstCityName: String, secondCityName: String) =
                DualCityWeather(station(firstCityName, 20.0), station(secondCityName, 5.0))
        }).doWork()
        assertEquals(ListenableWorker.Result.success(), result)
        assertEquals(20.0, store.load()!!.primaryCity!!.temperatureC, 0.0)
    }

    @Test fun partialFailureKeepsLastReadingForOtherCity() = runBlocking {
        store.save(DualCityWeather(station("Poitiers", 11.0), station("Pittsburgh", 1.0)))
        worker(object : WeatherSource {
            override suspend fun fetchDualCitiesWeather(firstCityName: String, secondCityName: String) =
                DualCityWeather(station(firstCityName, 22.0), null)
        }).doWork()
        val saved = store.load()!!
        assertEquals(22.0, saved.primaryCity!!.temperatureC, 0.0)
        assertEquals(1.0, saved.secondaryCity!!.temperatureC, 0.0)
    }

    @Test fun totalFailureRetries() = runBlocking {
        val result = worker(object : WeatherSource {
            override suspend fun fetchDualCitiesWeather(firstCityName: String, secondCityName: String) = DualCityWeather(null, null)
        }).doWork()
        assertEquals(ListenableWorker.Result.retry(), result)
    }

    @Test fun requestIsHourlyWithNetwork() {
        val spec = WeatherSyncWorker.request().workSpec
        assertEquals(TimeUnit.HOURS.toMillis(1), spec.intervalDuration)
        assertEquals(NetworkType.CONNECTED, spec.constraints.requiredNetworkType)
        assertTrue(spec.constraints.requiresBatteryNotLow())
    }
}
