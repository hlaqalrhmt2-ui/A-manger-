package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.data.ManagedAppInfo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class AccessibilityAutomationProgress(
    val isRunning: Boolean = false,
    val modeLabel: String = "",
    val currentAppName: String = "",
    val currentIndex: Int = 0,
    val totalCount: Int = 0,
    val completedCount: Int = 0
)

/**
 * AccessibilityService providing:
 * 1) Zero-polling foreground app/game window detection (TYPE_WINDOW_STATE_CHANGED).
 * 2) User-initiated automated "Clear Cache" & "Force Stop" batch execution via Android App Info screens
 *    on non-rooted devices without Shizuku.
 */
class PulseAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var automationJob: Job? = null

    @Volatile
    private var lastReportedWindowPkg: String? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isServiceConnected.value = true
        runCatching {
            serviceInfo = serviceInfo?.apply {
                eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                    AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
                feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
                flags = AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                    AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
                    AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS
                notificationTimeout = 80L
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return

        val pkg = event.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return

        // Ignore keyboards, system volume/dialog transient overlays, and self windows when tracking foreground app
        if (IGNORED_TRANSIENT_PACKAGES.contains(pkg)) return
        val cls = event.className?.toString().orEmpty()
        if (cls.contains("InputMethod", ignoreCase = true) ||
            cls.contains("VolumeDialog", ignoreCase = true) ||
            cls.contains("Toast", ignoreCase = true)
        ) {
            return
        }

        if (pkg != lastReportedWindowPkg) {
            lastReportedWindowPkg = pkg
            _foregroundPackage.value = pkg
            _foregroundEventTimestamp.value = System.currentTimeMillis()
        }
    }

    override fun onInterrupt() {
        cancelAutomation()
    }

    override fun onDestroy() {
        automationJob?.cancel()
        serviceScope.cancel()
        if (instance === this) {
            instance = null
        }
        _isServiceConnected.value = false
        _automationProgress.value = AccessibilityAutomationProgress()
        super.onDestroy()
    }

    fun cancelAutomation() {
        automationJob?.cancel()
        automationJob = null
        _automationProgress.value = AccessibilityAutomationProgress()
    }

    /**
     * Automates clicking "Storage" -> "Clear cache" on each heavy-cache app's App Info screen.
     * Never clicks "Clear storage" or "Clear data".
     */
    fun runAutomatedCacheClean(
        apps: List<ManagedAppInfo>,
        onFinished: (cleanedCount: Int) -> Unit
    ) {
        if (apps.isEmpty()) {
            onFinished(0)
            return
        }
        automationJob?.cancel()
        automationJob = serviceScope.launch {
            val targets = apps.take(10)
            var cleaned = 0
            _automationProgress.value = AccessibilityAutomationProgress(
                isRunning = true,
                modeLabel = "تنظيف الكاش التلقائي",
                totalCount = targets.size
            )
            try {
                targets.forEachIndexed { idx, app ->
                    _automationProgress.value = AccessibilityAutomationProgress(
                        isRunning = true,
                        modeLabel = "تنظيف الكاش التلقائي",
                        currentAppName = app.appName,
                        currentIndex = idx + 1,
                        totalCount = targets.size,
                        completedCount = cleaned
                    )
                    if (automateClearCacheForPackage(app.packageName)) {
                        cleaned++
                    }
                    delay(260L)
                }
            } finally {
                _automationProgress.value = AccessibilityAutomationProgress()
                // Bring SystemPulse back to foreground cleanly
                packageManager.getLaunchIntentForPackage(packageName)?.let { backHome ->
                    backHome.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    runCatching { startActivity(backHome) }
                }
                onFinished(cleaned)
            }
        }
    }

    /**
     * Automates clicking "Force stop" + confirmation on each target app's App Info screen.
     */
    fun runAutomatedForceStop(
        apps: List<ManagedAppInfo>,
        onFinished: (stoppedCount: Int) -> Unit
    ) {
        if (apps.isEmpty()) {
            onFinished(0)
            return
        }
        automationJob?.cancel()
        automationJob = serviceScope.launch {
            val targets = apps.take(12)
            var stopped = 0
            _automationProgress.value = AccessibilityAutomationProgress(
                isRunning = true,
                modeLabel = "إيقاف الخلفية التلقائي",
                totalCount = targets.size
            )
            try {
                targets.forEachIndexed { idx, app ->
                    _automationProgress.value = AccessibilityAutomationProgress(
                        isRunning = true,
                        modeLabel = "إيقاف الخلفية التلقائي",
                        currentAppName = app.appName,
                        currentIndex = idx + 1,
                        totalCount = targets.size,
                        completedCount = stopped
                    )
                    if (automateForceStopForPackage(app.packageName)) {
                        stopped++
                    }
                    delay(240L)
                }
            } finally {
                _automationProgress.value = AccessibilityAutomationProgress()
                packageManager.getLaunchIntentForPackage(packageName)?.let { backHome ->
                    backHome.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    runCatching { startActivity(backHome) }
                }
                onFinished(stopped)
            }
        }
    }

    private suspend fun automateClearCacheForPackage(targetPkg: String): Boolean {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", targetPkg, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        if (runCatching { startActivity(intent) }.isFailure) return false

        // Wait for App Info settings window
        delay(680L)

        // Step 1: Look directly for Clear Cache button (some OEMs show it on main App Info, others inside Storage)
        var clickedClearCache = findAndClickAnyNode(CLEAR_CACHE_LABELS, forbiddenLabels = FORBIDDEN_DATA_LABELS)
        if (!clickedClearCache) {
            // Step 2: Click Storage / Storage & cache entry first
            val openedStorage = findAndClickAnyNode(STORAGE_ENTRY_LABELS, forbiddenLabels = emptyList())
            if (openedStorage) {
                delay(620L)
                clickedClearCache = findAndClickAnyNode(CLEAR_CACHE_LABELS, forbiddenLabels = FORBIDDEN_DATA_LABELS)
                // Back out of Storage sub-page
                performGlobalAction(GLOBAL_ACTION_BACK)
                delay(220L)
            }
        }

        // Back out of App Info page
        performGlobalAction(GLOBAL_ACTION_BACK)
        return clickedClearCache
    }

    private suspend fun automateForceStopForPackage(targetPkg: String): Boolean {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", targetPkg, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        if (runCatching { startActivity(intent) }.isFailure) return false

        delay(650L)
        val clickedForceStop = findAndClickAnyNode(FORCE_STOP_LABELS, forbiddenLabels = listOf("uninstall", "إلغاء التثبيت", "disable", "تعطيل"))
        if (clickedForceStop) {
            delay(460L)
            // Confirm dialog ("OK" / "Force stop" / "موافق" / "إيقاف إجباري")
            findAndClickAnyNode(CONFIRM_DIALOG_LABELS, forbiddenLabels = listOf("cancel", "إلغاء"))
            delay(250L)
        }
        performGlobalAction(GLOBAL_ACTION_BACK)
        return clickedForceStop
    }

    private suspend fun findAndClickAnyNode(
        labels: List<String>,
        forbiddenLabels: List<String>
    ): Boolean {
        val deferred = CompletableDeferred<Boolean>()
        mainHandler.post {
            val root = runCatching { rootInActiveWindow }.getOrNull()
            if (root == null) {
                deferred.complete(false)
                return@post
            }
            val matched = searchMatchingClickable(root, labels, forbiddenLabels)
            val result = if (matched != null && matched.isEnabled) {
                clickSelfOrParent(matched)
            } else {
                false
            }
            deferred.complete(result)
        }
        return withTimeoutOrNull(1000L) { deferred.await() } ?: false
    }

    private fun searchMatchingClickable(
        node: AccessibilityNodeInfo?,
        labels: List<String>,
        forbiddenLabels: List<String>
    ): AccessibilityNodeInfo? {
        if (node == null) return null
        val text = (node.text?.toString().orEmpty() + " " + node.contentDescription?.toString().orEmpty())
            .trim()
            .lowercase()

        if (text.isNotBlank()) {
            val isForbidden = forbiddenLabels.any { text.contains(it.lowercase()) }
            val isMatch = !isForbidden && labels.any { lbl ->
                val lower = lbl.lowercase()
                text == lower || text.contains(lower)
            }
            if (isMatch && isNodeOrParentEnabled(node)) {
                return node
            }
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = searchMatchingClickable(child, labels, forbiddenLabels)
            if (found != null) return found
        }
        return null
    }

    private fun isNodeOrParentEnabled(node: AccessibilityNodeInfo): Boolean {
        var cur: AccessibilityNodeInfo? = node
        var depth = 0
        while (cur != null && depth < 5) {
            if (cur.isClickable) return cur.isEnabled
            cur = cur.parent
            depth++
        }
        return node.isEnabled
    }

    private fun clickSelfOrParent(node: AccessibilityNodeInfo): Boolean {
        var cur: AccessibilityNodeInfo? = node
        var depth = 0
        while (cur != null && depth < 5) {
            if (cur.isClickable && cur.isEnabled) {
                if (cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
            }
            cur = cur.parent
            depth++
        }
        return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    companion object {
        @Volatile
        var instance: PulseAccessibilityService? = null
            private set

        private val _isServiceConnected = MutableStateFlow(false)
        val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()

        private val _foregroundPackage = MutableStateFlow<String?>(null)
        val foregroundPackage: StateFlow<String?> = _foregroundPackage.asStateFlow()

        private val _foregroundEventTimestamp = MutableStateFlow(0L)
        val foregroundEventTimestamp: StateFlow<Long> = _foregroundEventTimestamp.asStateFlow()

        private val _automationProgress = MutableStateFlow(AccessibilityAutomationProgress())
        val automationProgress: StateFlow<AccessibilityAutomationProgress> = _automationProgress.asStateFlow()

        fun isEnabledInSettings(context: Context): Boolean {
            if (_isServiceConnected.value && instance != null) return true
            val expected = ComponentName(context, PulseAccessibilityService::class.java).flattenToString()
            val enabledServices = runCatching {
                Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                )
            }.getOrNull().orEmpty()
            return enabledServices.split(':').any { it.equals(expected, ignoreCase = true) }
        }

        fun openAccessibilitySettings(context: Context) {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }

        private val IGNORED_TRANSIENT_PACKAGES = setOf(
            "com.android.systemui",
            "com.google.android.inputmethod.latin",
            "com.samsung.android.honeyboard",
            "com.touchtype.swiftkey",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller"
        )

        private val STORAGE_ENTRY_LABELS = listOf(
            "Storage & cache",
            "Storage and cache",
            "Storage usage",
            "Storage",
            "التخزين وذاكرة التخزين المؤقت",
            "مساحة التخزين وذاكرة التخزين المؤقت",
            "التخزين المؤقت والبيانات",
            "مكان التخزين",
            "التخزين"
        )

        private val CLEAR_CACHE_LABELS = listOf(
            "Clear cache",
            "Empty cache",
            "مسح ذاكرة التخزين المؤقت",
            "مسح التخزين المؤقت",
            "حذف ذاكرة التخزين المؤقت",
            "محو ذاكرة التخزين المؤقت",
            "مسح الكاش"
        )

        private val FORBIDDEN_DATA_LABELS = listOf(
            "clear data",
            "clear storage",
            "delete data",
            "محو البيانات",
            "مسح البيانات",
            "مسح مساحة التخزين",
            "حذف البيانات"
        )

        private val FORCE_STOP_LABELS = listOf(
            "Force stop",
            "إيقاف إجباري",
            "فرض الإيقاف",
            "إيقاف بالقوة"
        )

        private val CONFIRM_DIALOG_LABELS = listOf(
            "OK",
            "Force stop",
            "موافق",
            "حسناً",
            "إيقاف إجباري",
            "فرض الإيقاف"
        )
    }
}
