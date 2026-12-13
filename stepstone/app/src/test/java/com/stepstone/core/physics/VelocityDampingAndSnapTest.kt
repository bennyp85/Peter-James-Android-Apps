package com.stepstone.core.physics

import com.stepstone.core.model.LandmarkIconType
import com.stepstone.core.model.LandmarkNode
import com.stepstone.core.model.PathEdge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class VelocityDampingAndSnapTest {

    @Test
    fun exponentialDampingIsFrameRateIndependentBetween120HzAnd60Hz() {
        // Two 120Hz steps (1/120s each) must equal one 60Hz step (1/60s)
        var x120 = 0.2f
        val target = 0.8f
        val dt120 = 1f / 120f
        repeat(2) {
            val step = VelocityDampingEngine.stepStonePosition(
                currentNormX = x120,
                currentNormY = 0.5f,
                targetNormX = target,
                targetNormY = 0.5f,
                dtSeconds = dt120,
                boardWidthDp = 1280f,
                boardHeightDp = 800f
            )
            x120 = step.normX
        }

        val step60 = VelocityDampingEngine.stepStonePosition(
            currentNormX = 0.2f,
            currentNormY = 0.5f,
            targetNormX = target,
            targetNormY = 0.5f,
            dtSeconds = 1f / 60f,
            boardWidthDp = 1280f,
            boardHeightDp = 800f
        )

        assertTrue(
            "120Hz (x=$x120) vs 60Hz (x=${step60.normX}) should match mathematically",
            abs(x120 - step60.normX) < 1e-5f
        )
    }

    @Test
    fun edgeSnapMatchesWithin32DpAndRejectsOutside32Dp() {
        val nodes = listOf(
            LandmarkNode("a", LandmarkIconType.WINDOW, 0.2f, 0.5f),
            LandmarkNode("b", LandmarkIconType.DOOR, 0.8f, 0.5f)
        )
        val nodesById = nodes.associateBy { it.id }
        val edge = PathEdge("a_b", "a", "b")

        // Board height = 800dp -> 0.03 normY = 24dp <= 32dp -> snaps
        val within = VelocityDampingEngine.findClosestSnapEdge(
            stoneNormX = 0.5f,
            stoneNormY = 0.53f,
            nodesById = nodesById,
            edges = listOf(edge),
            eligibleEdgeIds = setOf("a_b"),
            boardWidthDp = 1280f,
            boardHeightDp = 800f
        )
        assertNotNull(within)
        assertEquals("a_b", within!!.edge.id)
        assertTrue(within.distanceDp <= 32f)

        // 0.05 normY = 40dp > 32dp -> does not snap
        val outside = VelocityDampingEngine.findClosestSnapEdge(
            stoneNormX = 0.5f,
            stoneNormY = 0.55f,
            nodesById = nodesById,
            edges = listOf(edge),
            eligibleEdgeIds = setOf("a_b"),
            boardWidthDp = 1280f,
            boardHeightDp = 800f
        )
        assertNull(outside)
    }

    @Test
    fun holdAdvancesOver2SecondsAndDecaysOver150Ms() {
        var progress = 0f
        repeat(20) {
            progress = VelocityDampingEngine.advanceHoldProgress(progress, dtSeconds = 0.1f)
        }
        assertEquals(1.0f, progress, 1e-4f)

        val decayedHalf = VelocityDampingEngine.decayHoldProgress(1.0f, dtSeconds = 0.075f)
        assertEquals(0.5f, decayedHalf, 1e-4f)

        val decayedZero = VelocityDampingEngine.decayHoldProgress(decayedHalf, dtSeconds = 0.075f)
        assertEquals(0.0f, decayedZero, 1e-4f)
    }
}
