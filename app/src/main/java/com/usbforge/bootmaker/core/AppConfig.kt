package com.usbforge.bootmaker.core

import com.usbforge.bootmaker.BuildConfig

object AppConfig {
    /**
     * MVP safety flag: enabled by default so writes and read-back verification run safely
     * in simulation mode before allowing raw block writes to physical hardware.
     */
    val DRY_RUN_WRITE: Boolean = BuildConfig.DRY_RUN_WRITE

    /** FAT32 single-file maximum size: 4 GiB - 1 byte */
    const val FAT32_MAX_FILE_BYTES: Long = 4L * 1024L * 1024L * 1024L - 1L

    /** Buffer size used for raw streaming reads/writes & hashing */
    const val IO_BUFFER_BYTES: Int = 4 * 1024 * 1024 // 4 MiB

    /** Extra free-space safety headroom required before downloading an OS ISO */
    const val DOWNLOAD_FREE_SPACE_HEADROOM_BYTES: Long = 256L * 1024L * 1024L // 256 MiB

    /** Optional remote JSON catalog endpoint (falls back to assets/os_catalog.json if unreachable) */
    const val REMOTE_CATALOG_URL: String =
        "https://raw.githubusercontent.com/usbforge/catalog/main/os_catalog.json"

    const val ASSETS_CATALOG_FILE: String = "os_catalog.json"

    const val MAX_LOG_ENTRIES: Int = 1500
    const val CONFIRM_COUNTDOWN_SECONDS: Int = 3
    const val ACTION_USB_PERMISSION: String = "com.usbforge.bootmaker.USB_PERMISSION"
}
