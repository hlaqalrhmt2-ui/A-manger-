package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddChart
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BatteryThermal24hStore
import com.example.data.BatteryThermalHourBucket
import com.example.ui.localization.appText
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricSmall
import java.util.Locale

/**
 * Interactive 24-hour Temperature & Battery Health Heatmap rendered with Compose Canvas.
 * Displays real persisted hourly telemetry across 4 rows (Battery Temp, CPU Temp, Health/Charge %,
 * Voltage mV) x 24 chronological hours. Empty hours stay visibly uncolored (zero mock data).
 */
@Composable
fun BatteryThermalHeatmapCard(
    buckets: List<BatteryThermalHourBucket>,
    onRecordNow: () -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current
    val ordered = remember(buckets) {
        if (buckets.size == 24) buckets else buckets.takeLast(24)
    }
    val recordedHoursCount = remember(ordered) { ordered.count { it.hasData } }
    val totalSamples = remember(ordered) { ordered.sumOf { it.sampleCount } }

    var selectedCol by remember(ordered.size) {
        mutableIntStateOf(ordered.indexOfLast { it.hasData }.takeIf { it >= 0 } ?: (ordered.lastIndex.coerceAtLeast(0)))
    }
    val selectedBucket = ordered.getOrNull(selectedCol)

    val rowLabels = listOf(
        appText("بطارية °C", "Bat °C"),
        appText("معالج °C", "CPU °C"),
        appText("صحة/شحن", "Health %"),
        appText("فولت mV", "Volt mV")
    )
    val emptySlotColor = tc.gridLine.copy(alpha = 0.52f)
    val selectionRingColor = MaterialTheme.colorScheme.onSurface

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, tc.cardBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("battery_thermal_heatmap_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            .background(tc.batteryAccent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GridOn,
                            contentDescription = appText("خريطة الحرارة 24 ساعة", "24h Heatmap"),
                            tint = tc.batteryAccent
                        )
                    }
                    Column {
                        Text(
                            text = appText("خريطة الحرارة وصحة البطارية (24 ساعة)", "24h Temp & Battery Health Heatmap"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = appText(
                                "بيانات حقيقية محفوظة: $recordedHoursCount/24 ساعة • $totalSamples قراءة",
                                "Real logged data: $recordedHoursCount/24 hrs • $totalSamples samples"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.mutedText
                        )
                    }
                }
                IconButton(
                    onClick = onClearHistory,
                    modifier = Modifier.testTag("heatmap_clear_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = appText("مسح السجل", "Clear heatmap history"),
                        tint = tc.mutedText
                    )
                }
            }

            // Heatmap Grid (forced LTR so hours read oldest -> newest left-to-right consistently)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Row labels column
                    Column(
                        modifier = Modifier.width(62.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        rowLabels.forEach { label ->
                            Box(
                                modifier = Modifier.height(26.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = tc.mutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // 4x24 Canvas Heatmap
                    Column(modifier = Modifier.weight(1f)) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(116.dp)
                                .pointerInput(ordered.size) {
                                    detectTapGestures { offset ->
                                        if (ordered.isNotEmpty() && size.width > 0) {
                                            val col = ((offset.x / size.width) * ordered.size)
                                                .toInt()
                                                .coerceIn(0, ordered.lastIndex)
                                            selectedCol = col
                                        }
                                    }
                                }
                                .testTag("battery_thermal_heatmap_canvas")
                        ) {
                            val cols = ordered.size.coerceAtLeast(1)
                            val rows = 4
                            val hGap = 2.dp.toPx()
                            val vGap = 4.dp.toPx()
                            val cellW = ((size.width - hGap * (cols - 1)) / cols).coerceAtLeast(2f)
                            val cellH = ((size.height - vGap * (rows - 1)) / rows).coerceAtLeast(6f)
                            val radius = CornerRadius(3.dp.toPx(), 3.dp.toPx())

                            for (c in 0 until ordered.size) {
                                val b = ordered[c]
                                val x = c * (cellW + hGap)

                                val rowColors = listOf(
                                    batteryTempColor(b.avgBatteryTempC, emptySlotColor),
                                    cpuTempColor(b.avgCpuTempC, emptySlotColor),
                                    healthScoreColor(b.avgHealthPct ?: b.avgBatteryPct, b.hasData, emptySlotColor),
                                    voltageStabilityColor(b.avgVoltageMv, b.hasData, emptySlotColor)
                                )
                                for (r in 0 until rows) {
                                    val y = r * (cellH + vGap)
                                    drawRoundRect(
                                        color = rowColors[r],
                                        topLeft = Offset(x, y),
                                        size = Size(cellW, cellH),
                                        cornerRadius = radius
                                    )
                                }

                                if (c == selectedCol) {
                                    drawRoundRect(
                                        color = selectionRingColor,
                                        topLeft = Offset(x - 1f, -1f),
                                        size = Size(cellW + 2f, size.height + 2f),
                                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                                        style = Stroke(width = 1.6.dp.toPx())
                                    )
                                }
                            }
                        }

                        // Hour ticks (0, 6, 12, 18, 23)
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            listOf(0, 6, 12, 18, 23).forEach { idx ->
                                val hr = ordered.getOrNull(idx)?.hourOfDay ?: idx
                                Text(
                                    text = "${BatteryThermal24hStore.formatHourLabel(hr)}:00",
                                    style = MonoMetricSmall,
                                    fontSize = 9.sp,
                                    color = tc.mutedText
                                )
                            }
                        }
                    }
                }
            }

            // Color Legend
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HeatmapLegendDot(Color(0xFF38BDF8), appText("بارد", "Cool"))
                HeatmapLegendDot(Color(0xFF22C55E), appText("مثالي", "Optimal"))
                HeatmapLegendDot(Color(0xFFF59E0B), appText("دافئ", "Warm"))
                HeatmapLegendDot(Color(0xFFEF4444), appText("ساخن", "Hot"))
                HeatmapLegendDot(emptySlotColor, appText("غير مسجّل", "No data"))
            }

            // Selected Hour Inspector Panel
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, tc.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("heatmap_selected_hour_panel")
            ) {
                if (selectedBucket == null || !selectedBucket.hasData) {
                    val hrLabel = selectedBucket?.let { BatteryThermal24hStore.formatHourLabel(it.hourOfDay) } ?: "--"
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = appText("الساعة $hrLabel:00 — لا توجد قراءة مسجلة", "Hour $hrLabel:00 — No recorded reading"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = appText(
                                    "لا نعرض بيانات وهمية. اضغط «تسجيل قراءة الآن» أو اترك التطبيق يعمل في الخلفية لملء الساعة الحقيقية.",
                                    "No fake data shown. Tap Record Now or keep A Manager running to log real readings."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = tc.mutedText
                            )
                        }
                    }
                } else {
                    val hrLabel = BatteryThermal24hStore.formatHourLabel(selectedBucket.hourOfDay)
                    val batAvg = selectedBucket.avgBatteryTempC?.let { String.format(Locale.US, "%.1f°C", it) } ?: "—"
                    val batRange = String.format(Locale.US, "%.1f–%.1f°C", selectedBucket.tempMin, selectedBucket.tempMax)
                    val cpuAvg = selectedBucket.avgCpuTempC?.let { String.format(Locale.US, "%.1f°C", it) } ?: appText("غير متاح", "N/A")
                    val healthVal = selectedBucket.avgHealthPct?.let { "$it%" } ?: "—"
                    val pctVal = selectedBucket.avgBatteryPct?.let { "$it%" } ?: "—"
                    val voltVal = selectedBucket.avgVoltageMv?.let { "$it mV" } ?: "—"
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = appText(
                                    "الساعة $hrLabel:00 (${selectedBucket.sampleCount} قراءة)",
                                    "Hour $hrLabel:00 (${selectedBucket.sampleCount} samples)"
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = tc.cpuAccent
                            )
                            if (selectedBucket.wasMostlyCharging) {
                                Text(
                                    text = appText("أثناء الشحن ⚡", "Charging ⚡"),
                                    style = MonoMetricSmall,
                                    color = tc.ramAccent
                                )
                            }
                        }
                        Text(
                            text = appText(
                                "البطارية: $batAvg ($batRange) • المعالج: $cpuAvg",
                                "Battery: $batAvg ($batRange) • CPU: $cpuAvg"
                            ),
                            style = MonoMetricSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = appText(
                                "الصحة: $healthVal • الشحن: $pctVal • الجهد: $voltVal",
                                "Health: $healthVal • Charge: $pctVal • Voltage: $voltVal"
                            ),
                            style = MonoMetricSmall,
                            color = tc.mutedText
                        )
                    }
                }
            }

            // Record Current Real Snapshot CTA
            FilledTonalButton(
                onClick = onRecordNow,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = tc.batteryAccent.copy(alpha = 0.16f),
                    contentColor = tc.batteryAccent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("heatmap_record_now_button")
            ) {
                Icon(Icons.Rounded.AddChart, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = appText("تسجيل قراءة حقيقية للساعة الحالية", "Record Real Reading Now"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HeatmapLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            fontSize = 10.sp,
            color = LocalTelemetryColors.current.mutedText
        )
    }
}

private fun batteryTempColor(tempC: Float?, empty: Color): Color {
    if (tempC == null) return empty
    return when {
        tempC < 24f -> Color(0xFF38BDF8)
        tempC < 34f -> Color(0xFF22C55E)
        tempC < 40f -> Color(0xFFF59E0B)
        else -> Color(0xFFEF4444)
    }
}

private fun cpuTempColor(tempC: Float?, empty: Color): Color {
    if (tempC == null) return empty
    return when {
        tempC < 40f -> Color(0xFF38BDF8)
        tempC < 56f -> Color(0xFF22C55E)
        tempC < 70f -> Color(0xFFF59E0B)
        else -> Color(0xFFEF4444)
    }
}

private fun healthScoreColor(pct: Int?, hasData: Boolean, empty: Color): Color {
    if (!hasData || pct == null) return empty
    return when {
        pct >= 85 -> Color(0xFF22C55E)
        pct >= 65 -> Color(0xFF84CC16)
        pct >= 45 -> Color(0xFFF59E0B)
        else -> Color(0xFFEF4444)
    }
}

private fun voltageStabilityColor(voltageMv: Int?, hasData: Boolean, empty: Color): Color {
    if (!hasData || voltageMv == null || voltageMv <= 0) return empty
    return when {
        voltageMv in 3700..4380 -> Color(0xFF22C55E)
        voltageMv in 3500..4480 -> Color(0xFF38BDF8)
        voltageMv in 3300..3500 -> Color(0xFFF59E0B)
        else -> Color(0xFFEF4444)
    }
}
