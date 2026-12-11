package com.webuilt.app.ui.canvas.gestures

import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.positionChange
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Pure guardrail helpers testable from JVM unit tests.
 */
object StylusAndPalmGuardrails {

    private val SUPPRESSED_STYLUS_KEYCODES = setOf(
        KeyEvent.KEYCODE_STYLUS_BUTTON_PRIMARY,
        KeyEvent.KEYCODE_STYLUS_BUTTON_SECONDARY,
        KeyEvent.KEYCODE_STYLUS_BUTTON_TERTIARY,
        KeyEvent.KEYCODE_STYLUS_BUTTON_TAIL
    )

    fun isSuppressedStylusKeyCode(keyCode: Int): Boolean {
        return keyCode in SUPPRESSED_STYLUS_KEYCODES
    }

    fun stripStylusButtonMask(buttonState: Int): Int {
        return buttonState and
            (MotionEvent.BUTTON_STYLUS_PRIMARY or MotionEvent.BUTTON_STYLUS_SECONDARY).inv()
    }

    /**
     * Palm disambiguation helper:
     * Never rejects the active anchor finger (essential for hybrid Touch + Stylus co-op).
     * When a stylus is active, discards non-anchor Touch events with resting-palm signatures
     * (large historical bursts or large scroll deltas).
     */
    fun isLikelyPalmTouch(
        hasActiveStylus: Boolean,
        pointerIdValue: Long,
        anchorPointerIdValue: Long,
        isTouchPointer: Boolean,
        historicalSize: Int,
        scrollDeltaX: Float
    ): Boolean {
        if (!hasActiveStylus || !isTouchPointer) return false
        if (pointerIdValue == anchorPointerIdValue) return false
        return scrollDeltaX > 50f || historicalSize > 10
    }
}

/**
 * Low-level dual-pointer & hybrid Touch + Redmi Smart Pen gesture detector.
 *
 * - Single tap (<250ms lift with no secondary pointer) triggers [onSingleTap] on occupied or empty cells.
 * - Holding an occupied node for >= 250ms triggers [onAnchorHeld] (via non-blocking timeout)
 *   so stationary finger holds confirm immediately without requiring pointer movement.
 * - While anchored, Person B drags from Node 1 (finger or Redmi Smart Pen) toward any other occupied node.
 * - Proactively auto-latches upon entering a different occupied node's bounds.
 */
suspend fun PointerInputScope.detectCoOpPathGesture(
    isNodeAtOffset: (Offset) -> String?,
    isOccupiedNode: (String) -> Boolean,
    onSingleTap: (String) -> Unit,
    onAnchorHeld: (String) -> Unit,
    onDragPoint: (Offset, Float) -> Unit,
    onPathComplete: (startNodeId: String, endNodeId: String) -> Unit,
    onGestureCancelled: () -> Unit
) {
    while (true) {
        awaitPointerEventScope {
            // Phase 1: Wait for primary pointer down on any grid cell
            val down = awaitFirstDown(requireUnconsumed = false)
            val startNode = isNodeAtOffset(down.position) ?: return@awaitPointerEventScope
            val startIsOccupied = isOccupiedNode(startNode)

            val anchorPointerId = down.id
            val downTime = System.currentTimeMillis()
            var anchorConfirmed = false
            var dragPointerId: PointerId? = null

            // Phase 2 & 3: Disambiguate single-tap vs 250ms hold, then track secondary drag
            while (true) {
                val nowBefore = System.currentTimeMillis()
                val elapsedBefore = nowBefore - downTime

                val event = if (startIsOccupied && !anchorConfirmed) {
                    val remainingMs = (250L - elapsedBefore).coerceAtLeast(1L)
                    val timedEvent = withTimeoutOrNull(remainingMs) {
                        awaitPointerEvent()
                    }
                    if (timedEvent == null) {
                        // 250ms elapsed cleanly while anchor finger stayed still!
                        anchorConfirmed = true
                        onAnchorHeld(startNode)
                        continue
                    }
                    timedEvent
                } else {
                    awaitPointerEvent()
                }

                val now = System.currentTimeMillis()
                val hasStylus = event.changes.any { it.type == PointerType.Stylus }

                val activeChanges = event.changes.filter { change ->
                    !StylusAndPalmGuardrails.isLikelyPalmTouch(
                        hasActiveStylus = hasStylus,
                        pointerIdValue = change.id.value,
                        anchorPointerIdValue = anchorPointerId.value,
                        isTouchPointer = change.type == PointerType.Touch,
                        historicalSize = change.historical.size,
                        scrollDeltaX = change.scrollDelta.x
                    )
                }

                val anchorChange = activeChanges.firstOrNull { it.id == anchorPointerId }
                if (anchorChange == null || !anchorChange.pressed) {
                    if (!anchorConfirmed && (now - downTime) < 250L && dragPointerId == null) {
                        onSingleTap(startNode)
                    } else {
                        onGestureCancelled()
                    }
                    return@awaitPointerEventScope
                }

                if (startIsOccupied && !anchorConfirmed && (now - downTime) >= 250L) {
                    anchorConfirmed = true
                    onAnchorHeld(startNode)
                }

                // Phase 3: Secondary drag pointer tracking (Touch or Redmi Smart Pen)
                if (anchorConfirmed) {
                    if (dragPointerId == null) {
                        val secondary = activeChanges.firstOrNull {
                            it.id != anchorPointerId && it.pressed
                        }
                        if (secondary != null) {
                            dragPointerId = secondary.id
                            val initialPressure = effectivePointerPressure(secondary)
                            onDragPoint(secondary.position, initialPressure)
                        }
                    }

                    dragPointerId?.let { dragId ->
                        val dragChange = activeChanges.firstOrNull { it.id == dragId }
                        if (dragChange != null && dragChange.pressed) {
                            val effectivePressure = effectivePointerPressure(dragChange)
                            if (dragChange.positionChange() != Offset.Zero) {
                                onDragPoint(dragChange.position, effectivePressure)
                                dragChange.consume()
                            }

                            // Proactive auto-latch upon entering a different occupied target node
                            val targetNode = isNodeAtOffset(dragChange.position)
                            if (targetNode != null &&
                                targetNode != startNode &&
                                isOccupiedNode(targetNode)
                            ) {
                                onPathComplete(startNode, targetNode)
                                return@awaitPointerEventScope
                            }
                        } else if (dragChange != null && !dragChange.pressed) {
                            val finalTarget = isNodeAtOffset(dragChange.position)
                            if (finalTarget != null &&
                                finalTarget != startNode &&
                                isOccupiedNode(finalTarget)
                            ) {
                                onPathComplete(startNode, finalTarget)
                            } else {
                                onGestureCancelled()
                            }
                            return@awaitPointerEventScope
                        }
                    }
                }
            }
        }
    }
}

private fun effectivePointerPressure(change: PointerInputChange): Float {
    return if (change.type == PointerType.Stylus) {
        change.pressure.coerceIn(0.1f, 1.0f)
    } else {
        0.5f
    }
}
