package com.ridevolume.app.service

import com.ridevolume.app.engine.RideStats
import com.ridevolume.app.engine.TrackPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class RideUiState(
    val isRunning: Boolean = false,
    val rawSpeedKmh: Float = 0f,
    val smoothedSpeedKmh: Float = 0f,
    val volumePercent: Int = 0,
    val waitingForStopDelay: Boolean = false,
    val lastError: String? = null,
    val trackPoints: List<TrackPoint> = emptyList(),
    val stats: RideStats = RideStats(),
    val lastFinishedStats: RideStats? = null,
    val followCameraTick: Long = 0L,
)

object RideRuntimeState {
    private val _state = MutableStateFlow(RideUiState())
    val state: StateFlow<RideUiState> = _state.asStateFlow()

    fun ensureInitialized() {
        // no-op; object creation is enough
    }

    fun seedVolume(percent: Int) {
        if (!_state.value.isRunning) {
            _state.value = _state.value.copy(volumePercent = percent.coerceIn(0, 100))
        }
    }

    fun beginRide() {
        _state.value = _state.value.copy(
            isRunning = true,
            lastError = null,
            trackPoints = emptyList(),
            stats = RideStats(),
            waitingForStopDelay = false,
        )
    }

    fun setRunning(running: Boolean) {
        _state.value = _state.value.copy(
            isRunning = running,
            lastError = if (running) null else _state.value.lastError,
        )
    }

    fun updateTelemetry(
        rawSpeedKmh: Float,
        smoothedSpeedKmh: Float,
        volumePercent: Int,
        waitingForStopDelay: Boolean,
        trackPoints: List<TrackPoint>,
        stats: RideStats,
    ) {
        _state.value = _state.value.copy(
            isRunning = true,
            rawSpeedKmh = rawSpeedKmh,
            smoothedSpeedKmh = smoothedSpeedKmh,
            volumePercent = volumePercent,
            waitingForStopDelay = waitingForStopDelay,
            trackPoints = trackPoints,
            stats = stats,
            lastError = null,
            followCameraTick = System.currentTimeMillis(),
        )
    }

    fun setError(message: String) {
        _state.value = _state.value.copy(lastError = message)
    }

    fun markStopped(finished: RideStats? = null) {
        val current = _state.value
        _state.value = current.copy(
            isRunning = false,
            waitingForStopDelay = false,
            lastFinishedStats = finished ?: current.stats.takeIf { it.pointCount > 0 },
            stats = finished ?: current.stats,
        )
    }
}
