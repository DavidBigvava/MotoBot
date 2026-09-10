package com.ridevolume.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.presetStore: DataStore<Preferences> by preferencesDataStore(name = "ride_volume_presets")

data class PresetState(
    val presets: List<VehiclePreset>,
    val activePresetId: String,
) {
    val active: VehiclePreset
        get() = presets.firstOrNull { it.id == activePresetId }
            ?: presets.firstOrNull { it.isDefault }
            ?: presets.first()

    val settings: RideSettings get() = active.settings
}

class SettingsRepository(private val context: Context) {

    private object Keys {
        val presetsJson = stringPreferencesKey("presets_json")
        val activeId = stringPreferencesKey("active_preset_id")
    }

    val presetState: Flow<PresetState> = context.presetStore.data.map { prefs ->
        val presets = prefs[Keys.presetsJson]?.let { decodePresets(it) } ?: defaultPresets()
        val activeId = prefs[Keys.activeId]
            ?: presets.firstOrNull { it.isDefault }?.id
            ?: presets.first().id
        PresetState(presets = presets, activePresetId = activeId)
    }

    /** Active preset settings — used by the service. */
    val settings: Flow<RideSettings> = presetState.map { it.settings }

    suspend fun setActivePreset(id: String) {
        context.presetStore.edit { prefs ->
            prefs[Keys.activeId] = id
        }
    }

    suspend fun updateActiveSettings(transform: (RideSettings) -> RideSettings) {
        mutate { state ->
            val updated = state.presets.map { preset ->
                if (preset.id == state.activePresetId) {
                    preset.copy(settings = transform(preset.settings).sanitized())
                } else {
                    preset
                }
            }
            state.copy(presets = updated)
        }
    }

    suspend fun resetActiveToDefaults() {
        updateActiveSettings { RideSettings() }
    }

    suspend fun addPreset(name: String, copyFromActive: Boolean = true) {
        mutate { state ->
            val base = if (copyFromActive) state.active.settings else RideSettings()
            val preset = VehiclePreset(
                id = "preset_${UUID.randomUUID()}",
                name = name.ifBlank { "Bike ${state.presets.size + 1}" },
                isDefault = false,
                settings = base.sanitized(),
            )
            state.copy(
                presets = state.presets + preset,
                activePresetId = preset.id,
            )
        }
    }

    suspend fun renamePreset(id: String, name: String) {
        mutate { state ->
            state.copy(
                presets = state.presets.map {
                    if (it.id == id) it.copy(name = name.ifBlank { it.name }) else it
                },
            )
        }
    }

    suspend fun deletePreset(id: String) {
        mutate { state ->
            if (state.presets.size <= 1) return@mutate state
            val remaining = state.presets.filterNot { it.id == id }
            val activeId = when {
                state.activePresetId != id -> state.activePresetId
                else -> remaining.firstOrNull { it.isDefault }?.id ?: remaining.first().id
            }
            state.copy(presets = remaining, activePresetId = activeId)
        }
    }

    suspend fun setDefaultPreset(id: String) {
        mutate { state ->
            state.copy(
                presets = state.presets.map { it.copy(isDefault = it.id == id) },
                activePresetId = id,
            )
        }
    }

    private suspend fun mutate(transform: (PresetState) -> PresetState) {
        context.presetStore.edit { prefs ->
            val current = PresetState(
                presets = prefs[Keys.presetsJson]?.let { decodePresets(it) } ?: defaultPresets(),
                activePresetId = prefs[Keys.activeId]
                    ?: defaultPresets().first { it.isDefault }.id,
            )
            val next = transform(current)
            prefs[Keys.presetsJson] = encodePresets(next.presets)
            prefs[Keys.activeId] = next.activePresetId
        }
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
    val threshold = memsAccelThresholdMs2.coerceIn(SettingsLimits.memsAccelThresholdMs2)
    val fullBoost = memsFullBoostAccelMs2
        .coerceIn(SettingsLimits.memsFullBoostAccelMs2)
        .coerceAtLeast(threshold + 0.3f)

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
        memsAccelThresholdMs2 = threshold,
        memsFullBoostAccelMs2 = fullBoost,
        memsBlendBackMs = memsBlendBackMs.coerceIn(SettingsLimits.memsBlendBackMs),
    )
}

private fun encodePresets(presets: List<VehiclePreset>): String {
    val arr = JSONArray()
    presets.forEach { p ->
        arr.put(
            JSONObject()
                .put("id", p.id)
                .put("name", p.name)
                .put("isDefault", p.isDefault)
                .put("settings", encodeSettings(p.settings)),
        )
    }
    return arr.toString()
}

private fun decodePresets(json: String): List<VehiclePreset> {
    val arr = JSONArray(json)
    if (arr.length() == 0) return defaultPresets()
    return buildList {
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            add(
                VehiclePreset(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    isDefault = o.optBoolean("isDefault", false),
                    settings = decodeSettings(o.getJSONObject("settings")),
                ),
            )
        }
    }
}

private fun encodeSettings(s: RideSettings): JSONObject =
    JSONObject()
        .put("minVolumePercent", s.minVolumePercent)
        .put("maxVolumePercent", s.maxVolumePercent)
        .put("minSpeedKmh", s.minSpeedKmh.toDouble())
        .put("maxSpeedKmh", s.maxSpeedKmh.toDouble())
        .put("smoothingPercent", s.smoothingPercent)
        .put("stopDelaySeconds", s.stopDelaySeconds)
        .put("updateIntervalMs", s.updateIntervalMs)
        .put("stopSpeedKmh", s.stopSpeedKmh.toDouble())
        .put("minStopDurationSeconds", s.minStopDurationSeconds)
        .put("accelColorSensitivity", s.accelColorSensitivity.toDouble())
        .put("memsEnabled", s.memsEnabled)
        .put("memsAccelThresholdMs2", s.memsAccelThresholdMs2.toDouble())
        .put("memsFullBoostAccelMs2", s.memsFullBoostAccelMs2.toDouble())
        .put("memsBlendBackMs", s.memsBlendBackMs)

private fun decodeSettings(o: JSONObject): RideSettings {
    val d = RideSettings()
    return RideSettings(
        minVolumePercent = o.optInt("minVolumePercent", d.minVolumePercent),
        maxVolumePercent = o.optInt("maxVolumePercent", d.maxVolumePercent),
        minSpeedKmh = o.optDouble("minSpeedKmh", d.minSpeedKmh.toDouble()).toFloat(),
        maxSpeedKmh = o.optDouble("maxSpeedKmh", d.maxSpeedKmh.toDouble()).toFloat(),
        smoothingPercent = o.optInt("smoothingPercent", d.smoothingPercent),
        stopDelaySeconds = o.optInt("stopDelaySeconds", d.stopDelaySeconds),
        updateIntervalMs = o.optLong("updateIntervalMs", d.updateIntervalMs),
        stopSpeedKmh = o.optDouble("stopSpeedKmh", d.stopSpeedKmh.toDouble()).toFloat(),
        minStopDurationSeconds = o.optInt("minStopDurationSeconds", d.minStopDurationSeconds),
        accelColorSensitivity = o.optDouble("accelColorSensitivity", d.accelColorSensitivity.toDouble()).toFloat(),
        memsEnabled = o.optBoolean("memsEnabled", d.memsEnabled),
        memsAccelThresholdMs2 = o.optDouble("memsAccelThresholdMs2", d.memsAccelThresholdMs2.toDouble()).toFloat(),
        memsFullBoostAccelMs2 = o.optDouble("memsFullBoostAccelMs2", d.memsFullBoostAccelMs2.toDouble()).toFloat(),
        memsBlendBackMs = o.optInt("memsBlendBackMs", d.memsBlendBackMs),
    ).sanitized()
}
