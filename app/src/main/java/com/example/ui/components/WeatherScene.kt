package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.example.data.weather.WeatherStationData
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.sin

/**
 * What the sky looks like right now, as continuous amounts rather than a handful of fixed scenes,
 * so weather and time of day can blend smoothly. Pure data: see [skyTargetFor].
 */
data class SkyTarget(
    /** Approximate sun height in degrees; negative below the horizon. */
    val sunAltitude: Float,
    /** 0 at sunrise .. 1 at sunset. */
    val dayFraction: Float,
    /** 0 at sunset .. 1 at sunrise. */
    val nightFraction: Float,
    val cloud: Float,
    val rain: Float,
    val snow: Float,
    val storm: Float,
    val fog: Float,
    /** 0 calm .. 1 gale. */
    val wind: Float,
    /** 0 new moon, 0.5 full moon, 1 new moon again. */
    val moonPhase: Float
)

private const val SYNODIC_MONTH_DAYS = 29.530588853

/** Moon age as a fraction of the lunar month, counted from the new moon of 6 January 2000. */
fun moonPhaseAt(timeMillis: Long): Float {
    val days = (timeMillis - 947_182_440_000L) / 86_400_000.0
    val p = (days / SYNODIC_MONTH_DAYS) % 1.0
    return (if (p < 0) p + 1.0 else p).toFloat()
}

/** Rain strength 0..1 for a WMO code. */
internal fun rainAmountFor(code: Int): Float = when (code) {
    51, 56 -> 0.18f
    53 -> 0.28f
    55, 57 -> 0.4f
    61, 66, 80 -> 0.45f
    63, 81 -> 0.7f
    65, 67, 82, 99 -> 1f
    95, 96 -> 0.85f
    else -> 0f
}

/** Snow strength 0..1 for a WMO code. */
internal fun snowAmountFor(code: Int): Float = when (code) {
    71, 77 -> 0.35f
    73, 85 -> 0.65f
    75, 86 -> 1f
    else -> 0f
}

fun skyTargetFor(weather: WeatherStationData?, timeMillis: Long): SkyTarget {
    val tz = weather?.let { TimeZone.getTimeZone(it.timeZoneId) } ?: TimeZone.getDefault()
    val cal = Calendar.getInstance(tz).apply { timeInMillis = timeMillis }
    val now = cal.get(Calendar.HOUR_OF_DAY) * 60f + cal.get(Calendar.MINUTE)
    var rise = weather?.sunriseMinuteOfDay
    var set = weather?.sunsetMinuteOfDay
    if (rise == null || set == null || rise >= set) {
        val preset = weather?.let { com.example.data.weather.WeatherRepository.findCityPreset(it.cityName) }
            ?: com.example.data.weather.WeatherRepository.POITIERS_PRESET
        val est = estimateSunriseSunsetMinutes(cal, preset.latitude, preset.longitude)
        rise = est.first
        set = est.second
    }
    val dayLen = (set - rise).coerceAtLeast(1).toFloat()
    val nightLen = (1440f - dayLen).coerceAtLeast(1f)
    val isDay = now >= rise && now < set
    val dayF = ((now - rise) / dayLen).coerceIn(0f, 1f)
    val nightF = (((now - set + 1440f) % 1440f) / nightLen).coerceIn(0f, 1f)
    val altitude = if (isDay) sin(dayF * PI.toFloat()) * 55f else -sin(nightF * PI.toFloat()) * 45f

    val code = weather?.weatherCode ?: 0
    val mm = (weather?.precipitationMm ?: 0.0).toFloat()
    val snow = snowAmountFor(code).let { if (it > 0f) maxOf(it, (mm / 1.5f).coerceAtMost(1f)) else 0f }
    val rain = rainAmountFor(code).let { if (it > 0f) maxOf(it, (mm / 2.5f).coerceAtMost(1f)) else 0f }
    val storm = if (code >= 95) 1f else 0f
    val codeCloud = when (code) {
        0 -> 0.04f
        1 -> 0.22f
        2 -> 0.5f
        3 -> 0.95f
        45, 48 -> 0.8f
        else -> if (rain > 0f || snow > 0f) 0.92f else 0.3f
    }
    // Measured cloud cover wins, but falling rain or snow always needs a cloud to fall from.
    val measured = weather?.cloudCoverPercent?.let { it.coerceIn(0, 100) / 100f }
    val cloud = when {
        rain > 0f || snow > 0f -> maxOf(measured ?: codeCloud, 0.85f)
        else -> measured ?: codeCloud
    }
    return SkyTarget(
        sunAltitude = altitude,
        dayFraction = dayF,
        nightFraction = nightF,
        cloud = cloud,
        rain = rain,
        snow = snow,
        storm = storm,
        fog = if (code == 45 || code == 48) 1f else maxOf(rain, snow) * 0.35f,
        wind = ((weather?.windKmh ?: 8.0) / 60.0).coerceIn(0.03, 1.0).toFloat(),
        moonPhase = moonPhaseAt(timeMillis)
    )
}

data class SkyColors(val top: Color, val mid: Color, val horizon: Color)

private val SKY_KEYS: List<Pair<Float, SkyColors>> = listOf(
    -18f to SkyColors(Color(0xFF040818), Color(0xFF0A1330), Color(0xFF1A2850)),
    -8f to SkyColors(Color(0xFF0A1334), Color(0xFF232C62), Color(0xFF5A4A7E)),
    -2f to SkyColors(Color(0xFF1A2A5E), Color(0xFF6E4C84), Color(0xFFE27C5C)),
    4f to SkyColors(Color(0xFF2B4C88), Color(0xFFA97C92), Color(0xFFFFB274)),
    13f to SkyColors(Color(0xFF2A68B0), Color(0xFF78ABD8), Color(0xFFFFDFB8)),
    30f to SkyColors(Color(0xFF1C5FB0), Color(0xFF569EDC), Color(0xFFBFE0F4))
)

private fun mix(a: SkyColors, b: SkyColors, t: Float) =
    SkyColors(lerp(a.top, b.top, t), lerp(a.mid, b.mid, t), lerp(a.horizon, b.horizon, t))

/** 0 in deep night .. 1 in full daylight. */
fun daylightFor(sunAltitude: Float): Float {
    val t = ((sunAltitude + 9f) / 20f).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Sky gradient for a sun height, greyed and darkened by cloud and storm. */
fun skyColorsFor(sunAltitude: Float, cloud: Float, storm: Float): SkyColors {
    val clear = when {
        sunAltitude <= SKY_KEYS.first().first -> SKY_KEYS.first().second
        sunAltitude >= SKY_KEYS.last().first -> SKY_KEYS.last().second
        else -> {
            val i = SKY_KEYS.indexOfLast { it.first <= sunAltitude }
            val (a0, c0) = SKY_KEYS[i]
            val (a1, c1) = SKY_KEYS[i + 1]
            mix(c0, c1, (sunAltitude - a0) / (a1 - a0))
        }
    }
    val day = daylightFor(sunAltitude)
    val greyDay = SkyColors(Color(0xFF46535F), Color(0xFF74818E), Color(0xFFAEB7BE))
    val greyNight = SkyColors(Color(0xFF070B14), Color(0xFF111826), Color(0xFF252E3F))
    val stormy = SkyColors(Color(0xFF0B101B), Color(0xFF1D2636), Color(0xFF465468))
    val grey = mix(mix(greyNight, greyDay, day), stormy, storm * (0.35f + 0.5f * day))
    val c = cloud.coerceIn(0f, 1f)
    return mix(clear, grey, (c * c * 0.92f).coerceIn(0f, 1f))
}

/** Light falling on the companion, as a multiply colour: white at noon, warm at dusk, blue at night. */
fun companionLightFor(sunAltitude: Float, cloud: Float, storm: Float): Color {
    val day = daylightFor(sunAltitude)
    val base = lerp(Color(0xFF8E9CCB), Color.White, day)
    val golden = (1f - kotlin.math.abs(sunAltitude - 3f) / 11f).coerceIn(0f, 1f) * (1f - cloud * 0.8f)
    val warm = lerp(base, Color(0xFFFFD2A0), golden * 0.7f)
    return lerp(warm, Color(0xFF98A5B8), (cloud * 0.22f + storm * 0.4f).coerceIn(0f, 0.6f))
}
