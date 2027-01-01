package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Splitscreen
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.MainTab
import com.example.ui.screens.AppSplashScreen
import com.example.ui.screens.BatteryMonitorScreen
import com.example.ui.screens.CleanerScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.OsMultiWindowHubScreen
import com.example.ui.screens.FirstTimeSetupWizardScreen
import com.example.ui.screens.GamesScreen
import com.example.ui.screens.PerformanceScreen
import com.example.ui.screens.TaskManagerScreen
import com.example.ui.screens.ThemeStudioScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.components.AppUpdateDialog
import com.example.ui.localization.AppLanguage
import com.example.ui.localization.LanguagePickerDialog
import com.example.ui.localization.LocalAppLanguage
import com.example.ui.localization.appText
import com.example.ui.localization.getLayoutDirectionForLanguage
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.LocalThemeVisualConfig
import com.example.ui.theme.SystemPulseTheme
import com.example.ui.theme.glassSurface
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    companion object {
        @Volatile
        private var splashShownOnce: Boolean = false
    }

    private val incomingSharedTextFlow = MutableStateFlow<String?>(null)

    private fun extractSharedTextFromIntent(intent: Intent?) {
        if (intent == null) return
        val shared = when (intent.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_VIEW -> intent.dataString
            else -> null
        }
        if (!shared.isNullOrBlank()) {
            incomingSharedTextFlow.value = shared
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractSharedTextFromIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        extractSharedTextFromIntent(intent)
        setContent {
            val viewModel: MainViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val fpsStats by viewModel.fpsStats.collectAsStateWithLifecycle()
            val gameModeConfig by viewModel.gameModeConfig.collectAsStateWithLifecycle()
            val gameGraphicsConfig by viewModel.gameGraphicsConfig.collectAsStateWithLifecycle()
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            val liteAnimations by viewModel.liteAnimations.collectAsStateWithLifecycle()
            val thermalAlertConfig by viewModel.thermalAlertConfig.collectAsStateWithLifecycle()
            val antiLagConfig by viewModel.antiLagConfig.collectAsStateWithLifecycle()
            val appLanguage by viewModel.appLanguage.collectAsStateWithLifecycle()
            val showUpdateDialog by viewModel.showUpdateDialog.collectAsStateWithLifecycle()
            val savedGithubRepo by viewModel.githubRepoSlug.collectAsStateWithLifecycle()
            val setupCompleted by viewModel.setupCompleted.collectAsStateWithLifecycle()
            val downloadTasks by viewModel.downloadTasks.collectAsStateWithLifecycle()
            val downloadSpeedLimitMb by viewModel.downloadSpeedLimitMb.collectAsStateWithLifecycle()
            val capturedLinksHistory by viewModel.capturedLinksHistory.collectAsStateWithLifecycle()
            val themeOverrides by viewModel.themeOverrides.collectAsStateWithLifecycle()
            val glassmorphismConfig by viewModel.glassmorphismConfig.collectAsStateWithLifecycle()
            val launcherStyle by viewModel.launcherStyle.collectAsStateWithLifecycle()
            val pendingIntentText by incomingSharedTextFlow.collectAsStateWithLifecycle()
            var showSplitDisclosure by remember { mutableStateOf(false) }

            LaunchedEffect(pendingIntentText) {
                val txt = pendingIntentText
                if (!txt.isNullOrBlank()) {
                    viewModel.handleIncomingSharedText(txt)
                    incomingSharedTextFlow.value = null
                }
            }

            LaunchedEffect(intent?.getStringExtra("open_tab")) {
                when (intent?.getStringExtra("open_tab")) {
                    "DOWNLOADS" -> viewModel.selectTab(MainTab.DOWNLOADS)
                    "THEMES" -> viewModel.selectTab(MainTab.THEMES)
                    "SPLIT_SCREEN" -> viewModel.selectTab(MainTab.SPLIT_SCREEN)
                }
            }

            // Refresh permissions & apps whenever returning from Android System Settings
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        viewModel.refreshPermissionsAndApps()
                        viewModel.refreshNotificationPermissionState()
                        viewModel.refreshOverlayPermissionState()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            val bestRefreshModeId = remember {
                com.example.data.FpsMeterTracker(this@MainActivity).readBestDisplayModeId()
            }

            val notifPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) {
                viewModel.refreshNotificationPermissionState()
            }

            // Apply Game Mode, Charge Booster, and real Max Display Refresh Rate / 240Hz Overdrive optimizations
            LaunchedEffect(
                gameModeConfig.isActive,
                gameModeConfig.keepScreenOn,
                gameModeConfig.boostBrightness,
                gameGraphicsConfig.motionTraceBoostEnabled,
                fpsStats.maxSupportedHz,
                uiState.displayTuningState.currentMaxHzLimit,
                uiState.batteryChargerState.chargeBoosterActive,
                uiState.batteryChargerState.isCharging
            ) {
                if (gameModeConfig.isActive && gameModeConfig.keepScreenOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                val lp = window.attributes
                lp.screenBrightness = when {
                    gameModeConfig.isActive && gameModeConfig.boostBrightness -> 0.92f
                    !gameModeConfig.isActive &&
                        uiState.batteryChargerState.chargeBoosterActive &&
                        uiState.batteryChargerState.isCharging -> 0.25f
                    else -> WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                }
                val overdriveTarget = uiState.displayTuningState.currentMaxHzLimit
                val wantMaxRefresh = gameGraphicsConfig.motionTraceBoostEnabled || overdriveTarget >= 90
                val effectiveHz = maxOf(
                    if (gameGraphicsConfig.motionTraceBoostEnabled) fpsStats.maxSupportedHz else 0,
                    overdriveTarget
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && bestRefreshModeId != null) {
                    lp.preferredDisplayModeId = if (wantMaxRefresh) bestRefreshModeId else 0
                }
                lp.preferredRefreshRate = if (effectiveHz >= 60) {
                    effectiveHz.toFloat()
                } else {
                    0f
                }
                window.attributes = lp
            }

            val activeLayoutDirection = getLayoutDirectionForLanguage(appLanguage)
            val currentLangEnum = AppLanguage.fromString(appLanguage)
            var showSplash by rememberSaveable {
                mutableStateOf(!splashShownOnce && savedInstanceState == null)
            }

            // Dynamic layout direction flipping cleanly between RTL and LTR across 16 languages
            CompositionLocalProvider(
                LocalLayoutDirection provides activeLayoutDirection,
                LocalAppLanguage provides currentLangEnum
            ) {
                SystemPulseTheme(
                    themeMode = themeMode,
                    themeOverrides = themeOverrides,
                    glassConfig = glassmorphismConfig
                ) {
                    val tc = LocalTelemetryColors.current
                    val effectiveLiteAnimations = liteAnimations || uiState.telemetry.isLowRamDevice
                    val requestNotifAction = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            viewModel.refreshNotificationPermissionState()
                        }
                    }

                    if (showSplash) {
                        AppSplashScreen(
                            statusLabel = appText(
                                "جاري تهيئة محرك النظام...",
                                "Initializing system telemetry & IDM engine..."
                            ),
                            onSplashFinished = {
                                splashShownOnce = true
                                showSplash = false
                            }
                        )
                    } else if (setupCompleted == false || uiState.showSetupWizardManually) {
                        FirstTimeSetupWizardScreen(
                            currentLanguage = currentLangEnum,
                            themeMode = themeMode,
                            liteAnimations = liteAnimations,
                            hasOverlayPermission = uiState.hasOverlayPermission,
                            hasUsagePermission = uiState.hasUsageAccess,
                            hasNotificationPermission = uiState.hasNotificationPermission,
                            onSelectLanguage = { viewModel.setAppLanguage(it.code) },
                            onSelectThemeMode = { viewModel.setThemeMode(it) },
                            onToggleLiteAnimations = { viewModel.setLiteAnimations(it) },
                            onRequestOverlayPermission = { viewModel.openOverlayPermissionSettings() },
                            onRequestUsagePermission = { viewModel.openUsageAccessSettings() },
                            onRequestNotificationPermission = requestNotifAction,
                            onFinishSetup = { viewModel.completeSetupWizard() }
                        )
                    } else {
                        SystemPulseAppShell(
                            viewModel = viewModel,
                            uiState = uiState,
                            fpsStats = fpsStats,
                            gameModeConfig = gameModeConfig,
                            gameGraphicsConfig = gameGraphicsConfig,
                            thermalConfig = thermalAlertConfig,
                            antiLagConfig = antiLagConfig,
                            currentLanguage = currentLangEnum,
                            downloadTasks = downloadTasks,
                            downloadSpeedLimitMb = downloadSpeedLimitMb,
                            capturedLinksHistory = capturedLinksHistory,
                            themeOverrides = themeOverrides,
                            glassmorphismConfig = glassmorphismConfig,
                            launcherStyle = launcherStyle,
                            onShowSplitDisclosure = { showSplitDisclosure = true },
                            themeMode = themeMode,
                            liteAnimations = effectiveLiteAnimations,
                            onRequestNotifications = requestNotifAction
                        )
                        AppUpdateDialog(
                            isOpen = showUpdateDialog,
                            savedRepoSlug = savedGithubRepo,
                            onSaveRepoSlug = { viewModel.saveGithubRepoSlug(it) },
                            onDismiss = { viewModel.dismissUpdateDialog() },
                            tc = tc
                        )
                        com.example.ui.components.RestrictedSettingsGuideDialog(
                            isOpen = uiState.showRestrictedSettingsGuide,
                            isShellPrivileged = uiState.privilegeStatus.isRootGranted ||
                                uiState.privilegeStatus.isAdbEngineConnected,
                            onOpenAppInfo = { viewModel.openOwnAppInfoSettings() },
                            onOpenUsageAccessDirect = { viewModel.openUsageAccessDirect() },
                            onAutoUnlockWithBridge = { viewModel.autoUnlockRestrictedViaBridge() },
                            onDismiss = { viewModel.dismissRestrictedSettingsGuide() }
                        )
                        com.example.ui.components.SafeResolutionConfirmDialog(
                            state = uiState.safeResolutionState,
                            onConfirmKeep = { viewModel.confirmSafeDisplayResolution() },
                            onRevertNow = { viewModel.resetDisplayResolutionToNative(autoExpired = false) }
                        )
                        LanguagePickerDialog(
                            isOpen = uiState.showLanguagePicker,
                            selectedLanguage = currentLangEnum,
                            onSelectLanguage = { viewModel.setAppLanguage(it.code) },
                            onDismiss = { viewModel.dismissLanguagePicker() }
                        )
                        com.example.ui.components.SplitAccessibilityDisclosureDialog(
                            isOpen = showSplitDisclosure,
                            onConfirmOpenSettings = {
                                showSplitDisclosure = false
                                viewModel.forceEnableSplitScreenAndFreeform()
                            },
                            onDismiss = { showSplitDisclosure = false }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemPulseAppShell(
    viewModel: MainViewModel,
    uiState: com.example.viewmodel.SystemPulseUiState,
    fpsStats: com.example.data.FpsLiveStats,
    gameModeConfig: com.example.data.GameModeConfig,
    gameGraphicsConfig: com.example.data.GameGraphicsConfig,
    thermalConfig: com.example.data.ThermalAlertConfig,
    antiLagConfig: com.example.data.AntiLagConfig,
    currentLanguage: AppLanguage,
    downloadTasks: List<com.example.data.DownloadTask>,
    downloadSpeedLimitMb: Int,
    capturedLinksHistory: List<String>,
    themeOverrides: com.example.data.ThemeUserOverrides,
    glassmorphismConfig: com.example.ui.theme.GlassmorphismConfig,
    launcherStyle: com.example.launcher.LauncherStyle,
    onShowSplitDisclosure: () -> Unit,
    themeMode: String,
    liteAnimations: Boolean,
    onRequestNotifications: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val visualConfig = LocalThemeVisualConfig.current
    val shellContext = androidx.compose.ui.platform.LocalContext.current

    LaunchedEffect(uiState.statusBannerMessage) {
        val msg = uiState.statusBannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBannerMessage()
        }
    }

    // BackHandler returns to Dashboard from any secondary tab
    BackHandler(enabled = uiState.currentTab != MainTab.DASHBOARD) {
        viewModel.selectTab(MainTab.DASHBOARD)
    }

    val navItems = listOf(
        Triple(MainTab.DASHBOARD, appText("الرئيسية", "Home"), Icons.Rounded.Dashboard to Icons.Outlined.Dashboard),
        Triple(MainTab.THEMES, appText("السمات", "Themes"), Icons.Rounded.Palette to Icons.Outlined.Palette),
        Triple(MainTab.SPLIT_SCREEN, appText("تقسيم", "Split"), Icons.Rounded.Splitscreen to Icons.Outlined.Splitscreen),
        Triple(MainTab.DOWNLOADS, appText("التنزيل", "Downloads"), Icons.Rounded.Download to Icons.Outlined.Download),
        Triple(MainTab.GAMES, appText("الألعاب", "Games"), Icons.Rounded.SportsEsports to Icons.Outlined.SportsEsports),
        Triple(MainTab.PERFORMANCE, appText("الأداء", "Perf"), Icons.Rounded.Speed to Icons.Outlined.Speed),
        Triple(MainTab.BATTERY, appText("البطارية", "Battery"), Icons.Rounded.BatteryChargingFull to Icons.Outlined.BatteryChargingFull),
        Triple(MainTab.TASK_MANAGER, appText("المهام", "Tasks"), Icons.Rounded.Dns to Icons.Outlined.Dns),
        Triple(MainTab.TOOLS, appText("الأدوات", "Tools"), Icons.Rounded.Tune to Icons.Outlined.Tune),
        Triple(MainTab.CLEANER, appText("التنظيف", "Clean"), Icons.Rounded.CleaningServices to Icons.Outlined.CleaningServices)
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp
        val useScrollableNav = true

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!isWideScreen) {
                    val tc = LocalTelemetryColors.current
                    val barShape = when (visualConfig.navStyle) {
                        com.example.data.AppNavStyle.IOS_GLASS_PILL -> RoundedCornerShape(36.dp)
                        com.example.data.AppNavStyle.FLOATING_DOCK -> RoundedCornerShape(18.dp)
                        com.example.data.AppNavStyle.MATERIAL_CAPSULE -> RoundedCornerShape(28.dp)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(
                                horizontal = if (visualConfig.navStyle == com.example.data.AppNavStyle.IOS_GLASS_PILL) 18.dp else 10.dp,
                                vertical = 8.dp
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                    val glassCfg = com.example.ui.theme.LocalGlassmorphismConfig.current
                    Surface(
                        shape = barShape,
                        color = if (glassCfg.enabled) Color.Transparent else MaterialTheme.colorScheme.surface.copy(alpha = visualConfig.glassAlpha),
                        border = if (glassCfg.enabled) null else BorderStroke(1.2.dp, tc.cardBorder),
                        shadowElevation = 14.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (glassCfg.enabled) {
                                    Modifier.glassSurface(
                                        shape = barShape,
                                        baseColor = MaterialTheme.colorScheme.surface,
                                        config = glassCfg,
                                        borderWidth = 1.2.dp,
                                        accentGlow = MaterialTheme.colorScheme.primary
                                    )
                                } else Modifier
                            )
                    ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .let { m ->
                                        if (useScrollableNav) m.horizontalScroll(rememberScrollState()) else m
                                    }
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                horizontalArrangement = if (useScrollableNav) Arrangement.spacedBy(4.dp) else Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                navItems.forEach { (tab, label, icons) ->
                                    val selected = uiState.currentTab == tab
                                    Surface(
                                        onClick = { viewModel.selectTab(tab) },
                                        shape = RoundedCornerShape(20.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                        } else {
                                            Color.Transparent
                                        },
                                        border = if (selected) {
                                            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                                        } else null,
                                        modifier = (if (useScrollableNav) Modifier.width(58.dp) else Modifier.weight(1f))
                                            .height(54.dp)
                                            .testTag("nav_${tab.name.lowercase()}")
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxSize(),
                                            verticalArrangement = Arrangement.Center,
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(
                                                imageVector = if (selected) icons.first else icons.second,
                                                contentDescription = label,
                                                tint = if (selected) MaterialTheme.colorScheme.primary else tc.mutedText,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selected) MaterialTheme.colorScheme.primary else tc.mutedText,
                                                maxLines = 1,
                                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWideScreen) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.weight(0.1f))
                        navItems.forEach { (tab, label, icons) ->
                            val selected = uiState.currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) icons.first else icons.second,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }

                // Center content cleanly on wide/tablet displays
                val contentModifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .let { base ->
                        if (isWideScreen) base.widthIn(max = 760.dp) else base
                    }

                Crossfade(
                    targetState = uiState.currentTab,
                    animationSpec = tween(durationMillis = if (liteAnimations) 0 else 220),
                    modifier = contentModifier,
                    label = "tab_crossfade"
                ) { tab ->
                    when (tab) {
                        MainTab.DASHBOARD -> DashboardScreen(
                            uiState = uiState,
                            gameModeConfig = gameModeConfig,
                            themeMode = themeMode,
                            liteAnimations = liteAnimations,
                            adbCommand = viewModel.getAdbGrantCommand(),
                            currentLanguage = currentLanguage,
                            activeDownloadsCount = downloadTasks.count {
                                it.status == com.example.data.DownloadStatus.DOWNLOADING ||
                                    it.status == com.example.data.DownloadStatus.PROBING
                            },
                            onToggleTheme = {
                                viewModel.setThemeMode(if (themeMode == "DARK") "LIGHT" else "DARK")
                            },
                            onToggleLanguage = { viewModel.toggleAppLanguage() },
                            onOpenLanguagePicker = { viewModel.openLanguagePicker() },
                            onOpenUpdateDialog = { viewModel.openUpdateDialog() },
                            onSmartBoost = { viewModel.runSmartBoost(clearCache = true) },
                            onRequestRoot = { viewModel.requestRootAccess() },
                            onForceEscalatePrivileges = { viewModel.forceEscalatePrivileges() },
                            onOpenRootManager = { viewModel.openRootManagerApp() },
                            onOpenDeveloperSettings = { viewModel.openDeveloperOptions() },
                            onOpenUsageSettings = { viewModel.openUsageAccessSettings() },
                            onOpenRestrictedAppInfo = { viewModel.openOwnAppInfoSettings() },
                            onOpenOverlaySettings = { viewModel.openOverlayPermissionSettings() },
                            onOpenDndSettings = { viewModel.openDndSettings() },
                            onOpenBatteryUnrestricted = { viewModel.openBatteryUnrestrictedSettings() },
                            onRequestNotifications = onRequestNotifications,
                            onStartBuiltInAdbDiscovery = { viewModel.startBuiltInAdbDiscovery() },
                            onStopBuiltInAdbDiscovery = { viewModel.stopBuiltInAdbDiscovery() },
                            onPairBuiltInAdb = { code, port -> viewModel.pairBuiltInAdb(code, port) },
                            onSyncClipboardPairing = { viewModel.syncAdbCodeFromClipboard() },
                            onDisconnectBuiltInAdb = { viewModel.disconnectBuiltInAdb() },
                            onToggleFastAnimations = { viewModel.toggleFastSystemAnimations() },
                            onRunThermalCooler = { viewModel.runThermalCooler() },
                            onTestNetworkLatency = { viewModel.testNetworkLatency() },
                            onCopyAdbCommand = { viewModel.copyAdbCommand() },
                            onEnableFreeform = { viewModel.enableFreeformSupport() },
                            onLaunchSplitScreen = { viewModel.openBuiltInSplitScreen() },
                            onLaunchFloatingQuickPair = { viewModel.launchFloatingAdbQuickPairOverDevOptions() },
                            onToggleGameMode = { viewModel.toggleGameModeActive() },
                            onToggleLiteAnimations = { viewModel.setLiteAnimations(it) },
                            onOpenPerformance = { component ->
                                viewModel.selectPerformanceComponent(component)
                                viewModel.selectTab(MainTab.PERFORMANCE)
                            },
                            onNavigateTab = { targetTab ->
                                viewModel.selectTab(targetTab)
                            }
                        )

                        MainTab.PERFORMANCE -> PerformanceScreen(
                            uiState = uiState,
                            thermalConfig = thermalConfig,
                            liteAnimations = liteAnimations,
                            onSelectComponent = { viewModel.selectPerformanceComponent(it) },
                            onSmartBoost = { viewModel.runSmartBoost(clearCache = true) },
                            onRunThermalCooler = { viewModel.runThermalCooler() },
                            onRunBenchmark = { viewModel.runCpuBenchmark() },
                            onOptimizeGpuGaming = { viewModel.optimizeGpuForGaming() },
                            onTestNetworkLatency = { viewModel.testNetworkLatency() },
                            onOpenCleaner = { viewModel.selectTab(MainTab.CLEANER) },
                            onOpenStorageSettings = { viewModel.openSystemStorageSettings() },
                            onOpenBatterySettings = { viewModel.openBatteryOptimizationSettings() },
                            onRequestRoot = { viewModel.requestRootAccess() },
                            onSetThermalAlertsEnabled = { viewModel.setThermalAlertsEnabled(it) },
                            onSetThermalMonitorInGames = { viewModel.setThermalMonitorDuringGames(it) },
                            onSelectThermalPreset = { viewModel.setThermalPreset(it) },
                            onChangeThermalThresholds = { cpu, bat -> viewModel.setCustomThermalThresholds(cpu, bat) },
                            onSendTestThermalAlert = { viewModel.sendTestThermalAlert() },
                            onNotificationPermissionChanged = { viewModel.refreshNotificationPermissionState() },
                            onRunWifiDiagnostics = { viewModel.runWifiDiagnostics() },
                            onFixAndBoostWifi = { viewModel.fixAndBoostWifi() },
                            onResetWifiChannels = { viewModel.resetWifiChannelsAndFlushCache() },
                            onRunSpeedTest = { viewModel.runInternetSpeedTest() },
                            onToggleWifiLowLatency = { viewModel.toggleWifiLowLatencyLock(it) },
                            onSelectWifiDns = { viewModel.selectWifiDnsPreset(it) },
                            onApplyPrivateDnsPure = { viewModel.applyPrivateDnsPure() },
                            onResetDnsToAuto = { viewModel.resetDnsToAuto() },
                            onConnectFastestDnsAuto = { viewModel.connectFastestDnsAuto() },
                            onOpenWifiPanel = { viewModel.openSystemWifiPanel() },
                            onClearThermalHistory = { viewModel.clearThermal24hHistory() },
                            onRunResidualDischarge = { viewModel.runResidualDischargeProtection() },
                            onToggleChargeBooster = { viewModel.toggleChargeBooster(it) },
                            onSelectCpuBoostProfile = { viewModel.selectCpuBoostProfile(it) },
                            onBoostCpuSpeedNow = { viewModel.boostCpuSpeedNow() }
                        )

                        MainTab.BATTERY -> {
                            if (uiState.showBatteryDiagnosisScreen) {
                                com.example.ui.screens.BatteryDiagnosisScreen(
                                    diagnosis = uiState.batteryDiagnosisState,
                                    liteAnimations = liteAnimations,
                                    onRunLiveDiagnosis = { viewModel.runLiveBatteryDiagnosis() },
                                    onBack = { viewModel.closeBatteryDiagnosisScreen() }
                                )
                            } else {
                                BatteryMonitorScreen(
                                    uiState = uiState,
                                    liteAnimations = liteAnimations,
                                    onRunThermalCooler = { viewModel.runThermalCooler() },
                                    onRunResidualDischarge = { viewModel.runResidualDischargeProtection() },
                                    onToggleChargeBooster = { viewModel.toggleChargeBooster(it) },
                                    onOpenBatterySettings = { viewModel.openBatteryOptimizationSettings() },
                                    onOpenBatteryDiagnosis = { viewModel.openBatteryDiagnosisScreen() },
                                    onRecordHeatmapNow = { viewModel.recordBatteryHeatmapSampleNow() },
                                    onClearHeatmapHistory = { viewModel.clearBatteryHeatmapHistory() }
                                )
                            }
                        }

                        MainTab.TASK_MANAGER -> TaskManagerScreen(
                            uiState = uiState,
                            onOpenPerformance = { component ->
                                viewModel.selectPerformanceComponent(component)
                                viewModel.selectTab(MainTab.PERFORMANCE)
                            },
                            onSelectFilter = { viewModel.selectProcessFilter(it) },
                            onSearchChange = { viewModel.updateSearchQuery(it) },
                            onRefreshApps = {
                                viewModel.refreshPermissionsAndApps()
                                viewModel.refreshRootProcesses()
                            },
                            onOpenUsageSettings = { viewModel.openUsageAccessSettings() },
                            onEndUnprotectedTasks = { viewModel.runSmartBoost(clearCache = true) },
                            onSelectApp = { viewModel.openAppDetailsSheet(it) },
                            onTrimSingleApp = { viewModel.trimSingleApp(it.packageName, it.appName) },
                            onToggleProtected = { viewModel.toggleProtected(it) },
                            onToggleRestricted = { viewModel.toggleRestricted(it) },
                            onToggleGame = { viewModel.toggleCustomGame(it) },
                            onOpenSystemAppInfo = { viewModel.openAppSystemInfo(it) },
                            onRequestRoot = { viewModel.requestRootAccess() },
                            onKillRootPid = { pid, name -> viewModel.killRootProcess(pid, name) },
                            onRunGuidedForceStop = { viewModel.runGuidedForceStop() },
                            onToggleFrozen = { viewModel.toggleAppFrozen(it) },
                            onToggleBackgroundWakeup = { viewModel.toggleAppBackgroundWakeupRestricted(it) },
                            onShareAppApk = { viewModel.shareAppApk(it) }
                        )

                        MainTab.GAMES -> GamesScreen(
                            uiState = uiState,
                            fpsStats = fpsStats,
                            gameModeConfig = gameModeConfig,
                            graphicsConfig = gameGraphicsConfig,
                            thermalConfig = thermalConfig,
                            antiLagConfig = antiLagConfig,
                            liteAnimations = liteAnimations,
                            onToggleGameMode = { viewModel.toggleGameModeActive() },
                            onSelectProfile = { viewModel.setGameProfile(it) },
                            onUpdateGameSetting = { dnd, trim, cache, screenOn, brightness ->
                                viewModel.updateGameSetting(dnd, trim, cache, screenOn, brightness)
                            },
                            onOpenDndSettings = { viewModel.openDndSettings() },
                            onLaunchGame = { viewModel.launchGameWithBoost(it) },
                            onToggleCustomGame = { viewModel.toggleCustomGame(it) },
                            onSetFpsOverlayEnabled = { viewModel.setFpsOverlayEnabled(it) },
                            onSetFpsOverlayCompact = { viewModel.setFpsOverlayCompact(it) },
                            onSetFpsHudInGamesOnly = { viewModel.setFpsHudInGamesOnly(it) },
                            onSetAutoDetectAppsAndGames = { viewModel.setAutoDetectAppsAndGames(it) },
                            onSetShowEntryAnimations = { viewModel.setShowEntryAnimations(it) },
                            onSetShowSideMiniToolsBar = { viewModel.setShowSideMiniToolsBar(it) },
                            onChangeOverlayOpacity = { viewModel.setOverlayOpacity(it) },
                            onSelectOverlayPositionPreset = { viewModel.setOverlayPositionPreset(it) },
                            onSetOverlayTouchThrough = { viewModel.setOverlayTouchThrough(it) },
                            onOpenOverlayPermission = { viewModel.openOverlayPermissionSettings() },
                            onSelectFrameGen = { viewModel.setFrameGenLevel(it) },
                            onSelectUpscaleTech = { viewModel.setUpscaleTech(it) },
                            onChangeRenderScale = { viewModel.setRenderScalePercent(it) },
                            onChangeSharpness = { viewModel.setSharpnessPercent(it) },
                            onSetAntiFrameDrop = { viewModel.setAntiFrameDropShield(it) },
                            onSetTouchBoost = { viewModel.setTouchBoostEnabled(it) },
                            onSetMotionTraceBoost = { viewModel.setMotionTraceBoostEnabled(it) },
                            onTogglePinnedOverlayApp = { viewModel.togglePinnedOverlayApp(it) },
                            onApplyProGraphicsNow = { viewModel.applyProGraphicsProfileNow() },
                            onSetThermalAlertsEnabled = { viewModel.setThermalAlertsEnabled(it) },
                            onSetThermalMonitorInGames = { viewModel.setThermalMonitorDuringGames(it) },
                            onSelectThermalPreset = { viewModel.setThermalPreset(it) },
                            onChangeThermalThresholds = { cpu, bat -> viewModel.setCustomThermalThresholds(cpu, bat) },
                            onSendTestThermalAlert = { viewModel.sendTestThermalAlert() },
                            onRunThermalCooler = { viewModel.runThermalCooler() },
                            onNotificationPermissionChanged = { viewModel.refreshNotificationPermissionState() },
                            onSetAntiLagPersistent = { viewModel.setAntiLagPersistent(it) },
                            onSelectAntiLagMode = { viewModel.setAntiLagMode(it) },
                            onSetAntiLagPeriodicTrim = { viewModel.setAntiLagPeriodicTrim(it) },
                            onSetAntiLagRootTurbo = { viewModel.setAntiLagRootTurbo(it) },
                            onApplyAntiLagNow = { viewModel.applyAntiLagNow() },
                            onRequestRoot = { viewModel.requestRootAccess() },
                            onSetInAppMiniBrowserOpen = { viewModel.setInAppMiniBrowserOpen(it) },
                            onCleanRam = { viewModel.runSmartBoost(clearCache = true) },
                            onResetResolution = { viewModel.resetDisplayResolutionToNative() }
                        )

                        MainTab.DOWNLOADS -> DownloadsScreen(
                            tasks = downloadTasks,
                            pendingUrl = uiState.pendingDownloadUrl,
                            speedLimitMb = downloadSpeedLimitMb,
                            capturedLinksHistory = capturedLinksHistory,
                            hasOverlayPermission = uiState.hasOverlayPermission,
                            onConsumePendingUrl = { viewModel.consumePendingDownloadUrl() },
                            onStartDownload = { url, conns, customName, referer, mime ->
                                viewModel.startMultiDownload(url, conns, customName, referer, mime)
                            },
                            onStartBatchDownload = { raw, conns ->
                                viewModel.startBatchDownloads(raw, conns)
                            },
                            onSetSpeedLimitMb = { viewModel.setDownloadSpeedLimitMb(it) },
                            onLaunchFloatingCatcher = { viewModel.launchFloatingMediaCatcher() },
                            onOpenOverlaySettings = { viewModel.openOverlayPermissionSettings() },
                            onPauseDownload = { viewModel.pauseDownload(it) },
                            onResumeDownload = { viewModel.resumeDownload(it) },
                            onDeleteDownload = { viewModel.deleteDownload(it) },
                            onOpenTask = { viewModel.openDownloadedFile(it) },
                            onShareTask = { viewModel.shareDownloadedFile(it) },
                            onClearCompleted = { viewModel.clearCompletedDownloads() }
                        )

                        MainTab.THEMES -> ThemeStudioScreen(
                            themeOverrides = themeOverrides,
                            glassConfig = glassmorphismConfig,
                            launcherStyle = launcherStyle,
                            isDefaultHome = com.example.launcher.LauncherHelper.isDefaultHomeLauncher(shellContext),
                            onSelectLauncherStyle = { viewModel.setLauncherStyle(it) },
                            onSetDefaultHome = {
                                runCatching {
                                    shellContext.startActivity(com.example.launcher.LauncherHelper.buildDefaultHomePickerIntent(shellContext))
                                }
                            },
                            onPreviewLauncher = {
                                runCatching {
                                    shellContext.startActivity(Intent(shellContext, com.example.launcher.HomeLauncherActivity::class.java))
                                }
                            },
                            onGlassEnabledChange = { viewModel.setGlassmorphismEnabled(it) },
                            onGlassBlurChange = { viewModel.setGlassBlurIntensity(it) },
                            onGlassTintChange = { viewModel.setGlassTintOpacity(it) },
                            onGlassSpecularChange = { viewModel.setGlassSpecularEdge(it) },
                            onApplyTheme = { viewModel.applyThemeId(it) },
                            onResetTheme = { viewModel.resetThemeToDefault() },
                            onSelectFont = { viewModel.setThemeFontOverride(it) },
                            onSelectNavStyle = { viewModel.setThemeNavOverride(it) },
                            onSelectEmojiPack = { viewModel.setThemeEmojiOverride(it) },
                            onChangeCornerScale = { viewModel.setThemeCornerScale(it) },
                            onChangeGlassAlpha = { viewModel.setThemeGlassAlpha(it) },
                            onToggleFavorite = { viewModel.toggleFavoriteTheme(it) },
                            onExportWallpaper = { viewModel.exportThemeWallpaper(it) }
                        )

                        MainTab.SPLIT_SCREEN -> OsMultiWindowHubScreen(
                            apps = uiState.apps,
                            isShellPrivileged = uiState.privilegeStatus.isAdbEngineConnected || uiState.privilegeStatus.isRootGranted,
                            onEnableFreeformFlags = { viewModel.forceEnableSplitScreenAndFreeform() },
                            onLaunchFreeformApp = { pkg ->
                                if (!viewModel.launchAppAsOsFreeform(pkg)) {
                                    onShowSplitDisclosure()
                                }
                            },
                            onLaunchSplitAdjacent = { pkg ->
                                if (!viewModel.triggerSystemSplitFromApp(pkg)) {
                                    onShowSplitDisclosure()
                                }
                            },
                            onOpenFloatingOverlay = { viewModel.setFpsOverlayEnabled(true) }
                        )

                        MainTab.TOOLS -> ToolsScreen(
                            uiState = uiState,
                            onToggleProtected = { viewModel.toggleProtected(it) },
                            onToggleRestricted = { viewModel.toggleRestricted(it) },
                            onOpenBatterySettings = { viewModel.openBatteryOptimizationSettings() },
                            onRunBenchmark = { viewModel.runCpuBenchmark() },
                            onRunThermalCooler = { viewModel.runThermalCooler() },
                            onRunWifiDiagnostics = { viewModel.runWifiDiagnostics() },
                            onFixAndBoostWifi = { viewModel.fixAndBoostWifi() },
                            onResetWifiChannels = { viewModel.resetWifiChannelsAndFlushCache() },
                            onRunSpeedTest = { viewModel.runInternetSpeedTest() },
                            onToggleWifiLowLatency = { viewModel.toggleWifiLowLatencyLock(it) },
                            onSelectWifiDns = { viewModel.selectWifiDnsPreset(it) },
                            onApplyPrivateDnsPure = { viewModel.applyPrivateDnsPure() },
                            onResetDnsToAuto = { viewModel.resetDnsToAuto() },
                            onConnectFastestDnsAuto = { viewModel.connectFastestDnsAuto() },
                            onOpenWifiPanel = { viewModel.openSystemWifiPanel() },
                            onRunResidualDischarge = { viewModel.runResidualDischargeProtection() },
                            onToggleChargeBooster = { viewModel.toggleChargeBooster(it) },
                            onSelectCpuBoostProfile = { viewModel.selectCpuBoostProfile(it) },
                            onBoostCpuSpeedNow = { viewModel.boostCpuSpeedNow() },
                            onOpenUpdateDialog = { viewModel.openUpdateDialog() },
                            onToggleFastAnimations = { viewModel.toggleFastSystemAnimations() },
                            onRunSmartBoost = { viewModel.runSmartBoost(clearCache = true) },
                            onRunDiskBenchmark = { viewModel.runDiskSpeedBenchmark() },
                            onRunStorageTrim = { viewModel.runStorageTrim() },
                            onSelectSystemRefreshRate = { viewModel.setSystemRefreshRateHz(it) },
                            onSelectAnimationScale = { viewModel.setSystemAnimationScale(it) },
                            onLaunchDevOptionsSplitScreen = { viewModel.launchDeveloperOptionsSplitScreen() },
                            onForceEnableSplitScreen = { viewModel.forceEnableSplitScreenAndFreeform() },
                            onLaunchTwoAppsSplitScreen = { p1, p2 -> viewModel.launchTwoAppsSplitScreen(p1, p2) },
                            onOpenInAppMiniBrowser = { viewModel.setInAppMiniBrowserOpen(true) },
                            onRerunSetupWizard = { viewModel.openSetupWizardManually() }
                        )

                        MainTab.CLEANER -> CleanerScreen(
                            uiState = uiState,
                            onRunScan = { viewModel.runCleanerScan() },
                            onExecuteSelectedClean = { viewModel.executeSelectedClean() },
                            onToggleCategorySelection = { viewModel.toggleJunkCategorySelection(it) },
                            onToggleCategoryExpanded = { viewModel.toggleJunkCategoryExpanded(it) },
                            onToggleItemSelection = { viewModel.toggleJunkItemSelection(it) },
                            onApplySelectionPreset = { viewModel.applyJunkSelectionPreset(it) },
                            onRunGuidedCacheClean = { viewModel.runGuidedCacheClean() },
                            onAutoActivatePrivilegeEngine = { viewModel.forceEscalatePrivileges() },
                            onScanUserFolder = { uri -> viewModel.scanUserFolder(uri) },
                            onOpenUsageSettings = { viewModel.openUsageAccessSettings() },
                            onOpenAppSystemInfo = { viewModel.openAppSystemInfo(it) },
                            onOpenSystemStorage = { viewModel.openSystemStorageSettings() }
                        )
                    }
                }
            }
        }
    }
}
