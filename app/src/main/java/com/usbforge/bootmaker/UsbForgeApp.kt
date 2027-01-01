package com.usbforge.bootmaker

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.usbforge.bootmaker.core.AppConfig
import com.usbforge.bootmaker.core.ImageInspector
import com.usbforge.bootmaker.core.IsoDownloadManager
import com.usbforge.bootmaker.core.LogStore
import com.usbforge.bootmaker.core.NativeBridge
import com.usbforge.bootmaker.core.UsbStorageManager
import com.usbforge.bootmaker.core.WriteEngine

class UsbForgeApp : Application() {

    lateinit var logStore: LogStore
        private set

    lateinit var usbStorageManager: UsbStorageManager
        private set

    lateinit var imageInspector: ImageInspector
        private set

    lateinit var isoDownloadManager: IsoDownloadManager
        private set

    lateinit var writeEngine: WriteEngine
        private set

    override fun onCreate() {
        super.onCreate()
        logStore = LogStore()
        usbStorageManager = UsbStorageManager(this, logStore)
        imageInspector = ImageInspector(this, logStore)
        isoDownloadManager = IsoDownloadManager(this, logStore)
        writeEngine = WriteEngine(logStore, usbStorageManager, cacheDir)

        createNotificationChannels()

        logStore.info(
            "App",
            "USB Forge initialized | DRY_RUN_WRITE=${AppConfig.DRY_RUN_WRITE} | nativeLoaded=${NativeBridge.isNativeLoaded}"
        )
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val flashChannel = NotificationChannel(
                CHANNEL_FLASH,
                getString(R.string.notif_channel_flash),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_flash_desc)
            }
            val downloadChannel = NotificationChannel(
                CHANNEL_DOWNLOAD,
                getString(R.string.notif_channel_download),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_download_desc)
            }
            nm.createNotificationChannel(flashChannel)
            nm.createNotificationChannel(downloadChannel)
        }
    }

    companion object {
        const val CHANNEL_FLASH = "usbforge_flash_channel"
        const val CHANNEL_DOWNLOAD = "usbforge_download_channel"
    }
}
