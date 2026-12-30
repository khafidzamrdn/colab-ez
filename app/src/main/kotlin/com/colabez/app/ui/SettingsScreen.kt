package com.colabez.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.colabez.app.BuildConfig
import com.colabez.app.core.domain.model.AppLanguage
import com.colabez.app.core.domain.model.AppSettings
import com.colabez.app.core.domain.model.ColabSettings
import com.colabez.app.core.domain.model.ThemeMode
import com.colabez.app.core.i18n.LocalStrings
import com.colabez.app.core.runtime.MicroRuntimeStatus
import com.colabez.app.core.ui.theme.ColabError
import com.colabez.app.core.util.formatFileSize

@Composable
fun SettingsScreen(
    settings: AppSettings,
    status: MicroRuntimeStatus,
    accountEmail: String?,
    busy: Boolean,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetTheme: (ThemeMode) -> Unit,
    onSetSessionName: (String) -> Unit,
    onSetGpu: (String) -> Unit,
    onSetTimeoutSec: (Int) -> Unit,
    onSetKeepAlive: (Boolean) -> Unit,
    onOpenSetup: () -> Unit,
    onLogout: () -> Unit,
    onReinstallColab: () -> Unit,
    onClearCache: () -> Unit,
    onResetAlpine: () -> Unit,
) {
    val strings = LocalStrings.current
    var sessionDraft by remember(settings.colab.sessionName) { mutableStateOf(settings.colab.sessionName) }
    var timeoutDraft by remember(settings.colab.timeoutSec) { mutableStateOf(settings.colab.timeoutSec.toString()) }
    var confirmReset by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(strings.settingsTitle, style = MaterialTheme.typography.headlineSmall)

        // General: Language & Theme
        SectionCard(title = strings.sectionGeneral) {
            Text(strings.languageLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = settings.language == lang,
                        onClick = { onSetLanguage(lang) },
                        label = { Text(lang.displayName) },
                    )
                }
            }

            Text(strings.themeLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    ThemeMode.DARK to strings.themeDark,
                    ThemeMode.LIGHT to strings.themeLight,
                    ThemeMode.SYSTEM to strings.themeSystem,
                ).forEach { (mode, label) ->
                    FilterChip(
                        selected = settings.themeMode == mode,
                        onClick = { onSetTheme(mode) },
                        label = { Text(label) },
                    )
                }
            }
        }

        // Google Colab
        SectionCard(title = strings.sectionColab) {
            StatusDotRow(
                label = strings.accountStatusLabel,
                value = when {
                    !accountEmail.isNullOrBlank() -> accountEmail
                    status.colabSignedIn -> strings.connected
                    else -> strings.notConnected
                },
                ok = status.colabSignedIn,
            )
            OutlinedTextField(
                value = sessionDraft,
                onValueChange = {
                    sessionDraft = it
                    onSetSessionName(it)
                },
                label = { Text(strings.sessionNameLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(strings.defaultGpuLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ColabSettings.SUPPORTED_GPUS.forEach { gpu ->
                    FilterChip(
                        selected = settings.colab.gpu == gpu,
                        onClick = { onSetGpu(gpu) },
                        label = { Text(gpu) },
                    )
                }
            }
            OutlinedTextField(
                value = timeoutDraft,
                onValueChange = {
                    timeoutDraft = it
                    it.toIntOrNull()?.let(onSetTimeoutSec)
                },
                label = { Text(strings.timeoutLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(strings.keepAliveLabel, style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = settings.colab.keepSessionAlive,
                    onCheckedChange = onSetKeepAlive,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onOpenSetup,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(strings.actionRelogin, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onLogout,
                    enabled = !busy && status.colabSignedIn,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(strings.actionLogout, maxLines = 1)
                }
            }
        }

        // Alpine Runtime
        SectionCard(title = strings.sectionRuntime) {
            StatusDotRow(
                label = strings.statusRuntime,
                value = if (status.installed) "Alpine ${status.alpineVersion ?: ""}".trim() else strings.notInstalled,
                ok = status.installed,
            )
            StatusDotRow(
                label = strings.storageUsedLabel,
                value = formatFileSize(status.storage.rootfsBytes),
                ok = true,
            )
            Text(
                "${strings.dnsLabel}: ${status.dnsSummary}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onOpenSetup,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(strings.setupAgainLabel)
            }
            OutlinedButton(
                onClick = onReinstallColab,
                enabled = !busy && status.installed,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(strings.actionReinstallColab)
            }
            OutlinedButton(
                onClick = onClearCache,
                enabled = !busy && status.installed,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(strings.actionClearRuntimeCache)
            }
            OutlinedButton(
                onClick = { confirmReset = true },
                enabled = !busy && status.installed,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ColabError),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(strings.actionResetAlpine)
            }
        }

        // About
        SectionCard(title = strings.sectionAbout) {
            Text(
                "${strings.versionLabel}: ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                strings.aboutDesc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(strings.confirmResetTitle) },
            text = { Text(strings.confirmResetBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmReset = false
                        onResetAlpine()
                    },
                ) {
                    Text(strings.delete, color = ColabError)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) {
                    Text(strings.cancel)
                }
            },
        )
    }
}
