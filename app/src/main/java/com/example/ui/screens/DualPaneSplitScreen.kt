package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DownloadTask
import com.example.data.ManagedAppInfo
import com.example.data.MultiConnectionDownloadEngine
import com.example.data.RootReadinessReport
import com.example.data.TelemetrySnapshot
import com.example.data.ThemeCatalogEngine
import com.example.ui.components.AppIconImage
import com.example.ui.formatBytes
import com.example.ui.formatPercent
import com.example.ui.localization.appText
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.MonoMetricSmall

enum class SplitPaneModule(
    val labelAr: String,
    val labelEn: String,
    val icon: ImageVector
) {
    TELEMETRY("مراقب الأداء", "Telemetry", Icons.Rounded.Speed),
    CALCULATOR("الحاسبة", "Calculator", Icons.Rounded.Calculate),
    NOTES("ملاحظات سريعة", "Quick Notes", Icons.Rounded.EditNote),
    IDM_QUEUE("التنزيلات", "Downloads", Icons.Rounded.Download),
    APP_LAUNCHER("التطبيقات", "Apps", Icons.Rounded.Apps),
    THEME_SWITCH("السمات", "Themes", Icons.Rounded.Palette),
    ROOT_STATUS("الروت والنظام", "Root Info", Icons.Rounded.Security)
}

@Composable
fun DualPaneSplitScreen(
    telemetry: TelemetrySnapshot,
    apps: List<ManagedAppInfo>,
    downloads: List<DownloadTask>,
    rootReadiness: RootReadinessReport,
    onSmartBoost: () -> Unit,
    onStartClipboardDownload: (String) -> Unit,
    onApplyThemeId: (Int) -> Unit,
    onLaunchApp: (String) -> Unit,
    onForceEnableOsSplit: () -> Unit,
    onLaunchOsDevSplit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current
    var topModule by remember { mutableStateOf(SplitPaneModule.TELEMETRY) }
    var bottomModule by remember { mutableStateOf(SplitPaneModule.CALCULATOR) }
    var splitFraction by remember { mutableFloatStateOf(0.48f) }
    var sharedNoteText by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("dual_pane_split_screen"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header Bar with Swap + OS Multi-Window Options
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = appText("تقسيم الشاشة المزدوج", "Dual-Pane Split Screen"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = appText(
                        "اسحب الفاصل لتغيير الحجم • يعمل داخل التطبيق بدون خروج",
                        "Drag divider to resize • Runs smoothly inside A Manager"
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = tc.mutedText
                )
            }
            Row {
                IconButton(
                    onClick = {
                        val tmp = topModule
                        topModule = bottomModule
                        bottomModule = tmp
                    },
                    modifier = Modifier.testTag("split_swap_panes_button")
                ) {
                    Icon(
                        Icons.Rounded.SwapVert,
                        contentDescription = appText("تبديل الشاشتين", "Swap Panes"),
                        tint = tc.cpuAccent
                    )
                }
                IconButton(
                    onClick = onForceEnableOsSplit,
                    modifier = Modifier.testTag("split_force_os_button")
                ) {
                    Icon(
                        Icons.Rounded.Splitscreen,
                        contentDescription = appText("تقسيم شاشة الجهاز بالكامل", "Device-Wide Split Screen"),
                        tint = tc.ramAccent
                    )
                }
            }
        }

        // Draggable Two-Pane Workspace
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val totalHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(300f)
            val dividerHeight = 36.dp
            val topWeight = splitFraction.coerceIn(0.28f, 0.72f)
            val bottomWeight = 1f - topWeight

            Column(modifier = Modifier.fillMaxSize()) {
                // TOP PANE
                SplitPaneHostCard(
                    selectedModule = topModule,
                    onSelectModule = { topModule = it },
                    accent = tc.cpuAccent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(topWeight)
                        .testTag("split_top_pane")
                ) {
                    RenderSplitPaneContent(
                        module = topModule,
                        telemetry = telemetry,
                        apps = apps,
                        downloads = downloads,
                        rootReadiness = rootReadiness,
                        noteText = sharedNoteText,
                        onNoteChange = { sharedNoteText = it },
                        onSmartBoost = onSmartBoost,
                        onStartClipboardDownload = onStartClipboardDownload,
                        onApplyThemeId = onApplyThemeId,
                        onLaunchApp = onLaunchApp,
                        onLaunchOsDevSplit = onLaunchOsDevSplit
                    )
                }

                // DRAGGABLE RESIZE HANDLE
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(dividerHeight)
                        .pointerInput(totalHeightPx) {
                            detectVerticalDragGestures { change, dragAmount ->
                                change.consume()
                                splitFraction = (splitFraction + (dragAmount / totalHeightPx))
                                    .coerceIn(0.28f, 0.72f)
                            }
                        }
                        .testTag("split_drag_divider"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        color = tc.ramAccent.copy(alpha = 0.20f),
                        border = BorderStroke(1.dp, tc.ramAccent.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.DragHandle, contentDescription = null, tint = tc.ramAccent, modifier = Modifier.size(16.dp))
                            Text(
                                text = "${(topWeight * 100).toInt()}% / ${(bottomWeight * 100).toInt()}%",
                                style = MonoMetricSmall,
                                color = tc.ramAccent
                            )
                        }
                    }
                }

                // BOTTOM PANE
                SplitPaneHostCard(
                    selectedModule = bottomModule,
                    onSelectModule = { bottomModule = it },
                    accent = tc.ramAccent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(bottomWeight)
                        .testTag("split_bottom_pane")
                ) {
                    RenderSplitPaneContent(
                        module = bottomModule,
                        telemetry = telemetry,
                        apps = apps,
                        downloads = downloads,
                        rootReadiness = rootReadiness,
                        noteText = sharedNoteText,
                        onNoteChange = { sharedNoteText = it },
                        onSmartBoost = onSmartBoost,
                        onStartClipboardDownload = onStartClipboardDownload,
                        onApplyThemeId = onApplyThemeId,
                        onLaunchApp = onLaunchApp,
                        onLaunchOsDevSplit = onLaunchOsDevSplit
                    )
                }
            }
        }
    }
}

@Composable
private fun SplitPaneHostCard(
    selectedModule: SplitPaneModule,
    onSelectModule: (SplitPaneModule) -> Unit,
    accent: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Compact Module Switcher Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(accent.copy(alpha = 0.08f))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SplitPaneModule.entries.forEach { mod ->
                    FilterChip(
                        selected = mod == selectedModule,
                        onClick = { onSelectModule(mod) },
                        leadingIcon = { Icon(mod.icon, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        label = {
                            Text(
                                text = appText(mod.labelAr, mod.labelEn),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        }
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(10.dp)
            ) {
                content()
            }
        }
    }
}

@Composable
private fun RenderSplitPaneContent(
    module: SplitPaneModule,
    telemetry: TelemetrySnapshot,
    apps: List<ManagedAppInfo>,
    downloads: List<DownloadTask>,
    rootReadiness: RootReadinessReport,
    noteText: String,
    onNoteChange: (String) -> Unit,
    onSmartBoost: () -> Unit,
    onStartClipboardDownload: (String) -> Unit,
    onApplyThemeId: (Int) -> Unit,
    onLaunchApp: (String) -> Unit,
    onLaunchOsDevSplit: () -> Unit
) {
    val tc = LocalTelemetryColors.current
    val context = LocalContext.current

    when (module) {
        SplitPaneModule.TELEMETRY -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SplitMiniMetric(appText("المعالج", "CPU"), formatPercent(telemetry.cpuUsagePercent), tc.cpuAccent, Modifier.weight(1f))
                    SplitMiniMetric(appText("الرام", "RAM"), formatPercent(telemetry.ramPercent), tc.ramAccent, Modifier.weight(1f))
                    SplitMiniMetric(appText("الحرارة", "Temp"), "${telemetry.batteryTempCelsius.toInt()}°C", tc.batteryAccent, Modifier.weight(1f))
                }
                Text(
                    text = appText(
                        "الذاكرة المتاحة: ${formatBytes(telemetry.ramAvailableBytes)} من ${formatBytes(telemetry.ramTotalBytes)}",
                        "Available RAM: ${formatBytes(telemetry.ramAvailableBytes)} / ${formatBytes(telemetry.ramTotalBytes)}"
                    ),
                    style = MonoMetricSmall,
                    color = tc.mutedText
                )
                Button(
                    onClick = onSmartBoost,
                    colors = ButtonDefaults.buttonColors(containerColor = tc.ramAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(appText("تسريع وتنظيف الرام الآن", "Boost & Free RAM"))
                }
            }
        }

        SplitPaneModule.CALCULATOR -> {
            SplitMiniCalculator()
        }

        SplitPaneModule.NOTES -> {
            OutlinedTextField(
                value = noteText,
                onValueChange = onNoteChange,
                label = { Text(appText("اكتب ملاحظاتك أو الصق روابط هنا...", "Write notes or paste links here...")) },
                modifier = Modifier.fillMaxSize()
            )
        }

        SplitPaneModule.IDM_QUEUE -> {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val raw = cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                        MultiConnectionDownloadEngine.normalizeDownloadUrl(raw)?.let(onStartClipboardDownload)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(appText("تنزيل الرابط المنسوخ الآن", "Download Copied Link"))
                }
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(downloads.take(8), key = { it.id }) { task ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(task.fileName, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text("${(task.progressFraction * 100).toInt()}%", style = MonoMetricSmall, color = tc.ramAccent)
                            }
                        }
                    }
                }
            }
        }

        SplitPaneModule.APP_LAUNCHER -> {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item {
                    OutlinedButton(
                        onClick = onLaunchOsDevSplit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(appText("محاولة تقسيم خارجي مع خيارات المطور", "Try External OS Split"))
                    }
                }
                items(apps.take(20), key = { it.packageName }) { app ->
                    Surface(
                        onClick = { onLaunchApp(app.packageName) },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AppIconImage(app.icon, app.appName, modifier = Modifier.size(28.dp))
                            Text(app.appName, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp), tint = tc.cpuAccent)
                        }
                    }
                }
            }
        }

        SplitPaneModule.THEME_SWITCH -> {
            val quickThemes = remember {
                listOf(
                    ThemeCatalogEngine.FEATURED_IOS_GLASS_LIGHT_ID to "iOS Liquid Glass",
                    ThemeCatalogEngine.FEATURED_IOS_MIDNIGHT_ID to "iOS Midnight Pro",
                    ThemeCatalogEngine.FEATURED_DYNAMIC_ISLAND_ID to "Dynamic Island",
                    ThemeCatalogEngine.FEATURED_AMOLED_ID to "AMOLED Pure",
                    ThemeCatalogEngine.FEATURED_CYBER_ID to "Cyber Neon",
                    ThemeCatalogEngine.FEATURED_LUXURY_GOLD_ID to "Luxury Gold"
                )
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(quickThemes) { (id, label) ->
                    val spec = ThemeCatalogEngine.getThemeById(id)
                    Surface(
                        onClick = { onApplyThemeId(id) },
                        shape = RoundedCornerShape(12.dp),
                        color = spec.surface,
                        border = BorderStroke(1.dp, spec.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(label, color = spec.textPrimary, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(Modifier.size(12.dp).clip(CircleShape).background(spec.primary))
                                Box(Modifier.size(12.dp).clip(CircleShape).background(spec.secondary))
                            }
                        }
                    }
                }
            }
        }

        SplitPaneModule.ROOT_STATUS -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = appText("فحص الجاهزية الحقيقي للروت والنظام", "Honest Root & Bootloader Report"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = tc.batteryAccent
                )
                Text("Bootloader: ${rootReadiness.bootloaderLocked}", style = MonoMetricSmall, color = tc.cpuAccent)
                Text("Partition: ${rootReadiness.partitionScheme} (${rootReadiness.abSlotSuffix})", style = MonoMetricSmall, color = tc.mutedText)
                Text("ABI: ${rootReadiness.architectureAbi}", style = MonoMetricSmall, color = tc.mutedText)
                Text(appText(rootReadiness.readinessSummaryAr, rootReadiness.readinessSummaryEn), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun SplitMiniMetric(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = LocalTelemetryColors.current.mutedText)
            Text(value, style = MonoMetricMedium, color = color)
        }
    }
}

@Composable
private fun SplitMiniCalculator() {
    val tc = LocalTelemetryColors.current
    var display by remember { mutableStateOf("0") }
    var firstOperand by remember { mutableStateOf<Double?>(null) }
    var pendingOp by remember { mutableStateOf<String?>(null) }
    var resetNext by remember { mutableStateOf(false) }

    fun pressKey(key: String) {
        when (key) {
            "C" -> {
                display = "0"
                firstOperand = null
                pendingOp = null
                resetNext = false
            }
            "+", "-", "×", "÷" -> {
                firstOperand = display.toDoubleOrNull()
                pendingOp = key
                resetNext = true
            }
            "=" -> {
                val a = firstOperand ?: return
                val b = display.toDoubleOrNull() ?: return
                val res = when (pendingOp) {
                    "+" -> a + b
                    "-" -> a - b
                    "×" -> a * b
                    "÷" -> if (b != 0.0) a / b else Double.NaN
                    else -> b
                }
                display = if (res.isNaN()) "Err" else if (res % 1.0 == 0.0) res.toLong().toString() else "%.4f".format(res).trimEnd('0').trimEnd('.')
                firstOperand = null
                pendingOp = null
                resetNext = true
            }
            "." -> {
                if (resetNext) {
                    display = "0."
                    resetNext = false
                } else if (!display.contains('.')) {
                    display += "."
                }
            }
            else -> {
                if (display == "0" || resetNext) {
                    display = key
                    resetNext = false
                } else if (display.length < 14) {
                    display += key
                }
            }
        }
    }

    val rows = listOf(
        listOf("7", "8", "9", "÷"),
        listOf("4", "5", "6", "×"),
        listOf("1", "2", "3", "-"),
        listOf("C", "0", ".", "+")
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = display,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.End,
                color = tc.ramAccent,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
        rows.forEach { r ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                r.forEach { k ->
                    val isOp = k in setOf("÷", "×", "-", "+", "C")
                    Surface(
                        onClick = { pressKey(k) },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isOp) tc.cpuAccent.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(k, fontWeight = FontWeight.Bold, color = if (isOp) tc.cpuAccent else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
        Button(
            onClick = { pressKey("=") },
            colors = ButtonDefaults.buttonColors(containerColor = tc.ramAccent),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Text("=", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}
