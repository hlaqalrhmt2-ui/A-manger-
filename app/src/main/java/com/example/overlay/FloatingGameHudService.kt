package com.example.overlay

import android.app.ActivityManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.NotificationCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.data.AntiLagConfig
import com.example.data.AppPreferencesRepository
import com.example.data.BuiltInAdbState
import com.example.data.FpsMeterTracker
import com.example.data.FrameGenLevel
import com.example.data.GameGraphicsConfig
import com.example.data.GameModeConfig
import com.example.data.GameModeProfile
import com.example.data.ManagedAppInfo
import com.example.data.MultiConnectionDownloadEngine
import com.example.data.OverlayPositionPreset
import com.example.data.PrivilegeStatusSnapshot
import com.example.data.SystemTelemetryEngine
import com.example.data.TelemetrySnapshot
import com.example.data.UpscaleTechMode
import com.example.thermal.ThermalNotificationHelper
import com.example.ui.formatBytes
import com.example.ui.localization.AppLanguage
import com.example.ui.localization.LocalAppLanguage
import com.example.ui.localization.getLayoutDirectionForLanguage
import com.example.ui.theme.GlassmorphismConfig
import com.example.ui.theme.SystemPulseTheme
import com.example.ui.theme.applyWindowBlurCompat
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
    private lateinit var downloadEngine: MultiConnectionDownloadEngine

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

    private var adbQuickPairView: ComposeView? = null
    private var adbQuickPairLifecycleOwner: OverlayLifecycleOwner? = null
    private var adbQuickPairLayoutParams: WindowManager.LayoutParams? = null

    private var mediaCatcherView: ComposeView? = null
    private var mediaCatcherLifecycleOwner: OverlayLifecycleOwner? = null
    private var mediaCatcherLayoutParams: WindowManager.LayoutParams? = null
    private val catcherStatusFlow = MutableStateFlow<String?>(null)

    private val telemetryFlow = MutableStateFlow(TelemetrySnapshot())
    private val graphicsConfigFlow = MutableStateFlow(GameGraphicsConfig())
    private val gameModeConfigFlow = MutableStateFlow(GameModeConfig())
    private val antiLagConfigFlow = MutableStateFlow(AntiLagConfig())
    private val privilegeStatusFlow = MutableStateFlow(PrivilegeStatusSnapshot())
    private val builtInAdbStateFlow = MutableStateFlow(BuiltInAdbState())
    private val quickAppsFlow = MutableStateFlow<List<ManagedAppInfo>>(emptyList())
    private val allAppsFlow = MutableStateFlow<List<ManagedAppInfo>>(emptyList())
    private val themeModeFlow = MutableStateFlow("DARK")
    private val appLanguageFlow = MutableStateFlow("ARABIC")
    private val glassConfigFlow = MutableStateFlow(GlassmorphismConfig())
    private val hudActionNoteFlow = MutableStateFlow<String?>(null)
    private val isExpandedFlow = MutableStateFlow(true)

    private val foregroundKindFlow = MutableStateFlow(ForegroundKind.NONE_OR_HOME)
    private val entryBannerStateFlow = MutableStateFlow<EntryAnimationBannerState?>(null)
    private val pendingPopupAppFlow = MutableStateFlow<ManagedAppInfo?>(null)
    private val isSideDockExpandedFlow = MutableStateFlow(false)

    private data class MiniPopupState(
        val isOpen: Boolean = false,
        val isMinimized: Boolean = false,
        val widthDp: Float = 320f,
        val heightDp: Float = 430f
    )

    private val protectedPackagesFlow = MutableStateFlow<Set<String>>(emptySet())
    private val restrictedPackagesFlow = MutableStateFlow<Set<String>>(emptySet())
    private val customGamePackagesFlow = MutableStateFlow<Set<String>>(emptySet())

    private val miniPopupStateFlow = MutableStateFlow(MiniPopupState())
    private var lastDetectedForegroundPkg: String? = null
    private var lastLaunchIntentPackage: String? = null
    private var lastLaunchIntentMs: Long = 0L
    private var cachedLauncherPackages: Set<String> = emptySet()

    override fun onCreate() {
        super.onCreate()
        ThermalNotificationHelper.ensureChannels(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        prefs = AppPreferencesRepository(this)
        engine = SystemTelemetryEngine(this)
        engine.privilegeBridge.initialize()
        fpsTracker = FpsMeterTracker(this)
        downloadEngine = MultiConnectionDownloadEngine(this)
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

        if (intent?.action == ACTION_SHOW_ADB_QUICK_PAIR) {
            if (!canDrawOverlays(this)) {
                stopSelf()
                return START_NOT_STICKY
            }
            startForegroundNotification()
            startCollectors()
            ensureAdbQuickPairAttached()
            return START_STICKY
        }

        if (intent?.action == ACTION_SHOW_MEDIA_CATCHER) {
            if (!canDrawOverlays(this)) {
                stopSelf()
                return START_NOT_STICKY
            }
            startForegroundNotification()
            startCollectors()
            ensureMediaCatcherAttached()
            return START_STICKY
        }

        if (intent?.action == ACTION_UNLOCK_TOUCH_THROUGH) {
            serviceScope.launch {
                prefs.setOverlayTouchThrough(false)
                val updated = graphicsConfigFlow.value.copy(overlayTouchThrough = false)
                graphicsConfigFlow.value = updated
                updateFpsHudLayoutParams(updated)
                showTransientNote("تم فك قفل اللمس عن شريط FPS")
            }
            return START_STICKY
        }

        if (intent?.action == ACTION_TRIGGER_GAME_ENTRY) {
            if (!canDrawOverlays(this)) {
                stopSelf()
                return START_NOT_STICKY
            }
            startForegroundNotification()
            startCollectors()
            val label = intent.getStringExtra(EXTRA_APP_NAME)?.takeIf { it.isNotBlank() } ?: "وضع الألعاب"
            val targetPkg = intent.getStringExtra(EXTRA_PACKAGE_NAME)?.takeIf { it.isNotBlank() }
            val isGame = intent.getBooleanExtra(EXTRA_IS_GAME, true)
            if (targetPkg != null) {
                lastLaunchIntentPackage = targetPkg
                lastLaunchIntentMs = System.currentTimeMillis()
                lastDetectedForegroundPkg = targetPkg
                foregroundKindFlow.value = if (isGame) ForegroundKind.GAME else ForegroundKind.APP
            }
            val cfg = graphicsConfigFlow.value
            showEntryAnimationBanner(
                appName = label,
                isGame = isGame,
                badge = if (isGame) "${cfg.upscaleTech.badge} • ${cfg.frameGenLevel.badge}" else "APP"
            )
            return START_STICKY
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
        val unlockTouchIntent = PendingIntent.getService(
            this,
            512,
            Intent(this, FloatingGameHudService::class.java).apply { action = ACTION_UNLOCK_TOUCH_THROUGH },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, ThermalNotificationHelper.CHANNEL_GUARD)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle("أدوات A Manager وحالة الجهاز نشطة")
            .setContentText("مراقبة FPS + شريط الأدوات الجانبي + نافذة حالة الرام والوضع")
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setSilent(true)
            .addAction(android.R.drawable.ic_lock_idle_lock, "فك اللمس", unlockTouchIntent)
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
                updateFpsHudLayoutParams(cfg)
            }
        }
        serviceScope.launch { prefs.gameModeConfig.collect { gameModeConfigFlow.value = it } }
        serviceScope.launch { prefs.antiLagConfig.collect { antiLagConfigFlow.value = it } }
        serviceScope.launch { prefs.themeMode.collect { themeModeFlow.value = it } }
        serviceScope.launch { prefs.appLanguage.collect { appLanguageFlow.value = it } }
        serviceScope.launch {
            prefs.glassmorphismConfig.collect { glass ->
                glassConfigFlow.value = glass
                applyBlurToAllAttachedOverlays(glass)
            }
        }
        serviceScope.launch { engine.privilegeBridge.status.collect { privilegeStatusFlow.value = it } }
        serviceScope.launch { engine.builtInAdb.state.collect { builtInAdbStateFlow.value = it } }
        serviceScope.launch { prefs.protectedPackages.collect { protectedPackagesFlow.value = it } }
        serviceScope.launch { prefs.restrictedPackages.collect { restrictedPackagesFlow.value = it } }
        serviceScope.launch {
            prefs.customGamePackages.collect { games ->
                customGamePackagesFlow.value = games
                val current = allAppsFlow.value
                if (current.isNotEmpty()) {
                    allAppsFlow.value = current.map { app ->
                        app.copy(isGame = app.isGame || games.contains(app.packageName))
                    }
                }
            }
        }

        // Works even if Android 13 Restricted Settings blocked Usage Access!
        serviceScope.launch {
            combine(graphicsConfigFlow, foregroundKindFlow) { cfg, fgKind ->
                cfg to fgKind
            }.collect { (cfg, fgKind) ->
                val usageGranted = engine.hasUsageStatsPermission()
                val showHud = cfg.fpsOverlayEnabled &&
                    (!cfg.fpsHudInGamesOnly || !usageGranted || fgKind == ForegroundKind.GAME)

                if (showHud) {
                    ensureFpsHudAttached()
                    fpsTracker.start()
                } else {
                    detachFpsHud()
                    fpsTracker.stop()
                }

                // Keep the thin swipe edge handle ALWAYS available whenever enabled
                if (cfg.showSideMiniToolsBar) {
                    ensureSideDockAttached()
                } else {
                    detachSideDock()
                }
            }
        }

        // Synchronize Device Status Floating Mini-Window Overlay
        serviceScope.launch {
            miniPopupStateFlow.collect { popup ->
                if (popup.isOpen) {
                    ensureMiniPopupAttached()
                } else {
                    detachMiniPopup()
                }
            }
        }

        // Load app inventory once using saved protection/game sets
        serviceScope.launch(Dispatchers.IO) {
            val loaded = engine.loadInstalledApps(
                protectedSet = protectedPackagesFlow.value,
                restrictedSet = restrictedPackagesFlow.value,
                customGames = customGamePackagesFlow.value
            )
            allAppsFlow.value = loaded
            refreshQuickAppsList(loaded, graphicsConfigFlow.value.pinnedOverlayApps)
        }

        // Periodic lightweight telemetry & UsageStats foreground detector (zero-lag during games)
        serviceScope.launch(Dispatchers.IO) {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val isLowRam = am?.isLowRamDevice == true
            var loopTick = 0
            while (isActive) {
                if (powerManager.isInteractive) {
                    val detectedPkg = engine.detectForegroundPackage()
                    if (!detectedPkg.isNullOrBlank()) {
                        withContext(Dispatchers.Main.immediate) {
                            handleForegroundPackageChanged(detectedPkg)
                        }
                    }
                    val needsFullSnapshot = miniPopupView != null ||
                        isSideDockExpandedFlow.value ||
                        isExpandedFlow.value
                    if (needsFullSnapshot) {
                        telemetryFlow.value = engine.readTelemetrySnapshot()
                    } else if (hudOverlayView != null) {
                        telemetryFlow.value = engine.readFastHudTelemetrySnapshot(telemetryFlow.value)
                    }
                    if (hudOverlayView != null && (loopTick % 2 == 0) && engine.privilegeBridge.isShellPrivileged()) {
                        val targetHz = fpsTracker.stats.value.targetHz
                        val privFps = engine.privilegeBridge.sampleRealForegroundFps(
                            targetPackage = lastDetectedForegroundPkg,
                            targetHz = targetHz
                        )
                        if (privFps != null) {
                            fpsTracker.ingestPrivilegedSample(privFps)
                        }
                    }
                    loopTick++
                }
                delay(if (isLowRam) 2800L else 1800L)
            }
        }
    }

    private fun handleForegroundPackageChanged(pkg: String) {
        if (TRANSIENT_SYSTEM_DIALOG_PACKAGES.contains(pkg)) {
            return
        }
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
        val isGame = appInfo?.isGame == true ||
            customGamePackagesFlow.value.contains(pkg) ||
            isLikelyGamePackage(pkg)
        val kind = if (isGame) ForegroundKind.GAME else ForegroundKind.APP
        foregroundKindFlow.value = kind

        val recentlyLaunchedByUs = pkg == lastLaunchIntentPackage &&
            (System.currentTimeMillis() - lastLaunchIntentMs) < 6000L

        val appLabel = appInfo?.appName ?: resolveAppLabel(pkg)
        val cfg = graphicsConfigFlow.value

        if (!recentlyLaunchedByUs && cfg.autoDetectAppsAndGames && cfg.showEntryAnimations) {
            showEntryAnimationBanner(
                appName = appLabel,
                isGame = isGame,
                badge = if (isGame) "${cfg.upscaleTech.badge} • ${cfg.frameGenLevel.badge}" else "APP"
            )
        }

        if (!recentlyLaunchedByUs &&
            isGame &&
            (gameModeConfigFlow.value.isActive || antiLagConfigFlow.value.persistentBackground)
        ) {
            serviceScope.launch(Dispatchers.IO) {
                engine.applyProGameGraphicsProfile(
                    apps = allAppsFlow.value,
                    protectedSet = protectedPackagesFlow.value + pkg,
                    restrictedSet = restrictedPackagesFlow.value,
                    graphicsConfig = cfg,
                    targetGamePackage = pkg,
                    isGameAlreadyForeground = true
                )
            }
        }
    }

    private fun showEntryAnimationBanner(appName: String, isGame: Boolean, badge: String) {
        val banner = EntryAnimationBannerState(
            title = if (isGame) "وضع الألعاب نشط" else "وضع التطبيق نشط",
            subtitle = if (isGame) "تحسين $appName ومنع التقطيع" else "أدوات A Manager مع $appName",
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
            all.filter { !it.isGame && !it.isSystemApp }.take(6)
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
    private fun resolveFpsHudFlags(touchThrough: Boolean): Int {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        if (touchThrough) {
            flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        return flags
    }

    private fun applyPresetGeometry(lp: WindowManager.LayoutParams, cfg: GameGraphicsConfig) {
        when (cfg.overlayPositionPreset) {
            OverlayPositionPreset.TOP_START -> {
                lp.gravity = Gravity.TOP or Gravity.START
                lp.x = 24
                lp.y = 140
            }
            OverlayPositionPreset.TOP_END -> {
                lp.gravity = Gravity.TOP or Gravity.END
                lp.x = 24
                lp.y = 140
            }
            OverlayPositionPreset.BOTTOM_START -> {
                lp.gravity = Gravity.BOTTOM or Gravity.START
                lp.x = 24
                lp.y = 140
            }
            OverlayPositionPreset.BOTTOM_END -> {
                lp.gravity = Gravity.BOTTOM or Gravity.END
                lp.x = 24
                lp.y = 140
            }
            OverlayPositionPreset.CUSTOM -> {
                lp.gravity = Gravity.TOP or Gravity.START
                lp.x = cfg.overlayPosX.coerceAtLeast(0)
                lp.y = cfg.overlayPosY.coerceAtLeast(0)
            }
        }
    }

    private fun applyBlurToAllAttachedOverlays(glass: GlassmorphismConfig) {
        listOf(
            hudOverlayView to hudLayoutParams,
            sideDockView to sideDockLayoutParams,
            miniPopupView to miniPopupLayoutParams,
            adbQuickPairView to adbQuickPairLayoutParams,
            mediaCatcherView to mediaCatcherLayoutParams
        ).forEach { (view, lp) ->
            if (view != null && lp != null) {
                applyWindowBlurCompat(lp, glass)
                runCatching { windowManager.updateViewLayout(view, lp) }
            }
        }
    }

    private fun updateFpsHudLayoutParams(cfg: GameGraphicsConfig) {
        val view = hudOverlayView ?: return
        val lp = hudLayoutParams ?: return
        lp.flags = resolveFpsHudFlags(cfg.overlayTouchThrough)
        applyWindowBlurCompat(lp, glassConfigFlow.value)
        applyPresetGeometry(lp, cfg)
        runCatching { windowManager.updateViewLayout(view, lp) }
    }

    private fun ensureFpsHudAttached() {
        if (hudOverlayView != null) return
        val owner = OverlayLifecycleOwner().also { it.onCreate() }
        hudLifecycleOwner = owner
        val initCfg = graphicsConfigFlow.value

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            resolveFpsHudFlags(initCfg.overlayTouchThrough),
            PixelFormat.TRANSLUCENT
        ).apply {
            applyPresetGeometry(this, initCfg)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && initCfg.motionTraceBoostEnabled) {
                fpsTracker.readBestDisplayModeId()?.let { preferredDisplayModeId = it }
                preferredRefreshRate = fpsTracker.stats.value.maxSupportedHz.toFloat()
            }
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
                val glassConfig by glassConfigFlow.collectAsStateWithLifecycle()
                val lang by appLanguageFlow.collectAsStateWithLifecycle()
                val actionNote by hudActionNoteFlow.collectAsStateWithLifecycle()
                val expanded by isExpandedFlow.collectAsStateWithLifecycle()

                CompositionLocalProvider(
                    LocalLayoutDirection provides getLayoutDirectionForLanguage(lang),
                    LocalAppLanguage provides AppLanguage.fromString(lang)
                ) {
                    SystemPulseTheme(themeMode = themeMode, glassConfig = glassConfig) {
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
                                    if (lp.gravity != (Gravity.TOP or Gravity.START)) {
                                        val screenLoc = IntArray(2)
                                        getLocationOnScreen(screenLoc)
                                        lp.gravity = Gravity.TOP or Gravity.START
                                        lp.x = screenLoc[0].coerceAtLeast(0)
                                        lp.y = screenLoc[1].coerceAtLeast(0)
                                    }
                                    lp.x = (lp.x + dx.roundToInt()).coerceAtLeast(0)
                                    lp.y = (lp.y + dy.roundToInt()).coerceAtLeast(0)
                                    runCatching { windowManager.updateViewLayout(this, lp) }
                                }
                            },
                            onDragEnd = {
                                hudLayoutParams?.let { lp ->
                                    serviceScope.launch {
                                        prefs.setOverlayCustomCoordinates(lp.x, lp.y)
                                    }
                                }
                            },
                            onToggleTouchThrough = {
                                val next = !graphicsCfg.overlayTouchThrough
                                serviceScope.launch { prefs.setOverlayTouchThrough(next) }
                                showTransientNote(
                                    if (next) "وضع الشبح نشط — فك اللمس من الشريط الجانبي أو الإشعار"
                                    else "تم فتح اللمس لشريط FPS"
                                )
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
                            onLaunchMiniApp = { app -> launchAppFreeformOrPopup(app) },
                            onOpenDeviceStatusPopup = { openDeviceStatusMiniPopup() },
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
                val glassConfig by glassConfigFlow.collectAsStateWithLifecycle()
                val lang by appLanguageFlow.collectAsStateWithLifecycle()
                CompositionLocalProvider(
                    LocalLayoutDirection provides getLayoutDirectionForLanguage(lang),
                    LocalAppLanguage provides AppLanguage.fromString(lang)
                ) {
                    SystemPulseTheme(themeMode = themeMode, glassConfig = glassConfig) {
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

        val initCfg = graphicsConfigFlow.value
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or if (initCfg.floatingDockEdgeStart) Gravity.START else Gravity.END
            x = 0
            y = initCfg.floatingDockPosY.coerceAtLeast(48)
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
                val telemetry by telemetryFlow.collectAsStateWithLifecycle()
                val quickApps by quickAppsFlow.collectAsStateWithLifecycle()
                val allApps by allAppsFlow.collectAsStateWithLifecycle()
                val pendingPopupApp by pendingPopupAppFlow.collectAsStateWithLifecycle()
                val themeMode by themeModeFlow.collectAsStateWithLifecycle()
                val glassConfig by glassConfigFlow.collectAsStateWithLifecycle()
                val lang by appLanguageFlow.collectAsStateWithLifecycle()

                CompositionLocalProvider(
                    LocalLayoutDirection provides getLayoutDirectionForLanguage(lang),
                    LocalAppLanguage provides AppLanguage.fromString(lang)
                ) {
                    SystemPulseTheme(themeMode = themeMode, glassConfig = glassConfig) {
                        val selectableApps = androidx.compose.runtime.remember(allApps) {
                            allApps.filter { it.packageName != packageName && !it.isSystemApp }
                        }
                        SideMiniToolsDockOverlay(
                            foregroundKind = fgKind,
                            isPinned = cfg.fpsOverlayPinned,
                            fpsOverlayEnabled = cfg.fpsOverlayEnabled,
                            overlayTouchThrough = cfg.overlayTouchThrough,
                            isAnchoredOnStart = cfg.floatingDockEdgeStart,
                            renderBadge = cfg.upscaleTech.badge,
                            ramPercentText = "${telemetry.ramPercent.roundToInt()}%",
                            quickApps = quickApps,
                            allUserApps = selectableApps,
                            pinnedPackages = cfg.pinnedOverlayApps,
                            pendingPopupApp = pendingPopupApp,
                            hasClipboardUrl = hasClipboardDownloadUrl(),
                            onExpandedChanged = { exp ->
                                isSideDockExpandedFlow.value = exp
                                if (!exp) pendingPopupAppFlow.value = null
                            },
                            onDragY = { dy ->
                                sideDockLayoutParams?.let { lp ->
                                    val maxY = (resources.displayMetrics.heightPixels - 180).coerceAtLeast(160)
                                    lp.y = (lp.y + dy.roundToInt()).coerceIn(48, maxY)
                                    runCatching { windowManager.updateViewLayout(this, lp) }
                                }
                            },
                            onFreeDrag = { dx, dy ->
                                sideDockLayoutParams?.let { lp ->
                                    val screenW = resources.displayMetrics.widthPixels.coerceAtLeast(480)
                                    val maxY = (resources.displayMetrics.heightPixels - 180).coerceAtLeast(160)
                                    if (lp.gravity != (Gravity.TOP or Gravity.START)) {
                                        val screenLoc = IntArray(2)
                                        getLocationOnScreen(screenLoc)
                                        lp.gravity = Gravity.TOP or Gravity.START
                                        lp.x = screenLoc[0].coerceIn(0, (screenW - width).coerceAtLeast(0))
                                        lp.y = screenLoc[1].coerceIn(48, maxY)
                                    }
                                    lp.x = (lp.x + dx.roundToInt()).coerceIn(0, (screenW - width).coerceAtLeast(0))
                                    lp.y = (lp.y + dy.roundToInt()).coerceIn(48, maxY)
                                    runCatching { windowManager.updateViewLayout(this, lp) }
                                }
                            },
                            onSnapHorizontalEdge = {
                                sideDockLayoutParams?.let { lp ->
                                    val screenW = resources.displayMetrics.widthPixels.coerceAtLeast(480)
                                    val screenLoc = IntArray(2)
                                    getLocationOnScreen(screenLoc)
                                    val centerX = screenLoc[0] + (width / 2)
                                    val isRtl = TextUtils.getLayoutDirectionFromLocale(java.util.Locale.getDefault()) == View.LAYOUT_DIRECTION_RTL
                                    val snapLeft = centerX < (screenW / 2)
                                    val snapStart = if (isRtl) !snapLeft else snapLeft
                                    lp.gravity = Gravity.TOP or if (snapStart) Gravity.START else Gravity.END
                                    lp.x = 0
                                    val maxY = (resources.displayMetrics.heightPixels - 180).coerceAtLeast(160)
                                    lp.y = lp.y.coerceIn(48, maxY)
                                    runCatching { windowManager.updateViewLayout(this, lp) }
                                    serviceScope.launch {
                                        prefs.setFloatingDockPlacement(snapStart, lp.y)
                                    }
                                }
                            },
                            onToggleFpsHud = {
                                serviceScope.launch {
                                    prefs.setFpsOverlayEnabled(!cfg.fpsOverlayEnabled)
                                }
                            },
                            onToggleTouchThrough = {
                                serviceScope.launch {
                                    prefs.setOverlayTouchThrough(!cfg.overlayTouchThrough)
                                }
                            },
                            onBoostRam = { runMiniRamClean() },
                            onCoolThermal = { runMiniThermalCool() },
                            onCycleRenderScale = { cycleUpscaler() },
                            onTogglePin = {
                                serviceScope.launch { prefs.setFpsOverlayPinned(!cfg.fpsOverlayPinned) }
                            },
                            onLaunchApp = { app -> launchAppFreeformOrPopup(app) },
                            onLaunchPendingSplit = { app ->
                                pendingPopupAppFlow.value = null
                                val ok = engine.launchAppSplitAdjacent(app.packageName)
                                if (!ok) {
                                    showTransientNote("تعذر فتح الشاشة المنقسمة لـ ${app.appName}")
                                }
                            },
                            onLaunchPendingFullscreen = { app ->
                                pendingPopupAppFlow.value = null
                                val ok = engine.launchApp(app.packageName)
                                if (!ok) {
                                    showTransientNote("تعذر فتح ${app.appName}")
                                }
                            },
                            onEnableFreeformNow = {
                                serviceScope.launch {
                                    val enabled = withContext(Dispatchers.IO) {
                                        engine.privilegeBridge.enableFreeformSupport()
                                    }
                                    if (enabled) {
                                        showTransientNote("تم تفعيل Freeform! اضغط على التطبيق الآن")
                                        pendingPopupAppFlow.value?.let { retryApp ->
                                            launchAppFreeformOrPopup(retryApp)
                                        }
                                    } else {
                                        val openHub = Intent(this@FloatingGameHudService, MainActivity::class.java).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        runCatching { startActivity(openHub) }
                                        showTransientNote("فعّل المحرك اللاسلكي المدمج لفتح النوافذ الحرة")
                                    }
                                }
                            },
                            onDismissPendingPopup = { pendingPopupAppFlow.value = null },
                            onTogglePinApp = { pkg ->
                                serviceScope.launch { prefs.togglePinnedOverlayApp(pkg) }
                            },
                            onOpenDeviceStatusPopup = { openDeviceStatusMiniPopup() },
                            onQuickDownloadClipboard = { triggerQuickDownloadClipboard() },
                            onLaunchCurrentSplitScreen = { triggerQuickSplitCurrentApp() },
                            onOpenAdbQuickPair = { ensureAdbQuickPairAttached() }
                        )
                    }
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            view.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                if (v.width > 0 && v.height > 0 && !isSideDockExpandedFlow.value) {
                    v.systemGestureExclusionRects = listOf(Rect(0, 0, v.width, v.height))
                } else {
                    v.systemGestureExclusionRects = emptyList()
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

    // region 4. Real App Launch (Freeform Safe — never leaves active game blindly) & Device Status Floating Mini-Window
    private fun launchAppFreeformOrPopup(app: ManagedAppInfo) {
        val outcome = engine.launchMiniAppFromOverlay(app.packageName)
        if (outcome == SystemTelemetryEngine.MiniLaunchOutcome.LAUNCHED_SYSTEM_FREEFORM) {
            pendingPopupAppFlow.value = null
            showTransientNote("تم فتح ${app.appName} بنافذة منبثقة مصغرة")
            return
        }
        // OS blocked Freeform (Built-In ADB/Root/Freeform needed): keep user inside their game
        // and show the inline Split-Screen / Enable Freeform / Direct card instead of leaving the game.
        pendingPopupAppFlow.value = app
        showTransientNote("فعّل المحرك اللاسلكي المدمج أو Freeform لفتح ${app.appName} بنافذة مصغرة")
    }

    private fun openDeviceStatusMiniPopup() {
        serviceScope.launch(Dispatchers.IO) {
            telemetryFlow.value = engine.readTelemetrySnapshot()
            engine.privilegeBridge.refreshStatus()
        }
        miniPopupStateFlow.value = miniPopupStateFlow.value.copy(
            isOpen = true,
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
            x = 36
            y = 170
        }
        miniPopupLayoutParams = params

        val view = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                val popup by miniPopupStateFlow.collectAsStateWithLifecycle()
                val telemetry by telemetryFlow.collectAsStateWithLifecycle()
                val fpsStats by fpsTracker.stats.collectAsStateWithLifecycle()
                val gameModeCfg by gameModeConfigFlow.collectAsStateWithLifecycle()
                val graphicsCfg by graphicsConfigFlow.collectAsStateWithLifecycle()
                val antiLagCfg by antiLagConfigFlow.collectAsStateWithLifecycle()
                val privStatus by privilegeStatusFlow.collectAsStateWithLifecycle()
                val themeMode by themeModeFlow.collectAsStateWithLifecycle()
                val glassConfig by glassConfigFlow.collectAsStateWithLifecycle()
                val lang by appLanguageFlow.collectAsStateWithLifecycle()

                CompositionLocalProvider(
                    LocalLayoutDirection provides getLayoutDirectionForLanguage(lang),
                    LocalAppLanguage provides AppLanguage.fromString(lang)
                ) {
                    SystemPulseTheme(themeMode = themeMode, glassConfig = glassConfig) {
                        FloatingMiniPopupWindowContent(
                            telemetry = telemetry,
                            fpsStats = fpsStats,
                            gameModeConfig = gameModeCfg,
                            graphicsConfig = graphicsCfg,
                            antiLagConfig = antiLagCfg,
                            privilegeStatus = privStatus,
                            isMinimized = popup.isMinimized,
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
                                    widthDp = (cur.widthDp + (dx / density)).coerceIn(270f, 400f),
                                    heightDp = (cur.heightDp + (dy / density)).coerceIn(330f, 520f)
                                )
                            },
                            onCleanRam = { runMiniRamClean() },
                            onQuickCool = { runMiniThermalCool() },
                            onSelectGameProfile = { profile -> switchModeFromPopup(profile) },
                            onToggleMinimize = {
                                val cur = miniPopupStateFlow.value
                                miniPopupStateFlow.value = cur.copy(isMinimized = !cur.isMinimized)
                            },
                            onClosePopup = {
                                miniPopupStateFlow.value = miniPopupStateFlow.value.copy(isOpen = false)
                            },
                            onLaunchSplitQuick = { triggerQuickSplitCurrentApp() },
                            onQuickDownloadClipboard = { triggerQuickDownloadClipboard() }
                        )
                    }
                }
            }
        }

        miniPopupView = view
        runCatching { windowManager.addView(view, params) }
    }

    private fun detachMiniPopup() {
        miniPopupView?.let { v -> runCatching { windowManager.removeView(v) } }
        miniPopupView = null
        miniPopupLifecycleOwner?.onDestroy()
        miniPopupLifecycleOwner = null
        miniPopupLayoutParams = null
    }
    // endregion

    // region 5. Floating Quick-Pair ADB Bar (stays above Developer Options)
    private fun ensureAdbQuickPairAttached() {
        engine.builtInAdb.startAutoClipboardMonitor()
        if (adbQuickPairView != null) {
            engine.builtInAdb.forceRescanDiscovery()
            return
        }
        engine.builtInAdb.acquireDiscovery()
        val owner = OverlayLifecycleOwner().also { it.onCreate() }
        adbQuickPairLifecycleOwner = owner

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = 72
        }
        adbQuickPairLayoutParams = params

        val view = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                val adbState by builtInAdbStateFlow.collectAsStateWithLifecycle()
                val themeMode by themeModeFlow.collectAsStateWithLifecycle()
                val glassConfig by glassConfigFlow.collectAsStateWithLifecycle()
                val lang by appLanguageFlow.collectAsStateWithLifecycle()
                CompositionLocalProvider(
                    LocalLayoutDirection provides getLayoutDirectionForLanguage(lang),
                    LocalAppLanguage provides AppLanguage.fromString(lang)
                ) {
                    SystemPulseTheme(themeMode = themeMode, glassConfig = glassConfig) {
                        FloatingAdbQuickPairOverlay(
                            adbState = adbState,
                            onDragDelta = { dx, dy ->
                                adbQuickPairLayoutParams?.let { lp ->
                                    lp.x = lp.x + dx.roundToInt()
                                    lp.y = (lp.y + dy.roundToInt()).coerceAtLeast(16)
                                    runCatching { windowManager.updateViewLayout(this, lp) }
                                }
                            },
                            onReadClipboard = { readClipboardText() },
                            onRescan = { engine.builtInAdb.forceRescanDiscovery() },
                            onOpenDevOptions = {
                                runCatching {
                                    startActivity(
                                        Intent(android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                }
                            },
                            onSubmitPair = { pin, port ->
                                serviceScope.launch {
                                    val result = engine.builtInAdb.attemptPairAndConnect(
                                        pairingCode = pin,
                                        manualPort = port,
                                        privilegeBridge = engine.privilegeBridge
                                    )
                                    if (result.isConnected) {
                                        engine.privilegeBridge.refreshStatus()
                                        showTransientNote("تم الاقتران وتشغيل المحرك بنجاح!")
                                        delay(1300L)
                                        detachAdbQuickPair()
                                    }
                                }
                            },
                            onClose = { detachAdbQuickPair() }
                        )
                    }
                }
            }
        }

        adbQuickPairView = view
        runCatching { windowManager.addView(view, params) }
    }

    private fun detachAdbQuickPair() {
        val hadView = adbQuickPairView != null
        adbQuickPairView?.let { v -> runCatching { windowManager.removeView(v) } }
        adbQuickPairView = null
        adbQuickPairLifecycleOwner?.onDestroy()
        adbQuickPairLifecycleOwner = null
        adbQuickPairLayoutParams = null
        if (hadView) {
            engine.builtInAdb.releaseDiscovery()
        }
    }

    private fun ensureMediaCatcherAttached() {
        if (mediaCatcherView != null) return
        val owner = OverlayLifecycleOwner().also { it.onCreate() }
        mediaCatcherLifecycleOwner = owner

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER_VERTICAL or Gravity.END
            x = 12
            y = -80
        }
        mediaCatcherLayoutParams = params

        val view = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                val statusHint by catcherStatusFlow.collectAsStateWithLifecycle()
                val themeMode by themeModeFlow.collectAsStateWithLifecycle()
                val glassConfig by glassConfigFlow.collectAsStateWithLifecycle()
                val lang by appLanguageFlow.collectAsStateWithLifecycle()
                CompositionLocalProvider(
                    LocalLayoutDirection provides getLayoutDirectionForLanguage(lang),
                    LocalAppLanguage provides AppLanguage.fromString(lang)
                ) {
                    SystemPulseTheme(themeMode = themeMode, glassConfig = glassConfig) {
                        FloatingMediaCatcherOverlay(
                            statusHint = statusHint,
                            onDragDelta = { dx, dy ->
                                mediaCatcherLayoutParams?.let { lp ->
                                    lp.x = (lp.x - dx.roundToInt()).coerceAtLeast(0)
                                    lp.y = lp.y + dy.roundToInt()
                                    runCatching { windowManager.updateViewLayout(this, lp) }
                                }
                            },
                            onCatchClipboardUrl = {
                                val raw = readClipboardText().orEmpty()
                                val url = MultiConnectionDownloadEngine.normalizeDownloadUrl(raw)
                                if (url != null) {
                                    downloadEngine.recordCapturedLink(url)
                                    val started = downloadEngine.startDownload(url, requestedConnections = 32)
                                    catcherStatusFlow.value = if (started != null) {
                                        "بدأ تنزيل: ${started.fileName}"
                                    } else {
                                        "تعذر بدء الرابط المنسوخ"
                                    }
                                } else {
                                    catcherStatusFlow.value = "انسخ أي رابط فيديو/صورة/APK أولاً"
                                }
                            },
                            onOpenDownloads = {
                                val openIntent = Intent(this@FloatingGameHudService, MainActivity::class.java).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                    putExtra("open_tab", "DOWNLOADS")
                                }
                                runCatching { startActivity(openIntent) }
                            },
                            onClose = { detachMediaCatcher() }
                        )
                    }
                }
            }
        }
        mediaCatcherView = view
        runCatching { windowManager.addView(view, params) }
    }

    private fun detachMediaCatcher() {
        mediaCatcherView?.let { v -> runCatching { windowManager.removeView(v) } }
        mediaCatcherView = null
        mediaCatcherLifecycleOwner?.onDestroy()
        mediaCatcherLifecycleOwner = null
        mediaCatcherLayoutParams = null
        catcherStatusFlow.value = null
    }

    private fun readClipboardText(): String? {
        return runCatching {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString()
        }.getOrNull()
    }

    private fun hasClipboardDownloadUrl(): Boolean {
        val text = readClipboardText() ?: return false
        return MultiConnectionDownloadEngine.normalizeDownloadUrl(text) != null
    }

    private fun triggerQuickDownloadClipboard() {
        val clip = readClipboardText()
        val url = clip?.let { MultiConnectionDownloadEngine.normalizeDownloadUrl(it) }
        if (url != null) {
            val task = downloadEngine.startDownload(rawUrl = url, requestedConnections = 64)
            if (task != null) {
                showTransientNote("بدأ تنزيل IDM (64 اتصال): ${task.fileName}")
                return
            }
        }
        val openDownloads = Intent(this, MainActivity::class.java).apply {
            action = Intent.ACTION_SEND
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, clip.orEmpty())
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        runCatching { startActivity(openDownloads) }
        showTransientNote("افتح محرك IDM لإدخال الرابط أو التقاط الفيديو")
    }

    private fun triggerQuickSplitCurrentApp() {
        val candidate = quickAppsFlow.value.firstOrNull { it.packageName != lastDetectedForegroundPkg }
            ?: allAppsFlow.value.firstOrNull { !it.isSystemApp && it.packageName != packageName && it.packageName != lastDetectedForegroundPkg }
        when (engine.triggerSystemSplitOrFreeform(candidate?.packageName, isHostInMultiWindow = false)) {
            SystemTelemetryEngine.SplitLaunchOutcome.SYSTEM_SPLIT_TRIGGERED -> {
                showTransientNote("تم تفعيل تقسيم الشاشة الحقيقي على مستوى النظام")
            }
            SystemTelemetryEngine.SplitLaunchOutcome.LAUNCHED_ADJACENT_IN_SPLIT -> {
                showTransientNote("تم فتح التطبيق بجانب النافذة الحالية")
            }
            SystemTelemetryEngine.SplitLaunchOutcome.LAUNCHED_FREEFORM_POPUP -> {
                showTransientNote("تم فتح التطبيق كنافذة حرة منبثقة صغيرة")
            }
            SystemTelemetryEngine.SplitLaunchOutcome.NEEDS_FREEFORM_OR_DUAL_PANE -> {
                val devIntent = Intent(android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { startActivity(devIntent) }
                showTransientNote("فعّل «تفعيل النوافذ الحرة» و«فرض تغيير الحجم» بأسفل خيارات المطور لتقسيم النظام")
            }
        }
    }
    // endregion

    private fun currentSafeProtected(): Set<String> {
        val fg = lastDetectedForegroundPkg
        return if (!fg.isNullOrBlank()) protectedPackagesFlow.value + fg else protectedPackagesFlow.value
    }

    private fun switchModeFromPopup(profile: GameModeProfile) {
        serviceScope.launch {
            prefs.setGameProfile(profile)
            prefs.setGameModeActive(true)
            withContext(Dispatchers.IO) {
                if (profile == GameModeProfile.PERFORMANCE) {
                    engine.runSmartBoost(
                        apps = allAppsFlow.value,
                        protectedSet = currentSafeProtected(),
                        restrictedSet = restrictedPackagesFlow.value,
                        clearOwnCache = true,
                        activeForegroundPackage = lastDetectedForegroundPkg
                    )
                }
                telemetryFlow.value = engine.readTelemetrySnapshot()
            }
            val name = when (profile) {
                GameModeProfile.ECO_GAMING -> "اقتصادي / موفر"
                GameModeProfile.BALANCED -> "متوازن"
                GameModeProfile.PERFORMANCE -> "أداء فائق"
            }
            showTransientNote("تم التبديل لوضع: $name")
        }
    }

    private fun runMiniRamClean() {
        serviceScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                engine.runSmartBoost(
                    apps = allAppsFlow.value,
                    protectedSet = currentSafeProtected(),
                    restrictedSet = restrictedPackagesFlow.value,
                    clearOwnCache = true,
                    activeForegroundPackage = lastDetectedForegroundPkg
                )
            }
            telemetryFlow.value = withContext(Dispatchers.IO) { engine.readTelemetrySnapshot() }
            val freed = formatBytes(outcome.freedRamBytes + outcome.clearedCacheBytes)
            showTransientNote("تم خفض الرام بمقدار $freed (${outcome.trimmedProcessCount} عملية)")
        }
    }

    private fun runMiniThermalCool() {
        serviceScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                engine.runSmartBoost(
                    apps = allAppsFlow.value,
                    protectedSet = currentSafeProtected(),
                    restrictedSet = restrictedPackagesFlow.value,
                    clearOwnCache = true,
                    activeForegroundPackage = lastDetectedForegroundPkg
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
                    protectedSet = currentSafeProtected(),
                    restrictedSet = restrictedPackagesFlow.value,
                    graphicsConfig = graphicsConfigFlow.value.copy(frameGenLevel = next),
                    targetGamePackage = lastDetectedForegroundPkg,
                    isGameAlreadyForeground = true,
                    allowGlobalDisplayScale = false
                )
            }
            showTransientNote("تثبيت الإطار: ${next.label}")
        }
    }

    private fun cycleUpscaler() {
        serviceScope.launch {
            // Safe overlay cycling: keep within <= 100% per-game scale so global wm size never distorts UI mid-game
            val safeEntries = listOf(
                UpscaleTechMode.OFF,
                UpscaleTechMode.FSR_QUALITY,
                UpscaleTechMode.DLSS_PERFORMANCE,
                UpscaleTechMode.ULTRA_FSR_PLUS
            )
            val currentIdx = safeEntries.indexOf(graphicsConfigFlow.value.upscaleTech)
            val next = safeEntries[(currentIdx + 1) % safeEntries.size]
            prefs.setUpscaleTech(next)
            val newScale = when (next) {
                UpscaleTechMode.OFF -> 100
                UpscaleTechMode.FSR_QUALITY -> 85
                UpscaleTechMode.DLSS_PERFORMANCE -> 75
                UpscaleTechMode.ULTRA_FSR_PLUS -> 65
                UpscaleTechMode.SUPER_RES_150, UpscaleTechMode.SUPER_RES_2X -> 100
            }
            prefs.setRenderScalePercent(newScale)
            withContext(Dispatchers.IO) {
                engine.applyProGameGraphicsProfile(
                    apps = allAppsFlow.value,
                    protectedSet = currentSafeProtected(),
                    restrictedSet = restrictedPackagesFlow.value,
                    graphicsConfig = graphicsConfigFlow.value.copy(upscaleTech = next, renderScalePercent = newScale),
                    targetGamePackage = lastDetectedForegroundPkg,
                    isGameAlreadyForeground = true,
                    allowGlobalDisplayScale = false
                )
            }
            showTransientNote("دقة اللعبة الآمنة: ${next.label}")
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
        engine.privilegeBridge.destroy()
        fpsTracker.stop()
        detachFpsHud()
        detachSideDock()
        detachEntryBanner()
        detachMiniPopup()
        detachAdbQuickPair()
        detachMediaCatcher()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val NOTIFICATION_ID = 4409
        const val ACTION_STOP_OVERLAY = "com.example.action.STOP_FLOATING_HUD"
        const val ACTION_TRIGGER_GAME_ENTRY = "com.example.action.TRIGGER_GAME_ENTRY"
        const val ACTION_UNLOCK_TOUCH_THROUGH = "com.example.action.UNLOCK_TOUCH_THROUGH"
        const val ACTION_SHOW_ADB_QUICK_PAIR = "com.example.action.SHOW_ADB_QUICK_PAIR"
        const val ACTION_SHOW_MEDIA_CATCHER = "com.example.action.SHOW_MEDIA_CATCHER"
        const val EXTRA_APP_NAME = "extra_app_name"
        const val EXTRA_PACKAGE_NAME = "extra_package_name"
        const val EXTRA_IS_GAME = "extra_is_game"

        private val TRANSIENT_SYSTEM_DIALOG_PACKAGES = setOf(
            "com.google.android.permissioncontroller",
            "com.android.permissioncontroller",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.android.intentresolver",
            "com.miui.securitycenter",
            "android"
        )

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

        fun showAdbQuickPairBar(context: Context) {
            if (!canDrawOverlays(context)) return
            val intent = Intent(context, FloatingGameHudService::class.java).apply {
                action = ACTION_SHOW_ADB_QUICK_PAIR
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun showMediaCatcherBubble(context: Context) {
            if (!canDrawOverlays(context)) return
            val intent = Intent(context, FloatingGameHudService::class.java).apply {
                action = ACTION_SHOW_MEDIA_CATCHER
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun triggerGameEntryAnimation(
            context: Context,
            appName: String,
            isGame: Boolean = true,
            packageName: String? = null
        ) {
            if (!canDrawOverlays(context)) return
            val intent = Intent(context, FloatingGameHudService::class.java).apply {
                action = ACTION_TRIGGER_GAME_ENTRY
                putExtra(EXTRA_APP_NAME, appName)
                putExtra(EXTRA_IS_GAME, isGame)
                if (!packageName.isNullOrBlank()) {
                    putExtra(EXTRA_PACKAGE_NAME, packageName)
                }
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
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
