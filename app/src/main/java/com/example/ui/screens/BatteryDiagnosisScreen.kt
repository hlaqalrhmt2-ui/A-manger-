package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import com.example.data.BatteryDiagnosisGrade
import com.example.data.BatteryDiagnosisState
import com.example.data.ThermalSeverity
import com.example.ui.localization.LocalAppLanguage
import com.example.ui.localization.appText
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricLarge
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.MonoMetricSmall
import kotlin.math.roundToInt

@Composable
fun BatteryDiagnosisScreen(
    diagnosis: BatteryDiagnosisState,
    liteAnimations: Boolean,
    onRunLiveDiagnosis: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val tc = LocalTelemetryColors.current
    val isEnglish = LocalAppLanguage.current.name == "ENGLISH"

    val gradeAccent = when (diagnosis.overallGrade) {
        BatteryDiagnosisGrade.A_PLUS, BatteryDiagnosisGrade.A -> tc.ramAccent
        BatteryDiagnosisGrade.B -> tc.batteryAccent
        BatteryDiagnosisGrade.C, BatteryDiagnosisGrade.REPLACE -> tc.dangerAccent
    }
    val thermalAccent = when (diagnosis.thermalSeverity) {
        ThermalSeverity.NORMAL -> tc.ramAccent
        ThermalSeverity.WARM -> tc.batteryAccent
        ThermalSeverity.OVERHEAT -> tc.dangerAccent
    }

    val animatedHealth by animateFloatAsState(
        targetValue = diagnosis.estimatedHealthPercent.toFloat().coerceIn(0f, 100f),
        animationSpec = tween(durationMillis = if (liteAnimations) 0 else 650, easing = FastOutSlowInEasing),
        label = "diagnosis_health_ring"
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("battery_diagnosis_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top Header with Back Navigation
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("battery_diagnosis_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = appText("العودة للبطارية", "Back to Battery")
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = appText("تشخيص صحة البطارية الشامل", "Battery Health Diagnosis"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = appText(
                            "دورات الشحن، تقدير التآكل الفعلي، واستقرار الحرارة والجهد",
                            "Charge cycles, capacity degradation & thermal stress telemetry"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.mutedText
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = gradeAccent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, gradeAccent.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = diagnosis.overallGrade.badge,
                        style = MonoMetricMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = gradeAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // 1. Overall Grade & Remaining Capacity Ring Hero Card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.2.dp, gradeAccent.copy(alpha = 0.5f)),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("battery_diagnosis_grade_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(gradeAccent.copy(alpha = 0.16f), Color.Transparent)
                            )
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(106.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val strokePx = 10.dp.toPx()
                                val inset = strokePx / 2f + 4.dp.toPx()
                                val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                                drawArc(
                                    color = tc.gridLine,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = arcSize,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = gradeAccent,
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
                                    text = "${diagnosis.estimatedHealthPercent}%",
                                    style = MonoMetricLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = gradeAccent
                                )
                                Text(
                                    text = appText("السعة الباقية", "Health"),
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
                                    tint = gradeAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = appText(diagnosis.overallGrade.labelAr, diagnosis.overallGrade.labelEn),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = appText(
                                    "كيمياء الخلية: ${diagnosis.batteryTechnology} • الجهد ${diagnosis.voltageMv}mV",
                                    "Chemistry: ${diagnosis.batteryTechnology} • Voltage ${diagnosis.voltageMv}mV"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = tc.mutedText
                            )
                            Text(
                                text = appText(
                                    "تذبذب الجهد أثناء الفحص: ${diagnosis.voltageSagMv} mV",
                                    "Measured voltage sag: ${diagnosis.voltageSagMv} mV"
                                ),
                                style = MonoMetricSmall,
                                color = if (diagnosis.voltageSagMv > 220) tc.dangerAccent else tc.cpuAccent
                            )
                        }
                    }

                    Button(
                        onClick = onRunLiveDiagnosis,
                        enabled = !diagnosis.isRunningLiveCheck,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = gradeAccent,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("run_battery_diagnosis_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (diagnosis.isRunningLiveCheck) {
                                appText(
                                    "جاري فحص الجهد والسعة... ${(diagnosis.diagnosticProgress * 100).roundToInt()}%",
                                    "Running stability probe... ${(diagnosis.diagnosticProgress * 100).roundToInt()}%"
                                )
                            } else {
                                appText("تشغيل تشخيص حي للبطارية الآن", "Run Live Stability Diagnosis")
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (diagnosis.isRunningLiveCheck) {
                        LinearProgressIndicator(
                            progress = { diagnosis.diagnosticProgress.coerceIn(0f, 1f) },
                            color = gradeAccent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
            }
        }

        // 2. Charge Cycles Card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, tc.cpuAccent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("battery_diagnosis_cycles_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(tc.cpuAccent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Loop, contentDescription = null, tint = tc.cpuAccent)
                            }
                            Column {
                                Text(
                                    text = appText("دورات الشحن المسجلة", "Battery Charge Cycles"),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = appText(diagnosis.cycleSourceLabelAr, diagnosis.cycleSourceLabelEn),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tc.mutedText
                                )
                            }
                        }

                        Text(
                            text = diagnosis.cycleCount?.let { "$it" } ?: appText("محجوب", "Hidden"),
                            style = MonoMetricLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (diagnosis.cycleCount != null) tc.cpuAccent else tc.batteryAccent
                        )
                    }

                    val cycleFraction = ((diagnosis.cycleCount ?: 0) / 800f).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { cycleFraction },
                        color = tc.cpuAccent,
                        trackColor = tc.gridLine,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Text(
                        text = diagnosis.cycleCount?.let { cyc ->
                            val remain = (800 - cyc).coerceAtLeast(0)
                            appText(
                                "العمر القياسي لبطاريات الليثيوم ~800 دورة كاملة (متبقي تقريبي ~$remain دورة).",
                                "Standard Li-ion rated span ~800 full cycles (~$remain cycles remaining)."
                            )
                        } ?: appText(
                            "الشركة المصنعة تخفي عداد الدورات في هذا الإصدار؛ يمكن تقدير التآكل أدناه عبر السعة الفعلية.",
                            "Vendor ROM masks cycle count here; capacity degradation below reflects real wear."
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = tc.mutedText
                    )
                }
            }
        }

        // 3. Estimated Capacity Degradation Card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, tc.batteryAccent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("battery_diagnosis_degradation_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(tc.batteryAccent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, tint = tc.batteryAccent)
                            }
                            Column {
                                Text(
                                    text = appText("تآكل السعة المقدر", "Estimated Capacity Degradation"),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (diagnosis.degradationMahLost > 0) {
                                        appText(
                                            "فقدان تقديري: ${diagnosis.degradationMahLost} mAh من الأصل",
                                            "Estimated loss: ${diagnosis.degradationMahLost} mAh from design"
                                        )
                                    } else {
                                        appText("مقارنة عداد الشحن بالسعة التصميمية", "Coulomb counter vs. design rating")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tc.mutedText
                                )
                            }
                        }

                        Text(
                            text = "-${diagnosis.degradationPercent}%",
                            style = MonoMetricLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (diagnosis.degradationPercent >= 15) tc.dangerAccent else tc.batteryAccent
                        )
                    }

                    LinearProgressIndicator(
                        progress = { (diagnosis.degradationPercent / 50f).coerceIn(0f, 1f) },
                        color = if (diagnosis.degradationPercent >= 15) tc.dangerAccent else tc.batteryAccent,
                        trackColor = tc.gridLine,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DiagnosisMetricBox(
                            label = appText("الأصلية", "Design"),
                            value = if (diagnosis.designCapacityMah > 0) "${diagnosis.designCapacityMah} mAh" else "—",
                            accent = tc.cpuAccent,
                            modifier = Modifier.weight(1f)
                        )
                        DiagnosisMetricBox(
                            label = if (diagnosis.isCapacityEstimated) appText("التقديرية", "Est. Cap") else appText("الفعلية", "Actual Cap"),
                            value = if (diagnosis.actualOrEstimatedMah > 0) "${diagnosis.actualOrEstimatedMah} mAh" else "—",
                            accent = gradeAccent,
                            modifier = Modifier.weight(1f)
                        )
                        DiagnosisMetricBox(
                            label = appText("التآكل", "Lost"),
                            value = if (diagnosis.degradationMahLost > 0) "-${diagnosis.degradationMahLost} mAh" else "0 mAh",
                            accent = if (diagnosis.degradationMahLost > 400) tc.dangerAccent else tc.batteryAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 4. Thermal Status & Stress Card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, thermalAccent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("battery_diagnosis_thermal_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(thermalAccent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.DeviceThermostat, contentDescription = null, tint = thermalAccent)
                            }
                            Column {
                                Text(
                                    text = appText("الحالة الحرارية والجهد", "Thermal & Electrical Status"),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = appText(diagnosis.thermalStatusLabelAr, diagnosis.thermalStatusLabelEn),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = thermalAccent
                                )
                            }
                        }

                        val tempF = (diagnosis.batteryTempC * 9f / 5f) + 32f
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${String.format("%.1f", diagnosis.batteryTempC)}°C",
                                style = MonoMetricLarge,
                                fontWeight = FontWeight.Bold,
                                color = thermalAccent
                            )
                            Text(
                                text = "${tempF.roundToInt()}°F",
                                style = MonoMetricSmall,
                                color = tc.mutedText
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DiagnosisMetricBox(
                            label = appText("التيار", "Current"),
                            value = "${diagnosis.currentMa.roundToInt()} mA",
                            accent = tc.ramAccent,
                            modifier = Modifier.weight(1f)
                        )
                        DiagnosisMetricBox(
                            label = appText("قدرة الشحن", "Power"),
                            value = "${String.format("%.1f", diagnosis.chargingWatts)} W",
                            accent = tc.cpuAccent,
                            modifier = Modifier.weight(1f)
                        )
                        DiagnosisMetricBox(
                            label = appText("المعالج", "CPU Temp"),
                            value = diagnosis.cpuTempC?.let { "${it.roundToInt()}°C" } ?: appText("مقفل", "Locked"),
                            accent = if (diagnosis.cpuTempC != null) thermalAccent else tc.mutedText,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 5. Actionable Recommendations Card
        item {
            val tips = if (isEnglish) diagnosis.recommendationsEn else diagnosis.recommendationsAr
            if (tips.isNotEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, tc.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.TipsAndUpdates, contentDescription = null, tint = tc.batteryAccent, modifier = Modifier.size(18.dp))
                            Text(
                                text = appText("توصيات تقرير التشخيص", "Diagnosis Recommendations"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        tips.forEach { tip ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = if (diagnosis.overallGrade == BatteryDiagnosisGrade.C || diagnosis.overallGrade == BatteryDiagnosisGrade.REPLACE) {
                                        Icons.Rounded.BatteryAlert
                                    } else {
                                        Icons.Rounded.CheckCircle
                                    },
                                    contentDescription = null,
                                    tint = gradeAccent,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(16.dp)
                                )
                                Text(
                                    text = tip,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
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
private fun DiagnosisMetricBox(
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
