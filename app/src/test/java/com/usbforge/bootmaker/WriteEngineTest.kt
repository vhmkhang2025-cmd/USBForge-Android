package com.usbforge.bootmaker

import com.usbforge.bootmaker.core.LogStore
import com.usbforge.bootmaker.core.UsbStorageManager
import com.usbforge.bootmaker.core.WriteEngine
import com.usbforge.bootmaker.model.DetectedOsKind
import com.usbforge.bootmaker.model.ImageFormat
import com.usbforge.bootmaker.model.ImageSource
import com.usbforge.bootmaker.model.WriteConfig
import com.usbforge.bootmaker.model.WritePhase
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WriteEngineTest {

    @Test
    fun dryRunCompletesAllPhasesSafely() = runTest {
        val logStore = LogStore()
        val usbManager = UsbStorageManager(context = null, logStore = logStore)
        val engine = WriteEngine(logStore, usbManager)

        val source = ImageSource(
            id = "src-1",
            name = "debian-12-netinst.iso",
            uriString = "sample://debian-12-netinst.iso",
            format = ImageFormat.ISO,
            sizeBytes = 661_651_456L,
            detectedKind = DetectedOsKind.LINUX_HYBRID_ISO
        )
        val target = UsbStorageManager.createSimulatedDevice()
        val result = engine.execute(source, target, WriteConfig(dryRun = true, verifyAfterWrite = true))

        assertTrue(result.isSuccess)
        assertEquals(WritePhase.COMPLETED, engine.progress.value.phase)
        assertTrue(engine.progress.value.speedHistoryMbPs.isNotEmpty())
        assertEquals(true, result.getOrNull()?.dryRun)
    }
}
