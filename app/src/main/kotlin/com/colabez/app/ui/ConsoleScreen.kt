package com.colabez.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ClearAll
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.colabez.app.core.i18n.LocalStrings
import com.colabez.app.core.runtime.MicroRuntimeStatus
import com.colabez.app.core.ui.theme.ColabError
import com.colabez.app.feature.main.ConsoleEntry

@Composable
fun ConsoleScreen(
    status: MicroRuntimeStatus,
    history: List<ConsoleEntry>,
    busy: Boolean,
    onRun: (String) -> Unit,
    onClear: () -> Unit,
) {
    val strings = LocalStrings.current
    var input by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(strings.consoleTitle, style = MaterialTheme.typography.headlineSmall)
                Text(
                    strings.consoleSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (history.isNotEmpty()) {
                IconButton(onClick = onClear) {
                    Icon(Icons.Outlined.ClearAll, contentDescription = strings.clear)
                }
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                "ls -la /workspace",
                "colab sessions",
                "colab usage",
                "colab whoami",
                "apk info | head -n 20",
            ).forEach { cmd ->
                AssistChip(
                    onClick = { onRun(cmd) },
                    enabled = !busy && status.installed,
                    label = { Text(cmd, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (history.isEmpty()) {
                item {
                    OutputTerminalBox(
                        title = "PRoot Alpine",
                        text = null,
                        emptyHint = strings.consoleEmpty,
                    )
                }
            } else {
                items(history, key = { it.id }) { entry ->
                    OutputTerminalBox(
                        title = "$ ${entry.command}",
                        text = entry.output,
                        emptyHint = "",
                    )
                    if (entry.isError) {
                        Text(
                            text = "exit ≠ 0",
                            style = MaterialTheme.typography.labelSmall,
                            color = ColabError,
                            modifier = Modifier.padding(start = 6.dp, top = 2.dp),
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text(strings.consolePlaceholder) },
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            FilledIconButton(
                onClick = {
                    val cmd = input
                    input = ""
                    onRun(cmd)
                },
                enabled = !busy && status.installed && input.isNotBlank(),
                modifier = Modifier.size(48.dp),
            ) {
                Icon(Icons.Outlined.Send, contentDescription = strings.consoleRun)
            }
        }
    }
}
