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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Minimize
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Speed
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.AntiLagConfig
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
import com.example.ui.theme.LocalTelemetryColors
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
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = bgAlpha),
            border = BorderStroke(1.2.dp, (if (pinned) tc.ramAccent else fpsColor).copy(alpha = 0.78f)),
            shadowElevation = 8.dp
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
                val compactTemp = telemetry.realCpuTempCelsius?.let { "CPU ${it.roundToInt()}°" }
                    ?: "Bat ${telemetry.batteryTempCelsius.roundToInt()}°"
                Text(
                    text = "${String.format("%.1f", fpsStats.frameTimeMs)}ms • RAM ${telemetry.ramPercent.roundToInt()}% • $compactTemp",
                    style = MonoMetricSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onOpenDeviceStatusPopup) {
                    Icon(
                        imageVector = Icons.Rounded.MonitorHeart,
                        contentDescription = "حالة الجهاز والرام",
                        tint = tc.cpuAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onTogglePin,
                    modifier = Modifier.testTag("hud_compact_pin_button")
                ) {
                    Icon(
                        imageVector = if (pinned) Icons.Rounded.Lock else Icons.Rounded.PushPin,
                        contentDescription = if (pinned) "إلغاء التثبيت" else "تثبيت الشريط",
                        tint = if (pinned) tc.ramAccent else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onCleanRam) {
                    Icon(
                        imageVector = Icons.Rounded.CleaningServices,
                        contentDescription = "تنظيف الرام",
                        tint = tc.ramAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onToggleExpand) {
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

                // Honest Hardware Stats Row (hides GPU % when locked without Shizuku/Root)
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
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                            Text("إطار ${fpsStats.maxSupportedHz}Hz", style = MaterialTheme.typography.labelSmall, color = tc.mutedText)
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
                            Text("الدقة ${graphicsConfig.renderScalePercent}%", style = MaterialTheme.typography.labelSmall, color = tc.mutedText)
                            Text(graphicsConfig.upscaleTech.badge, style = MonoMetricSmall, color = tc.cpuAccent)
                        }
                    }

                    Surface(
                        onClick = onOpenDeviceStatusPopup,
                        shape = RoundedCornerShape(10.dp),
                        color = tc.batteryAccent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, tc.batteryAccent.copy(alpha = 0.4f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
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
    renderBadge: String,
    ramPercentText: String,
    quickApps: List<ManagedAppInfo>,
    allUserApps: List<ManagedAppInfo>,
    pinnedPackages: Set<String>,
    pendingPopupApp: ManagedAppInfo? = null,
    onExpandedChanged: (Boolean) -> Unit = {},
    onDragY: (Float) -> Unit,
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
    onOpenDeviceStatusPopup: () -> Unit
) {
    val tc = LocalTelemetryColors.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var expanded by remember { mutableStateOf(false) }
    var customizingApps by remember { mutableStateOf(false) }
    val accent = if (foregroundKind == ForegroundKind.GAME) tc.ramAccent else Color(0xFF3DDC84)

    LaunchedEffect(expanded) {
        onExpandedChanged(expanded)
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        AnimatedVisibility(visible = expanded) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                border = BorderStroke(1.3.dp, accent.copy(alpha = 0.72f)),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .padding(end = 6.dp)
                    .width(264.dp)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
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
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = Color.White,
                                modifier = Modifier.size(22.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "A",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF3DDC84)
                                    )
                                }
                            }
                            Text(
                                text = if (customizingApps) "تخصيص التطبيقات" else "شريط النوافذ السريع",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                            IconButton(
                                onClick = { customizingApps = !customizingApps }
                            ) {
                                Icon(
                                    imageVector = if (customizingApps) Icons.Rounded.CheckCircle else Icons.Rounded.Edit,
                                    contentDescription = "تخصيص التطبيقات",
                                    tint = if (customizingApps) tc.ramAccent else tc.cpuAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(onClick = onTogglePin) {
                                Icon(
                                    imageVector = if (isPinned) Icons.Rounded.Lock else Icons.Rounded.PushPin,
                                    contentDescription = "تثبيت",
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
                                Icon(Icons.Rounded.Close, contentDescription = "طي", modifier = Modifier.size(17.dp))
                            }
                        }
                    }

                    // Inline Freeform Fallback Card so clicking an app never kicks user fullscreen unintentionally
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
                                        text = "النظام حظر النافذة الحرة لـ ${pendingPopupApp.appName}:",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 2
                                    )
                                    IconButton(onClick = onDismissPendingPopup) {
                                        Icon(Icons.Rounded.Close, contentDescription = "إلغاء", modifier = Modifier.size(16.dp))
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
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = "شاشة منقسمة",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                                        )
                                    }
                                    Surface(
                                        onClick = onEnableFreeformNow,
                                        shape = RoundedCornerShape(8.dp),
                                        color = tc.cpuAccent.copy(alpha = 0.18f),
                                        border = BorderStroke(1.dp, tc.cpuAccent.copy(alpha = 0.5f)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = "تفعيل Freeform",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tc.cpuAccent,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                                        )
                                    }
                                    Surface(
                                        onClick = {
                                            expanded = false
                                            onLaunchPendingFullscreen(pendingPopupApp)
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.weight(0.75f)
                                    ) {
                                        Text(
                                            text = "فتح",
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (customizingApps) {
                        Text(
                            text = "اختر التطبيقات التي تريد تشغيلها من الشريط (حتى 12):",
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
                                    border = BorderStroke(1.dp, if (picked) accent else tc.cardBorder)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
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
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // Real Installed App Launcher Grid (ZERO websites)
                        if (quickApps.isEmpty()) {
                            Surface(
                                onClick = { customizingApps = true },
                                shape = RoundedCornerShape(12.dp),
                                color = accent.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("اضغط لإضافة تطبيقاتك المفضلة", style = MaterialTheme.typography.labelMedium, color = accent)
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
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    AppIconImage(drawable = app.icon, contentDescription = app.appName, size = 30.dp)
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

                        // Hardware Quick Tools Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            DockActionTile(
                                icon = Icons.Rounded.CleaningServices,
                                label = "رام $ramPercentText",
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
                            DockActionTile(
                                icon = Icons.Rounded.Speed,
                                label = if (fpsOverlayEnabled) "FPS" else "تشغيل FPS",
                                accent = if (fpsOverlayEnabled) tc.ramAccent else tc.mutedText,
                                onClick = onToggleFpsHud,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                onClick = {
                                    onOpenDeviceStatusPopup()
                                    expanded = false
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = tc.cpuAccent.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, tc.cpuAccent.copy(alpha = 0.45f)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Rounded.MonitorHeart, contentDescription = null, tint = tc.cpuAccent, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("الحالة", style = MaterialTheme.typography.labelSmall, color = tc.cpuAccent, maxLines = 1)
                                }
                            }

                            Surface(
                                onClick = onToggleTouchThrough,
                                shape = RoundedCornerShape(10.dp),
                                color = if (overlayTouchThrough) tc.batteryAccent.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, if (overlayTouchThrough) tc.batteryAccent else tc.cardBorder),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.TouchApp,
                                        contentDescription = null,
                                        tint = if (overlayTouchThrough) tc.batteryAccent else tc.mutedText,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = if (overlayTouchThrough) "فك الشبح" else "شبح اللمس",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (overlayTouchThrough) tc.batteryAccent else tc.mutedText,
                                        maxLines = 1
                                    )
                                }
                            }

                            Surface(
                                onClick = onCycleRenderScale,
                                shape = RoundedCornerShape(10.dp),
                                color = tc.ramAccent.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, tc.ramAccent.copy(alpha = 0.45f)),
                                modifier = Modifier.weight(0.75f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = tc.ramAccent, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(2.dp))
                                    Text(renderBadge, style = MonoMetricSmall, color = tc.ramAccent, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sleek Glowing Green Edge Handle Line ("سحب للداخل للفتح وسحب للأعلى والأسفل للتحريك")
        var accumDx by remember { mutableFloatStateOf(0f) }
        var accumDy by remember { mutableFloatStateOf(0f) }
        var axisLock by remember { mutableIntStateOf(0) } // 0 = undecided, 1 = horizontal, 2 = vertical
        var swipeHandled by remember { mutableStateOf(false) }

        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .width(if (expanded) 32.dp else 48.dp)
                .height(96.dp)
                .pointerInput(expanded, isRtl) {
                    detectDragGestures(
                        onDragStart = {
                            accumDx = 0f
                            accumDy = 0f
                            axisLock = 0
                            swipeHandled = false
                        },
                        onDragCancel = {
                            accumDx = 0f
                            accumDy = 0f
                            axisLock = 0
                            swipeHandled = false
                        },
                        onDragEnd = {
                            accumDx = 0f
                            accumDy = 0f
                            axisLock = 0
                            swipeHandled = false
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            accumDx += dragAmount.x
                            accumDy += dragAmount.y
                            if (axisLock == 0 && (abs(accumDx) > 8f || abs(accumDy) > 8f)) {
                                axisLock = if (abs(accumDx) >= abs(accumDy)) 1 else 2
                            }
                            when (axisLock) {
                                2 -> {
                                    // Smoothly move bar up & down on screen edge
                                    onDragY(dragAmount.y)
                                }
                                1 -> if (!swipeHandled) {
                                    // Dock is anchored on END edge (Right in LTR -> inward < 0; Left in RTL -> inward > 0)
                                    val inwardTriggered = if (isRtl) accumDx > 14f else accumDx < -14f
                                    val outwardTriggered = if (isRtl) accumDx < -16f else accumDx > 16f
                                    if (!expanded && (inwardTriggered || abs(accumDx) > 28f)) {
                                        expanded = true
                                        swipeHandled = true
                                    } else if (expanded && (outwardTriggered || abs(accumDx) > 28f)) {
                                        customizingApps = false
                                        expanded = false
                                        swipeHandled = true
                                    }
                                }
                            }
                        }
                    )
                }
                .clickable {
                    if (expanded) customizingApps = false
                    expanded = !expanded
                }
                .testTag("edge_swipe_handle"),
            contentAlignment = Alignment.CenterEnd
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 2.dp, bottomEnd = 2.dp),
                color = accent.copy(alpha = if (expanded) 0.96f else 0.84f),
                shadowElevation = 6.dp,
                border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.65f)),
                modifier = Modifier
                    .width(if (expanded) 8.dp else 6.dp)
                    .height(if (expanded) 54.dp else 72.dp)
            ) {}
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

/**
 * Pure Device Status & Active Mode Mini Pop-Up Window (ZERO WebView/Websites):
 * Shows live RAM usage, active performance/game mode chips, CPU/Thermal/FPS/Battery telemetry,
 * and 1-tap Clean RAM + Cool + Mode switchers.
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
    onClosePopup: () -> Unit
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
                    contentDescription = "استعادة نافذة حالة الجهاز",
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
    val safeHeight = heightDp.coerceIn(330f, 520f).dp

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
                        Icon(Icons.Rounded.Minimize, contentDescription = "تصغير لفقاعة", modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = onClosePopup,
                        modifier = Modifier.testTag("close_mini_status_popup_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "إغلاق النافذة", tint = tc.dangerAccent, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. Live RAM Block + Clean Button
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
                                text = "مستخدم ${formatBytes(telemetry.ramUsedBytes)} / ${formatBytes(telemetry.ramTotalBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = tc.mutedText
                            )
                            Text(
                                text = "حر: ${formatBytes(telemetry.ramAvailableBytes)}",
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
                                label = "اقتصادي",
                                selected = gameModeConfig.profile == GameModeProfile.ECO_GAMING,
                                accent = tc.ramAccent,
                                onClick = { onSelectGameProfile(GameModeProfile.ECO_GAMING) },
                                modifier = Modifier.weight(1f)
                            )
                            ModeMiniChip(
                                label = "متوازن",
                                selected = gameModeConfig.profile == GameModeProfile.BALANCED,
                                accent = tc.cpuAccent,
                                onClick = { onSelectGameProfile(GameModeProfile.BALANCED) },
                                modifier = Modifier.weight(1f)
                            )
                            ModeMiniChip(
                                label = "أداء فائق",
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
                            "مقفل"
                        },
                        color = if (telemetry.hasRealCpuClocks) tc.cpuAccent else tc.mutedText,
                        modifier = Modifier.weight(1f)
                    )
                    HudMiniStat(
                        label = "الشاشة / FPS (${fpsStats.fpsSourceLabel})",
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
                        label = if (telemetry.realCpuTempCelsius != null) "حرارة المعالج/بطارية" else "حرارة البطارية",
                        value = tempValue,
                        color = if (telemetry.batteryTempCelsius >= 40f) tc.dangerAccent else tc.batteryAccent,
                        modifier = Modifier.weight(1f)
                    )
                    HudMiniStat(
                        label = if (telemetry.isCharging) "شحن" else "البطارية",
                        value = "${telemetry.batteryLevel}%",
                        color = if (telemetry.isCharging) tc.ramAccent else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }

                // 4. Direct RAM Drop & Quick Cool Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = onCleanRam,
                        shape = RoundedCornerShape(12.dp),
                        color = tc.ramAccent,
                        modifier = Modifier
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
                                text = "تنظيف وخفض الرام",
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
                            .weight(0.8f)
                            .heightIn(min = 48.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.AcUnit, contentDescription = null, tint = tc.cpuAccent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تبريد", style = MaterialTheme.typography.labelLarge, color = tc.cpuAccent)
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
                    contentDescription = "تغيير حجم النافذة",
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
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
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
