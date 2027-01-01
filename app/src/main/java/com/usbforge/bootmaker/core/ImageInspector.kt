package com.usbforge.bootmaker.core

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.usbforge.bootmaker.model.DetectedOsKind
import com.usbforge.bootmaker.model.HashStatus
import com.usbforge.bootmaker.model.ImageFormat
import com.usbforge.bootmaker.model.ImageSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID

/**
 * Inspects local disk images (.iso, .img, .bin) via SAF Uri or File path:
 * - Parses binary headers through NativeBridge (ISO-9660, El Torito, GPT, MBR, Mode1/2 optical BIN).
 * - Detects paired .cue sheet when available.
 * - Flags optical .bin warnings and >4GB FAT32 incompatibility.
 * - Computes streaming SHA-256 & MD5 checksums.
 */
class ImageInspector(
    private val context: Context?,
    private val logStore: LogStore
) {

    fun classifyFormat(fileName: String): ImageFormat {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return when (ext) {
            "iso" -> ImageFormat.ISO
            "img" -> ImageFormat.IMG
            "bin" -> ImageFormat.BIN
            else -> ImageFormat.UNKNOWN
        }
    }

    suspend fun inspectFile(
        file: File,
        expectedSha256: String? = null
    ): ImageSource = withContext(Dispatchers.IO) {
        val format = classifyFormat(file.name)
        val header = readHeaderBytes(file)
        val pairedCue = detectSiblingCue(file)
        buildImageSource(
            name = file.name,
            uriString = file.toURI().toString(),
            localPath = file.absolutePath,
            format = format,
            sizeBytes = file.length(),
            headerBytes = header,
            pairedCueName = pairedCue,
            expectedSha256 = expectedSha256
        )
    }

    suspend fun inspectSafUri(
        uri: Uri,
        expectedSha256: String? = null
    ): ImageSource = withContext(Dispatchers.IO) {
        val ctx = context ?: error("Context required for SAF inspection")
        var displayName = "image.iso"
        var sizeBytes = 0L

        ctx.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sizeBytes = cursor.getLong(sizeIdx)
            }
        }

        val format = classifyFormat(displayName)
        val header = ByteArray(65536)
        val readCount = ctx.contentResolver.openInputStream(uri)?.use { stream ->
            var offset = 0
            while (offset < header.size) {
                val n = stream.read(header, offset, header.size - offset)
                if (n <= 0) break
                offset += n
            }
            offset
        } ?: 0

        val pairedCue = runCatching {
            val doc = DocumentFile.fromSingleUri(ctx, uri)
            val parent = doc?.parentFile
            val base = displayName.substringBeforeLast('.')
            parent?.listFiles()?.firstOrNull {
                it.name?.equals("$base.cue", ignoreCase = true) == true
            }?.name
        }.getOrNull()

        buildImageSource(
            name = displayName,
            uriString = uri.toString(),
            localPath = null,
            format = format,
            sizeBytes = sizeBytes,
            headerBytes = if (readCount > 0) header.copyOf(readCount) else ByteArray(0),
            pairedCueName = pairedCue,
            expectedSha256 = expectedSha256
        )
    }

    fun buildImageSource(
        name: String,
        uriString: String,
        localPath: String?,
        format: ImageFormat,
        sizeBytes: Long,
        headerBytes: ByteArray,
        pairedCueName: String?,
        expectedSha256: String?
    ): ImageSource {
        val report = NativeBridge.inspectHeader(headerBytes)
        val lowerName = name.lowercase(Locale.ROOT)
        val isWindowsHint = lowerName.contains("win10") ||
            lowerName.contains("win11") ||
            lowerName.contains("windows")

        val detectedKind = when {
            format == ImageFormat.BIN && (report.isOpticalRawBin || pairedCueName != null) ->
                DetectedOsKind.OPTICAL_BIN
            isWindowsHint && format == ImageFormat.ISO ->
                DetectedOsKind.WINDOWS_INSTALLER
            else -> report.detectedKind
        }

        val exceedsFat32 = sizeBytes > AppConfig.FAT32_MAX_FILE_BYTES
        val opticalBinWarning = detectedKind == DetectedOsKind.OPTICAL_BIN || format == ImageFormat.BIN
        val warnings = mutableListOf<String>()

        if (opticalBinWarning) {
            val cueNote = if (pairedCueName != null) " (detected paired $pairedCueName)" else ""
            warnings += ".BIN optical CD/DVD image$cueNote cannot boot directly from USB. Convert to .ISO or extract files first."
        }
        if (exceedsFat32) {
            warnings += "Image exceeds FAT32 4 GB single-file limit. Use DD Raw mode, exFAT, or NTFS."
        }
        if (detectedKind == DetectedOsKind.WINDOWS_INSTALLER) {
            warnings += "Windows installer detected: use File + Bootloader mode or NTFS target if install.wim > 4 GB."
        }
        if (detectedKind == DetectedOsKind.DATA_ISO) {
            warnings += "ISO-9660 volume lacks El Torito / MBR / GPT boot signatures."
        }

        logStore.info(
            "Inspector",
            "Inspected '$name' (${format.badge}, ${sizeBytes} B) -> ${detectedKind.label}, warnings=${warnings.size}"
        )

        return ImageSource(
            id = UUID.randomUUID().toString(),
            name = name,
            uriString = uriString,
            localPath = localPath,
            format = format,
            sizeBytes = sizeBytes,
            detectedKind = detectedKind,
            hashStatus = HashStatus.PENDING,
            expectedSha256 = expectedSha256?.takeIf { it.length == 64 },
            pairedCueName = pairedCueName,
            warnings = warnings,
            isOpticalBinWarning = opticalBinWarning,
            exceedsFat32Limit = exceedsFat32
        )
    }

    suspend fun computeAndVerifySha256(
        source: ImageSource,
        onProgress: (Long, Long) -> Unit = { _, _ -> }
    ): ImageSource = withContext(Dispatchers.IO) {
        val total = source.sizeBytes.coerceAtLeast(1L)
        val computed = when {
            source.localPath != null && File(source.localPath).exists() -> {
                NativeBridge.computeSha256Hex(File(source.localPath), onProgress)
            }
            context != null -> {
                val uri = Uri.parse(source.uriString)
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    NativeBridge.computeSha256Hex(stream, total, onProgress)
                } ?: ""
            }
            else -> ""
        }

        if (computed.isEmpty()) {
            logStore.error("Inspector", "Failed to compute SHA-256 for '${source.name}'")
            return@withContext source.copy(hashStatus = HashStatus.MISMATCH)
        }

        val status = when {
            source.expectedSha256.isNullOrBlank() -> HashStatus.SKIPPED
            computed.equals(source.expectedSha256, ignoreCase = true) -> HashStatus.VERIFIED
            else -> HashStatus.MISMATCH
        }

        if (status == HashStatus.MISMATCH) {
            logStore.error(
                "Inspector",
                "SHA-256 MISMATCH for '${source.name}'! Expected=${source.expectedSha256?.take(12)}…, Actual=${computed.take(12)}…"
            )
        } else {
            logStore.info("Inspector", "SHA-256 for '${source.name}': ${computed.take(16)}… (${status.label})")
        }

        source.copy(computedSha256 = computed, hashStatus = status)
    }

    private fun readHeaderBytes(file: File): ByteArray {
        val buf = ByteArray(65536)
        return runCatching {
            file.inputStream().use { input ->
                var offset = 0
                while (offset < buf.size) {
                    val n = input.read(buf, offset, buf.size - offset)
                    if (n <= 0) break
                    offset += n
                }
                if (offset > 0) buf.copyOf(offset) else ByteArray(0)
            }
        }.getOrDefault(ByteArray(0))
    }

    private fun detectSiblingCue(file: File): String? {
        val parent = file.parentFile ?: return null
        val cueFile = File(parent, "${file.nameWithoutExtension}.cue")
        return if (cueFile.exists() && cueFile.isFile) cueFile.name else null
    }
}
