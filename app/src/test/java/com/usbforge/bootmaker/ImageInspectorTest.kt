package com.usbforge.bootmaker

import com.usbforge.bootmaker.core.ImageInspector
import com.usbforge.bootmaker.core.LogStore
import com.usbforge.bootmaker.core.NativeBridge
import com.usbforge.bootmaker.model.DetectedOsKind
import com.usbforge.bootmaker.model.HashStatus
import com.usbforge.bootmaker.model.ImageFormat
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ImageInspectorTest {

    @Test
    fun detectsHybridLinuxIsoAndFat32Warning() {
        val logStore = LogStore()
        val inspector = ImageInspector(context = null, logStore = logStore)

        val header = ByteArray(40960)
        // MBR signature
        header[510] = 0x55.toByte()
        header[511] = 0xAA.toByte()
        // ISO-9660 CD001 at 32769
        "CD001".toByteArray(Charsets.US_ASCII).copyInto(header, destinationOffset = 32769)

        val source = inspector.buildImageSource(
            name = "ubuntu-24.04.2-desktop-amd64.iso",
            uriString = "file:///tmp/ubuntu.iso",
            localPath = null,
            format = ImageFormat.ISO,
            sizeBytes = 6L * 1024 * 1024 * 1024,
            headerBytes = header,
            pairedCueName = null,
            expectedSha256 = null
        )

        assertEquals(DetectedOsKind.LINUX_HYBRID_ISO, source.detectedKind)
        assertTrue(source.exceedsFat32Limit)
        assertFalse(source.isOpticalBinWarning)
    }

    @Test
    fun flagsOpticalBinWithPairedCue() {
        val logStore = LogStore()
        val inspector = ImageInspector(context = null, logStore = logStore)

        val header = ByteArray(512)
        val sync = byteArrayOf(
            0x00, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(),
            0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(),
            0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x00
        )
        sync.copyInto(header, destinationOffset = 0)

        val source = inspector.buildImageSource(
            name = "disc_backup.bin",
            uriString = "file:///tmp/disc_backup.bin",
            localPath = null,
            format = ImageFormat.BIN,
            sizeBytes = 700L * 1024 * 1024,
            headerBytes = header,
            pairedCueName = "disc_backup.cue",
            expectedSha256 = null
        )

        assertEquals(DetectedOsKind.OPTICAL_BIN, source.detectedKind)
        assertTrue(source.isOpticalBinWarning)
        assertTrue(source.warnings.any { it.contains("disc_backup.cue") })
    }

    @Test
    fun verifiesSha256MatchAndMismatch() = runTest {
        val temp = File.createTempFile("usbforge_test", ".iso")
        temp.writeText("USB Forge Verification Payload")
        try {
            val expectedHex = NativeBridge.computeSha256Hex(temp)
            val logStore = LogStore()
            val inspector = ImageInspector(context = null, logStore = logStore)

            val matched = inspector.inspectFile(temp, expectedSha256 = expectedHex)
            val matchResult = inspector.computeAndVerifySha256(matched)
            assertEquals(HashStatus.VERIFIED, matchResult.hashStatus)

            val bad = inspector.inspectFile(temp, expectedSha256 = "0".repeat(64))
            val mismatchResult = inspector.computeAndVerifySha256(bad)
            assertEquals(HashStatus.MISMATCH, mismatchResult.hashStatus)
        } finally {
            temp.delete()
        }
    }
}
