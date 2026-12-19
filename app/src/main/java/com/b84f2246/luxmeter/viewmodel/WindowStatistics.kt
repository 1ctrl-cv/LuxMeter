package com.b84f2246.luxmeter.viewmodel

/** 历史样本始终保存原始传感器值，显示值由当前校准参数实时换算。 */
internal data class RawLuxSample(val timestamp: Long, val rawLux: Float)

internal data class WindowStatistics(
    val minLux: Float,
    val maxLux: Float,
    val averageLux: Float
)

/**
 * 计算一个时间窗口内的统计值。
 *
 * 传感器读数被视为分段恒定：一条读数从它的时间戳开始保持有效，直到下一条读数；
 * 最后一条保持到 [windowEndMs]。只有被样本覆盖的时间才参与平均，因此刚开始测量、
 * 尚无首个样本的时段不会被当成 0；恒定不变的光照也会按实际持续时间计入。
 * 窗口开始前最后一条读数在窗口内仍然有效，它的保持区间会从窗口起点开始计入。
 */
internal fun calculateWindowStatistics(
    samples: List<RawLuxSample>,
    windowStartMs: Long,
    windowEndMs: Long,
    calibrate: (Float) -> Float
): WindowStatistics? {
    if (samples.isEmpty() || windowEndMs <= windowStartMs) return null

    var firstAtOrAfterStart = 0
    while (
        firstAtOrAfterStart < samples.size &&
        samples[firstAtOrAfterStart].timestamp < windowStartMs
    ) {
        firstAtOrAfterStart++
    }
    // 窗口开始前最后一条读数可能一直保持到窗口内，甚至贯穿整个窗口。
    val startIndex = if (firstAtOrAfterStart > 0) firstAtOrAfterStart - 1 else 0

    var weightedSum = 0.0
    var totalDurationMs = 0L
    var minValue = Float.POSITIVE_INFINITY
    var maxValue = Float.NEGATIVE_INFINITY
    var fallbackValue: Float? = null

    for (index in startIndex until samples.size) {
        val sample = samples[index]
        if (sample.timestamp > windowEndMs) break

        val value = calibrate(sample.rawLux)
        fallbackValue = value
        if (sample.timestamp >= windowStartMs) {
            // 恰好落在窗口末端、持续时间为 0 的新读数也属于当前窗口的取值。
            if (value < minValue) minValue = value
            if (value > maxValue) maxValue = value
        }

        val activeStart = maxOf(sample.timestamp, windowStartMs)
        val nextTimestamp = samples.getOrNull(index + 1)?.timestamp ?: windowEndMs
        val activeEnd = minOf(nextTimestamp, windowEndMs)
        if (activeEnd > activeStart) {
            val duration = activeEnd - activeStart
            weightedSum += value.toDouble() * duration.toDouble()
            totalDurationMs += duration
            if (value < minValue) minValue = value
            if (value > maxValue) maxValue = value
        }
    }

    if (totalDurationMs > 0L) {
        return WindowStatistics(
            minLux = minValue,
            maxLux = maxValue,
            averageLux = (weightedSum / totalDurationMs.toDouble()).toFloat()
        )
    }

    // 窗口中只有一个时间点（例如首个样本刚好在当前时刻）时，退化为该读数的值。
    val value = fallbackValue ?: return null
    return if (minValue <= maxValue) {
        WindowStatistics(minLux = minValue, maxLux = maxValue, averageLux = value)
    } else {
        WindowStatistics(minLux = value, maxLux = value, averageLux = value)
    }
}
