package com.b84f2246.luxmeter.sensor

class FakeLightSensor(
    override val isAvailable: Boolean = true,
    var startResult: Boolean = true
) : LightSensor {
    override var onLuxChanged: ((Float) -> Unit)? = null
    var startCalls = 0
    var stopCalls = 0
    var isRegistered = false

    override fun start(): Boolean {
        startCalls++
        isRegistered = isAvailable && startResult
        return isRegistered
    }

    override fun stop() {
        stopCalls++
        isRegistered = false
    }

    fun emit(rawLux: Float) {
        onLuxChanged?.invoke(rawLux)
    }
}
