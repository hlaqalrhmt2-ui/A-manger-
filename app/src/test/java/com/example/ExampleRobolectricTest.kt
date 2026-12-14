package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AntiLagConfig
import com.example.data.ElevatedPrivilegeBridge
import com.example.data.FpsMeterTracker
import com.example.data.FrameGenLevel
import com.example.data.GameGraphicsConfig
import com.example.data.GameModeConfig
import com.example.data.GameModeProfile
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
}
