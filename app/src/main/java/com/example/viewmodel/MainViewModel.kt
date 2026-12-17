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
import com.example.data.AppPreferencesRepository
import com.example.data.BatteryChargerEngine
import com.example.data.BatteryChargerState
import com.example.data.BenchmarkResult
import com.example.data.BoostOutcome
import com.example.data.CleanScanResult
import com.example.data.CpuBoostProfile
import com.example.data.CpuSpeedBoostState
import com.example.data.ExecutionReceipt
import com.example.data.FpsLiveStats
import com.example.data.FpsMeterTracker
import com.example.data.FrameGenLevel
import com.example.data.GameGraphicsConfig
import com.example.data.GameModeConfig
import com.example.data.GameModeProfile
import com.example.data.HardwareDiagnosticItem
import com.example.data.MainTab
import com.example.data.ManagedAppInfo
import com.example.data.OptimizationLogEntry
import com.example.data.OverlayPositionPreset
import com.example.data.PerformanceComponent
import com.example.data.RootProcessItem
import com.example.data.SafJunkFile
import com.example.data.SpeedTestState
import com.example.data.SystemTelemetryEngine
import com.example.data.TelemetrySnapshot
import com.example.data.ThermalAlertConfig
import com.example.data.ThermalPreset
import com.example.data.ThermalSeverity
import com.example.data.UpscaleTechMode
import com.example.data.WifiDnsPreset
import com.example.data.WifiHealthState
import com.example.data.WifiOptimizerEngine
import com.example.overlay.FloatingGameHudService
import com.example.thermal.ThermalMonitorService
import com.example.thermal.ThermalNotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    val fastAnimationsActive: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val engine = SystemTelemetryEngine(application)
    private val wifiEngine = WifiOptimizerEngine(application, engine.rootAccessManager)
    private val batteryEngine = BatteryChargerEngine(application, engine.rootAccessManager)
    private val prefs = AppPreferencesRepository(application)
    private val fpsTracker = FpsMeterTracker(application)

    private val _uiState = MutableStateFlow(SystemPulseUiState())
    val uiState: StateFlow<SystemPulseUiState> = _uiState.asStateFlow()

    val fpsStats: StateFlow<FpsLiveStats> = fpsTracker.stats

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
        fpsTracker.start()
        observePreferences()
        startLiveTelemetryLoop()
        refreshPermissionsAndApps()
        refreshOverlayPermissionState()
        loadDiagnostics()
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

                _uiState.update {
                    it.copy(
                        telemetry = snapshot,
                        hasUsageAccess = usageGranted,
                        hasDndAccess = dndGranted,
                        hasNotificationPermission = notifGranted,
                        thermalSeverity = severity,
                        wifiState = wifiSnap,
                        batteryChargerState = chargerSnap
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
            val loaded = withContext(Dispatchers.IO) {
                engine.loadInstalledApps(latestProtected, latestRestricted, latestCustomGames)
            }
            val scan = withContext(Dispatchers.IO) {
                engine.scanCleanableStorage(loaded)
            }
            _uiState.update { state ->
                state.copy(
                    apps = loaded,
                    privilegeStatus = privStatus,
                    cleanScan = scan.copy(
                        safJunkFiles = state.cleanScan.safJunkFiles,
                        safFolderLabel = state.cleanScan.safFolderLabel,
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
        _uiState.update { it.copy(currentTab = tab, selectedAppForDetails = null) }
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
            val refreshedScan = withContext(Dispatchers.IO) {
                engine.scanCleanableStorage(_uiState.value.apps)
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
            val phases = listOf(
                0.22f to "فحص الذاكرة المؤقتة للنظام...",
                0.55f to "تحليل مخلفات التطبيقات والسجلات...",
                0.82f to "فحص استهلاك الذاكرة العشوائية..."
            )
            _uiState.update {
                it.copy(
                    cleanScan = it.cleanScan.copy(
                        isScanning = true,
                        showCelebration = false,
                        cleanProgress = 0.08f,
                        scanPhaseLabel = "بدء الفحص العميق..."
                    )
                )
            }
            for ((progress, label) in phases) {
                delay(240L)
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
                engine.scanCleanableStorage(apps)
            }
            _uiState.update { state ->
                state.copy(
                    cleanScan = result.copy(
                        safJunkFiles = state.cleanScan.safJunkFiles,
                        safFolderLabel = state.cleanScan.safFolderLabel,
                        cleanProgress = 1f,
                        scanPhaseLabel = "اكتمل الفحص بنجاح"
                    )
                )
            }
        }
    }

    fun executeClean(cleanOwnCache: Boolean, trimRam: Boolean, cleanSafJunk: Boolean = true) {
        if (_uiState.value.cleanScan.isScanning || _uiState.value.cleanScan.isCleaning) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    cleanScan = it.cleanScan.copy(
                        isCleaning = true,
                        showCelebration = false,
                        cleanProgress = 0.15f,
                        scanPhaseLabel = "إزالة الملفات المؤقتة وكاش التطبيقات..."
                    )
                )
            }
            delay(220L)

            var clearedBytes = 0L
            var trimmedApps = 0
            var freedRam = 0L
            var remainingSaf = _uiState.value.cleanScan.safJunkFiles
            var usedDeepPrivilegedTrim = false

            withContext(Dispatchers.IO) {
                val beforeFree = android.os.StatFs(android.os.Environment.getDataDirectory().path).availableBytes
                if (cleanOwnCache) {
                    clearedBytes += engine.clearOwnCaches()
                    if (engine.privilegeBridge.isShellPrivileged()) {
                        usedDeepPrivilegedTrim = engine.privilegeBridge.trimAllAppCachesPrivileged()
                    }
                }
                if (cleanSafJunk && remainingSaf.isNotEmpty()) {
                    val safDeleted = engine.deleteSafJunkFiles(remainingSaf)
                    clearedBytes += safDeleted
                    remainingSaf = emptyList()
                }
                val afterFree = android.os.StatFs(android.os.Environment.getDataDirectory().path).availableBytes
                val realFsDelta = (afterFree - beforeFree).coerceAtLeast(0L)
                if (realFsDelta > clearedBytes) {
                    clearedBytes = realFsDelta
                }
            }

            _uiState.update {
                it.copy(
                    cleanScan = it.cleanScan.copy(
                        cleanProgress = 0.65f,
                        scanPhaseLabel = "تفريغ الذاكرة وتقليص الخلفية..."
                    )
                )
            }
            delay(220L)

            withContext(Dispatchers.IO) {
                if (trimRam) {
                    val outcome = engine.runSmartBoost(
                        apps = _uiState.value.apps,
                        protectedSet = latestProtected,
                        restrictedSet = latestRestricted,
                        clearOwnCache = false
                    )
                    trimmedApps = outcome.trimmedProcessCount
                    freedRam = outcome.freedRamBytes
                }
            }

            _uiState.update {
                it.copy(
                    cleanScan = it.cleanScan.copy(
                        cleanProgress = 0.95f,
                        scanPhaseLabel = "إعادة قياس المساحة الفعلية..."
                    )
                )
            }
            delay(180L)

            val refreshedApps = withContext(Dispatchers.IO) {
                engine.loadInstalledApps(latestProtected, latestRestricted, latestCustomGames)
            }
            val updatedScan = withContext(Dispatchers.IO) {
                engine.scanCleanableStorage(refreshedApps)
            }
            val snapshot = withContext(Dispatchers.IO) {
                engine.readTelemetrySnapshot()
            }

            val summaryMsg = if (usedDeepPrivilegedTrim) {
                "تم مسح كاش النظام والتطبيقات بالكامل وتقليص $trimmedApps عملية"
            } else {
                "تم تحرير $trimmedApps عملية ومسح المهملات المتاحة"
            }

            _uiState.update { state ->
                state.copy(
                    apps = refreshedApps,
                    telemetry = snapshot,
                    cleanScan = updatedScan.copy(
                        safJunkFiles = remainingSaf,
                        safFolderLabel = state.cleanScan.safFolderLabel,
                        isCleaning = false,
                        cleanProgress = 1f,
                        scanPhaseLabel = "تم التنظيف بنجاح!",
                        lastCleanedBytes = clearedBytes,
                        lastFreedRamBytes = freedRam,
                        lastTrimmedCount = trimmedApps,
                        showCelebration = true
                    ),
                    statusBannerMessage = summaryMsg
                )
            }
            appendOptimizationLog(
                title = if (usedDeepPrivilegedTrim) "تنظيف عميق (Root/Shizuku)" else "منظف المهملات",
                detail = "تنظيف الكاش والمخلفات وتقليص $trimmedApps عملية",
                freedBytes = clearedBytes + freedRam
            )
        }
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
                        scanPhaseLabel = "جاري فحص المجلد المحدد للمخلفات..."
                    )
                )
            }
            val (folderName, junkFiles) = withContext(Dispatchers.IO) {
                engine.scanSafFolderJunk(treeUri)
            }
            _uiState.update { state ->
                state.copy(
                    cleanScan = state.cleanScan.copy(
                        isScanning = false,
                        cleanProgress = 1f,
                        scanPhaseLabel = "اكتمل فحص المجلد",
                        safFolderLabel = folderName,
                        safJunkFiles = junkFiles
                    ),
                    statusBannerMessage = if (junkFiles.isEmpty()) "المجلد «$folderName» نظيف تماماً"
                    else "تم العثور على ${junkFiles.size} ملف مؤقت في «$folderName»"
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
                        clearOwnCache = cfg.autoClearCache
                    )
                }
                if (engine.privilegeBridge.isShellPrivileged()) {
                    engine.applyProGameGraphicsProfile(
                        apps = _uiState.value.apps,
                        protectedSet = tempProtected,
                        restrictedSet = latestRestricted,
                        graphicsConfig = gfx,
                        targetGamePackage = app.packageName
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

    fun requestShizukuPermission() {
        val requested = engine.privilegeBridge.requestShizukuPermission()
        if (!requested) {
            engine.privilegeBridge.openShizukuAppOrStore()
            _uiState.update {
                it.copy(statusBannerMessage = "جاري فتح أو تنزيل Shizuku لربط الجسر تلقائياً")
            }
        }
    }

    fun openShizukuApp() = engine.privilegeBridge.openShizukuAppOrStore()

    fun openDeveloperOptions() = engine.privilegeBridge.openDeveloperOptionsOrWirelessAdb()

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
                        "شغّل Shizuku أو نفّذ أمر ADB لتفعيل Freeform للنظام، وتعمل النافذة المدمجة دائماً"
                    }
                )
            }
        }
    }

    fun applyProGraphicsProfileNow() {
        viewModelScope.launch {
            val gfx = gameGraphicsConfig.value
            val (outcome, prevGov, receipt) = withContext(Dispatchers.IO) {
                engine.applyProGameGraphicsProfile(
                    apps = _uiState.value.apps,
                    protectedSet = latestProtected,
                    restrictedSet = latestRestricted,
                    graphicsConfig = gfx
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
                    statusBannerMessage = if (receipt.skippedReason == null) {
                        "تم تطبيق ${gfx.upscaleTech.label} + ${gfx.frameGenLevel.label} وتفريغ ${outcome.trimmedProcessCount} عملية"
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

    fun resetDisplayResolutionToNative() {
        viewModelScope.launch {
            prefs.setUpscaleTech(UpscaleTechMode.OFF)
            prefs.setRenderScalePercent(100)
            val ok = withContext(Dispatchers.IO) { engine.resetDisplayResolution() }
            _uiState.update {
                it.copy(
                    statusBannerMessage = if (ok) {
                        "تم إرجاع دقة الشاشة والتردد للوضع الأصلي (100%)"
                    } else {
                        "تم تعيين الدقة إلى 100% داخل التطبيق"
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
            val appliedRoot = if (engine.isRootGranted()) {
                withContext(Dispatchers.IO) {
                    engine.rootAccessManager.optimizeWifiKernelRoot(preset.hostname)
                }
            } else false
            _uiState.update {
                it.copy(
                    wifiState = it.wifiState.copy(selectedDnsPreset = preset),
                    statusBannerMessage = if (appliedRoot) {
                        "تم تطبيق DNS ${preset.badge} بالروت مباشرة"
                    } else {
                        "تم اختيار ${preset.title} — اضغط «إعداد Private DNS» لتفعيله على مستوى النظام"
                    }
                )
            }
        }
    }

    fun openSystemWifiPanel() = wifiEngine.openSystemWifiPanel()

    fun openPrivateDnsSettings() {
        val preset = latestWifiDnsPreset
        wifiEngine.copyAndOpenPrivateDnsSettings(preset)
        _uiState.update {
            it.copy(
                statusBannerMessage = "تم نسخ ${preset.hostname} — اختر Private DNS ثم الصق العنوان"
            )
        }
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
                        "فعّل Shizuku أو افتح معلومات التطبيق -> ⋮ -> السماح بالإعدادات المحظورة"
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
                            "تم تسريع حركات النظام 0.5x وإيقاف التغبيش الثقيل لتجربة 120Hz"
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
                    it.copy(statusBannerMessage = "فعّل Shizuku (بدون كمبيوتر) لتسريع حركات النظام 0.5x")
                }
            }
        }
    }

    fun requestRootAccess() {
        if (_uiState.value.isRequestingRoot) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRequestingRoot = true) }
            val granted = withContext(Dispatchers.IO) {
                val res = engine.requestRootAccess()
                if (res) {
                    engine.privilegeBridge.unlockRestrictedSettingsPrivileged()
                }
                res
            }
            val procs = if (granted) {
                withContext(Dispatchers.IO) { engine.readRootProcesses() }
            } else emptyList()
            val snapshot = withContext(Dispatchers.IO) { engine.readTelemetrySnapshot() }
            _uiState.update {
                it.copy(
                    isRequestingRoot = false,
                    telemetry = snapshot,
                    rootProcesses = procs,
                    statusBannerMessage = if (granted) {
                        "تم تفعيل صلاحية الروت (SU) وقراءة مكونات النواة"
                    } else {
                        "لم يتم العثور على صلاحية روت — يعمل التطبيق بالوضع القياسي الآمن"
                    }
                )
            }
            if (granted) {
                appendOptimizationLog("صلاحية الروت", "تفعيل الوصول الكامل للنواة والمستشعرات", 0L)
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
}
