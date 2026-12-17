package com.example.thermal

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.ui.formatBytes
import kotlin.math.roundToInt

object ThermalNotificationHelper {

    const val CHANNEL_GUARD = "thermal_guard_channel"
    const val CHANNEL_ALERT = "thermal_alert_channel"
    const val NOTIFICATION_ID_GUARD = 4101
    const val NOTIFICATION_ID_ALERT = 4102

    const val ACTION_QUICK_COOL = "com.example.thermal.ACTION_QUICK_COOL"
    const val ACTION_STOP_MONITOR = "com.example.thermal.ACTION_STOP_MONITOR"

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val guardChannel = NotificationChannel(
            CHANNEL_GUARD,
            "مراقب حرارة الألعاب",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "يعرض درجة حرارة المعالج والبطارية أثناء جلسات اللعب"
            setShowBadge(false)
        }

        val alertChannel = NotificationChannel(
            CHANNEL_ALERT,
            "تنبيهات ارتفاع الحرارة",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "تنبيه فوري عند ارتفاع حرارة المعالج أو البطارية مع زر تبريد سريع"
            enableVibration(true)
        }

        nm.createNotificationChannel(guardChannel)
        nm.createNotificationChannel(alertChannel)
    }

    fun buildGuardNotification(
        context: Context,
        cpuTempC: Float?,
        batteryTempC: Float,
        antiLagLabel: String? = null
    ): Notification {
        ensureChannels(context)
        val openAppIntent = PendingIntent.getActivity(
            context,
            10,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val quickCoolIntent = PendingIntent.getBroadcast(
            context,
            11,
            Intent(context, ThermalQuickCoolReceiver::class.java).apply { action = ACTION_QUICK_COOL },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getBroadcast(
            context,
            12,
            Intent(context, ThermalQuickCoolReceiver::class.java).apply { action = ACTION_STOP_MONITOR },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (antiLagLabel != null) {
            "محرك السلاسة نشط • $antiLagLabel"
        } else {
            "مراقب حرارة الألعاب نشط"
        }
        val textLine = if (cpuTempC != null) {
            "المعالج ${cpuTempC.roundToInt()}°C • البطارية ${batteryTempC.roundToInt()}°C"
        } else {
            "البطارية ${batteryTempC.roundToInt()}°C • مراقبة الحرارة النشطة"
        }

        return NotificationCompat.Builder(context, CHANNEL_GUARD)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(textLine)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openAppIntent)
            .addAction(0, "تعزيز وتبريد", quickCoolIntent)
            .addAction(0, "إيقاف", stopIntent)
            .build()
    }

    fun postOverheatAlertNotification(
        context: Context,
        cpuTempC: Float?,
        batteryTempC: Float,
        isTest: Boolean = false
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val quickCoolIntent = PendingIntent.getBroadcast(
            context,
            21,
            Intent(context, ThermalQuickCoolReceiver::class.java).apply { action = ACTION_QUICK_COOL },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val openAppIntent = PendingIntent.getActivity(
            context,
            22,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isTest) {
            "اختبار تنبيه الحرارة المرتفعة"
        } else {
            "تنبيه ارتفاع الحرارة أثناء اللعب!"
        }
        val body = if (cpuTempC != null) {
            "المعالج ${cpuTempC.roundToInt()}°C • البطارية ${batteryTempC.roundToInt()}°C — اضغط «تبريد سريع» لتخفيف الحمل دون مغادرة اللعبة."
        } else {
            "حرارة البطارية ${batteryTempC.roundToInt()}°C — اضغط «تبريد سريع» لتخفيف الحمل دون مغادرة اللعبة."
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ALERT)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)
            .addAction(0, "تبريد سريع الآن", quickCoolIntent)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID_ALERT, notification)
    }

    fun postCoolCompletedNotification(
        context: Context,
        trimmedCount: Int,
        freedRamBytes: Long,
        clearedCacheBytes: Long
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val freedTotal = freedRamBytes + clearedCacheBytes
        val summary = if (freedTotal > 0L) {
            "تم تقليص $trimmedCount عملية خلفية وتحرير ${formatBytes(freedTotal)} دون مقاطعة لعبتك."
        } else {
            "تم تقليص $trimmedCount عملية خلفية لتخفيف الحرارة دون مقاطعة لعبتك."
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ALERT)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle("تم التبريد السريع بنجاح")
            .setContentText(summary)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setTimeoutAfter(7000L)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID_ALERT, notification)
    }
}
