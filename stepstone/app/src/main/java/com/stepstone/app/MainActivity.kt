package com.stepstone.app

import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.stepstone.ui.BoardCanvas
import com.stepstone.ui.StepStoneViewModel
import com.stepstone.ui.guardrails.KioskModeUtil
import com.stepstone.ui.guardrails.PalmRejectionTracker
import com.stepstone.ui.guardrails.StylusAndPalmGuardrails

class MainActivity : ComponentActivity() {

    private val app by lazy { application as StepStoneApplication }
    private val palmRejectionTracker = PalmRejectionTracker()

    private val viewModel: StepStoneViewModel by viewModels {
        StepStoneViewModel.factory(
            layoutStorage = app.boardLayoutRepository,
            foleyEngine = app.sensoryFoleyEngine
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        KioskModeUtil.configureImmersiveHyperOsGuardrails(this, window.decorView)

        setContent {
            BoardCanvas(
                viewModel = viewModel,
                palmRejectionTracker = palmRejectionTracker,
                onToggleLockTask = { enableLock ->
                    if (enableLock) {
                        val started = KioskModeUtil.startLockTaskMode(this)
                        viewModel.updateLockTaskActive(started)
                    } else {
                        KioskModeUtil.stopLockTaskMode(this)
                        viewModel.updateLockTaskActive(false)
                    }
                }
            )
        }

        // Engage Android Screen Pinning / Lock Task Mode on session start
        if (savedInstanceState == null) {
            val started = KioskModeUtil.startLockTaskMode(this)
            viewModel.updateLockTaskActive(started)
        }
    }

    override fun onResume() {
        super.onResume()
        KioskModeUtil.configureImmersiveHyperOsGuardrails(this, window.decorView)
        viewModel.updateLockTaskActive(KioskModeUtil.isInLockTaskMode(this))
        app.sensoryFoleyEngine.resumeAudio()
    }

    override fun onPause() {
        app.sensoryFoleyEngine.pauseAudio()
        super.onPause()
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        palmRejectionTracker.recordMotionEvent(ev)
        // Consume isolated resting-palm contact immediately when raw contact size > 0.35
        if (ev.pointerCount == 1) {
            val tool = ev.getToolType(0)
            val isStylus = tool == MotionEvent.TOOL_TYPE_STYLUS || tool == MotionEvent.TOOL_TYPE_ERASER
            if (StylusAndPalmGuardrails.isPalmContactSize(ev.getSize(0), isStylus)) {
                return true
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    /**
     * Suppresses all Redmi Smart Pen barrel button key events so tight/agitated grips
     * never trigger OS shortcuts or game side effects.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (StylusAndPalmGuardrails.isSuppressedStylusKeyCode(event.keyCode)) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (StylusAndPalmGuardrails.isSuppressedStylusKeyCode(keyCode)) {
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (StylusAndPalmGuardrails.isSuppressedStylusKeyCode(keyCode)) {
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_BUTTON_PRESS ||
            ev.actionMasked == MotionEvent.ACTION_BUTTON_RELEASE
        ) {
            val isStylusEvent = (0 until ev.pointerCount).any { idx ->
                ev.getToolType(idx) == MotionEvent.TOOL_TYPE_STYLUS
            }
            if (isStylusEvent) {
                return true
            }
        }
        return super.dispatchGenericMotionEvent(ev)
    }
}
