package com.example.thermal

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.AppPreferencesRepository
import com.example.data.SystemTelemetryEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ThermalQuickCoolReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = AppPreferencesRepository(appContext)
                val engine = SystemTelemetryEngine(appContext)

                when (action) {
                    ThermalNotificationHelper.ACTION_QUICK_COOL -> {
                        val protectedSet = prefs.protectedPackages.first()
                        val restrictedSet = prefs.restrictedPackages.first()
                        val customGames = prefs.customGamePackages.first()
                        val antiLag = prefs.antiLagConfig.first()
                        val apps = engine.loadInstalledApps(protectedSet, restrictedSet, customGames)

                        val outcome = if (antiLag.persistentBackground) {
                            val (boostOutcome, prevGov) = engine.applyAntiLagBoost(
                                apps = apps,
                                protectedSet = protectedSet,
                                restrictedSet = restrictedSet,
                                mode = antiLag.mode,
                                useRootTurbo = antiLag.rootTurboEnabled
                            )
                            if (!prevGov.isNullOrBlank() && antiLag.savedOriginalGovernor.isBlank()) {
                                prefs.setSavedOriginalGovernor(prevGov)
                            }
                            boostOutcome
                        } else {
                            engine.runSmartBoost(
                                apps = apps,
                                protectedSet = protectedSet,
                                restrictedSet = restrictedSet,
                                clearOwnCache = true
                            )
                        }

                        ThermalNotificationHelper.postCoolCompletedNotification(
                            context = appContext,
                            trimmedCount = outcome.trimmedProcessCount,
                            freedRamBytes = outcome.freedRamBytes,
                            clearedCacheBytes = outcome.clearedCacheBytes
                        )
                    }

                    ThermalNotificationHelper.ACTION_STOP_MONITOR -> {
                        val antiLag = prefs.antiLagConfig.first()
                        if (antiLag.savedOriginalGovernor.isNotBlank()) {
                            engine.restoreDefaultHardwareTuning(antiLag.savedOriginalGovernor)
                            prefs.setSavedOriginalGovernor("")
                        }
                        prefs.setThermalMonitorDuringGames(false)
                        prefs.setAntiLagPersistent(false)
                        appContext.stopService(Intent(appContext, ThermalMonitorService::class.java))
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
