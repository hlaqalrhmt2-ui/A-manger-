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
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.NetworkPing
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SpeedTestPhase
import com.example.data.SpeedTestState
import com.example.data.WifiHealthState
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricLarge
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.MonoMetricSmall
import kotlin.math.roundToInt

@Composable
fun WifiSpeedTestCard(
    speedState: SpeedTestState,
    wifiState: WifiHealthState,
    onRunSpeedTest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current
    val accent = when (speedState.phase) {
        SpeedTestPhase.DOWNLOAD -> tc.ramAccent
        SpeedTestPhase.UPLOAD -> tc.cpuAccent
        SpeedTestPhase.ERROR -> tc.dangerAccent
        else -> tc.cpuAccent
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (speedState.isRunning) 1.4.dp else 1.dp,
            color = if (speedState.isRunning) accent else tc.cardBorder
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(accent.copy(alpha = 0.11f), Color.Transparent)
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
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Speed,
                            contentDescription = "قياس سرعة الإنترنت الفعلي",
                            tint = accent
                        )
                    }
                    Column {
                        Text(
                            text = "قياس سرعة الإنترنت الفعلي",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "${speedState.phase.label} • ${speedState.serverLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (speedState.isRunning || speedState.phase == SpeedTestPhase.COMPLETED) {
                    Text(
                        text = "${String.format("%.1f", speedState.currentLiveMbps)} Mbps",
                        style = MonoMetricMedium,
                        color = accent
                    )
                }
            }

            if (speedState.isRunning) {
                LinearProgressIndicator(
                    progress = { speedState.progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(6.dp)),
                    color = accent,
                    trackColor = tc.gridLine
                )
            }

            // 3 Primary KPI Readouts (Ping / Download / Upload)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SpeedKpiBox(
                    title = "Ping",
                    value = speedState.pingMs?.let { "$it ms" } ?: "—",
                    sub = speedState.jitterMs?.let { "Jitter ${it}ms" } ?: "استجابة",
                    icon = Icons.Rounded.NetworkPing,
                    accent = tc.batteryAccent,
                    modifier = Modifier.weight(1f)
                )
                SpeedKpiBox(
                    title = "التنزيل",
                    value = if (speedState.downloadMbps > 0f) String.format("%.1f", speedState.downloadMbps) else "—",
                    sub = "Mbps (ذروة ${String.format("%.1f", speedState.peakDownloadMbps)})",
                    icon = Icons.Rounded.ArrowDownward,
                    accent = tc.ramAccent,
                    modifier = Modifier.weight(1f)
                )
                SpeedKpiBox(
                    title = "الرفع",
                    value = if (speedState.uploadMbps > 0f) String.format("%.1f", speedState.uploadMbps) else "—",
                    sub = "Mbps (ذروة ${String.format("%.1f", speedState.peakUploadMbps)})",
                    icon = Icons.Rounded.ArrowUpward,
                    accent = tc.cpuAccent,
                    modifier = Modifier.weight(1f)
                )
            }

            // Detailed Charts: Download & Upload Curves + Signal Stability
            val dlPoints = if (speedState.downloadHistoryMbps.size >= 2) {
                speedState.downloadHistoryMbps
            } else {
                listOf(0f, 0f)
            }
            val dlMax = (dlPoints.maxOrNull() ?: 20f).coerceAtLeast(10f) * 1.15f

            Text(
                text = "منحنى سرعة التنزيل (Download Mbps)",
                style = MaterialTheme.typography.labelMedium,
                color = tc.ramAccent
            )
            PerformanceChartPanel(
                points = dlPoints,
                accentColor = tc.ramAccent,
                maxValue = dlMax,
                maxLabel = "${dlMax.roundToInt()}M",
                midLabel = "${(dlMax / 2f).roundToInt()}M",
                minLabel = "0M",
                formatStat = { "${String.format("%.1f", it)} Mbps" },
                chartHeight = 104.dp
            )

            val ulPoints = if (speedState.uploadHistoryMbps.size >= 2) {
                speedState.uploadHistoryMbps
            } else {
                listOf(0f, 0f)
            }
            val ulMax = (ulPoints.maxOrNull() ?: 10f).coerceAtLeast(5f) * 1.15f

            Text(
                text = "منحنى سرعة الرفع (Upload Mbps)",
                style = MaterialTheme.typography.labelMedium,
                color = tc.cpuAccent
            )
            PerformanceChartPanel(
                points = ulPoints,
                accentColor = tc.cpuAccent,
                maxValue = ulMax,
                maxLabel = "${ulMax.roundToInt()}M",
                midLabel = "${(ulMax / 2f).roundToInt()}M",
                minLabel = "0M",
                formatStat = { "${String.format("%.1f", it)} Mbps" },
                chartHeight = 96.dp
            )

            // Live Signal / Ping Stability Chart
            val pingPoints = speedState.pingHistoryMs
            if (pingPoints.size >= 2) {
                val pMax = (pingPoints.maxOrNull() ?: 100f).coerceAtLeast(50f) * 1.2f
                Text(
                    text = "استقرار زمن الاستجابة (Ping ms)",
                    style = MaterialTheme.typography.labelMedium,
                    color = tc.batteryAccent
                )
                PerformanceChartPanel(
                    points = pingPoints,
                    accentColor = tc.batteryAccent,
                    maxValue = pMax,
                    maxLabel = "${pMax.roundToInt()}ms",
                    midLabel = "${(pMax / 2f).roundToInt()}ms",
                    minLabel = "0ms",
                    formatStat = { "${it.roundToInt()} ms" },
                    chartHeight = 86.dp
                )
            } else {
                Text(
                    text = "ثبات إشارة الواي فاي اللحظية (%)",
                    style = MaterialTheme.typography.labelMedium,
                    color = tc.storageAccent
                )
                PerformanceChartPanel(
                    points = wifiState.signalHistory,
                    accentColor = tc.storageAccent,
                    maxValue = 100f,
                    maxLabel = "100%",
                    midLabel = "50%",
                    minLabel = "0%",
                    formatStat = { "${it.roundToInt()}%" },
                    chartHeight = 86.dp
                )
            }

            speedState.errorMessage?.let { err ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = tc.dangerAccent.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, tc.dangerAccent.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.dangerAccent,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Button(
                onClick = onRunSpeedTest,
                enabled = !speedState.isRunning,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("wifi_speed_test_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                if (speedState.isRunning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(speedState.phase.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                } else {
                    Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("بدء قياس سرعة الإنترنت (Ping & Speed Test)", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SpeedKpiBox(
    title: String,
    value: String,
    sub: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                Text(title, style = MaterialTheme.typography.labelSmall, color = tc.mutedText)
            }
            Text(
                text = value,
                style = MonoMetricLarge,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = tc.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
