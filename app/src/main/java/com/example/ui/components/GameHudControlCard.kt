package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FpsLiveStats
import com.example.data.FrameGenLevel
import com.example.data.GameGraphicsConfig
import com.example.data.TelemetrySnapshot
import com.example.data.UpscaleTechMode
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricLarge
import com.example.ui.theme.MonoMetricSmall
import kotlin.math.roundToInt

@Composable
fun FloatingFpsHudCard(
    fpsStats: FpsLiveStats,
    graphicsConfig: GameGraphicsConfig,
    hasOverlayPermission: Boolean,
    onSetOverlayEnabled: (Boolean) -> Unit,
    onSetOverlayCompact: (Boolean) -> Unit,
    onOpenOverlayPermission: () -> Unit,
    onOpenPinAppsDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current
    val fpsColor = when {
        fpsStats.currentFps >= (fpsStats.targetHz * 0.85f).toInt() -> tc.ramAccent
        fpsStats.currentFps >= (fpsStats.targetHz * 0.60f).toInt() -> tc.batteryAccent
        else -> tc.dangerAccent
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (graphicsConfig.fpsOverlayEnabled) 1.5.dp else 1.dp,
            color = if (graphicsConfig.fpsOverlayEnabled) tc.cpuAccent else tc.cardBorder
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(fpsColor.copy(alpha = 0.09f), Color.Transparent)
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(fpsColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureInPictureAlt,
                            contentDescription = "شاشة FPS العائمة",
                            tint = fpsColor
                        )
                    }
                    Column {
                        Text(
                            text = "شاشة تحليل FPS والنافذة العائمة",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "تظهر فوق كل الألعاب والتطبيقات مع تنظيف الرام وفتح التطبيقات",
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.mutedText
                        )
                    }
                }
                Switch(
                    checked = graphicsConfig.fpsOverlayEnabled,
                    onCheckedChange = onSetOverlayEnabled,
                    modifier = Modifier.testTag("fps_overlay_master_switch")
                )
            }

            if (!hasOverlayPermission) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = tc.batteryAccent.copy(alpha = 0.13f),
                    border = BorderStroke(1.dp, tc.batteryAccent.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Layers, contentDescription = null, tint = tc.batteryAccent, modifier = Modifier.size(18.dp))
                        Text(
                            text = "تتطلب النافذة العائمة صلاحية «الظهور فوق التطبيقات الأخرى».",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onOpenOverlayPermission,
                            modifier = Modifier.testTag("grant_overlay_permission_button")
                        ) {
                            Text("منح")
                        }
                    }
                }
            }

            // Real-time FPS Analyzer Live Preview Panel
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("مقياس الإطارات اللحظي", style = MaterialTheme.typography.labelMedium, color = tc.mutedText)
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${fpsStats.currentFps} FPS",
                            style = MonoMetricLarge,
                            color = fpsColor
                        )
                        Text(
                            text = "/ ${fpsStats.targetHz}Hz",
                            style = MonoMetricSmall,
                            color = tc.mutedText,
                            modifier = Modifier.padding(bottom = 3.dp)
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "زمن الإطار: ${String.format("%.1f", fpsStats.frameTimeMs)} ms",
                        style = MonoMetricSmall,
                        color = tc.cpuAccent
                    )
                    Text(
                        text = "1% Low: ${fpsStats.onePercentLowFps} • ثبات: ${fpsStats.stabilityPercent}%",
                        style = MonoMetricSmall,
                        color = tc.ramAccent
                    )
                }
            }

            PerformanceChartPanel(
                points = fpsStats.fpsHistory,
                accentColor = fpsColor,
                maxValue = fpsStats.targetHz.toFloat().coerceAtLeast(60f),
                maxLabel = "${fpsStats.targetHz}",
                midLabel = "${fpsStats.targetHz / 2}",
                minLabel = "0",
                formatStat = { "${it.roundToInt()} FPS" },
                chartHeight = 105.dp
            )

            // Active HUD Mode Preview Badges
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HudPreviewBadge("توليد الإطارات", graphicsConfig.frameGenLevel.badge, tc.ramAccent, Modifier.weight(1f))
                HudPreviewBadge("التقنية", graphicsConfig.upscaleTech.badge, tc.cpuAccent, Modifier.weight(1f))
                HudPreviewBadge("سقوط الإطارات", "${fpsStats.droppedFrames} Drops", tc.batteryAccent, Modifier.weight(1f))
            }

            HorizontalDivider(color = tc.cardBorder)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("الوضع المصغر (شريط FPS فقط)", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "شريط عائم رفيع فوق الشاشة قابل للتوسيع بلمسة واحدة",
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.mutedText
                    )
                }
                Switch(
                    checked = graphicsConfig.fpsOverlayCompact,
                    onCheckedChange = onSetOverlayCompact,
                    modifier = Modifier.testTag("fps_overlay_compact_switch")
                )
            }

            OutlinedButton(
                onClick = onOpenPinAppsDialog,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pin_overlay_apps_button")
            ) {
                Icon(Icons.Rounded.Apps, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                val pinCount = graphicsConfig.pinnedOverlayApps.size
                Text(
                    if (pinCount > 0) "تطبيقات النافذة العائمة ($pinCount محددة)"
                    else "تخصيص تطبيقات الفتح السريع داخل الألعاب"
                )
            }
        }
    }
}

@Composable
private fun HudPreviewBadge(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = accent.copy(alpha = 0.13f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = LocalTelemetryColors.current.mutedText, maxLines = 1)
            Text(value, style = MonoMetricSmall, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
        }
    }
}

@Composable
fun ProGraphicsAndFrameGenCard(
    telemetry: TelemetrySnapshot,
    graphicsConfig: GameGraphicsConfig,
    onSelectFrameGen: (FrameGenLevel) -> Unit,
    onSelectUpscaleTech: (UpscaleTechMode) -> Unit,
    onChangeRenderScale: (Int) -> Unit,
    onChangeSharpness: (Int) -> Unit,
    onSetAntiFrameDrop: (Boolean) -> Unit,
    onSetTouchBoost: (Boolean) -> Unit,
    onSetMotionTraceBoost: (Boolean) -> Unit,
    onApplyNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current
    val isRoot = telemetry.rootSnapshot.isRootGranted

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, tc.cardBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(tc.storageAccent.copy(alpha = 0.08f), Color.Transparent)
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(tc.storageAccent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "توليد الإطارات وتقنيات DLSS و FSR",
                        tint = tc.storageAccent
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Frame Generator وتقنيات DLSS / FSR",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = if (isRoot) "Root نشط • ضبط مباشر للعتاد والرسوميات + منع الفريم دروب"
                        else "تحسين شامل لمسار الذاكرة والإطارات مع تهيئة ملفات الرسوميات",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isRoot) tc.ramAccent else tc.mutedText
                    )
                }
            }

            // 1. Frame Generator Selector
            Text("محرك توليد الإطارات (Frame Generator)", style = MaterialTheme.typography.labelMedium, color = tc.mutedText)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FrameGenLevel.entries.forEach { level ->
                    FilterChip(
                        selected = graphicsConfig.frameGenLevel == level,
                        onClick = { onSelectFrameGen(level) },
                        label = {
                            Text(
                                text = level.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("frame_gen_${level.name.lowercase()}")
                    )
                }
            }
            Text(
                text = "• ${graphicsConfig.frameGenLevel.subtitle}",
                style = MonoMetricSmall,
                color = tc.ramAccent
            )

            HorizontalDivider(color = tc.cardBorder)

            // 2. DLSS / FSR Style Upscaling & Performance Tech Selector
            Text("تقنية ترقية الأداء والوضوح (شبيهة بـ DLSS و FSR)", style = MaterialTheme.typography.labelMedium, color = tc.mutedText)
            val upscaleRows = UpscaleTechMode.entries.chunked(2)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                upscaleRows.forEach { rowModes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowModes.forEach { mode ->
                            val selected = graphicsConfig.upscaleTech == mode
                            val accent = when (mode) {
                                UpscaleTechMode.OFF -> tc.mutedText
                                UpscaleTechMode.FSR_QUALITY -> tc.cpuAccent
                                UpscaleTechMode.DLSS_PERFORMANCE -> tc.ramAccent
                                UpscaleTechMode.ULTRA_FSR_PLUS -> tc.batteryAccent
                            }
                            Surface(
                                onClick = { onSelectUpscaleTech(mode) },
                                shape = MaterialTheme.shapes.small,
                                color = if (selected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                border = BorderStroke(1.dp, if (selected) accent else tc.cardBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("upscale_${mode.name.lowercase()}")
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = mode.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tc.mutedText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Render Scale & Edge Sharpness Sliders
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("مقياس المعالجة (Render Scale)", style = MaterialTheme.typography.bodySmall)
                    Text("${graphicsConfig.renderScalePercent}%", style = MonoMetricSmall, color = tc.cpuAccent)
                }
                Slider(
                    value = graphicsConfig.renderScalePercent.toFloat(),
                    onValueChange = { onChangeRenderScale(it.roundToInt()) },
                    valueRange = 70f..100f,
                    colors = SliderDefaults.colors(thumbColor = tc.cpuAccent, activeTrackColor = tc.cpuAccent),
                    modifier = Modifier.testTag("upscale_render_scale_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("حدة التفاصيل والحواف (Sharpness)", style = MaterialTheme.typography.bodySmall)
                    Text("${graphicsConfig.sharpnessPercent}%", style = MonoMetricSmall, color = tc.ramAccent)
                }
                Slider(
                    value = graphicsConfig.sharpnessPercent.toFloat(),
                    onValueChange = { onChangeSharpness(it.roundToInt()) },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(thumbColor = tc.ramAccent, activeTrackColor = tc.ramAccent),
                    modifier = Modifier.testTag("upscale_sharpness_slider")
                )
            }

            HorizontalDivider(color = tc.cardBorder)

            // Anti-Frame-Drop Shield & Touch Response Turbo
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = tc.ramAccent, modifier = Modifier.size(20.dp))
                    Column {
                        Text("درع منع الفريم دروب المفاجئ", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "منع هبوط الإطارات عبر عزل الذاكرة وتثبيت المسارات",
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.mutedText
                        )
                    }
                }
                Switch(
                    checked = graphicsConfig.antiFrameDropShield,
                    onCheckedChange = onSetAntiFrameDrop,
                    modifier = Modifier.testTag("anti_frame_drop_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = tc.cpuAccent, modifier = Modifier.size(20.dp))
                    Column {
                        Text("مضاعف الحركة والدقة (Motion Trace / 120Hz)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "مضاعفة إطارات الشاشة (كأن جهازك 120Hz/144Hz) عبر دمج التتبع الحركي",
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.mutedText
                        )
                    }
                }
                Switch(
                    checked = graphicsConfig.motionTraceBoostEnabled,
                    onCheckedChange = onSetMotionTraceBoost,
                    modifier = Modifier.testTag("motion_trace_boost_switch")
                )
            }

            Button(
                onClick = onApplyNow,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("apply_pro_graphics_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = tc.storageAccent,
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("تطبيق تقنيات الإطارات والرسوميات الآن")
            }
        }
    }
}
