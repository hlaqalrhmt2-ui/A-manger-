package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import com.example.data.ExecutionReceipt
import com.example.data.FpsLiveStats
import com.example.data.FrameGenLevel
import com.example.data.GameGraphicsConfig
import com.example.data.OverlayPositionPreset
import com.example.data.PrivilegeStatusSnapshot
import com.example.data.SafeResolutionState
import com.example.data.TelemetrySnapshot
import com.example.data.UpscaleTechMode
import com.example.ui.localization.appText
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricLarge
import com.example.ui.theme.MonoMetricSmall
import kotlin.math.roundToInt

@Composable
fun FloatingFpsHudCard(
    fpsStats: FpsLiveStats,
    graphicsConfig: GameGraphicsConfig,
    hasOverlayPermission: Boolean,
    isOverlayBlockedByGo: Boolean,
    onSetOverlayEnabled: (Boolean) -> Unit,
    onSetOverlayCompact: (Boolean) -> Unit,
    onSetFpsHudInGamesOnly: (Boolean) -> Unit,
    onSetAutoDetectAppsAndGames: (Boolean) -> Unit,
    onSetShowEntryAnimations: (Boolean) -> Unit,
    onSetShowSideMiniToolsBar: (Boolean) -> Unit,
    onChangeOverlayOpacity: (Float) -> Unit,
    onSelectOverlayPositionPreset: (OverlayPositionPreset) -> Unit,
    onSetOverlayTouchThrough: (Boolean) -> Unit,
    onOpenOverlayPermission: () -> Unit,
    onOpenPinAppsDialog: () -> Unit,
    onOpenInAppMiniWindow: () -> Unit,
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
                            contentDescription = "شاشة FPS والنوافذ العائمة",
                            tint = fpsColor
                        )
                    }
                    Column {
                        Text(
                            text = "شاشة FPS والنافذة العائمة للألعاب",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "مراقبة فريمات حقيقية + فتح التطبيقات بنافذة مصغرة فوق اللعبة",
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

            if (isOverlayBlockedByGo) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = tc.cpuAccent.copy(alpha = 0.13f),
                    border = BorderStroke(1.dp, tc.cpuAccent.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Layers, contentDescription = null, tint = tc.cpuAccent, modifier = Modifier.size(18.dp))
                        Text(
                            text = "نسخة Android Go تمنع النوافذ فوق التطبيقات بالنظام — استخدم النافذة المدمجة هنا!",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onOpenInAppMiniWindow,
                            modifier = Modifier.testTag("open_in_app_mini_window_button")
                        ) {
                            Text("فتح")
                        }
                    }
                }
            } else if (!hasOverlayPermission) {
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
                            text = "تتطلب النافذة العائمة وشريط الأدوات صلاحية «الظهور فوق التطبيقات».",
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

            // Real-time FPS Analyzer Live Preview Panel (measured via Choreographer)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("مقياس الإطارات الفعلي", style = MaterialTheme.typography.labelMedium, color = tc.mutedText)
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
                            text = "/ ${fpsStats.targetHz}Hz (${fpsStats.fpsSourceLabel})",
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

            // Active Mode Badges
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HudPreviewBadge("تثبيت الإطارات", graphicsConfig.frameGenLevel.badge, tc.ramAccent, Modifier.weight(1f))
                HudPreviewBadge("دقة الرندر", graphicsConfig.upscaleTech.badge, tc.cpuAccent, Modifier.weight(1f))
                HudPreviewBadge("سقوط الإطارات", "${fpsStats.droppedFrames} Drops", tc.batteryAccent, Modifier.weight(1f))
            }

            HorizontalDivider(color = tc.cardBorder)

            HudSwitchRow(
                title = "إظهار شريط FPS داخل الألعاب فقط",
                subtitle = "يختفي في التطبيقات العادية ويظهر تلقائياً عند دخول اللعبة",
                checked = graphicsConfig.fpsHudInGamesOnly,
                onCheckedChange = onSetFpsHudInGamesOnly,
                tag = "fps_games_only_switch"
            )

            HudSwitchRow(
                title = "الوضع الخفيف (شريط FPS/النسبة بلا تقطيع)",
                subtitle = "شريط موحد فائق الخفة داخل الألعاب بدون رسم ثقيل أو ظلال",
                checked = graphicsConfig.fpsOverlayCompact,
                onCheckedChange = onSetOverlayCompact,
                tag = "fps_overlay_compact_switch"
            )

            HudSwitchRow(
                title = "الكاشف التلقائي للألعاب والتطبيقات",
                subtitle = "تطبيق التحسينات تلقائياً فور فتح أي لعبة",
                checked = graphicsConfig.autoDetectAppsAndGames,
                onCheckedChange = onSetAutoDetectAppsAndGames,
                tag = "auto_detect_apps_games_switch"
            )

            HudSwitchRow(
                title = "أنيميشن الدخول (وضع اللعب / وضع التطبيق)",
                subtitle = "عرض بطاقة أنيميشن عند الانتقال للألعاب أو التطبيقات",
                checked = graphicsConfig.showEntryAnimations,
                onCheckedChange = onSetShowEntryAnimations,
                tag = "show_entry_animations_switch"
            )

            HudSwitchRow(
                title = "الشريط العائم نصف الدائري (حر السحب)",
                subtitle = "شبه دائرة خضراء اسحبها لأي مكان على الحواف واضغط لفتح أدوات الألعاب",
                checked = graphicsConfig.showSideMiniToolsBar,
                onCheckedChange = onSetShowSideMiniToolsBar,
                tag = "show_side_mini_tools_switch"
            )

            HorizontalDivider(color = tc.cardBorder)

            // Floating HUD Opacity, Position Presets & Ghost Touch Lock
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                var localOpacity by remember(graphicsConfig.overlayOpacity) {
                    mutableFloatStateOf(graphicsConfig.overlayOpacity.coerceIn(0.25f, 1.0f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = appText("شفافية النافذة العائمة", "Overlay Opacity"),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "${(localOpacity * 100f).roundToInt()}%",
                        style = MonoMetricSmall,
                        color = tc.cpuAccent
                    )
                }
                Slider(
                    value = localOpacity,
                    onValueChange = { localOpacity = it },
                    onValueChangeFinished = { onChangeOverlayOpacity(localOpacity) },
                    valueRange = 0.25f..1.0f,
                    colors = SliderDefaults.colors(thumbColor = tc.cpuAccent, activeTrackColor = tc.cpuAccent),
                    modifier = Modifier.testTag("overlay_opacity_slider")
                )

                Text(
                    text = appText("موقع عداد FPS الثابت", "Overlay Position Preset"),
                    style = MaterialTheme.typography.labelMedium,
                    color = tc.mutedText
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OverlayPositionPreset.entries.forEach { preset ->
                        val presetLabel = when (preset) {
                            OverlayPositionPreset.TOP_START -> appText("أعلى البداية", "Top Start")
                            OverlayPositionPreset.TOP_END -> appText("أعلى النهاية", "Top End")
                            OverlayPositionPreset.BOTTOM_START -> appText("أسفل البداية", "Bot Start")
                            OverlayPositionPreset.BOTTOM_END -> appText("أسفل النهاية", "Bot End")
                            OverlayPositionPreset.CUSTOM -> appText("مخصص (سحب)", "Custom")
                        }
                        FilterChip(
                            selected = graphicsConfig.overlayPositionPreset == preset,
                            onClick = { onSelectOverlayPositionPreset(preset) },
                            label = { Text(presetLabel, maxLines = 1) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("overlay_pos_${preset.name.lowercase()}")
                        )
                    }
                }
            }

            HudSwitchRow(
                title = appText("وضع الشبح (تمرير اللمس للعبة)", "Ghost Touch Pass-Through"),
                subtitle = appText(
                    "تمرير كل اللمسات للعبة خلف العداد دون أي اعتراض (فكّه من هنا أو الإشعار أو الحافة)",
                    "Ignore touches on the FPS overlay while gaming (unlock here, side bar, or notification)"
                ),
                checked = graphicsConfig.overlayTouchThrough,
                onCheckedChange = onSetOverlayTouchThrough,
                tag = "overlay_touch_through_switch"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenPinAppsDialog,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pin_overlay_apps_button")
                ) {
                    Icon(Icons.Rounded.Apps, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    val pinCount = graphicsConfig.pinnedOverlayApps.size
                    Text(
                        text = if (pinCount > 0) "تخصيص ($pinCount)" else "تخصيص التطبيقات",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onOpenInAppMiniWindow,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("launch_built_in_mini_popup_button")
                ) {
                    Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = null, modifier = Modifier.size(17.dp), tint = tc.cpuAccent)
                    Spacer(Modifier.width(6.dp))
                    Text("حالة الجهاز المصغرة", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun HudSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    val tc = LocalTelemetryColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = tc.mutedText
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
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
    privilegeStatus: PrivilegeStatusSnapshot,
    maxSupportedHz: Int,
    graphicsConfig: GameGraphicsConfig,
    lastExecutionReceipt: ExecutionReceipt? = null,
    onSelectFrameGen: (FrameGenLevel) -> Unit,
    onSelectUpscaleTech: (UpscaleTechMode) -> Unit,
    onChangeRenderScale: (Int) -> Unit,
    onChangeSharpness: (Int) -> Unit,
    onSetAntiFrameDrop: (Boolean) -> Unit,
    onSetTouchBoost: (Boolean) -> Unit,
    onSetMotionTraceBoost: (Boolean) -> Unit,
    onApplyNow: () -> Unit,
    onResetResolution: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current
    val hasDeepShell = privilegeStatus.isRootGranted || privilegeStatus.isAdbEngineConnected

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
                        contentDescription = "ضبط الرندر والأداء الفعلي للألعاب",
                        tint = tc.storageAccent
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ضبط دقة الرندر وتقليل الحمل الحراري",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = if (hasDeepShell) {
                            "${privilegeStatus.activeTier.badge} نشط • تطبيق فوري لـ game_overlay + وضع الأداء + عزل الخلفية"
                        } else {
                            "أولوية المعالج والذاكرة + تنظيف العمليات المنافسة (فعّل المحرك اللاسلكي المدمج لدقة الرندر)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasDeepShell) tc.ramAccent else tc.mutedText
                    )
                }
            }

            // 1. Frame Pacing & Stability Profile
            Text("وضع استقرار الإطارات والأولوية (Frame Pacing)", style = MaterialTheme.typography.labelMedium, color = tc.mutedText)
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

            // 2. Real Render Scaling & Safe Guarded Super-Resolution Multiplier
            Text(
                text = "ضبط ومُدبّل الدقة (65–100% آمن للألعاب • >100% مع استعادة 10ث)",
                style = MaterialTheme.typography.labelMedium,
                color = tc.mutedText
            )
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
                                UpscaleTechMode.SUPER_RES_150 -> tc.storageAccent
                                UpscaleTechMode.SUPER_RES_2X -> Color(0xFF3DDC84)
                            }
                            Surface(
                                onClick = {
                                    onSelectUpscaleTech(mode)
                                    val presetScale = when (mode) {
                                        UpscaleTechMode.OFF -> 100
                                        UpscaleTechMode.FSR_QUALITY -> 85
                                        UpscaleTechMode.DLSS_PERFORMANCE -> 75
                                        UpscaleTechMode.ULTRA_FSR_PLUS -> 65
                                        UpscaleTechMode.SUPER_RES_150 -> 150
                                        UpscaleTechMode.SUPER_RES_2X -> 200
                                    }
                                    onChangeRenderScale(presetScale)
                                },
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

            // Custom Render Scale (60%..200%) & Contrast Clarity Sliders
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                var localScale by remember(graphicsConfig.renderScalePercent) {
                    mutableFloatStateOf(graphicsConfig.renderScalePercent.toFloat().coerceIn(60f, 200f))
                }
                var localSharpness by remember(graphicsConfig.sharpnessPercent) {
                    mutableFloatStateOf(graphicsConfig.sharpnessPercent.toFloat())
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val scalePct = localScale.roundToInt()
                    val scaleModeHint = when {
                        scalePct > 100 -> "مضاعفة الدقة (Super Res)"
                        scalePct < 100 -> "تخفيف الرندر للألعاب"
                        else -> "الدقة الأصلية"
                    }
                    Text(scaleModeHint, style = MaterialTheme.typography.bodySmall)
                    Text("${scalePct}%", style = MonoMetricSmall, color = tc.cpuAccent)
                }
                Slider(
                    value = localScale,
                    onValueChange = { localScale = it },
                    onValueChangeFinished = { onChangeRenderScale(localScale.roundToInt()) },
                    valueRange = 60f..200f,
                    colors = SliderDefaults.colors(thumbColor = tc.cpuAccent, activeTrackColor = tc.cpuAccent),
                    modifier = Modifier.testTag("upscale_render_scale_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("توازن الاستجابة وتخفيف الحرارة", style = MaterialTheme.typography.bodySmall)
                    Text("${localSharpness.roundToInt()}%", style = MonoMetricSmall, color = tc.ramAccent)
                }
                Slider(
                    value = localSharpness,
                    onValueChange = { localSharpness = it },
                    onValueChangeFinished = { onChangeSharpness(localSharpness.roundToInt()) },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(thumbColor = tc.ramAccent, activeTrackColor = tc.ramAccent),
                    modifier = Modifier.testTag("upscale_sharpness_slider")
                )
            }

            HorizontalDivider(color = tc.cardBorder)

            // Anti-Frame-Drop Shield & Max Hardware Refresh Rate Lock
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
                        Text("عزل الخلفية ومنع هبوط الإطارات", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "تنظيف الكاش وإيقاف العمليات المنافسة لتثبيت الـ FPS",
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
                    Icon(Icons.Rounded.Speed, contentDescription = null, tint = tc.cpuAccent, modifier = Modifier.size(20.dp))
                    Column {
                        Text("تثبيت أقصى تردد مدعوم بالشاشة ($maxSupportedHz Hz)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "منع النظام من خفض تردد الشاشة إلى 60Hz أثناء اللعب",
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
                    Icon(Icons.Rounded.TouchApp, contentDescription = null, tint = tc.batteryAccent, modifier = Modifier.size(20.dp))
                    Column {
                        Text("أولوية استجابة اللمس والمهام", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "رفع أولوية مسار التفاعل والأداء بالمعالج",
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.mutedText
                        )
                    }
                }
                Switch(
                    checked = graphicsConfig.touchBoostEnabled,
                    onCheckedChange = onSetTouchBoost,
                    modifier = Modifier.testTag("touch_boost_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onApplyNow,
                    modifier = Modifier
                        .weight(1.4f)
                        .height(50.dp)
                        .testTag("apply_pro_graphics_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tc.storageAccent,
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("تطبيق الفريمات والدقة", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = onResetResolution,
                    modifier = Modifier
                        .weight(0.6f)
                        .height(50.dp)
                        .testTag("reset_resolution_button")
                ) {
                    Text("أصلية", maxLines = 1)
                }
            }

            if (lastExecutionReceipt != null) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, tc.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("execution_receipt_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "${lastExecutionReceipt.actionName} • ${lastExecutionReceipt.usedTier.badge}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = tc.ramAccent
                        )
                        if (lastExecutionReceipt.executedSteps.isNotEmpty()) {
                            Text(
                                text = lastExecutionReceipt.executedSteps.joinToString(" • "),
                                style = MonoMetricSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        lastExecutionReceipt.skippedReason?.let { skip ->
                            Text(
                                text = skip,
                                style = MaterialTheme.typography.bodySmall,
                                color = tc.batteryAccent
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SafeResolutionConfirmDialog(
    state: SafeResolutionState,
    onConfirmKeep: () -> Unit,
    onRevertNow: () -> Unit
) {
    if (!state.isAwaitingConfirmation) return
    val tc = LocalTelemetryColors.current
    val remaining = state.countdownSecondsRemaining.coerceIn(0, 10)
    val progress = (remaining / 10f).coerceIn(0f, 1f)

    AlertDialog(
        onDismissRequest = onRevertNow,
        shape = RoundedCornerShape(22.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(tc.batteryAccent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = tc.batteryAccent)
                }
                Text(
                    text = appText("تأكيد الدقة الآمنة خلال ${remaining}ث", "Confirm Display Scale (${remaining}s)"),
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = appText(
                        "تم تطبيق دقة محمية (${state.previewDimensionsLabel}) مع حماية حدود الشاشة وأزرار النظام. إذا لم تؤكد خلال $remaining ثوانٍ ستعود الشاشة للدقة الأصلية تلقائياً:",
                        "Bounded display scaling (${state.previewDimensionsLabel}) was applied. If you do not confirm within ${remaining}s, native resolution restores automatically:"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = tc.mutedText
                )
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = tc.batteryAccent,
                    trackColor = tc.gridLine
                )
                if (state.nativeDimensionsLabel.isNotBlank()) {
                    Text(
                        text = "الأصلية: ${state.nativeDimensionsLabel} ← الجديدة: ${state.previewDimensionsLabel}",
                        style = MonoMetricSmall,
                        color = tc.cpuAccent
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmKeep,
                colors = ButtonDefaults.buttonColors(containerColor = tc.ramAccent),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("safe_res_confirm_button")
            ) {
                Text(appText("الاحتفاظ بالدقة", "Keep Scale"))
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onRevertNow,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("safe_res_revert_button")
            ) {
                Text(appText("استعادة الأصلية فوراً ($remaining)", "Revert Now ($remaining)"))
            }
        }
    )
}
