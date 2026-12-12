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
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ElectricalServices
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import com.example.data.BatteryChargerState
import com.example.data.ChargerSafetyStatus
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricLarge
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.MonoMetricSmall
import kotlin.math.roundToInt

@Composable
fun ChargerGuardCard(
    chargerState: BatteryChargerState,
    onRunResidualDischarge: () -> Unit,
    onToggleChargeBooster: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current
    val safetyAccent = when (chargerState.safetyStatus) {
        ChargerSafetyStatus.SAFE_STABLE -> tc.ramAccent
        ChargerSafetyStatus.SLOW_OR_WEAK_CABLE -> tc.batteryAccent
        ChargerSafetyStatus.UNSTABLE_VOLTAGE, ChargerSafetyStatus.OVERHEAT_RISK -> tc.dangerAccent
        ChargerSafetyStatus.NOT_CHARGING -> tc.cpuAccent
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (chargerState.safetyStatus == ChargerSafetyStatus.UNSTABLE_VOLTAGE ||
                chargerState.chargeBoosterActive
            ) 1.5.dp else 1.dp,
            color = if (chargerState.chargeBoosterActive) tc.ramAccent else safetyAccent.copy(alpha = 0.65f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(safetyAccent.copy(alpha = 0.12f), Color.Transparent)
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header: Battery % + Wattage Hero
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
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(safetyAccent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BatteryChargingFull,
                            contentDescription = "واط الشحن وحماية البورد",
                            tint = safetyAccent
                        )
                    }
                    Column {
                        Text(
                            text = "واط الشحن ومفرغ الشحنات",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "${chargerState.pluggedSourceLabel} • البطارية ${chargerState.batteryPercent}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (chargerState.isCharging) {
                            "${String.format("%.1f", chargerState.chargingWatts)} W"
                        } else {
                            "${chargerState.batteryPercent}%"
                        },
                        style = MonoMetricLarge,
                        fontWeight = FontWeight.Bold,
                        color = safetyAccent
                    )
                    Text(
                        text = if (chargerState.isCharging) {
                            "نسبة الشحن ${chargerState.batteryPercent}%"
                        } else {
                            "غير متصل بالشاحن"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = tc.mutedText
                    )
                }
            }

            // Battery % progress bar
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "مستوى شحن البطارية",
                        style = MaterialTheme.typography.labelSmall,
                        color = tc.mutedText
                    )
                    Text(
                        text = buildString {
                            append("${chargerState.batteryPercent}%")
                            chargerState.estimatedMinutesToFull?.let { mins ->
                                append(" • متبقي ~$mins دقيقة")
                            }
                        },
                        style = MonoMetricSmall,
                        color = tc.ramAccent
                    )
                }
                LinearProgressIndicator(
                    progress = { (chargerState.batteryPercent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(9.dp)
                        .clip(RoundedCornerShape(6.dp)),
                    color = tc.ramAccent,
                    trackColor = tc.gridLine
                )
            }

            // 4 Electrical Telemetry Boxes (Watts, Voltage, Current mA, Ripple/Temp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ElectricalMetricBox(
                    label = "قدرة الشحن",
                    value = "${String.format("%.1f", chargerState.chargingWatts)} W",
                    accent = tc.batteryAccent,
                    modifier = Modifier.weight(1f)
                )
                ElectricalMetricBox(
                    label = "الجهد (Volt)",
                    value = "${String.format("%.2f", chargerState.voltageMv / 1000f)} V",
                    accent = tc.cpuAccent,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ElectricalMetricBox(
                    label = "التيار (mA)",
                    value = "${chargerState.currentMa.roundToInt()} mA",
                    accent = tc.ramAccent,
                    modifier = Modifier.weight(1f)
                )
                ElectricalMetricBox(
                    label = "تذبذب الجهد / الحرارة",
                    value = "${chargerState.voltageRippleMv}mV • ${chargerState.tempCelsius.roundToInt()}°C",
                    accent = if (chargerState.voltageRippleMv > 220 || chargerState.tempCelsius >= 41f) {
                        tc.dangerAccent
                    } else tc.storageAccent,
                    modifier = Modifier.weight(1f)
                )
            }

            // Live Wattage Chart
            val maxW = (chargerState.wattageHistory.maxOrNull() ?: 25f).coerceAtLeast(15f) * 1.15f
            PerformanceChartPanel(
                points = chargerState.wattageHistory,
                accentColor = tc.batteryAccent,
                maxValue = maxW,
                maxLabel = "${maxW.roundToInt()}W",
                midLabel = "${(maxW / 2f).roundToInt()}W",
                minLabel = "0W",
                formatStat = { "${String.format("%.1f", it)} W" },
                chartHeight = 96.dp
            )

            // Charger Safety & Board Health Banner
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = safetyAccent.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, safetyAccent.copy(alpha = 0.42f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (chargerState.safetyStatus == ChargerSafetyStatus.UNSTABLE_VOLTAGE ||
                            chargerState.safetyStatus == ChargerSafetyStatus.OVERHEAT_RISK
                        ) Icons.Rounded.Warning else Icons.Rounded.HealthAndSafety,
                        contentDescription = null,
                        tint = safetyAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = chargerState.safetyStatus.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = safetyAccent
                        )
                        Text(
                            text = chargerState.safetyMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.mutedText
                        )
                    }
                }
            }

            HorizontalDivider(color = tc.cardBorder)

            // Residual Charge Discharger (مفرغ الشحنات لحماية البورد)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ElectricalServices,
                        contentDescription = null,
                        tint = tc.cpuAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "مفرغ الشحنات وحماية اللوحة الأم (Board Shield)",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                Text(
                    text = "يفرّغ الأحمال الكهربائية العشوائية في الخلفية ويفحص تذبذب الشواحن غير الأصلية لحماية منظم الشحن والبورد.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tc.mutedText
                )

                if (chargerState.isDischargingResidual) {
                    LinearProgressIndicator(
                        progress = { chargerState.dischargeProgress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(6.dp)),
                        color = tc.cpuAccent,
                        trackColor = tc.gridLine
                    )
                }

                chargerState.lastDischargeSummary?.let { verdict ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = tc.cpuAccent.copy(alpha = 0.1f),
                        border = BorderStroke(1.dp, tc.cpuAccent.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = verdict,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                OutlinedButton(
                    onClick = onRunResidualDischarge,
                    enabled = !chargerState.isDischargingResidual,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("battery_residual_discharge_button")
                ) {
                    if (chargerState.isDischargingResidual) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("جاري تفريغ الشحنات وموازنة الجهد...")
                    } else {
                        Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("تفريغ الشحنات وحماية البورد الآن", maxLines = 1)
                    }
                }
            }

            // Charging Accelerator (مسرع الشحن الذكي)
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = if (chargerState.chargeBoosterActive) {
                    tc.ramAccent.copy(alpha = 0.12f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                },
                border = BorderStroke(
                    1.dp,
                    if (chargerState.chargeBoosterActive) tc.ramAccent.copy(alpha = 0.45f) else tc.cardBorder
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = if (chargerState.chargeBoosterActive) tc.ramAccent else tc.batteryAccent
                            )
                            Column {
                                Text(
                                    text = "مسرّع الشحن الذكي",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "يوقف مستنزفات الخلفية ويخفض حرارة المعالج لتوجيه أعلى واط للبطارية",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tc.mutedText
                                )
                            }
                        }
                        Switch(
                            checked = chargerState.chargeBoosterActive,
                            onCheckedChange = onToggleChargeBooster,
                            modifier = Modifier.testTag("battery_charge_booster_switch")
                        )
                    }

                    Button(
                        onClick = { onToggleChargeBooster(!chargerState.chargeBoosterActive) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("battery_charge_booster_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (chargerState.chargeBoosterActive) tc.ramAccent else tc.batteryAccent,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(Icons.Rounded.RocketLaunch, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (chargerState.chargeBoosterActive) {
                                "مسرّع الشحن نشط • اضغط للإيقاف"
                            } else {
                                "تفعيل مسرّع الشحن الآن"
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ElectricalMetricBox(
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
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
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
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
