package com.colabez.app.ui

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.colabez.app.core.domain.model.AppSettings
import com.colabez.app.core.i18n.LocalStrings
import com.colabez.app.core.runtime.MicroRuntimeStatus
import com.colabez.app.core.tool.ColabBridge
import com.colabez.app.core.tool.ColabRemoteInventory
import com.colabez.app.core.util.PromptTranslator
import com.colabez.app.core.util.formatFileSize
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.text.input.PasswordVisualTransformation
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun StudioScreen(
    status: MicroRuntimeStatus,
    settings: AppSettings,
    busy: Boolean,
    uploadProgress: Float?,
    output: String?,
    inventory: ColabRemoteInventory,
    gallery: List<File>,
    onSelectModel: (String) -> Unit,
    onSetHfToken: (String) -> Unit,
    onWarmup: (String?) -> Unit,
    onGenerate: (prompt: String, negative: String, size: String, steps: Int, cfg: Double) -> Unit,
    onImportModel: (Uri) -> Unit,
    onInspectCache: () -> Unit,
    onClearCache: () -> Unit,
    onDeleteImage: (File) -> Unit,
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var prompt by remember { mutableStateOf("") }
    var negativePrompt by remember { mutableStateOf("") }
    var customModel by remember(settings.colab.modelId) { mutableStateOf(settings.colab.modelId) }
    var hfTokenDraft by remember(settings.colab.hfToken) { mutableStateOf(settings.colab.hfToken) }
    var translating by remember { mutableStateOf(false) }
    var translateError by remember { mutableStateOf<String?>(null) }
    var size by remember(settings.colab.defaultWidth, settings.colab.defaultHeight) {
        mutableStateOf("${settings.colab.defaultWidth}x${settings.colab.defaultHeight}")
    }
    var steps by remember(settings.colab.defaultSteps) { mutableIntStateOf(settings.colab.defaultSteps.coerceIn(1, 40)) }
    var cfg by remember(settings.colab.defaultGuidance) { mutableFloatStateOf(settings.colab.defaultGuidance) }
    var previewFile by remember { mutableStateOf<File?>(null) }

    val modelPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) onImportModel(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column {
            Text(strings.studioTitle, style = MaterialTheme.typography.headlineSmall)
            Text(
                strings.studioSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Model selector
        SectionCard(title = strings.modelLabel) {
            Text(
                strings.modelQuickSelect,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ColabBridge.MODEL_CATALOG.forEach { model ->
                    FilterChip(
                        selected = settings.colab.modelId == model.id,
                        onClick = { onSelectModel(model.id) },
                        label = { Text("${model.name} (${model.approxSize})") },
                    )
                }
            }
            OutlinedTextField(
                value = customModel,
                onValueChange = { raw ->
                    customModel = if (raw.contains('\n') || raw.contains('\r')) {
                        PromptTranslator.normalizeModelInput(raw)
                    } else {
                        raw
                    }
                },
                label = { Text(strings.modelLabel) },
                supportingText = { Text(strings.hfModelHint) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = hfTokenDraft,
                onValueChange = {
                    hfTokenDraft = it
                    onSetHfToken(it)
                },
                label = { Text(strings.hfTokenLabel) },
                placeholder = { Text(strings.hfTokenHint) },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = {
                        val cleaned = PromptTranslator.normalizeModelInput(customModel)
                        customModel = cleaned
                        onSelectModel(cleaned)
                        onWarmup(cleaned)
                    },
                    enabled = !busy && status.colabCliInstalled,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.actionWarmup, maxLines = 1)
                }
                OutlinedButton(
                    onClick = { modelPicker.launch(arrayOf("*/*")) },
                    enabled = !busy && status.colabCliInstalled,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.actionImportModel, maxLines = 1)
                }
            }
            if (uploadProgress != null) {
                LinearProgressIndicator(
                    progress = { uploadProgress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "${strings.uploadProgressLabel} ${(uploadProgress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Prompt & parameters
        SectionCard(title = strings.promptLabel) {
            OutlinedTextField(
                value = prompt,
                onValueChange = {
                    prompt = it
                    translateError = null
                },
                placeholder = { Text(strings.promptPlaceholder) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                maxLines = 6,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                FilledTonalButton(
                    onClick = {
                        if (prompt.isBlank() || translating) return@FilledTonalButton
                        translating = true
                        translateError = null
                        scope.launch {
                            val result = PromptTranslator.translateToEnglish(prompt)
                            translating = false
                            result.onSuccess { translated ->
                                if (translated.isNotBlank()) prompt = translated
                            }.onFailure {
                                translateError = strings.translateFailed
                            }
                        }
                    },
                    enabled = !translating && prompt.isNotBlank(),
                ) {
                    if (translating) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Outlined.Translate, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (translating) strings.translating else strings.actionTranslateEn, maxLines = 1)
                }
            }
            if (!translateError.isNullOrBlank()) {
                Text(
                    text = translateError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            OutlinedTextField(
                value = negativePrompt,
                onValueChange = { negativePrompt = it },
                label = { Text(strings.negativePromptLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Text(strings.sizeLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ColabBridge.SIZE_OPTIONS.forEach { option ->
                    FilterChip(
                        selected = size == option,
                        onClick = { size = option },
                        label = { Text(option) },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${strings.stepsLabel}: $steps", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = steps.toFloat(),
                    onValueChange = { steps = it.toInt().coerceIn(1, 40) },
                    valueRange = 1f..40f,
                    modifier = Modifier.weight(1f).padding(start = 12.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${strings.cfgLabel}: ${"%.1f".format(cfg)}", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = cfg,
                    onValueChange = { cfg = it },
                    valueRange = 0f..15f,
                    modifier = Modifier.weight(1f).padding(start = 12.dp),
                )
            }

            Button(
                onClick = { onGenerate(prompt, negativePrompt, size, steps, cfg.toDouble()) },
                enabled = !busy && status.colabCliInstalled && prompt.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.actionGenerate)
            }
        }

        // Uploaded local models
        if (settings.colab.localModels.isNotEmpty()) {
            SectionCard(title = strings.uploadedModelsTitle) {
                settings.colab.localModels.forEach { m ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectModel(m.remotePath) }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(m.displayName, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${formatFileSize(m.sizeBytes)} · ${m.family}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (settings.colab.modelId == m.remotePath) {
                            PillBadge(strings.ready, MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }

        // Remote cache card
        SectionCard(title = strings.remoteModelsTitle) {
            if (!inventory.gpuInfo.isNullOrBlank()) {
                Text("GPU: ${inventory.gpuInfo}", style = MaterialTheme.typography.bodySmall)
            }
            if (!inventory.diskFreeSummary.isNullOrBlank()) {
                Text("Disk: ${inventory.diskFreeSummary}", style = MaterialTheme.typography.bodySmall)
            }
            if (inventory.cachedModels.isNotEmpty()) {
                inventory.cachedModels.forEach { cm ->
                    Text(
                        "• ${cm.id} (${formatFileSize(cm.sizeBytes)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = onInspectCache,
                    enabled = !busy && status.colabCliInstalled,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.Storage, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.actionInspectCache, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onClearCache,
                    enabled = !busy && status.colabCliInstalled,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.actionClearCache, maxLines = 1)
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

        // Gallery
        SectionCard(title = "${strings.galleryTitle} (${gallery.size})") {
            Text(
                strings.galleryPersistHint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (gallery.isEmpty()) {
                Text(
                    strings.galleryEmpty,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                gallery.forEach { file ->
                    val bitmap = remember(file.absolutePath, file.lastModified()) {
                        runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = file.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(MaterialTheme.shapes.medium)
                                    .clickable { previewFile = file },
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                "${file.name} · ${formatFileSize(file.length())}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = {
                                    saveImageToGallery(context, file)
                                        .onSuccess {
                                            android.widget.Toast.makeText(context, strings.savedToGallery, android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                        .onFailure {
                                            android.widget.Toast.makeText(context, strings.saveFailed, android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                },
                            ) {
                                Icon(Icons.Outlined.Download, contentDescription = strings.saveToGallery, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { shareFile(context, file, "image/*") }) {
                                Icon(Icons.Outlined.Share, contentDescription = strings.share, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onDeleteImage(file) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = strings.delete, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

    previewFile?.let { file ->
        val bmp = remember(file.absolutePath) {
            runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
        }
        AlertDialog(
            onDismissRequest = { previewFile = null },
            title = { Text(file.name, style = MaterialTheme.typography.titleMedium) },
            text = {
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = file.name,
                        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium),
                        contentScale = ContentScale.Fit,
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            saveImageToGallery(context, file)
                                .onSuccess {
                                    android.widget.Toast.makeText(context, strings.savedToGallery, android.widget.Toast.LENGTH_SHORT).show()
                                }
                                .onFailure {
                                    android.widget.Toast.makeText(context, strings.saveFailed, android.widget.Toast.LENGTH_SHORT).show()
                                }
                        },
                    ) {
                        Text(strings.saveToGallery)
                    }
                    TextButton(onClick = { shareFile(context, file, "image/*") }) {
                        Text(strings.share)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { previewFile = null }) {
                    Text(strings.close)
                }
            },
        )
    }
}
