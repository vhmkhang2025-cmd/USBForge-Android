package com.usbforge.bootmaker.core

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import com.usbforge.bootmaker.model.CapabilityMode
import com.usbforge.bootmaker.model.UsbTargetDevice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Device Capability & Permission Guard:
 * - Detects external USB Type-C OTG mass-storage devices via Android UsbManager.
 * - Clearly separates Root / Raw Block Mode from Non-Root / Limited Mode.
 * - Strictly blocks/hides internal storage and system partitions (mmcblk, nvme, ufs, dm-, loop).
 */
class UsbStorageManager(
    private val context: Context?,
    private val logStore: LogStore
) {
    private val usbManager: UsbManager? =
        context?.getSystemService(Context.USB_SERVICE) as? UsbManager

    private val _devices = MutableStateFlow<List<UsbTargetDevice>>(emptyList())
    val devices: StateFlow<List<UsbTargetDevice>> = _devices.asStateFlow()

    private val _capabilityMode = MutableStateFlow(CapabilityMode.LIMITED_NON_ROOT)
    val capabilityMode: StateFlow<CapabilityMode> = _capabilityMode.asStateFlow()

    private val _isRootAvailable = MutableStateFlow(false)
    val isRootAvailable: StateFlow<Boolean> = _isRootAvailable.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    suspend fun refreshDevices(includeSimulatedFallback: Boolean = false) = withContext(Dispatchers.IO) {
        _isScanning.value = true
        try {
            val rooted = detectRootAccess()
            _isRootAvailable.value = rooted
            _capabilityMode.value = if (rooted) {
                CapabilityMode.ROOT_RAW_BLOCK
            } else {
                CapabilityMode.LIMITED_NON_ROOT
            }

            val detected = mutableListOf<UsbTargetDevice>()
            val rawDevices = usbManager?.deviceList?.values.orEmpty()
            for (device in rawDevices) {
                if (isMassStorageDevice(device)) {
                    val hasPerm = usbManager?.hasPermission(device) == true
                    val mappedBlock = if (rooted) findSafeBlockNodeForUsb() else null
                    val capacity = if (mappedBlock != null) readBlockCapacityBytes(mappedBlock) else 0L
                    detected.add(
                        UsbTargetDevice(
                            id = "usb-${device.deviceId}",
                            label = (device.productName ?: "USB Storage").trim().ifEmpty { "USB Storage" },
                            vendorName = (device.manufacturerName ?: "Generic").trim(),
                            productName = (device.productName ?: "Type-C Mass Storage").trim(),
                            vendorId = device.vendorId,
                            productId = device.productId,
                            capacityBytes = capacity,
                            usedBytes = if (capacity > 0) (capacity * 0.12).toLong() else 0L,
                            blockDevicePath = mappedBlock,
                            mountState = if (mappedBlock != null) "Mounted (rw)" else "USB Host Only",
                            hasDataPartitions = true,
                            hasPermission = hasPerm,
                            isSimulated = false
                        )
                    )
                }
            }

            if (detected.isEmpty() && includeSimulatedFallback) {
                detected.add(createSimulatedDevice())
                logStore.info("USB", "No physical OTG drive found. Attached simulated USB target for DRY_RUN testing.")
            } else {
                logStore.info(
                    "USB",
                    "Scanned USB Host bus: ${detected.size} mass storage device(s), mode=${_capabilityMode.value.label}"
                )
            }
            _devices.value = detected
        } catch (t: Throwable) {
            logStore.error("USB", "USB scan failed: ${t.message}")
        } finally {
            _isScanning.value = false
        }
    }

    fun requestUsbPermission(deviceId: String): Boolean {
        val ctx = context ?: return false
        val mgr = usbManager ?: return false
        val raw = mgr.deviceList.values.firstOrNull { "usb-${it.deviceId}" == deviceId } ?: return false
        if (mgr.hasPermission(raw)) return true

        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE
        } else {
            0
        }
        val intent = Intent(AppConfig.ACTION_USB_PERMISSION).setPackage(ctx.packageName)
        val pendingIntent = PendingIntent.getBroadcast(ctx, raw.deviceId, intent, flags)
        mgr.requestPermission(raw, pendingIntent)
        logStore.info("USB", "Requested USB Host permission for ${raw.productName ?: raw.deviceName}")
        return true
    }

    fun handleDeviceDetached(detachedDeviceId: Int? = null) {
        val previousCount = _devices.value.size
        _devices.value = if (detachedDeviceId == null) {
            _devices.value.filter { it.isSimulated }
        } else {
            _devices.value.filterNot { it.id == "usb-$detachedDeviceId" }
        }
        if (_devices.value.size < previousCount) {
            logStore.warn("USB", "USB Type-C device detached unexpectedly. UI updated safely.")
        }
    }

    fun attachSimulatedDevice() {
        val sim = createSimulatedDevice()
        _devices.value = (_devices.value.filterNot { it.isSimulated }) + sim
        logStore.info("USB", "Simulated USB target '${sim.label}' attached for DRY_RUN verification.")
    }

    fun removeSimulatedDevices() {
        _devices.value = _devices.value.filterNot { it.isSimulated }
    }

    /**
     * Strictly rejects internal/system partitions so they can never be formatted or overwritten.
     */
    fun isAllowedTargetBlockPath(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        val blockedPrefixes = listOf(
            "/dev/block/mmcblk",
            "/dev/block/nvme",
            "/dev/block/loop",
            "/dev/block/dm-",
            "/dev/block/by-name",
            "/dev/block/bootdevice",
            "/dev/block/sda"
        )
        if (blockedPrefixes.any { path.startsWith(it) }) return false
        return NativeBridge.isSafeExternalBlockPath(path)
    }

    private fun isMassStorageDevice(device: UsbDevice): Boolean {
        if (device.deviceClass == UsbConstants.USB_CLASS_MASS_STORAGE) return true
        for (i in 0 until device.interfaceCount) {
            if (device.getInterface(i).interfaceClass == UsbConstants.USB_CLASS_MASS_STORAGE) {
                return true
            }
        }
        return false
    }

    private fun detectRootAccess(): Boolean {
        val suPaths = listOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/su/bin/su",
            "/data/adb/magisk/magisk"
        )
        if (suPaths.none { File(it).exists() }) return false
        return runCatching {
            val proc = ProcessBuilder("su", "-c", "id -u").redirectErrorStream(true).start()
            val output = proc.inputStream.bufferedReader().readText().trim()
            proc.waitFor() == 0 && output == "0"
        }.getOrDefault(false)
    }

    private fun findSafeBlockNodeForUsb(): String? {
        val blockDir = File("/sys/block")
        if (!blockDir.exists()) return null
        val candidates = blockDir.listFiles().orEmpty()
            .filter { it.name.matches(Regex("^sd[b-z]$")) }
            .sortedBy { it.name }
        for (entry in candidates) {
            val removable = runCatching {
                File(entry, "removable").readText().trim() == "1"
            }.getOrDefault(false)
            val fullPath = "/dev/block/${entry.name}"
            if (removable && isAllowedTargetBlockPath(fullPath)) {
                return fullPath
            }
        }
        return null
    }

    private fun readBlockCapacityBytes(blockPath: String): Long {
        val name = blockPath.substringAfterLast("/")
        val sectorsFile = File("/sys/block/$name/size")
        return runCatching {
            val sectors = sectorsFile.readText().trim().toLong()
            sectors * 512L
        }.getOrDefault(0L)
    }

    companion object {
        fun createSimulatedDevice(): UsbTargetDevice = UsbTargetDevice(
            id = "sim-usb-32gb",
            label = "USBFORGE_32G",
            vendorName = "SanDisk",
            productName = "Ultra Dual Drive Luxe (Type-C)",
            vendorId = 0x0781,
            productId = 0x55A3,
            capacityBytes = 32L * 1024L * 1024L * 1024L,
            usedBytes = 4L * 1024L * 1024L * 1024L,
            blockDevicePath = "/dev/block/sdb",
            mountState = "Simulated · Ready",
            hasDataPartitions = true,
            hasPermission = true,
            isSimulated = true
        )
    }
}
