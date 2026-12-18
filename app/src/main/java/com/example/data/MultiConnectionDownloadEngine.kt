package com.example.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/**
 * IDM-Class Multi-Connection Download Engine (supports 1..128 concurrent HTTP Range connections):
 * - Probes remote server (`HEAD` + fallback `Range: bytes=0-0`) for exact byte size & `Accept-Ranges: bytes`
 * - Splits downloads across up to 128 parallel HTTP threads bounded by Semaphore + RandomAccessFile positional writes
 * - Adaptive single-stream fallback when server disables Range requests or omits Content-Length
 * - Clean Pause / Resume checkpoints persisted on disk + MediaStore.Downloads export (zero broad storage permissions)
 */
class MultiConnectionDownloadEngine(context: Context) {

    private val appContext = context.applicationContext
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val workDir: File by lazy {
        File(appContext.filesDir, "idm_work").apply { mkdirs() }
    }
    private val fallbackDownloadsDir: File by lazy {
        val ext = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        File(ext ?: appContext.filesDir, "A_Manager").apply { mkdirs() }
    }
    private val tasksJsonFile: File by lazy {
        File(appContext.filesDir, "idm_tasks_v1.json")
    }

    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val pauseFlags = ConcurrentHashMap<String, AtomicBoolean>()

    val tasks: StateFlow<List<DownloadTask>> = sharedTasks.asStateFlow()

    init {
        if (sharedTasks.value.isEmpty()) {
            loadPersistedTasks()
        }
    }

    fun startDownload(
        rawUrl: String,
        requestedConnections: Int = 32,
        customFileName: String? = null,
        refererUrl: String = "",
        mimeHint: String? = null
    ): DownloadTask? {
        val normalizedUrl = normalizeDownloadUrl(rawUrl) ?: return null
        val clampedConns = clampConnections(requestedConnections)
        val initialFileName = customFileName?.takeIf { it.isNotBlank() }
            ?: inferFileNameFromUrl(normalizedUrl, mimeHint)
        val mime = mimeHint?.takeIf { it.isNotBlank() } ?: inferMimeFromName(initialFileName)
        val mediaType = classifyMediaType(normalizedUrl, mime, initialFileName)

        val task = DownloadTask(
            id = UUID.randomUUID().toString().take(12),
            url = normalizedUrl,
            refererUrl = refererUrl,
            fileName = initialFileName,
            mimeType = mime,
            mediaType = mediaType,
            status = DownloadStatus.QUEUED,
            requestedConnections = clampedConns
        )

        updateAndPersistTasks { list -> listOf(task) + list }
        launchTaskWorker(task.id)
        syncForegroundServiceState()
        return task
    }

    fun pauseDownload(taskId: String) {
        pauseFlags[taskId]?.set(true)
        activeJobs[taskId]?.cancel()
        activeJobs.remove(taskId)
        updateTask(taskId) { cur ->
            if (cur.status == DownloadStatus.COMPLETED) cur
            else cur.copy(
                status = DownloadStatus.PAUSED,
                speedBytesPerSec = 0L,
                etaSeconds = -1L,
                activeConnections = 0
            )
        }
        syncForegroundServiceState()
    }

    fun resumeDownload(taskId: String) {
        val existing = sharedTasks.value.firstOrNull { it.id == taskId } ?: return
        if (existing.status == DownloadStatus.COMPLETED) return
        if (activeJobs[taskId]?.isActive == true) return
        updateTask(taskId) {
            it.copy(status = DownloadStatus.QUEUED, errorMessage = null)
        }
        launchTaskWorker(taskId)
        syncForegroundServiceState()
    }

    fun updateConnectionsAndResumeIfPaused(taskId: String, newConnections: Int) {
        val clamped = clampConnections(newConnections)
        updateTask(taskId) { cur ->
            cur.copy(requestedConnections = clamped)
        }
    }

    fun deleteDownload(taskId: String) {
        pauseFlags[taskId]?.set(true)
        activeJobs[taskId]?.cancel()
        activeJobs.remove(taskId)
        pauseFlags.remove(taskId)
        runCatching { partFileFor(taskId).delete() }
        updateAndPersistTasks { list -> list.filterNot { it.id == taskId } }
        syncForegroundServiceState()
    }

    fun clearCompletedDownloads() {
        updateAndPersistTasks { list ->
            list.filterNot { it.status == DownloadStatus.COMPLETED }
        }
    }

    fun buildOpenIntent(task: DownloadTask): Intent? {
        val uriStr = task.localUriString ?: return null
        val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return null
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, task.mimeType.ifBlank { "*/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildShareIntent(task: DownloadTask): Intent? {
        val uriStr = task.localUriString ?: return null
        val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return null
        return Intent(Intent.ACTION_SEND).apply {
            type = task.mimeType.ifBlank { "*/*" }
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, task.fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun partFileFor(taskId: String): File = File(workDir, "$taskId.part")

    private fun launchTaskWorker(taskId: String) {
        val cancelFlag = AtomicBoolean(false)
        pauseFlags[taskId] = cancelFlag

        val job = engineScope.launch {
            try {
                val curTask = sharedTasks.value.firstOrNull { it.id == taskId } ?: return@launch
                updateTask(taskId) {
                    it.copy(status = DownloadStatus.PROBING, errorMessage = null)
                }

                val probe = probeRemoteResource(curTask.url, curTask.refererUrl)
                if (!probe.reachable) {
                    updateTask(taskId) {
                        it.copy(
                            status = DownloadStatus.FAILED,
                            errorMessage = probe.errorMessage ?: "تعذر الاتصال بالخادم (HTTP ${probe.responseCode})",
                            activeConnections = 0,
                            speedBytesPerSec = 0L
                        )
                    }
                    return@launch
                }

                val resolvedName = sanitizeFileName(
                    probe.suggestedFileName?.takeIf { it.isNotBlank() } ?: curTask.fileName
                )
                val resolvedMime = probe.mimeType?.takeIf { it.isNotBlank() && it != "application/octet-stream" }
                    ?: curTask.mimeType
                val resolvedMediaType = classifyMediaType(probe.finalUrl, resolvedMime, resolvedName)
                val partFile = partFileFor(taskId)

                val existingSegments = curTask.segments
                val canResumeSegments = existingSegments.isNotEmpty() &&
                    probe.supportsRanges &&
                    curTask.totalBytes == probe.totalBytes &&
                    partFile.exists()

                val segmentsToUse: List<DownloadSegmentState> = if (canResumeSegments) {
                    existingSegments
                } else if (probe.supportsRanges && probe.totalBytes > 0L) {
                    buildSegments(probe.totalBytes, curTask.requestedConnections)
                } else {
                    emptyList()
                }

                updateTask(taskId) {
                    it.copy(
                        url = probe.finalUrl,
                        fileName = resolvedName,
                        mimeType = resolvedMime,
                        mediaType = resolvedMediaType,
                        totalBytes = probe.totalBytes,
                        supportsRanges = probe.supportsRanges,
                        status = DownloadStatus.DOWNLOADING,
                        segments = segmentsToUse
                    )
                }

                if (segmentsToUse.isNotEmpty()) {
                    downloadSegmentedParallel(
                        taskId = taskId,
                        url = probe.finalUrl,
                        referer = curTask.refererUrl,
                        totalBytes = probe.totalBytes,
                        maxConnections = curTask.requestedConnections,
                        initialSegments = segmentsToUse,
                        partFile = partFile,
                        pauseFlag = cancelFlag
                    )
                } else {
                    downloadSingleStream(
                        taskId = taskId,
                        url = probe.finalUrl,
                        referer = curTask.refererUrl,
                        totalBytes = probe.totalBytes,
                        partFile = partFile,
                        pauseFlag = cancelFlag
                    )
                }

                if (cancelFlag.get() || !isActive) return@launch

                // Export completed file safely to Downloads/A_Manager
                val latest = sharedTasks.value.firstOrNull { it.id == taskId } ?: return@launch
                updateTask(taskId) {
                    it.copy(status = DownloadStatus.MERGING, speedBytesPerSec = 0L, etaSeconds = 0L, activeConnections = 0)
                }
                val exported = exportToDownloads(partFile, latest.fileName, latest.mimeType)
                if (exported != null) {
                    runCatching { partFile.delete() }
                    updateTask(taskId) { cur ->
                        cur.copy(
                            status = DownloadStatus.COMPLETED,
                            downloadedBytes = cur.totalBytes.takeIf { it > 0L } ?: exported.second,
                            totalBytes = cur.totalBytes.takeIf { it > 0L } ?: exported.second,
                            localUriString = exported.first.toString(),
                            savedDisplayPath = "Downloads/A_Manager/${latest.fileName}",
                            speedBytesPerSec = 0L,
                            etaSeconds = 0L,
                            activeConnections = 0
                        )
                    }
                } else {
                    updateTask(taskId) {
                        it.copy(
                            status = DownloadStatus.FAILED,
                            errorMessage = "فشل حفظ الملف النهائي في مجلد التنزيلات",
                            activeConnections = 0
                        )
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (!cancelFlag.get()) {
                    updateTask(taskId) {
                        it.copy(
                            status = DownloadStatus.FAILED,
                            errorMessage = e.message ?: "خطأ غير متوقع أثناء التحميل",
                            speedBytesPerSec = 0L,
                            activeConnections = 0
                        )
                    }
                }
            } finally {
                activeJobs.remove(taskId)
                syncForegroundServiceState()
            }
        }
        activeJobs[taskId] = job
    }

    private suspend fun downloadSegmentedParallel(
        taskId: String,
        url: String,
        referer: String,
        totalBytes: Long,
        maxConnections: Int,
        initialSegments: List<DownloadSegmentState>,
        partFile: File,
        pauseFlag: AtomicBoolean
    ) = coroutineScope {
        RandomAccessFile(partFile, "rw").use { raf ->
            if (raf.length() != totalBytes) {
                raf.setLength(totalBytes)
            }
        }

        val segmentStates = initialSegments.toMutableList()
        val segmentDownloaded = LongArray(segmentStates.size) { segmentStates[it].downloadedBytes }
        val totalDownloaded = AtomicLong(segmentDownloaded.sum())
        val activeWorkerCount = AtomicInteger(0)
        val semaphore = Semaphore(clampConnections(maxConnections))
        val firstError = AtomicLong(0L)
        val errorMsgRef = AtomicReference<String?>(null)

        val fileWriteLock = Any()
        val raf = RandomAccessFile(partFile, "rw")

        // Speed & checkpoint sampler job
        val tickerJob = launch {
            var lastBytes = totalDownloaded.get()
            var lastTimeMs = System.currentTimeMillis()
            while (isActive && !pauseFlag.get()) {
                delay(450L)
                val now = System.currentTimeMillis()
                val curBytes = totalDownloaded.get()
                val dtMs = (now - lastTimeMs).coerceAtLeast(1L)
                val speed = ((curBytes - lastBytes).coerceAtLeast(0L) * 1000L) / dtMs
                val remaining = (totalBytes - curBytes).coerceAtLeast(0L)
                val eta = if (speed > 0L) remaining / speed else -1L
                lastBytes = curBytes
                lastTimeMs = now

                val snapshotSegs = synchronized(segmentStates) {
                    segmentStates.mapIndexed { idx, s ->
                        val dl = segmentDownloaded[idx]
                        s.copy(downloadedBytes = dl, isDone = dl >= s.totalLength)
                    }
                }
                updateTask(taskId) { cur ->
                    if (cur.status != DownloadStatus.DOWNLOADING) cur
                    else cur.copy(
                        downloadedBytes = curBytes,
                        speedBytesPerSec = speed,
                        etaSeconds = eta,
                        activeConnections = activeWorkerCount.get(),
                        segments = snapshotSegs
                    )
                }
            }
        }

        try {
            val workers = segmentStates.mapIndexed { idx, seg ->
                async(Dispatchers.IO) {
                    if (seg.isDone || seg.downloadedBytes >= seg.totalLength) return@async
                    semaphore.withPermit {
                        if (pauseFlag.get() || !isActive) return@withPermit
                        activeWorkerCount.incrementAndGet()
                        try {
                            var attempts = 0
                            while (attempts < 3 && !pauseFlag.get() && isActive) {
                                attempts++
                                val startOffset = seg.startByte + segmentDownloaded[idx]
                                val endOffset = seg.endByte
                                if (startOffset > endOffset) break

                                try {
                                    val conn = openHttpConnection(url, referer, connectTimeout = 12_000, readTimeout = 20_000)
                                    conn.setRequestProperty("Range", "bytes=$startOffset-$endOffset")
                                    val code = conn.responseCode
                                    if (code !in listOf(HttpURLConnection.HTTP_PARTIAL, HttpURLConnection.HTTP_OK)) {
                                        conn.disconnect()
                                        throw IllegalStateException("HTTP $code")
                                    }
                                    conn.inputStream.use { input ->
                                        val buf = ByteArray(16 * 1024)
                                        var pos = startOffset
                                        while (!pauseFlag.get() && isActive) {
                                            val maxRead = minOf(buf.size.toLong(), endOffset - pos + 1L).toInt()
                                            if (maxRead <= 0) break
                                            val read = input.read(buf, 0, maxRead)
                                            if (read == -1) break
                                            synchronized(fileWriteLock) {
                                                raf.seek(pos)
                                                raf.write(buf, 0, read)
                                            }
                                            pos += read
                                            segmentDownloaded[idx] += read.toLong()
                                            totalDownloaded.addAndGet(read.toLong())
                                        }
                                    }
                                    conn.disconnect()
                                    if (segmentDownloaded[idx] >= seg.totalLength) break
                                } catch (ex: Throwable) {
                                    if (attempts >= 3 && !pauseFlag.get()) {
                                        if (firstError.compareAndSet(0L, 1L)) {
                                            errorMsgRef.set(ex.message ?: "خطأ في الاتصال بأحد الأجزاء")
                                        }
                                    } else {
                                        delay(350L * attempts)
                                    }
                                }
                            }
                        } finally {
                            activeWorkerCount.decrementAndGet()
                        }
                    }
                }
            }
            workers.awaitAll()
        } finally {
            tickerJob.cancel()
            runCatching { raf.close() }
        }

        val err = errorMsgRef.get()
        if (!pauseFlag.get() && err != null && totalDownloaded.get() < totalBytes) {
            throw IllegalStateException(err)
        }
    }

    private suspend fun downloadSingleStream(
        taskId: String,
        url: String,
        referer: String,
        totalBytes: Long,
        partFile: File,
        pauseFlag: AtomicBoolean
    ) = coroutineScope {
        val written = AtomicLong(0L)
        val tickerJob = launch {
            var last = 0L
            var lastTime = System.currentTimeMillis()
            while (isActive && !pauseFlag.get()) {
                delay(450L)
                val now = System.currentTimeMillis()
                val cur = written.get()
                val dt = (now - lastTime).coerceAtLeast(1L)
                val speed = ((cur - last).coerceAtLeast(0L) * 1000L) / dt
                val eta = if (speed > 0L && totalBytes > 0L) (totalBytes - cur).coerceAtLeast(0L) / speed else -1L
                last = cur
                lastTime = now
                updateTask(taskId) { task ->
                    if (task.status != DownloadStatus.DOWNLOADING) task
                    else task.copy(
                        downloadedBytes = cur,
                        speedBytesPerSec = speed,
                        etaSeconds = eta,
                        activeConnections = 1
                    )
                }
            }
        }
        try {
            val conn = openHttpConnection(url, referer, connectTimeout = 12_000, readTimeout = 25_000)
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                throw IllegalStateException("HTTP $code")
            }
            conn.inputStream.use { input ->
                partFile.outputStream().use { out ->
                    val buf = ByteArray(16 * 1024)
                    while (!pauseFlag.get() && isActive) {
                        val read = input.read(buf)
                        if (read == -1) break
                        out.write(buf, 0, read)
                        written.addAndGet(read.toLong())
                    }
                }
            }
            conn.disconnect()
        } finally {
            tickerJob.cancel()
        }
    }

    private data class RemoteProbe(
        val reachable: Boolean,
        val finalUrl: String,
        val totalBytes: Long = -1L,
        val supportsRanges: Boolean = false,
        val mimeType: String? = null,
        val suggestedFileName: String? = null,
        val responseCode: Int = 0,
        val errorMessage: String? = null
    )

    private fun probeRemoteResource(rawUrl: String, referer: String): RemoteProbe {
        var currentUrl = rawUrl
        var redirects = 0
        while (redirects < 5) {
            val probeGet = runCatching {
                val conn = openHttpConnection(currentUrl, referer, connectTimeout = 10_000, readTimeout = 12_000)
                conn.requestMethod = "GET"
                conn.setRequestProperty("Range", "bytes=0-0")
                val code = conn.responseCode
                if (code in 300..399) {
                    val loc = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (!loc.isNullOrBlank()) {
                        currentUrl = URL(URL(currentUrl), loc).toString()
                        redirects++
                        return@runCatching null
                    }
                }
                val contentRange = conn.getHeaderField("Content-Range")
                val acceptRanges = conn.getHeaderField("Accept-Ranges")
                val contentLengthHeader = conn.getHeaderField("Content-Length")?.toLongOrNull() ?: -1L
                val totalFromRange = contentRange?.substringAfterLast('/')?.toLongOrNull()
                val totalBytes = totalFromRange ?: if (code == HttpURLConnection.HTTP_OK) contentLengthHeader else -1L
                val supportsRanges = (code == HttpURLConnection.HTTP_PARTIAL ||
                    acceptRanges.equals("bytes", ignoreCase = true)) && totalBytes > 0L
                val dispName = parseContentDispositionFilename(conn.getHeaderField("Content-Disposition"))
                val mime = conn.contentType?.substringBefore(';')?.trim()
                conn.disconnect()
                RemoteProbe(
                    reachable = code in 200..299,
                    finalUrl = currentUrl,
                    totalBytes = totalBytes,
                    supportsRanges = supportsRanges,
                    mimeType = mime,
                    suggestedFileName = dispName,
                    responseCode = code,
                    errorMessage = if (code !in 200..299) "HTTP $code" else null
                )
            }.getOrElse { err ->
                RemoteProbe(
                    reachable = false,
                    finalUrl = currentUrl,
                    errorMessage = err.message ?: "تعذر الوصول للرابط"
                )
            }
            if (probeGet != null) return probeGet
        }
        return RemoteProbe(reachable = false, finalUrl = currentUrl, errorMessage = "Too many redirects")
    }

    private fun openHttpConnection(
        urlStr: String,
        referer: String,
        connectTimeout: Int,
        readTimeout: Int
    ): HttpURLConnection {
        val conn = URL(urlStr).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = true
        conn.connectTimeout = connectTimeout
        conn.readTimeout = readTimeout
        conn.setRequestProperty(
            "User-Agent",
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
        )
        conn.setRequestProperty("Accept", "*/*")
        if (referer.isNotBlank()) {
            conn.setRequestProperty("Referer", referer)
        }
        return conn
    }

    private fun exportToDownloads(partFile: File, fileName: String, mimeType: String): Pair<Uri, Long>? {
        val fileLen = partFile.length()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = appContext.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType.ifBlank { "application/octet-stream" })
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/A_Manager")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val uri = runCatching { resolver.insert(collection, values) }.getOrNull()
            if (uri != null) {
                val ok = runCatching {
                    resolver.openOutputStream(uri)?.use { out ->
                        partFile.inputStream().use { input ->
                            input.copyTo(out, 32 * 1024)
                        }
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    true
                }.getOrDefault(false)
                if (ok) return uri to fileLen
                runCatching { resolver.delete(uri, null, null) }
            }
        }
        // Fallback: app-scoped external Downloads folder + FileProvider URI (zero storage permissions needed)
        return runCatching {
            val dest = File(fallbackDownloadsDir, uniqueFileName(fallbackDownloadsDir, fileName))
            partFile.inputStream().use { input ->
                dest.outputStream().use { out -> input.copyTo(out, 32 * 1024) }
            }
            val uri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", dest)
            uri to fileLen
        }.getOrNull()
    }

    private fun uniqueFileName(dir: File, desired: String): String {
        val base = desired.substringBeforeLast('.', desired)
        val ext = desired.substringAfterLast('.', "")
        var candidate = desired
        var idx = 1
        while (File(dir, candidate).exists() && idx < 500) {
            candidate = if (ext.isNotEmpty()) "${base}_($idx).$ext" else "${base}_($idx)"
            idx++
        }
        return candidate
    }

    private fun updateTask(taskId: String, transform: (DownloadTask) -> DownloadTask) {
        updateAndPersistTasks { list ->
            list.map { if (it.id == taskId) transform(it) else it }
        }
    }

    private fun updateAndPersistTasks(transform: (List<DownloadTask>) -> List<DownloadTask>) {
        synchronized(persistLock) {
            val next = transform(sharedTasks.value)
            sharedTasks.value = next
            savePersistedTasksLocked(next)
        }
    }

    private fun syncForegroundServiceState() {
        val active = sharedTasks.value.any {
            it.status == DownloadStatus.QUEUED ||
                it.status == DownloadStatus.PROBING ||
                it.status == DownloadStatus.DOWNLOADING ||
                it.status == DownloadStatus.MERGING
        }
        com.example.download.DownloadForegroundService.sync(appContext, active)
    }

    private fun loadPersistedTasks() {
        synchronized(persistLock) {
            if (!tasksJsonFile.exists()) return
            val arr = runCatching { JSONArray(tasksJsonFile.readText()) }.getOrNull() ?: return
            val loaded = mutableListOf<DownloadTask>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val statusName = obj.optString("status", DownloadStatus.PAUSED.name)
                val parsedStatus = runCatching { DownloadStatus.valueOf(statusName) }.getOrDefault(DownloadStatus.PAUSED)
                val settledStatus = if (parsedStatus == DownloadStatus.DOWNLOADING || parsedStatus == DownloadStatus.PROBING || parsedStatus == DownloadStatus.QUEUED) {
                    DownloadStatus.PAUSED
                } else parsedStatus

                val segsJson = obj.optJSONArray("segments")
                val segs = mutableListOf<DownloadSegmentState>()
                if (segsJson != null) {
                    for (j in 0 until segsJson.length()) {
                        val s = segsJson.optJSONObject(j) ?: continue
                        segs.add(
                            DownloadSegmentState(
                                index = s.optInt("index"),
                                startByte = s.optLong("start"),
                                endByte = s.optLong("end"),
                                downloadedBytes = s.optLong("dl"),
                                isDone = s.optBoolean("done")
                            )
                        )
                    }
                }
                loaded.add(
                    DownloadTask(
                        id = obj.optString("id"),
                        url = obj.optString("url"),
                        refererUrl = obj.optString("referer", ""),
                        fileName = obj.optString("fileName", "download.bin"),
                        mimeType = obj.optString("mimeType", "application/octet-stream"),
                        mediaType = runCatching {
                            DownloadMediaType.valueOf(obj.optString("mediaType", DownloadMediaType.OTHER.name))
                        }.getOrDefault(DownloadMediaType.OTHER),
                        totalBytes = obj.optLong("totalBytes", -1L),
                        downloadedBytes = obj.optLong("downloadedBytes", 0L),
                        status = settledStatus,
                        requestedConnections = clampConnections(obj.optInt("requestedConnections", 32)),
                        supportsRanges = obj.optBoolean("supportsRanges", false),
                        localUriString = obj.optString("localUri", "").takeIf { it.isNotBlank() },
                        savedDisplayPath = obj.optString("savedPath", ""),
                        errorMessage = obj.optString("error", "").takeIf { it.isNotBlank() },
                        createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis()),
                        segments = segs
                    )
                )
            }
            sharedTasks.value = loaded
        }
    }

    private fun savePersistedTasksLocked(tasks: List<DownloadTask>) {
        runCatching {
            val arr = JSONArray()
            tasks.take(80).forEach { t ->
                val obj = JSONObject().apply {
                    put("id", t.id)
                    put("url", t.url)
                    put("referer", t.refererUrl)
                    put("fileName", t.fileName)
                    put("mimeType", t.mimeType)
                    put("mediaType", t.mediaType.name)
                    put("totalBytes", t.totalBytes)
                    put("downloadedBytes", t.downloadedBytes)
                    put("status", t.status.name)
                    put("requestedConnections", t.requestedConnections)
                    put("supportsRanges", t.supportsRanges)
                    put("localUri", t.localUriString.orEmpty())
                    put("savedPath", t.savedDisplayPath)
                    put("error", t.errorMessage.orEmpty())
                    put("createdAtMs", t.createdAtMs)
                    val segArr = JSONArray()
                    t.segments.forEach { s ->
                        segArr.put(
                            JSONObject().apply {
                                put("index", s.index)
                                put("start", s.startByte)
                                put("end", s.endByte)
                                put("dl", s.downloadedBytes)
                                put("done", s.isDone)
                            }
                        )
                    }
                    put("segments", segArr)
                }
                arr.put(obj)
            }
            tasksJsonFile.writeText(arr.toString())
        }
    }

    companion object {
        const val MIN_CONNECTIONS = 1
        const val MAX_CONNECTIONS = 128
        private const val MIN_CHUNK_BYTES = 16 * 1024L

        private val persistLock = Any()
        private val sharedTasks = MutableStateFlow<List<DownloadTask>>(emptyList())

        fun clampConnections(requested: Int): Int = requested.coerceIn(MIN_CONNECTIONS, MAX_CONNECTIONS)

        /**
         * Splits [totalBytes] cleanly across up to [requestedConnections] (1..128) byte ranges
         * while avoiding empty zero-byte workers on tiny files.
         */
        fun buildSegments(totalBytes: Long, requestedConnections: Int): List<DownloadSegmentState> {
            if (totalBytes <= 0L) return emptyList()
            val clamped = clampConnections(requestedConnections)
            val maxBySize = (totalBytes / MIN_CHUNK_BYTES).toInt().coerceAtLeast(1)
            val count = minOf(clamped, maxBySize)
            val chunkSize = totalBytes / count
            val segments = ArrayList<DownloadSegmentState>(count)
            var offset = 0L
            for (i in 0 until count) {
                val end = if (i == count - 1) totalBytes - 1L else (offset + chunkSize - 1L)
                segments.add(
                    DownloadSegmentState(
                        index = i,
                        startByte = offset,
                        endByte = end
                    )
                )
                offset = end + 1L
            }
            return segments
        }

        fun normalizeDownloadUrl(raw: String): String? {
            val trimmed = raw.trim()
            if (trimmed.isBlank()) return null
            val extracted = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)
                .find(trimmed)?.value ?: trimmed
            return when {
                extracted.startsWith("http://", ignoreCase = true) ||
                    extracted.startsWith("https://", ignoreCase = true) -> extracted
                extracted.contains('.') && !extracted.contains(' ') -> "https://$extracted"
                else -> null
            }
        }

        fun parseContentDispositionFilename(header: String?): String? {
            if (header.isNullOrBlank()) return null
            val utfMatch = Regex("""filename\*\s*=\s*(?:UTF-8'')?([^;]+)""", RegexOption.IGNORE_CASE).find(header)
            if (utfMatch != null) {
                val decoded = runCatching {
                    URLDecoder.decode(utfMatch.groupValues[1].trim().trim('"'), "UTF-8")
                }.getOrNull()
                if (!decoded.isNullOrBlank()) return decoded
            }
            val plainMatch = Regex("""filename\s*=\s*"?([^";]+)"?""", RegexOption.IGNORE_CASE).find(header)
            return plainMatch?.groupValues?.getOrNull(1)?.trim()
        }

        fun sanitizeFileName(raw: String): String {
            val clean = raw.replace(Regex("""[\\/:*?"<>|\r\n]+"""), "_").trim()
            return clean.ifBlank { "download_${System.currentTimeMillis() % 100000}.bin" }.take(140)
        }

        fun inferFileNameFromUrl(url: String, mimeHint: String? = null): String {
            val withoutQuery = url.substringBefore('?').substringBefore('#')
            val lastSeg = runCatching {
                URLDecoder.decode(withoutQuery.substringAfterLast('/'), "UTF-8")
            }.getOrNull().orEmpty()
            val candidate = sanitizeFileName(lastSeg)
            if (candidate.contains('.') && !candidate.startsWith('.')) {
                return candidate
            }
            val ext = mimeHint?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
                ?: "bin"
            return "AManager_${System.currentTimeMillis() % 100000}.$ext"
        }

        fun inferMimeFromName(fileName: String): String {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            if (ext.isNotBlank()) {
                MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)?.let { return it }
            }
            return when (ext) {
                "mp4", "m4v" -> "video/mp4"
                "webm" -> "video/webm"
                "mkv" -> "video/x-matroska"
                "m3u8" -> "application/vnd.apple.mpegurl"
                "mp3" -> "audio/mpeg"
                "m4a" -> "audio/mp4"
                "jpg", "jpeg" -> "image/jpeg"
                "png" -> "image/png"
                "webp" -> "image/webp"
                "gif" -> "image/gif"
                "apk" -> "application/vnd.android.package-archive"
                "zip" -> "application/zip"
                "pdf" -> "application/pdf"
                else -> "application/octet-stream"
            }
        }

        fun classifyMediaType(url: String, mimeType: String?, fileName: String? = null): DownloadMediaType {
            val mime = mimeType.orEmpty().lowercase()
            val lowerUrl = url.lowercase().substringBefore('?').substringBefore('#')
            val ext = (fileName ?: lowerUrl).substringAfterLast('.', "").lowercase()
            return when {
                mime.startsWith("video/") ||
                    ext in setOf("mp4", "mkv", "webm", "mov", "avi", "flv", "ts", "m4v", "m3u8", "mpd") ||
                    url.contains("mime=video", ignoreCase = true) -> DownloadMediaType.VIDEO
                mime.startsWith("audio/") ||
                    ext in setOf("mp3", "m4a", "aac", "ogg", "opus", "flac", "wav") ||
                    url.contains("mime=audio", ignoreCase = true) -> DownloadMediaType.AUDIO
                mime.startsWith("image/") ||
                    ext in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "avif", "svg") -> DownloadMediaType.IMAGE
                ext == "apk" || ext == "xapk" || mime.contains("android.package-archive") -> DownloadMediaType.APK
                ext in setOf("zip", "rar", "7z", "tar", "gz", "xz") || mime.contains("zip") || mime.contains("compressed") -> DownloadMediaType.ARCHIVE
                ext in setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "txt", "csv") || mime.contains("pdf") -> DownloadMediaType.DOCUMENT
                else -> DownloadMediaType.OTHER
            }
        }

        fun isSniffableMediaUrl(url: String, mimeHint: String? = null): Boolean {
            if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) return false
            val lower = url.lowercase()
            if (lower.endsWith(".js") || lower.endsWith(".css") || lower.endsWith(".woff2") || lower.endsWith(".ico")) {
                return false
            }
            val type = classifyMediaType(url, mimeHint)
            return type in setOf(
                DownloadMediaType.VIDEO,
                DownloadMediaType.AUDIO,
                DownloadMediaType.IMAGE,
                DownloadMediaType.ARCHIVE,
                DownloadMediaType.DOCUMENT,
                DownloadMediaType.APK
            )
        }
    }
}
