package com.example

import android.content.Context
import android.os.BatteryManager
import androidx.test.core.app.ApplicationProvider
import com.example.data.AntiLagConfig
import com.example.data.BatteryChargerEngine
import com.example.data.BatteryChargerState
import com.example.data.BatteryDiagnosisGrade
import com.example.data.BuiltInAdbEngine
import com.example.data.DeepStorageCleaner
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
import com.example.data.OverlayPositionPreset
import com.example.data.PrivilegeTier
import com.example.data.RootAccessManager
import com.example.data.RootFailureReason
import com.example.data.RootManagerType
import com.example.data.SystemPowerToolsEngine
import com.example.data.SystemTelemetryEngine
import com.example.data.TelemetrySnapshot
import com.example.data.ThermalSeverity
import com.example.data.UpscaleTechMode
import com.example.net.LocalDnsVpnService
import com.example.overlay.resolveActiveModeHeadline
import com.example.ui.components.normalizeGitHubRepoSlug
import java.io.File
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
        // Without Shizuku or Root in unit test JVM, blocked metrics must NOT be fabricated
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
    fun `local dns vpn service constructs valid ipv4 udp dns response packet`() {
        // Minimal 20-byte IPv4 + 8-byte UDP header + 4-byte query payload (total 32 bytes)
        val req = ByteArray(32)
        req[0] = 0x45.toByte()
        req[9] = 17 // UDP
        // Src IP: 10.111.222.1 -> Dst IP: 10.111.222.2
        req[12] = 10; req[13] = 111; req[14] = 222.toByte(); req[15] = 1
        req[16] = 10; req[17] = 111; req[18] = 222.toByte(); req[19] = 2
        // UDP srcPort = 51234 (0xC822), dstPort = 53 (0x0035)
        req[20] = 0xC8.toByte(); req[21] = 0x22
        req[22] = 0x00; req[23] = 0x35

        val dnsAnswerPayload = byteArrayOf(0x12, 0x34, 0x81.toByte(), 0x80.toByte(), 0x00, 0x01)
        val resp = LocalDnsVpnService.buildIpv4UdpResponse(req, 20, dnsAnswerPayload)!!

        assertEquals(28 + dnsAnswerPayload.size, resp.size)
        // Swapped src IP (now 10.111.222.2) & dst IP (now 10.111.222.1)
        assertEquals(2.toByte(), resp[15])
        assertEquals(1.toByte(), resp[19])
        // Swapped UDP srcPort = 53, dstPort = 51234
        assertEquals(0x00.toByte(), resp[20])
        assertEquals(0x35.toByte(), resp[21])
        assertEquals(0xC8.toByte(), resp[22])
        assertEquals(0x22.toByte(), resp[23])
        // Non-zero IPv4 and UDP checksums
        assertTrue((resp[10].toInt() != 0) || (resp[11].toInt() != 0))
        assertTrue((resp[26].toInt() != 0) || (resp[27].toInt() != 0))
        // Preserved DNS payload bytes
        assertEquals(0x12.toByte(), resp[28])
        assertEquals(0x34.toByte(), resp[29])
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
}
