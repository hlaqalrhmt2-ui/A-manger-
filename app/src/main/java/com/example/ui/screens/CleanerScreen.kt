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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.AppIconImage
import com.example.ui.formatBytes
import com.example.ui.formatPercent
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
    onExecuteClean: (cleanOwnCache: Boolean, trimRam: Boolean, cleanSafJunk: Boolean) -> Unit,
    onRunAutomatedCacheClean: () -> Unit,
    onCancelAutomation: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onRequestShizuku: () -> Unit,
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
    val hasDeepShell = priv.isRootGranted || (priv.isShizukuBinderAlive && priv.isShizukuPermissionGranted)

    var checkCache by remember { mutableStateOf(true) }
    var checkRam by remember { mutableStateOf(true) }
    var checkSaf by remember { mutableStateOf(true) }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            onScanUserFolder(uri)
        }
    }

    val safJunkTotal = remember(scan.safJunkFiles) { scan.safJunkFiles.sumOf { it.sizeBytes } }
    val immediateCleanableBytes = scan.ownCacheBytes + scan.codeCacheBytes + scan.tempFilesBytes +
        safJunkTotal + if (hasDeepShell) scan.externalAppCacheBytes else 0L
    val isBusy = scan.isScanning || scan.isCleaning || uiState.automationProgress.isRunning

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
                Column {
                    Text(
                        text = "منظف المهملات والتخزين",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "فحص الملفات المؤقتة، المخلفات، وتحرير الذاكرة",
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.mutedText
                    )
                }
                IconButton(
                    onClick = onRunScan,
                    enabled = !isBusy,
                    modifier = Modifier.testTag("rescan_storage_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "إعادة الفحص")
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
                cleanableBytes = immediateCleanableBytes + scan.reclaimableRamBytes,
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

        // Live Automated Cache Clean Progress Banner
        if (uiState.automationProgress.isRunning) {
            item {
                val auto = uiState.automationProgress
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = tc.cpuAccent.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, tc.cpuAccent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp, color = tc.cpuAccent)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${auto.modeLabel} (${auto.currentIndex}/${auto.totalCount})",
                                style = MaterialTheme.typography.titleSmall,
                                color = tc.cpuAccent
                            )
                            Text(
                                text = "جاري تنظيف كاش: ${auto.currentAppName}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        TextButton(onClick = onCancelAutomation) {
                            Text("إيقاف")
                        }
                    }
                }
            }
        }

        // Cleanable Categories Card
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, tc.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("عناصر التنظيف المكتشفة", style = MaterialTheme.typography.titleMedium)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (hasDeepShell) tc.ramAccent.copy(alpha = 0.16f) else tc.batteryAccent.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = if (hasDeepShell) "تنظيف عميق (${priv.activeTier.badge})"
                                else if (priv.isAccessibilityEnabled) "أتمتة آلية نشطة"
                                else "الوضع القياسي",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hasDeepShell) tc.ramAccent else tc.batteryAccent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    CleanableItemRow(
                        icon = Icons.Rounded.DeleteSweep,
                        title = if (hasDeepShell) "كاش النظام وجميع التطبيقات (حذف شامل)"
                        else "ذاكرة الكاش والملفات المؤقتة للنظام",
                        sizeText = formatBytes(
                            scan.ownCacheBytes + scan.codeCacheBytes + scan.tempFilesBytes +
                                if (hasDeepShell) scan.externalAppCacheBytes else 0L
                        ),
                        checked = checkCache,
                        accent = tc.storageAccent,
                        onCheckedChange = { checkCache = it }
                    )
                    HorizontalDivider(color = tc.cardBorder)
                    CleanableItemRow(
                        icon = Icons.Rounded.Memory,
                        title = if (hasDeepShell) "إيقاف إجباري حقيقي وتحرير الرام" else "تحرير الرام وتقليص الخلفية",
                        sizeText = "~${formatBytes(scan.reclaimableRamBytes)}",
                        checked = checkRam,
                        accent = tc.ramAccent,
                        onCheckedChange = { checkRam = it }
                    )

                    if (scan.safJunkFiles.isNotEmpty()) {
                        HorizontalDivider(color = tc.cardBorder)
                        CleanableItemRow(
                            icon = Icons.Rounded.FolderOpen,
                            title = "مخلفات (${scan.safFolderLabel ?: ""}) • ${scan.safJunkFiles.size} ملف (.apk/.tmp/.log)",
                            sizeText = formatBytes(safJunkTotal),
                            checked = checkSaf,
                            accent = tc.batteryAccent,
                            onCheckedChange = { checkSaf = it }
                        )
                    }

                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = { onExecuteClean(checkCache, checkRam, checkSaf) },
                        enabled = !isBusy && (checkCache || checkRam || (checkSaf && scan.safJunkFiles.isNotEmpty())),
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
                            Text(if (scan.isCleaning) "جاري تنظيف المهملات..." else "جاري الفحص العميق...")
                        } else {
                            Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (hasDeepShell) "تنظيف عميق حقيقي الآن" else "تنظيف المهملات وتحرير المساحة الآن"
                            )
                        }
                    }

                    // One-Tap Automated Cache Cleaner for Non-Root devices (via Accessibility) OR Shizuku prompt
                    if (!hasDeepShell && scan.heavyCacheApps.isNotEmpty()) {
                        OutlinedButton(
                            onClick = if (priv.isAccessibilityEnabled) onRunAutomatedCacheClean else onOpenAccessibilitySettings,
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("automated_cache_clean_button")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp), tint = tc.cpuAccent)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (priv.isAccessibilityEnabled) {
                                    "مسح كاش ${scan.heavyCacheApps.size} تطبيق آلياً (${formatBytes(scan.externalAppCacheBytes)})"
                                } else {
                                    "تفعيل التنظيف الآلي لكاش كل التطبيقات (${formatBytes(scan.externalAppCacheBytes)})"
                                },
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
                                .testTag("scan_folder_saf_button")
                        ) {
                            Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("فحص Downloads / مجلد", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (!hasDeepShell) {
                            OutlinedButton(
                                onClick = onRequestShizuku,
                                enabled = !isBusy,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Storage, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("ربط Shizuku", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        } else {
                            OutlinedButton(
                                onClick = onOpenSystemStorage,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Storage, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("تخزين النظام", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        // Heavy Cache Apps Section
        item {
            Text(
                text = "التطبيقات ذات الذاكرة المؤقتة الكبيرة",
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
                            Text("اكتشف التطبيقات التي تستهلك الجيجابايت", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "امنح صلاحية «الوصول لبيانات الاستخدام» لعرض حجم الكاش الفعلي وأكبر التطبيقات حجماً.",
                                style = MaterialTheme.typography.bodySmall,
                                color = tc.mutedText
                            )
                        }
                        TextButton(onClick = onOpenUsageSettings) {
                            Text("تفعيل")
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
                            text = "ممتاز! لا توجد تطبيقات بملفات كاش ضخمة حالياً.",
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
                                    text = "كاش: ${formatBytes(app.cacheBytes)} • اضغط لمسح التخزين المؤقت",
                                    style = MonoMetricSmall,
                                    color = tc.storageAccent
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.OpenInNew,
                                contentDescription = "فتح إعدادات التخزين",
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
                        text = "أكبر التطبيقات استهلاكاً للمساحة",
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
                                    text = "الإجمالي: ${formatBytes(app.appBytes + app.dataBytes)}",
                                    style = MonoMetricSmall,
                                    color = tc.cpuAccent
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.OpenInNew,
                                contentDescription = "إدارة التطبيق",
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
private fun JunkScannerHeroCard(
    isBusy: Boolean,
    isScanning: Boolean,
    isCleaning: Boolean,
    progress: Float,
    phaseLabel: String,
    cleanableBytes: Long,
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
                                text = if (isBusy) "قيد التنفيذ" else "التخزين",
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
                                isCleaning -> "جاري تنظيف المهملات..."
                                isScanning -> "جاري فحص الجهاز..."
                                showCelebration -> "تم تحرير المساحة بنجاح!"
                                else -> "جاهز لتنظيف الجهاز"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = if (showCelebration) tc.ramAccent else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isBusy && phaseLabel.isNotBlank()) phaseLabel
                            else "${formatBytes(storageUsedBytes)} مستخدم من ${formatBytes(storageTotalBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.mutedText
                        )
                        Text(
                            text = "قابل للتحرير: ~${formatBytes(cleanableBytes)} • متاح: ${formatBytes(storageFreeBytes)}",
                            style = MonoMetricSmall,
                            color = tc.ramAccent
                        )
                    }
                }

                // Smooth animated progress bar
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

                // Celebratory Freed Space Card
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
                                    text = "تم تحرير ${if (totalReclaimed > 0L) formatBytes(totalReclaimed) else "$lastTrimmedCount عمليات"}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = tc.ramAccent
                                )
                                Text(
                                    text = "ملفات مؤقتة: ${formatBytes(lastCleanedBytes)} • رام محرّر: ${formatBytes(lastFreedRamBytes)} • $lastTrimmedCount عملية",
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

@Composable
private fun CleanableItemRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    sizeText: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = sizeText,
            style = MonoMetricSmall,
            color = accent
        )
    }
}
