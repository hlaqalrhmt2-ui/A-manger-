package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AntiLagConfig
import com.example.data.AntiLagMode
import com.example.data.AppFontPreset
import com.example.data.AppNavStyle
import com.example.data.AppPreferencesRepository
import com.example.data.EmojiStylePack
import com.example.data.GeneratedThemeSpec
import com.example.data.ThemeCatalogEngine
import com.example.data.ThemeUserOverrides
import com.example.data.BatteryChargerEngine
import com.example.data.BatteryChargerState
import com.example.data.BatteryDiagnosisState
import com.example.data.BatteryThermal24hStore
import com.example.data.BatteryThermalHourBucket
import com.example.data.BuiltInAdbEngine
import com.example.data.BuiltInAdbState
import com.example.data.RootReadinessReport
import com.example.data.BenchmarkResult
import com.example.data.BoostOutcome
import com.example.data.CleanScanResult
import com.example.data.CpuBoostProfile
import com.example.data.CpuSpeedBoostState
import com.example.data.DiskBenchmarkResult
import com.example.data.DnsShieldMode
import com.example.data.DnsShieldState
import com.example.data.DownloadTask
import com.example.data.ExecutionReceipt
import com.example.data.FpsLiveStats
import com.example.data.FpsMeterTracker
import com.example.data.FrameGenLevel
import com.example.data.GameGraphicsConfig
import com.example.data.GameModeConfig
import com.example.data.GameModeProfile
import com.example.data.HardwareDiagnosticItem
import com.example.data.JunkCategoryGroup
import com.example.data.JunkCategoryType
import com.example.data.MainTab
import com.example.data.ManagedAppInfo
import com.example.data.MultiConnectionDownloadEngine
import com.example.data.OptimizationLogEntry
import com.example.data.OverlayPositionPreset
import com.example.data.PerformanceComponent
import com.example.data.RootFailureReason
import com.example.data.RootProcessItem
import com.example.data.SafeResolutionState
import com.example.data.SpeedTestState
import com.example.data.SystemDisplayTuningState
import com.example.data.SystemTelemetryEngine
import com.example.data.TelemetrySnapshot
import com.example.data.Thermal24hSummary
import com.example.data.ThermalAlertConfig
import com.example.data.ThermalHistoryStore
import com.example.data.ThermalPreset
import com.example.data.ThermalSeverity
import com.example.data.UpscaleTechMode
import com.example.data.WifiDnsPreset
import com.example.data.WifiHealthState
import com.example.data.WifiOptimizerEngine
import com.example.launcher.LauncherStyle
import com.example.overlay.FloatingGameHudService
import com.example.thermal.ThermalMonitorService
import com.example.thermal.ThermalNotificationHelper
import com.example.ui.theme.GlassmorphismConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

enum class ProcessFilter {
    ALL,
    ACTIVE,
    GAMES,
    PROTECTED,
    RESTRICTED
}

data class SystemPulseUiState(
    val currentTab: MainTab = MainTab.DASHBOARD,
    val selectedPerfComponent: PerformanceComponent = PerformanceComponent.CPU,
    val processFilter: ProcessFilter = ProcessFilter.ALL,
    val searchQuery: String = "",
    val telemetry: TelemetrySnapshot = TelemetrySnapshot(),
    val apps: List<ManagedAppInfo> = emptyList(),
    val isLoadingApps: Boolean = true,
    val hasUsageAccess: Boolean = false,
    val hasDndAccess: Boolean = false,
    val cleanScan: CleanScanResult = CleanScanResult(),
    val isBoosting: Boolean = false,
    val lastBoostOutcome: BoostOutcome? = null,
    val statusBannerMessage: String? = null,
    val selectedAppForDetails: ManagedAppInfo? = null,
    val isBenchmarking: Boolean = false,
    val benchmarkResult: BenchmarkResult? = null,
    val hardwareDiagnostics: List<HardwareDiagnosticItem> = emptyList(),
    val optimizationLogs: List<OptimizationLogEntry> = emptyList(),
    val isCooling: Boolean = false,
    val isRequestingRoot: Boolean = false,
    val rootProcesses: List<RootProcessItem> = emptyList(),
    val isTestingNetwork: Boolean = false,
    val networkLatencyMs: Int? = null,
    val thermalSeverity: ThermalSeverity = ThermalSeverity.NORMAL,
    val hasNotificationPermission: Boolean = true,
    val hasOverlayPermission: Boolean = true,
    val coolingEffectTrigger: Int = 0,
    val lastExecutionReceipt: ExecutionReceipt? = null,
    val wifiState: WifiHealthState = WifiHealthState(),
    val speedTestState: SpeedTestState = SpeedTestState(),
    val batteryChargerState: BatteryChargerState = BatteryChargerState(),
    val cpuBoostState: CpuSpeedBoostState = CpuSpeedBoostState(),
    val privilegeStatus: com.example.data.PrivilegeStatusSnapshot = com.example.data.PrivilegeStatusSnapshot(),
    val isOverlayBlockedByGo: Boolean = false,
    val showInAppMiniBrowser: Boolean = false,
    val showRestrictedSettingsGuide: Boolean = false,
    val fastAnimationsActive: Boolean = false,
    val isDiskBenchmarking: Boolean = false,
    val diskBenchmarkResult: DiskBenchmarkResult? = null,
    val displayTuningState: SystemDisplayTuningState = SystemDisplayTuningState(),
    val dnsShieldState: DnsShieldState = DnsShieldState(),
    val safeResolutionState: SafeResolutionState = SafeResolutionState(),
    val isForceEscalating: Boolean = false,
    val showBatteryDiagnosisScreen: Boolean = false,
    val batteryDiagnosisState: BatteryDiagnosisState = BatteryDiagnosisState(),
    val builtInAdbState: BuiltInAdbState = BuiltInAdbState(),
    val rootReadiness: RootReadinessReport = RootReadinessReport(),
    val isTrimmingStorage: Boolean = false,
    val lastFstrimSummary: String? = null,
    val thermalHistory24h: Thermal24hSummary = Thermal24hSummary(),
    val batteryHeatmap24h: List<BatteryThermalHourBucket> = emptyList(),
    val pendingDownloadUrl: String? = null,
    val showSetupWizardManually: Boolean = false,
    val showLanguagePicker: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val engine = SystemTelemetryEngine(application)
    private val wifiEngine = WifiOptimizerEngine(application, engine.rootAccessManager, engine.privilegeBridge)
    private val batteryEngine = BatteryChargerEngine(application, engine.rootAccessManager)
    private val thermalHistoryStore = ThermalHistoryStore(application)
    private val batteryHeatmapStore = BatteryThermal24hStore(application)
    private val downloadEngine = MultiConnectionDownloadEngine(application)
    private val prefs = AppPreferencesRepository(application)
    private val fpsTracker = FpsMeterTracker(application)

    private val _uiState = MutableStateFlow(SystemPulseUiState())
    val uiState: StateFlow<SystemPulseUiState> = _uiState.asStateFlow()

    private var safeResolutionTimerJob: Job? = null

    val fpsStats: StateFlow<FpsLiveStats> = fpsTracker.stats
    val downloadTasks: StateFlow<List<DownloadTask>> = downloadEngine.tasks
    val downloadSpeedLimitMb: StateFlow<Int> = downloadEngine.speedLimitMbPerSec
    val capturedLinksHistory: StateFlow<List<String>> = downloadEngine.capturedLinksHistory
    val themeOverrides: StateFlow<ThemeUserOverrides> = prefs.themeOverrides.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = ThemeUserOverrides()
    )
    val glassmorphismConfig: StateFlow<GlassmorphismConfig> = prefs.glassmorphismConfig.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = GlassmorphismConfig()
    )
    val launcherStyle: StateFlow<LauncherStyle> = prefs.launcherStyle.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = LauncherStyle.IOS
    )
    val setupCompleted: StateFlow<Boolean?> = prefs.setupCompleted.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = null
    )

    val gameModeConfig: StateFlow<GameModeConfig> = prefs.gameModeConfig.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = GameModeConfig()
    )

    val themeMode: StateFlow<String> = prefs.themeMode.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = "DARK"
    )

    val liteAnimations: StateFlow<Boolean> = prefs.liteAnimations.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )

    val thermalAlertConfig: StateFlow<ThermalAlertConfig> = prefs.thermalAlertConfig.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ThermalAlertConfig()
    )

    val antiLagConfig: StateFlow<AntiLagConfig> = prefs.antiLagConfig.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AntiLagConfig()
    )

    val gameGraphicsConfig: StateFlow<GameGraphicsConfig> = prefs.gameGraphicsConfig.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = GameGraphicsConfig()
    )

    val appLanguage: StateFlow<String> = prefs.appLanguage.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = "ARABIC"
    )

    private val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog.asStateFlow()

    fun openUpdateDialog() {
        _showUpdateDialog.value = true
    }

    fun dismissUpdateDialog() {
        _showUpdateDialog.value = false
    }

    val githubRepoSlug: StateFlow<String> = prefs.githubRepoSlug.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ""
    )

    fun saveGithubRepoSlug(slug: String) {
        viewModelScope.launch {
            prefs.setGithubRepoSlug(slug)
        }
    }

    fun toggleAppLanguage() {
        viewModelScope.launch {
            val current = appLanguage.value
            val next = if (current.equals("ENGLISH", ignoreCase = true)) "ARABIC" else "ENGLISH"
            prefs.setAppLanguage(next)
        }
    }

    fun setAppLanguage(lang: String) {
        viewModelScope.launch {
            prefs.setAppLanguage(lang)
        }
    }

    private var latestProtected: Set<String> = emptySet()
    private var latestRestricted: Set<String> = emptySet()
    private var latestCustomGames: Set<String> = emptySet()
    private var latestThermalConfig: ThermalAlertConfig = ThermalAlertConfig()
    private var latestWifiDnsPreset: WifiDnsPreset = WifiDnsPreset.CLOUDFLARE
    private var latestChargeBoosterEnabled: Boolean = false
    private var lastInAppAlertMs: Long = 0L

    init {
        ThermalNotificationHelper.ensureChannels(application)
        engine.privilegeBridge.initialize()
        engine.builtInAdb.startAutoClipboardMonitor()
        BuiltInAdbEngine.onQuickPairSubmitted = { code, port ->
            pairBuiltInAdb(code, port)
        }
        fpsTracker.start()
        observePreferences()
        startLiveTelemetryLoop()
        refreshPermissionsAndApps()
        refreshOverlayPermissionState()
        loadDiagnostics()
        viewModelScope.launch(Dispatchers.IO) {
            if (prefs.rootWasGranted.first() && !engine.isRootGranted()) {
                val reconnected = engine.rootAccessManager.silentCheckRootGranted()
                if (reconnected) {
                    engine.privilegeBridge.refreshStatus()
                    val procs = engine.readRootProcesses()
                    _uiState.update { it.copy(rootProcesses = procs) }
                }
            }
            if (!engine.isRootGranted()) {
                engine.builtInAdb.tryAutoConnectKnownEndpoints(engine.privilegeBridge)
            }
            val tuning = engine.powerTools.readSystemDisplayTuningState()
            val readiness = engine.builtInAdb.inspectRootReadiness(engine.rootAccessManager)
            val history24h = thermalHistoryStore.readSummary()
            val heatmap24h = batteryHeatmapStore.readLast24Hours()
            val privSnap = engine.privilegeBridge.refreshStatus()
            _uiState.update {
                it.copy(
                    displayTuningState = tuning,
                    fastAnimationsActive = tuning.animationScale in 0.01f..0.75f,
                    rootReadiness = readiness,
                    thermalHistory24h = history24h,
                    batteryHeatmap24h = heatmap24h,
                    privilegeStatus = privSnap
                )
            }
        }
    }

    private fun observePreferences() {
        viewModelScope.launch {
            combine(
                prefs.protectedPackages,
                prefs.restrictedPackages,
                prefs.customGamePackages
            ) { prot, rest, games ->
                Triple(prot, rest, games)
            }.collect { (prot, rest, games) ->
                latestProtected = prot
                latestRestricted = rest
                latestCustomGames = games
                _uiState.update { state ->
                    state.copy(
                        apps = state.apps.map { app ->
                            app.copy(
                                isProtected = prot.contains(app.packageName),
                                isRestricted = rest.contains(app.packageName),
                                isGame = app.isGame || games.contains(app.packageName)
                            )
                        }
                    )
                }
            }
        }

        viewModelScope.launch {
            engine.privilegeBridge.status.collect { priv ->
                _uiState.update { it.copy(privilegeStatus = priv) }
            }
        }

        viewModelScope.launch {
            engine.builtInAdb.state.collect { adbState ->
                _uiState.update { it.copy(builtInAdbState = adbState) }
            }
        }

        viewModelScope.launch {
            combine(
                prefs.thermalAlertConfig,
                prefs.gameModeConfig,
                prefs.antiLagConfig,
                prefs.gameGraphicsConfig
            ) { thermalCfg, gameCfg, antiLagCfg, gfxCfg ->
                listOf(thermalCfg, gameCfg, antiLagCfg, gfxCfg)
            }.collect { values ->
                val thermalCfg = values[0] as ThermalAlertConfig
                val gameCfg = values[1] as GameModeConfig
                val antiLagCfg = values[2] as AntiLagConfig
                val gfxCfg = values[3] as GameGraphicsConfig
                latestThermalConfig = thermalCfg
                val shouldRunGuard =
                    (gameCfg.isActive && thermalCfg.monitorDuringGames) ||
                        antiLagCfg.persistentBackground
                ThermalMonitorService.syncServiceState(getApplication(), shouldRunGuard)
                val shouldRunHud = gfxCfg.fpsOverlayEnabled ||
                    gfxCfg.showSideMiniToolsBar ||
                    (gfxCfg.autoDetectAppsAndGames && gfxCfg.showEntryAnimations)
                FloatingGameHudService.syncOverlayState(getApplication(), shouldRunHud)
            }
        }

        viewModelScope.launch {
            combine(
                prefs.wifiLowLatencyEnabled,
                prefs.wifiDnsPreset,
                prefs.chargeBoosterEnabled,
                prefs.cpuBoostProfile
            ) { lowLatency, dnsPreset, chargeBooster, cpuProfile ->
                listOf(lowLatency, dnsPreset, chargeBooster, cpuProfile)
            }.collect { values ->
                val lowLatency = values[0] as Boolean
                val dnsPreset = values[1] as WifiDnsPreset
                val chargeBooster = values[2] as Boolean
                val cpuProfile = values[3] as CpuBoostProfile
                latestWifiDnsPreset = dnsPreset
                latestChargeBoosterEnabled = chargeBooster
                val lockHeld = withContext(Dispatchers.IO) {
                    wifiEngine.setLowLatencyWifiLock(lowLatency)
                }
                _uiState.update { state ->
                    state.copy(
                        wifiState = state.wifiState.copy(
                            lowLatencyLockActive = lockHeld,
                            selectedDnsPreset = dnsPreset
                        ),
                        batteryChargerState = state.batteryChargerState.copy(
                            chargeBoosterActive = chargeBooster
                        ),
                        cpuBoostState = state.cpuBoostState.copy(
                            profile = cpuProfile,
                            isBoostActive = cpuProfile != CpuBoostProfile.BALANCED
                        )
                    )
                }
            }
        }
    }

    private fun startLiveTelemetryLoop() {
        viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                val snapshot = engine.readTelemetrySnapshot()
                val usageGranted = engine.hasUsageStatsPermission()
                val dndGranted = engine.hasNotificationPolicyAccess()
                val notifGranted = ThermalNotificationHelper.hasNotificationPermission(getApplication())

                val cfg = latestThermalConfig
                val cpuC = snapshot.realCpuTempCelsius
                val severity = when {
                    (cpuC != null && cpuC >= cfg.cpuThresholdC) ||
                        snapshot.batteryTempCelsius >= cfg.batteryThresholdC -> ThermalSeverity.OVERHEAT
                    (cpuC != null && cpuC >= (cfg.cpuThresholdC - 6)) ||
                        snapshot.batteryTempCelsius >= (cfg.batteryThresholdC - 3) -> ThermalSeverity.WARM
                    else -> ThermalSeverity.NORMAL
                }

                if (severity == ThermalSeverity.OVERHEAT && cfg.alertsEnabled) {
                    val now = System.currentTimeMillis()
                    if (now - lastInAppAlertMs >= 120_000L) {
                        lastInAppAlertMs = now
                        ThermalNotificationHelper.postOverheatAlertNotification(
                            context = getApplication(),
                            cpuTempC = snapshot.realCpuTempCelsius,
                            batteryTempC = snapshot.batteryTempCelsius,
                            isTest = false
                        )
                    }
                }

                val wifiSnap = wifiEngine.readLiveWifiSnapshot(
                    selectedDnsPreset = latestWifiDnsPreset,
                    previous = _uiState.value.wifiState
                )
                val chargerSnap = batteryEngine.readBatteryChargerState(
                    previous = _uiState.value.batteryChargerState,
                    chargeBoosterActive = latestChargeBoosterEnabled
                )
                val updatedHistory24h = thermalHistoryStore.recordIfDue(
                    batteryTempC = snapshot.batteryTempCelsius,
                    cpuTempC = snapshot.realCpuTempCelsius,
                    osThermalStatus = snapshot.thermalLevel,
                    isThrottled = severity == ThermalSeverity.OVERHEAT || snapshot.thermalLevel >= 2
                )
                val updatedHeatmap24h = batteryHeatmapStore.recordIfDue(
                    batteryTempC = chargerSnap.tempCelsius,
                    cpuTempC = snapshot.realCpuTempCelsius,
                    batteryPct = chargerSnap.batteryPercent,
                    healthPct = chargerSnap.estimatedHealthPercent,
                    voltageMv = chargerSnap.voltageMv,
                    isCharging = chargerSnap.isCharging
                )

                _uiState.update {
                    val hasCustomPrivDns = !wifiSnap.privateDnsHost.isNullOrBlank() && wifiSnap.privateDnsHost != "تلقائي"
                    val dnsMode = when {
                        hasCustomPrivDns -> DnsShieldMode.PRIVILEGED_PRIVATE_DNS
                        it.dnsShieldState.activeMode == DnsShieldMode.SYSTEM_PRIVATE_DNS_GUIDE -> DnsShieldMode.SYSTEM_PRIVATE_DNS_GUIDE
                        else -> DnsShieldMode.OFF
                    }
                    it.copy(
                        telemetry = snapshot,
                        hasUsageAccess = usageGranted,
                        hasDndAccess = dndGranted,
                        hasNotificationPermission = notifGranted,
                        thermalSeverity = severity,
                        thermalHistory24h = updatedHistory24h ?: it.thermalHistory24h,
                        batteryHeatmap24h = updatedHeatmap24h ?: it.batteryHeatmap24h,
                        wifiState = wifiSnap,
                        dnsShieldState = it.dnsShieldState.copy(
                            isPrivateDnsApplied = hasCustomPrivDns,
                            activeMode = dnsMode,
                            selectedPreset = wifiSnap.selectedDnsPreset,
                            activeDnsIp = wifiSnap.selectedDnsPreset.ipPrimary,
                            activeDnsHostname = wifiSnap.privateDnsHost ?: wifiSnap.selectedDnsPreset.hostname
                        ),
                        batteryChargerState = chargerSnap,
                        batteryDiagnosisState = batteryEngine.buildBatteryDiagnosisSnapshot(
                            chargerState = chargerSnap,
                            telemetry = snapshot,
                            previousDiag = it.batteryDiagnosisState
                        )
                    )
                }
                delay(if (snapshot.isLowRamDevice) 2000L else 1000L)
            }
        }
    }

    private fun loadDiagnostics() {
        viewModelScope.launch(Dispatchers.IO) {
            val diag = engine.readHardwareDiagnostics()
            _uiState.update { it.copy(hardwareDiagnostics = diag) }
        }
    }

    private fun appendOptimizationLog(title: String, detail: String, freedBytes: Long) {
        _uiState.update { state ->
            val entry = OptimizationLogEntry(
                id = System.nanoTime(),
                title = title,
                detail = detail,
                freedBytes = freedBytes
            )
            state.copy(optimizationLogs = (listOf(entry) + state.optimizationLogs).take(20))
        }
    }

    fun refreshPermissionsAndApps() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingApps = true) }
            val privStatus = engine.privilegeBridge.refreshStatus()
            val prevScan = _uiState.value.cleanScan
            val loaded = withContext(Dispatchers.IO) {
                engine.loadInstalledApps(latestProtected, latestRestricted, latestCustomGames)
            }
            val scan = withContext(Dispatchers.IO) {
                engine.scanCleanableStorage(
                    apps = loaded,
                    existingCategories = prevScan.categories,
                    existingSafFolderLabel = prevScan.safFolderLabel,
                    includePrivilegedDiskProbe = prevScan.hasScanned
                )
            }
            val tuning = withContext(Dispatchers.IO) {
                engine.powerTools.readSystemDisplayTuningState()
            }
            _uiState.update { state ->
                state.copy(
                    apps = loaded,
                    privilegeStatus = privStatus,
                    displayTuningState = tuning,
                    fastAnimationsActive = tuning.animationScale in 0.01f..0.75f,
                    cleanScan = scan.copy(
                        lastCleanedBytes = state.cleanScan.lastCleanedBytes,
                        lastFreedRamBytes = state.cleanScan.lastFreedRamBytes,
                        lastTrimmedCount = state.cleanScan.lastTrimmedCount,
                        showCelebration = state.cleanScan.showCelebration
                    ),
                    isLoadingApps = false,
                    hasUsageAccess = engine.hasUsageStatsPermission(),
                    hasDndAccess = engine.hasNotificationPolicyAccess()
                )
            }
        }
    }

    fun selectTab(tab: MainTab) {
        _uiState.update {
            it.copy(
                currentTab = tab,
                selectedAppForDetails = null,
                showBatteryDiagnosisScreen = if (tab == MainTab.BATTERY) it.showBatteryDiagnosisScreen else false
            )
        }
    }

    fun selectPerformanceComponent(component: PerformanceComponent) {
        _uiState.update { it.copy(selectedPerfComponent = component) }
    }

    fun testNetworkLatency() {
        if (_uiState.value.isTestingNetwork) return
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingNetwork = true) }
            val ms = withContext(Dispatchers.IO) {
                engine.measureNetworkLatencyMs()
            }
            _uiState.update {
                it.copy(
                    isTestingNetwork = false,
                    networkLatencyMs = ms,
                    statusBannerMessage = if (ms != null) {
                        "استجابة الشبكة (Ping): $ms ms"
                    } else {
                        "تعذر قياس زمن الاستجابة — تحقق من الاتصال بالإنترنت"
                    }
                )
            }
        }
    }

    fun optimizeGpuForGaming() {
        viewModelScope.launch {
            prefs.setGameProfile(GameModeProfile.PERFORMANCE)
            prefs.setGameModeActive(true)
            val outcome = withContext(Dispatchers.IO) {
                engine.runSmartBoost(
                    apps = _uiState.value.apps,
                    protectedSet = latestProtected,
                    restrictedSet = latestRestricted,
                    clearOwnCache = true
                )
            }
            val snapshot = withContext(Dispatchers.IO) { engine.readTelemetrySnapshot() }
            _uiState.update {
                it.copy(
                    telemetry = snapshot,
                    lastBoostOutcome = outcome,
                    statusBannerMessage = "تم تفعيل وضع الأداء الفائق وتفريغ ${outcome.trimmedProcessCount} عملية لتعزيز GPU"
                )
            }
            appendOptimizationLog(
                title = "تعزيز الرسوميات والألعاب",
                detail = "تفعيل وضع الأداء الفائق وتفريغ الذاكرة",
                freedBytes = outcome.freedRamBytes + outcome.clearedCacheBytes
            )
        }
    }

    fun selectProcessFilter(filter: ProcessFilter) {
        _uiState.update { it.copy(processFilter = filter) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun openAppDetailsSheet(app: ManagedAppInfo?) {
        _uiState.update { it.copy(selectedAppForDetails = app) }
        if (app != null && app.requestedPermissionCount == 0) {
            viewModelScope.launch {
                val permCount = withContext(Dispatchers.IO) {
                    engine.inspectAppRequestedPermissionCount(app.packageName)
                }
                _uiState.update { state ->
                    val current = state.selectedAppForDetails
                    if (current?.packageName == app.packageName) {
                        state.copy(selectedAppForDetails = current.copy(requestedPermissionCount = permCount))
                    } else state
                }
            }
        }
    }

    fun clearBannerMessage() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    fun runSmartBoost(clearCache: Boolean = true) {
        if (_uiState.value.isBoosting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBoosting = true) }
            val outcome = withContext(Dispatchers.IO) {
                delay(450L)
                engine.runSmartBoost(
                    apps = _uiState.value.apps,
                    protectedSet = latestProtected,
                    restrictedSet = latestRestricted,
                    clearOwnCache = clearCache
                )
            }
            val prevScan = _uiState.value.cleanScan
            val refreshedScan = withContext(Dispatchers.IO) {
                engine.scanCleanableStorage(
                    apps = _uiState.value.apps,
                    existingCategories = prevScan.categories,
                    existingSafFolderLabel = prevScan.safFolderLabel,
                    includePrivilegedDiskProbe = false
                )
            }
            val snapshot = withContext(Dispatchers.IO) {
                engine.readTelemetrySnapshot()
            }
            val totalFreedMb = (outcome.freedRamBytes + outcome.clearedCacheBytes) / (1024f * 1024f)
            val memLabel = if (totalFreedMb >= 1f) String.format("%.1f MB", totalFreedMb) else "${(outcome.freedRamBytes + outcome.clearedCacheBytes) / 1024L} KB"
            val receipt = engine.buildExecutionReceipt(
                actionName = "Mem Reduct Boost",
                executedSteps = listOfNotNull(
                    "Trimmed ${outcome.trimmedProcessCount} background processes",
                    if (clearCache) "Cleared app caches (${memLabel})" else null
                )
            )
            _uiState.update { state ->
                state.copy(
                    isBoosting = false,
                    lastBoostOutcome = outcome,
                    lastExecutionReceipt = receipt,
                    cleanScan = refreshedScan.copy(
                        safJunkFiles = state.cleanScan.safJunkFiles,
                        safFolderLabel = state.cleanScan.safFolderLabel,
                        lastCleanedBytes = outcome.clearedCacheBytes,
                        lastFreedRamBytes = outcome.freedRamBytes,
                        lastTrimmedCount = outcome.trimmedProcessCount
                    ),
                    telemetry = snapshot,
                    statusBannerMessage = if (totalFreedMb >= 1f) {
                        "تنظيف Mem Reduct: تم تحرير $memLabel وتقليص ${outcome.trimmedProcessCount} عملية"
                    } else {
                        "تم تقليص ${outcome.trimmedProcessCount} عملية خلفية وتحديث الذاكرة"
                    }
                )
            }
            appendOptimizationLog(
                title = "تنظيف الرام العميق (Mem Reduct)",
                detail = "تقليص ${outcome.trimmedProcessCount} عملية • تحرير $memLabel",
                freedBytes = outcome.freedRamBytes + outcome.clearedCacheBytes
            )
        }
    }

    fun runCleanerScan() {
        if (_uiState.value.cleanScan.isScanning || _uiState.value.cleanScan.isCleaning) return
        viewModelScope.launch {
            val prevScan = _uiState.value.cleanScan
            val phases = listOf(
                0.22f to "فحص الكاش والملفات المؤقتة...",
                0.55f to "تصنيف المصغّرات وملفات التثبيت (.apk)...",
                0.84f to "تحليل استهلاك الذاكرة العشوائية..."
            )
            _uiState.update {
                it.copy(
                    cleanScan = it.cleanScan.copy(
                        isScanning = true,
                        showCelebration = false,
                        cleanProgress = 0.08f,
                        scanPhaseLabel = "بدء الفحص العميق المصنّف..."
                    )
                )
            }
            for ((progress, label) in phases) {
                delay(200L)
                _uiState.update {
                    it.copy(
                        cleanScan = it.cleanScan.copy(
                            cleanProgress = progress,
                            scanPhaseLabel = label
                        )
                    )
                }
            }
            val result = withContext(Dispatchers.IO) {
                val apps = engine.loadInstalledApps(latestProtected, latestRestricted, latestCustomGames)
                _uiState.update { it.copy(apps = apps) }
                engine.scanCleanableStorage(
                    apps = apps,
                    existingCategories = prevScan.categories,
                    existingSafFolderLabel = prevScan.safFolderLabel,
                    includePrivilegedDiskProbe = true
                )
            }
            _uiState.update { state ->
                state.copy(
                    cleanScan = result.copy(
                        cleanProgress = 1f,
                        scanPhaseLabel = "اكتمل الفحص وتصنيف ${result.categories.size} فئات"
                    )
                )
            }
        }
    }

    fun toggleJunkCategorySelection(type: JunkCategoryType) {
        _uiState.update { state ->
            val updated = state.cleanScan.categories.map { group ->
                if (group.type == type) {
                    val targetChecked = !group.isAllSelected
                    group.copy(items = group.items.map { it.copy(isSelected = targetChecked) })
                } else group
            }
            state.copy(cleanScan = state.cleanScan.copy(categories = updated, showCelebration = false))
        }
    }

    fun toggleJunkCategoryExpanded(type: JunkCategoryType) {
        _uiState.update { state ->
            val updated = state.cleanScan.categories.map { group ->
                if (group.type == type) group.copy(isExpanded = !group.isExpanded) else group
            }
            state.copy(cleanScan = state.cleanScan.copy(categories = updated))
        }
    }

    fun toggleJunkItemSelection(itemId: String) {
        _uiState.update { state ->
            val updated = state.cleanScan.categories.map { group ->
                group.copy(
                    items = group.items.map { item ->
                        if (item.id == itemId) item.copy(isSelected = !item.isSelected) else item
                    }
                )
            }
            state.copy(cleanScan = state.cleanScan.copy(categories = updated, showCelebration = false))
        }
    }

    fun applyJunkSelectionPreset(mode: String) {
        _uiState.update { state ->
            val updated = state.cleanScan.categories.map { group ->
                val select = when (mode) {
                    "ALL" -> true
                    "SAFE" -> group.type.isSafeDefault
                    else -> false
                }
                group.copy(items = group.items.map { it.copy(isSelected = select) })
            }
            state.copy(cleanScan = state.cleanScan.copy(categories = updated, showCelebration = false))
        }
    }

    fun executeSelectedClean() {
        if (_uiState.value.cleanScan.isScanning || _uiState.value.cleanScan.isCleaning) return
        val selectedCats = _uiState.value.cleanScan.categories
        val selectedIds = selectedCats.flatMap { it.items }.filter { it.isSelected }.map { it.id }.toSet()
        if (selectedIds.isEmpty()) {
            _uiState.update { it.copy(statusBannerMessage = "يرجى تحديد عنصر أو فئة واحدة على الأقل للتنظيف") }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    cleanScan = it.cleanScan.copy(
                        isCleaning = true,
                        showCelebration = false,
                        cleanProgress = 0.2f,
                        scanPhaseLabel = "تنظيف الفئات المحددة يدوياً..."
                    )
                )
            }
            delay(180L)

            val outcome = withContext(Dispatchers.IO) {
                engine.executeSelectiveClean(
                    categories = selectedCats,
                    protectedSet = latestProtected,
                    restrictedSet = latestRestricted,
                    apps = _uiState.value.apps
                )
            }

            _uiState.update {
                it.copy(
                    cleanScan = it.cleanScan.copy(
                        cleanProgress = 0.85f,
                        scanPhaseLabel = "إعادة قياس المساحة بعد التنظيف..."
                    )
                )
            }
            delay(160L)

            val cleanedCategoriesAfter = selectedCats.mapNotNull { group ->
                val kept = group.items.filterNot { item ->
                    item.isSelected && (item.safUriString != null || item.filePath != null || item.shellPath != null)
                }
                if (kept.isEmpty()) null else group.copy(items = kept)
            }

            val refreshedApps = withContext(Dispatchers.IO) {
                engine.loadInstalledApps(latestProtected, latestRestricted, latestCustomGames)
            }
            val updatedScan = withContext(Dispatchers.IO) {
                engine.scanCleanableStorage(
                    apps = refreshedApps,
                    existingCategories = cleanedCategoriesAfter,
                    existingSafFolderLabel = _uiState.value.cleanScan.safFolderLabel,
                    includePrivilegedDiskProbe = true
                )
            }
            val snapshot = withContext(Dispatchers.IO) {
                engine.readTelemetrySnapshot()
            }

            val summaryMsg = if (outcome.usedPrivilegedTrim) {
                "تم تنظيف المحدد (${outcome.deletedItemCount} عنصر) وتقليص ${outcome.trimmedProcessCount} عملية"
            } else {
                "تم تنظيف ${outcome.deletedItemCount} عنصر محدد وتحرير ${outcome.trimmedProcessCount} عملية"
            }

            _uiState.update { state ->
                state.copy(
                    apps = refreshedApps,
                    telemetry = snapshot,
                    cleanScan = updatedScan.copy(
                        isCleaning = false,
                        cleanProgress = 1f,
                        scanPhaseLabel = "اكتمل التنظيف الانتقائي!",
                        lastCleanedBytes = outcome.clearedStorageBytes,
                        lastFreedRamBytes = outcome.freedRamBytes,
                        lastTrimmedCount = outcome.trimmedProcessCount,
                        showCelebration = true
                    ),
                    statusBannerMessage = summaryMsg
                )
            }
            appendOptimizationLog(
                title = "تنظيف عميق مخصص (${outcome.deletedItemCount} عنصر)",
                detail = summaryMsg,
                freedBytes = outcome.clearedStorageBytes + outcome.freedRamBytes
            )
        }
    }

    fun executeClean(cleanOwnCache: Boolean, trimRam: Boolean, cleanSafJunk: Boolean = true) {
        _uiState.update { state ->
            val adjusted = state.cleanScan.categories.map { grp ->
                grp.copy(
                    items = grp.items.map { item ->
                        val checked = when {
                            item.isSystemInternalClean || item.isPrivilegedCacheTrim || item.shellPath != null -> cleanOwnCache
                            item.isRamTrim -> trimRam
                            item.safUriString != null -> cleanSafJunk
                            else -> item.isSelected
                        }
                        item.copy(isSelected = checked)
                    }
                )
            }
            state.copy(cleanScan = state.cleanScan.copy(categories = adjusted))
        }
        executeSelectedClean()
    }

    private var guidedCacheIndex = 0
    private var guidedForceStopIndex = 0

    fun runGuidedCacheClean() {
        if (engine.privilegeBridge.isShellPrivileged()) {
            executeClean(cleanOwnCache = true, trimRam = true, cleanSafJunk = true)
            return
        }
        if (!engine.hasUsageStatsPermission()) {
            openUsageAccessSettings()
            _uiState.update {
                it.copy(statusBannerMessage = "فعّل «الوصول لبيانات الاستخدام» لفحص كاش كل تطبيق")
            }
            return
        }
        val targets = _uiState.value.cleanScan.heavyCacheApps
        if (targets.isEmpty()) {
            _uiState.update { it.copy(statusBannerMessage = "لا توجد تطبيقات بكاش كبير حالياً") }
            return
        }
        val app = targets[guidedCacheIndex % targets.size]
        guidedCacheIndex++
        engine.openAppSystemInfo(app.packageName)
        _uiState.update {
            it.copy(statusBannerMessage = "افتح «التخزين» ثم اضغط مسح ذاكرة التخزين المؤقت لـ ${app.appName}")
        }
    }

    fun runGuidedForceStop() {
        if (engine.privilegeBridge.isShellPrivileged()) {
            runSmartBoost(clearCache = true)
            return
        }
        val targets = _uiState.value.apps.filter {
            !latestProtected.contains(it.packageName) &&
                it.packageName != getApplication<Application>().packageName &&
                (it.isRestricted || it.isActiveRecently)
        }
        if (targets.isEmpty()) {
            _uiState.update { it.copy(statusBannerMessage = "لا توجد تطبيقات نشطة بحاجة لإغلاق") }
            return
        }
        val app = targets[guidedForceStopIndex % targets.size]
        guidedForceStopIndex++
        engine.openAppSystemInfo(app.packageName)
        _uiState.update {
            it.copy(statusBannerMessage = "اضغط «إيقاف إجباري» لـ ${app.appName} ثم عد إلى A Manager")
        }
    }

    fun setInAppMiniBrowserOpen(open: Boolean) {
        _uiState.update { it.copy(showInAppMiniBrowser = open) }
    }

    fun scanUserFolder(treeUri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    cleanScan = it.cleanScan.copy(
                        isScanning = true,
                        cleanProgress = 0.4f,
                        scanPhaseLabel = "جاري فحص المجلد وتصنيف المخلفات..."
                    )
                )
            }
            val (folderName, safItems) = withContext(Dispatchers.IO) {
                engine.scanSafCategorized(treeUri)
            }
            val merged = withContext(Dispatchers.IO) {
                val safGroups = safItems.groupBy { it.category }.map { (cat, list) ->
                    JunkCategoryGroup(type = cat, items = list, isExpanded = true)
                }
                val nonSafGroups = _uiState.value.cleanScan.categories.mapNotNull { grp ->
                    val nonSaf = grp.items.filter { it.safUriString == null }
                    if (nonSaf.isEmpty()) null else grp.copy(items = nonSaf)
                }
                engine.scanCleanableStorage(
                    apps = _uiState.value.apps,
                    existingCategories = nonSafGroups + safGroups,
                    existingSafFolderLabel = folderName,
                    includePrivilegedDiskProbe = true
                )
            }
            _uiState.update { state ->
                state.copy(
                    cleanScan = merged.copy(
                        isScanning = false,
                        cleanProgress = 1f,
                        scanPhaseLabel = "اكتمل فحص المجلد وتصنيف الملفات"
                    ),
                    statusBannerMessage = if (safItems.isEmpty()) "المجلد «$folderName» نظيف تماماً"
                    else "تم العثور على ${safItems.size} ملف مصنّف في «$folderName»"
                )
            }
        }
    }

    fun runCpuBenchmark() {
        if (_uiState.value.isBenchmarking) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBenchmarking = true) }
            val result = withContext(Dispatchers.IO) {
                engine.runCpuBenchmark()
            }
            _uiState.update {
                it.copy(
                    isBenchmarking = false,
                    benchmarkResult = result,
                    statusBannerMessage = "نتيجة اختبار المعالج: ${result.multiCoreScore} نقطة"
                )
            }
            appendOptimizationLog(
                title = "اختبار سرعة المعالج",
                detail = "نواة واحدة ${result.singleCoreScore} • متعدد الأنوية ${result.multiCoreScore}",
                freedBytes = 0L
            )
        }
    }

    fun runThermalCooler() {
        if (_uiState.value.isCooling) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isCooling = true,
                    coolingEffectTrigger = it.coolingEffectTrigger + 1
                )
            }
            val outcome = withContext(Dispatchers.IO) {
                delay(450L)
                engine.runSmartBoost(
                    apps = _uiState.value.apps,
                    protectedSet = latestProtected,
                    restrictedSet = latestRestricted,
                    clearOwnCache = true
                )
            }
            val snapshot = withContext(Dispatchers.IO) {
                engine.readTelemetrySnapshot()
            }
            val receipt = engine.buildExecutionReceipt(
                actionName = "Cryo Workload Cooldown",
                executedSteps = listOf(
                    "Reduced background load (${outcome.trimmedProcessCount} proc)",
                    "Cleared cache (${outcome.clearedCacheBytes / 1024L} KB)"
                )
            )
            _uiState.update {
                it.copy(
                    isCooling = false,
                    telemetry = snapshot,
                    lastBoostOutcome = outcome,
                    lastExecutionReceipt = receipt,
                    statusBannerMessage = "تم تخفيف الحمل الحراري وتقليص ${outcome.trimmedProcessCount} عملية عند ${snapshot.batteryTempCelsius.roundToIntCompat()}°C"
                )
            }
            appendOptimizationLog(
                title = "تخفيف الحمل الحراري",
                detail = "تقليص حمل ${outcome.trimmedProcessCount} عملية عند ${snapshot.batteryTempCelsius.toInt()}°C",
                freedBytes = outcome.freedRamBytes + outcome.clearedCacheBytes
            )
        }
    }

    private fun Float.roundToIntCompat(): Int = kotlin.math.round(this).toInt()

    fun trimSingleApp(packageName: String, appName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            engine.trimSinglePackage(packageName)
            _uiState.update {
                it.copy(statusBannerMessage = "تم إيقاف العمليات الخلفية لـ $appName")
            }
        }
    }

    fun toggleProtected(packageName: String) {
        viewModelScope.launch {
            prefs.toggleProtectedPackage(packageName)
        }
    }

    fun toggleRestricted(packageName: String) {
        viewModelScope.launch {
            prefs.toggleRestrictedPackage(packageName)
        }
    }

    fun toggleCustomGame(packageName: String) {
        viewModelScope.launch {
            prefs.toggleCustomGamePackage(packageName)
        }
    }

    fun setGameProfile(profile: GameModeProfile) {
        viewModelScope.launch {
            prefs.setGameProfile(profile)
        }
    }

    fun toggleGameModeActive() {
        viewModelScope.launch {
            val current = gameModeConfig.value
            val gfx = gameGraphicsConfig.value
            val nextActive = !current.isActive
            prefs.setGameModeActive(nextActive)
            if (nextActive) {
                if (gfx.showEntryAnimations) {
                    FloatingGameHudService.triggerGameEntryAnimation(
                        context = getApplication(),
                        appName = "وضع الألعاب الفائق",
                        isGame = true
                    )
                }
                withContext(Dispatchers.IO) {
                    if (current.autoTrimBackground || current.autoClearCache) {
                        engine.runSmartBoost(
                            apps = _uiState.value.apps,
                            protectedSet = latestProtected,
                            restrictedSet = latestRestricted,
                            clearOwnCache = current.autoClearCache
                        )
                    }
                    if (engine.privilegeBridge.isShellPrivileged()) {
                        engine.applyProGameGraphicsProfile(
                            apps = _uiState.value.apps,
                            protectedSet = latestProtected,
                            restrictedSet = latestRestricted,
                            graphicsConfig = gfx
                        )
                    }
                }
                if (current.autoDnd) {
                    engine.setDoNotDisturb(true)
                }
                _uiState.update { it.copy(statusBannerMessage = "تم تفعيل وضع الألعاب وتوجيه الموارد") }
                appendOptimizationLog("وضع الألعاب", "تفعيل وضع التركيز والأداء الفائق", 0L)
            } else {
                if (current.autoDnd) {
                    engine.setDoNotDisturb(false)
                }
                _uiState.update { it.copy(statusBannerMessage = "تم إيقاف وضع الألعاب واستعادة الوضع الطبيعي") }
            }
        }
    }

    fun launchGameWithBoost(app: ManagedAppInfo) {
        viewModelScope.launch {
            val cfg = gameModeConfig.value
            val gfx = gameGraphicsConfig.value
            prefs.setGameModeActive(true)
            if (gfx.showEntryAnimations) {
                FloatingGameHudService.triggerGameEntryAnimation(
                    context = getApplication(),
                    appName = app.appName,
                    packageName = app.packageName,
                    isGame = true
                )
            }
            withContext(Dispatchers.IO) {
                val tempProtected = latestProtected + app.packageName
                if (cfg.autoTrimBackground || cfg.autoClearCache) {
                    engine.runSmartBoost(
                        apps = _uiState.value.apps,
                        protectedSet = tempProtected,
                        restrictedSet = latestRestricted,
                        clearOwnCache = cfg.autoClearCache,
                        activeForegroundPackage = app.packageName
                    )
                }
                if (engine.privilegeBridge.isShellPrivileged()) {
                    engine.applyProGameGraphicsProfile(
                        apps = _uiState.value.apps,
                        protectedSet = tempProtected,
                        restrictedSet = latestRestricted,
                        graphicsConfig = gfx,
                        targetGamePackage = app.packageName,
                        isGameAlreadyForeground = false
                    )
                }
            }
            if (cfg.autoDnd) {
                engine.setDoNotDisturb(true)
            }
            appendOptimizationLog("تشغيل لعبة معزز", app.appName, 0L)
            val launched = engine.launchApp(app.packageName)
            if (!launched) {
                _uiState.update { it.copy(statusBannerMessage = "تعذر تشغيل ${app.appName}") }
            }
        }
    }

    fun updateGameSetting(
        autoDnd: Boolean? = null,
        autoTrimBackground: Boolean? = null,
        autoClearCache: Boolean? = null,
        keepScreenOn: Boolean? = null,
        boostBrightness: Boolean? = null
    ) {
        viewModelScope.launch {
            prefs.updateGameSetting(
                autoDnd = autoDnd,
                autoTrimBackground = autoTrimBackground,
                autoClearCache = autoClearCache,
                keepScreenOn = keepScreenOn,
                boostBrightness = boostBrightness
            )
        }
    }

    fun setThemeMode(mode: String) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun setLiteAnimations(enabled: Boolean) {
        viewModelScope.launch { prefs.setLiteAnimations(enabled) }
    }

    fun setThermalAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setThermalAlertsEnabled(enabled)
            _uiState.update {
                it.copy(
                    hasNotificationPermission = ThermalNotificationHelper.hasNotificationPermission(getApplication())
                )
            }
        }
    }

    fun setThermalMonitorDuringGames(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setThermalMonitorDuringGames(enabled)
        }
    }

    fun setThermalPreset(preset: ThermalPreset) {
        viewModelScope.launch {
            prefs.setThermalPreset(preset)
        }
    }

    fun setCustomThermalThresholds(cpuC: Int, batteryC: Int) {
        viewModelScope.launch {
            prefs.setCustomThermalThresholds(cpuC, batteryC)
        }
    }

    fun refreshNotificationPermissionState() {
        _uiState.update {
            it.copy(
                hasNotificationPermission = ThermalNotificationHelper.hasNotificationPermission(getApplication())
            )
        }
    }

    fun sendTestThermalAlert() {
        val snap = _uiState.value.telemetry
        val hasPerm = ThermalNotificationHelper.hasNotificationPermission(getApplication())
        if (!hasPerm) {
            _uiState.update {
                it.copy(
                    hasNotificationPermission = false,
                    statusBannerMessage = "يرجى منح صلاحية الإشعارات أولاً لتظهر تنبيهات الحرارة أثناء اللعب"
                )
            }
            return
        }
        ThermalNotificationHelper.postOverheatAlertNotification(
            context = getApplication(),
            cpuTempC = snap.realCpuTempCelsius,
            batteryTempC = snap.batteryTempCelsius,
            isTest = true
        )
        _uiState.update {
            it.copy(statusBannerMessage = "تم إرسال إشعار حرارة تجريبي مع زر التبريد السريع")
        }
    }

    fun setAntiLagPersistent(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setAntiLagPersistent(enabled)
            _uiState.update {
                it.copy(
                    hasNotificationPermission = ThermalNotificationHelper.hasNotificationPermission(getApplication())
                )
            }
            if (enabled) {
                applyAntiLagNowInternal()
            } else {
                val savedGov = antiLagConfig.value.savedOriginalGovernor
                withContext(Dispatchers.IO) {
                    engine.restoreDefaultHardwareTuning(savedGov)
                }
                prefs.setSavedOriginalGovernor("")
                val snapshot = withContext(Dispatchers.IO) { engine.readTelemetrySnapshot() }
                _uiState.update {
                    it.copy(
                        telemetry = snapshot,
                        statusBannerMessage = "تم إيقاف معزز الخلفية واستعادة الترددات الافتراضية"
                    )
                }
            }
        }
    }

    fun setAntiLagMode(mode: AntiLagMode) {
        viewModelScope.launch {
            prefs.setAntiLagMode(mode)
            if (antiLagConfig.value.persistentBackground) {
                applyAntiLagNowInternal()
            }
        }
    }

    fun setAntiLagPeriodicTrim(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setAntiLagPeriodicTrim(enabled)
        }
    }

    fun setAntiLagRootTurbo(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setAntiLagRootTurbo(enabled)
            if (!enabled) {
                val savedGov = antiLagConfig.value.savedOriginalGovernor
                withContext(Dispatchers.IO) {
                    engine.restoreDefaultHardwareTuning(savedGov)
                }
                prefs.setSavedOriginalGovernor("")
            }
        }
    }

    fun applyAntiLagNow() {
        viewModelScope.launch {
            applyAntiLagNowInternal()
        }
    }

    private suspend fun applyAntiLagNowInternal() {
        val cfg = antiLagConfig.value
        val (outcome, prevGov) = withContext(Dispatchers.IO) {
            engine.applyAntiLagBoost(
                apps = _uiState.value.apps,
                protectedSet = latestProtected,
                restrictedSet = latestRestricted,
                mode = cfg.mode,
                useRootTurbo = cfg.rootTurboEnabled
            )
        }
        if (!prevGov.isNullOrBlank() && cfg.savedOriginalGovernor.isBlank()) {
            prefs.setSavedOriginalGovernor(prevGov)
        }
        val snapshot = withContext(Dispatchers.IO) { engine.readTelemetrySnapshot() }
        val modeDesc = cfg.mode.label
        _uiState.update {
            it.copy(
                telemetry = snapshot,
                lastBoostOutcome = outcome,
                statusBannerMessage = if (snapshot.rootSnapshot.isRootGranted && cfg.rootTurboEnabled) {
                    "تم تفعيل $modeDesc وتعزيز CPU/GPU وتفريغ ${outcome.trimmedProcessCount} عملية"
                } else {
                    "تم تفعيل $modeDesc وتفريغ ${outcome.trimmedProcessCount} عملية لمنع التقطيع"
                }
            )
        }
        appendOptimizationLog(
            title = "محرك السلاسة ومكافحة التقطيع",
            detail = "$modeDesc • تقليص ${outcome.trimmedProcessCount} عملية",
            freedBytes = outcome.freedRamBytes + outcome.clearedCacheBytes
        )
    }

    fun setFpsOverlayEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val blockedByGo = FloatingGameHudService.isOverlayBlockedByAndroidGo(getApplication())
            val canDraw = FloatingGameHudService.canDrawOverlays(getApplication())
            _uiState.update {
                it.copy(
                    hasOverlayPermission = canDraw,
                    isOverlayBlockedByGo = blockedByGo
                )
            }
            if (enabled && blockedByGo) {
                _uiState.update {
                    it.copy(
                        showInAppMiniBrowser = true,
                        statusBannerMessage = "جهاز Android Go يقيد النوافذ العائمة بالنظام — تم فتح النافذة المدمجة داخل التطبيق!"
                    )
                }
                return@launch
            }
            if (enabled && !canDraw) {
                openOverlayPermissionSettings()
                _uiState.update {
                    it.copy(statusBannerMessage = "يرجى منح صلاحية الظهور فوق التطبيقات لتعمل شاشة FPS داخل الألعاب")
                }
                return@launch
            }
            prefs.setFpsOverlayEnabled(enabled)
            _uiState.update {
                it.copy(
                    statusBannerMessage = if (enabled) {
                        "تم تشغيل شاشة FPS والنافذة العائمة فوق الألعاب"
                    } else {
                        "تم إخفاء الشاشة العائمة"
                    }
                )
            }
        }
    }

    fun setFpsOverlayCompact(compact: Boolean) {
        viewModelScope.launch { prefs.setFpsOverlayCompact(compact) }
    }

    fun setFpsHudInGamesOnly(gamesOnly: Boolean) {
        viewModelScope.launch { prefs.setFpsHudInGamesOnly(gamesOnly) }
    }

    fun setOverlayOpacity(opacity: Float) {
        viewModelScope.launch { prefs.setOverlayOpacity(opacity) }
    }

    fun setOverlayPositionPreset(preset: OverlayPositionPreset) {
        viewModelScope.launch { prefs.setOverlayPositionPreset(preset) }
    }

    fun setOverlayCustomCoordinates(x: Int, y: Int) {
        viewModelScope.launch { prefs.setOverlayCustomCoordinates(x, y) }
    }

    fun setOverlayTouchThrough(enabled: Boolean) {
        viewModelScope.launch { prefs.setOverlayTouchThrough(enabled) }
    }

    fun setAutoDetectAppsAndGames(enabled: Boolean) {
        viewModelScope.launch { prefs.setAutoDetectAppsAndGames(enabled) }
    }

    fun setShowEntryAnimations(enabled: Boolean) {
        viewModelScope.launch { prefs.setShowEntryAnimations(enabled) }
    }

    fun setShowSideMiniToolsBar(enabled: Boolean) {
        viewModelScope.launch { prefs.setShowSideMiniToolsBar(enabled) }
    }

    fun setFrameGenLevel(level: FrameGenLevel) {
        viewModelScope.launch { prefs.setFrameGenLevel(level) }
    }

    fun setUpscaleTech(mode: UpscaleTechMode) {
        viewModelScope.launch { prefs.setUpscaleTech(mode) }
    }

    fun setRenderScalePercent(scale: Int) {
        viewModelScope.launch { prefs.setRenderScalePercent(scale) }
    }

    fun setSharpnessPercent(sharpness: Int) {
        viewModelScope.launch { prefs.setSharpnessPercent(sharpness) }
    }

    fun setAntiFrameDropShield(enabled: Boolean) {
        viewModelScope.launch { prefs.setAntiFrameDropShield(enabled) }
    }

    fun setTouchBoostEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setTouchBoostEnabled(enabled) }
    }

    fun setMotionTraceBoostEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setMotionTraceBoostEnabled(enabled) }
    }

    fun togglePinnedOverlayApp(packageName: String) {
        viewModelScope.launch { prefs.togglePinnedOverlayApp(packageName) }
    }

    fun openDeveloperOptions() {
        engine.builtInAdb.startAutoClipboardMonitor()
        engine.builtInAdb.startDiscovery()
        engine.builtInAdb.showAutoPairNotificationHelper()
        engine.privilegeBridge.openDeveloperOptionsOrWirelessAdb()
    }

    fun getAdbGrantCommand(): String = engine.privilegeBridge.getAdbGrantCommand()

    fun copyAdbCommand() {
        engine.privilegeBridge.copyAdbCommandToClipboard()
        _uiState.update {
            it.copy(statusBannerMessage = "تم نسخ أمر ADB للحافظة لتفعيل الصلاحيات والنوافذ الحرة")
        }
    }

    fun enableFreeformSupport() {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { engine.privilegeBridge.enableFreeformSupport() }
            _uiState.update {
                it.copy(
                    statusBannerMessage = if (ok) {
                        "تم تفعيل وضع النوافذ الحرة (Freeform) على النظام!"
                    } else {
                        "شغّل المحرك اللاسلكي المدمج لتفعيل Freeform للنظام، وتعمل النافذة المدمجة دائماً"
                    }
                )
            }
        }
    }

    fun applyProGraphicsProfileNow() {
        viewModelScope.launch {
            val gfx = gameGraphicsConfig.value
            val isSuperResRequested = gfx.renderScalePercent > 100
            val isShellReady = engine.privilegeBridge.isShellPrivileged()

            if (isSuperResRequested && !isShellReady) {
                val (outcome, _, receipt) = withContext(Dispatchers.IO) {
                    engine.applyProGameGraphicsProfile(
                        apps = _uiState.value.apps,
                        protectedSet = latestProtected,
                        restrictedSet = latestRestricted,
                        graphicsConfig = gfx.copy(renderScalePercent = 100, upscaleTech = UpscaleTechMode.OFF),
                        allowGlobalDisplayScale = false
                    )
                }
                _uiState.update {
                    it.copy(
                        lastBoostOutcome = outcome,
                        lastExecutionReceipt = receipt,
                        statusBannerMessage = "مُدبّل الدقة يتطلب تفعيل المحرك اللاسلكي المدمج أو Root أولاً (تم تطبيق تنظيف الرام فقط لسلامة الشاشة)"
                    )
                }
                return@launch
            }

            if (isSuperResRequested) {
                val plan = withContext(Dispatchers.IO) {
                    engine.privilegeBridge.buildSafeDisplayScalePlan(gfx.renderScalePercent)
                }
                val (outcome, prevGov, receipt) = withContext(Dispatchers.IO) {
                    engine.applyProGameGraphicsProfile(
                        apps = _uiState.value.apps,
                        protectedSet = latestProtected,
                        restrictedSet = latestRestricted,
                        graphicsConfig = gfx,
                        allowGlobalDisplayScale = true
                    )
                }
                if (!prevGov.isNullOrBlank() && antiLagConfig.value.savedOriginalGovernor.isBlank()) {
                    prefs.setSavedOriginalGovernor(prevGov)
                }
                val snapshot = withContext(Dispatchers.IO) { engine.readTelemetrySnapshot() }
                safeResolutionTimerJob?.cancel()
                _uiState.update {
                    it.copy(
                        telemetry = snapshot,
                        lastBoostOutcome = outcome,
                        lastExecutionReceipt = receipt,
                        safeResolutionState = SafeResolutionState(
                            isAwaitingConfirmation = true,
                            requestedScalePercent = gfx.renderScalePercent,
                            appliedEffectivePercent = (plan.safeGlobalFactor * 100f).roundToInt(),
                            countdownSecondsRemaining = 10,
                            isGlobalDisplayScaled = true,
                            nativeDimensionsLabel = "${plan.nativeWidth}×${plan.nativeHeight}",
                            previewDimensionsLabel = "${plan.targetWidth}×${plan.targetHeight}"
                        ),
                        statusBannerMessage = "تم تطبيق الدقة الآمنة (${plan.targetWidth}×${plan.targetHeight}) — أكّد خلال 10 ثوانٍ أو ستعود الأصلية تلقائياً"
                    )
                }
                safeResolutionTimerJob = viewModelScope.launch {
                    for (sec in 9 downTo 0) {
                        delay(1000L)
                        if (!_uiState.value.safeResolutionState.isAwaitingConfirmation) return@launch
                        if (sec > 0) {
                            _uiState.update { state ->
                                state.copy(
                                    safeResolutionState = state.safeResolutionState.copy(
                                        countdownSecondsRemaining = sec
                                    )
                                )
                            }
                        } else {
                            resetDisplayResolutionToNative(autoExpired = true)
                        }
                    }
                }
                appendOptimizationLog(
                    title = "تحسين الرسوميات ومُدبّل الدقة الآمن",
                    detail = "${plan.targetWidth}×${plan.targetHeight} (آمن ${gfx.renderScalePercent}%)",
                    freedBytes = outcome.freedRamBytes + outcome.clearedCacheBytes
                )
                return@launch
            }

            safeResolutionTimerJob?.cancel()
            val (outcome, prevGov, receipt) = withContext(Dispatchers.IO) {
                engine.applyProGameGraphicsProfile(
                    apps = _uiState.value.apps,
                    protectedSet = latestProtected,
                    restrictedSet = latestRestricted,
                    graphicsConfig = gfx,
                    allowGlobalDisplayScale = false
                )
            }
            if (!prevGov.isNullOrBlank() && antiLagConfig.value.savedOriginalGovernor.isBlank()) {
                prefs.setSavedOriginalGovernor(prevGov)
            }
            val snapshot = withContext(Dispatchers.IO) { engine.readTelemetrySnapshot() }
            _uiState.update {
                it.copy(
                    telemetry = snapshot,
                    lastBoostOutcome = outcome,
                    lastExecutionReceipt = receipt,
                    safeResolutionState = SafeResolutionState(
                        appliedEffectivePercent = gfx.renderScalePercent
                    ),
                    statusBannerMessage = if (receipt.skippedReason == null) {
                        "تم تطبيق ${gfx.upscaleTech.label} + ${gfx.frameGenLevel.label} بأمان وتفريغ ${outcome.trimmedProcessCount} عملية"
                    } else {
                        "تم تفريغ ${outcome.trimmedProcessCount} عملية • ${receipt.skippedReason}"
                    }
                )
            }
            appendOptimizationLog(
                title = "تحسين الرسوميات والإطارات",
                detail = "${gfx.frameGenLevel.badge} • ${gfx.upscaleTech.badge} (${gfx.renderScalePercent}%)",
                freedBytes = outcome.freedRamBytes + outcome.clearedCacheBytes
            )
        }
    }

    fun confirmSafeDisplayResolution() {
        safeResolutionTimerJob?.cancel()
        _uiState.update { state ->
            state.copy(
                safeResolutionState = state.safeResolutionState.copy(
                    isAwaitingConfirmation = false,
                    countdownSecondsRemaining = 0
                ),
                statusBannerMessage = "تم تأكيد الدقة الآمنة (${state.safeResolutionState.previewDimensionsLabel}) — يمكنك الاستعادة بضغطة واحدة في أي وقت"
            )
        }
    }

    fun resetDisplayResolutionToNative(autoExpired: Boolean = false) {
        safeResolutionTimerJob?.cancel()
        viewModelScope.launch {
            _uiState.update {
                it.copy(safeResolutionState = it.safeResolutionState.copy(isReverting = true))
            }
            prefs.setUpscaleTech(UpscaleTechMode.OFF)
            prefs.setRenderScalePercent(100)
            val ok = withContext(Dispatchers.IO) { engine.resetDisplayResolution() }
            _uiState.update {
                it.copy(
                    safeResolutionState = SafeResolutionState(),
                    statusBannerMessage = when {
                        autoExpired -> "انتهى وقت التأكيد (10 ثوانٍ) — تمت استعادة دقة الشاشة الأصلية تلقائياً لحماية الجهاز"
                        ok -> "تم إرجاع دقة الشاشة والتردد للوضع الأصلي (100%)"
                        else -> "تم تعيين الدقة إلى 100% داخل التطبيق"
                    }
                )
            }
        }
    }

    fun refreshOverlayPermissionState() {
        val granted = FloatingGameHudService.canDrawOverlays(getApplication())
        val blockedByGo = FloatingGameHudService.isOverlayBlockedByAndroidGo(getApplication())
        _uiState.update {
            it.copy(
                hasOverlayPermission = granted,
                isOverlayBlockedByGo = blockedByGo
            )
        }
        val gfxCfg = gameGraphicsConfig.value
        val shouldRunHud = granted && (
            gfxCfg.fpsOverlayEnabled ||
                gfxCfg.showSideMiniToolsBar ||
                (gfxCfg.autoDetectAppsAndGames && gfxCfg.showEntryAnimations)
            )
        FloatingGameHudService.syncOverlayState(getApplication(), shouldRunHud)
    }

    fun openOverlayPermissionSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${getApplication<Application>().packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { getApplication<Application>().startActivity(intent) }
        }
    }

    fun runWifiDiagnostics() {
        if (_uiState.value.wifiState.isDiagnosing || _uiState.value.wifiState.isBoostingWifi) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(wifiState = it.wifiState.copy(isDiagnosing = true))
            }
            val result = withContext(Dispatchers.IO) {
                wifiEngine.runDeepWifiDiagnostics(
                    selectedDnsPreset = latestWifiDnsPreset,
                    previous = _uiState.value.wifiState
                )
            }
            _uiState.update {
                it.copy(
                    wifiState = result,
                    networkLatencyMs = result.pingMs ?: it.networkLatencyMs,
                    statusBannerMessage = if (result.pingMs != null) {
                        "اكتمل فحص الواي فاي: Ping ${result.pingMs}ms • التقييم ${result.wifiHealthScore}/100"
                    } else {
                        "اكتمل فحص الواي فاي — التقييم ${result.wifiHealthScore}/100"
                    }
                )
            }
        }
    }

    fun fixAndBoostWifi() {
        if (_uiState.value.wifiState.isBoostingWifi) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(wifiState = it.wifiState.copy(isBoostingWifi = true))
            }
            prefs.setWifiLowLatencyEnabled(true)

            val outcome = withContext(Dispatchers.IO) {
                engine.runSmartBoost(
                    apps = _uiState.value.apps,
                    protectedSet = latestProtected,
                    restrictedSet = latestRestricted,
                    clearOwnCache = true
                )
            }
            val (boostedWifi, summary) = withContext(Dispatchers.IO) {
                wifiEngine.fixAllAndBoostWifi(
                    selectedDnsPreset = latestWifiDnsPreset,
                    previous = _uiState.value.wifiState
                )
            }
            val snapshot = withContext(Dispatchers.IO) { engine.readTelemetrySnapshot() }
            val fastest = boostedWifi.dnsBenchmarks.firstOrNull { it.isFastest }
            val fullSummary = buildString {
                append(summary)
                if (outcome.trimmedProcessCount > 0) {
                    append(" • إيقاف ${outcome.trimmedProcessCount} تطبيق يستهلك الشبكة")
                }
                if (fastest?.latencyMs != null) {
                    append(" • أسرع DNS: ${fastest.preset.badge} (${fastest.latencyMs}ms)")
                }
            }

            _uiState.update {
                it.copy(
                    telemetry = snapshot,
                    lastBoostOutcome = outcome,
                    wifiState = boostedWifi.copy(lastFixSummary = fullSummary),
                    networkLatencyMs = boostedWifi.pingMs ?: it.networkLatencyMs,
                    statusBannerMessage = "تم إصلاح مشاكل الواي فاي وتسريع الاستجابة بنجاح"
                )
            }
            appendOptimizationLog(
                title = "مسرّع ومعالج الواي فاي",
                detail = fullSummary,
                freedBytes = outcome.freedRamBytes + outcome.clearedCacheBytes
            )
        }
    }

    fun toggleWifiLowLatencyLock(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setWifiLowLatencyEnabled(enabled)
            val held = withContext(Dispatchers.IO) {
                wifiEngine.setLowLatencyWifiLock(enabled)
            }
            _uiState.update {
                it.copy(
                    wifiState = it.wifiState.copy(lowLatencyLockActive = held),
                    statusBannerMessage = if (held) {
                        "تم تفعيل قفل الأداء المنخفض للواي فاي (Low-Latency)"
                    } else {
                        "تم إيقاف قفل الواي فاي العالي الأداء"
                    }
                )
            }
        }
    }

    fun selectWifiDnsPreset(preset: WifiDnsPreset) {
        viewModelScope.launch {
            prefs.setWifiDnsPreset(preset)
            latestWifiDnsPreset = preset
            val appliedPriv = if (engine.privilegeBridge.isShellPrivileged()) {
                withContext(Dispatchers.IO) {
                    wifiEngine.applyPrivilegedPrivateDns(preset)
                }
            } else false
            val measuredMs = withContext(Dispatchers.IO) {
                wifiEngine.measureSingleDnsLatencyMs(preset)
            }
            _uiState.update {
                it.copy(
                    wifiState = it.wifiState.copy(
                        selectedDnsPreset = preset,
                        privateDnsHost = if (appliedPriv) preset.hostname else it.wifiState.privateDnsHost
                    ),
                    dnsShieldState = it.dnsShieldState.copy(
                        isPrivateDnsApplied = appliedPriv,
                        activeMode = if (appliedPriv) DnsShieldMode.PRIVILEGED_PRIVATE_DNS else it.dnsShieldState.activeMode,
                        selectedPreset = preset,
                        activeDnsIp = preset.ipPrimary,
                        activeDnsHostname = preset.hostname,
                        measuredDnsLatencyMs = measuredMs
                    ),
                    statusBannerMessage = if (appliedPriv) {
                        "تم تفعيل Private DNS (${preset.badge}: ${preset.hostname}) على النظام مباشرة!"
                    } else {
                        "تم اختيار ${preset.title} (${measuredMs?.let { "${it}ms" } ?: "—"}) — اضغط «تطبيق Private DNS» لتفعيله بدون VPN"
                    }
                )
            }
        }
    }

    fun applyPrivateDnsPure(presetOverride: WifiDnsPreset? = null) {
        viewModelScope.launch {
            val target = presetOverride ?: latestWifiDnsPreset
            prefs.setWifiDnsPreset(target)
            latestWifiDnsPreset = target
            val privApplied = withContext(Dispatchers.IO) {
                wifiEngine.applyPrivilegedPrivateDns(target)
            }
            val measuredMs = withContext(Dispatchers.IO) {
                wifiEngine.measureSingleDnsLatencyMs(target)
            }
            if (privApplied) {
                _uiState.update {
                    it.copy(
                        wifiState = it.wifiState.copy(
                            selectedDnsPreset = target,
                            privateDnsHost = target.hostname
                        ),
                        dnsShieldState = it.dnsShieldState.copy(
                            isPrivateDnsApplied = true,
                            activeMode = DnsShieldMode.PRIVILEGED_PRIVATE_DNS,
                            selectedPreset = target,
                            activeDnsIp = target.ipPrimary,
                            activeDnsHostname = target.hostname,
                            measuredDnsLatencyMs = measuredMs
                        ),
                        statusBannerMessage = "تم تطبيق Private DNS المباشر (${target.hostname}) بدون أي VPN • ${measuredMs?.let { "${it}ms" } ?: ""}"
                    )
                }
                appendOptimizationLog(
                    title = "ضبط DNS المباشر (${target.badge})",
                    detail = "${target.hostname}${measuredMs?.let { " • ${it}ms" } ?: ""}",
                    freedBytes = 0L
                )
            } else {
                wifiEngine.copyAndOpenPrivateDnsSettings(target)
                _uiState.update {
                    it.copy(
                        dnsShieldState = it.dnsShieldState.copy(
                            activeMode = DnsShieldMode.SYSTEM_PRIVATE_DNS_GUIDE,
                            selectedPreset = target,
                            activeDnsIp = target.ipPrimary,
                            activeDnsHostname = target.hostname,
                            measuredDnsLatencyMs = measuredMs
                        ),
                        statusBannerMessage = "تم نسخ ${target.hostname} للحافظة — اختر Private DNS في الإعدادات والصقه (أو فعّل المحرك اللاسلكي للتطبيق التلقائي)"
                    )
                }
            }
        }
    }

    fun resetDnsToAuto() {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                wifiEngine.resetPrivateDnsToAuto()
            }
            if (!ok) {
                wifiEngine.openSystemWifiPanel()
            }
            _uiState.update {
                it.copy(
                    wifiState = it.wifiState.copy(privateDnsHost = if (ok) "تلقائي" else it.wifiState.privateDnsHost),
                    dnsShieldState = it.dnsShieldState.copy(
                        isPrivateDnsApplied = false,
                        activeMode = DnsShieldMode.OFF
                    ),
                    statusBannerMessage = if (ok) {
                        "تمت استعادة DNS التلقائي للنظام وتفريغ كاش المحلّل"
                    } else {
                        "افتح إعدادات الشبكة واختر «تلقائي» في Private DNS"
                    }
                )
            }
        }
    }

    fun connectFastestDnsAuto() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(wifiState = it.wifiState.copy(isDiagnosing = true))
            }
            val benchmarks = withContext(Dispatchers.IO) {
                wifiEngine.benchmarkAllDnsPresets()
            }
            val fastest = benchmarks.firstOrNull { it.isFastest }?.preset ?: latestWifiDnsPreset
            prefs.setWifiDnsPreset(fastest)
            latestWifiDnsPreset = fastest
            _uiState.update {
                it.copy(
                    wifiState = it.wifiState.copy(
                        isDiagnosing = false,
                        dnsBenchmarks = benchmarks,
                        selectedDnsPreset = fastest
                    )
                )
            }
            applyPrivateDnsPure(presetOverride = fastest)
        }
    }

    fun openSystemWifiPanel() = wifiEngine.openSystemWifiPanel()

    fun openPrivateDnsSettings() {
        applyPrivateDnsPure(presetOverride = latestWifiDnsPreset)
    }

    fun runInternetSpeedTest() {
        if (_uiState.value.speedTestState.isRunning) return
        viewModelScope.launch {
            val finalResult = withContext(Dispatchers.IO) {
                wifiEngine.runRealSpeedTest { progressState ->
                    _uiState.update { it.copy(speedTestState = progressState) }
                }
            }
            _uiState.update {
                it.copy(
                    speedTestState = finalResult,
                    networkLatencyMs = finalResult.pingMs ?: it.networkLatencyMs,
                    statusBannerMessage = if (finalResult.errorMessage != null) {
                        finalResult.errorMessage
                    } else {
                        "التنزيل ${String.format("%.1f", finalResult.downloadMbps)} Mbps • الرفع ${String.format("%.1f", finalResult.uploadMbps)} Mbps"
                    }
                )
            }
            if (finalResult.errorMessage == null) {
                appendOptimizationLog(
                    title = "اختبار سرعة الإنترنت الفعلي",
                    detail = "تنزيل ${String.format("%.1f", finalResult.downloadMbps)} Mbps • رفع ${String.format("%.1f", finalResult.uploadMbps)} Mbps • Ping ${finalResult.pingMs ?: 0}ms",
                    freedBytes = 0L
                )
            }
        }
    }

    fun resetWifiChannelsAndFlushCache() {
        if (_uiState.value.wifiState.isResettingChannels || _uiState.value.wifiState.isBoostingWifi) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(wifiState = it.wifiState.copy(isResettingChannels = true))
            }
            prefs.setWifiLowLatencyEnabled(true)
            val outcome = withContext(Dispatchers.IO) {
                engine.runSmartBoost(
                    apps = _uiState.value.apps,
                    protectedSet = latestProtected,
                    restrictedSet = latestRestricted,
                    clearOwnCache = true
                )
            }
            val (resetState, summary) = withContext(Dispatchers.IO) {
                wifiEngine.resetWifiChannelsAndFlushCache(
                    selectedDnsPreset = latestWifiDnsPreset,
                    previous = _uiState.value.wifiState
                )
            }
            _uiState.update {
                it.copy(
                    wifiState = resetState,
                    lastBoostOutcome = outcome,
                    networkLatencyMs = resetState.pingMs ?: it.networkLatencyMs,
                    statusBannerMessage = "تمت إعادة ضبط قنوات الواي فاي وتفريغ الكاش بنجاح"
                )
            }
            appendOptimizationLog(
                title = "إعادة ضبط قنوات الواي فاي والكاش",
                detail = summary,
                freedBytes = outcome.freedRamBytes + outcome.clearedCacheBytes
            )
        }
    }

    fun runResidualDischargeProtection() {
        if (_uiState.value.batteryChargerState.isDischargingResidual) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    batteryChargerState = it.batteryChargerState.copy(
                        isDischargingResidual = true,
                        dischargeProgress = 0.08f
                    )
                )
            }
            val (updatedCharger, verdict) = withContext(Dispatchers.IO) {
                batteryEngine.runResidualDischargeAndProtect(
                    telemetryEngine = engine,
                    apps = _uiState.value.apps,
                    protectedSet = latestProtected,
                    restrictedSet = latestRestricted,
                    onProgress = { progress ->
                        _uiState.update {
                            it.copy(
                                batteryChargerState = it.batteryChargerState.copy(
                                    isDischargingResidual = true,
                                    dischargeProgress = progress
                                )
                            )
                        }
                    }
                )
            }
            val snapshot = withContext(Dispatchers.IO) { engine.readTelemetrySnapshot() }
            _uiState.update {
                it.copy(
                    telemetry = snapshot,
                    batteryChargerState = updatedCharger.copy(
                        chargeBoosterActive = latestChargeBoosterEnabled
                    ),
                    statusBannerMessage = "اكتمل تفريغ الشحنات وحماية لوحة الشحن"
                )
            }
            appendOptimizationLog(
                title = "مفرغ الشحنات وحماية البورد",
                detail = verdict,
                freedBytes = 0L
            )
        }
    }

    fun toggleChargeBooster(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setChargeBoosterEnabled(enabled)
            latestChargeBoosterEnabled = enabled
            val (outcome, msg) = withContext(Dispatchers.IO) {
                batteryEngine.applyChargeBooster(
                    enabled = enabled,
                    telemetryEngine = engine,
                    apps = _uiState.value.apps,
                    protectedSet = latestProtected,
                    restrictedSet = latestRestricted
                )
            }
            val snapshot = withContext(Dispatchers.IO) { engine.readTelemetrySnapshot() }
            val chargerSnap = withContext(Dispatchers.IO) {
                batteryEngine.readBatteryChargerState(
                    previous = _uiState.value.batteryChargerState,
                    chargeBoosterActive = enabled
                )
            }
            _uiState.update {
                it.copy(
                    telemetry = snapshot,
                    lastBoostOutcome = outcome ?: it.lastBoostOutcome,
                    batteryChargerState = chargerSnap.copy(lastChargeBoostSummary = msg),
                    statusBannerMessage = msg
                )
            }
            if (enabled) {
                appendOptimizationLog(
                    title = "مسرّع الشحن الذكي",
                    detail = msg,
                    freedBytes = (outcome?.freedRamBytes ?: 0L) + (outcome?.clearedCacheBytes ?: 0L)
                )
            }
        }
    }

    fun selectCpuBoostProfile(profile: CpuBoostProfile) {
        viewModelScope.launch {
            prefs.setCpuBoostProfile(profile)
            applyCpuBoostInternal(profile)
        }
    }

    fun boostCpuSpeedNow() {
        val current = _uiState.value.cpuBoostState.profile
        val target = if (current == CpuBoostProfile.BALANCED) CpuBoostProfile.HIGH_SPEED else current
        viewModelScope.launch {
            prefs.setCpuBoostProfile(target)
            applyCpuBoostInternal(target)
        }
    }

    private suspend fun applyCpuBoostInternal(profile: CpuBoostProfile) {
        if (_uiState.value.cpuBoostState.isApplying) return
        _uiState.update {
            it.copy(cpuBoostState = it.cpuBoostState.copy(isApplying = true, profile = profile))
        }
        val (outcome, rootApplied) = withContext(Dispatchers.IO) {
            engine.applyCpuSpeedBoost(
                profile = profile,
                apps = _uiState.value.apps,
                protectedSet = latestProtected,
                restrictedSet = latestRestricted
            )
        }
        val snapshot = withContext(Dispatchers.IO) { engine.readTelemetrySnapshot() }
        val summary = when {
            profile == CpuBoostProfile.BALANCED ->
                if (rootApplied) "تمت استعادة تردد المعالج الافتراضي (${snapshot.cpuGovernorLabel})"
                else "تم ضبط وضع التوازن الذكي للمعالج"
            rootApplied ->
                "تم رفع تردد المعالج إلى ${profile.title} (${snapshot.cpuGovernorLabel}) وتفريغ ${outcome.trimmedProcessCount} عملية"
            else ->
                "تم تفريغ ${outcome.trimmedProcessCount} عملية خلفية وتوجيه قوة المعالج للأمام (${profile.title})"
        }
        _uiState.update {
            it.copy(
                telemetry = snapshot,
                lastBoostOutcome = outcome,
                cpuBoostState = CpuSpeedBoostState(
                    profile = profile,
                    isBoostActive = profile != CpuBoostProfile.BALANCED,
                    isApplying = false,
                    lastBoostSummary = summary
                ),
                statusBannerMessage = summary
            )
        }
        appendOptimizationLog(
            title = "مسرّع سرعة المعالج (${profile.badge})",
            detail = summary,
            freedBytes = outcome.freedRamBytes + outcome.clearedCacheBytes
        )
    }

    override fun onCleared() {
        safeResolutionTimerJob?.cancel()
        engine.builtInAdb.stopDiscovery()
        engine.builtInAdb.stopAutoClipboardMonitor()
        wifiEngine.setLowLatencyWifiLock(false)
        engine.privilegeBridge.destroy()
        fpsTracker.stop()
        super.onCleared()
    }

    fun openUsageAccessSettings() {
        if (engine.privilegeBridge.isShellPrivileged()) {
            autoUnlockRestrictedViaBridge()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !engine.hasUsageStatsPermission()) {
            _uiState.update { it.copy(showRestrictedSettingsGuide = true) }
            return
        }
        engine.openUsageAccessSettings()
    }

    fun openUsageAccessDirect() {
        _uiState.update { it.copy(showRestrictedSettingsGuide = false) }
        engine.openUsageAccessSettings()
    }

    fun openOwnAppInfoSettings() {
        _uiState.update { it.copy(showRestrictedSettingsGuide = false) }
        engine.openAppSystemInfo(getApplication<Application>().packageName)
    }

    fun dismissRestrictedSettingsGuide() {
        _uiState.update { it.copy(showRestrictedSettingsGuide = false) }
    }

    fun autoUnlockRestrictedViaBridge() {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                engine.privilegeBridge.unlockRestrictedSettingsPrivileged()
            }
            val usageNow = engine.hasUsageStatsPermission()
            _uiState.update {
                it.copy(
                    showRestrictedSettingsGuide = false,
                    hasUsageAccess = usageNow,
                    privilegeStatus = engine.privilegeBridge.refreshStatus(),
                    statusBannerMessage = if (ok || usageNow) {
                        "تم فك الإعداد المحظور وتفعيل الصلاحيات تلقائياً!"
                    } else {
                        "فعّل المحرك اللاسلكي المدمج أو افتح معلومات التطبيق -> ⋮ -> السماح بالإعدادات المحظورة"
                    }
                )
            }
        }
    }

    fun openDndSettings() = engine.openDndSettings()
    fun openAppSystemInfo(pkg: String) = engine.openAppSystemInfo(pkg)
    fun openSystemStorageSettings() = engine.openSystemStorageSettings()
    fun openBatteryOptimizationSettings() = engine.openBatteryOptimizationSettings()
    fun openBatteryUnrestrictedSettings() = engine.privilegeBridge.openBatteryUnrestrictedDialog()

    fun toggleFastSystemAnimations() {
        viewModelScope.launch {
            val enableFast = !_uiState.value.fastAnimationsActive
            val applied = withContext(Dispatchers.IO) {
                if (!engine.privilegeBridge.isShellPrivileged()) {
                    false
                } else {
                    val scale = if (enableFast) "0.5" else "1.0"
                    val blur = if (enableFast) "1" else "0"
                    val res = engine.privilegeBridge.execPrivileged(
                        """
                        settings put global window_animation_scale $scale
                        settings put global transition_animation_scale $scale
                        settings put global animator_duration_scale $scale
                        settings put global disable_window_blurs $blur 2>/dev/null
                        echo ANIM_OK
                        """.trimIndent()
                    )
                    res.success || res.output.contains("ANIM_OK")
                }
            }
            if (applied) {
                _uiState.update {
                    it.copy(
                        fastAnimationsActive = enableFast,
                        statusBannerMessage = if (enableFast) {
                            "تم تسريع حركات النظام 0.5x وإيقاف التغبيش الثقيل لتجربة 120Hz-240Hz"
                        } else {
                            "تمت استعادة سرعة حركات النظام الافتراضية (1.0x)"
                        }
                    )
                }
                appendOptimizationLog(
                    title = "مسرّع استجابة الواجهة واللمس",
                    detail = if (enableFast) "ضبط الأنيميشن 0.5x وتعطيل التغبيش" else "استعادة 1.0x",
                    freedBytes = 0L
                )
            } else {
                _uiState.update {
                    it.copy(statusBannerMessage = "فعّل المحرك اللاسلكي المدمج لتسريع حركات النظام 0.5x")
                }
            }
        }
    }

    fun forceEscalatePrivileges() {
        if (_uiState.value.isForceEscalating) return
        viewModelScope.launch {
            _uiState.update { it.copy(isForceEscalating = true, isRequestingRoot = true) }

            val rootGrantedNow = withContext(Dispatchers.IO) {
                val res = engine.requestRootAccess()
                prefs.setRootWasGranted(res)
                res
            }

            if (!rootGrantedNow) {
                withContext(Dispatchers.IO) {
                    engine.builtInAdb.tryAutoConnectKnownEndpoints(engine.privilegeBridge)
                }
            }

            var privSnap = engine.privilegeBridge.refreshStatus()
            val adbReady = privSnap.isAdbEngineConnected

            val unlockedSteps = mutableListOf<String>()
            if (rootGrantedNow || adbReady) {
                withContext(Dispatchers.IO) {
                    if (engine.privilegeBridge.unlockRestrictedSettingsPrivileged()) {
                        unlockedSteps.add("أذونات الاستخدام والإعدادات")
                    }
                    if (engine.privilegeBridge.enableFreeformSupport()) {
                        unlockedSteps.add("النوافذ الحرة Freeform")
                    }
                    wifiEngine.applyPrivilegedPrivateDns(latestWifiDnsPreset)
                }
            }

            val procs = if (rootGrantedNow) {
                withContext(Dispatchers.IO) { engine.readRootProcesses() }
            } else emptyList()

            privSnap = engine.privilegeBridge.refreshStatus()
            val snapshot = withContext(Dispatchers.IO) { engine.readTelemetrySnapshot() }

            val msg = when {
                rootGrantedNow ->
                    "تم فتح الروت (${privSnap.detectedRootManagerLabel.ifBlank { "SU" }}) وتفعيل: ${unlockedSteps.ifEmpty { listOf("النواة") }.joinToString(" + ")}"
                adbReady ->
                    "تم الربط بالمحرك اللاسلكي (ADB UID 2000) تلقائياً وتفعيل: ${unlockedSteps.ifEmpty { listOf("التحكم العميق") }.joinToString(" + ")}"
                privSnap.rootFailureReason == RootFailureReason.NO_SU_BINARY ->
                    "الهاتف بدون روت بالنظام — فعّل التصحيح اللاسلكي ليعمل المحرك اللاسلكي المدمج تلقائياً بالكامل"
                else ->
                    privSnap.rootDiagnosticMessageAr.ifBlank { "فعّل المحرك اللاسلكي المدمج أو افتح مدير الروت" }
            }

            _uiState.update {
                it.copy(
                    isForceEscalating = false,
                    isRequestingRoot = false,
                    telemetry = snapshot,
                    privilegeStatus = privSnap,
                    rootProcesses = procs,
                    hasUsageAccess = engine.hasUsageStatsPermission(),
                    statusBannerMessage = msg
                )
            }
            if (rootGrantedNow || adbReady) {
                appendOptimizationLog("ترقية الصلاحيات التلقائية", msg, 0L)
            }
        }
    }

    fun requestRootAccess() {
        if (_uiState.value.isRequestingRoot) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRequestingRoot = true) }
            val granted = withContext(Dispatchers.IO) {
                val res = engine.requestRootAccess()
                prefs.setRootWasGranted(res)
                if (res) {
                    engine.privilegeBridge.unlockRestrictedSettingsPrivileged()
                }
                res
            }
            val procs = if (granted) {
                withContext(Dispatchers.IO) { engine.readRootProcesses() }
            } else emptyList()
            val privSnap = engine.privilegeBridge.refreshStatus()
            val snapshot = withContext(Dispatchers.IO) { engine.readTelemetrySnapshot() }
            _uiState.update {
                it.copy(
                    isRequestingRoot = false,
                    telemetry = snapshot,
                    privilegeStatus = privSnap,
                    rootProcesses = procs,
                    statusBannerMessage = if (granted) {
                        "تم تفعيل صلاحية الروت (${privSnap.detectedRootManagerLabel.ifBlank { "SU" }}) وقراءة مكونات النواة"
                    } else {
                        privSnap.rootDiagnosticMessageAr.ifBlank {
                            "لم يتم تفعيل الروت — تحقق من تطبيق الروت (Magisk / KernelSU / APatch)"
                        }
                    }
                )
            }
            if (granted) {
                appendOptimizationLog("صلاحية الروت", "تفعيل الوصول الكامل للنواة والمستشعرات", 0L)
            }
        }
    }

    fun openRootManagerApp() {
        val opened = engine.privilegeBridge.openRootManagerApp()
        if (!opened) {
            _uiState.update {
                it.copy(statusBannerMessage = "لم يتم العثور على تطبيق إدارة روت مثبت (Magisk / KernelSU / APatch)")
            }
        }
    }

    fun runDiskSpeedBenchmark() {
        if (_uiState.value.isDiskBenchmarking) return
        viewModelScope.launch {
            _uiState.update { it.copy(isDiskBenchmarking = true) }
            val result = withContext(Dispatchers.IO) {
                engine.powerTools.runDiskSpeedBenchmark()
            }
            _uiState.update {
                it.copy(
                    isDiskBenchmarking = false,
                    diskBenchmarkResult = result,
                    statusBannerMessage = "سرعة الذاكرة: قراءة ${result.sequentialReadMbps.toInt()} MB/s • كتابة ${result.sequentialWriteMbps.toInt()} MB/s"
                )
            }
            appendOptimizationLog(
                title = "اختبار سرعة التخزين UFS/eMMC",
                detail = "قراءة ${result.sequentialReadMbps.toInt()} MB/s • كتابة ${result.sequentialWriteMbps.toInt()} MB/s • ${result.randomReadIops} IOPS",
                freedBytes = 0L
            )
        }
    }

    fun setSystemRefreshRateHz(hz: Int) {
        viewModelScope.launch {
            val applied = withContext(Dispatchers.IO) {
                engine.powerTools.applyDisplayRefreshRate(hz)
            }
            val tuning = withContext(Dispatchers.IO) {
                engine.powerTools.readSystemDisplayTuningState()
            }
            _uiState.update {
                it.copy(
                    displayTuningState = tuning,
                    statusBannerMessage = if (applied) {
                        if (hz <= 0) "تمت استعادة معدل التحديث التلقائي"
                        else if (hz > tuning.hardwareMaxHz) "تم تطبيق ملف Overdrive ${hz}Hz (العتاد الفيزيائي للشاشة: ${tuning.hardwareMaxHz}Hz)"
                        else "تم تثبيت تردد الشاشة على ${hz}Hz"
                    } else {
                        "يتطلب تفعيل المحرك اللاسلكي المدمج أو Root للتحكم في معدل تحديث الشاشة"
                    }
                )
            }
            if (applied) {
                appendOptimizationLog("ضبط تردد الشاشة Overdrive", if (hz <= 0) "تلقائي" else "${hz}Hz", 0L)
            }
        }
    }

    fun setSystemAnimationScale(scale: Float) {
        viewModelScope.launch {
            val disableBlurs = scale < 0.75f
            val applied = withContext(Dispatchers.IO) {
                engine.powerTools.applySystemAnimationScale(scale, disableBlurs)
            }
            val tuning = withContext(Dispatchers.IO) {
                engine.powerTools.readSystemDisplayTuningState()
            }
            _uiState.update {
                it.copy(
                    displayTuningState = tuning,
                    fastAnimationsActive = scale in 0.0f..0.75f && applied,
                    statusBannerMessage = if (applied) {
                        "تم ضبط سرعة حركات النظام إلى ${scale}x"
                    } else {
                        "يتطلب تفعيل المحرك اللاسلكي المدمج أو Root لتعديل مقياس الحركات"
                    }
                )
            }
            if (applied) {
                appendOptimizationLog("مقياس حركات النظام", "${scale}x", 0L)
            }
        }
    }

    fun toggleAppFrozen(app: ManagedAppInfo) {
        viewModelScope.launch {
            val targetFreeze = !app.isFrozen
            val ok = withContext(Dispatchers.IO) {
                engine.powerTools.setAppFrozen(app.packageName, targetFreeze)
            }
            if (ok) {
                val refreshed = withContext(Dispatchers.IO) {
                    engine.loadInstalledApps(latestProtected, latestRestricted, latestCustomGames)
                }
                _uiState.update { state ->
                    val updatedSelected = refreshed.find { it.packageName == app.packageName }
                        ?: state.selectedAppForDetails?.copy(isFrozen = targetFreeze)
                    state.copy(
                        apps = refreshed,
                        selectedAppForDetails = if (state.selectedAppForDetails?.packageName == app.packageName) updatedSelected else state.selectedAppForDetails,
                        statusBannerMessage = if (targetFreeze) "تم تجميد ${app.appName} بالكامل" else "تم إلغاء تجميد ${app.appName}"
                    )
                }
                appendOptimizationLog(
                    title = if (targetFreeze) "تجميد تطبيق" else "إلغاء تجميد تطبيق",
                    detail = app.appName,
                    freedBytes = 0L
                )
            } else {
                _uiState.update {
                    it.copy(statusBannerMessage = "يتطلب تجميد التطبيقات تفعيل المحرك اللاسلكي أو Root (وليس تطبيق نظام أساسي)")
                }
            }
        }
    }

    fun toggleAppBackgroundWakeupRestricted(app: ManagedAppInfo) {
        viewModelScope.launch {
            val targetRestrict = !app.isBackgroundRestricted
            val ok = withContext(Dispatchers.IO) {
                engine.powerTools.setAppBackgroundWakeupRestricted(app.packageName, targetRestrict)
            }
            if (ok) {
                _uiState.update { state ->
                    val updatedApps = state.apps.map {
                        if (it.packageName == app.packageName) it.copy(isBackgroundRestricted = targetRestrict) else it
                    }
                    state.copy(
                        apps = updatedApps,
                        selectedAppForDetails = state.selectedAppForDetails?.let {
                            if (it.packageName == app.packageName) it.copy(isBackgroundRestricted = targetRestrict) else it
                        },
                        statusBannerMessage = if (targetRestrict) "تم منع ${app.appName} من الاستيقاظ بالخلفية" else "تم السماح لـ ${app.appName} بالعمل بالخلفية"
                    )
                }
            } else {
                _uiState.update {
                    it.copy(statusBannerMessage = "يتطلب منع الاستيقاظ بالخلفية صلاحية المحرك اللاسلكي أو Root")
                }
            }
        }
    }

    fun shareAppApk(app: ManagedAppInfo) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                engine.powerTools.shareAppBaseApk(app)
            }
            _uiState.update {
                it.copy(
                    statusBannerMessage = if (ok) "جاري مشاركة ملف APK لـ ${app.appName}..." else "تعذر تصدير APK لهذا التطبيق"
                )
            }
        }
    }

    fun refreshRootProcesses() {
        if (!engine.isRootGranted()) return
        viewModelScope.launch {
            val procs = withContext(Dispatchers.IO) { engine.readRootProcesses() }
            _uiState.update { it.copy(rootProcesses = procs) }
        }
    }

    fun killRootProcess(pid: Int, name: String) {
        viewModelScope.launch {
            val killed = withContext(Dispatchers.IO) { engine.killRootProcess(pid) }
            if (killed) {
                val procs = withContext(Dispatchers.IO) { engine.readRootProcesses() }
                _uiState.update {
                    it.copy(
                        rootProcesses = procs,
                        statusBannerMessage = "تم إنهاء العملية $name (PID: $pid)"
                    )
                }
            } else {
                _uiState.update { it.copy(statusBannerMessage = "تعذر إنهاء العملية $name") }
            }
        }
    }

    fun openBatteryDiagnosisScreen() {
        _uiState.update { it.copy(showBatteryDiagnosisScreen = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val snapshot = engine.readTelemetrySnapshot()
            val charger = batteryEngine.readBatteryChargerState(
                previous = _uiState.value.batteryChargerState,
                chargeBoosterActive = latestChargeBoosterEnabled
            )
            val diag = batteryEngine.buildBatteryDiagnosisSnapshot(
                chargerState = charger,
                telemetry = snapshot,
                previousDiag = _uiState.value.batteryDiagnosisState
            )
            _uiState.update {
                it.copy(
                    telemetry = snapshot,
                    batteryChargerState = charger,
                    batteryDiagnosisState = diag
                )
            }
        }
    }

    fun closeBatteryDiagnosisScreen() {
        _uiState.update { it.copy(showBatteryDiagnosisScreen = false) }
    }

    fun runLiveBatteryDiagnosis() {
        if (_uiState.value.batteryDiagnosisState.isRunningLiveCheck) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    batteryDiagnosisState = it.batteryDiagnosisState.copy(
                        isRunningLiveCheck = true,
                        diagnosticProgress = 0.05f
                    )
                )
            }
            val result = withContext(Dispatchers.IO) {
                batteryEngine.runLiveBatteryHealthDiagnosis(
                    currentCharger = _uiState.value.batteryChargerState,
                    telemetry = _uiState.value.telemetry,
                    onProgress = { progress ->
                        _uiState.update { state ->
                            state.copy(
                                batteryDiagnosisState = state.batteryDiagnosisState.copy(
                                    isRunningLiveCheck = true,
                                    diagnosticProgress = progress
                                )
                            )
                        }
                    }
                )
            }
            _uiState.update {
                it.copy(
                    batteryDiagnosisState = result,
                    statusBannerMessage = "اكتمل تشخيص البطارية (${result.overallGrade.badge}) • التآكل المقدر ${result.degradationPercent}%"
                )
            }
            appendOptimizationLog(
                title = "تشخيص صحة البطارية (${result.overallGrade.badge})",
                detail = "الصحة ${result.estimatedHealthPercent}% • التآكل ${result.degradationPercent}% • الحرارة ${result.batteryTempC}°C",
                freedBytes = 0L
            )
        }
    }

    fun startBuiltInAdbDiscovery() {
        engine.builtInAdb.startAutoClipboardMonitor()
        engine.builtInAdb.startDiscovery()
        refreshRootReadiness()
    }

    fun stopBuiltInAdbDiscovery() {
        engine.builtInAdb.stopDiscovery()
    }

    fun syncAdbCodeFromClipboard(): Pair<String, Int?> {
        val res = engine.builtInAdb.syncFromClipboard()
        if (res.first.length == 6 || res.second != null) {
            _uiState.update {
                it.copy(
                    statusBannerMessage = "تم سحب رمز الاقتران والمنفذ من الحافظة تلقائياً!"
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    statusBannerMessage = "انسخ رمز الـ 6 أرقام من خيارات المطور أولاً ليتم تعبئته هنا"
                )
            }
        }
        return res
    }

    fun disconnectBuiltInAdb() {
        engine.builtInAdb.disconnect()
        _uiState.update {
            it.copy(
                privilegeStatus = engine.privilegeBridge.refreshStatus(),
                statusBannerMessage = "تم فصل جلسة المحرك اللاسلكي"
            )
        }
    }

    fun clearThermal24hHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            thermalHistoryStore.clearHistory()
            _uiState.update {
                it.copy(
                    thermalHistory24h = thermalHistoryStore.readSummary(),
                    statusBannerMessage = "تم تصفير سجل الحرارة لآخر 24 ساعة"
                )
            }
        }
    }

    fun pairBuiltInAdb(pairingCode: String, manualPort: Int?) {
        viewModelScope.launch {
            val res = engine.builtInAdb.attemptPairAndConnect(
                pairingCode = pairingCode,
                manualPort = manualPort,
                privilegeBridge = engine.privilegeBridge
            )
            val privSnap = engine.privilegeBridge.refreshStatus()
            _uiState.update {
                it.copy(
                    builtInAdbState = res,
                    privilegeStatus = privSnap,
                    statusBannerMessage = res.lastStatusMessageAr
                )
            }
        }
    }

    fun launchDeveloperOptionsSplitScreen() {
        openDeveloperOptions()
        _uiState.update {
            it.copy(statusBannerMessage = "تم فتح خيارات المطور — استخدم «شريط الربط العائم» أو فعّل «النوافذ الحرة» (Freeform)")
        }
    }

    fun triggerSystemSplitFromApp(targetPackageName: String? = null): Boolean {
        val outcome = engine.triggerSystemSplitOrFreeform(targetPackageName, isHostInMultiWindow = false)
        return outcome != SystemTelemetryEngine.SplitLaunchOutcome.NEEDS_FREEFORM_OR_DUAL_PANE
    }

    fun launchAppAsOsFreeform(packageName: String): Boolean {
        val result = engine.launchMiniAppFromOverlay(packageName)
        return if (result == SystemTelemetryEngine.MiniLaunchOutcome.LAUNCHED_SYSTEM_FREEFORM) {
            _uiState.update {
                it.copy(statusBannerMessage = "تم فتح التطبيق كنافذة أندرويد حرة منبثقة!")
            }
            true
        } else {
            _uiState.update {
                it.copy(statusBannerMessage = "فعّل «تفعيل النوافذ الحرة» في خيارات المطور أو اربط المحرك اللاسلكي لفتح النوافذ الحرة")
            }
            false
        }
    }

    fun setGlassmorphismEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setGlassmorphismEnabled(enabled) }
    }

    fun setGlassBlurIntensity(intensity: Float) {
        viewModelScope.launch { prefs.setGlassBlurIntensity(intensity) }
    }

    fun setGlassTintOpacity(opacity: Float) {
        viewModelScope.launch { prefs.setGlassTintOpacity(opacity) }
    }

    fun setGlassSpecularEdge(enabled: Boolean) {
        viewModelScope.launch { prefs.setGlassSpecularEdge(enabled) }
    }

    fun setLauncherStyle(style: LauncherStyle) {
        viewModelScope.launch { prefs.setLauncherStyle(style) }
    }

    fun launchTwoAppsSplitScreen(pkg1: String, pkg2: String) {
        val pm = getApplication<Application>().packageManager
        val i1 = pm.getLaunchIntentForPackage(pkg1) ?: return
        val i2 = pm.getLaunchIntentForPackage(pkg2) ?: return
        i1.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        i2.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        runCatching {
            getApplication<Application>().startActivity(i1)
            getApplication<Application>().startActivity(i2)
            _uiState.update { it.copy(statusBannerMessage = "تم تشغيل التطبيقين في وضع تقسيم الشاشة") }
        }
    }

    fun forceEnableSplitScreenAndFreeform() {
        viewModelScope.launch {
            val res = engine.privilegeBridge.execPrivileged(
                "settings put global enable_freeform_support 1; settings put global force_resizable_activities 1",
                timeoutMs = 4000L
            )
            if (res.success) {
                _uiState.update { it.copy(statusBannerMessage = "تم تفعيل تقسيم الشاشة والنوافذ الحرة بنجاح عبر المحرك!") }
            } else {
                openDeveloperOptions()
                _uiState.update { it.copy(statusBannerMessage = "قم بتفعيل «فرض إمكانية تغيير حجم الأنشطة» في خيارات المطور لتفعيل تقسيم الشاشة") }
            }
        }
    }

    fun refreshRootReadiness() {
        viewModelScope.launch(Dispatchers.IO) {
            val report = engine.builtInAdb.inspectRootReadiness(engine.rootAccessManager)
            _uiState.update { it.copy(rootReadiness = report) }
        }
    }

    fun runStorageTrim() {
        if (_uiState.value.isTrimmingStorage) return
        viewModelScope.launch {
            _uiState.update { it.copy(isTrimmingStorage = true) }
            val outcome = withContext(Dispatchers.IO) {
                engine.powerTools.runStorageTrimAndCacheFlush()
            }
            val snapshot = withContext(Dispatchers.IO) { engine.readTelemetrySnapshot() }
            _uiState.update {
                it.copy(
                    isTrimmingStorage = false,
                    telemetry = snapshot,
                    lastFstrimSummary = outcome.summaryAr,
                    statusBannerMessage = outcome.summaryAr
                )
            }
            appendOptimizationLog(
                title = "تحسين قطاعات التخزين (TRIM)",
                detail = outcome.summaryAr,
                freedBytes = outcome.reclaimedCacheBytes
            )
        }
    }

    fun startMultiDownload(
        url: String,
        connections: Int,
        customFileName: String? = null,
        referer: String = "",
        mimeHint: String? = null
    ) {
        val task = downloadEngine.startDownload(
            rawUrl = url,
            requestedConnections = connections,
            customFileName = customFileName,
            refererUrl = referer,
            mimeHint = mimeHint
        )
        _uiState.update {
            it.copy(
                statusBannerMessage = if (task != null) {
                    "بدأ تنزيل ${task.fileName} (${task.requestedConnections} اتصال)"
                } else {
                    "الرابط غير صالح — أدخل رابط http أو https مباشر"
                }
            )
        }
    }

    fun pauseDownload(taskId: String) {
        downloadEngine.pauseDownload(taskId)
    }

    fun resumeDownload(taskId: String) {
        downloadEngine.resumeDownload(taskId)
    }

    fun deleteDownload(taskId: String) {
        downloadEngine.deleteDownload(taskId)
    }

    fun clearCompletedDownloads() {
        downloadEngine.clearCompletedDownloads()
        _uiState.update { it.copy(statusBannerMessage = "تم مسح التنزيلات المكتملة") }
    }

    fun openDownloadedFile(task: DownloadTask) {
        val intent = downloadEngine.buildOpenIntent(task) ?: return
        val started = runCatching {
            getApplication<Application>().startActivity(intent)
            true
        }.getOrDefault(false)
        if (!started) {
            _uiState.update { it.copy(statusBannerMessage = "لا يوجد تطبيق مثبّت لفتح هذا النوع من الملفات") }
        }
    }

    fun shareDownloadedFile(task: DownloadTask) {
        val shareIntent = downloadEngine.buildShareIntent(task) ?: return
        val chooser = Intent.createChooser(shareIntent, task.fileName).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { getApplication<Application>().startActivity(chooser) }
    }

    fun handleIncomingSharedText(sharedText: String?) {
        val url = MultiConnectionDownloadEngine.normalizeDownloadUrl(sharedText.orEmpty()) ?: return
        downloadEngine.recordCapturedLink(url)
        _uiState.update {
            it.copy(
                currentTab = MainTab.DOWNLOADS,
                pendingDownloadUrl = url,
                statusBannerMessage = "تم التقاط الرابط تلقائياً في محرك IDM!"
            )
        }
    }

    fun startBatchDownloads(rawBlock: String, connections: Int) {
        val count = downloadEngine.startBatchDownloads(rawBlock, connections)
        _uiState.update {
            it.copy(
                statusBannerMessage = if (count > 0) "بدأ تنزيل $count ملفات في الطابور ($connections اتصال)"
                else "لم يتم العثور على روابط http/https صالحة"
            )
        }
    }

    fun setDownloadSpeedLimitMb(mbps: Int) {
        downloadEngine.setSpeedLimitMbPerSec(mbps)
        _uiState.update {
            it.copy(
                statusBannerMessage = if (mbps == 0) "سرعة التنزيل: غير محدودة"
                else "تم تحديد السرعة بـ $mbps MB/s"
            )
        }
    }

    fun launchFloatingMediaCatcher() {
        val app = getApplication<Application>()
        if (!FloatingGameHudService.canDrawOverlays(app)) {
            openOverlayPermissionSettings()
            _uiState.update { it.copy(statusBannerMessage = "فعّل إذن الظهور فوق التطبيقات لعرض الصائد العائم") }
            return
        }
        FloatingGameHudService.showMediaCatcherBubble(app)
        _uiState.update { it.copy(statusBannerMessage = "تم تشغيل فقاعة الصائد العائم فوق جميع التطبيقات!") }
    }

    fun applyThemeId(themeId: Int) {
        viewModelScope.launch {
            prefs.setActiveThemeId(themeId)
            val spec = ThemeCatalogEngine.getThemeById(themeId)
            prefs.setThemeMode(if (spec.isDark) "DARK" else "LIGHT")
            _uiState.update { it.copy(statusBannerMessage = "تم تطبيق السمة: ${spec.name}") }
        }
    }

    fun resetThemeToDefault() {
        viewModelScope.launch {
            prefs.setActiveThemeId(-1)
            prefs.setThemeFontOverride(null)
            prefs.setThemeNavOverride(null)
            prefs.setThemeEmojiOverride(null)
            prefs.setThemeCornerScale(null)
            prefs.setThemeGlassAlpha(null)
            _uiState.update { it.copy(statusBannerMessage = "تمت استعادة سمة A Manager الأصلية") }
        }
    }

    fun setThemeFontOverride(preset: AppFontPreset?) {
        viewModelScope.launch { prefs.setThemeFontOverride(preset) }
    }

    fun setThemeNavOverride(style: AppNavStyle?) {
        viewModelScope.launch { prefs.setThemeNavOverride(style) }
    }

    fun setThemeEmojiOverride(pack: EmojiStylePack?) {
        viewModelScope.launch { prefs.setThemeEmojiOverride(pack) }
    }

    fun setThemeCornerScale(scale: Float) {
        viewModelScope.launch { prefs.setThemeCornerScale(scale) }
    }

    fun setThemeGlassAlpha(alpha: Float) {
        viewModelScope.launch { prefs.setThemeGlassAlpha(alpha) }
    }

    fun toggleFavoriteTheme(themeId: Int) {
        viewModelScope.launch { prefs.toggleFavoriteTheme(themeId) }
    }

    fun exportThemeWallpaper(spec: GeneratedThemeSpec) {
        viewModelScope.launch(Dispatchers.IO) {
            val uri = ThemeCatalogEngine.exportThemeWallpaperToGallery(getApplication(), spec)
            _uiState.update {
                it.copy(
                    statusBannerMessage = if (uri != null) {
                        "تم حفظ خلفية السمة في المعرض (Pictures/A_Manager_Themes)!"
                    } else {
                        "تعذر حفظ الخلفية في المعرض"
                    }
                )
            }
        }
    }

    fun recordBatteryHeatmapSampleNow() {
        viewModelScope.launch(Dispatchers.IO) {
            val snap = engine.readTelemetrySnapshot()
            val charger = batteryEngine.readBatteryChargerState(
                previous = _uiState.value.batteryChargerState,
                chargeBoosterActive = latestChargeBoosterEnabled
            )
            val updated = batteryHeatmapStore.recordSample(
                batteryTempC = charger.tempCelsius,
                cpuTempC = snap.realCpuTempCelsius,
                batteryPct = charger.batteryPercent,
                healthPct = charger.estimatedHealthPercent,
                voltageMv = charger.voltageMv,
                isCharging = charger.isCharging
            )
            _uiState.update {
                it.copy(
                    telemetry = snap,
                    batteryChargerState = charger,
                    batteryHeatmap24h = updated,
                    statusBannerMessage = "تم تسجيل قراءة حقيقية في خريطة الحرارة (24 ساعة)!"
                )
            }
        }
    }

    fun clearBatteryHeatmapHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            val empty = batteryHeatmapStore.clearAll()
            _uiState.update {
                it.copy(
                    batteryHeatmap24h = empty,
                    statusBannerMessage = "تم مسح سجل خريطة الحرارة (24 ساعة)"
                )
            }
        }
    }

    fun openBuiltInSplitScreen() {
        _uiState.update {
            it.copy(
                currentTab = MainTab.SPLIT_SCREEN,
                statusBannerMessage = "تم فتح تقسيم الشاشة المزدوج داخل A Manager!"
            )
        }
    }

    fun launchInstalledApp(pkg: String) {
        val intent = getApplication<Application>().packageManager.getLaunchIntentForPackage(pkg) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { getApplication<Application>().startActivity(intent) }
    }

    fun consumePendingDownloadUrl() {
        _uiState.update { it.copy(pendingDownloadUrl = null) }
    }

    fun completeSetupWizard() {
        viewModelScope.launch {
            prefs.setSetupCompleted(true)
            _uiState.update { it.copy(showSetupWizardManually = false) }
        }
    }

    fun openSetupWizardManually() {
        _uiState.update { it.copy(showSetupWizardManually = true) }
    }

    fun openLanguagePicker() {
        _uiState.update { it.copy(showLanguagePicker = true) }
    }

    fun dismissLanguagePicker() {
        _uiState.update { it.copy(showLanguagePicker = false) }
    }

    fun launchFloatingAdbQuickPairOverDevOptions() {
        val app = getApplication<Application>()
        if (!FloatingGameHudService.canDrawOverlays(app)) {
            openOverlayPermissionSettings()
            _uiState.update {
                it.copy(statusBannerMessage = "فعّل إذن الظهور فوق التطبيقات أولاً لعرض شريط الربط العائم")
            }
            return
        }
        startBuiltInAdbDiscovery()
        FloatingGameHudService.showAdbQuickPairBar(app)
        openDeveloperOptions()
        _uiState.update {
            it.copy(statusBannerMessage = "افتح التصحيح اللاسلكي -> إقران باستخدام الرمز وأدخله في الشريط العائم!")
        }
    }
}
