package com.ridevolume.app.engine

/**
 * Holds auto-volume after a manual hardware/helmet change, or while Pause Auto is on.
 * A hold lasts [holdMs] or until the speed band (10 km/h) changes.
 */
class VolumeHoldController(
    private val holdMs: Long = 25_000L,
) {
    var paused: Boolean = false
        private set

    private var holdUntilMs: Long = 0L
    private var lastAppliedIndex: Int? = null
    private var holdSpeedBand: Int = Int.MIN_VALUE

    fun setPaused(paused: Boolean) {
        this.paused = paused
        if (!paused) {
            holdUntilMs = 0L
        }
    }

    fun reset() {
        paused = false
        holdUntilMs = 0L
        lastAppliedIndex = null
        holdSpeedBand = Int.MIN_VALUE
    }

    fun onObservedIndex(currentIndex: Int, speedKmh: Float, nowMs: Long) {
        val last = lastAppliedIndex ?: return
        if (currentIndex != last) {
            holdUntilMs = nowMs + holdMs
            holdSpeedBand = speedBand(speedKmh)
            lastAppliedIndex = currentIndex
        }
    }

    fun shouldApplyAutoVolume(speedKmh: Float, nowMs: Long): Boolean {
        if (paused) return false
        if (nowMs >= holdUntilMs) return true
        return speedBand(speedKmh) != holdSpeedBand
    }

    fun isHolding(nowMs: Long): Boolean = paused || nowMs < holdUntilMs

    fun markApplied(index: Int) {
        lastAppliedIndex = index
    }

    fun lastApplied(): Int? = lastAppliedIndex

    private fun speedBand(speedKmh: Float): Int = (speedKmh / 10f).toInt()
}
