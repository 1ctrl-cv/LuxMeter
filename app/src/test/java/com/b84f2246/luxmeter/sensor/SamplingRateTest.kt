package com.b84f2246.luxmeter.sensor

import org.junit.Assert.assertEquals
import org.junit.Test

class SamplingRateTest {

    @Test
    fun defaultIsStandard() {
        assertEquals(SamplingRate.STANDARD, SamplingRate.DEFAULT)
    }

    @Test
    fun storedNamesRoundTripForEveryPreset() {
        SamplingRate.entries.forEach { rate ->
            assertEquals(rate, SamplingRate.fromStored(rate.name))
        }
    }

    @Test
    fun missingOrUnknownStoredValueFallsBackToDefault() {
        assertEquals(SamplingRate.DEFAULT, SamplingRate.fromStored(null))
        assertEquals(SamplingRate.DEFAULT, SamplingRate.fromStored(""))
        assertEquals(SamplingRate.DEFAULT, SamplingRate.fromStored("fastest"))
        assertEquals(SamplingRate.DEFAULT, SamplingRate.fromStored("UNKNOWN"))
    }

    @Test
    fun presetsExposeFourDistinctAndroidSensorDelays() {
        assertEquals(4, SamplingRate.entries.size)
        assertEquals(4, SamplingRate.entries.map { it.sensorDelay }.toSet().size)
    }
}
