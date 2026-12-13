package com.example.overlay

import android.app.ActivityManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.app.NotificationCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.data.AntiLagConfig
import com.example.data.AppPreferencesRepository
import com.example.data.FpsMeterTracker
import com.example.data.FrameGenLevel
import com.example.data.GameGraphicsConfig
import com.example.data.GameModeConfig
import com.example.data.ManagedAppInfo
import com.example.data.SystemTelemetryEngine
import com.example.data.TelemetrySnapshot
import com.example.data.UpscaleTechMode
import com.example.thermal.ThermalNotificationHelper
import com.example.ui.formatBytes
import com.example.ui.localization.AppLanguage
import com.example.ui.localization.LocalAppLanguage
import com.example.ui.localization.getLayoutDirectionForLanguage
import com.example.ui.theme.SystemPulseTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

class FloatingGameHudService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var powerManager: PowerManager
    private lateinit var prefs: AppPreferencesRepository
    private lateinit var engine: SystemTelemetryEngine
    private lateinit var fpsTracker: FpsMeterTracker

    private var hudOverlayView: ComposeView? = null
    private var hudLifecycleOwner: OverlayLifecycleOwner? = null
    private var hudLayoutParams: WindowManager.LayoutParams? = null

    private var sideDockView: ComposeView? = null
    private var sideDockLifecycleOwner: OverlayLifecycleOwner? = null
    private var sideDockLayoutParams: WindowManager.LayoutParams? = null

    private var entryBannerView: ComposeView? = null
    private var entryBannerLifecycleOwner: OverlayLifecycleOwner? = null
    private var entryBannerJob: Job? = null

    private var miniPopupView: ComposeView? = null
    private var miniPopupLifecycleOwner: OverlayLifecycleOwner? = null
    private var miniPopupLayoutParams: WindowManager.LayoutParams? = null

    private val telemetryFlow = MutableStateFlow(TelemetrySnapshot())
    private val graphicsConfigFlow = MutableStateFlow(GameGraphicsConfig())
    private val gameModeConfigFlow = MutableStateFlow(GameModeConfig())
    private val antiLagConfigFlow = MutableStateFlow(AntiLagConfig())
    private val quickAppsFlow = MutableStateFlow<List<ManagedAppInfo>>(emptyList())
    private val allAppsFlow = MutableStateFlow<List<ManagedAppInfo>>(emptyList())
    private val themeModeFlow = MutableStateFlow("DARK")
    private val appLanguageFlow = MutableStateFlow("ARABIC")
    private val hudActionNoteFlow = MutableStateFlow<String?>(null)
    private val isExpandedFlow = MutableStateFlow(true)

    private val foregroundKindFlow = MutableStateFlow(ForegroundKind.NONE_OR_HOME)
    private val entryBannerStateFlow = MutableStateFlow<EntryAnimationBannerState?>(null)

    private data class MiniPopupState(
        val isOpen: Boolean = false,
        val title: String = "نافذة مصغّرة",
        val url: String = "https://www.instagram.com/",
        val targetPackage: String? = null,
        val isMinimized: Boolean = false,
        val isFocusable: Boolean = false,
        val widthDp: Float = 320f,
        val heightDp: Float = 420f
    )

    private val miniPopupStateFlow = MutableStateFlow(MiniPopupState())
    private var lastDetectedForegroundPkg: String? = null
    private var cachedLauncherPackages: Set<String> = emptySet()

    override fun onCreate() {
        super.onCreate()
        ThermalNotificationHelper.ensureChannels(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        prefs = AppPreferencesRepository(this)
        engine = SystemTelemetryEngine(this)
        fpsTracker = FpsMeterTracker(this)
        cachedLauncherPackages = resolveLauncherPackages()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_OVERLAY) {
            serviceScope.launch {
                prefs.setFpsOverlayEnabled(false)
                stopSelf()
            }
            return START_NOT_STICKY
        }

        if (!canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundNotification()
        startCollectors()

        return START_STICKY
    }

    private fun startForegroundNotification() {
        val openAppIntent = PendingIntent.getActivity(
            this,
            510,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            511,
            Intent(this, FloatingGameHudService::class.java).apply { action = ACTION_STOP_OVERLAY },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, ThermalNotificationHelper.CHANNEL_GUARD)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle("أدوات اللعب والنوافذ المصغّرة نشطة")
            .setContentText("مراقبة FPS في الألعاب وشريط الأدوات الجانبي + النوافذ العائمة")
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setSilent(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "إخفاء", stopIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private var collectorsStarted = false

    private fun startCollectors() {
        if (collectorsStarted) return
        collectorsStarted = true

        serviceScope.launch {
            prefs.gameGraphicsConfig.collect { cfg ->
                graphicsConfigFlow.value = cfg
                isExpandedFlow.value = !cfg.fpsOverlayCompact
                fpsTracker.setFrameGenMode(cfg.frameGenLevel != FrameGenLevel.OFF)
                refreshQuickAppsList(allAppsFlow.value, cfg.pinnedOverlayApps)
            }
        }
        serviceScope.launch { prefs.gameModeConfig.collect { gameModeConfigFlow.value = it } }
        serviceScope.launch { prefs.antiLagConfig.collect { antiLagConfigFlow.value = it } }
        serviceScope.launch { prefs.themeMode.collect { themeModeFlow.value = it } }
        serviceScope.launch { prefs.appLanguage.collect { appLanguageFlow.value = it } }

        // Synchronize HUD + Side Mini-Tools Dock visibility cleanly
        serviceScope.launch {
            combine(graphicsConfigFlow, foregroundKindFlow) { cfg, fgKind ->
                cfg to fgKind
            }.collect { (cfg, fgKind) ->
                val showHud = cfg.fpsOverlayEnabled &&
                    (!cfg.fpsHudInGamesOnly || fgKind == ForegroundKind.GAME)

                if (showHud) {
                    ensureFpsHudAttached()
                    fpsTracker.start()
                } else {
                    detachFpsHud()
                    fpsTracker.stop()
                }

                val showSideDock = cfg.autoDetectAppsAndGames &&
                    cfg.showSideMiniToolsBar &&
                    (fgKind == ForegroundKind.GAME || fgKind == ForegroundKind.APP)
                if (showSideDock) {
                    ensureSideDockAttached()
                } else {
                    detachSideDock()
                }
            }
        }

        // Synchronize Built-in Floating Mini-Window Overlay
        serviceScope.launch {
            miniPopupStateFlow.collect { popup ->
                if (popup.isOpen) {
                    ensureMiniPopupAttached()
                    updateMiniPopupWindowParams(popup)
                } else {
                    detachMiniPopup()
                }
            }
        }

        // Load app inventory once
        serviceScope.launch(Dispatchers.IO) {
            val loaded = engine.loadInstalledApps(emptySet(), emptySet(), emptySet())
            allAppsFlow.value = loaded
            refreshQuickAppsList(loaded, graphicsConfigFlow.value.pinnedOverlayApps)
        }

        // Periodic lightweight telemetry & UsageStats foreground detector (lighter on Android Go)
        serviceScope.launch(Dispatchers.IO) {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val isLowRam = am?.isLowRamDevice == true
            while (isActive) {
                if (powerManager.isInteractive) {
                    val detectedPkg = engine.detectForegroundPackage()
                    if (!detectedPkg.isNullOrBlank()) {
                        withContext(Dispatchers.Main.immediate) {
                            handleForegroundPackageChanged(detectedPkg)
                        }
                    }
                    if (hudOverlayView != null) {
                        telemetryFlow.value = engine.readTelemetrySnapshot()
                    }
                }
                delay(if (isLowRam) 2400L else 1400L)
            }
        }
    }

    private fun handleForegroundPackageChanged(pkg: String) {
        if (pkg == lastDetectedForegroundPkg) return
        lastDetectedForegroundPkg = pkg

        val isHomeOrSelf = pkg == packageName ||
            cachedLauncherPackages.contains(pkg) ||
            pkg == "com.android.systemui" ||
            pkg == "com.android.settings"

        if (isHomeOrSelf) {
            foregroundKindFlow.value = ForegroundKind.NONE_OR_HOME
            return
        }

        val appInfo = allAppsFlow.value.firstOrNull { it.packageName == pkg }
        val isGame = appInfo?.isGame ?: isLikelyGamePackage(pkg)
        val kind = if (isGame) ForegroundKind.GAME else ForegroundKind.APP
        foregroundKindFlow.value = kind

        val appLabel = appInfo?.appName ?: resolveAppLabel(pkg)
        val cfg = graphicsConfigFlow.value

        if (cfg.autoDetectAppsAndGames && cfg.showEntryAnimations) {
            showEntryAnimationBanner(
                appName = appLabel,
                isGame = isGame,
                badge = if (isGame) "${cfg.upscaleTech.badge} • ${cfg.frameGenLevel.badge}" else "APP"
            )
        }

        // Real intervention automatically when entering a game
        if (isGame && (gameModeConfigFlow.value.isActive || antiLagConfigFlow.value.persistentBackground)) {
            serviceScope.launch(Dispatchers.IO) {
                engine.applyProGameGraphicsProfile(
                    apps = allAppsFlow.value,
                    protectedSet = emptySet(),
                    restrictedSet = emptySet(),
                    graphicsConfig = cfg,
                    targetGamePackage = pkg
                )
            }
        }
    }

    private fun showEntryAnimationBanner(appName: String, isGame: Boolean, badge: String) {
        val banner = EntryAnimationBannerState(
            title = if (isGame) "وضع الألعاب نشط" else "وضع التطبيق نشط",
            subtitle = if (isGame) "تحسين $appName ومنع التقطيع" else "أدوات سريعة مفعّلة مع $appName",
            isGame = isGame,
            renderBadge = badge,
            token = System.currentTimeMillis()
        )
        entryBannerStateFlow.value = banner
        ensureEntryBannerAttached()
        entryBannerJob?.cancel()
        entryBannerJob = serviceScope.launch {
            delay(2550L)
            detachEntryBanner()
        }
    }

    private fun resolveAppLabel(pkg: String): String {
        return runCatching {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        }.getOrDefault(pkg.substringAfterLast('.'))
    }

    private fun resolveLauncherPackages(): Set<String> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val infos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, 0)
        }
        return infos.mapNotNull { it.activityInfo?.packageName }.toSet()
    }

    private fun isLikelyGamePackage(pkg: String): Boolean {
        val lower = pkg.lowercase()
        val keywords = listOf(
            "game", "pubg", "tencent", "activision", "supercell", "roblox", "minecraft",
            "mojang", "garena", "freefire", "mihoyo", "genshin", "gameloft", "ea.",
            "epicgames", "unity", "riotgames", "mobile.legends", "konami", "zynga"
        )
        return keywords.any { lower.contains(it) }
    }

    private fun refreshQuickAppsList(all: List<ManagedAppInfo>, pinned: Set<String>) {
        if (all.isEmpty()) return
        val selected = if (pinned.isNotEmpty()) {
            all.filter { pinned.contains(it.packageName) }
        } else {
            all.filter { !it.isGame && !it.isSystemApp }.take(8)
        }
        quickAppsFlow.value = selected
    }

    private fun overlayWindowType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    // region 1. Floating FPS HUD Window
    private fun ensureFpsHudAttached() {
        if (hudOverlayView != null) return
        val owner = OverlayLifecycleOwner().also { it.onCreate() }
        hudLifecycleOwner = owner

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 140
        }
        hudLayoutParams = params

        val view = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                val telemetry by telemetryFlow.collectAsStateWithLifecycle()
                val fpsStats by fpsTracker.stats.collectAsStateWithLifecycle()
                val graphicsCfg by graphicsConfigFlow.collectAsStateWithLifecycle()
                val antiLagCfg by antiLagConfigFlow.collectAsStateWithLifecycle()
                val quickApps by quickAppsFlow.collectAsStateWithLifecycle()
                val themeMode by themeModeFlow.collectAsStateWithLifecycle()
                val lang by appLanguageFlow.collectAsStateWithLifecycle()
                val actionNote by hudActionNoteFlow.collectAsStateWithLifecycle()
                val expanded by isExpandedFlow.collectAsStateWithLifecycle()

                CompositionLocalProvider(
                    LocalLayoutDirection provides getLayoutDirectionForLanguage(lang),
                    LocalAppLanguage provides AppLanguage.fromString(lang)
                ) {
                    SystemPulseTheme(themeMode = themeMode) {
                        FloatingHudOverlayContent(
                            telemetry = telemetry,
                            fpsStats = fpsStats,
                            graphicsConfig = graphicsCfg,
                            antiLagConfig = antiLagCfg,
                            quickApps = quickApps,
                            actionNote = actionNote,
                            isExpanded = expanded,
                            onDragDelta = { dx, dy ->
                                hudLayoutParams?.let { lp ->
                                    lp.x = (lp.x + dx.roundToInt()).coerceAtLeast(0)
                                    lp.y = (lp.y + dy.roundToInt()).coerceAtLeast(0)
                                    runCatching { windowManager.updateViewLayout(this, lp) }
                                }
                            },
                            onToggleExpand = {
                                val nextCompact = expanded
                                isExpandedFlow.value = !nextCompact
                                serviceScope.launch { prefs.setFpsOverlayCompact(nextCompact) }
                            },
                            onCleanRam = { runMiniRamClean() },
                            onQuickCool = { runMiniThermalCool() },
                            onCycleFrameGen = { cycleFrameGen() },
                            onCycleUpscaler = { cycleUpscaler() },
                            onLaunchMiniApp = { app -> launchAppOrMiniPopup(app) },
                            onOpenWebMiniPopup = { label, url -> openFloatingMiniWebPopup(label, url, null) },
                            onTogglePin = {
                                val pinned = !graphicsCfg.fpsOverlayPinned
                                serviceScope.launch { prefs.setFpsOverlayPinned(pinned) }
                                showTransientNote(if (pinned) "تم تثبيت الشريط" else "تم فك التثبيت")
                            },
                            onCloseOverlay = {
                                serviceScope.launch {
                                    prefs.setFpsOverlayEnabled(false)
                                }
                            }
                        )
                    }
                }
            }
        }

        hudOverlayView = view
        runCatching { windowManager.addView(view, params) }
    }

    private fun detachFpsHud() {
        hudOverlayView?.let { v -> runCatching { windowManager.removeView(v) } }
        hudOverlayView = null
        hudLifecycleOwner?.onDestroy()
        hudLifecycleOwner = null
        hudLayoutParams = null
    }
    // endregion

    // region 2. Auto Entry Animation Window
    private fun ensureEntryBannerAttached() {
        if (entryBannerView != null) return
        val owner = OverlayLifecycleOwner().also { it.onCreate() }
        entryBannerLifecycleOwner = owner

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 90
        }

        val view = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                val state by entryBannerStateFlow.collectAsStateWithLifecycle()
                val themeMode by themeModeFlow.collectAsStateWithLifecycle()
                val lang by appLanguageFlow.collectAsStateWithLifecycle()
                CompositionLocalProvider(
                    LocalLayoutDirection provides getLayoutDirectionForLanguage(lang),
                    LocalAppLanguage provides AppLanguage.fromString(lang)
                ) {
                    SystemPulseTheme(themeMode = themeMode) {
                        ForegroundEntryAnimationBanner(state = state)
                    }
                }
            }
        }

        entryBannerView = view
        runCatching { windowManager.addView(view, params) }
    }

    private fun detachEntryBanner() {
        entryBannerView?.let { v -> runCatching { windowManager.removeView(v) } }
        entryBannerView = null
        entryBannerLifecycleOwner?.onDestroy()
        entryBannerLifecycleOwner = null
    }
    // endregion

    // region 3. Side Mini-Tools Edge Dock
    private fun ensureSideDockAttached() {
        if (sideDockView != null) return
        val owner = OverlayLifecycleOwner().also { it.onCreate() }
        sideDockLifecycleOwner = owner

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 0
            y = 360
        }
        sideDockLayoutParams = params

        val view = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                val fgKind by foregroundKindFlow.collectAsStateWithLifecycle()
                val cfg by graphicsConfigFlow.collectAsStateWithLifecycle()
                val quickApps by quickAppsFlow.collectAsStateWithLifecycle()
                val themeMode by themeModeFlow.collectAsStateWithLifecycle()
                val lang by appLanguageFlow.collectAsStateWithLifecycle()

                CompositionLocalProvider(
                    LocalLayoutDirection provides getLayoutDirectionForLanguage(lang),
                    LocalAppLanguage provides AppLanguage.fromString(lang)
                ) {
                    SystemPulseTheme(themeMode = themeMode) {
                        SideMiniToolsDockOverlay(
                            foregroundKind = fgKind,
                            isPinned = cfg.fpsOverlayPinned,
                            fpsOverlayEnabled = cfg.fpsOverlayEnabled,
                            renderBadge = cfg.upscaleTech.badge,
                            quickApps = quickApps,
                            onDragY = { dy ->
                                sideDockLayoutParams?.let { lp ->
                                    lp.y = (lp.y + dy.roundToInt()).coerceAtLeast(60)
                                    runCatching { windowManager.updateViewLayout(this, lp) }
                                }
                            },
                            onToggleFpsHud = {
                                serviceScope.launch {
                                    prefs.setFpsOverlayEnabled(!cfg.fpsOverlayEnabled)
                                }
                            },
                            onBoostRam = { runMiniRamClean() },
                            onCoolThermal = { runMiniThermalCool() },
                            onCycleRenderScale = { cycleUpscaler() },
                            onTogglePin = {
                                serviceScope.launch { prefs.setFpsOverlayPinned(!cfg.fpsOverlayPinned) }
                            },
                            onOpenMiniPopup = { title, url -> openFloatingMiniWebPopup(title, url, null) },
                            onLaunchMiniApp = { app -> launchAppOrMiniPopup(app) }
                        )
                    }
                }
            }
        }

        sideDockView = view
        runCatching { windowManager.addView(view, params) }
    }

    private fun detachSideDock() {
        sideDockView?.let { v -> runCatching { windowManager.removeView(v) } }
        sideDockView = null
        sideDockLifecycleOwner?.onDestroy()
        sideDockLifecycleOwner = null
        sideDockLayoutParams = null
    }
    // endregion

    // region 4. Built-In Floating Mini-Window Popup (keeps game alive!)
    private fun launchAppOrMiniPopup(app: ManagedAppInfo) {
        val outcome = engine.launchMiniAppFromOverlay(app.packageName)
        if (outcome == SystemTelemetryEngine.MiniLaunchOutcome.LAUNCHED_SYSTEM_FREEFORM) {
            showTransientNote("تم فتح ${app.appName} بنافذة النظام الحرة")
        } else {
            val safeUrl = resolveSafeMiniAppUrl(app.packageName, app.appName)
            openFloatingMiniWebPopup(app.appName, safeUrl, app.packageName)
            showTransientNote("فتح ${app.appName} بالنافذة العائمة فوق اللعبة")
        }
    }

    private fun openFloatingMiniWebPopup(title: String, url: String, pkg: String?) {
        val safeUrl = if (isSafeWebUrl(url)) url else "https://www.google.com/"
        miniPopupStateFlow.value = miniPopupStateFlow.value.copy(
            isOpen = true,
            title = title,
            url = safeUrl,
            targetPackage = pkg,
            isMinimized = false
        )
    }

    private fun ensureMiniPopupAttached() {
        if (miniPopupView != null) return
        val owner = OverlayLifecycleOwner().also { it.onCreate() }
        miniPopupLifecycleOwner = owner

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 40
            y = 180
        }
        miniPopupLayoutParams = params

        val view = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                val popup by miniPopupStateFlow.collectAsStateWithLifecycle()
                val themeMode by themeModeFlow.collectAsStateWithLifecycle()
                val lang by appLanguageFlow.collectAsStateWithLifecycle()

                CompositionLocalProvider(
                    LocalLayoutDirection provides getLayoutDirectionForLanguage(lang),
                    LocalAppLanguage provides AppLanguage.fromString(lang)
                ) {
                    SystemPulseTheme(themeMode = themeMode) {
                        FloatingMiniPopupWindowContent(
                            title = popup.title,
                            targetUrl = popup.url,
                            targetPackage = popup.targetPackage,
                            isMinimized = popup.isMinimized,
                            isFocusableForKeyboard = popup.isFocusable,
                            widthDp = popup.widthDp,
                            heightDp = popup.heightDp,
                            onDragPosition = { dx, dy ->
                                miniPopupLayoutParams?.let { lp ->
                                    lp.x = (lp.x + dx.roundToInt()).coerceAtLeast(0)
                                    lp.y = (lp.y + dy.roundToInt()).coerceAtLeast(0)
                                    runCatching { windowManager.updateViewLayout(this, lp) }
                                }
                            },
                            onResizeDelta = { dx, dy ->
                                val density = resources.displayMetrics.density.coerceAtLeast(1f)
                                val cur = miniPopupStateFlow.value
                                miniPopupStateFlow.value = cur.copy(
                                    widthDp = (cur.widthDp + (dx / density)).coerceIn(260f, 410f),
                                    heightDp = (cur.heightDp + (dy / density)).coerceIn(300f, 540f)
                                )
                            },
                            onSelectUrl = { newTitle, newUrl ->
                                miniPopupStateFlow.value = miniPopupStateFlow.value.copy(
                                    title = newTitle,
                                    url = newUrl
                                )
                            },
                            onToggleKeyboardFocus = {
                                val cur = miniPopupStateFlow.value
                                miniPopupStateFlow.value = cur.copy(isFocusable = !cur.isFocusable)
                            },
                            onToggleMinimize = {
                                val cur = miniPopupStateFlow.value
                                val nextMin = !cur.isMinimized
                                miniPopupStateFlow.value = cur.copy(
                                    isMinimized = nextMin,
                                    isFocusable = if (nextMin) false else cur.isFocusable
                                )
                            },
                            onTryOpenNativeFreeform = { pkg ->
                                val outcome = engine.launchMiniAppFromOverlay(pkg)
                                if (outcome == SystemTelemetryEngine.MiniLaunchOutcome.LAUNCHED_SYSTEM_FREEFORM) {
                                    miniPopupStateFlow.value = miniPopupStateFlow.value.copy(isOpen = false)
                                } else {
                                    showTransientNote("النظام يمنع Freeform؛ فعّل Shizuku لتشغيل التطبيق نفسه مصغراً")
                                }
                            },
                            onClosePopup = {
                                miniPopupStateFlow.value = miniPopupStateFlow.value.copy(
                                    isOpen = false,
                                    isFocusable = false
                                )
                            }
                        )
                    }
                }
            }
        }

        miniPopupView = view
        runCatching { windowManager.addView(view, params) }
    }

    private fun updateMiniPopupWindowParams(popup: MiniPopupState) {
        val lp = miniPopupLayoutParams ?: return
        val v = miniPopupView ?: return
        val baseFlags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        lp.flags = if (popup.isFocusable && !popup.isMinimized) {
            baseFlags or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        } else {
            baseFlags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        runCatching { windowManager.updateViewLayout(v, lp) }
    }

    private fun detachMiniPopup() {
        miniPopupView?.let { v -> runCatching { windowManager.removeView(v) } }
        miniPopupView = null
        miniPopupLifecycleOwner?.onDestroy()
        miniPopupLifecycleOwner = null
        miniPopupLayoutParams = null
    }
    // endregion

    private fun runMiniRamClean() {
        serviceScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                engine.runSmartBoost(
                    apps = allAppsFlow.value,
                    protectedSet = emptySet(),
                    restrictedSet = emptySet(),
                    clearOwnCache = true
                )
            }
            telemetryFlow.value = withContext(Dispatchers.IO) { engine.readTelemetrySnapshot() }
            val freed = formatBytes(outcome.freedRamBytes + outcome.clearedCacheBytes)
            showTransientNote("تم تفريغ $freed (${outcome.trimmedProcessCount} عملية)")
        }
    }

    private fun runMiniThermalCool() {
        serviceScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                engine.runSmartBoost(
                    apps = allAppsFlow.value,
                    protectedSet = emptySet(),
                    restrictedSet = emptySet(),
                    clearOwnCache = true
                )
            }
            telemetryFlow.value = withContext(Dispatchers.IO) { engine.readTelemetrySnapshot() }
            showTransientNote("تبريد فوري • تقليص ${outcome.trimmedProcessCount} عملية")
        }
    }

    private fun cycleFrameGen() {
        serviceScope.launch {
            val entries = FrameGenLevel.entries
            val next = entries[(graphicsConfigFlow.value.frameGenLevel.ordinal + 1) % entries.size]
            prefs.setFrameGenLevel(next)
            withContext(Dispatchers.IO) {
                engine.applyProGameGraphicsProfile(
                    apps = allAppsFlow.value,
                    protectedSet = emptySet(),
                    restrictedSet = emptySet(),
                    graphicsConfig = graphicsConfigFlow.value.copy(frameGenLevel = next),
                    targetGamePackage = lastDetectedForegroundPkg
                )
            }
            showTransientNote("تثبيت الإطار: ${next.label}")
        }
    }

    private fun cycleUpscaler() {
        serviceScope.launch {
            val entries = UpscaleTechMode.entries
            val next = entries[(graphicsConfigFlow.value.upscaleTech.ordinal + 1) % entries.size]
            prefs.setUpscaleTech(next)
            val newScale = when (next) {
                UpscaleTechMode.OFF -> 100
                UpscaleTechMode.FSR_QUALITY -> 85
                UpscaleTechMode.DLSS_PERFORMANCE -> 75
                UpscaleTechMode.ULTRA_FSR_PLUS -> 65
            }
            prefs.setRenderScalePercent(newScale)
            withContext(Dispatchers.IO) {
                engine.applyProGameGraphicsProfile(
                    apps = allAppsFlow.value,
                    protectedSet = emptySet(),
                    restrictedSet = emptySet(),
                    graphicsConfig = graphicsConfigFlow.value.copy(upscaleTech = next, renderScalePercent = newScale),
                    targetGamePackage = lastDetectedForegroundPkg
                )
            }
            showTransientNote("دقة الرندر: ${next.label}")
        }
    }

    private fun showTransientNote(msg: String) {
        serviceScope.launch {
            hudActionNoteFlow.value = msg
            delay(2600L)
            if (hudActionNoteFlow.value == msg) {
                hudActionNoteFlow.value = null
            }
        }
    }

    override fun onDestroy() {
        entryBannerJob?.cancel()
        fpsTracker.stop()
        detachFpsHud()
        detachSideDock()
        detachEntryBanner()
        detachMiniPopup()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val NOTIFICATION_ID = 4409
        const val ACTION_STOP_OVERLAY = "com.example.action.STOP_FLOATING_HUD"

        fun canDrawOverlays(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
            } else {
                true
            }
        }

        fun isOverlayBlockedByAndroidGo(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
            return am.isLowRamDevice && !canDrawOverlays(context)
        }

        fun syncOverlayState(context: Context, enabled: Boolean) {
            if (enabled && canDrawOverlays(context)) {
                val intent = Intent(context, FloatingGameHudService::class.java)
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(intent)
                    } else {
                        context.startService(intent)
                    }
                }
            } else {
                runCatching {
                    context.stopService(Intent(context, FloatingGameHudService::class.java))
                }
            }
        }
    }
}
