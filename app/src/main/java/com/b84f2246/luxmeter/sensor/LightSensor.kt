package com.b84f2246.luxmeter.sensor

/**
 * 光线传感器的最小抽象，便于在 ViewModel 中处理不可用/启动失败，并在单元测试中替换。
 */
interface LightSensor {
    val isAvailable: Boolean
    var onLuxChanged: ((Float) -> Unit)?

    /** 开始监听；成功返回 true。重复调用应保持幂等。 */
    fun start(): Boolean

    fun stop()
}
