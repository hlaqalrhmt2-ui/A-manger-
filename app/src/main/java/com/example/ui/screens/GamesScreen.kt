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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.ScreenLockPortrait
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.FpsLiveStats
import com.example.data.FrameGenLevel
import com.example.data.GameGraphicsConfig
import com.example.data.GameModeConfig
import com.example.data.GameModeProfile
import com.example.data.ManagedAppInfo
import com.example.data.OverlayPositionPreset
import com.example.data.ThermalAlertConfig
import com.example.data.ThermalPreset
import com.example.data.UpscaleTechMode
import com.example.ui.components.AntiLagBoosterCard
import com.example.ui.components.AppIconImage
import com.example.ui.components.FloatingFpsHudCard
import com.example.ui.components.ProGraphicsAndFrameGenCard
import com.example.ui.components.ThermalMonitorCard
import com.example.ui.formatBytes
import com.example.ui.formatPercent
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricSmall
import com.example.viewmodel.SystemPulseUiState

@Composable
fun GamesScreen(
    uiState: SystemPulseUiState,
    fpsStats: FpsLiveStats,
    gameModeConfig: GameModeConfig,
    graphicsConfig: GameGraphicsConfig,
    thermalConfig: ThermalAlertConfig,
    antiLagConfig: AntiLagConfig,
    liteAnimations: Boolean,
    onToggleGameMode: () -> Unit,
    onSelectProfile: (GameModeProfile) -> Unit,
    onUpdateGameSetting: (
        autoDnd: Boolean?,
        autoTrim: Boolean?,
        autoCache: Boolean?,
        keepScreenOn: Boolean?,
        boostBrightness: Boolean?
    ) -> Unit,
    onOpenDndSettings: () -> Unit,
    onLaunchGame: (ManagedAppInfo) -> Unit,
    onToggleCustomGame: (String) -> Unit,
    onSetFpsOverlayEnabled: (Boolean) -> Unit,
    onSetFpsOverlayCompact: (Boolean) -> Unit,
    onSetFpsHudInGamesOnly: (Boolean) -> Unit,
    onSetAutoDetectAppsAndGames: (Boolean) -> Unit,
    onSetShowEntryAnimations: (Boolean) -> Unit,
    onSetShowSideMiniToolsBar: (Boolean) -> Unit,
    onChangeOverlayOpacity: (Float) -> Unit,
    onSelectOverlayPositionPreset: (OverlayPositionPreset) -> Unit,
    onSetOverlayTouchThrough: (Boolean) -> Unit,
    onOpenOverlayPermission: () -> Unit,
    onSelectFrameGen: (FrameGenLevel) -> Unit,
    onSelectUpscaleTech: (UpscaleTechMode) -> Unit,
    onChangeRenderScale: (Int) -> Unit,
    onChangeSharpness: (Int) -> Unit,
    onSetAntiFrameDrop: (Boolean) -> Unit,
    onSetTouchBoost: (Boolean) -> Unit,
    onSetMotionTraceBoost: (Boolean) -> Unit,
    onTogglePinnedOverlayApp: (String) -> Unit,
    onApplyProGraphicsNow: () -> Unit,
    onSetThermalAlertsEnabled: (Boolean) -> Unit,
    onSetThermalMonitorInGames: (Boolean) -> Unit,
    onSelectThermalPreset: (ThermalPreset) -> Unit,
    onChangeThermalThresholds: (Int, Int) -> Unit,
    onSendTestThermalAlert: () -> Unit,
    onRunThermalCooler: () -> Unit,
    onNotificationPermissionChanged: () -> Unit,
    onSetAntiLagPersistent: (Boolean) -> Unit,
    onSelectAntiLagMode: (AntiLagMode) -> Unit,
    onSetAntiLagPeriodicTrim: (Boolean) -> Unit,
    onSetAntiLagRootTurbo: (Boolean) -> Unit,
    onApplyAntiLagNow: () -> Unit,
    onRequestRoot: () -> Unit,
    onSetInAppMiniBrowserOpen: (Boolean) -> Unit,
    onCleanRam: () -> Unit,
    onResetResolution: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current
    val games = remember(uiState.apps) { uiState.apps.filter { it.isGame } }
    var showAddGameDialog by remember { mutableStateOf(false) }
    var showPinAppsDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "مركز الألعاب والأداء",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${fpsStats.currentFps} FPS • ${graphicsConfig.frameGenLevel.badge} • ${graphicsConfig.upscaleTech.badge}",
                        style = MonoMetricSmall,
                        color = tc.cpuAccent
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (gameModeConfig.isActive) tc.ramAccent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = if (gameModeConfig.isActive) "وضع اللعب نشط" else "جاهز",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (gameModeConfig.isActive) tc.ramAccent else tc.mutedText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // Hero Game Mode Card + Quick Profile Selector
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, if (gameModeConfig.isActive) tc.ramAccent else tc.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    if (gameModeConfig.isActive) tc.ramAccent.copy(alpha = 0.15f) else tc.cpuAccent.copy(alpha = 0.08f),
                                    Color.Transparent
                                )
                            )
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (gameModeConfig.isActive) tc.ramAccent.copy(alpha = 0.2f)
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SportsEsports,
                                    contentDescription = "وضع الألعاب",
                                    tint = if (gameModeConfig.isActive) tc.ramAccent else tc.cpuAccent,
                                    modifier = Modifier.size(25.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = if (gameModeConfig.isActive) "وضع الألعاب مفعّل" else "تفعيل وضع الألعاب",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "توجيه المعالج والرام وحجب المقاطعات",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tc.mutedText
                                )
                            }
                        }
                        Switch(
                            checked = gameModeConfig.isActive,
                            onCheckedChange = { onToggleGameMode() },
                            modifier = Modifier.testTag("games_master_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GameProfileChip(
                            title = "توفير ذكي",
                            subtitle = "حرارة أقل",
                            selected = gameModeConfig.profile == GameModeProfile.ECO_GAMING,
                            accent = tc.ramAccent,
                            onClick = { onSelectProfile(GameModeProfile.ECO_GAMING) },
                            modifier = Modifier.weight(1f)
                        )
                        GameProfileChip(
                            title = "متوازن",
                            subtitle = "ثبات يومي",
                            selected = gameModeConfig.profile == GameModeProfile.BALANCED,
                            accent = tc.cpuAccent,
                            onClick = { onSelectProfile(GameModeProfile.BALANCED) },
                            modifier = Modifier.weight(1f)
                        )
                        GameProfileChip(
                            title = "أداء فائق",
                            subtitle = "أقصى طاقة",
                            selected = gameModeConfig.profile == GameModeProfile.PERFORMANCE,
                            accent = tc.batteryAccent,
                            onClick = { onSelectProfile(GameModeProfile.PERFORMANCE) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("CPU: ${formatPercent(uiState.telemetry.cpuUsagePercent)}", style = MonoMetricSmall, color = tc.cpuAccent)
                        Text("RAM حر: ${formatBytes(uiState.telemetry.ramAvailableBytes)}", style = MonoMetricSmall, color = tc.ramAccent)
                        Text("${uiState.telemetry.refreshRateHz.toInt()} Hz", style = MonoMetricSmall, color = tc.batteryAccent)
                    }

                    androidx.compose.material3.FilledTonalButton(
                        onClick = {
                            onCleanRam()
                            onApplyProGraphicsNow()
                        },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = tc.ramAccent.copy(alpha = 0.16f),
                            contentColor = tc.ramAccent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("games_one_tap_turbo_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("تهيئة وتسريع الألعاب فوراً (RAM + جرافيكس)")
                    }
                }
            }
        }

        // 1. Floating FPS Meter & In-Game Mini Dock Card
        item {
            FloatingFpsHudCard(
                fpsStats = fpsStats,
                graphicsConfig = graphicsConfig,
                hasOverlayPermission = uiState.hasOverlayPermission,
                isOverlayBlockedByGo = uiState.isOverlayBlockedByGo,
                onSetOverlayEnabled = onSetFpsOverlayEnabled,
                onSetOverlayCompact = onSetFpsOverlayCompact,
                onSetFpsHudInGamesOnly = onSetFpsHudInGamesOnly,
                onSetAutoDetectAppsAndGames = onSetAutoDetectAppsAndGames,
                onSetShowEntryAnimations = onSetShowEntryAnimations,
                onSetShowSideMiniToolsBar = onSetShowSideMiniToolsBar,
                onChangeOverlayOpacity = onChangeOverlayOpacity,
                onSelectOverlayPositionPreset = onSelectOverlayPositionPreset,
                onSetOverlayTouchThrough = onSetOverlayTouchThrough,
                onOpenOverlayPermission = onOpenOverlayPermission,
                onOpenPinAppsDialog = { showPinAppsDialog = true },
                onOpenInAppMiniWindow = { onSetInAppMiniBrowserOpen(true) }
            )
        }

        // 2. Real Render Scaling, Pacing & Thermal Intervention
        item {
            ProGraphicsAndFrameGenCard(
                telemetry = uiState.telemetry,
                privilegeStatus = uiState.privilegeStatus,
                maxSupportedHz = fpsStats.maxSupportedHz,
                graphicsConfig = graphicsConfig,
                lastExecutionReceipt = uiState.lastExecutionReceipt,
                onSelectFrameGen = onSelectFrameGen,
                onSelectUpscaleTech = onSelectUpscaleTech,
                onChangeRenderScale = onChangeRenderScale,
                onChangeSharpness = onChangeSharpness,
                onSetAntiFrameDrop = onSetAntiFrameDrop,
                onSetTouchBoost = onSetTouchBoost,
                onSetMotionTraceBoost = onSetMotionTraceBoost,
                onApplyNow = onApplyProGraphicsNow,
                onResetResolution = onResetResolution
            )
        }

        // 3. Persistent Background Anti-Lag Service
        item {
            AntiLagBoosterCard(
                telemetry = uiState.telemetry,
                antiLagConfig = antiLagConfig,
                hasNotificationPermission = uiState.hasNotificationPermission,
                isRequestingRoot = uiState.isRequestingRoot,
                onSetPersistentBackground = onSetAntiLagPersistent,
                onSelectMode = onSelectAntiLagMode,
                onSetPeriodicTrim = onSetAntiLagPeriodicTrim,
                onSetRootTurbo = onSetAntiLagRootTurbo,
                onApplyNow = onApplyAntiLagNow,
                onRequestRoot = onRequestRoot,
                onNotificationPermissionChanged = onNotificationPermissionChanged
            )
        }

        // 4. Real-Time Thermal Monitor + Cryo FX
        item {
            ThermalMonitorCard(
                telemetry = uiState.telemetry,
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

        // DND Notice
        if (!uiState.hasDndAccess) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, tc.batteryAccent.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.NotificationsOff, contentDescription = null, tint = tc.batteryAccent)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("صلاحية كتم الإشعارات (DND)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "امنع ظهور الإشعارات المزعجة أثناء اللعب بضغطة واحدة.",
                                style = MaterialTheme.typography.bodySmall,
                                color = tc.mutedText
                            )
                        }
                        TextButton(onClick = onOpenDndSettings, modifier = Modifier.testTag("games_grant_dnd_button")) {
                            Text("منح")
                        }
                    }
                }
            }
        }

        // Game Mode Toggles
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, tc.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    GameOptionRow(
                        icon = Icons.Rounded.DoNotDisturbOn,
                        title = "كتم الإشعارات تلقائياً",
                        subtitle = "تفعيل عدم الإزعاج عند تشغيل اللعبة",
                        checked = gameModeConfig.autoDnd,
                        accent = tc.batteryAccent,
                        onCheckedChange = { onUpdateGameSetting(it, null, null, null, null) }
                    )
                    HorizontalDivider(color = tc.cardBorder, modifier = Modifier.padding(horizontal = 16.dp))
                    GameOptionRow(
                        icon = Icons.Rounded.Memory,
                        title = "تقليص تطبيقات الخلفية",
                        subtitle = "توجيه المعالج والرام للعبة المفتوحة فقط",
                        checked = gameModeConfig.autoTrimBackground,
                        accent = tc.cpuAccent,
                        onCheckedChange = { onUpdateGameSetting(null, it, null, null, null) }
                    )
                    HorizontalDivider(color = tc.cardBorder, modifier = Modifier.padding(horizontal = 16.dp))
                    GameOptionRow(
                        icon = Icons.Rounded.CleaningServices,
                        title = "تنظيف الكاش قبل التشغيل",
                        subtitle = "مسح المخلفات لمنع التقطيع",
                        checked = gameModeConfig.autoClearCache,
                        accent = tc.ramAccent,
                        onCheckedChange = { onUpdateGameSetting(null, null, it, null, null) }
                    )
                    HorizontalDivider(color = tc.cardBorder, modifier = Modifier.padding(horizontal = 16.dp))
                    GameOptionRow(
                        icon = Icons.Rounded.ScreenLockPortrait,
                        title = "إبقاء الشاشة مضاءة",
                        subtitle = "منع انطفاء الشاشة أثناء اللعب",
                        checked = gameModeConfig.keepScreenOn,
                        accent = tc.storageAccent,
                        onCheckedChange = { onUpdateGameSetting(null, null, null, it, null) }
                    )
                    HorizontalDivider(color = tc.cardBorder, modifier = Modifier.padding(horizontal = 16.dp))
                    GameOptionRow(
                        icon = Icons.Rounded.BrightnessHigh,
                        title = "تعزيز سطوع الشاشة",
                        subtitle = "رفع السطوع تلقائياً لوضوح أعلى",
                        checked = gameModeConfig.boostBrightness,
                        accent = tc.batteryAccent,
                        onCheckedChange = { onUpdateGameSetting(null, null, null, null, it) }
                    )
                }
            }
        }

        // My Games Launcher Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "مكتبة الألعاب (${games.size})", style = MaterialTheme.typography.titleMedium)
                OutlinedButton(
                    onClick = { showAddGameDialog = true },
                    modifier = Modifier.testTag("games_add_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("إضافة لعبة")
                }
            }
        }

        if (games.isEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, tc.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.SportsEsports, contentDescription = null, tint = tc.cpuAccent, modifier = Modifier.size(36.dp))
                        Text("لم يتم اكتشاف ألعاب مثبّتة بعد", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "اضغط على «إضافة لعبة» لاختيار أي لعبة أو تطبيق لتشغيله مع المعزز وشاشة FPS.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.mutedText
                        )
                    }
                }
            }
        } else {
            items(games, key = { it.packageName }) { game ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, tc.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AppIconImage(drawable = game.icon, contentDescription = game.appName, size = 46.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(game.appName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "${graphicsConfig.frameGenLevel.badge} • ${graphicsConfig.upscaleTech.badge}",
                                style = MonoMetricSmall,
                                color = tc.cpuAccent
                            )
                        }
                        Button(
                            onClick = { onLaunchGame(game) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = tc.ramAccent,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تشغيل")
                        }
                    }
                }
            }
        }
    }

    // Add Game Dialog
    if (showAddGameDialog) {
        val nonGames = remember(uiState.apps) { uiState.apps.filter { !it.isGame } }
        AlertDialog(
            onDismissRequest = { showAddGameDialog = false },
            title = { Text("إضافة لعبة لمكتبة الألعاب") },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(nonGames, key = { it.packageName }) { app ->
                        Surface(
                            onClick = {
                                onToggleCustomGame(app.packageName)
                                showAddGameDialog = false
                            },
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AppIconImage(drawable = app.icon, contentDescription = app.appName, size = 34.dp)
                                Text(
                                    text = app.appName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(Icons.Rounded.Add, contentDescription = "إضافة", tint = tc.ramAccent)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddGameDialog = false }) { Text("إغلاق") }
            }
        )
    }

    // Pin Quick-Launch Apps for Persistent Edge Swipe Bar (up to 12)
    if (showPinAppsDialog) {
        var pinSearch by remember { mutableStateOf("") }
        val selectableApps = remember(uiState.apps, pinSearch) {
            val q = pinSearch.trim().lowercase()
            uiState.apps.filter { app ->
                !app.isSystemApp && (q.isEmpty() || app.appName.lowercase().contains(q) || app.packageName.lowercase().contains(q))
            }
        }
        AlertDialog(
            onDismissRequest = { showPinAppsDialog = false },
            title = { Text("تخصيص تطبيقات الشريط (${graphicsConfig.pinnedOverlayApps.size}/12)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.OutlinedTextField(
                        value = pinSearch,
                        onValueChange = { pinSearch = it },
                        placeholder = { Text("ابحث عن تطبيق...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 310.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(selectableApps, key = { it.packageName }) { app ->
                            val pinned = graphicsConfig.pinnedOverlayApps.contains(app.packageName)
                            Surface(
                                onClick = { onTogglePinnedOverlayApp(app.packageName) },
                                shape = MaterialTheme.shapes.small,
                                color = if (pinned) tc.ramAccent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                border = BorderStroke(1.dp, if (pinned) tc.ramAccent else tc.cardBorder)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    AppIconImage(drawable = app.icon, contentDescription = app.appName, size = 34.dp)
                                    Text(
                                        text = app.appName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        imageVector = if (pinned) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = if (pinned) "محدد" else "غير محدد",
                                        tint = if (pinned) tc.ramAccent else tc.mutedText
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPinAppsDialog = false }) { Text("تم") }
            }
        )
    }

    // Built-in In-App Device Status Mini Pop-Up Window (also works on Android Go when OS disables SYSTEM_ALERT_WINDOW)
    if (uiState.showInAppMiniBrowser) {
        var miniW by remember { mutableStateOf(330f) }
        var miniH by remember { mutableStateOf(440f) }

        androidx.compose.ui.window.Dialog(
            onDismissRequest = { onSetInAppMiniBrowserOpen(false) },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier.padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                com.example.overlay.FloatingMiniPopupWindowContent(
                    telemetry = uiState.telemetry,
                    fpsStats = fpsStats,
                    gameModeConfig = gameModeConfig,
                    graphicsConfig = graphicsConfig,
                    antiLagConfig = antiLagConfig,
                    privilegeStatus = uiState.privilegeStatus,
                    isMinimized = false,
                    widthDp = miniW,
                    heightDp = miniH,
                    onDragPosition = { _, _ -> },
                    onResizeDelta = { dx, dy ->
                        miniW = (miniW + dx * 0.35f).coerceIn(270f, 400f)
                        miniH = (miniH + dy * 0.35f).coerceIn(330f, 520f)
                    },
                    onCleanRam = onCleanRam,
                    onQuickCool = onRunThermalCooler,
                    onSelectGameProfile = onSelectProfile,
                    onToggleMinimize = { onSetInAppMiniBrowserOpen(false) },
                    onClosePopup = { onSetInAppMiniBrowserOpen(false) }
                )
            }
        }
    }
}

@Composable
private fun GameProfileChip(
    title: String,
    subtitle: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = if (selected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, if (selected) accent else LocalTelemetryColors.current.cardBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) accent else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = LocalTelemetryColors.current.mutedText
            )
        }
    }
}

@Composable
private fun GameOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = LocalTelemetryColors.current.mutedText
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
