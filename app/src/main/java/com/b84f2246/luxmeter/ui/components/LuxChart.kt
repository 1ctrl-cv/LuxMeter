package com.b84f2246.luxmeter.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.b84f2246.luxmeter.R
import com.b84f2246.luxmeter.viewmodel.LuxDataPoint
import java.util.Locale

@Composable
fun LuxChart(
    data: List<LuxDataPoint>,
    tick: Long,
    windowSeconds: Int,
    onZoom: (Float) -> Unit,
    chartDescription: String,
    modifier: Modifier = Modifier
) {
    val transformState = rememberTransformableState { _, zoomChange, _, _ ->
        onZoom(zoomChange)
    }

    val textMeasurer = rememberTextMeasurer()
    val noDataLabel = stringResource(R.string.chart_no_data)
    val secondsAgoFormat = stringResource(R.string.chart_seconds_ago)
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val primaryColor = MaterialTheme.colorScheme.primary
    val outlineVariantColor = MaterialTheme.colorScheme.outlineVariant
    val primaryContainerColor = MaterialTheme.colorScheme.primaryContainer

    key(tick) {
        Canvas(
            modifier = modifier
                .fillMaxSize()
                .transformable(state = transformState)
                .semantics {
                    contentDescription = chartDescription
                    role = Role.Image
                }
        ) {
            val w = size.width
            val h = size.height

            // 结构尺寸使用 dp，文字使用 sp；两者都在这里换成 Canvas 的像素单位。
            val outerPadding = 4.dp.toPx()
            val axisGap = 6.dp.toPx()
            val labelStyle = TextStyle(color = onSurfaceColor, fontSize = 10.sp)
            val noDataStyle = TextStyle(color = onSurfaceColor, fontSize = 14.sp)

            val windowMs = windowSeconds.coerceAtLeast(1) * 1000L
            // tick 来自 ViewModel 的单调时钟；停止后保留最后一次 tick，冻结时间轴。
            val now = tick
            val startTime = now - windowMs

            // ===== 准备可见数据与量程 =====
            val visible = data.filter { it.timestamp >= startTime }.toMutableList()
            // 窗口前最后一条读数仍保持有效，可能一直保持到窗口内甚至贯穿整个窗口；
            // 先把它加入，恒定光照下即使窗口内没有新事件也能画出水平线并参与统计。
            val beforeWindow = data.lastOrNull { it.timestamp < startTime }
            if (beforeWindow != null) {
                visible.add(0, beforeWindow)
            }
            val hasVisibleData = visible.isNotEmpty()
            if (hasVisibleData) {
                // 把最后一个值延伸到当前时间，让折线始终到右边缘
                val lastReal = visible.last()
                if (lastReal.timestamp < now) {
                    visible.add(LuxDataPoint(now, lastReal.lux))
                }
            }

            val dataMax = if (hasVisibleData) visible.maxOf { it.lux } else 1f
            val displayMax = if (dataMax < 1f) 1f else dataMax * 1.1f
            val displayMin = 0f
            val luxRange = displayMax - displayMin

            fun yLabelText(index: Int, intervals: Int): String {
                val luxVal = displayMax - (displayMax - displayMin) * index / intervals.toFloat()
                return when {
                    luxVal >= 10000 -> "%.0fk".format(luxVal / 1000f)
                    luxVal >= 1000 -> "%.1fk".format(luxVal / 1000f)
                    luxVal >= 100 -> "%.0f".format(luxVal)
                    luxVal >= 10 -> "%.1f".format(luxVal)
                    else -> "%.2f".format(luxVal)
                }
            }

            fun xLabelText(index: Int, intervals: Int): String {
                val t = startTime + windowMs * index / intervals
                val secAgo = ((now - t) / 1000).toInt()
                return String.format(Locale.getDefault(), secondsAgoFormat, secAgo)
            }

            // ===== 按实测文字尺寸计算留白 =====
            val maxYIntervals = 4
            val maxXIntervals = 6
            val zeroLabel = textMeasurer.measure("0", labelStyle)
            val initialYLabels = if (hasVisibleData) {
                (0..maxYIntervals).map {
                    textMeasurer.measure(yLabelText(it, maxYIntervals), labelStyle)
                }
            } else {
                listOf(zeroLabel)
            }
            val maxYLabelWidth = initialYLabels.maxOf { it.size.width }.toFloat()
            val maxYLabelHeight = initialYLabels.maxOf { it.size.height }.toFloat()

            // 以默认刻度数下的 X 标签为基准估算最宽标签；实际刻度只会更少。
            val candidateXLabels = (0..maxXIntervals).map {
                textMeasurer.measure(xLabelText(it, maxXIntervals), labelStyle)
            }
            val maxCandidateXLabelWidth = candidateXLabels.maxOf { it.size.width }.toFloat()
            val maxXLabelHeight = candidateXLabels.maxOf { it.size.height }.toFloat()

            var layout = computeChartLayout(
                canvasWidth = w,
                canvasHeight = h,
                maxYLabelWidth = maxYLabelWidth,
                maxYLabelHeight = maxYLabelHeight,
                maxXLabelHeight = maxXLabelHeight,
                axisGap = axisGap,
                outerPadding = outerPadding
            )
            if (!layout.isValid) return@Canvas

            // 大字体/小空间时减少 Y 轴刻度，保证相邻标签之间仍留有间距。
            val yIntervals = if (hasVisibleData) {
                chooseYAxisIntervalCount(
                    chartHeight = layout.height,
                    labelHeight = maxYLabelHeight,
                    minGap = axisGap,
                    maxIntervals = maxYIntervals
                )
            } else {
                0
            }
            val yLabels = if (yIntervals > 0) {
                (0..yIntervals).map {
                    textMeasurer.measure(yLabelText(it, yIntervals), labelStyle)
                }
            } else {
                emptyList()
            }
            if (yLabels.isNotEmpty()) {
                val actualMaxYWidth = yLabels.maxOf { it.size.width }.toFloat()
                layout = computeChartLayout(
                    canvasWidth = w,
                    canvasHeight = h,
                    maxYLabelWidth = actualMaxYWidth,
                    maxYLabelHeight = maxYLabelHeight,
                    maxXLabelHeight = maxXLabelHeight,
                    axisGap = axisGap,
                    outerPadding = outerPadding
                )
                if (!layout.isValid) return@Canvas
            }

            val chartW = layout.width
            val chartH = layout.height
            val chartLeft = layout.left
            val chartTop = layout.top
            val chartRight = layout.right
            val chartBottom = layout.bottom

            // ===== 横向网格 =====
            val horizontalIntervals = if (hasVisibleData) yIntervals else maxYIntervals
            if (horizontalIntervals > 0) {
                for (i in 0..horizontalIntervals) {
                    val y = chartTop + chartH * i / horizontalIntervals.toFloat()
                    drawLine(
                        color = outlineVariantColor,
                        start = Offset(chartLeft, y),
                        end = Offset(chartRight, y),
                        strokeWidth = 1f
                    )
                }
            }

            // ===== 竖向网格（随时间滚动）=====
            val gridIntervalMs = when {
                windowMs <= 5_000L -> 1_000L
                windowMs <= 15_000L -> 2_000L
                windowMs <= 30_000L -> 5_000L
                else -> 10_000L
            }
            val firstGridTime = ((startTime / gridIntervalMs) + 1) * gridIntervalMs
            var gridTime = firstGridTime
            while (gridTime <= now) {
                val x = chartLeft + ((gridTime - startTime).toFloat() / windowMs) * chartW
                if (x in chartLeft..chartRight) {
                    drawLine(
                        color = outlineVariantColor,
                        start = Offset(x, chartTop),
                        end = Offset(x, chartBottom),
                        strokeWidth = 1f
                    )
                }
                gridTime += gridIntervalMs
            }

            // ===== 图表边框 =====
            drawRect(
                color = outlineVariantColor,
                topLeft = Offset(chartLeft, chartTop),
                size = Size(chartW, chartH),
                style = Stroke(width = 1f)
            )

            // ===== 无数据 =====
            if (!hasVisibleData) {
                val noData = textMeasurer.measure(noDataLabel, noDataStyle)
                drawText(
                    textLayoutResult = noData,
                    topLeft = Offset(
                        chartLeft + (chartW - noData.size.width) / 2f,
                        chartTop + (chartH - noData.size.height) / 2f
                    )
                )
                drawText(
                    textLayoutResult = zeroLabel,
                    topLeft = Offset(
                        chartLeft - axisGap - zeroLabel.size.width,
                        chartBottom - zeroLabel.size.height / 2f
                    )
                )
                return@Canvas
            }

            fun mapX(timestamp: Long): Float {
                return chartLeft + ((timestamp - startTime).toFloat() / windowMs) * chartW
            }

            fun mapY(lux: Float): Float {
                val clamped = lux.coerceAtLeast(0f)
                return chartTop + chartH - ((clamped - displayMin) / luxRange) * chartH
            }

            // ===== 填充 + 折线（裁剪到图表区域内）=====
            clipRect(
                left = chartLeft,
                top = chartTop,
                right = chartRight,
                bottom = chartBottom
            ) {
                val fillPath = Path().apply {
                    moveTo(mapX(visible.first().timestamp), chartBottom)
                    visible.forEach { point ->
                        lineTo(mapX(point.timestamp), mapY(point.lux))
                    }
                    lineTo(mapX(visible.last().timestamp), chartBottom)
                    close()
                }
                drawPath(fillPath, color = primaryContainerColor.copy(alpha = 0.5f))

                val linePath = Path().apply {
                    visible.forEachIndexed { index, point ->
                        val x = mapX(point.timestamp)
                        val y = mapY(point.lux)
                        if (index == 0) moveTo(x, y) else lineTo(x, y)
                    }
                }
                drawPath(
                    linePath,
                    color = primaryColor,
                    style = Stroke(width = 2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // ===== Y 轴标签 =====
            yLabels.forEachIndexed { index, measured ->
                val y = chartTop + chartH * index / yIntervals.toFloat()
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(
                        chartLeft - axisGap - measured.size.width,
                        y - measured.size.height / 2f
                    )
                )
            }

            // ===== X 轴标签（放不下时自动减少刻度数，极端情况下省略）=====
            val xIntervals = chooseXAxisIntervalCount(
                chartWidth = chartW,
                maxLabelWidth = maxCandidateXLabelWidth,
                minGap = axisGap,
                maxIntervals = maxXIntervals
            )
            if (xIntervals > 0) {
                for (i in 0..xIntervals) {
                    val x = chartLeft + chartW * i / xIntervals.toFloat()
                    val measured = textMeasurer.measure(xLabelText(i, xIntervals), labelStyle)
                    val textX = (x - measured.size.width / 2f)
                        .coerceIn(chartLeft, chartRight - measured.size.width)
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(textX, chartBottom + axisGap)
                    )
                }
            }
        }
    }
}
