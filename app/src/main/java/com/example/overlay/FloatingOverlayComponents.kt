package com.example.overlay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPasteGo
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Minimize
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.AntiLagConfig
import com.example.data.BuiltInAdbState
import com.example.data.FpsLiveStats
import com.example.data.GameGraphicsConfig
import com.example.data.GameModeConfig
import com.example.data.GameModeProfile
import com.example.data.ManagedAppInfo
import com.example.data.PrivilegeStatusSnapshot
import com.example.data.TelemetrySnapshot
import com.example.ui.components.AppIconImage
import com.example.ui.components.TaskManagerSparkline
import com.example.ui.formatBytes
import com.example.ui.formatClockMhz
import com.example.ui.formatPercent
import com.example.ui.localization.appText
import com.example.ui.theme.LocalGlassmorphismConfig
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.glassSurface
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.MonoMetricSmall
import kotlinx.coroutines.delay
import kotlin.math.abs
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

fun resolveActiveModeHeadline(
    gameModeConfig: GameModeConfig,
    graphicsConfig: GameGraphicsConfig,
    antiLagConfig: AntiLagConfig
): String {
    val profileLabel = when (gameModeConfig.profile) {
        GameModeProfile.ECO_GAMING -> "اقتصادي"
        GameModeProfile.BALANCED -> "متوازن"
        GameModeProfile.PERFORMANCE -> "أداء فائق"
    }
    return buildString {
        append(profileLabel)
        if (gameModeConfig.isActive) append(" • وضع اللعب")
        if (antiLagConfig.persistentBackground) append(" • ${antiLagConfig.mode.label}")
        append(" • ${graphicsConfig.upscaleTech.badge}")
    }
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
    onDragEnd: () -> Unit = {},
    onToggleTouchThrough: () -> Unit = {},
    onToggleExpand: () -> Unit,
    onCleanRam: () -> Unit,
    onQuickCool: () -> Unit,
    onCycleFrameGen: () -> Unit,
    onCycleUpscaler: () -> Unit,
    onLaunchMiniApp: (ManagedAppInfo) -> Unit,
    onOpenDeviceStatusPopup: () -> Unit,
    onTogglePin: () -> Unit,
    onCloseOverlay: () -> Unit
) {
    val tc = LocalTelemetryColors.current
    val fpsColor = when {
        fpsStats.currentFps >= (fpsStats.targetHz * 0.85f).toInt() -> tc.ramAccent
        fpsStats.currentFps >= (fpsStats.targetHz * 0.60f).toInt() -> tc.batteryAccent
        else -> tc.dangerAccent
    }
    val gpuPercent = telemetry.gpuUsagePercent
    val pinned = graphicsConfig.fpsOverlayPinned
    val bgAlpha = graphicsConfig.overlayOpacity.coerceIn(0.25f, 1.0f)

    if (!isExpanded) {
        val glass = LocalGlassmorphismConfig.current
        // Sleek frosted Glassmorphism Game Pill with optional Android 12+ hardware blur behind window
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = if (glass.enabled) Color.Transparent else MaterialTheme.colorScheme.surface.copy(alpha = bgAlpha.coerceAtLeast(0.72f)),
            border = if (glass.enabled) null else BorderStroke(1.dp, (if (pinned) tc.ramAccent else fpsColor).copy(alpha = 0.72f)),
            shadowElevation = if (glass.enabled) 6.dp else 2.dp,
            modifier = if (glass.enabled) {
                Modifier.glassSurface(
                    shape = RoundedCornerShape(22.dp),
                    baseColor = MaterialTheme.colorScheme.surface,
                    config = glass,
                    accentGlow = if (pinned) tc.ramAccent else fpsColor
                )
            } else Modifier
        ) {
            Row(
                modifier = Modifier
                    .pointerInput(pinned) {
                        detectDragGestures(onDragEnd = onDragEnd) { change, dragAmount ->
                            change.consume()
                            if (!pinned) {
                                onDragDelta(dragAmount.x, dragAmount.y)
                            }
                        }
                    }
                    .padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(fpsColor)
                )
                Text(
                    text = "${fpsStats.currentFps} FPS",
                    style = MonoMetricMedium,
                    fontWeight = FontWeight.Bold,
                    color = fpsColor
                )
                val compactGpu = gpuPercent?.let { " • GPU ${it.roundToInt()}%" } ?: ""
                val compactTemp = telemetry.realCpuTempCelsius?.let { "CPU ${it.roundToInt()}°" }
                    ?: "${telemetry.batteryTempCelsius.roundToInt()}°C"
                Text(
                    text = "${String.format("%.1f", fpsStats.frameTimeMs)}ms$compactGpu • RAM ${telemetry.ramPercent.roundToInt()}% • $compactTemp",
                    style = MonoMetricSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(
                    onClick = onCleanRam,
                    modifier = Modifier.testTag("hud_compact_clean_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CleaningServices,
                        contentDescription = "تنظيف الرام",
                        tint = tc.ramAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onToggleExpand,
                    modifier = Modifier.testTag("hud_compact_expand_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = "توسيع النافذة",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    } else {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = bgAlpha),
            border = BorderStroke(1.2.dp, (if (pinned) tc.ramAccent else tc.cpuAccent).copy(alpha = 0.65f)),
            shadowElevation = 12.dp,
            modifier = Modifier.widthIn(min = 296.dp, max = 340.dp)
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
                            detectDragGestures(onDragEnd = onDragEnd) { change, dragAmount ->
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
                            text = "A Manager",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = fpsColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = fpsStats.fpsSourceLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = fpsColor,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                        IconButton(onClick = onToggleTouchThrough) {
                            Icon(
                                imageVector = Icons.Rounded.TouchApp,
                                contentDescription = "وضع الشبح / تمرير اللمس",
                                tint = if (graphicsConfig.overlayTouchThrough) tc.batteryAccent else tc.mutedText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = onOpenDeviceStatusPopup) {
                            Icon(
                                imageVector = Icons.Rounded.MonitorHeart,
                                contentDescription = "حالة الجهاز",
                                tint = tc.cpuAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = onTogglePin) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = if (pinned) "إلغاء التثبيت" else "تثبيت",
                                tint = if (pinned) tc.ramAccent else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = onToggleExpand) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "تصغير للشريط",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = onCloseOverlay) {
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

                // Honest Hardware Stats Row (hides GPU % when locked without Built-In ADB / Root)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HudMiniStat("CPU", formatPercent(telemetry.cpuUsagePercent), tc.cpuAccent, Modifier.weight(1f))
                    if (gpuPercent != null) {
                        HudMiniStat("GPU", formatPercent(gpuPercent), tc.storageAccent, Modifier.weight(1f))
                    }
                    HudMiniStat("RAM حر", formatBytes(telemetry.ramAvailableBytes), tc.ramAccent, Modifier.weight(1f))
                    val tempTitle = if (telemetry.realCpuTempCelsius != null) "CPU / Bat" else "البطارية"
                    val tempVal = telemetry.realCpuTempCelsius?.let {
                        "${it.roundToInt()}°/${telemetry.batteryTempCelsius.roundToInt()}°"
                    } ?: "${telemetry.batteryTempCelsius.roundToInt()}°C"
                    HudMiniStat(tempTitle, tempVal, tc.batteryAccent, Modifier.weight(1f))
                }

                // Realistic Quick Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = onCycleFrameGen,
                        shape = RoundedCornerShape(10.dp),
                        color = tc.ramAccent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, tc.ramAccent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                            Text("إطار ${fpsStats.maxSupportedHz}Hz", style = MaterialTheme.typography.labelSmall, color = tc.mutedText)
                            Text(graphicsConfig.frameGenLevel.badge, style = MonoMetricSmall, color = tc.ramAccent)
                        }
                    }

                    Surface(
                        onClick = onCycleUpscaler,
                        shape = RoundedCornerShape(10.dp),
                        color = tc.cpuAccent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, tc.cpuAccent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                            Text("الدقة ${graphicsConfig.renderScalePercent}%", style = MaterialTheme.typography.labelSmall, color = tc.mutedText)
                            Text(graphicsConfig.upscaleTech.badge, style = MonoMetricSmall, color = tc.cpuAccent)
                        }
                    }

                    Surface(
                        onClick = onOpenDeviceStatusPopup,
                        shape = RoundedCornerShape(10.dp),
                        color = tc.batteryAccent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, tc.batteryAccent.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                            Text("حالة الجهاز", style = MaterialTheme.typography.labelSmall, color = tc.mutedText)
                            Text(
                                text = if (antiLagConfig.persistentBackground) "مستمر" else "فتح",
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
                            .heightIn(min = 48.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CleaningServices,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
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
                            .heightIn(min = 48.dp)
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
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .width(56.dp)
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

@Composable
fun ForegroundEntryAnimationBanner(
    state: EntryAnimationBannerState?
) {
    val tc = LocalTelemetryColors.current
    var visible by remember(state?.token) { mutableStateOf(false) }
    var progressTarget by remember(state?.token) { mutableFloatStateOf(0f) }
    val sweepProgress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "entry_sweep"
    )
    LaunchedEffect(state?.token) {
        if (state != null) {
            visible = true
            progressTarget = 1f
            delay(2350L)
            visible = false
        } else {
            progressTarget = 0f
        }
    }
    AnimatedVisibility(
        visible = state != null && visible,
        enter = fadeIn(tween(200)) +
            slideInVertically(initialOffsetY = { -it / 2 }) +
            scaleIn(initialScale = 0.84f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
        exit = fadeOut(tween(240)) +
            slideOutVertically(targetOffsetY = { -it / 2 }) +
            scaleOut(targetScale = 0.90f)
    ) {
        state?.let { banner ->
            val accent = if (banner.isGame) Color(0xFF3DDC84) else tc.cpuAccent
            val secondary = if (banner.isGame) tc.cpuAccent else tc.storageAccent
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
                border = BorderStroke(1.6.dp, accent),
                shadowElevation = 18.dp,
                modifier = Modifier.widthIn(min = 264.dp, max = 348.dp)
            ) {
                Column(
                    modifier = Modifier
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    accent.copy(alpha = 0.22f),
                                    secondary.copy(alpha = 0.12f),
                                    Color.Transparent
                                )
                            )
                        )
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(accent.copy(alpha = 0.30f), secondary.copy(alpha = 0.18f))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (banner.isGame) Icons.Rounded.SportsEsports else Icons.Rounded.Apps,
                                contentDescription = banner.title,
                                tint = accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = banner.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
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
                            shape = RoundedCornerShape(10.dp),
                            color = accent.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = banner.renderBadge,
                                style = MonoMetricSmall,
                                fontWeight = FontWeight.Bold,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (banner.isGame) {
                        LinearProgressIndicator(
                            progress = { sweepProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = accent,
                            trackColor = accent.copy(alpha = 0.16f)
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
    overlayTouchThrough: Boolean = false,
    isAnchoredOnStart: Boolean = false,
    renderBadge: String,
    ramPercentText: String,
    quickApps: List<ManagedAppInfo>,
    allUserApps: List<ManagedAppInfo>,
    pinnedPackages: Set<String>,
    pendingPopupApp: ManagedAppInfo? = null,
    hasClipboardUrl: Boolean = false,
    onExpandedChanged: (Boolean) -> Unit = {},
    onDragY: (Float) -> Unit,
    onFreeDrag: (Float, Float) -> Unit = { _, dy -> onDragY(dy) },
    onSnapHorizontalEdge: () -> Unit = {},
    onToggleFpsHud: () -> Unit,
    onToggleTouchThrough: () -> Unit = {},
    onBoostRam: () -> Unit,
    onCoolThermal: () -> Unit,
    onCycleRenderScale: () -> Unit,
    onTogglePin: () -> Unit,
    onLaunchApp: (ManagedAppInfo) -> Unit,
    onLaunchPendingSplit: (ManagedAppInfo) -> Unit = {},
    onLaunchPendingFullscreen: (ManagedAppInfo) -> Unit = {},
    onEnableFreeformNow: () -> Unit = {},
    onDismissPendingPopup: () -> Unit = {},
    onTogglePinApp: (String) -> Unit,
    onOpenDeviceStatusPopup: () -> Unit,
    onQuickDownloadClipboard: () -> Unit = {},
    onLaunchCurrentSplitScreen: () -> Unit = {},
    onOpenAdbQuickPair: () -> Unit = {}
) {
    val tc = LocalTelemetryColors.current
    var expanded by remember { mutableStateOf(false) }
    var customizingApps by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableIntStateOf(0) }
    val accent = if (foregroundKind == ForegroundKind.GAME) tc.ramAccent else Color(0xFF3DDC84)

    LaunchedEffect(expanded) {
        onExpandedChanged(expanded)
    }

    LaunchedEffect(pendingPopupApp) {
        if (pendingPopupApp != null) {
            selectedTab = 1
        }
    }

    val semiCircleHandle: @Composable () -> Unit = {
        val handleShape = if (isAnchoredOnStart) {
            RoundedCornerShape(topStart = 2.dp, bottomStart = 2.dp, topEnd = 32.dp, bottomEnd = 32.dp)
        } else {
            RoundedCornerShape(topStart = 32.dp, bottomStart = 32.dp, topEnd = 2.dp, bottomEnd = 2.dp)
        }
        val handleAlign = if (isAnchoredOnStart) Alignment.CenterStart else Alignment.CenterEnd

        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .width(48.dp)
                .height(68.dp)
                .pointerInput(expanded) {
                    detectDragGestures(
                        onDragEnd = {
                            if (!expanded) {
                                onSnapHorizontalEdge()
                            }
                        },
                        onDragCancel = {
                            if (!expanded) {
                                onSnapHorizontalEdge()
                            }
                        }
                    ) { change, dragAmount ->
                        change.consume()
                        if (!expanded) {
                            onFreeDrag(dragAmount.x, dragAmount.y)
                        } else {
                            onDragY(dragAmount.y)
                        }
                    }
                }
                .clickable {
                    if (expanded) customizingApps = false
                    expanded = !expanded
                }
                .testTag("edge_swipe_handle"),
            contentAlignment = handleAlign
        ) {
            Surface(
                shape = handleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = if (expanded) 0.97f else 0.90f),
                shadowElevation = 6.dp,
                border = BorderStroke(1.5.dp, accent.copy(alpha = 0.95f)),
                modifier = Modifier
                    .width(28.dp)
                    .height(58.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    accent.copy(alpha = 0.24f),
                                    Color.Transparent,
                                    accent.copy(alpha = 0.14f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val arcPad = 3.dp.toPx()
                        val startAngle = if (isAnchoredOnStart) -75f else 105f
                        drawArc(
                            color = accent.copy(alpha = 0.65f),
                            startAngle = startAngle,
                            sweepAngle = 150f,
                            useCenter = false,
                            topLeft = Offset(arcPad, arcPad),
                            size = Size(size.width - arcPad * 2, size.height - arcPad * 2),
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Text(
                            text = "A",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = accent
                        )
                    }
                }
            }
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        if (isAnchoredOnStart) {
            semiCircleHandle()
        }
        AnimatedVisibility(visible = expanded) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
                border = BorderStroke(1.4.dp, accent.copy(alpha = 0.78f)),
                shadowElevation = 14.dp,
                modifier = Modifier
                    .padding(horizontal = 6.dp)
                    .width(292.dp)
                    .testTag("side_command_drawer")
            ) {
                Column(
                    modifier = Modifier
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(accent.copy(alpha = 0.10f), Color.Transparent)
                            )
                        )
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    // Drawer Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = accent.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                                modifier = Modifier.size(26.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "A",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = accent
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = if (customizingApps) {
                                        appText("تخصيص التطبيقات", "Customize Apps")
                                    } else {
                                        appText("مركز النوافذ السريع", "Command Dock")
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "RAM $ramPercentText • $renderBadge",
                                    style = MonoMetricSmall,
                                    color = tc.mutedText,
                                    maxLines = 1
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                            IconButton(
                                onClick = {
                                    customizingApps = !customizingApps
                                    selectedTab = 1
                                }
                            ) {
                                Icon(
                                    imageVector = if (customizingApps) Icons.Rounded.CheckCircle else Icons.Rounded.Edit,
                                    contentDescription = appText("تخصيص التطبيقات", "Customize Apps"),
                                    tint = if (customizingApps) tc.ramAccent else tc.cpuAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(onClick = onTogglePin) {
                                Icon(
                                    imageVector = if (isPinned) Icons.Rounded.Lock else Icons.Rounded.PushPin,
                                    contentDescription = appText("تثبيت", "Pin"),
                                    tint = if (isPinned) tc.ramAccent else tc.mutedText,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    customizingApps = false
                                    expanded = false
                                }
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = appText("إغلاق", "Close"),
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }

                    // 3-Tab Switcher
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DockTabPill(
                            label = appText("سريع", "Quick"),
                            selected = selectedTab == 0 && !customizingApps,
                            accent = accent,
                            onClick = {
                                customizingApps = false
                                selectedTab = 0
                            },
                            modifier = Modifier.weight(1f)
                        )
                        DockTabPill(
                            label = appText("تطبيقات وتقسيم", "Apps/Split"),
                            selected = selectedTab == 1 || customizingApps,
                            accent = tc.cpuAccent,
                            onClick = { selectedTab = 1 },
                            modifier = Modifier.weight(1f)
                        )
                        DockTabPill(
                            label = appText("نوافذ و IDM", "IDM/ADB"),
                            selected = selectedTab == 2 && !customizingApps,
                            accent = tc.batteryAccent,
                            onClick = {
                                customizingApps = false
                                selectedTab = 2
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (customizingApps) {
                        Text(
                            text = appText("اختر التطبيقات التي تريد تشغيلها من الشريط (حتى 12):", "Select pinned drawer apps (up to 12):"),
                            style = MaterialTheme.typography.labelSmall,
                            color = tc.mutedText
                        )
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            items(allUserApps, key = { it.packageName }) { app ->
                                val picked = pinnedPackages.contains(app.packageName)
                                Surface(
                                    onClick = { onTogglePinApp(app.packageName) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (picked) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                    border = BorderStroke(1.dp, if (picked) accent else tc.cardBorder),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        AppIconImage(drawable = app.icon, contentDescription = app.appName, size = 26.dp)
                                        Text(
                                            text = app.appName,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = if (picked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                            contentDescription = null,
                                            tint = if (picked) accent else tc.mutedText,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        when (selectedTab) {
                            0 -> {
                                // Tab 0: Quick Boost, Cool, FPS HUD, Touch-Through, Device Status
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    DockActionTile(
                                        icon = Icons.Rounded.CleaningServices,
                                        label = appText("رام $ramPercentText", "RAM $ramPercentText"),
                                        accent = tc.ramAccent,
                                        onClick = onBoostRam,
                                        modifier = Modifier.weight(1f)
                                    )
                                    DockActionTile(
                                        icon = Icons.Rounded.AcUnit,
                                        label = appText("تبريد", "Cool"),
                                        accent = tc.cpuAccent,
                                        onClick = onCoolThermal,
                                        modifier = Modifier.weight(1f)
                                    )
                                    DockActionTile(
                                        icon = Icons.Rounded.Speed,
                                        label = if (fpsOverlayEnabled) "FPS ON" else appText("شريط FPS", "FPS HUD"),
                                        accent = if (fpsOverlayEnabled) tc.ramAccent else tc.mutedText,
                                        onClick = onToggleFpsHud,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    DockActionTile(
                                        icon = Icons.Rounded.MonitorHeart,
                                        label = appText("الحالة", "Status"),
                                        accent = tc.cpuAccent,
                                        onClick = {
                                            onOpenDeviceStatusPopup()
                                            expanded = false
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    DockActionTile(
                                        icon = Icons.Rounded.TouchApp,
                                        label = if (overlayTouchThrough) appText("فك الشبح", "Unlock HUD") else appText("شبح اللمس", "Ghost"),
                                        accent = if (overlayTouchThrough) tc.batteryAccent else tc.mutedText,
                                        onClick = onToggleTouchThrough,
                                        modifier = Modifier.weight(1f)
                                    )
                                    DockActionTile(
                                        icon = Icons.Rounded.Bolt,
                                        label = renderBadge,
                                        accent = tc.ramAccent,
                                        onClick = onCycleRenderScale,
                                        modifier = Modifier.weight(0.85f)
                                    )
                                }

                                if (hasClipboardUrl) {
                                    Surface(
                                        onClick = {
                                            onQuickDownloadClipboard()
                                            expanded = false
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = tc.ramAccent.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, tc.ramAccent.copy(alpha = 0.5f)),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(Icons.Rounded.Download, contentDescription = null, tint = tc.ramAccent, modifier = Modifier.size(18.dp))
                                            Text(
                                                text = appText("تنزيل الرابط المنسوخ الآن (128x IDM)", "Download Copied URL (128x IDM)"),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = tc.ramAccent,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            1 -> {
                                // Tab 1: Apps & Split Screen
                                Surface(
                                    onClick = {
                                        onLaunchCurrentSplitScreen()
                                        expanded = false
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = tc.cpuAccent.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, tc.cpuAccent.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(Icons.Rounded.Splitscreen, contentDescription = null, tint = tc.cpuAccent, modifier = Modifier.size(17.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = appText("تقسيم شاشة التطبيق الحالي", "Split Current App Window"),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = tc.cpuAccent
                                        )
                                    }
                                }

                                if (pendingPopupApp != null) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = tc.batteryAccent.copy(alpha = 0.12f),
                                        border = BorderStroke(1.dp, tc.batteryAccent.copy(alpha = 0.55f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(9.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                AppIconImage(drawable = pendingPopupApp.icon, contentDescription = pendingPopupApp.appName, size = 22.dp)
                                                Text(
                                                    text = appText(
                                                        "خيارات فتح ${pendingPopupApp.appName}:",
                                                        "Launch ${pendingPopupApp.appName}:"
                                                    ),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.weight(1f),
                                                    maxLines = 2
                                                )
                                                IconButton(onClick = onDismissPendingPopup) {
                                                    Icon(Icons.Rounded.Close, contentDescription = appText("إلغاء", "Dismiss"), modifier = Modifier.size(16.dp))
                                                }
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Surface(
                                                    onClick = { onLaunchPendingSplit(pendingPopupApp) },
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = accent,
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .weight(1f)
                                                ) {
                                                    Text(
                                                        text = appText("تقسيم الشاشة", "Split Screen"),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onPrimary,
                                                        textAlign = TextAlign.Center,
                                                        maxLines = 1,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                                                    )
                                                }
                                                Surface(
                                                    onClick = onEnableFreeformNow,
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = tc.cpuAccent.copy(alpha = 0.18f),
                                                    border = BorderStroke(1.dp, tc.cpuAccent.copy(alpha = 0.5f)),
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .weight(1f)
                                                ) {
                                                    Text(
                                                        text = appText("تفعيل Freeform", "Freeform"),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = tc.cpuAccent,
                                                        textAlign = TextAlign.Center,
                                                        maxLines = 1,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                                                    )
                                                }
                                                Surface(
                                                    onClick = {
                                                        expanded = false
                                                        onLaunchPendingFullscreen(pendingPopupApp)
                                                    },
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .weight(0.7f)
                                                ) {
                                                    Text(
                                                        text = appText("فتح", "Open"),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        textAlign = TextAlign.Center,
                                                        maxLines = 1,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                if (quickApps.isEmpty()) {
                                    Surface(
                                        onClick = { customizingApps = true },
                                        shape = RoundedCornerShape(12.dp),
                                        color = accent.copy(alpha = 0.12f),
                                        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(appText("اضغط لإضافة تطبيقاتك المفضلة", "Add favorite apps"), style = MaterialTheme.typography.labelMedium, color = accent)
                                        }
                                    }
                                } else {
                                    val appRows = quickApps.chunked(3)
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        appRows.forEach { rowApps ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                rowApps.forEach { app ->
                                                    Surface(
                                                        onClick = { onLaunchApp(app) },
                                                        shape = RoundedCornerShape(12.dp),
                                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                                        border = BorderStroke(1.dp, tc.cardBorder),
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .weight(1f)
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                                            horizontalAlignment = Alignment.CenterHorizontally,
                                                            verticalArrangement = Arrangement.spacedBy(4.dp)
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
                                                repeat(3 - rowApps.size) {
                                                    Spacer(Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            else -> {
                                // Tab 2: Floating Windows + IDM Clipboard + Floating ADB Quick Pair
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    DockActionTile(
                                        icon = Icons.Rounded.Download,
                                        label = appText("تنزيل الحافظة", "IDM 128x"),
                                        accent = tc.ramAccent,
                                        onClick = {
                                            onQuickDownloadClipboard()
                                            expanded = false
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    DockActionTile(
                                        icon = Icons.Rounded.Radar,
                                        label = appText("شريط ADB", "ADB Pair"),
                                        accent = tc.cpuAccent,
                                        onClick = {
                                            onOpenAdbQuickPair()
                                            expanded = false
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    DockActionTile(
                                        icon = Icons.Rounded.MonitorHeart,
                                        label = appText("نافذة الحالة", "Mini HUD"),
                                        accent = tc.batteryAccent,
                                        onClick = {
                                            onOpenDeviceStatusPopup()
                                            expanded = false
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    DockActionTile(
                                        icon = Icons.Rounded.Splitscreen,
                                        label = appText("تقسيم الشاشة", "Split View"),
                                        accent = accent,
                                        onClick = {
                                            onLaunchCurrentSplitScreen()
                                            expanded = false
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        if (!isAnchoredOnStart) {
            semiCircleHandle()
        }
    }
}

@Composable
private fun DockTabPill(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) accent.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, if (selected) accent else LocalTelemetryColors.current.cardBorder),
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) accent else LocalTelemetryColors.current.mutedText,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
        )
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
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(17.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * Floating Quick-Pair ADB Bar designed to hover right on top of Android Developer Options
 * -> Wireless Debugging -> Pair device with pairing code.
 * Uses a built-in numeric keypad & clipboard paste so FLAG_NOT_FOCUSABLE stays active and Android
 * NEVER closes the ephemeral wireless pairing dialog underneath!
 */
@Composable
fun FloatingAdbQuickPairOverlay(
    adbState: BuiltInAdbState,
    onDragDelta: (Float, Float) -> Unit,
    onReadClipboard: () -> String?,
    onRescan: () -> Unit = {},
    onOpenDevOptions: () -> Unit = {},
    onSubmitPair: (String, Int?) -> Unit,
    onClose: () -> Unit
) {
    val tc = LocalTelemetryColors.current
    var pinCode by remember { mutableStateOf(adbState.autoDetectedCode) }
    var portText by remember { mutableStateOf((adbState.autoDetectedPort ?: adbState.pairingPort)?.toString().orEmpty()) }
    var userEditedPort by remember { mutableStateOf(false) }
    var activeField by remember { mutableIntStateOf(0) } // 0 = PIN, 1 = Port

    LaunchedEffect(adbState.autoDetectedCode, adbState.autoDetectedPort, adbState.pairingPort) {
        if (adbState.autoDetectedCode.length == 6 && pinCode != adbState.autoDetectedCode) {
            pinCode = adbState.autoDetectedCode
        }
        val detectedPort = adbState.pairingPort ?: adbState.autoDetectedPort
        if (detectedPort != null && (!userEditedPort || portText.isBlank())) {
            portText = detectedPort.toString()
        }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
        border = BorderStroke(1.5.dp, tc.ramAccent.copy(alpha = 0.85f)),
        shadowElevation = 18.dp,
        modifier = Modifier
            .widthIn(min = 296.dp, max = 340.dp)
            .testTag("floating_adb_quick_pair_bar")
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        colors = listOf(tc.ramAccent.copy(alpha = 0.14f), Color.Transparent)
                    )
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            onDragDelta(dragAmount.x, dragAmount.y)
                        }
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Radar, contentDescription = null, tint = tc.ramAccent, modifier = Modifier.size(18.dp))
                    Column {
                        Text(
                            text = appText("ربط ADB فوق خيارات المطور", "Quick Wireless Pair"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val livePort = when {
                            adbState.isConnected -> appText("متصل ✓", "Connected ✓")
                            adbState.pairingPort != null -> "mDNS :${adbState.pairingPort}"
                            adbState.connectPort != null -> "TLS :${adbState.connectPort}"
                            else -> appText("فحص المنفذ...", "Scanning port...")
                        }
                        Text(
                            text = livePort,
                            style = MonoMetricSmall,
                            color = if (adbState.isConnected || adbState.pairingPort != null) tc.ramAccent else tc.batteryAccent,
                            maxLines = 1
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onRescan, modifier = Modifier.testTag("floating_adb_rescan_button")) {
                        Icon(Icons.Rounded.Refresh, contentDescription = appText("إعادة فحص المنافذ", "Rescan ports"), tint = tc.cpuAccent, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onOpenDevOptions, modifier = Modifier.testTag("floating_adb_dev_button")) {
                        Icon(Icons.Rounded.DeveloperMode, contentDescription = appText("خيارات المطور", "Developer Options"), tint = tc.batteryAccent, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onClose, modifier = Modifier.testTag("floating_adb_close_button")) {
                        Icon(Icons.Rounded.Close, contentDescription = appText("إغلاق", "Close"), tint = tc.dangerAccent, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Field Selectors: 6-Digit Code & Port
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = { activeField = 0 },
                    shape = RoundedCornerShape(10.dp),
                    color = if (activeField == 0) tc.ramAccent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.2.dp, if (activeField == 0) tc.ramAccent else tc.cardBorder),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .weight(1.2f)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Text(appText("رمز 6 أرقام", "6-Digit Code"), style = MaterialTheme.typography.labelSmall, color = tc.mutedText)
                        Text(
                            text = pinCode.ifBlank { "------" },
                            style = MonoMetricMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (activeField == 0) tc.ramAccent else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Surface(
                    onClick = { activeField = 1 },
                    shape = RoundedCornerShape(10.dp),
                    color = if (activeField == 1) tc.cpuAccent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.2.dp, if (activeField == 1) tc.cpuAccent else tc.cardBorder),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .weight(1f)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Text(appText("المنفذ", "Port"), style = MaterialTheme.typography.labelSmall, color = tc.mutedText)
                        Text(
                            text = portText.ifBlank { adbState.pairingPort?.toString() ?: "-----" },
                            style = MonoMetricMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (activeField == 1) tc.cpuAccent else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Built-in Compact Keypad (0..9 + Backspace + Smart Paste) — works cleanly without IME stealing focus
            val digitsRow1 = listOf("1", "2", "3", "4", "5", "6")
            val digitsRow2 = listOf("7", "8", "9", "0")
            val onDigitTap: (String) -> Unit = { d ->
                if (activeField == 0) {
                    if (pinCode.length < 6) {
                        val next = pinCode + d
                        pinCode = next
                        if (next.length == 6) activeField = 1
                    }
                } else {
                    if (portText.length < 5) {
                        userEditedPort = true
                        portText += d
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    digitsRow1.forEach { d ->
                        Surface(
                            onClick = { onDigitTap(d) },
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .weight(1f)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(d, style = MonoMetricMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    digitsRow2.forEach { d ->
                        Surface(
                            onClick = { onDigitTap(d) },
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .weight(1f)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(d, style = MonoMetricMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Surface(
                        onClick = {
                            if (activeField == 0 && pinCode.isNotEmpty()) pinCode = pinCode.dropLast(1)
                            else if (activeField == 1 && portText.isNotEmpty()) {
                                portText = portText.dropLast(1)
                                if (portText.isEmpty()) userEditedPort = false
                            }
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = tc.dangerAccent.copy(alpha = 0.16f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .weight(1f)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Backspace, contentDescription = appText("مسح", "Delete"), tint = tc.dangerAccent, modifier = Modifier.size(16.dp))
                        }
                    }
                    Surface(
                        onClick = {
                            val clip = onReadClipboard().orEmpty()
                            val (parsedCode, parsedPort) = com.example.data.BuiltInAdbEngine.extractPairingInfoFromText(clip)
                            if (parsedCode.length == 6) pinCode = parsedCode
                            if (parsedPort != null) {
                                portText = parsedPort.toString()
                                userEditedPort = true
                            }
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = tc.cpuAccent.copy(alpha = 0.16f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .weight(1f)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.ContentPasteGo, contentDescription = appText("لصق ذكي", "Smart Paste"), tint = tc.cpuAccent, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            if (adbState.diagnosticWarningAr.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = tc.dangerAccent.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, tc.dangerAccent.copy(alpha = 0.50f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = appText(adbState.diagnosticWarningAr, adbState.diagnosticWarningEn),
                        style = MaterialTheme.typography.labelSmall,
                        color = tc.dangerAccent,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }

            if (adbState.lastStatusMessageAr.isNotBlank()) {
                Text(
                    text = appText(adbState.lastStatusMessageAr, adbState.lastStatusMessageEn),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (adbState.isConnected) tc.ramAccent else tc.mutedText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                onClick = { onSubmitPair(pinCode, portText.toIntOrNull() ?: adbState.pairingPort) },
                shape = RoundedCornerShape(12.dp),
                color = tc.ramAccent,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("floating_adb_submit_pair_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (adbState.isPairingInProgress || adbState.isConnectingInProgress) {
                            appText("جاري الاقتران والربط...", "Pairing & Connecting...")
                        } else {
                            appText("ربط وتشغيل الآن", "Pair & Connect Now")
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

/**
 * Pure Device Status & Active Mode Mini Pop-Up Window (ZERO WebView/Websites):
 * Shows live RAM usage, active performance/game mode chips, CPU/Thermal/FPS/Battery telemetry,
 * 1-tap Clean RAM + Cool + Mode switchers + Split-Screen & IDM Quick-Download.
 */
@Composable
fun FloatingMiniPopupWindowContent(
    telemetry: TelemetrySnapshot,
    fpsStats: FpsLiveStats,
    gameModeConfig: GameModeConfig,
    graphicsConfig: GameGraphicsConfig,
    antiLagConfig: AntiLagConfig,
    privilegeStatus: PrivilegeStatusSnapshot,
    isMinimized: Boolean,
    widthDp: Float,
    heightDp: Float,
    onDragPosition: (Float, Float) -> Unit,
    onResizeDelta: (Float, Float) -> Unit,
    onCleanRam: () -> Unit,
    onQuickCool: () -> Unit,
    onSelectGameProfile: (GameModeProfile) -> Unit,
    onToggleMinimize: () -> Unit,
    onClosePopup: () -> Unit,
    onLaunchSplitQuick: () -> Unit = {},
    onQuickDownloadClipboard: () -> Unit = {}
) {
    val tc = LocalTelemetryColors.current
    val ramPercent = telemetry.ramPercent.coerceIn(0f, 100f)
    val ramColor = when {
        ramPercent >= 85f -> tc.dangerAccent
        ramPercent >= 68f -> tc.batteryAccent
        else -> tc.ramAccent
    }
    val modeHeadline = resolveActiveModeHeadline(gameModeConfig, graphicsConfig, antiLagConfig)

    if (isMinimized) {
        Surface(
            onClick = onToggleMinimize,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            border = BorderStroke(1.8.dp, ramColor),
            shadowElevation = 10.dp,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(56.dp)
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onDragPosition(dragAmount.x, dragAmount.y)
                    }
                }
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Memory,
                    contentDescription = appText("استعادة نافذة حالة الجهاز", "Restore device status window"),
                    tint = ramColor,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "${ramPercent.roundToInt()}%",
                    style = MonoMetricSmall,
                    color = ramColor,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        return
    }

    val safeWidth = widthDp.coerceIn(270f, 400f).dp
    val safeHeight = heightDp.coerceIn(360f, 540f).dp

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
        border = BorderStroke(1.5.dp, tc.cpuAccent),
        shadowElevation = 16.dp,
        modifier = Modifier
            .width(safeWidth)
            .height(safeHeight)
            .testTag("device_status_mini_popup")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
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
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MonitorHeart,
                        contentDescription = null,
                        tint = tc.cpuAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = appText("حالة الجهاز والرام", "Device & RAM Status"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = telemetry.deviceBrandModel.ifBlank { "A Manager" },
                            style = MaterialTheme.typography.labelSmall,
                            color = tc.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = tc.ramAccent.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = privilegeStatus.activeTier.badge,
                            style = MonoMetricSmall,
                            color = tc.ramAccent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    IconButton(onClick = onToggleMinimize) {
                        Icon(Icons.Rounded.Minimize, contentDescription = appText("تصغير لفقاعة", "Minimize"), modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = onClosePopup,
                        modifier = Modifier.testTag("close_mini_status_popup_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = appText("إغلاق النافذة", "Close"), tint = tc.dangerAccent, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                // 1. Live RAM Block
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                    border = BorderStroke(1.dp, ramColor.copy(alpha = 0.5f)),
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
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Memory, contentDescription = null, tint = ramColor, modifier = Modifier.size(18.dp))
                                Text(
                                    text = appText("الذاكرة العشوائية (RAM)", "Live RAM"),
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            Text(
                                text = formatPercent(ramPercent),
                                style = MonoMetricMedium,
                                fontWeight = FontWeight.Bold,
                                color = ramColor
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (ramPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = ramColor,
                            trackColor = tc.gridLine
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${formatBytes(telemetry.ramUsedBytes)} / ${formatBytes(telemetry.ramTotalBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = tc.mutedText
                            )
                            Text(
                                text = appText("حر: ${formatBytes(telemetry.ramAvailableBytes)}", "Free: ${formatBytes(telemetry.ramAvailableBytes)}"),
                                style = MonoMetricSmall,
                                color = ramColor
                            )
                        }
                    }
                }

                // 2. Active Mode Section + Mode Switch Chips
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = tc.cpuAccent.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, tc.cpuAccent.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, tint = tc.cpuAccent, modifier = Modifier.size(16.dp))
                            Text(
                                text = appText("الوضع المفعّل بالجهاز", "Active Device Mode"),
                                style = MaterialTheme.typography.labelMedium,
                                color = tc.mutedText
                            )
                        }
                        Text(
                            text = modeHeadline,
                            style = MonoMetricSmall,
                            fontWeight = FontWeight.Bold,
                            color = tc.cpuAccent,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ModeMiniChip(
                                label = appText("اقتصادي", "Eco"),
                                selected = gameModeConfig.profile == GameModeProfile.ECO_GAMING,
                                accent = tc.ramAccent,
                                onClick = { onSelectGameProfile(GameModeProfile.ECO_GAMING) },
                                modifier = Modifier.weight(1f)
                            )
                            ModeMiniChip(
                                label = appText("متوازن", "Balanced"),
                                selected = gameModeConfig.profile == GameModeProfile.BALANCED,
                                accent = tc.cpuAccent,
                                onClick = { onSelectGameProfile(GameModeProfile.BALANCED) },
                                modifier = Modifier.weight(1f)
                            )
                            ModeMiniChip(
                                label = appText("أداء فائق", "Turbo"),
                                selected = gameModeConfig.profile == GameModeProfile.PERFORMANCE,
                                accent = tc.batteryAccent,
                                onClick = { onSelectGameProfile(GameModeProfile.PERFORMANCE) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 3. Hardware Telemetry Stats Grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HudMiniStat(
                        label = "CPU (${telemetry.cpuUsagePercent.roundToInt()}%)",
                        value = if (telemetry.hasRealCpuClocks && telemetry.cpuAvgClockMhz > 0) {
                            formatClockMhz(telemetry.cpuAvgClockMhz)
                        } else {
                            appText("مقفل", "Locked")
                        },
                        color = if (telemetry.hasRealCpuClocks) tc.cpuAccent else tc.mutedText,
                        modifier = Modifier.weight(1f)
                    )
                    HudMiniStat(
                        label = "FPS / Hz",
                        value = "${fpsStats.currentFps}/${fpsStats.targetHz}Hz",
                        color = tc.ramAccent,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val tempValue = telemetry.realCpuTempCelsius?.let {
                        "${it.roundToInt()}° / ${telemetry.batteryTempCelsius.roundToInt()}°C"
                    } ?: "${telemetry.batteryTempCelsius.roundToInt()}°C"
                    HudMiniStat(
                        label = appText("الحرارة", "Thermal"),
                        value = tempValue,
                        color = if (telemetry.batteryTempCelsius >= 40f) tc.dangerAccent else tc.batteryAccent,
                        modifier = Modifier.weight(1f)
                    )
                    HudMiniStat(
                        label = if (telemetry.isCharging) appText("شحن", "Charging") else appText("البطارية", "Battery"),
                        value = "${telemetry.batteryLevel}%",
                        color = if (telemetry.isCharging) tc.ramAccent else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }

                // 4. Direct RAM Drop & Quick Cool Actions + Split & IDM Shortcut
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = onCleanRam,
                        shape = RoundedCornerShape(12.dp),
                        color = tc.ramAccent,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .weight(1.2f)
                            .heightIn(min = 48.dp)
                            .testTag("popup_clean_ram_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = appText("تنظيف الرام", "Clean RAM"),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }

                    Surface(
                        onClick = onQuickCool,
                        shape = RoundedCornerShape(12.dp),
                        color = tc.cpuAccent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, tc.cpuAccent.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .weight(0.8f)
                            .heightIn(min = 48.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.AcUnit, contentDescription = null, tint = tc.cpuAccent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(appText("تبريد", "Cool"), style = MaterialTheme.typography.labelLarge, color = tc.cpuAccent)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = onLaunchSplitQuick,
                        shape = RoundedCornerShape(10.dp),
                        color = tc.cpuAccent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, tc.cpuAccent.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Splitscreen, contentDescription = null, tint = tc.cpuAccent, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(appText("تقسيم الشاشة", "Split Screen"), style = MaterialTheme.typography.labelSmall, color = tc.cpuAccent, maxLines = 1)
                        }
                    }
                    Surface(
                        onClick = onQuickDownloadClipboard,
                        shape = RoundedCornerShape(10.dp),
                        color = tc.ramAccent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, tc.ramAccent.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, tint = tc.ramAccent, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(appText("تنزيل الحافظة", "IDM 128x"), style = MaterialTheme.typography.labelSmall, color = tc.ramAccent, maxLines = 1)
                        }
                    }
                }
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
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = appText("اسحب الشريط العلوي للتحريك • أو هنا لتغيير الحجم", "Drag header to move • Drag here to resize"),
                    style = MaterialTheme.typography.labelSmall,
                    color = tc.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Rounded.DragHandle,
                    contentDescription = appText("تغيير حجم النافذة", "Resize window"),
                    tint = tc.cpuAccent,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun ModeMiniChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) accent.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (selected) accent else LocalTelemetryColors.current.cardBorder),
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
        )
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
            Text(label, style = MaterialTheme.typography.labelSmall, color = LocalTelemetryColors.current.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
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

/**
 * Compact draggable Cross-App Media & File Catcher bubble that floats over ANY app
 * (YouTube, TikTok, Instagram, Telegram, browsers, etc.) without opening Chrome.
 */
@Composable
fun FloatingMediaCatcherOverlay(
    statusHint: String?,
    onDragDelta: (Float, Float) -> Unit,
    onCatchClipboardUrl: () -> Unit,
    onOpenDownloads: () -> Unit,
    onClose: () -> Unit
) {
    val tc = LocalTelemetryColors.current
    val glass = LocalGlassmorphismConfig.current
    var expanded by remember { mutableStateOf(false) }
    val catcherShape = if (expanded) RoundedCornerShape(22.dp) else CircleShape

    Surface(
        shape = catcherShape,
        color = if (glass.enabled) Color.Transparent else MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        border = if (glass.enabled) null else BorderStroke(1.5.dp, tc.ramAccent),
        shadowElevation = 12.dp,
        modifier = Modifier
            .then(
                if (glass.enabled) {
                    Modifier.glassSurface(
                        shape = catcherShape,
                        baseColor = MaterialTheme.colorScheme.surface,
                        config = glass,
                        borderWidth = 1.4.dp,
                        accentGlow = tc.ramAccent
                    )
                } else Modifier
            )
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDragDelta(dragAmount.x, dragAmount.y)
                }
            }
            .testTag("floating_media_catcher_bubble")
    ) {
        if (!expanded) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable { expanded = true }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Radar,
                    contentDescription = appText("صائد الملفات العائم", "Floating File Catcher"),
                    tint = tc.ramAccent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = appText("صيد", "Catch"),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = tc.ramAccent
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .width(236.dp)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Radar, contentDescription = null, tint = tc.ramAccent, modifier = Modifier.size(18.dp))
                        Text(
                            text = appText("صائد الملفات 128x", "File Catcher 128x"),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row {
                        IconButton(onClick = { expanded = false }) {
                            Icon(Icons.Rounded.Minimize, contentDescription = appText("تصغير", "Minimize"), modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onClose) {
                            Icon(Icons.Rounded.Close, contentDescription = appText("إغلاق", "Close"), tint = tc.dangerAccent, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                if (!statusHint.isNullOrBlank()) {
                    Text(
                        text = statusHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.cpuAccent,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = onCatchClipboardUrl,
                        shape = RoundedCornerShape(12.dp),
                        color = tc.ramAccent,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("floating_catcher_grab_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, tint = Color(0xFF07110D), modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = appText("التقاط", "Grab"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF07110D)
                            )
                        }
                    }
                    Surface(
                        onClick = onOpenDownloads,
                        shape = RoundedCornerShape(12.dp),
                        color = tc.cpuAccent.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, tc.cpuAccent),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("floating_catcher_open_queue_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = appText("القائمة", "Queue"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = tc.cpuAccent
                            )
                        }
                    }
                }
            }
        }
    }
}

