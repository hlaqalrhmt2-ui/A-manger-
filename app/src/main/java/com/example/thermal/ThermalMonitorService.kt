package com.example.thermal

import android.app.ActivityManager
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
import com.example.data.GameGraphicsConfig
import com.example.data.GameModeConfig
import com.example.data.ManagedAppInfo
import com.example.data.SystemTelemetryEngine
import com.example.data.ThermalAlertConfig
import com.example.data.ThermalHistoryStore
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
    private lateinit var thermalHistoryStore: ThermalHistoryStore

    @Volatile
    private var latestThermalConfig = ThermalAlertConfig()

    @Volatile
    private var latestAntiLagConfig = AntiLagConfig()

    @Volatile
    private var latestGameModeConfig = GameModeConfig()

    @Volatile
    private var latestGraphicsConfig = GameGraphicsConfig()

    private var cachedApps: List<ManagedAppInfo> = emptyList()
    private var lastAppsRefreshMs = 0L
    private var lastAlertTimestampMs = 0L
    private var lastAlertCpuTemp = 0f
    private var lastAlertBatteryTemp = 0f
    private var lastPeriodicTrimMs = 0L

    override fun onCreate() {
        super.onCreate()
        engine = SystemTelemetryEngine(applicationContext)
        engine.privilegeBridge.initialize()
        prefs = AppPreferencesRepository(applicationContext)
        thermalHistoryStore = ThermalHistoryStore(applicationContext)

        serviceScope.launch {
            prefs.thermalAlertConfig.collectLatest { cfg -> latestThermalConfig = cfg }
        }
        serviceScope.launch {
            prefs.antiLagConfig.collectLatest { cfg -> latestAntiLagConfig = cfg }
        }
        serviceScope.launch {
            prefs.gameModeConfig.collectLatest { cfg -> latestGameModeConfig = cfg }
        }
        serviceScope.launch {
            prefs.gameGraphicsConfig.collectLatest { cfg -> latestGraphicsConfig = cfg }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val initialNotif = ThermalNotificationHelper.buildGuardNotification(
            context = this,
            cpuTempC = null,
            batteryTempC = 30f,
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
            val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            while (isActive) {
                val snap = engine.readTelemetrySnapshot()
                val cfg = latestThermalConfig
                val antiLag = latestAntiLagConfig
                val gameCfg = latestGameModeConfig
                val gfxCfg = latestGraphicsConfig
                val now = System.currentTimeMillis()
                val isThrottled = snap.thermalLevel >= 2 ||
                    snap.batteryTempCelsius >= cfg.batteryThresholdC ||
                    (snap.realCpuTempCelsius != null && snap.realCpuTempCelsius >= cfg.cpuThresholdC)
                thermalHistoryStore.recordIfDue(
                    batteryTempC = snap.batteryTempCelsius,
                    cpuTempC = snap.realCpuTempCelsius,
                    osThermalStatus = snap.thermalLevel,
                    isThrottled = isThrottled
                )

                // Refresh cached app map sparsely (every 3 minutes) to keep CPU overhead near 0%
                if (cachedApps.isEmpty() || (now - lastAppsRefreshMs) >= 180_000L) {
                    lastAppsRefreshMs = now
                    runCatching {
                        val prot = prefs.protectedPackages.first()
                        val rest = prefs.restrictedPackages.first()
                        val games = prefs.customGamePackages.first()
                        cachedApps = engine.loadInstalledApps(prot, rest, games)
                    }
                }

                // Only intervene in background during gameplay if OS actually signals lowMemory (90s cooldown)
                val memInfo = ActivityManager.MemoryInfo()
                am.getMemoryInfo(memInfo)
                if ((antiLag.persistentBackground || gameCfg.isActive) &&
                    antiLag.periodicTrimEnabled &&
                    memInfo.lowMemory &&
                    (now - lastPeriodicTrimMs) >= 90_000L
                ) {
                    lastPeriodicTrimMs = now
                    runCatching {
                        val prot = prefs.protectedPackages.first()
                        val rest = prefs.restrictedPackages.first()
                        val fgPkg = engine.detectForegroundPackage()
                        val effectiveProtected = if (!fgPkg.isNullOrBlank()) prot + fgPkg else prot
                        engine.runSmartBoost(
                            apps = cachedApps,
                            protectedSet = effectiveProtected,
                            restrictedSet = rest,
                            clearOwnCache = false,
                            activeForegroundPackage = fgPkg
                        )
                    }
                }

                if (ThermalNotificationHelper.hasNotificationPermission(applicationContext)) {
                    val guardNotif = ThermalNotificationHelper.buildGuardNotification(
                        context = applicationContext,
                        cpuTempC = snap.realCpuTempCelsius,
                        batteryTempC = snap.batteryTempCelsius,
                        antiLagLabel = if (antiLag.persistentBackground) antiLag.mode.label else null
                    )
                    nm.notify(ThermalNotificationHelper.NOTIFICATION_ID_GUARD, guardNotif)
                }

                val cpuHigh = snap.realCpuTempCelsius?.let { it >= cfg.cpuThresholdC } == true
                val batHigh = snap.batteryTempCelsius >= cfg.batteryThresholdC
                if (cfg.alertsEnabled && (cpuHigh || batHigh)) {
                    val cooldownPassed = (now - lastAlertTimestampMs) >= 120_000L
                    val spikedHigher = ((snap.realCpuTempCelsius ?: 0f) - lastAlertCpuTemp >= 3f && snap.realCpuTempCelsius != null) ||
                        (snap.batteryTempCelsius - lastAlertBatteryTemp >= 2f)

                    if (cooldownPassed || spikedHigher) {
                        lastAlertTimestampMs = now
                        lastAlertCpuTemp = snap.realCpuTempCelsius ?: 0f
                        lastAlertBatteryTemp = snap.batteryTempCelsius
                        ThermalNotificationHelper.postOverheatAlertNotification(
                            context = applicationContext,
                            cpuTempC = snap.realCpuTempCelsius,
                            batteryTempC = snap.batteryTempCelsius,
                            isTest = false
                        )
                    }
                }

                val delayMs = if (snap.isLowRamDevice) 6500L else 3500L
                delay(delayMs)
            }
        }
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        engine.privilegeBridge.destroy()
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
