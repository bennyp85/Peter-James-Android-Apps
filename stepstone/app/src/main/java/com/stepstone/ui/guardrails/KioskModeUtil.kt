package com.stepstone.ui.guardrails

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
 * Configures Android Screen Pinning (startLockTask), immersive sticky bars,
 * and Xiaomi HyperOS 2.0 perimeter gesture-exclusion guardrails.
 */
object KioskModeUtil {

    fun isInLockTaskMode(activity: Activity): Boolean {
        val am = activity.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
        return am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
    }

    fun startLockTaskMode(activity: Activity): Boolean {
        val am = activity.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
        if (am.lockTaskModeState == ActivityManager.LOCK_TASK_MODE_NONE) {
            return try {
                activity.startLockTask()
                true
            } catch (_: IllegalArgumentException) {
                false
            } catch (_: SecurityException) {
                false
            }
        }
        return true
    }

    fun stopLockTaskMode(activity: Activity) {
        try {
            activity.stopLockTask()
        } catch (_: IllegalStateException) {
            // Task is not currently pinned
        }
    }

    /**
     * Suppresses status/navigation bars with BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE and
     * registers Android 10+ systemGestureExclusionRects along left/right perimeter strips
     * (respecting Android's 200dp vertical gesture-exclusion budget per edge).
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
                val centerBandTop = ((view.height - maxAllowedBandPx) / 2f).roundToInt().coerceAtLeast(0)
                val centerBandBottom = (centerBandTop + maxAllowedBandPx).coerceAtMost(view.height)

                val exclusionRects = listOf(
                    Rect(0, centerBandTop, edgeStripPx, centerBandBottom),
                    Rect(view.width - edgeStripPx, centerBandTop, view.width, centerBandBottom)
                )
                ViewCompat.setSystemGestureExclusionRects(view, exclusionRects)
            }
        }
    }
}
