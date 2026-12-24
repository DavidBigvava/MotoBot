package com.ridevolume.app.engine

import android.content.Context
import kotlinx.coroutines.delay

object MemsCalibrator {
    /**
     * Sit-still sample: raise the boost threshold above handlebar noise.
     * Returns a threshold in m/s² within the settings limits.
     */
    suspend fun calibrateSitStill(context: Context, sampleMs: Long = 3_000L): Float {
        val reader = AccelSensorReader(context)
        if (!reader.hasSensor()) return 1.5f
        reader.start()
        delay(350)
        val samples = ArrayList<Float>(40)
        val steps = (sampleMs / 100L).toInt().coerceAtLeast(10)
        repeat(steps) {
            delay(100)
            samples += reader.currentForwardAccelMs2()
        }
        reader.stop()
        if (samples.isEmpty()) return 1.5f
        val sorted = samples.sorted()
        val idx = ((sorted.size - 1) * 0.95f).toInt().coerceIn(0, sorted.lastIndex)
        val p95 = sorted[idx]
        return (p95 * 1.5f + 0.4f).coerceIn(0.8f, 4.5f)
    }
}
