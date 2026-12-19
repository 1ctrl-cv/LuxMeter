package com.b84f2246.luxmeter.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager

class LightSensorManager(context: Context) : LightSensor, SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val lightSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)

    override val isAvailable: Boolean
        get() = lightSensor != null

    override var onLuxChanged: ((Float) -> Unit)? = null
    private var isRunning = false
    private var currentSamplingRate: SamplingRate? = null

    override fun start(samplingRate: SamplingRate): Boolean {
        if (isRunning && currentSamplingRate == samplingRate) return true
        if (isRunning) {
            sensorManager.unregisterListener(this)
            isRunning = false
            currentSamplingRate = null
        }
        val sensor = lightSensor ?: return false
        val registered = sensorManager.registerListener(
            this,
            sensor,
            samplingRate.sensorDelay
        )
        if (registered) {
            isRunning = true
            currentSamplingRate = samplingRate
        }
        return registered
    }

    override fun stop() {
        if (!isRunning) return
        sensorManager.unregisterListener(this)
        isRunning = false
        currentSamplingRate = null
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (isRunning && event?.sensor?.type == Sensor.TYPE_LIGHT) {
            onLuxChanged?.invoke(event.values[0])
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
