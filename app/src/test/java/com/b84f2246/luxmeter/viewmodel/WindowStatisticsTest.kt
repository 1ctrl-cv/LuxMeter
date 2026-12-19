package com.b84f2246.luxmeter.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WindowStatisticsTest {

    private val identity: (Float) -> Float = { it }

    private fun sample(timestamp: Long, raw: Float) = RawLuxSample(timestamp, raw)

    @Test
    fun emptySamples_orInvalidWindow_returnsNull() {
        assertNull(calculateWindowStatistics(emptyList(), 0L, 60_000L, identity))
        assertNull(calculateWindowStatistics(listOf(sample(1000L, 10f)), 1000L, 1000L, identity))
        assertNull(calculateWindowStatistics(listOf(sample(1000L, 10f)), 2000L, 1000L, identity))
    }

    @Test
    fun singleReadingAtWindowEnd_fallsBackToItsOwnValue() {
        val stats = calculateWindowStatistics(listOf(sample(10_000L, 100f)), 0L, 10_000L, identity)!!

        assertEquals(100f, stats.minLux, 0f)
        assertEquals(100f, stats.maxLux, 0f)
        assertEquals(100f, stats.averageLux, 0f)
    }

    @Test
    fun timeBeforeFirstSample_isNotCountedAsZero() {
        // 10s..20s 为 100，20s..30s 为 200；0..10s 没数据，不参与平均。
        val samples = listOf(sample(10_000L, 100f), sample(20_000L, 200f))

        val stats = calculateWindowStatistics(samples, 0L, 30_000L, identity)!!

        assertEquals(100f, stats.minLux, 0f)
        assertEquals(200f, stats.maxLux, 0f)
        assertEquals(150f, stats.averageLux, 0f)
    }

    @Test
    fun readingBeforeWindow_isHeldAndCanCoverTheWholeWindow() {
        val stats = calculateWindowStatistics(listOf(sample(0L, 100f)), 40_000L, 100_000L, identity)!!

        assertEquals(100f, stats.minLux, 0f)
        assertEquals(100f, stats.maxLux, 0f)
        assertEquals(100f, stats.averageLux, 0f)
    }

    @Test
    fun average_isWeightedByDurationNotBySampleCount() {
        // 0 持续 1 秒，900 持续 9 秒。算术平均是 450，时间加权应为 810。
        val samples = listOf(sample(0L, 0f), sample(1_000L, 900f))

        val stats = calculateWindowStatistics(samples, 0L, 10_000L, identity)!!

        assertEquals(0f, stats.minLux, 0f)
        assertEquals(900f, stats.maxLux, 0f)
        assertEquals(810f, stats.averageLux, 0f)
    }

    @Test
    fun valueIsHeldUntilNextSampleEvenAcrossLongGap() {
        // 最后一条 300 在窗口末端，100 保持 9 秒、300 保持 1 秒。
        val samples = listOf(sample(0L, 100f), sample(9_000L, 300f))

        val stats = calculateWindowStatistics(samples, 0L, 10_000L, identity)!!

        assertEquals(120f, stats.averageLux, 0f)
    }

    @Test
    fun windowClipping_includesHeldReadingFromBeforeStart() {
        // 窗口 4s..16s：100 占 1s，300 占 10s，500 占 1s。
        val samples = listOf(sample(0L, 100f), sample(5_000L, 300f), sample(15_000L, 500f))

        val stats = calculateWindowStatistics(samples, 4_000L, 16_000L, identity)!!

        assertEquals(100f, stats.minLux, 0f)
        assertEquals(500f, stats.maxLux, 0f)
        assertEquals(300f, stats.averageLux, 0f)
    }

    @Test
    fun calibration_isAppliedBeforeWeighting() {
        val samples = listOf(sample(0L, 100f), sample(5_000L, 200f))

        val stats = calculateWindowStatistics(samples, 0L, 10_000L) { raw -> raw * 2f + 5f }!!

        assertEquals(205f, stats.minLux, 0f)
        assertEquals(405f, stats.maxLux, 0f)
        assertEquals(305f, stats.averageLux, 0f)
    }

    @Test
    fun zeroDurationSamplesAtSameInstant_stillReportRangeAndLatestValue() {
        val samples = listOf(sample(0L, 123f), sample(0L, 150f))

        val stats = calculateWindowStatistics(samples, -1_000L, 0L, identity)!!

        assertEquals(123f, stats.minLux, 0f)
        assertEquals(150f, stats.maxLux, 0f)
        assertEquals(150f, stats.averageLux, 0f)
    }
}
