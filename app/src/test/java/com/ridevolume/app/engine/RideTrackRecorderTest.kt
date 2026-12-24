package com.ridevolume.app.engine

import com.ridevolume.app.data.RideSettings
import com.ridevolume.app.data.maintenance.BikeMaintenanceState
import com.ridevolume.app.data.maintenance.MaintenanceBikeId
import com.ridevolume.app.data.maintenance.defaultPartsFor
import com.ridevolume.app.data.maintenance.evaluatePart
import com.ridevolume.app.service.RideRuntimeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RideTrackRecorderTest {

    @Test
    fun accelColorBrakesGreenAccelRed() {
        val brake = accelToColorArgb(-2f, sensitivity = 2f)
        val accel = accelToColorArgb(2f, sensitivity = 2f)
        val brakeG = (brake shr 8) and 0xFF
        val accelR = (accel shr 16) and 0xFF
        assertTrue(brakeG > 150)
        assertTrue(accelR > 150)
    }

    @Test
    fun emptyStatsStartAtZero() {
        val recorder = RideTrackRecorder()
        val stats = recorder.stats(1_000L)
        assertEquals(0.0, stats.distanceMeters, 0.01)
        assertEquals(0, stats.stopCount)
    }

    @Test
    fun settingsDefaultsIncludeMapFields() {
        val s = RideSettings()
        assertEquals(5f, s.stopSpeedKmh, 0.01f)
        assertEquals(4, s.minStopDurationSeconds)
        assertEquals(2.0f, s.accelColorSensitivity, 0.01f)
        assertEquals(true, s.memsEnabled)
        assertEquals(1.5f, s.memsAccelThresholdMs2, 0.01f)
        assertEquals(35, s.minVolumePercent)
        assertEquals(85, s.maxVolumePercent)
    }

    @Test
    fun restoreKeepsSavedTrail() {
        val recorder = RideTrackRecorder()
        val points = listOf(
            TrackPoint(41.7, 44.8, 20f, 1_000L, 0f),
            TrackPoint(41.71, 44.81, 30f, 2_000L, 0.4f),
        )
        recorder.restore(points, 1_000L, RideStats(distanceMeters = 1200.0, pointCount = 2, maxSpeedKmh = 30f))
        assertEquals(2, recorder.snapshotPoints().size)
        assertEquals(1200.0, recorder.stats(3_000L).distanceMeters, 0.01)
        assertEquals(1_000L, recorder.startedAt())
    }
}

class MaintenanceModelsTest {
    @Test
    fun hondaDefaultsAreCvtScooterItems() {
        val ids = defaultPartsFor(MaintenanceBikeId.HondaSmart125).map { it.id }
        assertTrue(ids.contains("engine_oil"))
        assertTrue(ids.contains("gear_oil"))
        assertTrue(ids.contains("cvt_belt"))
        assertTrue(ids.contains("air_filter"))
        assertTrue(ids.contains("spark_plug"))
        assertTrue(ids.contains("brakes"))
        assertTrue(ids.contains("tires"))
        assertTrue(ids.contains("battery"))
        assertFalse(ids.contains("chain_lube"))
        assertFalse(ids.contains("chain_change"))
    }

    @Test
    fun neverLoggedIsBaselineNotDueSoon() {
        val part = defaultPartsFor(MaintenanceBikeId.HondaSmart125).first()
        val status = evaluatePart(part, BikeMaintenanceState(MaintenanceBikeId.HondaSmart125.name))
        assertTrue(status.needsBaseline)
        assertFalse(status.dueSoon)
        assertFalse(status.overdue)
    }
}

class RideRuntimeStateTest {
    @Test
    fun historySelectionIgnoredWhileRunning() {
        RideRuntimeState.beginRide("Honda Smart 125")
        RideRuntimeState.selectHistoryRide(
            com.ridevolume.app.data.SavedRide(
                id = "ride_x",
                startedAtMs = 1L,
                endedAtMs = 2L,
                presetName = "Honda Smart 125",
                stats = RideStats(distanceMeters = 5000.0, pointCount = 3),
                points = listOf(TrackPoint(1.0, 2.0, 10f, 1L, 0f)),
            ),
        )
        assertEquals(null, RideRuntimeState.state.value.selectedHistoryRideId)
        assertTrue(RideRuntimeState.state.value.trackPoints.isEmpty())
        RideRuntimeState.markStopped()
    }
}
