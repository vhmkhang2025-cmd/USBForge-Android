package com.usbforge.bootmaker

import com.usbforge.bootmaker.core.LogStore
import com.usbforge.bootmaker.model.LogLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LogStoreTest {

    @Test
    fun filtersByLevelAndSearchQuery() {
        val store = LogStore(maxEntries = 10)
        store.info("USB", "Attached SanDisk 32GB")
        store.warn("USB", "Detached unexpectedly")
        store.error("Inspector", "SHA-256 mismatch detected")

        assertEquals(3, store.filter(null, "").size)
        assertEquals(1, store.filter(LogLevel.WARN, "").size)
        assertEquals(1, store.filter(LogLevel.ERR, "sha-256").size)

        val text = store.formatAsPlainText()
        assertTrue(text.contains("[INFO]"))
        assertTrue(text.contains("[WARN]"))
        assertTrue(text.contains("[ERR]"))
        assertTrue(text.contains("SHA-256 mismatch detected"))
    }
}
