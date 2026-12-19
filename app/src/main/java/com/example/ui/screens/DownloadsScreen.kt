package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentPasteGo
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DownloadMediaType
import com.example.data.DownloadSegmentState
import com.example.data.DownloadStatus
import com.example.data.DownloadTask
import com.example.data.MultiConnectionDownloadEngine
import com.example.ui.formatBytes
import com.example.ui.localization.appText
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricSmall
import kotlin.math.roundToInt

@Composable
fun DownloadsScreen(
    tasks: List<DownloadTask>,
    pendingUrl: String?,
    speedLimitMb: Int = 0,
    capturedLinksHistory: List<String> = emptyList(),
    hasOverlayPermission: Boolean = true,
    onConsumePendingUrl: () -> Unit,
    onStartDownload: (url: String, connections: Int, customFileName: String?, referer: String, mimeHint: String?) -> Unit,
    onStartBatchDownload: (rawBlock: String, connections: Int) -> Unit = { _, _ -> },
    onSetSpeedLimitMb: (Int) -> Unit = {},
    onLaunchFloatingCatcher: () -> Unit = {},
    onOpenOverlaySettings: () -> Unit = {},
    onPauseDownload: (String) -> Unit,
    onResumeDownload: (String) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onOpenTask: (DownloadTask) -> Unit,
    onShareTask: (DownloadTask) -> Unit,
    onClearCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tc = LocalTelemetryColors.current
    var selectedSubTab by remember { mutableIntStateOf(0) } // 0 = IDM Queue, 1 = Cross-App Floating Catcher
    var urlInput by remember { mutableStateOf("") }
    var customNameInput by remember { mutableStateOf("") }
    var connectionsFloat by remember { mutableFloatStateOf(32f) }
    var selectedFilter by remember { mutableStateOf(DownloadMediaType.ALL) }
    var clipboardUrlHint by remember { mutableStateOf<String?>(null) }
    var showBatchDialog by remember { mutableStateOf(false) }

    fun readClipboardUrl(): String? {
        return runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clip = cm?.primaryClip
            val raw = if (clip != null && clip.itemCount > 0) {
                clip.getItemAt(0).coerceToText(context)?.toString().orEmpty()
            } else ""
            MultiConnectionDownloadEngine.normalizeDownloadUrl(raw)
        }.getOrNull()
    }

    LaunchedEffect(pendingUrl) {
        if (!pendingUrl.isNullOrBlank()) {
            urlInput = pendingUrl
            selectedSubTab = 0
            onConsumePendingUrl()
        }
    }

    LaunchedEffect(Unit) {
        clipboardUrlHint = readClipboardUrl()
    }

    if (showBatchDialog) {
        var batchText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBatchDialog = false },
            shape = RoundedCornerShape(22.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(appText("طابور تنزيل متعدد الروابط", "Batch Multi-URL Download")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = appText(
                            "ألصق عدة روابط (كل رابط في سطر) لتنزيلها جميعاً بـ ${connectionsFloat.roundToInt()} اتصال:",
                            "Paste multiple HTTP/HTTPS URLs (one per line) to download at ${connectionsFloat.roundToInt()}x:"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.mutedText
                    )
                    OutlinedTextField(
                        value = batchText,
                        onValueChange = { batchText = it },
                        minLines = 4,
                        maxLines = 8,
                        placeholder = { Text("https://...\nhttps://...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("idm_batch_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (batchText.isNotBlank()) {
                            onStartBatchDownload(batchText, connectionsFloat.roundToInt())
                        }
                        showBatchDialog = false
                    },
                    modifier = Modifier.testTag("idm_batch_confirm_button")
                ) {
                    Text(appText("بدء الكل", "Start All"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showBatchDialog = false }) {
                    Text(appText("إغلاق", "Close"))
                }
            }
        )
    }

    val activeThreadsCount = remember(tasks) { tasks.sumOf { it.activeConnections } }
    val totalSpeedBytes = remember(tasks) { tasks.sumOf { it.speedBytesPerSec } }
    val filteredTasks = remember(tasks, selectedFilter) {
        if (selectedFilter == DownloadMediaType.ALL) tasks
        else tasks.filter { it.mediaType == selectedFilter }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("downloads_screen")
    ) {
        // Header + Stats Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = appText("محرك التنزيل الذكي (128x)", "IDM 128x Download Engine"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (totalSpeedBytes > 0L) {
                            appText(
                                "السرعة: ${formatBytes(totalSpeedBytes)}/ث • اتصالات نشطة: $activeThreadsCount",
                                "Speed: ${formatBytes(totalSpeedBytes)}/s • Active: $activeThreadsCount"
                            )
                        } else {
                            appText(
                                "فحص تلقائي للصيغة الحقيقية (يمنع .bin) • صائد عائم بدون كروم",
                                "Auto real-extension sniffing (no .bin) • Floating catcher without Chrome"
                            )
                        },
                        style = MonoMetricSmall,
                        color = if (totalSpeedBytes > 0L) tc.ramAccent else tc.mutedText
                    )
                }
                if (tasks.any { it.status == DownloadStatus.COMPLETED }) {
                    TextButton(
                        onClick = onClearCompleted,
                        modifier = Modifier.testTag("downloads_clear_completed_button")
                    ) {
                        Text(appText("مسح المكتمل", "Clear Done"))
                    }
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedSubTab == 0,
                    onClick = { selectedSubTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    modifier = Modifier.testTag("downloads_subtab_queue")
                ) {
                    Text(appText("قائمة التنزيلات (${tasks.size})", "IDM Queue (${tasks.size})"), maxLines = 1)
                }
                SegmentedButton(
                    selected = selectedSubTab == 1,
                    onClick = { selectedSubTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    modifier = Modifier.testTag("downloads_subtab_catcher")
                ) {
                    Text(appText("الصائد العائم", "Floating Catcher"), maxLines = 1)
                }
            }
        }

        if (selectedSubTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Clipboard Quick-Grab Banner
                val clipUrl = clipboardUrlHint
                if (!clipUrl.isNullOrBlank() && clipUrl != urlInput) {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = tc.cpuAccent.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, tc.cpuAccent.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.ContentPasteGo, contentDescription = null, tint = tc.cpuAccent)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = appText("تم رصد رابط في الحافظة:", "URL Detected in Clipboard:"),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = tc.cpuAccent
                                    )
                                    Text(
                                        text = clipUrl,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Button(
                                    onClick = {
                                        onStartDownload(clipUrl, connectionsFloat.roundToInt(), null, "", null)
                                        clipboardUrlHint = null
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = tc.ramAccent),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("downloads_clipboard_grab_button")
                                ) {
                                    Text(appText("تنزيل", "Get"))
                                }
                            }
                        }
                    }
                }

                // New Download Control Card
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, tc.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = urlInput,
                                onValueChange = { urlInput = it },
                                label = { Text(appText("رابط فيديو أو صورة أو ملف أو APK", "Direct Video, Image, APK or File URL")) },
                                singleLine = true,
                                trailingIcon = {
                                    Row {
                                        if (urlInput.isNotBlank()) {
                                            IconButton(onClick = { urlInput = "" }) {
                                                Icon(Icons.Rounded.Clear, contentDescription = appText("مسح", "Clear"))
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                readClipboardUrl()?.let { urlInput = it }
                                            },
                                            modifier = Modifier.testTag("downloads_paste_button")
                                        ) {
                                            Icon(Icons.Rounded.ContentPasteGo, contentDescription = appText("لصق", "Paste"), tint = tc.cpuAccent)
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("downloads_url_input")
                            )

                            OutlinedTextField(
                                value = customNameInput,
                                onValueChange = { customNameInput = it },
                                label = { Text(appText("اسم ملف اختياري (مع الامتداد أو بدونه)", "Optional File Name (auto extension)")) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("downloads_custom_name_input")
                            )

                            // 1..128 Thread Selector
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = appText(
                                            "عدد الاتصالات المتزامنة: ${connectionsFloat.roundToInt()} اتصال",
                                            "Parallel Connections: ${connectionsFloat.roundToInt()} Threads"
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = tc.ramAccent
                                    )
                                    Text(
                                        text = "1 — 128",
                                        style = MonoMetricSmall,
                                        color = tc.mutedText
                                    )
                                }
                                Slider(
                                    value = connectionsFloat,
                                    onValueChange = { connectionsFloat = it },
                                    valueRange = 1f..128f,
                                    modifier = Modifier.testTag("downloads_threads_slider")
                                )
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(4, 16, 32, 64, 128).forEach { preset ->
                                        FilterChip(
                                            selected = connectionsFloat.roundToInt() == preset,
                                            onClick = { connectionsFloat = preset.toFloat() },
                                            label = { Text("${preset}x") },
                                            modifier = Modifier.testTag("downloads_preset_$preset")
                                        )
                                    }
                                }
                            }

                            // Speed Limit Selector (Extra Power Feature)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.Speed, contentDescription = null, tint = tc.cpuAccent, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = appText("محدد سرعة التنزيل", "Speed Limiter"),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = tc.cpuAccent
                                    )
                                }
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(0, 1, 5, 10, 25).forEach { mb ->
                                        FilterChip(
                                            selected = speedLimitMb == mb,
                                            onClick = { onSetSpeedLimitMb(mb) },
                                            label = {
                                                Text(
                                                    if (mb == 0) appText("غير محدود", "Unlimited")
                                                    else "$mb MB/s"
                                                )
                                            },
                                            modifier = Modifier.testTag("downloads_speed_limit_$mb")
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        if (urlInput.isNotBlank()) {
                                            onStartDownload(
                                                urlInput,
                                                connectionsFloat.roundToInt(),
                                                customNameInput.trim().takeIf { it.isNotBlank() },
                                                "",
                                                null
                                            )
                                            urlInput = ""
                                            customNameInput = ""
                                        }
                                    },
                                    enabled = urlInput.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = tc.ramAccent),
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .height(48.dp)
                                        .testTag("downloads_start_button")
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(appText("تنزيل بـ ${connectionsFloat.roundToInt()}x", "Download ${connectionsFloat.roundToInt()}x"), maxLines = 1)
                                }

                                OutlinedButton(
                                    onClick = { showBatchDialog = true },
                                    modifier = Modifier
                                        .weight(0.7f)
                                        .height(48.dp)
                                        .testTag("downloads_batch_button")
                                ) {
                                    Icon(Icons.Rounded.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(appText("دفعي", "Batch"), maxLines = 1)
                                }
                            }
                        }
                    }
                }

                // Media Type Filter Chips
                item {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DownloadMediaType.entries.forEach { mType ->
                            val count = if (mType == DownloadMediaType.ALL) tasks.size else tasks.count { it.mediaType == mType }
                            FilterChip(
                                selected = selectedFilter == mType,
                                onClick = { selectedFilter = mType },
                                label = {
                                    Text("${appText(mType.labelAr, mType.labelEn)} ($count)")
                                },
                                modifier = Modifier.testTag("downloads_filter_${mType.name.lowercase()}")
                            )
                        }
                    }
                }

                if (filteredTasks.isEmpty()) {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, tc.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = tc.cpuAccent, modifier = Modifier.size(36.dp))
                                Text(
                                    text = appText("لا توجد تنزيلات في هذه الفئة بعد", "No downloads here yet"),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = appText(
                                        "شارك أي رابط من أي تطبيق إلى A Manager أو شغّل «الصائد العائم» لالتقاط الفيديوهات والصور والتطبيقات فوراً.",
                                        "Share any link from any app to A Manager or launch the Floating Catcher bubble to capture videos, images, and APKs instantly."
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tc.mutedText
                                )
                                OutlinedButton(
                                    onClick = { selectedSubTab = 1 },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(appText("تشغيل الصائد العائم", "Open Floating Catcher"))
                                }
                            }
                        }
                    }
                } else {
                    items(filteredTasks, key = { it.id }) { task ->
                        DownloadTaskCard(
                            task = task,
                            onPause = { onPauseDownload(task.id) },
                            onResume = { onResumeDownload(task.id) },
                            onOpen = { onOpenTask(task) },
                            onShare = { onShareTask(task) },
                            onDelete = { onDeleteDownload(task.id) }
                        )
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        } else {
            // Cross-App Floating Media Catcher Hub (NO Chrome window!)
            CrossAppFloatingCatcherHub(
                hasOverlayPermission = hasOverlayPermission,
                capturedLinksHistory = capturedLinksHistory,
                defaultConnections = connectionsFloat.roundToInt(),
                onLaunchFloatingCatcher = onLaunchFloatingCatcher,
                onOpenOverlaySettings = onOpenOverlaySettings,
                onGrabClipboardNow = {
                    val found = readClipboardUrl()
                    if (!found.isNullOrBlank()) {
                        onStartDownload(found, connectionsFloat.roundToInt(), null, "", null)
                        selectedSubTab = 0
                    }
                },
                onDownloadCapturedLink = { link ->
                    onStartDownload(link, connectionsFloat.roundToInt(), null, "", null)
                    selectedSubTab = 0
                }
            )
        }
    }
}

@Composable
private fun CrossAppFloatingCatcherHub(
    hasOverlayPermission: Boolean,
    capturedLinksHistory: List<String>,
    defaultConnections: Int,
    onLaunchFloatingCatcher: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onGrabClipboardNow: () -> Unit,
    onDownloadCapturedLink: (String) -> Unit
) {
    val tc = LocalTelemetryColors.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("floating_catcher_hub"),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, tc.ramAccent.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = tc.ramAccent.copy(alpha = 0.16f),
                            modifier = Modifier.size(52.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Radar,
                                    contentDescription = null,
                                    tint = tc.ramAccent,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = appText("صائد الملفات والوسائط العائم", "Cross-App Floating File Catcher"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = appText(
                                    "يعمل فوق أي تطبيق بدون فتح كروم! انسخ أي رابط فيديو/صورة/APK أو اضغط مشاركة إلى A Manager وسيظهر زر التنزيل فوراً.",
                                    "Works over ANY app with zero Chrome window! Copy any video/image/APK link or Share to A Manager to download immediately."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = tc.mutedText
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (hasOverlayPermission) onLaunchFloatingCatcher()
                            else onOpenOverlaySettings()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = tc.ramAccent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("launch_floating_catcher_button")
                    ) {
                        Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (hasOverlayPermission) {
                                appText("تشغيل فقاعة الصائد العائمة فوق كل التطبيقات", "Launch Floating Catcher Bubble")
                            } else {
                                appText("تفعيل إذن الظهور فوق التطبيقات أولاً", "Grant Overlay Permission First")
                            }
                        )
                    }

                    OutlinedButton(
                        onClick = onGrabClipboardNow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("catcher_grab_clipboard_button")
                    ) {
                        Icon(Icons.Rounded.ContentPasteGo, contentDescription = null, modifier = Modifier.size(18.dp), tint = tc.cpuAccent)
                        Spacer(Modifier.width(8.dp))
                        Text(appText("التقاط وتنزيل رابط الحافظة الآن ($defaultConnections x)", "Grab & Download Clipboard Link Now"))
                    }
                }
            }
        }

        // How it works (3 clear steps)
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, tc.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = appText("طرق التقاط أي ملف من أي تطبيق:", "How to capture from ANY app:"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    CatcherStepRow("1", appText("زر الصائد العائم", "Floating Bubble"), appText("اضغط عليه أثناء تصفح تيليجرام، يوتيوب، إنستغرام أو أي متصفح لالتقاط الرابط المنسوخ فوراً.", "Tap it while using Telegram, YouTube, Instagram or any browser to grab copied links instantly."))
                    CatcherStepRow("2", appText("مشاركة إلى A Manager", "Share to A Manager"), appText("من قائمة «مشاركة» داخل أي تطبيق اختر A Manager ليبدأ التحميل بالصيغة الحقيقية تلقائياً.", "Choose A Manager from the Android Share sheet in any app to auto-detect real format & download."))
                    CatcherStepRow("3", appText("حماية ذكية ضد .bin", "Smart Anti-.bin Protection"), appText("يفحص المحرك ترويسة الخادم والبايتات الأولى للملف (MP4, MKV, MP3, JPG, PNG, PDF, APK) تلقائياً.", "Sniffs server MIME headers and file magic bytes (MP4, MKV, MP3, JPG, PNG, PDF, APK) automatically."))
                }
            }
        }

        // Captured Links History
        item {
            Text(
                text = appText("الروابط الملتقطة مؤخراً (${capturedLinksHistory.size})", "Recently Captured Links (${capturedLinksHistory.size})"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        if (capturedLinksHistory.isEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, tc.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = appText("سيتم حفظ كل رابط تلتقطه هنا لتعيد تنزيله بضغطة واحدة.", "Every link captured via clipboard, Share sheet, or the floating bubble will appear here."),
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.mutedText,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(capturedLinksHistory, key = { it }) { link ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, tc.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = MultiConnectionDownloadEngine.inferFileNameFromUrl(link),
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = link,
                                style = MaterialTheme.typography.labelSmall,
                                color = tc.mutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = { onDownloadCapturedLink(link) },
                            colors = ButtonDefaults.buttonColors(containerColor = tc.ramAccent),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun CatcherStepRow(step: String, title: String, desc: String) {
    val tc = LocalTelemetryColors.current
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = tc.cpuAccent.copy(alpha = 0.16f),
            modifier = Modifier.size(28.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(step, style = MonoMetricSmall, color = tc.cpuAccent, fontWeight = FontWeight.Bold)
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = tc.mutedText)
        }
    }
}

@Composable
private fun DownloadTaskCard(
    task: DownloadTask,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val tc = LocalTelemetryColors.current
    val icon = when (task.mediaType) {
        DownloadMediaType.VIDEO -> Icons.Rounded.VideoFile
        DownloadMediaType.AUDIO -> Icons.Rounded.AudioFile
        DownloadMediaType.IMAGE -> Icons.Rounded.Image
        DownloadMediaType.APK -> Icons.Rounded.InstallMobile
        DownloadMediaType.ARCHIVE -> Icons.Rounded.Archive
        DownloadMediaType.DOCUMENT -> Icons.Rounded.Description
        else -> Icons.Rounded.Download
    }
    val statusColor = when (task.status) {
        DownloadStatus.COMPLETED -> tc.ramAccent
        DownloadStatus.DOWNLOADING, DownloadStatus.PROBING, DownloadStatus.MERGING -> tc.cpuAccent
        DownloadStatus.FAILED -> tc.dangerAccent
        DownloadStatus.PAUSED, DownloadStatus.QUEUED -> tc.batteryAccent
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.38f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("download_task_${task.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = statusColor.copy(alpha = 0.14f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (task.status == DownloadStatus.COMPLETED) Icons.Rounded.DownloadDone else icon,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${appText(task.status.labelAr, task.status.labelEn)} • ${task.requestedConnections}x ${if (task.supportsRanges) "Range" else "Stream"} • ${task.mimeType}",
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = if (task.totalBytes > 0L) "${(task.progressFraction * 100f).roundToInt()}%" else "...",
                    style = MonoMetricSmall,
                    color = statusColor
                )
            }

            if (task.segments.isNotEmpty() && task.status != DownloadStatus.COMPLETED) {
                SegmentThreadMapBar(
                    segments = task.segments,
                    activeColor = tc.ramAccent,
                    trackColor = tc.gridLine
                )
            } else {
                LinearProgressIndicator(
                    progress = { task.progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = statusColor,
                    trackColor = tc.gridLine
                )
            }

            val sizeLine = if (task.totalBytes > 0L) {
                "${formatBytes(task.downloadedBytes)} / ${formatBytes(task.totalBytes)}"
            } else {
                formatBytes(task.downloadedBytes)
            }
            val speedPart = if (task.speedBytesPerSec > 0L) " • ${formatBytes(task.speedBytesPerSec)}/s" else ""
            val etaPart = if (task.etaSeconds > 0L) " • ETA ${formatEta(task.etaSeconds)}" else ""
            val threadsPart = if (task.activeConnections > 0) " • ${task.activeConnections}/${task.requestedConnections} thr" else ""

            Text(
                text = sizeLine + speedPart + etaPart + threadsPart,
                style = MonoMetricSmall,
                color = tc.mutedText
            )

            if (!task.errorMessage.isNullOrBlank()) {
                Text(
                    text = task.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = tc.dangerAccent
                )
            }

            if (task.status == DownloadStatus.COMPLETED && task.savedDisplayPath.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = tc.ramAccent, modifier = Modifier.size(14.dp))
                    Text(
                        text = task.savedDisplayPath,
                        style = MaterialTheme.typography.labelSmall,
                        color = tc.ramAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (task.status) {
                    DownloadStatus.DOWNLOADING, DownloadStatus.PROBING, DownloadStatus.QUEUED -> {
                        OutlinedButton(
                            onClick = onPause,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(appText("إيقاف مؤقت", "Pause"))
                        }
                    }
                    DownloadStatus.PAUSED, DownloadStatus.FAILED -> {
                        Button(
                            onClick = onResume,
                            colors = ButtonDefaults.buttonColors(containerColor = tc.cpuAccent),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(appText(if (task.status == DownloadStatus.FAILED) "إعادة المحاولة" else "استئناف", "Resume"))
                        }
                    }
                    DownloadStatus.COMPLETED -> {
                        Button(
                            onClick = onOpen,
                            colors = ButtonDefaults.buttonColors(containerColor = tc.ramAccent),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(appText("فتح الملف", "Open"))
                        }
                        OutlinedButton(
                            onClick = onShare,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = appText("مشاركة", "Share"), modifier = Modifier.size(16.dp))
                        }
                    }
                    else -> {}
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("download_delete_${task.id}")
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = appText("حذف", "Delete"), tint = tc.dangerAccent)
                }
            }
        }
    }
}

@Composable
private fun SegmentThreadMapBar(
    segments: List<DownloadSegmentState>,
    activeColor: Color,
    trackColor: Color
) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(trackColor)
    ) {
        if (segments.isEmpty()) return@Canvas
        val segWidth = size.width / segments.size.toFloat()
        val gap = if (segments.size > 48) 0.5f else 1.5f
        segments.forEachIndexed { idx, seg ->
            val ratio = (seg.downloadedBytes.toFloat() / seg.totalLength.toFloat()).coerceIn(0f, 1f)
            if (ratio > 0f) {
                val x = idx * segWidth
                val w = (segWidth - gap).coerceAtLeast(1f) * ratio
                drawRoundRect(
                    color = if (seg.isDone) activeColor else activeColor.copy(alpha = 0.78f),
                    topLeft = Offset(x, 0f),
                    size = Size(w.coerceAtLeast(1f), size.height),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }
        }
    }
}

private fun formatEta(seconds: Long): String {
    val m = seconds / 60
    val s = seconds % 60
    return if (m > 0) "${m}m ${s}s" else "${s}s"
}
