package com.kiosk.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Launched by the OS after every device reboot.
 *
 * Handles both:
 *   - android.intent.action.BOOT_COMPLETED  — normal boot (after user unlocks)
 *   - android.intent.action.LOCKED_BOOT_COMPLETED — Direct Boot (API 24+, fires before unlock)
 *
 * Starts MainActivity instead of the target app directly so that the kiosk
 * guards (immersive mode, lock task, key interception) are always established.
 */
class BootReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "KioskBootReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return

        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != "android.intent.action.LOCKED_BOOT_COMPLETED") {
            Log.w(TAG, "Received unexpected action: $action — ignoring")
            return
        }

        Log.i(TAG, "Boot broadcast received ($action) — starting kiosk launcher")

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }

        try {
            context.startActivity(launchIntent)
        } catch (e: Exception) {
            Log.e(TAG, "Could not start MainActivity from boot receiver: ${e.message}")
        }
    }
}
