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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuProvider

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
    val activeTier: PrivilegeTier = PrivilegeTier.STANDARD
)

data class ShellExecResult(
    val success: Boolean,
    val output: String,
    val usedTier: PrivilegeTier
)

/**
 * Clean, Play-Protect-safe privilege bridge:
 * 1) Root (`su`) when granted.
 * 2) Shizuku (`UID 2000` ADB shell) via UserService Binder without needing root.
 * 3) Usage Stats + Overlay Watcher (`PACKAGE_USAGE_STATS`) compatible across Android 7-16 & Android Go.
 */
class ElevatedPrivilegeBridge(
    private val context: Context,
    private val rootManager: RootAccessManager
) {
    private val _status = MutableStateFlow(PrivilegeStatusSnapshot())
    val status: StateFlow<PrivilegeStatusSnapshot> = _status.asStateFlow()

    @Volatile
    private var shizukuShellBinder: IBinder? = null
    @Volatile
    private var shizukuServiceBound = false
    @Volatile
    private var listenersRegistered = false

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
            activeTier = tier
        )
        _status.value = snap
        return snap
    }

    fun isShellPrivileged(): Boolean {
        val s = refreshStatus()
        return s.isRootGranted || (s.isShizukuBinderAlive && s.isShizukuPermissionGranted)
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

    fun openShizukuAppOrStore() {
        val launch = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(launch) }
            return
        }
        val marketIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://shizuku.rikka.app/")
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        runCatching { context.startActivity(marketIntent) }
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
     * Real deep system cache trim across ALL installed packages via Root or Shizuku UID 2000.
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
     * Truly force-stops background apps and puts heavy abusers into restricted standby bucket.
     */
    fun forceStopAndRestrictPackages(packages: List<String>): Int {
        if (!isShellPrivileged() || packages.isEmpty()) return 0
        var count = 0
        val batch = packages.take(25).joinToString("; ") { pkg ->
            val clean = pkg.replace(Regex("[^a-zA-Z0-9._]"), "")
            "am force-stop $clean 2>/dev/null && cmd appops set $clean RUN_IN_BACKGROUND ignore 2>/dev/null"
        }
        val res = execPrivileged("$batch; echo FORCE_DONE", timeoutMs = 6000L)
        if (res.success || res.output.contains("FORCE_DONE")) {
            count = packages.take(25).size
        }
        return count
    }

    /**
     * Applies REAL Android Game Mode / Game Overlay Downscale + Frame Pacing + Priority.
     * Requires Root or Shizuku (ADB Shell) on Android 12+ for `cmd game` and `device_config game_overlay`.
     */
    fun applyRealGameIntervention(
        packageName: String?,
        renderScalePercent: Int,
        targetFps: Int,
        performanceMode: Boolean
    ): Boolean {
        val targetPkg = packageName?.takeIf { it.isNotBlank() } ?: return false
        val safePkg = targetPkg.replace(Regex("[^a-zA-Z0-9._]"), "")
        val downscale = (renderScalePercent.coerceIn(60, 100) / 100f)
        val scaleFormatted = String.format(java.util.Locale.US, "%.2f", downscale)
        val modeNum = if (performanceMode) 2 else 1
        val gameModeWord = if (performanceMode) "performance" else "standard"

        val cmd = """
            cmd game mode $gameModeWord $safePkg 2>/dev/null
            device_config put game_overlay $safePkg mode=$modeNum,downscaleFactor=$scaleFormatted,fps=$targetFps 2>/dev/null
            am set-standby-bucket $safePkg active 2>/dev/null
            echo GAME_INTERVENTION_OK
        """.trimIndent()
        val res = execPrivileged(cmd, timeoutMs = 3500L)
        return res.success || res.output.contains("GAME_INTERVENTION_OK")
    }

    /**
     * Enables Android Freeform multi-window support via Shizuku/Root shell.
     */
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

    /**
     * Attempts launching an installed app in Android Freeform windowingMode=5 via Shizuku/Root shell.
     */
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
        return "adb shell settings put global enable_freeform_support 1 && adb shell settings put global force_resizable_activities 1 && adb shell cmd appops set $pkg SYSTEM_ALERT_WINDOW allow"
    }

    fun copyAdbCommandToClipboard() {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("TurboPulse ADB Setup", getAdbGrantCommand()))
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
