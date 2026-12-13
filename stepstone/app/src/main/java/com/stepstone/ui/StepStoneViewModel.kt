package com.stepstone.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.stepstone.core.audio.FoleyFeedback
import com.stepstone.core.graph.ChainWinEvaluator
import com.stepstone.core.graph.DelaunayPlanarGraphGenerator
import com.stepstone.core.model.DraggingStoneState
import com.stepstone.core.model.DustRipple
import com.stepstone.core.model.EdgeSnapRebound
import com.stepstone.core.model.GameState
import com.stepstone.core.model.LandmarkIconType
import com.stepstone.core.model.LandmarkNode
import com.stepstone.core.model.PathEdge
import com.stepstone.core.model.Player
import com.stepstone.core.model.TurnPhase
import com.stepstone.core.model.opponent
import com.stepstone.core.physics.VelocityDampingEngine
import com.stepstone.data.LayoutStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class StepStoneViewModel(
    private val layoutStorage: LayoutStorage,
    private val foleyEngine: FoleyFeedback
) : ViewModel() {

    private val initialNodes = DelaunayPlanarGraphGenerator.defaultBedsideNodes()
    private val _gameState = MutableStateFlow(
        GameState(
            currentTurn = Player.PATIENT,
            turnPhase = TurnPhase.IDLE_SIGHTLINE_SELECTION,
            nodes = initialNodes,
            edges = DelaunayPlanarGraphGenerator.generatePlanarEdges(initialNodes)
        )
    )
    val gameState: StateFlow<GameState> = _gameState.asStateFlow()

    private val _dustRipples = MutableStateFlow<List<DustRipple>>(emptyList())
    val dustRipples: StateFlow<List<DustRipple>> = _dustRipples.asStateFlow()

    private val _edgeRebounds = MutableStateFlow<List<EdgeSnapRebound>>(emptyList())
    val edgeRebounds: StateFlow<List<EdgeSnapRebound>> = _edgeRebounds.asStateFlow()

    private var nextRippleId = 1L

    init {
        viewModelScope.launch {
            val savedNodes = layoutStorage.loadNodes()
            val cleanNodes = savedNodes.map { it.copy(owner = null, holdProgress = 0f) }
            _gameState.update { state ->
                if (state.nodes.any { it.owner != null } || state.edges.any { it.owner != null }) {
                    state
                } else {
                    state.copy(
                        nodes = cleanNodes,
                        edges = DelaunayPlanarGraphGenerator.generatePlanarEdges(cleanNodes)
                    )
                }
            }
        }
    }

    fun emitDustRipple(normX: Float, normY: Float, colorHex: Long, nowNanos: Long = System.nanoTime()) {
        val ripple = DustRipple(
            id = nextRippleId++,
            normX = normX,
            normY = normY,
            colorHex = colorHex,
            startTimeNanos = nowNanos
        )
        _dustRipples.update { existing ->
            val fresh = existing.filter { nowNanos - it.startTimeNanos < it.durationNanos }
            fresh + ripple
        }
    }

    fun pruneVisualEffects(nowNanos: Long) {
        if (_dustRipples.value.isNotEmpty()) {
            _dustRipples.update { list ->
                list.filter { nowNanos - it.startTimeNanos < it.durationNanos }
            }
        }
        if (_edgeRebounds.value.isNotEmpty()) {
            _edgeRebounds.update { list ->
                list.filter { nowNanos - it.startTimeNanos < it.durationNanos }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Flow B: 2.0-Second Sightline Node Hold
    // -------------------------------------------------------------------------

    fun beginNodeHold(nodeId: String) {
        val state = _gameState.value
        if (state.isCalibrating) return
        if (state.turnPhase != TurnPhase.IDLE_SIGHTLINE_SELECTION) return
        val target = state.nodes.firstOrNull { it.id == nodeId } ?: return
        if (target.owner != null) return

        _gameState.update { current ->
            current.copy(
                turnPhase = TurnPhase.HOLDING_NODE,
                nodes = current.nodes.map { node ->
                    if (node.id == nodeId) node.copy(holdProgress = node.holdProgress.coerceAtLeast(0.01f))
                    else node.copy(holdProgress = 0f)
                }
            )
        }
    }

    fun updateNodeHoldProgress(nodeId: String, progress: Float) {
        val state = _gameState.value
        if (state.turnPhase != TurnPhase.HOLDING_NODE) return
        val target = state.nodes.firstOrNull { it.id == nodeId } ?: return
        if (target.owner != null) return

        val clamped = progress.coerceIn(0f, 1f)
        foleyEngine.playNodeLockTone(clamped, target.normX)

        if (clamped >= 1.0f) {
            completeNodeHold(nodeId)
        } else {
            _gameState.update { current ->
                current.copy(
                    nodes = current.nodes.map { node ->
                        if (node.id == nodeId) node.copy(holdProgress = clamped) else node
                    }
                )
            }
        }
    }

    fun cancelNodeHold() {
        foleyEngine.playNodeLockTone(0f, 0.5f)
        _gameState.update { current ->
            if (current.turnPhase == TurnPhase.HOLDING_NODE) {
                current.copy(turnPhase = TurnPhase.IDLE_SIGHTLINE_SELECTION)
            } else {
                current
            }
        }
    }

    /**
     * Linearly decays any lingering holdProgress over 150ms when contact lifts early.
     */
    fun tickHoldDecay(dtSeconds: Float) {
        val state = _gameState.value
        if (state.turnPhase == TurnPhase.HOLDING_NODE) return
        val hasLingeringHold = state.nodes.any { it.holdProgress > 0f }
        val hasCalibrationHold = state.calibrationHoldProgress > 0f && !state.isCalibrating
        if (!hasLingeringHold && !hasCalibrationHold) return

        _gameState.update { current ->
            current.copy(
                nodes = current.nodes.map { node ->
                    if (node.holdProgress > 0f) {
                        node.copy(
                            holdProgress = VelocityDampingEngine.decayHoldProgress(
                                node.holdProgress,
                                dtSeconds
                            )
                        )
                    } else {
                        node
                    }
                }
            )
        }
    }

    private fun completeNodeHold(nodeId: String) {
        val state = _gameState.value
        val claimingPlayer = state.currentTurn
        val claimedNode = state.nodes.firstOrNull { it.id == nodeId } ?: return

        val updatedNodes = state.nodes.map { node ->
            if (node.id == nodeId) node.copy(owner = claimingPlayer, holdProgress = 0f)
            else node.copy(holdProgress = 0f)
        }

        emitDustRipple(claimedNode.normX, claimedNode.normY, claimingPlayer.colorHex)
        resolveBoardAfterAction(
            actingPlayer = claimingPlayer,
            updatedNodes = updatedNodes,
            updatedEdges = state.edges,
            actionNormX = claimedNode.normX
        )
    }

    // -------------------------------------------------------------------------
    // Flow C: Visuo-Acoustic Stone Bar Drag & Edge Snap
    // -------------------------------------------------------------------------

    fun beginStoneDrag(startNormX: Float, startNormY: Float) {
        val state = _gameState.value
        if (state.isCalibrating) return
        if (state.turnPhase != TurnPhase.IDLE_SIGHTLINE_SELECTION) return
        val eligible = ChainWinEvaluator.eligibleEdgesForPlayer(
            player = state.currentTurn,
            nodes = state.nodes,
            edges = state.edges
        )
        if (eligible.isEmpty()) return

        val clampedX = startNormX.coerceIn(0.04f, 0.96f)
        val clampedY = startNormY.coerceIn(0.04f, 0.96f)
        emitDustRipple(clampedX, clampedY, state.currentTurn.colorHex)
        foleyEngine.playTurnSignature(state.currentTurn, clampedX)

        _gameState.update { current ->
            current.copy(
                turnPhase = TurnPhase.DRAGGING_STONE_BAR,
                draggingStone = DraggingStoneState(
                    activePlayer = current.currentTurn,
                    currentNormX = clampedX,
                    currentNormY = clampedY,
                    targetNormX = clampedX,
                    targetNormY = clampedY,
                    accumulatedDistanceDp = 0f
                )
            )
        }
    }

    fun updateStoneDragTarget(targetNormX: Float, targetNormY: Float) {
        val state = _gameState.value
        val dragging = state.draggingStone ?: return
        if (state.turnPhase != TurnPhase.DRAGGING_STONE_BAR) return
        _gameState.update { current ->
            current.copy(
                draggingStone = dragging.copy(
                    targetNormX = targetNormX.coerceIn(0.02f, 0.98f),
                    targetNormY = targetNormY.coerceIn(0.02f, 0.98f)
                )
            )
        }
    }

    fun stepStonePhysics(
        dtSeconds: Float,
        boardWidthDp: Float,
        boardHeightDp: Float
    ) {
        val state = _gameState.value
        val dragging = state.draggingStone ?: return
        if (state.turnPhase != TurnPhase.DRAGGING_STONE_BAR) return

        val step = VelocityDampingEngine.stepStonePosition(
            currentNormX = dragging.currentNormX,
            currentNormY = dragging.currentNormY,
            targetNormX = dragging.targetNormX,
            targetNormY = dragging.targetNormY,
            dtSeconds = dtSeconds,
            boardWidthDp = boardWidthDp,
            boardHeightDp = boardHeightDp
        )

        foleyEngine.playDragFrictionLoop(step.velocityNorm, step.normX)

        _gameState.update { current ->
            val latestDrag = current.draggingStone ?: return@update current
            current.copy(
                draggingStone = latestDrag.copy(
                    currentNormX = step.normX,
                    currentNormY = step.normY,
                    accumulatedDistanceDp = latestDrag.accumulatedDistanceDp + step.deltaDp
                )
            )
        }
    }

    fun releaseStoneDrag(boardWidthDp: Float, boardHeightDp: Float) {
        val state = _gameState.value
        val dragging = state.draggingStone ?: return
        foleyEngine.playDragFrictionLoop(0f, dragging.currentNormX)

        val nodesById = state.nodes.associateBy { it.id }
        val eligible = ChainWinEvaluator.eligibleEdgesForPlayer(
            player = dragging.activePlayer,
            nodes = state.nodes,
            edges = state.edges
        )
        val snapCandidate = VelocityDampingEngine.findClosestSnapEdge(
            stoneNormX = dragging.currentNormX,
            stoneNormY = dragging.currentNormY,
            nodesById = nodesById,
            edges = state.edges,
            eligibleEdgeIds = eligible,
            boardWidthDp = boardWidthDp,
            boardHeightDp = boardHeightDp
        )

        if (snapCandidate == null) {
            _gameState.update { current ->
                current.copy(
                    turnPhase = TurnPhase.IDLE_SIGHTLINE_SELECTION,
                    draggingStone = null
                )
            }
            return
        }

        val edge = snapCandidate.edge
        val nowNanos = System.nanoTime()
        foleyEngine.playStoneSnapTok(snapCandidate.midpointNormX)
        emitDustRipple(snapCandidate.midpointNormX, snapCandidate.midpointNormY, dragging.activePlayer.colorHex, nowNanos)
        _edgeRebounds.update { list ->
            list.filter { nowNanos - it.startTimeNanos < it.durationNanos } +
                EdgeSnapRebound(edgeId = edge.id, startTimeNanos = nowNanos)
        }

        val updatedEdges = state.edges.map { existing ->
            if (existing.id == edge.id) existing.copy(owner = dragging.activePlayer) else existing
        }

        resolveBoardAfterAction(
            actingPlayer = dragging.activePlayer,
            updatedNodes = state.nodes,
            updatedEdges = updatedEdges,
            actionNormX = snapCandidate.midpointNormX
        )
    }

    private fun resolveBoardAfterAction(
        actingPlayer: Player,
        updatedNodes: List<LandmarkNode>,
        updatedEdges: List<PathEdge>,
        actionNormX: Float
    ) {
        val winResult = ChainWinEvaluator.findWinningChain(actingPlayer, updatedNodes, updatedEdges)
        if (winResult != null) {
            foleyEngine.stopAll()
            _gameState.update { current ->
                current.copy(
                    nodes = updatedNodes,
                    edges = updatedEdges,
                    turnPhase = TurnPhase.RESOLVED_WIN,
                    winner = winResult.winner,
                    isDraw = false,
                    draggingStone = null,
                    winningNodeIds = winResult.winningNodeIds,
                    winningEdgeIds = winResult.winningEdgeIds
                )
            }
            return
        }

        if (ChainWinEvaluator.isStalemateDraw(updatedNodes, updatedEdges)) {
            foleyEngine.stopAll()
            _gameState.update { current ->
                current.copy(
                    nodes = updatedNodes,
                    edges = updatedEdges,
                    turnPhase = TurnPhase.RESOLVED_DRAW,
                    winner = null,
                    isDraw = true,
                    draggingStone = null,
                    winningNodeIds = emptySet(),
                    winningEdgeIds = emptySet()
                )
            }
            return
        }

        val nextPlayer = actingPlayer.opponent()
        foleyEngine.playTurnSignature(nextPlayer, actionNormX)
        _gameState.update { current ->
            current.copy(
                currentTurn = nextPlayer,
                turnPhase = TurnPhase.IDLE_SIGHTLINE_SELECTION,
                nodes = updatedNodes,
                edges = updatedEdges,
                draggingStone = null
            )
        }
    }

    // -------------------------------------------------------------------------
    // Flow D: Win / Stalemate Round Reset
    // -------------------------------------------------------------------------

    fun resetRound() {
        foleyEngine.stopAll()
        _gameState.update { current ->
            val resetNodes = current.nodes.map { it.copy(owner = null, holdProgress = 0f) }
            val resetEdges = DelaunayPlanarGraphGenerator.generatePlanarEdges(resetNodes)
            current.copy(
                currentTurn = Player.PATIENT,
                turnPhase = TurnPhase.IDLE_SIGHTLINE_SELECTION,
                nodes = resetNodes,
                edges = resetEdges,
                winner = null,
                isDraw = false,
                draggingStone = null,
                winningNodeIds = emptySet(),
                winningEdgeIds = emptySet(),
                calibrationHoldProgress = 0f
            )
        }
    }

    // -------------------------------------------------------------------------
    // Flow A: Quick Room Calibration (3.0s Center Emblem Press)
    // -------------------------------------------------------------------------

    fun updateCalibrationHold(progress: Float) {
        val state = _gameState.value
        if (state.isCalibrating) return
        val clamped = progress.coerceIn(0f, 1f)
        if (clamped >= 1.0f) {
            enterCalibrationMode()
        } else {
            _gameState.update { it.copy(calibrationHoldProgress = clamped) }
        }
    }

    fun cancelCalibrationHold() {
        _gameState.update { it.copy(calibrationHoldProgress = 0f) }
    }

    fun enterCalibrationMode() {
        foleyEngine.stopAll()
        foleyEngine.playTurnSignature(Player.VOLUNTEER, 0.5f)
        _gameState.update { current ->
            val cleanNodes = current.nodes.map { it.copy(owner = null, holdProgress = 0f) }
            current.copy(
                isCalibrating = true,
                calibrationHoldProgress = 0f,
                turnPhase = TurnPhase.IDLE_SIGHTLINE_SELECTION,
                draggingStone = null,
                winner = null,
                isDraw = false,
                winningNodeIds = emptySet(),
                winningEdgeIds = emptySet(),
                nodes = cleanNodes,
                edges = DelaunayPlanarGraphGenerator.generatePlanarEdges(cleanNodes),
                selectedCalibrationNodeId = cleanNodes.firstOrNull()?.id
            )
        }
    }

    fun selectCalibrationNode(nodeId: String?) {
        _gameState.update { it.copy(selectedCalibrationNodeId = nodeId) }
    }

    fun moveCalibrationNode(nodeId: String, normX: Float, normY: Float) {
        val state = _gameState.value
        if (!state.isCalibrating) return
        val clampedX = normX.coerceIn(0.10f, 0.90f)
        val clampedY = normY.coerceIn(0.18f, 0.84f)
        val updatedNodes = state.nodes.map { node ->
            if (node.id == nodeId) node.copy(normX = clampedX, normY = clampedY) else node
        }
        _gameState.update { current ->
            current.copy(
                nodes = updatedNodes,
                edges = DelaunayPlanarGraphGenerator.generatePlanarEdges(updatedNodes),
                selectedCalibrationNodeId = nodeId
            )
        }
    }

    fun addCalibrationLandmark(iconType: LandmarkIconType) {
        val state = _gameState.value
        if (!state.isCalibrating) return
        if (state.nodes.size >= DelaunayPlanarGraphGenerator.MAX_LANDMARKS) return

        val candidatePositions = listOf(
            0.35f to 0.42f,
            0.65f to 0.42f,
            0.35f to 0.60f,
            0.65f to 0.60f,
            0.16f to 0.50f,
            0.84f to 0.50f
        )
        val chosen = candidatePositions.firstOrNull { (cx, cy) ->
            state.nodes.none { n ->
                kotlin.math.hypot((n.normX - cx).toDouble(), (n.normY - cy).toDouble()) < 0.14
            }
        } ?: (0.35f to 0.50f)

        val newId = "node_${iconType.name.lowercase()}_${System.nanoTime() % 10000}"
        val newNode = LandmarkNode(
            id = newId,
            iconType = iconType,
            normX = chosen.first,
            normY = chosen.second
        )
        val updatedNodes = state.nodes + newNode
        foleyEngine.playStoneSnapTok(chosen.first)
        _gameState.update { current ->
            current.copy(
                nodes = updatedNodes,
                edges = DelaunayPlanarGraphGenerator.generatePlanarEdges(updatedNodes),
                selectedCalibrationNodeId = newId
            )
        }
    }

    fun removeCalibrationNode(nodeId: String) {
        val state = _gameState.value
        if (!state.isCalibrating) return
        if (state.nodes.size <= DelaunayPlanarGraphGenerator.MIN_LANDMARKS) return

        val updatedNodes = state.nodes.filterNot { it.id == nodeId }
        if (updatedNodes.size == state.nodes.size) return

        _gameState.update { current ->
            current.copy(
                nodes = updatedNodes,
                edges = DelaunayPlanarGraphGenerator.generatePlanarEdges(updatedNodes),
                selectedCalibrationNodeId = updatedNodes.firstOrNull()?.id
            )
        }
    }

    fun cycleCalibrationNodeIcon(nodeId: String, iconType: LandmarkIconType) {
        val state = _gameState.value
        if (!state.isCalibrating) return
        val updatedNodes = state.nodes.map { node ->
            if (node.id == nodeId) node.copy(iconType = iconType) else node
        }
        _gameState.update { it.copy(nodes = updatedNodes) }
    }

    fun resetCalibrationToDefault() {
        val state = _gameState.value
        if (!state.isCalibrating) return
        val defaults = DelaunayPlanarGraphGenerator.defaultBedsideNodes()
        _gameState.update { current ->
            current.copy(
                nodes = defaults,
                edges = DelaunayPlanarGraphGenerator.generatePlanarEdges(defaults),
                selectedCalibrationNodeId = defaults.firstOrNull()?.id
            )
        }
    }

    fun lockCalibrationAndStartPlay() {
        val state = _gameState.value
        if (!state.isCalibrating) return
        val cleanNodes = state.nodes.map { it.copy(owner = null, holdProgress = 0f) }
        val planarEdges = DelaunayPlanarGraphGenerator.generatePlanarEdges(cleanNodes)
        foleyEngine.playNodeLockTone(1.0f, 0.5f)
        viewModelScope.launch {
            layoutStorage.saveNodes(cleanNodes)
        }
        _gameState.update { current ->
            current.copy(
                isCalibrating = false,
                currentTurn = Player.PATIENT,
                turnPhase = TurnPhase.IDLE_SIGHTLINE_SELECTION,
                nodes = cleanNodes,
                edges = planarEdges,
                winner = null,
                isDraw = false,
                draggingStone = null,
                winningNodeIds = emptySet(),
                winningEdgeIds = emptySet(),
                calibrationHoldProgress = 0f,
                selectedCalibrationNodeId = null
            )
        }
    }

    fun updateLockTaskActive(active: Boolean) {
        _gameState.update { it.copy(isLockTaskActive = active) }
    }

    override fun onCleared() {
        foleyEngine.stopAll()
        super.onCleared()
    }

    companion object {
        fun factory(
            layoutStorage: LayoutStorage,
            foleyEngine: FoleyFeedback
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return StepStoneViewModel(layoutStorage, foleyEngine) as T
            }
        }
    }
}
