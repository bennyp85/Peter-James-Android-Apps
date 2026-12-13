package com.stepstone.ui.guardrails

import android.view.KeyEvent
import android.view.MotionEvent
import com.stepstone.core.physics.VelocityDampingEngine
import kotlin.math.hypot

/**
 * Pure guardrail helpers for Redmi Smart Pen barrel-button suppression,
 * palm-contact rejection (raw size > 0.35), and tremor-forgiving stylus hold tolerances.
 */
object StylusAndPalmGuardrails {

    private val SUPPRESSED_STYLUS_KEYCODES = setOf(
        KeyEvent.KEYCODE_STYLUS_BUTTON_PRIMARY,
        KeyEvent.KEYCODE_STYLUS_BUTTON_SECONDARY,
        KeyEvent.KEYCODE_STYLUS_BUTTON_TERTIARY,
        KeyEvent.KEYCODE_STYLUS_BUTTON_TAIL
    )

    fun isSuppressedStylusKeyCode(keyCode: Int): Boolean = keyCode in SUPPRESSED_STYLUS_KEYCODES

    fun stripStylusButtonMask(buttonState: Int): Int {
        return buttonState and
            (MotionEvent.BUTTON_STYLUS_PRIMARY or MotionEvent.BUTTON_STYLUS_SECONDARY).inv()
    }

    fun isPalmContactSize(rawSize: Float, isStylus: Boolean): Boolean {
        if (isStylus) return false
        return rawSize > VelocityDampingEngine.PALM_RAW_SIZE_THRESHOLD
    }

    fun holdSlipRadiusDp(isStylus: Boolean): Float {
        return if (isStylus) {
            VelocityDampingEngine.STYLUS_HOLD_SLIP_DP
        } else {
            VelocityDampingEngine.TOUCH_HOLD_SLIP_DP
        }
    }
}

/**
 * Tracks raw Android MotionEvent contact sizes from MainActivity.dispatchTouchEvent
 * so Compose pointer scopes can discard oversized palm touches (> 0.35) by screen coordinate
 * without conflating MotionEvent pointer IDs with Compose PointerId values.
 */
class PalmRejectionTracker {

    data class TouchSample(
        val rawX: Float,
        val rawY: Float,
        val rawSize: Float,
        val isStylus: Boolean
    )

    @Volatile
    private var latestSamples: List<TouchSample> = emptyList()

    fun recordMotionEvent(ev: MotionEvent) {
        if (ev.actionMasked == MotionEvent.ACTION_UP ||
            ev.actionMasked == MotionEvent.ACTION_CANCEL
        ) {
            latestSamples = emptyList()
            return
        }
        val list = ArrayList<TouchSample>(ev.pointerCount)
        for (i in 0 until ev.pointerCount) {
            if (ev.actionMasked == MotionEvent.ACTION_POINTER_UP && i == ev.actionIndex) continue
            val isStylus = ev.getToolType(i) == MotionEvent.TOOL_TYPE_STYLUS ||
                ev.getToolType(i) == MotionEvent.TOOL_TYPE_ERASER
            list.add(
                TouchSample(
                    rawX = ev.getX(i),
                    rawY = ev.getY(i),
                    rawSize = ev.getSize(i),
                    isStylus = isStylus
                )
            )
        }
        latestSamples = list
    }

    fun isPalmPointerNear(localX: Float, localY: Float, isStylus: Boolean): Boolean {
        if (isStylus) return false
        val samples = latestSamples
        if (samples.isEmpty()) return false
        var bestDist = Float.MAX_VALUE
        var bestSample: TouchSample? = null
        for (sample in samples) {
            if (sample.isStylus) continue
            val d = hypot((sample.rawX - localX).toDouble(), (sample.rawY - localY).toDouble()).toFloat()
            if (d < bestDist) {
                bestDist = d
                bestSample = sample
            }
        }
        if (bestSample == null || bestDist > 120f) return false
        return StylusAndPalmGuardrails.isPalmContactSize(bestSample.rawSize, isStylus = false)
    }
}
