package com.usbforge.bootmaker.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.usbforge.bootmaker.MainActivity
import com.usbforge.bootmaker.R
import com.usbforge.bootmaker.UsbForgeApp
import com.usbforge.bootmaker.model.WritePhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Keeps flash/verify operations alive in the background with a WakeLock,
 * persistent progress notification, and Pause/Resume/Cancel action buttons.
 */
class FlashForegroundService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        acquireWakeLock()
        startForeground(NOTIFICATION_ID, buildNotification(WritePhase.PREPARE_HASH, 0, "Preparing…"))
        observeProgress()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as UsbForgeApp
        when (intent?.action) {
            ACTION_PAUSE -> app.writeEngine.pause()
            ACTION_RESUME -> app.writeEngine.resume()
            ACTION_CANCEL -> {
                app.writeEngine.cancel()
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun observeProgress() {
        val app = application as UsbForgeApp
        scope.launch {
            app.writeEngine.progress.collectLatest { p ->
                val pct = (p.overallProgress * 100f).toInt().coerceIn(0, 100)
                val notif = buildNotification(p.phase, pct, p.statusMessage)
                val nm = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
                nm.notify(NOTIFICATION_ID, notif)

                if (p.phase in listOf(WritePhase.COMPLETED, WritePhase.CANCELLED, WritePhase.FAILED)) {
                    releaseWakeLock()
                    stopForeground(STOP_FOREGROUND_DETACH)
                    stopSelf()
                }
            }
        }
    }

    private fun buildNotification(phase: WritePhase, percent: Int, text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )

        val cancelIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FlashForegroundService::class.java).setAction(ACTION_CANCEL),
            PendingIntent.FLAG_IMMUTABLE
        )

        val isPaused = phase == WritePhase.PAUSED
        val toggleIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, FlashForegroundService::class.java)
                .setAction(if (isPaused) ACTION_RESUME else ACTION_PAUSE),
            PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, UsbForgeApp.CHANNEL_FLASH)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("USB Forge · ${phase.label} ($percent%)")
            .setContentText(text)
            .setContentIntent(openIntent)
            .setOnlyAlertOnce(true)
            .setOngoing(phase !in listOf(WritePhase.COMPLETED, WritePhase.CANCELLED, WritePhase.FAILED))
            .setProgress(100, percent, false)

        if (phase !in listOf(WritePhase.COMPLETED, WritePhase.CANCELLED, WritePhase.FAILED)) {
            builder.addAction(0, if (isPaused) "Resume" else "Pause", toggleIntent)
            builder.addAction(0, "Cancel", cancelIntent)
        }
        return builder.build()
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "USBForge::FlashWakeLock").apply {
            setReferenceCounted(false)
            acquire(30 * 60 * 1000L) // 30-min safety timeout
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
    }

    override fun onDestroy() {
        releaseWakeLock()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val NOTIFICATION_ID = 4101
        const val ACTION_PAUSE = "com.usbforge.bootmaker.action.PAUSE"
        const val ACTION_RESUME = "com.usbforge.bootmaker.action.RESUME"
        const val ACTION_CANCEL = "com.usbforge.bootmaker.action.CANCEL"

        fun start(context: Context) {
            val intent = Intent(context, FlashForegroundService::class.java)
            context.startForegroundService(intent)
        }
    }
}
