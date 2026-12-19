package com.b84f2246.luxmeter.sensor

import android.hardware.SensorManager

/**
 * 提供给 SensorManager 的采样率档位。实际频率由设备的光线传感器与系统决定，
 * 这里的数值只是 Android 的标准建议值。
 */
enum class SamplingRate(val sensorDelay: Int) {
    FASTEST(SensorManager.SENSOR_DELAY_FASTEST),
    FAST(SensorManager.SENSOR_DELAY_GAME),
    STANDARD(SensorManager.SENSOR_DELAY_UI),
    POWER_SAVING(SensorManager.SENSOR_DELAY_NORMAL);

    companion object {
        val DEFAULT = STANDARD

        fun fromStored(value: String?): SamplingRate =
            entries.firstOrNull { it.name == value } ?: DEFAULT
    }
}
