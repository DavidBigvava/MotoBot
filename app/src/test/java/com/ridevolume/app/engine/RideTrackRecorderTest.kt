package com.ridevolume.app.engine

import com.ridevolume.app.data.RideSettings
import org.junit.Assert.assertEquals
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
    }
}
