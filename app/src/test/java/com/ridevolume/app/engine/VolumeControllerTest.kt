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
    )

    @Test
    fun midSpeedMapsLinearly() {
        val controller = VolumeController()
        controller.reset(settings)
        // Warm past stop delay while moving
        val decision = controller.onSpeedSample(60f, nowMs = 10_000L, settings = settings)
        assertEquals(70, decision.targetVolumePercent)
    }

    @Test
    fun aboveMaxStaysAtMax() {
        val controller = VolumeController()
        controller.reset(settings)
        val decision = controller.onSpeedSample(140f, nowMs = 10_000L, settings = settings)
        assertEquals(100, decision.targetVolumePercent)
    }

    @Test
    fun stopDelayHoldsThenDrops() {
        val controller = VolumeController()
        controller.reset(settings)
        controller.onSpeedSample(80f, nowMs = 0L, settings = settings)

        val holding = controller.onSpeedSample(0f, nowMs = 1_000L, settings = settings)
        assertTrue(holding.waitingForStopDelay)
        assertEquals(85, holding.targetVolumePercent) // held from previous target (approx)

        val dropped = controller.onSpeedSample(0f, nowMs = 6_000L, settings = settings)
        assertEquals(40, dropped.targetVolumePercent)
    }
}
