package com.b84f2246.luxmeter.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.b84f2246.luxmeter.BuildConfig
import com.b84f2246.luxmeter.R
import com.b84f2246.luxmeter.sensor.SamplingRate
import com.b84f2246.luxmeter.ui.components.SettingsItem
import com.b84f2246.luxmeter.viewmodel.SettingsViewModel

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
    val samplingRate by settingsViewModel.samplingRate.collectAsState()
    var showSamplingRateDialog by rememberSaveable { mutableStateOf(false) }

    val themeNames = listOf(
        stringResource(R.string.light),
        stringResource(R.string.dark),
        stringResource(R.string.follow_system)
    )

    Scaffold(
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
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
                subtitle = themeNames.getOrElse(theme) { stringResource(R.string.follow_system) },
                onClick = onNavigateToAppearance
            )
            SettingsItem(
                title = stringResource(R.string.sampling_rate),
                subtitle = samplingRateLabel(samplingRate),
                onClick = { showSamplingRateDialog = true }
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

    if (showSamplingRateDialog) {
        AlertDialog(
            onDismissRequest = { showSamplingRateDialog = false },
            title = { Text(stringResource(R.string.select_sampling_rate)) },
            text = {
                Column {
                    SamplingRate.entries.forEach { rate ->
                        val select = {
                            settingsViewModel.setSamplingRate(rate)
                            showSamplingRateDialog = false
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable(onClick = select)
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = samplingRateLabel(rate),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f)
                            )
                            RadioButton(
                                selected = samplingRate == rate,
                                onClick = select
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSamplingRateDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun samplingRateLabel(rate: SamplingRate): String = stringResource(
    when (rate) {
        SamplingRate.FASTEST -> R.string.sampling_rate_fastest
        SamplingRate.FAST -> R.string.sampling_rate_fast
        SamplingRate.STANDARD -> R.string.sampling_rate_standard
        SamplingRate.POWER_SAVING -> R.string.sampling_rate_power_saving
    }
)
