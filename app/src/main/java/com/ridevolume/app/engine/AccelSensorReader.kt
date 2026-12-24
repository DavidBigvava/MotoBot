package com.ridevolume.app.engine

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.sqrt

/**
 * Reads MEMS linear acceleration (gravity-removed when available)
 * and exposes a smoothed positive "forward accel" magnitude for volume boost.
 */
class AccelSensorReader(context: Context) : SensorEventListener {
    private val sensorManager =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val linear = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    private val accel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    @Volatile
    private var forwardAccelMs2: Float = 0f

    fun start() {
        val sensor = linear ?: accel ?: return
        sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
    }

    fun stop() {
        sensorManager.unregisterListener(this)
        forwardAccelMs2 = 0f
    }

    fun currentForwardAccelMs2(): Float = forwardAccelMs2

    fun hasSensor(): Boolean = linear != null || accel != null

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return
        val ax = event.values.getOrNull(0) ?: 0f
        val ay = event.values.getOrNull(1) ?: 0f
        val az = event.values.getOrNull(2) ?: 0f

        val magnitude = if (event.sensor.type == Sensor.TYPE_LINEAR_ACCELERATION) {
            sqrt(ax * ax + ay * ay + az * az)
        } else {
            // Rough gravity remove: deviation from ~9.81
            val mag = sqrt(ax * ax + ay * ay + az * az)
            (mag - SensorManager.GRAVITY_EARTH).coerceAtLeast(0f)
        }

        // Light low-pass so vibration doesn't constantly trip boost.
        forwardAccelMs2 = 0.65f * forwardAccelMs2 + 0.35f * magnitude
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
