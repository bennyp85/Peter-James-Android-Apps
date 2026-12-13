package com.stepstone.ui.guardrails

import android.view.KeyEvent
import android.view.MotionEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StylusAndPalmGuardrailsTest {

    @Test
    fun allFourStylusBarrelKeyCodesAreSuppressed() {
        assertTrue(StylusAndPalmGuardrails.isSuppressedStylusKeyCode(KeyEvent.KEYCODE_STYLUS_BUTTON_PRIMARY))
        assertTrue(StylusAndPalmGuardrails.isSuppressedStylusKeyCode(KeyEvent.KEYCODE_STYLUS_BUTTON_SECONDARY))
        assertTrue(StylusAndPalmGuardrails.isSuppressedStylusKeyCode(KeyEvent.KEYCODE_STYLUS_BUTTON_TERTIARY))
        assertTrue(StylusAndPalmGuardrails.isSuppressedStylusKeyCode(KeyEvent.KEYCODE_STYLUS_BUTTON_TAIL))
        assertFalse(StylusAndPalmGuardrails.isSuppressedStylusKeyCode(KeyEvent.KEYCODE_VOLUME_UP))
    }

    @Test
    fun stylusButtonMasksAreStrippedCleanly() {
        val raw = MotionEvent.BUTTON_STYLUS_PRIMARY or MotionEvent.BUTTON_STYLUS_SECONDARY or MotionEvent.BUTTON_PRIMARY
        val stripped = StylusAndPalmGuardrails.stripStylusButtonMask(raw)
        assertEquals(MotionEvent.BUTTON_PRIMARY, stripped)
    }

    @Test
    fun palmContactThresholdRejectsOversizedTouchOnly() {
        assertFalse(StylusAndPalmGuardrails.isPalmContactSize(0.35f, isStylus = false))
        assertTrue(StylusAndPalmGuardrails.isPalmContactSize(0.36f, isStylus = false))
        assertFalse(StylusAndPalmGuardrails.isPalmContactSize(0.80f, isStylus = true))
    }

    @Test
    fun stylusReceivesWidened48DpHoldSlipRadius() {
        assertEquals(32f, StylusAndPalmGuardrails.holdSlipRadiusDp(isStylus = false), 1e-4f)
        assertEquals(48f, StylusAndPalmGuardrails.holdSlipRadiusDp(isStylus = true), 1e-4f)
    }
}
