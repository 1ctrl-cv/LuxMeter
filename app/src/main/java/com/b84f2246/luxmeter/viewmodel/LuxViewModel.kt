package com.b84f2246.luxmeter.viewmodel

import android.app.Application
import android.os.SystemClock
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
import kotlin.math.roundToLong
import kotlin.time.Duration.Companion.milliseconds

data class LuxDataPoint(val timestamp: Long, val lux: Float)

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
    /** 单调毫秒时钟，不受用户调整系统时间或 NTP 校时影响；测试可注入假时钟。 */
    private val clock: () -> Long = { SystemClock.elapsedRealtime() }
) : AndroidViewModel(application) {

    companion object {
        const val DEFAULT_WINDOW_SECONDS = 60
        const val MIN_WINDOW_SECONDS = 6
        const val MAX_WINDOW_SECONDS = 600
        private const val WINDOW_STATS_REFRESH_MS = 200L
    }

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

    /** 图表可见时间窗口。统计窗口始终与它相同，变化时两者一起更新。 */
    private val _chartWindowSeconds = MutableStateFlow(DEFAULT_WINDOW_SECONDS)
    val chartWindowSeconds: StateFlow<Int> = _chartWindowSeconds.asStateFlow()

    private var multiplier = 1.0f
    private var offset = 0.0f
    private var samplingRate = SamplingRate.DEFAULT
    private var rawHistory: List<RawLuxSample> = emptyList()
    private var latestRawLux = 0f

    /** 本次「开始」之后是否已经收到过真实样本（停止后重置） */
    private var hasFreshReading = false
    private var chartVisible = false
    private var tickJob: Job? = null
    private var lastWindowStatsAt = Long.MIN_VALUE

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

    /** 运行中统计到当前时刻；停止后冻结在停下的时刻，不随现实时间继续缩水。 */
    private fun statsReferenceTime(): Long {
        if (_isRunning.value) return clock()
        val frozenTick = _chartTick.value
        return if (frozenTick > 0L) frozenTick else clock()
    }

    /**
     * 根据原始历史、最新校准参数和当前图表窗口，重算所有对外展示的值。
     * 当前值始终是最后一条真实读数；历史映射保留更长时间供缩放到 10 分钟。
     */
    private fun publishDerivedValues(referenceNow: Long) {
        val calibratedHistory = rawHistory.map { sample ->
            LuxDataPoint(sample.timestamp, calibrate(sample.rawLux))
        }
        _history.value = calibratedHistory
        _currentLux.value = calibratedHistory.lastOrNull()?.lux
        recomputeWindowStats(referenceNow)
    }

    private fun recomputeWindowStats(referenceNow: Long) {
        if (rawHistory.isEmpty()) {
            _minLux.value = null
            _maxLux.value = null
            _avgLux.value = null
            lastWindowStatsAt = Long.MIN_VALUE
            return
        }
        val windowMs = _chartWindowSeconds.value * 1000L
        val stats = calculateWindowStatistics(
            samples = rawHistory,
            windowStartMs = referenceNow - windowMs,
            windowEndMs = referenceNow,
            calibrate = ::calibrate
        )
        _minLux.value = stats?.minLux
        _maxLux.value = stats?.maxLux
        _avgLux.value = stats?.averageLux
        lastWindowStatsAt = referenceNow
    }

    /** 无新样本时窗口仍在滑动，按较低频率刷新统计，避免每帧遍历历史。 */
    private fun refreshWindowStatsIfDue(now: Long) {
        if (rawHistory.isEmpty()) return
        if (
            lastWindowStatsAt == Long.MIN_VALUE ||
            now < lastWindowStatsAt ||
            now - lastWindowStatsAt >= WINDOW_STATS_REFRESH_MS
        ) {
            recomputeWindowStats(now)
        }
    }

    private fun recordSample(rawLux: Float) {
        val now = clock()
        val cutoff = now - MAX_WINDOW_SECONDS * 1000L
        rawHistory = (rawHistory + RawLuxSample(now, rawLux))
            .filter { it.timestamp >= cutoff }
        publishDerivedValues(referenceNow = now)
    }

    private fun startTick() {
        tickJob?.cancel()
        tickJob = viewModelScope.launch {
            while (isActive) {
                val now = clock()
                _chartTick.value = now
                refreshWindowStatsIfDue(now)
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

    /**
     * 双指缩放：缩小时间窗口（放大曲线）或扩大时间窗口。
     * 统计与图表共用 [_chartWindowSeconds]，因此变化后立即按同一窗口重算统计。
     */
    fun zoomChart(zoomChange: Float) {
        if (!zoomChange.isFinite() || zoomChange <= 0f) return
        val currentSeconds = _chartWindowSeconds.value
        val nextSeconds = (currentSeconds.toDouble() / zoomChange.toDouble())
            .roundToLong()
            .coerceIn(MIN_WINDOW_SECONDS.toLong(), MAX_WINDOW_SECONDS.toLong())
            .toInt()
        applyChartWindow(nextSeconds)
    }

    /** 恢复到默认的最近 60 秒窗口，同时按新窗口重算统计。 */
    fun resetChartZoom() {
        applyChartWindow(DEFAULT_WINDOW_SECONDS)
    }

    private fun applyChartWindow(seconds: Int) {
        if (seconds == _chartWindowSeconds.value) return
        _chartWindowSeconds.value = seconds
        if (rawHistory.isNotEmpty()) {
            recomputeWindowStats(statsReferenceTime())
        }
    }

    fun updateCalibration(multi: Float, off: Float) {
        multiplier = multi
        offset = off
        if (rawHistory.isNotEmpty()) {
            publishDerivedValues(referenceNow = statsReferenceTime())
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

        // 每次「开始」都是新会话：清空上一轮保留的结果，等待首个真实样本。
        val now = clock()
        _isRunning.value = true
        hasFreshReading = false
        rawHistory = emptyList()
        _chartTick.value = now
        publishDerivedValues(referenceNow = now)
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
        // 冻结图表与统计的时间轴，避免停止后把最后一次读数继续向右延伸。
        val now = clock()
        _chartTick.value = now
        recomputeWindowStats(now)
        _measurementState.value = if (rawHistory.isNotEmpty()) {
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
            publishDerivedValues(referenceNow = now)
            _measurementState.value = MeasurementState.MEASURING
        } else {
            rawHistory = emptyList()
            publishDerivedValues(referenceNow = statsReferenceTime())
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
