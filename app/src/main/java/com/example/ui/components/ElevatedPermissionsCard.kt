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
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VerifiedUser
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
    onOpenAccessibilitySettings: () -> Unit,
    onCopyAdbCommand: () -> Unit,
    onEnableFreeform: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current
    val tierColor = when (status.activeTier) {
        PrivilegeTier.ROOT_SU -> tc.ramAccent
        PrivilegeTier.SHIZUKU_ADB -> tc.cpuAccent
        PrivilegeTier.ACCESSIBILITY_AUTOMATION -> tc.batteryAccent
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
                            text = appText("مركز الصلاحيات المتقدمة (بدون روت / روت)", "Elevated System Access Hub"),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = appText(
                                "المستوى النشط: ${status.activeTier.titleAr}",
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

            // 1. Shizuku / ADB Shell Bridge (Root-level commands WITHOUT root)
            PrivilegeRowItem(
                icon = Icons.Rounded.Terminal,
                title = appText("جسر Shizuku (صلاحيات النظام بدون روت)", "Shizuku Shell Bridge (No Root)"),
                subtitle = when {
                    status.isShizukuBinderAlive && status.isShizukuPermissionGranted ->
                        appText("متصل • ينفذ مسح الكاش الشامل، إيقاف الخلفية، وضبط الألعاب", "Connected • Deep cache trim, force-stop & game tuning")
                    status.isShizukuBinderAlive ->
                        appText("Shizuku يعمل! اضغط لمنح الإذن الآن", "Shizuku running! Tap to authorize")
                    status.isShizukuInstalled ->
                        appText("Shizuku مثبت — شغّل الخدمة عبر تصحيح الأخطاء اللاسلكي", "Shizuku installed — start via Wireless Debugging")
                    else ->
                        appText("يمكّن إغلاق التطبيقات ومسح الكاش وFreeform بدون روت", "Enables force-stop, global cache trim & Freeform without root")
                },
                isActive = status.isShizukuBinderAlive && status.isShizukuPermissionGranted,
                accent = tc.cpuAccent,
                actionLabel = when {
                    status.isShizukuBinderAlive && status.isShizukuPermissionGranted -> appText("مفعل", "Active")
                    status.isShizukuBinderAlive -> appText("منح الإذن", "Grant")
                    status.isShizukuInstalled -> appText("فتح Shizuku", "Open")
                    else -> appText("تثبيت", "Install")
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

            HorizontalDivider(color = tc.cardBorder)

            // 2. Accessibility Auto-Cleaner & Foreground Watcher
            PrivilegeRowItem(
                icon = Icons.Rounded.AccessibilityNew,
                title = appText("الكاشف الذكي والأتمتة (إمكانية الوصول)", "Smart Watcher & Auto-Cleaner"),
                subtitle = if (status.isAccessibilityEnabled) {
                    appText("نشط • يكتشف الألعاب والتطبيقات تلقائياً ويمسح الكاش آلياً", "Active • Auto-detects apps/games & cleans cache")
                } else {
                    appText("لإظهار شريط الأدوات تلقائياً ومسح كاش التطبيقات بضغطة واحدة", "Auto app/game bar + 1-tap automated cache cleaner")
                },
                isActive = status.isAccessibilityEnabled,
                accent = tc.batteryAccent,
                actionLabel = if (status.isAccessibilityEnabled) appText("مفعل", "Active") else appText("تفعيل", "Enable"),
                testTag = "privilege_accessibility_button",
                onAction = onOpenAccessibilitySettings
            )

            HorizontalDivider(color = tc.cardBorder)

            // 3. Root (su) Access
            PrivilegeRowItem(
                icon = Icons.Rounded.AdminPanelSettings,
                title = appText("صلاحية الروت (Root / su)", "Root Superuser (su)"),
                subtitle = when {
                    status.isRootGranted -> appText("ممنوح • تحكم كامل بالتردد والذاكرة والحرارة", "Granted • Full kernel governor & memory control")
                    status.isRootAvailable -> appText("تم رصد su على الجهاز — اضغط لطلب الإذن", "su binary found — tap to request permission")
                    else -> appText("الجهاز غير مروت — استخدم Shizuku أو الأتمتة أعلاه", "No root binary — use Shizuku or Accessibility above")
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

            // 4. ADB Wireless Command + Freeform Enabler Strip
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
                        text = appText("أمر ADB لتفعيل وضع النوافذ الحرة والصلاحيات المتقدمة:", "ADB command for Freeform & elevated system access:"),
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
                            Text(appText("تفعيل Freeform", "Enable Freeform"), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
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
