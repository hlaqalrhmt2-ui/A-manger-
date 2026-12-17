package com.example.data

import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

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
        "/su/bin/su",
        "/magisk/.core/bin/su",
        "/data/adb/ksu/bin/su",
        "/data/adb/ap/bin/su",
        "/data/adb/magisk/su",
        "/data/local/xbin/su",
        "/data/local/bin/su",
        "/vendor/bin/su"
    )

    @Volatile
    var rootGranted: Boolean = false
        private set

    fun findSuBinary(): String? {
        for (path in knownSuPaths) {
            if (runCatching { File(path).exists() }.getOrDefault(false)) {
                return path
            }
        }
        val pathEnv = System.getenv("PATH") ?: return null
        for (dir in pathEnv.split(":")) {
            val candidate = File(dir, "su")
            if (runCatching { candidate.exists() && candidate.canExecute() }.getOrDefault(false)) {
                return candidate.absolutePath
            }
        }
        return null
    }

    fun requestRootAccess(): Boolean {
        // Probe both standard `su` (KernelSU/APatch namespace hook) and explicit su binary paths
        val output = execRootCommand("id", timeoutMs = 4500L)
        val granted = output != null && output.contains("uid=0")
        rootGranted = granted
        return granted
    }

    fun execRootCommand(command: String, timeoutMs: Long = 2500L): String? {
        val candidates = listOfNotNull(findSuBinary(), "su").distinct()
        for (suBin in candidates) {
            val result = runCatching {
                val process = ProcessBuilder(suBin, "-c", command)
                    .redirectErrorStream(true)
                    .start()
                val finished = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
                if (!finished) {
                    process.destroyForcibly()
                    return@runCatching null
                }
                val text = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
                if (process.exitValue() == 0) text else null
            }.getOrNull()
            if (result != null) return result
        }
        return null
    }

    fun execStandardCommand(command: String, timeoutMs: Long = 1200L): String? {
        return runCatching {
            val process = ProcessBuilder("sh", "-c", command)
                .redirectErrorStream(true)
                .start()
            val finished = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
            if (!finished) {
                process.destroyForcibly()
                return null
            }
            BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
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

    private fun readGpuMetrics(useRoot: Boolean): Pair<String, Float?> {
        // Adreno kgsl busy percentage
        val kgslBusy = readTextSmart("/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage", useRoot)
            ?.replace("%", "")?.trim()?.toFloatOrNull()
        val kgslClock = readTextSmart("/sys/class/kgsl/kgsl-3d0/clock_mhz", useRoot)?.trim()?.toIntOrNull()
        if (kgslBusy != null || kgslClock != null) {
            val label = buildString {
                append("Adreno GPU")
                if (kgslClock != null) append(" • ${kgslClock} MHz")
            }
            return label to kgslBusy
        }

        // Mali utilization
        val maliUtil = readTextSmart("/sys/class/misc/mali0/device/utilization", useRoot)?.trim()?.toFloatOrNull()
        if (maliUtil != null) {
            return "ARM Mali GPU" to maliUtil.coerceIn(0f, 100f)
        }

        return if (useRoot) "GPU نشط (مدار تلقائياً)" to null else "يتطلب صلاحية روت للقراءة" to null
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
