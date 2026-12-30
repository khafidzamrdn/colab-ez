package com.colabez.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.colabez.app.core.i18n.LocalStrings
import com.colabez.app.core.i18n.stringsFor
import com.colabez.app.core.ui.theme.ColabEzTheme
import com.colabez.app.feature.main.ColabEzViewModel
import com.colabez.app.ui.ConsoleScreen
import com.colabez.app.ui.FilesScreen
import com.colabez.app.ui.HomeScreen
import com.colabez.app.ui.OnboardingScreen
import com.colabez.app.ui.SettingsScreen
import com.colabez.app.ui.StudioScreen

private data class NavTab(
    val label: String,
    val icon: ImageVector,
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as ColabEzApplication).container
        setContent {
            val vm: ColabEzViewModel = viewModel(
                factory = object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T {
                        return ColabEzViewModel(
                            settingsRepository = container.settingsRepository,
                            runtimeManager = container.microRuntimeManager,
                            contentResolver = container.appContext.contentResolver,
                        ) as T
                    }
                },
            )
            ColabEzRoot(vm)
        }
    }
}

@Composable
private fun ColabEzRoot(vm: ColabEzViewModel) {
    val settings by vm.settings.collectAsState()
    val status by vm.runtimeStatus.collectAsState()
    val installProgress by vm.installProgress.collectAsState()
    val busy by vm.busy.collectAsState()
    val busyLabel by vm.busyLabel.collectAsState()
    val authUrl by vm.authUrl.collectAsState()
    val accountEmail by vm.accountEmail.collectAsState()
    val commandOutput by vm.commandOutput.collectAsState()
    val studioOutput by vm.studioOutput.collectAsState()
    val uploadProgress by vm.uploadProgress.collectAsState()
    val inventory by vm.inventory.collectAsState()
    val gallery by vm.galleryImages.collectAsState()
    val workspaceFiles by vm.workspaceFiles.collectAsState()
    val consoleHistory by vm.consoleHistory.collectAsState()

    val notifPermission = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {}

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val strings = stringsFor(settings.language)
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    ColabEzTheme(themeMode = settings.themeMode) {
        CompositionLocalProvider(LocalStrings provides strings) {
            Surface(
                modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
                color = MaterialTheme.colorScheme.background,
            ) {
                if (!settings.onboardingCompleted) {
                    OnboardingScreen(
                        status = status,
                        language = settings.language,
                        busy = busy,
                        busyLabel = busyLabel,
                        installProgress = installProgress,
                        authUrl = authUrl,
                        output = commandOutput,
                        onSetLanguage = vm::setLanguage,
                        onInstallAlpine = vm::installAlpine,
                        onInstallColab = vm::installColabCli,
                        onStartLogin = vm::startGoogleLogin,
                        onSubmitAuthCode = vm::submitAuthCode,
                        onFinish = vm::completeOnboarding,
                    )
                } else {
                    val tabs = listOf(
                        NavTab(strings.navHome, Icons.Outlined.Home),
                        NavTab(strings.navStudio, Icons.Outlined.AutoAwesome),
                        NavTab(strings.navFiles, Icons.Outlined.Folder),
                        NavTab(strings.navConsole, Icons.Outlined.Terminal),
                        NavTab(strings.navSettings, Icons.Outlined.Settings),
                    )
                    Scaffold(
                        bottomBar = {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            ) {
                                tabs.forEachIndexed { index, tab ->
                                    NavigationBarItem(
                                        selected = selectedTab == index,
                                        onClick = { selectedTab = index },
                                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                                        label = { Text(tab.label, maxLines = 1) },
                                    )
                                }
                            }
                        },
                    ) { innerPadding ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                        ) {
                            if (busy && !busyLabel.isNullOrBlank()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            busyLabel.orEmpty(),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            maxLines = 1,
                                        )
                                    }
                                    TextButton(onClick = vm::stopCurrentTask) {
                                        Text(
                                            strings.stop,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                when (selectedTab) {
                                    0 -> HomeScreen(
                                        status = status,
                                        settings = settings,
                                        accountEmail = accountEmail,
                                        busy = busy,
                                        output = commandOutput,
                                        onSelectGpu = vm::setGpu,
                                        onCheckStatus = vm::checkColabStatus,
                                        onListSessions = vm::listColabSessions,
                                        onStartVm = vm::startColabVm,
                                        onCheckUsage = vm::checkColabUsage,
                                        onStopSession = vm::stopColabSession,
                                        onOpenStudio = { selectedTab = 1 },
                                        onRunCommand = { vm.runCommandToHome(it) },
                                        onClearOutput = vm::clearHomeOutput,
                                        onOpenSetup = vm::reopenOnboarding,
                                    )
                                    1 -> StudioScreen(
                                        status = status,
                                        settings = settings,
                                        busy = busy,
                                        uploadProgress = uploadProgress,
                                        output = studioOutput,
                                        inventory = inventory,
                                        gallery = gallery,
                                        onSelectModel = vm::setModelId,
                                        onSetHfToken = vm::setHfToken,
                                        onWarmup = vm::prepareStudioModel,
                                        onGenerate = vm::generateImage,
                                        onImportModel = vm::importAndUploadLocalModel,
                                        onInspectCache = vm::inspectRemoteCache,
                                        onClearCache = { vm.clearRemoteCache() },
                                        onDeleteImage = vm::deleteGalleryImage,
                                    )
                                    2 -> FilesScreen(
                                        status = status,
                                        files = workspaceFiles,
                                        busy = busy,
                                        output = commandOutput,
                                        onImportAndUpload = { uri -> vm.importFileToWorkspace(uri, uploadAfter = true) },
                                        onUploadExisting = vm::uploadWorkspaceFileToColab,
                                        onDownloadFromColab = vm::downloadFileFromColab,
                                        onDeleteFile = vm::deleteWorkspaceFile,
                                    )
                                    3 -> ConsoleScreen(
                                        status = status,
                                        history = consoleHistory,
                                        busy = busy,
                                        onRun = vm::runConsoleCommand,
                                        onClear = vm::clearConsole,
                                    )
                                    4 -> SettingsScreen(
                                        settings = settings,
                                        status = status,
                                        accountEmail = accountEmail,
                                        busy = busy,
                                        onSetLanguage = vm::setLanguage,
                                        onSetTheme = vm::setThemeMode,
                                        onSetSessionName = vm::setSessionName,
                                        onSetGpu = vm::setGpu,
                                        onSetTimeoutSec = vm::setTimeoutSec,
                                        onSetKeepAlive = vm::setKeepSessionAlive,
                                        onOpenSetup = vm::reopenOnboarding,
                                        onLogout = vm::logoutGoogle,
                                        onReinstallColab = vm::installColabCli,
                                        onClearCache = vm::clearRuntimeCache,
                                        onResetAlpine = vm::resetAlpine,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
