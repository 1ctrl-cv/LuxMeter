package com.b84f2246.luxmeter.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.b84f2246.luxmeter.data.PreferencesManager
import com.b84f2246.luxmeter.sensor.SamplingRate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = PreferencesManager(application)

    val theme = prefs.themeFlow.stateIn(viewModelScope, SharingStarted.Eagerly, 2)
    val amoled = prefs.amoledFlow.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val dynamicColor = prefs.dynamicColorFlow.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val language = prefs.languageFlow.stateIn(viewModelScope, SharingStarted.Eagerly, "system")
    val multiplier = prefs.multiplierFlow.stateIn(viewModelScope, SharingStarted.Eagerly, 1.0f)
    val offset = prefs.offsetFlow.stateIn(viewModelScope, SharingStarted.Eagerly, 0.0f)
    val samplingRate = prefs.samplingRateFlow.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        SamplingRate.DEFAULT
    )

    fun setTheme(value: Int) = viewModelScope.launch { prefs.setTheme(value) }
    fun setAmoled(value: Boolean) = viewModelScope.launch { prefs.setAmoled(value) }
    fun setDynamicColor(value: Boolean) = viewModelScope.launch { prefs.setDynamicColor(value) }
    fun setLanguage(value: String) = viewModelScope.launch { prefs.setLanguage(value) }
    fun setMultiplier(value: Float) = viewModelScope.launch { prefs.setMultiplier(value) }
    fun setOffset(value: Float) = viewModelScope.launch { prefs.setOffset(value) }
    fun setSamplingRate(value: SamplingRate) = viewModelScope.launch {
        prefs.setSamplingRate(value)
    }
}
