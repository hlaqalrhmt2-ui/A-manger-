package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AntiLagConfig
import com.example.data.AntiLagMode
import com.example.data.TelemetrySnapshot
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricSmall

@Composable
fun AntiLagBoosterCard(
    telemetry: TelemetrySnapshot,
    antiLagConfig: AntiLagConfig,
    hasNotificationPermission: Boolean,
    isRequestingRoot: Boolean,
    onSetPersistentBackground: (Boolean) -> Unit,
    onSelectMode: (AntiLagMode) -> Unit,
    onSetPeriodicTrim: (Boolean) -> Unit,
    onSetRootTurbo: (Boolean) -> Unit,
    onApplyNow: () -> Unit,
    onRequestRoot: () -> Unit,
    onNotificationPermissionChanged: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current
    val isRoot = telemetry.rootSnapshot.isRootGranted
    val accent = if (antiLagConfig.persistentBackground) tc.ramAccent else tc.storageAccent

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onNotificationPermissionChanged()
        if (granted) {
            onSetPersistentBackground(true)
        }
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (antiLagConfig.persistentBackground) 1.4.dp else 1.dp,
            color = if (antiLagConfig.persistentBackground) tc.ramAccent else tc.cardBorder
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(accent.copy(alpha = 0.10f), Color.Transparent)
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
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoGraph,
                            contentDescription = "محرك السلاسة ومكافحة التقطيع",
                            tint = accent
                        )
                    }
                    Column {
                        Text(
                            text = "محرك السلاسة ومواجهة التقطيع",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "يعمل بالخلفية حتى بعد إغلاق التطبيق على جميع الأجهزة",
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.mutedText
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accent.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = if (antiLagConfig.persistentBackground) "نشط بالخلفية" else "جاهز",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Notification Permission Check (Android 13+) for persistent background control bar
            if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = tc.batteryAccent.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, tc.batteryAccent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = tc.batteryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "اسمح بالإشعارات ليظهر إشعار التحكم السريع بالخلفية.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            modifier = Modifier.testTag("antilag_grant_notif_button")
                        ) {
                            Text("سماح")
                        }
                    }
                }
            }

            // Persistent Background Service Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("تشغيل مستمر بالخلفية (حتى لو أُغلق التطبيق)", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "يُبقي خدمة تعزيز السلاسة فعّالة مع إشعار مصغر للتحكم والإيقاف",
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.mutedText
                    )
                }
                Switch(
                    checked = antiLagConfig.persistentBackground,
                    onCheckedChange = { enabled ->
                        if (enabled && !hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        onSetPersistentBackground(enabled)
                    },
                    modifier = Modifier.testTag("antilag_persistent_switch")
                )
            }

            // Anti-Lag Mode Chips
            Text("وضع استقرار الإطارات والأداء", style = MaterialTheme.typography.labelMedium, color = tc.mutedText)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AntiLagMode.entries.forEach { mode ->
                    FilterChip(
                        selected = antiLagConfig.mode == mode,
                        onClick = { onSelectMode(mode) },
                        label = {
                            Text(
                                text = mode.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("antilag_mode_${mode.name.lowercase()}")
                    )
                }
            }
            Text(
                text = "• ${antiLagConfig.mode.subtitle}",
                style = MonoMetricSmall,
                color = accent
            )

            HorizontalDivider(color = tc.cardBorder)

            // Periodic RAM & Bloat Trim Toggle (Universal - All Devices)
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
                    Icon(Icons.Rounded.Memory, contentDescription = null, tint = tc.cpuAccent, modifier = Modifier.size(20.dp))
                    Column {
                        Text("تقليص الذاكرة الذكي تلقائياً (كل 12ث أثناء اللعب)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "تنظيف وتقليص العمليات المنافسة عبر المحرك اللاسلكي / Root / النظام بدون استهلاك بطارية",
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.mutedText
                        )
                    }
                }
                Switch(
                    checked = antiLagConfig.periodicTrimEnabled,
                    onCheckedChange = onSetPeriodicTrim,
                    modifier = Modifier.testTag("antilag_periodic_trim_switch")
                )
            }

            // Root CPU & GPU Governor Turbo Toggle + Status Badge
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
                    Icon(Icons.Rounded.Speed, contentDescription = null, tint = tc.storageAccent, modifier = Modifier.size(20.dp))
                    Column {
                        Text("ضبط تردد CPU و GPU بالروت", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = if (isRoot) {
                                "Root نشط • الحاكم الحالي: ${telemetry.rootSnapshot.cpuGovernor.ifBlank { "schedutil" }}"
                            } else {
                                "الوضع الشامل يعمل تلقائياً بدون روت — فعّل الروت للتحكم المباشر بالتردد"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isRoot) tc.ramAccent else tc.mutedText
                        )
                    }
                }
                if (isRoot) {
                    Switch(
                        checked = antiLagConfig.rootTurboEnabled,
                        onCheckedChange = onSetRootTurbo,
                        modifier = Modifier.testTag("antilag_root_turbo_switch")
                    )
                } else {
                    TextButton(
                        onClick = onRequestRoot,
                        enabled = !isRequestingRoot,
                        modifier = Modifier.testTag("antilag_request_root_button")
                    ) {
                        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("روت")
                    }
                }
            }

            // Immediate Apply & Boost Button
            Button(
                onClick = onApplyNow,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("antilag_apply_now_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = if (antiLagConfig.persistentBackground) MaterialTheme.colorScheme.onPrimary else Color.White
                )
            ) {
                Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("تطبيق وتهيئة السلاسة الآن")
            }
        }
    }
}
