package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.ScreenLockPortrait
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import com.example.ui.localization.appText
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AntiLagConfig
import com.example.data.AntiLagMode
import com.example.data.CpuBoostProfile
import com.example.data.GameModeConfig
import com.example.data.GameModeProfile
import com.example.data.ManagedAppInfo
import com.example.data.ThermalAlertConfig
import com.example.data.ThermalPreset
import com.example.data.WifiDnsPreset
import com.example.ui.components.AntiLagBoosterCard
import com.example.ui.components.AppIconImage
import com.example.ui.components.ChargerGuardCard
import com.example.ui.components.CpuSpeedBoosterCard
import com.example.ui.components.ThermalMonitorCard
import com.example.ui.components.WifiOptimizerCard
import com.example.ui.components.WifiSpeedTestCard
import com.example.ui.formatBytes
import com.example.ui.formatPercent
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricSmall
import com.example.viewmodel.SystemPulseUiState

@Composable
fun ToolsScreen(
    uiState: SystemPulseUiState,
    onToggleProtected: (String) -> Unit,
    onToggleRestricted: (String) -> Unit,
    onOpenBatterySettings: () -> Unit,
    onRunBenchmark: () -> Unit,
    onRunThermalCooler: () -> Unit,
    onRunWifiDiagnostics: () -> Unit,
    onFixAndBoostWifi: () -> Unit,
    onResetWifiChannels: () -> Unit,
    onRunSpeedTest: () -> Unit,
    onToggleWifiLowLatency: (Boolean) -> Unit,
    onSelectWifiDns: (WifiDnsPreset) -> Unit,
    onToggleLocalDnsVpn: () -> Unit = {},
    onConnectFastestDnsAuto: () -> Unit = {},
    onOpenWifiPanel: () -> Unit,
    onOpenPrivateDnsSettings: () -> Unit,
    onRunResidualDischarge: () -> Unit,
    onToggleChargeBooster: (Boolean) -> Unit,
    onSelectCpuBoostProfile: (CpuBoostProfile) -> Unit,
    onBoostCpuSpeedNow: () -> Unit,
    onOpenUpdateDialog: () -> Unit = {},
    onToggleFastAnimations: () -> Unit = {},
    onRunSmartBoost: () -> Unit = {},
    onRunDiskBenchmark: () -> Unit = {},
    onSelectSystemRefreshRate: (Int) -> Unit = {},
    onSelectAnimationScale: (Float) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedSection by remember { mutableIntStateOf(0) } // 0 = Background, 1 = Advanced, 2 = Wi-Fi, 3 = Charger

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "أدوات النظام والتحكم",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedSection == 0,
                    onClick = { selectedSection = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 4),
                    modifier = Modifier.testTag("tools_tab_background")
                ) {
                    Text("الخلفية", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                SegmentedButton(
                    selected = selectedSection == 1,
                    onClick = { selectedSection = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 4),
                    modifier = Modifier.testTag("tools_tab_advanced")
                ) {
                    Text("ذكية", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                SegmentedButton(
                    selected = selectedSection == 2,
                    onClick = { selectedSection = 2 },
                    shape = SegmentedButtonDefaults.itemShape(index = 2, count = 4),
                    modifier = Modifier.testTag("tools_tab_wifi")
                ) {
                    Text("الواي فاي", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                SegmentedButton(
                    selected = selectedSection == 3,
                    onClick = { selectedSection = 3 },
                    shape = SegmentedButtonDefaults.itemShape(index = 3, count = 4),
                    modifier = Modifier.testTag("tools_tab_charger")
                ) {
                    Text("الشحن", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        when (selectedSection) {
            0 -> BackgroundAppsSection(
                apps = uiState.apps,
                onToggleProtected = onToggleProtected,
                onToggleRestricted = onToggleRestricted,
                onOpenBatterySettings = onOpenBatterySettings
            )
            1 -> AdvancedToolboxSection(
                uiState = uiState,
                onRunBenchmark = onRunBenchmark,
                onRunThermalCooler = onRunThermalCooler,
                onSelectCpuBoostProfile = onSelectCpuBoostProfile,
                onBoostCpuSpeedNow = onBoostCpuSpeedNow,
                onOpenUpdateDialog = onOpenUpdateDialog,
                onToggleFastAnimations = onToggleFastAnimations,
                onRunSmartBoost = onRunSmartBoost,
                onRunDiskBenchmark = onRunDiskBenchmark,
                onSelectSystemRefreshRate = onSelectSystemRefreshRate,
                onSelectAnimationScale = onSelectAnimationScale
            )
            2 -> WifiDoctorSection(
                uiState = uiState,
                onRunWifiDiagnostics = onRunWifiDiagnostics,
                onFixAndBoostWifi = onFixAndBoostWifi,
                onResetWifiChannels = onResetWifiChannels,
                onRunSpeedTest = onRunSpeedTest,
                onToggleWifiLowLatency = onToggleWifiLowLatency,
                onSelectWifiDns = onSelectWifiDns,
                onToggleLocalDnsVpn = onToggleLocalDnsVpn,
                onConnectFastestDnsAuto = onConnectFastestDnsAuto,
                onOpenWifiPanel = onOpenWifiPanel,
                onOpenPrivateDnsSettings = onOpenPrivateDnsSettings
            )
            else -> ChargerToolsSection(
                uiState = uiState,
                onRunResidualDischarge = onRunResidualDischarge,
                onToggleChargeBooster = onToggleChargeBooster
            )
        }
    }
}

@Composable
private fun WifiDoctorSection(
    uiState: SystemPulseUiState,
    onRunWifiDiagnostics: () -> Unit,
    onFixAndBoostWifi: () -> Unit,
    onResetWifiChannels: () -> Unit,
    onRunSpeedTest: () -> Unit,
    onToggleWifiLowLatency: (Boolean) -> Unit,
    onSelectWifiDns: (WifiDnsPreset) -> Unit,
    onToggleLocalDnsVpn: () -> Unit,
    onConnectFastestDnsAuto: () -> Unit,
    onOpenWifiPanel: () -> Unit,
    onOpenPrivateDnsSettings: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            WifiSpeedTestCard(
                speedState = uiState.speedTestState,
                wifiState = uiState.wifiState,
                onRunSpeedTest = onRunSpeedTest
            )
        }
        item {
            WifiOptimizerCard(
                wifiState = uiState.wifiState,
                isRootGranted = uiState.telemetry.rootSnapshot.isRootGranted,
                dnsShieldState = uiState.dnsShieldState,
                onRunDiagnostics = onRunWifiDiagnostics,
                onFixAndBoostWifi = onFixAndBoostWifi,
                onResetWifiChannels = onResetWifiChannels,
                onToggleLowLatencyLock = onToggleWifiLowLatency,
                onSelectDnsPreset = onSelectWifiDns,
                onToggleLocalDnsVpn = onToggleLocalDnsVpn,
                onConnectFastestDnsAuto = onConnectFastestDnsAuto,
                onOpenWifiPanel = onOpenWifiPanel,
                onOpenPrivateDnsSettings = onOpenPrivateDnsSettings
            )
        }
    }
}

@Composable
private fun ChargerToolsSection(
    uiState: SystemPulseUiState,
    onRunResidualDischarge: () -> Unit,
    onToggleChargeBooster: (Boolean) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ChargerGuardCard(
                chargerState = uiState.batteryChargerState,
                onRunResidualDischarge = onRunResidualDischarge,
                onToggleChargeBooster = onToggleChargeBooster
            )
        }
    }
}


@Composable
private fun BackgroundAppsSection(
    apps: List<ManagedAppInfo>,
    onToggleProtected: (String) -> Unit,
    onToggleRestricted: (String) -> Unit,
    onOpenBatterySettings: () -> Unit
) {
    val tc = LocalTelemetryColors.current
    val protectedCount = apps.count { it.isProtected }
    val restrictedCount = apps.count { it.isRestricted }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, tc.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "التحكم في تطبيقات الخلفية",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "ثبّت التطبيقات المهمة (مثل المحادثات والموسيقى) لحمايتها من الإيقاف، وقيّد التطبيقات المستنزفة ليتم تقليصها تلقائياً عند التحسين.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.mutedText
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "محمية: $protectedCount",
                            style = MonoMetricSmall,
                            color = tc.ramAccent
                        )
                        Text(
                            text = "مقيدة: $restrictedCount",
                            style = MonoMetricSmall,
                            color = tc.dangerAccent
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenBatterySettings,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.BatterySaver, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("إعدادات تحسين البطارية بالنظام")
                    }
                }
            }
        }

        items(apps, key = { it.packageName }) { app ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    when {
                        app.isProtected -> tc.ramAccent.copy(alpha = 0.6f)
                        app.isRestricted -> tc.dangerAccent.copy(alpha = 0.6f)
                        else -> tc.cardBorder
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AppIconImage(drawable = app.icon, contentDescription = app.appName, size = 40.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = app.appName,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                app.isProtected -> "محمي • سيبقى يعمل بالخلفية"
                                app.isRestricted -> "مقيد • يُوقف عند التحسين"
                                else -> "وضع افتراضي"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = when {
                                app.isProtected -> tc.ramAccent
                                app.isRestricted -> tc.dangerAccent
                                else -> tc.mutedText
                            }
                        )
                    }

                    IconButton(onClick = { onToggleProtected(app.packageName) }) {
                        Icon(
                            imageVector = if (app.isProtected) Icons.Rounded.Lock else Icons.Rounded.Shield,
                            contentDescription = "حماية بالخلفية",
                            tint = if (app.isProtected) tc.ramAccent else tc.mutedText
                        )
                    }
                    IconButton(onClick = { onToggleRestricted(app.packageName) }) {
                        Icon(
                            imageVector = Icons.Rounded.StopCircle,
                            contentDescription = "تقييد بالخلفية",
                            tint = if (app.isRestricted) tc.dangerAccent else tc.mutedText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdvancedToolboxSection(
    uiState: SystemPulseUiState,
    onRunBenchmark: () -> Unit,
    onRunThermalCooler: () -> Unit,
    onSelectCpuBoostProfile: (CpuBoostProfile) -> Unit,
    onBoostCpuSpeedNow: () -> Unit,
    onOpenUpdateDialog: () -> Unit = {},
    onToggleFastAnimations: () -> Unit = {},
    onRunSmartBoost: () -> Unit = {},
    onRunDiskBenchmark: () -> Unit = {},
    onSelectSystemRefreshRate: (Int) -> Unit = {},
    onSelectAnimationScale: (Float) -> Unit = {}
) {
    val tc = LocalTelemetryColors.current
    val t = uiState.telemetry
    val tempInt = t.batteryTempCelsius.toInt()
    val thermalColor = when {
        tempInt >= 41 -> tc.dangerAccent
        tempInt >= 37 -> tc.batteryAccent
        else -> tc.cpuAccent
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // App Updates Card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, tc.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(tc.ramAccent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                tint = tc.ramAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = appText("تحديث التطبيق والإصدارات", "App Updates & Releases"),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = appText("الإصدار v2.1 • فحص التحديثات وتنزيل APK", "Version v2.1 • Check updates & download APK"),
                                style = MaterialTheme.typography.bodySmall,
                                color = tc.mutedText
                            )
                        }
                    }
                    Button(
                        onClick = onOpenUpdateDialog,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("tools_check_update_button")
                    ) {
                        Text(appText("فحص", "Check"))
                    }
                }
            }
        }

        // Pro Power Tools Row (Mem Reduct RAM Purge + 0.5x Animation Booster)
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, tc.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onRunSmartBoost,
                        colors = ButtonDefaults.buttonColors(containerColor = tc.ramAccent),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("tools_mem_reduct_button")
                    ) {
                        Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(appText("تنظيف Mem Reduct", "Mem Reduct"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onToggleFastAnimations,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("tools_fast_anim_button")
                    ) {
                        Icon(Icons.Rounded.RocketLaunch, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (uiState.fastAnimationsActive) appText("سرعة 0.5x: نشط", "0.5x Speed ON") else appText("تسريع اللمس 0.5x", "0.5x Speed"),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 0. CPU Speed Booster Card
        item {
            CpuSpeedBoosterCard(
                telemetry = t,
                boostState = uiState.cpuBoostState,
                onSelectProfile = onSelectCpuBoostProfile,
                onBoostNow = onBoostCpuSpeedNow
            )
        }
        // 1. Thermal Cooler Card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, tc.cardBorder),
                modifier = Modifier.fillMaxWidth()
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
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.AcUnit, contentDescription = null, tint = thermalColor)
                            Column {
                                Text("مبرد المعالج والبطارية", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = when {
                                        tempInt >= 41 -> "حرارة مرتفعة • يُنصح بتقليص الخلفية"
                                        tempInt >= 37 -> "حرارة دافئة • يمكن تخفيف الحمل"
                                        else -> "درجة حرارة مثالية ومستقرة"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tc.mutedText
                                )
                            }
                        }
                        Text(
                            text = "${tempInt}°C",
                            style = MaterialTheme.typography.titleLarge,
                            color = thermalColor
                        )
                    }

                    Button(
                        onClick = onRunThermalCooler,
                        enabled = !uiState.isCooling,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("thermal_cooler_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = thermalColor.copy(alpha = 0.2f),
                            contentColor = thermalColor
                        )
                    ) {
                        if (uiState.isCooling) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = thermalColor
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("جاري تخفيف الحمل الحراري...")
                        } else {
                            Icon(Icons.Rounded.AcUnit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("تبريد ذكي وتخفيف استهلاك المعالج")
                        }
                    }
                }
            }
        }

        // 2. Real CPU Speed Benchmark Card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, tc.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Speed, contentDescription = null, tint = tc.ramAccent)
                        Column {
                            Text("اختبار قوة المعالج الفعلي (Benchmark)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "يقيس سرعة النواة الواحدة وتعدد الأنوية (${t.cpuCores} أنوية)",
                                style = MaterialTheme.typography.bodySmall,
                                color = tc.mutedText
                            )
                        }
                    }

                    uiState.benchmarkResult?.let { res ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("نواة واحدة: ${res.singleCoreScore}", style = MonoMetricSmall, color = tc.cpuAccent)
                                    Text("متعدد الأنوية: ${res.multiCoreScore}", style = MonoMetricSmall, color = tc.ramAccent)
                                    Text("${res.durationMs}ms", style = MonoMetricSmall, color = tc.mutedText)
                                }
                                Text(
                                    text = res.ratingLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tc.ramAccent
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onRunBenchmark,
                        enabled = !uiState.isBenchmarking,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("run_benchmark_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tc.cpuAccent,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        )
                    ) {
                        if (uiState.isBenchmarking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onSecondary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("جاري قياس سرعة المعالج...")
                        } else {
                            Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("بدء اختبار السرعة الآن")
                        }
                    }
                }
            }
        }

        // 2B. Real UFS / eMMC Storage Disk Speed Benchmark Card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, tc.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Storage, contentDescription = null, tint = tc.storageAccent)
                        Column {
                            Text(
                                text = appText("اختبار سرعة الذاكرة والتخزين (Disk Benchmark)", "Storage Disk Speed Benchmark"),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = appText(
                                    "قياس فعلي لسرعة القراءة والكتابة المتتابعة و IOPS العشوائي",
                                    "Measures real sequential read/write MB/s and random 4KB IOPS"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = tc.mutedText
                            )
                        }
                    }

                    uiState.diskBenchmarkResult?.let { disk ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = appText("قراءة: ${disk.sequentialReadMbps.toInt()} MB/s", "Read: ${disk.sequentialReadMbps.toInt()} MB/s"),
                                        style = MonoMetricSmall,
                                        color = tc.ramAccent
                                    )
                                    Text(
                                        text = appText("كتابة: ${disk.sequentialWriteMbps.toInt()} MB/s", "Write: ${disk.sequentialWriteMbps.toInt()} MB/s"),
                                        style = MonoMetricSmall,
                                        color = tc.storageAccent
                                    )
                                    Text(
                                        text = "${disk.randomReadIops} IOPS",
                                        style = MonoMetricSmall,
                                        color = tc.cpuAccent
                                    )
                                }
                                Text(
                                    text = "${appText(disk.ratingAr, disk.ratingEn)} • ${disk.durationMs}ms",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tc.ramAccent
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onRunDiskBenchmark,
                        enabled = !uiState.isDiskBenchmarking,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("disk_benchmark_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tc.storageAccent,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        if (uiState.isDiskBenchmarking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(appText("جاري قياس سرعة التخزين...", "Benchmarking Disk..."))
                        } else {
                            Icon(Icons.Rounded.Storage, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(appText("قياس سرعة القراءة والكتابة الآن", "Run Disk Benchmark"))
                        }
                    }
                }
            }
        }

        // 2C. Display Refresh Rate (Hz) & Animation Scale Studio
        item {
            val priv = uiState.privilegeStatus
            val hasDeepShell = priv.isRootGranted || (priv.isShizukuBinderAlive && priv.isShizukuPermissionGranted)
            val tuning = uiState.displayTuningState

            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, tc.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("display_hz_studio_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = tc.cpuAccent)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = appText("ستوديو التردد (Hz) وسرعة الحركات", "Display Hz & Animation Studio"),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (hasDeepShell) appText(
                                    "تحكم حقيقي عبر ${priv.activeTier.badge} في أقصى تردد ومقياس النظام",
                                    "Live system tuning via ${priv.activeTier.badge}"
                                ) else appText(
                                    "يتطلب Shizuku أو Root لتعديل تردد الشاشة ومقياس الحركات",
                                    "Requires Shizuku or Root to apply system Hz & animation scale"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = tc.mutedText
                            )
                        }
                    }

                    Text(
                        text = appText("معدل تحديث الشاشة (Hz)", "Display Refresh Rate (Hz)"),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = tuning.currentMaxHzLimit <= 0,
                            onClick = { onSelectSystemRefreshRate(0) },
                            label = { Text(appText("تلقائي", "Auto")) },
                            modifier = Modifier.testTag("hz_option_auto")
                        )
                        tuning.availableHzOptions.forEach { hz ->
                            FilterChip(
                                selected = tuning.currentMaxHzLimit == hz,
                                onClick = { onSelectSystemRefreshRate(hz) },
                                label = { Text("${hz}Hz") },
                                modifier = Modifier.testTag("hz_option_$hz")
                            )
                        }
                    }

                    Text(
                        text = appText("مقياس حركات النظام (Animation Scale)", "System Animation Scale"),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0f to "0x", 0.25f to "0.25x", 0.5f to "0.5x", 1.0f to "1.0x").forEach { (scale, label) ->
                            FilterChip(
                                selected = kotlin.math.abs(tuning.animationScale - scale) < 0.08f,
                                onClick = { onSelectAnimationScale(scale) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("anim_scale_$label")
                            )
                        }
                    }
                }
            }
        }

        // 3. Hardware & Sensors Diagnostics
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, tc.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Sensors, contentDescription = null, tint = tc.storageAccent)
                        Text("فحص العتاد والمستشعرات", style = MaterialTheme.typography.titleMedium)
                    }
                    uiState.hardwareDiagnostics.forEachIndexed { idx, item ->
                        if (idx > 0) HorizontalDivider(color = tc.cardBorder)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.bodyMedium)
                                Text(item.detail, style = MonoMetricSmall, color = tc.mutedText)
                            }
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = if (item.available) tc.ramAccent else tc.mutedText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // 4. Optimization Session Log
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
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
                        Icon(Icons.Rounded.History, contentDescription = null, tint = tc.ramAccent)
                        Text("سجل التحسينات الأخيرة", style = MaterialTheme.typography.titleMedium)
                    }
                    if (uiState.optimizationLogs.isEmpty()) {
                        Text(
                            text = "لم تُنفذ عمليات تحسين في هذه الجلسة بعد.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.mutedText
                        )
                    } else {
                        uiState.optimizationLogs.take(6).forEach { entry ->
                            HorizontalDivider(color = tc.cardBorder)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.title, style = MaterialTheme.typography.titleSmall)
                                    Text(entry.detail, style = MaterialTheme.typography.bodySmall, color = tc.mutedText)
                                }
                                if (entry.freedBytes > 0L) {
                                    Text(
                                        text = "+${formatBytes(entry.freedBytes)}",
                                        style = MonoMetricSmall,
                                        color = tc.ramAccent
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

