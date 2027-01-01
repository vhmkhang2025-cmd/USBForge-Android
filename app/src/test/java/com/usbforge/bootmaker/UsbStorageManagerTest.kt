package com.usbforge.bootmaker

import com.usbforge.bootmaker.core.LogStore
import com.usbforge.bootmaker.core.UsbStorageManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UsbStorageManagerTest {

    @Test
    fun blocksInternalAndSystemBlockDevices() {
        val manager = UsbStorageManager(context = null, logStore = LogStore())

        assertFalse(manager.isAllowedTargetBlockPath("/dev/block/mmcblk0"))
        assertFalse(manager.isAllowedTargetBlockPath("/dev/block/mmcblk0p12"))
        assertFalse(manager.isAllowedTargetBlockPath("/dev/block/nvme0n1"))
        assertFalse(manager.isAllowedTargetBlockPath("/dev/block/loop0"))
        assertFalse(manager.isAllowedTargetBlockPath("/dev/block/dm-1"))
        assertFalse(manager.isAllowedTargetBlockPath("/dev/block/sda"))
        assertFalse(manager.isAllowedTargetBlockPath("/dev/block/by-name/system"))
        assertFalse(manager.isAllowedTargetBlockPath(""))
        assertFalse(manager.isAllowedTargetBlockPath(null))

        assertTrue(manager.isAllowedTargetBlockPath("/dev/block/sdb"))
        assertTrue(manager.isAllowedTargetBlockPath("/dev/block/sdc"))
    }
}
