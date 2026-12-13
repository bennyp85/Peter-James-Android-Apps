package com.stepstone.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stepstone.core.graph.ChainWinEvaluator
import com.stepstone.core.graph.DelaunayPlanarGraphGenerator
import com.stepstone.core.model.DustRipple
import com.stepstone.core.model.EdgeSnapRebound
import com.stepstone.core.model.GameState
import com.stepstone.core.model.LandmarkIconType
import com.stepstone.core.model.LandmarkNode
import com.stepstone.core.model.Player
import com.stepstone.core.model.TurnPhase
import com.stepstone.core.physics.EdgeSnapCandidate
import com.stepstone.core.physics.VelocityDampingEngine
import com.stepstone.ui.LandmarkIconRenderer.drawLandmarkIcon
import com.stepstone.ui.guardrails.PalmRejectionTracker
import com.stepstone.ui.guardrails.StylusAndPalmGuardrails
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private val BoardSandBase = Color(0xFFEDE6D8)
private val BoardSandCenter = Color(0xFFF5EFE4)
private val BoardSandVignette = Color(0xFFE0D6C5)
private val StoneNeutralLight = Color(0xFFFDFBF6)
private val StoneNeutralRim = Color(0xFFC8BEAD)
private val StoneInk = Color(0xFF2D2924)
private val GrooveIdle = Color(0xFFCBC1B0)
private val ShadowTint = Color(0xFF241F19)

private enum class ActiveGestureTarget {
    HOLDING_LANDMARK,
    HOLDING_CENTER_CALIBRATION,
    DRAGGING_STONE,
    CALIBRATING_NODE
}

@Composable
fun BoardCanvas(
    viewModel: StepStoneViewModel,
    palmRejectionTracker: PalmRejectionTracker,
    onToggleLockTask: (Boolean) -> Unit
) {
    val gameState by viewModel.gameState.collectAsStateWithLifecycle()
    val dustRipples by viewModel.dustRipples.collectAsStateWithLifecycle()
    val edgeRebounds by viewModel.edgeRebounds.collectAsStateWithLifecycle()

    val latestState by rememberUpdatedState(gameState)
    val density = LocalDensity.current

    var frameTimeNanos by remember { mutableLongStateOf(System.nanoTime()) }
    var activeTarget by remember { mutableStateOf<ActiveGestureTarget?>(null) }
    var activeHoldNodeId by remember { mutableStateOf<String?>(null) }
    var activeHoldProgress by remember { mutableStateOf(0f) }
    var activeCalibrationHold by remember { mutableStateOf(0f) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(BoardSandBase)
    ) {
        val boardWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val boardHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val boardWidthDp = maxWidth.value.coerceAtLeast(1f)
        val boardHeightDp = maxHeight.value.coerceAtLeast(1f)
        val pxPerDp = density.density.coerceAtLeast(1f)

        // Minimum 35mm (~140dp) touch target diameter -> 70dp radius
        val nodeRadiusDp = 70f
        val nodeRadiusPx = nodeRadiusDp * pxPerDp
        val centerEmblemRadiusPx = 42f * pxPerDp
        val trayZoneHeightPx = 96f * pxPerDp
        val trayZoneHalfWidthPx = 128f * pxPerDp

        // Frame-locked 120Hz/60Hz withFrameNanos pipeline driving physics & hold timers
        LaunchedEffect(boardWidthDp, boardHeightDp) {
            var lastNanos = 0L
            while (true) {
                withFrameNanos { nowNanos ->
                    if (lastNanos == 0L) {
                        lastNanos = nowNanos
                    }
                    val dtSeconds = ((nowNanos - lastNanos) / 1_000_000_000.0).toFloat()
                        .coerceIn(0f, VelocityDampingEngine.MAX_FRAME_DT_SECONDS)
                    lastNanos = nowNanos
                    frameTimeNanos = nowNanos

                    val state = latestState
                    when (activeTarget) {
                        ActiveGestureTarget.HOLDING_LANDMARK -> {
                            val nodeId = activeHoldNodeId
                            if (nodeId != null && state.turnPhase == TurnPhase.HOLDING_NODE) {
                                activeHoldProgress = VelocityDampingEngine.advanceHoldProgress(
                                    activeHoldProgress,
                                    dtSeconds,
                                    VelocityDampingEngine.HOLD_DURATION_SECONDS
                                )
                                viewModel.updateNodeHoldProgress(nodeId, activeHoldProgress)
                                if (activeHoldProgress >= 1.0f) {
                                    activeTarget = null
                                    activeHoldNodeId = null
                                    activeHoldProgress = 0f
                                }
                            }
                        }
                        ActiveGestureTarget.HOLDING_CENTER_CALIBRATION -> {
                            if (!state.isCalibrating) {
                                activeCalibrationHold = VelocityDampingEngine.advanceHoldProgress(
                                    activeCalibrationHold,
                                    dtSeconds,
                                    VelocityDampingEngine.CALIBRATION_HOLD_SECONDS
                                )
                                viewModel.updateCalibrationHold(activeCalibrationHold)
                                if (activeCalibrationHold >= 1.0f) {
                                    activeTarget = null
                                    activeCalibrationHold = 0f
                                }
                            }
                        }
                        ActiveGestureTarget.DRAGGING_STONE -> {
                            if (state.turnPhase == TurnPhase.DRAGGING_STONE_BAR) {
                                viewModel.stepStonePhysics(dtSeconds, boardWidthDp, boardHeightDp)
                            }
                        }
                        ActiveGestureTarget.CALIBRATING_NODE, null -> Unit
                    }

                    viewModel.tickHoldDecay(dtSeconds)
                    viewModel.pruneVisualEffects(nowNanos)
                }
            }
        }

        val nodesById = remember(gameState.nodes) { gameState.nodes.associateBy { it.id } }
        val eligibleEdgeIds = remember(gameState.currentTurn, gameState.nodes, gameState.edges) {
            ChainWinEvaluator.eligibleEdgesForPlayer(
                player = gameState.currentTurn,
                nodes = gameState.nodes,
                edges = gameState.edges
            )
        }
        val activeSnapCandidate: EdgeSnapCandidate? = remember(
            gameState.draggingStone,
            gameState.nodes,
            gameState.edges,
            eligibleEdgeIds,
            boardWidthDp,
            boardHeightDp
        ) {
            val drag = gameState.draggingStone ?: return@remember null
            VelocityDampingEngine.findClosestSnapEdge(
                stoneNormX = drag.currentNormX,
                stoneNormY = drag.currentNormY,
                nodesById = nodesById,
                edges = gameState.edges,
                eligibleEdgeIds = eligibleEdgeIds,
                boardWidthDp = boardWidthDp,
                boardHeightDp = boardHeightDp
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(boardWidthPx, boardHeightPx, pxPerDp) {
                    while (true) {
                        awaitPointerEventScope {
                            // Acquire initial valid non-palm pointer
                            var down: PointerInputChange? = null
                            while (down == null) {
                                val ev = awaitPointerEvent()
                                val hasStylus = ev.changes.any { it.type == PointerType.Stylus }
                                val candidate = ev.changes.firstOrNull { change ->
                                    if (!change.pressed || change.previousPressed) return@firstOrNull false
                                    val isStylus = change.type == PointerType.Stylus
                                    if (hasStylus && !isStylus) return@firstOrNull false
                                    if (palmRejectionTracker.isPalmPointerNear(
                                            change.position.x,
                                            change.position.y,
                                            isStylus
                                        )
                                    ) {
                                        change.consume()
                                        return@firstOrNull false
                                    }
                                    true
                                }
                                if (candidate != null) {
                                    down = candidate
                                }
                            }

                            val capturedId: PointerId = down.id
                            val isStylus = down.type == PointerType.Stylus
                            val slipTolerancePx = StylusAndPalmGuardrails.holdSlipRadiusDp(isStylus) * pxPerDp
                            val downPos = down.position
                            val state = latestState

                            // Strip stylus button mask implicitly by never reading ev.buttons
                            down.consume()

                            // 1) Calibration mode: move or select nodes directly
                            if (state.isCalibrating) {
                                val hitNode = findHitNode(downPos, state.nodes, boardWidthPx, boardHeightPx, nodeRadiusPx)
                                if (hitNode != null) {
                                    activeTarget = ActiveGestureTarget.CALIBRATING_NODE
                                    viewModel.selectCalibrationNode(hitNode.id)
                                    trackCalibrationNodeDrag(
                                        capturedId = capturedId,
                                        nodeId = hitNode.id,
                                        boardWidthPx = boardWidthPx,
                                        boardHeightPx = boardHeightPx,
                                        viewModel = viewModel
                                    )
                                    activeTarget = null
                                }
                                return@awaitPointerEventScope
                            }

                            // 2) Win / Draw state: tapping center emblem resets round; 3s hold enters calibration
                            if (state.turnPhase == TurnPhase.RESOLVED_WIN || state.turnPhase == TurnPhase.RESOLVED_DRAW) {
                                val centerDist = hypot(
                                    (downPos.x - boardWidthPx * 0.5f).toDouble(),
                                    (downPos.y - boardHeightPx * 0.5f).toDouble()
                                ).toFloat()
                                if (centerDist <= centerEmblemRadiusPx * 1.6f) {
                                    activeTarget = ActiveGestureTarget.HOLDING_CENTER_CALIBRATION
                                    activeCalibrationHold = 0f
                                    var movedOutside = false
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val change = ev.changes.firstOrNull { it.id == capturedId } ?: break
                                        change.consume()
                                        if (!change.pressed) {
                                            if (!movedOutside && activeCalibrationHold < 0.35f) {
                                                viewModel.resetRound()
                                            }
                                            break
                                        }
                                        val dist = hypot(
                                            (change.position.x - downPos.x).toDouble(),
                                            (change.position.y - downPos.y).toDouble()
                                        ).toFloat()
                                        if (dist > slipTolerancePx) {
                                            movedOutside = true
                                            break
                                        }
                                        if (latestState.isCalibrating) break
                                    }
                                    activeTarget = null
                                    activeCalibrationHold = 0f
                                    viewModel.cancelCalibrationHold()
                                }
                                return@awaitPointerEventScope
                            }

                            // 3) Check central neutral emblem (3.0s Volunteer Calibration Hold)
                            val distToCenter = hypot(
                                (downPos.x - boardWidthPx * 0.5f).toDouble(),
                                (downPos.y - boardHeightPx * 0.5f).toDouble()
                            ).toFloat()
                            if (distToCenter <= centerEmblemRadiusPx * 1.45f) {
                                activeTarget = ActiveGestureTarget.HOLDING_CENTER_CALIBRATION
                                activeCalibrationHold = 0f
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val change = ev.changes.firstOrNull { it.id == capturedId } ?: break
                                    change.consume()
                                    if (!change.pressed) break
                                    val slip = hypot(
                                        (change.position.x - downPos.x).toDouble(),
                                        (change.position.y - downPos.y).toDouble()
                                    ).toFloat()
                                    if (slip > slipTolerancePx || latestState.isCalibrating) break
                                }
                                activeTarget = null
                                activeCalibrationHold = 0f
                                viewModel.cancelCalibrationHold()
                                return@awaitPointerEventScope
                            }

                            // 4) Check active player's edge tray (Flow C: Visuo-Acoustic Stone Bar Drag)
                            val inActiveTray = isPointInPlayerTray(
                                pos = downPos,
                                player = state.currentTurn,
                                widthPx = boardWidthPx,
                                heightPx = boardHeightPx,
                                trayHeightPx = trayZoneHeightPx,
                                trayHalfWidthPx = trayZoneHalfWidthPx
                            )
                            if (inActiveTray) {
                                activeTarget = ActiveGestureTarget.DRAGGING_STONE
                                viewModel.beginStoneDrag(
                                    startNormX = downPos.x / boardWidthPx,
                                    startNormY = downPos.y / boardHeightPx
                                )
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val change = ev.changes.firstOrNull { it.id == capturedId } ?: break
                                    change.consume()
                                    if (!change.pressed) {
                                        viewModel.releaseStoneDrag(boardWidthDp, boardHeightDp)
                                        break
                                    }
                                    viewModel.updateStoneDragTarget(
                                        targetNormX = change.position.x / boardWidthPx,
                                        targetNormY = change.position.y / boardHeightPx
                                    )
                                }
                                activeTarget = null
                                return@awaitPointerEventScope
                            }

                            // 5) Check unclaimed LandmarkNode (Flow B: 2.0s Sustained Gaze Hold)
                            val hitNode = findHitNode(downPos, state.nodes, boardWidthPx, boardHeightPx, nodeRadiusPx)
                            if (hitNode != null && hitNode.owner == null) {
                                activeHoldNodeId = hitNode.id
                                activeHoldProgress = hitNode.holdProgress.coerceAtLeast(0.01f)
                                activeTarget = ActiveGestureTarget.HOLDING_LANDMARK
                                viewModel.beginNodeHold(hitNode.id)

                                while (true) {
                                    val ev = awaitPointerEvent()
                                    // Pointer capture lock: ignore secondary multi-touch flutter
                                    val change = ev.changes.firstOrNull { it.id == capturedId } ?: break
                                    change.consume()
                                    if (!change.pressed) {
                                        if (latestState.turnPhase == TurnPhase.HOLDING_NODE) {
                                            viewModel.cancelNodeHold()
                                        }
                                        break
                                    }
                                    val slipDist = hypot(
                                        (change.position.x - downPos.x).toDouble(),
                                        (change.position.y - downPos.y).toDouble()
                                    ).toFloat()
                                    if (slipDist > slipTolerancePx) {
                                        if (latestState.turnPhase == TurnPhase.HOLDING_NODE) {
                                            viewModel.cancelNodeHold()
                                        }
                                        break
                                    }
                                    if (latestState.turnPhase != TurnPhase.HOLDING_NODE) {
                                        break
                                    }
                                }
                                activeTarget = null
                                activeHoldNodeId = null
                                activeHoldProgress = 0f
                            }
                        }
                    }
                }
        ) {
            val now = frameTimeNanos
            val w = size.width
            val h = size.height

            // 1. Tactile warm sand-linen tabletop surface (radial symmetry)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(BoardSandCenter, BoardSandBase, BoardSandVignette),
                    center = Offset(w * 0.5f, h * 0.5f),
                    radius = maxOf(w, h) * 0.72f
                )
            )

            // Subtle symmetrical tabletop horizon hairline
            drawLine(
                color = StoneNeutralRim.copy(alpha = 0.28f),
                start = Offset(w * 0.08f, h * 0.5f),
                end = Offset(w * 0.92f, h * 0.5f),
                strokeWidth = 1.5f * pxPerDp
            )

            // 2. Symmetrical Stone-Bar Trays (Top: Volunteer Teal | Bottom: Patient Amber)
            drawStoneTrays(
                state = gameState,
                nowNanos = now,
                pxPerDp = pxPerDp,
                trayHeightPx = trayZoneHeightPx,
                trayHalfWidthPx = trayZoneHalfWidthPx
            )

            // 3. Planar Path Edges (Grooves, Claimed Stone Bars, Snap Highlights, Win Luminance)
            drawPathEdges(
                state = gameState,
                nodesById = nodesById,
                eligibleEdgeIds = eligibleEdgeIds,
                snapCandidate = activeSnapCandidate,
                edgeRebounds = edgeRebounds,
                nowNanos = now,
                pxPerDp = pxPerDp
            )

            // 4. Dust Ripple Rings
            drawDustRipples(
                ripples = dustRipples,
                nowNanos = now,
                pxPerDp = pxPerDp
            )

            // 5. Landmark Nodes (Minimum 140dp diameter touch targets, non-text symmetrical icons)
            drawLandmarkNodes(
                state = gameState,
                nodeRadiusPx = nodeRadiusPx,
                nowNanos = now,
                pxPerDp = pxPerDp
            )

            // 6. Central Emblem (3.0s Calibration Ring / Non-text Victory / Stalemate Reset)
            drawCentralEmblem(
                state = gameState,
                centerRadiusPx = centerEmblemRadiusPx,
                nowNanos = now,
                pxPerDp = pxPerDp
            )

            // 7. Dragged Heavy Stone Bar (0.96x depression, tightened shadow, magnetic rotation)
            val dragging = gameState.draggingStone
            if (dragging != null) {
                drawDraggedStoneBar(
                    dragging = dragging,
                    snapCandidate = activeSnapCandidate,
                    pxPerDp = pxPerDp
                )
            }
        }

        // Calibration Mode Controls (Docked along Volunteer/Top edge; zero text during active play)
        if (gameState.isCalibrating) {
            CalibrationToolbar(
                gameState = gameState,
                onSelectIcon = { icon ->
                    val selectedId = gameState.selectedCalibrationNodeId
                    if (selectedId != null) {
                        viewModel.cycleCalibrationNodeIcon(selectedId, icon)
                    }
                },
                onAddIcon = { icon -> viewModel.addCalibrationLandmark(icon) },
                onRemoveSelected = {
                    val selectedId = gameState.selectedCalibrationNodeId
                    if (selectedId != null) {
                        viewModel.removeCalibrationNode(selectedId)
                    }
                },
                onResetDefault = { viewModel.resetCalibrationToDefault() },
                onToggleLockTask = { onToggleLockTask(!gameState.isLockTaskActive) },
                onLockBoard = { viewModel.lockCalibrationAndStartPlay() },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp, start = 20.dp, end = 20.dp)
            )
        }
    }
}

@Composable
private fun CalibrationToolbar(
    gameState: GameState,
    onSelectIcon: (LandmarkIconType) -> Unit,
    onAddIcon: (LandmarkIconType) -> Unit,
    onRemoveSelected: () -> Unit,
    onResetDefault: () -> Unit,
    onToggleLockTask: () -> Unit,
    onLockBoard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedNode = gameState.nodes.firstOrNull { it.id == gameState.selectedCalibrationNodeId }
    val canAdd = gameState.nodes.size < DelaunayPlanarGraphGenerator.MAX_LANDMARKS
    val canRemove = gameState.nodes.size > DelaunayPlanarGraphGenerator.MIN_LANDMARKS

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFFFDFBF6).copy(alpha = 0.96f),
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Calibration (${gameState.nodes.size}/7)",
                    fontSize = 14.sp,
                    color = StoneInk
                )

                LandmarkIconType.entries.forEach { iconType ->
                    val isSelected = selectedNode?.iconType == iconType
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) Color(Player.VOLUNTEER.colorHex).copy(alpha = 0.22f)
                                else Color(0xFFEAE2D4)
                            )
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) Color(Player.VOLUNTEER.colorHex) else StoneNeutralRim,
                                shape = CircleShape
                            )
                            .clickable {
                                if (selectedNode != null) {
                                    onSelectIcon(iconType)
                                } else if (canAdd) {
                                    onAddIcon(iconType)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(26.dp)) {
                            drawLandmarkIcon(
                                type = iconType,
                                center = Offset(size.width * 0.5f, size.height * 0.5f),
                                radiusPx = size.minDimension * 0.5f,
                                tint = StoneInk
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val nextIcon = LandmarkIconType.entries.firstOrNull { type ->
                            gameState.nodes.none { it.iconType == type }
                        } ?: LandmarkIconType.CLOCK
                        onAddIcon(nextIcon)
                    },
                    enabled = canAdd
                ) {
                    Text("+ Node", fontSize = 13.sp)
                }

                OutlinedButton(
                    onClick = onRemoveSelected,
                    enabled = canRemove && selectedNode != null
                ) {
                    Text("- Remove", fontSize = 13.sp)
                }

                OutlinedButton(onClick = onResetDefault) {
                    Text("Reset", fontSize = 13.sp)
                }

                OutlinedButton(onClick = onToggleLockTask) {
                    Text(if (gameState.isLockTaskActive) "Unpin" else "Pin App", fontSize = 13.sp)
                }

                Button(
                    onClick = onLockBoard,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(Player.VOLUNTEER.colorHex),
                        contentColor = Color.White
                    )
                ) {
                    Text("Lock Board", fontSize = 14.sp)
                }
            }
        }
    }
}

private suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.trackCalibrationNodeDrag(
    capturedId: PointerId,
    nodeId: String,
    boardWidthPx: Float,
    boardHeightPx: Float,
    viewModel: StepStoneViewModel
) {
    while (true) {
        val ev = awaitPointerEvent()
        val change = ev.changes.firstOrNull { it.id == capturedId } ?: break
        change.consume()
        if (!change.pressed) break
        viewModel.moveCalibrationNode(
            nodeId = nodeId,
            normX = change.position.x / boardWidthPx,
            normY = change.position.y / boardHeightPx
        )
    }
}

private fun findHitNode(
    pos: Offset,
    nodes: List<LandmarkNode>,
    boardWidthPx: Float,
    boardHeightPx: Float,
    nodeRadiusPx: Float
): LandmarkNode? {
    var bestNode: LandmarkNode? = null
    var bestDist = Float.MAX_VALUE
    for (node in nodes) {
        val cx = node.normX * boardWidthPx
        val cy = node.normY * boardHeightPx
        val d = hypot((pos.x - cx).toDouble(), (pos.y - cy).toDouble()).toFloat()
        if (d <= nodeRadiusPx && d < bestDist) {
            bestDist = d
            bestNode = node
        }
    }
    return bestNode
}

private fun isPointInPlayerTray(
    pos: Offset,
    player: Player,
    widthPx: Float,
    heightPx: Float,
    trayHeightPx: Float,
    trayHalfWidthPx: Float
): Boolean {
    val centerX = widthPx * 0.5f
    if (kotlin.math.abs(pos.x - centerX) > trayHalfWidthPx) return false
    return when (player) {
        Player.PATIENT -> pos.y >= heightPx - trayHeightPx
        Player.VOLUNTEER -> pos.y <= trayHeightPx
    }
}

private fun DrawScope.drawStoneTrays(
    state: GameState,
    nowNanos: Long,
    pxPerDp: Float,
    trayHeightPx: Float,
    trayHalfWidthPx: Float
) {
    if (state.isCalibrating) return

    val w = size.width
    val h = size.height
    val pulse = (0.5f + 0.5f * sin((nowNanos / 1_000_000_000.0) * 2.4).toFloat())

    for (player in Player.entries) {
        val isActive = state.currentTurn == player &&
            (state.turnPhase == TurnPhase.IDLE_SIGHTLINE_SELECTION || state.turnPhase == TurnPhase.DRAGGING_STONE_BAR)
        val playerColor = Color(player.colorHex)
        val trayCenterY = if (player == Player.PATIENT) h - trayHeightPx * 0.48f else trayHeightPx * 0.48f
        val barWidth = trayHalfWidthPx * 1.15f
        val barHeight = 28f * pxPerDp

        // Tray recess cradle
        val cradleW = barWidth + 30f * pxPerDp
        val cradleH = barHeight + 22f * pxPerDp
        drawRoundRect(
            color = StoneNeutralRim.copy(alpha = if (isActive) 0.45f else 0.22f),
            topLeft = Offset(w * 0.5f - cradleW * 0.5f, trayCenterY - cradleH * 0.5f),
            size = Size(cradleW, cradleH),
            cornerRadius = CornerRadius(cradleH * 0.5f, cradleH * 0.5f)
        )

        if (isActive && state.turnPhase == TurnPhase.IDLE_SIGHTLINE_SELECTION) {
            drawRoundRect(
                color = playerColor.copy(alpha = 0.25f + 0.35f * pulse),
                topLeft = Offset(w * 0.5f - cradleW * 0.5f - 4f * pxPerDp, trayCenterY - cradleH * 0.5f - 4f * pxPerDp),
                size = Size(cradleW + 8f * pxPerDp, cradleH + 8f * pxPerDp),
                cornerRadius = CornerRadius((cradleH + 8f * pxPerDp) * 0.5f, (cradleH + 8f * pxPerDp) * 0.5f),
                style = Stroke(width = 3f * pxPerDp)
            )
        }

        // Resting stone bar inside tray (dimmed while actively being dragged)
        val stoneAlpha = if (state.draggingStone?.activePlayer == player) 0.24f else if (isActive) 0.96f else 0.52f
        if (isActive && state.draggingStone == null) {
            drawRoundRect(
                color = ShadowTint.copy(alpha = 0.16f),
                topLeft = Offset(w * 0.5f - barWidth * 0.5f, trayCenterY - barHeight * 0.5f + 4f * pxPerDp),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barHeight * 0.5f, barHeight * 0.5f)
            )
        }
        drawRoundRect(
            color = playerColor.copy(alpha = stoneAlpha),
            topLeft = Offset(w * 0.5f - barWidth * 0.5f, trayCenterY - barHeight * 0.5f),
            size = Size(barWidth, barHeight),
            cornerRadius = CornerRadius(barHeight * 0.5f, barHeight * 0.5f)
        )
        drawRoundRect(
            color = Color.White.copy(alpha = stoneAlpha * 0.35f),
            topLeft = Offset(w * 0.5f - barWidth * 0.44f, trayCenterY - barHeight * 0.32f),
            size = Size(barWidth * 0.88f, barHeight * 0.24f),
            cornerRadius = CornerRadius(barHeight * 0.12f, barHeight * 0.12f)
        )
    }
}

private fun DrawScope.drawPathEdges(
    state: GameState,
    nodesById: Map<String, LandmarkNode>,
    eligibleEdgeIds: Set<String>,
    snapCandidate: EdgeSnapCandidate?,
    edgeRebounds: List<EdgeSnapRebound>,
    nowNanos: Long,
    pxPerDp: Float
) {
    val w = size.width
    val h = size.height
    val winPulse = (0.5f + 0.5f * sin((nowNanos / 1_500_000_000.0) * 2.0 * PI).toFloat())

    for (edge in state.edges) {
        val from = nodesById[edge.fromNodeId] ?: continue
        val to = nodesById[edge.toNodeId] ?: continue
        val p1 = Offset(from.normX * w, from.normY * h)
        val p2 = Offset(to.normX * w, to.normY * h)

        val isDragging = state.turnPhase == TurnPhase.DRAGGING_STONE_BAR
        val isEligible = edge.id in eligibleEdgeIds
        val isSnapTarget = snapCandidate?.edge?.id == edge.id
        val isWinningEdge = edge.id in state.winningEdgeIds

        // Rebound scale bounce after snapping
        val rebound = edgeRebounds.firstOrNull { it.edgeId == edge.id }
        val reboundFactor = if (rebound != null) {
            val t = ((nowNanos - rebound.startTimeNanos).toFloat() / rebound.durationNanos).coerceIn(0f, 1f)
            1f + sin(t * PI.toFloat()) * (1f - t) * 0.22f
        } else {
            1f
        }

        // Base carved path groove
        drawLine(
            color = GrooveIdle.copy(alpha = 0.60f),
            start = p1,
            end = p2,
            strokeWidth = 10f * pxPerDp,
            cap = StrokeCap.Round
        )

        if (edge.owner == null) {
            if (isDragging && isEligible) {
                val glowColor = Color(state.currentTurn.colorHex)
                drawLine(
                    color = glowColor.copy(alpha = if (isSnapTarget) 0.55f else 0.24f),
                    start = p1,
                    end = p2,
                    strokeWidth = (if (isSnapTarget) 24f else 14f) * pxPerDp,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = glowColor.copy(alpha = if (isSnapTarget) 0.90f else 0.55f),
                    start = p1,
                    end = p2,
                    strokeWidth = 4f * pxPerDp,
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f * pxPerDp, 10f * pxPerDp))
                )
            } else {
                drawLine(
                    color = StoneNeutralLight.copy(alpha = 0.55f),
                    start = p1,
                    end = p2,
                    strokeWidth = 4f * pxPerDp,
                    cap = StrokeCap.Round
                )
            }
        } else {
            val ownerColor = Color(edge.owner.colorHex)
            if (isWinningEdge) {
                drawLine(
                    color = ownerColor.copy(alpha = 0.25f + 0.45f * winPulse),
                    start = p1,
                    end = p2,
                    strokeWidth = (30f + 10f * winPulse) * pxPerDp,
                    cap = StrokeCap.Round
                )
            }
            // Shadow underneath carved stone bar
            drawLine(
                color = ShadowTint.copy(alpha = 0.18f),
                start = p1 + Offset(0f, 3f * pxPerDp),
                end = p2 + Offset(0f, 3f * pxPerDp),
                strokeWidth = 20f * pxPerDp * reboundFactor,
                cap = StrokeCap.Round
            )
            // Claimed stone bar
            drawLine(
                color = ownerColor,
                start = p1,
                end = p2,
                strokeWidth = 18f * pxPerDp * reboundFactor,
                cap = StrokeCap.Round
            )
            // Inner stone sheen
            drawLine(
                color = Color.White.copy(alpha = 0.28f),
                start = p1,
                end = p2,
                strokeWidth = 5f * pxPerDp * reboundFactor,
                cap = StrokeCap.Round
            )
        }
    }
}

private fun DrawScope.drawDustRipples(
    ripples: List<DustRipple>,
    nowNanos: Long,
    pxPerDp: Float
) {
    val w = size.width
    val h = size.height
    for (ripple in ripples) {
        val t = ((nowNanos - ripple.startTimeNanos).toFloat() / ripple.durationNanos).coerceIn(0f, 1f)
        if (t >= 1f) continue
        val center = Offset(ripple.normX * w, ripple.normY * h)
        val radius = (36f + t * 92f) * pxPerDp
        val alpha = (1f - t) * 0.48f
        drawCircle(
            color = Color(ripple.colorHex).copy(alpha = alpha),
            radius = radius,
            center = center,
            style = Stroke(width = (5f * (1f - t * 0.6f)) * pxPerDp)
        )
    }
}

private fun DrawScope.drawLandmarkNodes(
    state: GameState,
    nodeRadiusPx: Float,
    nowNanos: Long,
    pxPerDp: Float
) {
    val w = size.width
    val h = size.height
    val winPulse = (0.5f + 0.5f * sin((nowNanos / 1_500_000_000.0) * 2.0 * PI).toFloat())
    val activeTurnColor = Color(state.currentTurn.colorHex)

    for (node in state.nodes) {
        val center = Offset(node.normX * w, node.normY * h)
        val hold = node.holdProgress.coerceIn(0f, 1f)
        // Tactile depression into board during hold
        val scale = 1f - 0.05f * hold
        val r = nodeRadiusPx * scale
        val isWinningNode = node.id in state.winningNodeIds
        val isCalibSelected = state.isCalibrating && state.selectedCalibrationNodeId == node.id

        // Drop shadow tightens as stone depresses
        val shadowOffset = (6f - 4f * hold) * pxPerDp
        val shadowAlpha = 0.14f + 0.08f * hold
        drawCircle(
            color = ShadowTint.copy(alpha = shadowAlpha),
            radius = r,
            center = center + Offset(0f, shadowOffset)
        )

        if (isWinningNode) {
            drawCircle(
                color = Color(node.owner?.colorHex ?: state.currentTurn.colorHex)
                    .copy(alpha = 0.25f + 0.40f * winPulse),
                radius = r + (10f + 6f * winPulse) * pxPerDp,
                center = center
            )
        }

        val fillColor = when {
            node.owner != null -> Color(node.owner.colorHex).copy(alpha = 0.18f)
            else -> StoneNeutralLight
        }
        val rimColor = when {
            isCalibSelected -> Color(Player.VOLUNTEER.colorHex)
            node.owner != null -> Color(node.owner.colorHex)
            else -> StoneNeutralRim
        }

        // Solid stone disc body
        drawCircle(
            color = StoneNeutralLight,
            radius = r,
            center = center
        )
        if (node.owner != null) {
            drawCircle(
                color = fillColor,
                radius = r,
                center = center
            )
        }

        // Rim border
        drawCircle(
            color = rimColor,
            radius = r,
            center = center,
            style = Stroke(width = (if (node.owner != null || isCalibSelected) 6f else 3f) * pxPerDp)
        )

        // Clockwise 0°..360° hold progress ring
        if (hold > 0.01f && node.owner == null) {
            val ringRadius = r - 7f * pxPerDp
            drawArc(
                color = activeTurnColor.copy(alpha = 0.22f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(center.x - ringRadius, center.y - ringRadius),
                size = Size(ringRadius * 2f, ringRadius * 2f),
                style = Stroke(width = 8f * pxPerDp, cap = StrokeCap.Round)
            )
            drawArc(
                color = activeTurnColor,
                startAngle = -90f,
                sweepAngle = 360f * hold,
                useCenter = false,
                topLeft = Offset(center.x - ringRadius, center.y - ringRadius),
                size = Size(ringRadius * 2f, ringRadius * 2f),
                style = Stroke(width = 8f * pxPerDp, cap = StrokeCap.Round)
            )
        }

        // Non-text symmetric landmark icon
        drawLandmarkIcon(
            type = node.iconType,
            center = center,
            radiusPx = r * 0.48f,
            tint = if (node.owner != null) Color(node.owner.colorHex).copy(alpha = 0.95f) else StoneInk
        )
    }
}

private fun DrawScope.drawCentralEmblem(
    state: GameState,
    centerRadiusPx: Float,
    nowNanos: Long,
    pxPerDp: Float
) {
    val center = Offset(size.width * 0.5f, size.height * 0.5f)
    val pulse = 0.5f + 0.5f * sin((nowNanos / 1_500_000_000.0) * 2.0 * PI).toFloat()

    when (state.turnPhase) {
        TurnPhase.RESOLVED_WIN -> {
            val winColor = Color((state.winner ?: Player.PATIENT).colorHex)
            drawCircle(
                color = winColor.copy(alpha = 0.18f + 0.16f * pulse),
                radius = centerRadiusPx * (1.28f + 0.12f * pulse),
                center = center
            )
            drawCircle(
                color = StoneNeutralLight,
                radius = centerRadiusPx,
                center = center
            )
            drawCircle(
                color = winColor,
                radius = centerRadiusPx,
                center = center,
                style = Stroke(width = 5f * pxPerDp)
            )
            // Symmetrical 6-petal radial blossom emblem (no text)
            for (i in 0 until 6) {
                val angle = (i * PI / 3.0).toFloat()
                val petalCenter = Offset(
                    center.x + cos(angle) * centerRadiusPx * 0.42f,
                    center.y + sin(angle) * centerRadiusPx * 0.42f
                )
                drawCircle(
                    color = winColor.copy(alpha = 0.85f),
                    radius = centerRadiusPx * 0.17f,
                    center = petalCenter
                )
            }
            drawCircle(color = StoneNeutralLight, radius = centerRadiusPx * 0.18f, center = center)
        }
        TurnPhase.RESOLVED_DRAW -> {
            // Warm neutral ambient glow + calm reset stone ring
            drawCircle(
                color = Color(Player.PATIENT.colorHex).copy(alpha = 0.16f + 0.10f * pulse),
                radius = centerRadiusPx * 1.35f,
                center = center
            )
            drawCircle(color = StoneNeutralLight, radius = centerRadiusPx, center = center)
            drawCircle(
                color = StoneNeutralRim,
                radius = centerRadiusPx,
                center = center,
                style = Stroke(width = 4.5f * pxPerDp)
            )
            // Two symmetric refresh arcs
            val arcR = centerRadiusPx * 0.48f
            drawArc(
                color = StoneInk.copy(alpha = 0.72f),
                startAngle = -60f,
                sweepAngle = 120f,
                useCenter = false,
                topLeft = Offset(center.x - arcR, center.y - arcR),
                size = Size(arcR * 2f, arcR * 2f),
                style = Stroke(width = 4f * pxPerDp, cap = StrokeCap.Round)
            )
            drawArc(
                color = StoneInk.copy(alpha = 0.72f),
                startAngle = 120f,
                sweepAngle = 120f,
                useCenter = false,
                topLeft = Offset(center.x - arcR, center.y - arcR),
                size = Size(arcR * 2f, arcR * 2f),
                style = Stroke(width = 4f * pxPerDp, cap = StrokeCap.Round)
            )
        }
        else -> {
            // Subtle resting neutral stone emblem for 3.0s Volunteer calibration press
            val r = centerRadiusPx * 0.56f
            drawCircle(
                color = StoneNeutralLight.copy(alpha = 0.86f),
                radius = r,
                center = center
            )
            drawCircle(
                color = StoneNeutralRim.copy(alpha = 0.85f),
                radius = r,
                center = center,
                style = Stroke(width = 2.5f * pxPerDp)
            )
            drawCircle(
                color = StoneNeutralRim.copy(alpha = 0.65f),
                radius = r * 0.30f,
                center = center
            )

            val calibProgress = state.calibrationHoldProgress.coerceIn(0f, 1f)
            if (calibProgress > 0.01f) {
                val ringR = r + 7f * pxPerDp
                drawArc(
                    color = Color(Player.VOLUNTEER.colorHex),
                    startAngle = -90f,
                    sweepAngle = 360f * calibProgress,
                    useCenter = false,
                    topLeft = Offset(center.x - ringR, center.y - ringR),
                    size = Size(ringR * 2f, ringR * 2f),
                    style = Stroke(width = 5f * pxPerDp, cap = StrokeCap.Round)
                )
            }
        }
    }
}

private fun DrawScope.drawDraggedStoneBar(
    dragging: com.stepstone.core.model.DraggingStoneState,
    snapCandidate: EdgeSnapCandidate?,
    pxPerDp: Float
) {
    val w = size.width
    val h = size.height
    val cx = dragging.currentNormX * w
    val cy = dragging.currentNormY * h
    val playerColor = Color(dragging.activePlayer.colorHex)

    // Scale to 0.96x with tightened drop shadow to convey tactile depression into board
    val barWidth = 112f * pxPerDp * 0.96f
    val barHeight = 26f * pxPerDp * 0.96f
    val angleDegrees = if (snapCandidate != null) {
        (snapCandidate.angleRadians * 180.0 / PI).toFloat()
    } else {
        0f
    }

    rotate(degrees = angleDegrees, pivot = Offset(cx, cy)) {
        // Tightened depression shadow
        drawRoundRect(
            color = ShadowTint.copy(alpha = 0.28f),
            topLeft = Offset(cx - barWidth * 0.5f, cy - barHeight * 0.5f + 2f * pxPerDp),
            size = Size(barWidth, barHeight),
            cornerRadius = CornerRadius(barHeight * 0.5f, barHeight * 0.5f)
        )
        drawRoundRect(
            color = playerColor,
            topLeft = Offset(cx - barWidth * 0.5f, cy - barHeight * 0.5f),
            size = Size(barWidth, barHeight),
            cornerRadius = CornerRadius(barHeight * 0.5f, barHeight * 0.5f)
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.38f),
            topLeft = Offset(cx - barWidth * 0.42f, cy - barHeight * 0.30f),
            size = Size(barWidth * 0.84f, barHeight * 0.22f),
            cornerRadius = CornerRadius(barHeight * 0.11f, barHeight * 0.11f)
        )
    }
}
