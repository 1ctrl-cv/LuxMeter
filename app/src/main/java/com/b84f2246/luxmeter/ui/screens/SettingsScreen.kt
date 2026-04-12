package com.b84f2246.luxmeter.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.b84f2246.luxmeter.R
import com.b84f2246.luxmeter.ui.components.SettingsItem
import com.b84f2246.luxmeter.viewmodel.SettingsViewModel
import com.b84f2246.luxmeter.BuildConfig

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settingsViewModel: SettingsViewModel,
    onNavigateToAppearance: () -> Unit,
    onNavigateToCalibration: () -> Unit,
    onNavigateToAbout: () -> Unit
) {
    val theme by settingsViewModel.theme.collectAsState()
    val multiplier by settingsViewModel.multiplier.collectAsState()
    val offset by settingsViewModel.offset.collectAsState()

    val themeNames = listOf(
        stringResource(R.string.light),
        stringResource(R.string.dark),
        stringResource(R.string.black),
        stringResource(R.string.follow_system)
    )

    Scaffold(
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.settings)) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            SettingsItem(
                title = stringResource(R.string.appearance),
                subtitle = themeNames.getOrElse(theme) { themeNames[3] },
                onClick = onNavigateToAppearance
            )
            SettingsItem(
                title = stringResource(R.string.calibration),
                subtitle = "×${"%.2f".format(multiplier)} + ${"%.2f".format(offset)}",
                onClick = onNavigateToCalibration
            )
            SettingsItem(
                title = stringResource(R.string.about),
                subtitle = stringResource(R.string.app_name) + " " + BuildConfig.VERSION_NAME,
                onClick = onNavigateToAbout
            )
        }
    }
}