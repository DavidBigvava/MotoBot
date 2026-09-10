package com.ridevolume.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "ride_volume_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val minVolume = intPreferencesKey("min_volume_percent")
        val maxVolume = intPreferencesKey("max_volume_percent")
        val minSpeed = floatPreferencesKey("min_speed_kmh")
        val maxSpeed = floatPreferencesKey("max_speed_kmh")
        val smoothing = intPreferencesKey("smoothing_percent")
        val stopDelay = intPreferencesKey("stop_delay_seconds")
        val updateInterval = longPreferencesKey("update_interval_ms")
        val stopSpeed = floatPreferencesKey("stop_speed_kmh")
        val minStopDuration = intPreferencesKey("min_stop_duration_seconds")
        val accelSensitivity = floatPreferencesKey("accel_color_sensitivity")
    }

    val settings: Flow<RideSettings> = context.dataStore.data.map { prefs ->
        prefs.toSettings()
    }

    suspend fun update(transform: (RideSettings) -> RideSettings) {
        context.dataStore.edit { prefs ->
            val next = transform(prefs.toSettings()).sanitized()
            prefs[Keys.minVolume] = next.minVolumePercent
            prefs[Keys.maxVolume] = next.maxVolumePercent
            prefs[Keys.minSpeed] = next.minSpeedKmh
            prefs[Keys.maxSpeed] = next.maxSpeedKmh
            prefs[Keys.smoothing] = next.smoothingPercent
            prefs[Keys.stopDelay] = next.stopDelaySeconds
            prefs[Keys.updateInterval] = next.updateIntervalMs
            prefs[Keys.stopSpeed] = next.stopSpeedKmh
            prefs[Keys.minStopDuration] = next.minStopDurationSeconds
            prefs[Keys.accelSensitivity] = next.accelColorSensitivity
        }
    }

    suspend fun resetToDefaults() {
        update { RideSettings() }
    }

    private fun Preferences.toSettings(): RideSettings {
        val defaults = RideSettings()
        return RideSettings(
            minVolumePercent = this[Keys.minVolume] ?: defaults.minVolumePercent,
            maxVolumePercent = this[Keys.maxVolume] ?: defaults.maxVolumePercent,
            minSpeedKmh = this[Keys.minSpeed] ?: defaults.minSpeedKmh,
            maxSpeedKmh = this[Keys.maxSpeed] ?: defaults.maxSpeedKmh,
            smoothingPercent = this[Keys.smoothing] ?: defaults.smoothingPercent,
            stopDelaySeconds = this[Keys.stopDelay] ?: defaults.stopDelaySeconds,
            updateIntervalMs = this[Keys.updateInterval] ?: defaults.updateIntervalMs,
            stopSpeedKmh = this[Keys.stopSpeed] ?: defaults.stopSpeedKmh,
            minStopDurationSeconds = this[Keys.minStopDuration] ?: defaults.minStopDurationSeconds,
            accelColorSensitivity = this[Keys.accelSensitivity] ?: defaults.accelColorSensitivity,
        ).sanitized()
    }
}

fun RideSettings.sanitized(): RideSettings {
    val minVol = minVolumePercent.coerceIn(SettingsLimits.volumePercent)
    val maxVol = maxVolumePercent.coerceIn(SettingsLimits.volumePercent).coerceAtLeast(minVol)
    val minSpeed = minSpeedKmh.coerceIn(SettingsLimits.speedKmh)
    val maxSpeed = maxSpeedKmh.coerceIn(SettingsLimits.speedKmh).coerceAtLeast(minSpeed + 1f)
    val interval = if (updateIntervalMs in SettingsLimits.updateIntervalMsOptions) {
        updateIntervalMs
    } else {
        1000L
    }

    return copy(
        minVolumePercent = minVol,
        maxVolumePercent = maxVol,
        minSpeedKmh = minSpeed,
        maxSpeedKmh = maxSpeed,
        smoothingPercent = smoothingPercent.coerceIn(SettingsLimits.smoothingPercent),
        stopDelaySeconds = stopDelaySeconds.coerceIn(SettingsLimits.stopDelaySeconds),
        updateIntervalMs = interval,
        stopSpeedKmh = stopSpeedKmh.coerceIn(SettingsLimits.stopSpeedKmh),
        minStopDurationSeconds = minStopDurationSeconds.coerceIn(SettingsLimits.minStopDurationSeconds),
        accelColorSensitivity = accelColorSensitivity.coerceIn(SettingsLimits.accelColorSensitivity),
    )
}
