package com.example.overlay

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Minimize
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.AntiLagConfig
import com.example.data.FpsLiveStats
import com.example.data.GameGraphicsConfig
import com.example.data.ManagedAppInfo
import com.example.data.TelemetrySnapshot
import com.example.ui.components.AppIconImage
import com.example.ui.components.TaskManagerSparkline
import com.example.ui.formatBytes
import com.example.ui.formatPercent
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.MonoMetricSmall
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

enum class ForegroundKind {
    NONE_OR_HOME,
    GAME,
    APP
}

data class EntryAnimationBannerState(
    val title: String,
    val subtitle: String,
    val isGame: Boolean,
    val renderBadge: String,
    val token: Long
)

data class MiniPopupPreset(
    val label: String,
    val url: String
)

val DEFAULT_MINI_PRESETS = listOf(
    MiniPopupPreset("Instagram", "https://www.instagram.com/"),
    MiniPopupPreset("YouTube", "https://m.youtube.com/"),
    MiniPopupPreset("WhatsApp", "https://web.whatsapp.com/"),
    MiniPopupPreset("Telegram", "https://web.telegram.org/"),
    MiniPopupPreset("X", "https://x.com/"),
    MiniPopupPreset("Google", "https://www.google.com/")
)

fun resolveSafeMiniAppUrl(packageName: String, appName: String): String {
    return when {
        packageName.contains("instagram") -> "https://www.instagram.com/"
        packageName.contains("youtube") -> "https://m.youtube.com/"
        packageName.contains("whatsapp") -> "https://web.whatsapp.com/"
        packageName.contains("telegram") -> "https://web.telegram.org/"
        packageName.contains("twitter") || packageName == "com.x.android" -> "https://x.com/"
        packageName.contains("facebook") -> "https://m.facebook.com/"
        packageName.contains("tiktok") || packageName.contains("musically") -> "https://www.tiktok.com/"
        packageName.contains("reddit") -> "https://www.reddit.com/"
        packageName.contains("discord") -> "https://discord.com/app"
        else -> "https://www.google.com/search?q=${Uri.encode(appName)}"
    }
}

fun isSafeWebUrl(rawUrl: String): Boolean {
    val uri = runCatching { Uri.parse(rawUrl.trim()) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase() ?: return false
    return scheme == "https" || scheme == "http"
}

@Composable
fun FloatingHudOverlayContent(
    telemetry: TelemetrySnapshot,
    fpsStats: FpsLiveStats,
    graphicsConfig: GameGraphicsConfig,
    antiLagConfig: AntiLagConfig,
    quickApps: List<ManagedAppInfo>,
    actionNote: String?,
    isExpanded: Boolean,
    onDragDelta: (Float, Float) -> Unit,
    onToggleExpand: () -> Unit,
    onCleanRam: () -> Unit,
    onQuickCool: () -> Unit,
    onCycleFrameGen: () -> Unit,
    onCycleUpscaler: () -> Unit,
    onLaunchMiniApp: (ManagedAppInfo) -> Unit,
    onOpenWebMiniPopup: (String, String) -> Unit,
    onTogglePin: () -> Unit,
    onCloseOverlay: () -> Unit
) {
    val tc = LocalTelemetryColors.current
    val fpsColor = when {
        fpsStats.currentFps >= (fpsStats.targetHz * 0.85f).toInt() -> tc.ramAccent
        fpsStats.currentFps >= (fpsStats.targetHz * 0.60f).toInt() -> tc.batteryAccent
        else -> tc.dangerAccent
    }
    val gpuPercent = telemetry.gpuHistory.lastOrNull() ?: 0f
    val pinned = graphicsConfig.fpsOverlayPinned

    if (!isExpanded) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.93f),
            border = BorderStroke(1.2.dp, (if (pinned) tc.ramAccent else fpsColor).copy(alpha = 0.75f)),
            shadowElevation = 8.dp
        ) {
            Row(
                modifier = Modifier
                    .pointerInput(pinned) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            if (!pinned) {
                                onDragDelta(dragAmount.x, dragAmount.y)
                            }
                        }
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(fpsColor)
                )
                Text(
                    text = "${fpsStats.currentFps}/${fpsStats.targetHz} FPS",
                    style = MonoMetricMedium,
                    fontWeight = FontWeight.Bold,
                    color = fpsColor
                )
                Text(
                    text = "CPU ${telemetry.cpuUsagePercent.roundToInt()}% • ${telemetry.cpuTempCelsius.roundToInt()}°",
                    style = MonoMetricSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = tc.cpuAccent.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "${graphicsConfig.frameGenLevel.badge} • ${graphicsConfig.upscaleTech.badge}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tc.cpuAccent,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                IconButton(
                    onClick = onTogglePin,
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("hud_compact_pin_button")
                ) {
                    Icon(
                        imageVector = if (pinned) Icons.Rounded.Lock else Icons.Rounded.PushPin,
                        contentDescription = if (pinned) "إلغاء التثبيت" else "تثبيت الشريط",
                        tint = if (pinned) tc.ramAccent else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(
                    onClick = onCleanRam,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CleaningServices,
                        contentDescription = "تنظيف الرام",
                        tint = tc.ramAccent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(
                    onClick = onToggleExpand,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = "توسيع النافذة",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    } else {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
            border = BorderStroke(1.2.dp, (if (pinned) tc.ramAccent else tc.cpuAccent).copy(alpha = 0.65f)),
            shadowElevation = 12.dp,
            modifier = Modifier.widthIn(min = 296.dp, max = 336.dp)
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(fpsColor.copy(alpha = 0.09f), Color.Transparent)
                        )
                    )
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(pinned) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                if (!pinned) {
                                    onDragDelta(dragAmount.x, dragAmount.y)
                                }
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (pinned) Icons.Rounded.Lock else Icons.Rounded.DragIndicator,
                            contentDescription = if (pinned) "مثبّت" else "سحب",
                            tint = if (pinned) tc.ramAccent else tc.mutedText,
                            modifier = Modifier.size(18.dp)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Speed,
                            contentDescription = null,
                            tint = fpsColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "تحليل اللعب و FPS",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(onClick = onTogglePin, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = if (pinned) "إلغاء التثبيت" else "تثبيت",
                                tint = if (pinned) tc.ramAccent else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(onClick = onToggleExpand, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "تصغير للشريط",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = onCloseOverlay, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "إغلاق",
                                tint = tc.dangerAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Live Measured FPS & Frame Pacing Sparkline
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, tc.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${fpsStats.currentFps}",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = fpsColor
                                )
                                Text(
                                    text = "FPS / ${fpsStats.targetHz}Hz",
                                    style = MonoMetricSmall,
                                    color = tc.mutedText,
                                    modifier = Modifier.padding(bottom = 3.dp)
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = String.format("%.1f ms", fpsStats.frameTimeMs),
                                    style = MonoMetricSmall,
                                    color = tc.cpuAccent
                                )
                                Text(
                                    text = "1% Low: ${fpsStats.onePercentLowFps} • ثبات ${fpsStats.stabilityPercent}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tc.mutedText
                                )
                            }
                        }

                        TaskManagerSparkline(
                            points = fpsStats.fpsHistory,
                            accentColor = fpsColor,
                            maxValue = fpsStats.targetHz.toFloat().coerceAtLeast(60f),
                            showGrid = true,
                            showPeakGuide = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                        )
                    }
                }

                // Hardware Stats Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HudMiniStat("CPU", formatPercent(telemetry.cpuUsagePercent), tc.cpuAccent, Modifier.weight(1f))
                    HudMiniStat("GPU", formatPercent(gpuPercent), tc.storageAccent, Modifier.weight(1f))
                    HudMiniStat("RAM حر", formatBytes(telemetry.ramAvailableBytes), tc.ramAccent, Modifier.weight(1f))
                    HudMiniStat("حرارة", "${telemetry.cpuTempCelsius.roundToInt()}°C", tc.batteryAccent, Modifier.weight(1f))
                }

                // Realistic Quick Controls: Pacing Mode, Render Scale, Anti-Lag
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = onCycleFrameGen,
                        shape = RoundedCornerShape(10.dp),
                        color = tc.ramAccent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, tc.ramAccent.copy(alpha = 0.45f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                            Text("ثبات الإطار", style = MaterialTheme.typography.labelSmall, color = tc.mutedText)
                            Text(graphicsConfig.frameGenLevel.badge, style = MonoMetricSmall, color = tc.ramAccent)
                        }
                    }

                    Surface(
                        onClick = onCycleUpscaler,
                        shape = RoundedCornerShape(10.dp),
                        color = tc.cpuAccent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, tc.cpuAccent.copy(alpha = 0.45f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                            Text("دقة الرندر", style = MaterialTheme.typography.labelSmall, color = tc.mutedText)
                            Text(graphicsConfig.upscaleTech.badge, style = MonoMetricSmall, color = tc.cpuAccent)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = tc.batteryAccent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, tc.batteryAccent.copy(alpha = 0.4f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                            Text("منع التعليق", style = MaterialTheme.typography.labelSmall, color = tc.mutedText)
                            Text(
                                text = if (antiLagConfig.persistentBackground) "مستمر" else "نشط",
                                style = MonoMetricSmall,
                                color = tc.batteryAccent
                            )
                        }
                    }
                }

                // Action Buttons: RAM Cleaner + Cool
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = onCleanRam,
                        shape = RoundedCornerShape(10.dp),
                        color = tc.ramAccent,
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CleaningServices,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "تنظيف الرام",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }

                    Surface(
                        onClick = onQuickCool,
                        shape = RoundedCornerShape(10.dp),
                        color = tc.cpuAccent.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, tc.cpuAccent.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AcUnit,
                                contentDescription = null,
                                tint = tc.cpuAccent,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "تبريد وتقليص",
                                style = MaterialTheme.typography.labelMedium,
                                color = tc.cpuAccent
                            )
                        }
                    }
                }

                if (!actionNote.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = tc.ramAccent.copy(alpha = 0.18f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Bolt, contentDescription = null, tint = tc.ramAccent, modifier = Modifier.size(14.dp))
                            Text(
                                text = actionNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = tc.ramAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Floating Mini-Window Shortcuts (never exits game!)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = "فتح تطبيق بنافذة مصغّرة فوق اللعبة:",
                        style = MaterialTheme.typography.labelSmall,
                        color = tc.mutedText
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DEFAULT_MINI_PRESETS.take(4).forEach { preset ->
                            Surface(
                                onClick = { onOpenWebMiniPopup(preset.label, preset.url) },
                                shape = RoundedCornerShape(8.dp),
                                color = tc.cpuAccent.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, tc.cpuAccent.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tc.cpuAccent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    if (quickApps.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            quickApps.forEach { app ->
                                Surface(
                                    onClick = { onLaunchMiniApp(app) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.width(56.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 5.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        AppIconImage(drawable = app.icon, contentDescription = app.appName, size = 28.dp)
                                        Text(
                                            text = app.appName,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ForegroundEntryAnimationBanner(
    state: EntryAnimationBannerState?
) {
    val tc = LocalTelemetryColors.current
    var visible by remember(state?.token) { mutableStateOf(false) }
    LaunchedEffect(state?.token) {
        if (state != null) {
            visible = true
            delay(2150L)
            visible = false
        }
    }
    AnimatedVisibility(
        visible = state != null && visible,
        enter = fadeIn() + scaleIn(initialScale = 0.86f),
        exit = fadeOut() + scaleOut(targetScale = 0.92f)
    ) {
        state?.let { banner ->
            val accent = if (banner.isGame) tc.ramAccent else tc.cpuAccent
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                border = BorderStroke(1.5.dp, accent),
                shadowElevation = 14.dp,
                modifier = Modifier.widthIn(min = 240.dp, max = 330.dp)
            ) {
                Row(
                    modifier = Modifier
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(accent.copy(alpha = 0.18f), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.20f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (banner.isGame) Icons.Rounded.SportsEsports else Icons.Rounded.Apps,
                            contentDescription = banner.title,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = banner.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                        Text(
                            text = banner.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accent.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = banner.renderBadge,
                            style = MonoMetricSmall,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SideMiniToolsDockOverlay(
    foregroundKind: ForegroundKind,
    isPinned: Boolean,
    fpsOverlayEnabled: Boolean,
    renderBadge: String,
    quickApps: List<ManagedAppInfo>,
    onDragY: (Float) -> Unit,
    onToggleFpsHud: () -> Unit,
    onBoostRam: () -> Unit,
    onCoolThermal: () -> Unit,
    onCycleRenderScale: () -> Unit,
    onTogglePin: () -> Unit,
    onOpenMiniPopup: (String, String) -> Unit,
    onLaunchMiniApp: (ManagedAppInfo) -> Unit
) {
    val tc = LocalTelemetryColors.current
    var expanded by remember { mutableStateOf(false) }
    val accent = if (foregroundKind == ForegroundKind.GAME) tc.ramAccent else tc.cpuAccent

    Row(verticalAlignment = Alignment.CenterVertically) {
        // Slim Side Handle Pill
        Surface(
            onClick = { expanded = !expanded },
            shape = RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp, topEnd = 6.dp, bottomEnd = 6.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            border = BorderStroke(1.2.dp, accent.copy(alpha = 0.7f)),
            shadowElevation = 6.dp,
            modifier = Modifier
                .pointerInput(isPinned) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        if (!isPinned) {
                            onDragY(dragAmount.y)
                        }
                    }
                }
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ChevronRight else Icons.Rounded.ChevronLeft,
                    contentDescription = "شريط الأدوات الجانبي",
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Icon(
                    imageVector = if (foregroundKind == ForegroundKind.GAME) Icons.Rounded.SportsEsports else Icons.Rounded.Apps,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        AnimatedVisibility(visible = expanded) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                border = BorderStroke(1.2.dp, accent.copy(alpha = 0.65f)),
                shadowElevation = 12.dp,
                modifier = Modifier
                    .padding(start = 6.dp)
                    .width(210.dp)
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (foregroundKind == ForegroundKind.GAME) "أدوات الألعاب" else "أدوات مصغّرة",
                            style = MaterialTheme.typography.titleSmall,
                            color = accent
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            IconButton(onClick = onTogglePin, modifier = Modifier.size(28.dp)) {
                                Icon(
                                    imageVector = if (isPinned) Icons.Rounded.Lock else Icons.Rounded.PushPin,
                                    contentDescription = "تثبيت",
                                    tint = if (isPinned) tc.ramAccent else tc.mutedText,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            IconButton(onClick = { expanded = false }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "طي", modifier = Modifier.size(15.dp))
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DockActionTile(
                            icon = Icons.Rounded.CleaningServices,
                            label = "تسريع",
                            accent = tc.ramAccent,
                            onClick = onBoostRam,
                            modifier = Modifier.weight(1f)
                        )
                        DockActionTile(
                            icon = Icons.Rounded.AcUnit,
                            label = "تبريد",
                            accent = tc.cpuAccent,
                            onClick = onCoolThermal,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DockActionTile(
                            icon = Icons.Rounded.Speed,
                            label = if (fpsOverlayEnabled) "FPS نشط" else "شريط FPS",
                            accent = if (fpsOverlayEnabled) tc.ramAccent else tc.mutedText,
                            onClick = onToggleFpsHud,
                            modifier = Modifier.weight(1f)
                        )
                        DockActionTile(
                            icon = Icons.Rounded.Bolt,
                            label = "رندر $renderBadge",
                            accent = tc.batteryAccent,
                            onClick = onCycleRenderScale,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text(
                        text = "نافذة عائمة سريعة:",
                        style = MaterialTheme.typography.labelSmall,
                        color = tc.mutedText
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        DEFAULT_MINI_PRESETS.forEach { p ->
                            Surface(
                                onClick = {
                                    onOpenMiniPopup(p.label, p.url)
                                    expanded = false
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = accent.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = p.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                    if (quickApps.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            quickApps.take(5).forEach { app ->
                                Surface(
                                    onClick = {
                                        onLaunchMiniApp(app)
                                        expanded = false
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                ) {
                                    Box(modifier = Modifier.padding(4.dp)) {
                                        AppIconImage(drawable = app.icon, contentDescription = app.appName, size = 26.dp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DockActionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun FloatingMiniPopupWindowContent(
    title: String,
    targetUrl: String,
    targetPackage: String?,
    isMinimized: Boolean,
    isFocusableForKeyboard: Boolean,
    widthDp: Float,
    heightDp: Float,
    onDragPosition: (Float, Float) -> Unit,
    onResizeDelta: (Float, Float) -> Unit,
    onSelectUrl: (String, String) -> Unit,
    onToggleKeyboardFocus: () -> Unit,
    onToggleMinimize: () -> Unit,
    onTryOpenNativeFreeform: (String) -> Unit,
    onClosePopup: () -> Unit
) {
    val tc = LocalTelemetryColors.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var progress by remember { mutableIntStateOf(100) }
    var loadedUrl by remember(targetUrl) { mutableStateOf(if (isSafeWebUrl(targetUrl)) targetUrl else "https://www.google.com/") }

    if (isMinimized) {
        Surface(
            onClick = onToggleMinimize,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            border = BorderStroke(1.8.dp, tc.cpuAccent),
            shadowElevation = 10.dp,
            modifier = Modifier
                .size(54.dp)
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onDragPosition(dragAmount.x, dragAmount.y)
                    }
                }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.OpenInFull,
                    contentDescription = "استعادة النافذة المصغّرة",
                    tint = tc.cpuAccent,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        return
    }

    val safeWidth = widthDp.coerceIn(260f, 410f).dp
    val safeHeight = heightDp.coerceIn(300f, 540f).dp

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
        border = BorderStroke(1.5.dp, tc.cpuAccent),
        shadowElevation = 16.dp,
        modifier = Modifier
            .width(safeWidth)
            .height(safeHeight)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Draggable Title Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tc.cpuAccent.copy(alpha = 0.14f))
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            onDragPosition(dragAmount.x, dragAmount.y)
                        }
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = { webViewRef?.takeIf { it.canGoBack() }?.goBack() },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع", modifier = Modifier.size(16.dp))
                    }
                    IconButton(
                        onClick = { webViewRef?.reload() },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "تحديث", modifier = Modifier.size(16.dp))
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = onToggleKeyboardFocus,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Keyboard,
                            contentDescription = "تفعيل الكتابة والكيبورد",
                            tint = if (isFocusableForKeyboard) tc.ramAccent else tc.mutedText,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (!targetPackage.isNullOrBlank()) {
                        IconButton(
                            onClick = { onTryOpenNativeFreeform(targetPackage) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInNew,
                                contentDescription = "محاولة الفتح بنافذة النظام",
                                tint = tc.cpuAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    IconButton(onClick = onToggleMinimize, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Minimize, contentDescription = "تصغير لفقاعة", modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onClosePopup, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "إغلاق النافذة", tint = tc.dangerAccent, modifier = Modifier.size(16.dp))
                    }
                }
            }

            // Quick Social / App Switcher Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DEFAULT_MINI_PRESETS.forEach { preset ->
                    val selected = loadedUrl.contains(Uri.parse(preset.url).host.orEmpty(), ignoreCase = true)
                    Surface(
                        onClick = {
                            loadedUrl = preset.url
                            onSelectUrl(preset.label, preset.url)
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) tc.cpuAccent.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (selected) tc.cpuAccent else tc.cardBorder)
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) tc.cpuAccent else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (progress in 1..99) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = tc.cpuAccent
                )
            }

            // Embedded WebView that stays INSIDE the floating window (never exits game!)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.databaseEnabled = true
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            settings.setSupportZoom(true)
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    progress = newProgress
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val url = request?.url?.toString().orEmpty()
                                    return !isSafeWebUrl(url)
                                }
                            }
                            loadUrl(loadedUrl)
                            webViewRef = this
                        }
                    },
                    update = { wv ->
                        webViewRef = wv
                        if (isSafeWebUrl(loadedUrl) && wv.url != loadedUrl && wv.originalUrl != loadedUrl) {
                            wv.loadUrl(loadedUrl)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Bottom Resize Drag Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            onResizeDelta(dragAmount.x, dragAmount.y)
                        }
                    }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isFocusableForKeyboard) "الكيبورد مفعّل • اسحب هنا لتغيير الحجم"
                    else "اضغط أيقونة الكيبورد للكتابة • اسحب لتغيير الحجم",
                    style = MaterialTheme.typography.labelSmall,
                    color = tc.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Rounded.DragHandle,
                    contentDescription = "تغيير حجم النافذة",
                    tint = tc.cpuAccent,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun HudMiniStat(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = LocalTelemetryColors.current.mutedText, maxLines = 1)
            Text(
                text = value,
                style = MonoMetricSmall,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
