package com.example.thermal

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.example.data.AntiLagConfig
import com.example.data.AppPreferencesRepository
import com.example.data.SystemTelemetryEngine
import com.example.data.ThermalAlertConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class ThermalMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null
    private lateinit var engine: SystemTelemetryEngine
    private lateinit var prefs: AppPreferencesRepository

    @Volatile
    private var latestThermalConfig = ThermalAlertConfig()

    @Volatile
    private var latestAntiLagConfig = AntiLagConfig()

    private var lastAlertTimestampMs = 0L
    private var lastAlertCpuTemp = 0f
    private var lastAlertBatteryTemp = 0f
    private var lastPeriodicTrimMs = 0L

    override fun onCreate() {
        super.onCreate()
        engine = SystemTelemetryEngine(applicationContext)
        prefs = AppPreferencesRepository(applicationContext)

        serviceScope.launch {
            prefs.thermalAlertConfig.collectLatest { cfg ->
                latestThermalConfig = cfg
            }
        }
        serviceScope.launch {
            prefs.antiLagConfig.collectLatest { cfg ->
                latestAntiLagConfig = cfg
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val initialNotif = ThermalNotificationHelper.buildGuardNotification(
            context = this,
            cpuTempC = 36f,
            batteryTempC = 31f,
            antiLagLabel = if (latestAntiLagConfig.persistentBackground) latestAntiLagConfig.mode.label else null
        )
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    ThermalNotificationHelper.NOTIFICATION_ID_GUARD,
                    initialNotif,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(ThermalNotificationHelper.NOTIFICATION_ID_GUARD, initialNotif)
            }
        }

        if (monitorJob?.isActive != true) {
            startPollingLoop()
        }
        return START_STICKY
    }

    private fun startPollingLoop() {
        monitorJob = serviceScope.launch {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            while (isActive) {
                val snap = engine.readTelemetrySnapshot()
                val cfg = latestThermalConfig
                val antiLag = latestAntiLagConfig
                val now = System.currentTimeMillis()

                // Periodic Anti-Lag background memory trim every 45s while persistent mode is active
                if (antiLag.persistentBackground && antiLag.periodicTrimEnabled && (now - lastPeriodicTrimMs) >= 45_000L) {
                    lastPeriodicTrimMs = now
                    runCatching {
                        val prot = prefs.protectedPackages.first()
                        val rest = prefs.restrictedPackages.first()
                        val games = prefs.customGamePackages.first()
                        val apps = engine.loadInstalledApps(prot, rest, games)
                        engine.runSmartBoost(
                            apps = apps,
                            protectedSet = prot,
                            restrictedSet = rest,
                            clearOwnCache = false
                        )
                    }
                }

                if (ThermalNotificationHelper.hasNotificationPermission(applicationContext)) {
                    val guardNotif = ThermalNotificationHelper.buildGuardNotification(
                        context = applicationContext,
                        cpuTempC = snap.cpuTempCelsius,
                        batteryTempC = snap.batteryTempCelsius,
                        antiLagLabel = if (antiLag.persistentBackground) antiLag.mode.label else null
                    )
                    nm.notify(ThermalNotificationHelper.NOTIFICATION_ID_GUARD, guardNotif)
                }

                val cpuHigh = snap.cpuTempCelsius >= cfg.cpuThresholdC
                val batHigh = snap.batteryTempCelsius >= cfg.batteryThresholdC
                if (cfg.alertsEnabled && (cpuHigh || batHigh)) {
                    val cooldownPassed = (now - lastAlertTimestampMs) >= 120_000L
                    val spikedHigher = (snap.cpuTempCelsius - lastAlertCpuTemp >= 3f) ||
                        (snap.batteryTempCelsius - lastAlertBatteryTemp >= 2f)

                    if (cooldownPassed || spikedHigher) {
                        lastAlertTimestampMs = now
                        lastAlertCpuTemp = snap.cpuTempCelsius
                        lastAlertBatteryTemp = snap.batteryTempCelsius
                        ThermalNotificationHelper.postOverheatAlertNotification(
                            context = applicationContext,
                            cpuTempC = snap.cpuTempCelsius,
                            batteryTempC = snap.batteryTempCelsius,
                            isTest = false
                        )
                    }
                }

                delay(3000L)
            }
        }
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        fun syncServiceState(context: Context, shouldRun: Boolean) {
            val intent = Intent(context, ThermalMonitorService::class.java)
            runCatching {
                if (shouldRun) {
                    ContextCompat.startForegroundService(context, intent)
                } else {
                    context.stopService(intent)
                }
            }
        }
    }
}
