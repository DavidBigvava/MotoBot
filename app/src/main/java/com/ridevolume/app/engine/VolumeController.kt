package com.ridevolume.app.engine

import com.ridevolume.app.data.RideSettings
import kotlin.math.roundToInt

/**
 * Maps GPS speed to media volume percent with linear curve,
 * exponential smoothing, and delayed drop when below min speed.
 */
class VolumeController {
    private var smoothedSpeedKmh: Float = 0f
    private var belowMinSinceMs: Long? = null
    private var lastTargetPercent: Int = 40

    fun reset(settings: RideSettings) {
        smoothedSpeedKmh = 0f
        belowMinSinceMs = null
        lastTargetPercent = settings.minVolumePercent
    }

    fun onSpeedSample(
        rawSpeedKmh: Float,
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
            if (belowMinSinceMs == null) {
                belowMinSinceMs = nowMs
            }
        } else {
            belowMinSinceMs = null
        }

        val delayMs = settings.stopDelaySeconds * 1000L
        val delayElapsed = belowMinSinceMs?.let { nowMs - it >= delayMs } == true

        val target = when {
            !belowMin -> linearVolume(smoothedSpeedKmh, settings)
            delayElapsed || settings.stopDelaySeconds == 0 -> settings.minVolumePercent
            else -> lastTargetPercent // hold until delay passes
        }.coerceIn(settings.minVolumePercent, settings.maxVolumePercent)

        lastTargetPercent = target

        return VolumeDecision(
            rawSpeedKmh = rawSpeedKmh,
            smoothedSpeedKmh = smoothedSpeedKmh,
            targetVolumePercent = target,
            waitingForStopDelay = belowMin && !delayElapsed && settings.stopDelaySeconds > 0,
        )
    }

    private fun linearVolume(speedKmh: Float, settings: RideSettings): Int {
        val span = (settings.maxSpeedKmh - settings.minSpeedKmh).coerceAtLeast(0.1f)
        val t = ((speedKmh - settings.minSpeedKmh) / span).coerceIn(0f, 1f)
        val volSpan = (settings.maxVolumePercent - settings.minVolumePercent).toFloat()
        return (settings.minVolumePercent + t * volSpan).roundToInt()
    }

    private fun smoothingAlpha(smoothingPercent: Int): Float {
        // 0% smoothing => follow GPS immediately (alpha 1)
        // 100% => very sticky (alpha ~0.05)
        val t = smoothingPercent.coerceIn(0, 100) / 100f
        return 1f - t * 0.95f
    }
}

data class VolumeDecision(
    val rawSpeedKmh: Float,
    val smoothedSpeedKmh: Float,
    val targetVolumePercent: Int,
    val waitingForStopDelay: Boolean,
)
