package com.ridevolume.app.engine

import com.ridevolume.app.data.RideSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VolumeControllerTest {

    private val settings = RideSettings(
        minVolumePercent = 40,
        maxVolumePercent = 100,
        minSpeedKmh = 20f,
        maxSpeedKmh = 100f,
        smoothingPercent = 0,
        stopDelaySeconds = 5,
        memsEnabled = true,
        memsAccelThresholdMs2 = 1.5f,
        memsFullBoostAccelMs2 = 4.0f,
        memsBlendBackMs = 1000,
    )

    @Test
    fun midSpeedMapsLinearlyWithoutAccel() {
        val controller = VolumeController()
        controller.reset(settings)
        val decision = controller.onSample(60f, 0f, nowMs = 10_000L, settings = settings)
        assertEquals(70, decision.targetVolumePercent)
        assertEquals(70, decision.gpsVolumePercent)
    }

    @Test
    fun hardAccelBoostsToward100() {
        val controller = VolumeController()
        controller.reset(settings)
        val decision = controller.onSample(60f, 4.0f, nowMs = 10_000L, settings = settings)
        assertEquals(100, decision.targetVolumePercent)
        assertTrue(decision.memsBoostActive)
    }

    @Test
    fun stopDelayHoldsThenDrops() {
        val controller = VolumeController()
        controller.reset(settings)
        controller.onSample(80f, 0f, nowMs = 0L, settings = settings)

        val holding = controller.onSample(0f, 0f, nowMs = 1_000L, settings = settings)
        assertTrue(holding.waitingForStopDelay)
        assertEquals(85, holding.targetVolumePercent)

        val dropped = controller.onSample(0f, 0f, nowMs = 6_000L, settings = settings)
        assertEquals(40, dropped.targetVolumePercent)
    }
}
