package com.example.data.weather

import android.content.Context
import com.example.core.DockLog
import org.json.JSONObject
import java.io.File

/**
 * Last known weather for both cities, saved as a small JSON file so the dock can show it
 * straight away after a restart, or while offline. Written by the background sync and by
 * foreground refreshes.
 */
class WeatherSnapshotStore(private val file: File) {
    constructor(context: Context) : this(File(context.filesDir, "weather_snapshot.json"))

    @Synchronized
    fun save(weather: DualCityWeather) {
        if (weather.primaryCity == null && weather.secondaryCity == null) return
        try {
            val json = JSONObject()
            weather.primaryCity?.let { json.put("primary", toJson(it)) }
            weather.secondaryCity?.let { json.put("secondary", toJson(it)) }
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(json.toString())
            if (!tmp.renameTo(file)) { file.writeText(json.toString()); tmp.delete() }
        } catch (e: Exception) {
            DockLog.w("weather", "couldn't save snapshot", e)
        }
    }

    @Synchronized
    fun load(): DualCityWeather? = try {
        if (!file.exists()) null else {
            val json = JSONObject(file.readText())
            DualCityWeather(
                primaryCity = json.optJSONObject("primary")?.let(::fromJson),
                secondaryCity = json.optJSONObject("secondary")?.let(::fromJson)
            )
        }
    } catch (e: Exception) {
        DockLog.w("weather", "snapshot unreadable, ignoring", e)
        null
    }

    companion object {
        internal fun toJson(w: WeatherStationData) = JSONObject().apply {
            put("cityName", w.cityName); put("countryCode", w.countryCode); put("timeZoneId", w.timeZoneId)
            put("temperatureC", w.temperatureC); put("highC", w.highC); put("lowC", w.lowC)
            put("humidityPercent", w.humidityPercent); put("windKmh", w.windKmh)
            put("conditionLabel", w.conditionLabel); put("weatherCode", w.weatherCode)
            put("updatedAtMillis", w.updatedAtMillis)
            w.sunriseMinuteOfDay?.let { put("sunriseMinuteOfDay", it) }
            w.sunsetMinuteOfDay?.let { put("sunsetMinuteOfDay", it) }
            w.isDay?.let { put("isDay", it) }
        }

        internal fun fromJson(o: JSONObject) = WeatherStationData(
            cityName = o.getString("cityName"),
            countryCode = o.optString("countryCode"),
            timeZoneId = o.optString("timeZoneId", "UTC"),
            temperatureC = o.getDouble("temperatureC"),
            highC = o.optDouble("highC"),
            lowC = o.optDouble("lowC"),
            humidityPercent = o.optInt("humidityPercent"),
            windKmh = o.optDouble("windKmh"),
            conditionLabel = o.optString("conditionLabel"),
            weatherCode = o.optInt("weatherCode"),
            updatedAtMillis = o.optLong("updatedAtMillis"),
            sunriseMinuteOfDay = if (o.has("sunriseMinuteOfDay")) o.getInt("sunriseMinuteOfDay") else null,
            sunsetMinuteOfDay = if (o.has("sunsetMinuteOfDay")) o.getInt("sunsetMinuteOfDay") else null,
            isDay = if (o.has("isDay")) o.getBoolean("isDay") else null
        )
    }
}
