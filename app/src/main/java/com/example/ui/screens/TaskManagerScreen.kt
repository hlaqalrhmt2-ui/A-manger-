package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ManagedAppInfo
import com.example.data.PerformanceComponent
import com.example.data.RootProcessItem
import com.example.ui.components.AppIconImage
import com.example.ui.components.TaskManagerSparkline
import com.example.ui.formatBytes
import com.example.ui.formatDurationArabic
import com.example.ui.formatPercent
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.MonoMetricSmall
import com.example.viewmodel.ProcessFilter
import com.example.viewmodel.SystemPulseUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskManagerScreen(
    uiState: SystemPulseUiState,
    onOpenPerformance: (PerformanceComponent) -> Unit,
    onSelectFilter: (ProcessFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onRefreshApps: () -> Unit,
    onOpenUsageSettings: () -> Unit,
    onEndUnprotectedTasks: () -> Unit,
    onSelectApp: (ManagedAppInfo?) -> Unit,
    onTrimSingleApp: (ManagedAppInfo) -> Unit,
    onToggleProtected: (String) -> Unit,
    onToggleRestricted: (String) -> Unit,
    onToggleGame: (String) -> Unit,
    onOpenSystemAppInfo: (String) -> Unit,
    onRequestRoot: () -> Unit,
    onKillRootPid: (Int, String) -> Unit,
    onRunGuidedForceStop: () -> Unit,
    onToggleFrozen: (ManagedAppInfo) -> Unit = {},
    onToggleBackgroundWakeup: (ManagedAppInfo) -> Unit = {},
    onShareAppApk: (ManagedAppInfo) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current

    Column(modifier = modifier.fillMaxSize()) {
        // Simplified Header + Live Resource Strip
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "مدير المهام",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${uiState.apps.size} تطبيق • ${uiState.apps.count { it.isActiveRecently }} نشط مؤخراً",
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.mutedText
                    )
                }
                IconButton(
                    onClick = onRefreshApps,
                    modifier = Modifier.testTag("refresh_tasks_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "تحديث القائمة"
                    )
                }
            }

            // Live CPU | RAM | Battery strip (tapping any tile jumps to Performance tab)
            LiveTaskManagerResourceStrip(
                uiState = uiState,
                onTapResource = onOpenPerformance
            )
        }

        ProcessesTabContent(
            uiState = uiState,
            onSelectFilter = onSelectFilter,
            onSearchChange = onSearchChange,
            onOpenUsageSettings = onOpenUsageSettings,
            onEndUnprotectedTasks = onEndUnprotectedTasks,
            onSelectApp = onSelectApp,
            onTrimSingleApp = onTrimSingleApp,
            onToggleProtected = onToggleProtected,
            onRequestRoot = onRequestRoot,
            onKillRootPid = onKillRootPid,
            onRunGuidedForceStop = onRunGuidedForceStop
        )
    }

    // App Process Details Modal Bottom Sheet
    uiState.selectedAppForDetails?.let { selected ->
        val latest = uiState.apps.find { it.packageName == selected.packageName } ?: selected
        ModalBottomSheet(
            onDismissRequest = { onSelectApp(null) },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            AppDetailsSheetContent(
                app = latest,
                hasUsageAccess = uiState.hasUsageAccess,
                onToggleProtected = { onToggleProtected(latest.packageName) },
                onToggleRestricted = { onToggleRestricted(latest.packageName) },
                onToggleGame = { onToggleGame(latest.packageName) },
                onToggleFrozen = { onToggleFrozen(latest) },
                onToggleBackgroundWakeup = { onToggleBackgroundWakeup(latest) },
                onShareApk = { onShareAppApk(latest) },
                onTrimNow = {
                    onTrimSingleApp(latest)
                    onSelectApp(null)
                },
                onOpenSystemInfo = { onOpenSystemAppInfo(latest.packageName) }
            )
        }
    }
}

@Composable
private fun ProcessesTabContent(
    uiState: SystemPulseUiState,
    onSelectFilter: (ProcessFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenUsageSettings: () -> Unit,
    onEndUnprotectedTasks: () -> Unit,
    onSelectApp: (ManagedAppInfo) -> Unit,
    onTrimSingleApp: (ManagedAppInfo) -> Unit,
    onToggleProtected: (String) -> Unit,
    onRequestRoot: () -> Unit,
    onKillRootPid: (Int, String) -> Unit,
    onRunGuidedForceStop: () -> Unit
) {
    val tc = LocalTelemetryColors.current
    var showKernelProcesses by remember { mutableStateOf(false) }
    val rootGranted = uiState.telemetry.rootSnapshot.isRootGranted

    val filteredApps = remember(uiState.apps, uiState.processFilter, uiState.searchQuery) {
        uiState.apps.filter { app ->
            val matchesFilter = when (uiState.processFilter) {
                ProcessFilter.ALL -> true
                ProcessFilter.ACTIVE -> app.isActiveRecently
                ProcessFilter.GAMES -> app.isGame
                ProcessFilter.PROTECTED -> app.isProtected
                ProcessFilter.RESTRICTED -> app.isRestricted
            }
            val q = uiState.searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                app.appName.lowercase().contains(q) ||
                app.packageName.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!uiState.hasUsageAccess) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, tc.cpuAccent.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = tc.cpuAccent
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "تفعيل إحصاءات الاستخدام الدقيقة",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "يُظهر مدة تشغيل كل تطبيق وحجم الكاش الفعلي.",
                                style = MaterialTheme.typography.bodySmall,
                                color = tc.mutedText
                            )
                        }
                        TextButton(
                            onClick = onOpenUsageSettings,
                            modifier = Modifier.testTag("grant_usage_access_button")
                        ) {
                            Text("تفعيل")
                        }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("ابحث عن تطبيق أو حزمة...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "مسح البحث")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_processes_input")
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val chips = listOf(
                    ProcessFilter.ALL to "الكل (${uiState.apps.size})",
                    ProcessFilter.ACTIVE to "النشطة (${uiState.apps.count { it.isActiveRecently }})",
                    ProcessFilter.GAMES to "ألعاب (${uiState.apps.count { it.isGame }})",
                    ProcessFilter.PROTECTED to "محمية (${uiState.apps.count { it.isProtected }})",
                    ProcessFilter.RESTRICTED to "مقيدة (${uiState.apps.count { it.isRestricted }})"
                )
                chips.forEach { (filter, label) ->
                    FilterChip(
                        selected = uiState.processFilter == filter,
                        onClick = { onSelectFilter(filter) },
                        label = { Text(label) }
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val priv = uiState.privilegeStatus
                val hasDeepShell = priv.isRootGranted || (priv.isShizukuBinderAlive && priv.isShizukuPermissionGranted)
                Button(
                    onClick = onEndUnprotectedTasks,
                    enabled = !uiState.isBoosting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("end_unprotected_tasks_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tc.dangerAccent,
                        contentColor = Color.White
                    ),
                    shape = MaterialTheme.shapes.medium
                ) {
                    if (uiState.isBoosting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("جاري إنهاء العمليات وتفريغ الذاكرة...")
                    } else {
                        Icon(Icons.Rounded.StopCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (hasDeepShell) "إيقاف إجباري حقيقي (${priv.activeTier.badge})"
                            else "تقليص العمليات وتفريغ الذاكرة فوراً"
                        )
                    }
                }

                if (!hasDeepShell) {
                    OutlinedButton(
                        onClick = onRunGuidedForceStop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("guided_force_stop_button")
                    ) {
                        Icon(Icons.Rounded.StopCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = tc.batteryAccent)
                        Spacer(Modifier.width(6.dp))
                        Text("إيقاف إجباري موجه للتطبيقات المستهلكة")
                    }
                }

                uiState.lastBoostOutcome?.let { outcome ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = tc.ramAccent.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "تم إنهاء ${outcome.trimmedProcessCount} عملية خلفية وتنظيف ${formatBytes(outcome.clearedCacheBytes)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = tc.ramAccent
                            )
                            if (outcome.freedRamBytes > 0L) {
                                Text(
                                    text = "+${formatBytes(outcome.freedRamBytes)}",
                                    style = MonoMetricSmall,
                                    color = tc.ramAccent
                                )
                            }
                        }
                    }
                }
            }
        }

        if (rootGranted) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !showKernelProcesses,
                        onClick = { showKernelProcesses = false },
                        label = { Text("التطبيقات (${uiState.apps.size})") }
                    )
                    FilterChip(
                        selected = showKernelProcesses,
                        onClick = { showKernelProcesses = true },
                        label = { Text("عمليات النواة Root (${uiState.rootProcesses.size})") }
                    )
                }
            }
        } else {
            item {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    border = BorderStroke(1.dp, tc.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = tc.cpuAccent, modifier = Modifier.size(18.dp))
                            Text(
                                text = "تفعيل الروت لعرض كافة عمليات النظام بالـ PID",
                                style = MaterialTheme.typography.bodySmall,
                                color = tc.mutedText
                            )
                        }
                        TextButton(onClick = onRequestRoot) {
                            Text("تفعيل")
                        }
                    }
                }
            }
        }

        if (showKernelProcesses && rootGranted) {
            val filteredKernel = uiState.rootProcesses.filter {
                val q = uiState.searchQuery.trim().lowercase()
                q.isEmpty() || it.name.lowercase().contains(q) || it.pid.toString().contains(q)
            }
            items(filteredKernel, key = { "pid_${it.pid}" }) { proc ->
                RootProcessRow(
                    proc = proc,
                    onKill = { onKillRootPid(proc.pid, proc.name) }
                )
            }
        } else if (filteredApps.isEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, tc.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (uiState.isLoadingApps) "جاري فحص التطبيقات..." else "لا توجد تطبيقات مطابقة",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "جرّب تغيير الفلتر أو البحث بكلمة أخرى.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.mutedText
                        )
                    }
                }
            }
        } else {
            items(filteredApps, key = { it.packageName }) { app ->
                ProcessAppRow(
                    app = app,
                    hasUsageAccess = uiState.hasUsageAccess,
                    onClick = { onSelectApp(app) },
                    onToggleProtected = { onToggleProtected(app.packageName) },
                    onTrim = { onTrimSingleApp(app) }
                )
            }
        }
    }
}

@Composable
private fun RootProcessRow(
    proc: RootProcessItem,
    onKill: () -> Unit
) {
    val tc = LocalTelemetryColors.current
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, tc.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = tc.cpuAccent.copy(alpha = 0.14f)
            ) {
                Text(
                    text = "${proc.pid}",
                    style = MonoMetricSmall,
                    color = tc.cpuAccent,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = proc.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "المستخدم: ${proc.user} • الذاكرة: ${formatBytes(proc.rssKb * 1024L)}",
                    style = MonoMetricSmall,
                    color = tc.mutedText
                )
            }
            IconButton(onClick = onKill) {
                Icon(
                    imageVector = Icons.Rounded.DeleteForever,
                    contentDescription = "إنهاء العملية",
                    tint = tc.dangerAccent
                )
            }
        }
    }
}

@Composable
private fun ProcessAppRow(
    app: ManagedAppInfo,
    hasUsageAccess: Boolean,
    onClick: () -> Unit,
    onToggleProtected: () -> Unit,
    onTrim: () -> Unit
) {
    val tc = LocalTelemetryColors.current
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            when {
                app.isProtected -> tc.ramAccent.copy(alpha = 0.55f)
                app.isRestricted -> tc.dangerAccent.copy(alpha = 0.45f)
                else -> tc.cardBorder
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppIconImage(drawable = app.icon, contentDescription = app.appName, size = 44.dp)

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (app.isFrozen) {
                        StatusTag(text = "مجمّد", color = tc.cpuAccent)
                    } else if (app.isGame) {
                        StatusTag(text = "لعبة", color = tc.cpuAccent)
                    }
                    if (app.isProtected) {
                        StatusTag(text = "محمي", color = tc.ramAccent)
                    } else if (app.isRestricted || app.isBackgroundRestricted) {
                        StatusTag(text = "مقيد", color = tc.dangerAccent)
                    } else if (app.isActiveRecently) {
                        StatusTag(text = "نشط", color = tc.batteryAccent)
                    }
                }

                val detailText = buildString {
                    if (hasUsageAccess && app.totalForegroundTimeMs > 0) {
                        append("تشغيل: ${formatDurationArabic(app.totalForegroundTimeMs)}")
                    } else {
                        append(app.packageName)
                    }
                    if (app.cacheBytes > 0L) {
                        append(" • كاش: ${formatBytes(app.cacheBytes)}")
                    }
                }
                Text(
                    text = detailText,
                    style = MonoMetricSmall,
                    color = tc.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = onToggleProtected) {
                Icon(
                    imageVector = if (app.isProtected) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                    contentDescription = if (app.isProtected) "إلغاء الحماية" else "حماية بالخلفية",
                    tint = if (app.isProtected) tc.ramAccent else tc.mutedText
                )
            }
            IconButton(onClick = onTrim) {
                Icon(
                    imageVector = Icons.Rounded.PauseCircle,
                    contentDescription = "إيقاف الخلفية",
                    tint = tc.dangerAccent
                )
            }
        }
    }
}

@Composable
private fun StatusTag(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.16f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
        )
    }
}

@Composable
private fun LiveTaskManagerResourceStrip(
    uiState: SystemPulseUiState,
    onTapResource: (PerformanceComponent) -> Unit
) {
    val t = uiState.telemetry
    val tc = LocalTelemetryColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("task_manager_live_strip"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ResourceMiniTile(
            label = "المعالج CPU",
            value = formatPercent(t.cpuUsagePercent),
            subValue = "${t.cpuCores} أنوية",
            accent = tc.cpuAccent,
            history = t.cpuHistory,
            onClick = { onTapResource(PerformanceComponent.CPU) },
            modifier = Modifier.weight(1f)
        )
        ResourceMiniTile(
            label = "الذاكرة RAM",
            value = formatPercent(t.ramPercent),
            subValue = formatBytes(t.ramUsedBytes),
            accent = tc.ramAccent,
            history = t.ramHistory,
            onClick = { onTapResource(PerformanceComponent.RAM) },
            modifier = Modifier.weight(1f)
        )
        ResourceMiniTile(
            label = "البطارية",
            value = "${t.batteryLevel}%",
            subValue = "${t.batteryTempCelsius.roundToInt()}°C",
            accent = if (t.batteryTempCelsius >= 40f) tc.dangerAccent else tc.batteryAccent,
            history = t.batteryHistory,
            onClick = { onTapResource(PerformanceComponent.BATTERY) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ResourceMiniTile(
    label: String,
    value: String,
    subValue: String,
    accent: Color,
    history: List<Float>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = LocalTelemetryColors.current
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, tc.cardBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tc.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MonoMetricMedium,
                color = accent
            )
            TaskManagerSparkline(
                points = history,
                accentColor = accent,
                showGrid = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
            )
            Text(
                text = subValue,
                style = MonoMetricSmall,
                color = tc.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MetricColumn(label: String, value: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LocalTelemetryColors.current.mutedText
        )
        Text(
            text = value,
            style = MonoMetricSmall,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}

@Composable
private fun AppDetailsSheetContent(
    app: ManagedAppInfo,
    hasUsageAccess: Boolean,
    onToggleProtected: () -> Unit,
    onToggleRestricted: () -> Unit,
    onToggleGame: () -> Unit,
    onToggleFrozen: () -> Unit,
    onToggleBackgroundWakeup: () -> Unit,
    onShareApk: () -> Unit,
    onTrimNow: () -> Unit,
    onOpenSystemInfo: () -> Unit
) {
    val tc = LocalTelemetryColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppIconImage(drawable = app.icon, contentDescription = app.appName, size = 52.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(app.appName, style = MaterialTheme.typography.titleLarge)
                Text(app.packageName, style = MonoMetricSmall, color = tc.mutedText)
            }
        }

        // APK & SDK Technical Inspector Strip
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MetricColumn("الإصدار", app.versionName.ifBlank { "—" }, MaterialTheme.colorScheme.onSurface)
                    MetricColumn("Target SDK", if (app.targetSdk > 0) "API ${app.targetSdk}" else "—", tc.cpuAccent)
                    MetricColumn("الأذونات", "${app.requestedPermissionCount}", tc.batteryAccent)
                    val installer = app.installerPackage.orEmpty()
                    val srcLabel = when (installer) {
                        "com.android.vending" -> "Play Store"
                        "" -> "System/ADB"
                        else -> installer.substringAfterLast('.')
                    }
                    MetricColumn("المصدر", srcLabel, tc.ramAccent)
                }
                if (hasUsageAccess) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MetricColumn("التطبيق", formatBytes(app.appBytes), MaterialTheme.colorScheme.onSurface)
                        MetricColumn("البيانات", formatBytes(app.dataBytes), tc.cpuAccent)
                        MetricColumn("الكاش", formatBytes(app.cacheBytes), tc.storageAccent)
                        MetricColumn("التشغيل", formatDurationArabic(app.totalForegroundTimeMs), tc.ramAccent)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onToggleProtected,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (app.isProtected) "إلغاء الحماية" else "حماية بالخلفية", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = onToggleRestricted,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.StopCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (app.isRestricted) "إلغاء التقييد" else "تقييد الخلفية", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onToggleFrozen,
                modifier = Modifier
                    .weight(1f)
                    .testTag("toggle_freeze_app_button")
            ) {
                Icon(
                    Icons.Rounded.AcUnit,
                    contentDescription = null,
                    tint = if (app.isFrozen) tc.ramAccent else tc.cpuAccent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(if (app.isFrozen) "إلغاء التجميد" else "تجميد التطبيق", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = onToggleBackgroundWakeup,
                modifier = Modifier
                    .weight(1f)
                    .testTag("toggle_wakeup_app_button")
            ) {
                Icon(
                    Icons.Rounded.BatterySaver,
                    contentDescription = null,
                    tint = if (app.isBackgroundRestricted) tc.dangerAccent else tc.batteryAccent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(if (app.isBackgroundRestricted) "السماح بالاستيقاظ" else "منع الاستيقاظ", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onToggleGame,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.SportsEsports, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (app.isGame) "إزالة من الألعاب" else "إضافة للألعاب", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = onShareApk,
                enabled = app.sourceApkPath != null,
                modifier = Modifier
                    .weight(1f)
                    .testTag("share_app_apk_button")
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("مشاركة APK", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onOpenSystemInfo,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("إعدادات النظام")
            }
            Button(
                onClick = onTrimNow,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = tc.dangerAccent,
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("إيقاف الآن")
            }
        }
    }
}
