package com.ridevolume.app.engine

import com.ridevolume.app.data.RideSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun hardAccelBoostsTowardMax() {
        val controller = VolumeController()
        controller.reset(settings)
        val decision = controller.onSample(60f, 4.0f, nowMs = 10_000L, settings = settings)
        assertEquals(100, decision.targetVolumePercent)
        assertTrue(decision.memsBoostActive)
    }

    @Test
    fun memsBoostCapsAtUserMaxVolume() {
        val capped = settings.copy(maxVolumePercent = 85)
        val controller = VolumeController()
        controller.reset(capped)
        val decision = controller.onSample(60f, 4.0f, nowMs = 10_000L, settings = capped)
        assertEquals(85, decision.targetVolumePercent)
        assertTrue(decision.targetVolumePercent <= capped.maxVolumePercent)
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

class VolumeHoldControllerTest {
    @Test
    fun manualChangeHoldsThenReleases() {
        val hold = VolumeHoldController(holdMs = 25_000L)
        hold.markApplied(8)
        hold.onObservedIndex(10, speedKmh = 40f, nowMs = 1_000L)
        assertTrue(hold.isHolding(2_000L))
        assertFalse(hold.shouldApplyAutoVolume(40f, 2_000L))
        assertTrue(hold.shouldApplyAutoVolume(40f, 27_000L))
    }

    @Test
    fun pauseAutoBlocksWrites() {
        val hold = VolumeHoldController()
        hold.setPaused(true)
        assertFalse(hold.shouldApplyAutoVolume(50f, 0L))
        hold.setPaused(false)
        assertTrue(hold.shouldApplyAutoVolume(50f, 0L))
    }
}
