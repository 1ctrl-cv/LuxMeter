package com.b84f2246.luxmeter.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.b84f2246.luxmeter.sensor.SamplingRate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class PreferencesManager(private val context: Context) {

    companion object {
        // theme: 0=浅色 1=深色 2=跟随系统
        val THEME_KEY = intPreferencesKey("theme")
        val AMOLED_KEY = booleanPreferencesKey("AMOLED")
        val DYNAMIC_COLOR_KEY = booleanPreferencesKey("dynamic_color")
        val LANGUAGE_KEY = stringPreferencesKey("language")
        val MULTIPLIER_KEY = floatPreferencesKey("multiplier")
        val OFFSET_KEY = floatPreferencesKey("offset")
        val SAMPLING_RATE_KEY = stringPreferencesKey("sampling_rate")
    }

    val themeFlow: Flow<Int> = context.dataStore.data.map { (it[THEME_KEY] ?: 2).coerceIn(0, 2) }
    val amoledFlow: Flow<Boolean> = context.dataStore.data.map { it[AMOLED_KEY] ?: false }
    val dynamicColorFlow: Flow<Boolean> = context.dataStore.data.map { it[DYNAMIC_COLOR_KEY] ?: false }
    val languageFlow: Flow<String> = context.dataStore.data.map { it[LANGUAGE_KEY] ?: "system" }
    val multiplierFlow: Flow<Float> = context.dataStore.data.map { it[MULTIPLIER_KEY] ?: 1.0f }
    val offsetFlow: Flow<Float> = context.dataStore.data.map { it[OFFSET_KEY] ?: 0.0f }
    val samplingRateFlow: Flow<SamplingRate> = context.dataStore.data.map {
        SamplingRate.fromStored(it[SAMPLING_RATE_KEY])
    }

    suspend fun setTheme(value: Int) { context.dataStore.edit { it[THEME_KEY] = value } }
    suspend fun setAmoled(value: Boolean) { context.dataStore.edit { it[AMOLED_KEY] = value } }
    suspend fun setDynamicColor(value: Boolean) { context.dataStore.edit { it[DYNAMIC_COLOR_KEY] = value } }
    suspend fun setLanguage(value: String) { context.dataStore.edit { it[LANGUAGE_KEY] = value } }
    suspend fun setMultiplier(value: Float) { context.dataStore.edit { it[MULTIPLIER_KEY] = value } }
    suspend fun setOffset(value: Float) { context.dataStore.edit { it[OFFSET_KEY] = value } }
    suspend fun setSamplingRate(value: SamplingRate) {
        context.dataStore.edit { it[SAMPLING_RATE_KEY] = value.name }
    }
}
