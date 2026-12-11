package com.webuilt.app

import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.webuilt.app.ui.canvas.CanvasScreen
import com.webuilt.app.ui.canvas.CanvasViewModel
import com.webuilt.app.ui.canvas.gestures.StylusAndPalmGuardrails
import com.webuilt.app.ui.theme.WeBuiltTheme
import com.webuilt.app.util.KioskModeUtil

class MainActivity : ComponentActivity() {

    private val app by lazy { application as WeBuiltApplication }

    private val canvasViewModel: CanvasViewModel by viewModels {
        CanvasViewModel.factory(
            repository = app.sessionRepository,
            mediaFileManager = app.mediaFileManager,
            sensoryFoleyEngine = app.sensoryFoleyEngine
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        KioskModeUtil.configureImmersiveHyperOsGuardrails(this, window.decorView)

        setContent {
            val uiState by canvasViewModel.uiState.collectAsStateWithLifecycle()
            WeBuiltTheme(themeMode = uiState.themeMode) {
                CanvasScreen(viewModel = canvasViewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        KioskModeUtil.configureImmersiveHyperOsGuardrails(this, window.decorView)
        app.sensoryFoleyEngine.resumeAudio()
    }

    override fun onPause() {
        app.sensoryFoleyEngine.stopAnchorLoop()
        super.onPause()
    }

    /**
     * Suppresses all Redmi Smart Pen physical barrel button key events across dispatchKeyEvent,
     * onKeyDown, and onKeyUp so accidental squeezes by arthritic/trembling hands are strictly inert.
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

    /**
     * Neutralizes stylus barrel button presses/releases in generic motion events (e.g., hover button clicks).
     */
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
