package com.spotshare.app.device

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.acos
import kotlin.math.sqrt

class TiltSensor(context: Context) {

    private val manager = context.getSystemService(SensorManager::class.java)
    private val accelerometer: Sensor? = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    val isAvailable: Boolean get() = accelerometer != null

    suspend fun readDegrees(): Float? {
        val sensor = accelerometer ?: return null
        return withTimeoutOrNull(1_500) {
            suspendCancellableCoroutine { cont ->
                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        val (x, y, z) = event.values
                        val g = sqrt(x * x + y * y + z * z)
                        if (g == 0f) return
                        manager.unregisterListener(this)
                        val degrees = Math.toDegrees(acos((z / g).coerceIn(-1f, 1f)).toDouble()).toFloat()
                        if (cont.isActive) cont.resume(degrees)
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }
                manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
                cont.invokeOnCancellation { manager.unregisterListener(listener) }
            }
        }
    }
}
