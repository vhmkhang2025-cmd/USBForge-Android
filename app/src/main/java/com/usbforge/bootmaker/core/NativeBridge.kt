package com.usbforge.bootmaker.core

import com.usbforge.bootmaker.model.DetectedOsKind
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

data class NativeHeaderReport(
    val detectedKind: DetectedOsKind,
    val hasMbrSignature: Boolean,
    val hasGptHeader: Boolean,
    val hasIso9660: Boolean,
    val hasElTorito: Boolean,
    val isOpticalRawBin: Boolean
)

/**
 * Bridge between Kotlin layer and the C++20 NDK library (libusbforge_native.so).
 * Gracefully falls back to pure-Kotlin implementations when built with usbforge.enableNative=false
 * or when executed inside JVM unit tests.
 */
object NativeBridge {

    val isNativeLoaded: Boolean = try {
        System.loadLibrary("usbforge_native")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    } catch (_: Throwable) {
        false
    }

    private val opticalSyncPattern = byteArrayOf(
        0x00, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(),
        0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(),
        0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x00
    )

    private val safeBlockRegex = Regex("^/dev/block/sd[b-z]$")

    external fun nativeInspectHeader(headerBytes: ByteArray): String
    external fun nativeComputeSha256(fd: Int): String
    external fun nativeIsSafeBlockPath(path: String): Boolean
    external fun nativeWriteRawImage(sourceFd: Int, targetBlockPath: String, totalBytes: Long, dryRun: Boolean): Int

    fun inspectHeader(headerBytes: ByteArray): NativeHeaderReport {
        if (isNativeLoaded) {
            return runCatching {
                val encoded = nativeInspectHeader(headerBytes)
                parseEncodedHeader(encoded)
            }.getOrElse { inspectHeaderFallback(headerBytes) }
        }
        return inspectHeaderFallback(headerBytes)
    }

    fun isSafeExternalBlockPath(path: String): Boolean {
        if (isNativeLoaded) {
            return runCatching { nativeIsSafeBlockPath(path) }.getOrElse { safeBlockRegex.matches(path) }
        }
        return safeBlockRegex.matches(path)
    }

    fun computeSha256Hex(file: File, onProgress: (Long, Long) -> Unit = { _, _ -> }): String {
        val total = file.length().coerceAtLeast(1L)
        file.inputStream().use { input ->
            return computeSha256Hex(input, total, onProgress)
        }
    }

    fun computeSha256Hex(
        input: InputStream,
        totalBytes: Long,
        onProgress: (Long, Long) -> Unit = { _, _ -> }
    ): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(1024 * 1024)
        var readTotal = 0L
        while (true) {
            val count = input.read(buffer)
            if (count <= 0) break
            digest.update(buffer, 0, count)
            readTotal += count
            onProgress(readTotal, totalBytes)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun computeMd5Hex(
        input: InputStream,
        totalBytes: Long,
        onProgress: (Long, Long) -> Unit = { _, _ -> }
    ): String {
        val digest = MessageDigest.getInstance("MD5")
        val buffer = ByteArray(1024 * 1024)
        var readTotal = 0L
        while (true) {
            val count = input.read(buffer)
            if (count <= 0) break
            digest.update(buffer, 0, count)
            readTotal += count
            onProgress(readTotal, totalBytes)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun parseEncodedHeader(encoded: String): NativeHeaderReport {
        val parts = encoded.split("|")
        val kind = when (parts.getOrNull(0)) {
            "OPTICAL_BIN" -> DetectedOsKind.OPTICAL_BIN
            "LINUX_HYBRID_ISO" -> DetectedOsKind.LINUX_HYBRID_ISO
            "BOOTABLE_ISO_9660" -> DetectedOsKind.BOOTABLE_ISO_9660
            "RAW_DISK_IMG" -> DetectedOsKind.RAW_DISK_IMG
            "DATA_ISO" -> DetectedOsKind.DATA_ISO
            else -> DetectedOsKind.UNKNOWN
        }
        return NativeHeaderReport(
            detectedKind = kind,
            hasMbrSignature = parts.getOrNull(1) == "1",
            hasGptHeader = parts.getOrNull(2) == "1",
            hasIso9660 = parts.getOrNull(3) == "1",
            hasElTorito = parts.getOrNull(4) == "1",
            isOpticalRawBin = parts.getOrNull(5) == "1"
        )
    }

    private fun inspectHeaderFallback(header: ByteArray): NativeHeaderReport {
        if (header.size < 16) {
            return NativeHeaderReport(DetectedOsKind.UNKNOWN, false, false, false, false, false)
        }

        val isOptical = header.size >= opticalSyncPattern.size &&
            opticalSyncPattern.indices.all { header[it] == opticalSyncPattern[it] }

        val hasMbr = header.size >= 512 &&
            header[510] == 0x55.toByte() &&
            header[511] == 0xAA.toByte()

        val hasGpt = matchesAscii(header, 512, "EFI PART")
        val hasIso9660 = matchesAscii(header, 32769, "CD001")
        val hasElTorito = matchesAscii(header, 34823, "EL TORITO SPECIFICATION")

        val kind = when {
            isOptical -> DetectedOsKind.OPTICAL_BIN
            hasIso9660 && (hasMbr || hasGpt) -> DetectedOsKind.LINUX_HYBRID_ISO
            hasIso9660 && hasElTorito -> DetectedOsKind.BOOTABLE_ISO_9660
            hasGpt || hasMbr -> DetectedOsKind.RAW_DISK_IMG
            hasIso9660 -> DetectedOsKind.DATA_ISO
            else -> DetectedOsKind.UNKNOWN
        }

        return NativeHeaderReport(
            detectedKind = kind,
            hasMbrSignature = hasMbr,
            hasGptHeader = hasGpt,
            hasIso9660 = hasIso9660,
            hasElTorito = hasElTorito,
            isOpticalRawBin = isOptical
        )
    }

    private fun matchesAscii(buf: ByteArray, offset: Int, text: String): Boolean {
        val bytes = text.toByteArray(Charsets.US_ASCII)
        if (offset < 0 || offset + bytes.size > buf.size) return false
        return bytes.indices.all { buf[offset + it] == bytes[it] }
    }
}
