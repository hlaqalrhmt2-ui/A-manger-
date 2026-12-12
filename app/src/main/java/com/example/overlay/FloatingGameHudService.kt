package com.example.overlay

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.data.AntiLagConfig
import com.example.data.AppPreferencesRepository
import com.example.data.FpsLiveStats
import com.example.data.FpsMeterTracker
import com.example.data.FrameGenLevel
import com.example.data.GameGraphicsConfig
import com.example.data.ManagedAppInfo
import com.example.data.SystemTelemetryEngine
import com.example.data.TelemetrySnapshot
import com.example.data.UpscaleTechMode
import com.example.thermal.ThermalNotificationHelper
import com.example.ui.components.AppIconImage
import com.example.ui.components.TaskManagerSparkline
import com.example.ui.formatBytes
import com.example.ui.formatPercent
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.MonoMetricSmall
import com.example.ui.theme.SystemPulseTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

class FloatingGameHudService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var prefs: AppPreferencesRepository
    private lateinit var engine: SystemTelemetryEngine
    private lateinit var fpsTracker: FpsMeterTracker

    private var overlayView: ComposeView? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var windowLayoutParams: WindowManager.LayoutParams? = null

    private val telemetryFlow = MutableStateFlow(TelemetrySnapshot())
    private val graphicsConfigFlow = MutableStateFlow(GameGraphicsConfig())
    private val antiLagConfigFlow = MutableStateFlow(AntiLagConfig())
    private val quickAppsFlow = MutableStateFlow<List<ManagedAppInfo>>(emptyList())
    private val allAppsFlow = MutableStateFlow<List<ManagedAppInfo>>(emptyList())
    private val themeModeFlow = MutableStateFlow("DARK")
    private val hudActionNoteFlow = MutableStateFlow<String?>(null)
    private val isExpandedFlow = MutableStateFlow(true)

    override fun onCreate() {
        super.onCreate()
        ThermalNotificationHelper.ensureChannels(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        prefs = AppPreferencesRepository(this)
        engine = SystemTelemetryEngine(this)
        fpsTracker = FpsMeterTracker(this)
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
        ensureOverlayAttached()
        fpsTracker.start()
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
            .setContentTitle("شاشة FPS ونافذة الألعاب العائمة نشطة")
            .setContentText("تعمل فوق الألعاب والتطبيقات لمراقبة الإطارات وتنظيف الرام")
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
                val isFgActive = cfg.frameGenLevel != FrameGenLevel.OFF
                fpsTracker.setFrameGenMode(isFgActive, cfg.frameGenLevel.multiplier)
                refreshQuickAppsList(allAppsFlow.value, cfg.pinnedOverlayApps)
            }
        }
        serviceScope.launch {
            prefs.antiLagConfig.collect { antiLagConfigFlow.value = it }
        }
        serviceScope.launch {
            prefs.themeMode.collect { themeModeFlow.value = it }
        }
        serviceScope.launch(Dispatchers.IO) {
            val loaded = engine.loadInstalledApps(emptySet(), emptySet(), emptySet())
            allAppsFlow.value = loaded
            refreshQuickAppsList(loaded, graphicsConfigFlow.value.pinnedOverlayApps)
        }
        serviceScope.launch(Dispatchers.IO) {
            while (isActive) {
                telemetryFlow.value = engine.readTelemetrySnapshot()
                delay(1000L)
            }
        }
    }

    private fun refreshQuickAppsList(all: List<ManagedAppInfo>, pinned: Set<String>) {
        if (all.isEmpty()) return
        val selected = if (pinned.isNotEmpty()) {
            all.filter { pinned.contains(it.packageName) }
        } else {
            // Default to popular non-game user apps (messaging/browser/utilities)
            all.filter { !it.isGame && !it.isSystemApp }.take(8)
        }
        quickAppsFlow.value = selected
    }

    private fun ensureOverlayAttached() {
        if (overlayView != null) return

        val owner = OverlayLifecycleOwner().also { it.onCreate() }
        lifecycleOwner = owner

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 140
        }
        windowLayoutParams = params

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
                val actionNote by hudActionNoteFlow.collectAsStateWithLifecycle()
                val expanded by isExpandedFlow.collectAsStateWithLifecycle()

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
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
                                windowLayoutParams?.let { lp ->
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
                            onLaunchMiniApp = { app ->
                                engine.launchMiniAppFromOverlay(app.packageName)
                                showTransientNote("فتح ${app.appName}")
                            },
                            onTogglePin = {
                                val pinned = !graphicsCfg.fpsOverlayPinned
                                serviceScope.launch {
                                    prefs.setFpsOverlayPinned(pinned)
                                }
                            },
                            onCloseOverlay = {
                                serviceScope.launch {
                                    prefs.setFpsOverlayEnabled(false)
                                    stopSelf()
                                }
                            }
                        )
                    }
                }
            }
        }

        overlayView = view
        runCatching {
            windowManager.addView(view, params)
        }.onFailure {
            stopSelf()
        }
    }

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
                    graphicsConfig = graphicsConfigFlow.value.copy(frameGenLevel = next)
                )
            }
            showTransientNote("توليد الإطارات: ${next.label}")
        }
    }

    private fun cycleUpscaler() {
        serviceScope.launch {
            val entries = UpscaleTechMode.entries
            val next = entries[(graphicsConfigFlow.value.upscaleTech.ordinal + 1) % entries.size]
            prefs.setUpscaleTech(next)
            withContext(Dispatchers.IO) {
                engine.applyProGameGraphicsProfile(
                    apps = allAppsFlow.value,
                    protectedSet = emptySet(),
                    restrictedSet = emptySet(),
                    graphicsConfig = graphicsConfigFlow.value.copy(upscaleTech = next)
                )
            }
            showTransientNote("وضع المعالجة: ${next.label}")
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
        fpsTracker.stop()
        overlayView?.let { v ->
            runCatching { windowManager.removeView(v) }
        }
        overlayView = null
        lifecycleOwner?.onDestroy()
        lifecycleOwner = null
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val NOTIFICATION_ID = 4409
        const val ACTION_STOP_OVERLAY = "com.example.action.STOP_FLOATING_HUD"

        fun canDrawOverlays(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Settings.canDrawOverlays(context)
            } else {
                true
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

@Composable
private fun FloatingHudOverlayContent(
    telemetry: TelemetrySnapshot,
    fpsStats: FpsLiveStats,
    graphicsConfig: GameGraphicsConfig,
    antiLagConfig: AntiLagConfig,
    quickApps: List<ManagedAppInfo>,
    actionNote: String?,
    isExpanded: Boolean,
    onDragDelta: (Float, Float) -> Unit,
    onToggleExpand: () -> Unit,
    onCleanRam: () -> Unit,
    onQuickCool: () -> Unit,
    onCycleFrameGen: () -> Unit,
    onCycleUpscaler: () -> Unit,
    onLaunchMiniApp: (ManagedAppInfo) -> Unit,
    onTogglePin: () -> Unit,
    onCloseOverlay: () -> Unit
) {
    val tc = LocalTelemetryColors.current
    val fpsColor = when {
        fpsStats.currentFps >= (fpsStats.targetHz * 0.85f).toInt() -> tc.ramAccent
        fpsStats.currentFps >= (fpsStats.targetHz * 0.60f).toInt() -> tc.batteryAccent
        else -> tc.dangerAccent
    }
    val gpuPercent = telemetry.gpuHistory.lastOrNull() ?: 0f

    if (!isExpanded) {
        // Compact Draggable FPS & Telemetry Pill inside Games
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            border = BorderStroke(1.2.dp, fpsColor.copy(alpha = 0.7f)),
            shadowElevation = 8.dp
        ) {
            Row(
                modifier = Modifier
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            onDragDelta(dragAmount.x, dragAmount.y)
                        }
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(fpsColor)
                )
                Text(
                    text = "${fpsStats.currentFps} FPS",
                    style = MonoMetricMedium,
                    fontWeight = FontWeight.Bold,
                    color = fpsColor
                )
                Text(
                    text = "CPU ${telemetry.cpuUsagePercent.roundToInt()}% • ${telemetry.cpuTempCelsius.roundToInt()}°",
                    style = MonoMetricSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = tc.cpuAccent.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "${graphicsConfig.frameGenLevel.badge} • ${graphicsConfig.upscaleTech.badge}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tc.cpuAccent,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                IconButton(
                    onClick = onCleanRam,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CleaningServices,
                        contentDescription = "تنظيف الرام",
                        tint = tc.ramAccent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(
                    onClick = onToggleExpand,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = "توسيع النافذة العائمة",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    } else {
        // Full Floating Game Dock + Live FPS Analyzer + Mini RAM Cleaner + App Switcher
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            border = BorderStroke(1.2.dp, tc.cpuAccent.copy(alpha = 0.55f)),
            shadowElevation = 12.dp,
            modifier = Modifier.widthIn(min = 290.dp, max = 330.dp)
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(fpsColor.copy(alpha = 0.09f), Color.Transparent)
                        )
                    )
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Draggable Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                onDragDelta(dragAmount.x, dragAmount.y)
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DragIndicator,
                            contentDescription = "سحب النافذة",
                            tint = tc.mutedText,
                            modifier = Modifier.size(18.dp)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Speed,
                            contentDescription = null,
                            tint = fpsColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "تحليل الألعاب و FPS",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(onClick = onTogglePin, modifier = Modifier.size(30.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = "تثبيت النافذة",
                                tint = if (graphicsConfig.fpsOverlayPinned) tc.ramAccent else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(onClick = onToggleExpand, modifier = Modifier.size(30.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "تصغير للشريط",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = onCloseOverlay, modifier = Modifier.size(30.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "إغلاق الشاشة العائمة",
                                tint = tc.dangerAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Live FPS Meter & Frame Pacing Sparkline
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, tc.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${fpsStats.currentFps}",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = fpsColor
                                )
                                Text(
                                    text = "FPS / ${fpsStats.targetHz}Hz",
                                    style = MonoMetricSmall,
                                    color = tc.mutedText,
                                    modifier = Modifier.padding(bottom = 3.dp)
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = String.format("%.1f ms", fpsStats.frameTimeMs),
                                    style = MonoMetricSmall,
                                    color = tc.cpuAccent
                                )
                                Text(
                                    text = "1% Low: ${fpsStats.onePercentLowFps} • ثبات ${fpsStats.stabilityPercent}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tc.mutedText
                                )
                            }
                        }

                        TaskManagerSparkline(
                            points = fpsStats.fpsHistory,
                            accentColor = fpsColor,
                            maxValue = fpsStats.targetHz.toFloat().coerceAtLeast(60f),
                            showGrid = true,
                            showPeakGuide = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                        )
                    }
                }

                // Hardware Stats Row (CPU / GPU / RAM / Temp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HudMiniStat("CPU", formatPercent(telemetry.cpuUsagePercent), tc.cpuAccent, Modifier.weight(1f))
                    HudMiniStat("GPU", formatPercent(gpuPercent), tc.storageAccent, Modifier.weight(1f))
                    HudMiniStat("RAM حر", formatBytes(telemetry.ramAvailableBytes), tc.ramAccent, Modifier.weight(1f))
                    HudMiniStat("حرارة", "${telemetry.cpuTempCelsius.roundToInt()}°C", tc.batteryAccent, Modifier.weight(1f))
                }

                // Active Modes & DLSS/FSR/FrameGen Quick Switchers
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = onCycleFrameGen,
                        shape = RoundedCornerShape(10.dp),
                        color = tc.ramAccent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, tc.ramAccent.copy(alpha = 0.45f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                            Text("Frame Gen", style = MaterialTheme.typography.labelSmall, color = tc.mutedText)
                            Text(graphicsConfig.frameGenLevel.badge, style = MonoMetricSmall, color = tc.ramAccent)
                        }
                    }

                    Surface(
                        onClick = onCycleUpscaler,
                        shape = RoundedCornerShape(10.dp),
                        color = tc.cpuAccent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, tc.cpuAccent.copy(alpha = 0.45f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                            Text("DLSS / FSR", style = MaterialTheme.typography.labelSmall, color = tc.mutedText)
                            Text(graphicsConfig.upscaleTech.badge, style = MonoMetricSmall, color = tc.cpuAccent)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = tc.batteryAccent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, tc.batteryAccent.copy(alpha = 0.4f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                            Text("Anti-Lag", style = MaterialTheme.typography.labelSmall, color = tc.mutedText)
                            Text(
                                text = if (antiLagConfig.persistentBackground) "مستمر" else "نشط",
                                style = MonoMetricSmall,
                                color = tc.batteryAccent
                            )
                        }
                    }
                }

                // Mini Action Row: RAM Cleaner & Instant Thermal Cool
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = onCleanRam,
                        shape = RoundedCornerShape(10.dp),
                        color = tc.ramAccent,
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CleaningServices,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "تنظيف الرام",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }

                    Surface(
                        onClick = onQuickCool,
                        shape = RoundedCornerShape(10.dp),
                        color = tc.cpuAccent.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, tc.cpuAccent.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AcUnit,
                                contentDescription = null,
                                tint = tc.cpuAccent,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "تبريد وتقليص",
                                style = MaterialTheme.typography.labelMedium,
                                color = tc.cpuAccent
                            )
                        }
                    }
                }

                if (!actionNote.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = tc.ramAccent.copy(alpha = 0.18f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Bolt, contentDescription = null, tint = tc.ramAccent, modifier = Modifier.size(14.dp))
                            Text(
                                text = actionNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = tc.ramAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Mini In-Game App Launcher Row
                if (quickApps.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "تشغيل تطبيقات أثناء اللعب:",
                            style = MaterialTheme.typography.labelSmall,
                            color = tc.mutedText
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            quickApps.forEach { app ->
                                Surface(
                                    onClick = { onLaunchMiniApp(app) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.width(56.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 5.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        AppIconImage(drawable = app.icon, contentDescription = app.appName, size = 28.dp)
                                        Text(
                                            text = app.appName,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HudMiniStat(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = LocalTelemetryColors.current.mutedText, maxLines = 1)
            Text(
                text = value,
                style = MonoMetricSmall,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
