package com.b84f2246.luxmeter

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.b84f2246.luxmeter.ui.screens.AboutScreen
import com.b84f2246.luxmeter.ui.screens.AppearanceScreen
import com.b84f2246.luxmeter.ui.screens.CalibrationScreen
import com.b84f2246.luxmeter.ui.screens.MeasureScreen
import com.b84f2246.luxmeter.ui.screens.SettingsScreen
import com.b84f2246.luxmeter.ui.theme.LuxMeterTheme
import com.b84f2246.luxmeter.viewmodel.LuxViewModel
import com.b84f2246.luxmeter.viewmodel.SettingsViewModel
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settingsViewModel: SettingsViewModel = viewModel()
            val luxViewModel: LuxViewModel = viewModel()

            val theme by settingsViewModel.theme.collectAsState()
            val dynamicColor by settingsViewModel.dynamicColor.collectAsState()
            val language by settingsViewModel.language.collectAsState()
            val multiplier by settingsViewModel.multiplier.collectAsState()
            val offset by settingsViewModel.offset.collectAsState()

            // 语言切换用 AppCompatDelegate 方式避免警告
            LaunchedEffect(language) {
                val locale = when (language) {
                    "en" -> Locale.ENGLISH
                    "zh" -> Locale.CHINESE
                    else -> Locale.getDefault()
                }
                val config = resources.configuration
                config.setLocale(locale)
                @Suppress("DEPRECATION")
                resources.updateConfiguration(config, resources.displayMetrics)
            }

            LaunchedEffect(multiplier, offset) {
                luxViewModel.updateCalibration(multiplier, offset)
            }

            LuxMeterTheme(themeMode = theme, dynamicColor = dynamicColor) {
                MainApp(
                    luxViewModel = luxViewModel,
                    settingsViewModel = settingsViewModel
                )
            }
        }
    }
}

enum class SettingsSubPage {
    MAIN, APPEARANCE, CALIBRATION, ABOUT
}

@Composable
private fun MainApp(
    luxViewModel: LuxViewModel,
    settingsViewModel: SettingsViewModel
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var settingsSubPage by remember { mutableStateOf(SettingsSubPage.MAIN) }
    var lastBackTime by remember { mutableLongStateOf(0L) }
    val context = LocalContext.current

    val isGestureNav = remember {
        val resourceId = context.resources.getIdentifier(
            "config_navBarInteractionMode", "integer", "android"
        )
        if (resourceId > 0) {
            context.resources.getInteger(resourceId) == 2
        } else {
            false
        }
    }
    val exitMessage = if (isGestureNav) {
        stringResource(R.string.back_to_exit_gesture)
    } else {
        stringResource(R.string.back_to_exit_button)
    }

    BackHandler(enabled = selectedTab == 1 && settingsSubPage != SettingsSubPage.MAIN) {
        settingsSubPage = SettingsSubPage.MAIN
    }

    BackHandler(enabled = selectedTab == 1 && settingsSubPage == SettingsSubPage.MAIN) {
        selectedTab = 0
    }

    BackHandler(enabled = selectedTab == 0) {
        val now = System.currentTimeMillis()
        if (now - lastBackTime < 2000L) {
            (context as? ComponentActivity)?.finish()
        } else {
            lastBackTime = now
            Toast.makeText(context, exitMessage, Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = {
                        Icon(
                            imageVector = if (selectedTab == 0) Icons.Filled.Lightbulb
                            else Icons.Outlined.Lightbulb,
                            contentDescription = null
                        )
                    },
                    label = { Text(stringResource(R.string.measure)) }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = {
                        selectedTab = 1
                        SettingsSubPage.MAIN
                    },
                    icon = {
                        Icon(
                            imageVector = if (selectedTab == 1) Icons.Filled.Settings
                            else Icons.Outlined.Settings,
                            contentDescription = null
                        )
                    },
                    label = { Text(stringResource(R.string.settings)) }
                )
            }
        }
    ) { innerPadding ->
        AnimatedContent(
            targetState = selectedTab,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            transitionSpec = {
                if (targetState > initialState) {
                    (slideInHorizontally { it } + fadeIn())
                        .togetherWith(slideOutHorizontally { -it } + fadeOut())
                } else {
                    (slideInHorizontally { -it } + fadeIn())
                        .togetherWith(slideOutHorizontally { it } + fadeOut())
                }
            },
            label = "tab_anim"
        ) { tab ->
            when (tab) {
                0 -> MeasureScreen(viewModel = luxViewModel)
                1 -> SettingsNav(
                    settingsViewModel = settingsViewModel,
                    subPage = settingsSubPage,
                    onSubPageChange = { settingsSubPage = it }
                )
            }
        }
    }
}

@Composable
private fun SettingsNav(
    settingsViewModel: SettingsViewModel,
    subPage: SettingsSubPage,
    onSubPageChange: (SettingsSubPage) -> Unit
) {
    AnimatedContent(
        targetState = subPage,
        transitionSpec = {
            if (targetState == SettingsSubPage.MAIN) {
                (slideInHorizontally { -it } + fadeIn())
                    .togetherWith(slideOutHorizontally { it } + fadeOut())
            } else {
                (slideInHorizontally { it } + fadeIn())
                    .togetherWith(slideOutHorizontally { -it } + fadeOut())
            }
        },
        label = "settings_nav"
    ) { page ->
        when (page) {
            SettingsSubPage.MAIN -> SettingsScreen(
                settingsViewModel = settingsViewModel,
                onNavigateToAppearance = { onSubPageChange(SettingsSubPage.APPEARANCE) },
                onNavigateToCalibration = { onSubPageChange(SettingsSubPage.CALIBRATION) },
                onNavigateToAbout = { onSubPageChange(SettingsSubPage.ABOUT) }
            )
            SettingsSubPage.APPEARANCE -> AppearanceScreen(
                settingsViewModel = settingsViewModel,
                onBack = { onSubPageChange(SettingsSubPage.MAIN) }
            )
            SettingsSubPage.CALIBRATION -> CalibrationScreen(
                settingsViewModel = settingsViewModel,
                onBack = { onSubPageChange(SettingsSubPage.MAIN) }
            )
            SettingsSubPage.ABOUT -> AboutScreen(
                onBack = { onSubPageChange(SettingsSubPage.MAIN) }
            )
        }
    }
}