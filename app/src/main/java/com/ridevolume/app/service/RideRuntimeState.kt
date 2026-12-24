package com.ridevolume.app.service

import com.ridevolume.app.data.SavedRide
import com.ridevolume.app.engine.RideStats
import com.ridevolume.app.engine.TrackPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class GpsFixStatus {
    Waiting,
    Weak,
    Ok,
}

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
    val gpsStatus: GpsFixStatus = GpsFixStatus.Waiting,
    val gpsAccuracyM: Float? = null,
    val autoVolumePaused: Boolean = false,
    val volumeHoldActive: Boolean = false,
    val musicPlaying: Boolean = false,
    val lastRideKmAdded: Int = 0,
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

    fun beginRide(presetName: String, resume: Boolean = false) {
        val current = _state.value
        _state.value = if (resume) {
            current.copy(
                isRunning = true,
                lastError = null,
                selectedHistoryRideId = null,
                activePresetName = presetName,
            )
        } else {
            current.copy(
                isRunning = true,
                lastError = null,
                trackPoints = emptyList(),
                stats = RideStats(),
                waitingForStopDelay = false,
                memsBoostActive = false,
                forwardAccelMs2 = 0f,
                selectedHistoryRideId = null,
                activePresetName = presetName,
                gpsStatus = GpsFixStatus.Waiting,
                gpsAccuracyM = null,
                autoVolumePaused = false,
                volumeHoldActive = false,
                lastRideKmAdded = 0,
            )
        }
    }

    fun restoreRunning(
        presetName: String,
        points: List<TrackPoint>,
        stats: RideStats,
    ) {
        _state.value = _state.value.copy(
            isRunning = true,
            lastError = null,
            trackPoints = points,
            stats = stats,
            selectedHistoryRideId = null,
            activePresetName = presetName,
            gpsStatus = if (points.isEmpty()) GpsFixStatus.Waiting else GpsFixStatus.Ok,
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
        gpsStatus: GpsFixStatus,
        gpsAccuracyM: Float?,
        autoVolumePaused: Boolean,
        volumeHoldActive: Boolean,
        musicPlaying: Boolean,
    ) {
        if (_state.value.selectedHistoryRideId != null && !_state.value.isRunning) {
            // History overlay owns the map until cleared.
        }
        _state.value = _state.value.copy(
            isRunning = true,
            rawSpeedKmh = rawSpeedKmh,
            smoothedSpeedKmh = smoothedSpeedKmh,
            volumePercent = volumePercent,
            gpsVolumePercent = gpsVolumePercent,
            forwardAccelMs2 = forwardAccelMs2,
            memsBoostActive = memsBoostActive,
            waitingForStopDelay = waitingForStopDelay,
            trackPoints = if (_state.value.selectedHistoryRideId != null && !_state.value.isRunning) {
                _state.value.trackPoints
            } else {
                trackPoints
            },
            stats = stats,
            lastError = null,
            followCameraTick = System.currentTimeMillis(),
            gpsStatus = gpsStatus,
            gpsAccuracyM = gpsAccuracyM,
            autoVolumePaused = autoVolumePaused,
            volumeHoldActive = volumeHoldActive,
            musicPlaying = musicPlaying,
            selectedHistoryRideId = null,
        )
    }

    fun setError(message: String) {
        _state.value = _state.value.copy(lastError = message)
    }

    fun setAutoVolumePaused(paused: Boolean) {
        _state.value = _state.value.copy(autoVolumePaused = paused)
    }

    fun setLastRideKmAdded(km: Int) {
        _state.value = _state.value.copy(lastRideKmAdded = km)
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
            autoVolumePaused = false,
            volumeHoldActive = false,
            gpsStatus = GpsFixStatus.Waiting,
        )
    }

    fun selectHistoryRide(ride: SavedRide?) {
        val current = _state.value
        if (current.isRunning) {
            // Never replace the live trail while a ride is recording.
            return
        }
        _state.value = if (ride == null) {
            current.copy(selectedHistoryRideId = null)
        } else {
            current.copy(
                selectedHistoryRideId = ride.id,
                trackPoints = ride.points,
                stats = ride.stats,
                lastFinishedStats = ride.stats,
                smoothedSpeedKmh = ride.points.lastOrNull()?.speedKmh ?: 0f,
            )
        }
    }
}
