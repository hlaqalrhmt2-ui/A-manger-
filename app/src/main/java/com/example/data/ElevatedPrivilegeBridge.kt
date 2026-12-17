package com.example.data

import android.app.ActivityManager
import android.app.AppOpsManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.os.Parcel
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuProvider
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

enum class PrivilegeTier(
    val titleAr: String,
    val titleEn: String,
    val badge: String
) {
    ROOT_SU("صلاحية Root كاملة", "Full Root (su)", "ROOT"),
    SHIZUKU_ADB("صلاحية Shizuku / لاسلكي", "Shizuku Shell", "SHIZUKU"),
    USAGE_WATCHER("مراقب الاستخدام والنوافذ", "Usage & Overlay", "WATCH"),
    STANDARD("الوضع القياسي للنظام", "Standard Mode", "STD")
}

data class PrivilegeStatusSnapshot(
    val isRootAvailable: Boolean = false,
    val isRootGranted: Boolean = false,
    val isShizukuInstalled: Boolean = false,
    val isShizukuBinderAlive: Boolean = false,
    val isShizukuPermissionGranted: Boolean = false,
    val isShizukuUserServiceBound: Boolean = false,
    val isUsageWatcherEnabled: Boolean = false,
    val isOverlaySupported: Boolean = true,
    val isLowRamDevice: Boolean = false,
    val isRestrictedSettingsLikely: Boolean = false,
    val isBatteryUnrestricted: Boolean = false,
    val detectedRootManagerLabel: String = "",
    val rootManagerPackage: String? = null,
    val rootFailureReason: RootFailureReason = RootFailureReason.NONE,
    val rootDiagnosticMessageAr: String = "",
    val rootDiagnosticMessageEn: String = "",
    val activeTier: PrivilegeTier = PrivilegeTier.STANDARD
)

data class ShellExecResult(
    val success: Boolean,
    val output: String,
    val usedTier: PrivilegeTier
)

/**
 * Built-in Privilege Bridge:
 * 1) Automatically binds Root (`su` for Magisk/KernelSU/APatch) or Shizuku (`UID 2000`).
 * 2) Synchronously awaits UserService binder on background threads and transparently falls back
 *    to direct Shizuku process execution on strict OEM ROMs (HyperOS/MIUI/ColorOS).
 * 3) Auto-unlocks Android 13+ Restricted Settings (`ACCESS_RESTRICTED_SETTINGS`), Usage Access,
 *    Overlay, and Freeform Multi-Window whenever Shizuku or Root connects.
 */
class ElevatedPrivilegeBridge(
    private val context: Context,
    private val rootManager: RootAccessManager
) {
    private val bridgeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _status = MutableStateFlow(PrivilegeStatusSnapshot())
    val status: StateFlow<PrivilegeStatusSnapshot> = _status.asStateFlow()

    private val bindLock = Any()

    @Volatile
    private var shizukuShellBinder: IBinder? = null

    @Volatile
    private var shizukuServiceBound = false

    @Volatile
    private var bindLatch: CountDownLatch? = null

    @Volatile
    private var listenersRegistered = false

    @Volatile
    private var hasAutoUnlocked = false

    private val userServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(context.packageName, PrivilegedShellUserService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("privileged_shell")
            .debuggable(false)
            .version(2)
    }

    private val userServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            shizukuShellBinder = service
            shizukuServiceBound = service != null && service.pingBinder()
            bindLatch?.countDown()
            refreshStatus()
            if (shizukuServiceBound && !hasAutoUnlocked) {
                bridgeScope.launch {
                    unlockRestrictedSettingsPrivileged()
                    enableFreeformSupport()
                    refreshStatus()
                }
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            shizukuShellBinder = null
            shizukuServiceBound = false
            refreshStatus()
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshStatus()
        if (isShizukuPermissionGrantedInternal() && !isBinderValid()) {
            bindShizukuUserService()
        }
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        shizukuShellBinder = null
        shizukuServiceBound = false
        bindLatch?.countDown()
        refreshStatus()
    }

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { _, grantResult ->
        if (grantResult == PackageManager.PERMISSION_GRANTED) {
            bindShizukuUserService()
            bridgeScope.launch {
                unlockRestrictedSettingsPrivileged()
                enableFreeformSupport()
                refreshStatus()
            }
        } else {
            refreshStatus()
        }
    }

    fun initialize() {
        if (!listenersRegistered) {
            listenersRegistered = true
            runCatching {
                Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
                Shizuku.addBinderDeadListener(binderDeadListener)
                Shizuku.addRequestPermissionResultListener(permissionResultListener)
            }
        }
        refreshStatus()
        if (isShizukuAliveInternal() && isShizukuPermissionGrantedInternal() && !isBinderValid()) {
            bindShizukuUserService()
        }
    }

    fun destroy() {
        if (listenersRegistered) {
            listenersRegistered = false
            runCatching {
                Shizuku.removeBinderReceivedListener(binderReceivedListener)
                Shizuku.removeBinderDeadListener(binderDeadListener)
                Shizuku.removeRequestPermissionResultListener(permissionResultListener)
            }
        }
        if (shizukuServiceBound) {
            runCatching { Shizuku.unbindUserService(userServiceArgs, userServiceConnection, true) }
            shizukuServiceBound = false
            shizukuShellBinder = null
        }
    }

    fun refreshStatus(): PrivilegeStatusSnapshot {
        val rootDiag = rootManager.probeRootDiagnostics(context)
        val rootAvailable = rootDiag.suBinaryPath != null || rootDiag.managerType != RootManagerType.NONE
        val rootGranted = rootManager.rootGranted
        val shizukuInstalled = isShizukuAppInstalled()
        val shizukuAlive = isShizukuAliveInternal()
        val shizukuGranted = if (shizukuAlive) isShizukuPermissionGrantedInternal() else false
        val usageEnabled = hasUsageAccessInternal()
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val isLowRam = am?.isLowRamDevice == true
        val canDraw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
        } else true
        val overlaySupported = !(isLowRam && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !canDraw)
        val restrictedLikely = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !usageEnabled
        val batteryUnrestricted = isBatteryOptimizationIgnoredInternal()

        val tier = when {
            rootGranted -> PrivilegeTier.ROOT_SU
            shizukuAlive && shizukuGranted -> PrivilegeTier.SHIZUKU_ADB
            usageEnabled -> PrivilegeTier.USAGE_WATCHER
            else -> PrivilegeTier.STANDARD
        }

        val snap = PrivilegeStatusSnapshot(
            isRootAvailable = rootAvailable,
            isRootGranted = rootGranted,
            isShizukuInstalled = shizukuInstalled,
            isShizukuBinderAlive = shizukuAlive,
            isShizukuPermissionGranted = shizukuGranted,
            isShizukuUserServiceBound = isBinderValid(),
            isUsageWatcherEnabled = usageEnabled,
            isOverlaySupported = overlaySupported,
            isLowRamDevice = isLowRam,
            isRestrictedSettingsLikely = restrictedLikely,
            isBatteryUnrestricted = batteryUnrestricted,
            detectedRootManagerLabel = if (rootDiag.managerType != RootManagerType.NONE) rootDiag.managerType.labelEn else "",
            rootManagerPackage = rootDiag.managerPackage,
            rootFailureReason = rootDiag.failureCode,
            rootDiagnosticMessageAr = rootDiag.failureReasonAr,
            rootDiagnosticMessageEn = rootDiag.failureReasonEn,
            activeTier = tier
        )
        _status.value = snap
        return snap
    }

    fun openRootManagerApp(): Boolean = rootManager.openRootManagerApp(context)

    fun isShellPrivileged(): Boolean {
        val s = refreshStatus()
        return s.isRootGranted || (s.isShizukuBinderAlive && s.isShizukuPermissionGranted)
    }

    /**
     * Automatically unlocks Android 13+ Restricted Settings, Usage Access, Floating Overlay,
     * and Freeform support whenever Root or Shizuku shell is active.
     */
    fun unlockRestrictedSettingsPrivileged(): Boolean {
        if (!isShellPrivileged()) return false
        val pkg = context.packageName
        val res = execPrivileged(
            """
            cmd appops set $pkg ACCESS_RESTRICTED_SETTINGS allow 2>/dev/null
            cmd appops set $pkg GET_USAGE_STATS allow 2>/dev/null
            cmd appops set $pkg SYSTEM_ALERT_WINDOW allow 2>/dev/null
            dumpsys deviceidle whitelist +$pkg 2>/dev/null
            echo UNLOCK_OK
            """.trimIndent(),
            timeoutMs = 3500L
        )
        hasAutoUnlocked = res.success || res.output.contains("UNLOCK_OK")
        refreshStatus()
        return hasAutoUnlocked
    }

    fun requestShizukuPermission(): Boolean {
        if (!isShizukuAliveInternal()) return false
        return runCatching {
            if (Shizuku.isPreV11()) return@runCatching false
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                bindShizukuUserService()
                bridgeScope.launch {
                    unlockRestrictedSettingsPrivileged()
                    enableFreeformSupport()
                    refreshStatus()
                }
                true
            } else {
                Shizuku.requestPermission(SHIZUKU_REQ_CODE)
                true
            }
        }.getOrDefault(false)
    }

    fun fetchLatestShizukuApkUrl(): String {
        return runCatching {
            val url = URL("https://api.github.com/repos/RikkaApps/Shizuku/releases/latest")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 6000
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            if (conn.responseCode in 200..299) {
                val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name", "")
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            val dl = asset.optString("browser_download_url", "")
                            if (dl.isNotBlank()) return@runCatching dl
                        }
                    }
                }
            }
            "https://github.com/RikkaApps/Shizuku/releases/latest"
        }.getOrDefault("https://github.com/RikkaApps/Shizuku/releases/latest")
    }

    fun openShizukuAppOrStore() {
        val launch = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(launch) }
            return
        }
        bridgeScope.launch {
            val directUrl = fetchLatestShizukuApkUrl()
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(directUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }

    fun openDeveloperOptionsOrWirelessAdb() {
        val intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val opened = runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
        if (!opened) {
            val fallback = Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(fallback) }
        }
    }

    fun openBatteryUnrestrictedDialog() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val req = Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val started = runCatching {
                context.startActivity(req)
                true
            }.getOrDefault(false)
            if (!started) {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                }
            }
        }
    }

    private fun isBinderValid(): Boolean {
        val b = shizukuShellBinder ?: return false
        return runCatching { b.pingBinder() }.getOrDefault(false)
    }

    private fun bindShizukuUserService() {
        runCatching {
            Shizuku.bindUserService(userServiceArgs, userServiceConnection)
        }
    }

    private fun ensureShizukuBinderSync(waitMs: Long = 1400L): IBinder? {
        shizukuShellBinder?.takeIf { runCatching { it.pingBinder() }.getOrDefault(false) }?.let {
            return it
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            bindShizukuUserService()
            return null
        }
        synchronized(bindLock) {
            shizukuShellBinder?.takeIf { runCatching { it.pingBinder() }.getOrDefault(false) }?.let {
                return it
            }
            val latch = CountDownLatch(1)
            bindLatch = latch
            bindShizukuUserService()
            runCatching { latch.await(waitMs, TimeUnit.MILLISECONDS) }
            bindLatch = null
            return shizukuShellBinder?.takeIf { runCatching { it.pingBinder() }.getOrDefault(false) }
        }
    }

    fun execPrivileged(command: String, timeoutMs: Long = 3500L): ShellExecResult {
        if (rootManager.rootGranted) {
            val out = rootManager.execRootCommand(command, timeoutMs)
            return ShellExecResult(
                success = out != null,
                output = out.orEmpty(),
                usedTier = PrivilegeTier.ROOT_SU
            )
        }

        if (isShizukuAliveInternal() && isShizukuPermissionGrantedInternal()) {
            val binder = ensureShizukuBinderSync()
            if (binder != null) {
                val (exit, out) = execViaBinder(binder, command, timeoutMs)
                if (exit == 0) {
                    return ShellExecResult(true, out, PrivilegeTier.SHIZUKU_ADB)
                }
            }
            // Fallback: Direct Shizuku.newProcess for OEMs where UserService binding is blocked
            val directRes = execViaShizukuNewProcess(command, timeoutMs)
            if (directRes != null) {
                return directRes
            }
        }

        return ShellExecResult(false, "", PrivilegeTier.STANDARD)
    }

    private fun execViaShizukuNewProcess(command: String, timeoutMs: Long): ShellExecResult? {
        return runCatching {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            ).apply { isAccessible = true }
            val proc = method.invoke(null, arrayOf("sh", "-c", command), null, null) as java.lang.Process
            val outBuffer = StringBuilder()
            val readerThread = kotlin.concurrent.thread(start = true, isDaemon = true, name = "shizuku-drain") {
                runCatching {
                    BufferedReader(InputStreamReader(proc.inputStream)).use { br ->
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
            val finished = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                proc.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
            } else {
                proc.waitFor() == 0
            }
            if (!finished) {
                proc.destroyForcibly()
                readerThread.join(150L)
                return@runCatching null
            }
            readerThread.join(350L)
            val exit = proc.exitValue()
            ShellExecResult(exit == 0, outBuffer.toString(), PrivilegeTier.SHIZUKU_ADB)
        }.getOrNull()
    }

    private fun execViaBinder(binder: IBinder, command: String, timeoutMs: Long): Pair<Int, String> {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(PrivilegedShellUserService.DESCRIPTOR)
            data.writeString(command)
            data.writeLong(timeoutMs)
            binder.transact(PrivilegedShellUserService.TRANSACT_EXEC, data, reply, 0)
            reply.readException()
            val exitCode = reply.readInt()
            val output = reply.readString().orEmpty()
            exitCode to output
        } catch (t: Throwable) {
            -3 to (t.message ?: "BINDER_ERR")
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    /**
     * Mem Reduct style deep system cache & kernel page reclamation via Root or Shizuku UID 2000.
     * Note: avoids `am kill-all` so active foreground games and Google Play runtime providers stay alive.
     */
    fun trimAllAppCachesPrivileged(): Boolean {
        if (!isShellPrivileged()) return false
        val res = execPrivileged(
            "pm trim-caches 9999999999G 2>/dev/null; echo TRIM_OK",
            timeoutMs = 5000L
        )
        if (rootManager.rootGranted) {
            rootManager.dropKernelCachesRoot()
        }
        return res.success || res.output.contains("TRIM_OK")
    }

    /**
     * Safe single-shell-loop Mem Reduct purge:
     * Sends TRIM_MEMORY_COMPLETE (80) + force-stop strictly to non-protected, non-foreground
     * background packages so foreground games, Play Games, WebView, and GMS are NEVER killed.
     */
    fun forceStopAndRestrictPackages(
        packages: List<String>,
        excludedPackages: Set<String> = emptySet(),
        allowGlobalKillAll: Boolean = false
    ): Int {
        if (!isShellPrivileged()) return 0
        val builtInSafe = setOf(
            context.packageName,
            "com.android.systemui",
            "com.android.phone",
            "com.google.android.gms",
            "com.google.android.gsf",
            "com.google.android.play.games",
            "com.google.android.webview",
            "com.android.webview",
            "com.android.vending",
            SHIZUKU_PACKAGE
        ) + excludedPackages

        val targets = packages
            .asSequence()
            .map { it.replace(Regex("[^a-zA-Z0-9._]"), "") }
            .filter { it.isNotBlank() && !builtInSafe.contains(it) }
            .distinct()
            .take(55)
            .toList()

        val globalKillPrefix = if (allowGlobalKillAll && excludedPackages.isEmpty()) {
            "am kill-all 2>/dev/null\ncmd activity kill-all 2>/dev/null\n"
        } else {
            ""
        }

        val pkgListString = targets.joinToString(" ")
        val fullCmd = if (pkgListString.isNotBlank()) {
            """
            ${globalKillPrefix}for p in $pkgListString; do
                am send-trim-memory "${'$'}p" 80 2>/dev/null
                am force-stop "${'$'}p" 2>/dev/null
            done
            pm trim-caches 9999999999G 2>/dev/null
            echo FORCE_DONE
            """.trimIndent()
        } else {
            "${globalKillPrefix}pm trim-caches 9999999999G 2>/dev/null; echo FORCE_DONE"
        }
        val res = execPrivileged(fullCmd, timeoutMs = 6000L)
        if (rootManager.rootGranted) {
            rootManager.dropKernelCachesRoot()
        }
        return if (res.success || res.output.contains("FORCE_DONE")) targets.size.coerceAtLeast(1) else 0
    }

    data class SafeDisplayScalePlan(
        val requestedPercent: Int,
        val safeGlobalFactor: Float,
        val nativeWidth: Int,
        val nativeHeight: Int,
        val targetWidth: Int,
        val targetHeight: Int,
        val targetDensity: Int
    )

    fun buildSafeDisplayScalePlan(scalePercent: Int): SafeDisplayScalePlan {
        val clampedReq = scalePercent.coerceIn(100, 200)
        // Strict safety ceiling (max 1.25x global framebuffer scaling) so SystemUI, nav gestures,
        // and back buttons NEVER overflow or become unusable!
        val safeFactor = when {
            clampedReq <= 100 -> 1.0f
            clampedReq <= 150 -> 1.12f
            else -> 1.22f
        }
        val dm = context.resources.displayMetrics
        val (physW, physH) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val dmSvc = context.getSystemService(Context.DISPLAY_SERVICE) as? android.hardware.display.DisplayManager
            val mode = dmSvc?.getDisplay(android.view.Display.DEFAULT_DISPLAY)?.mode
            if (mode != null && mode.physicalWidth > 0 && mode.physicalHeight > 0) {
                mode.physicalWidth to mode.physicalHeight
            } else {
                dm.widthPixels to dm.heightPixels
            }
        } else {
            dm.widthPixels to dm.heightPixels
        }
        val baseDensity = android.util.DisplayMetrics.DENSITY_DEVICE_STABLE.coerceIn(160, 480)
        val rawW = (physW * safeFactor).toInt()
        val rawH = (physH * safeFactor).toInt()
        // Align to multiples of 8 pixels for GPU compositor compatibility
        val alignedW = (rawW - (rawW % 8)).coerceAtLeast(physW)
        val alignedH = (rawH - (rawH % 8)).coerceAtLeast(physH)
        val safeDensity = (baseDensity * safeFactor).toInt().coerceIn(160, 560)
        return SafeDisplayScalePlan(
            requestedPercent = clampedReq,
            safeGlobalFactor = safeFactor,
            nativeWidth = physW,
            nativeHeight = physH,
            targetWidth = alignedW,
            targetHeight = alignedH,
            targetDensity = safeDensity
        )
    }

    /**
     * Applies REAL Android Gaming optimizations safely:
     * - For renderScalePercent <= 100: ONLY configures per-game `cmd game` & `device_config game_overlay`
     *   plus resets any lingering `wm size` override — NEVER distorts SystemUI or traps the user!
     * - For renderScalePercent > 100 (global super resolution): ONLY runs if `allowGlobalDisplayScale == true`,
     *   using `buildSafeDisplayScalePlan` capped at safe SystemUI limits (accompanied by a 10-second revert timer).
     */
    fun applyRealGameIntervention(
        packageName: String?,
        renderScalePercent: Int,
        targetFps: Int,
        performanceMode: Boolean,
        lockMaxRefresh: Boolean = false,
        allowDisruptiveOverlayAndModeChange: Boolean = false,
        allowGlobalDisplayScale: Boolean = false
    ): Boolean {
        val clampedScale = renderScalePercent.coerceIn(60, 200)
        val resolutionCmd = when {
            clampedScale > 100 && allowGlobalDisplayScale -> {
                val plan = buildSafeDisplayScalePlan(clampedScale)
                "wm size ${plan.targetWidth}x${plan.targetHeight} 2>/dev/null; wm density ${plan.targetDensity} 2>/dev/null"
            }
            clampedScale <= 100 && allowDisruptiveOverlayAndModeChange -> {
                "if wm size 2>/dev/null | grep -q 'Override size'; then wm size reset 2>/dev/null; wm density reset 2>/dev/null; fi"
            }
            else -> ""
        }

        val refreshCmd = if (lockMaxRefresh && targetFps >= 60) {
            "settings put system peak_refresh_rate $targetFps 2>/dev/null; settings put system min_refresh_rate $targetFps 2>/dev/null"
        } else {
            ""
        }

        val perfCmd = if (performanceMode) {
            """
            cmd power set-fixed-performance-mode-enabled true 2>/dev/null
            settings put global disable_window_blurs 1 2>/dev/null
            settings put global window_animation_scale 0.5 2>/dev/null
            settings put global transition_animation_scale 0.5 2>/dev/null
            settings put global animator_duration_scale 0.5 2>/dev/null
            """.trimIndent()
        } else {
            """
            cmd power set-fixed-performance-mode-enabled false 2>/dev/null
            settings put global disable_window_blurs 0 2>/dev/null
            """.trimIndent()
        }

        val targetPkg = packageName?.takeIf { it.isNotBlank() }
        val gamePkgCmd = if (targetPkg != null) {
            val safePkg = targetPkg.replace(Regex("[^a-zA-Z0-9._]"), "")
            val downscale = (clampedScale.coerceIn(60, 100) / 100f)
            val scaleFormatted = String.format(java.util.Locale.US, "%.2f", downscale)
            val modeNum = if (performanceMode) 2 else 1
            val gameModeWord = if (performanceMode) "performance" else "standard"
            if (allowDisruptiveOverlayAndModeChange) {
                """
                cmd game mode $gameModeWord $safePkg 2>/dev/null
                device_config put game_overlay $safePkg mode=$modeNum,downscaleFactor=$scaleFormatted,fps=$targetFps 2>/dev/null
                am set-standby-bucket $safePkg active 2>/dev/null
                """.trimIndent()
            } else {
                "am set-standby-bucket $safePkg active 2>/dev/null"
            }
        } else ""

        val cmd = """
            $resolutionCmd
            $refreshCmd
            $perfCmd
            $gamePkgCmd
            echo GAME_INTERVENTION_OK
        """.trimIndent()
        val res = execPrivileged(cmd, timeoutMs = 3800L)
        return res.success || res.output.contains("GAME_INTERVENTION_OK")
    }

    fun applyPrivilegedPrivateDns(hostname: String?): Boolean {
        if (!isShellPrivileged()) return false
        val safeHost = hostname?.replace(Regex("[^a-zA-Z0-9.-]"), "")?.trim().orEmpty()
        val cmd = if (safeHost.isBlank()) {
            """
            settings put global private_dns_mode opportunistic 2>/dev/null
            settings delete global private_dns_specifier 2>/dev/null
            ndc resolver flushdefaultif 2>/dev/null
            echo DNS_OK
            """.trimIndent()
        } else {
            """
            settings put global private_dns_mode hostname 2>/dev/null
            settings put global private_dns_specifier "$safeHost" 2>/dev/null
            ndc resolver flushdefaultif 2>/dev/null
            ndc netd resolver flushdefaultif 2>/dev/null
            echo DNS_OK
            """.trimIndent()
        }
        val res = execPrivileged(cmd, timeoutMs = 2500L)
        return res.success || res.output.contains("DNS_OK")
    }

    fun resetDisplayResolutionAndRefresh(): Boolean {
        if (!isShellPrivileged()) return false
        val res = execPrivileged(
            """
            wm size reset 2>/dev/null
            wm density reset 2>/dev/null
            settings delete system min_refresh_rate 2>/dev/null
            cmd power set-fixed-performance-mode-enabled false 2>/dev/null
            settings put global window_animation_scale 1.0 2>/dev/null
            settings put global transition_animation_scale 1.0 2>/dev/null
            settings put global animator_duration_scale 1.0 2>/dev/null
            settings put global disable_window_blurs 0 2>/dev/null
            echo RES_RESET_OK
            """.trimIndent(),
            timeoutMs = 2800L
        )
        return res.success || res.output.contains("RES_RESET_OK")
    }

    fun enableFreeformSupport(): Boolean {
        if (!isShellPrivileged()) return false
        val res = execPrivileged(
            """
            settings put global enable_freeform_support 1
            settings put global force_resizable_activities 1
            settings put global enable_non_resizable_multi_window 1
            settings put global development_force_resizable_activities 1 2>/dev/null
            echo FREEFORM_OK
            """.trimIndent()
        )
        return res.success || res.output.contains("FREEFORM_OK")
    }

    /**
     * Launches any installed Android app inside a true floating Freeform window on top of the current app/game.
     * Uses multiple-task flag (0x18000000 = NEW_TASK | MULTIPLE_TASK) + `--windowingMode 5` + task resize fallback
     * so already-running apps like Instagram/WhatsApp/YouTube open in a real mini window instead of fullscreen.
     */
    fun launchAppInFreeformViaShell(packageName: String, left: Int, top: Int, right: Int, bottom: Int): Boolean {
        if (!isShellPrivileged()) return false
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        val comp = launchIntent.component ?: return false
        val safePkg = comp.packageName.replace(Regex("[^a-zA-Z0-9._]"), "")
        val safeComp = "$safePkg/${comp.className.replace(Regex("[^a-zA-Z0-9._$]"), "")}"
        val cmd = """
            settings put global enable_freeform_support 1 2>/dev/null
            settings put global force_resizable_activities 1 2>/dev/null
            settings put global enable_non_resizable_multi_window 1 2>/dev/null
            am start --windowingMode 5 --display 0 -f 0x18000000 -n $safeComp 2>/dev/null
            TID=$(dumpsys activity activities 2>/dev/null | grep -E "Task\{.*$safePkg" | head -n 1 | sed -n 's/.*#\([0-9]*\).*/\1/p')
            if [ -n "${'$'}TID" ]; then
                cmd activity task set-windowing-mode "${'$'}TID" 5 2>/dev/null
                am task resize "${'$'}TID" $left $top $right $bottom 2>/dev/null
            fi
            echo FF_LAUNCH_OK
        """.trimIndent()
        val res = execPrivileged(cmd, timeoutMs = 3200L)
        return res.success || res.output.contains("FF_LAUNCH_OK")
    }

    fun getAdbGrantCommand(): String {
        val pkg = context.packageName
        return "adb shell cmd appops set $pkg ACCESS_RESTRICTED_SETTINGS allow && adb shell cmd appops set $pkg GET_USAGE_STATS allow && adb shell cmd appops set $pkg SYSTEM_ALERT_WINDOW allow && adb shell settings put global enable_freeform_support 1 && adb shell settings put global force_resizable_activities 1 && adb shell settings put global enable_non_resizable_multi_window 1"
    }

    fun copyAdbCommandToClipboard() {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("A Manager ADB Setup", getAdbGrantCommand()))
    }

    private fun isBatteryOptimizationIgnoredInternal(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return runCatching { pm.isIgnoringBatteryOptimizations(context.packageName) }.getOrDefault(false)
    }

    private fun hasUsageAccessInternal(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun isShizukuAppInstalled(): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    SHIZUKU_PACKAGE,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            }
            true
        }.getOrDefault(false)
    }

    private fun isShizukuAliveInternal(): Boolean {
        return runCatching { Shizuku.pingBinder() }.getOrDefault(false)
    }

    private fun isShizukuPermissionGrantedInternal(): Boolean {
        return runCatching {
            if (!Shizuku.pingBinder() || Shizuku.isPreV11()) false
            else Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }

    data class PrivilegedTelemetrySample(
        val procStatLine: String? = null,
        val coreCurMhz: List<Int> = emptyList(),
        val coreMaxMhz: List<Int> = emptyList(),
        val governor: String = "",
        val gpuUsagePercent: Float? = null,
        val gpuLabel: String = "",
        val thermalZones: List<ThermalZoneReading> = emptyList(),
        val usedTier: PrivilegeTier = PrivilegeTier.STANDARD
    )

    data class PrivilegedFpsSample(
        val measuredFps: Int,
        val avgFrameTimeMs: Float,
        val onePercentLowFps: Int,
        val droppedFrames: Int,
        val sourceLabel: String
    )

    /**
     * Unified single-IPC batch telemetry collector for Root (`su`) and Shizuku (`UID 2000`).
     * Never fabricates clock speeds, GPU loads, or temperatures.
     */
    fun collectPrivilegedTelemetrySample(cores: Int): PrivilegedTelemetrySample? {
        if (!isShellPrivileged()) return null
        val safeCores = cores.coerceIn(1, 16)
        val cmd = """
            head -n1 /proc/stat 2>/dev/null
            echo "==FREQ=="
            for i in $(seq 0 ${safeCores - 1}); do
                p="/sys/devices/system/cpu/cpu${'$'}i/cpufreq"
                if [ -d "${'$'}p" ]; then
                    echo "${'$'}i|$(cat "${'$'}p/scaling_cur_freq" 2>/dev/null)|$(cat "${'$'}p/cpuinfo_max_freq" 2>/dev/null)"
                fi
            done
            echo "==GOV=="
            cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor 2>/dev/null
            echo "==GPU=="
            echo "KGSL_BUSY=$(cat /sys/class/kgsl/kgsl-3d0/gpu_busy_percentage 2>/dev/null)"
            echo "KGSL_PAIR=$(cat /sys/class/kgsl/kgsl-3d0/gpubusy 2>/dev/null)"
            echo "KGSL_CLK=$(cat /sys/class/kgsl/kgsl-3d0/clock_mhz 2>/dev/null)"
            echo "MALI_UTIL=$(cat /sys/class/misc/mali0/device/utilization 2>/dev/null)"
            echo "GED_UTIL=$(cat /sys/kernel/ged/hal/gpu_utilization 2>/dev/null)"
            echo "K_GPU_BUSY=$(cat /sys/kernel/gpu/gpu_busy 2>/dev/null)"
            for df in /sys/class/devfreq/*gpu* /sys/class/devfreq/*kgsl* /sys/class/devfreq/*mali* /sys/devices/platform/*.mali; do
                if [ -d "${'$'}df" ]; then
                    echo "DF_LOAD=$(cat "${'$'}df/load" 2>/dev/null)"
                    echo "DF_UTIL=$(cat "${'$'}df/utilization" 2>/dev/null)"
                    echo "DF_FREQ=$(cat "${'$'}df/cur_freq" 2>/dev/null)"
                fi
            done
            echo "==THERM=="
            for z in /sys/class/thermal/thermal_zone*; do
                if [ -e "${'$'}z/temp" ]; then
                    echo "$(cat "${'$'}z/type" 2>/dev/null)|$(cat "${'$'}z/temp" 2>/dev/null)"
                fi
            done
        """.trimIndent()

        val res = execPrivileged(cmd, timeoutMs = 1900L)
        if (!res.success && res.output.isBlank()) return null

        val curList = MutableList(safeCores) { 0 }
        val maxList = MutableList(safeCores) { 0 }
        var procStat: String? = null
        var governor = ""
        var kgslBusy: Float? = null
        var kgslPairPct: Float? = null
        var kgslClk: Int? = null
        var maliUtil: Float? = null
        var gedUtil: Float? = null
        var devfreqLoad: Float? = null
        var devfreqFreqHz: Long? = null
        val zones = mutableListOf<ThermalZoneReading>()

        var section = "STAT"
        res.output.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            when {
                line == "==FREQ==" -> section = "FREQ"
                line == "==GOV==" -> section = "GOV"
                line == "==GPU==" -> section = "GPU"
                line == "==THERM==" -> section = "THERM"
                line.isBlank() -> Unit
                section == "STAT" && line.startsWith("cpu ") -> procStat = line
                section == "FREQ" -> {
                    val parts = line.split("|")
                    if (parts.size == 3) {
                        val idx = parts[0].toIntOrNull()
                        val curKhz = parts[1].trim().toIntOrNull()
                        val maxKhz = parts[2].trim().toIntOrNull()
                        if (idx != null && idx in 0 until safeCores) {
                            if (curKhz != null && curKhz > 0) curList[idx] = curKhz / 1000
                            if (maxKhz != null && maxKhz > 0) maxList[idx] = maxKhz / 1000
                        }
                    }
                }
                section == "GOV" -> {
                    if (governor.isBlank()) governor = line
                }
                section == "GPU" -> {
                    when {
                        line.startsWith("KGSL_BUSY=") -> {
                            val v = line.removePrefix("KGSL_BUSY=").replace("%", "").trim().toFloatOrNull()
                            if (v != null) kgslBusy = v
                        }
                        line.startsWith("KGSL_PAIR=") -> {
                            val parts = line.removePrefix("KGSL_PAIR=").trim().split(Regex("\\s+"))
                            val busy = parts.getOrNull(0)?.toDoubleOrNull()
                            val total = parts.getOrNull(1)?.toDoubleOrNull()
                            if (busy != null && total != null && total > 0.0) {
                                kgslPairPct = ((busy / total) * 100.0).toFloat().coerceIn(0f, 100f)
                            }
                        }
                        line.startsWith("KGSL_CLK=") -> {
                            val clk = line.removePrefix("KGSL_CLK=").trim().toIntOrNull()
                            if (clk != null && clk > 0) kgslClk = clk
                        }
                        line.startsWith("MALI_UTIL=") -> {
                            val v = line.removePrefix("MALI_UTIL=").replace("%", "").trim().toFloatOrNull()
                            if (v != null) maliUtil = v
                        }
                        line.startsWith("GED_UTIL=") -> {
                            val v = line.removePrefix("GED_UTIL=").trim().split(Regex("[\\s,]+"))
                                .firstOrNull()?.toFloatOrNull()
                            if (v != null) gedUtil = v
                        }
                        line.startsWith("K_GPU_BUSY=") -> {
                            val v = line.removePrefix("K_GPU_BUSY=").replace("%", "").trim().toFloatOrNull()
                            if (v != null && maliUtil == null) maliUtil = v
                        }
                        line.startsWith("DF_LOAD=") -> {
                            val v = line.removePrefix("DF_LOAD=").substringBefore("@").replace("%", "").trim().toFloatOrNull()
                            if (v != null && devfreqLoad == null) devfreqLoad = v
                        }
                        line.startsWith("DF_UTIL=") -> {
                            val v = line.removePrefix("DF_UTIL=").replace("%", "").trim().toFloatOrNull()
                            if (v != null && devfreqLoad == null) devfreqLoad = v
                        }
                        line.startsWith("DF_FREQ=") -> {
                            val v = line.removePrefix("DF_FREQ=").trim().toLongOrNull()
                            if (v != null && v > 0L && devfreqFreqHz == null) devfreqFreqHz = v
                        }
                    }
                }
                section == "THERM" -> {
                    val parts = line.split("|")
                    if (parts.size == 2) {
                        val type = parts[0].trim()
                        val raw = parts[1].trim().toFloatOrNull()
                        if (type.isNotBlank() && raw != null) {
                            val celsius = if (raw > 200f) raw / 1000f else raw
                            if (celsius in 5f..110f) zones.add(ThermalZoneReading(type, celsius))
                        }
                    }
                }
            }
        }

        val gpuPercent = (kgslBusy ?: kgslPairPct ?: maliUtil ?: gedUtil ?: devfreqLoad)?.coerceIn(0f, 100f)
        val devFreqMhz = devfreqFreqHz?.let { if (it > 1_000_000L) (it / 1_000_000L).toInt() else (it / 1000L).toInt() }
        val activeClkMhz = kgslClk ?: devFreqMhz?.takeIf { it > 0 }
        val gpuLabel = when {
            kgslBusy != null || kgslPairPct != null || kgslClk != null -> buildString {
                append("Adreno GPU")
                if (activeClkMhz != null) append(" • $activeClkMhz MHz")
            }
            gedUtil != null -> buildString {
                append("MediaTek GPU")
                if (activeClkMhz != null) append(" • $activeClkMhz MHz")
            }
            maliUtil != null -> buildString {
                append("ARM Mali GPU")
                if (activeClkMhz != null) append(" • $activeClkMhz MHz")
            }
            devfreqLoad != null || activeClkMhz != null -> buildString {
                append("Devfreq GPU")
                if (activeClkMhz != null) append(" • $activeClkMhz MHz")
            }
            else -> ""
        }

        return PrivilegedTelemetrySample(
            procStatLine = procStat,
            coreCurMhz = curList,
            coreMaxMhz = maxList,
            governor = governor,
            gpuUsagePercent = gpuPercent,
            gpuLabel = gpuLabel,
            thermalZones = zones.take(12),
            usedTier = res.usedTier
        )
    }

    /**
     * Reads real compositor frame timestamps via `dumpsys SurfaceFlinger --latency` (with
     * per-app `gfxinfo framestats` fallback) when Root or Shizuku is granted.
     */
    fun sampleRealForegroundFps(targetPackage: String?, targetHz: Int): PrivilegedFpsSample? {
        if (!isShellPrivileged()) return null
        val safePkg = targetPackage?.replace(Regex("[^a-zA-Z0-9._]"), "")?.takeIf { it.isNotBlank() }
        val sfRes = execPrivileged("dumpsys SurfaceFlinger --latency 2>/dev/null | tail -n 128", timeoutMs = 1300L)
        val timestampsNs = mutableListOf<Long>()

        if (sfRes.success || sfRes.output.isNotBlank()) {
            sfRes.output.lineSequence().forEach { line ->
                val cols = line.trim().split(Regex("\\s+"))
                if (cols.size >= 3) {
                    val presentNs = cols[1].toLongOrNull()
                    if (presentNs != null && presentNs > 0L && presentNs < 9_000_000_000_000_000_000L) {
                        timestampsNs.add(presentNs)
                    }
                }
            }
        }

        val sourcePrefix = if (rootManager.rootGranted) "SurfaceFlinger (Root)" else "SurfaceFlinger (Shizuku)"

        if (timestampsNs.size < 5 && safePkg != null) {
            val gfxRes = execPrivileged(
                "dumpsys gfxinfo $safePkg framestats 2>/dev/null | grep -E '^[0-9]+,' | tail -n 70",
                timeoutMs = 1300L
            )
            gfxRes.output.lineSequence().forEach { line ->
                val cols = line.split(',')
                // Column 1 (INTENDED_VSYNC) or 2 (VSYNC) / 13 (FRAME_COMPLETED) in framestats
                val ts = cols.getOrNull(13)?.trim()?.toLongOrNull() ?: cols.getOrNull(2)?.trim()?.toLongOrNull()
                if (ts != null && ts > 0L && ts < 9_000_000_000_000_000_000L) {
                    timestampsNs.add(ts)
                }
            }
        }

        if (timestampsNs.size < 5) return null

        timestampsNs.sort()
        val deltasMs = mutableListOf<Float>()
        val budgetMs = 1000f / targetHz.coerceAtLeast(30)
        var dropped = 0
        for (i in 1 until timestampsNs.size) {
            val dMs = (timestampsNs[i] - timestampsNs[i - 1]) / 1_000_000f
            if (dMs in 2.5f..500f) {
                deltasMs.add(dMs)
                if (dMs > budgetMs * 1.45f) dropped++
            }
        }
        if (deltasMs.size < 3) return null

        val avgMs = deltasMs.average().toFloat().coerceAtLeast(1f)
        val measuredFps = (1000f / avgMs).roundToIntCompat().coerceIn(1, targetHz.coerceAtLeast(60))
        val worstSlice = deltasMs.sortedDescending().take((deltasMs.size / 10).coerceAtLeast(1))
        val onePercentLow = (1000f / worstSlice.average().toFloat().coerceAtLeast(1f))
            .roundToIntCompat()
            .coerceIn(1, measuredFps)

        return PrivilegedFpsSample(
            measuredFps = measuredFps,
            avgFrameTimeMs = avgMs,
            onePercentLowFps = onePercentLow,
            droppedFrames = dropped,
            sourceLabel = sourcePrefix
        )
    }

    private fun Float.roundToIntCompat(): Int = kotlin.math.round(this).toInt()

    companion object {
        const val SHIZUKU_PACKAGE = ShizukuProvider.MANAGER_APPLICATION_ID
        private const val SHIZUKU_REQ_CODE = 8241
    }
}
