package com.b84f2246.luxmeter.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.b84f2246.luxmeter.R
import com.b84f2246.luxmeter.viewmodel.SettingsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalibrationScreen(
    settingsViewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val multiplier by settingsViewModel.multiplier.collectAsState()
    val offset by settingsViewModel.offset.collectAsState()

    val focusManager = LocalFocusManager.current

    // 输入期间，文本框是唯一来源；只有外部持久化值真正变化时才在未聚焦状态下回填。
    var multiplierText by rememberSaveable { mutableStateOf(multiplier.toString()) }
    var offsetText by rememberSaveable { mutableStateOf(offset.toString()) }
    var multiplierFocused by remember { mutableStateOf(false) }
    var offsetFocused by remember { mutableStateOf(false) }
    var multiplierError by rememberSaveable { mutableStateOf<Int?>(null) }
    var offsetError by rememberSaveable { mutableStateOf<Int?>(null) }

    LaunchedEffect(multiplier) {
        if (!multiplierFocused) {
            multiplierText = multiplier.toString()
            multiplierError = null
        }
    }
    LaunchedEffect(offset) {
        if (!offsetFocused) {
            offsetText = offset.toString()
            offsetError = null
        }
    }

    fun commitMultiplier() {
        val parsed = parseMultiplierInput(multiplierText)
        if (parsed == null) {
            multiplierError = R.string.calibration_multiplier_invalid
        } else {
            multiplierError = null
            multiplierText = parsed.toString()
            if (parsed != multiplier) {
                settingsViewModel.setMultiplier(parsed)
            }
        }
    }

    fun commitOffset() {
        val parsed = parseOffsetInput(offsetText)
        if (parsed == null) {
            offsetError = R.string.calibration_offset_invalid
        } else {
            offsetError = null
            offsetText = parsed.toString()
            if (parsed != offset) {
                settingsViewModel.setOffset(parsed)
            }
        }
    }

    // 通过返回键或导航图标离开页面时，也保存仍然有效的未提交输入。
    val latestMultiplierText = rememberUpdatedState(multiplierText)
    val latestOffsetText = rememberUpdatedState(offsetText)
    DisposableEffect(Unit) {
        onDispose {
            parseMultiplierInput(latestMultiplierText.value)?.let(settingsViewModel::setMultiplier)
            parseOffsetInput(latestOffsetText.value)?.let(settingsViewModel::setOffset)
        }
    }

    Scaffold(
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.calibration)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(onClick = {
                        commitMultiplier()
                        commitOffset()
                        onBack()
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = stringResource(R.string.calibration_formula),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(24.dp))

            OutlinedTextField(
                value = multiplierText,
                onValueChange = { newVal ->
                    multiplierText = newVal
                    newVal.toFloatOrNull()?.let { settingsViewModel.setMultiplier(it) }
                },
                label = { Text(stringResource(R.string.multiplier)) },
                singleLine = true,
                isError = multiplierError != null,
                supportingText = multiplierError?.let { error ->
                    { Text(stringResource(error)) }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { state ->
                        val wasFocused = multiplierFocused
                        multiplierFocused = state.isFocused
                        if (wasFocused && !state.isFocused) commitMultiplier()
                    }
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = offsetText,
                onValueChange = { newVal ->
                    offsetText = newVal
                    newVal.toFloatOrNull()?.let { settingsViewModel.setOffset(it) }
                },
                label = { Text(stringResource(R.string.offset)) },
                singleLine = true,
                isError = offsetError != null,
                supportingText = offsetError?.let { error ->
                    { Text(stringResource(error)) }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { state ->
                        val wasFocused = offsetFocused
                        offsetFocused = state.isFocused
                        if (wasFocused && !state.isFocused) commitOffset()
                    }
            )
        }
    }
}
