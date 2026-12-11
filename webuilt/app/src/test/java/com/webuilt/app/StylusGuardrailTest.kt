package com.webuilt.app

import android.view.KeyEvent
import android.view.MotionEvent
import com.webuilt.app.ui.canvas.gestures.StylusAndPalmGuardrails
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StylusGuardrailTest {

    @Test
    fun suppressesAllFourStylusBarrelKeyCodes() {
        assertTrue(StylusAndPalmGuardrails.isSuppressedStylusKeyCode(KeyEvent.KEYCODE_STYLUS_BUTTON_PRIMARY))
        assertTrue(StylusAndPalmGuardrails.isSuppressedStylusKeyCode(KeyEvent.KEYCODE_STYLUS_BUTTON_SECONDARY))
        assertTrue(StylusAndPalmGuardrails.isSuppressedStylusKeyCode(KeyEvent.KEYCODE_STYLUS_BUTTON_TERTIARY))
        assertTrue(StylusAndPalmGuardrails.isSuppressedStylusKeyCode(KeyEvent.KEYCODE_STYLUS_BUTTON_TAIL))
        assertFalse(StylusAndPalmGuardrails.isSuppressedStylusKeyCode(KeyEvent.KEYCODE_BACK))
    }

    @Test
    fun stripsStylusButtonBitmasksFromMotionEvents() {
        val combined = MotionEvent.BUTTON_PRIMARY or
            MotionEvent.BUTTON_STYLUS_PRIMARY or
            MotionEvent.BUTTON_STYLUS_SECONDARY
        val stripped = StylusAndPalmGuardrails.stripStylusButtonMask(combined)
        assertEquals(MotionEvent.BUTTON_PRIMARY, stripped)
    }

    @Test
    fun palmRejectionPreservesAnchorFingerDuringHybridStylusCoOp() {
        // Even if resting-palm metrics were flagged, the active anchor finger must NEVER be rejected
        assertFalse(
            StylusAndPalmGuardrails.isLikelyPalmTouch(
                hasActiveStylus = true,
                pointerIdValue = 1L,
                anchorPointerIdValue = 1L,
                isTouchPointer = true,
                historicalSize = 20,
                scrollDeltaX = 120f
            )
        )

        // A third non-anchor touch with palm signature while stylus is active IS rejected
        assertTrue(
            StylusAndPalmGuardrails.isLikelyPalmTouch(
                hasActiveStylus = true,
                pointerIdValue = 3L,
                anchorPointerIdValue = 1L,
                isTouchPointer = true,
                historicalSize = 15,
                scrollDeltaX = 0f
            )
        )
    }
}
