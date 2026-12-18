package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.DockPreferencesRepository
import com.example.data.preferences.DockSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Owns every plain preference change made from Settings and the dock's quick toggles.
 * Toggles go through [DockPreferencesRepository.update], so the read and the write happen
 * in one transaction and fast repeated taps cannot lose a change.
 *
 * Changes that also drive screen state (kids mode, meeting alerts, festival outfits)
 * stay on [DockViewModel].
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: DockPreferencesRepository
) : ViewModel() {

    val settings: StateFlow<DockSettings> = preferencesRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, DockSettings())

    fun updateClockStyle(style: String) {
        viewModelScope.launch { preferencesRepository.setClockStyle(style) }
    }

    fun cycleClockStyle() {
        val modes = listOf("NANO", "FLIP", "MATRIX", "CHRONO")
        viewModelScope.launch {
            preferencesRepository.update { it.copy(clockStyle = modes[(modes.indexOf(it.clockStyle) + 1) % modes.size]) }
        }
    }

    fun updateAgentTheme(theme: String) {
        viewModelScope.launch { preferencesRepository.setAgentTheme(theme) }
    }

    fun toggleAutoSolarTheme() {
        viewModelScope.launch {
            preferencesRepository.update { it.copy(autoSolarThemeEnabled = !it.autoSolarThemeEnabled) }
        }
    }

    fun updateThemeMode(mode: String) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
        }
    }

    fun cycleThemeMode() {
        val modes = listOf("AUTO_SOLAR", "LIGHT", "DARK")
        viewModelScope.launch {
            preferencesRepository.update {
                val currentIdx = modes.indexOf(it.themeMode.uppercase()).coerceAtLeast(0)
                it.copy(themeMode = modes[(currentIdx + 1) % modes.size])
            }
        }
    }

    fun toggleLandscapeMode() {
        viewModelScope.launch {
            preferencesRepository.update { it.copy(forceLandscapeMode = !it.forceLandscapeMode) }
        }
    }

    fun toggle24HourFormat() {
        viewModelScope.launch {
            preferencesRepository.update { it.copy(use24HourFormat = !it.use24HourFormat) }
        }
    }

    fun toggleKeepScreenAwake() {
        viewModelScope.launch {
            preferencesRepository.update { it.copy(keepScreenAwake = !it.keepScreenAwake) }
        }
    }

    fun toggleNightRedMode() {
        viewModelScope.launch {
            preferencesRepository.update { it.copy(nightRedMode = !it.nightRedMode) }
        }
    }

    fun toggleNightTimeOnlyMode() {
        viewModelScope.launch {
            preferencesRepository.update { it.copy(nightTimeOnlyEnabled = !it.nightTimeOnlyEnabled) }
        }
    }

    fun toggleSunriseSimulation() {
        viewModelScope.launch {
            preferencesRepository.update { it.copy(sunriseSimulationEnabled = !it.sunriseSimulationEnabled) }
        }
    }

    fun toggleHaptics() {
        viewModelScope.launch {
            preferencesRepository.update { it.copy(hapticsEnabled = !it.hapticsEnabled) }
        }
    }

    fun updateNightTimeRange(
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int
    ) {
        viewModelScope.launch {
            preferencesRepository.setNightTimeRange(startHour, startMinute, endHour, endMinute)
        }
    }

    fun toggleShowPortHubTelemetry() {
        viewModelScope.launch {
            preferencesRepository.update { it.copy(showPortHubTelemetry = !it.showPortHubTelemetry) }
        }
    }

    fun toggleShowAgendaTicker() {
        viewModelScope.launch {
            preferencesRepository.update { it.copy(showAgendaTicker = !it.showAgendaTicker) }
        }
    }

    fun updateBrightnessDimmer(value: Float) {
        viewModelScope.launch {
            preferencesRepository.setBrightnessDimmer(value)
        }
    }

    fun updateWeatherCity(cityName: String) {
        viewModelScope.launch {
            preferencesRepository.setWeatherCity(cityName)
        }
    }

    fun updateSecondaryWeatherCity(cityName: String) {
        viewModelScope.launch {
            preferencesRepository.setSecondaryWeatherCity(cityName)
        }
    }

    fun updateDualWeatherCities(primaryCityName: String, secondaryCityName: String) {
        viewModelScope.launch {
            preferencesRepository.setDualWeatherCities(primaryCityName, secondaryCityName)
        }
    }

    fun updateLocalLlmConfig(endpoint: String, modelName: String) {
        viewModelScope.launch {
            preferencesRepository.setLocalLlmConfig(endpoint, modelName)
        }
    }

    fun saveCompanion(useCat: Boolean, coat: String, name: String) {
        viewModelScope.launch { preferencesRepository.setCompanion(useCat, coat, name) }
    }

    fun setWeatherAnimationCity(choice: String) {
        viewModelScope.launch { preferencesRepository.setWeatherAnimationCity(choice) }
    }

    fun setCompanionSounds(mode: String, volume: Float) {
        viewModelScope.launch { preferencesRepository.setCompanionSounds(mode, volume) }
    }

    fun saveDisplayCare(autoDim: Boolean, burnIn: Boolean, speakBriefing: Boolean) {
        viewModelScope.launch { preferencesRepository.setDisplayCare(autoDim, burnIn, speakBriefing) }
    }

    fun setAdaptiveBrightnessEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAdaptiveBrightnessEnabled(enabled) }
    }

    fun setScreensaverOnScreenOff(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setScreensaverOnScreenOff(enabled) }
    }

    fun setAutoReturnToCompanionEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoReturnToCompanionEnabled(enabled) }
    }

    fun completeOnboarding() {
        viewModelScope.launch { preferencesRepository.setOnboardingDone(true) }
    }
}
