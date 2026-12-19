package com.b84f2246.luxmeter.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.b84f2246.luxmeter.sensor.LightSensor
import com.b84f2246.luxmeter.sensor.LightSensorManager
import com.b84f2246.luxmeter.sensor.SamplingRate
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

data class LuxDataPoint(val timestamp: Long, val lux: Float)

/** 历史样本始终保存原始传感器值，显示值由当前校准参数实时换算。 */
private data class RawLuxSample(val timestamp: Long, val rawLux: Float)

enum class MeasurementState {
    /** 设备没有可用的光线传感器，或注册监听失败 */
    SENSOR_UNAVAILABLE,

    /** 传感器可用，但尚未开始或已清除全部数据 */
    IDLE,

    /** 已开始测量，正在等待本次测量中的第一个真实样本 */
    WAITING_FOR_READING,

    /** 正在测量并持续收到真实样本 */
    MEASURING,

    /** 已停止，保留最后一次真实读数与历史 */
    STOPPED
}

class LuxViewModel @JvmOverloads constructor(
    application: Application,
    private val sensor: LightSensor = LightSensorManager(application),
    private val clock: () -> Long = { System.currentTimeMillis() }
) : AndroidViewModel(application) {

    private val _currentLux = MutableStateFlow<Float?>(null)
    val currentLux: StateFlow<Float?> = _currentLux.asStateFlow()

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _measurementState = MutableStateFlow(
        if (sensor.isAvailable) MeasurementState.IDLE else MeasurementState.SENSOR_UNAVAILABLE
    )
    val measurementState: StateFlow<MeasurementState> = _measurementState.asStateFlow()

    private val _history = MutableStateFlow<List<LuxDataPoint>>(emptyList())
    val history: StateFlow<List<LuxDataPoint>> = _history.asStateFlow()

    private val _minLux = MutableStateFlow<Float?>(null)
    val minLux: StateFlow<Float?> = _minLux.asStateFlow()

    private val _maxLux = MutableStateFlow<Float?>(null)
    val maxLux: StateFlow<Float?> = _maxLux.asStateFlow()

    private val _avgLux = MutableStateFlow<Float?>(null)
    val avgLux: StateFlow<Float?> = _avgLux.asStateFlow()

    private val _chartTick = MutableStateFlow(0L)
    val chartTick: StateFlow<Long> = _chartTick.asStateFlow()

    private var multiplier = 1.0f
    private var offset = 0.0f
    private var samplingRate = SamplingRate.DEFAULT
    private var rawHistory: List<RawLuxSample> = emptyList()
    private var latestRawLux = 0f

    /** 本次「开始」之后是否已经收到过真实样本（停止后重置） */
    private var hasFreshReading = false
    private var chartVisible = false
    private var tickJob: Job? = null

    init {
        sensor.onLuxChanged = { rawLux ->
            if (_isRunning.value) {
                latestRawLux = rawLux
                hasFreshReading = true
                recordSample(rawLux)
                _measurementState.value = MeasurementState.MEASURING
            }
        }
    }

    private fun calibrate(rawLux: Float): Float = rawLux * multiplier + offset

    /** 根据原始历史和最新校准参数，一次性重算所有对外展示的值。 */
    private fun publishDerivedValues() {
        val calibratedHistory = rawHistory.map { sample ->
            LuxDataPoint(sample.timestamp, calibrate(sample.rawLux))
        }
        _history.value = calibratedHistory
        _currentLux.value = calibratedHistory.lastOrNull()?.lux

        if (calibratedHistory.isEmpty()) {
            _minLux.value = null
            _maxLux.value = null
            _avgLux.value = null
        } else {
            _minLux.value = calibratedHistory.minOf { it.lux }
            _maxLux.value = calibratedHistory.maxOf { it.lux }
            _avgLux.value = calibratedHistory.map { it.lux }.average().toFloat()
        }
    }

    private fun recordSample(rawLux: Float) {
        val now = clock()
        val cutoff = now - 120_000L
        rawHistory = (rawHistory + RawLuxSample(now, rawLux))
            .filter { it.timestamp >= cutoff }
        publishDerivedValues()
    }

    private fun startTick() {
        tickJob?.cancel()
        tickJob = viewModelScope.launch {
            while (isActive) {
                _chartTick.value = clock()
                delay(16L.milliseconds)
            }
        }
    }

    private fun stopTick() {
        tickJob?.cancel()
        tickJob = null
    }

    /**
     * 只有图表真正可见时才驱动 16ms 刷新。不可见时仅停止绘图用的 ticker，
     * 传感器监听和样本记录完全不受影响。
     */
    fun setChartVisible(visible: Boolean) {
        if (chartVisible == visible) return
        chartVisible = visible
        if (visible && _isRunning.value) {
            startTick()
        } else {
            stopTick()
        }
    }

    fun updateCalibration(multi: Float, off: Float) {
        multiplier = multi
        offset = off
        if (rawHistory.isNotEmpty()) {
            publishDerivedValues()
        }
    }

    /**
     * 更新采样率档位。空闲时只保存供下次开始使用；运行中立即重新注册监听，
     * 保留已有历史与当前测量状态。若新档位注册失败会尝试恢复旧档位。
     */
    fun updateSamplingRate(rate: SamplingRate) {
        if (samplingRate == rate) return
        val previous = samplingRate
        samplingRate = rate
        if (!_isRunning.value) return

        val restarted = runCatching { sensor.start(rate) }.getOrDefault(false)
        if (restarted) return

        val restored = runCatching { sensor.start(previous) }.getOrDefault(false)
        if (restored) {
            samplingRate = previous
        } else {
            _isRunning.value = false
            stopTick()
            hasFreshReading = false
            _measurementState.value = MeasurementState.SENSOR_UNAVAILABLE
        }
    }

    private fun startMeasurement() {
        if (!sensor.isAvailable) {
            _measurementState.value = MeasurementState.SENSOR_UNAVAILABLE
            return
        }

        val started = runCatching { sensor.start(samplingRate) }.getOrDefault(false)
        if (!started) {
            _isRunning.value = false
            stopTick()
            _measurementState.value = MeasurementState.SENSOR_UNAVAILABLE
            return
        }

        _isRunning.value = true
        hasFreshReading = false
        // 不写入任何占位样本；在首个真实样本到来前，历史、统计和当前值保持原样或为空。
        _measurementState.value = MeasurementState.WAITING_FOR_READING
        if (chartVisible) {
            startTick()
        }
    }

    private fun stopMeasurement() {
        _isRunning.value = false
        sensor.stop()
        stopTick()
        hasFreshReading = false
        // 冻结图表时间轴，避免停止后把最后一次读数继续向右延伸。
        _chartTick.value = clock()
        _measurementState.value = if (_currentLux.value != null || _history.value.isNotEmpty()) {
            MeasurementState.STOPPED
        } else {
            MeasurementState.IDLE
        }
    }

    fun toggleRunning() {
        if (_isRunning.value) {
            stopMeasurement()
        } else {
            startMeasurement()
        }
    }

    fun clearData() {
        if (_isRunning.value && hasFreshReading) {
            // 清除历史，但当前值本身是刚收到的真实读数，用它作为新起点。
            val now = clock()
            rawHistory = listOf(
                RawLuxSample(now - 1, latestRawLux),
                RawLuxSample(now, latestRawLux)
            )
            publishDerivedValues()
            _measurementState.value = MeasurementState.MEASURING
        } else {
            rawHistory = emptyList()
            publishDerivedValues()
            _measurementState.value = when {
                _isRunning.value -> MeasurementState.WAITING_FOR_READING
                sensor.isAvailable -> MeasurementState.IDLE
                else -> MeasurementState.SENSOR_UNAVAILABLE
            }
        }
    }

    override fun onCleared() {
        sensor.stop()
        stopTick()
    }
}
