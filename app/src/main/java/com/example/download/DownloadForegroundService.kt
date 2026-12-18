package com.example.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.DownloadStatus
import com.example.data.MultiConnectionDownloadEngine
import com.example.ui.formatBytes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * DataSync foreground service keeping multi-connection (1..128 threads) downloads reliable
 * while the user navigates or locks the screen.
 */
class DownloadForegroundService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var engine: MultiConnectionDownloadEngine

    override fun onCreate() {
        super.onCreate()
        engine = MultiConnectionDownloadEngine(this)
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startAsForeground(activeCount = 1, title = "A Manager IDM (128x)", detail = "جاري تجهيز التنزيلات المتعددة...")
        scope.launch {
            while (isActive) {
                val active = engine.tasks.value.filter {
                    it.status == DownloadStatus.QUEUED ||
                        it.status == DownloadStatus.PROBING ||
                        it.status == DownloadStatus.DOWNLOADING ||
                        it.status == DownloadStatus.MERGING
                }
                if (active.isEmpty()) {
                    stopSelf()
                    break
                }
                val first = active.first()
                val totalSpeed = active.sumOf { it.speedBytesPerSec }
                val totalConns = active.sumOf { it.activeConnections }
                val detail = "${first.fileName} • ${first.progressPercent}% • ${formatBytes(totalSpeed)}/s ($totalConns خيوط)"
                startAsForeground(
                    activeCount = active.size,
                    title = "تنزيل (${active.size}) • محرك 128 اتصال",
                    detail = detail,
                    progressPercent = first.progressPercent
                )
                delay(900L)
            }
        }
        return START_NOT_STICKY
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "محرك التنزيلات السريع (128x)",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "متابعة التقدم والسرعة للتنزيلات النشطة"
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun startAsForeground(
        activeCount: Int,
        title: String,
        detail: String,
        progressPercent: Int = 0
    ) {
        val openIntent = PendingIntent.getActivity(
            this,
            610,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(detail)
            .setContentIntent(openIntent)
            .setProgress(100, progressPercent.coerceIn(0, 100), progressPercent == 0 && activeCount > 0)
            .setOngoing(true)
            .setSilent(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "amanager_idm_downloads"
        private const val NOTIFICATION_ID = 4722

        fun sync(context: Context, hasActiveDownloads: Boolean) {
            if (hasActiveDownloads) {
                val intent = Intent(context, DownloadForegroundService::class.java)
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(intent)
                    } else {
                        context.startService(intent)
                    }
                }
            } else {
                runCatching {
                    context.stopService(Intent(context, DownloadForegroundService::class.java))
                }
            }
        }
    }
}
