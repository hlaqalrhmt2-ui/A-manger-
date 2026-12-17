package com.example.ui.screens

import android.os.BatteryManager
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.VideogameAsset
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CpuBoostProfile
import com.example.data.PerformanceComponent
import com.example.data.ThermalAlertConfig
import com.example.data.ThermalPreset
import com.example.data.ThermalSeverity
import com.example.data.WifiDnsPreset
import com.example.ui.components.ChargerGuardCard
import com.example.ui.components.CpuSpeedBoosterCard
import com.example.ui.components.PerformanceChartPanel
import com.example.ui.components.Thermal24hHistoryCard
import com.example.ui.components.ThermalMonitorCard
import com.example.ui.components.WifiOptimizerCard
import com.example.ui.components.WifiSpeedTestCard
import com.example.ui.formatBytes
import com.example.ui.formatClockMhz
import com.example.ui.formatPercent
import com.example.ui.formatSpeedKbps
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricLarge
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.MonoMetricSmall
import com.example.viewmodel.SystemPulseUiState
import kotlin.math.roundToInt

@Composable
fun PerformanceScreen(
    uiState: SystemPulseUiState,
    thermalConfig: ThermalAlertConfig,
    liteAnimations: Boolean,
    onSelectComponent: (PerformanceComponent) -> Unit,
    onSmartBoost: () -> Unit,
    onRunThermalCooler: () -> Unit,
    onRunBenchmark: () -> Unit,
    onOptimizeGpuGaming: () -> Unit,
    onTestNetworkLatency: () -> Unit,
    onOpenCleaner: () -> Unit,
    onOpenStorageSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onRequestRoot: () -> Unit,
    onSetThermalAlertsEnabled: (Boolean) -> Unit,
    onSetThermalMonitorInGames: (Boolean) -> Unit,
    onSelectThermalPreset: (ThermalPreset) -> Unit,
    onChangeThermalThresholds: (Int, Int) -> Unit,
    onSendTestThermalAlert: () -> Unit,
    onNotificationPermissionChanged: () -> Unit,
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
    onClearThermalHistory: () -> Unit = {},
    onRunResidualDischarge: () -> Unit,
    onToggleChargeBooster: (Boolean) -> Unit,
    onSelectCpuBoostProfile: (CpuBoostProfile) -> Unit,
    onBoostCpuSpeedNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = uiState.telemetry
    val tc = LocalTelemetryColors.current
    val selected = uiState.selectedPerfComponent

    Column(modifier = modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "الأداء والمكونات",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${t.componentSpecs.deviceName.ifBlank { t.deviceBrandModel }} • ${if (t.rootSnapshot.isRootGranted) "Root" else "قياس قياسي"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = tc.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!t.rootSnapshot.isRootGranted) {
                OutlinedButton(
                    onClick = onRequestRoot,
                    enabled = !uiState.isRequestingRoot,
                    modifier = Modifier.testTag("perf_root_button")
                ) {
                    Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("روت")
                }
            }
        }

        // Windows Task Manager style horizontal component selector cards
        val gpuLatest = t.gpuUsagePercent
        val thermalAccent = when (uiState.thermalSeverity) {
            ThermalSeverity.OVERHEAT -> tc.dangerAccent
            ThermalSeverity.WARM -> tc.batteryAccent
            ThermalSeverity.NORMAL -> tc.ramAccent
        }
        val cpuClockChipMhz = if (t.hasRealCpuClocks) (t.cpuPeakCurrentMhz.takeIf { it > 0 } ?: t.cpuMaxPossibleMhz) else 0
        val items = listOf(
            PerfNavItem(
                PerformanceComponent.CPU,
                "CPU",
                if (cpuClockChipMhz > 0) "${formatPercent(t.cpuUsagePercent)} • ${formatClockMhz(cpuClockChipMhz, compact = true)}"
                else formatPercent(t.cpuUsagePercent),
                Icons.Rounded.Speed,
                tc.cpuAccent
            ),
            PerfNavItem(PerformanceComponent.RAM, "RAM", formatPercent(t.ramPercent), Icons.Rounded.Memory, tc.ramAccent),
            PerfNavItem(
                PerformanceComponent.GPU,
                "GPU",
                gpuLatest?.let { formatPercent(it) } ?: "مقفل",
                Icons.Rounded.VideogameAsset,
                tc.storageAccent
            ),
            PerfNavItem(
                PerformanceComponent.THERMAL,
                "الحرارة",
                t.realCpuTempCelsius?.let { "${it.roundToInt()}° / ${t.batteryTempCelsius.roundToInt()}°" }
                    ?: "${t.batteryTempCelsius.roundToInt()}°C",
                Icons.Rounded.Thermostat,
                thermalAccent
            ),
            PerfNavItem(PerformanceComponent.STORAGE, "التخزين", formatPercent(t.storagePercent), Icons.Rounded.Storage, tc.storageAccent),
            PerfNavItem(PerformanceComponent.NETWORK, "الشبكة", formatSpeedKbps(t.networkRxKbps + t.networkTxKbps), Icons.Rounded.NetworkCheck, tc.cpuAccent),
            PerfNavItem(
                PerformanceComponent.BATTERY,
                "البطارية",
                if (uiState.batteryChargerState.isCharging) {
                    "${t.batteryLevel}% • ${String.format("%.1f", uiState.batteryChargerState.chargingWatts)}W"
                } else {
                    "${t.batteryLevel}%"
                },
                Icons.Rounded.BatteryChargingFull,
                tc.batteryAccent
            ),
            PerfNavItem(PerformanceComponent.ALL_COMPONENTS, "كل المكونات", "${t.componentSpecs.sensorCount} حساس", Icons.Rounded.DeveloperBoard, tc.ramAccent)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items.forEach { item ->
                val isSelected = selected == item.component
                Surface(
                    onClick = { onSelectComponent(item.component) },
                    shape = MaterialTheme.shapes.medium,
                    color = if (isSelected) item.accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (isSelected) item.accent else tc.cardBorder),
                    modifier = Modifier.testTag("perf_chip_${item.component.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(item.accent)
                        )
                        Column {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected) item.accent else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = item.liveValue,
                                style = MonoMetricSmall,
                                color = tc.mutedText
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Main Detail Content
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (selected) {
                PerformanceComponent.CPU -> {
                    item {
                        CpuPerformanceCard(
                            uiState = uiState,
                            thermalConfig = thermalConfig,
                            onRunThermalCooler = onRunThermalCooler,
                            onRunBenchmark = onRunBenchmark
                        )
                    }
                    item {
                        CpuSpeedBoosterCard(
                            telemetry = t,
                            boostState = uiState.cpuBoostState,
                            onSelectProfile = onSelectCpuBoostProfile,
                            onBoostNow = onBoostCpuSpeedNow
                        )
                    }
                }
                PerformanceComponent.RAM -> {
                    item {
                        RamPerformanceCard(
                            uiState = uiState,
                            onSmartBoost = onSmartBoost
                        )
                    }
                }
                PerformanceComponent.GPU -> {
                    item {
                        GpuPerformanceCard(
                            uiState = uiState,
                            onOptimizeGpuGaming = onOptimizeGpuGaming
                        )
                    }
                }
                PerformanceComponent.THERMAL -> {
                    item {
                        ThermalMonitorCard(
                            telemetry = t,
                            thermalConfig = thermalConfig,
                            severity = uiState.thermalSeverity,
                            hasNotificationPermission = uiState.hasNotificationPermission,
                            isCooling = uiState.isCooling,
                            coolingEffectTrigger = uiState.coolingEffectTrigger,
                            liteAnimations = liteAnimations,
                            onSetAlertsEnabled = onSetThermalAlertsEnabled,
                            onSetMonitorInGames = onSetThermalMonitorInGames,
                            onSelectPreset = onSelectThermalPreset,
                            onChangeThresholds = onChangeThermalThresholds,
                            onSendTestAlert = onSendTestThermalAlert,
                            onRunCooler = onRunThermalCooler,
                            onNotificationPermissionChanged = onNotificationPermissionChanged
                        )
                    }
                    item {
                        Thermal24hHistoryCard(
                            summary = uiState.thermalHistory24h,
                            onClearHistory = onClearThermalHistory
                        )
                    }
                }
                PerformanceComponent.STORAGE -> {
                    item {
                        StoragePerformanceCard(
                            uiState = uiState,
                            onOpenCleaner = onOpenCleaner,
                            onOpenStorageSettings = onOpenStorageSettings
                        )
                    }
                }
                PerformanceComponent.NETWORK -> {
                    item {
                        NetworkPerformanceCard(
                            uiState = uiState,
                            onTestNetworkLatency = onTestNetworkLatency
                        )
                    }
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
                            isRootGranted = t.rootSnapshot.isRootGranted,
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
                PerformanceComponent.BATTERY -> {
                    item {
                        ChargerGuardCard(
                            chargerState = uiState.batteryChargerState,
                            onRunResidualDischarge = onRunResidualDischarge,
                            onToggleChargeBooster = onToggleChargeBooster
                        )
                    }
                    item {
                        BatteryPerformanceCard(
                            uiState = uiState,
                            onRunThermalCooler = onRunThermalCooler,
                            onOpenBatterySettings = onOpenBatterySettings
                        )
                    }
                }
                PerformanceComponent.ALL_COMPONENTS -> {
                    item {
                        AllComponentsCard(
                            uiState = uiState,
                            onRequestRoot = onRequestRoot
                        )
                    }
                }
            }
        }
    }
}

private data class PerfNavItem(
    val component: PerformanceComponent,
    val title: String,
    val liveValue: String,
    val icon: ImageVector,
    val accent: Color
)

@Composable
private fun CpuPerformanceCard(
    uiState: SystemPulseUiState,
    thermalConfig: ThermalAlertConfig,
    onRunThermalCooler: () -> Unit,
    onRunBenchmark: () -> Unit
) {
    val t = uiState.telemetry
    val tc = LocalTelemetryColors.current
    val specs = t.componentSpecs

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, tc.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val curClockMhz = t.cpuPeakCurrentMhz.takeIf { it > 0 } ?: t.cpuAvgClockMhz
                val hasRealClocks = t.hasRealCpuClocks && (curClockMhz > 0 || t.cpuMaxPossibleMhz > 0)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("المعالج المركزي (CPU)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${specs.cpuModel.ifBlank { t.cpuHardwareName }} • ${t.cpuCores} أنوية",
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.mutedText
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = formatPercent(t.cpuUsagePercent),
                            style = MonoMetricLarge,
                            color = tc.cpuAccent
                        )
                        Text(
                            text = if (hasRealClocks) {
                                "السرعة ${formatClockMhz(curClockMhz.takeIf { it > 0 } ?: t.cpuMaxPossibleMhz)}"
                            } else {
                                "تردد الأنوية مقفل (المحرك اللاسلكي / Root)"
                            },
                            style = MonoMetricSmall,
                            color = if (hasRealClocks) tc.ramAccent else tc.mutedText
                        )
                    }
                }

                PerformanceChartPanel(
                    points = t.cpuHistory,
                    accentColor = tc.cpuAccent,
                    maxValue = 100f,
                    maxLabel = "100%",
                    midLabel = "50%",
                    minLabel = "0%",
                    formatStat = { formatPercent(it) }
                )

                if (hasRealClocks && t.cpuClockHistoryMhz.any { it > 0f }) {
                    val maxChartClock = (t.cpuMaxPossibleMhz.takeIf { it > 0 }
                        ?: (t.cpuClockHistoryMhz.maxOrNull()?.roundToInt() ?: 2400)).toFloat().coerceAtLeast(1000f)
                    Text(
                        text = "سرعة تردد المعالج اللحظية (MHz / GHz)",
                        style = MaterialTheme.typography.labelMedium,
                        color = tc.ramAccent
                    )
                    PerformanceChartPanel(
                        points = t.cpuClockHistoryMhz,
                        accentColor = tc.ramAccent,
                        maxValue = maxChartClock,
                        maxLabel = formatClockMhz(maxChartClock.roundToInt(), compact = true),
                        midLabel = formatClockMhz((maxChartClock / 2f).roundToInt(), compact = true),
                        minLabel = "0",
                        formatStat = { formatClockMhz(it.roundToInt()) },
                        chartHeight = 100.dp
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    PerfMetricItem(
                        "السرعة الحالية",
                        if (hasRealClocks) formatClockMhz(curClockMhz.takeIf { it > 0 } ?: t.cpuMaxPossibleMhz) else "مقفل",
                        if (hasRealClocks) tc.ramAccent else tc.mutedText
                    )
                    PerfMetricItem(
                        "الحاكم",
                        t.cpuGovernorLabel.ifBlank { t.rootSnapshot.cpuGovernor.ifBlank { "مقفل" } },
                        tc.cpuAccent
                    )
                    val realCpuTemp = t.realCpuTempCelsius
                    PerfMetricItem(
                        "حرارة CPU",
                        realCpuTemp?.let { "${it.roundToInt()}°C" } ?: "مقفل",
                        when {
                            realCpuTemp == null -> tc.mutedText
                            realCpuTemp >= thermalConfig.cpuThresholdC -> tc.dangerAccent
                            else -> tc.batteryAccent
                        }
                    )
                }

                // Per-core bars only when real sysfs frequencies are readable
                val hasFreqs = hasRealClocks && t.cpuCoreCurrentMhz.any { it > 0 }
                if (t.cpuCores > 0) {
                    HorizontalDivider(color = tc.cardBorder)
                    if (hasFreqs) {
                        Text(
                            text = "تردد الأنوية الفعلي",
                            style = MaterialTheme.typography.labelMedium,
                            color = tc.mutedText
                        )
                        val chunkedIndices = (0 until t.cpuCores).chunked(2)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            chunkedIndices.forEach { rowIndices ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowIndices.forEach { coreIdx ->
                                        val curMhz = t.cpuCoreCurrentMhz.getOrElse(coreIdx) { 0 }
                                        val maxMhz = t.cpuCoreMaxMhz.getOrElse(coreIdx) { 0 }
                                        val ratio = if (curMhz > 0 && maxMhz > 0) {
                                            (curMhz.toFloat() / maxMhz.toFloat()).coerceIn(0.08f, 1f)
                                        } else 0f
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text("Core $coreIdx", style = MonoMetricSmall, color = tc.mutedText)
                                                Text(
                                                    text = if (curMhz > 0) formatClockMhz(curMhz) else "مقفل",
                                                    style = MonoMetricSmall,
                                                    color = if (curMhz > 0) tc.cpuAccent else tc.mutedText
                                                )
                                            }
                                            Spacer(Modifier.height(3.dp))
                                            LinearProgressIndicator(
                                                progress = { ratio },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(5.dp)
                                                    .clip(RoundedCornerShape(4.dp)),
                                                color = tc.cpuAccent,
                                                trackColor = tc.gridLine
                                            )
                                        }
                                    }
                                    if (rowIndices.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, tc.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "تردد كل نواة (cpufreq) وحساس حرارة المعالج مقيدة بدون المحرك اللاسلكي المدمج أو Root.",
                                style = MaterialTheme.typography.bodySmall,
                                color = tc.mutedText,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }

        // Advanced CPU Optimization Tools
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
                Text("أدوات تحسين المعالج", style = MaterialTheme.typography.titleSmall)

                uiState.benchmarkResult?.let { res ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("نواة: ${res.singleCoreScore}", style = MonoMetricSmall, color = tc.cpuAccent)
                            Text("متعدد: ${res.multiCoreScore}", style = MonoMetricSmall, color = tc.ramAccent)
                            Text("${res.durationMs}ms", style = MonoMetricSmall, color = tc.mutedText)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onRunThermalCooler,
                        enabled = !uiState.isCooling,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("perf_cpu_cool_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tc.cpuAccent.copy(alpha = 0.18f),
                            contentColor = tc.cpuAccent
                        )
                    ) {
                        if (uiState.isCooling) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = tc.cpuAccent)
                        } else {
                            Icon(Icons.Rounded.AcUnit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تخفيف الحمل")
                        }
                    }

                    Button(
                        onClick = onRunBenchmark,
                        enabled = !uiState.isBenchmarking,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("perf_cpu_benchmark_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        if (uiState.isBenchmarking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("اختبار السرعة")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RamPerformanceCard(
    uiState: SystemPulseUiState,
    onSmartBoost: () -> Unit
) {
    val t = uiState.telemetry
    val tc = LocalTelemetryColors.current
    val r = t.rootSnapshot

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, tc.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("الذاكرة العشوائية (RAM)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${formatBytes(t.ramUsedBytes)} مستخدم من ${formatBytes(t.ramTotalBytes)}",
                        style = MonoMetricSmall,
                        color = tc.mutedText
                    )
                }
                Text(
                    text = formatPercent(t.ramPercent),
                    style = MonoMetricLarge,
                    color = tc.ramAccent
                )
            }

            PerformanceChartPanel(
                points = t.ramHistory,
                accentColor = tc.ramAccent,
                maxValue = 100f,
                maxLabel = "100%",
                midLabel = "50%",
                minLabel = "0%",
                formatStat = { formatPercent(it) }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PerfMetricItem("المتاح", formatBytes(t.ramAvailableBytes), tc.ramAccent)
                PerfMetricItem("حد الخطر", formatBytes(t.ramThresholdBytes), tc.batteryAccent)
                PerfMetricItem(
                    "ZRAM / Swap",
                    if (r.swapTotalKb > 0L) "${r.swapUsedKb / 1024}/${r.swapTotalKb / 1024} MB" else "تلقائي",
                    tc.cpuAccent
                )
            }

            Button(
                onClick = onSmartBoost,
                enabled = !uiState.isBoosting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("perf_ram_free_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = tc.ramAccent,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                if (uiState.isBoosting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("جاري تفريغ الذاكرة...")
                } else {
                    Icon(Icons.Rounded.RocketLaunch, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (r.isRootGranted) "تفريغ الذاكرة وتنظيف الكاش العميق (Root)"
                        else "تحرير الذاكرة من العمليات الخلفية"
                    )
                }
            }
        }
    }
}

@Composable
private fun GpuPerformanceCard(
    uiState: SystemPulseUiState,
    onOptimizeGpuGaming: () -> Unit
) {
    val t = uiState.telemetry
    val tc = LocalTelemetryColors.current
    val specs = t.componentSpecs
    val gpuUsage = t.gpuUsagePercent

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, tc.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("معالج الرسوميات والشاشة (GPU)", style = MaterialTheme.typography.titleMedium)
                    val activeGpuDetail = t.rootSnapshot.gpuModelOrStatus.takeIf { it.isNotBlank() } ?: specs.gpuRenderer
                    Text(
                        text = activeGpuDetail,
                        style = MonoMetricSmall,
                        color = tc.storageAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = gpuUsage?.let { formatPercent(it) } ?: "مقفل",
                    style = MonoMetricLarge,
                    color = if (gpuUsage != null) tc.storageAccent else tc.mutedText
                )
            }

            if (gpuUsage != null && t.gpuHistory.isNotEmpty()) {
                PerformanceChartPanel(
                    points = t.gpuHistory,
                    accentColor = tc.storageAccent,
                    maxValue = 100f,
                    maxLabel = "100%",
                    midLabel = "50%",
                    minLabel = "0%",
                    formatStat = { formatPercent(it) }
                )
            } else {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, tc.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "استهلاك وتردد GPU (Adreno / Mali / MediaTek) مقيد بنظام أندرويد — فعّل المحرك اللاسلكي المدمج أو Root لقراءة النسبة الحقيقية لحظياً.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.mutedText,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PerfMetricItem("الشركة المصنعة", specs.gpuVendor.ifBlank { "OpenGL" }, MaterialTheme.colorScheme.onSurface)
                PerfMetricItem("تردد الشاشة", specs.displayRefreshRates.ifBlank { "${t.refreshRateHz.roundToInt()}Hz" }, tc.cpuAccent)
                PerfMetricItem("HDR", if (specs.displayHdr) "مدعوم" else "قياسي", tc.ramAccent)
            }

            HorizontalDivider(color = tc.cardBorder)
            Text(
                text = "الواجهة الرسومية: ${specs.gpuGlVersion}",
                style = MonoMetricSmall,
                color = tc.mutedText
            )
            Text(
                text = "دقة العرض: ${specs.displayResolution}",
                style = MonoMetricSmall,
                color = tc.mutedText
            )

            Button(
                onClick = onOptimizeGpuGaming,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("perf_gpu_boost_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = tc.storageAccent,
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.Rounded.SportsEsports, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("تعزيز أداء الرسوميات والألعاب الآن")
            }
        }
    }
}

@Composable
private fun StoragePerformanceCard(
    uiState: SystemPulseUiState,
    onOpenCleaner: () -> Unit,
    onOpenStorageSettings: () -> Unit
) {
    val t = uiState.telemetry
    val tc = LocalTelemetryColors.current

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, tc.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("التخزين الداخلي (Disk)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${formatBytes(t.storageUsedBytes)} مستخدم من ${formatBytes(t.storageTotalBytes)}",
                        style = MonoMetricSmall,
                        color = tc.mutedText
                    )
                }
                Text(
                    text = formatPercent(t.storagePercent),
                    style = MonoMetricLarge,
                    color = tc.storageAccent
                )
            }

            LinearProgressIndicator(
                progress = { (t.storagePercent / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(6.dp)),
                color = tc.storageAccent,
                trackColor = tc.gridLine
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PerfMetricItem("المساحة المتاحة", formatBytes(t.storageFreeBytes), tc.ramAccent)
                PerfMetricItem("المستخدم", formatBytes(t.storageUsedBytes), tc.storageAccent)
                PerfMetricItem("الإجمالي", formatBytes(t.storageTotalBytes), MaterialTheme.colorScheme.onSurface)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onOpenCleaner,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("perf_storage_cleaner_button")
                ) {
                    Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("تنظيف المهملات")
                }
                OutlinedButton(
                    onClick = onOpenStorageSettings,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("إدارة النظام")
                }
            }
        }
    }
}

@Composable
private fun NetworkPerformanceCard(
    uiState: SystemPulseUiState,
    onTestNetworkLatency: () -> Unit
) {
    val t = uiState.telemetry
    val tc = LocalTelemetryColors.current
    val pingMs = uiState.networkLatencyMs

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, tc.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("الشبكة والاتصال (Network)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = t.componentSpecs.networkType,
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.cpuAccent
                    )
                }
                Text(
                    text = pingMs?.let { "$it ms" } ?: "— ms",
                    style = MonoMetricMedium,
                    color = when {
                        pingMs == null -> tc.mutedText
                        pingMs < 70 -> tc.ramAccent
                        pingMs < 140 -> tc.batteryAccent
                        else -> tc.dangerAccent
                    }
                )
            }

            val netMax = (t.networkHistory.maxOrNull() ?: 100f).coerceAtLeast(100f)
            PerformanceChartPanel(
                points = t.networkHistory,
                accentColor = tc.cpuAccent,
                maxValue = netMax,
                maxLabel = formatSpeedKbps(netMax),
                midLabel = formatSpeedKbps(netMax / 2f),
                minLabel = "0 KB/s",
                formatStat = { formatSpeedKbps(it) },
                chartHeight = 120.dp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PerfMetricItem("التنزيل ↓", formatSpeedKbps(t.networkRxKbps), tc.ramAccent)
                PerfMetricItem("الرفع ↑", formatSpeedKbps(t.networkTxKbps), tc.cpuAccent)
                PerfMetricItem("الاستجابة (Ping)", pingMs?.let { "$it ms" } ?: "غير مختبر", tc.batteryAccent)
            }

            Button(
                onClick = onTestNetworkLatency,
                enabled = !uiState.isTestingNetwork,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("perf_network_ping_button")
            ) {
                if (uiState.isTestingNetwork) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("جاري قياس زمن الاستجابة...")
                } else {
                    Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("قياس زمن استجابة الشبكة (Ping)")
                }
            }
        }
    }
}

@Composable
private fun BatteryPerformanceCard(
    uiState: SystemPulseUiState,
    onRunThermalCooler: () -> Unit,
    onOpenBatterySettings: () -> Unit
) {
    val t = uiState.telemetry
    val tc = LocalTelemetryColors.current
    val specs = t.componentSpecs

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, tc.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("البطارية والطاقة (Battery)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${specs.chargingSource} • ${specs.batteryTechnology}",
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.mutedText
                    )
                }
                Text(
                    text = "${t.batteryLevel}%",
                    style = MonoMetricLarge,
                    color = tc.batteryAccent
                )
            }

            PerformanceChartPanel(
                points = t.batteryHistory,
                accentColor = tc.batteryAccent,
                maxValue = 100f,
                maxLabel = "100%",
                midLabel = "50%",
                minLabel = "0%",
                formatStat = { "${it.roundToInt()}%" },
                chartHeight = 115.dp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PerfMetricItem(
                    "الحرارة",
                    "${t.batteryTempCelsius.roundToInt()}°C",
                    if (t.batteryTempCelsius >= 40f) tc.dangerAccent else tc.ramAccent
                )
                PerfMetricItem("الجهد", "${t.batteryVoltageMv} mV", tc.cpuAccent)
                PerfMetricItem(
                    "الصحة",
                    if (t.batteryHealthCode == BatteryManager.BATTERY_HEALTH_GOOD) "ممتازة" else "عادية",
                    tc.ramAccent
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onRunThermalCooler,
                    enabled = !uiState.isCooling,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("perf_battery_cool_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tc.batteryAccent.copy(alpha = 0.2f),
                        contentColor = tc.batteryAccent
                    )
                ) {
                    Icon(Icons.Rounded.AcUnit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("تبريد البطارية")
                }
                OutlinedButton(
                    onClick = onOpenBatterySettings,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.BatterySaver, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("توفير الطاقة")
                }
            }
        }
    }
}

@Composable
private fun AllComponentsCard(
    uiState: SystemPulseUiState,
    onRequestRoot: () -> Unit
) {
    val t = uiState.telemetry
    val s = t.componentSpecs
    val r = t.rootSnapshot
    val tc = LocalTelemetryColors.current

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                Text("بطاقة مكونات الجهاز المكتشفة تلقائياً", style = MaterialTheme.typography.titleMedium)

                SpecRow("الجهاز والطراز", s.deviceName.ifBlank { t.deviceBrandModel })
                SpecRow("اللوحة والعتاد", s.boardAndHardware)
                SpecRow("المعالج (SoC)", s.cpuModel.ifBlank { t.cpuHardwareName })
                SpecRow("الأنوية والمعمارية", "${s.cpuCoresSummary} • ${t.abiSummary}")
                SpecRow("معالج الرسوميات (GPU)", s.gpuRenderer)
                SpecRow("مواصفات OpenGL", "${s.gpuVendor} • ${s.gpuGlVersion}")
                SpecRow("الشاشة والتردد", "${s.displayResolution} • ${s.displayRefreshRates}")
                SpecRow("دعم HDR", if (s.displayHdr) "مدعوم" else "غير مدعوم")
                SpecRow("الذاكرة والتخزين", "RAM ${formatBytes(t.ramTotalBytes)} • تخزين ${formatBytes(t.storageTotalBytes)}")
                SpecRow("الكاميرات والمستشعرات", "${s.cameraCount} كاميرا • ${s.sensorCount} مستشعر (${s.keySensorsSummary})")
                SpecRow(
                    "العتاد الإضافي",
                    listOfNotNull(
                        if (s.hasBluetooth) "Bluetooth" else null,
                        if (s.hasFingerprint) "بصمة" else null,
                        if (s.hasNfc) "NFC" else null
                    ).joinToString(" • ").ifBlank { "قياسي" }
                )
                SpecRow("تحديث الأمان والنظام", "${t.androidVersion} • ${s.androidSecurityPatch}")
                SpecRow("إصدار النواة (Kernel)", r.kernelVersion.ifBlank { System.getProperty("os.version") ?: "Linux" })
            }
        }

        if (r.thermalZones.isNotEmpty()) {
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
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Thermostat, contentDescription = null, tint = tc.batteryAccent, modifier = Modifier.size(18.dp))
                        Text("حساسات الحرارة الداخلية", style = MaterialTheme.typography.titleSmall)
                    }
                    r.thermalZones.forEach { zone ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(zone.name, style = MonoMetricSmall, color = tc.mutedText)
                            Text(
                                text = "${zone.tempCelsius.roundToInt()}°C",
                                style = MonoMetricSmall,
                                color = if (zone.tempCelsius >= 50f) tc.dangerAccent else tc.ramAccent
                            )
                        }
                    }
                }
            }
        } else if (!r.isRootGranted) {
            OutlinedButton(
                onClick = onRequestRoot,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("تفعيل الروت لقراءة حساسات الحرارة العميقة و ZRAM")
            }
        }
    }
}

@Composable
private fun SpecRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LocalTelemetryColors.current.mutedText
        )
        Text(
            text = value,
            style = MonoMetricSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        HorizontalDivider(
            color = LocalTelemetryColors.current.cardBorder.copy(alpha = 0.6f),
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

@Composable
private fun PerfMetricItem(label: String, value: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LocalTelemetryColors.current.mutedText
        )
        Text(
            text = value,
            style = MonoMetricSmall,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
