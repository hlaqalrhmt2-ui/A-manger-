package com.example.data

import android.graphics.drawable.Drawable
import android.os.Build

enum class MainTab {
    DASHBOARD,
    PERFORMANCE,
    BATTERY,
    TASK_MANAGER,
    GAMES,
    DOWNLOADS,
    THEMES,
    SPLIT_SCREEN,
    TOOLS,
    CLEANER
}

enum class PerformanceComponent {
    CPU,
    RAM,
    GPU,
    THERMAL,
    STORAGE,
    NETWORK,
    BATTERY,
    ALL_COMPONENTS
}

enum class ThermalPreset(
    val label: String,
    val cpuThresholdC: Int,
    val batteryThresholdC: Int
) {
    EARLY("حماية مبكرة", 58, 39),
    BALANCED("متوازن (ذكي)", 65, 42),
    HIGH("تحمّل عالٍ", 72, 44),
    CUSTOM("مخصص", 65, 42)
}

enum class ThermalSeverity {
    NORMAL,
    WARM,
    OVERHEAT
}

data class ThermalAlertConfig(
    val alertsEnabled: Boolean = true,
    val monitorDuringGames: Boolean = true,
    val preset: ThermalPreset = ThermalPreset.BALANCED,
    val cpuThresholdC: Int = 65,
    val batteryThresholdC: Int = 42
)

enum class AntiLagMode(val label: String, val subtitle: String) {
    FRAME_PACING("سلاسة فائقة", "تثبيت زمن الإطار"),
    ANTI_LAG("مكافحة التقطيع", "أولوية قصوى للذاكرة"),
    THERMAL_BALANCE("توازن حراري", "ثبات طويل بدون حرارة")
}

data class AntiLagConfig(
    val persistentBackground: Boolean = false,
    val mode: AntiLagMode = AntiLagMode.FRAME_PACING,
    val periodicTrimEnabled: Boolean = true,
    val rootTurboEnabled: Boolean = true,
    val savedOriginalGovernor: String = ""
)

enum class FrameGenLevel(
    val label: String,
    val labelEn: String,
    val badge: String,
    val subtitle: String,
    val subtitleEn: String,
    val multiplier: Float = 1.0f
) {
    OFF(
        label = "قياسي 1x",
        labelEn = "Standard 1x",
        badge = "STD",
        subtitle = "جدولة النظام الافتراضية دون تدخل",
        subtitleEn = "Default system frame scheduling",
        multiplier = 1.0f
    ),
    X2_SMOOTH(
        label = "مضاعف السلاسة 2x",
        labelEn = "2x Frame Pacing",
        badge = "2x PACED",
        subtitle = "تثبيت زمن الإطار + قفل أعلى تردد شاشة ومنع الهبوط",
        subtitleEn = "Dual-smooth frame pacing & refresh lock",
        multiplier = 1.0f
    ),
    X3_ULTRA(
        label = "تيربو أقصى تردد",
        labelEn = "Turbo Max Hz",
        badge = "ULTRA Hz",
        subtitle = "قفل أقصى تردد لوحة + أولوية اللمس وعزل الخلفية",
        subtitleEn = "Max panel Hz lock, thread boost & isolation",
        multiplier = 1.0f
    )
}

enum class UpscaleTechMode(
    val label: String,
    val labelEn: String,
    val badge: String,
    val subtitle: String,
    val subtitleEn: String
) {
    OFF(
        label = "دقة أصلية (100%)",
        labelEn = "Native 100%",
        badge = "100%",
        subtitle = "عرض كامل بدون تغيير الدقة",
        subtitleEn = "Full native resolution rendering"
    ),
    FSR_QUALITY(
        label = "رندر متوازن (85%)",
        labelEn = "Balanced 85%",
        badge = "85%",
        subtitle = "تخفيف عبء GPU مع وضوح ممتاز",
        subtitleEn = "Light GPU relief with sharp details"
    ),
    DLSS_PERFORMANCE(
        label = "رندر سريع (75%)",
        labelEn = "Speed 75%",
        badge = "75%",
        subtitle = "رفع ثبات الإطارات وتقليل الحرارة",
        subtitleEn = "Higher frame stability & cooler SoC"
    ),
    ULTRA_FSR_PLUS(
        label = "رندر خفيف (65%)",
        labelEn = "Ultra 65%",
        badge = "65%",
        subtitle = "أقصى سلاسة للألعاب الثقيلة",
        subtitleEn = "Maximum smoothness for heavy 3D games"
    ),
    SUPER_RES_150(
        label = "دقة مضاعفة (150%)",
        labelEn = "Hi-Res 150%",
        badge = "1.5x HD",
        subtitle = "رفع الحدة والكثافة البصرية عبر النظام",
        subtitleEn = "1.5x virtual resolution sharpness boost"
    ),
    SUPER_RES_2X(
        label = "مُدبّل الدقة (200%)",
        labelEn = "2x Super Res",
        badge = "2x RES",
        subtitle = "مضاعفة أبعاد العرض والحدة (يتطلب المحرك اللاسلكي/Root)",
        subtitleEn = "2x virtual display resolution multiplier (ADB Engine / Root)"
    )
}

enum class OverlayPositionPreset(
    val labelAr: String,
    val labelEn: String
) {
    TOP_START("أعلى اليسار", "Top Left"),
    TOP_END("أعلى اليمين", "Top Right"),
    BOTTOM_START("أسفل اليسار", "Bottom Left"),
    BOTTOM_END("أسفل اليمين", "Bottom Right"),
    CUSTOM("موضع مخصص", "Custom")
}

data class GameGraphicsConfig(
    val fpsOverlayEnabled: Boolean = false,
    val fpsOverlayCompact: Boolean = false,
    val fpsOverlayPinned: Boolean = false,
    val fpsHudInGamesOnly: Boolean = true,
    val autoDetectAppsAndGames: Boolean = true,
    val showEntryAnimations: Boolean = true,
    val showSideMiniToolsBar: Boolean = true,
    val frameGenLevel: FrameGenLevel = FrameGenLevel.X2_SMOOTH,
    val upscaleTech: UpscaleTechMode = UpscaleTechMode.FSR_QUALITY,
    val renderScalePercent: Int = 85,
    val sharpnessPercent: Int = 75,
    val antiFrameDropShield: Boolean = true,
    val touchBoostEnabled: Boolean = true,
    val motionTraceBoostEnabled: Boolean = true, // Max Display Refresh Lock (locks to highest panel Hz)
    val pinnedOverlayApps: Set<String> = emptySet(),
    val showMiniFloatingTools: Boolean = true,
    val overlayOpacity: Float = 0.90f,
    val overlayPositionPreset: OverlayPositionPreset = OverlayPositionPreset.TOP_START,
    val overlayPosX: Int = 24,
    val overlayPosY: Int = 140,
    val overlayTouchThrough: Boolean = false,
    val floatingDockEdgeStart: Boolean = false,
    val floatingDockPosY: Int = 360
)

data class FpsLiveStats(
    val currentFps: Int = 60,
    val baseFps: Int = 60,
    val targetHz: Int = 60,
    val maxSupportedHz: Int = 60,
    val frameTimeMs: Float = 16.7f,
    val onePercentLowFps: Int = 56,
    val droppedFrames: Int = 0,
    val stabilityPercent: Int = 98,
    val isFrameGenActive: Boolean = false,
    val frameGenMultiplier: Float = 1.0f,
    val fpsSourceLabel: String = "Choreographer",
    val fpsHistory: List<Float> = List(30) { 60f }
)

enum class DeviceTier {
    HIGH_END,
    BALANCED,
    LITE_DEVICE
}

enum class GameModeProfile {
    BALANCED,
    PERFORMANCE,
    ECO_GAMING
}

data class TelemetrySnapshot(
    val cpuUsagePercent: Float = 0f,
    val cpuHistory: List<Float> = List(30) { 0f },
    val cpuCoreCurrentMhz: List<Int> = emptyList(),
    val cpuCoreMaxMhz: List<Int> = emptyList(),
    val cpuAvgClockMhz: Int = 0,
    val cpuPeakCurrentMhz: Int = 0,
    val cpuMaxPossibleMhz: Int = 0,
    val cpuClockHistoryMhz: List<Float> = List(30) { 0f },
    val cpuGovernorLabel: String = "",
    val cpuCores: Int = Runtime.getRuntime().availableProcessors(),
    val cpuHardwareName: String = "",
    val cpuKernelProtected: Boolean = false,
    val ramUsedBytes: Long = 0L,
    val ramTotalBytes: Long = 1L,
    val ramAvailableBytes: Long = 0L,
    val ramPercent: Float = 0f,
    val ramHistory: List<Float> = List(30) { 0f },
    val ramThresholdBytes: Long = 0L,
    val isLowMemory: Boolean = false,
    val isLowRamDevice: Boolean = false,
    val storageUsedBytes: Long = 0L,
    val storageTotalBytes: Long = 1L,
    val storageFreeBytes: Long = 0L,
    val storagePercent: Float = 0f,
    val batteryLevel: Int = 100,
    val batteryTempCelsius: Float = 30f,
    val batteryVoltageMv: Int = 3900,
    val isCharging: Boolean = false,
    val batteryHealthCode: Int = 0,
    val batteryHistory: List<Float> = List(30) { 100f },
    val thermalLevel: Int = 0,
    val networkRxKbps: Float = 0f,
    val networkTxKbps: Float = 0f,
    val networkHistory: List<Float> = List(30) { 0f },
    val gpuUsagePercent: Float? = null,
    val gpuHistory: List<Float> = emptyList(),
    val hasRealCpuClocks: Boolean = false,
    val hasRealThermalSensor: Boolean = false,
    val realCpuTempCelsius: Float? = null,
    val cpuTempCelsius: Float = 0f,
    val isCpuTempEstimated: Boolean = false,
    val cpuTempSourceLabel: String = "يتطلب المحرك اللاسلكي أو Root",
    val cpuTempHistory: List<Float> = emptyList(),
    val batteryTempHistory: List<Float> = List(30) { 30f },
    val peakCpuTempCelsius: Float = 0f,
    val peakBatteryTempCelsius: Float = 30f,
    val deviceBrandModel: String = "",
    val androidVersion: String = "",
    val abiSummary: String = "",
    val refreshRateHz: Float = 60f,
    val deviceTier: DeviceTier = DeviceTier.BALANCED,
    val healthScore: Int = 85,
    val rootSnapshot: RootHardwareSnapshot = RootHardwareSnapshot(),
    val componentSpecs: DeviceComponentSpecs = DeviceComponentSpecs(),
    val privilegedSourceLabel: String = ""
)

data class ExecutionReceipt(
    val actionName: String,
    val usedTier: PrivilegeTier,
    val executedSteps: List<String> = emptyList(),
    val skippedReason: String? = null,
    val timestampMs: Long = System.currentTimeMillis()
)

data class ManagedAppInfo(
    val packageName: String,
    val appName: String,
    val icon: Drawable? = null,
    val isGame: Boolean = false,
    val isSystemApp: Boolean = false,
    val lastUsedTimeMs: Long = 0L,
    val totalForegroundTimeMs: Long = 0L,
    val cacheBytes: Long = 0L,
    val appBytes: Long = 0L,
    val dataBytes: Long = 0L,
    val isProtected: Boolean = false,
    val isRestricted: Boolean = false,
    val isActiveRecently: Boolean = false,
    val estimatedMemoryScore: Int = 0,
    val isFrozen: Boolean = false,
    val isBackgroundRestricted: Boolean = false,
    val targetSdk: Int = 0,
    val versionName: String = "",
    val sourceApkPath: String? = null,
    val installerPackage: String? = null,
    val requestedPermissionCount: Int = 0
)

data class GameModeConfig(
    val isActive: Boolean = false,
    val profile: GameModeProfile = GameModeProfile.PERFORMANCE,
    val autoDnd: Boolean = true,
    val autoTrimBackground: Boolean = true,
    val autoClearCache: Boolean = true,
    val keepScreenOn: Boolean = true,
    val boostBrightness: Boolean = false,
    val activeGamePackage: String? = null
)

data class SafJunkFile(
    val uriString: String,
    val name: String,
    val sizeBytes: Long
)

enum class JunkCategoryType(
    val titleAr: String,
    val titleEn: String,
    val descAr: String,
    val descEn: String,
    val isSafeDefault: Boolean
) {
    APP_PRIVATE_CACHE(
        titleAr = "الكاش الخاص والذاكرة البرمجية",
        titleEn = "App Private & Code Cache",
        descAr = "ملفات مؤقتة داخلية وكاش JIT لا تؤثر على أي بيانات",
        descEn = "Internal app & JIT code cache, 100% safe to wipe",
        isSafeDefault = true
    ),
    INSTALLED_APP_CACHES(
        titleAr = "كاش التطبيقات المثبتة",
        titleEn = "Installed App Caches",
        descAr = "ذاكرة التخزين المؤقت للتطبيقات (تُنظّف عبر المحرك اللاسلكي/Root أو الإعدادات)",
        descEn = "Per-app system cache (wiped automatically with ADB Engine / Root)",
        isSafeDefault = true
    ),
    THUMBNAIL_CACHES(
        titleAr = "مصغّرات الصور والمهملات المخفية",
        titleEn = "Thumbnails & Trashed Cache",
        descAr = "ملفات .thumbnails و thumbdata و .trashed القابلة لإعادة البناء",
        descEn = "Rebuildable thumbnail & trashed cache files",
        isSafeDefault = true
    ),
    TEMP_AND_LOGS(
        titleAr = "الملفات المؤقتة والسجلات",
        titleEn = "Temp, Logs & Partial Downloads",
        descAr = "ملفات .tmp / .log / .bak / .exo / .part / .crdownload",
        descEn = "Stale .tmp, .log, .bak, .exo and incomplete downloads",
        isSafeDefault = true
    ),
    OBSOLETE_APKS(
        titleAr = "حزم التثبيت (APK / XAPK)",
        titleEn = "APK / XAPK Installers",
        descAr = "ملفات تثبيت قديمة — محاطة بمراجعة يدوية قبل الحذف",
        descEn = "Installer packages — unchecked by default for manual review",
        isSafeDefault = false
    ),
    RESIDUAL_AND_EMPTY(
        titleAr = "مجلدات فارغة وملفات 0 بايت",
        titleEn = "Empty Folders & 0-Byte Files",
        descAr = "بقايا فارغة ومجلدات مخلفات خالية من البيانات",
        descEn = "Zero-byte remnants and empty directories",
        isSafeDefault = true
    ),
    RAM_BACKGROUND(
        titleAr = "العمليات الخلفية والذاكرة (RAM)",
        titleEn = "Background RAM Processes",
        descAr = "تحرير الذاكرة العشوائية من العمليات غير المحمية",
        descEn = "Reclaim background memory from non-protected apps",
        isSafeDefault = true
    )
}

data class JunkScanItem(
    val id: String,
    val category: JunkCategoryType,
    val title: String,
    val subtitle: String,
    val sizeBytes: Long,
    val isSelected: Boolean,
    val safUriString: String? = null,
    val filePath: String? = null,
    val shellPath: String? = null,
    val packageName: String? = null,
    val isSystemInternalClean: Boolean = false,
    val isPrivilegedCacheTrim: Boolean = false,
    val isRamTrim: Boolean = false
)

data class JunkCategoryGroup(
    val type: JunkCategoryType,
    val items: List<JunkScanItem>,
    val isExpanded: Boolean = false
) {
    val totalBytes: Long get() = items.sumOf { it.sizeBytes }
    val selectedBytes: Long get() = items.filter { it.isSelected }.sumOf { it.sizeBytes }
    val selectedCount: Int get() = items.count { it.isSelected }
    val totalCount: Int get() = items.size
    val isAllSelected: Boolean get() = items.isNotEmpty() && items.all { it.isSelected }
    val isPartiallySelected: Boolean get() = items.any { it.isSelected } && !isAllSelected
}

data class CleanScanResult(
    val ownCacheBytes: Long = 0L,
    val codeCacheBytes: Long = 0L,
    val tempFilesBytes: Long = 0L,
    val externalAppCacheBytes: Long = 0L,
    val heavyCacheApps: List<ManagedAppInfo> = emptyList(),
    val largeApps: List<ManagedAppInfo> = emptyList(),
    val safJunkFiles: List<SafJunkFile> = emptyList(),
    val safFolderLabel: String? = null,
    val categories: List<JunkCategoryGroup> = emptyList(),
    val reclaimableRamBytes: Long = 0L,
    val isScanning: Boolean = false,
    val isCleaning: Boolean = false,
    val cleanProgress: Float = 0f,
    val scanPhaseLabel: String = "",
    val hasScanned: Boolean = false,
    val lastCleanedBytes: Long = 0L,
    val lastFreedRamBytes: Long = 0L,
    val lastTrimmedCount: Int = 0,
    val showCelebration: Boolean = false
) {
    val totalSelectedBytes: Long
        get() = categories.sumOf { it.selectedBytes }
    val totalSelectedItems: Int
        get() = categories.sumOf { it.selectedCount }
    val totalFoundBytes: Long
        get() = categories.sumOf { it.totalBytes }
}

data class BoostOutcome(
    val trimmedProcessCount: Int,
    val freedRamBytes: Long,
    val clearedCacheBytes: Long,
    val timestampMs: Long = System.currentTimeMillis()
)

data class BenchmarkResult(
    val singleCoreScore: Int,
    val multiCoreScore: Int,
    val durationMs: Long,
    val ratingLabel: String
)

data class DiskBenchmarkResult(
    val sequentialWriteMbps: Float,
    val sequentialReadMbps: Float,
    val randomReadIops: Int,
    val durationMs: Long,
    val ratingAr: String,
    val ratingEn: String
)

data class SystemDisplayTuningState(
    val availableHzOptions: List<Int> = listOf(60),
    val hardwareMaxHz: Int = 60,
    val overdriveTargetHzOptions: List<Int> = listOf(60, 90, 120, 144, 165, 240),
    val currentMaxHzLimit: Int = 0,
    val animationScale: Float = 1.0f,
    val disableWindowBlurs: Boolean = false
)

data class HardwareDiagnosticItem(
    val title: String,
    val detail: String,
    val available: Boolean
)

data class OptimizationLogEntry(
    val id: Long,
    val title: String,
    val detail: String,
    val freedBytes: Long,
    val timestampMs: Long = System.currentTimeMillis()
)

enum class WifiDnsPreset(
    val title: String,
    val ipPrimary: String,
    val hostname: String,
    val badge: String
) {
    CLOUDFLARE("Cloudflare السريع", "1.1.1.1", "one.one.one.one", "1.1.1.1"),
    GOOGLE("Google DNS", "8.8.8.8", "dns.google", "8.8.8.8"),
    ADGUARD("AdGuard للحماية", "94.140.14.14", "dns.adguard-dns.com", "AdGuard"),
    QUAD9("Quad9 الآمن", "9.9.9.9", "dns.quad9.net", "9.9.9.9")
}

enum class WifiIssueSeverity {
    OK,
    WARNING,
    CRITICAL
}

data class WifiDiagnosticIssue(
    val title: String,
    val detail: String,
    val severity: WifiIssueSeverity,
    val fixed: Boolean = false
)

data class WifiDnsBenchmarkResult(
    val preset: WifiDnsPreset,
    val latencyMs: Int?,
    val isFastest: Boolean = false
)

data class WifiHealthState(
    val isWifiConnected: Boolean = false,
    val isInternetValidated: Boolean = false,
    val isCaptivePortal: Boolean = false,
    val signalRssiDbm: Int = -127,
    val signalPercent: Int = 0,
    val signalHistory: List<Float> = List(20) { 0f },
    val linkSpeedMbps: Int = 0,
    val frequencyMhz: Int = 0,
    val channelNumber: Int = 0,
    val bandLabel: String = "—",
    val wifiStandardLabel: String = "Wi-Fi",
    val supports5Ghz: Boolean = false,
    val activeDnsList: List<String> = emptyList(),
    val privateDnsHost: String? = null,
    val downstreamKbps: Int = 0,
    val upstreamKbps: Int = 0,
    val pingMs: Int? = null,
    val jitterMs: Int? = null,
    val packetLossPercent: Int = 0,
    val dnsLookupMs: Int? = null,
    val lowLatencyLockActive: Boolean = false,
    val selectedDnsPreset: WifiDnsPreset = WifiDnsPreset.CLOUDFLARE,
    val dnsBenchmarks: List<WifiDnsBenchmarkResult> = emptyList(),
    val issues: List<WifiDiagnosticIssue> = emptyList(),
    val isDiagnosing: Boolean = false,
    val isBoostingWifi: Boolean = false,
    val isResettingChannels: Boolean = false,
    val lastFixSummary: String? = null,
    val lastChannelResetSummary: String? = null,
    val wifiHealthScore: Int = 0
)

enum class SpeedTestPhase(val label: String) {
    IDLE("جاهز للقياس"),
    PING("قياس زمن الاستجابة (Ping)..."),
    DOWNLOAD("قياس سرعة التنزيل الفعلية..."),
    UPLOAD("قياس سرعة الرفع الفعلية..."),
    COMPLETED("اكتمل قياس السرعة"),
    ERROR("تعذر إتمام القياس")
}

data class SpeedTestState(
    val phase: SpeedTestPhase = SpeedTestPhase.IDLE,
    val isRunning: Boolean = false,
    val progress: Float = 0f,
    val currentLiveMbps: Float = 0f,
    val pingMs: Int? = null,
    val jitterMs: Int? = null,
    val downloadMbps: Float = 0f,
    val peakDownloadMbps: Float = 0f,
    val uploadMbps: Float = 0f,
    val peakUploadMbps: Float = 0f,
    val downloadHistoryMbps: List<Float> = emptyList(),
    val uploadHistoryMbps: List<Float> = emptyList(),
    val pingHistoryMs: List<Float> = emptyList(),
    val serverLabel: String = "Cloudflare Edge",
    val errorMessage: String? = null,
    val lastUpdatedMs: Long = 0L
)

enum class ChargerSafetyStatus(val label: String) {
    NOT_CHARGING("غير موصول بالشاحن"),
    SAFE_STABLE("شحن مستقر وآمن على البورد"),
    SLOW_OR_WEAK_CABLE("شحن بطيء — كابل أو محول ضعيف"),
    UNSTABLE_VOLTAGE("تذبذب كهربائي — يُنصح بفصل الشاحن"),
    OVERHEAT_RISK("حرارة مرتفعة أثناء الشحن")
}

data class BatteryChargerState(
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val pluggedSourceLabel: String = "البطارية",
    val voltageMv: Int = 3900,
    val currentMa: Float = 0f,
    val chargingWatts: Float = 0f,
    val peakWatts: Float = 0f,
    val avgWatts: Float = 0f,
    val wattageHistory: List<Float> = List(24) { 0f },
    val tempCelsius: Float = 30f,
    val safetyStatus: ChargerSafetyStatus = ChargerSafetyStatus.NOT_CHARGING,
    val safetyMessage: String = "الجهاز يعمل على البطارية حالياً",
    val voltageRippleMv: Int = 0,
    val chargeBoosterActive: Boolean = false,
    val isDischargingResidual: Boolean = false,
    val dischargeProgress: Float = 0f,
    val lastDischargeSummary: String? = null,
    val lastChargeBoostSummary: String? = null,
    val estimatedMinutesToFull: Int? = null,
    val healthCode: Int = 2,
    val healthLabel: String = "جيدة",
    val healthLabelEn: String = "Good",
    val estimatedHealthPercent: Int = 100,
    val designCapacityMah: Int = 0,
    val estimatedCapacityMah: Int = 0,
    val currentChargeMah: Int = 0,
    val cycleCount: Int? = null,
    val batteryTechnology: String = "Li-ion",
    val chargingSpeedLabel: String = "على البطارية",
    val chargingSpeedLabelEn: String = "Discharging",
    val isCapacityEstimated: Boolean = true
)

enum class CpuBoostProfile(
    val title: String,
    val badge: String,
    val subtitle: String,
    val targetGovernor: String
) {
    BALANCED("توازن ذكي", "Balanced", "توزيع تلقائي للتردد والحرارة", "schedutil"),
    HIGH_SPEED("سرعة عالية", "High Speed", "رفع الحد الأدنى لتردد الأنوية للاستجابة السريعة", "performance"),
    ULTRA_TURBO("أقصى سرعة Turbo", "Turbo Max", "تثبيت التردد الأقصى للأنوية وتفريغ منافسة الخلفية", "performance")
}

data class CpuSpeedBoostState(
    val profile: CpuBoostProfile = CpuBoostProfile.BALANCED,
    val isBoostActive: Boolean = false,
    val isApplying: Boolean = false,
    val lastBoostSummary: String? = null
)

enum class RootFailureReason {
    NONE,
    NO_SU_BINARY,
    MANAGER_ALLOWLIST_REQUIRED,
    PROMPT_DENIED_OR_TIMEOUT
}

enum class DnsShieldMode(val labelAr: String, val labelEn: String) {
    OFF("تلقائي (المزود)", "Auto (ISP)"),
    PRIVILEGED_PRIVATE_DNS("Private DNS مفعّل بالنظام", "System Private DNS Active"),
    SYSTEM_PRIVATE_DNS_GUIDE("جاهز عبر إعدادات النظام", "Ready in System Private DNS")
}

data class DnsShieldState(
    val isPrivateDnsApplied: Boolean = false,
    val activeMode: DnsShieldMode = DnsShieldMode.OFF,
    val selectedPreset: WifiDnsPreset = WifiDnsPreset.CLOUDFLARE,
    val activeDnsIp: String = "1.1.1.1",
    val activeDnsHostname: String = "one.one.one.one",
    val measuredDnsLatencyMs: Int? = null,
    val lastStatusMessage: String? = null
)

data class SafeResolutionState(
    val isAwaitingConfirmation: Boolean = false,
    val requestedScalePercent: Int = 100,
    val appliedEffectivePercent: Int = 100,
    val countdownSecondsRemaining: Int = 0,
    val isGlobalDisplayScaled: Boolean = false,
    val isReverting: Boolean = false,
    val nativeDimensionsLabel: String = "",
    val previewDimensionsLabel: String = ""
)

enum class BatteryDiagnosisGrade(
    val badge: String,
    val labelAr: String,
    val labelEn: String
) {
    A_PLUS("A+", "ممتازة كالجديدة", "Excellent"),
    A("A", "صحية وقوية", "Healthy"),
    B("B", "تآكل متوسط مقبول", "Moderate Wear"),
    C("C", "تآكل ملحوظ - راقب الشحن", "Noticeable Degradation"),
    REPLACE("D", "تحتاج فحص أو استبدال", "Service / Replace")
}

data class BatteryDiagnosisState(
    val overallGrade: BatteryDiagnosisGrade = BatteryDiagnosisGrade.A,
    val estimatedHealthPercent: Int = 100,
    val degradationPercent: Int = 0,
    val degradationMahLost: Int = 0,
    val designCapacityMah: Int = 0,
    val actualOrEstimatedMah: Int = 0,
    val currentStoredMah: Int = 0,
    val isCapacityEstimated: Boolean = true,
    val cycleCount: Int? = null,
    val cycleSourceLabelAr: String = "غير متاح من النظام",
    val cycleSourceLabelEn: String = "Not exposed by ROM",
    val batteryTempC: Float = 30f,
    val cpuTempC: Float? = null,
    val thermalStatusLabelAr: String = "مثالية",
    val thermalStatusLabelEn: String = "Optimal",
    val thermalSeverity: ThermalSeverity = ThermalSeverity.NORMAL,
    val voltageMv: Int = 3900,
    val voltageSagMv: Int = 0,
    val currentMa: Float = 0f,
    val chargingWatts: Float = 0f,
    val batteryTechnology: String = "Li-ion",
    val isRunningLiveCheck: Boolean = false,
    val diagnosticProgress: Float = 0f,
    val lastDiagnosisTimeMs: Long = 0L,
    val recommendationsAr: List<String> = emptyList(),
    val recommendationsEn: List<String> = emptyList()
)

data class BuiltInAdbState(
    val isDiscovering: Boolean = false,
    val pairingHost: String? = null,
    val pairingPort: Int? = null,
    val connectHost: String? = null,
    val connectPort: Int? = null,
    val autoDetectedCode: String = "",
    val autoDetectedPort: Int? = null,
    val activeEndpointLabel: String = "",
    val lastClipboardMatchMs: Long = 0L,
    val isPairingInProgress: Boolean = false,
    val isConnectingInProgress: Boolean = false,
    val isConnected: Boolean = false,
    val keyFingerprint: String = "",
    val lastStatusMessageAr: String = "المحرك اللاسلكي المدمج جاهز للربط التلقائي بدون أي تطبيقات خارجية",
    val lastStatusMessageEn: String = "Built-in Wireless ADB Engine ready for auto-pairing without external apps",
    val diagnosticWarningAr: String = "",
    val diagnosticWarningEn: String = ""
)

data class RootReadinessReport(
    val architectureAbi: String = Build.SUPPORTED_ABIS.firstOrNull().orEmpty(),
    val bootloaderLocked: String = "unknown",
    val verifiedBootState: String = "unknown",
    val partitionScheme: String = "boot.img",
    val abSlotSuffix: String = "—",
    val dynamicPartitions: Boolean = false,
    val oemUnlockAllowed: String = "unknown",
    val detectedRootManagerAr: String = "غير مثبت",
    val detectedRootManagerEn: String = "None",
    val readinessSummaryAr: String = "",
    val readinessSummaryEn: String = ""
)

data class FstrimOutcome(
    val usedPrivilegedTrim: Boolean = false,
    val reclaimedCacheBytes: Long = 0L,
    val summaryAr: String = "",
    val summaryEn: String = ""
)

data class ThermalHistorySample(
    val timestampMs: Long,
    val batteryTempC: Float,
    val cpuTempC: Float? = null,
    val osThermalStatus: Int = 0,
    val isThrottled: Boolean = false
)

data class Thermal24hSummary(
    val samples: List<ThermalHistorySample> = emptyList(),
    val peakBatteryTempC: Float = 0f,
    val avgBatteryTempC: Float = 0f,
    val minBatteryTempC: Float = 0f,
    val peakCpuTempC: Float? = null,
    val avgCpuTempC: Float? = null,
    val throttlingEventCount: Int = 0,
    val normalPercent: Int = 100,
    val warmPercent: Int = 0,
    val throttledPercent: Int = 0,
    val spanHours: Float = 0f
)
