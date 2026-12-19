package com.b84f2246.luxmeter.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

@Composable
fun LuxMeterTheme(
    themeMode: Int = 2,      // 0=明亮 1=深色 2=跟随系统
    amoled: Boolean = false,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        0 -> false
        1 -> true
        else -> isSystemInDarkTheme()
    }

    val colorScheme = when {
        useDark && amoled && dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            // 保留系统动态强调色，但 AMOLED 的所有表面/容器强制纯黑。
            dynamicDarkColorScheme(LocalContext.current).withPureBlackSurfaces()
        }
        useDark && amoled -> AmoledColorScheme
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        useDark -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        content = content
    )
}
