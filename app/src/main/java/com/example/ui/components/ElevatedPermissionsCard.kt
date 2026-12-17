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
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.SettingsApplications
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import com.example.data.PrivilegeStatusSnapshot
import com.example.data.PrivilegeTier
import com.example.ui.localization.appText
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricSmall

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import com.example.data.BuiltInAdbState
import com.example.data.RootReadinessReport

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
    onRequestRoot: () -> Unit,
    onForceEscalatePrivileges: () -> Unit = onRequestRoot,
    onRequestShizuku: () -> Unit,
    onOpenShizukuApp: () -> Unit,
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
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current
    var showNoPcWizard by remember { mutableStateOf(false) }
    var showBuiltInAdbDialog by remember { mutableStateOf(false) }

    val tierColor = when (status.activeTier) {
        PrivilegeTier.ROOT_SU -> tc.ramAccent
        PrivilegeTier.SHIZUKU_ADB -> tc.cpuAccent
        PrivilegeTier.USAGE_WATCHER -> tc.batteryAccent
        PrivilegeTier.STANDARD -> tc.mutedText
    }

    ShizukuWithoutPcDialog(
        isOpen = showNoPcWizard,
        isShizukuInstalled = status.isShizukuInstalled,
        isShizukuAlive = status.isShizukuBinderAlive,
        onOpenOrInstallShizuku = onOpenShizukuApp,
        onOpenDeveloperOptions = onOpenDeveloperSettings,
        onConnectShizuku = onRequestShizuku,
        onDismiss = { showNoPcWizard = false }
    )

    BuiltInWirelessAdbDialog(
        isOpen = showBuiltInAdbDialog,
        adbState = builtInAdbState,
        rootReadiness = rootReadiness,
        onStartDiscovery = onStartBuiltInAdbDiscovery,
        onStopDiscovery = onStopBuiltInAdbDiscovery,
        onPairAndConnect = onPairBuiltInAdb,
        onOpenDeveloperOptions = onOpenDeveloperSettings,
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
                            contentDescription = appText("مركز الصلاحيات المتقدمة", "Elevated Permissions Hub"),
                            tint = tierColor
                        )
                    }
                    Column {
                        Text(
                            text = appText("مركز الصلاحيات والربط (بدون كمبيوتر)", "Permissions & No-PC Privilege Hub"),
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
                            appText("جاري فحص وترقية كل الأدوات المتاحة...", "Escalating all available privileges...")
                        } else {
                            appText("تفعيل كل الصلاحيات المتاحة تلقائياً (Root / Shizuku)", "Force-Enable All Available Privileges")
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = tc.cardBorder)

            // 1. Built-in Shizuku Auto-Bridge + No-PC Wireless Debugging Wizard
            PrivilegeRowItem(
                icon = Icons.Rounded.Terminal,
                title = appText("جسر Shizuku (بديل روت بدون كمبيوتر)", "Shizuku Shell Bridge (No-PC)"),
                subtitle = when {
                    status.isShizukuBinderAlive && status.isShizukuPermissionGranted ->
                        appText("متصل الآن • النوافذ المصغرة Freeform وتفريغ الرام Mem Reduct مفعلة", "Connected • Freeform Mini-Windows & Deep Mem Reduct ready")
                    status.isShizukuBinderAlive ->
                        appText("Shizuku يعمل! اضغط «ربط الآن» لمنح الصلاحية تلقائياً", "Shizuku is running! Tap Connect to grant immediately")
                    status.isShizukuInstalled ->
                        appText("Shizuku مثبت لكن خدمته متوقفة — شغّله لاسلكياً بدون كمبيوتر", "Shizuku installed but daemon stopped — start via Wireless Debugging")
                    else ->
                        appText("ثبّت تطبيق Shizuku وشغّله بالتصحيح اللاسلكي بدون كمبيوتر لتفعيل كل التقنيات", "Install Shizuku & start via Wireless Debugging (no PC required)")
                },
                isActive = status.isShizukuBinderAlive && status.isShizukuPermissionGranted,
                accent = tc.cpuAccent,
                actionLabel = when {
                    status.isShizukuBinderAlive && status.isShizukuPermissionGranted -> appText("متصل", "Active")
                    status.isShizukuBinderAlive -> appText("ربط الآن", "Connect")
                    status.isShizukuInstalled -> appText("فتح Shizuku", "Open")
                    else -> appText("تنزيل APK", "Get APK")
                },
                testTag = "privilege_shizuku_button",
                onAction = {
                    if (status.isShizukuBinderAlive) {
                        onRequestShizuku()
                    } else {
                        onOpenShizukuApp()
                    }
                }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = { showNoPcWizard = true },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = tc.cpuAccent.copy(alpha = 0.16f),
                        contentColor = tc.cpuAccent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .testTag("shizuku_no_pc_guide_button")
                ) {
                    Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(appText("دليل التفعيل بدون كمبيوتر", "No-PC Setup Guide"), maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                            .height(42.dp)
                            .testTag("unlock_restricted_settings_button")
                    ) {
                        Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(appText("فك الإعداد المحظور", "Unlock Setting"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                } else {
                    OutlinedButton(
                        onClick = onOpenDeveloperSettings,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .testTag("open_dev_wireless_adb_button")
                    ) {
                        Icon(Icons.Rounded.DeveloperMode, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(appText("خيارات المطور", "Developer"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            // Built-In Wireless ADB & Bootloader Root Readiness Assistant (works without external Shizuku!)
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
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("built_in_wireless_adb_button")
            ) {
                Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = appText(
                        "المحرك اللاسلكي المدمج (بدون Shizuku) + مساعد الروت",
                        "Built-In Wireless ADB (No Shizuku) & Root Assistant"
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider(color = tc.cardBorder)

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
                    "لا يوجد روت على النظام (أندرويد يمنع إنشاء su بدون تعديل الإقلاع) — استخدم Shizuku بدون كمبيوتر بالأعلى",
                    "Stock device has no su binary — use No-PC Shizuku above instead"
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
                        text = appText("أمر تفعيل النوافذ الحرة (Freeform) وفك الأقفال تلقائياً:", "Unlock Restricted Settings & Freeform Mini-Windows:"),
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
                                .height(42.dp)
                                .testTag("copy_adb_command_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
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
                                .height(42.dp)
                                .testTag("enable_freeform_button")
                        ) {
                            Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = null, modifier = Modifier.size(15.dp))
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
private fun ShizukuWithoutPcDialog(
    isOpen: Boolean,
    isShizukuInstalled: Boolean,
    isShizukuAlive: Boolean,
    onOpenOrInstallShizuku: () -> Unit,
    onOpenDeveloperOptions: () -> Unit,
    onConnectShizuku: () -> Unit,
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
                        .background(tc.cpuAccent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Wifi, contentDescription = null, tint = tc.cpuAccent)
                }
                Text(
                    text = appText("تشغيل Shizuku بدون كمبيوتر", "Activate Shizuku Without PC"),
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = appText(
                        "على أندرويد 11+ لا تحتاج كمبيوتر أو روت! يمنحك Shizuku صلاحية النظام (Shell UID 2000) لتشغيل النوافذ المصغرة Freeform وتفريغ الرام بعمق Mem Reduct وضبط 120Hz:",
                        "On Android 11+ you need neither PC nor Root! Shizuku grants shell access (UID 2000) for Freeform mini-windows, deep Mem Reduct RAM purge, and 120Hz locks:"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = tc.mutedText
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = tc.cpuAccent.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, tc.cpuAccent.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("1) نزّل وافتح تطبيق Shizuku الرسمي من الزر بالأسفل.", style = MaterialTheme.typography.bodySmall)
                        Text("2) من خيارات المطور فعّل «تصحيح الأخطاء اللاسلكي» (Wireless Debugging).", style = MaterialTheme.typography.bodySmall)
                        Text("3) في Shizuku اختر «الاقتران» ثم أدخل كود الاقتران من الإشعار واضغط Start.", style = MaterialTheme.typography.bodySmall)
                        Text("4) عُد إلى A Manager واضغط «ربط A Manager بـ Shizuku» بالأسفل.", style = MaterialTheme.typography.bodySmall, color = tc.ramAccent)
                    }
                }

                Button(
                    onClick = onOpenOrInstallShizuku,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = tc.cpuAccent)
                ) {
                    Text(
                        if (isShizukuInstalled) appText("1. فتح تطبيق Shizuku", "1. Open Shizuku")
                        else appText("1. تنزيل تطبيق Shizuku (APK)", "1. Download Shizuku APK")
                    )
                }
                OutlinedButton(
                    onClick = onOpenDeveloperOptions,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(appText("2. فتح خيارات المطور (التصحيح اللاسلكي)", "2. Open Developer Options"))
                }
                if (isShizukuAlive) {
                    Button(
                        onClick = {
                            onConnectShizuku()
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = tc.ramAccent)
                    ) {
                        Text(appText("3. ربط A Manager الآن", "3. Connect A Manager Now"))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(appText("إغلاق", "Close"))
            }
        }
    )
}

@Composable
fun RestrictedSettingsGuideDialog(
    isOpen: Boolean,
    isShizukuOrRootReady: Boolean,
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
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = appText(
                        "أندرويد 13 وما فوق يقفل خيار «الوصول للاستخدام» تلقائياً لأي تطبيق مثبّت بصيغة APK من خارج المتجر. لفك القفل خلال 5 ثوانٍ:",
                        "Android 13+ locks Usage Access for sideloaded APKs by default. Unlock it in 5 seconds:"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = tc.mutedText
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
                            text = appText("1) اضغط «فتح معلومات التطبيق» بالأسفل", "1) Tap Open App Info below"),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = appText(
                                "2) اضغط النقاط الثلاث (⋮) أعلى الشاشة أو مرّر للأسفل واختر «السماح بالإعدادات المحظورة»",
                                "2) Tap the 3-dots menu (⋮) or scroll down and tap \"Allow restricted settings\""
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = appText("3) ارجع وافتح «الوصول للاستخدام» وسيُفعل الزر فوراً!", "3) Return to Usage Access and the toggle will work!"),
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.ramAccent
                        )
                    }
                }

                Button(
                    onClick = onOpenAppInfo,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("restricted_open_app_info_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = tc.cpuAccent)
                ) {
                    Icon(Icons.Rounded.SettingsApplications, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(appText("1. فتح معلومات التطبيق (فك الحظر)", "1. Open App Info (Unlock)"))
                }

                FilledTonalButton(
                    onClick = onOpenUsageAccessDirect,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("restricted_open_usage_direct_button")
                ) {
                    Icon(Icons.Rounded.DataUsage, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(appText("2. الانتقال إلى الوصول للاستخدام", "2. Go to Usage Access"))
                }

                if (isShizukuOrRootReady) {
                    OutlinedButton(
                        onClick = onAutoUnlockWithBridge,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(appText("فك الحظر تلقائياً عبر Shizuku / Root", "Auto-Unlock via Shizuku / Root"))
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
    onOpenDeveloperOptions: () -> Unit,
    onOpenRootManager: () -> Unit,
    onDismiss: () -> Unit
) {
    if (!isOpen) return
    val tc = LocalTelemetryColors.current
    var pairingCode by remember { mutableStateOf("") }
    var manualPort by remember { mutableStateOf("") }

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
                    text = appText("المحرك اللاسلكي ومساعد الروت", "Built-In ADB & Root Assistant"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Live mDNS Discovery & Key Fingerprint Panel
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = tc.cpuAccent.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, tc.cpuAccent.copy(alpha = 0.35f)),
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
                        placeholder = { Text(adbState.pairingPort?.toString() ?: "37000") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("builtin_adb_port_input")
                    )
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
                            text = if (adbState.isDiscovering) appText("جاري البحث...", "Scanning...") else appText("فحص المنافذ", "Scan Ports"),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = { onPairAndConnect(pairingCode, manualPort.toIntOrNull()) },
                        enabled = !adbState.isConnectingInProgress,
                        colors = ButtonDefaults.buttonColors(containerColor = tc.ramAccent),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("builtin_adb_pair_button")
                    ) {
                        Text(appText("إقران وتشغيل", "Pair & Run"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                OutlinedButton(
                    onClick = onOpenDeveloperOptions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.DeveloperMode, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(appText("فتح خيارات المطور (التصحيح اللاسلكي)", "Open Developer Options"))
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
            TextButton(onClick = onDismiss) {
                Text(appText("إغلاق", "Close"))
            }
        }
    )
}
