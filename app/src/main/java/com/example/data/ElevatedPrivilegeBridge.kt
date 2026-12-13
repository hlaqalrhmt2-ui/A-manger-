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
import android.os.Parcel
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
import java.net.HttpURLConnection
import java.net.URL

enum class PrivilegeTier(
    val titleAr: String,
    val titleEn: String,
    val badge: String
) {
    ROOT_SU("صلاحية Root كاملة", "Full Root (su)", "ROOT"),
    SHIZUKU_ADB("صلاحية Shizuku / ADB", "Shizuku Shell", "SHIZUKU"),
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
    val activeTier: PrivilegeTier = PrivilegeTier.STANDARD
)

data class ShellExecResult(
    val success: Boolean,
    val output: String,
    val usedTier: PrivilegeTier
)

/**
 * Built-in, zero-setup-friction Privilege Bridge:
 * 1) Automatically binds Root (`su`) or Shizuku/Sui (`UID 2000`) when available.
 * 2) Auto-unlocks Android 13+ Restricted Settings (`ACCESS_RESTRICTED_SETTINGS` & `GET_USAGE_STATS`)
 *    whenever Shizuku or Root connects.
 * 3) Provides 1-tap Shizuku auto-download & Wireless Debugging shortcuts when not yet installed.
 */
class ElevatedPrivilegeBridge(
    private val context: Context,
    private val rootManager: RootAccessManager
) {
    private val bridgeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _status = MutableStateFlow(PrivilegeStatusSnapshot())
    val status: StateFlow<PrivilegeStatusSnapshot> = _status.asStateFlow()

    @Volatile
    private var shizukuShellBinder: IBinder? = null
    @Volatile
    private var shizukuServiceBound = false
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
            .version(1)
    }

    private val userServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            shizukuShellBinder = service
            shizukuServiceBound = service != null && service.pingBinder()
            refreshStatus()
            if (shizukuServiceBound && !hasAutoUnlocked) {
                bridgeScope.launch {
                    unlockRestrictedSettingsPrivileged()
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
        if (isShizukuPermissionGrantedInternal() && !shizukuServiceBound) {
            bindShizukuUserService()
        }
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        shizukuShellBinder = null
        shizukuServiceBound = false
        refreshStatus()
    }

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { _, grantResult ->
        if (grantResult == PackageManager.PERMISSION_GRANTED) {
            bindShizukuUserService()
        }
        refreshStatus()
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
        if (isShizukuAliveInternal() && isShizukuPermissionGrantedInternal() && !shizukuServiceBound) {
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
        val rootAvailable = rootManager.findSuBinary() != null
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
        // Android 10+ Go restricts SYSTEM_ALERT_WINDOW at the OS level unless explicitly permitted
        val overlaySupported = !(isLowRam && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !canDraw)
        val restrictedLikely = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !usageEnabled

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
            isShizukuUserServiceBound = shizukuServiceBound,
            isUsageWatcherEnabled = usageEnabled,
            isOverlaySupported = overlaySupported,
            isLowRamDevice = isLowRam,
            isRestrictedSettingsLikely = restrictedLikely,
            activeTier = tier
        )
        _status.value = snap
        return snap
    }

    fun isShellPrivileged(): Boolean {
        val s = refreshStatus()
        return s.isRootGranted || (s.isShizukuBinderAlive && s.isShizukuPermissionGranted)
    }

    /**
     * Automatically unlocks Android 13+ Restricted Settings ("يتحكم فيه إعداد محظور"),
     * Usage Access, and Floating Overlay whenever Root or Shizuku shell is active.
     */
    fun unlockRestrictedSettingsPrivileged(): Boolean {
        if (!isShellPrivileged()) return false
        val pkg = context.packageName
        val res = execPrivileged(
            """
            cmd appops set $pkg ACCESS_RESTRICTED_SETTINGS allow 2>/dev/null
            cmd appops set $pkg GET_USAGE_STATS allow 2>/dev/null
            cmd appops set $pkg SYSTEM_ALERT_WINDOW allow 2>/dev/null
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
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                bindShizukuUserService()
                refreshStatus()
                true
            } else {
                Shizuku.requestPermission(SHIZUKU_REQ_CODE)
                true
            }
        }.getOrDefault(false)
    }

    /**
     * Fetches the direct latest Shizuku APK download URL from official GitHub Releases
     * so users can get Shizuku in one tap without searching manually.
     */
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

    private fun bindShizukuUserService() {
        runCatching {
            Shizuku.bindUserService(userServiceArgs, userServiceConnection)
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
            val binder = shizukuShellBinder ?: run {
                bindShizukuUserService()
                null
            }
            if (binder != null && binder.pingBinder()) {
                val (exit, out) = execViaBinder(binder, command, timeoutMs)
                if (exit == 0) {
                    return ShellExecResult(true, out, PrivilegeTier.SHIZUKU_ADB)
                }
            }
        }

        return ShellExecResult(false, "", PrivilegeTier.STANDARD)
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
     * Real deep system cache & RAM trim across ALL installed packages via Root or Shizuku UID 2000.
     */
    fun trimAllAppCachesPrivileged(): Boolean {
        if (!isShellPrivileged()) return false
        val res = execPrivileged(
            "am kill-all 2>/dev/null; pm trim-caches 9999999999G 2>/dev/null; echo TRIM_OK",
            timeoutMs = 5000L
        )
        if (rootManager.rootGranted) {
            rootManager.dropKernelCachesRoot()
        }
        return res.success || res.output.contains("TRIM_OK")
    }

    /**
     * Truly force-stops background apps and triggers kernel-level cached memory reclamation.
     */
    fun forceStopAndRestrictPackages(packages: List<String>): Int {
        if (!isShellPrivileged()) return 0
        val targets = packages.take(35)
        val forceCmds = targets.joinToString("; ") { pkg ->
            val clean = pkg.replace(Regex("[^a-zA-Z0-9._]"), "")
            "am force-stop $clean 2>/dev/null && cmd appops set $clean RUN_IN_BACKGROUND ignore 2>/dev/null"
        }
        val fullCmd = if (forceCmds.isNotBlank()) {
            "$forceCmds; am kill-all 2>/dev/null; echo FORCE_DONE"
        } else {
            "am kill-all 2>/dev/null; echo FORCE_DONE"
        }
        val res = execPrivileged(fullCmd, timeoutMs = 6500L)
        return if (res.success || res.output.contains("FORCE_DONE")) targets.size else 0
    }

    /**
     * Applies REAL Android Game Mode / Game Overlay Downscale, Max Refresh Lock,
     * and Optional Virtual Resolution Multiplier (150%/200% via wm size & density).
     */
    fun applyRealGameIntervention(
        packageName: String?,
        renderScalePercent: Int,
        targetFps: Int,
        performanceMode: Boolean,
        lockMaxRefresh: Boolean = false
    ): Boolean {
        val clampedScale = renderScalePercent.coerceIn(60, 200)
        val resolutionCmd = if (clampedScale > 100) {
            buildResolutionMultiplierCmd(clampedScale)
        } else {
            "wm size reset 2>/dev/null; wm density reset 2>/dev/null"
        }

        val refreshCmd = if (lockMaxRefresh && targetFps >= 60) {
            "settings put system peak_refresh_rate $targetFps 2>/dev/null; settings put system min_refresh_rate $targetFps 2>/dev/null"
        } else {
            ""
        }

        val targetPkg = packageName?.takeIf { it.isNotBlank() }
        val gamePkgCmd = if (targetPkg != null) {
            val safePkg = targetPkg.replace(Regex("[^a-zA-Z0-9._]"), "")
            val downscale = (clampedScale.coerceIn(60, 100) / 100f)
            val scaleFormatted = String.format(java.util.Locale.US, "%.2f", downscale)
            val modeNum = if (performanceMode) 2 else 1
            val gameModeWord = if (performanceMode) "performance" else "standard"
            """
                cmd game mode $gameModeWord $safePkg 2>/dev/null
                device_config put game_overlay $safePkg mode=$modeNum,downscaleFactor=$scaleFormatted,fps=$targetFps 2>/dev/null
                am set-standby-bucket $safePkg active 2>/dev/null
            """.trimIndent()
        } else ""

        val cmd = """
            $resolutionCmd
            $refreshCmd
            $gamePkgCmd
            echo GAME_INTERVENTION_OK
        """.trimIndent()
        val res = execPrivileged(cmd, timeoutMs = 3800L)
        return res.success || res.output.contains("GAME_INTERVENTION_OK")
    }

    private fun buildResolutionMultiplierCmd(scalePercent: Int): String {
        val factor = (scalePercent.coerceIn(105, 200) / 100f)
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
        val baseDensity = android.util.DisplayMetrics.DENSITY_DEVICE_STABLE.coerceAtLeast(160)
        val newW = (physW * factor).toInt().coerceAtLeast(720)
        val newH = (physH * factor).toInt().coerceAtLeast(1280)
        val newDensity = (baseDensity * factor).toInt().coerceIn(160, 960)
        return "wm size ${newW}x${newH} 2>/dev/null; wm density $newDensity 2>/dev/null"
    }

    fun resetDisplayResolutionAndRefresh(): Boolean {
        if (!isShellPrivileged()) return false
        val res = execPrivileged(
            "wm size reset 2>/dev/null; wm density reset 2>/dev/null; settings delete system min_refresh_rate 2>/dev/null; echo RES_RESET_OK",
            timeoutMs = 2500L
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
            echo FREEFORM_OK
            """.trimIndent()
        )
        return res.success || res.output.contains("FREEFORM_OK")
    }

    fun launchAppInFreeformViaShell(packageName: String, left: Int, top: Int, right: Int, bottom: Int): Boolean {
        if (!isShellPrivileged()) return false
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        val comp = launchIntent.component ?: return false
        val safeComp = "${comp.packageName}/${comp.className}"
        enableFreeformSupport()
        val cmd = "am start -n $safeComp --windowingMode 5 --bounds $left $top $right $bottom"
        val res = execPrivileged(cmd, timeoutMs = 2500L)
        return res.success && !res.output.contains("Error", ignoreCase = true)
    }

    fun getAdbGrantCommand(): String {
        val pkg = context.packageName
        return "adb shell cmd appops set $pkg ACCESS_RESTRICTED_SETTINGS allow && adb shell cmd appops set $pkg GET_USAGE_STATS allow && adb shell cmd appops set $pkg SYSTEM_ALERT_WINDOW allow && adb shell settings put global enable_freeform_support 1 && adb shell settings put global force_resizable_activities 1"
    }

    fun copyAdbCommandToClipboard() {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("A Manager ADB Setup", getAdbGrantCommand()))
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

    companion object {
        const val SHIZUKU_PACKAGE = ShizukuProvider.MANAGER_APPLICATION_ID
        private const val SHIZUKU_REQ_CODE = 8241
    }
}
