package com.stepstone.core.physics

import com.stepstone.core.model.LandmarkNode
import com.stepstone.core.model.PathEdge
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max

data class StonePhysicsStep(
    val normX: Float,
    val normY: Float,
    val deltaDp: Float,
    val velocityNorm: Float
)

data class EdgeSnapCandidate(
    val edge: PathEdge,
    val distanceDp: Float,
    val midpointNormX: Float,
    val midpointNormY: Float,
    val angleRadians: Float
)

/**
 * Pure frame-rate-independent kinesthetic damping, hold progression, and edge snapping math.
 * Identical feel across 120Hz (Redmi Pad 2 Pro adaptive refresh) and 60Hz fallback modes.
 */
object VelocityDampingEngine {

    const val DEFAULT_STIFFNESS_K = 7.0f
    const val HOLD_DURATION_SECONDS = 2.0f
    const val HOLD_DECAY_DURATION_SECONDS = 0.15f
    const val CALIBRATION_HOLD_SECONDS = 3.0f
    const val EDGE_SNAP_THRESHOLD_DP = 32.0f
    const val TOUCH_HOLD_SLIP_DP = 32.0f
    const val STYLUS_HOLD_SLIP_DP = 48.0f
    const val PALM_RAW_SIZE_THRESHOLD = 0.35f
    const val MAX_FRAME_DT_SECONDS = 0.05f
    private const val MAX_VELOCITY_DP_PER_SEC = 1400.0f

    /**
     * Computes frame-rate-independent exponential damping factor:
     * alpha = 1f - exp(-k * dtSeconds)
     */
    fun dampingAlpha(
        dtSeconds: Float,
        k: Float = DEFAULT_STIFFNESS_K
    ): Float {
        val safeDt = dtSeconds.coerceIn(0f, MAX_FRAME_DT_SECONDS)
        if (safeDt <= 0f) return 0f
        return (1.0f - exp(-k * safeDt)).coerceIn(0f, 1f)
    }

    /**
     * Advances dragged stone position toward target touch/stylus coordinate with exponential inertia.
     */
    fun stepStonePosition(
        currentNormX: Float,
        currentNormY: Float,
        targetNormX: Float,
        targetNormY: Float,
        dtSeconds: Float,
        boardWidthDp: Float,
        boardHeightDp: Float,
        k: Float = DEFAULT_STIFFNESS_K
    ): StonePhysicsStep {
        val safeDt = dtSeconds.coerceIn(0f, MAX_FRAME_DT_SECONDS)
        val alpha = dampingAlpha(safeDt, k)
        val nextX = (currentNormX + (targetNormX - currentNormX) * alpha).coerceIn(0.02f, 0.98f)
        val nextY = (currentNormY + (targetNormY - currentNormY) * alpha).coerceIn(0.02f, 0.98f)

        val dxDp = (nextX - currentNormX) * max(boardWidthDp, 1f)
        val dyDp = (nextY - currentNormY) * max(boardHeightDp, 1f)
        val deltaDp = hypot(dxDp.toDouble(), dyDp.toDouble()).toFloat()

        val speedDpPerSec = if (safeDt > 1e-5f) deltaDp / safeDt else 0f
        val velocityNorm = (speedDpPerSec / MAX_VELOCITY_DP_PER_SEC).coerceIn(0f, 1f)

        return StonePhysicsStep(
            normX = nextX,
            normY = nextY,
            deltaDp = deltaDp,
            velocityNorm = velocityNorm
        )
    }

    /**
     * Finds the nearest eligible edge within [snapThresholdDp] (default 32dp) from the stone position.
     */
    fun findClosestSnapEdge(
        stoneNormX: Float,
        stoneNormY: Float,
        nodesById: Map<String, LandmarkNode>,
        edges: List<PathEdge>,
        eligibleEdgeIds: Set<String>,
        boardWidthDp: Float,
        boardHeightDp: Float,
        snapThresholdDp: Float = EDGE_SNAP_THRESHOLD_DP
    ): EdgeSnapCandidate? {
        if (boardWidthDp <= 0f || boardHeightDp <= 0f) return null
        val px = stoneNormX * boardWidthDp
        val py = stoneNormY * boardHeightDp

        var best: EdgeSnapCandidate? = null
        for (edge in edges) {
            if (edge.id !in eligibleEdgeIds) continue
            val from = nodesById[edge.fromNodeId] ?: continue
            val to = nodesById[edge.toNodeId] ?: continue

            val ax = from.normX * boardWidthDp
            val ay = from.normY * boardHeightDp
            val bx = to.normX * boardWidthDp
            val by = to.normY * boardHeightDp

            val distDp = pointToSegmentDistance(px, py, ax, ay, bx, by)
            if (distDp <= snapThresholdDp && (best == null || distDp < best.distanceDp)) {
                best = EdgeSnapCandidate(
                    edge = edge,
                    distanceDp = distDp,
                    midpointNormX = (from.normX + to.normX) * 0.5f,
                    midpointNormY = (from.normY + to.normY) * 0.5f,
                    angleRadians = atan2((by - ay).toDouble(), (bx - ax).toDouble()).toFloat()
                )
            }
        }
        return best
    }

    fun pointToSegmentDistance(
        px: Float,
        py: Float,
        ax: Float,
        ay: Float,
        bx: Float,
        by: Float
    ): Float {
        val abx = bx - ax
        val aby = by - ay
        val abLenSq = abx * abx + aby * aby
        if (abLenSq <= 1e-6f) {
            return hypot((px - ax).toDouble(), (py - ay).toDouble()).toFloat()
        }
        val t = (((px - ax) * abx + (py - ay) * aby) / abLenSq).coerceIn(0f, 1f)
        val projX = ax + t * abx
        val projY = ay + t * aby
        return hypot((px - projX).toDouble(), (py - projY).toDouble()).toFloat()
    }

    fun advanceHoldProgress(
        currentProgress: Float,
        dtSeconds: Float,
        durationSeconds: Float = HOLD_DURATION_SECONDS
    ): Float {
        val safeDt = dtSeconds.coerceAtLeast(0f)
        val safeDur = durationSeconds.coerceAtLeast(0.01f)
        return (currentProgress + safeDt / safeDur).coerceIn(0f, 1f)
    }

    fun decayHoldProgress(
        currentProgress: Float,
        dtSeconds: Float,
        decayDurationSeconds: Float = HOLD_DECAY_DURATION_SECONDS
    ): Float {
        val safeDt = dtSeconds.coerceAtLeast(0f)
        val safeDur = decayDurationSeconds.coerceAtLeast(0.01f)
        return (currentProgress - safeDt / safeDur).coerceIn(0f, 1f)
    }
}
