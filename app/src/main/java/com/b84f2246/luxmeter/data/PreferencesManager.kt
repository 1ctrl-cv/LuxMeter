package com.b84f2246.luxmeter.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.b84f2246.luxmeter.sensor.SamplingRate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/**
 * 读取设置时若磁盘 I/O 失败（例如配置文件损坏），回退为空设置，
 * 让各个 Flow 使用各自的默认值而不是让应用崩溃。非 I/O 异常继续抛出。
 */
internal fun Flow<Preferences>.withIoFallback(): Flow<Preferences> = catch { throwable ->
    if (throwable is IOException) {
        emit(emptyPreferences())
    } else {
        throw throwable
    }
}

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

    private val settings: Flow<Preferences> = context.dataStore.data.withIoFallback()

    val themeFlow: Flow<Int> = settings.map { (it[THEME_KEY] ?: 2).coerceIn(0, 2) }
    val amoledFlow: Flow<Boolean> = settings.map { it[AMOLED_KEY] ?: false }
    val dynamicColorFlow: Flow<Boolean> = settings.map { it[DYNAMIC_COLOR_KEY] ?: false }
    val languageFlow: Flow<String> = settings.map { it[LANGUAGE_KEY] ?: "system" }
    val multiplierFlow: Flow<Float> = settings.map { it[MULTIPLIER_KEY] ?: 1.0f }
    val offsetFlow: Flow<Float> = settings.map { it[OFFSET_KEY] ?: 0.0f }
    val samplingRateFlow: Flow<SamplingRate> = settings.map {
        SamplingRate.fromStored(it[SAMPLING_RATE_KEY])
    }

    /**
     * 写入失败（如磁盘已满）时不把未捕获的 IOException 抛到 viewModelScope，
     * 保留磁盘中上一次成功保存的值。
     */
    private suspend fun editSafely(transform: (MutablePreferences) -> Unit) {
        try {
            context.dataStore.edit { preferences -> transform(preferences) }
        } catch (_: IOException) {
            // 保留旧值，避免一次磁盘故障导致应用退出。
        }
    }

    suspend fun setTheme(value: Int) = editSafely { it[THEME_KEY] = value }
    suspend fun setAmoled(value: Boolean) = editSafely { it[AMOLED_KEY] = value }
    suspend fun setDynamicColor(value: Boolean) = editSafely { it[DYNAMIC_COLOR_KEY] = value }
    suspend fun setLanguage(value: String) = editSafely { it[LANGUAGE_KEY] = value }
    suspend fun setMultiplier(value: Float) = editSafely { it[MULTIPLIER_KEY] = value }
    suspend fun setOffset(value: Float) = editSafely { it[OFFSET_KEY] = value }
    suspend fun setSamplingRate(value: SamplingRate) = editSafely {
        it[SAMPLING_RATE_KEY] = value.name
    }
}
