package com.example

import android.content.Context
import android.os.BatteryManager
import androidx.test.core.app.ApplicationProvider
import com.example.data.AntiLagConfig
import com.example.data.BatteryChargerEngine
import com.example.data.BatteryChargerState
import com.example.data.ElevatedPrivilegeBridge
import com.example.data.FpsMeterTracker
import com.example.data.FrameGenLevel
import com.example.data.GameGraphicsConfig
import com.example.data.GameModeConfig
import com.example.data.GameModeProfile
import com.example.data.MainTab
import com.example.data.OverlayPositionPreset
import com.example.data.PrivilegeTier
import com.example.data.RootAccessManager
import com.example.data.SystemTelemetryEngine
import com.example.data.UpscaleTechMode
import com.example.overlay.resolveActiveModeHeadline
import com.example.ui.components.normalizeGitHubRepoSlug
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
}
