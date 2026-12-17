package com.example.data

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput

/**
 * Receives direct-reply 6-digit Wireless Debugging pairing codes from the helper notification
 * while the user remains inside Android's Wireless Debugging screen.
 */
class AdbQuickPairReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SUBMIT_PAIR_CODE) return
        val remoteInput = RemoteInput.getResultsFromIntent(intent)
        val raw = remoteInput?.getCharSequence(KEY_PAIRING_INPUT)?.toString().orEmpty()
        if (raw.isNotBlank()) {
            BuiltInAdbEngine.submitQuickPairFromNotification(raw)
        }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        runCatching { nm?.cancel(4108) }
    }

    companion object {
        const val ACTION_SUBMIT_PAIR_CODE = "com.example.action.SUBMIT_ADB_PAIR_CODE"
        const val KEY_PAIRING_INPUT = "adb_pair_input"
    }
}
