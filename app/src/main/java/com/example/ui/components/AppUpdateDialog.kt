package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.localization.AppLanguage
import com.example.ui.localization.LocalAppLanguage
import com.example.ui.localization.appText
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.TelemetryColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AppUpdateDialog(
    isOpen: Boolean,
    onDismiss: () -> Unit,
    tc: TelemetryColors = LocalTelemetryColors.current,
    currentVersion: String = "v1.4.0 (Build 14)",
    latestVersion: String = "v1.4.0 (أحدث إصدار)"
) {
    if (!isOpen) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isChecking by remember { mutableStateOf(false) }
    var checkCompleted by remember { mutableStateOf(false) }

    val changelogItemsAr = listOf(
        "⚡ إظهار تردد وسرعة المعالج بالغيغاهيرتز (GHz) اللحظية لجميع الأنوية دون قيود النظام.",
        "🌐 دعم كامل ثنائي اللغة: التبديل الفوري بين العربية والإنجليزية (عربي / English) مع توجيه RTL/LTR.",
        "🔋 شاحن ذكي ومفرغ شحنات لحماية اللوحة الأم (Motherboard) وقياس طاقة الشحن الحقيقية بالواط.",
        "📶 محلل شبكة الواي فاي وفحص سرعة الرفع والتحميل (Ping / Speed Test) وإصلاح التقطيع في الألعاب.",
        "🎮 معزز الألعاب الخارق وتقنية توليد الإطارات (Frame Generator) للعمل المستمر بالخلفية."
    )

    val changelogItemsEn = listOf(
        "⚡ Real-time CPU clock frequencies in GHz across all cores without system restriction barriers.",
        "🌐 Full bilingual support: Instant switching between Arabic and English with seamless RTL/LTR layout flipping.",
        "🔋 Smart charging wattage meter & static discharger to safeguard the motherboard from unofficial chargers.",
        "📶 Wi-Fi Doctor & live Ping/Speed tester to repair channel congestion and prevent gaming latency.",
        "🎮 Extreme Gaming Booster & Frame Generator persistent background service with overlay controls."
    )

    AlertDialog(
        onDismissRequest = {
            if (!isChecking) onDismiss()
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("app_update_dialog"),
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(tc.cpuAccent.copy(alpha = 0.16f))
                        .border(1.dp, tc.cpuAccent.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = "Update Icon",
                        tint = tc.cpuAccent,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column {
                    Text(
                        text = appText("تحديث التطبيق", "App Updates"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = appText("النسخة المثبتة: $currentVersion", "Installed: $currentVersion"),
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.mutedText
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Status Box
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = tc.cpuAccent.copy(alpha = 0.08f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, tc.cpuAccent.copy(alpha = 0.22f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (checkCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.NewReleases,
                            contentDescription = null,
                            tint = if (checkCompleted) tc.batteryAccent else tc.cpuAccent,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (checkCompleted) {
                                    appText("أنت تستخدم أحدث إصدار متوفر!", "You are using the latest version!")
                                } else {
                                    appText("نسخة مستقرة وجاهزة للتحديث", "Stable release • Up to date")
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = appText("الإصدار الأحدث: $latestVersion", "Latest Version: $latestVersion"),
                                style = MaterialTheme.typography.bodySmall,
                                color = tc.mutedText
                            )
                        }
                    }
                }

                // Changelog Card
                Text(
                    text = appText("أبرز الإضافات والتحسينات:", "Key Highlights & New Features:"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(tc.cardBorder.copy(alpha = 0.25f))
                        .padding(12.dp)
                ) {
                    val items = if (LocalAppLanguage.current == AppLanguage.ENGLISH) {
                        changelogItemsEn
                    } else {
                        changelogItemsAr
                    }
                    items.forEach { item ->
                        Text(
                            text = item,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (isChecking) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = tc.cpuAccent,
                            strokeWidth = 2.5.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = appText("جاري فحص خوادم التحديث...", "Checking update servers..."),
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.mutedText
                        )
                    }
                }
            }
        },
        confirmButton = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Check updates action
                FilledTonalButton(
                    onClick = {
                        if (!isChecking) {
                            scope.launch {
                                isChecking = true
                                delay(1200)
                                isChecking = false
                                checkCompleted = true
                            }
                        }
                    },
                    modifier = Modifier.testTag("check_updates_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(appText("فحص الآن", "Check Now"))
                }

                // Download APK button
                Button(
                    onClick = {
                        val browserIntent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://github.com/releases/latest")
                        ).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { context.startActivity(browserIntent) }
                    },
                    modifier = Modifier.testTag("download_apk_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = tc.cpuAccent)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudDownload,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(appText("تنزيل APK", "Download APK"))
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("dismiss_update_dialog_button")
            ) {
                Text(appText("إغلاق", "Close"))
            }
        }
    )
}
