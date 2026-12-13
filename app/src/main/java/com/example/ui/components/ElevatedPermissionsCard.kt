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

@Composable
fun ElevatedPermissionsCard(
    status: PrivilegeStatusSnapshot,
    adbCommand: String,
    isRequestingRoot: Boolean,
    onRequestRoot: () -> Unit,
    onRequestShizuku: () -> Unit,
    onOpenShizukuApp: () -> Unit,
    onOpenDeveloperSettings: () -> Unit,
    onOpenUsageSettings: () -> Unit,
    onOpenRestrictedAppInfo: () -> Unit,
    onCopyAdbCommand: () -> Unit,
    onEnableFreeform: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current
    val tierColor = when (status.activeTier) {
        PrivilegeTier.ROOT_SU -> tc.ramAccent
        PrivilegeTier.SHIZUKU_ADB -> tc.cpuAccent
        PrivilegeTier.USAGE_WATCHER -> tc.batteryAccent
        PrivilegeTier.STANDARD -> tc.mutedText
    }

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
                            text = appText("جسر الصلاحيات المدمج (Shizuku / Root)", "Built-in Shizuku & Root Bridge"),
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

            // 1. Built-in Shizuku Auto-Bridge
            PrivilegeRowItem(
                icon = Icons.Rounded.Terminal,
                title = appText("جسر Shizuku مدمج تلقائياً", "Auto-Bundled Shizuku Bridge"),
                subtitle = when {
                    status.isShizukuBinderAlive && status.isShizukuPermissionGranted ->
                        appText("متصل تلقائياً • يفرّغ الرام ويفك قفل الإعداد المحظور", "Auto-connected • Unlocks Restricted Settings & trims RAM")
                    status.isShizukuBinderAlive ->
                        appText("تم رصد خدمة Shizuku/Sui! اضغط لتفعيل الربط التلقائي", "Shizuku service detected! Tap to connect automatically")
                    status.isShizukuInstalled ->
                        appText("Shizuku مثبت — شغّله من تصحيح الأخطاء اللاسلكي وسيعمل تلقائياً", "Shizuku installed — start via Wireless Debugging")
                    else ->
                        appText("مكوّن الربط مدمج داخل A Manager — نزّل خدمة Shizuku بضغطة واحدة", "Bridge client built in — download Shizuku daemon APK in 1 tap")
                },
                isActive = status.isShizukuBinderAlive && status.isShizukuPermissionGranted,
                accent = tc.cpuAccent,
                actionLabel = when {
                    status.isShizukuBinderAlive && status.isShizukuPermissionGranted -> appText("متصل", "Active")
                    status.isShizukuBinderAlive -> appText("ربط الآن", "Connect")
                    status.isShizukuInstalled -> appText("تشغيل", "Open")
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

            if (!status.isShizukuBinderAlive && !status.isRootGranted) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenDeveloperSettings,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .testTag("open_dev_wireless_adb_button")
                    ) {
                        Icon(Icons.Rounded.DeveloperMode, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(appText("خيارات المطور (ADB)", "Developer Options"), maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                    }
                }
            }

            HorizontalDivider(color = tc.cardBorder)

            // 2. Usage Stats Smart Watcher + Android 13+ Restricted Settings Fix
            PrivilegeRowItem(
                icon = Icons.Rounded.DataUsage,
                title = appText("إحصاءات الاستخدام (اختياري)", "Usage Stats (Optional)"),
                subtitle = when {
                    status.isUsageWatcherEnabled ->
                        appText("نشط • يرصد الألعاب وحجم الكاش تلقائياً", "Active • Auto-detects games & app caches")
                    status.isRestrictedSettingsLikely ->
                        appText("إذا ظهر «يتحكّم فيه إعداد محظور»، افتح معلومات التطبيق -> ⋮ -> السماح بالإعدادات المحظورة", "If blocked by Restricted Settings: App Info -> ⋮ -> Allow restricted settings")
                    else ->
                        appText("اختياري — كل أدوات تنظيف الرام والنافذة المصغرة تعمل بدونه", "Optional — RAM cleaner & Device Status popup work without it")
                },
                isActive = status.isUsageWatcherEnabled,
                accent = tc.batteryAccent,
                actionLabel = if (status.isUsageWatcherEnabled) appText("مفعل", "Active") else appText("فك وتفعيل", "Unlock"),
                testTag = "privilege_usage_watcher_button",
                onAction = onOpenUsageSettings
            )

            HorizontalDivider(color = tc.cardBorder)

            // 3. Root (su) Access
            PrivilegeRowItem(
                icon = Icons.Rounded.AdminPanelSettings,
                title = appText("صلاحية الروت (Root / su)", "Root Superuser (su)"),
                subtitle = when {
                    status.isRootGranted -> appText("ممنوح • تنظيف نواة + فك الحظر التلقائي", "Granted • Kernel drop_caches & auto unlock")
                    status.isRootAvailable -> appText("تم رصد su — اضغط لطلب الصلاحية وتفعيلها أوتوماتيكياً", "su binary found — tap to grant automatically")
                    else -> appText("الجهاز غير مروت — استخدم الجسر أو التنظيف المدمج", "No root — use built-in engine or Shizuku")
                },
                isActive = status.isRootGranted,
                accent = tc.ramAccent,
                actionLabel = when {
                    status.isRootGranted -> appText("مفعل", "Active")
                    isRequestingRoot -> appText("فحص...", "Wait...")
                    else -> appText("طلب روت", "Request")
                },
                testTag = "privilege_root_button",
                onAction = onRequestRoot
            )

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
                        text = appText("أمر ADB لفك الإعداد المحظور والنوافذ الحرة دفعة واحدة:", "One-line ADB command to unlock Restricted Settings & Freeform:"),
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
