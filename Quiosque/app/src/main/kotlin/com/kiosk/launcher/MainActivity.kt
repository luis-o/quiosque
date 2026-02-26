package com.kiosk.launcher

import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import com.kiosk.launcher.databinding.ActivityMainBinding

/**
 * The single screen of the Quiosque kiosk launcher.
 *
 * Kiosk loop:
 *   onResume → launchTargetApp() (runs every time focus returns to this activity)
 *   onWindowFocusChanged(true) → re-applies immersive mode
 *
 * The target app package is defined once in app/build.gradle as a
 * buildConfigField. No Kotlin source files need editing to change targets.
 */
class MainActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "KioskLauncher"

        /** Package injected at build time from app/build.gradle buildConfigField. */
        val TARGET_PACKAGE: String = BuildConfig.TARGET_PACKAGE

        /** Retry delay when the target app is not yet installed (e.g. MDM push in progress). */
        private const val RETRY_DELAY_MS = 1_500L
    }

    private lateinit var binding: ActivityMainBinding
    private val handler = Handler(Looper.getMainLooper())

    // -------------------------------------------------------------------------
    // Lifecycle
    // -------------------------------------------------------------------------

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        applyKioskWindowFlags()

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Swallow back gestures on API 33+ (the deprecated onBackPressed handles <33)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // Intentionally empty — back is blocked in kiosk mode
            }
        })

        binding.btnLaunchApp.setOnClickListener {
            launchTargetApp()
        }

        attemptLockTaskMode()
    }

    override fun onResume() {
        super.onResume()
        applyImmersiveMode()
        launchTargetApp()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyImmersiveMode()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
    }

    // -------------------------------------------------------------------------
    // Key interception
    // -------------------------------------------------------------------------

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP,
            KeyEvent.KEYCODE_VOLUME_DOWN,
            KeyEvent.KEYCODE_VOLUME_MUTE,
            KeyEvent.KEYCODE_HOME,
            KeyEvent.KEYCODE_APP_SWITCH -> true   // swallow; do nothing
            else -> super.onKeyDown(keyCode, event)
        }
    }

    // -------------------------------------------------------------------------
    // Window flags & immersive mode
    // -------------------------------------------------------------------------

    private fun applyKioskWindowFlags() {
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
            WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
            WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
        )
    }

    @SuppressLint("InlinedApi")
    private fun applyImmersiveMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.let { controller ->
                controller.hide(
                    WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars()
                )
                controller.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_FULLSCREEN
            )
        }
    }

    // -------------------------------------------------------------------------
    // Lock task mode (Device Owner path — strongest kiosk lock)
    // -------------------------------------------------------------------------

    private fun attemptLockTaskMode() {
        try {
            startLockTask()
            Log.i(TAG, "Lock task mode started — Home/Recents fully suppressed.")
        } catch (e: SecurityException) {
            // Expected on non-Device-Owner devices.
            // Key interception + HOME launcher registration are the fallback.
            Log.w(TAG, "Not a Device Owner; lock task mode unavailable: ${e.message}")
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error starting lock task: ${e.message}")
        }
    }

    // -------------------------------------------------------------------------
    // Target app launch
    // -------------------------------------------------------------------------

    private fun launchTargetApp() {
        val launchIntent = packageManager.getLaunchIntentForPackage(TARGET_PACKAGE)

        if (launchIntent == null) {
            handleTargetNotInstalled()
            return
        }

        Log.d(TAG, "Launching $TARGET_PACKAGE")

        launchIntent.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }

        // Zero-duration animation eliminates the brief launcher flash on app switch
        val options = ActivityOptions.makeCustomAnimation(this, 0, 0)

        try {
            startActivity(launchIntent, options.toBundle())
            binding.tvStatus.text = getString(R.string.status_running)
            binding.btnLaunchApp.text = getString(R.string.btn_relaunch)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch $TARGET_PACKAGE: ${e.message}")
            handleTargetNotInstalled()
        }
    }

    private fun handleTargetNotInstalled() {
        binding.tvStatus.text = getString(R.string.status_app_missing, TARGET_PACKAGE)
        binding.btnLaunchApp.text = getString(R.string.btn_launch)
        Log.w(TAG, "$TARGET_PACKAGE not installed. Retrying in ${RETRY_DELAY_MS}ms…")

        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ launchTargetApp() }, RETRY_DELAY_MS)
    }
}
