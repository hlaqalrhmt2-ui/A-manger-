package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Thermal24hSummary
import com.example.ui.localization.appText
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricSmall
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun Thermal24hHistoryCard(
    summary: Thermal24hSummary,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current
    val samples = summary.samples
    val hasThrottling = summary.throttlingEventCount > 0 || summary.throttledPercent > 0
    val headerAccent = if (hasThrottling) tc.dangerAccent else tc.batteryAccent

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (hasThrottling) tc.dangerAccent.copy(alpha = 0.45f) else tc.cardBorder
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("thermal_24h_history_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(headerAccent.copy(alpha = 0.08f), Color.Transparent)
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
                            .background(headerAccent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = appText("سجل الحرارة خلال 24 ساعة", "24h Thermal History"),
                            tint = headerAccent
                        )
                    }
                    Column {
                        Text(
                            text = appText("سجل الحرارة والاختناق الحراري (24 ساعة)", "24-Hour Thermal & Throttling Breakdown"),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (samples.isNotEmpty()) {
                                val spanText = if (summary.spanHours >= 1f) {
                                    String.format(Locale.US, "%.1f", summary.spanHours) + appText(" ساعة", "h")
                                } else {
                                    "${samples.size} " + appText("قراءة مسجلة", "samples")
                                }
                                appText("رصد مستمر • $spanText • ${samples.size} نقطة", "Rolling log • $spanText • ${samples.size} pts")
                            } else {
                                appText("يتم تسجيل القراءات الحقيقية كل دقيقة تلقائياً", "Recording real thermal telemetry every minute")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.mutedText
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = (if (summary.throttlingEventCount > 0) tc.dangerAccent else tc.ramAccent).copy(alpha = 0.15f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = if (summary.throttlingEventCount > 0) tc.dangerAccent else tc.ramAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${summary.throttlingEventCount}",
                            style = MonoMetricSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (summary.throttlingEventCount > 0) tc.dangerAccent else tc.ramAccent
                        )
                    }
                }
            }

            // Dual-Line 24h Canvas Graph (Battery Temp + CPU Temp + Thermal Throttling Zone)
            if (samples.isEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(16.dp)) {
                        Text(
                            text = appText(
                                "لم يكتمل تسجيل نقطتين بعد — اترك التطبيق يعمل لبضع ثوانٍ ليظهر منحنى الـ 24 ساعة الفعلي.",
                                "Collecting initial thermal samples — the 24-hour temperature curve will populate momentarily."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.mutedText
                        )
                    }
                }
            } else {
                val batColor = tc.batteryAccent
                val cpuColor = tc.cpuAccent
                val dangerColor = tc.dangerAccent
                val gridColor = tc.gridLine
                val minScaleC = 20f
                val maxScaleC = maxOf(
                    55f,
                    (summary.peakBatteryTempC + 6f),
                    ((summary.peakCpuTempC ?: 0f) + 6f)
                ).coerceAtMost(95f)

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, tc.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(155.dp)
                            .testTag("thermal_24h_canvas")
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp, vertical = 12.dp)
                        ) {
                            val w = size.width
                            val h = size.height
                            if (w <= 2f || h <= 2f) return@Canvas

                            fun yForTemp(temp: Float): Float {
                                val norm = ((temp - minScaleC) / (maxScaleC - minScaleC)).coerceIn(0f, 1f)
                                return h - (norm * h)
                            }

                            // Horizontal reference grid lines
                            listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                                drawLine(
                                    color = gridColor,
                                    start = Offset(0f, h * frac),
                                    end = Offset(w, h * frac),
                                    strokeWidth = 1.dp.toPx()
                                )
                            }

                            // Throttling Threshold Dashed Line at 41°C Battery
                            val throttleY = yForTemp(41f)
                            drawLine(
                                color = dangerColor.copy(alpha = 0.75f),
                                start = Offset(0f, throttleY),
                                end = Offset(w, throttleY),
                                strokeWidth = 1.4.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                            )

                            // Shade throttling zones behind the curve
                            val count = samples.size
                            val stepX = if (count > 1) w / (count - 1).toFloat() else w
                            samples.forEachIndexed { idx, s ->
                                if (s.isThrottled || s.batteryTempC >= 41f) {
                                    val xCenter = if (count == 1) w * 0.5f else idx * stepX
                                    val sliceW = (stepX * 1.1f).coerceAtLeast(4.dp.toPx())
                                    drawRect(
                                        color = dangerColor.copy(alpha = 0.16f),
                                        topLeft = Offset((xCenter - sliceW / 2f).coerceAtLeast(0f), 0f),
                                        size = Size(sliceW.coerceAtMost(w), h)
                                    )
                                }
                            }

                            // Battery curve + subtle gradient fill
                            val batPath = Path()
                            val batFillPath = Path()
                            samples.forEachIndexed { idx, s ->
                                val x = if (count == 1) w * 0.5f else idx * stepX
                                val y = yForTemp(s.batteryTempC)
                                if (idx == 0) {
                                    batPath.moveTo(x, y)
                                    batFillPath.moveTo(x, h)
                                    batFillPath.lineTo(x, y)
                                } else {
                                    val prevX = (idx - 1) * stepX
                                    val prevY = yForTemp(samples[idx - 1].batteryTempC)
                                    val midX = (prevX + x) / 2f
                                    batPath.cubicTo(midX, prevY, midX, y, x, y)
                                    batFillPath.cubicTo(midX, prevY, midX, y, x, y)
                                }
                                if (idx == count - 1) {
                                    batFillPath.lineTo(x, h)
                                    batFillPath.close()
                                }
                            }

                            if (count == 1) {
                                drawCircle(
                                    color = batColor,
                                    radius = 5.dp.toPx(),
                                    center = Offset(w * 0.5f, yForTemp(samples.first().batteryTempC))
                                )
                            } else {
                                drawPath(
                                    path = batFillPath,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(batColor.copy(alpha = 0.28f), Color.Transparent)
                                    )
                                )
                                drawPath(
                                    path = batPath,
                                    color = batColor,
                                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }

                            // Optional CPU temp curve (only when real CPU thermal sensors exist)
                            val cpuPoints = samples.mapIndexedNotNull { idx, s ->
                                s.cpuTempC?.let { idx to it }
                            }
                            if (cpuPoints.size >= 2) {
                                val cpuPath = Path()
                                cpuPoints.forEachIndexed { pIdx, (sampleIdx, tempVal) ->
                                    val x = sampleIdx * stepX
                                    val y = yForTemp(tempVal)
                                    if (pIdx == 0) {
                                        cpuPath.moveTo(x, y)
                                    } else {
                                        val prevPair = cpuPoints[pIdx - 1]
                                        val prevX = prevPair.first * stepX
                                        val prevY = yForTemp(prevPair.second)
                                        val midX = (prevX + x) / 2f
                                        cpuPath.cubicTo(midX, prevY, midX, y, x, y)
                                    }
                                }
                                drawPath(
                                    path = cpuPath,
                                    color = cpuColor,
                                    style = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }
                    }

                    // Time range + Legend row
                    val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
                    val startTimeLabel = fmt.format(Date(samples.first().timestampMs))
                    val endTimeLabel = fmt.format(Date(samples.last().timestampMs))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(startTimeLabel, style = MonoMetricSmall, color = tc.mutedText)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LegendDot(color = tc.batteryAccent, label = appText("البطارية", "Bat"))
                            if (summary.peakCpuTempC != null) {
                                LegendDot(color = tc.cpuAccent, label = "CPU")
                            }
                            LegendDot(color = tc.dangerAccent, label = appText("اختناق ≥41°C", "Throttle"))
                        }
                        Text(endTimeLabel, style = MonoMetricSmall, color = tc.mutedText)
                    }
                }
            }

            // Peak / Average / Minimum / Throttling Events Metrics Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThermalStatBadge(
                    label = appText("الذروة", "Peak"),
                    value = if (samples.isNotEmpty()) "${summary.peakBatteryTempC.roundToInt()}°C" else "—",
                    accent = if (summary.peakBatteryTempC >= 41f) tc.dangerAccent else tc.batteryAccent,
                    modifier = Modifier.weight(1f)
                )
                ThermalStatBadge(
                    label = appText("المتوسط", "Avg"),
                    value = if (samples.isNotEmpty()) "${String.format(Locale.US, "%.1f", summary.avgBatteryTempC)}°C" else "—",
                    accent = tc.cpuAccent,
                    modifier = Modifier.weight(1f)
                )
                ThermalStatBadge(
                    label = appText("الأدنى", "Min"),
                    value = if (samples.isNotEmpty()) "${summary.minBatteryTempC.roundToInt()}°C" else "—",
                    accent = tc.ramAccent,
                    modifier = Modifier.weight(1f)
                )
                ThermalStatBadge(
                    label = appText("نوبات الاختناق", "Throttles"),
                    value = "${summary.throttlingEventCount}x",
                    accent = if (summary.throttlingEventCount > 0) tc.dangerAccent else tc.ramAccent,
                    modifier = Modifier.weight(1f)
                )
            }

            // Segmented Time-In-Zone Distribution Bar (Normal / Warm / Throttled %)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = appText(
                        "توزيع المناطق الحرارية (مستقر ${summary.normalPercent}% • دافئ ${summary.warmPercent}% • اختناق ${summary.throttledPercent}%)",
                        "Thermal Zones (Normal ${summary.normalPercent}% • Warm ${summary.warmPercent}% • Throttled ${summary.throttledPercent}%)"
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = tc.mutedText
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(tc.gridLine)
                ) {
                    if (summary.normalPercent > 0) {
                        Box(
                            modifier = Modifier
                                .weight(summary.normalPercent.toFloat())
                                .fillMaxSize()
                                .background(tc.ramAccent)
                        )
                    }
                    if (summary.warmPercent > 0) {
                        Box(
                            modifier = Modifier
                                .weight(summary.warmPercent.toFloat())
                                .fillMaxSize()
                                .background(tc.batteryAccent)
                        )
                    }
                    if (summary.throttledPercent > 0) {
                        Box(
                            modifier = Modifier
                                .weight(summary.throttledPercent.toFloat())
                                .fillMaxSize()
                                .background(tc.dangerAccent)
                        )
                    }
                }
            }

            if (summary.peakCpuTempC != null && summary.avgCpuTempC != null) {
                Text(
                    text = appText(
                        "سجل حساس المعالج الحقيقي (CPU): الذروة ${summary.peakCpuTempC.roundToInt()}°C • المتوسط ${String.format(Locale.US, "%.1f", summary.avgCpuTempC)}°C",
                        "Real CPU Sensor History: Peak ${summary.peakCpuTempC.roundToInt()}°C • Avg ${String.format(Locale.US, "%.1f", summary.avgCpuTempC)}°C"
                    ),
                    style = MonoMetricSmall,
                    color = tc.cpuAccent
                )
            }

            OutlinedButton(
                onClick = onClearHistory,
                enabled = samples.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("thermal_24h_clear_button")
            ) {
                Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(appText("مسح سجل الـ 24 ساعة", "Clear 24h Thermal History"))
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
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
            style = MaterialTheme.typography.labelSmall,
            color = LocalTelemetryColors.current.mutedText
        )
    }
}

@Composable
private fun ThermalStatBadge(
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
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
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
                style = MonoMetricSmall,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1
            )
        }
    }
}
