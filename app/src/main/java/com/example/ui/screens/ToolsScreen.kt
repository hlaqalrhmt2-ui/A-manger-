package com.example.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ui.localization.appText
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
import com.example.ui.components.SplitScreenStudioCard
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
    onApplyPrivateDnsPure: () -> Unit = {},
    onResetDnsToAuto: () -> Unit = {},
    onConnectFastestDnsAuto: () -> Unit = {},
    onOpenWifiPanel: () -> Unit,
    onRunResidualDischarge: () -> Unit,
    onToggleChargeBooster: (Boolean) -> Unit,
    onSelectCpuBoostProfile: (CpuBoostProfile) -> Unit,
    onBoostCpuSpeedNow: () -> Unit,
    onOpenUpdateDialog: () -> Unit = {},
    onToggleFastAnimations: () -> Unit = {},
    onRunSmartBoost: () -> Unit = {},
    onRunDiskBenchmark: () -> Unit = {},
    onRunStorageTrim: () -> Unit = {},
    onSelectSystemRefreshRate: (Int) -> Unit = {},
    onSelectAnimationScale: (Float) -> Unit = {},
    onLaunchDevOptionsSplitScreen: () -> Unit = {},
    onForceEnableSplitScreen: () -> Unit = {},
    onLaunchTwoAppsSplitScreen: (String, String) -> Unit = { _, _ -> },
    onOpenInAppMiniBrowser: () -> Unit = {},
    onRerunSetupWizard: () -> Unit = {},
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
                text = appText("أدوات النظام والتحكم", "System Tools & Control"),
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
                    Text(appText("الخلفية", "Background"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                SegmentedButton(
                    selected = selectedSection == 1,
                    onClick = { selectedSection = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 4),
                    modifier = Modifier.testTag("tools_tab_advanced")
                ) {
                    Text(appText("ذكية", "Smart"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                SegmentedButton(
                    selected = selectedSection == 2,
                    onClick = { selectedSection = 2 },
                    shape = SegmentedButtonDefaults.itemShape(index = 2, count = 4),
                    modifier = Modifier.testTag("tools_tab_wifi")
                ) {
                    Text(appText("الواي فاي", "Wi-Fi"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                SegmentedButton(
                    selected = selectedSection == 3,
                    onClick = { selectedSection = 3 },
                    shape = SegmentedButtonDefaults.itemShape(index = 3, count = 4),
                    modifier = Modifier.testTag("tools_tab_charger")
                ) {
                    Text(appText("الشحن", "Charging"), maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                onRunStorageTrim = onRunStorageTrim,
                onSelectSystemRefreshRate = onSelectSystemRefreshRate,
                onSelectAnimationScale = onSelectAnimationScale,
                onLaunchDevOptionsSplitScreen = onLaunchDevOptionsSplitScreen,
                onForceEnableSplitScreen = onForceEnableSplitScreen,
                onLaunchTwoAppsSplitScreen = onLaunchTwoAppsSplitScreen,
                onOpenInAppMiniBrowser = onOpenInAppMiniBrowser,
                onRerunSetupWizard = onRerunSetupWizard
            )
            2 -> WifiDoctorSection(
                uiState = uiState,
                onRunWifiDiagnostics = onRunWifiDiagnostics,
                onFixAndBoostWifi = onFixAndBoostWifi,
                onResetWifiChannels = onResetWifiChannels,
                onRunSpeedTest = onRunSpeedTest,
                onToggleWifiLowLatency = onToggleWifiLowLatency,
                onSelectWifiDns = onSelectWifiDns,
                onApplyPrivateDnsPure = onApplyPrivateDnsPure,
                onResetDnsToAuto = onResetDnsToAuto,
                onConnectFastestDnsAuto = onConnectFastestDnsAuto,
                onOpenWifiPanel = onOpenWifiPanel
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
    onApplyPrivateDnsPure: () -> Unit,
    onResetDnsToAuto: () -> Unit,
    onConnectFastestDnsAuto: () -> Unit,
    onOpenWifiPanel: () -> Unit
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
                onApplyPrivateDnsPure = onApplyPrivateDnsPure,
                onResetDnsToAuto = onResetDnsToAuto,
                onConnectFastestDnsAuto = onConnectFastestDnsAuto,
                onOpenWifiPanel = onOpenWifiPanel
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
                        text = appText("التحكم في تطبيقات الخلفية", "Background App Control"),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = appText(
                            "ثبّت التطبيقات المهمة (مثل المحادثات والموسيقى) لحمايتها من الإيقاف، وقيّد التطبيقات المستنزفة ليتم تقليصها تلقائياً عند التحسين.",
                            "Pin important apps to protect them from stopping, and restrict heavy apps to trim them automatically during Boost."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.mutedText
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = appText("محمية: $protectedCount", "Protected: $protectedCount"),
                            style = MonoMetricSmall,
                            color = tc.ramAccent
                        )
                        Text(
                            text = appText("مقيدة: $restrictedCount", "Restricted: $restrictedCount"),
                            style = MonoMetricSmall,
                            color = tc.dangerAccent
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenBatterySettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.BatterySaver, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(appText("إعدادات تحسين البطارية بالنظام", "System Battery Optimization"))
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
                                app.isProtected -> appText("محمي • سيبقى يعمل بالخلفية", "Protected • Kept running")
                                app.isRestricted -> appText("مقيد • يُوقف عند التحسين", "Restricted • Trimmed on Boost")
                                else -> appText("وضع افتراضي", "Default")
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
                            contentDescription = appText("حماية بالخلفية", "Protect in background"),
                            tint = if (app.isProtected) tc.ramAccent else tc.mutedText
                        )
                    }
                    IconButton(onClick = { onToggleRestricted(app.packageName) }) {
                        Icon(
                            imageVector = Icons.Rounded.StopCircle,
                            contentDescription = appText("تقييد بالخلفية", "Restrict in background"),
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
    onRunStorageTrim: () -> Unit = {},
    onSelectSystemRefreshRate: (Int) -> Unit = {},
    onSelectAnimationScale: (Float) -> Unit = {},
    onLaunchDevOptionsSplitScreen: () -> Unit = {},
    onForceEnableSplitScreen: () -> Unit = {},
    onLaunchTwoAppsSplitScreen: (String, String) -> Unit = { _, _ -> },
    onOpenInAppMiniBrowser: () -> Unit = {},
    onRerunSetupWizard: () -> Unit = {}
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
        // Split-Screen & Freeform Studio Card
        item {
            SplitScreenStudioCard(
                apps = uiState.apps,
                isShellPrivileged = uiState.privilegeStatus.isRootGranted || uiState.privilegeStatus.isAdbEngineConnected,
                onLaunchDevOptionsSplitScreen = onLaunchDevOptionsSplitScreen,
                onForceEnableSplitScreen = onForceEnableSplitScreen,
                onLaunchTwoApps = onLaunchTwoAppsSplitScreen,
                onOpenInAppMiniBrowser = onOpenInAppMiniBrowser
            )
        }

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
                                text = appText("الإصدار v${BuildConfig.VERSION_NAME} • فحص التحديثات وتنزيل APK", "Version v${BuildConfig.VERSION_NAME} • Check updates & download APK"),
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
                            .height(48.dp)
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
                            .height(48.dp)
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

        // Flash Storage TRIM (fstrim + pm trim-caches) Card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, tc.cpuAccent.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tools_storage_trim_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = appText("تحسين ذاكرة التخزين والـ TRIM", "Flash Storage TRIM & Cache Flush"),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = appText(
                                    "تصفية الكاش المؤقت وإعادة تنظيم قطاعات UFS/eMMC لتقليل التقطيع",
                                    "Reclaim temp caches and run flash fstrim to reduce I/O stutter"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = tc.mutedText
                            )
                        }
                    }
                    uiState.lastFstrimSummary?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall,
                            color = tc.ramAccent
                        )
                    }
                    Button(
                        onClick = onRunStorageTrim,
                        enabled = !uiState.isTrimmingStorage,
                        colors = ButtonDefaults.buttonColors(containerColor = tc.cpuAccent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("tools_storage_trim_button")
                    ) {
                        if (uiState.isTrimmingStorage) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onSecondary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(appText("جاري تحسين القطاعات...", "Running TRIM..."))
                        } else {
                            Icon(Icons.Rounded.Storage, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(appText("تنفيذ تحسين TRIM ومسح المؤقت", "Run Flash TRIM & Cache Flush"))
                        }
                    }
                }
            }
        }

        // Interactive 60Hz–240Hz Refresh Rate & Touch Response Latency Tester
        item {
            val testerHz = maxOf(
                uiState.displayTuningState.hardwareMaxHz,
                uiState.displayTuningState.currentMaxHzLimit,
                60
            )
            TouchAndRefreshTesterCard(
                maxSupportedHz = testerHz
            )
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

        // 2C. Display Refresh Rate Overdrive (60Hz–240Hz) & Animation Scale Studio
        item {
            val priv = uiState.privilegeStatus
            val hasDeepShell = priv.isRootGranted || priv.isAdbEngineConnected
            val tuning = uiState.displayTuningState
            val allHzOptions = remember(tuning.availableHzOptions, tuning.overdriveTargetHzOptions) {
                (tuning.availableHzOptions + tuning.overdriveTargetHzOptions).distinct().sorted()
            }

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
                                text = appText("ستوديو كسر التردد (حتى 240Hz) وسرعة الحركات", "240Hz Overdrive & Animation Studio"),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (hasDeepShell) appText(
                                    "تحكم مباشر عبر ${priv.activeTier.badge} • الحد الأصلي للشاشة: ${tuning.hardwareMaxHz}Hz",
                                    "Live via ${priv.activeTier.badge} • Native Panel Max: ${tuning.hardwareMaxHz}Hz"
                                ) else appText(
                                    "يضبط تردد نافذة التطبيق فوراً ويفعّل Overdrive النظام عبر المحرك اللاسلكي أو Root (عتاد الشاشة: ${tuning.hardwareMaxHz}Hz)",
                                    "Applies app window Hz & system Overdrive via Built-In ADB Engine or Root (Panel Max: ${tuning.hardwareMaxHz}Hz)"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = tc.mutedText
                            )
                        }
                    }

                    Text(
                        text = appText("معدل التحديث المستهدف (60–240Hz Overdrive)", "Target Refresh Rate (60–240Hz Overdrive)"),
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
                        allHzOptions.forEach { hz ->
                            val isOverdrive = hz > tuning.hardwareMaxHz
                            FilterChip(
                                selected = tuning.currentMaxHzLimit == hz,
                                onClick = { onSelectSystemRefreshRate(hz) },
                                label = {
                                    Text(if (isOverdrive) "${hz}Hz ★" else "${hz}Hz")
                                },
                                modifier = Modifier.testTag("hz_option_$hz")
                            )
                        }
                    }
                    if (tuning.currentMaxHzLimit > tuning.hardwareMaxHz) {
                        Text(
                            text = appText(
                                "وضع Overdrive (${tuning.currentMaxHzLimit}Hz): يرفع طلب نظام SurfaceFlinger للحد الأقصى وتستجيب الشاشة لأعلى وضع فيزيائي مدعوم (${tuning.hardwareMaxHz}Hz).",
                                "Overdrive (${tuning.currentMaxHzLimit}Hz): elevates system refresh limit while panel physics clamp safely at ${tuning.hardwareMaxHz}Hz."
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = tc.ramAccent
                        )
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

        // 3. Hardware & Sensors Diagnostics + Live Sensor Bench
        item {
            HardwareSensorBenchCard()
        }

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
                        Text(appText("فحص العتاد والمستشعرات", "Hardware & Sensor Report"), style = MaterialTheme.typography.titleMedium)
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

        // Welcome & Setup Re-run Card
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, tc.ramAccent.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = tc.ramAccent)
                        Column {
                            Text(
                                text = appText("معالج الترحيب والإعداد السريع", "Welcome & Setup Wizard"),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = appText("إعادة ضبط اللغة والمظهر والأذونات خطوة بخطوة", "Reconfigure language, theme & permissions"),
                                style = MaterialTheme.typography.bodySmall,
                                color = tc.mutedText
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onRerunSetupWizard,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("tools_rerun_setup_button")
                    ) {
                        Text(appText("تشغيل", "Launch"))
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
                        Text(appText("سجل التحسينات الأخيرة", "Recent Session Log"), style = MaterialTheme.typography.titleMedium)
                    }
                    if (uiState.optimizationLogs.isEmpty()) {
                        Text(
                            text = appText("لم تُنفذ عمليات تحسين في هذه الجلسة بعد.", "No optimization runs yet in this session."),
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

@Composable
private fun HardwareSensorBenchCard() {
    val context = LocalContext.current
    val tc = LocalTelemetryColors.current
    val sensorManager = remember(context) {
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    }
    val totalSensors = remember(sensorManager) {
        sensorManager?.getSensorList(Sensor.TYPE_ALL)?.size ?: 0
    }
    var streaming by remember { mutableStateOf(false) }
    var accelReading by remember { mutableStateOf("—") }
    var gyroReading by remember { mutableStateOf("—") }
    var lightReading by remember { mutableStateOf("—") }
    var magReading by remember { mutableStateOf("—") }

    DisposableEffect(streaming, sensorManager) {
        if (!streaming || sensorManager == null) {
            onDispose { }
        } else {
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent?) {
                    val e = event ?: return
                    when (e.sensor.type) {
                        Sensor.TYPE_ACCELEROMETER -> {
                            accelReading = "${String.format("%.1f", e.values[0])}, ${String.format("%.1f", e.values[1])}, ${String.format("%.1f", e.values[2])}"
                        }
                        Sensor.TYPE_GYROSCOPE -> {
                            gyroReading = "${String.format("%.2f", e.values[0])}, ${String.format("%.2f", e.values[1])}, ${String.format("%.2f", e.values[2])}"
                        }
                        Sensor.TYPE_LIGHT -> {
                            lightReading = "${e.values[0].toInt()} lux"
                        }
                        Sensor.TYPE_MAGNETIC_FIELD -> {
                            val total = kotlin.math.sqrt(
                                e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2]
                            )
                            magReading = "${total.toInt()} µT"
                        }
                    }
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            listOf(
                Sensor.TYPE_ACCELEROMETER,
                Sensor.TYPE_GYROSCOPE,
                Sensor.TYPE_LIGHT,
                Sensor.TYPE_MAGNETIC_FIELD
            ).forEach { type ->
                sensorManager.getDefaultSensor(type)?.let { s ->
                    sensorManager.registerListener(listener, s, SensorManager.SENSOR_DELAY_UI)
                }
            }
            onDispose { sensorManager.unregisterListener(listener) }
        }
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, tc.cpuAccent.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tools_sensor_bench_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    Icon(Icons.Rounded.Sensors, contentDescription = null, tint = tc.cpuAccent)
                    Column {
                        Text(
                            text = appText("منصة قياس المستشعرات الحية", "Live Hardware Sensor Bench"),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = appText(
                                "إجمالي المستشعرات بالجهاز: $totalSensors مستشعر فعلي",
                                "Detected hardware sensors: $totalSensors"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.mutedText
                        )
                    }
                }
                Switch(
                    checked = streaming,
                    onCheckedChange = { streaming = it },
                    modifier = Modifier.testTag("tools_sensor_bench_switch")
                )
            }

            if (streaming) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SensorMiniTile(appText("التسارع (m/s²)", "Accel (m/s²)"), accelReading, tc.ramAccent, Modifier.weight(1f))
                        SensorMiniTile(appText("الجيروسكوب (rad/s)", "Gyro (rad/s)"), gyroReading, tc.cpuAccent, Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SensorMiniTile(appText("مستشعر الإضاءة", "Ambient Light"), lightReading, tc.batteryAccent, Modifier.weight(1f))
                        SensorMiniTile(appText("البوصلة / المجال", "Magnetometer"), magReading, tc.storageAccent, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun SensorMiniTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = LocalTelemetryColors.current.mutedText, maxLines = 1)
            Text(value, style = MonoMetricSmall, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun TouchAndRefreshTesterCard(maxSupportedHz: Int) {
    val tc = LocalTelemetryColors.current
    var touchHz by remember { mutableIntStateOf(0) }
    var lastTouchDeltaMs by remember { mutableStateOf(0f) }
    var lastEventNs by remember { mutableStateOf(0L) }
    var trailPoint by remember { mutableStateOf<Offset?>(null) }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, tc.ramAccent.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tools_touch_refresh_tester_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = appText("اختبار استجابة اللمس والتردد (${maxSupportedHz}Hz)", "Live Touch & ${maxSupportedHz}Hz Response Tester"),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = appText("اسحب إصبعك داخل المربع لقياس معدل أخذ عينات اللمس بالمللي ثانية", "Drag inside the pad to measure real touch sampling rate"),
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.mutedText
                    )
                }
                Text(
                    text = if (touchHz > 0) "${touchHz}Hz" else "—",
                    style = MonoMetricSmall,
                    color = tc.ramAccent
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull() ?: continue
                                trailPoint = change.position
                                val nowNs = System.nanoTime()
                                if (lastEventNs > 0L) {
                                    val deltaNs = (nowNs - lastEventNs).coerceAtLeast(1_000_000L)
                                    val ms = deltaNs / 1_000_000f
                                    if (ms in 1f..200f) {
                                        lastTouchDeltaMs = ms
                                        touchHz = (1000f / ms).toInt().coerceIn(30, 1000)
                                    }
                                }
                                lastEventNs = nowNs
                            }
                        }
                    }
                    .testTag("touch_response_pad"),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    trailPoint?.let { pt ->
                        drawCircle(
                            color = tc.ramAccent.copy(alpha = 0.35f),
                            radius = 28.dp.toPx(),
                            center = pt
                        )
                        drawCircle(
                            color = tc.ramAccent,
                            radius = 9.dp.toPx(),
                            center = pt
                        )
                    }
                }
                Text(
                    text = if (touchHz > 0) {
                        appText(
                            "زمن الاستجابة: ${String.format("%.1f", lastTouchDeltaMs)} ms • $touchHz Hz",
                            "Touch latency: ${String.format("%.1f", lastTouchDeltaMs)} ms • $touchHz Hz"
                        )
                    } else {
                        appText("المس واسحب هنا للاختبار الفعلي", "Touch & drag here to measure")
                    },
                    style = MonoMetricSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

