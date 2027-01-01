package com.example

import android.content.Context
import android.os.BatteryManager
import androidx.test.core.app.ApplicationProvider
import com.example.data.AdbPairingClient
import com.example.data.AdbProtocolClient
import com.example.data.AntiLagConfig
import com.example.data.BatteryChargerEngine
import com.example.data.BatteryChargerState
import com.example.data.BatteryDiagnosisGrade
import com.example.data.BuiltInAdbEngine
import com.example.data.DeepStorageCleaner
import com.example.data.DnsShieldMode
import com.example.data.DnsShieldState
import com.example.data.DownloadMediaType
import com.example.data.ElevatedPrivilegeBridge
import com.example.data.FpsMeterTracker
import com.example.data.FrameGenLevel
import com.example.data.GameGraphicsConfig
import com.example.data.GameModeConfig
import com.example.data.GameModeProfile
import com.example.data.JunkCategoryGroup
import com.example.data.JunkCategoryType
import com.example.data.JunkScanItem
import com.example.data.MainTab
import com.example.data.MultiConnectionDownloadEngine
import com.example.data.OverlayPositionPreset
import com.example.data.PrivilegeTier
import com.example.ui.localization.AppLanguage
import com.example.ui.localization.appTextForEnum
import com.example.ui.localization.appTextForLang
import com.example.ui.localization.getLayoutDirectionForLanguage
import com.example.data.RootAccessManager
import com.example.data.RootFailureReason
import com.example.data.RootManagerType
import com.example.data.SystemPowerToolsEngine
import com.example.data.SystemTelemetryEngine
import com.example.data.TelemetrySnapshot
import com.example.data.ThermalHistorySample
import com.example.data.ThermalHistoryStore
import com.example.data.ThermalSeverity
import com.example.data.ThemeCatalogEngine
import com.example.data.ThemeFamily
import com.example.data.UpscaleTechMode
import com.example.overlay.resolveActiveModeHeadline
import com.example.ui.components.normalizeGitHubRepoSlug
import java.io.File
import java.security.KeyPairGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("A Manager", appName)
    }

    @Test
    fun `fps meter never inflates FPS with fake multipliers`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tracker = FpsMeterTracker(context)
        tracker.setFrameGenMode(active = true, multiplier = 3.0f)
        val initial = tracker.stats.value
        assertEquals(1.0f, initial.frameGenMultiplier, 0.001f)
        assertEquals(initial.currentFps, initial.baseFps)
        FrameGenLevel.entries.forEach { level ->
            assertEquals(1.0f, level.multiplier, 0.001f)
        }
        assertTrue(initial.maxSupportedHz >= initial.targetHz)
    }

    @Test
    fun `default game graphics config enables games-only FPS HUD and mini-tools`() {
        val cfg = GameGraphicsConfig()
        assertTrue(cfg.fpsHudInGamesOnly)
        assertTrue(cfg.autoDetectAppsAndGames)
        assertTrue(cfg.showEntryAnimations)
        assertTrue(cfg.showSideMiniToolsBar)
        assertEquals(85, cfg.renderScalePercent)
        assertTrue(UpscaleTechMode.FSR_QUALITY.badge.contains("85%"))
        assertTrue(UpscaleTechMode.SUPER_RES_150.badge.contains("1.5x"))
        assertTrue(UpscaleTechMode.SUPER_RES_2X.badge.contains("2x"))
        assertTrue(FrameGenLevel.X2_SMOOTH.badge.contains("2x"))
    }

    @Test
    fun `elevated privilege bridge initializes safely and computes restricted settings status`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bridge = ElevatedPrivilegeBridge(context, RootAccessManager())
        bridge.initialize()
        val snap = bridge.refreshStatus()
        assertTrue(
            snap.activeTier == PrivilegeTier.STANDARD ||
                snap.activeTier == PrivilegeTier.USAGE_WATCHER
        )
        assertFalse(snap.isRootGranted)
        assertEquals(!snap.isUsageWatcherEnabled, snap.isRestrictedSettingsLikely)
        val adbCmd = bridge.getAdbGrantCommand()
        assertFalse(adbCmd.contains("WRITE_SECURE_SETTINGS"))
        assertTrue(adbCmd.contains("SYSTEM_ALERT_WINDOW"))
        assertTrue(adbCmd.contains("ACCESS_RESTRICTED_SETTINGS"))
        assertTrue(adbCmd.contains("enable_freeform_support"))
        bridge.destroy()
    }

    @Test
    fun `github repo normalizer extracts owner and repo cleanly`() {
        assertEquals("user/A-Manager", normalizeGitHubRepoSlug("https://github.com/user/A-Manager/releases/latest"))
        assertEquals("user/A-Manager", normalizeGitHubRepoSlug("github.com/user/A-Manager"))
        assertEquals("user/A-Manager", normalizeGitHubRepoSlug("  user/A-Manager/  "))
        assertNull(normalizeGitHubRepoSlug("invalid-slug"))
        assertNull(normalizeGitHubRepoSlug(""))
    }

    @Test
    fun `device status mini popup mode headline reflects active profile and mode`() {
        val headline = resolveActiveModeHeadline(
            gameModeConfig = GameModeConfig(isActive = true, profile = GameModeProfile.PERFORMANCE),
            graphicsConfig = GameGraphicsConfig(upscaleTech = UpscaleTechMode.FSR_QUALITY),
            antiLagConfig = AntiLagConfig(persistentBackground = true)
        )
        assertTrue(headline.contains("أداء فائق"))
        assertTrue(headline.contains("وضع اللعب"))
        assertTrue(headline.contains("85%"))
    }

    @Test
    fun `telemetry engine reads snapshot cleanly and handles mini launch fallback`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = SystemTelemetryEngine(context)
        val outcome = engine.launchMiniAppFromOverlay("com.instagram.android")
        assertEquals(SystemTelemetryEngine.MiniLaunchOutcome.REQUIRES_IN_APP_POPUP, outcome)
        val snap = engine.readTelemetrySnapshot()
        assertTrue(snap.cpuCores >= 1)
        assertTrue(snap.ramTotalBytes > 0L)
        assertFalse(engine.launchAppSplitAdjacent("com.nonexistent.fake.pkg"))
        val boostOutcome = engine.runSmartBoost(emptyList(), emptySet(), emptySet(), clearOwnCache = true)
        assertTrue(boostOutcome.trimmedProcessCount >= 0)
        assertTrue(boostOutcome.freedRamBytes >= 0L)
    }

    @Test
    fun `privilege snapshot exposes battery unrestricted state safely`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bridge = ElevatedPrivilegeBridge(context, RootAccessManager())
        val snap = bridge.refreshStatus()
        assertFalse(snap.isRootGranted)
        assertTrue(snap.activeTier == PrivilegeTier.STANDARD || snap.activeTier == PrivilegeTier.USAGE_WATCHER)
        assertTrue(snap.isOverlaySupported)
        bridge.destroy()
    }

    @Test
    fun `battery monitor tab and capacity health estimator behave accurately`() {
        assertTrue(MainTab.entries.contains(MainTab.BATTERY))
        assertEquals(
            88,
            BatteryChargerEngine.estimateBatteryHealthPercent(
                healthCode = BatteryManager.BATTERY_HEALTH_GOOD,
                designCapacityMah = 5000,
                estimatedCapacityMah = 4400
            )
        )
        assertEquals(
            100,
            BatteryChargerEngine.estimateBatteryHealthPercent(
                healthCode = BatteryManager.BATTERY_HEALTH_GOOD,
                designCapacityMah = 5000,
                estimatedCapacityMah = 0
            )
        )
        assertEquals(
            85,
            BatteryChargerEngine.estimateBatteryHealthPercent(
                healthCode = BatteryManager.BATTERY_HEALTH_OVERHEAT,
                designCapacityMah = 0,
                estimatedCapacityMah = 0
            )
        )

        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = BatteryChargerEngine(context, RootAccessManager())
        val state = engine.readBatteryChargerState(BatteryChargerState(), chargeBoosterActive = false)
        assertTrue(state.batteryPercent in 0..100)
        assertTrue(state.estimatedHealthPercent in 20..100)
        assertTrue(state.healthLabel.isNotBlank())
        assertTrue(state.healthLabelEn.isNotBlank())
        assertTrue(state.chargingSpeedLabel.isNotBlank())
        assertTrue(state.chargingSpeedLabelEn.isNotBlank())
    }

    @Test
    fun `floating overlay customization defaults and telemetry zero-fake guarantees hold`() {
        val cfg = GameGraphicsConfig()
        assertEquals(0.90f, cfg.overlayOpacity, 0.001f)
        assertEquals(OverlayPositionPreset.TOP_START, cfg.overlayPositionPreset)
        assertFalse(cfg.overlayTouchThrough)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = SystemTelemetryEngine(context)
        val snap = engine.readTelemetrySnapshot()
        // Without Built-In ADB Engine or Root in unit test JVM, blocked metrics must NOT be fabricated
        assertNull(snap.gpuUsagePercent)
        assertTrue(snap.gpuHistory.isEmpty())
        assertFalse(snap.hasRealCpuClocks)
        assertEquals(0, snap.cpuAvgClockMhz)
        assertNull(snap.realCpuTempCelsius)
        assertFalse(snap.isCpuTempEstimated)
        assertTrue(snap.cpuTempHistory.isEmpty())

        val (_, _, receipt) = engine.applyProGameGraphicsProfile(
            apps = emptyList(),
            protectedSet = emptySet(),
            restrictedSet = emptySet(),
            graphicsConfig = cfg,
            targetGamePackage = null
        )
        assertTrue(receipt.actionName.isNotBlank())
        assertTrue(receipt.usedTier == PrivilegeTier.STANDARD || receipt.usedTier == PrivilegeTier.USAGE_WATCHER)
    }

    @Test
    fun `fps meter ingests privileged surfaceflinger sample without inflating`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tracker = FpsMeterTracker(context)
        tracker.ingestPrivilegedSample(
            ElevatedPrivilegeBridge.PrivilegedFpsSample(
                measuredFps = 54,
                avgFrameTimeMs = 18.5f,
                onePercentLowFps = 48,
                droppedFrames = 2,
                sourceLabel = "SurfaceFlinger"
            )
        )
        val stats = tracker.stats.value
        assertEquals(54, stats.currentFps)
        assertEquals(54, stats.baseFps)
        assertEquals(1.0f, stats.frameGenMultiplier, 0.001f)
        assertEquals(18.5f, stats.frameTimeMs, 0.01f)
        assertEquals("SurfaceFlinger", stats.fpsSourceLabel)
    }

    @Test
    fun `deep storage cleaner classifies junk safely and leaves APKs unchecked by default`() {
        assertEquals(JunkCategoryType.OBSOLETE_APKS, DeepStorageCleaner.classifySafFile("game_installer.apk", 24_000_000L))
        assertEquals(JunkCategoryType.OBSOLETE_APKS, DeepStorageCleaner.classifySafFile("bundle.xapk", 48_000_000L))
        assertEquals(JunkCategoryType.TEMP_AND_LOGS, DeepStorageCleaner.classifySafFile("crash.log", 12_000L))
        assertEquals(JunkCategoryType.TEMP_AND_LOGS, DeepStorageCleaner.classifySafFile("download.crdownload", 5_000L))
        assertEquals(JunkCategoryType.THUMBNAIL_CACHES, DeepStorageCleaner.classifySafFile("thumbdata4-123", 900_000L))
        assertEquals(JunkCategoryType.RESIDUAL_AND_EMPTY, DeepStorageCleaner.classifySafFile("empty.dat", 0L))
        assertNull(DeepStorageCleaner.classifySafFile("vacation_photo.jpg", 2_400_000L))

        assertFalse(DeepStorageCleaner.isSafeShellDeleteTarget("/sdcard/Android/data/../DCIM/Camera"))
        assertFalse(DeepStorageCleaner.isSafeShellDeleteTarget("/sdcard/DCIM/Camera/img.jpg;rm -rf /"))
        assertFalse(DeepStorageCleaner.isSafeShellDeleteTarget("/sdcard/Documents/work.pdf"))
        assertTrue(DeepStorageCleaner.isSafeShellDeleteTarget("/sdcard/Android/data/com.demo.app/cache"))
        assertTrue(DeepStorageCleaner.isSafeShellDeleteTarget("/sdcard/DCIM/.thumbnails"))
        assertTrue(DeepStorageCleaner.isSafeShellDeleteTarget("/sdcard/Download/temp_file.tmp"))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val bridge = ElevatedPrivilegeBridge(context, RootAccessManager())
        val cleaner = DeepStorageCleaner(context, bridge)
        val safGroups = listOf(
            JunkCategoryGroup(
                type = JunkCategoryType.OBSOLETE_APKS,
                items = listOf(
                    JunkScanItem(
                        id = "apk_1",
                        category = JunkCategoryType.OBSOLETE_APKS,
                        title = "old.apk",
                        subtitle = "Downloads",
                        sizeBytes = 10_000_000L,
                        isSelected = JunkCategoryType.OBSOLETE_APKS.isSafeDefault,
                        safUriString = "content://demo/apk_1"
                    )
                )
            ),
            JunkCategoryGroup(
                type = JunkCategoryType.TEMP_AND_LOGS,
                items = listOf(
                    JunkScanItem(
                        id = "tmp_1",
                        category = JunkCategoryType.TEMP_AND_LOGS,
                        title = "debug.log",
                        subtitle = "Downloads",
                        sizeBytes = 50_000L,
                        isSelected = JunkCategoryType.TEMP_AND_LOGS.isSafeDefault,
                        safUriString = "content://demo/tmp_1"
                    )
                )
            )
        )
        val scan = cleaner.buildCategorizedScan(
            apps = emptyList(),
            reclaimableRamBytes = 128_000_000L,
            existingCategories = safGroups,
            includePrivilegedDiskProbe = false
        )
        val apkCat = scan.categories.first { it.type == JunkCategoryType.OBSOLETE_APKS }
        val tmpCat = scan.categories.first { it.type == JunkCategoryType.TEMP_AND_LOGS }
        assertEquals(0, apkCat.selectedCount)
        assertEquals(1, tmpCat.selectedCount)
        assertTrue(scan.totalFoundBytes >= 128_000_000L + 10_050_000L)
        assertTrue(scan.totalSelectedBytes < scan.totalFoundBytes)
    }

    @Test
    fun `root access manager probes diagnostics safely and enumerates modern root managers`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val rootManager = RootAccessManager()
        val diag = rootManager.probeRootDiagnostics(context)
        assertFalse(diag.isGranted)
        assertTrue(diag.failureReasonAr.isNotBlank())
        assertTrue(diag.failureReasonEn.isNotBlank())
        assertTrue(RootManagerType.entries.contains(RootManagerType.MAGISK))
        assertTrue(RootManagerType.entries.contains(RootManagerType.KERNELSU))
        assertTrue(RootManagerType.entries.contains(RootManagerType.KERNELSU_NEXT))
        assertTrue(RootManagerType.entries.contains(RootManagerType.APATCH))
    }

    @Test
    fun `foreground game guard runs non-destructively when game is already in foreground`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = SystemTelemetryEngine(context)
        val outcome = engine.runSmartBoost(
            apps = emptyList(),
            protectedSet = setOf("com.pubg.imobile"),
            restrictedSet = setOf("com.pubg.imobile"),
            clearOwnCache = false,
            activeForegroundPackage = "com.pubg.imobile",
            allowGlobalKillAll = false
        )
        assertTrue(outcome.trimmedProcessCount >= 0)
        val (_, _, receipt) = engine.applyProGameGraphicsProfile(
            apps = emptyList(),
            protectedSet = emptySet(),
            restrictedSet = emptySet(),
            graphicsConfig = GameGraphicsConfig(),
            targetGamePackage = "com.pubg.imobile",
            isGameAlreadyForeground = true
        )
        assertTrue(receipt.actionName.isNotBlank())
    }

    @Test
    fun `system power tools disk speed benchmark measures real io and removes temp file`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bridge = ElevatedPrivilegeBridge(context, RootAccessManager())
        val powerTools = SystemPowerToolsEngine(context, bridge)
        val res = powerTools.runDiskSpeedBenchmark()
        assertTrue(res.sequentialReadMbps > 0f)
        assertTrue(res.sequentialWriteMbps > 0f)
        assertTrue(res.randomReadIops >= 100)
        assertTrue(res.ratingAr.isNotBlank())
        assertTrue(res.ratingEn.isNotBlank())
        assertFalse(File(context.cacheDir, "a_manager_disk_bench.tmp").exists())
    }

    @Test
    fun `root failure diagnosis distinguishes missing binary from prompt denial and safe display scaling is bounded`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val rootManager = RootAccessManager()
        val diag = rootManager.probeRootDiagnostics(context)
        assertFalse(diag.isGranted)
        assertEquals(RootFailureReason.NO_SU_BINARY, diag.failureCode)

        val bridge = ElevatedPrivilegeBridge(context, rootManager)
        val plan150 = bridge.buildSafeDisplayScalePlan(150)
        assertEquals(150, plan150.requestedPercent)
        assertTrue(plan150.safeGlobalFactor in 1.0f..1.25f)
        assertEquals(0, plan150.targetWidth % 8)
        assertEquals(0, plan150.targetHeight % 8)
        assertTrue(plan150.targetDensity in 160..560)

        val plan200 = bridge.buildSafeDisplayScalePlan(200)
        assertEquals(200, plan200.requestedPercent)
        assertTrue(plan200.safeGlobalFactor <= 1.25f)
        assertEquals(0, plan200.targetWidth % 8)
        assertEquals(0, plan200.targetHeight % 8)
        assertTrue(plan200.targetDensity in 160..560)
        bridge.destroy()
    }

    @Test
    fun `thermal 24h history store persists samples, prunes old entries, and breaks down throttling events`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = ThermalHistoryStore(context)
        store.clearHistory()

        val baseTime = 1_700_000_000_000L
        // Sample older than 24h should be pruned
        store.appendSample(
            ThermalHistorySample(
                timestampMs = baseTime - ThermalHistoryStore.WINDOW_24H_MS - 10_000L,
                batteryTempC = 50.0f,
                cpuTempC = 80.0f,
                osThermalStatus = 3,
                isThrottled = true
            ),
            nowMs = baseTime
        )
        // Normal, Warm, Throttled #1, Cool, Throttled #2
        store.appendSample(ThermalHistorySample(baseTime - 400_000L, 32.0f, 45.0f, 0, false), nowMs = baseTime)
        store.appendSample(ThermalHistorySample(baseTime - 300_000L, 38.5f, 60.0f, 1, false), nowMs = baseTime)
        store.appendSample(ThermalHistorySample(baseTime - 200_000L, 42.5f, 70.0f, 2, true), nowMs = baseTime)
        store.appendSample(ThermalHistorySample(baseTime - 100_000L, 35.0f, 52.0f, 0, false), nowMs = baseTime)
        val summary = store.appendSample(ThermalHistorySample(baseTime, 43.0f, 72.0f, 3, true), nowMs = baseTime)

        assertEquals(5, summary.samples.size)
        assertEquals(43.0f, summary.peakBatteryTempC, 0.01f)
        assertEquals(32.0f, summary.minBatteryTempC, 0.01f)
        assertEquals(72.0f, summary.peakCpuTempC ?: 0f, 0.01f)
        assertEquals(2, summary.throttlingEventCount)
        assertEquals(100, summary.normalPercent + summary.warmPercent + summary.throttledPercent)
        assertTrue(summary.throttledPercent > 0)

        // Fresh store instance reads persisted disk snapshot
        val reloaded = ThermalHistoryStore(context).readSummary(nowMs = baseTime)
        assertEquals(5, reloaded.samples.size)
        assertEquals(2, reloaded.throttlingEventCount)

        val cleared = store.clearHistory()
        assertTrue(cleared.samples.isEmpty())
    }

    @Test
    fun `adb protocol client signs tokens, encodes 524-byte rsa struct, and creates x509 cert`() {
        val kpg = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }
        val keyPair = kpg.generateKeyPair()

        val pubPayload = AdbProtocolClient.encodeAdbPublicKeyBase64(keyPair.public, "AManagerTest")
        val pubStr = String(pubPayload, Charsets.UTF_8)
        assertTrue(pubStr.endsWith(" AManagerTest\u0000"))
        val b64Part = pubStr.substringBefore(" AManagerTest")
        val decodedStruct = android.util.Base64.decode(b64Part, android.util.Base64.NO_WRAP)
        assertEquals(524, decodedStruct.size)

        val token = ByteArray(20) { it.toByte() }
        val sig = AdbProtocolClient.signAdbToken(token, keyPair.private)
        assertEquals(256, sig.size)

        val cert = AdbProtocolClient.buildSelfSignedX509Cert(keyPair)
        assertTrue(cert.subjectX500Principal.name.contains("AManagerADB"))
        assertEquals(6 + 2 + 12, AdbProtocolClient.checksumBytes(byteArrayOf(6, 2, 12)))
    }

    @Test
    fun `built in adb pairing parser auto-extracts 6-digit code and port from notifications and clipboard`() {
        val (c1, p1) = BuiltInAdbEngine.extractPairingInfoFromText("123456:37891")
        assertEquals("123456", c1)
        assertEquals(37891, p1)

        val (c2, p2) = BuiltInAdbEngine.extractPairingInfoFromText("رمز الاقتران 654321 المنفذ 192.168.1.15:41234")
        assertEquals("654321", c2)
        assertEquals(41234, p2)

        val (c3, p3) = BuiltInAdbEngine.extractPairingInfoFromText("849201")
        assertEquals("849201", c3)
        assertNull(p3)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = BuiltInAdbEngine(context)
        engine.applyQuickPairCodeAndPort("445566", 39012)
        assertEquals("445566", engine.state.value.autoDetectedCode)
        assertEquals(39012, engine.state.value.autoDetectedPort)

        var notifiedCode = ""
        var notifiedPort: Int? = null
        BuiltInAdbEngine.onQuickPairSubmitted = { c, p ->
            notifiedCode = c
            notifiedPort = p
        }
        BuiltInAdbEngine.submitQuickPairFromNotification("رمز 987654 المنفذ 41235")
        assertEquals("987654", notifiedCode)
        assertEquals(41235, notifiedPort)
    }

    @Test
    fun `display overdrive engine exposes up to 240hz targets and dns shield excludes vpn`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bridge = ElevatedPrivilegeBridge(context, RootAccessManager())
        val powerTools = SystemPowerToolsEngine(context, bridge)
        val displayState = powerTools.readSystemDisplayTuningState()
        assertTrue(displayState.hardwareMaxHz >= 60)
        assertTrue(displayState.overdriveTargetHzOptions.containsAll(listOf(60, 90, 120, 144, 165, 240)))

        val dnsState = DnsShieldState()
        assertEquals(DnsShieldMode.OFF, dnsState.activeMode)
        assertFalse(DnsShieldMode.entries.any { it.name.contains("VPN") })
        bridge.destroy()
    }

    @Test
    fun `battery diagnosis computes capacity degradation, thermal severity, and grades accurately`() {
        assertEquals(
            BatteryDiagnosisGrade.A_PLUS,
            BatteryChargerEngine.resolveDiagnosisGrade(
                healthCode = BatteryManager.BATTERY_HEALTH_GOOD,
                estimatedHealthPercent = 96,
                cycleCount = 120,
                tempCelsius = 31.5f
            )
        )
        assertEquals(
            BatteryDiagnosisGrade.B,
            BatteryChargerEngine.resolveDiagnosisGrade(
                healthCode = BatteryManager.BATTERY_HEALTH_GOOD,
                estimatedHealthPercent = 82,
                cycleCount = 620,
                tempCelsius = 34.0f
            )
        )
        assertEquals(
            BatteryDiagnosisGrade.REPLACE,
            BatteryChargerEngine.resolveDiagnosisGrade(
                healthCode = BatteryManager.BATTERY_HEALTH_DEAD,
                estimatedHealthPercent = 52,
                cycleCount = 980,
                tempCelsius = 36.0f
            )
        )

        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = BatteryChargerEngine(context, RootAccessManager())
        val chargerState = BatteryChargerState(
            designCapacityMah = 5000,
            estimatedCapacityMah = 4250,
            estimatedHealthPercent = 85,
            cycleCount = 310,
            tempCelsius = 43.5f,
            healthCode = BatteryManager.BATTERY_HEALTH_OVERHEAT,
            voltageRippleMv = 240
        )
        val diag = engine.buildBatteryDiagnosisSnapshot(chargerState, TelemetrySnapshot())
        assertEquals(15, diag.degradationPercent)
        assertEquals(750, diag.degradationMahLost)
        assertEquals(310, diag.cycleCount)
        assertEquals(ThermalSeverity.OVERHEAT, diag.thermalSeverity)
        assertTrue(diag.recommendationsAr.isNotEmpty())
        assertTrue(diag.recommendationsEn.isNotEmpty())
    }

    @Test
    fun `built in wireless adb engine generates rsa identity and inspects root readiness safely`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val adbEngine = BuiltInAdbEngine(context)
        val initial = adbEngine.state.value
        assertTrue(initial.keyFingerprint.isNotBlank())
        assertFalse(initial.isConnected)

        val report = adbEngine.inspectRootReadiness(RootAccessManager())
        assertTrue(report.architectureAbi.isNotBlank())
        assertTrue(report.partitionScheme.contains("boot.img"))
        assertTrue(report.readinessSummaryAr.isNotBlank())
        assertTrue(report.readinessSummaryEn.isNotBlank())
    }

    @Test
    fun `storage trim and cache flush cleans temp leftovers without failing on non privileged devices`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bridge = ElevatedPrivilegeBridge(context, RootAccessManager())
        val powerTools = SystemPowerToolsEngine(context, bridge)
        val tempLeftover = File(context.cacheDir, "a_manager_test_tmp.log").apply {
            writeText("temporary benchmark output")
        }
        assertTrue(tempLeftover.exists())

        val outcome = powerTools.runStorageTrimAndCacheFlush()
        assertTrue(outcome.reclaimedCacheBytes >= 0L)
        assertTrue(outcome.summaryAr.isNotBlank())
        assertTrue(outcome.summaryEn.isNotBlank())
        assertFalse(tempLeftover.exists())
        bridge.destroy()
    }

    @Test
    fun `adb spake25519 key agreement and pairing aes128gcm roundtrip succeed`() {
        val secret = "123456".toByteArray(Charsets.UTF_8)
        val client = AdbPairingClient.Spake25519Role.createClient(secret)
        val server = AdbPairingClient.Spake25519Role.createServerForTest(secret)

        val clientMsg = client.generateMessage()
        val serverMsg = server.generateMessage()
        assertEquals(32, clientMsg.size)
        assertEquals(32, serverMsg.size)

        val aliceKey = client.processPeerMessage(serverMsg)
        val bobKey = server.processPeerMessage(clientMsg)
        assertTrue(aliceKey.contentEquals(bobKey))

        val aliceCipher = AdbPairingClient.PairingAes128Gcm(aliceKey)
        val bobCipher = AdbPairingClient.PairingAes128Gcm(bobKey)
        val peerPayload = ByteArray(8192) { (it % 127).toByte() }

        val encrypted = aliceCipher.encrypt(peerPayload)
        val decrypted = bobCipher.decrypt(encrypted)
        assertTrue(peerPayload.contentEquals(decrypted))
    }

    @Test
    fun `multi-connection download engine clamps 1 to 128 threads and classifies media`() {
        assertEquals(1, MultiConnectionDownloadEngine.clampConnections(0))
        assertEquals(64, MultiConnectionDownloadEngine.clampConnections(64))
        assertEquals(128, MultiConnectionDownloadEngine.clampConnections(999))

        val tinySegments = MultiConnectionDownloadEngine.buildSegments(totalBytes = 10_000L, requestedConnections = 128)
        assertEquals(1, tinySegments.size)

        val segments = MultiConnectionDownloadEngine.buildSegments(totalBytes = 10_000_000L, requestedConnections = 128)
        assertEquals(128, segments.size)
        assertEquals(0L, segments.first().startByte)
        assertEquals(9_999_999L, segments.last().endByte)
        val coveredBytes = segments.sumOf { it.endByte - it.startByte + 1L }
        assertEquals(10_000_000L, coveredBytes)

        assertTrue(MultiConnectionDownloadEngine.isSniffableMediaUrl("https://cdn.example.com/movie_1080p.mp4"))
        assertTrue(MultiConnectionDownloadEngine.isSniffableMediaUrl("https://img.example.com/wallpaper_4k.webp"))
        assertEquals(
            DownloadMediaType.VIDEO,
            MultiConnectionDownloadEngine.classifyMediaType("https://cdn.example.com/clip.mp4", "video/mp4", "clip.mp4")
        )
        assertEquals(
            DownloadMediaType.IMAGE,
            MultiConnectionDownloadEngine.classifyMediaType("https://cdn.example.com/pic.png", "image/png", "pic.png")
        )
        assertEquals(
            "bundle_v2.apk",
            MultiConnectionDownloadEngine.parseContentDispositionFilename("attachment; filename=\"bundle_v2.apk\"")
        )
        assertEquals(
            "https://example.com/file.zip",
            MultiConnectionDownloadEngine.normalizeDownloadUrl("  Check https://example.com/file.zip now! ")
        )
    }

    @Test
    fun `localization supports 16 world languages with accurate directionality and dictionaries`() {
        assertTrue(AppLanguage.entries.size >= 16)
        assertEquals(androidx.compose.ui.unit.LayoutDirection.Rtl, getLayoutDirectionForLanguage("ARABIC"))
        assertEquals(androidx.compose.ui.unit.LayoutDirection.Rtl, getLayoutDirectionForLanguage("PERSIAN"))
        assertEquals(androidx.compose.ui.unit.LayoutDirection.Rtl, getLayoutDirectionForLanguage("URDU"))
        assertEquals(androidx.compose.ui.unit.LayoutDirection.Ltr, getLayoutDirectionForLanguage("ENGLISH"))
        assertEquals(androidx.compose.ui.unit.LayoutDirection.Ltr, getLayoutDirectionForLanguage("JAPANESE"))
        assertEquals(androidx.compose.ui.unit.LayoutDirection.Ltr, getLayoutDirectionForLanguage("FRENCH"))

        val frText = appTextForEnum(AppLanguage.FRENCH, "الرئيسية", "Home")
        val esText = appTextForEnum(AppLanguage.SPANISH, "الأداء", "Performance")
        assertTrue(frText.isNotBlank())
        assertTrue(esText.isNotBlank())
        assertTrue(MainTab.entries.contains(MainTab.DOWNLOADS))
        assertTrue(MainTab.entries.contains(MainTab.THEMES))
        assertTrue(MainTab.entries.contains(MainTab.SPLIT_SCREEN))

        // Verify newly added keys and dynamic patterns translate across non-AR/EN languages
        assertEquals("Thèmes", appTextForEnum(AppLanguage.FRENCH, "السمات", "Themes"))
        assertEquals("Dividir", appTextForEnum(AppLanguage.SPANISH, "تقسيم", "Split"))
        assertEquals("双窗格分屏工作区", appTextForEnum(AppLanguage.CHINESE, "تقسيم الشاشة المزدوج", "Dual-Pane Split Screen"))
        assertTrue(appTextForEnum(AppLanguage.GERMAN, "قائمة IDM (3)", "IDM Queue (3)").contains("3"))
        assertTrue(appTextForEnum(AppLanguage.RUSSIAN, "تنزيل 32x", "Download 32x").contains("32x"))
        val frActivate = appTextForEnum(AppLanguage.FRENCH, "تفعيل واقتران", "Activate & Pair")
        assertTrue(frActivate.isNotBlank() && frActivate != "Activate & Pair")
    }

    @Test
    fun `theme catalog engine exposes 8 authentic curated os themes without procedural generator`() {
        assertEquals(8, ThemeCatalogEngine.TOTAL_THEMES)
        val themes = ThemeCatalogEngine.CURATED_THEMES
        assertEquals(8, themes.size)
        assertEquals(themes.size, themes.map { it.id }.toSet().size)
        assertEquals("iOS 18 Light", ThemeCatalogEngine.getThemeById(ThemeCatalogEngine.FEATURED_IOS_GLASS_LIGHT_ID).name)
        assertEquals("iOS 18 Dark", ThemeCatalogEngine.getThemeById(ThemeCatalogEngine.FEATURED_IOS_MIDNIGHT_ID).name)
        assertEquals("One UI 7 Light", ThemeCatalogEngine.getThemeById(ThemeCatalogEngine.FEATURED_ONE_UI_LIGHT_ID).name)
        assertEquals("One UI 7 Dark", ThemeCatalogEngine.getThemeById(ThemeCatalogEngine.FEATURED_ONE_UI_DARK_ID).name)
        assertEquals("Nothing OS", ThemeCatalogEngine.getThemeById(ThemeCatalogEngine.FEATURED_NOTHING_ID).name)
        assertFalse(ThemeCatalogEngine.getThemeById(0).isDark)
        assertTrue(ThemeCatalogEngine.getThemeById(1).isDark)
    }

    @Test
    fun `download engine sniffs magic bytes and replaces bin extension with real format`() {
        val mp4Header = byteArrayOf(0x00, 0x00, 0x00, 0x18, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte(), 'm'.code.toByte(), 'p'.code.toByte(), '4'.code.toByte(), '2'.code.toByte())
        val pngHeader = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        val jpgHeader = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
        val webpHeader = "RIFF\u0000\u0000\u0000\u0000WEBP".toByteArray(Charsets.ISO_8859_1)
        val mp3Header = byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 0x03, 0x00)
        val pdfHeader = "%PDF-1.7".toByteArray(Charsets.ISO_8859_1)
        val zipHeader = byteArrayOf(0x50, 0x4B, 0x03, 0x04)

        assertEquals("mp4" to "video/mp4", MultiConnectionDownloadEngine.sniffMagicExtensionAndMime(mp4Header))
        assertEquals("png" to "image/png", MultiConnectionDownloadEngine.sniffMagicExtensionAndMime(pngHeader))
        assertEquals("jpg" to "image/jpeg", MultiConnectionDownloadEngine.sniffMagicExtensionAndMime(jpgHeader))
        assertEquals("webp" to "image/webp", MultiConnectionDownloadEngine.sniffMagicExtensionAndMime(webpHeader))
        assertEquals("mp3" to "audio/mpeg", MultiConnectionDownloadEngine.sniffMagicExtensionAndMime(mp3Header))
        assertEquals("pdf" to "application/pdf", MultiConnectionDownloadEngine.sniffMagicExtensionAndMime(pdfHeader))
        assertEquals("zip" to "application/zip", MultiConnectionDownloadEngine.sniffMagicExtensionAndMime(zipHeader))

        val (mp4Name, mp4Mime) = MultiConnectionDownloadEngine.resolveSmartFileNameAndMime(
            currentName = "video_file.bin",
            finalUrl = "https://cdn.example.com/stream.bin",
            suggestedFromDisposition = null,
            serverMime = "application/octet-stream",
            magicBytes = mp4Header
        )
        assertTrue(mp4Name.endsWith(".mp4"))
        assertEquals("video/mp4", mp4Mime)

        val (jpgName, jpgMime) = MultiConnectionDownloadEngine.resolveSmartFileNameAndMime(
            currentName = "image.bin",
            finalUrl = "https://cdn.example.com/photo?format=jpg",
            suggestedFromDisposition = null,
            serverMime = "application/octet-stream",
            magicBytes = jpgHeader
        )
        assertTrue(jpgName.endsWith(".jpg"))
        assertEquals("image/jpeg", jpgMime)

        val (apkName, _) = MultiConnectionDownloadEngine.resolveSmartFileNameAndMime(
            currentName = "release.bin",
            finalUrl = "https://cdn.example.com/app-release.apk?download=1",
            suggestedFromDisposition = null,
            serverMime = "application/octet-stream",
            magicBytes = zipHeader
        )
        assertTrue(apkName.endsWith(".apk"))
    }

    @Test
    fun `glassmorphism config maps blur intensity to radius, percent, and effective frost alpha`() {
        val off = com.example.ui.theme.GlassmorphismConfig(enabled = false, blurIntensity = 0.8f)
        assertEquals(0, off.toBlurRadiusPx())
        assertEquals(0.96f, off.effectiveSurfaceAlpha(), 0.001f)

        val mid = com.example.ui.theme.GlassmorphismConfig(enabled = true, blurIntensity = 0.5f, tintOpacity = 0.55f)
        assertEquals(50, mid.blurPercent())
        assertEquals(36, mid.toBlurRadiusPx())
        assertTrue(mid.effectiveSurfaceAlpha() in 0.55f..0.85f)

        val max = com.example.ui.theme.GlassmorphismConfig(enabled = true, blurIntensity = 1.0f, tintOpacity = 0.8f)
        assertEquals(100, max.blurPercent())
        assertEquals(72, max.toBlurRadiusPx())
        assertTrue(max.specularRimAlpha(isDark = true) > 0.30f)
    }

    @Test
    fun `external adb bridge helper generates practical termux, ladb, and pc commands`() {
        val termux = com.example.data.ExternalAdbBridgeHelper.buildGuide(
            type = com.example.data.ExternalAdbBridgeType.TERMUX,
            packageName = "com.aistudio.systempulse.k9x4m2",
            detectedHost = "172.20.10.2",
            detectedPairPort = 39213,
            detectedConnectPort = 37021
        )
        assertEquals(4, termux.steps.size)
        assertTrue(termux.steps[0].command.contains("android-tools"))
        assertTrue(termux.steps[1].command.contains("adb kill-server"))
        // Hotspot IP must be replaced with loopback 127.0.0.1 for on-device Termux
        assertTrue(termux.primaryCommand.contains("adb pair 127.0.0.1:39213"))
        assertFalse(termux.primaryCommand.contains("172.20.10.2"))
        assertTrue(termux.steps[3].command.contains("adb tcpip 5555"))
        assertEquals("com.termux", termux.targetAppPackage)

        val ladb = com.example.data.ExternalAdbBridgeHelper.buildGuide(
            type = com.example.data.ExternalAdbBridgeType.LADB,
            packageName = "com.aistudio.systempulse.k9x4m2",
            detectedHost = null,
            detectedPairPort = null,
            detectedConnectPort = null
        )
        // LADB runs inside adb shell directly — commands must NOT start with "adb "
        assertFalse(ladb.primaryCommand.startsWith("adb "))
        assertTrue(ladb.freeformGrantCommand.contains("enable_freeform_support 1"))
        assertTrue(ladb.freeformGrantCommand.contains("ACCESS_RESTRICTED_SETTINGS allow"))
        assertEquals("com.draco.ladb", ladb.targetAppPackage)

        val pc = com.example.data.ExternalAdbBridgeHelper.buildGuide(
            type = com.example.data.ExternalAdbBridgeType.PC_USB,
            packageName = "com.aistudio.systempulse.k9x4m2",
            detectedHost = null,
            detectedPairPort = null,
            detectedConnectPort = null
        )
        assertTrue(pc.primaryCommand.contains("force_resizable_activities 1"))
        assertTrue(pc.primaryCommand.contains("SYSTEM_ALERT_WINDOW allow"))
        assertTrue(com.example.data.AppFontPreset.entries.size >= 11)
    }

    @Test
    fun `launcher style exposes 5 distinct home launchers and split guard avoids fullscreen`() {
        val styles = com.example.launcher.LauncherStyle.entries
        assertEquals(5, styles.size)
        assertTrue(styles.contains(com.example.launcher.LauncherStyle.IOS))
        assertTrue(styles.contains(com.example.launcher.LauncherStyle.ONE_UI))
        assertTrue(styles.contains(com.example.launcher.LauncherStyle.PIXEL))
        assertTrue(styles.contains(com.example.launcher.LauncherStyle.NOTHING))
        assertTrue(styles.contains(com.example.launcher.LauncherStyle.HYPER_OS))
        // Ensure shapes/columns genuinely differ across launchers
        assertTrue(styles.map { it.iconShape }.toSet().size >= 4)
        assertEquals(5, com.example.launcher.LauncherStyle.ONE_UI.columns)
        assertEquals(4, com.example.launcher.LauncherStyle.IOS.columns)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = SystemTelemetryEngine(context)
        val splitOutcome = engine.triggerSystemSplitOrFreeform("com.nonexistent.fake", isHostInMultiWindow = false)
        assertEquals(SystemTelemetryEngine.SplitLaunchOutcome.NEEDS_FREEFORM_OR_DUAL_PANE, splitOutcome)

        // Confirm STLS StartTLS constant matches Android 11+ adbd wire protocol ("STLS" little-endian)
        assertEquals(0x534C5453, AdbProtocolClient.CMD_STLS)
    }

    @Test
    fun `new localization keys translate cleanly for glassmorphism, launcher, and bridges`() {
        val frGlass = appTextForEnum(AppLanguage.FRENCH, "الزجاج الضبابي", "Glassmorphism Blur")
        assertTrue(frGlass.isNotBlank() && frGlass != "Glassmorphism Blur")
        val esLauncher = appTextForEnum(AppLanguage.SPANISH, "لانشر النظام", "System Home Launcher (5 Layouts)")
        assertTrue(esLauncher.isNotBlank() && esLauncher != "System Home Launcher (5 Layouts)")
        val jaConnect = appTextForEnum(AppLanguage.JAPANESE, "اتصال 5555", "Connect 5555")
        assertTrue(jaConnect.contains("5555") && jaConnect != "Connect 5555")
    }

    @Test
    fun `battery heatmap store aggregates real samples and leaves unrecorded hours empty`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = com.example.data.BatteryThermal24hStore(context)
        store.clearAll()

        val nowMs = 1_750_000_000_000L
        val afterOne = store.recordSample(
            batteryTempC = 32.0f,
            cpuTempC = 48.0f,
            batteryPct = 78,
            healthPct = 94,
            voltageMv = 4120,
            isCharging = true,
            nowMs = nowMs
        )
        assertEquals(24, afterOne.size)
        assertEquals(1, afterOne.count { it.hasData })
        assertEquals(23, afterOne.count { !it.hasData })

        val afterTwo = store.recordSample(
            batteryTempC = 36.0f,
            cpuTempC = 54.0f,
            batteryPct = 82,
            healthPct = 94,
            voltageMv = 4180,
            isCharging = true,
            nowMs = nowMs + 10_000L
        )
        val latest = afterTwo.last()
        assertEquals(2, latest.sampleCount)
        assertEquals(34.0f, latest.avgBatteryTempC ?: 0f, 0.01f)
        assertEquals(51.0f, latest.avgCpuTempC ?: 0f, 0.01f)
        assertEquals(32.0f, latest.tempMin, 0.01f)
        assertEquals(36.0f, latest.tempMax, 0.01f)
        assertEquals(4150, latest.avgVoltageMv)
        assertTrue(latest.wasMostlyCharging)
        store.clearAll()
    }

    @Test
    fun `adb diagnostics flag vpn hotspot and port mismatch and spake2 derives matching keys`() {
        val (warnAr, warnEn) = BuiltInAdbEngine.buildEnvironmentDiagnostic(
            hasVpn = true,
            hasWifi = false,
            detectedHost = "172.20.10.2",
            pairingPort = 37021,
            connectPort = 37021
        )
        assertTrue(warnEn.contains("VPN"))
        assertTrue(warnEn.contains("Wi-Fi"))
        assertTrue(warnEn.contains("172.20.10.2"))
        assertTrue(warnEn.contains("Port mismatch"))
        assertTrue(warnAr.contains("VPN"))

        // Verify SPAKE2 Ed25519 key agreement matches with cofactor doubling fix
        val secret = "482910dummyEkmSecretBytes".toByteArray(Charsets.UTF_8)
        val alice = AdbPairingClient.Spake25519Role.createClient(secret)
        val bob = AdbPairingClient.Spake25519Role.createServerForTest(secret)
        val aliceMsg = alice.generateMessage()
        val bobMsg = bob.generateMessage()
        val aliceKey = alice.processPeerMessage(bobMsg)
        val bobKey = bob.processPeerMessage(aliceMsg)
        assertTrue(aliceKey.contentEquals(bobKey))
    }
}
