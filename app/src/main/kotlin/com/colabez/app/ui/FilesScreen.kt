package com.colabez.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.colabez.app.core.i18n.LocalStrings
import com.colabez.app.core.runtime.MicroRuntimeStatus
import com.colabez.app.core.util.formatFileSize
import java.io.File

@Composable
fun FilesScreen(
    status: MicroRuntimeStatus,
    files: List<File>,
    busy: Boolean,
    output: String?,
    onImportAndUpload: (Uri) -> Unit,
    onUploadExisting: (File, String) -> Unit,
    onDownloadFromColab: (String) -> Unit,
    onDeleteFile: (File) -> Unit,
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    var remoteDir by remember { mutableStateOf("/content") }
    var downloadPath by remember { mutableStateOf("/content/") }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) onImportAndUpload(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column {
            Text(strings.filesTitle, style = MaterialTheme.typography.headlineSmall)
            Text(
                strings.filesSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SectionCard {
            OutlinedTextField(
                value = remoteDir,
                onValueChange = { remoteDir = it },
                label = { Text(strings.uploadTargetHint) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { picker.launch(arrayOf("*/*")) },
                enabled = !busy && status.installed,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.actionPickUpload)
            }
        }

        SectionCard(title = strings.downloadFromColabTitle) {
            OutlinedTextField(
                value = downloadPath,
                onValueChange = { downloadPath = it },
                label = { Text(strings.downloadRemotePathHint) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { onDownloadFromColab(downloadPath) },
                enabled = !busy && status.colabCliInstalled && downloadPath.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(strings.actionDownloadFromColab)
            }
        }

        SectionCard(title = "${strings.workspaceFilesTitle} (${files.size})") {
            if (files.isEmpty()) {
                Text(
                    strings.workspaceEmpty,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                files.forEachIndexed { idx, file ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Outlined.InsertDriveFile,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(file.name, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${formatFileSize(file.length())} · /workspace/${file.name}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = { onUploadExisting(file, "${remoteDir.trimEnd('/')}/${file.name}") },
                            enabled = !busy && status.colabCliInstalled,
                        ) {
                            Icon(Icons.Outlined.CloudUpload, contentDescription = strings.actionUploadToColab, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { shareFile(context, file) }) {
                            Icon(Icons.Outlined.Share, contentDescription = strings.share, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onDeleteFile(file) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = strings.delete, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        if (!output.isNullOrBlank()) {
            OutputTerminalBox(
                title = strings.outputTitle,
                text = output,
                emptyHint = "",
            )
        }
    }
}
