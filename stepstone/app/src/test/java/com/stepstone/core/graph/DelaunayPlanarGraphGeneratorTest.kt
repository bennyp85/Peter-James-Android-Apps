package com.stepstone.core.graph

import com.stepstone.core.model.LandmarkIconType
import com.stepstone.core.model.LandmarkNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DelaunayPlanarGraphGeneratorTest {

    @Test
    fun defaultBedsideLayoutProducesPlanarConnectedGraphWithinTargetEdgeCount() {
        val nodes = DelaunayPlanarGraphGenerator.defaultBedsideNodes()
        assertEquals(6, nodes.size)

        val edges = DelaunayPlanarGraphGenerator.generatePlanarEdges(nodes)
        assertTrue("Expected 8..12 edges, got ${edges.size}", edges.size in 8..12)
        assertStrictlyPlanar(nodes, edges)
        assertConnected(nodes, edges)
    }

    @Test
    fun prunesLongPerimeterEdgesExceeding65PercentWidthWhileStayingConnected() {
        val nodes = listOf(
            LandmarkNode("a", LandmarkIconType.WINDOW, 0.10f, 0.25f),
            LandmarkNode("b", LandmarkIconType.CURTAIN, 0.90f, 0.25f), // 0.80 > 0.65 width apart
            LandmarkNode("c", LandmarkIconType.CEILING_LIGHT, 0.50f, 0.35f),
            LandmarkNode("d", LandmarkIconType.CLOCK, 0.32f, 0.72f),
            LandmarkNode("e", LandmarkIconType.DOOR, 0.68f, 0.72f)
        )
        val edges = DelaunayPlanarGraphGenerator.generatePlanarEdges(nodes)

        assertFalse(
            "Long perimeter edge a-b (80% width) should be pruned",
            edges.any { it.id == DelaunayPlanarGraphGenerator.stableEdgeId("a", "b") }
        )
        assertStrictlyPlanar(nodes, edges)
        assertConnected(nodes, edges)
    }

    @Test
    fun sevenArbitraryNodesMaintainPlanarityWithoutCrossings() {
        val nodes = listOf(
            LandmarkNode("n1", LandmarkIconType.WINDOW, 0.16f, 0.22f),
            LandmarkNode("n2", LandmarkIconType.CEILING_LIGHT, 0.48f, 0.20f),
            LandmarkNode("n3", LandmarkIconType.CURTAIN, 0.82f, 0.28f),
            LandmarkNode("n4", LandmarkIconType.CLOCK, 0.18f, 0.68f),
            LandmarkNode("n5", LandmarkIconType.FOOTBOARD, 0.52f, 0.78f),
            LandmarkNode("n6", LandmarkIconType.DOOR, 0.84f, 0.74f),
            LandmarkNode("n7", LandmarkIconType.WINDOW, 0.36f, 0.48f)
        )
        val edges = DelaunayPlanarGraphGenerator.generatePlanarEdges(nodes)
        assertTrue(edges.size >= 6)
        assertStrictlyPlanar(nodes, edges)
        assertConnected(nodes, edges)
    }

    @Test
    fun nearlyCollinearLayoutFallsBackCleanlyWithoutDroppingConnectivity() {
        val nodes = listOf(
            LandmarkNode("n1", LandmarkIconType.WINDOW, 0.15f, 0.50f),
            LandmarkNode("n2", LandmarkIconType.CEILING_LIGHT, 0.32f, 0.50f),
            LandmarkNode("n3", LandmarkIconType.CURTAIN, 0.50f, 0.50f),
            LandmarkNode("n4", LandmarkIconType.CLOCK, 0.68f, 0.50f),
            LandmarkNode("n5", LandmarkIconType.DOOR, 0.85f, 0.50f)
        )
        val edges = DelaunayPlanarGraphGenerator.generatePlanarEdges(nodes)
        assertStrictlyPlanar(nodes, edges)
        assertConnected(nodes, edges)
    }

    private fun assertStrictlyPlanar(
        nodes: List<LandmarkNode>,
        edges: List<com.stepstone.core.model.PathEdge>
    ) {
        val byId = nodes.associateBy { it.id }
        for (i in edges.indices) {
            for (j in i + 1 until edges.size) {
                val e1 = edges[i]
                val e2 = edges[j]
                val a1 = byId.getValue(e1.fromNodeId)
                val a2 = byId.getValue(e1.toNodeId)
                val b1 = byId.getValue(e2.fromNodeId)
                val b2 = byId.getValue(e2.toNodeId)
                assertFalse(
                    "Edges ${e1.id} and ${e2.id} intersect!",
                    DelaunayPlanarGraphGenerator.edgesIntersect(a1, a2, b1, b2)
                )
            }
        }
    }

    private fun assertConnected(
        nodes: List<LandmarkNode>,
        edges: List<com.stepstone.core.model.PathEdge>
    ) {
        val adj = nodes.associate { it.id to mutableListOf<String>() }
        for (edge in edges) {
            adj.getValue(edge.fromNodeId).add(edge.toNodeId)
            adj.getValue(edge.toNodeId).add(edge.fromNodeId)
        }
        val visited = mutableSetOf<String>()
        val queue = ArrayDeque<String>()
        queue.add(nodes.first().id)
        visited.add(nodes.first().id)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            for (next in adj.getValue(cur)) {
                if (visited.add(next)) queue.add(next)
            }
        }
        assertEquals(nodes.size, visited.size)
    }
}
