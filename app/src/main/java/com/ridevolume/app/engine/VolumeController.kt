package com.ridevolume.app.engine

import com.ridevolume.app.data.RideSettings
import kotlin.math.roundToInt

/**
 * GPS speed → baseline volume, with MEMS acceleration boost capped at the rider's max volume.
 */
class VolumeController {
    private var smoothedSpeedKmh: Float = 0f
    private var belowMinSinceMs: Long? = null
    private var lastTargetPercent: Int = 40
    private var boostActive = false
    private var boostEndedAtMs: Long? = null
    private var volumeAtBoostEnd: Int = 40

    fun reset(settings: RideSettings) {
        smoothedSpeedKmh = 0f
        belowMinSinceMs = null
        lastTargetPercent = settings.minVolumePercent
        boostActive = false
        boostEndedAtMs = null
        volumeAtBoostEnd = settings.minVolumePercent
    }

    fun onSample(
        rawSpeedKmh: Float,
        forwardAccelMs2: Float,
        nowMs: Long,
        settings: RideSettings,
    ): VolumeDecision {
        val alpha = smoothingAlpha(settings.smoothingPercent)
        smoothedSpeedKmh = if (smoothedSpeedKmh == 0f && rawSpeedKmh == 0f) {
            0f
        } else {
            alpha * rawSpeedKmh + (1f - alpha) * smoothedSpeedKmh
        }

        val belowMin = smoothedSpeedKmh <= settings.minSpeedKmh
        if (belowMin) {
            if (belowMinSinceMs == null) belowMinSinceMs = nowMs
        } else {
            belowMinSinceMs = null
        }

        val delayMs = settings.stopDelaySeconds * 1000L
        val delayElapsed = belowMinSinceMs?.let { nowMs - it >= delayMs } == true

        val gpsVolume = when {
            !belowMin -> linearVolume(smoothedSpeedKmh, settings)
            delayElapsed || settings.stopDelaySeconds == 0 -> settings.minVolumePercent
            else -> lastTargetPercent
        }.coerceIn(settings.minVolumePercent, settings.maxVolumePercent)

        val accel = forwardAccelMs2.coerceAtLeast(0f)
        val inBoost = settings.memsEnabled && accel >= settings.memsAccelThresholdMs2

        val target = if (inBoost) {
            boostActive = true
            boostEndedAtMs = null
            val span = (settings.memsFullBoostAccelMs2 - settings.memsAccelThresholdMs2)
                .coerceAtLeast(0.1f)
            val t = ((accel - settings.memsAccelThresholdMs2) / span).coerceIn(0f, 1f)
            val maxVol = settings.maxVolumePercent
            // Quick accel → up to the rider's max volume, scaled by how hard you accelerate.
            (gpsVolume + t * (maxVol - gpsVolume)).roundToInt().coerceIn(gpsVolume, maxVol)
        } else if (boostActive) {
            // Transition: blend from boost volume back to GPS over memsBlendBackMs.
            if (boostEndedAtMs == null) {
                boostEndedAtMs = nowMs
                volumeAtBoostEnd = lastTargetPercent
            }
            val blendMs = settings.memsBlendBackMs.coerceAtLeast(1)
            val elapsed = nowMs - (boostEndedAtMs ?: nowMs)
            if (elapsed >= blendMs) {
                boostActive = false
                boostEndedAtMs = null
                gpsVolume
            } else {
                val t = elapsed.toFloat() / blendMs
                (volumeAtBoostEnd + t * (gpsVolume - volumeAtBoostEnd)).roundToInt()
            }
        } else {
            gpsVolume
        }.coerceIn(settings.minVolumePercent, settings.maxVolumePercent)

        lastTargetPercent = target

        return VolumeDecision(
            rawSpeedKmh = rawSpeedKmh,
            smoothedSpeedKmh = smoothedSpeedKmh,
            targetVolumePercent = target,
            waitingForStopDelay = belowMin && !delayElapsed && settings.stopDelaySeconds > 0,
            forwardAccelMs2 = accel,
            memsBoostActive = inBoost || (boostActive && boostEndedAtMs != null),
            gpsVolumePercent = gpsVolume,
        )
    }

    private fun linearVolume(speedKmh: Float, settings: RideSettings): Int {
        val span = (settings.maxSpeedKmh - settings.minSpeedKmh).coerceAtLeast(0.1f)
        val t = ((speedKmh - settings.minSpeedKmh) / span).coerceIn(0f, 1f)
        val volSpan = (settings.maxVolumePercent - settings.minVolumePercent).toFloat()
        return (settings.minVolumePercent + t * volSpan).roundToInt()
    }

    private fun smoothingAlpha(smoothingPercent: Int): Float {
        val t = smoothingPercent.coerceIn(0, 100) / 100f
        return 1f - t * 0.95f
    }
}

data class VolumeDecision(
    val rawSpeedKmh: Float,
    val smoothedSpeedKmh: Float,
    val targetVolumePercent: Int,
    val waitingForStopDelay: Boolean,
    val forwardAccelMs2: Float = 0f,
    val memsBoostActive: Boolean = false,
    val gpsVolumePercent: Int = 0,
)
