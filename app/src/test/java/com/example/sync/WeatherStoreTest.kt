package com.example.sync

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.DockError
import com.example.core.DockLog
import com.example.data.weather.CityPreset
import com.example.data.weather.DualCityWeather
import com.example.data.weather.WeatherSnapshotStore
import com.example.data.weather.WeatherSource
import com.example.data.weather.WeatherStationData
import com.example.data.weather.WeatherStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WeatherStoreTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var snapshots: WeatherSnapshotStore

    @Before fun setUp() {
        DockLog.logcatEnabled = false
        snapshots = WeatherSnapshotStore(File(context.cacheDir, "store-${System.nanoTime()}.json"))
    }

    private fun station(city: String, temp: Double, at: Long = 1_700_000_000_000L) = WeatherStationData(
        cityName = city, countryCode = "FR", timeZoneId = "Europe/Paris", temperatureC = temp,
        highC = temp + 3, lowC = temp - 4, humidityPercent = 60, windKmh = 9.0,
        conditionLabel = "Clear", weatherCode = 0, updatedAtMillis = at,
        sunriseMinuteOfDay = 470, sunsetMinuteOfDay = null, isDay = true
    )

    private fun source(result: (String, String) -> DualCityWeather) = object : WeatherSource {
        override suspend fun fetchDualCitiesWeather(firstCityName: String, secondCityName: String) =
            result(firstCityName, secondCityName)
    }

    @Test fun startsFromSavedSnapshot() {
        snapshots.save(DualCityWeather(station("Poitiers", 9.0), null))
        val store = WeatherStore(source { _, _ -> DualCityWeather(null, null) }, snapshots) { true }
        assertEquals(9.0, store.dual.value.primaryCity!!.temperatureC, 0.0)
    }

    @Test fun fullRefreshClearsNoticeAndSaves() = runBlocking {
        val store = WeatherStore(source { a, b -> DualCityWeather(station(a, 20.0), station(b, 4.0)) }, snapshots) { true }
        store.refresh("Poitiers", "Pittsburgh")
        assertNull(store.notice.value)
        assertFalse(store.loading.value)
        assertEquals(4.0, snapshots.load()!!.secondaryCity!!.temperatureC, 0.0)
    }

    @Test fun offlineFailureKeepsOldReadingAndSaysWhy() = runBlocking {
        snapshots.save(DualCityWeather(station("Poitiers", 9.0), station("Pittsburgh", 1.0)))
        val store = WeatherStore(source { _, _ -> DualCityWeather(null, null) }, snapshots) { false }
        val fresh = store.refresh("Poitiers", "Pittsburgh")
        assertNull(fresh.primaryCity)
        assertEquals(9.0, store.dual.value.primaryCity!!.temperatureC, 0.0)
        assertEquals(DockError.Offline.message, store.notice.value)
    }

    @Test fun oneCityFailingIsReported() = runBlocking {
        val store = WeatherStore(source { a, _ -> DualCityWeather(station(a, 20.0), null) }, snapshots) { true }
        store.refresh("Poitiers", "Pittsburgh")
        assertEquals("One city's weather couldn't be updated.", store.notice.value)
    }

    @Test fun concurrentRefreshesRunOneAtATime() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        var inFlight = 0
        var maxInFlight = 0
        val store = WeatherStore(object : WeatherSource {
            override suspend fun fetchDualCitiesWeather(firstCityName: String, secondCityName: String): DualCityWeather {
                inFlight++; maxInFlight = maxOf(maxInFlight, inFlight)
                gate.await()
                inFlight--
                return DualCityWeather(station(firstCityName, 1.0), station(secondCityName, 2.0))
            }
        }, snapshots) { true }
        val a = async { store.refresh("A", "B") }
        val b = async { store.refresh("C", "D") }
        kotlinx.coroutines.yield()
        gate.complete(Unit)
        a.await(); b.await()
        assertEquals(1, maxInFlight)
        assertEquals("C", store.dual.value.primaryCity!!.cityName)
    }

    @Test fun staleWhenEmptyOrOld() = runBlocking {
        val now = 1_700_000_000_000L
        val store = WeatherStore(source { a, b -> DualCityWeather(station(a, 1.0, now), station(b, 2.0, now)) }, snapshots) { true }
        assertTrue(store.isStale("PRIMARY", now))
        store.refresh("Poitiers", "Pittsburgh")
        assertFalse(store.isStale("PRIMARY", now + 60_000))
        assertTrue(store.isStale("PRIMARY", now + WeatherStore.STALE_MS + 1))
    }

    @Test fun failedSearchKeepsPreviousResults() = runBlocking {
        val store = WeatherStore(object : WeatherSource {
            override suspend fun fetchDualCitiesWeather(firstCityName: String, secondCityName: String) = DualCityWeather(null, null)
            override suspend fun searchCities(query: String): List<CityPreset> = error("network down")
        }, snapshots) { true }
        val before = store.searchResults.value
        store.search("par")
        assertEquals(before, store.searchResults.value)
    }
}
