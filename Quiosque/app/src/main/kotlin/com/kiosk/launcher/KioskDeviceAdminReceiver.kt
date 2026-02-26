package com.kiosk.launcher

import android.app.admin.DeviceAdminReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Device Admin Receiver for Device Owner / lock task mode enrollment.
 *
 * With Device Owner, the OS completely suppresses the Home and Recents
 * hardware buttons during lock task mode — the strongest possible kiosk lock.
 *
 * To enroll as Device Owner (requires no Google accounts on the device):
 *   adb shell dpm set-device-owner com.kiosk.launcher/.KioskDeviceAdminReceiver
 *
 * After enrollment, restart the app. MainActivity.attemptLockTaskMode() will
 * call startLockTask() successfully and the OS will enforce the kiosk at the
 * system level.
 *
 * To remove during development:
 *   adb shell dpm remove-active-admin com.kiosk.launcher/.KioskDeviceAdminReceiver
 */
class KioskDeviceAdminReceiver : DeviceAdminReceiver() {

    companion object {
        private const val TAG = "KioskDeviceAdmin"

        /**
         * Returns the ComponentName used when calling DevicePolicyManager APIs
         * that require an admin component parameter.
         */
        fun getComponentName(context: Context): ComponentName =
            ComponentName(context.applicationContext, KioskDeviceAdminReceiver::class.java)
    }

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        Log.i(TAG, "Device Admin enabled — lock task mode now available")
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
        Log.w(TAG, "Device Admin disabled — kiosk will fall back to key interception only")
    }

    override fun onLockTaskModeEntering(context: Context, intent: Intent, pkg: String) {
        super.onLockTaskModeEntering(context, intent, pkg)
        Log.i(TAG, "Lock task mode entering: $pkg")
    }

    override fun onLockTaskModeExiting(context: Context, intent: Intent) {
        super.onLockTaskModeExiting(context, intent)
        Log.w(TAG, "Lock task mode exiting — device may no longer be locked")
    }
}
