package com.colabez.app.feature.main

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.colabez.app.core.data.SettingsRepository
import com.colabez.app.core.domain.model.AppLanguage
import com.colabez.app.core.domain.model.AppSettings
import com.colabez.app.core.domain.model.ColabLocalModel
import com.colabez.app.core.domain.model.ThemeMode
import com.colabez.app.core.runtime.MicroRuntimeManager
import com.colabez.app.core.runtime.MicroRuntimeStatus
import com.colabez.app.core.runtime.RuntimeExecResult
import com.colabez.app.core.runtime.RuntimeInstallProgress
import com.colabez.app.core.runtime.RuntimePresets
import com.colabez.app.core.tool.ColabBridge
import com.colabez.app.core.tool.ColabRemoteInventory
import com.colabez.app.core.util.formatFileSize
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ConsoleEntry(
    val id: String = UUID.randomUUID().toString(),
    val command: String,
    val output: String,
    val isError: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis(),
)

class ColabEzViewModel(
    private val settingsRepository: SettingsRepository,
    private val runtimeManager: MicroRuntimeManager,
    private val contentResolver: ContentResolver,
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private val _runtimeStatus = MutableStateFlow(runtimeManager.status())
    val runtimeStatus: StateFlow<MicroRuntimeStatus> = _runtimeStatus.asStateFlow()

    private val _installProgress = MutableStateFlow<RuntimeInstallProgress?>(null)
    val installProgress: StateFlow<RuntimeInstallProgress?> = _installProgress.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _busyLabel = MutableStateFlow<String?>(null)
    val busyLabel: StateFlow<String?> = _busyLabel.asStateFlow()

    private val _authUrl = MutableStateFlow<String?>(null)
    val authUrl: StateFlow<String?> = _authUrl.asStateFlow()

    private val _accountEmail = MutableStateFlow<String?>(null)
    val accountEmail: StateFlow<String?> = _accountEmail.asStateFlow()

    private val _commandOutput = MutableStateFlow<String?>(null)
    val commandOutput: StateFlow<String?> = _commandOutput.asStateFlow()

    private val _studioOutput = MutableStateFlow<String?>(null)
    val studioOutput: StateFlow<String?> = _studioOutput.asStateFlow()

    private val _uploadProgress = MutableStateFlow<Float?>(null)
    val uploadProgress: StateFlow<Float?> = _uploadProgress.asStateFlow()

    private val _inventory = MutableStateFlow(ColabRemoteInventory())
    val inventory: StateFlow<ColabRemoteInventory> = _inventory.asStateFlow()

    private val _galleryImages = MutableStateFlow<List<File>>(emptyList())
    val galleryImages: StateFlow<List<File>> = _galleryImages.asStateFlow()

    private val _workspaceFiles = MutableStateFlow<List<File>>(emptyList())
    val workspaceFiles: StateFlow<List<File>> = _workspaceFiles.asStateFlow()

    private val _consoleHistory = MutableStateFlow<List<ConsoleEntry>>(emptyList())
    val consoleHistory: StateFlow<List<ConsoleEntry>> = _consoleHistory.asStateFlow()

    private val uploadCancelRequested = AtomicBoolean(false)

    init {
        refreshAll()
    }

    fun refreshAll() {
        _runtimeStatus.value = runtimeManager.status()
        refreshGallery()
        refreshWorkspaceFiles()
    }

    fun refreshGallery() {
        val imagesDir = File(runtimeManager.workspaceDir, "images")
        val files = if (imagesDir.isDirectory) {
            imagesDir.listFiles()
                ?.filter { f -> f.isFile && IMAGE_EXTENSIONS.any { ext -> f.name.endsWith(ext, ignoreCase = true) } }
                ?.sortedByDescending { it.lastModified() }
                .orEmpty()
        } else {
            emptyList()
        }
        _galleryImages.value = files
    }

    fun refreshWorkspaceFiles() {
        val ws = runtimeManager.workspaceDir
        val files = if (ws.isDirectory) {
            ws.listFiles()
                ?.filter { it.isFile && it.name != "upload_chunk.bin" }
                ?.sortedByDescending { it.lastModified() }
                .orEmpty()
        } else {
            emptyList()
        }
        _workspaceFiles.value = files
    }

    // ---- Settings ----

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { settingsRepository.setLanguage(language) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun completeOnboarding() {
        viewModelScope.launch { settingsRepository.setOnboardingCompleted(true) }
    }

    fun reopenOnboarding() {
        viewModelScope.launch { settingsRepository.setOnboardingCompleted(false) }
    }

    fun setSessionName(raw: String) {
        viewModelScope.launch {
            val current = settingsRepository.current().colab
            settingsRepository.setColabSettings(
                current.copy(sessionName = ColabBridge.sanitizeSessionName(raw)),
            )
        }
    }

    fun setGpu(gpu: String) {
        viewModelScope.launch {
            val current = settingsRepository.current().colab
            settingsRepository.setColabSettings(current.copy(gpu = gpu))
        }
    }

    fun setTimeoutSec(timeoutSec: Int) {
        viewModelScope.launch {
            val current = settingsRepository.current().colab
            settingsRepository.setColabSettings(current.copy(timeoutSec = timeoutSec.coerceIn(60, 1800)))
        }
    }

    fun setKeepSessionAlive(keep: Boolean) {
        viewModelScope.launch {
            val current = settingsRepository.current().colab
            settingsRepository.setColabSettings(current.copy(keepSessionAlive = keep))
        }
    }

    fun setModelId(modelId: String) {
        viewModelScope.launch {
            val normalized = com.colabez.app.core.util.PromptTranslator.normalizeModelInput(modelId)
            val current = settingsRepository.current().colab
            val preset = ColabBridge.findCatalogModel(normalized)
            settingsRepository.setColabSettings(
                current.copy(
                    modelId = normalized,
                    defaultSteps = preset?.defaultSteps ?: current.defaultSteps,
                    defaultGuidance = preset?.defaultGuidance?.toFloat() ?: current.defaultGuidance,
                    defaultWidth = preset?.let { ColabBridge.parseSize(it.defaultSize).first } ?: current.defaultWidth,
                    defaultHeight = preset?.let { ColabBridge.parseSize(it.defaultSize).second } ?: current.defaultHeight,
                ),
            )
        }
    }

    fun setHfToken(token: String) {
        viewModelScope.launch {
            val current = settingsRepository.current().colab
            settingsRepository.setColabSettings(current.copy(hfToken = token.trim()))
        }
    }

    // ---- Runtime & Auth ----

    fun installAlpine() {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            _busyLabel.value = "Installing Alpine Linux…"
            _installProgress.value = null
            try {
                runtimeManager.install { progress ->
                    _installProgress.value = progress
                }
                _commandOutput.value = "Alpine Linux installed successfully."
            } catch (t: Throwable) {
                _commandOutput.value = "Install failed: ${t.message ?: t::class.simpleName}"
            } finally {
                _installProgress.value = null
                _busy.value = false
                _busyLabel.value = null
                refreshAll()
            }
        }
    }

    fun installColabCli() {
        if (_busy.value) return
        val basePreset = RuntimePresets.ALL.first { it.id == "base" }
        val colabPreset = RuntimePresets.ALL.first { it.id == "colab" }
        runTask("Installing Colab CLI…", { _commandOutput.value = it }) {
            val status = runtimeManager.status()
            if (!status.installed) {
                return@runTask "Alpine Linux is not installed yet."
            }
            if ("base" !in status.installedPresetIds) {
                val baseResult = runtimeManager.installPreset(basePreset)
                if (baseResult is RuntimeExecResult.Failed) {
                    return@runTask "Base tools failed: ${baseResult.message}\n${baseResult.hint.orEmpty()}"
                }
            }
            val result = runtimeManager.installPreset(colabPreset)
            formatExecResult(result)
        }
    }

    fun startGoogleLogin() {
        if (_busy.value) return
        runTask("Starting Google OAuth…", { _commandOutput.value = it }) {
            val result = runtimeManager.run(
                command = ColabBridge.startLoginCommand(),
                timeoutMs = 90_000L,
                label = "Colab OAuth start",
                activityTitle = "ColabEz Auth",
                activityBadge = "login",
            )
            val raw = extractStdout(result)
            val url = ColabBridge.parseAuthUrl(raw)
            if (!url.isNullOrBlank()) {
                _authUrl.value = url
            }
            ColabBridge.parseEmail(raw)?.let { _accountEmail.value = it }
            formatExecResult(result)
        }
    }

    fun submitAuthCode(codeOrUrl: String) {
        if (_busy.value || codeOrUrl.isBlank()) return
        runTask("Completing Google login…", { _commandOutput.value = it }) {
            val result = runtimeManager.run(
                command = ColabBridge.finishLoginCommand(codeOrUrl.trim()),
                timeoutMs = 90_000L,
                label = "Colab OAuth finish",
                activityTitle = "ColabEz Auth",
                activityBadge = "verify",
            )
            val raw = extractStdout(result)
            if (ColabBridge.isAuthCompleted(raw)) {
                _authUrl.value = null
            }
            val parsedEmail = ColabBridge.parseEmail(raw)
            if (parsedEmail != null) {
                _accountEmail.value = parsedEmail
            } else if (ColabBridge.isAuthCompleted(raw)) {
                val whoRes = runtimeManager.run(ColabBridge.whoamiCommand(), timeoutMs = 30_000L, label = "colab whoami")
                ColabBridge.parseEmail(extractStdout(whoRes))?.let { _accountEmail.value = it }
            }
            formatExecResult(result)
        }
    }

    fun logoutGoogle() {
        if (_busy.value) return
        runTask("Signing out…", { _commandOutput.value = it }) {
            _authUrl.value = null
            _accountEmail.value = null
            val result = runtimeManager.run(
                command = ColabBridge.logoutCommand(),
                timeoutMs = 30_000L,
                label = "Colab logout",
            )
            formatExecResult(result)
        }
    }

    fun clearRuntimeCache() {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            _busyLabel.value = "Clearing Alpine cache…"
            try {
                val freed = runtimeManager.clearCaches()
                _commandOutput.value = "Cleared ${formatFileSize(freed)} of Alpine cache."
            } finally {
                _busy.value = false
                _busyLabel.value = null
                refreshAll()
            }
        }
    }

    fun resetAlpine() {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            _busyLabel.value = "Resetting Alpine…"
            try {
                runtimeManager.uninstall()
                _authUrl.value = null
                _accountEmail.value = null
                _commandOutput.value = "Alpine Linux reset completed."
            } finally {
                _busy.value = false
                _busyLabel.value = null
                refreshAll()
            }
        }
    }

    fun stopCurrentTask() {
        uploadCancelRequested.set(true)
        runtimeManager.stopCurrent()
        _busy.value = false
        _busyLabel.value = null
        _uploadProgress.value = null
    }

    // ---- Home / Colab CLI Actions ----

    fun checkColabStatus() {
        val session = settings.value.colab.sessionName
        runCommandToHome(ColabBridge.statusCommand(session), "Checking session status…")
    }

    fun listColabSessions() {
        runCommandToHome(ColabBridge.sessionsCommand(), "Listing Colab sessions…")
    }

    fun checkColabUsage() {
        runCommandToHome(ColabBridge.usageCommand(), "Checking Colab usage…")
    }

    fun startColabVm() {
        val cfg = settings.value.colab
        runCommandToHome(
            command = ColabBridge.startVmCommand(cfg.sessionName, cfg.gpu),
            label = "Starting ${cfg.gpu} VM (${cfg.sessionName})…",
        )
    }

    fun checkWhoAmI() {
        runTask("Checking account…", { _commandOutput.value = it }) {
            val result = runtimeManager.run(ColabBridge.whoamiCommand(), timeoutMs = 45_000L, label = "colab whoami")
            ColabBridge.parseEmail(extractStdout(result))?.let { _accountEmail.value = it }
            formatExecResult(result)
        }
    }

    fun stopColabSession() {
        val session = settings.value.colab.sessionName
        runCommandToHome(ColabBridge.stopCommand(session), "Stopping session $session…")
    }

    fun runCommandToHome(command: String, label: String = command) {
        val trimmed = command.trim()
        if (_busy.value || trimmed.isEmpty()) return
        viewModelScope.launch { settingsRepository.addRecentCommand(trimmed) }
        runTask(label, { _commandOutput.value = it }) {
            val timeoutMs = settings.value.colab.timeoutSec * 1_000L
            val result = runtimeManager.run(
                command = trimmed,
                timeoutMs = timeoutMs,
                label = label.take(60),
                activityTitle = "ColabEz CLI",
                activityBadge = "running",
            )
            formatExecResult(result)
        }
    }

    fun clearHomeOutput() {
        _commandOutput.value = null
    }

    // ---- Console ----

    fun runConsoleCommand(command: String) {
        val trimmed = command.trim()
        if (_busy.value || trimmed.isEmpty()) return
        viewModelScope.launch {
            _busy.value = true
            _busyLabel.value = trimmed.take(48)
            try {
                val result = runtimeManager.run(
                    command = trimmed,
                    timeoutMs = settings.value.colab.timeoutSec * 1_000L,
                    label = trimmed.take(48),
                    activityTitle = "ColabEz Console",
                    activityBadge = "shell",
                )
                val isError = result is RuntimeExecResult.Failed ||
                    (result is RuntimeExecResult.Completed && result.exitCode != 0)
                val entry = ConsoleEntry(
                    command = trimmed,
                    output = formatExecResult(result),
                    isError = isError,
                )
                _consoleHistory.value = _consoleHistory.value + entry
            } finally {
                _busy.value = false
                _busyLabel.value = null
                refreshAll()
            }
        }
    }

    fun clearConsole() {
        _consoleHistory.value = emptyList()
    }

    // ---- Files ----

    fun importFileToWorkspace(uri: Uri, uploadAfter: Boolean = false) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            _busyLabel.value = "Importing file…"
            try {
                val copiedFile = withContext(Dispatchers.IO) {
                    val displayName = queryDisplayName(uri) ?: "file_${System.currentTimeMillis()}"
                    val safeName = displayName.replace(Regex("""[^A-Za-z0-9._\-]"""), "_")
                    runtimeManager.workspaceDir.mkdirs()
                    val dest = File(runtimeManager.workspaceDir, safeName)
                    contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(dest).use { output ->
                            input.copyTo(output)
                        }
                    } ?: error("Cannot open selected file")
                    dest
                }
                refreshWorkspaceFiles()
                if (uploadAfter) {
                    val session = settings.value.colab.sessionName
                    val remotePath = "/content/${copiedFile.name}"
                    val result = runtimeManager.run(
                        command = "colab upload -s ${ColabBridge.shellQuote(session)} ${ColabBridge.shellQuote("/workspace/${copiedFile.name}")} ${ColabBridge.shellQuote(remotePath)} 2>&1",
                        timeoutMs = 300_000L,
                        label = "Upload ${copiedFile.name}",
                    )
                    _commandOutput.value = formatExecResult(result)
                } else {
                    _commandOutput.value = "Imported to /workspace/${copiedFile.name} (${formatFileSize(copiedFile.length())})"
                }
            } catch (t: Throwable) {
                _commandOutput.value = "Import error: ${t.message}"
            } finally {
                _busy.value = false
                _busyLabel.value = null
                refreshWorkspaceFiles()
            }
        }
    }

    fun uploadWorkspaceFileToColab(file: File, targetPath: String) {
        if (_busy.value || !file.isFile) return
        val session = settings.value.colab.sessionName
        val safeTarget = targetPath.trim().ifBlank { "/content/${file.name}" }
        val cmd = "colab upload -s ${ColabBridge.shellQuote(session)} ${ColabBridge.shellQuote("/workspace/${file.name}")} ${ColabBridge.shellQuote(safeTarget)} 2>&1"
        runCommandToHome(cmd, "Uploading ${file.name}…")
    }

    fun downloadFileFromColab(remotePath: String) {
        val cleanRemote = remotePath.trim()
        if (_busy.value || cleanRemote.isEmpty()) return
        val session = settings.value.colab.sessionName
        val fileName = cleanRemote.substringAfterLast('/').replace(Regex("""[^A-Za-z0-9._\-]"""), "_").ifBlank { "downloaded_file" }
        val cmd = "colab download -s ${ColabBridge.shellQuote(session)} ${ColabBridge.shellQuote(cleanRemote)} ${ColabBridge.shellQuote("/workspace/$fileName")} 2>&1"
        runCommandToHome(cmd, "Downloading $fileName…")
    }

    fun deleteWorkspaceFile(file: File) {
        runCatching { file.delete() }
        refreshWorkspaceFiles()
    }

    // ---- Image Studio ----

    fun prepareStudioModel(modelId: String? = null) {
        val cfg = settings.value.colab
        val rawModel = modelId?.trim()?.takeIf { it.isNotEmpty() } ?: cfg.modelId
        val targetModel = com.colabez.app.core.util.PromptTranslator.normalizeModelInput(rawModel)
        runTask("Preparing $targetModel…", { _studioOutput.value = it }) {
            ensureScripts()
            val setupRes = runtimeManager.run(ColabBridge.setupCommand(), timeoutMs = 60_000L, label = "Sync studio scripts")
            if (setupRes is RuntimeExecResult.Failed) {
                return@runTask formatExecResult(setupRes)
            }
            val result = runtimeManager.run(
                command = ColabBridge.buildInstallModelCommand(
                    sessionName = cfg.sessionName,
                    gpu = cfg.gpu,
                    modelId = targetModel,
                    hfToken = cfg.hfToken.ifBlank { null },
                    familyHint = cfg.modelFamily,
                ),
                timeoutMs = 900_000L,
                label = "Warmup $targetModel",
                activityTitle = "ColabEz Studio",
                activityBadge = "warmup",
            )
            formatExecResult(result)
        }
    }

    fun generateImage(
        prompt: String,
        negativePrompt: String,
        size: String,
        steps: Int,
        guidance: Double,
    ) {
        val cfg = settings.value.colab
        val trimmedPrompt = prompt.trim()
        if (trimmedPrompt.isEmpty()) return
        val targetModel = com.colabez.app.core.util.PromptTranslator.normalizeModelInput(cfg.modelId)
        runTask("Generating image…", { _studioOutput.value = it }) {
            val setupRes = runtimeManager.run(ColabBridge.setupCommand(), timeoutMs = 60_000L, label = "Sync studio scripts")
            if (setupRes is RuntimeExecResult.Failed) {
                return@runTask formatExecResult(setupRes)
            }
            val cmd = ColabBridge.buildGenerateCommand(
                sessionName = cfg.sessionName,
                gpu = cfg.gpu,
                modelId = targetModel,
                prompt = trimmedPrompt,
                negativePrompt = negativePrompt.ifBlank { null },
                size = size,
                steps = steps,
                hfToken = cfg.hfToken.ifBlank { null },
                guidance = guidance,
                familyHint = cfg.modelFamily,
            )
            val result = runtimeManager.run(
                command = cmd,
                timeoutMs = cfg.timeoutSec * 1_000L,
                label = "Generate ${cfg.modelId}",
                activityTitle = "ColabEz Studio",
                activityBadge = "render",
            )
            refreshGallery()
            formatExecResult(result)
        }
    }

    fun inspectRemoteCache() {
        val cfg = settings.value.colab
        runTask("Inspecting Colab GPU cache…", { _studioOutput.value = it }) {
            runtimeManager.run(ColabBridge.setupCommand(), timeoutMs = 60_000L, label = "Sync scripts")
            val result = runtimeManager.run(
                command = ColabBridge.buildInspectModelsCommand(cfg.sessionName),
                timeoutMs = 90_000L,
                label = "Inspect Colab cache",
            )
            val raw = extractStdout(result)
            _inventory.value = ColabBridge.parseRemoteInventory(raw)
            formatExecResult(result)
        }
    }

    fun clearRemoteCache(modelId: String? = null) {
        val cfg = settings.value.colab
        runTask("Clearing Colab cache…", { _studioOutput.value = it }) {
            runtimeManager.run(ColabBridge.setupCommand(), timeoutMs = 60_000L, label = "Sync scripts")
            val result = runtimeManager.run(
                command = ColabBridge.buildClearModelCacheCommand(cfg.sessionName, modelId),
                timeoutMs = 90_000L,
                label = "Clear Colab cache",
            )
            formatExecResult(result)
        }
    }

    fun importAndUploadLocalModel(uri: Uri) {
        if (_busy.value) return
        uploadCancelRequested.set(false)
        viewModelScope.launch {
            _busy.value = true
            _busyLabel.value = "Preparing model upload…"
            _uploadProgress.value = 0f
            try {
                val cfg = settings.value.colab
                val displayName = withContext(Dispatchers.IO) {
                    queryDisplayName(uri) ?: "custom_model.safetensors"
                }
                if (!ColabBridge.isSupportedLocalModelFile(displayName)) {
                    _studioOutput.value = "Unsupported model file. Use .safetensors, .ckpt, or .gguf."
                    return@launch
                }
                val fileSize = withContext(Dispatchers.IO) { queryFileSize(uri) }
                if (fileSize <= 0L) {
                    _studioOutput.value = "Cannot determine file size for $displayName."
                    return@launch
                }
                val remotePath = ColabBridge.remoteModelPathFor(displayName)
                val remotePartPath = "$remotePath.part"
                val chunkFile = File(runtimeManager.workspaceDir, "upload_chunk.bin")
                runtimeManager.workspaceDir.mkdirs()

                runtimeManager.run(ColabBridge.setupCommand(), timeoutMs = 60_000L, label = "Sync upload scripts")
                val probeRes = runtimeManager.run(
                    command = ColabBridge.buildUploadProbeCommand(
                        sessionName = cfg.sessionName,
                        gpu = cfg.gpu,
                        remotePath = remotePath,
                        expectedSizeBytes = fileSize,
                    ),
                    timeoutMs = 120_000L,
                    label = "Probe remote model",
                )
                val probe = ColabBridge.parseUploadProbe(extractStdout(probeRes))
                var offset = probe?.offsetBytes ?: 0L
                val totalDigest = MessageDigest.getInstance("SHA-256")

                if (probe?.state != "COMPLETE") {
                    withContext(Dispatchers.IO) {
                        contentResolver.openInputStream(uri)?.use { stream ->
                            // Fast-forward hash for already uploaded bytes
                            var skipped = 0L
                            val buf = ByteArray(64 * 1024)
                            while (skipped < offset) {
                                val toRead = minOf(buf.size.toLong(), offset - skipped).toInt()
                                val n = stream.read(buf, 0, toRead)
                                if (n <= 0) break
                                totalDigest.update(buf, 0, n)
                                skipped += n
                            }
                            val chunkSize = ColabBridge.UPLOAD_CHUNK_BYTES
                            val chunkBuf = ByteArray(chunkSize)
                            while (offset < fileSize && !uploadCancelRequested.get()) {
                                var readTotal = 0
                                while (readTotal < chunkSize) {
                                    val n = stream.read(chunkBuf, readTotal, chunkSize - readTotal)
                                    if (n <= 0) break
                                    readTotal += n
                                }
                                if (readTotal <= 0) break
                                chunkFile.writeBytes(chunkBuf.copyOf(readTotal))
                                totalDigest.update(chunkBuf, 0, readTotal)
                                val chunkSha = sha256Hex(chunkBuf, readTotal)
                                _busyLabel.value = "Uploading ${formatFileSize(offset)} / ${formatFileSize(fileSize)}"
                                _uploadProgress.value = (offset.toFloat() / fileSize.toFloat()).coerceIn(0f, 1f)

                                val chunkRes = runtimeManager.run(
                                    command = ColabBridge.buildUploadChunkCommand(
                                        sessionName = cfg.sessionName,
                                        remotePartPath = remotePartPath,
                                        chunkSha256Hex = chunkSha,
                                        expectedOffsetBytes = offset,
                                    ),
                                    timeoutMs = 240_000L,
                                    label = "Upload chunk",
                                )
                                if (!ColabBridge.isChunkAppended(extractStdout(chunkRes))) {
                                    _studioOutput.value = "Chunk upload stopped:\n${formatExecResult(chunkRes)}"
                                    return@use
                                }
                                offset += readTotal
                            }
                        }
                    }
                    chunkFile.delete()
                    if (uploadCancelRequested.get()) {
                        _studioOutput.value = "Upload cancelled at ${formatFileSize(offset)}."
                        return@launch
                    }
                    val finRes = runtimeManager.run(
                        command = ColabBridge.buildUploadFinalizeCommand(
                            sessionName = cfg.sessionName,
                            remotePath = remotePath,
                            expectedSizeBytes = fileSize,
                        ),
                        timeoutMs = 90_000L,
                        label = "Finalize upload",
                    )
                    if (!ColabBridge.isUploadFinalized(extractStdout(finRes))) {
                        _studioOutput.value = "Finalize failed:\n${formatExecResult(finRes)}"
                        return@launch
                    }
                }

                val sha = totalDigest.digest().joinToString("") { "%02x".format(it) }
                val newModel = ColabLocalModel(
                    id = UUID.randomUUID().toString(),
                    displayName = displayName,
                    fileName = ColabBridge.sanitizeModelFileName(displayName),
                    remotePath = remotePath,
                    sizeBytes = fileSize,
                    sha256 = sha,
                    family = ColabBridge.defaultFamilyHintFor(displayName, fileSize),
                )
                val updated = cfg.copy(
                    modelId = remotePath,
                    localModels = listOf(newModel) + cfg.localModels.filterNot { it.remotePath == remotePath },
                )
                settingsRepository.setColabSettings(updated)
                _uploadProgress.value = 1f
                _studioOutput.value = "Uploaded $displayName (${formatFileSize(fileSize)}) → $remotePath"
            } catch (t: Throwable) {
                _studioOutput.value = "Upload error: ${t.message ?: t::class.simpleName}"
            } finally {
                _uploadProgress.value = null
                _busy.value = false
                _busyLabel.value = null
                refreshAll()
            }
        }
    }

    fun deleteGalleryImage(file: File) {
        runCatching { file.delete() }
        refreshGallery()
    }

    // ---- Helpers ----

    private fun ensureScripts() {
        // ColabBridge.ensureLocalScripts is called automatically by ColabBridge.setupCommand()
    }

    private fun runTask(
        label: String,
        onOutput: (String) -> Unit,
        block: suspend () -> String,
    ) {
        viewModelScope.launch {
            _busy.value = true
            _busyLabel.value = label
            try {
                onOutput(block())
            } catch (t: Throwable) {
                onOutput("Error: ${t.message ?: t::class.simpleName}")
            } finally {
                _busy.value = false
                _busyLabel.value = null
                refreshAll()
            }
        }
    }

    private fun extractStdout(result: RuntimeExecResult): String = when (result) {
        is RuntimeExecResult.Completed -> result.stdout
        is RuntimeExecResult.TimedOut -> result.stdout
        is RuntimeExecResult.Cancelled -> result.stdout
        is RuntimeExecResult.Failed -> "${result.message}\n${result.hint.orEmpty()}"
    }

    private fun formatExecResult(result: RuntimeExecResult): String = when (result) {
        is RuntimeExecResult.Completed -> {
            val cleaned = ColabBridge.formatTailLog(result.stdout)
            val stderr = ColabBridge.formatTailLog(result.stderr)
            buildString {
                if (cleaned.isNotBlank()) append(cleaned)
                if (stderr.isNotBlank()) {
                    if (isNotEmpty()) append("\n")
                    append(stderr)
                }
                if (isEmpty()) append("Done (exit ${result.exitCode}).")
            }
        }
        is RuntimeExecResult.TimedOut -> "Timed out after ${result.timeoutMs / 1000}s.\n${ColabBridge.formatTailLog(result.stdout)}"
        is RuntimeExecResult.Cancelled -> "Cancelled.\n${ColabBridge.formatTailLog(result.stdout)}"
        is RuntimeExecResult.Failed -> "${result.message}\n${result.hint.orEmpty()}"
    }

    private fun queryDisplayName(uri: Uri): String? {
        return contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }

    private fun queryFileSize(uri: Uri): Long {
        return contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getLong(0) else -1L
        } ?: -1L
    }

    private fun sha256Hex(bytes: ByteArray, length: Int): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(bytes, 0, length)
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        private val IMAGE_EXTENSIONS = listOf(".png", ".jpg", ".jpeg", ".webp")
    }
}
