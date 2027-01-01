package com.example.launcher

import android.content.Intent
import android.os.BatteryManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MainActivity
import com.example.data.AppPreferencesRepository
import com.example.data.ThemeUserOverrides
import com.example.ui.localization.AppLanguage
import com.example.ui.localization.LocalAppLanguage
import com.example.ui.localization.getLayoutDirectionForLanguage
import com.example.ui.theme.GlassmorphismConfig
import com.example.ui.theme.SystemPulseTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Opt-in System Home Launcher Activity (`CATEGORY_HOME`).
 * Users can select "A Manager Home" in Android's Default Home App picker to transform
 * their real phone home screen into iPhone iOS, Samsung One UI, Pixel Android,
 * Nothing OS, or HyperOS layouts — zero root required.
 */
class HomeLauncherActivity : ComponentActivity() {

    private lateinit var prefs: AppPreferencesRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        prefs = AppPreferencesRepository(this)

        setContent {
            val scope = rememberCoroutineScope()
            val launcherStyle by prefs.launcherStyle.collectAsStateWithLifecycle(initialValue = LauncherStyle.IOS)
            val savedDock by prefs.launcherDockPackages.collectAsStateWithLifecycle(initialValue = emptyList())
            val glassConfig by prefs.glassmorphismConfig.collectAsStateWithLifecycle(initialValue = GlassmorphismConfig())
            val themeOverrides by prefs.themeOverrides.collectAsStateWithLifecycle(initialValue = ThemeUserOverrides())
            val themeMode by prefs.themeMode.collectAsStateWithLifecycle(initialValue = "DARK")
            val appLang by prefs.appLanguage.collectAsStateWithLifecycle(initialValue = "ARABIC")

            var apps by remember { mutableStateOf<List<LaunchableAppEntry>>(emptyList()) }
            var batteryPercent by remember { mutableIntStateOf(readBatteryPercent()) }
            var isCharging by remember { mutableStateOf(readIsCharging()) }
            var refreshTick by remember { mutableIntStateOf(0) }

            DisposableEffect(refreshTick) {
                val handler = Handler(Looper.getMainLooper())
                scope.launch {
                    val loaded = withContext(Dispatchers.IO) {
                        LauncherHelper.queryLaunchableApps(this@HomeLauncherActivity)
                    }
                    apps = loaded
                }
                val poller = object : Runnable {
                    override fun run() {
                        batteryPercent = readBatteryPercent()
                        isCharging = readIsCharging()
                        handler.postDelayed(this, 15_000L)
                    }
                }
                handler.post(poller)
                onDispose { handler.removeCallbacks(poller) }
            }

            val effectiveDock = remember(apps, savedDock, launcherStyle) {
                val validSaved = savedDock.filter { pkg -> apps.any { it.packageName == pkg } }
                if (validSaved.isNotEmpty()) {
                    validSaved.take(launcherStyle.dockMaxItems)
                } else {
                    LauncherHelper.pickDefaultDockPackages(apps, launcherStyle.dockMaxItems)
                }
            }

            val effectiveOverrides = remember(themeOverrides, launcherStyle) {
                themeOverrides.copy(
                    fontOverride = themeOverrides.fontOverride ?: launcherStyle.preferredFont
                )
            }

            CompositionLocalProvider(
                LocalLayoutDirection provides getLayoutDirectionForLanguage(appLang),
                LocalAppLanguage provides AppLanguage.fromString(appLang)
            ) {
                SystemPulseTheme(
                    themeMode = themeMode,
                    themeOverrides = effectiveOverrides,
                    glassConfig = glassConfig
                ) {
                    HomeLauncherScreen(
                        style = launcherStyle,
                        apps = apps,
                        dockPackages = effectiveDock,
                        batteryPercent = batteryPercent,
                        isCharging = isCharging,
                        glassConfig = glassConfig,
                        onLaunchApp = { pkg -> LauncherHelper.launchApp(this@HomeLauncherActivity, pkg) },
                        onOpenAManager = { targetTab ->
                            val intent = Intent(this@HomeLauncherActivity, MainActivity::class.java).apply {
                                if (targetTab != null) putExtra("open_tab", targetTab)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            }
                            runCatching { startActivity(intent) }
                        },
                        onSelectLauncherStyle = { newStyle ->
                            scope.launch { prefs.setLauncherStyle(newStyle) }
                        },
                        onBlurIntensityChange = { blur ->
                            scope.launch { prefs.setGlassBlurIntensity(blur) }
                        },
                        onToggleDockPin = { pkg ->
                            scope.launch {
                                val cur = effectiveDock.toMutableList()
                                if (pkg in cur) {
                                    cur.remove(pkg)
                                } else {
                                    if (cur.size >= launcherStyle.dockMaxItems) cur.removeAt(0)
                                    cur.add(pkg)
                                }
                                prefs.setLauncherDockPackages(cur)
                            }
                        },
                        onRefreshApps = { refreshTick++ },
                        onSwitchSystemHome = {
                            runCatching {
                                startActivity(LauncherHelper.buildDefaultHomePickerIntent(this@HomeLauncherActivity))
                            }
                        }
                    )
                }
            }
        }
    }

    private fun readBatteryPercent(): Int {
        val bm = getSystemService(BatteryManager::class.java) ?: return 100
        return bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
    }

    private fun readIsCharging(): Boolean {
        val bm = getSystemService(BatteryManager::class.java) ?: return false
        return bm.isCharging
    }
}
