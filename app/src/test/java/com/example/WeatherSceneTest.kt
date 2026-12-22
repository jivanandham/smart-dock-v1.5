package com.example

import com.example.data.weather.WeatherStationData
import com.example.ui.components.lightningEnvelope
import com.example.ui.components.moonPhaseAt
import com.example.ui.components.skyColorsFor
import com.example.ui.components.skyTargetFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherSceneTest {
    private val midnight = 1_770_681_600_000L // 10 February 2026 00:00 UTC
    private fun at(hour: Double) = midnight + (hour * 3_600_000L).toLong()

    private fun weather(code: Int, cloud: Int? = null, mm: Double? = null) = WeatherStationData(
        cityName = "Poitiers", countryCode = "FR", timeZoneId = "UTC", temperatureC = 12.0, highC = 15.0, lowC = 6.0,
        humidityPercent = 70, windKmh = 30.0, conditionLabel = "", weatherCode = code,
        sunriseMinuteOfDay = 8 * 60, sunsetMinuteOfDay = 18 * 60, cloudCoverPercent = cloud, precipitationMm = mm
    )

    @Test
    fun sunFollowsRealSunriseAndSunset() {
        assertEquals(55f, skyTargetFor(weather(0), at(13.0)).sunAltitude, 0.5f)
        assertEquals(0f, skyTargetFor(weather(0), at(8.0)).sunAltitude, 0.5f)
        assertEquals(0f, skyTargetFor(weather(0), at(18.0)).sunAltitude, 0.5f)
        assertTrue(skyTargetFor(weather(0), at(1.0)).sunAltitude < -40f)
    }

    @Test
    fun measuredCloudCoverWinsButRainKeepsItsClouds() {
        assertEquals(0.37f, skyTargetFor(weather(2, cloud = 37), at(12.0)).cloud, 0.001f)
        assertEquals(0.85f, skyTargetFor(weather(61, cloud = 20), at(12.0)).cloud, 0.001f)
    }

    @Test
    fun heavierMeasuredRainFallsHarderAndDryCodesStayDry() {
        val light = skyTargetFor(weather(61, mm = 0.1), at(12.0)).rain
        assertTrue(skyTargetFor(weather(61, mm = 2.4), at(12.0)).rain > light)
        assertEquals(0f, skyTargetFor(weather(0, mm = 2.0), at(12.0)).rain, 0f)
        assertEquals(1f, skyTargetFor(weather(95), at(12.0)).storm, 0f)
        assertTrue(skyTargetFor(weather(73), at(12.0)).snow > 0.5f)
    }

    @Test
    fun moonPhaseMatchesKnownMoons() {
        assertEquals(0.5f, moonPhaseAt(1_767_434_580_000L), 0.03f) // full moon, 3 January 2026
        val newMoon = moonPhaseAt(1_768_765_920_000L) // new moon, 18 January 2026
        assertTrue(newMoon < 0.03f || newMoon > 0.97f)
    }

    @Test
    fun skyIsBrighterByDayAndFlashesEnd() {
        assertTrue(skyColorsFor(50f, 0f, 0f).mid.green > skyColorsFor(-40f, 0f, 0f).mid.green)
        assertEquals(0f, lightningEnvelope(2f), 0f)
        assertEquals(1f, lightningEnvelope(0.05f), 0.01f)
    }
}
