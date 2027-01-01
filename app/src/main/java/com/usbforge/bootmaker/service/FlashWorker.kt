package com.usbforge.bootmaker.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.usbforge.bootmaker.UsbForgeApp

/**
 * WorkManager worker for scheduling background cleanup or deferred catalog refresh tasks.
 */
class FlashMaintenanceWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? UsbForgeApp ?: return Result.failure()
        return runCatching {
            app.isoDownloadManager.cleanupTempFiles()
            app.logStore.info("WorkManager", "Maintenance cleanup task finished.")
            Result.success()
        }.getOrElse {
            app.logStore.error("WorkManager", "Maintenance task failed: ${it.message}")
            Result.retry()
        }
    }
}
