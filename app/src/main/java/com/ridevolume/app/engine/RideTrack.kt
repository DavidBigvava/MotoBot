package com.ridevolume.app.engine

import android.location.Location
import com.ridevolume.app.data.RideSettings
import kotlin.math.abs
import kotlin.math.max

data class TrackPoint(
    val latitude: Double,
    val longitude: Double,
    val speedKmh: Float,
    val timestampMs: Long,
    /** Positive = accelerating, negative = braking (m/s²). */
    val accelMs2: Float,
)

data class RideStats(
    val distanceMeters: Double = 0.0,
    val elapsedMs: Long = 0L,
    val movingMs: Long = 0L,
    val stoppedMs: Long = 0L,
    val stopCount: Int = 0,
    val currentSpeedKmh: Float = 0f,
    val maxSpeedKmh: Float = 0f,
    val avgMovingSpeedKmh: Float = 0f,
    val maxAccelMs2: Float = 0f,
    val maxBrakeMs2: Float = 0f,
    val pointCount: Int = 0,
) {
    val distanceKm: Double get() = distanceMeters / 1000.0
    val elapsedSeconds: Long get() = elapsedMs / 1000L
    val movingSeconds: Long get() = movingMs / 1000L
    val stoppedSeconds: Long get() = stoppedMs / 1000L
}

/**
 * Records GPS trail, computes per-segment acceleration, and accumulates ride stats.
 */
class RideTrackRecorder {
    private val points = ArrayList<TrackPoint>(512)
    private var startedAtMs: Long = 0L
    private var lastAccepted: TrackPoint? = null
    private var distanceMeters: Double = 0.0
    private var movingMs: Long = 0L
    private var maxSpeedKmh: Float = 0f
    private var maxAccelMs2: Float = 0f
    private var maxBrakeMs2: Float = 0f

    private var belowStopSinceMs: Long? = null
    private var inStop: Boolean = false
    private var stopCount: Int = 0
    private var stoppedMs: Long = 0L
    private var currentStopStartedMs: Long? = null

    fun reset() {
        points.clear()
        startedAtMs = 0L
        lastAccepted = null
        distanceMeters = 0.0
        movingMs = 0L
        maxSpeedKmh = 0f
        maxAccelMs2 = 0f
        maxBrakeMs2 = 0f
        belowStopSinceMs = null
        inStop = false
        stopCount = 0
        stoppedMs = 0L
        currentStopStartedMs = null
    }

    fun restore(savedPoints: List<TrackPoint>, startedAt: Long, savedStats: RideStats) {
        reset()
        points.addAll(savedPoints)
        startedAtMs = if (startedAt > 0L) startedAt else savedPoints.firstOrNull()?.timestampMs ?: 0L
        lastAccepted = savedPoints.lastOrNull()
        distanceMeters = savedStats.distanceMeters
        movingMs = savedStats.movingMs
        maxSpeedKmh = savedStats.maxSpeedKmh
        maxAccelMs2 = savedStats.maxAccelMs2
        maxBrakeMs2 = savedStats.maxBrakeMs2
        stopCount = savedStats.stopCount
        stoppedMs = savedStats.stoppedMs
    }

    fun startedAt(): Long = startedAtMs

    fun snapshotPoints(): List<TrackPoint> = points.toList()

    fun stats(nowMs: Long = System.currentTimeMillis()): RideStats {
        val elapsed = if (startedAtMs == 0L) 0L else (nowMs - startedAtMs).coerceAtLeast(0L)
        val liveStopped = if (inStop) {
            val start = currentStopStartedMs ?: nowMs
            stoppedMs + (nowMs - start).coerceAtLeast(0L)
        } else {
            stoppedMs
        }
        val avg = if (movingMs > 0L) {
            (distanceMeters / (movingMs / 1000.0) * 3.6).toFloat()
        } else {
            0f
        }
        return RideStats(
            distanceMeters = distanceMeters,
            elapsedMs = elapsed,
            movingMs = movingMs,
            stoppedMs = liveStopped,
            stopCount = stopCount,
            currentSpeedKmh = lastAccepted?.speedKmh ?: 0f,
            maxSpeedKmh = maxSpeedKmh,
            avgMovingSpeedKmh = avg,
            maxAccelMs2 = maxAccelMs2,
            maxBrakeMs2 = maxBrakeMs2,
            pointCount = points.size,
        )
    }

    fun onLocation(
        location: Location,
        speedKmh: Float,
        nowMs: Long,
        settings: RideSettings,
    ): TrackPoint? {
        if (startedAtMs == 0L) {
            startedAtMs = nowMs
        }

        val accuracyOk = !location.hasAccuracy() || location.accuracy <= MAX_ACCURACY_M
        if (!accuracyOk) return null

        val prev = lastAccepted
        if (prev != null) {
            val dt = (nowMs - prev.timestampMs).coerceAtLeast(1L)
            if (dt < MIN_SAMPLE_MS) return null

            val results = FloatArray(1)
            Location.distanceBetween(
                prev.latitude,
                prev.longitude,
                location.latitude,
                location.longitude,
                results,
            )
            val stepM = results[0].toDouble()
            // Ignore teleport jumps; allow near-zero when stopped.
            if (stepM > MAX_JUMP_M) return null
            if (stepM < MIN_STEP_M && speedKmh < settings.stopSpeedKmh) {
                // Still update stop state while nearly stationary.
                updateStopState(speedKmh, nowMs, settings)
                val held = prev.copy(
                    speedKmh = speedKmh,
                    timestampMs = nowMs,
                    accelMs2 = 0f,
                )
                // Don't add another map point; refresh last for stats display.
                lastAccepted = held
                return null
            }

            val v0 = prev.speedKmh / 3.6f
            val v1 = speedKmh / 3.6f
            val accel = ((v1 - v0) / (dt / 1000f)).coerceIn(-12f, 12f)

            if (stepM >= MIN_STEP_M) {
                distanceMeters += stepM
            }
            if (speedKmh > settings.stopSpeedKmh) {
                movingMs += dt
            }

            maxSpeedKmh = max(maxSpeedKmh, speedKmh)
            if (accel > 0f) maxAccelMs2 = max(maxAccelMs2, accel)
            if (accel < 0f) maxBrakeMs2 = max(maxBrakeMs2, abs(accel))

            updateStopState(speedKmh, nowMs, settings)

            val point = TrackPoint(
                latitude = location.latitude,
                longitude = location.longitude,
                speedKmh = speedKmh,
                timestampMs = nowMs,
                accelMs2 = accel,
            )
            append(point)
            return point
        }

        updateStopState(speedKmh, nowMs, settings)
        val first = TrackPoint(
            latitude = location.latitude,
            longitude = location.longitude,
            speedKmh = speedKmh,
            timestampMs = nowMs,
            accelMs2 = 0f,
        )
        maxSpeedKmh = max(maxSpeedKmh, speedKmh)
        append(first)
        return first
    }

    private fun updateStopState(speedKmh: Float, nowMs: Long, settings: RideSettings) {
        val threshold = settings.stopSpeedKmh
        val minStopMs = settings.minStopDurationSeconds * 1000L

        if (speedKmh <= threshold) {
            if (belowStopSinceMs == null) belowStopSinceMs = nowMs
            val elapsed = nowMs - (belowStopSinceMs ?: nowMs)
            if (!inStop && elapsed >= minStopMs) {
                inStop = true
                stopCount += 1
                currentStopStartedMs = belowStopSinceMs
            }
        } else {
            if (inStop) {
                val start = currentStopStartedMs ?: belowStopSinceMs ?: nowMs
                stoppedMs += (nowMs - start).coerceAtLeast(0L)
                inStop = false
                currentStopStartedMs = null
            }
            belowStopSinceMs = null
        }
    }

    private fun append(point: TrackPoint) {
        points.add(point)
        lastAccepted = point
        // Bound memory (~2h at 1 Hz).
        if (points.size > MAX_POINTS) {
            val drop = points.size - MAX_POINTS
            points.subList(0, drop).clear()
        }
    }

    companion object {
        private const val MAX_POINTS = 8_000
        private const val MAX_ACCURACY_M = 40f
        private const val MIN_SAMPLE_MS = 250L
        private const val MIN_STEP_M = 1.5
        private const val MAX_JUMP_M = 80.0
    }
}

/** Map acceleration (m/s²) to ARGB color: green brake → yellow → red accel. */
fun accelToColorArgb(accelMs2: Float, sensitivity: Float): Int {
    val scale = sensitivity.coerceIn(0.5f, 4f)
    val t = (accelMs2 / scale).coerceIn(-1f, 1f)
    return when {
        t < 0f -> lerpColor(0xFF3DDC97.toInt(), 0xFFF5A623.toInt(), t + 1f)
        else -> lerpColor(0xFFF5A623.toInt(), 0xFFFF5A5A.toInt(), t)
    }
}

private fun lerpColor(from: Int, to: Int, t: Float): Int {
    val f = t.coerceIn(0f, 1f)
    val a = 255
    val r = ((from shr 16) and 0xFF) + ((((to shr 16) and 0xFF) - ((from shr 16) and 0xFF)) * f).toInt()
    val g = ((from shr 8) and 0xFF) + ((((to shr 8) and 0xFF) - ((from shr 8) and 0xFF)) * f).toInt()
    val b = (from and 0xFF) + (((to and 0xFF) - (from and 0xFF)) * f).toInt()
    return (a shl 24) or (r shl 16) or (g shl 8) or b
}
