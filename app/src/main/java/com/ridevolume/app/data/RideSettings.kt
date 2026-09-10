package com.ridevolume.app.data

/**
 * All user-tunable Ride Volume settings.
 * Defaults match the mixed city/highway + mid-to-loud plan.
 */
data class RideSettings(
    val minVolumePercent: Int = 40,
    val maxVolumePercent: Int = 100,
    val minSpeedKmh: Float = 20f,
    val maxSpeedKmh: Float = 100f,
    /** 0 = no smoothing, 100 = very heavy GPS smoothing */
    val smoothingPercent: Int = 45,
    /** Seconds below min speed before volume eases toward minimum */
    val stopDelaySeconds: Int = 5,
    /** How often GPS is requested, in milliseconds */
    val updateIntervalMs: Long = 1000L,
    /** Speed at or below this counts toward a traffic/stop event */
    val stopSpeedKmh: Float = 5f,
    /** How long you must stay slow before it counts as a stop */
    val minStopDurationSeconds: Int = 4,
    /** Trail color sensitivity: higher = need stronger accel for full red */
    val accelColorSensitivity: Float = 2.0f,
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
}
