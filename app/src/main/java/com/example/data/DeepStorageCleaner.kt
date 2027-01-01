package com.example.data

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
import java.io.File

data class SelectiveCleanOutcome(
    val clearedStorageBytes: Long,
    val deletedItemCount: Int,
    val freedRamBytes: Long,
    val trimmedProcessCount: Int,
    val usedPrivilegedTrim: Boolean
)

class DeepStorageCleaner(
    private val context: Context,
    private val privilegeBridge: ElevatedPrivilegeBridge
) {

    fun buildCategorizedScan(
        apps: List<ManagedAppInfo>,
        reclaimableRamBytes: Long,
        existingCategories: List<JunkCategoryGroup> = emptyList(),
        existingSafFolderLabel: String? = null,
        includePrivilegedDiskProbe: Boolean = true
    ): CleanScanResult {
        val ownCache = folderSize(context.cacheDir) + (context.externalCacheDir?.let { folderSize(it) } ?: 0L)
        val codeCache = folderSize(context.codeCacheDir)
        val internalTempFiles = listInternalTempFiles()
        val internalTempBytes = internalTempFiles.sumOf { it.length() }

        val heavyCacheApps = apps
            .filter { it.cacheBytes > 1024L * 512L }
            .sortedByDescending { it.cacheBytes }
            .take(15)
        val largeApps = apps
            .filter { (it.appBytes + it.dataBytes) > 10L * 1024L * 1024L }
            .sortedByDescending { it.appBytes + it.dataBytes }
            .take(10)
        val externalTotal = apps.sumOf { it.cacheBytes }

        val groups = mutableListOf<JunkCategoryGroup>()
        val hasShell = privilegeBridge.isShellPrivileged()

        // 1. App Private & Code Cache + local temp/logs
        val privateItems = mutableListOf<JunkScanItem>()
        if (ownCache > 0L) {
            privateItems.add(
                JunkScanItem(
                    id = "sys_own_cache",
                    category = JunkCategoryType.APP_PRIVATE_CACHE,
                    title = "ذاكرة الكاش المؤقتة للتطبيق (App Cache)",
                    subtitle = "cacheDir & externalCacheDir",
                    sizeBytes = ownCache,
                    isSelected = true,
                    isSystemInternalClean = true
                )
            )
        }
        if (codeCache > 0L) {
            privateItems.add(
                JunkScanItem(
                    id = "sys_code_cache",
                    category = JunkCategoryType.APP_PRIVATE_CACHE,
                    title = "كاش الترجمة البرمجية (Code/JIT Cache)",
                    subtitle = "codeCacheDir",
                    sizeBytes = codeCache,
                    isSelected = true,
                    isSystemInternalClean = true
                )
            )
        }
        internalTempFiles.forEach { file ->
            val cat = if (file.length() == 0L) JunkCategoryType.RESIDUAL_AND_EMPTY else JunkCategoryType.TEMP_AND_LOGS
            privateItems.add(
                JunkScanItem(
                    id = "local_${file.absolutePath.hashCode()}",
                    category = cat,
                    title = file.name,
                    subtitle = file.parentFile?.name ?: "files",
                    sizeBytes = file.length(),
                    isSelected = true,
                    filePath = file.absolutePath
                )
            )
        }
        val appPrivateOnly = privateItems.filter { it.category == JunkCategoryType.APP_PRIVATE_CACHE }
        if (appPrivateOnly.isNotEmpty()) {
            groups.add(JunkCategoryGroup(JunkCategoryType.APP_PRIVATE_CACHE, appPrivateOnly))
        }

        // 2. Installed App Caches (StorageStatsManager)
        if (heavyCacheApps.isNotEmpty()) {
            val cacheItems = if (hasShell) {
                listOf(
                    JunkScanItem(
                        id = "priv_trim_all_caches",
                        category = JunkCategoryType.INSTALLED_APP_CACHES,
                        title = "تنظيف كاش جميع التطبيقات تلقائياً (${privilegeBridge.status.value.activeTier.badge})",
                        subtitle = "${heavyCacheApps.size} تطبيق بكاش مرتفع عبر pm trim-caches",
                        sizeBytes = externalTotal.coerceAtLeast(heavyCacheApps.sumOf { it.cacheBytes }),
                        isSelected = true,
                        isPrivilegedCacheTrim = true
                    )
                ) + heavyCacheApps.map { app ->
                    JunkScanItem(
                        id = "appcache_${app.packageName}",
                        category = JunkCategoryType.INSTALLED_APP_CACHES,
                        title = app.appName,
                        subtitle = app.packageName,
                        sizeBytes = app.cacheBytes,
                        isSelected = false,
                        packageName = app.packageName
                    )
                }
            } else {
                heavyCacheApps.map { app ->
                    JunkScanItem(
                        id = "appcache_${app.packageName}",
                        category = JunkCategoryType.INSTALLED_APP_CACHES,
                        title = app.appName,
                        subtitle = "يتطلب المحرك اللاسلكي/Root أو مسح يدوي من الإعدادات",
                        sizeBytes = app.cacheBytes,
                        isSelected = false,
                        packageName = app.packageName
                    )
                }
            }
            groups.add(JunkCategoryGroup(JunkCategoryType.INSTALLED_APP_CACHES, cacheItems))
        }

        // 3. Privileged safe shell caches & thumbnails (strictly safe cache/thumb dirs when ADB Engine/Root active)
        val privJunkItems = if (includePrivilegedDiskProbe && hasShell) {
            scanPrivilegedSafeCacheDirectories()
        } else {
            emptyList()
        }

        // 4. Merge SAF-scanned items + local non-cache temp/empty + privileged shell items by category
        val dynamicItems = mutableListOf<JunkScanItem>()
        dynamicItems.addAll(privateItems.filter { it.category != JunkCategoryType.APP_PRIVATE_CACHE })
        dynamicItems.addAll(privJunkItems)
        existingCategories.forEach { oldGroup ->
            oldGroup.items
                .filter { it.safUriString != null }
                .forEach { safItem -> dynamicItems.add(safItem) }
        }

        val dynamicByCat = dynamicItems
            .distinctBy { it.id }
            .groupBy { it.category }

        listOf(
            JunkCategoryType.THUMBNAIL_CACHES,
            JunkCategoryType.TEMP_AND_LOGS,
            JunkCategoryType.RESIDUAL_AND_EMPTY,
            JunkCategoryType.OBSOLETE_APKS
        ).forEach { catType ->
            val catItems = dynamicByCat[catType].orEmpty().sortedByDescending { it.sizeBytes }
            if (catItems.isNotEmpty()) {
                groups.add(JunkCategoryGroup(catType, catItems))
            }
        }

        // 5. Background RAM Processes category
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val activeBgCount = runCatching {
            am?.runningAppProcesses?.count { it.processName != context.packageName } ?: 0
        }.getOrDefault(0).coerceAtLeast(apps.count { !it.isProtected && it.isActiveRecently })

        if (reclaimableRamBytes > 0L || activeBgCount > 0) {
            val ramItems = listOf(
                JunkScanItem(
                    id = "ram_bg_processes",
                    category = JunkCategoryType.RAM_BACKGROUND,
                    title = "تحرير الذاكرة العشوائية وتقليص الخلفية",
                    subtitle = "$activeBgCount عملية/تطبيق غير محمي بالخلفية",
                    sizeBytes = reclaimableRamBytes.coerceAtLeast(0L),
                    isSelected = true,
                    isRamTrim = true
                )
            )
            groups.add(JunkCategoryGroup(JunkCategoryType.RAM_BACKGROUND, ramItems))
        }

        // Preserve expanded state from previous scan if categories match
        val prevExpandedMap = existingCategories.associate { it.type to it.isExpanded }
        val finalGroups = groups.map { grp ->
            val expanded = prevExpandedMap[grp.type] ?: (grp.type == JunkCategoryType.OBSOLETE_APKS)
            grp.copy(isExpanded = expanded)
        }

        val persistedSafFiles = existingCategories
            .flatMap { it.items }
            .filter { it.safUriString != null }
            .map { SafJunkFile(it.safUriString!!, it.title, it.sizeBytes) }

        return CleanScanResult(
            ownCacheBytes = ownCache,
            codeCacheBytes = codeCache,
            tempFilesBytes = internalTempBytes,
            externalAppCacheBytes = externalTotal,
            heavyCacheApps = heavyCacheApps,
            largeApps = largeApps,
            safJunkFiles = persistedSafFiles,
            safFolderLabel = existingSafFolderLabel,
            categories = finalGroups,
            reclaimableRamBytes = reclaimableRamBytes,
            isScanning = false,
            hasScanned = true
        )
    }

    fun scanSafTreeCategorized(treeUri: Uri): Pair<String, List<JunkScanItem>> {
        val resolver = context.contentResolver
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val folderName = treeDocId.substringAfterLast(':').substringAfterLast('/').ifBlank { "المجلد المحدد" }
        val found = mutableListOf<JunkScanItem>()

        fun scanDir(parentDocId: String, parentLabel: String, depth: Int) {
            if (depth > 4 || found.size >= 300) return
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE
            )
            runCatching {
                resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)
                    while (cursor.moveToNext() && found.size < 300) {
                        val docId = cursor.getString(idCol) ?: continue
                        val name = cursor.getString(nameCol) ?: continue
                        val mime = cursor.getString(mimeCol) ?: ""
                        val size = cursor.getLong(sizeCol).coerceAtLeast(0L)
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)

                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            val dirLower = name.lowercase()
                            // Skip user camera originals folder, but DO allow .thumbnails / temp subdirs
                            val skipDir = dirLower == "camera" || dirLower == "screenshots"
                            if (!skipDir) {
                                scanDir(docId, "$parentLabel/$name", depth + 1)
                            }
                        } else {
                            val cat = classifySafFile(name, size)
                            if (cat != null) {
                                found.add(
                                    JunkScanItem(
                                        id = "saf_${docUri.toString().hashCode()}",
                                        category = cat,
                                        title = name,
                                        subtitle = parentLabel,
                                        sizeBytes = size,
                                        isSelected = cat.isSafeDefault,
                                        safUriString = docUri.toString()
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        scanDir(treeDocId, folderName, 0)
        return folderName to found.sortedByDescending { it.sizeBytes }
    }

    private fun scanPrivilegedSafeCacheDirectories(): List<JunkScanItem> {
        if (!privilegeBridge.isShellPrivileged()) return emptyList()
        val items = mutableListOf<JunkScanItem>()
        val cmd = """
            for d in /sdcard/DCIM/.thumbnails /sdcard/Pictures/.thumbnails /sdcard/Movies/.thumbnails; do
                if [ -d "${'$'}d" ]; then
                    kb=$(du -sk "${'$'}d" 2>/dev/null | cut -f1)
                    if [ -n "${'$'}kb" ] && [ "${'$'}kb" -gt 64 ] 2>/dev/null; then
                        echo "THUMB|${'$'}d|${'$'}kb"
                    fi
                fi
            done
            for c in /sdcard/Android/data/*/cache /sdcard/Android/data/*/code_cache; do
                if [ -d "${'$'}c" ]; then
                    kb=$(du -sk "${'$'}c" 2>/dev/null | cut -f1)
                    if [ -n "${'$'}kb" ] && [ "${'$'}kb" -gt 256 ] 2>/dev/null; then
                        echo "ACACHE|${'$'}c|${'$'}kb"
                    fi
                fi
            done | sort -t'|' -k3 -nr | head -n 30
            for f in /sdcard/Download/*.tmp /sdcard/Download/*.temp /sdcard/Download/*.log /sdcard/Download/*.bak /sdcard/Download/*.crdownload /sdcard/Download/*.part /sdcard/Download/*.exo; do
                if [ -f "${'$'}f" ]; then
                    sz=$(wc -c < "${'$'}f" 2>/dev/null || echo 0)
                    echo "TEMP|${'$'}f|${'$'}sz"
                fi
            done
        """.trimIndent()

        val res = privilegeBridge.execPrivileged(cmd, timeoutMs = 4500L)
        if (!res.success && res.output.isBlank()) return emptyList()

        res.output.lineSequence().forEach { raw ->
            val parts = raw.trim().split("|")
            if (parts.size == 3) {
                val kind = parts[0]
                val path = parts[1]
                val num = parts[2].toLongOrNull() ?: 0L
                when (kind) {
                    "THUMB" -> items.add(
                        JunkScanItem(
                            id = "sh_thumb_${path.hashCode()}",
                            category = JunkCategoryType.THUMBNAIL_CACHES,
                            title = File(path).parentFile?.name?.let { "مصغّرات $it" } ?: "مصغّرات الصور",
                            subtitle = path,
                            sizeBytes = num * 1024L,
                            isSelected = true,
                            shellPath = path
                        )
                    )
                    "ACACHE" -> {
                        val pkg = path.removePrefix("/sdcard/Android/data/").substringBefore("/")
                        items.add(
                            JunkScanItem(
                                id = "sh_acache_${pkg.hashCode()}",
                                category = JunkCategoryType.INSTALLED_APP_CACHES,
                                title = "كاش Android/data: $pkg",
                                subtitle = path,
                                sizeBytes = num * 1024L,
                                isSelected = true,
                                shellPath = path,
                                packageName = pkg
                            )
                        )
                    }
                    "TEMP" -> items.add(
                        JunkScanItem(
                            id = "sh_temp_${path.hashCode()}",
                            category = JunkCategoryType.TEMP_AND_LOGS,
                            title = File(path).name,
                            subtitle = path,
                            sizeBytes = num,
                            isSelected = true,
                            shellPath = path
                        )
                    )
                }
            }
        }
        return items
    }

    fun executeSelectiveClean(
        categories: List<JunkCategoryGroup>,
        onClearInternalCaches: () -> Long,
        onRunRamTrim: () -> BoostOutcome
    ): SelectiveCleanOutcome {
        val selectedItems = categories.flatMap { it.items }.filter { it.isSelected }
        val beforeFree = runCatching { StatFs(Environment.getDataDirectory().path).availableBytes }.getOrDefault(0L)

        var clearedBytes = 0L
        var deletedCount = 0
        var usedDeepTrim = false

        // 1. Internal caches if any selected
        if (selectedItems.any { it.isSystemInternalClean }) {
            clearedBytes += onClearInternalCaches()
            deletedCount += selectedItems.count { it.isSystemInternalClean }
        }

        // 2. Privileged global pm trim-caches if selected
        if (selectedItems.any { it.isPrivilegedCacheTrim } && privilegeBridge.isShellPrivileged()) {
            if (privilegeBridge.trimAllAppCachesPrivileged()) {
                usedDeepTrim = true
                clearedBytes += selectedItems.firstOrNull { it.isPrivilegedCacheTrim }?.sizeBytes ?: 0L
                deletedCount++
            }
        }

        // 3. SAF documents selected by user
        val resolver = context.contentResolver
        selectedItems.filter { it.safUriString != null }.forEach { item ->
            runCatching {
                val uri = Uri.parse(item.safUriString)
                if (DocumentsContract.deleteDocument(resolver, uri)) {
                    clearedBytes += item.sizeBytes
                    deletedCount++
                }
            }
        }

        // 4. App-local temp files selected by user
        selectedItems.filter { it.filePath != null }.forEach { item ->
            runCatching {
                val f = File(item.filePath!!)
                if (f.exists() && f.delete()) {
                    clearedBytes += item.sizeBytes
                    deletedCount++
                }
            }
        }

        // 5. Privileged shell cache/thumb paths (strictly validated allowlisted cache prefixes)
        val safeShellPaths = selectedItems
            .mapNotNull { it.shellPath }
            .filter { isSafeShellDeleteTarget(it) }
            .distinct()
        if (safeShellPaths.isNotEmpty() && privilegeBridge.isShellPrivileged()) {
            val joined = safeShellPaths.joinToString("\n") { p ->
                val escaped = p.replace("\"", "")
                if (escaped.endsWith("/cache") || escaped.endsWith("/.thumbnails")) {
                    "rm -rf \"$escaped\"/* 2>/dev/null"
                } else {
                    "rm -f \"$escaped\" 2>/dev/null"
                }
            }
            val res = privilegeBridge.execPrivileged("$joined\necho CLEAN_SH_OK", timeoutMs = 5000L)
            if (res.success || res.output.contains("CLEAN_SH_OK")) {
                usedDeepTrim = true
                clearedBytes += selectedItems.filter { it.shellPath != null }.sumOf { it.sizeBytes }
                deletedCount += safeShellPaths.size
            }
        }

        val afterFree = runCatching { StatFs(Environment.getDataDirectory().path).availableBytes }.getOrDefault(0L)
        val fsDelta = (afterFree - beforeFree).coerceAtLeast(0L)
        if (fsDelta > clearedBytes) {
            clearedBytes = fsDelta
        }

        // 6. RAM trim if selected
        var freedRam = 0L
        var trimmedCount = 0
        if (selectedItems.any { it.isRamTrim }) {
            val outcome = onRunRamTrim()
            freedRam = outcome.freedRamBytes
            trimmedCount = outcome.trimmedProcessCount
            if (trimmedCount > 0) deletedCount++
        }

        return SelectiveCleanOutcome(
            clearedStorageBytes = clearedBytes,
            deletedItemCount = deletedCount,
            freedRamBytes = freedRam,
            trimmedProcessCount = trimmedCount,
            usedPrivilegedTrim = usedDeepTrim
        )
    }

    private fun listInternalTempFiles(): List<File> {
        val filesDir = context.filesDir ?: return emptyList()
        return filesDir.listFiles()
            ?.filter {
                it.isFile && (
                    it.name.endsWith(".tmp", ignoreCase = true) ||
                        it.name.endsWith(".log", ignoreCase = true) ||
                        it.name.endsWith(".bak", ignoreCase = true) ||
                        it.length() == 0L
                    )
            }
            ?: emptyList()
    }

    private fun folderSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var size = 0L
        dir.listFiles()?.forEach { file ->
            size += if (file.isDirectory) folderSize(file) else file.length()
        }
        return size
    }

    companion object {
        private val APK_EXTENSIONS = listOf(".apk", ".apks", ".xapk", ".apkm")
        private val TEMP_EXTENSIONS = listOf(
            ".tmp", ".temp", ".log", ".bak", ".chk", ".cache", ".old",
            ".exo", ".crdownload", ".part", ".dmp"
        )

        fun classifySafFile(name: String, sizeBytes: Long): JunkCategoryType? {
            val lower = name.lowercase()
            return when {
                sizeBytes == 0L -> JunkCategoryType.RESIDUAL_AND_EMPTY
                APK_EXTENSIONS.any { lower.endsWith(it) } -> JunkCategoryType.OBSOLETE_APKS
                lower.startsWith("thumbdata") ||
                    lower.startsWith("thumb_") ||
                    lower.contains(".thumbnails") ||
                    lower.contains(".trashed") -> JunkCategoryType.THUMBNAIL_CACHES
                TEMP_EXTENSIONS.any { lower.endsWith(it) } ||
                    lower.startsWith("msgstore-") -> JunkCategoryType.TEMP_AND_LOGS
                else -> null
            }
        }

        fun isSafeShellDeleteTarget(path: String): Boolean {
            if (path.contains("..") || path.contains(';') || path.contains('|') || path.contains('`') || path.contains('$')) {
                return false
            }
            return path.startsWith("/sdcard/Android/data/") ||
                path.startsWith("/storage/emulated/0/Android/data/") ||
                path.startsWith("/sdcard/DCIM/.thumbnails") ||
                path.startsWith("/sdcard/Pictures/.thumbnails") ||
                (path.startsWith("/sdcard/Download/") &&
                    (path.endsWith(".tmp") || path.endsWith(".log") || path.endsWith(".bak") || path.endsWith(".crdownload")))
        }
    }
}
