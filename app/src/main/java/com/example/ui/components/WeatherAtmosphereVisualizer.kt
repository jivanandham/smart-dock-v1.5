package com.example.ui.components

import androidx.compose.ui.graphics.Color
import com.example.data.weather.WeatherRepository
import com.example.data.weather.WeatherStationData
import com.example.ui.theme.AccentGold
import com.example.ui.theme.AccentSky
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * Atmospheric weather condition categories for realistic real-time backdrop visualization.
 */
enum class AtmosphericCondition(
    val label: String,
    val iconEmoji: String,
    val accentColor: Color
) {
    SUNNY_CLEAR("Sunny & Clear", "☀️", AccentGold),
    STARRY_NIGHT("Starry Night", "🌙", Color(0xFF60A5FA)),
    PARTLY_CLOUDY("Partly Cloudy", "⛅", Color(0xFF38BDF8)),
    OVERCAST_MIST("Overcast & Mist", "🌫️", Color(0xFF94A3B8)),
    RAIN_SHOWERS("Rain Showers", "🌧️", AccentSky),
    THUNDERSTORM("Thunderstorm", "⚡", Color(0xFFA855F7)),
    SNOWFALL("Snowfall", "❄️", Color(0xFFE2E8F0))
}

/**
 * Maps live WMO weather codes and local time-of-day to an [AtmosphericCondition].
 * WMO code 0 ("Clear sky") and 1 ("Mainly clear") both render a clear sky rather than clouds.
 */
fun resolveAtmosphericCondition(
    weatherCode: Int,
    isDaytime: Boolean
): AtmosphericCondition {
    return when (weatherCode) {
        0, 1 -> if (isDaytime) AtmosphericCondition.SUNNY_CLEAR else AtmosphericCondition.STARRY_NIGHT
        2 -> if (isDaytime) AtmosphericCondition.PARTLY_CLOUDY else AtmosphericCondition.STARRY_NIGHT
        3, 45, 48 -> AtmosphericCondition.OVERCAST_MIST
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> AtmosphericCondition.RAIN_SHOWERS
        71, 73, 75, 77, 85, 86 -> AtmosphericCondition.SNOWFALL
        95, 96, 99 -> AtmosphericCondition.THUNDERSTORM
        else -> if (isDaytime) AtmosphericCondition.SUNNY_CLEAR else AtmosphericCondition.STARRY_NIGHT
    }
}

/**
 * Estimates today's local sunrise and sunset as minutes from midnight (0..1439) using the
 * NOAA solar equation for the given [cal] date and [latitude]/[longitude].
 * In Poitiers (46.58°N, 0.34°E) in late October, sunset is around 18:40 CEST / 17:40 CET.
 */
fun estimateSunriseSunsetMinutes(
    cal: Calendar,
    latitude: Double,
    longitude: Double
): Pair<Int, Int> {
    val doy = cal.get(Calendar.DAY_OF_YEAR)
    val gamma = 2.0 * PI / 365.0 * (doy - 1 + 0.5)
    val eqTime = 229.18 * (
        0.000075 +
            0.001868 * cos(gamma) -
            0.032077 * sin(gamma) -
            0.014615 * cos(2 * gamma) -
            0.040849 * sin(2 * gamma)
        )
    val decl = 0.006918 -
        0.399912 * cos(gamma) +
        0.070257 * sin(gamma) -
        0.006758 * cos(2 * gamma) +
        0.000907 * sin(2 * gamma) -
        0.002697 * cos(3 * gamma) +
        0.00148 * sin(3 * gamma)
    val latRad = Math.toRadians(latitude.coerceIn(-65.0, 65.0))
    val zenith = Math.toRadians(90.833)
    val cosH = ((cos(zenith) / (cos(latRad) * cos(decl))) - tan(latRad) * tan(decl)).coerceIn(-1.0, 1.0)
    val hourAngleDeg = Math.toDegrees(acos(cosH))
    val tzOffsetMinutes = cal.timeZone.getOffset(cal.timeInMillis) / 60_000.0
    val solarNoonMin = 720.0 - 4.0 * longitude - eqTime + tzOffsetMinutes
    val sunriseMin = (solarNoonMin - hourAngleDeg * 4.0).toInt().coerceIn(0, 1439)
    val sunsetMin = (solarNoonMin + hourAngleDeg * 4.0).toInt().coerceIn(0, 1439)
    return sunriseMin to sunsetMin
}

/**
 * Evaluates whether it is currently daytime in the specified station timezone, following
 * actual seasonal/astronomical sunrise and sunset (or Open-Meteo's reported sunrise/sunset).
 */
fun isDaytimeInTimeZone(
    timeZoneId: String,
    currentTimeMillis: Long,
    cityName: String? = null,
    sunriseMinuteOfDay: Int? = null,
    sunsetMinuteOfDay: Int? = null
): Boolean {
    return try {
        val tz = TimeZone.getTimeZone(timeZoneId)
        val cal = Calendar.getInstance(tz).apply { timeInMillis = currentTimeMillis }
        val nowMinute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        if (sunriseMinuteOfDay != null && sunsetMinuteOfDay != null && sunriseMinuteOfDay < sunsetMinuteOfDay) {
            return nowMinute in sunriseMinuteOfDay until sunsetMinuteOfDay
        }
        val preset = if (!cityName.isNullOrBlank()) {
            WeatherRepository.findCityPreset(cityName)
        } else {
            WeatherRepository.CITY_PRESETS.firstOrNull { it.timeZoneId.equals(timeZoneId, ignoreCase = true) }
                ?: WeatherRepository.POITIERS_PRESET
        }
        val (sunrise, sunset) = estimateSunriseSunsetMinutes(cal, preset.latitude, preset.longitude)
        nowMinute in sunrise until sunset
    } catch (_: Exception) {
        val cal = Calendar.getInstance().apply { timeInMillis = currentTimeMillis }
        val (sunrise, sunset) = estimateSunriseSunsetMinutes(
            cal,
            WeatherRepository.POITIERS_PRESET.latitude,
            WeatherRepository.POITIERS_PRESET.longitude
        )
        val nowMinute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        nowMinute in sunrise until sunset
    }
}

/**
 * Evaluates whether it is currently daytime for [weatherData] at [currentTimeMillis].
 * Prefers today's Open-Meteo sunrise/sunset when available, then falls back to astronomical sunrise/sunset.
 */
fun isDaytimeForWeather(weatherData: WeatherStationData?, currentTimeMillis: Long): Boolean {
    if (weatherData == null) {
        return isDaytimeInTimeZone(TimeZone.getDefault().id, currentTimeMillis)
    }
    return isDaytimeInTimeZone(
        timeZoneId = weatherData.timeZoneId,
        currentTimeMillis = currentTimeMillis,
        cityName = weatherData.cityName,
        sunriseMinuteOfDay = weatherData.sunriseMinuteOfDay,
        sunsetMinuteOfDay = weatherData.sunsetMinuteOfDay
    )
}
