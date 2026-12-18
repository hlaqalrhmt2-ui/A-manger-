package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ManagedAppInfo
import com.example.ui.localization.appText
import com.example.ui.theme.LocalTelemetryColors

@Composable
fun SplitScreenStudioCard(
    apps: List<ManagedAppInfo>,
    isShellPrivileged: Boolean,
    onLaunchDevOptionsSplitScreen: () -> Unit,
    onForceEnableSplitScreen: () -> Unit,
    onLaunchTwoApps: (String, String) -> Unit,
    onOpenInAppMiniBrowser: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current
    var showAppPicker by remember { mutableStateOf(false) }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, tc.cardBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("split_screen_studio_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = tc.ramAccent.copy(alpha = 0.16f),
                    modifier = Modifier.size(42.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureInPictureAlt,
                        contentDescription = null,
                        tint = tc.ramAccent,
                        modifier = Modifier
                            .padding(10.dp)
                            .size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = appText("مركز تقسيم الشاشة والنوافذ الحرة", "Split-Screen & Freeform Studio"),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = appText(
                            "تشغيل التطبيقات وخيارات المطور معاً، وإتاحة تقسيم الشاشة للأجهزة غير المدعومة",
                            "Run apps & Developer Options side-by-side, force-enable split screen on budget ROMs"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.mutedText
                    )
                }
            }

            // Quick Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onLaunchDevOptionsSplitScreen,
                    colors = ButtonDefaults.buttonColors(containerColor = tc.ramAccent),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("split_screen_dev_options_button")
                ) {
                    Icon(Icons.Rounded.DeveloperMode, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(appText("خيارات المطور (شاشة مقسمة)", "Dev Options (Split)"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                FilledTonalButton(
                    onClick = onForceEnableSplitScreen,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = tc.cpuAccent.copy(alpha = 0.16f),
                        contentColor = tc.cpuAccent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("force_split_screen_button")
                ) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(appText("فرض تفعيل تقسيم الشاشة", "Force Split Screen"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenInAppMiniBrowser,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("split_screen_floating_window_button")
                ) {
                    Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(16.dp), tint = tc.batteryAccent)
                    Spacer(Modifier.width(6.dp))
                    Text(appText("النافذة العائمة (بديل التقسيم)", "Floating Window Alternative"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = { showAppPicker = true },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("split_screen_dual_app_button")
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(appText("مشغل تطبيقين معاً", "Dual App Launcher"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            // Info banner explaining how to force enable split screen on devices where manufacturer disabled it
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, tc.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = appText("💡 لهواتف شاومي، سامسونج، إنفينيكس وتكنو التي لا تظهر فيها ميزة التقسيم:", "💡 For phones where manufacturer hidden Split Screen:"),
                        style = MaterialTheme.typography.labelSmall,
                        color = tc.ramAccent
                    )
                    Text(
                        text = appText(
                            "اضغط على «فرض تفعيل تقسيم الشاشة»، ثم ادخل لخيارات المطور في الأسفل وفعّل «فرض إمكانية تغيير حجم الأنشطة» (Force activities to be resizable) و«تفعيل النوافذ الحرة» (Enable freeform windows). ستعمل ميزة تقسيم الشاشة فوراً لجميع التطبيقات بدون قيود!",
                            "Tap 'Force Split Screen' and enable 'Force activities to be resizable' + 'Enable freeform windows' at the bottom of Developer Options to unlock split-screen across all apps!"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.mutedText
                    )
                }
            }
        }
    }

    if (showAppPicker) {
        val nonSystem = remember(apps) { apps.filter { !it.isSystemApp } }
        var selectedFirst by remember { mutableStateOf<String?>(null) }

        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showAppPicker = false },
            title = {
                Text(
                    text = if (selectedFirst == null) {
                        appText("اختر التطبيق الأول للتقسيم", "Select First App for Split Screen")
                    } else {
                        appText("اختر التطبيق الثاني للتقسيم", "Select Second App for Split Screen")
                    }
                )
            },
            text = {
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(nonSystem, key = { it.packageName }) { app ->
                        Surface(
                            onClick = {
                                val first = selectedFirst
                                if (first == null) {
                                    selectedFirst = app.packageName
                                } else {
                                    onLaunchTwoApps(first, app.packageName)
                                    showAppPicker = false
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AppIconImage(drawable = app.icon, contentDescription = app.appName, size = 32.dp)
                                Text(
                                    text = app.appName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { showAppPicker = false }) {
                    Text(appText("إلغاء", "Cancel"))
                }
            }
        )
    }
}
