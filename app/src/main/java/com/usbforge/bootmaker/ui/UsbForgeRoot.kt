package com.usbforge.bootmaker.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.usbforge.bootmaker.core.AppConfig
import com.usbforge.bootmaker.ui.components.ConfirmFlashDialog
import com.usbforge.bootmaker.ui.components.PermissionGuardSheet
import com.usbforge.bootmaker.ui.components.StatusPill
import com.usbforge.bootmaker.ui.screens.ActionStepperCard
import com.usbforge.bootmaker.ui.screens.FilesScreen
import com.usbforge.bootmaker.ui.screens.FlashScreen
import com.usbforge.bootmaker.ui.screens.LogsScreen
import com.usbforge.bootmaker.ui.screens.OsStoreScreen
import com.usbforge.bootmaker.ui.screens.PartitionConfigCard
import com.usbforge.bootmaker.ui.screens.SourceCard
import com.usbforge.bootmaker.ui.screens.UsbTargetCard
import com.usbforge.bootmaker.ui.state.MainViewModel
import com.usbforge.bootmaker.ui.theme.ForgeAmber

enum class ForgeDestination(val label: String, val icon: ImageVector) {
    FLASH("Flash", Icons.Default.Bolt),
    OS_STORE("OS Store", Icons.Default.CloudDownload),
    FILES("Files", Icons.Default.Folder),
    LOGS("Logs", Icons.Default.Terminal)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsbForgeRoot(
    viewModel: MainViewModel,
    isExpandedWidth: Boolean
) {
    var currentTab by remember { mutableStateOf(ForgeDestination.FLASH) }
    val snackbarHostState = remember { SnackbarHostState() }

    val source by viewModel.selectedSource.collectAsState()
    val devices by viewModel.usbManager.devices.collectAsState()
    val selectedTargetId by viewModel.selectedTargetId.collectAsState()
    val capabilityMode by viewModel.usbManager.capabilityMode.collectAsState()
    val isScanningUsb by viewModel.usbManager.isScanning.collectAsState()
    val writeConfig by viewModel.writeConfig.collectAsState()
    val progress by viewModel.writeEngine.progress.collectAsState()
    val catalog by viewModel.downloadManager.catalog.collectAsState()
    val catalogSource by viewModel.downloadManager.catalogSource.collectAsState()
    val downloadTasks by viewModel.downloadManager.tasks.collectAsState()
    val localFiles by viewModel.downloadedFiles.collectAsState()
    val logEntries by viewModel.logStore.entries.collectAsState()
    val logFilter by viewModel.logFilter.collectAsState()
    val logSearch by viewModel.logSearch.collectAsState()
    val lastSummary by viewModel.logStore.lastSummary.collectAsState()
    val showPermissionSheet by viewModel.showPermissionSheet.collectAsState()
    val showConfirmDialog by viewModel.showConfirmDialog.collectAsState()
    val toastEvent by viewModel.toastEvent.collectAsState()

    val safLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importSafUri(uri)
            currentTab = ForgeDestination.FLASH
        }
    }

    val openSafPicker: () -> Unit = {
        safLauncher.launch(arrayOf("*/*"))
    }

    LaunchedEffect(toastEvent) {
        toastEvent?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearToast()
        }
    }

    val filteredLogs = remember(logEntries, logFilter, logSearch) {
        viewModel.logStore.filter(logFilter, logSearch)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("USB Forge", style = MaterialTheme.typography.titleMedium)
                        if (AppConfig.DRY_RUN_WRITE) {
                            StatusPill(text = "DRY_RUN", color = ForgeAmber)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                actions = {
                    IconButton(onClick = { viewModel.cycleTheme() }) {
                        Icon(Icons.Default.DarkMode, contentDescription = "Switch theme mode")
                    }
                }
            )
        },
        bottomBar = {
            if (!isExpandedWidth) {
                NavigationBar {
                    ForgeDestination.entries.forEach { dest ->
                        NavigationBarItem(
                            selected = currentTab == dest,
                            onClick = { currentTab = dest },
                            icon = { Icon(dest.icon, contentDescription = dest.label) },
                            label = { Text(dest.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (isExpandedWidth) {
                NavigationRail(modifier = Modifier.fillMaxHeight()) {
                    Spacer(Modifier.height(12.dp))
                    ForgeDestination.entries.forEach { dest ->
                        NavigationRailItem(
                            selected = currentTab == dest,
                            onClick = { currentTab = dest },
                            icon = { Icon(dest.icon, contentDescription = dest.label) },
                            label = { Text(dest.label) }
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                when (currentTab) {
                    ForgeDestination.FLASH -> {
                        if (isExpandedWidth) {
                            // Tablet Master-Detail 2-column workspace
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    SourceCard(
                                        source = source,
                                        onPickSaf = openSafPicker,
                                        onLoadSampleUbuntu = { viewModel.loadSampleSourceForDryRun("ubuntu") },
                                        onLoadSampleBin = { viewModel.loadSampleSourceForDryRun("bin") }
                                    )
                                    UsbTargetCard(
                                        devices = devices,
                                        selectedTargetId = selectedTargetId,
                                        capabilityMode = capabilityMode,
                                        isScanning = isScanningUsb,
                                        onRefreshUsb = { viewModel.refreshUsb() },
                                        onSelectTarget = { viewModel.selectTarget(it) },
                                        onAttachSimUsb = { viewModel.attachSimulatedUsbForDryRun() },
                                        onOpenPermissionInfo = { viewModel.openPermissionSheet(true) }
                                    )
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    PartitionConfigCard(
                                        config = writeConfig,
                                        source = source,
                                        onSchemeChange = { viewModel.updatePartitionScheme(it) },
                                        onFsChange = { viewModel.updateFileSystem(it) },
                                        onModeChange = { viewModel.updateWriteMode(it) },
                                        onVerifyToggle = { viewModel.updateVerifyAfterWrite(it) }
                                    )
                                    ActionStepperCard(
                                        source = source,
                                        target = viewModel.getSelectedTarget(),
                                        progress = progress,
                                        dryRun = writeConfig.dryRun,
                                        onStartClick = { viewModel.requestStartFlash() },
                                        onPause = { viewModel.writeEngine.pause() },
                                        onResume = { viewModel.writeEngine.resume() },
                                        onCancel = { viewModel.writeEngine.cancel() },
                                        onReset = { viewModel.writeEngine.reset() }
                                    )
                                }
                            }
                        } else {
                            FlashScreen(
                                source = source,
                                devices = devices,
                                selectedTargetId = selectedTargetId,
                                capabilityMode = capabilityMode,
                                isScanningUsb = isScanningUsb,
                                writeConfig = writeConfig,
                                progress = progress,
                                onPickSaf = openSafPicker,
                                onLoadSampleUbuntu = { viewModel.loadSampleSourceForDryRun("ubuntu") },
                                onLoadSampleBin = { viewModel.loadSampleSourceForDryRun("bin") },
                                onRefreshUsb = { viewModel.refreshUsb() },
                                onSelectTarget = { viewModel.selectTarget(it) },
                                onAttachSimUsb = { viewModel.attachSimulatedUsbForDryRun() },
                                onOpenPermissionInfo = { viewModel.openPermissionSheet(true) },
                                onSchemeChange = { viewModel.updatePartitionScheme(it) },
                                onFsChange = { viewModel.updateFileSystem(it) },
                                onModeChange = { viewModel.updateWriteMode(it) },
                                onVerifyToggle = { viewModel.updateVerifyAfterWrite(it) },
                                onStartClick = { viewModel.requestStartFlash() },
                                onPause = { viewModel.writeEngine.pause() },
                                onResume = { viewModel.writeEngine.resume() },
                                onCancel = { viewModel.writeEngine.cancel() },
                                onReset = { viewModel.writeEngine.reset() }
                            )
                        }
                    }

                    ForgeDestination.OS_STORE -> OsStoreScreen(
                        catalog = catalog,
                        catalogSource = catalogSource,
                        tasks = downloadTasks,
                        isExpanded = isExpandedWidth,
                        onRefreshCatalog = { viewModel.refreshCatalogRemote() },
                        onStartOrResume = { viewModel.startOrResumeDownload(it) },
                        onPause = { viewModel.pauseDownload(it) }
                    )

                    ForgeDestination.FILES -> FilesScreen(
                        files = localFiles,
                        availableBytes = viewModel.downloadManager.getAvailableBytes(),
                        usedDownloadsBytes = viewModel.downloadManager.getUsedDownloadsBytes(),
                        onPickSaf = openSafPicker,
                        onSelectFile = {
                            viewModel.selectLocalFile(it)
                            currentTab = ForgeDestination.FLASH
                        },
                        onCleanupTemp = {
                            viewModel.downloadManager.cleanupTempFiles()
                            viewModel.refreshLocalFiles()
                        }
                    )

                    ForgeDestination.LOGS -> LogsScreen(
                        entries = filteredLogs,
                        filterLevel = logFilter,
                        searchQuery = logSearch,
                        lastSummary = lastSummary,
                        onFilterChange = { viewModel.setLogFilter(it) },
                        onSearchChange = { viewModel.setLogSearch(it) },
                        onFormatText = { viewModel.logStore.formatAsPlainText(it) },
                        onExportTxt = { viewModel.exportLogs() }
                    )
                }
            }
        }
    }

    if (showPermissionSheet) {
        PermissionGuardSheet(
            mode = capabilityMode,
            onDismiss = { viewModel.openPermissionSheet(false) }
        )
    }

    if (showConfirmDialog && source != null && viewModel.getSelectedTarget() != null) {
        ConfirmFlashDialog(
            source = source!!,
            target = viewModel.getSelectedTarget()!!,
            dryRun = writeConfig.dryRun,
            onConfirm = { viewModel.startConfirmedFlash() },
            onDismiss = { viewModel.dismissConfirmDialog() }
        )
    }
}
