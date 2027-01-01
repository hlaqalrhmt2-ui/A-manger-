package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BatteryChargerState
import com.example.ui.components.BatteryThermalHeatmapCard
import com.example.ui.components.ChargerGuardCard
import com.example.ui.components.PerformanceChartPanel
import com.example.ui.localization.appText
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricLarge
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.MonoMetricSmall
import com.example.viewmodel.SystemPulseUiState
import kotlin.math.roundToInt

@Composable
fun BatteryMonitorScreen(
    uiState: SystemPulseUiState,
    liteAnimations: Boolean,
    onRunThermalCooler: () -> Unit,
    onRunResidualDischarge: () -> Unit,
    onToggleChargeBooster: (Boolean) -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenBatteryDiagnosis: () -> Unit = {},
    onRecordHeatmapNow: () -> Unit = {},
    onClearHeatmapHistory: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current
    val charger = uiState.batteryChargerState
    val telemetry = uiState.telemetry

    val healthAccent = when {
        charger.estimatedHealthPercent >= 85 -> tc.ramAccent
        charger.estimatedHealthPercent >= 65 -> tc.batteryAccent
        else -> tc.dangerAccent
    }

    val tempCelsius = charger.tempCelsius
    val tempFahrenheit = (tempCelsius * 9f / 5f) + 32f
    val (tempLabel, tempAccent) = when {
        tempCelsius >= 42f -> appText("حرارة مرتفعة", "Hot") to tc.dangerAccent
        tempCelsius >= 37f -> appText("دافئة", "Warm") to tc.batteryAccent
        tempCelsius < 20f -> appText("باردة", "Cold") to tc.cpuAccent
        else -> appText("مثالية", "Optimal") to tc.ramAccent
    }

    val speedAccent = when {
        !charger.isCharging -> tc.cpuAccent
        charger.chargingWatts >= 25f -> tc.ramAccent
        charger.chargingWatts >= 12f -> tc.batteryAccent
        charger.chargingWatts >= 5f -> tc.cpuAccent
        else -> tc.dangerAccent
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("battery_monitor_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Screen Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = appText("صحة البطارية وسرعة الشحن", "Battery Health & Charging"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = appText(
                            "تقدير السعة الفعلية، الحرارة اللحظية، وقدرة الشاحن بالواط",
                            "Capacity estimation, thermal telemetry & live wattage"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.mutedText
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = speedAccent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, speedAccent.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = appText(charger.chargingSpeedLabel, charger.chargingSpeedLabelEn),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = speedAccent,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // 1. Hero Battery Health & Capacity Estimation Card
        item {
            BatteryHealthCapacityCard(
                charger = charger,
                healthAccent = healthAccent,
                liteAnimations = liteAnimations
            )
        }

        // Dedicated Full Battery Diagnosis CTA Card
        item {
            Button(
                onClick = onOpenBatteryDiagnosis,
                colors = ButtonDefaults.buttonColors(
                    containerColor = healthAccent,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("open_battery_diagnosis_button")
            ) {
                Icon(Icons.Rounded.HealthAndSafety, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = appText(
                        "فتح شاشة تشخيص صحة البطارية الشامل",
                        "Open Full Battery Health Diagnosis"
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // 2. Charging Speed Monitor Card
        item {
            ChargingSpeedMonitorCard(
                charger = charger,
                speedAccent = speedAccent
            )
        }

        // 3. Battery Temperature Monitor & Live Trend Chart
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, tempAccent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("battery_temperature_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(tempAccent.copy(alpha = 0.10f), Color.Transparent)
                            )
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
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
                                    .background(tempAccent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeviceThermostat,
                                    contentDescription = appText("حرارة البطارية", "Battery Temperature"),
                                    tint = tempAccent
                                )
                            }
                            Column {
                                Text(
                                    text = appText("حرارة البطارية الحية", "Live Battery Temperature"),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = telemetry.realCpuTempCelsius?.let { cpuC ->
                                        appText(
                                            "الذروة المسجلة: ${String.format("%.1f", telemetry.peakBatteryTempCelsius)}°C • المعالج ${cpuC.roundToInt()}°C",
                                            "Session peak: ${String.format("%.1f", telemetry.peakBatteryTempCelsius)}°C • CPU ${cpuC.roundToInt()}°C"
                                        )
                                    } ?: appText(
                                        "الذروة المسجلة: ${String.format("%.1f", telemetry.peakBatteryTempCelsius)}°C",
                                        "Session peak: ${String.format("%.1f", telemetry.peakBatteryTempCelsius)}°C"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tc.mutedText
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${String.format("%.1f", tempCelsius)}°C",
                                style = MonoMetricLarge,
                                fontWeight = FontWeight.Bold,
                                color = tempAccent
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = tempAccent.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "$tempLabel • ${tempFahrenheit.roundToInt()}°F",
                                    style = MonoMetricSmall,
                                    color = tempAccent,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    PerformanceChartPanel(
                        points = telemetry.batteryTempHistory,
                        accentColor = tempAccent,
                        maxValue = 55f,
                        maxLabel = "55°C",
                        midLabel = "35°C",
                        minLabel = "15°C",
                        formatStat = { "${String.format("%.1f", it)}°C" },
                        chartHeight = 104.dp
                    )

                    Button(
                        onClick = onRunThermalCooler,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("battery_cool_down_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tempAccent,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(Icons.Rounded.AcUnit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = appText(
                                "تبريد البطارية وتقليل أحمال الخلفية",
                                "Cool Down Battery & Background Load"
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 3b. Interactive 24-Hour Temperature & Battery Health Heatmap (Canvas)
        item {
            BatteryThermalHeatmapCard(
                buckets = uiState.batteryHeatmap24h,
                onRecordNow = onRecordHeatmapNow,
                onClearHistory = onClearHeatmapHistory
            )
        }

        // 4. Charger Guard & Residual Discharger
        item {
            ChargerGuardCard(
                chargerState = charger,
                onRunResidualDischarge = onRunResidualDischarge,
                onToggleChargeBooster = onToggleChargeBooster
            )
        }

        // 5. System Battery Optimization Shortcut
        item {
            OutlinedButton(
                onClick = onOpenBatterySettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("battery_system_settings_button")
            ) {
                Icon(Icons.Rounded.BatterySaver, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = appText(
                        "فتح إعدادات تحسين البطارية في النظام",
                        "Open System Battery Optimization Settings"
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun BatteryHealthCapacityCard(
    charger: BatteryChargerState,
    healthAccent: Color,
    liteAnimations: Boolean
) {
    val tc = LocalTelemetryColors.current
    val animatedHealth by animateFloatAsState(
        targetValue = charger.estimatedHealthPercent.toFloat().coerceIn(0f, 100f),
        animationSpec = tween(durationMillis = if (liteAnimations) 0 else 650, easing = FastOutSlowInEasing),
        label = "battery_health_ring"
    )
    val trackColor = tc.gridLine

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.2.dp, healthAccent.copy(alpha = 0.45f)),
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("battery_health_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.radialGradient(
                        colors = listOf(healthAccent.copy(alpha = 0.16f), Color.Transparent)
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Health Ring Gauge
                Box(
                    modifier = Modifier.size(112.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 10.dp.toPx()
                        val inset = strokePx / 2f + 4.dp.toPx()
                        val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = healthAccent,
                            startAngle = -90f,
                            sweepAngle = (animatedHealth / 100f) * 360f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${charger.estimatedHealthPercent}%",
                            style = MonoMetricLarge,
                            fontWeight = FontWeight.Bold,
                            color = healthAccent
                        )
                        Text(
                            text = appText("الصحة", "Health"),
                            style = MaterialTheme.typography.labelSmall,
                            color = tc.mutedText
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HealthAndSafety,
                            contentDescription = null,
                            tint = healthAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = appText(charger.healthLabel, charger.healthLabelEn),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    // Badges: Level %, Chemistry, Cycle count
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BatteryTagChip(
                            text = "${charger.batteryPercent}%",
                            color = tc.ramAccent
                        )
                        BatteryTagChip(
                            text = charger.batteryTechnology,
                            color = tc.cpuAccent
                        )
                        charger.cycleCount?.let { cycles ->
                            BatteryTagChip(
                                text = appText("$cycles دورة", "$cycles cyc"),
                                color = tc.batteryAccent
                            )
                        }
                    }

                    val wearPercent = if (charger.designCapacityMah > 0 && charger.estimatedCapacityMah > 0) {
                        (100 - charger.estimatedHealthPercent).coerceAtLeast(0)
                    } else null
                    Text(
                        text = if (wearPercent != null) {
                            appText(
                                "الاستهلاك التراكمي التقديري: $wearPercent% • مستوى الشحن ${charger.batteryPercent}%",
                                "Estimated wear: $wearPercent% • Charge level ${charger.batteryPercent}%"
                            )
                        } else {
                            appText(
                                "مستوى الشحن الحالي ${charger.batteryPercent}% • الجهد ${charger.voltageMv}mV",
                                "Current charge ${charger.batteryPercent}% • Voltage ${charger.voltageMv}mV"
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.mutedText
                    )
                }
            }

            // Capacity Estimation 3-Column Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CapacityStatTile(
                    label = appText("السعة التصميمية", "Design Cap"),
                    value = if (charger.designCapacityMah > 0) "${charger.designCapacityMah} mAh" else "—",
                    accent = tc.cpuAccent,
                    modifier = Modifier.weight(1f)
                )
                CapacityStatTile(
                    label = if (charger.isCapacityEstimated) {
                        appText("السعة التقديرية", "Est. Full Cap")
                    } else {
                        appText("السعة الفعلية", "Full Capacity")
                    },
                    value = if (charger.estimatedCapacityMah > 0) {
                        val prefix = if (charger.isCapacityEstimated) "~" else ""
                        "$prefix${charger.estimatedCapacityMah} mAh"
                    } else "—",
                    accent = healthAccent,
                    modifier = Modifier.weight(1f)
                )
                CapacityStatTile(
                    label = appText("المخزّن حالياً", "Stored Now"),
                    value = if (charger.currentChargeMah > 0) "${charger.currentChargeMah} mAh" else "—",
                    accent = tc.ramAccent,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = if (!charger.isCapacityEstimated && charger.estimatedCapacityMah > 0) {
                    appText(
                        "قراءة السعة الفعلية مأخوذة مباشرة من مستشعر الوقود بالنواة (charge_full).",
                        "Full capacity read directly from kernel fuel-gauge node (charge_full)."
                    )
                } else {
                    appText(
                        "يتم تقدير السعة الصحية من عداد الشحن الفعلي (Coulomb Counter) مقارنة بالسعة التصميمية.",
                        "Capacity & health are estimated from Android's coulomb counter vs. design capacity."
                    )
                },
                style = MaterialTheme.typography.labelSmall,
                color = tc.mutedText
            )
        }
    }
}

@Composable
private fun ChargingSpeedMonitorCard(
    charger: BatteryChargerState,
    speedAccent: Color
) {
    val tc = LocalTelemetryColors.current

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, speedAccent.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("charging_speed_monitor_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(speedAccent.copy(alpha = 0.10f), Color.Transparent)
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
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
                            .background(speedAccent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (charger.isCharging) Icons.Rounded.Bolt else Icons.Rounded.Speed,
                            contentDescription = appText("سرعة الشحن", "Charging Speed"),
                            tint = speedAccent
                        )
                    }
                    Column {
                        Text(
                            text = appText("مراقب سرعة الشحن", "Charging Speed Monitor"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = buildString {
                                append(charger.pluggedSourceLabel)
                                charger.estimatedMinutesToFull?.let { mins ->
                                    append(appText(" • متبقي ~$mins د", " • ~$mins min left"))
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${String.format("%.1f", charger.chargingWatts)} W",
                        style = MonoMetricLarge,
                        fontWeight = FontWeight.Bold,
                        color = speedAccent
                    )
                    Text(
                        text = appText(
                            "الذروة ${String.format("%.1f", charger.peakWatts)}W",
                            "Peak ${String.format("%.1f", charger.peakWatts)}W"
                        ),
                        style = MonoMetricSmall,
                        color = tc.mutedText
                    )
                }
            }

            // 4-Stage Charging Tier Indicator
            val activeTier = when {
                !charger.isCharging -> 0
                charger.chargingWatts >= 25f -> 4
                charger.chargingWatts >= 12f -> 3
                charger.chargingWatts >= 5f -> 2
                else -> 1
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ChargingTierPill(
                    label = appText("بطيء", "Slow"),
                    active = activeTier >= 1,
                    color = tc.batteryAccent,
                    modifier = Modifier.weight(1f)
                )
                ChargingTierPill(
                    label = appText("قياسي", "Std"),
                    active = activeTier >= 2,
                    color = tc.cpuAccent,
                    modifier = Modifier.weight(1f)
                )
                ChargingTierPill(
                    label = appText("سريع", "Fast"),
                    active = activeTier >= 3,
                    color = tc.ramAccent,
                    modifier = Modifier.weight(1f)
                )
                ChargingTierPill(
                    label = appText("فائق PD", "PD+"),
                    active = activeTier >= 4,
                    color = tc.ramAccent,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CapacityStatTile(
                    label = appText("الجهد الكهربائي", "Voltage"),
                    value = "${String.format("%.2f", charger.voltageMv / 1000f)} V",
                    accent = tc.cpuAccent,
                    modifier = Modifier.weight(1f)
                )
                CapacityStatTile(
                    label = appText("شدة التيار", "Current"),
                    value = "${charger.currentMa.roundToInt()} mA",
                    accent = tc.ramAccent,
                    modifier = Modifier.weight(1f)
                )
                CapacityStatTile(
                    label = appText("تذبذب الجهد", "Ripple"),
                    value = "${charger.voltageRippleMv} mV",
                    accent = if (charger.voltageRippleMv > 220) tc.dangerAccent else tc.batteryAccent,
                    modifier = Modifier.weight(1f)
                )
            }

            val maxW = (charger.wattageHistory.maxOrNull() ?: 25f).coerceAtLeast(18f) * 1.15f
            PerformanceChartPanel(
                points = charger.wattageHistory,
                accentColor = speedAccent,
                maxValue = maxW,
                maxLabel = "${maxW.roundToInt()}W",
                midLabel = "${(maxW / 2f).roundToInt()}W",
                minLabel = "0W",
                formatStat = { "${String.format("%.1f", it)} W" },
                chartHeight = 104.dp
            )
        }
    }
}

@Composable
private fun ChargingTierPill(
    label: String,
    active: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(if (active) color else tc.gridLine)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) color else tc.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CapacityStatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tc.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MonoMetricMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BatteryTagChip(
    text: String,
    color: Color
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.16f)
    ) {
        Text(
            text = text,
            style = MonoMetricSmall,
            fontWeight = FontWeight.SemiBold,
            color = color,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
