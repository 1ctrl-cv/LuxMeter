package com.b84f2246.luxmeter.sensor

/**
 * 光线传感器的最小抽象，便于在 ViewModel 中处理不可用/启动失败，并在单元测试中替换。
 */
interface LightSensor {
    val isAvailable: Boolean
    var onLuxChanged: ((Float) -> Unit)?

    /**
     * 按指定档位开始监听；成功返回 true。
     * 已在运行时传入不同档位应重新注册，传入相同档位保持幂等。
     */
    fun start(samplingRate: SamplingRate): Boolean

    fun stop()
}
