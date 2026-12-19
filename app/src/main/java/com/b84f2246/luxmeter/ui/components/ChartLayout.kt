package com.b84f2246.luxmeter.ui.components

/**
 * 图表绘图区在 Canvas 像素坐标系中的位置。
 */
internal data class ChartLayout(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val isValid: Boolean get() = width > 0f && height > 0f
}

/**
 * 所有入参都使用像素。结构间距由调用方把 dp 转为像素，标签尺寸由 TextMeasurer 实测，
 * 因此高密度屏和大字体都会得到各自正确的留白。
 */
internal fun computeChartLayout(
    canvasWidth: Float,
    canvasHeight: Float,
    maxYLabelWidth: Float,
    maxYLabelHeight: Float,
    maxXLabelHeight: Float,
    axisGap: Float,
    outerPadding: Float
): ChartLayout = ChartLayout(
    left = outerPadding + maxYLabelWidth + axisGap,
    top = outerPadding + maxYLabelHeight / 2f,
    right = canvasWidth - outerPadding,
    bottom = canvasHeight - outerPadding - maxXLabelHeight - axisGap
)

/**
 * Y 轴相邻标签中心至少相隔「标签高度 + 间距」，放不下时减少刻度区间数。
 */
internal fun chooseYAxisIntervalCount(
    chartHeight: Float,
    labelHeight: Float,
    minGap: Float,
    maxIntervals: Int
): Int {
    if (chartHeight <= 0f || labelHeight <= 0f) return 0
    for (count in maxIntervals downTo 1) {
        if (chartHeight / count >= labelHeight + minGap) return count
    }
    return 0
}

/**
 * X 轴首尾标签分别向绘图区内侧对齐，中间标签居中。
 * 用最宽的标签估算相邻间距：多标签时至少留出 1.5 倍标签宽 + 间距，
 * 只剩两个端点标签时要求能并排容纳两个最宽标签及间距。
 */
internal fun chooseXAxisIntervalCount(
    chartWidth: Float,
    maxLabelWidth: Float,
    minGap: Float,
    maxIntervals: Int
): Int {
    if (chartWidth <= 0f || maxLabelWidth <= 0f) return 0
    for (count in maxIntervals downTo 1) {
        val required = if (count == 1) {
            maxLabelWidth * 2f + minGap
        } else {
            maxLabelWidth * 1.5f + minGap
        }
        if (chartWidth / count >= required) return count
    }
    return 0
}
