package com.b84f2246.luxmeter.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalibrationInputTest {

    @Test
    fun multiplier_acceptsPositiveFiniteNumbers() {
        assertEquals(2.5f, parseMultiplierInput("2.5")!!, 0f)
        assertEquals(0.25f, parseMultiplierInput(" 0,25 ")!!, 0f)
        assertEquals(0.5f, parseMultiplierInput(".5")!!, 0f)
        assertEquals(1000f, parseMultiplierInput("1e3")!!, 0f)
    }

    @Test
    fun multiplier_rejectsInvalidNonPositiveAndNonFiniteValues() {
        listOf("", "   ", "abc", "1.2.3", "0", "0.0", "-0", "-1", "NaN", "Infinity", "-Infinity", "1e39")
            .forEach { input -> assertNull("should reject multiplier '$input'", parseMultiplierInput(input)) }
    }

    @Test
    fun offset_acceptsAnyFiniteNumberIncludingNegativeAndZero() {
        assertEquals(-3.75f, parseOffsetInput("-3.75")!!, 0f)
        assertEquals(0f, parseOffsetInput("0")!!, 0f)
        assertEquals(12.5f, parseOffsetInput(" 12,5 ")!!, 0f)
        assertEquals(100f, parseOffsetInput("1e2")!!, 0f)
    }

    @Test
    fun offset_rejectsInvalidAndNonFiniteValues() {
        listOf("", "   ", "abc", "1.2.3", "NaN", "Infinity", "-Infinity", "1e39", "-1e39")
            .forEach { input -> assertNull("should reject offset '$input'", parseOffsetInput(input)) }
    }
}
