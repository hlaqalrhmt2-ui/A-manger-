package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ManagedAppInfo
import com.example.ui.components.AppIconImage
import com.example.ui.localization.appText
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricSmall

/**
 * Pure OS-Level Split-Screen & Freeform Window Hub.
 * Intentionally avoids any fake in-app cloned panes: every launch targets Android's
 * real Freeform windowing mode, adjacent multi-window split, or Developer Options flags.
 */
@Composable
fun OsMultiWindowHubScreen(
    apps: List<ManagedAppInfo>,
    isShellPrivileged: Boolean,
    onEnableFreeformFlags: () -> Unit,
    onLaunchFreeformApp: (String) -> Unit,
    onLaunchSplitAdjacent: (String) -> Unit,
    onOpenFloatingOverlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tc = LocalTelemetryColors.current
    var searchQuery by remember { mutableStateOf("") }

    val freeformEnabled = remember(isShellPrivileged) {
        runCatching {
            Settings.Global.getInt(context.contentResolver, "enable_freeform_support", 0) == 1
        }.getOrDefault(false)
    }
    val forceResizable = remember(isShellPrivileged) {
        runCatching {
            Settings.Global.getInt(context.contentResolver, "force_resizable_activities", 0) == 1
        }.getOrDefault(false)
    }

    val launchableApps = remember(apps, searchQuery) {
        val base = apps.filter { !it.isSystemApp && it.packageName != context.packageName }
            .ifEmpty { apps.filter { it.packageName != context.packageName } }
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) base else base.filter {
            it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 86.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("os_multiwindow_hub_screen"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 110.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header + OS Capability Status
        item(span = { GridItemSpan(maxLineSpan) }) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, (if (freeformEnabled) tc.ramAccent else tc.batteryAccent).copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    (if (freeformEnabled) tc.ramAccent else tc.cpuAccent).copy(alpha = 0.14f),
                                    Color.Transparent
                                )
                            )
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(tc.ramAccent.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Splitscreen,
                                contentDescription = appText("تقسيم الشاشة على مستوى النظام", "OS Multi-Window"),
                                tint = tc.ramAccent
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = appText("تقسيم النظام والنوافذ الحرة الحقيقية", "Real OS Split & Freeform"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = appText(
                                    "لا نوافذ مكررة داخل التطبيق — يفتح التطبيقات مباشرة كنوافذ أندرويد منبثقة حرة أو مقسمة على النظام.",
                                    "No fake cloned panes — opens real Android Freeform popup windows and system split-screen."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = tc.mutedText
                            )
                        }
                    }

                    // Live OS Flags Status Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OsFlagPill(
                            label = appText("النوافذ الحرة", "Freeform"),
                            enabled = freeformEnabled,
                            modifier = Modifier.weight(1f)
                        )
                        OsFlagPill(
                            label = appText("فرض تغيير الحجم", "Force Resize"),
                            enabled = forceResizable,
                            modifier = Modifier.weight(1f)
                        )
                        OsFlagPill(
                            label = appText("صلاحية Shell", "Shell"),
                            enabled = isShellPrivileged,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Primary OS Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onEnableFreeformFlags,
                            colors = ButtonDefaults.buttonColors(containerColor = tc.ramAccent),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("os_enable_freeform_button")
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isShellPrivileged) appText("تفعيل تلقائي", "Auto Enable") else appText("تفعيل بالنظام", "Enable Flags"),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("os_open_dev_options_button")
                        ) {
                            Icon(Icons.Rounded.DeveloperMode, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = appText("خيارات المطور", "Dev Options"),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onOpenFloatingOverlay,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("os_open_floating_overlay_button")
                    ) {
                        Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(16.dp), tint = tc.cpuAccent)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = appText("تشغيل النافذة العائمة فوق كل التطبيقات", "Start Floating Mini-Window Overlay"),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (!freeformEnabled) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = tc.batteryAccent.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, tc.batteryAccent.copy(alpha = 0.40f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = tc.batteryAccent, modifier = Modifier.size(18.dp))
                                Text(
                                    text = appText(
                                        "لتقسيم أي تطبيقين على النظام: فعّل «تفعيل النوافذ الحرة» و«فرض إمكانية تغيير حجم الأنشطة» في أسفل خيارات المطور ثم أعد تشغيل الهاتف (أو فعّلهما تلقائياً عبر المحرك اللاسلكي). كما يمكنك التقسيم فوراً عبر زر التطبيقات الأخيرة (Recents) → اضغط أيقونة التطبيق → تقسيم الشاشة.",
                                        "To split any two apps on Android: turn ON 'Enable freeform windows' & 'Force activities to be resizable' inside Developer Options and reboot (or auto-enable via Wireless ADB). You can also split immediately from Android Recents → tap app icon → Split screen."
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // App Picker Section Header + Search
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = appText(
                        "اختر تطبيقاً لفتحه كنافذة حرة منبثقة على النظام",
                        "Tap an app to launch in a real OS Freeform window"
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    placeholder = { Text(appText("ابحث في تطبيقات الجهاز...", "Search installed apps...")) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("os_split_app_search")
                )
            }
        }

        if (launchableApps.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = appText("لا توجد تطبيقات مطابقة", "No matching apps"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tc.mutedText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            }
        } else {
            items(launchableApps, key = { it.packageName }) { app ->
                Surface(
                    onClick = { onLaunchFreeformApp(app.packageName) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, tc.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 96.dp)
                        .testTag("os_freeform_app_${app.packageName}")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            AppIconImage(drawable = app.icon, contentDescription = app.appName, size = 44.dp)
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = tc.ramAccent.copy(alpha = 0.92f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PictureInPictureAlt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier
                                        .padding(2.dp)
                                        .size(11.dp)
                                )
                            }
                        }
                        Text(
                            text = app.appName,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OsFlagPill(
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current
    val accent = if (enabled) tc.ramAccent else tc.mutedText
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (enabled) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MonoMetricSmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
