package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VideogameAsset
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DeviceTier
import com.example.data.GameModeConfig
import com.example.data.MainTab
import com.example.data.PerformanceComponent
import com.example.ui.components.HealthRadialGauge
import com.example.ui.components.TelemetryBentoCard
import com.example.ui.formatBytes
import com.example.ui.formatClockMhz
import com.example.ui.formatPercent
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricSmall
import com.example.viewmodel.SystemPulseUiState
import kotlin.math.roundToInt
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.ui.localization.AppLanguage
import com.example.ui.localization.appText
import com.example.ui.components.ElevatedPermissionsCard
import com.example.ui.components.TurboBoostButton

@Composable
fun DashboardScreen(
    uiState: SystemPulseUiState,
    gameModeConfig: GameModeConfig,
    themeMode: String,
    liteAnimations: Boolean,
    adbCommand: String,
    currentLanguage: AppLanguage = AppLanguage.ARABIC,
    activeDownloadsCount: Int = 0,
    onToggleTheme: () -> Unit,
    onToggleLanguage: () -> Unit,
    onOpenLanguagePicker: () -> Unit = onToggleLanguage,
    onOpenUpdateDialog: () -> Unit,
    onSmartBoost: () -> Unit,
    onRequestRoot: () -> Unit,
    onForceEscalatePrivileges: () -> Unit = onRequestRoot,
    onOpenRootManager: () -> Unit = {},
    onOpenDeveloperSettings: () -> Unit,
    onOpenUsageSettings: () -> Unit,
    onOpenRestrictedAppInfo: () -> Unit,
    onOpenOverlaySettings: () -> Unit = {},
    onOpenDndSettings: () -> Unit = {},
    onOpenBatteryUnrestricted: () -> Unit = {},
    onRequestNotifications: () -> Unit = {},
    onStartBuiltInAdbDiscovery: () -> Unit = {},
    onStopBuiltInAdbDiscovery: () -> Unit = {},
    onPairBuiltInAdb: (String, Int?) -> Unit = { _, _ -> },
    onSyncClipboardPairing: () -> Unit = {},
    onDisconnectBuiltInAdb: () -> Unit = {},
    onToggleFastAnimations: () -> Unit = {},
    onRunThermalCooler: () -> Unit = {},
    onTestNetworkLatency: () -> Unit = {},
    onCopyAdbCommand: () -> Unit,
    onEnableFreeform: () -> Unit,
    onLaunchSplitScreen: () -> Unit = onOpenDeveloperSettings,
    onLaunchFloatingQuickPair: () -> Unit = onOpenDeveloperSettings,
    onToggleGameMode: () -> Unit,
    onToggleLiteAnimations: (Boolean) -> Unit,
    onOpenPerformance: (PerformanceComponent) -> Unit,
    onNavigateTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val telemetry = uiState.telemetry
    val root = telemetry.rootSnapshot
    val specs = telemetry.componentSpecs
    val tc = LocalTelemetryColors.current
    val healthColor = when {
        telemetry.healthScore >= 80 -> tc.ramAccent
        telemetry.healthScore >= 55 -> tc.batteryAccent
        else -> tc.dangerAccent
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Pro Designer Brand Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Brand Emblem matching the modern green Android 'A' launcher icon
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF0B1512),
                        border = BorderStroke(1.4.dp, Color(0xFF3DDC84).copy(alpha = 0.85f)),
                        shadowElevation = 6.dp,
                        modifier = Modifier.size(46.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.amanager_modern_logo_1797522302476),
                            contentDescription = appText("شعار A Manager", "A Manager Logo"),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = appText("A Manager", "A Manager"),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = tc.ramAccent.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "PRO",
                                    style = MonoMetricSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = tc.ramAccent,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = telemetry.deviceBrandModel.ifBlank { appText("جهاز أندرويد", "Android Device") },
                                style = MaterialTheme.typography.bodySmall,
                                color = tc.mutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            DeviceTierBadge(tier = telemetry.deviceTier)
                            if (telemetry.isLowRamDevice) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = tc.batteryAccent.copy(alpha = 0.18f)
                                ) {
                                    Text(
                                        text = "Go",
                                        style = MonoMetricSmall,
                                        color = tc.batteryAccent,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            if (uiState.privilegeStatus.activeTier != com.example.data.PrivilegeTier.STANDARD) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = tc.ramAccent.copy(alpha = 0.18f)
                                ) {
                                    Text(
                                        text = uiState.privilegeStatus.activeTier.badge,
                                        style = MonoMetricSmall,
                                        color = tc.ramAccent,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Language Switcher Button (16 World Languages, 48.dp min touch target)
                    Surface(
                        onClick = onOpenLanguagePicker,
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, tc.cardBorder),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("language_toggle_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Translate,
                                contentDescription = appText("تغيير اللغة", "Switch Language"),
                                tint = tc.cpuAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = currentLanguage.shortBadge,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    // App Update Button
                    FilledTonalIconButton(
                        onClick = onOpenUpdateDialog,
                        modifier = Modifier.testTag("app_update_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = appText("تحديث التطبيق", "Update App"),
                            tint = tc.ramAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Theme Toggle Button
                    FilledTonalIconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("theme_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (themeMode == "DARK") Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = appText("تبديل المظهر", "Toggle Theme"),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Pro Flagship Hero Cockpit Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.2.dp, healthColor.copy(alpha = 0.38f)),
                shadowElevation = 8.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    healthColor.copy(alpha = 0.20f),
                                    tc.cpuAccent.copy(alpha = 0.05f),
                                    Color.Transparent
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            HealthRadialGauge(
                                score = telemetry.healthScore,
                                accentColor = healthColor,
                                isBusy = uiState.isBoosting,
                                size = 128.dp
                            )

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                val statusTitle = when {
                                    telemetry.healthScore >= 85 -> appText("الأداء مستقر وممتاز", "Performance Optimal")
                                    telemetry.healthScore >= 60 -> appText("حمل متوسط على الموارد", "Balanced Resource Load")
                                    else -> appText("يُنصح بتحسين الذاكرة", "Memory Boost Advised")
                                }
                                Text(
                                    text = statusTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = appText(
                                        "متاح: ${formatBytes(telemetry.ramAvailableBytes)} / ${formatBytes(telemetry.ramTotalBytes)}",
                                        "Free: ${formatBytes(telemetry.ramAvailableBytes)} / ${formatBytes(telemetry.ramTotalBytes)}"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tc.mutedText
                                )
                                val clockDisplay = telemetry.cpuPeakCurrentMhz.takeIf { it > 0 }
                                    ?: telemetry.cpuMaxPossibleMhz
                                val clockBadge = if (clockDisplay > 0) {
                                    " • ${formatClockMhz(clockDisplay, compact = true)}"
                                } else ""
                                Text(
                                    text = appText(
                                        "${telemetry.cpuCores} أنوية$clockBadge • ${telemetry.batteryTempCelsius.roundToInt()}°C • ${telemetry.refreshRateHz.roundToInt()}Hz",
                                        "${telemetry.cpuCores} Cores$clockBadge • ${telemetry.batteryTempCelsius.roundToInt()}°C • ${telemetry.refreshRateHz.roundToInt()}Hz"
                                    ),
                                    style = MonoMetricSmall,
                                    color = tc.cpuAccent
                                )
                            }
                        }

                        TurboBoostButton(
                            isBoosting = uiState.isBoosting,
                            isRootGranted = root.isRootGranted,
                            liteAnimations = liteAnimations,
                            onClick = onSmartBoost
                        )

                        AnimatedVisibility(visible = uiState.lastBoostOutcome != null) {
                            uiState.lastBoostOutcome?.let { outcome ->
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "تقليص ${outcome.trimmedProcessCount} عملية • كاش ${formatBytes(outcome.clearedCacheBytes)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (outcome.freedRamBytes > 0L) {
                                            Text(
                                                text = "+${formatBytes(outcome.freedRamBytes)}",
                                                style = MonoMetricSmall,
                                                color = MaterialTheme.colorScheme.primary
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

        // Compact Auto-Detected Hardware + Root Strip
        item {
            Surface(
                onClick = { onOpenPerformance(PerformanceComponent.ALL_COMPONENTS) },
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, if (root.isRootGranted) tc.ramAccent.copy(alpha = 0.5f) else tc.cardBorder),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .fillMaxWidth()
                    .testTag("dashboard_hardware_strip")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (root.isRootGranted) Icons.Rounded.VerifiedUser else Icons.Rounded.DeveloperBoard,
                            contentDescription = appText("مكونات الجهاز", "Hardware Specs"),
                            tint = if (root.isRootGranted) tc.ramAccent else tc.cpuAccent,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "${specs.cpuModel.ifBlank { telemetry.cpuHardwareName }} • ${specs.gpuRenderer.take(18)}",
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = appText(
                                    "${specs.sensorCount} مستشعر • ${specs.cameraCount} كاميرا • اضغط لعرض كل المكونات",
                                    "${specs.sensorCount} Sensors • ${specs.cameraCount} Cameras • Tap for full specs"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = tc.mutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (!root.isRootGranted) {
                        OutlinedButton(
                            onClick = onRequestRoot,
                            enabled = !uiState.isRequestingRoot,
                            modifier = Modifier.testTag("request_root_button")
                        ) {
                            Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(appText("روت", "Root"))
                        }
                    }
                }
            }
        }

        // Elevated Permissions & Built-In Auto-Pairing Wireless ADB Hub
        item {
            ElevatedPermissionsCard(
                status = uiState.privilegeStatus,
                adbCommand = adbCommand,
                isRequestingRoot = uiState.isRequestingRoot,
                isForceEscalating = uiState.isForceEscalating,
                hasOverlayPermission = uiState.hasOverlayPermission,
                hasDndAccess = uiState.hasDndAccess,
                hasNotificationPermission = uiState.hasNotificationPermission,
                builtInAdbState = uiState.builtInAdbState,
                rootReadiness = uiState.rootReadiness,
                onStartBuiltInAdbDiscovery = onStartBuiltInAdbDiscovery,
                onStopBuiltInAdbDiscovery = onStopBuiltInAdbDiscovery,
                onPairBuiltInAdb = onPairBuiltInAdb,
                onSyncClipboardPairing = onSyncClipboardPairing,
                onDisconnectBuiltInAdb = onDisconnectBuiltInAdb,
                onRequestRoot = onRequestRoot,
                onForceEscalatePrivileges = onForceEscalatePrivileges,
                onOpenRootManager = onOpenRootManager,
                onOpenDeveloperSettings = onOpenDeveloperSettings,
                onOpenUsageSettings = onOpenUsageSettings,
                onOpenRestrictedAppInfo = onOpenRestrictedAppInfo,
                onOpenOverlaySettings = onOpenOverlaySettings,
                onOpenDndSettings = onOpenDndSettings,
                onOpenBatteryUnrestricted = onOpenBatteryUnrestricted,
                onRequestNotifications = onRequestNotifications,
                onCopyAdbCommand = onCopyAdbCommand,
                onEnableFreeform = onEnableFreeform,
                onLaunchSplitScreen = onLaunchSplitScreen,
                onLaunchFloatingQuickPair = onLaunchFloatingQuickPair
            )
        }

        // Pro Power Features 2x2 Grid (including IDM 128x Downloader)
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, tc.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = appText("ميزات التيربو الإضافية", "Pro Power Suite"),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DashboardPowerTile(
                            title = appText("تسريع اللمس 0.5x", "0.5x Speed"),
                            subtitle = if (uiState.fastAnimationsActive) appText("مفعل", "ON") else appText("تفعيل", "Tap"),
                            accent = if (uiState.fastAnimationsActive) tc.ramAccent else tc.cpuAccent,
                            onClick = onToggleFastAnimations,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dashboard_fast_anim_tile")
                        )
                        DashboardPowerTile(
                            title = appText("تبريد جليدي", "Cooler"),
                            subtitle = (telemetry.realCpuTempCelsius ?: telemetry.batteryTempCelsius).let { "${it.roundToInt()}°C" },
                            accent = tc.cpuAccent,
                            onClick = onRunThermalCooler,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dashboard_cooler_tile")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DashboardPowerTile(
                            title = appText("قياس Ping", "Ping Test"),
                            subtitle = uiState.networkLatencyMs?.let { "${it}ms" } ?: appText("فحص", "Test"),
                            accent = tc.batteryAccent,
                            onClick = onTestNetworkLatency,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dashboard_ping_tile")
                        )
                        DashboardPowerTile(
                            title = appText("محرك 128x IDM", "IDM 128x"),
                            subtitle = if (activeDownloadsCount > 0) {
                                appText("$activeDownloadsCount نشط", "$activeDownloadsCount active")
                            } else {
                                appText("تنزيل والتقاط", "Download Hub")
                            },
                            accent = tc.ramAccent,
                            onClick = { onNavigateTab(MainTab.DOWNLOADS) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dashboard_downloads_tile")
                        )
                    }
                }
            }
        }

        // Section Label
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = appText("الأداء الحي", "Live Performance"),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(tc.ramAccent)
                    )
                    Text(
                        text = appText("مباشر", "LIVE"),
                        style = MaterialTheme.typography.labelSmall,
                        color = tc.ramAccent
                    )
                }
            }
        }

        // Clean 2x2 Bento Grid (each card jumps directly to Performance tab for that component)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val cpuClockVal = telemetry.cpuPeakCurrentMhz.takeIf { it > 0 }
                        ?: telemetry.cpuMaxPossibleMhz
                    val coreWord = appText("أنوية", "Cores")
                    val maxWord = appText("أقصى", "Max")
                    val cpuSub = when {
                        telemetry.cpuPeakCurrentMhz > 0 ->
                            "${formatClockMhz(telemetry.cpuPeakCurrentMhz)} • ${telemetry.cpuCores} $coreWord"
                        telemetry.cpuMaxPossibleMhz > 0 ->
                            "$maxWord ${formatClockMhz(telemetry.cpuMaxPossibleMhz)} • ${telemetry.cpuCores} $coreWord"
                        else -> "${telemetry.cpuCores} $coreWord"
                    }
                    TelemetryBentoCard(
                        title = appText("المعالج CPU", "CPU"),
                        primaryMetric = if (cpuClockVal > 0) {
                            "${formatPercent(telemetry.cpuUsagePercent)} • ${formatClockMhz(cpuClockVal, compact = true)}"
                        } else {
                            formatPercent(telemetry.cpuUsagePercent)
                        },
                        subtitle = cpuSub,
                        icon = Icons.Rounded.Speed,
                        accentColor = tc.cpuAccent,
                        history = telemetry.cpuHistory,
                        onClick = { onOpenPerformance(PerformanceComponent.CPU) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bento_cpu_card")
                    )
                    TelemetryBentoCard(
                        title = appText("الذاكرة RAM", "RAM"),
                        primaryMetric = formatPercent(telemetry.ramPercent),
                        subtitle = "${formatBytes(telemetry.ramUsedBytes)} / ${formatBytes(telemetry.ramTotalBytes)}",
                        icon = Icons.Rounded.Memory,
                        accentColor = tc.ramAccent,
                        history = telemetry.ramHistory,
                        onClick = { onOpenPerformance(PerformanceComponent.RAM) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bento_ram_card")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val gpuPercent = telemetry.gpuUsagePercent
                    TelemetryBentoCard(
                        title = appText("الرسوميات GPU", "GPU"),
                        primaryMetric = gpuPercent?.let { formatPercent(it) } ?: appText("مقفل • ADB/Root", "Locked"),
                        subtitle = specs.gpuRenderer.take(18),
                        icon = Icons.Rounded.VideogameAsset,
                        accentColor = tc.storageAccent,
                        history = telemetry.gpuHistory,
                        onClick = { onOpenPerformance(PerformanceComponent.GPU) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bento_gpu_card")
                    )
                    TelemetryBentoCard(
                        title = appText("البطارية", "Battery"),
                        primaryMetric = "${telemetry.batteryLevel}%",
                        subtitle = "${telemetry.batteryTempCelsius.roundToInt()}°C • ${if (telemetry.isCharging) appText("يشحن", "Charging") else appText("تفريغ", "Discharging")}",
                        icon = if (telemetry.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                        accentColor = if (telemetry.batteryTempCelsius >= 40f) tc.dangerAccent else tc.batteryAccent,
                        history = telemetry.batteryHistory,
                        onClick = { onNavigateTab(MainTab.BATTERY) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bento_battery_card")
                    )
                }
            }
        }

        // Quick Game Mode Card
        item {
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (gameModeConfig.isActive) tc.ramAccent else tc.cardBorder
                ),
                onClick = { onNavigateTab(MainTab.GAMES) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (gameModeConfig.isActive) tc.ramAccent.copy(alpha = 0.2f)
                                    else MaterialTheme.colorScheme.surfaceVariant
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SportsEsports,
                                contentDescription = appText("وضع الألعاب", "Game Mode"),
                                tint = if (gameModeConfig.isActive) tc.ramAccent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column {
                            Text(
                                text = appText("وضع الألعاب", "Game Mode"),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (gameModeConfig.isActive) {
                                    appText("نشط الآن • أقصى أداء", "Active Now • Peak Performance")
                                } else {
                                    appText("تهيئة الألعاب وتوجيه الموارد", "Tune games & prioritize resources")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = tc.mutedText
                            )
                        }
                    }
                    Switch(
                        checked = gameModeConfig.isActive,
                        onCheckedChange = { onToggleGameMode() },
                        modifier = Modifier.testTag("dashboard_game_mode_switch")
                    )
                }
            }
        }

        // Compact Lite Mode Row
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, tc.cardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = tc.cpuAccent, modifier = Modifier.size(20.dp))
                        Column {
                            Text(
                                text = appText("وضع الأجهزة الخفيفة", "Lite Device Mode"),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = appText("تقليل المؤثرات لتوفير البطارية والرام", "Reduce effects to save RAM & battery"),
                                style = MaterialTheme.typography.bodySmall,
                                color = tc.mutedText
                            )
                        }
                    }
                    Switch(
                        checked = liteAnimations,
                        onCheckedChange = onToggleLiteAnimations,
                        modifier = Modifier.testTag("lite_mode_switch")
                    )
                }
            }
        }
    }
}

@Composable
private fun DeviceTierBadge(tier: DeviceTier) {
    val tc = LocalTelemetryColors.current
    val (label, color) = when (tier) {
        DeviceTier.HIGH_END -> appText("فئة قوية", "Flagship") to tc.ramAccent
        DeviceTier.BALANCED -> appText("متوازن", "Balanced") to tc.cpuAccent
        DeviceTier.LITE_DEVICE -> appText("فئة خفيفة", "Lite") to tc.batteryAccent
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.16f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun DashboardPowerTile(
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.38f)),
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MonoMetricSmall,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1
            )
        }
    }
}
