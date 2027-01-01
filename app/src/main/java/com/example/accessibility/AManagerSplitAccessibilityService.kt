package com.example.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Privacy-first, opt-in Accessibility Service strictly limited to invoking OS-level
 * [GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN] when the user explicitly taps Split.
 * Never reads screen content, notifications, or passwords (`canRetrieveWindowContent="false"`).
 */
class AManagerSplitAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally empty — this service never inspects window events or text.
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        _isConnected.value = false
        super.onDestroy()
    }

    fun triggerSystemSplitScreen(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching { performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN) }.getOrDefault(false)
        } else {
            false
        }
    }

    fun openRecentsForSecondApp(): Boolean {
        return runCatching { performGlobalAction(GLOBAL_ACTION_RECENTS) }.getOrDefault(false)
    }

    companion object {
        @Volatile
        private var instance: AManagerSplitAccessibilityService? = null

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun isEnabledInSettings(context: Context): Boolean {
            if (_isConnected.value && instance != null) return true
            val expected = ComponentName(context, AManagerSplitAccessibilityService::class.java).flattenToString()
            val enabledServices = runCatching {
                Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            }.getOrNull().orEmpty()
            return enabledServices.split(':').any { it.equals(expected, ignoreCase = true) }
        }

        fun toggleSystemSplitScreenNow(context: Context): Boolean {
            val svc = instance
            if (svc != null && svc.triggerSystemSplitScreen()) {
                return true
            }
            return false
        }

        fun openAccessibilitySettings(context: Context) {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
        }
    }
}
