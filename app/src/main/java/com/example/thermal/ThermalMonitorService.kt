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
            val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            while (isActive) {
                val snap = engine.readTelemetrySnapshot()
                val cfg = latestThermalConfig
                val antiLag = latestAntiLagConfig
                val gameCfg = latestGameModeConfig
                val gfxCfg = latestGraphicsConfig
                val now = System.currentTimeMillis()

                // Refresh cached app map once every 60s instead of every loop tick to keep CPU overhead near 0%
                if (cachedApps.isEmpty() || (now - lastAppsRefreshMs) >= 60_000L) {
                    lastAppsRefreshMs = now
                    runCatching {
                        val prot = prefs.protectedPackages.first()
                        val rest = prefs.restrictedPackages.first()
                        val games = prefs.customGamePackages.first()
                        cachedApps = engine.loadInstalledApps(prot, rest, games)
                    }
                }

                // Active anti-lag enforcement: runs faster (every 12s, or immediately on lowMemory) during active gaming
                val memInfo = ActivityManager.MemoryInfo()
                am.getMemoryInfo(memInfo)
                val intervalMs = if (gameCfg.isActive || memInfo.lowMemory) 12_000L else 28_000L

                if ((antiLag.persistentBackground || gameCfg.isActive) &&
                    antiLag.periodicTrimEnabled &&
                    (now - lastPeriodicTrimMs) >= intervalMs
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
                            clearOwnCache = false
                        )
                        if (!fgPkg.isNullOrBlank() && cachedApps.any { it.packageName == fgPkg && it.isGame }) {
                            engine.privilegeBridge.applyRealGameIntervention(
                                packageName = fgPkg,
                                renderScalePercent = gfxCfg.renderScalePercent,
                                targetFps = if (gfxCfg.motionTraceBoostEnabled) 120 else 60,
                                performanceMode = true
                            )
                        }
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

                val delayMs = if (snap.isLowRamDevice) 6000L else 3000L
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
