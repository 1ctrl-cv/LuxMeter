package com.b84f2246.luxmeter.sensor

class FakeLightSensor(
    override val isAvailable: Boolean = true,
    var startResult: Boolean = true
) : LightSensor {
    override var onLuxChanged: ((Float) -> Unit)? = null
    var startCalls = 0
    var stopCalls = 0
    var isRegistered = false
    var activeSamplingRate: SamplingRate? = null
    val requestedSamplingRates = mutableListOf<SamplingRate>()

    override fun start(samplingRate: SamplingRate): Boolean {
        startCalls++
        requestedSamplingRates += samplingRate
        isRegistered = isAvailable && startResult
        activeSamplingRate = if (isRegistered) samplingRate else null
        return isRegistered
    }

    override fun stop() {
        stopCalls++
        isRegistered = false
        activeSamplingRate = null
    }

    fun emit(rawLux: Float) {
        onLuxChanged?.invoke(rawLux)
    }
}
