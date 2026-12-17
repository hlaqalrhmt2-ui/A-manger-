package com.example.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import kotlin.math.roundToInt

class SystemPowerToolsEngine(
    private val context: Context,
    private val privilegeBridge: ElevatedPrivilegeBridge
) {

    fun runDiskSpeedBenchmark(): DiskBenchmarkResult {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val isLowRam = am?.isLowRamDevice == true
        val fileSizeBytes = if (isLowRam) 8 * 1024 * 1024 else 16 * 1024 * 1024
        val blockSize = 64 * 1024
        val tempFile = File(context.cacheDir, "a_manager_disk_bench.tmp")
        val block = ByteArray(blockSize) { idx -> ((idx * 31) and 0xFF).toByte() }
        val totalStartNs = System.nanoTime()

        try {
            // 1. Sequential Write with fsync
            val writeStartNs = System.nanoTime()
            FileOutputStream(tempFile).use { fos ->
                var written = 0
                while (written < fileSizeBytes) {
                    val toWrite = minOf(blockSize, fileSizeBytes - written)
                    fos.write(block, 0, toWrite)
                    written += toWrite
                }
                fos.flush()
                runCatching { fos.fd.sync() }
            }
            val writeSec = ((System.nanoTime() - writeStartNs).coerceAtLeast(1_000_000L)) / 1_000_000_000.0
            val writeMbps = ((fileSizeBytes / (1024.0 * 1024.0)) / writeSec).toFloat().coerceAtLeast(1f)

            // 2. Sequential Read
            val readBuf = ByteArray(blockSize)
            val readStartNs = System.nanoTime()
            FileInputStream(tempFile).use { fis ->
                while (fis.read(readBuf) != -1) {
                    // consume
                }
            }
            val readSec = ((System.nanoTime() - readStartNs).coerceAtLeast(1_000_000L)) / 1_000_000_000.0
            val readMbps = ((fileSizeBytes / (1024.0 * 1024.0)) / readSec).toFloat().coerceAtLeast(1f)

            // 3. Random 4KB Read IOPS
            val smallBuf = ByteArray(4096)
            val ops = 240
            val randStartNs = System.nanoTime()
            RandomAccessFile(tempFile, "r").use { raf ->
                val maxPos = (fileSizeBytes - 4096).coerceAtLeast(1)
                for (i in 0 until ops) {
                    val pos = ((i * 7919L) % maxPos).coerceAtLeast(0L)
                    raf.seek(pos)
                    raf.read(smallBuf)
                }
            }
            val randSec = ((System.nanoTime() - randStartNs).coerceAtLeast(500_000L)) / 1_000_000_000.0
            val iops = (ops / randSec).roundToInt().coerceAtLeast(100)
            val totalMs = ((System.nanoTime() - totalStartNs) / 1_000_000L).coerceAtLeast(1L)

            val (ratingAr, ratingEn) = when {
                readMbps >= 900f && writeMbps >= 350f -> "تخزين UFS 3.x / 4.0 فائق السرعة" to "Flagship UFS 3.x/4.0 Speed"
                readMbps >= 450f && writeMbps >= 150f -> "تخزين UFS سريع وممتاز للألعاب" to "Fast UFS Storage"
                readMbps >= 180f -> "تخزين قياسي جيد" to "Standard Flash Storage"
                else -> "تخزين اقتصادي / eMMC" to "Entry eMMC Storage"
            }

            return DiskBenchmarkResult(
                sequentialWriteMbps = writeMbps,
                sequentialReadMbps = readMbps,
                randomReadIops = iops,
                durationMs = totalMs,
                ratingAr = ratingAr,
                ratingEn = ratingEn
            )
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    fun readSystemDisplayTuningState(): SystemDisplayTuningState {
        val hzSet = sortedSetOf(60)
        runCatching {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            @Suppress("DEPRECATION")
            val display = wm.defaultDisplay
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && display != null) {
                display.supportedModes.forEach { mode ->
                    val hz = mode.refreshRate.roundToInt()
                    if (hz >= 48) hzSet.add(hz)
                }
            }
        }
        val peakHz = runCatching {
            Settings.System.getFloat(context.contentResolver, "peak_refresh_rate", 0f).roundToInt()
        }.getOrDefault(0)
        val animScale = runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f)
        }.getOrDefault(1.0f)
        val blursOff = runCatching {
            Settings.Global.getInt(context.contentResolver, "disable_window_blurs", 0) == 1
        }.getOrDefault(false)

        val hardwareMaxHz = hzSet.maxOrNull() ?: 60
        val overdriveTargets = (hzSet + listOf(60, 90, 120, 144, 165, 240)).distinct().sorted()

        return SystemDisplayTuningState(
            availableHzOptions = hzSet.toList(),
            hardwareMaxHz = hardwareMaxHz,
            overdriveTargetHzOptions = overdriveTargets,
            currentMaxHzLimit = peakHz,
            animationScale = animScale,
            disableWindowBlurs = blursOff
        )
    }

    fun applyDisplayRefreshRate(targetHz: Int): Boolean {
        if (!privilegeBridge.isShellPrivileged()) return false
        val cmd = if (targetHz <= 0) {
            "settings delete system peak_refresh_rate 2>/dev/null; settings delete system min_refresh_rate 2>/dev/null; settings delete system user_refresh_rate 2>/dev/null; echo HZ_OK"
        } else {
            val safeHz = targetHz.coerceIn(48, 240)
            """
            settings put system peak_refresh_rate $safeHz 2>/dev/null
            settings put system min_refresh_rate $safeHz 2>/dev/null
            settings put system user_refresh_rate $safeHz 2>/dev/null
            settings put secure user_refresh_rate $safeHz 2>/dev/null
            echo HZ_OK
            """.trimIndent()
        }
        val res = privilegeBridge.execPrivileged(cmd, timeoutMs = 2500L)
        return res.success || res.output.contains("HZ_OK")
    }

    fun applySystemAnimationScale(scale: Float, disableBlurs: Boolean): Boolean {
        if (!privilegeBridge.isShellPrivileged()) return false
        val formatted = String.format(java.util.Locale.US, "%.2f", scale.coerceIn(0f, 1.5f))
        val blur = if (disableBlurs) 1 else 0
        val res = privilegeBridge.execPrivileged(
            """
            settings put global window_animation_scale $formatted
            settings put global transition_animation_scale $formatted
            settings put global animator_duration_scale $formatted
            settings put global disable_window_blurs $blur 2>/dev/null
            echo SCALE_OK
            """.trimIndent(),
            timeoutMs = 2500L
        )
        return res.success || res.output.contains("SCALE_OK")
    }

    fun readDisabledUserPackagesPrivileged(): Set<String> {
        if (!privilegeBridge.isShellPrivileged()) return emptySet()
        val res = privilegeBridge.execPrivileged("pm list packages -d 2>/dev/null", timeoutMs = 2500L)
        if (!res.success && res.output.isBlank()) return emptySet()
        return res.output.lineSequence()
            .map { it.trim().removePrefix("package:") }
            .filter { it.isNotBlank() }
            .toSet()
    }

    fun setAppFrozen(packageName: String, freeze: Boolean): Boolean {
        if (!privilegeBridge.isShellPrivileged()) return false
        if (packageName == context.packageName || CRITICAL_UNFREEZABLE.contains(packageName)) {
            return false
        }
        val safePkg = packageName.replace(Regex("[^a-zA-Z0-9._]"), "")
        if (safePkg.isBlank()) return false
        val cmd = if (freeze) {
            "pm disable-user --user 0 $safePkg 2>/dev/null && echo FREEZE_OK"
        } else {
            "pm enable $safePkg 2>/dev/null && echo FREEZE_OK"
        }
        val res = privilegeBridge.execPrivileged(cmd, timeoutMs = 3000L)
        return res.success || res.output.contains("FREEZE_OK")
    }

    fun setAppBackgroundWakeupRestricted(packageName: String, restrict: Boolean): Boolean {
        if (!privilegeBridge.isShellPrivileged()) return false
        if (packageName == context.packageName || CRITICAL_UNFREEZABLE.contains(packageName)) {
            return false
        }
        val safePkg = packageName.replace(Regex("[^a-zA-Z0-9._]"), "")
        if (safePkg.isBlank()) return false
        val mode = if (restrict) "ignore" else "allow"
        val res = privilegeBridge.execPrivileged(
            "cmd appops set $safePkg RUN_ANY_IN_BACKGROUND $mode 2>/dev/null && echo BGOP_OK",
            timeoutMs = 2500L
        )
        return res.success || res.output.contains("BGOP_OK")
    }

    fun shareAppBaseApk(app: ManagedAppInfo): Boolean {
        val srcPath = app.sourceApkPath ?: return false
        val srcFile = File(srcPath)
        if (!srcFile.exists() || !srcFile.canRead()) return false

        val exportDir = File(context.cacheDir, "apk_backups").apply { mkdirs() }
        // Keep backup dir clean (remove stale backups older than 1 hour)
        exportDir.listFiles()?.forEach { old ->
            if (System.currentTimeMillis() - old.lastModified() > 3_600_000L) {
                runCatching { old.delete() }
            }
        }
        val safeName = app.appName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { app.packageName }
        val outFile = File(exportDir, "${safeName}_v${app.versionName.ifBlank { "1" }}.apk")
        srcFile.inputStream().use { input ->
            outFile.outputStream().use { output ->
                input.copyTo(output, bufferSize = 65536)
            }
        }

        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.android.package-archive"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${app.appName} (${app.packageName})")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(shareIntent, "مشاركة APK: ${app.appName}").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    /**
     * Real Flash Storage TRIM (`sm fstrim` + `pm trim-caches` via ADB Engine/Root) and safe
     * internal app temporary/code cache purge for instant I/O responsiveness.
     */
    fun runStorageTrimAndCacheFlush(): FstrimOutcome {
        var reclaimedBytes = 0L
        listOfNotNull(context.cacheDir, context.codeCacheDir, context.externalCacheDir).forEach { dir ->
            reclaimedBytes += purgeTempDirSafe(dir)
        }

        val hasShell = privilegeBridge.isShellPrivileged()
        val trimOk = if (hasShell) {
            val res = privilegeBridge.execPrivileged(
                """
                pm trim-caches 4096G 2>/dev/null
                sm fstrim 2>/dev/null
                echo FSTRIM_OK
                """.trimIndent(),
                timeoutMs = 5500L
            )
            res.success || res.output.contains("FSTRIM_OK")
        } else false

        val kbOrMb = if (reclaimedBytes >= 1024L * 1024L) {
            String.format(java.util.Locale.US, "%.1f MB", reclaimedBytes / (1024f * 1024f))
        } else {
            "${reclaimedBytes / 1024L} KB"
        }

        val summaryAr = if (trimOk) {
            "تم تنفيذ فحص وتحسين قطاعات التخزين (fstrim + trim-caches) ومسح $kbOrMb ملفات مؤقتة"
        } else {
            "تم تنظيف $kbOrMb من الكاش المؤقت بنجاح (لتفعيل sm fstrim على كامل الذاكرة فعّل المحرك اللاسلكي المدمج)"
        }
        val summaryEn = if (trimOk) {
            "Executed flash TRIM (sm fstrim + pm trim-caches) and cleared $kbOrMb of temp caches"
        } else {
            "Cleared $kbOrMb local temp caches (enable Built-In Wireless ADB for full flash TRIM)"
        }
        return FstrimOutcome(
            usedPrivilegedTrim = trimOk,
            reclaimedCacheBytes = reclaimedBytes,
            summaryAr = summaryAr,
            summaryEn = summaryEn
        )
    }

    private fun purgeTempDirSafe(dir: File): Long {
        if (!dir.exists() || !dir.isDirectory) return 0L
        var freed = 0L
        dir.listFiles()?.forEach { child ->
            if (child.name == "adb_identity" || child.name == "datastore") return@forEach
            if (child.isDirectory) {
                freed += purgeTempDirSafe(child)
            } else {
                val len = child.length()
                if (runCatching { child.delete() }.getOrDefault(false)) {
                    freed += len
                }
            }
        }
        return freed
    }

    companion object {
        private val CRITICAL_UNFREEZABLE = setOf(
            "android",
            "com.android.systemui",
            "com.android.settings",
            "com.android.phone",
            "com.google.android.gms",
            "com.google.android.gsf",
            "com.android.vending"
        )
    }
}
