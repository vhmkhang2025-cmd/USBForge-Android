package com.usbforge.bootmaker.ui.state

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.usbforge.bootmaker.UsbForgeApp
import com.usbforge.bootmaker.core.AppConfig
import com.usbforge.bootmaker.model.AppThemeMode
import com.usbforge.bootmaker.model.DetectedOsKind
import com.usbforge.bootmaker.model.DownloadTaskState
import com.usbforge.bootmaker.model.HashStatus
import com.usbforge.bootmaker.model.ImageFormat
import com.usbforge.bootmaker.model.ImageSource
import com.usbforge.bootmaker.model.LogLevel
import com.usbforge.bootmaker.model.OsCatalogItem
import com.usbforge.bootmaker.model.PartitionScheme
import com.usbforge.bootmaker.model.TargetFileSystem
import com.usbforge.bootmaker.model.UsbTargetDevice
import com.usbforge.bootmaker.model.WriteConfig
import com.usbforge.bootmaker.model.WriteMode
import com.usbforge.bootmaker.service.FlashForegroundService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as UsbForgeApp
    val logStore = app.logStore
    val usbManager = app.usbStorageManager
    val imageInspector = app.imageInspector
    val downloadManager = app.isoDownloadManager
    val writeEngine = app.writeEngine

    private val _themeMode = MutableStateFlow(AppThemeMode.LIGHT)
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    private val _selectedSource = MutableStateFlow<ImageSource?>(null)
    val selectedSource: StateFlow<ImageSource?> = _selectedSource.asStateFlow()

    private val _selectedTargetId = MutableStateFlow<String?>(null)
    val selectedTargetId: StateFlow<String?> = _selectedTargetId.asStateFlow()

    private val _writeConfig = MutableStateFlow(
        WriteConfig(dryRun = AppConfig.DRY_RUN_WRITE)
    )
    val writeConfig: StateFlow<WriteConfig> = _writeConfig.asStateFlow()

    private val _downloadedFiles = MutableStateFlow<List<File>>(emptyList())
    val downloadedFiles: StateFlow<List<File>> = _downloadedFiles.asStateFlow()

    private val _showPermissionSheet = MutableStateFlow(false)
    val showPermissionSheet: StateFlow<Boolean> = _showPermissionSheet.asStateFlow()

    private val _showConfirmDialog = MutableStateFlow(false)
    val showConfirmDialog: StateFlow<Boolean> = _showConfirmDialog.asStateFlow()

    private val _logFilter = MutableStateFlow<LogLevel?>(null)
    val logFilter: StateFlow<LogLevel?> = _logFilter.asStateFlow()

    private val _logSearch = MutableStateFlow("")
    val logSearch: StateFlow<String> = _logSearch.asStateFlow()

    private val _toastEvent = MutableStateFlow<String?>(null)
    val toastEvent: StateFlow<String?> = _toastEvent.asStateFlow()

    init {
        viewModelScope.launch {
            usbManager.refreshDevices(includeSimulatedFallback = false)
            downloadManager.loadCatalog(tryRemote = false)
            refreshLocalFiles()
        }
    }

    fun cycleTheme() {
        _themeMode.update {
            when (it) {
                AppThemeMode.DARK -> AppThemeMode.LIGHT
                AppThemeMode.LIGHT -> AppThemeMode.SYSTEM
                AppThemeMode.SYSTEM -> AppThemeMode.DARK
            }
        }
    }

    fun refreshUsb() {
        viewModelScope.launch {
            usbManager.refreshDevices(includeSimulatedFallback = false)
            autoSelectTargetIfNeeded()
        }
    }

    fun attachSimulatedUsbForDryRun() {
        usbManager.attachSimulatedDevice()
        autoSelectTargetIfNeeded()
        emitToast("Simulated USB target attached for DRY_RUN testing")
    }

    fun loadSampleSourceForDryRun(kind: String = "ubuntu") {
        val sample = when (kind) {
            "bin" -> ImageSource(
                id = "sample-bin",
                name = "retro_cd_game.bin",
                uriString = "sample://retro_cd_game.bin",
                format = ImageFormat.BIN,
                sizeBytes = 734_003_200L,
                detectedKind = DetectedOsKind.OPTICAL_BIN,
                hashStatus = HashStatus.SKIPPED,
                pairedCueName = "retro_cd_game.cue",
                isOpticalBinWarning = true,
                warnings = listOf(
                    ".BIN optical CD/DVD image (detected paired retro_cd_game.cue) cannot boot directly from USB. Convert to .ISO or extract files first."
                )
            )
            else -> ImageSource(
                id = "sample-ubuntu",
                name = "ubuntu-24.04.2-desktop-amd64.iso",
                uriString = "sample://ubuntu-24.04.2-desktop-amd64.iso",
                format = ImageFormat.ISO,
                sizeBytes = 6_203_355_136L,
                detectedKind = DetectedOsKind.LINUX_HYBRID_ISO,
                hashStatus = HashStatus.VERIFIED,
                computedSha256 = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
                expectedSha256 = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
                exceedsFat32Limit = true,
                warnings = listOf(
                    "Image exceeds FAT32 4 GB single-file limit. Use DD Raw mode, exFAT, or NTFS."
                )
            )
        }
        _selectedSource.value = sample
        logStore.info("UI", "Loaded demo source '${sample.name}' for safe DRY_RUN walkthrough.")
    }

    fun selectTarget(device: UsbTargetDevice) {
        _selectedTargetId.value = device.id
        if (!device.isSimulated && !device.hasPermission) {
            usbManager.requestUsbPermission(device.id)
        }
    }

    fun importSafUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val inspected = imageInspector.inspectSafUri(uri)
                _selectedSource.value = inspected
                emitToast("Loaded ${inspected.name}")
                val verified = imageInspector.computeAndVerifySha256(inspected)
                _selectedSource.value = verified
            }.onFailure {
                logStore.error("SAF", "Failed to open selected file: ${it.message}")
                emitToast("Unable to read selected file")
            }
        }
    }

    fun selectLocalFile(file: File) {
        viewModelScope.launch {
            val inspected = imageInspector.inspectFile(file)
            _selectedSource.value = inspected
            emitToast("Selected ${file.name}")
            val verified = imageInspector.computeAndVerifySha256(inspected)
            _selectedSource.value = verified
        }
    }

    fun refreshLocalFiles() {
        _downloadedFiles.value = downloadManager.listDownloadedFiles()
    }

    fun updatePartitionScheme(scheme: PartitionScheme) {
        _writeConfig.update { it.copy(partitionScheme = scheme) }
    }

    fun updateFileSystem(fs: TargetFileSystem) {
        _writeConfig.update { it.copy(fileSystem = fs) }
    }

    fun updateWriteMode(mode: WriteMode) {
        _writeConfig.update { it.copy(writeMode = mode) }
    }

    fun updateVerifyAfterWrite(enabled: Boolean) {
        _writeConfig.update { it.copy(verifyAfterWrite = enabled) }
    }

    fun openPermissionSheet(open: Boolean) {
        _showPermissionSheet.value = open
    }

    fun requestStartFlash() {
        val source = _selectedSource.value
        val target = getSelectedTarget()
        if (source == null) {
            emitToast("Select an ISO, IMG, or BIN source first")
            return
        }
        if (target == null) {
            emitToast("Connect a USB Type-C drive (or attach Simulated USB)")
            return
        }
        _showConfirmDialog.value = true
    }

    fun dismissConfirmDialog() {
        _showConfirmDialog.value = false
    }

    fun startConfirmedFlash() {
        _showConfirmDialog.value = false
        val source = _selectedSource.value ?: return
        val target = getSelectedTarget() ?: return
        val config = _writeConfig.value

        runCatching { FlashForegroundService.start(app) }
        viewModelScope.launch {
            writeEngine.execute(source, target, config)
        }
    }

    fun startOrResumeDownload(item: OsCatalogItem) {
        viewModelScope.launch {
            downloadManager.startOrResumeDownload(item)
            refreshLocalFiles()
        }
    }

    fun pauseDownload(itemId: String) {
        downloadManager.pauseDownload(itemId)
    }

    fun refreshCatalogRemote() {
        viewModelScope.launch {
            downloadManager.loadCatalog(tryRemote = true)
            emitToast("Catalog refreshed")
        }
    }

    fun setLogFilter(level: LogLevel?) {
        _logFilter.value = level
    }

    fun setLogSearch(query: String) {
        _logSearch.value = query
    }

    fun exportLogs(): File? {
        return runCatching {
            val dir = File(app.getExternalFilesDir(null) ?: app.filesDir, "logs")
            val file = logStore.exportToFile(dir)
            emitToast("Exported to ${file.name}")
            file
        }.getOrNull()
    }

    fun getSelectedTarget(): UsbTargetDevice? {
        val list = usbManager.devices.value
        return list.firstOrNull { it.id == _selectedTargetId.value } ?: list.firstOrNull()
    }

    fun clearToast() {
        _toastEvent.value = null
    }

    private fun autoSelectTargetIfNeeded() {
        if (_selectedTargetId.value == null || usbManager.devices.value.none { it.id == _selectedTargetId.value }) {
            _selectedTargetId.value = usbManager.devices.value.firstOrNull()?.id
        }
    }

    private fun emitToast(msg: String) {
        _toastEvent.value = msg
    }

    fun getDownloadTask(tasks: Map<String, DownloadTaskState>, itemId: String): DownloadTaskState? =
        tasks[itemId]
}
