package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ElevatedPrivilegeBridge
import com.example.data.FpsMeterTracker
import com.example.data.FrameGenLevel
import com.example.data.GameGraphicsConfig
import com.example.data.PrivilegeTier
import com.example.data.RootAccessManager
import com.example.data.SystemTelemetryEngine
import com.example.data.UpscaleTechMode
import com.example.overlay.isSafeWebUrl
import com.example.overlay.resolveSafeMiniAppUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        assertEquals("تيربو بلس", appName)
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
    }

    @Test
    fun `elevated privilege bridge initializes safely without Play Protect triggers`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bridge = ElevatedPrivilegeBridge(context, RootAccessManager())
        bridge.initialize()
        val snap = bridge.refreshStatus()
        assertTrue(
            snap.activeTier == PrivilegeTier.STANDARD ||
                snap.activeTier == PrivilegeTier.USAGE_WATCHER
        )
        assertFalse(snap.isRootGranted)
        val adbCmd = bridge.getAdbGrantCommand()
        assertFalse(adbCmd.contains("WRITE_SECURE_SETTINGS"))
        assertTrue(adbCmd.contains("SYSTEM_ALERT_WINDOW"))
        assertTrue(adbCmd.contains("enable_freeform_support"))
        bridge.destroy()
    }

    @Test
    fun `floating mini popup URL sanitizer enforces http and https only`() {
        assertTrue(isSafeWebUrl("https://www.instagram.com/"))
        assertTrue(isSafeWebUrl("http://example.com/path"))
        assertFalse(isSafeWebUrl("javascript:alert(1)"))
        assertFalse(isSafeWebUrl("file:///etc/passwd"))
        assertFalse(isSafeWebUrl("content://com.example.secret"))
        assertEquals("https://www.instagram.com/", resolveSafeMiniAppUrl("com.instagram.android", "Instagram"))
        assertEquals("https://m.youtube.com/", resolveSafeMiniAppUrl("com.google.android.youtube", "YouTube"))
        assertEquals("https://web.whatsapp.com/", resolveSafeMiniAppUrl("com.whatsapp", "WhatsApp"))
    }

    @Test
    fun `telemetry engine mini launch returns popup fallback and reads snapshot cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = SystemTelemetryEngine(context)
        val outcome = engine.launchMiniAppFromOverlay("com.instagram.android")
        assertEquals(SystemTelemetryEngine.MiniLaunchOutcome.REQUIRES_IN_APP_POPUP, outcome)
        val snap = engine.readTelemetrySnapshot()
        assertTrue(snap.cpuCores >= 1)
        assertTrue(snap.ramTotalBytes > 0L)
    }
}
