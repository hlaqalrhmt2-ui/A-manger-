package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderDelete
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.JunkCategoryGroup
import com.example.data.JunkCategoryType
import com.example.data.JunkScanItem
import com.example.ui.components.AppIconImage
import com.example.ui.formatBytes
import com.example.ui.formatPercent
import com.example.ui.localization.appText
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricLarge
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.MonoMetricSmall
import com.example.viewmodel.SystemPulseUiState
import kotlin.math.roundToInt

@Composable
fun CleanerScreen(
    uiState: SystemPulseUiState,
    onRunScan: () -> Unit,
    onExecuteSelectedClean: () -> Unit,
    onToggleCategorySelection: (JunkCategoryType) -> Unit,
    onToggleCategoryExpanded: (JunkCategoryType) -> Unit,
    onToggleItemSelection: (String) -> Unit,
    onApplySelectionPreset: (String) -> Unit,
    onRunGuidedCacheClean: () -> Unit,
    onAutoActivatePrivilegeEngine: () -> Unit,
    onScanUserFolder: (Uri) -> Unit,
    onOpenUsageSettings: () -> Unit,
    onOpenAppSystemInfo: (String) -> Unit,
    onOpenSystemStorage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current
    val t = uiState.telemetry
    val scan = uiState.cleanScan
    val priv = uiState.privilegeStatus
    val hasDeepShell = priv.isRootGranted || priv.isAdbEngineConnected

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            onScanUserFolder(uri)
        }
    }

    val isBusy = scan.isScanning || scan.isCleaning

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = appText("الفحص العميق وتنظيف المهملات", "Deep Junk & Cache Cleaner"),
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = appText(
                            "فحص مصنّف مع اختيار يدوي لكل فئة أو ملف آمن",
                            "Categorized scan with manual checkbox control per item"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.mutedText
                    )
                }
                IconButton(
                    onClick = onRunScan,
                    enabled = !isBusy,
                    modifier = Modifier.testTag("rescan_storage_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = appText("إعادة الفحص العميق", "Rescan storage"))
                }
            }
        }

        // Animated Junk Cleaner Hero Radar + Progress Card
        item {
            JunkScannerHeroCard(
                isBusy = isBusy,
                isScanning = scan.isScanning,
                isCleaning = scan.isCleaning,
                progress = scan.cleanProgress,
                phaseLabel = scan.scanPhaseLabel,
                selectedBytes = scan.totalSelectedBytes,
                totalFoundBytes = scan.totalFoundBytes,
                storagePercent = t.storagePercent,
                storageUsedBytes = t.storageUsedBytes,
                storageTotalBytes = t.storageTotalBytes,
                storageFreeBytes = t.storageFreeBytes,
                showCelebration = scan.showCelebration,
                lastCleanedBytes = scan.lastCleanedBytes,
                lastFreedRamBytes = scan.lastFreedRamBytes,
                lastTrimmedCount = scan.lastTrimmedCount
            )
        }

        // Manual Preset + Clean CTA + Folder Picker Bar
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, tc.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = appText("خيارات التحديد والتنظيف اليدوي", "Manual Selection & Cleanup"),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = appText(
                                    "المحدد: ${scan.totalSelectedItems} عنصر • ${formatBytes(scan.totalSelectedBytes)}",
                                    "Selected: ${scan.totalSelectedItems} items • ${formatBytes(scan.totalSelectedBytes)}"
                                ),
                                style = MonoMetricSmall,
                                color = tc.ramAccent
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (hasDeepShell) tc.ramAccent.copy(alpha = 0.16f) else tc.batteryAccent.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = if (hasDeepShell) "${priv.activeTier.badge} OK"
                                else if (t.isLowRamDevice) "Android Go"
                                else appText("الوضع الآمن", "Safe Mode"),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hasDeepShell) tc.ramAccent else tc.batteryAccent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Selection presets
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = false,
                            onClick = { onApplySelectionPreset("SAFE") },
                            label = { Text(appText("تحديد الآمن فقط", "Safe Only")) },
                            modifier = Modifier.testTag("preset_safe_button")
                        )
                        FilterChip(
                            selected = false,
                            onClick = { onApplySelectionPreset("ALL") },
                            label = { Text(appText("تحديد الكل", "Select All")) },
                            modifier = Modifier.testTag("preset_all_button")
                        )
                        FilterChip(
                            selected = false,
                            onClick = { onApplySelectionPreset("NONE") },
                            label = { Text(appText("إلغاء التحديد", "Clear All")) },
                            modifier = Modifier.testTag("preset_none_button")
                        )
                    }

                    // RAM quick gauge inside Cleaner
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { (t.ramPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = if (t.ramPercent >= 82f) tc.dangerAccent else tc.ramAccent,
                            trackColor = tc.gridLine
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = appText(
                                    "الرام: ${formatBytes(t.ramUsedBytes)} / ${formatBytes(t.ramTotalBytes)}",
                                    "RAM: ${formatBytes(t.ramUsedBytes)} / ${formatBytes(t.ramTotalBytes)}"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = tc.mutedText
                            )
                            Text(
                                text = appText("متاح ${formatBytes(t.ramAvailableBytes)}", "Free ${formatBytes(t.ramAvailableBytes)}"),
                                style = MonoMetricSmall,
                                color = tc.ramAccent
                            )
                        }
                    }

                    Button(
                        onClick = onExecuteSelectedClean,
                        enabled = !isBusy && scan.totalSelectedItems > 0,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("execute_clean_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tc.ramAccent,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.5.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(if (scan.isCleaning) appText("جاري تنظيف المحدد...", "Cleaning selected...") else appText("جاري الفحص العميق...", "Scanning..."))
                        } else {
                            Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = appText(
                                    "تنظيف المحدد الآن (${formatBytes(scan.totalSelectedBytes)})",
                                    "Clean Selected (${formatBytes(scan.totalSelectedBytes)})"
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (!hasDeepShell && scan.heavyCacheApps.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onRunGuidedCacheClean,
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("guided_cache_clean_button")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp), tint = tc.cpuAccent)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = appText(
                                    "تنظيف سريع لكاش ${scan.heavyCacheApps.size} تطبيق (${formatBytes(scan.externalAppCacheBytes)})",
                                    "Guided cache clean (${scan.heavyCacheApps.size} apps)"
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { folderPickerLauncher.launch(null) },
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("scan_folder_saf_button")
                        ) {
                            Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(appText("فحص مجلد / Downloads", "Scan Folder (SAF)"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (!hasDeepShell) {
                            OutlinedButton(
                                onClick = onAutoActivatePrivilegeEngine,
                                enabled = !isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("cleaner_connect_adb_button")
                            ) {
                                Icon(Icons.Rounded.Storage, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(appText("تفعيل المحرك اللاسلكي", "Auto-Pair ADB"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        } else {
                            OutlinedButton(
                                onClick = onOpenSystemStorage,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Storage, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(appText("تخزين النظام", "System Storage"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        // Categorized Junk Groups Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = appText("الفئات المصنّفة (${scan.categories.size})", "Junk Categories (${scan.categories.size})"),
                    style = MaterialTheme.typography.titleMedium
                )
                if (scan.safFolderLabel != null) {
                    Text(
                        text = "SAF: ${scan.safFolderLabel}",
                        style = MonoMetricSmall,
                        color = tc.cpuAccent
                    )
                }
            }
        }

        if (scan.categories.isEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, tc.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = appText(
                            "اضغط زر التحديث بالأعلى أو افحص مجلد Downloads للبحث عن المخلفات والملفات المؤقتة.",
                            "Tap Rescan above or pick Downloads via SAF to detect junk categories."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = tc.mutedText,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(scan.categories, key = { "cat_${it.type.name}" }) { group ->
                JunkCategoryCard(
                    group = group,
                    isBusy = isBusy,
                    onToggleCategory = { onToggleCategorySelection(group.type) },
                    onToggleExpand = { onToggleCategoryExpanded(group.type) },
                    onToggleItem = onToggleItemSelection,
                    onOpenAppSystemInfo = onOpenAppSystemInfo
                )
            }
        }

        // Heavy Cache Apps Section
        item {
            Text(
                text = appText("التطبيقات ذات الذاكرة المؤقتة الكبيرة", "Heavy Cache Applications"),
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (!uiState.hasUsageAccess) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, tc.cpuAccent.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = appText("اكتشف التطبيقات التي تستهلك الجيجابايت", "Inspect Per-App Cache Usage"),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = appText(
                                    "امنح صلاحية «الوصول لبيانات الاستخدام» لعرض حجم الكاش الفعلي وأكبر التطبيقات حجماً.",
                                    "Grant Usage Access to view exact per-app cache sizes."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = tc.mutedText
                            )
                        }
                        TextButton(onClick = onOpenUsageSettings) {
                            Text(appText("تفعيل", "Grant"))
                        }
                    }
                }
            }
        } else {
            if (scan.heavyCacheApps.isEmpty()) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, tc.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = appText("ممتاز! لا توجد تطبيقات بملفات كاش ضخمة حالياً.", "Great! No heavy-cache apps detected."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = tc.ramAccent,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                items(scan.heavyCacheApps, key = { "cache_${it.packageName}" }) { app ->
                    Surface(
                        onClick = { onOpenAppSystemInfo(app.packageName) },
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
                            AppIconImage(drawable = app.icon, contentDescription = app.appName, size = 40.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.appName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = appText(
                                        "كاش: ${formatBytes(app.cacheBytes)} • اضغط لمسح التخزين المؤقت",
                                        "Cache: ${formatBytes(app.cacheBytes)} • Tap to clear"
                                    ),
                                    style = MonoMetricSmall,
                                    color = tc.storageAccent
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.OpenInNew,
                                contentDescription = appText("فتح إعدادات التخزين", "Open storage settings"),
                                tint = tc.mutedText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (scan.largeApps.isNotEmpty()) {
                item {
                    Text(
                        text = appText("أكبر التطبيقات استهلاكاً للمساحة", "Largest Installed Apps"),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(scan.largeApps, key = { "large_${it.packageName}" }) { app ->
                    Surface(
                        onClick = { onOpenAppSystemInfo(app.packageName) },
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
                            AppIconImage(drawable = app.icon, contentDescription = app.appName, size = 40.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.appName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = appText(
                                        "الإجمالي: ${formatBytes(app.appBytes + app.dataBytes)}",
                                        "Total: ${formatBytes(app.appBytes + app.dataBytes)}"
                                    ),
                                    style = MonoMetricSmall,
                                    color = tc.cpuAccent
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.OpenInNew,
                                contentDescription = appText("إدارة التطبيق", "Manage app"),
                                tint = tc.mutedText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JunkCategoryCard(
    group: JunkCategoryGroup,
    isBusy: Boolean,
    onToggleCategory: () -> Unit,
    onToggleExpand: () -> Unit,
    onToggleItem: (String) -> Unit,
    onOpenAppSystemInfo: (String) -> Unit
) {
    val tc = LocalTelemetryColors.current
    val accent = when (group.type) {
        JunkCategoryType.APP_PRIVATE_CACHE,
        JunkCategoryType.RAM_BACKGROUND -> tc.ramAccent
        JunkCategoryType.INSTALLED_APP_CACHES -> tc.storageAccent
        JunkCategoryType.THUMBNAIL_CACHES -> tc.cpuAccent
        JunkCategoryType.TEMP_AND_LOGS,
        JunkCategoryType.RESIDUAL_AND_EMPTY -> tc.cpuAccent
        JunkCategoryType.OBSOLETE_APKS -> tc.batteryAccent
    }
    val icon: ImageVector = when (group.type) {
        JunkCategoryType.APP_PRIVATE_CACHE -> Icons.Rounded.DeleteSweep
        JunkCategoryType.INSTALLED_APP_CACHES -> Icons.Rounded.Apps
        JunkCategoryType.THUMBNAIL_CACHES -> Icons.Rounded.PhotoLibrary
        JunkCategoryType.TEMP_AND_LOGS -> Icons.Rounded.Description
        JunkCategoryType.OBSOLETE_APKS -> Icons.Rounded.Android
        JunkCategoryType.RESIDUAL_AND_EMPTY -> Icons.Rounded.FolderDelete
        JunkCategoryType.RAM_BACKGROUND -> Icons.Rounded.Memory
    }
    val triState = when {
        group.isAllSelected -> ToggleableState.On
        group.isPartiallySelected -> ToggleableState.Indeterminate
        else -> ToggleableState.Off
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (group.selectedCount > 0) 1.2.dp else 1.dp,
            color = if (group.selectedCount > 0) accent.copy(alpha = 0.55f) else tc.cardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("junk_category_card_${group.type.name.lowercase()}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isBusy) { onToggleExpand() }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TriStateCheckbox(
                    state = triState,
                    onClick = if (!isBusy) onToggleCategory else null,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("cat_check_${group.type.name.lowercase()}")
                )
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = appText(group.type.titleAr, group.type.titleEn),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = (if (group.type.isSafeDefault) tc.ramAccent else tc.batteryAccent).copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = if (group.type.isSafeDefault) appText("آمن تماماً", "Safe") else appText("مراجعة يدوية", "Review"),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (group.type.isSafeDefault) tc.ramAccent else tc.batteryAccent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = "${group.selectedCount}/${group.items.size} • ${formatBytes(group.selectedBytes)} / ${formatBytes(group.totalBytes)}",
                        style = MonoMetricSmall,
                        color = accent
                    )
                }
                IconButton(
                    onClick = onToggleExpand,
                    modifier = Modifier.testTag("cat_expand_${group.type.name.lowercase()}")
                ) {
                    Icon(
                        imageVector = if (group.isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (group.isExpanded) appText("طي الفئة", "Collapse") else appText("توسيع الفئة", "Expand")
                    )
                }
            }

            AnimatedVisibility(visible = group.isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    HorizontalDivider(color = tc.cardBorder)
                    group.items.forEach { item ->
                        JunkItemRow(
                            item = item,
                            accent = accent,
                            enabled = !isBusy,
                            onToggle = { onToggleItem(item.id) },
                            onOpenApp = item.packageName?.takeIf { !item.isPrivilegedCacheTrim && item.shellPath == null }?.let { pkg ->
                                { onOpenAppSystemInfo(pkg) }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun JunkItemRow(
    item: JunkScanItem,
    accent: Color,
    enabled: Boolean,
    onToggle: () -> Unit,
    onOpenApp: (() -> Unit)?
) {
    val tc = LocalTelemetryColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled) {
                if (onOpenApp != null && !item.isSelected) {
                    onOpenApp()
                } else {
                    onToggle()
                }
            }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Checkbox(
            checked = item.isSelected,
            onCheckedChange = if (enabled) { _ -> onToggle() } else null,
            modifier = Modifier.minimumInteractiveComponentSize()
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (item.subtitle.isNotBlank()) {
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = tc.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Text(
            text = formatBytes(item.sizeBytes),
            style = MonoMetricSmall,
            color = if (item.isSelected) accent else tc.mutedText
        )
        if (onOpenApp != null) {
            IconButton(onClick = onOpenApp) {
                Icon(
                    imageVector = Icons.Rounded.OpenInNew,
                    contentDescription = appText("إعدادات التطبيق", "App settings"),
                    tint = tc.mutedText,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun JunkScannerHeroCard(
    isBusy: Boolean,
    isScanning: Boolean,
    isCleaning: Boolean,
    progress: Float,
    phaseLabel: String,
    selectedBytes: Long,
    totalFoundBytes: Long,
    storagePercent: Float,
    storageUsedBytes: Long,
    storageTotalBytes: Long,
    storageFreeBytes: Long,
    showCelebration: Boolean,
    lastCleanedBytes: Long,
    lastFreedRamBytes: Long,
    lastTrimmedCount: Int
) {
    val tc = LocalTelemetryColors.current
    val animatedProgress by animateFloatAsState(
        targetValue = if (isBusy) progress.coerceIn(0f, 1f) else (storagePercent / 100f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "junk_progress"
    )
    val infiniteTransition = rememberInfiniteTransition(label = "radar_sweep")
    val radarAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radar_angle"
    )
    val ringColor = when {
        isCleaning || showCelebration -> tc.ramAccent
        isScanning -> tc.cpuAccent
        storagePercent >= 88f -> tc.dangerAccent
        else -> tc.storageAccent
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (showCelebration) tc.ramAccent.copy(alpha = 0.7f) else tc.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.radialGradient(
                        colors = listOf(ringColor.copy(alpha = 0.14f), Color.Transparent)
                    )
                )
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier.size(106.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = 9.dp.toPx()
                            val inset = stroke / 2f
                            val arcSize = Size(size.width - stroke, size.height - stroke)
                            drawArc(
                                color = tc.gridLine,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = stroke)
                            )
                            if (isBusy) {
                                rotate(radarAngle) {
                                    drawArc(
                                        brush = Brush.sweepGradient(
                                            colors = listOf(Color.Transparent, ringColor.copy(alpha = 0.4f), ringColor)
                                        ),
                                        startAngle = 0f,
                                        sweepAngle = 140f,
                                        useCenter = false,
                                        topLeft = Offset(inset, inset),
                                        size = arcSize,
                                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                                    )
                                }
                            } else {
                                drawArc(
                                    color = ringColor,
                                    startAngle = -90f,
                                    sweepAngle = animatedProgress * 360f,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = arcSize,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (isBusy) {
                                Text(
                                    text = "${(animatedProgress * 100f).roundToInt()}%",
                                    style = MonoMetricMedium,
                                    color = ringColor
                                )
                            } else {
                                Text(
                                    text = formatPercent(storagePercent),
                                    style = MonoMetricLarge,
                                    color = ringColor
                                )
                            }
                            Text(
                                text = if (isBusy) appText("قيد التنفيذ", "Working") else appText("التخزين", "Storage"),
                                style = MaterialTheme.typography.labelSmall,
                                color = tc.mutedText
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = when {
                                isCleaning -> appText("جاري تنظيف المحدد...", "Cleaning Selected...")
                                isScanning -> appText("جاري الفحص المصنّف...", "Deep Scanning...")
                                showCelebration -> appText("تم تحرير المساحة بنجاح!", "Space Freed Successfully!")
                                else -> appText("جاهز للتنظيف الانتقائي", "Ready for Selective Clean")
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = if (showCelebration) tc.ramAccent else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isBusy && phaseLabel.isNotBlank()) phaseLabel
                            else appText(
                                "${formatBytes(storageUsedBytes)} مستخدم من ${formatBytes(storageTotalBytes)} • متاح ${formatBytes(storageFreeBytes)}",
                                "${formatBytes(storageUsedBytes)} / ${formatBytes(storageTotalBytes)} • Free ${formatBytes(storageFreeBytes)}"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.mutedText
                        )
                        Text(
                            text = appText(
                                "محدد: ${formatBytes(selectedBytes)} • مكتشف: ~${formatBytes(totalFoundBytes)}",
                                "Selected: ${formatBytes(selectedBytes)} • Found: ~${formatBytes(totalFoundBytes)}"
                            ),
                            style = MonoMetricSmall,
                            color = tc.ramAccent
                        )
                    }
                }

                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .testTag("junk_cleaner_progress_bar"),
                    color = ringColor,
                    trackColor = tc.gridLine
                )

                AnimatedVisibility(
                    visible = showCelebration,
                    enter = fadeIn(tween(300)) + scaleIn(initialScale = 0.94f)
                ) {
                    val totalReclaimed = lastCleanedBytes + lastFreedRamBytes
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = tc.ramAccent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, tc.ramAccent.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("freed_space_celebration")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = tc.ramAccent,
                                modifier = Modifier.size(24.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = appText(
                                        "تم تحرير ${if (totalReclaimed > 0L) formatBytes(totalReclaimed) else "$lastTrimmedCount عمليات"}",
                                        "Reclaimed ${if (totalReclaimed > 0L) formatBytes(totalReclaimed) else "$lastTrimmedCount processes"}"
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = tc.ramAccent
                                )
                                Text(
                                    text = appText(
                                        "ملفات مؤقتة: ${formatBytes(lastCleanedBytes)} • رام: ${formatBytes(lastFreedRamBytes)} • $lastTrimmedCount عملية",
                                        "Temp: ${formatBytes(lastCleanedBytes)} • RAM: ${formatBytes(lastFreedRamBytes)} • $lastTrimmedCount proc"
                                    ),
                                    style = MonoMetricSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = tc.ramAccent
                            )
                        }
                    }
                }
            }
        }
    }
}
