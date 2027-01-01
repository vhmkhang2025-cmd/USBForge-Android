package com.usbforge.bootmaker.model

import kotlinx.serialization.Serializable

enum class ImageFormat(val extension: String, val badge: String) {
    ISO("iso", ".ISO"),
    IMG("img", ".IMG"),
    BIN("bin", ".BIN"),
    UNKNOWN("", ".RAW")
}

enum class DetectedOsKind(val label: String) {
    LINUX_HYBRID_ISO("Linux Hybrid ISO (BIOS + UEFI)"),
    BOOTABLE_ISO_9660("Bootable ISO-9660 (El Torito)"),
    WINDOWS_INSTALLER("Windows Installer ISO"),
    RAW_DISK_IMG("Raw Disk Image (GPT/MBR)"),
    OPTICAL_BIN("Optical CD/DVD BIN (Non-USB-Boot)"),
    DATA_ISO("Data ISO-9660 (Non-bootable)"),
    UNKNOWN("Unclassified Image")
}

enum class HashStatus(val label: String) {
    PENDING("Pending"),
    VERIFYING("Verifying…"),
    VERIFIED("Verified"),
    MISMATCH("Mismatch"),
    SKIPPED("Unverified")
}

enum class PartitionScheme(val label: String) {
    GPT("GPT (UEFI)"),
    MBR("MBR (Legacy/Hybrid)")
}

enum class TargetFileSystem(val label: String) {
    FAT32("FAT32"),
    EXFAT("exFAT"),
    NTFS("NTFS")
}

enum class WriteMode(val label: String, val description: String) {
    DD_RAW("DD Raw Block", "Byte-for-byte sector write (best for Linux hybrid ISO & IMG)"),
    FILE_BOOTLOADER("File + Bootloader", "Extract files + boot sector (best for Windows >4GB)")
}

enum class CapabilityMode(val label: String) {
    ROOT_RAW_BLOCK("Root Ready · Raw Block Mode"),
    LIMITED_NON_ROOT("Limited · Non-Root Mode")
}

enum class WritePhase(val label: String, val shortLabel: String, val order: Int) {
    IDLE("Ready", "Idle", 0),
    PREPARE_HASH("Prepare & Verify Hash", "Hash", 1),
    UNMOUNT_PARTITION("Unmount & Partition", "Unmount", 2),
    WRITE_BLOCKS("Write Blocks", "Write", 3),
    SYNC_VERIFY("Sync & Read-back Verify", "Verify", 4),
    COMPLETED("Completed & Verified", "Done", 5),
    PAUSED("Paused", "Paused", 3),
    CANCELLED("Cancelled", "Stopped", 0),
    FAILED("Failed", "Error", 0)
}

enum class LogLevel(val tag: String) {
    INFO("INFO"),
    WARN("WARN"),
    ERR("ERR")
}

@Serializable
data class OsCatalogConfig(
    val schemaVersion: Int = 1,
    val updatedAt: String = "",
    val source: String = "bundled-assets-fallback",
    val items: List<OsCatalogItem> = emptyList()
)

@Serializable
data class OsCatalogItem(
    val id: String,
    val name: String,
    val version: String,
    val category: String,
    val arch: String,
    val format: String,
    val sizeBytes: Long,
    val downloadUrl: String? = null,
    val officialPageUrl: String,
    val sha256: String? = null,
    val md5: String? = null,
    val description: String,
    val bootHint: String,
    val isDirectDownloadAllowed: Boolean = true,
    val recommendedScheme: String = "GPT",
    val recommendedFs: String = "FAT32"
)

data class ImageSource(
    val id: String,
    val name: String,
    val uriString: String,
    val localPath: String? = null,
    val format: ImageFormat,
    val sizeBytes: Long,
    val detectedKind: DetectedOsKind = DetectedOsKind.UNKNOWN,
    val hashStatus: HashStatus = HashStatus.PENDING,
    val computedSha256: String? = null,
    val expectedSha256: String? = null,
    val computedMd5: String? = null,
    val pairedCueName: String? = null,
    val warnings: List<String> = emptyList(),
    val isOpticalBinWarning: Boolean = false,
    val exceedsFat32Limit: Boolean = false,
    val lastModifiedMs: Long = System.currentTimeMillis()
)

data class UsbTargetDevice(
    val id: String,
    val label: String,
    val vendorName: String,
    val productName: String,
    val vendorId: Int,
    val productId: Int,
    val capacityBytes: Long,
    val usedBytes: Long = 0L,
    val blockDevicePath: String? = null,
    val mountState: String = "Unmounted",
    val hasDataPartitions: Boolean = false,
    val hasPermission: Boolean = false,
    val isSimulated: Boolean = false
) {
    val vidPidFormatted: String
        get() = "%04X:%04X".format(vendorId, productId)
}

data class WriteConfig(
    val partitionScheme: PartitionScheme = PartitionScheme.GPT,
    val fileSystem: TargetFileSystem = TargetFileSystem.FAT32,
    val writeMode: WriteMode = WriteMode.DD_RAW,
    val verifyAfterWrite: Boolean = true,
    val dryRun: Boolean = true
)

data class DownloadTaskState(
    val itemId: String,
    val fileName: String,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val status: DownloadStatus = DownloadStatus.IDLE,
    val errorMessage: String? = null,
    val localFilePath: String? = null,
    val hashStatus: HashStatus = HashStatus.PENDING
) {
    val progress: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
}

enum class DownloadStatus {
    IDLE,
    QUEUED,
    DOWNLOADING,
    PAUSED,
    VERIFYING,
    COMPLETED,
    FAILED
}

data class WriteProgress(
    val phase: WritePhase = WritePhase.IDLE,
    val phaseProgress: Float = 0f,
    val overallProgress: Float = 0f,
    val bytesProcessed: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Double = 0.0,
    val etaSeconds: Long = -1L,
    val speedHistoryMbPs: List<Float> = emptyList(),
    val statusMessage: String = "Select an image source and USB target to begin.",
    val dryRunActive: Boolean = true,
    val lastError: String? = null
)

data class FlashSessionSummary(
    val sourceName: String,
    val targetLabel: String,
    val sizeBytes: Long,
    val durationSeconds: Long,
    val avgSpeedMbPs: Double,
    val verified: Boolean,
    val dryRun: Boolean,
    val completedAtMs: Long,
    val sha256Short: String?
)

data class LogEntry(
    val id: Long,
    val timestampMs: Long,
    val level: LogLevel,
    val source: String,
    val message: String
)

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light")
}

object ByteFormat {
    fun humanReadable(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unitIndex = -1
        while (value >= 1024.0 && unitIndex < units.lastIndex) {
            value /= 1024.0
            unitIndex++
        }
        return if (value >= 100.0) "%.0f %s".format(value, units[unitIndex])
        else "%.2f %s".format(value, units[unitIndex])
    }

    fun formatEta(seconds: Long): String {
        if (seconds < 0) return "--:--"
        val m = seconds / 60
        val s = seconds % 60
        return if (m >= 60) {
            val h = m / 60
            val rm = m % 60
            "%d:%02d:%02d".format(h, rm, s)
        } else {
            "%02d:%02d".format(m, s)
        }
    }
}
