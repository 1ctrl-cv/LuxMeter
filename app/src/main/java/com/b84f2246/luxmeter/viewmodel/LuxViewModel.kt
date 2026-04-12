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

    // 用于触发图表重绘的 tick
    private val _chartTick = MutableStateFlow(0L)
    val chartTick: StateFlow<Long> = _chartTick.asStateFlow()

    private var multiplier = 1.0f
    private var offset = 0.0f
    private var latestRawLux = 0f
    private var tickJob: Job? = null

    init {
        sensorManager.onLuxChanged = { rawLux ->
            latestRawLux = rawLux
            if (_isRunning.value) {
                val calibrated = rawLux * multiplier + offset
                val now = System.currentTimeMillis()
                _currentLux.value = calibrated

                val newPoint = LuxDataPoint(now, calibrated)
                val cutoff = now - 60_000L
                val updated = (_history.value + newPoint).filter { it.timestamp >= cutoff }
                _history.value = updated

                if (updated.isNotEmpty()) {
                    _minLux.value = updated.minOf { it.lux }
                    _maxLux.value = updated.maxOf { it.lux }
                    _avgLux.value = updated.map { it.lux }.average().toFloat()
                }
            }
        }
    }

    private fun startTick() {
        tickJob?.cancel()
        tickJob = viewModelScope.launch {
            while (isActive) {
                _chartTick.value = System.currentTimeMillis()
                delay(16L) // ~60fps 刷新图表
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
        }
    }

    fun clearData() {
        _history.value = emptyList()
        _currentLux.value = 0f
        _minLux.value = 0f
        _maxLux.value = 0f
        _avgLux.value = 0f
    }

    override fun onCleared() {
        super.onCleared()
        sensorManager.stop()
        stopTick()
    }
}