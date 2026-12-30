package com.colabez.app.ui

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Login
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.colabez.app.core.domain.model.AppLanguage
import com.colabez.app.core.i18n.LocalStrings
import com.colabez.app.core.runtime.MicroRuntimeStatus
import com.colabez.app.core.runtime.RuntimeInstallProgress
import com.colabez.app.core.ui.theme.ColabSuccess

@Composable
fun OnboardingScreen(
    status: MicroRuntimeStatus,
    language: AppLanguage,
    busy: Boolean,
    busyLabel: String?,
    installProgress: RuntimeInstallProgress?,
    authUrl: String?,
    output: String?,
    onSetLanguage: (AppLanguage) -> Unit,
    onInstallAlpine: () -> Unit,
    onInstallColab: () -> Unit,
    onStartLogin: () -> Unit,
    onSubmitAuthCode: (String) -> Unit,
    onFinish: () -> Unit,
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    var authCode by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Language switcher
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppLanguage.entries.forEach { lang ->
                FilterChip(
                    selected = language == lang,
                    onClick = { onSetLanguage(lang) },
                    label = { Text(if (lang == AppLanguage.INDONESIAN) "ID" else "EN") },
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = strings.onboardingTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = strings.onboardingSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Step 1: Alpine Linux
        SectionCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = if (status.installed) Icons.Outlined.CheckCircle else Icons.Outlined.Terminal,
                        contentDescription = null,
                        tint = if (status.installed) ColabSuccess else MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(strings.stepAlpineTitle, style = MaterialTheme.typography.titleMedium)
                }
                if (status.installed) {
                    PillBadge(strings.ready, ColabSuccess)
                }
            }
            Text(
                text = strings.stepAlpineDesc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (installProgress != null) {
                LinearProgressIndicator(
                    progress = { (installProgress.percent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "${installProgress.detail} (${installProgress.percent}%)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!status.installed) {
                Button(
                    onClick = onInstallAlpine,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(strings.actionInstallAlpine)
                }
            }
        }

        // Step 2: Colab CLI
        SectionCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = if (status.colabCliInstalled) Icons.Outlined.CheckCircle else Icons.Outlined.CloudQueue,
                        contentDescription = null,
                        tint = if (status.colabCliInstalled) ColabSuccess else MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(strings.stepColabTitle, style = MaterialTheme.typography.titleMedium)
                }
                if (status.colabCliInstalled) {
                    PillBadge(strings.ready, ColabSuccess)
                }
            }
            Text(
                text = strings.stepColabDesc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!status.colabCliInstalled) {
                Button(
                    onClick = onInstallColab,
                    enabled = !busy && status.installed,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(strings.actionInstallColab)
                }
            }
        }

        // Step 3: Google Account Login
        SectionCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = if (status.colabSignedIn) Icons.Outlined.CheckCircle else Icons.Outlined.Login,
                        contentDescription = null,
                        tint = if (status.colabSignedIn) ColabSuccess else MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(strings.stepLoginTitle, style = MaterialTheme.typography.titleMedium)
                }
                if (status.colabSignedIn) {
                    PillBadge(strings.connected, ColabSuccess)
                }
            }
            Text(
                text = strings.stepLoginDesc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!status.colabSignedIn) {
                Button(
                    onClick = onStartLogin,
                    enabled = !busy && status.colabCliInstalled,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(strings.actionLoginGoogle)
                }
                if (!authUrl.isNullOrBlank()) {
                    Text(
                        text = strings.authUrlHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(authUrl)))
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.authOpenBrowser, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { copyToClipboard(context, "Colab OAuth", authUrl) },
                        ) {
                            Text(strings.copy)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = authCode,
                            onValueChange = { authCode = it },
                            label = { Text(strings.authCodeHint) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(
                            onClick = {
                                readClipboardText(context)?.let { authCode = it }
                            },
                        ) {
                            Text(strings.pasteCode)
                        }
                    }
                    Button(
                        onClick = {
                            onSubmitAuthCode(authCode)
                            authCode = ""
                        },
                        enabled = !busy && authCode.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(strings.authSubmitCode)
                    }
                }
            }
        }

        if (busy && !busyLabel.isNullOrBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(busyLabel, style = MaterialTheme.typography.bodySmall)
            }
        }

        if (!output.isNullOrBlank()) {
            OutputTerminalBox(
                title = strings.outputTitle,
                text = output,
                emptyHint = "",
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Button(
            onClick = onFinish,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            enabled = status.installed && status.colabCliInstalled && status.colabSignedIn,
        ) {
            Text(strings.actionOpenApp)
        }
        TextButton(
            onClick = onFinish,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(strings.skip)
        }
    }
}
