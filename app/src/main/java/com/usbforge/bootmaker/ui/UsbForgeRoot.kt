package com.usbforge.bootmaker.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.usbforge.bootmaker.model.LogLevel
import com.usbforge.bootmaker.ui.components.ConfirmFlashDialog
import com.usbforge.bootmaker.ui.components.PermissionGuardSheet
import com.usbforge.bootmaker.ui.screens.FlashScreen
import com.usbforge.bootmaker.ui.screens.OsStoreScreen
import com.usbforge.bootmaker.ui.state.MainViewModel
import com.usbforge.bootmaker.ui.theme.ForgeAmber
import com.usbforge.bootmaker.ui.theme.ForgeCrimson
import com.usbforge.bootmaker.ui.theme.MonoTabularStyle

enum class ForgeDestination(val label: String, val icon: ImageVector) {
    FLASH("Flash", Icons.Default.Bolt),
    OS_STORE("OS Store", Icons.Default.CloudDownload)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsbForgeRoot(
    viewModel: MainViewModel,
    isExpandedWidth: Boolean
) {
    val isRooted by viewModel.usbManager.isRootAvailable.collectAsState()

    // Strict security policy: Shin ISO Mobile does not run on rooted devices
    if (isRooted) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = ForgeCrimson,
                    modifier = Modifier.size(64.dp)
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Device Not Supported",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Shin ISO Mobile does not run on rooted devices for security reasons. Please use an unrooted Android phone or tablet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    var currentTab by remember { mutableStateOf(ForgeDestination.FLASH) }
    var showLogSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val source by viewModel.selectedSource.collectAsState()
    val devices by viewModel.usbManager.devices.collectAsState()
    val selectedTargetId by viewModel.selectedTargetId.collectAsState()
    val capabilityMode by viewModel.usbManager.capabilityMode.collectAsState()
    val writeConfig by viewModel.writeConfig.collectAsState()
    val progress by viewModel.writeEngine.progress.collectAsState()
    val catalog by viewModel.downloadManager.catalog.collectAsState()
    val downloadTasks by viewModel.downloadManager.tasks.collectAsState()
    val logEntries by viewModel.logStore.entries.collectAsState()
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

    LaunchedEffect(toastEvent) {
        toastEvent?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearToast()
        }
    }

    val selectedTarget = devices.firstOrNull { it.id == selectedTargetId } ?: devices.firstOrNull()

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Shin ISO Mobile",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                actions = {
                    IconButton(onClick = { showLogSheet = true }) {
                        Icon(Icons.Default.Terminal, contentDescription = "View activity logs")
                    }
                    IconButton(onClick = { viewModel.cycleTheme() }) {
                        Icon(Icons.Default.LightMode, contentDescription = "Switch theme")
                    }
                }
            )
        },
        bottomBar = {
            if (!isExpandedWidth) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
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
                NavigationRail(
                    modifier = Modifier.fillMaxHeight(),
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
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
                    ForgeDestination.FLASH -> FlashScreen(
                        source = source,
                        devices = devices,
                        selectedTarget = selectedTarget,
                        capabilityMode = capabilityMode,
                        verifyAfterWrite = writeConfig.verifyAfterWrite,
                        dryRun = writeConfig.dryRun,
                        progress = progress,
                        isExpanded = isExpandedWidth,
                        onPickSaf = { safLauncher.launch(arrayOf("*/*")) },
                        onGoToStore = { currentTab = ForgeDestination.OS_STORE },
                        onRefreshUsb = { viewModel.refreshUsb() },
                        onSelectTarget = { viewModel.selectTarget(it) },
                        onOpenPermissionInfo = { viewModel.openPermissionSheet(true) },
                        onVerifyToggle = { viewModel.updateVerifyAfterWrite(it) },
                        onStartClick = { viewModel.requestStartFlash() },
                        onPause = { viewModel.writeEngine.pause() },
                        onResume = { viewModel.writeEngine.resume() },
                        onCancel = { viewModel.writeEngine.cancel() },
                        onReset = { viewModel.writeEngine.reset() }
                    )

                    ForgeDestination.OS_STORE -> OsStoreScreen(
                        catalog = catalog,
                        tasks = downloadTasks,
                        isExpanded = isExpandedWidth,
                        onRefreshCatalog = { viewModel.refreshCatalogRemote() },
                        onStartOrResume = { viewModel.startOrResumeDownload(it) },
                        onPause = { viewModel.pauseDownload(it) }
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

    if (showConfirmDialog && source != null && selectedTarget != null) {
        ConfirmFlashDialog(
            source = source!!,
            target = selectedTarget,
            dryRun = writeConfig.dryRun,
            onConfirm = { viewModel.startConfirmedFlash() },
            onDismiss = { viewModel.dismissConfirmDialog() }
        )
    }

    if (showLogSheet) {
        ModalBottomSheet(onDismissRequest = { showLogSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Activity Log", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(
                        onClick = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cb.setPrimaryClip(ClipData.newPlainText("Shin ISO Mobile Logs", viewModel.logStore.formatAsPlainText()))
                        }
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null)
                        Text("Copy")
                    }
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 340.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(logEntries.asReversed(), key = { it.id }) { entry ->
                        val color = when (entry.level) {
                            LogLevel.INFO -> MaterialTheme.colorScheme.primary
                            LogLevel.WARN -> ForgeAmber
                            LogLevel.ERR -> ForgeCrimson
                        }
                        Text(
                            text = "[${entry.level.tag}] ${entry.source}: ${entry.message}",
                            style = MonoTabularStyle.copy(
                                fontSize = MaterialTheme.typography.labelSmall.fontSize,
                                color = color
                            )
                        )
                    }
                }
            }
        }
    }
}
