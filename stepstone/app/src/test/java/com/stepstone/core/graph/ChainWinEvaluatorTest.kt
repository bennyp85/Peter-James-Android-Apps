package com.stepstone.core.graph

import com.stepstone.core.model.LandmarkIconType
import com.stepstone.core.model.LandmarkNode
import com.stepstone.core.model.PathEdge
import com.stepstone.core.model.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChainWinEvaluatorTest {

    private fun sampleNodes(
        owners: Map<String, Player?> = emptyMap()
    ): List<LandmarkNode> = listOf(
        LandmarkNode("n1", LandmarkIconType.WINDOW, 0.2f, 0.3f, owner = owners["n1"]),
        LandmarkNode("n2", LandmarkIconType.CEILING_LIGHT, 0.5f, 0.3f, owner = owners["n2"]),
        LandmarkNode("n3", LandmarkIconType.CURTAIN, 0.8f, 0.3f, owner = owners["n3"]),
        LandmarkNode("n4", LandmarkIconType.CLOCK, 0.2f, 0.7f, owner = owners["n4"]),
        LandmarkNode("n5", LandmarkIconType.DOOR, 0.8f, 0.7f, owner = owners["n5"])
    )

    private fun sampleEdges(
        owners: Map<String, Player?> = emptyMap()
    ): List<PathEdge> = listOf(
        PathEdge("n1_n2", "n1", "n2", owner = owners["n1_n2"]),
        PathEdge("n2_n3", "n2", "n3", owner = owners["n2_n3"]),
        PathEdge("n1_n4", "n1", "n4", owner = owners["n1_n4"]),
        PathEdge("n3_n5", "n3", "n5", owner = owners["n3_n5"]),
        PathEdge("n4_n5", "n4", "n5", owner = owners["n4_n5"])
    )

    @Test
    fun threeOwnedNodesConnectedByOwnedEdgesWins() {
        val nodes = sampleNodes(
            mapOf("n1" to Player.PATIENT, "n2" to Player.PATIENT, "n3" to Player.PATIENT)
        )
        val edges = sampleEdges(
            mapOf("n1_n2" to Player.PATIENT, "n2_n3" to Player.PATIENT)
        )
        val result = ChainWinEvaluator.findWinningChain(Player.PATIENT, nodes, edges)
        assertNotNull(result)
        assertEquals(Player.PATIENT, result!!.winner)
        assertEquals(setOf("n1", "n2", "n3"), result.winningNodeIds)
        assertEquals(setOf("n1_n2", "n2_n3"), result.winningEdgeIds)
    }

    @Test
    fun threeOwnedNodesBlockedByOpponentEdgeDoNotWin() {
        val nodes = sampleNodes(
            mapOf("n1" to Player.PATIENT, "n2" to Player.PATIENT, "n3" to Player.PATIENT)
        )
        val edges = sampleEdges(
            mapOf("n1_n2" to Player.PATIENT, "n2_n3" to Player.VOLUNTEER)
        )
        assertNull(ChainWinEvaluator.findWinningChain(Player.PATIENT, nodes, edges))
    }

    @Test
    fun stalemateDrawDetectedOnlyWhenNeitherPlayerCanComplete3Chain() {
        // Patient owns n1, n3 (disconnected); Volunteer owns n2, n4, and n5 is isolated because edges blocked
        val nodes = sampleNodes(
            mapOf(
                "n1" to Player.PATIENT,
                "n2" to Player.VOLUNTEER,
                "n3" to Player.PATIENT,
                "n4" to Player.VOLUNTEER,
                "n5" to Player.PATIENT
            )
        )
        // All edges claimed in alternating blocking fashion so max component size <= 2 for both
        val edges = sampleEdges(
            mapOf(
                "n1_n2" to Player.VOLUNTEER,
                "n2_n3" to Player.PATIENT,
                "n1_n4" to Player.PATIENT,
                "n3_n5" to Player.VOLUNTEER,
                "n4_n5" to Player.VOLUNTEER
            )
        )
        assertTrue(ChainWinEvaluator.isStalemateDraw(nodes, edges))
    }

    @Test
    fun notStalemateWhenOpenPathAllows3Chain() {
        val nodes = sampleNodes(mapOf("n1" to Player.PATIENT))
        val edges = sampleEdges()
        assertFalse(ChainWinEvaluator.isStalemateDraw(nodes, edges))
    }

    @Test
    fun eligibleEdgesRuleRestrictsAfterFirstNodeClaim() {
        val nodesWithZeroOwned = sampleNodes()
        val edges = sampleEdges()
        assertEquals(
            edges.map { it.id }.toSet(),
            ChainWinEvaluator.eligibleEdgesForPlayer(Player.PATIENT, nodesWithZeroOwned, edges)
        )

        val nodesWithOneOwned = sampleNodes(mapOf("n1" to Player.PATIENT))
        assertEquals(
            setOf("n1_n2", "n1_n4"),
            ChainWinEvaluator.eligibleEdgesForPlayer(Player.PATIENT, nodesWithOneOwned, edges)
        )
    }
}
