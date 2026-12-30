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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ListAlt
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.colabez.app.core.domain.model.AppSettings
import com.colabez.app.core.domain.model.ColabSettings
import com.colabez.app.core.i18n.LocalStrings
import com.colabez.app.core.runtime.MicroRuntimeStatus

@Composable
fun HomeScreen(
    status: MicroRuntimeStatus,
    settings: AppSettings,
    accountEmail: String?,
    busy: Boolean,
    output: String?,
    onSelectGpu: (String) -> Unit,
    onCheckStatus: () -> Unit,
    onListSessions: () -> Unit,
    onStartVm: () -> Unit,
    onCheckUsage: () -> Unit,
    onStopSession: () -> Unit,
    onOpenStudio: () -> Unit,
    onRunCommand: (String) -> Unit,
    onClearOutput: () -> Unit,
    onOpenSetup: () -> Unit,
) {
    val strings = LocalStrings.current
    var command by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(strings.appName, style = MaterialTheme.typography.headlineSmall)
                Text(
                    strings.appTagline,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!status.installed || !status.colabCliInstalled || !status.colabSignedIn) {
                FilledTonalButton(onClick = onOpenSetup) {
                    Text(strings.retry)
                }
            }
        }

        // Status Card
        SectionCard(title = strings.statusCardTitle) {
            StatusDotRow(
                label = strings.statusRuntime,
                value = if (status.installed) "Alpine ${status.alpineVersion ?: ""}".trim() else strings.notInstalled,
                ok = status.installed,
            )
            StatusDotRow(
                label = strings.statusColabCli,
                value = if (status.colabCliInstalled) strings.ready else strings.notInstalled,
                ok = status.colabCliInstalled,
            )
            StatusDotRow(
                label = strings.statusAccount,
                value = when {
                    !accountEmail.isNullOrBlank() -> accountEmail
                    status.colabSignedIn -> strings.connected
                    else -> strings.notConnected
                },
                ok = status.colabSignedIn,
            )
            StatusDotRow(
                label = strings.statusSession,
                value = settings.colab.sessionName,
                ok = status.colabSignedIn,
            )

            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = strings.gpuLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ColabSettings.SUPPORTED_GPUS.forEach { gpu ->
                    FilterChip(
                        selected = settings.colab.gpu.equals(gpu, ignoreCase = true),
                        onClick = { onSelectGpu(gpu) },
                        label = { Text(gpu) },
                    )
                }
            }
        }

        // Quick Actions
        SectionCard(title = strings.quickActionsTitle) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(
                    onClick = onCheckStatus,
                    enabled = !busy && status.colabCliInstalled,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.actionCheckStatus, maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onListSessions,
                    enabled = !busy && status.colabCliInstalled,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.ListAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.actionListSessions, maxLines = 1)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(
                    onClick = onStartVm,
                    enabled = !busy && status.colabCliInstalled,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(strings.actionStartVm, maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onCheckUsage,
                    enabled = !busy && status.colabCliInstalled,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(strings.actionCheckUsage, maxLines = 1)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(
                    onClick = onStopSession,
                    enabled = !busy && status.colabCliInstalled,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.StopCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.actionStopSession, maxLines = 1)
                }
                Button(
                    onClick = onOpenStudio,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.actionOpenStudio, maxLines = 1)
                }
            }
        }

        // Command Runner
        SectionCard(title = strings.commandRunnerTitle) {
            OutlinedTextField(
                value = command,
                onValueChange = { command = it },
                placeholder = { Text(strings.commandPlaceholder) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 1,
                maxLines = 4,
            )
            Button(
                onClick = { onRunCommand(command) },
                enabled = !busy && status.installed && command.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.actionRun)
            }

            Text(
                text = strings.presetCommandsTitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "colab --help",
                    "colab usage",
                    "colab whoami",
                    "colab sessions",
                    "python3 --version",
                ).forEach { preset ->
                    AssistChip(
                        onClick = {
                            command = preset
                            onRunCommand(preset)
                        },
                        enabled = !busy && status.installed,
                        label = { Text(preset, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }

            if (settings.recentCommands.isNotEmpty()) {
                Text(
                    text = strings.recentCommandsTitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    settings.recentCommands.take(6).forEach { recent ->
                        AssistChip(
                            onClick = { command = recent },
                            label = { Text(recent.take(28)) },
                        )
                    }
                }
            }
        }

        OutputTerminalBox(
            title = strings.outputTitle,
            text = output,
            emptyHint = strings.noOutputYet,
            onClear = onClearOutput,
        )

        Spacer(modifier = Modifier.height(12.dp))
    }
}
