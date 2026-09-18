package com.ridevolume.app.service

import com.ridevolume.app.data.SavedRide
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
    val gpsVolumePercent: Int = 0,
    val forwardAccelMs2: Float = 0f,
    val memsBoostActive: Boolean = false,
    val waitingForStopDelay: Boolean = false,
    val lastError: String? = null,
    val trackPoints: List<TrackPoint> = emptyList(),
    val stats: RideStats = RideStats(),
    val lastFinishedStats: RideStats? = null,
    val selectedHistoryRideId: String? = null,
    val followCameraTick: Long = 0L,
    val activePresetName: String = "Honda Smart 125",
)

object RideRuntimeState {
    private val _state = MutableStateFlow(RideUiState())
    val state: StateFlow<RideUiState> = _state.asStateFlow()

    fun ensureInitialized() = Unit

    fun seedVolume(percent: Int) {
        if (!_state.value.isRunning) {
            _state.value = _state.value.copy(volumePercent = percent.coerceIn(0, 100))
        }
    }

    fun setActivePresetName(name: String) {
        _state.value = _state.value.copy(activePresetName = name)
    }

    fun beginRide(presetName: String) {
        _state.value = _state.value.copy(
            isRunning = true,
            lastError = null,
            trackPoints = emptyList(),
            stats = RideStats(),
            waitingForStopDelay = false,
            memsBoostActive = false,
            forwardAccelMs2 = 0f,
            selectedHistoryRideId = null,
            activePresetName = presetName,
        )
    }

    fun updateTelemetry(
        rawSpeedKmh: Float,
        smoothedSpeedKmh: Float,
        volumePercent: Int,
        gpsVolumePercent: Int,
        forwardAccelMs2: Float,
        memsBoostActive: Boolean,
        waitingForStopDelay: Boolean,
        trackPoints: List<TrackPoint>,
        stats: RideStats,
    ) {
        _state.value = _state.value.copy(
            isRunning = true,
            rawSpeedKmh = rawSpeedKmh,
            smoothedSpeedKmh = smoothedSpeedKmh,
            volumePercent = volumePercent,
            gpsVolumePercent = gpsVolumePercent,
            forwardAccelMs2 = forwardAccelMs2,
            memsBoostActive = memsBoostActive,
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

    fun markStopped(finished: RideStats? = null, points: List<TrackPoint>? = null) {
        val current = _state.value
        _state.value = current.copy(
            isRunning = false,
            waitingForStopDelay = false,
            memsBoostActive = false,
            lastFinishedStats = finished ?: current.stats.takeIf { it.pointCount > 0 },
            stats = finished ?: current.stats,
            trackPoints = points ?: current.trackPoints,
        )
    }

    fun selectHistoryRide(ride: SavedRide?) {
        _state.value = if (ride == null) {
            _state.value.copy(selectedHistoryRideId = null)
        } else {
            _state.value.copy(
                selectedHistoryRideId = ride.id,
                trackPoints = ride.points,
                stats = ride.stats,
                lastFinishedStats = ride.stats,
            )
        }
    }
}
