package com.example.hobbycards

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import kotlin.math.sqrt

/**
 * Calls [onBump] when the device feels a sharp knock, like two devices being
 * bumped together. Waving the phone around doesn't count; it has to be a spike.
 */
class BumpDetector(context: Context, private val onBump: () -> Unit) : SensorEventListener {

    companion object {
        /** Spike in m/s² (gravity removed) that counts as a bump. Raise if it triggers too easily. */
        const val THRESHOLD = 13f

        /** Ignore further spikes for this long after a bump, so one knock is one bump. */
        const val COOLDOWN_MS = 1000L

        /** 200 Hz: fast enough to catch a short knock, without needing an extra permission. */
        private const val SAMPLING_PERIOD_US = 5_000
    }

    private val sensorManager = context.getSystemService(SensorManager::class.java)

    // Prefer the sensor that already removes gravity; fall back to filtering it out ourselves.
    private val linearSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    private val sensor = linearSensor ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val gravity = FloatArray(3)
    private var hasGravity = false
    private var lastBumpAt = 0L

    val isAvailable: Boolean get() = sensor != null

    fun start() {
        val s = sensor ?: return
        hasGravity = false
        sensorManager?.registerListener(this, s, SAMPLING_PERIOD_US)
    }

    fun stop() {
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val x: Float
        val y: Float
        val z: Float
        if (event.sensor.type == Sensor.TYPE_LINEAR_ACCELERATION) {
            x = event.values[0]; y = event.values[1]; z = event.values[2]
        } else {
            // Low-pass filter estimates gravity; subtracting it leaves the motion.
            if (!hasGravity) {
                event.values.copyInto(gravity, endIndex = 3)
                hasGravity = true
                return
            }
            val alpha = 0.9f
            for (i in 0..2) gravity[i] = alpha * gravity[i] + (1 - alpha) * event.values[i]
            x = event.values[0] - gravity[0]
            y = event.values[1] - gravity[1]
            z = event.values[2] - gravity[2]
        }

        val magnitude = sqrt(x * x + y * y + z * z)
        val now = SystemClock.elapsedRealtime()
        if (magnitude > THRESHOLD && now - lastBumpAt > COOLDOWN_MS) {
            lastBumpAt = now
            onBump()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
