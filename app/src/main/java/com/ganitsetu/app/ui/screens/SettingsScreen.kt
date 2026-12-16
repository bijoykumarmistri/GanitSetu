package com.ganitsetu.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ganitsetu.app.R
import com.ganitsetu.app.data.model.CoursePack
import com.ganitsetu.app.data.preferences.AppLanguage
import com.ganitsetu.app.data.preferences.ThemeMode
import com.ganitsetu.app.data.preferences.ThemePreferences
import com.ganitsetu.app.diagnostics.BugReportManager
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    themePreferences: ThemePreferences,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onHapticsEnabledChange: (Boolean) -> Unit,
    onAppLanguageChange: (AppLanguage) -> Unit,
    onUseBengaliNumeralsChange: (Boolean) -> Unit,
    onImportCoursePackJson: (String, (Result<CoursePack>) -> Unit) -> Unit,
    onResetLocalProgress: (onComplete: () -> Unit) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var showResetDialog by remember { mutableStateOf(false) }
    var isCollectingBugReport by remember { mutableStateOf(false) }

    val importSuccessTemplate = stringResource(R.string.settings_import_success)
    val importErrorTemplate = stringResource(R.string.settings_import_error)
    val resetSuccessMessage = stringResource(R.string.settings_reset_success)
    val bugReportChooserTitle = stringResource(R.string.settings_bug_report_chooser)
    val bugReportSubject = stringResource(R.string.settings_bug_report_subject)
    val bugReportBody = stringResource(R.string.settings_bug_report_body)
    val bugReportErrorTemplate = stringResource(R.string.settings_bug_report_error)

    val jsonPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText()
            } ?: error("Empty file")
        }.onSuccess { rawJson ->
            onImportCoursePackJson(rawJson) { result ->
                coroutineScope.launch {
                    result.onSuccess { pack ->
                        snackbarHostState.showSnackbar(
                            String.format(importSuccessTemplate, pack.courses.size.toString()),
                        )
                    }.onFailure { err ->
                        snackbarHostState.showSnackbar(
                            String.format(importErrorTemplate, err.localizedMessage ?: "Invalid JSON"),
                        )
                    }
                }
            }
        }.onFailure { err ->
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    String.format(importErrorTemplate, err.localizedMessage ?: "Read error"),
                )
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Language & Numerals
            item {
                SettingsCard(title = stringResource(R.string.settings_section_language)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.settings_language_label),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = stringResource(R.string.settings_language_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            AppLanguage.entries.forEachIndexed { index, lang ->
                                SegmentedButton(
                                    selected = themePreferences.appLanguage == lang,
                                    onClick = { onAppLanguageChange(lang) },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = AppLanguage.entries.size,
                                    ),
                                    label = { Text(text = lang.nativeLabel) },
                                )
                            }
                        }

                        SettingsSwitchRow(
                            title = stringResource(R.string.settings_bengali_numerals_title),
                            subtitle = stringResource(R.string.settings_bengali_numerals_subtitle),
                            checked = themePreferences.useBengaliNumeralsInFoundational,
                            onCheckedChange = onUseBengaliNumeralsChange,
                        )
                    }
                }
            }

            // 2. Appearance
            item {
                SettingsCard(title = stringResource(R.string.settings_section_appearance)) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        val themeLabels = listOf(
                            ThemeMode.SYSTEM to stringResource(R.string.settings_theme_system),
                            ThemeMode.LIGHT to stringResource(R.string.settings_theme_light),
                            ThemeMode.DARK to stringResource(R.string.settings_theme_dark),
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            themeLabels.forEachIndexed { index, (mode, label) ->
                                SegmentedButton(
                                    selected = themePreferences.themeMode == mode,
                                    onClick = { onThemeModeChange(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = themeLabels.size,
                                    ),
                                    label = { Text(text = label) },
                                )
                            }
                        }

                        SettingsSwitchRow(
                            title = stringResource(R.string.settings_dynamic_color_title),
                            subtitle = stringResource(R.string.settings_dynamic_color_subtitle),
                            checked = themePreferences.useDynamicColor,
                            onCheckedChange = onDynamicColorChange,
                        )
                    }
                }
            }

            // 3. Interaction
            item {
                SettingsCard(title = stringResource(R.string.settings_section_interaction)) {
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_haptics_title),
                        subtitle = stringResource(R.string.settings_haptics_subtitle),
                        checked = themePreferences.hapticsEnabled,
                        onCheckedChange = onHapticsEnabledChange,
                    )
                }
            }

            // 4. Offline Curriculum Pack Import (SAF)
            item {
                SettingsCard(title = stringResource(R.string.settings_section_curriculum)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.settings_import_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = { jsonPickerLauncher.launch(arrayOf("application/json", "text/plain")) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(text = stringResource(R.string.settings_import_button))
                        }
                    }
                }
            }

            // 5. Diagnostics & Bug Report (Logcat Share)
            item {
                SettingsCard(title = stringResource(R.string.settings_section_diagnostics)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.settings_bug_report_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            enabled = !isCollectingBugReport,
                            onClick = {
                                if (isCollectingBugReport) return@OutlinedButton
                                isCollectingBugReport = true
                                coroutineScope.launch {
                                    runCatching {
                                        val reportFile = BugReportManager.createBugReportFile(
                                            context = context,
                                            themePreferences = themePreferences,
                                        )
                                        val shareIntent = BugReportManager.createShareIntent(
                                            context = context,
                                            reportFile = reportFile,
                                            chooserTitle = bugReportChooserTitle,
                                            subject = bugReportSubject,
                                            bodyText = bugReportBody,
                                        )
                                        context.startActivity(shareIntent)
                                    }.onFailure { err ->
                                        snackbarHostState.showSnackbar(
                                            String.format(
                                                bugReportErrorTemplate,
                                                err.localizedMessage ?: "Share error",
                                            ),
                                        )
                                    }
                                    isCollectingBugReport = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (isCollectingBugReport) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(text = stringResource(R.string.settings_bug_report_preparing))
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.BugReport,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(text = stringResource(R.string.settings_bug_report_button))
                            }
                        }
                    }
                }
            }

            // 6. Reset Local Progress
            item {
                SettingsCard(title = stringResource(R.string.settings_section_data)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_reset_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                            Text(
                                text = stringResource(R.string.settings_reset_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Button(
                            onClick = { showResetDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                        ) {
                            Text(text = stringResource(R.string.action_reset))
                        }
                    }
                }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(text = stringResource(R.string.settings_reset_dialog_title)) },
            text = { Text(text = stringResource(R.string.settings_reset_dialog_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDialog = false
                        onResetLocalProgress {
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(resetSuccessMessage)
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text(text = stringResource(R.string.action_reset))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    ElevatedCard(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
