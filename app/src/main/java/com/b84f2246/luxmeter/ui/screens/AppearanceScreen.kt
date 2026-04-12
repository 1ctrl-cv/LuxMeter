package com.b84f2246.luxmeter.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.b84f2246.luxmeter.R
import com.b84f2246.luxmeter.ui.components.SettingsItem
import com.b84f2246.luxmeter.viewmodel.SettingsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceScreen(
    settingsViewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val theme by settingsViewModel.theme.collectAsState()
    val dynamicColor by settingsViewModel.dynamicColor.collectAsState()
    val language by settingsViewModel.language.collectAsState()

    var showLanguageDialog by rememberSaveable { mutableStateOf(false) }

    val themeNames = listOf(
        stringResource(R.string.light),
        stringResource(R.string.dark),
        stringResource(R.string.black),
        stringResource(R.string.follow_system)
    )

    val languageNames = mapOf(
        "system" to stringResource(R.string.follow_system),
        "en" to stringResource(R.string.english),
        "zh" to stringResource(R.string.chinese)
    )

    Scaffold(
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.appearance)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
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
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = stringResource(R.string.theme),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            themeNames.forEachIndexed { index, name ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable { settingsViewModel.setTheme(index) }
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f)
                    )
                    RadioButton(
                        selected = theme == index,
                        onClick = { settingsViewModel.setTheme(index) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            SettingsItem(
                title = stringResource(R.string.dynamic_color),
                subtitle = if (dynamicColor) stringResource(R.string.enabled)
                else stringResource(R.string.disabled),
                trailing = {
                    Switch(
                        checked = dynamicColor,
                        onCheckedChange = { settingsViewModel.setDynamicColor(it) }
                    )
                }
            )

            SettingsItem(
                title = stringResource(R.string.language),
                subtitle = languageNames[language] ?: languageNames["system"]!!,
                onClick = { showLanguageDialog = true }
            )
        }
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text(stringResource(R.string.select_language)) },
            text = {
                Column {
                    languageNames.forEach { (key, name) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable {
                                    settingsViewModel.setLanguage(key)
                                }
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f)
                            )
                            RadioButton(
                                selected = language == key,
                                onClick = {
                                    settingsViewModel.setLanguage(key)
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}