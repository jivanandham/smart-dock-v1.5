package com.example.data.weather

import com.example.core.DockError
import com.example.core.DockLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Whether the device has a usable network right now. */
fun interface NetworkStatus {
    fun isOnline(): Boolean
}

/**
 * The one place weather lives. The UI and the background [com.example.data.sync.WeatherSyncWorker]
 * both refresh through it, so a background sync shows up on screen at once, and the last good
 * reading is kept on disk for offline starts.
 */
@Singleton
class WeatherStore @Inject constructor(
    private val source: WeatherSource,
    private val snapshots: WeatherSnapshotStore,
    private val network: NetworkStatus
) {
    private val refreshLock = Mutex()

    private val _dual = MutableStateFlow(snapshots.load() ?: DualCityWeather(null, null))
    /** Both cities, each holding its last good reading when a refresh fails. */
    val dual: StateFlow<DualCityWeather> = _dual.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    /** A readable explanation when the last refresh was incomplete; null when it worked. */
    val notice: StateFlow<String?> = _notice.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _searchResults = MutableStateFlow(WeatherRepository.CITY_PRESETS)
    val searchResults: StateFlow<List<CityPreset>> = _searchResults.asStateFlow()

    /** The first city with data, for screens that show a single reading. */
    val primaryOrAny: WeatherStationData? get() = _dual.value.primaryCity ?: _dual.value.secondaryCity

    /**
     * Fetches both cities and merges with what is shown. Concurrent calls run one after another.
     * Returns what the network actually gave, so callers can tell a failure from stale data.
     */
    suspend fun refresh(firstCityName: String, secondCityName: String): DualCityWeather = refreshLock.withLock {
        _loading.value = true
        try {
            val fresh = source.fetchDualCitiesWeather(firstCityName, secondCityName)
            val merged = _dual.value.mergePreservingLast(fresh, firstCityName, secondCityName)
            _dual.value = merged
            _notice.value = noticeFor(fresh, merged)
            if (fresh.primaryCity != null || fresh.secondaryCity != null) {
                withContext(Dispatchers.IO) { snapshots.save(merged) }
            }
            fresh
        } finally {
            _loading.value = false
        }
    }

    /** True when there is nothing to show for [animationCity] or it is older than [maxAgeMs]. */
    fun isStale(animationCity: String, nowMillis: Long, maxAgeMs: Long = STALE_MS): Boolean {
        val current = _dual.value.forAnimation(animationCity) ?: primaryOrAny
        return current == null || nowMillis - current.updatedAtMillis > maxAgeMs
    }

    suspend fun search(query: String) {
        _searchResults.value = try {
            source.searchCities(query)
        } catch (e: Exception) {
            DockLog.w("weather", "city search failed", e, "query" to query)
            _searchResults.value
        }
    }

    private fun noticeFor(fresh: DualCityWeather, shown: DualCityWeather): String? {
        if (fresh.primaryCity != null && fresh.secondaryCity != null) return null
        val offline = !network.isOnline()
        val haveOld = shown.primaryCity != null || shown.secondaryCity != null
        return when {
            offline && haveOld -> DockError.Offline.message
            offline -> "You're offline. Weather will appear when you reconnect."
            fresh.primaryCity == null && fresh.secondaryCity == null -> "Weather couldn't be updated. Trying again soon."
            else -> "One city's weather couldn't be updated."
        }.also { DockLog.w("weather", "refresh incomplete", null, "offline" to offline, "notice" to it) }
    }

    companion object {
        const val STALE_MS = 10 * 60_000L
    }
}
