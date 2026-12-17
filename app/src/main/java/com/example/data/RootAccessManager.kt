package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

enum class RootManagerType(
    val labelAr: String,
    val labelEn: String,
    val packageNames: List<String>
) {
    MAGISK("Magisk", "Magisk", listOf("com.topjohnwu.magisk", "io.github.vvb2060.magisk")),
    KERNELSU("KernelSU", "KernelSU", listOf("me.weishu.kernelsu")),
    KERNELSU_NEXT("KernelSU Next", "KernelSU Next", listOf("com.rifsxd.ksunext")),
    APATCH("APatch", "APatch", listOf("me.bmax.apatch")),
    SUPERSU("SuperSU", "SuperSU", listOf("eu.chainfire.supersu")),
    GENERIC_SU("صلاحية su بالنظام", "System su", emptyList()),
    NONE("غير مثبت", "Not detected", emptyList())
}

data class RootProbeDiagnostics(
    val suBinaryPath: String?,
    val managerType: RootManagerType,
    val managerPackage: String?,
    val isGranted: Boolean,
    val failureCode: RootFailureReason,
    val failureReasonAr: String,
    val failureReasonEn: String
)

data class RootProcessItem(
    val pid: Int,
    val name: String,
    val rssKb: Long,
    val cpuPercent: Float,
    val user: String
)

data class ThermalZoneReading(
    val name: String,
    val tempCelsius: Float
)

data class RootHardwareSnapshot(
    val isRootAvailable: Boolean = false,
    val isRootGranted: Boolean = false,
    val suBinaryPath: String? = null,
    val kernelVersion: String = "",
    val cpuGovernor: String = "",
    val gpuModelOrStatus: String = "",
    val gpuUsagePercent: Float? = null,
    val swapTotalKb: Long = 0L,
    val swapUsedKb: Long = 0L,
    val cachedMemKb: Long = 0L,
    val buffersMemKb: Long = 0L,
    val thermalZones: List<ThermalZoneReading> = emptyList(),
    val selinuxMode: String = ""
)

class RootAccessManager {

    private val knownSuPaths = listOf(
        "/debug_ramdisk/su",
        "/sbin/su",
        "/system/bin/su",
        "/system/xbin/su",
        "/product/bin/su",
        "/vendor/bin/su",
        "/vendor/xbin/su",
        "/apex/com.android.runtime/bin/su",
        "/su/bin/su",
        "/magisk/.core/bin/su",
        "/data/adb/ksu/bin/su",
        "/data/adb/ap/bin/su",
        "/data/adb/magisk/su",
        "/data/local/xbin/su",
        "/data/local/bin/su"
    )

    @Volatile
    var rootGranted: Boolean = false
        private set

    @Volatile
    var lastFailureCode: RootFailureReason = RootFailureReason.NONE
        private set

    @Volatile
    var lastFailureReasonAr: String = ""
        private set

    @Volatile
    var lastFailureReasonEn: String = ""
        private set

    fun findSuBinary(): String? {
        for (path in knownSuPaths) {
            if (runCatching { File(path).exists() }.getOrDefault(false)) {
                return path
            }
        }
        val pathEnv = System.getenv("PATH")
        if (!pathEnv.isNullOrBlank()) {
            for (dir in pathEnv.split(":")) {
                if (dir == "/bin" || dir.startsWith("/usr/")) continue
                val candidate = File(dir, "su")
                if (runCatching { candidate.exists() && candidate.canExecute() }.getOrDefault(false)) {
                    return candidate.absolutePath
                }
            }
        }
        // Fallback via shell lookup for hidden/namespace-mounted su binaries
        val whichOut = execStandardCommand("command -v su 2>/dev/null || which su 2>/dev/null", 700L)?.trim()
        val firstWhich = whichOut?.lineSequence()?.firstOrNull()?.trim()
        if (!firstWhich.isNullOrBlank() && firstWhich.startsWith("/") && firstWhich != "/bin/su" && !firstWhich.startsWith("/usr/")) {
            return firstWhich
        }
        return null
    }

    fun detectInstalledRootManager(context: Context): Pair<RootManagerType, String?> {
        val pm = context.packageManager
        val types = listOf(
            RootManagerType.KERNELSU_NEXT,
            RootManagerType.KERNELSU,
            RootManagerType.APATCH,
            RootManagerType.MAGISK,
            RootManagerType.SUPERSU
        )
        for (type in types) {
            for (pkg in type.packageNames) {
                val installed = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0L))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getPackageInfo(pkg, 0)
                    }
                    true
                }.getOrDefault(false)
                if (installed) {
                    return type to pkg
                }
            }
        }
        return if (findSuBinary() != null) {
            RootManagerType.GENERIC_SU to null
        } else {
            RootManagerType.NONE to null
        }
    }

    fun openRootManagerApp(context: Context): Boolean {
        val (_, pkg) = detectInstalledRootManager(context)
        if (pkg.isNullOrBlank()) return false
        val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun probeRootDiagnostics(context: Context): RootProbeDiagnostics {
        val suBin = findSuBinary()
        val (mgrType, mgrPkg) = detectInstalledRootManager(context)
        val granted = rootGranted
        val hasRootInfrastructure = suBin != null || mgrType != RootManagerType.NONE
        val failureCode = when {
            granted -> RootFailureReason.NONE
            !hasRootInfrastructure -> RootFailureReason.NO_SU_BINARY
            lastFailureCode == RootFailureReason.PROMPT_DENIED_OR_TIMEOUT -> RootFailureReason.PROMPT_DENIED_OR_TIMEOUT
            mgrType == RootManagerType.KERNELSU || mgrType == RootManagerType.KERNELSU_NEXT || mgrType == RootManagerType.APATCH ->
                RootFailureReason.MANAGER_ALLOWLIST_REQUIRED
            else -> lastFailureCode
        }
        val (reasonAr, reasonEn) = when {
            granted -> "صلاحية الروت مفعّلة وتعمل بالكامل" to "Root (uid=0) granted and active"
            !hasRootInfrastructure ->
                "جهازك غير مروت (لا يوجد ملف su أو Magisk/KernelSU بالنظام) — وحجم التطبيق لا يمنح الروت. استخدم المحرك اللاسلكي المدمج و DNS المباشر بدون كمبيوتر" to
                    "Device is not rooted (no su binary or Magisk/KernelSU found; APK size cannot grant OS root). Use Built-In Wireless ADB & Direct DNS instead"
            lastFailureReasonAr.isNotBlank() && lastFailureCode != RootFailureReason.NO_SU_BINARY ->
                lastFailureReasonAr to lastFailureReasonEn
            mgrType == RootManagerType.KERNELSU || mgrType == RootManagerType.KERNELSU_NEXT || mgrType == RootManagerType.APATCH ->
                "تم رصد ${mgrType.labelAr} — افتحه ومنح صلاحية Superuser لتطبيق A Manager" to
                    "${mgrType.labelEn} detected — open it and allow Superuser for A Manager"
            mgrType == RootManagerType.MAGISK ->
                "تم رصد Magisk — اضغط «منح روت» ثم وافق على نافذة الصلاحية" to
                    "Magisk detected — tap Grant su and approve the Superuser prompt"
            else ->
                "تم العثور على $suBin — اضغط لمنح الصلاحية" to "Found $suBin — tap to grant"
        }
        return RootProbeDiagnostics(
            suBinaryPath = suBin,
            managerType = mgrType,
            managerPackage = mgrPkg,
            isGranted = granted,
            failureCode = failureCode,
            failureReasonAr = reasonAr,
            failureReasonEn = reasonEn
        )
    }

    /**
     * Interactive root request with 15s timeout so user has ample time to approve
     * Magisk / KernelSU / APatch prompts without premature cancellation.
     * Distinguishes unrooted stock OS (`NO_SU_BINARY`) from actual user denial.
     */
    fun requestRootAccess(context: Context? = null): Boolean {
        lastFailureCode = RootFailureReason.NONE
        lastFailureReasonAr = ""
        lastFailureReasonEn = ""
        val output = execRootCommand("id", timeoutMs = 15_000L, tryMountMaster = true)
        val granted = output != null && output.contains("uid=0")
        rootGranted = granted
        if (granted) {
            lastFailureCode = RootFailureReason.NONE
            lastFailureReasonAr = ""
            lastFailureReasonEn = ""
        } else {
            val suFound = findSuBinary() != null
            val mgr = context?.let { detectInstalledRootManager(it).first } ?: RootManagerType.NONE
            if (!suFound && mgr == RootManagerType.NONE) {
                lastFailureCode = RootFailureReason.NO_SU_BINARY
                lastFailureReasonAr = "لا يوجد روت على النظام (ملف su غير موجود بنظام أندرويد، وزيادة حجم التطبيق لا تمنح روت). فعّل المحرك اللاسلكي المدمج!"
                lastFailureReasonEn = "No su binary or Root manager on this ROM (APK size cannot create OS root). Use Built-In Wireless ADB instead!"
            } else if (mgr == RootManagerType.KERNELSU || mgr == RootManagerType.KERNELSU_NEXT || mgr == RootManagerType.APATCH) {
                lastFailureCode = RootFailureReason.MANAGER_ALLOWLIST_REQUIRED
                if (lastFailureReasonAr.isBlank()) {
                    lastFailureReasonAr = "افتح ${mgr.labelAr} واسمح لتطبيق A Manager بصلاحية Superuser"
                    lastFailureReasonEn = "Open ${mgr.labelEn} and allow Superuser for A Manager"
                }
            } else if (lastFailureReasonAr.isBlank()) {
                lastFailureCode = RootFailureReason.PROMPT_DENIED_OR_TIMEOUT
                lastFailureReasonAr = "تم رفض نافذة السوبر يوزر أو انتهى وقت الانتظار — افتح مدير الروت واسمح للتطبيق"
                lastFailureReasonEn = "Superuser prompt denied or timed out — allow A Manager inside your Root app"
            }
        }
        return granted
    }

    /**
     * Fast silent probe when root was previously granted.
     */
    fun silentCheckRootGranted(): Boolean {
        val output = execRootCommand("id", timeoutMs = 1800L, tryMountMaster = true)
        val granted = output != null && output.contains("uid=0")
        rootGranted = granted
        return granted
    }

    fun execRootCommand(
        command: String,
        timeoutMs: Long = 3500L,
        tryMountMaster: Boolean = true
    ): String? {
        // Note: "su" is tried directly as well as explicit paths because KernelSU/APatch
        // hide `su` from File.exists() via kernel namespace hooks until `execve("su")` is called!
        val candidates = listOfNotNull(
            findSuBinary(),
            "su",
            "/debug_ramdisk/su",
            "/sbin/su",
            "/system/bin/su",
            "/system/xbin/su",
            "/product/bin/su",
            "/data/adb/ksu/bin/su",
            "/data/adb/ap/bin/su"
        ).distinct()

        val flagVariants = if (tryMountMaster) {
            listOf(arrayOf("--mount-master", "-c"), arrayOf("-mm", "-c"), arrayOf("-c"))
        } else {
            listOf(arrayOf("-c"))
        }

        for (suBin in candidates) {
            for (flags in flagVariants) {
                val cmdArgs = mutableListOf(suBin)
                cmdArgs.addAll(flags)
                cmdArgs.add(command)
                val attempt = runBoundedProcess(cmdArgs, timeoutMs)
                if (attempt != null) {
                    val (exitCode, text) = attempt
                    if (exitCode == 0) {
                        return text
                    }
                    // If `id` fails or permission denied cleanly, no need to retry mount-master flags for same denied binary
                    if (text.contains("Permission denied", ignoreCase = true) ||
                        text.contains("not allowed", ignoreCase = true)
                    ) {
                        lastFailureCode = RootFailureReason.PROMPT_DENIED_OR_TIMEOUT
                        lastFailureReasonAr = "تم رفض صلاحية الروت من مدير السوبر يوزر — اسمح للتطبيق من إعدادات الروت"
                        lastFailureReasonEn = "Superuser denied permission — allow A Manager in your Root Manager"
                        return null
                    }
                }
            }
        }
        return null
    }

    fun execStandardCommand(command: String, timeoutMs: Long = 1200L): String? {
        val attempt = runBoundedProcess(listOf("sh", "-c", command), timeoutMs) ?: return null
        return attempt.second
    }

    private fun runBoundedProcess(args: List<String>, timeoutMs: Long): Pair<Int, String>? {
        return runCatching {
            val process = ProcessBuilder(args)
                .redirectErrorStream(true)
                .start()
            val outBuffer = StringBuilder()
            val readerThread = thread(start = true, isDaemon = true, name = "su-drain") {
                runCatching {
                    process.inputStream.bufferedReader().use { br ->
                        val chunk = CharArray(2048)
                        var read: Int
                        while (br.read(chunk).also { read = it } != -1) {
                            if (outBuffer.length < 262_144) {
                                outBuffer.append(chunk, 0, read)
                            }
                        }
                    }
                }
            }
            val finished = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
            if (!finished) {
                process.destroyForcibly()
                readerThread.join(150L)
                return@runCatching null
            }
            readerThread.join(350L)
            process.exitValue() to outBuffer.toString()
        }.getOrNull()
    }

    fun readDeepHardwareSnapshot(): RootHardwareSnapshot {
        val suPath = findSuBinary()
        val isGranted = rootGranted

        val kernel = readTextSmart("/proc/version", isGranted)
            ?.substringBefore(" (")
            ?.take(64)
            ?.trim()
            ?: (System.getProperty("os.version") ?: "Linux")

        val governor = readTextSmart(
            "/sys/devices/system/cpu/cpu0/cpufreq/scaling_governor",
            isGranted
        )?.trim().orEmpty()

        val memInfoRaw = readTextSmart("/proc/meminfo", isGranted).orEmpty()
        var swapTotal = 0L
        var swapFree = 0L
        var cached = 0L
        var buffers = 0L
        memInfoRaw.lineSequence().forEach { line ->
            val kb = line.substringAfter(':').trim().substringBefore(' ').toLongOrNull() ?: 0L
            when {
                line.startsWith("SwapTotal:") -> swapTotal = kb
                line.startsWith("SwapFree:") -> swapFree = kb
                line.startsWith("Cached:") -> cached = kb
                line.startsWith("Buffers:") -> buffers = kb
            }
        }

        val thermalZones = readThermalZones(isGranted)
        val (gpuLabel, gpuUsage) = readGpuMetrics(isGranted)
        val selinux = if (isGranted) {
            execRootCommand("getenforce", 1000L)?.trim().orEmpty()
        } else ""

        return RootHardwareSnapshot(
            isRootAvailable = suPath != null,
            isRootGranted = isGranted,
            suBinaryPath = suPath,
            kernelVersion = kernel,
            cpuGovernor = governor.ifBlank { "schedutil" },
            gpuModelOrStatus = gpuLabel,
            gpuUsagePercent = gpuUsage,
            swapTotalKb = swapTotal,
            swapUsedKb = (swapTotal - swapFree).coerceAtLeast(0L),
            cachedMemKb = cached,
            buffersMemKb = buffers,
            thermalZones = thermalZones,
            selinuxMode = selinux
        )
    }

    fun readProcStatLine(): String? {
        return readTextSmart("/proc/stat", rootGranted)
            ?.lineSequence()
            ?.firstOrNull { it.startsWith("cpu ") }
    }

    fun readCoreFreqKhz(coreIndex: Int): Pair<Int?, Int?> {
        val cur = readTextSmart("/sys/devices/system/cpu/cpu$coreIndex/cpufreq/scaling_cur_freq", rootGranted)
            ?.trim()?.toIntOrNull()
        val max = readTextSmart("/sys/devices/system/cpu/cpu$coreIndex/cpufreq/cpuinfo_max_freq", rootGranted)
            ?.trim()?.toIntOrNull()
        return cur to max
    }

    fun readRootProcesses(): List<RootProcessItem> {
        if (!rootGranted) return emptyList()
        val out = execRootCommand("ps -A -o PID,USER,RSS,NAME", 2000L) ?: return emptyList()
        val list = mutableListOf<RootProcessItem>()
        out.lineSequence().drop(1).forEach { line ->
            val parts = line.trim().split(Regex("\\s+"))
            if (parts.size >= 4) {
                val pid = parts[0].toIntOrNull() ?: return@forEach
                val user = parts[1]
                val rss = parts[2].toLongOrNull() ?: 0L
                val name = parts.drop(3).joinToString(" ")
                if (rss > 0L) {
                    list.add(
                        RootProcessItem(
                            pid = pid,
                            name = name,
                            rssKb = rss,
                            cpuPercent = 0f,
                            user = user
                        )
                    )
                }
            }
        }
        return list.sortedByDescending { it.rssKb }.take(60)
    }

    fun forceStopPackageRoot(packageName: String): Boolean {
        if (!rootGranted) return false
        return execRootCommand("am force-stop $packageName", 1500L) != null
    }

    fun killPidRoot(pid: Int): Boolean {
        if (!rootGranted) return false
        return execRootCommand("kill -9 $pid", 1200L) != null
    }

    fun dropKernelCachesRoot(): Boolean {
        if (!rootGranted) return false
        val cmd = """
            sync
            echo 3 > /proc/sys/vm/drop_caches 2>/dev/null
            if [ -w /proc/sys/vm/compact_memory ]; then echo 1 > /proc/sys/vm/compact_memory 2>/dev/null; fi
            if [ -w /proc/sys/vm/swappiness ]; then echo 60 > /proc/sys/vm/swappiness 2>/dev/null; fi
            echo DROP_OK
        """.trimIndent()
        return execRootCommand(cmd, 2500L)?.contains("DROP_OK") == true
    }

    fun applyGamingCpuGpuBoostRoot(targetGovernor: String = "performance"): Pair<Boolean, String?> {
        if (!rootGranted) return false to null
        val prevGov = readTextSmart("/sys/devices/system/cpu/cpu0/cpufreq/scaling_governor", true)?.trim()
        val cmd = """
            for g in /sys/devices/system/cpu/cpu*/cpufreq/scaling_governor; do
                [ -w "${'$'}g" ] && echo "$targetGovernor" > "${'$'}g" 2>/dev/null || echo "$targetGovernor" > "${'$'}g" 2>/dev/null
            done
            if [ -e /sys/class/kgsl/kgsl-3d0/force_clk_on ]; then echo 1 > /sys/class/kgsl/kgsl-3d0/force_clk_on 2>/dev/null; fi
            if [ -e /sys/class/kgsl/kgsl-3d0/min_pwrlevel ]; then echo 0 > /sys/class/kgsl/kgsl-3d0/min_pwrlevel 2>/dev/null; fi
            if [ -e /sys/class/misc/mali0/device/power_policy ]; then echo always_on > /sys/class/misc/mali0/device/power_policy 2>/dev/null; fi
            echo BOOST_OK
        """.trimIndent()
        val out = execRootCommand(cmd, 2500L)
        return (out?.contains("BOOST_OK") == true) to prevGov
    }

    fun restoreDefaultCpuGpuRoot(originalGovernor: String): Boolean {
        if (!rootGranted) return false
        val restoreGov = originalGovernor.ifBlank { "schedutil" }
        val cmd = """
            for g in /sys/devices/system/cpu/cpu*/cpufreq/scaling_governor; do
                echo "$restoreGov" > "${'$'}g" 2>/dev/null
            done
            if [ -e /sys/class/kgsl/kgsl-3d0/force_clk_on ]; then echo 0 > /sys/class/kgsl/kgsl-3d0/force_clk_on 2>/dev/null; fi
            if [ -e /sys/class/misc/mali0/device/power_policy ]; then echo coarse_demand > /sys/class/misc/mali0/device/power_policy 2>/dev/null; fi
            setprop debug.egl.swapinterval 1 2>/dev/null
            echo RESTORE_OK
        """.trimIndent()
        val out = execRootCommand(cmd, 2500L)
        return out?.contains("RESTORE_OK") == true
    }

    fun applyProGraphicsAndFrameGenRoot(
        frameGen: FrameGenLevel,
        upscale: UpscaleTechMode,
        antiFrameDrop: Boolean,
        touchBoost: Boolean
    ): Pair<Boolean, String?> {
        if (!rootGranted) return false to null
        val prevGov = readTextSmart("/sys/devices/system/cpu/cpu0/cpufreq/scaling_governor", true)?.trim()
        val targetGov = when {
            frameGen == FrameGenLevel.X3_ULTRA || upscale == UpscaleTechMode.DLSS_PERFORMANCE || upscale == UpscaleTechMode.ULTRA_FSR_PLUS -> "performance"
            frameGen == FrameGenLevel.X2_SMOOTH -> "schedutil"
            else -> prevGov?.ifBlank { "schedutil" } ?: "schedutil"
        }
        val swapInterval = if (frameGen == FrameGenLevel.X3_ULTRA) "0" else "1"
        val cmd = """
            for g in /sys/devices/system/cpu/cpu*/cpufreq/scaling_governor; do
                echo "$targetGov" > "${'$'}g" 2>/dev/null
            done
            if [ -e /sys/class/kgsl/kgsl-3d0/force_clk_on ]; then echo 1 > /sys/class/kgsl/kgsl-3d0/force_clk_on 2>/dev/null; fi
            if [ -e /sys/class/kgsl/kgsl-3d0/min_pwrlevel ]; then echo 0 > /sys/class/kgsl/kgsl-3d0/min_pwrlevel 2>/dev/null; fi
            if [ -e /sys/class/misc/mali0/device/power_policy ]; then echo always_on > /sys/class/misc/mali0/device/power_policy 2>/dev/null; fi
            setprop debug.egl.swapinterval $swapInterval 2>/dev/null
            ${if (antiFrameDrop) "setprop debug.hwui.render_dirty_regions false 2>/dev/null" else ""}
            ${if (touchBoost) "setprop debug.performance.tuning 1 2>/dev/null" else ""}
            echo GFX_PRO_OK
        """.trimIndent()
        val out = execRootCommand(cmd, 2500L)
        return (out?.contains("GFX_PRO_OK") == true) to prevGov
    }

    fun optimizeWifiKernelRoot(privateDnsHost: String?): Boolean {
        if (!rootGranted) return false
        val dnsCmd = if (!privateDnsHost.isNullOrBlank()) {
            """
            settings put global private_dns_mode hostname 2>/dev/null
            settings put global private_dns_specifier "$privateDnsHost" 2>/dev/null
            """.trimIndent()
        } else ""
        val cmd = """
            if command -v iw >/dev/null 2>&1; then iw dev wlan0 set power_save off 2>/dev/null; fi
            sysctl -w net.ipv4.tcp_low_latency=1 2>/dev/null
            sysctl -w net.ipv4.tcp_congestion_control=bbr 2>/dev/null
            ip route flush cache 2>/dev/null
            ndc resolver flushdefaultif 2>/dev/null
            $dnsCmd
            echo WIFI_OPT_OK
        """.trimIndent()
        val out = execRootCommand(cmd, 2500L)
        return out?.contains("WIFI_OPT_OK") == true
    }

    fun resetWifiChannelsAndFlushCacheRoot(): Boolean {
        if (!rootGranted) return false
        val cmd = """
            ndc resolver flushdefaultif 2>/dev/null
            ndc netd resolver flushdefaultif 2>/dev/null
            ip -s -s neigh flush all 2>/dev/null
            ip route flush cache 2>/dev/null
            if command -v iw >/dev/null 2>&1; then
                iw dev wlan0 set power_save off 2>/dev/null
                iw dev wlan0 scan trigger 2>/dev/null
            fi
            if command -v wpa_cli >/dev/null 2>&1; then
                wpa_cli -i wlan0 reassociate 2>/dev/null
            fi
            cmd wifi force-low-latency-mode enabled 2>/dev/null
            echo WIFI_CH_RESET_OK
        """.trimIndent()
        val out = execRootCommand(cmd, 3000L)
        return out?.contains("WIFI_CH_RESET_OK") == true
    }

    data class BatterySysfsDetails(
        val chargeFullMah: Int? = null,
        val chargeFullDesignMah: Int? = null,
        val cycleCount: Int? = null,
        val technology: String? = null
    )

    fun readBatterySysfsDetails(): BatterySysfsDetails {
        val fullRaw = listOf(
            "/sys/class/power_supply/battery/charge_full",
            "/sys/class/power_supply/bms/charge_full"
        ).firstNotNullOfOrNull { readTextSmart(it, rootGranted)?.trim()?.toLongOrNull() }

        val designRaw = listOf(
            "/sys/class/power_supply/battery/charge_full_design",
            "/sys/class/power_supply/bms/charge_full_design"
        ).firstNotNullOfOrNull { readTextSmart(it, rootGranted)?.trim()?.toLongOrNull() }

        val cyclesRaw = listOf(
            "/sys/class/power_supply/battery/cycle_count",
            "/sys/class/power_supply/bms/cycle_count"
        ).firstNotNullOfOrNull { readTextSmart(it, rootGranted)?.trim()?.toIntOrNull() }

        val tech = readTextSmart("/sys/class/power_supply/battery/technology", rootGranted)
            ?.trim()
            ?.takeIf { it.isNotBlank() }

        fun normalizeMah(raw: Long?): Int? {
            if (raw == null || raw <= 0L) return null
            val mah = if (raw > 50_000L) (raw / 1000L).toInt() else raw.toInt()
            return mah.takeIf { it in 500..25_000 }
        }

        return BatterySysfsDetails(
            chargeFullMah = normalizeMah(fullRaw),
            chargeFullDesignMah = normalizeMah(designRaw),
            cycleCount = cyclesRaw?.takeIf { it in 0..10_000 },
            technology = tech
        )
    }

    fun readChargerUsbPowerWatts(): Float? {
        // Check readable sysfs power_supply nodes (standard or root)
        val candidates = listOf(
            "/sys/class/power_supply/usb/voltage_now" to "/sys/class/power_supply/usb/current_now",
            "/sys/class/power_supply/main/voltage_now" to "/sys/class/power_supply/main/current_now",
            "/sys/class/power_supply/battery/voltage_now" to "/sys/class/power_supply/battery/current_now"
        )
        for ((vPath, cPath) in candidates) {
            val vRaw = readTextSmart(vPath, rootGranted)?.trim()?.toDoubleOrNull() ?: continue
            val cRaw = readTextSmart(cPath, rootGranted)?.trim()?.toDoubleOrNull() ?: continue
            val volts = if (vRaw > 100_000) vRaw / 1_000_000.0 else if (vRaw > 100) vRaw / 1000.0 else vRaw
            val amps = kotlin.math.abs(if (kotlin.math.abs(cRaw) > 15_000) cRaw / 1_000_000.0 else cRaw / 1000.0)
            val watts = (volts * amps).toFloat()
            if (watts in 0.2f..150f) return watts
        }
        return null
    }

    fun applyChargeBoosterKernelRoot(enabled: Boolean): Boolean {
        if (!rootGranted) return false
        val targetGov = if (enabled) "powersave" else "schedutil"
        val cmd = """
            for g in /sys/devices/system/cpu/cpu*/cpufreq/scaling_governor; do
                echo "$targetGov" > "${'$'}g" 2>/dev/null
            done
            if [ -e /sys/class/power_supply/battery/charge_control_limit ]; then
                echo 0 > /sys/class/power_supply/battery/charge_control_limit 2>/dev/null
            fi
            echo CHG_BOOST_OK
        """.trimIndent()
        val out = execRootCommand(cmd, 2200L)
        return out?.contains("CHG_BOOST_OK") == true
    }

    fun applyCpuFrequencyBoostRoot(profile: CpuBoostProfile): Boolean {
        if (!rootGranted) return false
        val targetGov = profile.targetGovernor
        val minFreqSnippet = when (profile) {
            CpuBoostProfile.ULTRA_TURBO -> """
                if [ -r "${'$'}d/cpuinfo_max_freq" ]; then
                    MAX_F=$(cat "${'$'}d/cpuinfo_max_freq" 2>/dev/null)
                    echo "${'$'}MAX_F" > "${'$'}d/scaling_max_freq" 2>/dev/null
                    echo "${'$'}MAX_F" > "${'$'}d/scaling_min_freq" 2>/dev/null
                fi
            """.trimIndent()
            CpuBoostProfile.HIGH_SPEED -> """
                if [ -r "${'$'}d/cpuinfo_max_freq" ]; then
                    MAX_F=$(cat "${'$'}d/cpuinfo_max_freq" 2>/dev/null)
                    BOOST_MIN=$((MAX_F * 72 / 100))
                    echo "${'$'}MAX_F" > "${'$'}d/scaling_max_freq" 2>/dev/null
                    echo "${'$'}BOOST_MIN" > "${'$'}d/scaling_min_freq" 2>/dev/null
                fi
            """.trimIndent()
            CpuBoostProfile.BALANCED -> """
                if [ -r "${'$'}d/cpuinfo_min_freq" ] && [ -r "${'$'}d/cpuinfo_max_freq" ]; then
                    cat "${'$'}d/cpuinfo_min_freq" > "${'$'}d/scaling_min_freq" 2>/dev/null
                    cat "${'$'}d/cpuinfo_max_freq" > "${'$'}d/scaling_max_freq" 2>/dev/null
                fi
            """.trimIndent()
        }
        val schedBoost = if (profile == CpuBoostProfile.BALANCED) "0" else "1"
        val cmd = """
            for d in /sys/devices/system/cpu/cpu*/cpufreq /sys/devices/system/cpu/cpufreq/policy*; do
                if [ -d "${'$'}d" ]; then
                    echo "$targetGov" > "${'$'}d/scaling_governor" 2>/dev/null
                    $minFreqSnippet
                fi
            done
            if [ -e /proc/sys/kernel/sched_boost ]; then echo $schedBoost > /proc/sys/kernel/sched_boost 2>/dev/null; fi
            echo CPU_BOOST_OK
        """.trimIndent()
        val out = execRootCommand(cmd, 2800L)
        return out?.contains("CPU_BOOST_OK") == true
    }

    private fun readThermalZones(useRoot: Boolean): List<ThermalZoneReading> {
        val results = mutableListOf<ThermalZoneReading>()
        if (useRoot) {
            val out = execRootCommand(
                "for z in /sys/class/thermal/thermal_zone*; do echo \"\$(cat \$z/type 2>/dev/null)|\$(cat \$z/temp 2>/dev/null)\"; done",
                1800L
            )
            out?.lineSequence()?.forEach { line ->
                val parts = line.split("|")
                if (parts.size == 2) {
                    val type = parts[0].trim()
                    val rawTemp = parts[1].trim().toFloatOrNull()
                    if (type.isNotBlank() && rawTemp != null) {
                        val celsius = if (rawTemp > 200f) rawTemp / 1000f else rawTemp
                        if (celsius in 5f..110f) {
                            results.add(ThermalZoneReading(type, celsius))
                        }
                    }
                }
            }
            if (results.isNotEmpty()) return results.take(8)
        }

        // Standard non-root sysfs check
        for (i in 0..10) {
            val type = readTextDirect("/sys/class/thermal/thermal_zone$i/type")?.trim() ?: continue
            val raw = readTextDirect("/sys/class/thermal/thermal_zone$i/temp")?.trim()?.toFloatOrNull() ?: continue
            val celsius = if (raw > 200f) raw / 1000f else raw
            if (celsius in 5f..110f) {
                results.add(ThermalZoneReading(type, celsius))
            }
        }
        return results.take(8)
    }

    fun readDirectSysfsGpuMetrics(): Pair<String, Float?> {
        return readGpuMetrics(useRoot = false)
    }

    private fun readGpuMetrics(useRoot: Boolean): Pair<String, Float?> {
        // 1. Adreno kgsl gpu_busy_percentage
        val kgslBusy = readTextSmart("/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage", useRoot)
            ?.replace("%", "")?.trim()?.toFloatOrNull()
        val kgslPair = readTextSmart("/sys/class/kgsl/kgsl-3d0/gpubusy", useRoot)
            ?.trim()?.split(Regex("\\s+"))
            ?.let { parts ->
                val busy = parts.getOrNull(0)?.toDoubleOrNull()
                val total = parts.getOrNull(1)?.toDoubleOrNull()
                if (busy != null && total != null && total > 0.0) {
                    ((busy / total) * 100.0).toFloat().coerceIn(0f, 100f)
                } else null
            }
        val kgslClock = readTextSmart("/sys/class/kgsl/kgsl-3d0/clock_mhz", useRoot)?.trim()?.toIntOrNull()
        val effectiveKgsl = (kgslBusy ?: kgslPair)?.coerceIn(0f, 100f)
        if (effectiveKgsl != null || kgslClock != null) {
            val label = buildString {
                append("Adreno GPU")
                if (kgslClock != null && kgslClock > 0) append(" • ${kgslClock} MHz")
            }
            return label to effectiveKgsl
        }

        // 2. MediaTek Dimensity / Helio GED GPU utilization
        val gedUtil = readTextSmart("/sys/kernel/ged/hal/gpu_utilization", useRoot)
            ?.trim()?.split(Regex("[\\s,]+"))?.firstOrNull()?.toFloatOrNull()
        if (gedUtil != null) {
            return "MediaTek GPU" to gedUtil.coerceIn(0f, 100f)
        }

        // 3. ARM Mali / PowerVR utilization paths
        val maliUtil = listOf(
            "/sys/class/misc/mali0/device/utilization",
            "/sys/kernel/gpu/gpu_busy",
            "/proc/mali/utilization"
        ).firstNotNullOfOrNull { path ->
            readTextSmart(path, useRoot)?.replace("%", "")?.trim()?.toFloatOrNull()
        }
        if (maliUtil != null) {
            return "ARM Mali GPU" to maliUtil.coerceIn(0f, 100f)
        }

        // 4. Devfreq GPU load scan (common on Pixel / Exynos / Tensor / newer Snapdragon)
        if (useRoot) {
            val devfreqOut = execRootCommand(
                "for p in /sys/class/devfreq/*gpu* /sys/class/devfreq/*kgsl* /sys/class/devfreq/*mali* /sys/devices/platform/*.mali; do " +
                    "[ -r \"\$p/load\" ] && echo \"LOAD=\$(cat \"\$p/load\" 2>/dev/null)\"; " +
                    "[ -r \"\$p/utilization\" ] && echo \"UTIL=\$(cat \"\$p/utilization\" 2>/dev/null)\"; " +
                    "[ -r \"\$p/cur_freq\" ] && echo \"FREQ=\$(cat \"\$p/cur_freq\" 2>/dev/null)\"; " +
                    "done",
                timeoutMs = 1200L
            )
            var devLoad: Float? = null
            var devFreqHz: Long? = null
            devfreqOut?.lineSequence()?.forEach { line ->
                when {
                    line.startsWith("LOAD=") -> {
                        val raw = line.removePrefix("LOAD=").substringBefore("@").replace("%", "").trim().toFloatOrNull()
                        if (raw != null && devLoad == null) devLoad = raw.coerceIn(0f, 100f)
                    }
                    line.startsWith("UTIL=") -> {
                        val raw = line.removePrefix("UTIL=").replace("%", "").trim().toFloatOrNull()
                        if (raw != null && devLoad == null) devLoad = raw.coerceIn(0f, 100f)
                    }
                    line.startsWith("FREQ=") -> {
                        val raw = line.removePrefix("FREQ=").trim().toLongOrNull()
                        if (raw != null && raw > 0L && devFreqHz == null) devFreqHz = raw
                    }
                }
            }
            if (devLoad != null || devFreqHz != null) {
                val mhz = devFreqHz?.let { if (it > 1_000_000L) (it / 1_000_000L).toInt() else (it / 1000L).toInt() }
                val label = if (mhz != null && mhz > 0) "GPU • $mhz MHz" else "Devfreq GPU"
                return label to devLoad
            }
        }

        return if (useRoot) "GPU نشط (مستشعر الحمل غير مكشوف)" to null else "يتطلب المحرك اللاسلكي أو Root لقراءة GPU" to null
    }

    private fun readTextSmart(path: String, allowRoot: Boolean): String? {
        readTextDirect(path)?.let { return it }
        if (allowRoot) {
            return execRootCommand("cat $path 2>/dev/null", 1200L)
        }
        return null
    }

    private fun readTextDirect(path: String): String? {
        return runCatching {
            val f = File(path)
            if (f.exists() && f.canRead()) f.readText() else null
        }.getOrNull()
    }
}
