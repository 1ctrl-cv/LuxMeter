package com.b84f2246.luxmeter.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.b84f2246.luxmeter.R
import com.b84f2246.luxmeter.ui.components.LuxChart
import com.b84f2246.luxmeter.viewmodel.MeasurementState
import com.b84f2246.luxmeter.viewmodel.LuxViewModel

@Composable
fun MeasureScreen(viewModel: LuxViewModel) {
    val currentLux by viewModel.currentLux.collectAsState()
    val minLux by viewModel.minLux.collectAsState()
    val maxLux by viewModel.maxLux.collectAsState()
    val avgLux by viewModel.avgLux.collectAsState()
    val isRunning by viewModel.isRunning.collectAsState()
    val history by viewModel.history.collectAsState()
    val measurementState by viewModel.measurementState.collectAsState()
    val chartWindowSeconds by viewModel.chartWindowSeconds.collectAsState()
    // 订阅 tick 让图表持续重绘
    val chartTick by viewModel.chartTick.collectAsState()

    // 仅当测量页处于前台且可见时刷新图表；退后台或切走时保留采样。
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.setChartVisible(true)
                Lifecycle.Event.ON_STOP -> viewModel.setChartVisible(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        viewModel.setChartVisible(
            lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        )
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.setChartVisible(false)
        }
    }

    val showValues = measurementState == MeasurementState.MEASURING ||
        measurementState == MeasurementState.STOPPED
    fun displayValue(value: Float?): String =
        if (showValues && value != null) "%.1f".format(value) else "--"

    val currentText = displayValue(currentLux)
    val statusText = when (measurementState) {
        MeasurementState.SENSOR_UNAVAILABLE -> stringResource(R.string.sensor_unavailable)
        MeasurementState.WAITING_FOR_READING -> stringResource(R.string.waiting_for_reading)
        MeasurementState.STOPPED -> stringResource(R.string.measurement_stopped_last_reading)
        MeasurementState.IDLE, MeasurementState.MEASURING -> ""
    }
    val statusColor = if (measurementState == MeasurementState.SENSOR_UNAVAILABLE) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val chartData = if (showValues) history else emptyList()
    val hasStats = showValues && currentLux != null && minLux != null && avgLux != null && maxLux != null
    val chartDescription = when {
        measurementState == MeasurementState.WAITING_FOR_READING ->
            stringResource(R.string.chart_description_waiting)
        measurementState == MeasurementState.SENSOR_UNAVAILABLE ->
            stringResource(R.string.chart_description_unavailable)
        measurementState == MeasurementState.STOPPED && hasStats ->
            pluralStringResource(
                R.plurals.chart_description_stopped_stats,
                chartWindowSeconds,
                chartWindowSeconds,
                currentText,
                displayValue(minLux),
                displayValue(avgLux),
                displayValue(maxLux)
            )
        measurementState == MeasurementState.MEASURING && hasStats ->
            pluralStringResource(
                R.plurals.chart_description_stats,
                chartWindowSeconds,
                chartWindowSeconds,
                currentText,
                displayValue(minLux),
                displayValue(avgLux),
                displayValue(maxLux)
            )
        else -> stringResource(R.string.chart_description_no_data)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // 上半部分
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = stringResource(R.string.current_lux),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = currentText,
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(R.string.lux_unit),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (statusText.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = statusColor,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatItem(label = stringResource(R.string.min_label), value = displayValue(minLux))
                StatItem(label = stringResource(R.string.avg_label), value = displayValue(avgLux))
                StatItem(label = stringResource(R.string.max_label), value = displayValue(maxLux))
            }
            if (showValues) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.stats_range_follows_chart, chartWindowSeconds),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        // 下半部分：图表
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp)
            ) {
                LuxChart(
                    data = chartData,
                    tick = chartTick,
                    windowSeconds = chartWindowSeconds,
                    onZoom = viewModel::zoomChart,
                    chartDescription = chartDescription,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (chartWindowSeconds != LuxViewModel.DEFAULT_WINDOW_SECONDS) {
            TextButton(
                onClick = viewModel::resetChartZoom,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Icon(imageVector = Icons.Filled.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(
                        R.string.reset_chart_zoom,
                        LuxViewModel.DEFAULT_WINDOW_SECONDS
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 按钮
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = { viewModel.toggleRunning() },
                enabled = measurementState != MeasurementState.SENSOR_UNAVAILABLE,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = if (isRunning) stringResource(R.string.stop)
                    else stringResource(R.string.start)
                )
            }
            OutlinedButton(
                onClick = { viewModel.clearData() },
                enabled = measurementState != MeasurementState.SENSOR_UNAVAILABLE,
                modifier = Modifier.weight(1f)
            ) {
                Text(text = stringResource(R.string.clear))
            }
        }
    }
}

@Composable
private fun StatItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
    }
}
