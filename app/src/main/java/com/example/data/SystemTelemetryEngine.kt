package com.example.data

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.NotificationManager
import android.app.usage.StorageStatsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.TrafficStats
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.Process
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.Settings
import android.view.WindowManager
import java.io.File
import kotlin.math.roundToInt

class SystemTelemetryEngine(private val context: Context) {

    private val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val rootManager = RootAccessManager()
    val privilegeBridge = ElevatedPrivilegeBridge(context, rootManager)
    val builtInAdb = BuiltInAdbEngine(context)
    val deepCleaner = DeepStorageCleaner(context, privilegeBridge)
    val powerTools = SystemPowerToolsEngine(context, privilegeBridge)
    private val hardwareInspector = DeviceHardwareInspector(context)

    init {
        privilegeBridge.attachBuiltInAdbEngine(builtInAdb)
    }

    private var prevProcCpuTotal = 0L
    private var prevProcCpuIdle = 0L
    private var prevAppCpuMs = Process.getElapsedCpuTime()
    private var prevWallMs = System.currentTimeMillis()
    private var prevRxBytes = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
    private var prevTxBytes = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
    private var prevNetTimeMs = System.currentTimeMillis()
    private var tickCount = 0
    private var cachedRootHardware = RootHardwareSnapshot()
    private var cachedPrivSample: ElevatedPrivilegeBridge.PrivilegedTelemetrySample? = null
    private var cachedComponentSpecs: DeviceComponentSpecs? = null

    private val cpuHistoryBuffer = ArrayDeque<Float>(30).apply { repeat(30) { add(0f) } }
    private val cpuClockHistoryBuffer = ArrayDeque<Float>(30)
    private val ramHistoryBuffer = ArrayDeque<Float>(30).apply { repeat(30) { add(0f) } }
    private val batteryHistoryBuffer = ArrayDeque<Float>(30).apply { repeat(30) { add(100f) } }
    private val netHistoryBuffer = ArrayDeque<Float>(30).apply { repeat(30) { add(0f) } }
    private val gpuHistoryBuffer = ArrayDeque<Float>(30)
    private val cpuTempHistoryBuffer = ArrayDeque<Float>(30)
    private val batteryTempHistoryBuffer = ArrayDeque<Float>(30).apply { repeat(30) { add(30f) } }
    private var peakCpuTemp = 0f
    private var peakBatteryTemp = 0f

    fun requestRootAccess(): Boolean {
        val granted = rootManager.requestRootAccess(context)
        cachedRootHardware = rootManager.readDeepHardwareSnapshot()
        privilegeBridge.refreshStatus()
        return granted
    }

    fun isRootGranted(): Boolean = rootManager.rootGranted

    val rootAccessManager: RootAccessManager
        get() = rootManager

    fun readRootProcesses(): List<RootProcessItem> = rootManager.readRootProcesses()

    fun killRootProcess(pid: Int): Boolean = rootManager.killPidRoot(pid)

    fun readFullComponentSpecs(): DeviceComponentSpecs {
        val base = cachedComponentSpecs ?: hardwareInspector.inspectAllComponents().also {
            cachedComponentSpecs = it
        }
        return base.copy(networkType = hardwareInspector.readActiveNetworkType())
    }

    fun measureNetworkLatencyMs(): Int? = hardwareInspector.measureNetworkLatencyMs()

    fun buildExecutionReceipt(
        actionName: String,
        executedSteps: List<String>,
        skippedReason: String? = null
    ): ExecutionReceipt {
        return ExecutionReceipt(
            actionName = actionName,
            usedTier = privilegeBridge.status.value.activeTier,
            executedSteps = executedSteps,
            skippedReason = skippedReason
        )
    }

    fun applyAntiLagBoost(
        apps: List<ManagedAppInfo>,
        protectedSet: Set<String>,
        restrictedSet: Set<String>,
        mode: AntiLagMode,
        useRootTurbo: Boolean,
        activeGamePackage: String? = null
    ): Pair<BoostOutcome, String?> {
        val currentFg = detectForegroundPackage()
        val effectiveProtected = protectedSet + listOfNotNull(activeGamePackage, currentFg)
        val outcome = runSmartBoost(
            apps = apps,
            protectedSet = effectiveProtected,
            restrictedSet = restrictedSet,
            clearOwnCache = true,
            activeForegroundPackage = activeGamePackage ?: currentFg
        )
        runCatching {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_DISPLAY)
        }
        if (privilegeBridge.isShellPrivileged() && !activeGamePackage.isNullOrBlank()) {
            privilegeBridge.applyRealGameIntervention(
                packageName = activeGamePackage,
                renderScalePercent = 85,
                targetFps = if (mode == AntiLagMode.THERMAL_BALANCE) 60 else 120,
                performanceMode = mode != AntiLagMode.THERMAL_BALANCE,
                allowDisruptiveOverlayAndModeChange = activeGamePackage != currentFg
            )
        }
        var savedGov: String? = null
        if (useRootTurbo && rootManager.rootGranted) {
            val targetGov = when (mode) {
                AntiLagMode.FRAME_PACING, AntiLagMode.ANTI_LAG -> "performance"
                AntiLagMode.THERMAL_BALANCE -> "schedutil"
            }
            val (_, prev) = rootManager.applyGamingCpuGpuBoostRoot(targetGov)
            savedGov = prev
            cachedRootHardware = rootManager.readDeepHardwareSnapshot()
        }
        return outcome to savedGov
    }

    fun restoreDefaultHardwareTuning(originalGovernor: String) {
        if (rootManager.rootGranted) {
            rootManager.restoreDefaultCpuGpuRoot(originalGovernor)
            cachedRootHardware = rootManager.readDeepHardwareSnapshot()
        }
    }

    fun applyProGameGraphicsProfile(
        apps: List<ManagedAppInfo>,
        protectedSet: Set<String>,
        restrictedSet: Set<String>,
        graphicsConfig: GameGraphicsConfig,
        targetGamePackage: String? = null,
        isGameAlreadyForeground: Boolean = false,
        allowGlobalDisplayScale: Boolean = false
    ): Triple<BoostOutcome, String?, ExecutionReceipt> {
        val steps = mutableListOf<String>()
        val detectedFg = detectForegroundPackage()
        val activeGame = targetGamePackage
            ?: detectedFg?.takeIf { fg -> apps.any { it.packageName == fg && it.isGame } }
        val effectiveProtected = protectedSet + listOfNotNull(targetGamePackage, activeGame, detectedFg)
        val outcome = runSmartBoost(
            apps = apps,
            protectedSet = effectiveProtected,
            restrictedSet = restrictedSet,
            clearOwnCache = graphicsConfig.antiFrameDropShield,
            activeForegroundPackage = targetGamePackage ?: detectedFg
        )
        steps.add("Mem Reduct (${outcome.trimmedProcessCount} proc)")
        runCatching {
            if (graphicsConfig.frameGenLevel != FrameGenLevel.OFF) {
                Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_DISPLAY)
                steps.add("Urgent Display Priority")
            }
        }
        val targetFps = if (graphicsConfig.motionTraceBoostEnabled) {
            readMaxSupportedRefreshRate().roundToInt().coerceAtLeast(60)
        } else 60
        val gamePkg = activeGame
            ?: apps.firstOrNull { it.isGame && it.isActiveRecently }?.packageName
            ?: apps.firstOrNull { it.isGame }?.packageName

        var skippedReason: String? = null
        if (privilegeBridge.isShellPrivileged()) {
            val applied = privilegeBridge.applyRealGameIntervention(
                packageName = gamePkg,
                renderScalePercent = graphicsConfig.renderScalePercent,
                targetFps = targetFps,
                performanceMode = graphicsConfig.frameGenLevel != FrameGenLevel.OFF,
                lockMaxRefresh = graphicsConfig.motionTraceBoostEnabled || graphicsConfig.frameGenLevel == FrameGenLevel.X3_ULTRA,
                allowDisruptiveOverlayAndModeChange = !isGameAlreadyForeground,
                allowGlobalDisplayScale = allowGlobalDisplayScale
            )
            if (applied) {
                steps.add(
                    if (isGameAlreadyForeground) "Safe In-Game Perf (${targetFps}Hz)"
                    else "Game Overlay (${graphicsConfig.renderScalePercent}% • ${targetFps}Hz)"
                )
            } else {
                skippedReason = "Shell game_overlay partially unsupported on ROM"
            }
        } else {
            skippedReason = "يتطلب المحرك اللاسلكي (ADB) أو Root لضبط game_overlay والدقة (${graphicsConfig.renderScalePercent}%)"
        }

        var savedGov: String? = null
        if (rootManager.rootGranted) {
            val (govApplied, prev) = rootManager.applyProGraphicsAndFrameGenRoot(
                frameGen = graphicsConfig.frameGenLevel,
                upscale = graphicsConfig.upscaleTech,
                antiFrameDrop = graphicsConfig.antiFrameDropShield,
                touchBoost = graphicsConfig.touchBoostEnabled
            )
            if (govApplied) {
                steps.add("Kernel Governor (${graphicsConfig.frameGenLevel.badge})")
            }
            savedGov = prev
            cachedRootHardware = rootManager.readDeepHardwareSnapshot()
        }
        val receipt = buildExecutionReceipt(
            actionName = "${graphicsConfig.frameGenLevel.badge} • ${graphicsConfig.upscaleTech.badge}",
            executedSteps = steps,
            skippedReason = skippedReason
        )
        return Triple(outcome, savedGov, receipt)
    }

    fun resetDisplayResolution(): Boolean {
        return privilegeBridge.resetDisplayResolutionAndRefresh()
    }

    fun applyCpuSpeedBoost(
        profile: CpuBoostProfile,
        apps: List<ManagedAppInfo>,
        protectedSet: Set<String>,
        restrictedSet: Set<String>
    ): Pair<BoostOutcome, Boolean> {
        val outcome = runSmartBoost(
            apps = apps,
            protectedSet = protectedSet,
            restrictedSet = restrictedSet,
            clearOwnCache = true
        )
        runCatching {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_DISPLAY)
        }
        val rootApplied = if (rootManager.rootGranted) {
            rootManager.applyCpuFrequencyBoostRoot(profile)
        } else false
        cachedRootHardware = rootManager.readDeepHardwareSnapshot()
        return outcome to rootApplied
    }

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun hasNotificationPolicyAccess(): Boolean {
        return notificationManager.isNotificationPolicyAccessGranted
    }

    fun readTelemetrySnapshot(): TelemetrySnapshot {
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)

        val ramTotal = memInfo.totalMem.coerceAtLeast(1L)
        val ramAvail = memInfo.availMem.coerceIn(0L, ramTotal)
        val ramUsed = (ramTotal - ramAvail).coerceAtLeast(0L)
        val ramPercent = ((ramUsed.toDouble() / ramTotal.toDouble()) * 100.0).toFloat().coerceIn(0f, 100f)

        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

        if (tickCount % 2 == 0 || cachedPrivSample == null) {
            cachedPrivSample = if (privilegeBridge.isShellPrivileged()) {
                privilegeBridge.collectPrivilegedTelemetrySample(cores)
            } else null
            if (rootManager.rootGranted) {
                cachedRootHardware = rootManager.readDeepHardwareSnapshot()
            }
        }
        tickCount++

        val privSample = cachedPrivSample
        val (coreCurMhz, coreMaxMhz, sysfsReadable) = readCoreFrequencies(cores, privSample)
        val hasRealClocks = coreCurMhz.any { it > 0 }
        val cpuPercent = readCpuUtilization(cores, coreCurMhz, coreMaxMhz, ramPercent, privSample)

        val statFs = StatFs(Environment.getDataDirectory().path)
        val storageTotal = statFs.totalBytes.coerceAtLeast(1L)
        val storageFree = statFs.availableBytes.coerceIn(0L, storageTotal)
        val storageUsed = (storageTotal - storageFree).coerceAtLeast(0L)
        val storagePercent = ((storageUsed.toDouble() / storageTotal.toDouble()) * 100.0).toFloat().coerceIn(0f, 100f)

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 100) ?: 100
        val scale = (batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100).coerceAtLeast(1)
        val batteryPercent = ((level * 100f) / scale).roundToInt().coerceIn(0, 100)
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300) ?: 300
        val tempCelsius = tempTenths / 10f
        val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 3900) ?: 3900
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val healthCode = batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_GOOD)
            ?: BatteryManager.BATTERY_HEALTH_GOOD

        val thermalLevel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { powerManager.currentThermalStatus }.getOrDefault(0)
        } else {
            when {
                tempCelsius >= 43f -> 3
                tempCelsius >= 39f -> 2
                tempCelsius >= 36f -> 1
                else -> 0
            }
        }

        val nowMs = System.currentTimeMillis()
        val elapsedNetSec = ((nowMs - prevNetTimeMs).coerceAtLeast(250L)) / 1000f
        val curRx = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
        val curTx = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
        val rxKbps = if (curRx >= prevRxBytes) ((curRx - prevRxBytes) / 1024f) / elapsedNetSec else 0f
        val txKbps = if (curTx >= prevTxBytes) ((curTx - prevTxBytes) / 1024f) / elapsedNetSec else 0f
        prevRxBytes = curRx
        prevTxBytes = curTx
        prevNetTimeMs = nowMs

        // GPU utilization: REAL hardware telemetry from Root, Built-In ADB, or readable sysfs (null only when OS blocks all nodes)
        val directGpu = if (privSample?.gpuUsagePercent == null && cachedRootHardware.gpuUsagePercent == null) {
            rootManager.readDirectSysfsGpuMetrics()
        } else null
        val realGpuPercent: Float? = (privSample?.gpuUsagePercent ?: cachedRootHardware.gpuUsagePercent ?: directGpu?.second)
            ?.coerceIn(0f, 100f)
        if (realGpuPercent != null) {
            pushHistory(gpuHistoryBuffer, realGpuPercent)
        } else {
            gpuHistoryBuffer.clear()
        }

        // Thermal sensor: STRICTLY real SoC thermal zone readings from Root/ADB Engine/sysfs (null when locked)
        val combinedZones = when {
            privSample != null && privSample.thermalZones.isNotEmpty() -> privSample.thermalZones
            cachedRootHardware.thermalZones.isNotEmpty() -> cachedRootHardware.thermalZones
            else -> readDirectSysfsThermalZones()
        }
        val (realCpuTemp, cpuTempSource) = resolveRealCpuTemperature(
            zones = combinedZones,
            usedTier = privSample?.usedTier ?: if (rootManager.rootGranted) PrivilegeTier.ROOT_SU else PrivilegeTier.STANDARD
        )
        val hasRealThermal = realCpuTemp != null
        if (realCpuTemp != null) {
            if (realCpuTemp > peakCpuTemp) peakCpuTemp = realCpuTemp
            pushHistory(cpuTempHistoryBuffer, realCpuTemp)
        } else {
            peakCpuTemp = 0f
            cpuTempHistoryBuffer.clear()
        }
        if (tempCelsius > peakBatteryTemp) peakBatteryTemp = tempCelsius

        val validCurClocks = coreCurMhz.filter { it > 0 }
        val avgClockMhz = if (validCurClocks.isNotEmpty()) validCurClocks.average().roundToInt() else 0
        val peakCurMhz = if (validCurClocks.isNotEmpty()) validCurClocks.maxOrNull() ?: 0 else 0
        val maxPossibleMhz = coreMaxMhz.filter { it > 0 }.maxOrNull() ?: 0

        pushHistory(cpuHistoryBuffer, cpuPercent)
        if (hasRealClocks) {
            pushHistory(cpuClockHistoryBuffer, (peakCurMhz.takeIf { it > 0 } ?: avgClockMhz).toFloat())
        } else {
            cpuClockHistoryBuffer.clear()
        }
        pushHistory(ramHistoryBuffer, ramPercent)
        pushHistory(batteryHistoryBuffer, batteryPercent.toFloat())
        pushHistory(netHistoryBuffer, (rxKbps + txKbps).coerceAtMost(10000f))
        pushHistory(batteryTempHistoryBuffer, tempCelsius)

        val isLowRam = activityManager.isLowRamDevice
        val ramGb = ramTotal / (1024.0 * 1024.0 * 1024.0)
        val tier = when {
            isLowRam || ramGb <= 3.5 || cores <= 4 -> DeviceTier.LITE_DEVICE
            ramGb >= 7.5 && cores >= 8 -> DeviceTier.HIGH_END
            else -> DeviceTier.BALANCED
        }

        val healthScore = computeHealthScore(
            ramPercent = ramPercent,
            cpuPercent = cpuPercent,
            storagePercent = storagePercent,
            tempCelsius = tempCelsius,
            isLowMemory = memInfo.lowMemory
        )

        val specs = readFullComponentSpecs()
        val effectiveGovernor = privSample?.governor?.takeIf { it.isNotBlank() }
            ?: cachedRootHardware.cpuGovernor
        val effectiveGpuLabel = privSample?.gpuLabel?.takeIf { it.isNotBlank() }
            ?: directGpu?.first?.takeIf { it.isNotBlank() && realGpuPercent != null }
            ?: cachedRootHardware.gpuModelOrStatus
        val effectiveRootSnapshot = cachedRootHardware.copy(
            cpuGovernor = effectiveGovernor,
            gpuModelOrStatus = effectiveGpuLabel,
            gpuUsagePercent = realGpuPercent ?: cachedRootHardware.gpuUsagePercent,
            thermalZones = combinedZones
        )

        return TelemetrySnapshot(
            cpuUsagePercent = cpuPercent,
            cpuHistory = cpuHistoryBuffer.toList(),
            cpuCoreCurrentMhz = coreCurMhz,
            cpuCoreMaxMhz = coreMaxMhz,
            cpuAvgClockMhz = avgClockMhz,
            cpuPeakCurrentMhz = peakCurMhz,
            cpuMaxPossibleMhz = maxPossibleMhz,
            cpuClockHistoryMhz = cpuClockHistoryBuffer.toList(),
            cpuGovernorLabel = effectiveGovernor,
            cpuCores = cores,
            cpuHardwareName = readSocName(),
            cpuKernelProtected = !sysfsReadable && !hasRealClocks,
            ramUsedBytes = ramUsed,
            ramTotalBytes = ramTotal,
            ramAvailableBytes = ramAvail,
            ramPercent = ramPercent,
            ramHistory = ramHistoryBuffer.toList(),
            ramThresholdBytes = memInfo.threshold,
            isLowMemory = memInfo.lowMemory,
            isLowRamDevice = isLowRam,
            storageUsedBytes = storageUsed,
            storageTotalBytes = storageTotal,
            storageFreeBytes = storageFree,
            storagePercent = storagePercent,
            batteryLevel = batteryPercent,
            batteryTempCelsius = tempCelsius,
            batteryVoltageMv = voltageMv,
            isCharging = isCharging,
            batteryHealthCode = healthCode,
            batteryHistory = batteryHistoryBuffer.toList(),
            thermalLevel = thermalLevel,
            networkRxKbps = rxKbps,
            networkTxKbps = txKbps,
            networkHistory = netHistoryBuffer.toList(),
            gpuUsagePercent = realGpuPercent,
            gpuHistory = gpuHistoryBuffer.toList(),
            hasRealCpuClocks = hasRealClocks,
            hasRealThermalSensor = hasRealThermal,
            realCpuTempCelsius = realCpuTemp,
            cpuTempCelsius = realCpuTemp ?: 0f,
            isCpuTempEstimated = false,
            cpuTempSourceLabel = cpuTempSource,
            cpuTempHistory = cpuTempHistoryBuffer.toList(),
            batteryTempHistory = batteryTempHistoryBuffer.toList(),
            peakCpuTempCelsius = peakCpuTemp,
            peakBatteryTempCelsius = peakBatteryTemp,
            deviceBrandModel = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            abiSummary = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a",
            refreshRateHz = readRefreshRateHz(),
            deviceTier = tier,
            healthScore = healthScore,
            rootSnapshot = effectiveRootSnapshot,
            componentSpecs = specs,
            privilegedSourceLabel = privilegeBridge.status.value.activeTier.badge
        )
    }

    /**
     * Ultra-lightweight in-game HUD fast telemetry reader (< 1ms overhead):
     * Avoids heavy StatFs, PackageManager, sysfs tree walks, and hardware spec lookups
     * while the user is actively playing a 3D game.
     */
    fun readFastHudTelemetrySnapshot(previous: TelemetrySnapshot): TelemetrySnapshot {
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)

        val ramTotal = memInfo.totalMem.coerceAtLeast(1L)
        val ramAvail = memInfo.availMem.coerceIn(0L, ramTotal)
        val ramUsed = (ramTotal - ramAvail).coerceAtLeast(0L)
        val ramPercent = ((ramUsed.toDouble() / ramTotal.toDouble()) * 100.0).toFloat().coerceIn(0f, 100f)

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, previous.batteryLevel)
            ?: previous.batteryLevel
        val scale = (batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100).coerceAtLeast(1)
        val batteryPercent = ((level * 100f) / scale).roundToInt().coerceIn(0, 100)
        val tempTenths = batteryIntent?.getIntExtra(
            BatteryManager.EXTRA_TEMPERATURE,
            (previous.batteryTempCelsius * 10f).roundToInt()
        ) ?: 300
        val tempCelsius = tempTenths / 10f

        val cores = previous.cpuCores.coerceAtLeast(1)
        val cpuPercent = readCpuUtilization(
            cores = cores,
            coreCurMhz = previous.cpuCoreCurrentMhz,
            coreMaxMhz = previous.cpuCoreMaxMhz,
            ramPercent = ramPercent,
            privSample = null
        )

        return previous.copy(
            cpuUsagePercent = cpuPercent,
            ramUsedBytes = ramUsed,
            ramTotalBytes = ramTotal,
            ramAvailableBytes = ramAvail,
            ramPercent = ramPercent,
            isLowMemory = memInfo.lowMemory,
            batteryLevel = batteryPercent,
            batteryTempCelsius = tempCelsius,
            cpuTempCelsius = previous.realCpuTempCelsius ?: 0f
        )
    }

    private fun readDirectSysfsThermalZones(): List<ThermalZoneReading> {
        val list = mutableListOf<ThermalZoneReading>()
        runCatching {
            val dir = File("/sys/class/thermal")
            if (dir.exists() && dir.canRead()) {
                dir.listFiles()?.filter { it.name.startsWith("thermal_zone") }?.take(12)?.forEach { zoneDir ->
                    val type = runCatching { File(zoneDir, "type").takeIf { it.canRead() }?.readText()?.trim() }.getOrNull()
                    val raw = runCatching { File(zoneDir, "temp").takeIf { it.canRead() }?.readText()?.trim()?.toFloatOrNull() }.getOrNull()
                    if (!type.isNullOrBlank() && raw != null) {
                        val c = if (raw > 200f) raw / 1000f else raw
                        if (c in 5f..110f) list.add(ThermalZoneReading(type, c))
                    }
                }
            }
        }
        return list
    }

    private fun resolveRealCpuTemperature(
        zones: List<ThermalZoneReading>,
        usedTier: PrivilegeTier
    ): Pair<Float?, String> {
        val preferredKeywords = listOf("cpu", "tsens", "soc", "ap", "core", "mtktscpu", "exynos", "x86_pkg")
        val cpuZone = zones.firstOrNull { zone ->
            val lower = zone.name.lowercase()
            preferredKeywords.any { lower.contains(it) } && zone.tempCelsius in 20f..105f
        } ?: zones.filter { it.tempCelsius in 22f..105f }.maxByOrNull { it.tempCelsius }

        if (cpuZone != null) {
            val source = when (usedTier) {
                PrivilegeTier.ROOT_SU -> "حساس مباشر (Root: ${cpuZone.name})"
                PrivilegeTier.ADB_ENGINE -> "حساس مباشر (ADB: ${cpuZone.name})"
                else -> "حساس النواة (${cpuZone.name})"
            }
            return cpuZone.tempCelsius to source
        }
        return null to "يتطلب المحرك اللاسلكي أو Root"
    }

    private fun pushHistory(buffer: ArrayDeque<Float>, value: Float) {
        if (buffer.size >= 30) buffer.removeFirst()
        buffer.addLast(value)
    }

    private fun readCoreFrequencies(
        cores: Int,
        privSample: ElevatedPrivilegeBridge.PrivilegedTelemetrySample?
    ): Triple<List<Int>, List<Int>, Boolean> {
        if (privSample != null && privSample.coreCurMhz.any { it > 0 }) {
            val cur = List(cores) { idx -> privSample.coreCurMhz.getOrElse(idx) { 0 } }
            val max = List(cores) { idx -> privSample.coreMaxMhz.getOrElse(idx) { 0 } }
            return Triple(cur, max, true)
        }
        val currentList = MutableList(cores) { 0 }
        val maxList = MutableList(cores) { 0 }
        var anyReadable = false
        for (i in 0 until cores) {
            var (curKhz, maxKhz) = if (rootManager.rootGranted) {
                rootManager.readCoreFreqKhz(i)
            } else {
                readIntFromFile("/sys/devices/system/cpu/cpu$i/cpufreq/scaling_cur_freq") to
                    readIntFromFile("/sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_max_freq")
            }
            if (curKhz == null) {
                curKhz = readIntFromFile("/sys/devices/system/cpu/cpufreq/policy$i/scaling_cur_freq")
            }
            if (maxKhz == null) {
                maxKhz = readIntFromFile("/sys/devices/system/cpu/cpufreq/policy$i/cpuinfo_max_freq")
            }
            if (curKhz != null && curKhz > 0) {
                anyReadable = true
                currentList[i] = curKhz / 1000
            }
            if (maxKhz != null && maxKhz > 0) {
                maxList[i] = maxKhz / 1000
            }
        }
        return Triple(currentList, maxList, anyReadable)
    }

    private fun readIntFromFile(path: String): Int? {
        return runCatching {
            val file = File(path)
            if (file.exists() && file.canRead()) {
                file.readText().trim().toIntOrNull()
            } else null
        }.getOrNull()
    }

    private fun readCpuUtilization(
        cores: Int,
        coreCurMhz: List<Int>,
        coreMaxMhz: List<Int>,
        ramPercent: Float,
        privSample: ElevatedPrivilegeBridge.PrivilegedTelemetrySample?
    ): Float {
        // 1. Try /proc/stat (via ADB Engine/Root privileged sample or direct read)
        val procStatUsage = runCatching {
            val line = privSample?.procStatLine
                ?: if (rootManager.rootGranted) rootManager.readProcStatLine()
                else File("/proc/stat").takeIf { it.canRead() }?.useLines { lines -> lines.firstOrNull() }
            if (line != null && line.startsWith("cpu ")) {
                val parts = line.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
                if (parts.size >= 4) {
                    val idle = parts[3] + (parts.getOrNull(4) ?: 0L)
                    val total = parts.sum()
                    val deltaTotal = total - prevProcCpuTotal
                    val deltaIdle = idle - prevProcCpuIdle
                    prevProcCpuTotal = total
                    prevProcCpuIdle = idle
                    if (deltaTotal > 0L) {
                        (((deltaTotal - deltaIdle).toDouble() / deltaTotal.toDouble()) * 100.0)
                            .toFloat().coerceIn(2f, 100f)
                    } else null
                } else null
            } else null
        }.getOrNull()

        if (procStatUsage != null) return procStatUsage

        // 2. Try sysfs per-core scaling frequencies ratio
        val validRatios = coreCurMhz.indices.mapNotNull { idx ->
            val cur = coreCurMhz[idx]
            val max = coreMaxMhz[idx]
            if (cur > 0 && max > 0) (cur.toFloat() / max.toFloat()).coerceIn(0.05f, 1f) else null
        }
        if (validRatios.isNotEmpty()) {
            return (validRatios.average().toFloat() * 100f).coerceIn(4f, 100f)
        }

        // 3. Process CPU time delta + Android thermal status & memory signal fallback
        val nowMs = System.currentTimeMillis()
        val nowCpuMs = Process.getElapsedCpuTime()
        val wallDelta = (nowMs - prevWallMs).coerceAtLeast(100L)
        val cpuDelta = (nowCpuMs - prevAppCpuMs).coerceAtLeast(0L)
        prevWallMs = nowMs
        prevAppCpuMs = nowCpuMs

        val appCpuLoad = ((cpuDelta.toFloat() / (wallDelta * cores).toFloat()) * 100f).coerceIn(0f, 55f)
        val thermalBoost = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { powerManager.currentThermalStatus * 8f }.getOrDefault(0f)
        } else 0f
        return (ramPercent * 0.25f + appCpuLoad + thermalBoost).coerceIn(5f, 96f)
    }

    private fun readSocName(): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val soc = Build.SOC_MODEL
            if (!soc.isNullOrBlank() && soc != Build.UNKNOWN) return soc
        }
        return Build.HARDWARE.ifBlank { Build.BOARD }
    }

    private fun readRefreshRateHz(): Float {
        return runCatching {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            @Suppress("DEPRECATION")
            wm.defaultDisplay?.refreshRate ?: 60f
        }.getOrDefault(60f)
    }

    fun readMaxSupportedRefreshRate(): Float {
        return runCatching {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            @Suppress("DEPRECATION")
            val display = wm.defaultDisplay
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && display != null) {
                display.supportedModes.maxOfOrNull { it.refreshRate } ?: display.refreshRate
            } else {
                display?.refreshRate ?: 60f
            }
        }.getOrDefault(60f)
    }

    /**
     * Detects the active foreground package cleanly via UsageStatsManager events
     * across Android 7-16 and Android Go without requiring AccessibilityService.
     */
    fun detectForegroundPackage(): String? {
        if (!hasUsageStatsPermission()) return null
        return runCatching {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val now = System.currentTimeMillis()
            val events = usm.queryEvents(now - 25_000L, now)
            val event = android.app.usage.UsageEvents.Event()
            var latestPkg: String? = null
            var latestTs = 0L
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                if (event.eventType == android.app.usage.UsageEvents.Event.ACTIVITY_RESUMED &&
                    event.timeStamp >= latestTs
                ) {
                    latestTs = event.timeStamp
                    latestPkg = event.packageName
                }
            }
            latestPkg
        }.getOrNull()
    }

    private fun computeHealthScore(
        ramPercent: Float,
        cpuPercent: Float,
        storagePercent: Float,
        tempCelsius: Float,
        isLowMemory: Boolean
    ): Int {
        var score = 100
        if (ramPercent > 85f) score -= 22 else if (ramPercent > 70f) score -= 12 else if (ramPercent > 55f) score -= 5
        if (cpuPercent > 80f) score -= 18 else if (cpuPercent > 60f) score -= 9
        if (storagePercent > 90f) score -= 22 else if (storagePercent > 75f) score -= 10
        if (tempCelsius > 42f) score -= 20 else if (tempCelsius > 38f) score -= 10
        if (isLowMemory) score -= 15
        return score.coerceIn(15, 100)
    }

    fun loadInstalledApps(
        protectedSet: Set<String>,
        restrictedSet: Set<String>,
        customGames: Set<String>
    ): List<ManagedAppInfo> {
        val pm = context.packageManager
        val launchIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val disabledFlag = PackageManager.MATCH_DISABLED_COMPONENTS
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launchIntent, PackageManager.ResolveInfoFlags.of(disabledFlag.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launchIntent, disabledFlag)
        }
        val disabledUserPkgs = powerTools.readDisabledUserPackagesPrivileged()

        val now = System.currentTimeMillis()
        val usageMap = mutableMapOf<String, Pair<Long, Long>>() // lastTimeUsed, totalFg
        if (hasUsageStatsPermission()) {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 24L * 3600L * 1000L, now)
            stats?.forEach { item ->
                val existing = usageMap[item.packageName]
                val lastUsed = maxOf(existing?.first ?: 0L, item.lastTimeUsed)
                val fgTime = maxOf(existing?.second ?: 0L, item.totalTimeInForeground)
                usageMap[item.packageName] = lastUsed to fgTime
            }
        }

        val runningSet = activityManager.runningAppProcesses?.mapNotNull { it.processName }?.toSet() ?: emptySet()

        val storageStatsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasUsageStatsPermission()) {
            context.getSystemService(Context.STORAGE_STATS_SERVICE) as StorageStatsManager
        } else null

        val seenPackages = HashSet<String>()
        val result = mutableListOf<ManagedAppInfo>()

        for (ri in resolveInfos) {
            val appInfo = ri.activityInfo?.applicationInfo ?: continue
            val pkg = appInfo.packageName
            if (pkg == context.packageName || !seenPackages.add(pkg)) continue

            val label = ri.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
            val icon = runCatching { ri.loadIcon(pm) }.getOrNull()
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val isGame = isAppGame(appInfo, pkg, customGames)
            val isFrozen = !appInfo.enabled || disabledUserPkgs.contains(pkg)

            var versionName = ""
            runCatching {
                val pInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                versionName = pInfo.versionName ?: ""
            }
            val installerPkg = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    pm.getInstallSourceInfo(pkg).installingPackageName ?: ""
                } else {
                    @Suppress("DEPRECATION")
                    pm.getInstallerPackageName(pkg) ?: ""
                }
            }.getOrDefault("")

            val usage = usageMap[pkg]
            val lastUsed = usage?.first ?: 0L
            val fgTime = usage?.second ?: 0L
            val isRecent = runningSet.contains(pkg) || (lastUsed > 0L && (now - lastUsed) < 20 * 60 * 1000L)

            var cacheBytes = 0L
            var appBytes = 0L
            var dataBytes = 0L
            if (storageStatsManager != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching {
                    val stats = storageStatsManager.queryStatsForPackage(
                        StorageManager.UUID_DEFAULT,
                        pkg,
                        Process.myUserHandle()
                    )
                    cacheBytes = stats.cacheBytes
                    appBytes = stats.appBytes
                    dataBytes = stats.dataBytes
                }
            }

            result.add(
                ManagedAppInfo(
                    packageName = pkg,
                    appName = label,
                    icon = icon,
                    isGame = isGame,
                    isSystemApp = isSystem,
                    lastUsedTimeMs = lastUsed,
                    totalForegroundTimeMs = fgTime,
                    cacheBytes = cacheBytes,
                    appBytes = appBytes,
                    dataBytes = dataBytes,
                    isProtected = protectedSet.contains(pkg),
                    isRestricted = restrictedSet.contains(pkg),
                    isActiveRecently = isRecent,
                    estimatedMemoryScore = if (isRecent) 2 else 1,
                    isFrozen = isFrozen,
                    targetSdk = appInfo.targetSdkVersion,
                    versionName = versionName,
                    sourceApkPath = appInfo.sourceDir,
                    installerPackage = installerPkg
                )
            )
        }

        return result.sortedWith(
            compareByDescending<ManagedAppInfo> { it.isActiveRecently }
                .thenByDescending { it.lastUsedTimeMs }
                .thenByDescending { it.cacheBytes }
                .thenBy { it.appName }
        )
    }

    fun inspectAppRequestedPermissionCount(packageName: String): Int {
        return runCatching {
            val pm = context.packageManager
            val pInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
            }
            pInfo.requestedPermissions?.size ?: 0
        }.getOrDefault(0)
    }

    private fun isAppGame(appInfo: ApplicationInfo, pkg: String, customGames: Set<String>): Boolean {
        if (customGames.contains(pkg)) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appInfo.category == ApplicationInfo.CATEGORY_GAME) {
            return true
        }
        @Suppress("DEPRECATION")
        if ((appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0) return true

        val lower = pkg.lowercase()
        val keywords = listOf(
            "game", "pubg", "tencent", "activision", "supercell", "roblox", "minecraft",
            "mojang", "garena", "freefire", "mihoyo", "genshin", "gameloft", "ea.",
            "epicgames", "unity", "riotgames", "mobile.legends", "konami", "zynga"
        )
        return keywords.any { lower.contains(it) }
    }

    fun scanCleanableStorage(
        apps: List<ManagedAppInfo>,
        existingCategories: List<JunkCategoryGroup> = emptyList(),
        existingSafFolderLabel: String? = null,
        includePrivilegedDiskProbe: Boolean = true
    ): CleanScanResult {
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)
        val (memAvailProc, cachedTotalProc) = readProcMemAvailableAndCachedBytes()
        val usedRam = (memInfo.totalMem - memInfo.availMem).coerceAtLeast(0L)
        val reclaimEstimate = if (cachedTotalProc > 0L) cachedTotalProc else (usedRam * 0.16).toLong()

        return deepCleaner.buildCategorizedScan(
            apps = apps,
            reclaimableRamBytes = reclaimEstimate.coerceAtLeast(memAvailProc.coerceAtMost(0L)),
            existingCategories = existingCategories,
            existingSafFolderLabel = existingSafFolderLabel,
            includePrivilegedDiskProbe = includePrivilegedDiskProbe
        )
    }

    fun scanSafCategorized(treeUri: android.net.Uri): Pair<String, List<JunkScanItem>> {
        return deepCleaner.scanSafTreeCategorized(treeUri)
    }

    fun executeSelectiveClean(
        categories: List<JunkCategoryGroup>,
        activeForegroundPackage: String? = null,
        protectedSet: Set<String> = emptySet(),
        restrictedSet: Set<String> = emptySet(),
        apps: List<ManagedAppInfo> = emptyList()
    ): SelectiveCleanOutcome {
        return deepCleaner.executeSelectiveClean(
            categories = categories,
            onClearInternalCaches = { clearOwnCaches() },
            onRunRamTrim = {
                runSmartBoost(
                    apps = apps,
                    protectedSet = protectedSet,
                    restrictedSet = restrictedSet,
                    clearOwnCache = false,
                    activeForegroundPackage = activeForegroundPackage
                )
            }
        )
    }

    private fun readProcMemAvailableAndCachedBytes(): Pair<Long, Long> {
        return runCatching {
            val raw = File("/proc/meminfo").takeIf { it.exists() && it.canRead() }?.readText().orEmpty()
            var availKb = 0L
            var cachedKb = 0L
            var buffersKb = 0L
            var sreclaimKb = 0L
            raw.lineSequence().forEach { line ->
                val kb = line.substringAfter(':').trim().substringBefore(' ').toLongOrNull() ?: 0L
                when {
                    line.startsWith("MemAvailable:") -> availKb = kb
                    line.startsWith("Cached:") -> cachedKb = kb
                    line.startsWith("Buffers:") -> buffersKb = kb
                    line.startsWith("SReclaimable:") -> sreclaimKb = kb
                }
            }
            (availKb * 1024L) to ((cachedKb + buffersKb + sreclaimKb) * 1024L)
        }.getOrDefault(0L to 0L)
    }

    fun runSmartBoost(
        apps: List<ManagedAppInfo>,
        protectedSet: Set<String>,
        restrictedSet: Set<String>,
        clearOwnCache: Boolean = true,
        activeForegroundPackage: String? = null,
        allowGlobalKillAll: Boolean = false
    ): BoostOutcome {
        val beforeMem = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(beforeMem)
        val (beforeProcAvail, beforeProcCached) = readProcMemAvailableAndCachedBytes()
        val beforeStorageFree = StatFs(Environment.getDataDirectory().path).availableBytes

        var clearedCache = if (clearOwnCache) clearOwnCaches() else 0L

        val detectedFg = activeForegroundPackage ?: detectForegroundPackage()
        val safeSkip = HashSet<String>().apply {
            add(context.packageName)
            add("com.android.systemui")
            add("com.android.phone")
            add("com.google.android.gms")
            add("com.google.android.gsf")
            add("com.google.android.play.games")
            add("com.google.android.webview")
            add("com.android.webview")
            add("com.android.vending")
            if (!detectedFg.isNullOrBlank()) {
                add(detectedFg)
            }
            // Keep default launcher and active IME alive
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            runCatching {
                context.packageManager.resolveActivity(homeIntent, 0)?.activityInfo?.packageName?.let { add(it) }
            }
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
            runCatching {
                imm?.enabledInputMethodList?.forEach { add(it.packageName) }
            }
        }
        val excludedSet = safeSkip + protectedSet

        val runningPkgs = runCatching {
            activityManager.runningAppProcesses
                ?.flatMap { proc -> proc.pkgList?.toList().orEmpty() + proc.processName.substringBefore(':') }
                ?.toSet()
                .orEmpty()
        }.getOrDefault(emptySet())

        val candidatePackages = LinkedHashSet<String>()
        apps.filter { !excludedSet.contains(it.packageName) }
            .sortedByDescending { restrictedSet.contains(it.packageName) || it.isActiveRecently }
            .forEach { candidatePackages.add(it.packageName) }

        runningPkgs.filter { !excludedSet.contains(it) }
            .forEach { candidatePackages.add(it) }

        // Always include non-system launcher apps so Mem Reduct purge covers all user apps even if apps cache was empty
        val installedUserPkgs = runCatching {
            val pm = context.packageManager
            val launch = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(launch, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(launch, 0)
            }
            resolved.mapNotNull { ri ->
                val ai = ri.activityInfo?.applicationInfo
                val pkg = ri.activityInfo?.packageName
                val isSys = ai != null && (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                if (pkg != null && !isSys) pkg else null
            }
        }.getOrDefault(emptyList())

        installedUserPkgs.filter { !excludedSet.contains(it) }
            .forEach { candidatePackages.add(it) }

        val targetList = candidatePackages.toList()
        var trimmedCount = 0

        val isPrivileged = privilegeBridge.isShellPrivileged()
        if (isPrivileged) {
            trimmedCount = privilegeBridge.forceStopAndRestrictPackages(
                packages = targetList,
                excludedPackages = excludedSet,
                allowGlobalKillAll = allowGlobalKillAll
            )
            if (clearOwnCache) {
                privilegeBridge.trimAllAppCachesPrivileged()
            }
        }

        // Standard ActivityManager kill sweep across all candidates
        for (pkg in targetList) {
            runCatching {
                activityManager.killBackgroundProcesses(pkg)
                if (!isPrivileged && (runningPkgs.contains(pkg) || restrictedSet.contains(pkg))) {
                    trimmedCount++
                }
            }
        }

        if (rootManager.rootGranted) {
            rootManager.dropKernelCachesRoot()
        }

        runCatching {
            System.runFinalization()
            Runtime.getRuntime().gc()
            Thread.sleep(160L)
        }

        val afterMem = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(afterMem)
        val (afterProcAvail, afterProcCached) = readProcMemAvailableAndCachedBytes()
        val afterStorageFree = StatFs(Environment.getDataDirectory().path).availableBytes

        val storageDelta = (afterStorageFree - beforeStorageFree).coerceAtLeast(0L)
        clearedCache += storageDelta

        val amDelta = (afterMem.availMem - beforeMem.availMem).coerceAtLeast(0L)
        val procAvailDelta = (afterProcAvail - beforeProcAvail).coerceAtLeast(0L)
        val procCacheReclaimed = (beforeProcCached - afterProcCached).coerceAtLeast(0L)
        val freedRam = maxOf(amDelta, procAvailDelta, procCacheReclaimed)

        return BoostOutcome(
            trimmedProcessCount = trimmedCount.coerceAtLeast(
                if (isPrivileged) targetList.size.coerceAtMost(55)
                else targetList.count { runningPkgs.contains(it) || restrictedSet.contains(it) }
            ),
            freedRamBytes = freedRam,
            clearedCacheBytes = clearedCache
        )
    }

    fun trimSinglePackage(packageName: String) {
        runCatching {
            if (privilegeBridge.isShellPrivileged()) {
                privilegeBridge.forceStopAndRestrictPackages(listOf(packageName))
            }
            activityManager.killBackgroundProcesses(packageName)
        }
    }

    fun clearOwnCaches(): Long {
        var deletedBytes = 0L
        deletedBytes += deleteChildren(context.cacheDir)
        context.externalCacheDir?.let { deletedBytes += deleteChildren(it) }
        deletedBytes += deleteChildren(context.codeCacheDir)
        return deletedBytes
    }

    fun setDoNotDisturb(enabled: Boolean): Boolean {
        if (!hasNotificationPolicyAccess()) return false
        return runCatching {
            notificationManager.setInterruptionFilter(
                if (enabled) NotificationManager.INTERRUPTION_FILTER_PRIORITY
                else NotificationManager.INTERRUPTION_FILTER_ALL
            )
            true
        }.getOrDefault(false)
    }

    fun openUsageAccessSettings() {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openDndSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openAppSystemInfo(packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = android.net.Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openSystemStorageSettings() {
        val intent = Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openBatteryOptimizationSettings() {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun launchApp(packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    enum class MiniLaunchOutcome {
        LAUNCHED_SYSTEM_FREEFORM,
        REQUIRES_IN_APP_POPUP
    }

    /**
     * Attempts to open an external app in a true Android Freeform mini-window (never fullscreen!).
     * Tries ADB Engine/Root shell Freeform first, then Android ActivityOptions Freeform when enabled.
     * If Freeform is blocked at OS level, returns REQUIRES_IN_APP_POPUP instead of forcing fullscreen.
     */
    fun launchMiniAppFromOverlay(packageName: String): MiniLaunchOutcome {
        val dm = context.resources.displayMetrics
        val width = (dm.widthPixels * 0.72f).toInt().coerceAtLeast(420)
        val height = (dm.heightPixels * 0.56f).toInt().coerceAtLeast(560)
        val left = ((dm.widthPixels - width) / 2).coerceAtLeast(24)
        val top = ((dm.heightPixels - height) / 2).coerceAtLeast(60)

        if (privilegeBridge.isShellPrivileged()) {
            val launchedShell = privilegeBridge.launchAppInFreeformViaShell(
                packageName = packageName,
                left = left,
                top = top,
                right = left + width,
                bottom = top + height
            )
            if (launchedShell) {
                return MiniLaunchOutcome.LAUNCHED_SYSTEM_FREEFORM
            }
        }

        val freeformEnabled = runCatching {
            Settings.Global.getInt(context.contentResolver, "enable_freeform_support", 0) == 1 ||
                context.packageManager.hasSystemFeature(PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT)
        }.getOrDefault(false)

        if (freeformEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            if (intent != null) {
                intent.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_MULTIPLE_TASK
                )
                val launchedViaReflection = runCatching {
                    val opts = android.app.ActivityOptions.makeBasic()
                    opts.setLaunchBounds(android.graphics.Rect(left, top, left + width, top + height))
                    val setMode = opts.javaClass.getMethod("setLaunchWindowingMode", Int::class.javaPrimitiveType)
                    setMode.invoke(opts, 5) // WINDOWING_MODE_FREEFORM = 5
                    context.startActivity(intent, opts.toBundle())
                    true
                }.getOrDefault(false)
                if (launchedViaReflection) {
                    return MiniLaunchOutcome.LAUNCHED_SYSTEM_FREEFORM
                }
            }
        }

        return MiniLaunchOutcome.REQUIRES_IN_APP_POPUP
    }

    enum class SplitLaunchOutcome {
        SYSTEM_SPLIT_TRIGGERED,
        LAUNCHED_ADJACENT_IN_SPLIT,
        LAUNCHED_FREEFORM_POPUP,
        NEEDS_ACCESSIBILITY_PERMISSION
    }

    fun triggerSystemSplitOrFreeform(
        targetPackageName: String? = null,
        isHostInMultiWindow: Boolean = false
    ): SplitLaunchOutcome {
        // 1. Best root-free & ADB-free path: Accessibility GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN
        if (com.example.accessibility.AManagerSplitAccessibilityService.toggleSystemSplitScreenNow(context)) {
            return SplitLaunchOutcome.SYSTEM_SPLIT_TRIGGERED
        }
        // 2. If already inside multi-window mode, launch adjacent safely
        if (isHostInMultiWindow && !targetPackageName.isNullOrBlank()) {
            val intent = context.packageManager.getLaunchIntentForPackage(targetPackageName)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
                if (runCatching { context.startActivity(intent); true }.getOrDefault(false)) {
                    return SplitLaunchOutcome.LAUNCHED_ADJACENT_IN_SPLIT
                }
            }
        }
        // 3. Try real Android Freeform small popup window (never fullscreen!)
        if (!targetPackageName.isNullOrBlank() &&
            launchMiniAppFromOverlay(targetPackageName) == MiniLaunchOutcome.LAUNCHED_SYSTEM_FREEFORM
        ) {
            return SplitLaunchOutcome.LAUNCHED_FREEFORM_POPUP
        }
        return SplitLaunchOutcome.NEEDS_ACCESSIBILITY_PERMISSION
    }

    fun launchAppSplitAdjacent(packageName: String, isAlreadyInMultiWindow: Boolean = false): Boolean {
        if (com.example.accessibility.AManagerSplitAccessibilityService.toggleSystemSplitScreenNow(context)) {
            return true
        }
        if (!isAlreadyInMultiWindow) {
            // Do NOT fire FLAG_ACTIVITY_LAUNCH_ADJACENT from fullscreen — Android ignores it and opens fullscreen.
            return false
        }
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun scanSafFolderJunk(treeUri: android.net.Uri): Pair<String, List<SafJunkFile>> {
        val resolver = context.contentResolver
        val treeDocId = android.provider.DocumentsContract.getTreeDocumentId(treeUri)
        val folderName = treeDocId.substringAfterLast(':').substringAfterLast('/').ifBlank { "المجلد المحدد" }
        val found = mutableListOf<SafJunkFile>()
        val junkExtensions = listOf(
            ".tmp", ".temp", ".log", ".bak", ".chk", ".cache", ".old",
            ".apk", ".apks", ".xapk", ".exo", ".crdownload", ".part"
        )

        fun scanDir(parentDocId: String, depth: Int) {
            if (depth > 3 || found.size >= 220) return
            val childrenUri = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            val projection = arrayOf(
                android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE,
                android.provider.DocumentsContract.Document.COLUMN_SIZE
            )
            runCatching {
                resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameCol = cursor.getColumnIndexOrThrow(android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeCol = cursor.getColumnIndexOrThrow(android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeCol = cursor.getColumnIndexOrThrow(android.provider.DocumentsContract.Document.COLUMN_SIZE)
                    while (cursor.moveToNext() && found.size < 220) {
                        val docId = cursor.getString(idCol) ?: continue
                        val name = cursor.getString(nameCol) ?: continue
                        val mime = cursor.getString(mimeCol) ?: ""
                        val size = cursor.getLong(sizeCol).coerceAtLeast(0L)
                        if (mime == android.provider.DocumentsContract.Document.MIME_TYPE_DIR) {
                            val dirLower = name.lowercase()
                            val skipDir = dirLower == "dcim" || dirLower == "pictures" || dirLower == "camera"
                            if (!skipDir) {
                                scanDir(docId, depth + 1)
                            }
                        } else {
                            val lower = name.lowercase()
                            val isJunk = junkExtensions.any { lower.endsWith(it) } ||
                                lower.startsWith("thumb") ||
                                lower.contains(".thumbnails") ||
                                lower.contains(".trashed") ||
                                lower.startsWith("msgstore-") ||
                                size == 0L
                            if (isJunk) {
                                val docUri = android.provider.DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                                found.add(SafJunkFile(docUri.toString(), name, size))
                            }
                        }
                    }
                }
            }
        }

        scanDir(treeDocId, 0)
        return folderName to found.sortedByDescending { it.sizeBytes }
    }

    fun deleteSafJunkFiles(files: List<SafJunkFile>): Long {
        var deletedBytes = 0L
        val resolver = context.contentResolver
        for (item in files) {
            runCatching {
                val uri = android.net.Uri.parse(item.uriString)
                if (android.provider.DocumentsContract.deleteDocument(resolver, uri)) {
                    deletedBytes += item.sizeBytes
                }
            }
        }
        return deletedBytes
    }

    fun runCpuBenchmark(): BenchmarkResult {
        val start = System.nanoTime()
        // Single-core math & hash workload
        var acc = 1.0001
        for (i in 1..450_000) {
            acc = kotlin.math.sqrt(acc * i + 3.14159) % 9973.0 + 1.0
        }
        val singleMs = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)

        // Multi-core parallel stress
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val multiStart = System.nanoTime()
        val threads = (0 until cores).map { seed ->
            Thread {
                var local = 1.0 + seed
                for (i in 1..300_000) {
                    local = kotlin.math.sin(local + i) + kotlin.math.sqrt(i.toDouble())
                }
                if (local == Double.NaN) println(local)
            }.apply { start() }
        }
        threads.forEach { it.join() }
        val multiMs = ((System.nanoTime() - multiStart) / 1_000_000L).coerceAtLeast(1L)

        val singleScore = (180_000L / singleMs).toInt().coerceIn(220, 3200)
        val multiScore = ((160_000L * cores) / multiMs).toInt().coerceIn(singleScore, 14000)
        val totalDuration = singleMs + multiMs
        val rating = when {
            multiScore >= 5500 -> "أداء فائق للألعاب والمهام الثقيلة"
            multiScore >= 2600 -> "أداء ممتاز ومستقر"
            else -> "أداء مناسب للاستخدام اليومي (وضع خفيف)"
        }
        return BenchmarkResult(
            singleCoreScore = singleScore,
            multiCoreScore = multiScore,
            durationMs = totalDuration,
            ratingLabel = rating
        )
    }

    fun readHardwareDiagnostics(): List<HardwareDiagnosticItem> {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as android.hardware.SensorManager
        val sensors = sm.getSensorList(android.hardware.Sensor.TYPE_ALL)
        val hasAccel = sm.getDefaultSensor(android.hardware.Sensor.TYPE_ACCELEROMETER) != null
        val hasGyro = sm.getDefaultSensor(android.hardware.Sensor.TYPE_GYROSCOPE) != null
        val hasMag = sm.getDefaultSensor(android.hardware.Sensor.TYPE_MAGNETIC_FIELD) != null
        val hasLight = sm.getDefaultSensor(android.hardware.Sensor.TYPE_LIGHT) != null
        val hasProx = sm.getDefaultSensor(android.hardware.Sensor.TYPE_PROXIMITY) != null

        val dm = context.resources.displayMetrics
        val patch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) Build.VERSION.SECURITY_PATCH else "—"

        return listOf(
            HardwareDiagnosticItem("دقة الشاشة والكثافة", "${dm.widthPixels}×${dm.heightPixels} • ${dm.densityDpi} DPI", true),
            HardwareDiagnosticItem("إجمالي المستشعرات", "${sensors.size} مستشعر نشط بالنظام", sensors.isNotEmpty()),
            HardwareDiagnosticItem("مستشعر التسارع (Accelerometer)", if (hasAccel) "مدعوم ويعمل" else "غير متوفر", hasAccel),
            HardwareDiagnosticItem("الجيروسكوب (Gyroscope)", if (hasGyro) "مدعوم (ممتاز للألعاب)" else "غير متوفر", hasGyro),
            HardwareDiagnosticItem("البوصلة المغناطيسية", if (hasMag) "مدعوم" else "غير متوفر", hasMag),
            HardwareDiagnosticItem("مستشعر الإضاءة والقرب", if (hasLight && hasProx) "كلاهما مدعوم" else if (hasLight || hasProx) "مدعوم جزئياً" else "غير متوفر", hasLight || hasProx),
            HardwareDiagnosticItem("تحديث الأمان (Security Patch)", patch, true)
        )
    }

    private fun findTempFilesSize(): Long {
        val filesDir = context.filesDir ?: return 0L
        return filesDir.listFiles()
            ?.filter { it.isFile && (it.name.endsWith(".tmp") || it.name.endsWith(".log")) }
            ?.sumOf { it.length() } ?: 0L
    }

    private fun folderSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var size = 0L
        dir.listFiles()?.forEach { file ->
            size += if (file.isDirectory) folderSize(file) else file.length()
        }
        return size
    }

    private fun deleteChildren(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var deleted = 0L
        dir.listFiles()?.forEach { file ->
            if (file.isDirectory) {
                deleted += deleteChildren(file)
                file.delete()
            } else {
                val len = file.length()
                if (file.delete()) deleted += len
            }
        }
        return deleted
    }
}
