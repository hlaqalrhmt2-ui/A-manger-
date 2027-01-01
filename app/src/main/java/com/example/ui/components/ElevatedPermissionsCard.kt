package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPasteGo
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.SettingsApplications
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BuiltInAdbState
import com.example.data.PrivilegeStatusSnapshot
import com.example.data.PrivilegeTier
import com.example.data.RootReadinessReport
import com.example.ui.localization.appText
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricSmall

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ElevatedPermissionsCard(
    status: PrivilegeStatusSnapshot,
    adbCommand: String,
    isRequestingRoot: Boolean,
    isForceEscalating: Boolean = false,
    hasOverlayPermission: Boolean = false,
    hasDndAccess: Boolean = false,
    hasNotificationPermission: Boolean = true,
    builtInAdbState: BuiltInAdbState = BuiltInAdbState(),
    rootReadiness: RootReadinessReport = RootReadinessReport(),
    onStartBuiltInAdbDiscovery: () -> Unit = {},
    onStopBuiltInAdbDiscovery: () -> Unit = {},
    onPairBuiltInAdb: (String, Int?) -> Unit = { _, _ -> },
    onSyncClipboardPairing: () -> Unit = {},
    onDisconnectBuiltInAdb: () -> Unit = {},
    onRequestRoot: () -> Unit,
    onForceEscalatePrivileges: () -> Unit = onRequestRoot,
    onOpenDeveloperSettings: () -> Unit,
    onOpenUsageSettings: () -> Unit,
    onOpenRestrictedAppInfo: () -> Unit,
    onOpenOverlaySettings: () -> Unit = {},
    onOpenDndSettings: () -> Unit = {},
    onOpenBatteryUnrestricted: () -> Unit = {},
    onRequestNotifications: () -> Unit = {},
    onOpenRootManager: () -> Unit = {},
    onCopyAdbCommand: () -> Unit,
    onEnableFreeform: () -> Unit,
    onLaunchSplitScreen: () -> Unit = onOpenDeveloperSettings,
    onLaunchFloatingQuickPair: () -> Unit = onOpenDeveloperSettings,
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current
    var showBuiltInAdbDialog by remember { mutableStateOf(false) }

    val tierColor = when (status.activeTier) {
        PrivilegeTier.ROOT_SU -> tc.ramAccent
        PrivilegeTier.ADB_ENGINE -> tc.cpuAccent
        PrivilegeTier.USAGE_WATCHER -> tc.batteryAccent
        PrivilegeTier.STANDARD -> tc.mutedText
    }

    BuiltInWirelessAdbDialog(
        isOpen = showBuiltInAdbDialog,
        adbState = builtInAdbState,
        rootReadiness = rootReadiness,
        onStartDiscovery = onStartBuiltInAdbDiscovery,
        onStopDiscovery = onStopBuiltInAdbDiscovery,
        onPairAndConnect = onPairBuiltInAdb,
        onSyncClipboard = onSyncClipboardPairing,
        onDisconnect = onDisconnectBuiltInAdb,
        onOpenDeveloperOptions = onOpenDeveloperSettings,
        onLaunchSplitScreen = onLaunchSplitScreen,
        onLaunchFloatingQuickPair = onLaunchFloatingQuickPair,
        onOpenRootManager = onOpenRootManager,
        onDismiss = {
            onStopBuiltInAdbDiscovery()
            showBuiltInAdbDialog = false
        }
    )

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, tierColor.copy(alpha = 0.55f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(tierColor.copy(alpha = 0.10f), Color.Transparent)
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
                            .background(tierColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = appText("مركز الصلاحيات والمحرك اللاسلكي", "Privilege & Wireless Engine Hub"),
                            tint = tierColor
                        )
                    }
                    Column {
                        Text(
                            text = appText("مركز الصلاحيات والمحرك المدمج", "Self-Contained Privilege Hub"),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = appText(
                                "الوضع النشط: ${status.activeTier.titleAr}",
                                "Active Tier: ${status.activeTier.titleEn}"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = tierColor
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = tierColor.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = status.activeTier.badge,
                        style = MonoMetricSmall,
                        fontWeight = FontWeight.Bold,
                        color = tierColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // All System Permissions Quick-Grant Checklist
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = appText("جميع أذونات التطبيق (اضغط على أي إذن لتفعيله):", "All App Permissions (tap any chip to grant):"),
                    style = MaterialTheme.typography.labelMedium,
                    color = tc.mutedText
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PermissionStatusChip(
                        icon = Icons.Rounded.Layers,
                        label = appText("فوق التطبيقات", "Overlay"),
                        granted = hasOverlayPermission,
                        accent = tc.ramAccent,
                        onClick = onOpenOverlaySettings,
                        testTag = "perm_chip_overlay"
                    )
                    PermissionStatusChip(
                        icon = Icons.Rounded.DataUsage,
                        label = appText("الوصول للاستخدام", "Usage Access"),
                        granted = status.isUsageWatcherEnabled,
                        accent = tc.cpuAccent,
                        onClick = onOpenUsageSettings,
                        testTag = "perm_chip_usage"
                    )
                    PermissionStatusChip(
                        icon = Icons.Rounded.BatteryChargingFull,
                        label = appText("بلا قيود بطارية", "Unrestricted"),
                        granted = status.isBatteryUnrestricted,
                        accent = tc.ramAccent,
                        onClick = onOpenBatteryUnrestricted,
                        testTag = "perm_chip_battery"
                    )
                    PermissionStatusChip(
                        icon = Icons.Rounded.DoNotDisturbOn,
                        label = appText("عدم الإزعاج", "DND"),
                        granted = hasDndAccess,
                        accent = tc.batteryAccent,
                        onClick = onOpenDndSettings,
                        testTag = "perm_chip_dnd"
                    )
                    PermissionStatusChip(
                        icon = Icons.Rounded.NotificationsActive,
                        label = appText("الإشعارات", "Alerts"),
                        granted = hasNotificationPermission,
                        accent = tc.cpuAccent,
                        onClick = onRequestNotifications,
                        testTag = "perm_chip_notifications"
                    )
                }

                Button(
                    onClick = onForceEscalatePrivileges,
                    enabled = !isForceEscalating && !isRequestingRoot,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tc.cpuAccent,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("force_escalate_privileges_button")
                ) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isForceEscalating) {
                            appText("جاري الفحص والربط التلقائي...", "Connecting Engine & Root...")
                        } else {
                            appText("تفعيل كل الصلاحيات تلقائياً (المحرك المدمج / Root)", "Auto-Activate Engine & All Privileges")
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = tc.cardBorder)

            // 1. Primary No-Root Tier: Built-In Self-Contained Wireless ADB Engine
            PrivilegeRowItem(
                icon = Icons.Rounded.Terminal,
                title = appText("المحرك اللاسلكي المدمج (بديل الروت التلقائي)", "Built-In Wireless ADB Engine"),
                subtitle = when {
                    status.isAdbEngineConnected || builtInAdbState.isConnected ->
                        appText(
                            "متصل تلقائياً (${builtInAdbState.activeEndpointLabel.ifBlank { "UID 2000" }}) • DNS و 240Hz والنوافذ مفعلة",
                            "Connected (${builtInAdbState.activeEndpointLabel.ifBlank { "UID 2000" }}) • DNS, 240Hz & Freeform ready"
                        )
                    builtInAdbState.autoDetectedCode.length == 6 ->
                        appText(
                            "تم رصد رمز الاقتران (${builtInAdbState.autoDetectedCode}) تلقائياً — اضغط «إقران وتفعيل»!",
                            "Auto-detected pairing code (${builtInAdbState.autoDetectedCode}) — tap Connect!"
                        )
                    builtInAdbState.pairingPort != null || builtInAdbState.connectPort != null ->
                        appText(
                            "تم اكتشاف منفذ النظام! افتح المساعد لإتمام الربط التلقائي بدون كمبيوتر",
                            "System endpoint detected! Open wizard to auto-pair without PC"
                        )
                    else ->
                        appText(
                            "محرك مدمج بالكامل داخل A Manager مع تعبئة تلقائية للرمز من الإشعار أو الحافظة",
                            "Self-contained ADB engine with auto-fill pairing code from clipboard or notification"
                        )
                },
                isActive = status.isAdbEngineConnected || builtInAdbState.isConnected,
                accent = tc.cpuAccent,
                actionLabel = if (status.isAdbEngineConnected || builtInAdbState.isConnected) {
                    appText("متصل", "Active")
                } else {
                    appText("تشغيل", "Connect")
                },
                testTag = "privilege_adb_engine_button",
                onAction = {
                    showBuiltInAdbDialog = true
                    onStartBuiltInAdbDiscovery()
                }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = {
                        showBuiltInAdbDialog = true
                        onStartBuiltInAdbDiscovery()
                    },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = tc.ramAccent.copy(alpha = 0.16f),
                        contentColor = tc.ramAccent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("built_in_wireless_adb_button")
                ) {
                    Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(appText("معالج الربط التلقائي", "Auto-Pair Wizard"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                if (status.isRestrictedSettingsLikely) {
                    FilledTonalButton(
                        onClick = onOpenRestrictedAppInfo,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = tc.batteryAccent.copy(alpha = 0.18f),
                            contentColor = tc.batteryAccent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("unlock_restricted_settings_button")
                    ) {
                        Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(appText("فك الإعداد المحظور", "Unlock Setting"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                } else {
                    OutlinedButton(
                        onClick = onOpenDeveloperSettings,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_dev_wireless_adb_button")
                    ) {
                        Icon(Icons.Rounded.DeveloperMode, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(appText("خيارات المطور", "Developer"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            HorizontalDivider(color = tc.cardBorder)

            // Android 13-16 Restricted Settings Unblocker (solves "إعداد محظور")
            if (!status.isUsageWatcherEnabled) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = tc.batteryAccent.copy(alpha = 0.11f),
                    border = BorderStroke(1.dp, tc.batteryAccent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("restricted_settings_unblocker_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LockOpen,
                                contentDescription = null,
                                tint = tc.batteryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = appText(
                                    "حل رسالة «إعداد محظور» (Restricted Setting)",
                                    "Fix 'Restricted Setting' Block (Android 13–16)"
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = tc.batteryAccent
                            )
                        }
                        Text(
                            text = appText(
                                "إذا ظهر لك «تم حظر الوصول» عند تفعيل إذن: 1) اضغط «فتح معلومات التطبيق» بالأسفل. 2) اضغط قائمة (⋮) بأعلى اليسار. 3) اختر «السماح بالإعدادات المحظورة» ثم عد لتفعيل الإذن.",
                                "If Android blocks an access toggle: 1) Tap 'Open App Info' below. 2) Tap the ⋮ menu at top corner. 3) Select 'Allow restricted settings', then return and grant access."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        FilledTonalButton(
                            onClick = onOpenRestrictedAppInfo,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = tc.batteryAccent.copy(alpha = 0.22f),
                                contentColor = tc.batteryAccent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_restricted_app_info_button")
                        ) {
                            Icon(Icons.Rounded.SettingsApplications, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = appText("فتح معلومات التطبيق لفك الحظر", "Open App Info to Allow Restricted Settings"),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 2. Usage Stats Smart Watcher + Android 13+ Restricted Settings Fix
            PrivilegeRowItem(
                icon = Icons.Rounded.DataUsage,
                title = appText("إحصاءات الاستخدام ومراقب الألعاب", "Usage Stats & Auto-Detection"),
                subtitle = when {
                    status.isUsageWatcherEnabled ->
                        appText("نشط • يرصد الألعاب وحجم الكاش تلقائياً", "Active • Auto-detects games & app caches")
                    status.isRestrictedSettingsLikely ->
                        appText("إذا ظهر «إعداد محظور»: معلومات التطبيق -> ⋮ أعلى الشاشة -> السماح بالإعدادات المحظورة", "If blocked: App Info -> ⋮ menu -> Allow restricted settings")
                    else ->
                        appText("فعّله لرصد دخول الألعاب تلقائياً وتشغيل انيميشن الوضع", "Enable to auto-detect entering games & run entry banner")
                },
                isActive = status.isUsageWatcherEnabled,
                accent = tc.batteryAccent,
                actionLabel = if (status.isUsageWatcherEnabled) appText("مفعل", "Active") else appText("فك وتفعيل", "Unlock"),
                testTag = "privilege_usage_watcher_button",
                onAction = onOpenUsageSettings
            )

            HorizontalDivider(color = tc.cardBorder)

            // 3. Root (su) Access (Magisk / KernelSU / KernelSU Next / APatch)
            val rootDiagSubtitle = when {
                status.isRootGranted -> appText(
                    "ممنوح (${status.detectedRootManagerLabel.ifBlank { "su" }}) • تنظيف النواة والتحكم الكامل بالمعالج",
                    "Granted (${status.detectedRootManagerLabel.ifBlank { "su" }}) • Kernel drop_caches & full governor lock"
                )
                status.rootDiagnosticMessageAr.isNotBlank() -> appText(
                    status.rootDiagnosticMessageAr,
                    status.rootDiagnosticMessageEn
                )
                status.isRootAvailable -> appText(
                    "تم رصد su — اضغط لمنح صلاحية الروت من Magisk / KernelSU",
                    "su detected — tap to grant via Magisk / KernelSU"
                )
                else -> appText(
                    "لا يوجد روت على النظام — استخدم المحرك اللاسلكي المدمج بالأعلى كبديل تلقائي بدون روت",
                    "Stock device has no su binary — use the Built-In Wireless ADB Engine above"
                )
            }
            PrivilegeRowItem(
                icon = Icons.Rounded.AdminPanelSettings,
                title = appText(
                    if (status.detectedRootManagerLabel.isNotBlank()) {
                        "صلاحية الروت (${status.detectedRootManagerLabel})"
                    } else {
                        "صلاحية الروت (Magisk / KernelSU / APatch)"
                    },
                    if (status.detectedRootManagerLabel.isNotBlank()) {
                        "Root Superuser (${status.detectedRootManagerLabel})"
                    } else {
                        "Root Superuser (Magisk / KernelSU / su)"
                    }
                ),
                subtitle = rootDiagSubtitle,
                isActive = status.isRootGranted,
                accent = tc.ramAccent,
                actionLabel = when {
                    status.isRootGranted -> appText("مفعل", "Active")
                    isRequestingRoot -> appText("فحص...", "Wait...")
                    status.isRootAvailable -> appText("منح روت", "Grant su")
                    else -> appText("فحص su", "Check su")
                },
                testTag = "privilege_root_button",
                onAction = onRequestRoot
            )

            if (!status.isRootGranted && status.rootManagerPackage != null) {
                OutlinedButton(
                    onClick = onOpenRootManager,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_root_manager_app_button")
                ) {
                    Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp), tint = tc.ramAccent)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = appText(
                            "فتح ${status.detectedRootManagerLabel.ifBlank { "مدير الروت" }} لمنح صلاحية A Manager",
                            "Open ${status.detectedRootManagerLabel.ifBlank { "Root Manager" }} to Allow A Manager"
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = tc.cardBorder)

            // 4. ADB Command + Freeform Enabler Strip
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, tc.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = appText("أمر تفعيل النوافذ الحرة (Freeform) وفك الأقفال:", "Unlock Restricted Settings & Freeform Mini-Windows:"),
                        style = MaterialTheme.typography.labelMedium,
                        color = tc.mutedText
                    )
                    Text(
                        text = adbCommand,
                        style = MonoMetricSmall,
                        color = tc.cpuAccent,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onCopyAdbCommand,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("copy_adb_command_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(appText("نسخ الأمر", "Copy ADB"), maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = onEnableFreeform,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = tc.cpuAccent.copy(alpha = 0.16f),
                                contentColor = tc.cpuAccent
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("enable_freeform_button")
                        ) {
                            Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(appText("تفعيل Freeform", "Freeform"), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionStatusChip(
    icon: ImageVector,
    label: String,
    granted: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val tc = LocalTelemetryColors.current
    val chipColor = if (granted) accent else tc.dangerAccent
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = chipColor.copy(alpha = if (granted) 0.16f else 0.10f),
        border = BorderStroke(1.dp, chipColor.copy(alpha = if (granted) 0.55f else 0.35f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else icon,
                contentDescription = label,
                tint = chipColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (granted) FontWeight.Bold else FontWeight.Medium,
                color = if (granted) chipColor else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun RestrictedSettingsGuideDialog(
    isOpen: Boolean,
    isShellPrivileged: Boolean,
    onOpenAppInfo: () -> Unit,
    onOpenUsageAccessDirect: () -> Unit,
    onAutoUnlockWithBridge: () -> Unit,
    onDismiss: () -> Unit
) {
    if (!isOpen) return
    val tc = LocalTelemetryColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(tc.batteryAccent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LockOpen,
                        contentDescription = null,
                        tint = tc.batteryAccent
                    )
                }
                Text(
                    text = appText("حل مشكلة «يتحكّم فيه إعداد محظور»", "Fix \"Restricted Setting\" Lock"),
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        text = {
            val ctx = LocalContext.current
            var copiedAdbCmd by remember { mutableStateOf(false) }
            val adbUnlockCmd = "adb shell appops set ${ctx.packageName} ACCESS_RESTRICTED_SETTINGS allow && adb shell appops set ${ctx.packageName} GET_USAGE_STATS allow"

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = appText(
                        "إذا لم تظهر الثلاث نقاط (⋮) في معلومات التطبيق فهذا بسبب عدم لمس خيار «الوصول للاستخدام» أولاً! اتبع الترتيب الدقيق لأندرويد 13–16:",
                        "If the 3-dots menu (⋮) does NOT appear in App Info, you must tap Usage Access FIRST to trigger Android's prompt. Exact Android 13–16 sequence:"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = tc.cpuAccent.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, tc.cpuAccent.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = appText("الخطوة 1: افتح «الوصول للاستخدام» واضغط على A Manager لتظهر رسالة «إعداد محظور» ثم أغلقها.", "Step 1: Open Usage Access and tap A Manager once so Android shows the 'Restricted setting' popup."),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = appText("الخطوة 2: افتح «معلومات التطبيق» ← اضغط النقاط الثلاث (⋮) أعلى الشاشة ← «السماح بالإعدادات المحظورة».", "Step 2: Open App Info -> tap the 3-dots (⋮) at top-right -> 'Allow restricted settings'."),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = appText("الخطوة 3: ارجع إلى «الوصول للاستخدام» وفعّل A Manager وسيعمل فوراً.", "Step 3: Return to Usage Access and toggle A Manager ON."),
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.ramAccent
                        )
                    }
                }

                // OEM-specific notes (Samsung Auto Blocker, Xiaomi HyperOS, Transsion/Infinix/Tecno)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = tc.batteryAccent.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, tc.batteryAccent.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = appText("ملاحظات الشركات (إذا لم تظهر ⋮ أبداً):", "OEM Tips (if ⋮ is still missing):"),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = tc.batteryAccent
                        )
                        Text(
                            text = appText(
                                "• سامسونج (One UI 6/7): الإعدادات ← الحماية والخصوصية ← أوقف «الحظر التلقائي» (Auto Blocker) مؤقتاً.\n• شاومي (HyperOS): معلومات التطبيق ← مرّر للأسفل إلى «السماح بالإعدادات المقيدة».\n• Infinix / Tecno / Transsion: فعّل «تطبيقات غير معروفة» ثم أعد الخطوة 1.",
                                "• Samsung (One UI 6/7): Settings -> Security & privacy -> disable 'Auto Blocker' temporarily.\n• Xiaomi (HyperOS): App Info -> scroll down for 'Allow restricted settings'.\n• Infinix / Tecno / Transsion: Re-open Usage Access once after enabling Install unknown apps."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Button(
                    onClick = onOpenUsageAccessDirect,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("restricted_open_usage_direct_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = tc.cpuAccent)
                ) {
                    Icon(Icons.Rounded.DataUsage, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(appText("1. الوصول للاستخدام (لإظهار ⋮ أولاً)", "1. Usage Access (Trigger ⋮ First)"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                FilledTonalButton(
                    onClick = onOpenAppInfo,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("restricted_open_app_info_button")
                ) {
                    Icon(Icons.Rounded.SettingsApplications, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(appText("2. فتح معلومات التطبيق (⋮ السماح)", "2. Open App Info (⋮ Allow)"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = {
                        val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                        cm?.setPrimaryClip(android.content.ClipData.newPlainText("adb_unlock", adbUnlockCmd))
                        copiedAdbCmd = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("restricted_copy_adb_cmd_button")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (copiedAdbCmd) appText("تم نسخ أمر ADB!", "ADB Command Copied!") else appText("نسخ أمر فك الحظر عبر Termux / ADB", "Copy Unlock Command (Termux / ADB)"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isShellPrivileged) {
                    Button(
                        onClick = onAutoUnlockWithBridge,
                        colors = ButtonDefaults.buttonColors(containerColor = tc.ramAccent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text(appText("فك الحظر تلقائياً عبر المحرك المدمج / Root", "Auto-Unlock via ADB Engine / Root"))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(appText("تم", "Done"))
            }
        }
    )
}

@Composable
private fun PrivilegeRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isActive: Boolean,
    accent: Color,
    actionLabel: String,
    testTag: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (isActive) Icons.Rounded.CheckCircle else icon,
            contentDescription = null,
            tint = if (isActive) accent else LocalTelemetryColors.current.mutedText,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = LocalTelemetryColors.current.mutedText
            )
        }
        TextButton(
            onClick = onAction,
            enabled = !isActive,
            modifier = Modifier.testTag(testTag)
        ) {
            Text(
                text = actionLabel,
                color = if (isActive) accent else MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun BuiltInWirelessAdbDialog(
    isOpen: Boolean,
    adbState: BuiltInAdbState,
    rootReadiness: RootReadinessReport,
    onStartDiscovery: () -> Unit,
    onStopDiscovery: () -> Unit,
    onPairAndConnect: (String, Int?) -> Unit,
    onSyncClipboard: () -> Unit,
    onDisconnect: () -> Unit,
    onOpenDeveloperOptions: () -> Unit,
    onLaunchSplitScreen: () -> Unit,
    onLaunchFloatingQuickPair: () -> Unit,
    onOpenRootManager: () -> Unit,
    onDismiss: () -> Unit
) {
    if (!isOpen) return
    val tc = LocalTelemetryColors.current
    val context = LocalContext.current
    var pairingCode by remember { mutableStateOf(adbState.autoDetectedCode) }
    var manualPort by remember {
        mutableStateOf((adbState.autoDetectedPort ?: adbState.pairingPort)?.toString().orEmpty())
    }
    var selectedBridgeTab by remember { mutableIntStateOf(0) } // 0=Built-In, 1=Termux, 2=LADB, 3=PC USB
    var copiedFeedback by remember { mutableStateOf<String?>(null) }

    // Automatically fill pairing code & port whenever clipboard, notification RemoteInput, or NsdManager detects them
    LaunchedEffect(adbState.autoDetectedCode, adbState.autoDetectedPort, adbState.pairingPort) {
        if (adbState.autoDetectedCode.length == 6 && pairingCode != adbState.autoDetectedCode) {
            pairingCode = adbState.autoDetectedCode
        }
        val detectedPort = adbState.autoDetectedPort ?: adbState.pairingPort
        if (detectedPort != null && manualPort.isBlank()) {
            manualPort = detectedPort.toString()
        }
    }

    DisposableEffect(isOpen) {
        onDispose { onStopDiscovery() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(tc.ramAccent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Radar, contentDescription = null, tint = tc.ramAccent)
                }
                Text(
                    text = appText("المحرك اللاسلكي المدمج ومساعد الروت", "Built-In ADB & Root Assistant"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp)
                    .verticalScroll(rememberScrollState())
                    .testTag("builtin_adb_dialog_scroll"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Live mDNS Discovery & Key Fingerprint Panel
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = (if (adbState.isConnected) tc.ramAccent else tc.cpuAccent).copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, (if (adbState.isConnected) tc.ramAccent else tc.cpuAccent).copy(alpha = 0.38f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = appText(adbState.lastStatusMessageAr, adbState.lastStatusMessageEn),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val pairingText = adbState.pairingPort?.let {
                            "${adbState.pairingHost ?: "127.0.0.1"}:$it"
                        } ?: appText("بانتظار الاكتشاف...", "Scanning...")
                        val connectText = adbState.connectPort?.let {
                            "${adbState.connectHost ?: "127.0.0.1"}:$it"
                        } ?: "—"
                        Text(
                            text = appText(
                                "منفذ الاقتران: $pairingText • التصحيح: $connectText",
                                "Pairing: $pairingText • Connect: $connectText"
                            ),
                            style = MonoMetricSmall,
                            color = tc.cpuAccent
                        )
                        if (adbState.keyFingerprint.isNotBlank()) {
                            Text(
                                text = "RSA-2048: ${adbState.keyFingerprint}",
                                style = MonoMetricSmall,
                                color = tc.mutedText
                            )
                        }
                    }
                }

                if (adbState.diagnosticWarningAr.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = tc.dangerAccent.copy(alpha = 0.14f),
                        border = BorderStroke(1.2.dp, tc.dangerAccent.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("adb_diagnostic_warning_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = appText("⚠️ سبب فشل الاقتران المكتشف:", "⚠️ Pairing Blocker Detected:"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = tc.dangerAccent
                            )
                            Text(
                                text = appText(adbState.diagnosticWarningAr, adbState.diagnosticWarningEn),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Black screen & Split-screen guidance cards
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = tc.dangerAccent.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, tc.dangerAccent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = appText("⚠️ حل الشاشة السوداء (Waiting For Debugger):", "⚠️ Fix Black Screen (Waiting For Debugger):"),
                            style = MaterialTheme.typography.labelMedium,
                            color = tc.dangerAccent
                        )
                        Text(
                            text = appText(
                                "في خيارات المطور: أوقف خيار «انتظار مصحح الأخطاء» (Wait for debugger) واجعل «اختيار تطبيق الفحص» على «لا شيء» حتى يفتح التطبيق فوراً بدون تجميد.",
                                "In Developer Options: Turn OFF 'Wait for debugger' and set 'Select debug app' to 'None' so the app opens instantly without freezing."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = tc.batteryAccent.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, tc.batteryAccent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = appText("💡 طريقة الاقتران الصحيحة (تقسيم الشاشة):", "💡 Wireless Pairing Tip (Split Screen):"),
                            style = MaterialTheme.typography.labelMedium,
                            color = tc.batteryAccent
                        )
                        Text(
                            text = appText(
                                "أندرويد يغلق منفذ الاقتران فور مغادرة خيارات المطور. افتح A Manager وخيارات المطور معاً عبر «تقسيم الشاشة» (Split Screen) حتى تظل نافذة الرمز مفتوحة أثناء الضغط على «إقران وتشغيل».",
                                "Android closes the pairing port if you exit Settings. Open A Manager & Developer Options together in Split Screen so the pairing code window stays open."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Mode Switcher: Built-In Wireless ADB vs Practical External Bridges (Termux, LADB, PC)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        0 to appText("المدمج", "Built-In"),
                        1 to "Termux",
                        2 to "LADB",
                        3 to appText("الكمبيوتر", "PC USB")
                    ).forEach { (idx, label) ->
                        FilterChip(
                            selected = selectedBridgeTab == idx,
                            onClick = {
                                selectedBridgeTab = idx
                                copiedFeedback = null
                            },
                            label = { Text(label, maxLines = 1) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("adb_bridge_tab_$idx")
                        )
                    }
                }

                if (selectedBridgeTab > 0) {
                    val bridgeType = when (selectedBridgeTab) {
                        1 -> com.example.data.ExternalAdbBridgeType.TERMUX
                        2 -> com.example.data.ExternalAdbBridgeType.LADB
                        else -> com.example.data.ExternalAdbBridgeType.PC_USB
                    }
                    val guide = remember(bridgeType, adbState.pairingHost, adbState.pairingPort, adbState.connectPort) {
                        com.example.data.ExternalAdbBridgeHelper.buildGuide(
                            type = bridgeType,
                            packageName = context.packageName,
                            detectedHost = adbState.pairingHost ?: adbState.connectHost,
                            detectedPairPort = manualPort.toIntOrNull() ?: adbState.pairingPort ?: adbState.autoDetectedPort,
                            detectedConnectPort = adbState.connectPort
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = tc.cpuAccent.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, tc.cpuAccent.copy(alpha = 0.42f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("adb_external_bridge_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = appText(guide.titleAr, guide.titleEn),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = tc.cpuAccent
                            )
                            Text(
                                text = appText(guide.summaryAr, guide.summaryEn),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = guide.primaryCommand,
                                    style = MonoMetricSmall,
                                    color = tc.ramAccent,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            val copiedText = appText("تم نسخ الأمر!", "Command copied!")
                            val freeformCopiedText = appText("تم نسخ أمر النوافذ الحرة!", "Freeform command copied!")
                            if (guide.steps.isNotEmpty()) {
                                guide.steps.forEachIndexed { stepIdx, step ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                                        border = BorderStroke(1.dp, tc.cardBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = appText(step.titleAr, step.titleEn),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = tc.cpuAccent,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                TextButton(
                                                    onClick = {
                                                        val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                                        cm?.setPrimaryClip(android.content.ClipData.newPlainText("adb_step_$stepIdx", step.command))
                                                        copiedFeedback = copiedText
                                                    },
                                                    modifier = Modifier.height(48.dp)
                                                ) {
                                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(appText("نسخ", "Copy"))
                                                }
                                            }
                                            Text(
                                                text = step.command,
                                                style = MonoMetricSmall,
                                                color = tc.ramAccent
                                            )
                                        }
                                    }
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = guide.primaryCommand,
                                        style = MonoMetricSmall,
                                        color = tc.ramAccent,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                            if (copiedFeedback != null) {
                                Text(
                                    text = copiedFeedback.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tc.ramAccent
                                )
                            }
                            val targetPkg = guide.targetAppPackage
                            val hasCompanionApp = remember(targetPkg) {
                                targetPkg != null && runCatching {
                                    context.packageManager.getLaunchIntentForPackage(targetPkg) != null
                                }.getOrDefault(false)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (targetPkg != null && hasCompanionApp) {
                                    OutlinedButton(
                                        onClick = {
                                            runCatching {
                                                val launch = context.packageManager.getLaunchIntentForPackage(targetPkg)
                                                if (launch != null) {
                                                    launch.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    context.startActivity(launch)
                                                }
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("adb_launch_companion_button")
                                    ) {
                                        Text(
                                            text = if (targetPkg == "com.termux") appText("فتح Termux", "Open Termux") else appText("فتح LADB", "Open LADB"),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = {
                                            val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                            cm?.setPrimaryClip(android.content.ClipData.newPlainText("adb_bridge", guide.primaryCommand))
                                            copiedFeedback = copiedText
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("adb_copy_bridge_cmd_button")
                                    ) {
                                        Text(appText("نسخ الأمر", "Copy Command"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Button(
                                    onClick = { onPairAndConnect("", 5555) },
                                    colors = ButtonDefaults.buttonColors(containerColor = tc.ramAccent),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("adb_connect_5555_button")
                                ) {
                                    Text(appText("اتصال 5555", "Connect 5555"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            TextButton(
                                onClick = {
                                    val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                    cm?.setPrimaryClip(android.content.ClipData.newPlainText("adb_freeform", guide.freeformGrantCommand))
                                    copiedFeedback = freeformCopiedText
                                },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text(appText("نسخ أمر تفعيل النوافذ الحرة (Freeform)", "Copy Freeform Popup Grant Command"))
                            }
                        }
                    }
                }

                // Auto-filled pairing instructions
                Text(
                    text = appText(
                        "انسخ رمز الاقتران (6 أرقام) والمنفذ أو أدخلهما واضغط «إقران وتشغيل» والنافذة مفتوحة:",
                        "Enter the 6-digit code and pairing port, then tap 'Pair & Run' while the code dialog is open:"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = tc.mutedText
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = pairingCode,
                        onValueChange = { if (it.length <= 6 && it.all { ch -> ch.isDigit() }) pairingCode = it },
                        label = { Text(appText("رمز 6 أرقام", "6-Digit Code")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("builtin_adb_pairing_code_input")
                    )
                    OutlinedTextField(
                        value = manualPort,
                        onValueChange = { if (it.length <= 5 && it.all { ch -> ch.isDigit() }) manualPort = it },
                        label = { Text(appText("المنفذ", "Port")) },
                        placeholder = { Text((adbState.autoDetectedPort ?: adbState.pairingPort)?.toString() ?: "37000") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("builtin_adb_port_input")
                    )
                }

                OutlinedButton(
                    onClick = onSyncClipboard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("builtin_adb_clipboard_button")
                ) {
                    Icon(Icons.Rounded.ContentPasteGo, contentDescription = null, modifier = Modifier.size(18.dp), tint = tc.cpuAccent)
                    Spacer(Modifier.width(6.dp))
                    Text(appText("لصق وتعبئة تلقائية من الحافظة", "Auto-Fill Code & Port from Clipboard"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onStartDiscovery,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("builtin_adb_scan_button")
                    ) {
                        Text(
                            text = if (adbState.isDiscovering) appText("جاري الفحص...", "Scanning...") else appText("فحص المنافذ", "Scan Ports"),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = { onPairAndConnect(pairingCode, manualPort.toIntOrNull()) },
                        enabled = !adbState.isConnectingInProgress && !adbState.isPairingInProgress,
                        colors = ButtonDefaults.buttonColors(containerColor = tc.ramAccent),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("builtin_adb_pair_button")
                    ) {
                        Text(
                            text = if (adbState.isPairingInProgress || adbState.isConnectingInProgress) {
                                appText("جاري الربط...", "Linking...")
                            } else {
                                appText("إقران وتشغيل", "Pair & Run")
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (adbState.isConnected) {
                    OutlinedButton(
                        onClick = onDisconnect,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("builtin_adb_disconnect_button")
                    ) {
                        Icon(Icons.Rounded.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp), tint = tc.dangerAccent)
                        Spacer(Modifier.width(6.dp))
                        Text(appText("فصل الجلسة الحالية", "Disconnect Session"), color = tc.dangerAccent)
                    }
                }

                Button(
                    onClick = onLaunchFloatingQuickPair,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tc.cpuAccent,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("builtin_adb_floating_quick_pair_button")
                ) {
                    Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = appText("شريط الربط العائم فوق خيارات المطور", "Floating Quick-Pair Bar over Dev Options"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onLaunchSplitScreen,
                        colors = ButtonDefaults.buttonColors(containerColor = tc.ramAccent),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("builtin_adb_split_screen_button")
                    ) {
                        Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(appText("فتح بشاشة مقسمة", "Split Screen"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    OutlinedButton(
                        onClick = onOpenDeveloperOptions,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("builtin_adb_dev_options_notif_button")
                    ) {
                        Icon(Icons.Rounded.DeveloperMode, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(appText("خيارات المطور + إشعار", "Dev Options + Alert"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                HorizontalDivider(color = tc.cardBorder)

                // Root Readiness & Bootloader Inspector Panel
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, tc.batteryAccent.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("root_readiness_panel")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = appText("مساعد جاهزية الروت والـ Bootloader", "Root & Bootloader Readiness"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = tc.batteryAccent
                        )
                        Text(
                            text = appText(
                                "Bootloader: ${rootReadiness.bootloaderLocked} • القطاع: ${rootReadiness.partitionScheme} (${rootReadiness.abSlotSuffix})",
                                "Bootloader: ${rootReadiness.bootloaderLocked} • Image: ${rootReadiness.partitionScheme} (${rootReadiness.abSlotSuffix})"
                            ),
                            style = MonoMetricSmall,
                            color = tc.cpuAccent
                        )
                        Text(
                            text = appText(
                                "المعمارية: ${rootReadiness.architectureAbi} • مدير الروت: ${rootReadiness.detectedRootManagerAr}",
                                "ABI: ${rootReadiness.architectureAbi} • Manager: ${rootReadiness.detectedRootManagerEn}"
                            ),
                            style = MonoMetricSmall,
                            color = tc.mutedText
                        )
                        Text(
                            text = appText(rootReadiness.readinessSummaryAr, rootReadiness.readinessSummaryEn),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (rootReadiness.detectedRootManagerAr != "غير مثبت") {
                            TextButton(
                                onClick = onOpenRootManager,
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text(appText("فتح مدير الروت", "Open Root Manager"))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onPairAndConnect(pairingCode, manualPort.toIntOrNull()) },
                enabled = !adbState.isConnectingInProgress && !adbState.isPairingInProgress,
                colors = ButtonDefaults.buttonColors(containerColor = tc.ramAccent),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("builtin_adb_sticky_activate_button")
            ) {
                Text(
                    text = if (adbState.isPairingInProgress || adbState.isConnectingInProgress) {
                        appText("جاري التفعيل...", "Activating...")
                    } else {
                        appText("تفعيل وإقران", "Activate & Pair")
                    }
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) {
                Text(appText("إغلاق", "Close"))
            }
        }
    )
}
