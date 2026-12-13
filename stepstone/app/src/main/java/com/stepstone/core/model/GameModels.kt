package com.stepstone.core.model

enum class Player(val colorHex: Long) {
    PATIENT(0xFFFFB300),   // Warm Amber
    VOLUNTEER(0xFF00897B)  // Deep Balanced Teal
}

fun Player.opponent(): Player = when (this) {
    Player.PATIENT -> Player.VOLUNTEER
    Player.VOLUNTEER -> Player.PATIENT
}

enum class LandmarkIconType {
    CURTAIN,
    CEILING_LIGHT,
    WINDOW,
    FOOTBOARD,
    DOOR,
    CLOCK
}

enum class TurnPhase {
    IDLE_SIGHTLINE_SELECTION,
    HOLDING_NODE,
    DRAGGING_STONE_BAR,
    RESOLVED_WIN,
    RESOLVED_DRAW
}

data class LandmarkNode(
    val id: String,
    val iconType: LandmarkIconType,
    val normX: Float, // Normalized [0.0f..1.0f] relative to board width
    val normY: Float, // Normalized [0.0f..1.0f] relative to board height
    val owner: Player? = null,
    val holdProgress: Float = 0.0f // [0.0f..1.0f]
)

data class PathEdge(
    val id: String,
    val fromNodeId: String,
    val toNodeId: String,
    val owner: Player? = null // Owning player: connects own nodes and blocks opponent
)

data class DraggingStoneState(
    val activePlayer: Player,
    val currentNormX: Float,
    val currentNormY: Float,
    val targetNormX: Float,
    val targetNormY: Float,
    val accumulatedDistanceDp: Float = 0f
)

data class GameState(
    val currentTurn: Player = Player.PATIENT,
    val turnPhase: TurnPhase = TurnPhase.IDLE_SIGHTLINE_SELECTION,
    val nodes: List<LandmarkNode> = emptyList(),
    val edges: List<PathEdge> = emptyList(),
    val winner: Player? = null,
    val isDraw: Boolean = false,
    val draggingStone: DraggingStoneState? = null,
    val isCalibrating: Boolean = false,
    val winningNodeIds: Set<String> = emptySet(),
    val winningEdgeIds: Set<String> = emptySet(),
    val calibrationHoldProgress: Float = 0f,
    val selectedCalibrationNodeId: String? = null,
    val isLockTaskActive: Boolean = false
)

/**
 * Ephemeral visual ripple emitted when a landmark is claimed or a stone bar touches down.
 */
data class DustRipple(
    val id: Long,
    val normX: Float,
    val normY: Float,
    val colorHex: Long,
    val startTimeNanos: Long,
    val durationNanos: Long = 650_000_000L
)

/**
 * Ephemeral settling rebound spring animation when a stone bar snaps onto an edge.
 */
data class EdgeSnapRebound(
    val edgeId: String,
    val startTimeNanos: Long,
    val durationNanos: Long = 320_000_000L
)
