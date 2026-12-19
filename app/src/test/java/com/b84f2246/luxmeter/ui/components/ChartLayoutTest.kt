package com.b84f2246.luxmeter.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartLayoutTest {

    @Test
    fun layout_usesMeasuredLabelSizesAndGapInPixels() {
        val layout = computeChartLayout(
            canvasWidth = 1080f,
            canvasHeight = 700f,
            maxYLabelWidth = 84f,
            maxYLabelHeight = 36f,
            maxXLabelHeight = 36f,
            axisGap = 18f,
            outerPadding = 12f
        )

        assertEquals(114f, layout.left, 0f)
        assertEquals(30f, layout.top, 0f)
        assertEquals(1068f, layout.right, 0f)
        assertEquals(634f, layout.bottom, 0f)
        assertEquals(954f, layout.width, 0f)
        assertEquals(604f, layout.height, 0f)
        assertTrue(layout.isValid)
    }

    @Test
    fun largerMeasuredFontsShrinkPlotAreaInsteadOfClippingLabels() {
        val normal = computeChartLayout(1080f, 700f, 60f, 30f, 30f, axisGap = 18f, outerPadding = 12f)
        val largeFont = computeChartLayout(1080f, 700f, 120f, 60f, 60f, axisGap = 18f, outerPadding = 12f)

        assertTrue(largeFont.left > normal.left)
        assertTrue(largeFont.top > normal.top)
        assertTrue(largeFont.bottom < normal.bottom)
        assertTrue(largeFont.width < normal.width)
        assertTrue(largeFont.height < normal.height)
    }

    @Test
    fun highDensityEquivalentDpSpacingIsConvertedToPixelsByCaller() {
        // 同一 6dp 间距在 1x 屏为 6px、在 3x 屏为 18px：px 空间里按相同公式增长。
        val at1x = computeChartLayout(360f, 240f, 20f, 12f, 12f, axisGap = 6f, outerPadding = 4f)
        val at3x = computeChartLayout(1080f, 720f, 60f, 36f, 36f, axisGap = 18f, outerPadding = 12f)

        assertEquals(at1x.left * 3f, at3x.left, 0f)
        assertEquals(at1x.top * 3f, at3x.top, 0f)
        assertEquals(at1x.width * 3f, at3x.width, 0f)
        assertEquals(at1x.height * 3f, at3x.height, 0f)
    }

    @Test
    fun canvasTooSmallForLabels_producesInvalidPlotArea() {
        val layout = computeChartLayout(60f, 40f, 80f, 30f, 30f, axisGap = 18f, outerPadding = 12f)
        assertFalse(layout.isValid)
    }

    @Test
    fun yAxis_keepsFullTicksWhenThereIsEnoughVerticalSpace() {
        assertEquals(4, chooseYAxisIntervalCount(chartHeight = 600f, labelHeight = 36f, minGap = 18f, maxIntervals = 4))
    }

    @Test
    fun yAxis_reducesTicksWhenLargeLabelsWouldOverlap() {
        // 高度 240px，标签高 60px，间距 18px：最多 3 个区间（每个 80px ≥ 78px）。
        assertEquals(3, chooseYAxisIntervalCount(chartHeight = 240f, labelHeight = 60f, minGap = 18f, maxIntervals = 4))
        assertEquals(1, chooseYAxisIntervalCount(chartHeight = 90f, labelHeight = 60f, minGap = 18f, maxIntervals = 4))
        assertEquals(0, chooseYAxisIntervalCount(chartHeight = 60f, labelHeight = 60f, minGap = 18f, maxIntervals = 4))
    }

    @Test
    fun xAxis_keepsDefaultTicksWhenNormalLabelsFit() {
        assertEquals(6, chooseXAxisIntervalCount(chartWidth = 900f, maxLabelWidth = 36f, minGap = 18f, maxIntervals = 6))
    }

    @Test
    fun xAxis_reducesTicksBeforeLabelsCanOverlap() {
        val width = 500f
        val labelWidth = 70f
        val gap = 18f
        val count = chooseXAxisIntervalCount(width, labelWidth, gap, 6)

        assertTrue(count in 1..5)
        if (count > 1) {
            assertTrue(width / count >= labelWidth * 1.5f + gap)
        } else {
            assertTrue(width >= labelWidth * 2f + gap)
        }
    }

    @Test
    fun xAxis_omitsLabelsWhenEvenTwoEdgeLabelsCannotFit() {
        assertEquals(0, chooseXAxisIntervalCount(chartWidth = 100f, maxLabelWidth = 70f, minGap = 18f, maxIntervals = 6))
    }
}
