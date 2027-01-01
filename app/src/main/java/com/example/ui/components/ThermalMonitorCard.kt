package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.TelemetrySnapshot
import com.example.data.ThermalAlertConfig
import com.example.data.ThermalPreset
import com.example.data.ThermalSeverity
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricLarge
import com.example.ui.theme.MonoMetricSmall
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private data class FrostParticle(
    val xFraction: Float,
    val startYFraction: Float,
    val speedFactor: Float,
    val radiusDp: Float,
    val swayAmp: Float,
    val isCrystal: Boolean
)

@Composable
fun ThermalMonitorCard(
    telemetry: TelemetrySnapshot,
    thermalConfig: ThermalAlertConfig,
    severity: ThermalSeverity,
    hasNotificationPermission: Boolean,
    isCooling: Boolean,
    coolingEffectTrigger: Int = 0,
    liteAnimations: Boolean = false,
    onSetAlertsEnabled: (Boolean) -> Unit,
    onSetMonitorInGames: (Boolean) -> Unit,
    onSelectPreset: (ThermalPreset) -> Unit,
    onChangeThresholds: (cpuC: Int, batteryC: Int) -> Unit,
    onSendTestAlert: () -> Unit,
    onRunCooler: () -> Unit,
    onNotificationPermissionChanged: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onNotificationPermissionChanged()
        if (granted) {
            onSetAlertsEnabled(true)
        }
    }

    // Animated Cryo Wave & Snow Particles when user activates Quick Cool
    val cryoProgress = remember { Animatable(0f) }
    LaunchedEffect(coolingEffectTrigger) {
        if (coolingEffectTrigger > 0) {
            cryoProgress.snapTo(0f)
            cryoProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = if (liteAnimations) 700 else 1750,
                    easing = FastOutSlowInEasing
                )
            )
            cryoProgress.snapTo(0f)
        }
    }

    val particles = remember {
        List(22) { idx ->
            FrostParticle(
                xFraction = ((idx * 37 + 13) % 94 + 3) / 100f,
                startYFraction = ((idx * 23) % 75) / 100f,
                speedFactor = 0.65f + (idx % 5) * 0.14f,
                radiusDp = 2.2f + (idx % 4) * 1.1f,
                swayAmp = 10f + (idx % 3) * 6f,
                isCrystal = idx % 3 == 0
            )
        }
    }

    val realCpuTemp = telemetry.realCpuTempCelsius
    val displayBatTemp = telemetry.batteryTempCelsius
    val isCryoVisualActive = cryoProgress.value > 0.01f

    val severityColor = when {
        isCryoVisualActive -> tc.cpuAccent
        severity == ThermalSeverity.OVERHEAT -> tc.dangerAccent
        severity == ThermalSeverity.WARM -> tc.batteryAccent
        else -> tc.ramAccent
    }
    val cpuColor = when {
        isCryoVisualActive -> tc.cpuAccent
        realCpuTemp == null -> tc.mutedText
        realCpuTemp >= thermalConfig.cpuThresholdC -> tc.dangerAccent
        realCpuTemp >= thermalConfig.cpuThresholdC - 6 -> tc.batteryAccent
        else -> tc.cpuAccent
    }
    val batColor = when {
        isCryoVisualActive -> tc.cpuAccent
        displayBatTemp >= thermalConfig.batteryThresholdC -> tc.dangerAccent
        displayBatTemp >= thermalConfig.batteryThresholdC - 3 -> tc.batteryAccent
        else -> tc.ramAccent
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isCryoVisualActive) 1.6.dp else 1.dp,
            color = when {
                isCryoVisualActive -> tc.cpuAccent
                severity == ThermalSeverity.OVERHEAT -> tc.dangerAccent.copy(alpha = 0.7f)
                else -> tc.cardBorder
            }
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(severityColor.copy(alpha = 0.10f), Color.Transparent)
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
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(severityColor.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isCryoVisualActive) Icons.Rounded.AcUnit else Icons.Rounded.Thermostat,
                                contentDescription = "مراقب الحرارة اللحظي",
                                tint = severityColor
                            )
                        }
                        Column {
                            Text(
                                text = "مراقب الحرارة اللحظي",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = telemetry.cpuTempSourceLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = tc.mutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = severityColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = when {
                                isCryoVisualActive -> "تبريد جاري"
                                severity == ThermalSeverity.OVERHEAT -> "حرارة مرتفعة"
                                severity == ThermalSeverity.WARM -> "دافئ"
                                else -> "مستقر"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = severityColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                // Warning banner when overheating
                AnimatedVisibility(visible = severity == ThermalSeverity.OVERHEAT && !isCryoVisualActive) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = tc.dangerAccent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, tc.dangerAccent.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = tc.dangerAccent, modifier = Modifier.size(18.dp))
                            Text(
                                text = if (realCpuTemp != null) {
                                    "تجاوز الجهاز حد التنبيه (${thermalConfig.cpuThresholdC}°C / ${thermalConfig.batteryThresholdC}°C)"
                                } else {
                                    "تجاوزت البطارية حد التنبيه (${thermalConfig.batteryThresholdC}°C)"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = tc.dangerAccent,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Dual live temperature tiles (CPU unlocked via Built-In ADB Engine/Root + Battery real API)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (realCpuTemp != null && telemetry.hasRealThermalSensor) {
                        TempTile(
                            label = "المعالج CPU",
                            tempC = realCpuTemp,
                            peakC = telemetry.peakCpuTempCelsius,
                            thresholdC = thermalConfig.cpuThresholdC,
                            history = telemetry.cpuTempHistory,
                            accent = cpuColor,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        LockedTempTile(
                            label = "المعالج CPU",
                            reason = "مقفل • يتطلب المحرك اللاسلكي أو Root",
                            accent = tc.cpuAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    TempTile(
                        label = "البطارية",
                        tempC = displayBatTemp,
                        peakC = telemetry.peakBatteryTempCelsius,
                        thresholdC = thermalConfig.batteryThresholdC,
                        history = telemetry.batteryTempHistory,
                        accent = batColor,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Notification permission notice on Android 13+
                if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = tc.batteryAccent.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, tc.batteryAccent.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = tc.batteryAccent, modifier = Modifier.size(18.dp))
                            Text(
                                text = "اسمح بالإشعارات لتصلك تنبيهات الحرارة أثناء اللعب.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                modifier = Modifier.testTag("grant_notifications_button")
                            ) {
                                Text("سماح")
                            }
                        }
                    }
                }

                HorizontalDivider(color = tc.cardBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("تنبيهات ارتفاع الحرارة", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "إشعار فوري مع زر تبريد سريع دون مقاطعة اللعب",
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.mutedText
                        )
                    }
                    Switch(
                        checked = thermalConfig.alertsEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && !hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            onSetAlertsEnabled(enabled)
                        },
                        modifier = Modifier.testTag("thermal_alerts_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("المراقبة أثناء تشغيل الألعاب", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "تعمل تلقائياً عند تفعيل وضع الألعاب وتغلق عند إيقافه",
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.mutedText
                        )
                    }
                    Switch(
                        checked = thermalConfig.monitorDuringGames,
                        onCheckedChange = onSetMonitorInGames,
                        modifier = Modifier.testTag("thermal_game_guard_switch")
                    )
                }

                // Smart Threshold Presets
                Text("حدود التنبيه الذكية", style = MaterialTheme.typography.labelMedium, color = tc.mutedText)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(ThermalPreset.EARLY, ThermalPreset.BALANCED, ThermalPreset.HIGH).forEach { preset ->
                        FilterChip(
                            selected = thermalConfig.preset == preset,
                            onClick = { onSelectPreset(preset) },
                            label = {
                                Text(
                                    text = preset.label.substringBefore(" ("),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("thermal_preset_${preset.name.lowercase()}")
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    var localCpuThreshold by remember(thermalConfig.cpuThresholdC) {
                        mutableFloatStateOf(thermalConfig.cpuThresholdC.toFloat())
                    }
                    var localBatteryThreshold by remember(thermalConfig.batteryThresholdC) {
                        mutableFloatStateOf(thermalConfig.batteryThresholdC.toFloat())
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("تنبيه حرارة المعالج", style = MaterialTheme.typography.bodySmall)
                        Text("${localCpuThreshold.roundToInt()}°C", style = MonoMetricSmall, color = tc.cpuAccent)
                    }
                    Slider(
                        value = localCpuThreshold,
                        onValueChange = { localCpuThreshold = it },
                        onValueChangeFinished = {
                            onChangeThresholds(localCpuThreshold.roundToInt(), localBatteryThreshold.roundToInt())
                        },
                        valueRange = 50f..80f,
                        colors = SliderDefaults.colors(thumbColor = tc.cpuAccent, activeTrackColor = tc.cpuAccent),
                        modifier = Modifier.testTag("thermal_cpu_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("تنبيه حرارة البطارية", style = MaterialTheme.typography.bodySmall)
                        Text("${localBatteryThreshold.roundToInt()}°C", style = MonoMetricSmall, color = tc.batteryAccent)
                    }
                    Slider(
                        value = localBatteryThreshold,
                        onValueChange = { localBatteryThreshold = it },
                        onValueChangeFinished = {
                            onChangeThresholds(localCpuThreshold.roundToInt(), localBatteryThreshold.roundToInt())
                        },
                        valueRange = 37f..48f,
                        colors = SliderDefaults.colors(thumbColor = tc.batteryAccent, activeTrackColor = tc.batteryAccent),
                        modifier = Modifier.testTag("thermal_battery_slider")
                    )
                }

                // Action Buttons: Test Alert + Cryo Quick Cool
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onSendTestAlert()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("thermal_test_alert_button")
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("اختبار التنبيه", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    Button(
                        onClick = onRunCooler,
                        enabled = !isCooling,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("thermal_quick_cool_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tc.cpuAccent,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        )
                    ) {
                        if (isCooling) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onSecondary
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("تبريد جليدي...", maxLines = 1)
                        } else {
                            Icon(Icons.Rounded.AcUnit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تبريد فوري", maxLines = 1)
                        }
                    }
                }
            }

            // Cryo Wave Sweep & Frost Particle Canvas Overlay
            val p = cryoProgress.value
            if (p > 0.005f) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val w = size.width
                    val h = size.height
                    val alphaEnvelope = sin(p * PI).toFloat().coerceIn(0f, 1f)

                    // Frost sweep wave moving top-to-bottom across the card
                    val waveY = h * (p * 1.2f - 0.1f)
                    val bandHalf = h * 0.22f
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                tc.cpuAccent.copy(alpha = 0.28f * alphaEnvelope),
                                Color.White.copy(alpha = 0.24f * alphaEnvelope),
                                tc.cpuAccent.copy(alpha = 0.22f * alphaEnvelope),
                                Color.Transparent
                            ),
                            startY = waveY - bandHalf,
                            endY = waveY + bandHalf
                        )
                    )

                    if (!liteAnimations) {
                        particles.forEach { pt ->
                            val py = ((pt.startYFraction + p * pt.speedFactor) % 1.0f) * h
                            val px = pt.xFraction * w + sin((p * 6f + pt.xFraction * 10f).toDouble()).toFloat() * pt.swayAmp
                            val r = pt.radiusDp.dp.toPx()
                            val pAlpha = (0.85f * alphaEnvelope).coerceIn(0f, 1f)

                            if (pt.isCrystal) {
                                // 6-point snowflake crystal
                                for (k in 0..2) {
                                    val ang = (k * 60f + p * 90f) * (PI / 180.0)
                                    val dx = (cos(ang) * r * 1.7f).toFloat()
                                    val dy = (sin(ang) * r * 1.7f).toFloat()
                                    drawLine(
                                        color = Color.White.copy(alpha = pAlpha),
                                        start = Offset(px - dx, py - dy),
                                        end = Offset(px + dx, py + dy),
                                        strokeWidth = 1.4.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                }
                            } else {
                                drawCircle(
                                    color = tc.cpuAccent.copy(alpha = pAlpha * 0.55f),
                                    radius = r * 1.6f,
                                    center = Offset(px, py)
                                )
                                drawCircle(
                                    color = Color.White.copy(alpha = pAlpha),
                                    radius = r * 0.85f,
                                    center = Offset(px, py)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TempTile(
    label: String,
    tempC: Float,
    peakC: Float,
    thresholdC: Int,
    history: List<Float>,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, tc.cardBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = tc.mutedText)
                Text("حد ${thresholdC}°", style = MonoMetricSmall, color = tc.mutedText)
            }
            Text(
                text = "${tempC.roundToInt()}°C",
                style = MonoMetricLarge,
                color = accent
            )
            TaskManagerSparkline(
                points = history,
                accentColor = accent,
                maxValue = 90f,
                showGrid = false,
                showPeakGuide = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
            )
            Text(
                text = "الذروة: ${peakC.roundToInt()}°C",
                style = MonoMetricSmall,
                color = tc.mutedText
            )
        }
    }
}

@Composable
private fun LockedTempTile(
    label: String,
    reason: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
        border = BorderStroke(1.dp, tc.cardBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = tc.mutedText)
            Text(
                text = "مقفل",
                style = MonoMetricLarge,
                color = tc.mutedText
            )
            Text(
                text = reason,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
