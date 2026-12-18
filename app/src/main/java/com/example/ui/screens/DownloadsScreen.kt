package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.webkit.DownloadListener
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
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
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.DetectedWebMedia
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
    onConsumePendingUrl: () -> Unit,
    onStartDownload: (url: String, connections: Int, customFileName: String?, referer: String, mimeHint: String?) -> Unit,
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
    var selectedSubTab by remember { mutableIntStateOf(0) } // 0 = Manager, 1 = Browser Sniffer
    var urlInput by remember { mutableStateOf("") }
    var connectionsFloat by remember { mutableFloatStateOf(32f) }
    var selectedFilter by remember { mutableStateOf(DownloadMediaType.ALL) }
    var clipboardUrlHint by remember { mutableStateOf<String?>(null) }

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

    val activeThreadsCount = remember(tasks) { tasks.sumOf { it.activeConnections } }
    val totalSpeed = remember(tasks) { tasks.sumOf { it.speedBytesPerSec } }
    val filteredTasks = remember(tasks, selectedFilter) {
        if (selectedFilter == DownloadMediaType.ALL) tasks
        else tasks.filter { it.mediaType == selectedFilter }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Header + Sub-Tab Switcher
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = appText("محرك التنزيل الفائق (128x)", "IDM 128x Download Engine"),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (activeThreadsCount > 0) {
                            appText(
                                "نشط: $activeThreadsCount اتصال متوازي • ${formatBytes(totalSpeed)}/s",
                                "Active: $activeThreadsCount threads • ${formatBytes(totalSpeed)}/s"
                            )
                        } else {
                            appText(
                                "دعم حتى 128 اتصالاً • صائد فيديو وصور من المتصفح والتطبيقات",
                                "Up to 128 parallel threads • Video, Audio & Image Sniffer"
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (activeThreadsCount > 0) tc.ramAccent else tc.mutedText
                    )
                }
                if (tasks.any { it.status == DownloadStatus.COMPLETED }) {
                    TextButton(onClick = onClearCompleted) {
                        Text(appText("مسح المكتمل", "Clear Done"))
                    }
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedSubTab == 0,
                    onClick = { selectedSubTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("downloads_subtab_manager")
                ) {
                    Text(appText("محرك التنزيلات (${tasks.size})", "IDM Queue (${tasks.size})"), maxLines = 1)
                }
                SegmentedButton(
                    selected = selectedSubTab == 1,
                    onClick = { selectedSubTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("downloads_subtab_sniffer")
                ) {
                    Text(appText("المتصفح وصائد الوسائط", "Browser & Sniffer"), maxLines = 1)
                }
            }
        }

        if (selectedSubTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Clipboard Auto-Catcher Card
                val clipUrl = clipboardUrlHint
                if (!clipUrl.isNullOrBlank() && clipUrl != urlInput.trim()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = tc.ramAccent.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, tc.ramAccent.copy(alpha = 0.48f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.Radar, contentDescription = null, tint = tc.ramAccent)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = appText("تم رصد رابط في الحافظة:", "URL Detected in Clipboard:"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tc.ramAccent
                                    )
                                    Text(
                                        text = clipUrl,
                                        style = MonoMetricSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Button(
                                    onClick = {
                                        urlInput = clipUrl
                                        onStartDownload(clipUrl, connectionsFloat.roundToInt(), null, "", null)
                                        clipboardUrlHint = null
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = tc.ramAccent),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(appText("تنزيل", "Get"))
                                }
                            }
                        }
                    }
                }

                // New Multi-Connection Download Card (up to 128 Connections)
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, tc.cpuAccent.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = urlInput,
                                onValueChange = { urlInput = it },
                                label = { Text(appText("رابط الملف أو الفيديو أو الصورة (HTTP/HTTPS)", "Direct Video, Image, or File URL")) },
                                placeholder = { Text("https://example.com/video.mp4") },
                                singleLine = true,
                                trailingIcon = {
                                    Row {
                                        if (urlInput.isNotEmpty()) {
                                            IconButton(onClick = { urlInput = "" }) {
                                                Icon(Icons.Rounded.Clear, contentDescription = appText("مسح", "Clear"))
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                readClipboardUrl()?.let { urlInput = it }
                                            }
                                        ) {
                                            Icon(Icons.Rounded.ContentPasteGo, contentDescription = appText("لصق", "Paste"), tint = tc.cpuAccent)
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("idm_url_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = appText(
                                        "الاتصالات المتزامنة (Threads): ${connectionsFloat.roundToInt()}",
                                        "Parallel Connections: ${connectionsFloat.roundToInt()}"
                                    ),
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = tc.ramAccent.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "${connectionsFloat.roundToInt()} / 128",
                                        style = MonoMetricSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = tc.ramAccent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Slider(
                                value = connectionsFloat,
                                onValueChange = { connectionsFloat = it.roundToInt().coerceIn(1, 128).toFloat() },
                                valueRange = 1f..128f,
                                modifier = Modifier.testTag("idm_connections_slider")
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(8, 16, 32, 64, 128).forEach { preset ->
                                    val chosen = connectionsFloat.roundToInt() == preset
                                    FilterChip(
                                        selected = chosen,
                                        onClick = { connectionsFloat = preset.toFloat() },
                                        label = {
                                            Text(
                                                text = if (preset == 128) "128x MAX" else "${preset}x",
                                                style = MonoMetricSmall
                                            )
                                        },
                                        modifier = Modifier.testTag("idm_conn_preset_$preset")
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        val normalized = MultiConnectionDownloadEngine.normalizeDownloadUrl(urlInput)
                                        if (normalized != null) {
                                            onStartDownload(normalized, connectionsFloat.roundToInt(), null, "", null)
                                            urlInput = ""
                                        }
                                    },
                                    enabled = urlInput.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = tc.ramAccent),
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .height(48.dp)
                                        .testTag("idm_start_download_button")
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(appText("تنزيل بـ ${connectionsFloat.roundToInt()}x", "Download ${connectionsFloat.roundToInt()}x"), maxLines = 1)
                                }

                                OutlinedButton(
                                    onClick = { selectedSubTab = 1 },
                                    modifier = Modifier
                                        .weight(0.8f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(16.dp), tint = tc.cpuAccent)
                                    Spacer(Modifier.width(4.dp))
                                    Text(appText("صيد فيديو", "Sniff Web"), maxLines = 1)
                                }
                            }
                        }
                    }
                }

                // Filter Row by Media Type
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DownloadMediaType.entries.forEach { mType ->
                            val count = if (mType == DownloadMediaType.ALL) tasks.size else tasks.count { it.mediaType == mType }
                            FilterChip(
                                selected = selectedFilter == mType,
                                onClick = { selectedFilter = mType },
                                label = {
                                    Text("${appText(mType.labelAr, mType.labelEn)} ($count)")
                                }
                            )
                        }
                    }
                }

                if (filteredTasks.isEmpty()) {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, tc.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.DownloadDone, contentDescription = null, tint = tc.cpuAccent, modifier = Modifier.size(40.dp))
                                Text(
                                    text = appText("لا توجد تنزيلات في هذه الفئة بعد", "No downloads here yet"),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = appText(
                                        "افتح تبويب «المتصفح وصائد الوسائط» لالتقاط أي فيديو أو صوت أو صورة أثناء التصفح، أو شارك أي رابط من تطبيق خارجي إلى A Manager مباشرة!",
                                        "Open 'Browser & Sniffer' to auto-capture videos, audio & images while browsing, or Share any link from another app to A Manager!"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tc.mutedText
                                )
                            }
                        }
                    }
                } else {
                    items(filteredTasks, key = { it.id }) { task ->
                        DownloadTaskCard(
                            task = task,
                            onPause = { onPauseDownload(task.id) },
                            onResume = { onResumeDownload(task.id) },
                            onDelete = { onDeleteDownload(task.id) },
                            onOpen = { onOpenTask(task) },
                            onShare = { onShareTask(task) }
                        )
                    }
                }
            }
        } else {
            // Smart Media-Sniffing WebView Browser
            SmartMediaSnifferBrowser(
                connectionsCount = connectionsFloat.roundToInt(),
                onDownloadMedia = { media ->
                    onStartDownload(
                        media.url,
                        connectionsFloat.roundToInt(),
                        null,
                        media.sourcePageUrl,
                        media.mimeType
                    )
                    selectedSubTab = 0
                },
                onDirectDownloadUrl = { url, mime ->
                    onStartDownload(url, connectionsFloat.roundToInt(), null, url, mime)
                    selectedSubTab = 0
                }
            )
        }
    }
}

@Composable
private fun DownloadTaskCard(
    task: DownloadTask,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onDelete: () -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit
) {
    val tc = LocalTelemetryColors.current
    val mediaIcon = when (task.mediaType) {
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
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("download_task_card_${task.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(statusColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(mediaIcon, contentDescription = null, tint = statusColor)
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
                        text = "${appText(task.status.labelAr, task.status.labelEn)} • ${task.requestedConnections}x ${if (task.supportsRanges) "Range" else "Stream"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = if (task.status == DownloadStatus.COMPLETED) "100%" else "${task.progressPercent}%",
                        style = MonoMetricSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Segmented Thread Map Visualization when downloading/resuming multi-connection tasks
            if (task.segments.size > 1 && task.status != DownloadStatus.COMPLETED) {
                SegmentThreadStrip(segments = task.segments, activeColor = tc.ramAccent, trackColor = tc.gridLine)
            } else {
                LinearProgressIndicator(
                    progress = { if (task.status == DownloadStatus.COMPLETED) 1f else task.progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = statusColor,
                    trackColor = tc.gridLine
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val sizeLabel = if (task.totalBytes > 0L) {
                    "${formatBytes(task.downloadedBytes)} / ${formatBytes(task.totalBytes)}"
                } else {
                    formatBytes(task.downloadedBytes)
                }
                val speedLabel = if (task.status == DownloadStatus.DOWNLOADING && task.speedBytesPerSec > 0L) {
                    " • ${formatBytes(task.speedBytesPerSec)}/s (${task.activeConnections}t)"
                } else ""
                val etaLabel = if (task.status == DownloadStatus.DOWNLOADING && task.etaSeconds > 0L) {
                    " • ETA ${task.etaSeconds}s"
                } else ""

                Text(
                    text = "$sizeLabel$speedLabel$etaLabel",
                    style = MonoMetricSmall,
                    color = tc.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            task.errorMessage?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.labelSmall,
                    color = tc.dangerAccent,
                    maxLines = 2
                )
            }

            if (task.status == DownloadStatus.COMPLETED && task.savedDisplayPath.isNotBlank()) {
                Text(
                    text = task.savedDisplayPath,
                    style = MaterialTheme.typography.labelSmall,
                    color = tc.ramAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (task.status) {
                    DownloadStatus.QUEUED, DownloadStatus.PROBING, DownloadStatus.DOWNLOADING -> {
                        OutlinedButton(
                            onClick = onPause,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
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
                            Spacer(Modifier.width(6.dp))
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
                            Spacer(Modifier.width(6.dp))
                            Text(appText("فتح الملف", "Open"))
                        }
                        OutlinedButton(
                            onClick = onShare,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = appText("مشاركة", "Share"), modifier = Modifier.size(16.dp))
                        }
                    }
                    DownloadStatus.MERGING -> {
                        Spacer(Modifier.weight(1f))
                    }
                }

                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.Delete, contentDescription = appText("حذف", "Delete"), tint = tc.dangerAccent)
                }
            }
        }
    }
}

@Composable
private fun SegmentThreadStrip(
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
        val count = segments.size.coerceAtLeast(1)
        val segWidth = size.width / count.toFloat()
        segments.forEachIndexed { idx, seg ->
            val len = seg.totalLength.coerceAtLeast(1L)
            val frac = (seg.downloadedBytes.toFloat() / len.toFloat()).coerceIn(0f, 1f)
            if (frac > 0f) {
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(idx * segWidth + 0.5f, 0f),
                    size = Size((segWidth - 1f).coerceAtLeast(1f) * frac, size.height),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SmartMediaSnifferBrowser(
    connectionsCount: Int,
    onDownloadMedia: (DetectedWebMedia) -> Unit,
    onDirectDownloadUrl: (String, String?) -> Unit
) {
    val tc = LocalTelemetryColors.current
    var addressBarText by remember { mutableStateOf("https://www.google.com") }
    var currentPageUrl by remember { mutableStateOf("https://www.google.com") }
    var pageProgress by remember { mutableIntStateOf(0) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var showSniffedDialog by remember { mutableStateOf(false) }
    val detectedMedia = remember { mutableStateListOf<DetectedWebMedia>() }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    fun addDetectedMedia(url: String, mime: String, title: String, sourcePage: String) {
        if (!MultiConnectionDownloadEngine.isSniffableMediaUrl(url, mime)) return
        if (detectedMedia.any { it.url == url }) return
        val mType = MultiConnectionDownloadEngine.classifyMediaType(url, mime)
        val label = title.takeIf { it.isNotBlank() }
            ?: MultiConnectionDownloadEngine.inferFileNameFromUrl(url, mime)
        detectedMedia.add(
            0,
            DetectedWebMedia(
                id = url.hashCode().toString(),
                url = url,
                title = label,
                mediaType = mType,
                mimeType = mime.ifBlank { MultiConnectionDownloadEngine.inferMimeFromName(label) },
                sourcePageUrl = sourcePage
            )
        )
    }

    BackHandler(enabled = canGoBack) {
        webViewRef?.goBack()
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    if (showSniffedDialog) {
        AlertDialog(
            onDismissRequest = { showSniffedDialog = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = appText("الوسائط المكتشفة بالصفحة (${detectedMedia.size})", "Sniffed Media (${detectedMedia.size})"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                if (detectedMedia.isEmpty()) {
                    Text(
                        text = appText(
                            "شغّل أي فيديو أو تصفّح صور الصفحة ليتم التقاط الروابط الحقيقية هنا للتنزيل بسرعة ${connectionsCount}x.",
                            "Play any video or browse images on the page to capture direct media links here for ${connectionsCount}x acceleration."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.mutedText
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(detectedMedia, key = { it.url }) { item ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, tc.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = when (item.mediaType) {
                                            DownloadMediaType.VIDEO -> Icons.Rounded.VideoFile
                                            DownloadMediaType.AUDIO -> Icons.Rounded.AudioFile
                                            DownloadMediaType.IMAGE -> Icons.Rounded.Image
                                            else -> Icons.Rounded.Download
                                        },
                                        contentDescription = null,
                                        tint = tc.ramAccent
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${appText(item.mediaType.labelAr, item.mediaType.labelEn)} • ${item.url}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tc.mutedText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            showSniffedDialog = false
                                            onDownloadMedia(item)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = tc.ramAccent),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("${connectionsCount}x")
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSniffedDialog = false }) {
                    Text(appText("إغلاق", "Close"))
                }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Browser Address Bar & Controls
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = addressBarText,
                        onValueChange = { addressBarText = it },
                        singleLine = true,
                        label = { Text(appText("عنوان الموقع أو بحث", "URL or Search")) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sniffer_browser_url_input")
                    )
                    Button(
                        onClick = {
                            val target = addressBarText.trim()
                            val resolved = when {
                                target.startsWith("http://", true) || target.startsWith("https://", true) -> target
                                target.contains('.') && !target.contains(' ') -> "https://$target"
                                else -> "https://www.google.com/search?q=${android.net.Uri.encode(target)}"
                            }
                            webViewRef?.loadUrl(resolved)
                        },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(appText("انتقال", "Go"))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { webViewRef?.goBack() }, enabled = canGoBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = appText("رجوع", "Back"))
                        }
                        IconButton(onClick = { webViewRef?.goForward() }, enabled = canGoForward) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = appText("تقدم", "Forward"))
                        }
                        IconButton(onClick = { webViewRef?.reload() }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = appText("تحديث", "Refresh"))
                        }
                        IconButton(onClick = { webViewRef?.loadUrl("https://www.google.com") }) {
                            Icon(Icons.Rounded.Home, contentDescription = appText("الرئيسية", "Home"))
                        }
                    }

                    // Sniffed Media Floating Counter Pill
                    Surface(
                        onClick = { showSniffedDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        color = if (detectedMedia.isNotEmpty()) tc.ramAccent else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("sniffed_media_badge_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = if (detectedMedia.isNotEmpty()) MaterialTheme.colorScheme.onPrimary else tc.cpuAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = appText("وسائط (${detectedMedia.size})", "Media (${detectedMedia.size})"),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (detectedMedia.isNotEmpty()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (pageProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { pageProgress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                        color = tc.ramAccent
                    )
                }
            }
        }

        // Embedded WebView with Passive Request Interception + DOM Media Sniffer
        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true

                    val jsBridge = object {
                        @JavascriptInterface
                        fun onMediaFound(url: String?, mime: String?, title: String?) {
                            if (url.isNullOrBlank()) return
                            post {
                                addDetectedMedia(
                                    url = url,
                                    mime = mime.orEmpty(),
                                    title = title.orEmpty(),
                                    sourcePage = currentPageUrl
                                )
                            }
                        }
                    }
                    addJavascriptInterface(jsBridge, "AManagerSniffer")

                    setDownloadListener(DownloadListener { url, _, _, mimetype, _ ->
                        if (!url.isNullOrBlank()) {
                            onDirectDownloadUrl(url, mimetype)
                        }
                    })

                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            pageProgress = newProgress
                        }
                    }

                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            if (!url.isNullOrBlank()) {
                                currentPageUrl = url
                                addressBarText = url
                            }
                            canGoBack = view?.canGoBack() == true
                            canGoForward = view?.canGoForward() == true
                        }

                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): WebResourceResponse? {
                            val reqUrl = request?.url?.toString().orEmpty()
                            if (MultiConnectionDownloadEngine.isSniffableMediaUrl(reqUrl)) {
                                val mimeGuess = request?.requestHeaders?.get("Accept") ?: ""
                                view?.post {
                                    addDetectedMedia(reqUrl, mimeGuess, "", currentPageUrl)
                                }
                            }
                            return super.shouldInterceptRequest(view, request)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            canGoBack = view?.canGoBack() == true
                            canGoForward = view?.canGoForward() == true
                            val snifferJs = """
                                (function(){
                                  function scanMedia(){
                                    try {
                                      document.querySelectorAll('video, video source').forEach(function(el){
                                        var u = el.currentSrc || el.src;
                                        if(u && u.indexOf('http') === 0) AManagerSniffer.onMediaFound(u, el.type || 'video/mp4', document.title || 'Video');
                                      });
                                      document.querySelectorAll('audio, audio source').forEach(function(el){
                                        var u = el.currentSrc || el.src;
                                        if(u && u.indexOf('http') === 0) AManagerSniffer.onMediaFound(u, el.type || 'audio/mpeg', document.title || 'Audio');
                                      });
                                      document.querySelectorAll('img').forEach(function(img){
                                        var u = img.currentSrc || img.src;
                                        if(u && u.indexOf('http') === 0 && img.naturalWidth >= 220 && img.naturalHeight >= 160){
                                          AManagerSniffer.onMediaFound(u, 'image/jpeg', img.alt || 'Image');
                                        }
                                      });
                                    } catch(e){}
                                  }
                                  scanMedia();
                                  document.addEventListener('play', scanMedia, true);
                                  setTimeout(scanMedia, 1500);
                                })();
                            """.trimIndent()
                            view?.evaluateJavascript(snifferJs, null)
                        }
                    }

                    loadUrl(addressBarText)
                    webViewRef = this
                }
            }
        )
    }
}
