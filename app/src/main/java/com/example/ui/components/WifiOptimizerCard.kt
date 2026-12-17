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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VpnKey
import com.example.data.DnsShieldMode
import com.example.data.DnsShieldState
import com.example.data.WifiDnsPreset
import com.example.data.WifiHealthState
import com.example.data.WifiIssueSeverity
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.MonoMetricSmall

@Composable
fun WifiOptimizerCard(
    wifiState: WifiHealthState,
    isRootGranted: Boolean,
    dnsShieldState: DnsShieldState = DnsShieldState(),
    onRunDiagnostics: () -> Unit,
    onFixAndBoostWifi: () -> Unit,
    onResetWifiChannels: () -> Unit,
    onToggleLowLatencyLock: (Boolean) -> Unit,
    onSelectDnsPreset: (WifiDnsPreset) -> Unit,
    onToggleLocalDnsVpn: () -> Unit = {},
    onConnectFastestDnsAuto: () -> Unit = {},
    onOpenWifiPanel: () -> Unit,
    onOpenPrivateDnsSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current
    val healthColor = when {
        !wifiState.isWifiConnected -> tc.dangerAccent
        wifiState.wifiHealthScore >= 80 -> tc.ramAccent
        wifiState.wifiHealthScore >= 55 -> tc.batteryAccent
        else -> tc.dangerAccent
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (wifiState.lowLatencyLockActive) 1.4.dp else 1.dp,
            color = if (wifiState.lowLatencyLockActive) tc.cpuAccent else tc.cardBorder
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(healthColor.copy(alpha = 0.11f), Color.Transparent)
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
                            .background(healthColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Wifi,
                            contentDescription = "معالج ومسرّع الواي فاي",
                            tint = healthColor
                        )
                    }
                    Column {
                        Text(
                            text = "معالج ومسرّع الواي فاي",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (wifiState.isWifiConnected) {
                                val chText = if (wifiState.channelNumber > 0) " • قناة ${wifiState.channelNumber}" else ""
                                "${wifiState.wifiStandardLabel} • ${wifiState.bandLabel}$chText • ${wifiState.linkSpeedMbps} Mbps"
                            } else {
                                "الواي فاي غير متصل حالياً"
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
                    color = healthColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "${wifiState.wifiHealthScore}/100",
                        style = MonoMetricMedium,
                        color = healthColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // 4 Live Telemetry Tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WifiMetricTile(
                    label = "قوة الإشارة",
                    value = if (wifiState.isWifiConnected) {
                        "${wifiState.signalPercent}% (${wifiState.signalRssiDbm} dBm)"
                    } else "غير متصل",
                    accent = if (wifiState.signalPercent >= 55) tc.ramAccent else tc.batteryAccent,
                    modifier = Modifier.weight(1f)
                )
                WifiMetricTile(
                    label = "زمن الاستجابة (Ping)",
                    value = wifiState.pingMs?.let { "$it ms" } ?: "اضغط فحص",
                    accent = when {
                        wifiState.pingMs == null -> tc.mutedText
                        wifiState.pingMs < 70 -> tc.ramAccent
                        wifiState.pingMs < 120 -> tc.batteryAccent
                        else -> tc.dangerAccent
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WifiMetricTile(
                    label = "التذبذب والفقد",
                    value = if (wifiState.jitterMs != null) {
                        "${wifiState.jitterMs}ms • فقد ${wifiState.packetLossPercent}%"
                    } else "—",
                    accent = if (wifiState.packetLossPercent > 0) tc.dangerAccent else tc.cpuAccent,
                    modifier = Modifier.weight(1f)
                )
                WifiMetricTile(
                    label = "استجابة DNS",
                    value = wifiState.dnsLookupMs?.let { "$it ms" } ?: "—",
                    accent = if ((wifiState.dnsLookupMs ?: 0) > 80) tc.batteryAccent else tc.ramAccent,
                    modifier = Modifier.weight(1f)
                )
            }

            // Low-Latency Wi-Fi Lock Switch
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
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
                            tint = if (wifiState.lowLatencyLockActive) tc.cpuAccent else tc.mutedText,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "قفل زمن الاستجابة المنخفض (Low-Latency)",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "يمنع وضع خمول الواي فاي ويقلل اللاج في الألعاب والبث",
                                style = MaterialTheme.typography.bodySmall,
                                color = tc.mutedText
                            )
                        }
                    }
                    Switch(
                        checked = wifiState.lowLatencyLockActive,
                        onCheckedChange = onToggleLowLatencyLock,
                        modifier = Modifier.testTag("wifi_low_latency_switch")
                    )
                }
            }

            // Active DNS VPN Accelerator + System Private DNS
            val dnsActive = dnsShieldState.activeMode != DnsShieldMode.OFF
            val dnsAccent = if (dnsShieldState.isVpnActive) tc.ramAccent else if (dnsActive) tc.cpuAccent else tc.mutedText
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                border = if (dnsShieldState.isVpnActive) BorderStroke(1.dp, tc.ramAccent.copy(alpha = 0.55f)) else null,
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
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (dnsShieldState.isVpnActive) Icons.Rounded.VpnKey else Icons.Rounded.Dns,
                                contentDescription = null,
                                tint = if (dnsActive) dnsAccent else tc.cpuAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text("مسرّع DNS والألعاب (VPN محلي بدون روت)", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = when (dnsShieldState.activeMode) {
                                        DnsShieldMode.HYBRID_VPN_AND_PRIVATE ->
                                            "نشط (VPN + Private DNS) • ${dnsShieldState.resolvedQueriesCount} استعلام"
                                        DnsShieldMode.LOCAL_VPN ->
                                            "VPN محلي نشط (${dnsShieldState.activeDnsIp}) • ${dnsShieldState.resolvedQueriesCount} استعلام"
                                        DnsShieldMode.PRIVILEGED_PRIVATE_DNS ->
                                            "Private DNS نشط (${wifiState.privateDnsHost})"
                                        DnsShieldMode.OFF ->
                                            "اختر أسرع DNS للألعاب وشغّل مسرّع الـ VPN المحلي فوراً"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = dnsAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = dnsAccent.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = dnsShieldState.activeDnsIp,
                                style = MonoMetricSmall,
                                color = if (dnsActive) dnsAccent else tc.cpuAccent,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WifiDnsPreset.entries.forEach { preset ->
                            val benchmark = wifiState.dnsBenchmarks.firstOrNull { it.preset == preset }
                            val selected = wifiState.selectedDnsPreset == preset
                            val chipLabel = buildString {
                                append(preset.badge)
                                benchmark?.latencyMs?.let { append(" (${it}ms)") }
                                if (benchmark?.isFastest == true) append(" ★")
                            }
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectDnsPreset(preset) },
                                label = { Text(chipLabel, maxLines = 1) },
                                modifier = Modifier.testTag("wifi_dns_chip_${preset.name.lowercase()}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onToggleLocalDnsVpn,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (dnsShieldState.isVpnActive) tc.dangerAccent else tc.ramAccent,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1.1f)
                                .height(48.dp)
                                .testTag("wifi_dns_vpn_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (dnsShieldState.isVpnActive) Icons.Rounded.Shield else Icons.Rounded.VpnKey,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (dnsShieldState.isVpnActive) "إيقاف DNS VPN" else "تفعيل DNS VPN",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = onConnectFastestDnsAuto,
                            enabled = !wifiState.isDiagnosing,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("wifi_dns_auto_fastest_button")
                        ) {
                            Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp), tint = tc.cpuAccent)
                            Spacer(Modifier.width(4.dp))
                            Text("أسرع DNS تلقائياً", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenPrivateDnsSettings,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("wifi_private_dns_button")
                        ) {
                            Icon(Icons.Rounded.Dns, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isRootGranted) "تطبيق DNS بالروت" else "Private DNS بالنظام",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenWifiPanel,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("wifi_system_panel_button")
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("لوحة الواي فاي", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            // Detected Issues & Diagnostics
            if (wifiState.issues.isNotEmpty()) {
                HorizontalDivider(color = tc.cardBorder)
                Text("تشخيص حالة الشبكة والمشاكل", style = MaterialTheme.typography.titleSmall)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    wifiState.issues.forEach { issue ->
                        val issueColor = when (issue.severity) {
                            WifiIssueSeverity.OK -> tc.ramAccent
                            WifiIssueSeverity.WARNING -> tc.batteryAccent
                            WifiIssueSeverity.CRITICAL -> tc.dangerAccent
                        }
                        val issueIcon = when (issue.severity) {
                            WifiIssueSeverity.OK -> Icons.Rounded.CheckCircle
                            WifiIssueSeverity.WARNING -> Icons.Rounded.Warning
                            WifiIssueSeverity.CRITICAL -> Icons.Rounded.Error
                        }
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = issueColor.copy(alpha = 0.09f),
                            border = BorderStroke(1.dp, issueColor.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = issueIcon,
                                    contentDescription = null,
                                    tint = issueColor,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = issue.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = issueColor
                                    )
                                    Text(
                                        text = issue.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tc.mutedText
                                    )
                                }
                            }
                        }
                    }
                }
            }

            wifiState.lastFixSummary?.let { summary ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = tc.ramAccent.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, tc.ramAccent.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.ramAccent,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            wifiState.lastChannelResetSummary?.let { resetSummary ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = tc.storageAccent.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, tc.storageAccent.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = resetSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.storageAccent,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onRunDiagnostics,
                    enabled = !wifiState.isDiagnosing && !wifiState.isBoostingWifi && !wifiState.isResettingChannels,
                    modifier = Modifier
                        .weight(0.9f)
                        .height(50.dp)
                        .testTag("wifi_diagnose_button")
                ) {
                    if (wifiState.isDiagnosing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("فحص عميق", maxLines = 1)
                    }
                }

                Button(
                    onClick = onFixAndBoostWifi,
                    enabled = !wifiState.isBoostingWifi && !wifiState.isResettingChannels,
                    modifier = Modifier
                        .weight(1.3f)
                        .height(50.dp)
                        .testTag("wifi_fix_boost_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tc.cpuAccent,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    )
                ) {
                    if (wifiState.isBoostingWifi) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onSecondary
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("جاري الإصلاح...", maxLines = 1)
                    } else {
                        Icon(Icons.Rounded.RocketLaunch, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("إصلاح وتسريع الواي فاي", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            OutlinedButton(
                onClick = onResetWifiChannels,
                enabled = !wifiState.isResettingChannels && !wifiState.isBoostingWifi,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("wifi_reset_channels_button")
            ) {
                if (wifiState.isResettingChannels) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("جاري إعادة ضبط القنوات وتفريغ الكاش...")
                } else {
                    Icon(Icons.Rounded.Router, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("إصلاح قنوات الواي فاي وتفريغ كاش الشبكة", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun WifiMetricTile(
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
                style = MonoMetricSmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
