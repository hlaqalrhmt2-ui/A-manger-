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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CpuBoostProfile
import com.example.data.CpuSpeedBoostState
import com.example.data.TelemetrySnapshot
import com.example.ui.formatClockMhz
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.MonoMetricSmall

@Composable
fun CpuSpeedBoosterCard(
    telemetry: TelemetrySnapshot,
    boostState: CpuSpeedBoostState,
    onSelectProfile: (CpuBoostProfile) -> Unit,
    onBoostNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current
    val accent = when (boostState.profile) {
        CpuBoostProfile.ULTRA_TURBO -> tc.dangerAccent
        CpuBoostProfile.HIGH_SPEED -> tc.ramAccent
        CpuBoostProfile.BALANCED -> tc.cpuAccent
    }
    val hasClocks = telemetry.hasRealCpuClocks && (telemetry.cpuPeakCurrentMhz > 0 || telemetry.cpuAvgClockMhz > 0 || telemetry.cpuMaxPossibleMhz > 0)
    val liveMhz = if (hasClocks) (telemetry.cpuPeakCurrentMhz.takeIf { it > 0 } ?: telemetry.cpuAvgClockMhz) else 0

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (boostState.isBoostActive) 1.4.dp else 1.dp,
            color = if (boostState.isBoostActive) accent else tc.cardBorder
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
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = "مسرّع سرعة المعالج",
                            tint = accent
                        )
                    }
                    Column {
                        Text(
                            text = "أدوات رفع سرعة المعالج",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (telemetry.rootSnapshot.isRootGranted) {
                                "رفع التردد وتثبيت الحاكم (Root) + تحرير الأنوية"
                            } else {
                                "تقليص منافسة الخلفية وتوجيه أولوية المعالج للأمام"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accent.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = if (liveMhz > 0) formatClockMhz(liveMhz) else boostState.profile.badge,
                        style = MonoMetricSmall,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Live Clock Speed Readout Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ClockStatTile(
                    label = "السرعة الحالية",
                    value = if (liveMhz > 0) formatClockMhz(liveMhz) else "مقفل",
                    accent = if (liveMhz > 0) tc.cpuAccent else tc.mutedText,
                    modifier = Modifier.weight(1f)
                )
                ClockStatTile(
                    label = "التردد الأقصى",
                    value = if (telemetry.cpuMaxPossibleMhz > 0) formatClockMhz(telemetry.cpuMaxPossibleMhz) else "مقفل",
                    accent = if (telemetry.cpuMaxPossibleMhz > 0) tc.ramAccent else tc.mutedText,
                    modifier = Modifier.weight(1f)
                )
                ClockStatTile(
                    label = "حاكم المعالج",
                    value = telemetry.cpuGovernorLabel.ifBlank { "مقفل" },
                    accent = if (telemetry.cpuGovernorLabel.isNotBlank()) accent else tc.mutedText,
                    modifier = Modifier.weight(1f)
                )
            }

            // Boost Mode Chips
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "اختر مستوى سرعة المعالج:",
                    style = MaterialTheme.typography.labelMedium,
                    color = tc.mutedText
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CpuBoostProfile.entries.forEach { profile ->
                        FilterChip(
                            selected = boostState.profile == profile,
                            onClick = { onSelectProfile(profile) },
                            label = { Text(profile.title, maxLines = 1) },
                            modifier = Modifier.testTag("cpu_boost_chip_${profile.name.lowercase()}")
                        )
                    }
                }
                Text(
                    text = boostState.profile.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = tc.mutedText
                )
            }

            boostState.lastBoostSummary?.let { msg ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = accent.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = accent,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onBoostNow,
                    enabled = !boostState.isApplying,
                    modifier = Modifier
                        .weight(1.3f)
                        .height(50.dp)
                        .testTag("cpu_boost_speed_now_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    if (boostState.isApplying) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("جاري التسريع...", maxLines = 1)
                    } else {
                        Icon(Icons.Rounded.RocketLaunch, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("رفع سرعة المعالج الآن", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                if (boostState.isBoostActive) {
                    OutlinedButton(
                        onClick = { onSelectProfile(CpuBoostProfile.BALANCED) },
                        enabled = !boostState.isApplying,
                        modifier = Modifier
                            .weight(0.9f)
                            .height(50.dp)
                            .testTag("cpu_boost_restore_button")
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("التوازن", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun ClockStatTile(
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
