package com.b84f2246.luxmeter.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.b84f2246.luxmeter.sensor.LightSensorManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

data class LuxDataPoint(val timestamp: Long, val lux: Float)

class LuxViewModel(application: Application) : AndroidViewModel(application) {

    private val sensorManager = LightSensorManager(application)

    private val _currentLux = MutableStateFlow(0f)
    val currentLux: StateFlow<Float> = _currentLux.asStateFlow()

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _history = MutableStateFlow<List<LuxDataPoint>>(emptyList())
    val history: StateFlow<List<LuxDataPoint>> = _history.asStateFlow()

    private val _minLux = MutableStateFlow(0f)
    val minLux: StateFlow<Float> = _minLux.asStateFlow()

    private val _maxLux = MutableStateFlow(0f)
    val maxLux: StateFlow<Float> = _maxLux.asStateFlow()

    private val _avgLux = MutableStateFlow(0f)
    val avgLux: StateFlow<Float> = _avgLux.asStateFlow()

    private val _chartTick = MutableStateFlow(0L)
    val chartTick: StateFlow<Long> = _chartTick.asStateFlow()

    private var multiplier = 1.0f
    private var offset = 0.0f
    private var latestRawLux = 0f
    private var hasReading = false
    private var tickJob: Job? = null

    init {
        sensorManager.onLuxChanged = { rawLux ->
            latestRawLux = rawLux
            hasReading = true
            if (_isRunning.value) {
                recordPoint()
            }
        }
    }

    private fun recordPoint() {
        val calibrated = latestRawLux * multiplier + offset
        val now = System.currentTimeMillis()
        _currentLux.value = calibrated

        val newPoint = LuxDataPoint(now, calibrated)
        val cutoff = now - 120_000L
        val updated = (_history.value + newPoint).filter { it.timestamp >= cutoff }
        _history.value = updated

        if (updated.isNotEmpty()) {
            _minLux.value = updated.minOf { it.lux }
            _maxLux.value = updated.maxOf { it.lux }
            _avgLux.value = updated.map { it.lux }.average().toFloat()
        }
    }

    private fun startTick() {
        tickJob?.cancel()
        tickJob = viewModelScope.launch {
            while (isActive) {
                _chartTick.value = System.currentTimeMillis()
                delay(16L.milliseconds)
            }
        }
    }

    private fun stopTick() {
        tickJob?.cancel()
        tickJob = null
    }

    fun updateCalibration(multi: Float, off: Float) {
        multiplier = multi
        offset = off
    }

    fun toggleRunning() {
        if (_isRunning.value) {
            _isRunning.value = false
            sensorManager.stop()
            stopTick()
        } else {
            _isRunning.value = true
            sensorManager.start()
            startTick()
            // 若已有传感器读数，立即写入数据确保图表即刻刷新
            if (hasReading) {
                val calibrated = latestRawLux * multiplier + offset
                val now = System.currentTimeMillis()
                val newPoint = LuxDataPoint(now, calibrated)
                val cutoff = now - 120_000L
                val updated = (_history.value + newPoint).filter { it.timestamp >= cutoff }
                _history.value = if (updated.size < 2) {
                    listOf(LuxDataPoint(now - 1, calibrated), LuxDataPoint(now, calibrated))
                } else {
                    updated
                }
                _currentLux.value = calibrated
                if (_history.value.isNotEmpty()) {
                    _minLux.value = _history.value.minOf { it.lux }
                    _maxLux.value = _history.value.maxOf { it.lux }
                    _avgLux.value = _history.value.map { it.lux }.average().toFloat()
                }
            }
        }
    }

    fun clearData() {
        // 清除历史，但若正在运行且已有读数，立即用当前值写入一个起点
        if (_isRunning.value && hasReading) {
            val calibrated = latestRawLux * multiplier + offset
            val now = System.currentTimeMillis()
            // 写入两个点（略微错开时间戳），确保图表至少有 2 个点可以立即绘制，
            // 避免等待传感器下一次读数期间显示 "No data"
            _history.value = listOf(
                LuxDataPoint(now - 1, calibrated),
                LuxDataPoint(now, calibrated)
            )
            _currentLux.value = calibrated
            _minLux.value = calibrated
            _maxLux.value = calibrated
            _avgLux.value = calibrated
        } else {
            _history.value = emptyList()
            _currentLux.value = 0f
            _minLux.value = 0f
            _maxLux.value = 0f
            _avgLux.value = 0f
        }
    }

    override fun onCleared() {
        sensorManager.stop()
        stopTick()
    }
}