package com.webuilt.app.util

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlin.math.roundToInt

/**
 * Encapsulates Android Screen Pinning / Lock Task Mode and Xiaomi HyperOS 2.0
 * edge-gesture exclusion guardrails for bedbound delirium safety.
 */
object KioskModeUtil {

    fun isInLockTaskMode(activity: Activity): Boolean {
        val am = activity.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
        return am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
    }

    fun startLockTaskMode(activity: Activity) {
        val am = activity.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
        if (am.lockTaskModeState == ActivityManager.LOCK_TASK_MODE_NONE) {
            try {
                activity.startLockTask()
            } catch (_: IllegalArgumentException) {
                // Handled gracefully if device policy restrictions are absent
            } catch (_: SecurityException) {
            }
        }
    }

    fun stopLockTaskMode(activity: Activity) {
        try {
            activity.stopLockTask()
        } catch (_: IllegalStateException) {
            // Task not currently locked
        }
    }

    /**
     * Hides system navigation/status bars with transient swipe behavior and registers
     * Android 10+ systemGestureExclusionRects along left/right edges over the bottom-75%
     * interactive zone (respecting Android's 200dp vertical gesture-exclusion budget per edge).
     */
    fun configureImmersiveHyperOsGuardrails(activity: Activity, rootView: View) {
        WindowCompat.setDecorFitsSystemWindows(activity.window, false)
        val controller = WindowInsetsControllerCompat(activity.window, rootView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            rootView.addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
                if (view.width <= 0 || view.height <= 0) return@addOnLayoutChangeListener
                val density = view.resources.displayMetrics.density
                val edgeStripPx = (40f * density).roundToInt().coerceAtMost(view.width / 8)
                val maxAllowedBandPx = (200f * density).roundToInt()
                val bottomZoneTop = (view.height * 0.25f).roundToInt()
                val exclusionTop = (view.height - maxAllowedBandPx).coerceAtLeast(bottomZoneTop)
                val exclusionBottom = view.height

                val exclusionRects = listOf(
                    Rect(0, exclusionTop, edgeStripPx, exclusionBottom),
                    Rect(view.width - edgeStripPx, exclusionTop, view.width, exclusionBottom)
                )
                ViewCompat.setSystemGestureExclusionRects(view, exclusionRects)
            }
        }
    }
}
