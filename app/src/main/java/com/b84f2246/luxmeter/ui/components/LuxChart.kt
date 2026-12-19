package com.b84f2246.luxmeter.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.b84f2246.luxmeter.viewmodel.LuxDataPoint

@Composable
fun LuxChart(
    data: List<LuxDataPoint>,
    tick: Long,
    modifier: Modifier = Modifier
) {
    var scale by remember { mutableFloatStateOf(1f) }
    val transformState = rememberTransformableState { _, zoomChange, _, _ ->
        scale = (scale * zoomChange).coerceIn(0.1f, 10f)
    }

    val textMeasurer = rememberTextMeasurer()
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val primaryColor = MaterialTheme.colorScheme.primary
    val outlineVariantColor = MaterialTheme.colorScheme.outlineVariant
    val primaryContainerColor = MaterialTheme.colorScheme.primaryContainer

    key(tick) {
        Canvas(
            modifier = modifier
                .fillMaxSize()
                .transformable(state = transformState)
        ) {
            val w = size.width
            val h = size.height
            val paddingLeft = 60f
            val paddingBottom = 40f
            val paddingTop = 20f
            val paddingRight = 20f

            val chartW = w - paddingLeft - paddingRight
            val chartH = h - paddingTop - paddingBottom
            val chartBottom = h - paddingBottom
            val chartRight = w - paddingRight

            val windowMs = (60_000L / scale).toLong()
            // tick 在运行时由 ViewModel 驱动；停止后保留最后一次 tick，冻结时间轴。
            val now = if (tick > 0L) tick else System.currentTimeMillis()
            val startTime = now - windowMs

            // ===== 横向网格 =====
            for (i in 0..4) {
                val y = paddingTop + chartH * i / 4f
                drawLine(
                    color = outlineVariantColor,
                    start = Offset(paddingLeft, y),
                    end = Offset(chartRight, y),
                    strokeWidth = 1f
                )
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
                val x = paddingLeft + ((gridTime - startTime).toFloat() / windowMs) * chartW
                if (x in paddingLeft..chartRight) {
                    drawLine(
                        color = outlineVariantColor,
                        start = Offset(x, paddingTop),
                        end = Offset(x, chartBottom),
                        strokeWidth = 1f
                    )
                }
                gridTime += gridIntervalMs
            }

            // ===== 图表边框 =====
            drawRect(
                color = outlineVariantColor,
                topLeft = Offset(paddingLeft, paddingTop),
                size = Size(chartW, chartH),
                style = Stroke(width = 1f)
            )

            // ===== 无数据 =====
            val labelStyle = TextStyle(color = onSurfaceColor, fontSize = 10.sp)

            if (data.isEmpty()) {
                val noDataStyle = TextStyle(color = onSurfaceColor, fontSize = 14.sp)
                val measured = textMeasurer.measure("No data", noDataStyle)
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(
                        (w - measured.size.width) / 2f,
                        (h - measured.size.height) / 2f
                    )
                )
                val zeroText = textMeasurer.measure("0", labelStyle)
                drawText(
                    textLayoutResult = zeroText,
                    topLeft = Offset(
                        paddingLeft - zeroText.size.width - 6f,
                        chartBottom - zeroText.size.height / 2f
                    )
                )
                return@Canvas
            }

            // ===== 可见数据 + 两边延伸到窗口边界 =====
            val visible = data.filter { it.timestamp >= startTime }.toMutableList()
            if (visible.isEmpty()) return@Canvas

            // 左边界平滑：包含窗口前最后一个点，使折线从左侧平滑滑入而非跳断
            val beforeWindow = data.lastOrNull { it.timestamp < startTime }
            if (beforeWindow != null) {
                visible.add(0, beforeWindow)
            }

            // 把最后一个值延伸到当前时间，让折线始终到右边缘
            val lastReal = visible.last()
            if (lastReal.timestamp < now) {
                visible.add(LuxDataPoint(now, lastReal.lux))
            }

            val dataMax = visible.maxOf { it.lux }
            val displayMax = if (dataMax < 1f) 1f else dataMax * 1.1f
            val displayMin = 0f
            val luxRange = displayMax - displayMin

            fun mapX(timestamp: Long): Float {
                return paddingLeft + ((timestamp - startTime).toFloat() / windowMs) * chartW
            }

            fun mapY(lux: Float): Float {
                val clamped = lux.coerceAtLeast(0f)
                return paddingTop + chartH - ((clamped - displayMin) / luxRange) * chartH
            }

            // ===== 填充 + 折线（裁剪到图表区域内）=====
            clipRect(
                left = paddingLeft,
                top = paddingTop,
                right = chartRight,
                bottom = chartBottom
            ) {
                // ===== 填充 =====
                val fillPath = Path().apply {
                    moveTo(mapX(visible.first().timestamp), chartBottom)
                    visible.forEach { p ->
                        lineTo(mapX(p.timestamp), mapY(p.lux))
                    }
                    lineTo(mapX(visible.last().timestamp), chartBottom)
                    close()
                }
                drawPath(fillPath, color = primaryContainerColor.copy(alpha = 0.5f))

                // ===== 折线 =====
                val linePath = Path().apply {
                    visible.forEachIndexed { index, p ->
                        val x = mapX(p.timestamp)
                        val y = mapY(p.lux)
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
            for (i in 0..4) {
                val luxVal = displayMax - (displayMax - displayMin) * i / 4f
                val text = when {
                    luxVal >= 10000 -> "%.0fk".format(luxVal / 1000f)
                    luxVal >= 1000 -> "%.1fk".format(luxVal / 1000f)
                    luxVal >= 100 -> "%.0f".format(luxVal)
                    luxVal >= 10 -> "%.1f".format(luxVal)
                    else -> "%.2f".format(luxVal)
                }
                val measured = textMeasurer.measure(text, labelStyle)
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(
                        paddingLeft - measured.size.width - 6f,
                        paddingTop + chartH * i / 4f - measured.size.height / 2f
                    )
                )
            }

            // ===== X 轴标签 =====
            val xLabelCount = 6
            for (i in 0..xLabelCount) {
                val x = paddingLeft + chartW * i / xLabelCount.toFloat()
                val t = startTime + windowMs * i / xLabelCount
                val secAgo = ((now - t) / 1000).toInt()
                val text = "${secAgo}s"
                val measured = textMeasurer.measure(text, labelStyle)
                val textX = (x - measured.size.width / 2f)
                    .coerceIn(paddingLeft, chartRight - measured.size.width)
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(textX, chartBottom + 6f)
                )
            }
        }
    }
}
