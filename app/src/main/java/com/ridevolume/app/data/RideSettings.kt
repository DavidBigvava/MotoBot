package com.ridevolume.app.data

/**
 * Per-bike settings. Defaults = quieter moped / city profile.
 */
data class RideSettings(
    val minVolumePercent: Int = 35,
    val maxVolumePercent: Int = 85,
    val minSpeedKmh: Float = 15f,
    val maxSpeedKmh: Float = 60f,
    val smoothingPercent: Int = 45,
    val stopDelaySeconds: Int = 5,
    val updateIntervalMs: Long = 1000L,
    val stopSpeedKmh: Float = 5f,
    val minStopDurationSeconds: Int = 4,
    val accelColorSensitivity: Float = 2.0f,
    val memsEnabled: Boolean = true,
    val memsAccelThresholdMs2: Float = 1.5f,
    val memsFullBoostAccelMs2: Float = 4.0f,
    val memsBlendBackMs: Int = 1000,
)

data class VehiclePreset(
    val id: String,
    val name: String,
    val isDefault: Boolean = false,
    val settings: RideSettings = RideSettings(),
)

object SettingsLimits {
    val volumePercent = 0..100
    val speedKmh = 0f..200f
    val smoothingPercent = 0..100
    val stopDelaySeconds = 0..30
    val updateIntervalMsOptions = listOf(500L, 1000L, 2000L, 3000L)
    val stopSpeedKmh = 0f..20f
    val minStopDurationSeconds = 1..15
    val accelColorSensitivity = 0.5f..4f
    val memsAccelThresholdMs2 = 0.5f..5f
    val memsFullBoostAccelMs2 = 1.5f..10f
    val memsBlendBackMs = 200..3000
}

fun defaultPresets(): List<VehiclePreset> = listOf(
    VehiclePreset(
        id = "preset_moped",
        name = "Honda Smart 125",
        isDefault = true,
        settings = RideSettings(),
    ),
    VehiclePreset(
        id = "preset_kawasaki",
        name = "Kawasaki Ninja 400",
        isDefault = false,
        settings = RideSettings(
            minVolumePercent = 45,
            maxVolumePercent = 100,
            minSpeedKmh = 25f,
            maxSpeedKmh = 110f,
            memsAccelThresholdMs2 = 1.8f,
            memsFullBoostAccelMs2 = 5.0f,
        ),
    ),
)
