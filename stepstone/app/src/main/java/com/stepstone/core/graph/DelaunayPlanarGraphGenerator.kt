package com.stepstone.core.graph

import com.stepstone.core.model.LandmarkIconType
import com.stepstone.core.model.LandmarkNode
import com.stepstone.core.model.PathEdge
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Generates an inherently planar graph across 5..7 bedside landmark nodes using
 * Bowyer-Watson Delaunay triangulation followed by safe perimeter pruning for
 * edges exceeding 65% of board width.
 */
object DelaunayPlanarGraphGenerator {

    const val MIN_LANDMARKS = 5
    const val MAX_LANDMARKS = 7
    const val DEFAULT_ASPECT_RATIO = 1.6f // 16:10 Xiaomi Redmi Pad 2 Pro landscape
    const val DEFAULT_MAX_PERIMETER_WIDTH_FRACTION = 0.65f

    /**
     * Default 6-landmark bedside layout keeping the central calibration emblem (0.50, 0.50) clear
     * and maintaining >= 140dp spacing between all touch targets on a 12.1" tablet.
     */
    fun defaultBedsideNodes(): List<LandmarkNode> = listOf(
        LandmarkNode(id = "node_window", iconType = LandmarkIconType.WINDOW, normX = 0.20f, normY = 0.30f),
        LandmarkNode(id = "node_light", iconType = LandmarkIconType.CEILING_LIGHT, normX = 0.50f, normY = 0.24f),
        LandmarkNode(id = "node_curtain", iconType = LandmarkIconType.CURTAIN, normX = 0.80f, normY = 0.30f),
        LandmarkNode(id = "node_clock", iconType = LandmarkIconType.CLOCK, normX = 0.22f, normY = 0.72f),
        LandmarkNode(id = "node_footboard", iconType = LandmarkIconType.FOOTBOARD, normX = 0.50f, normY = 0.76f),
        LandmarkNode(id = "node_door", iconType = LandmarkIconType.DOOR, normX = 0.78f, normY = 0.72f)
    )

    fun stableEdgeId(nodeIdA: String, nodeIdB: String): String {
        return if (nodeIdA <= nodeIdB) "${nodeIdA}_${nodeIdB}" else "${nodeIdB}_${nodeIdA}"
    }

    /**
     * Computes planar edges across [nodes].
     *
     * Coordinates are projected into width-normalized space (u = normX, v = normY / boardAspectRatio)
     * so Euclidean length directly equals fraction of board width. Perimeter edges incident to only
     * one Delaunay triangle whose length exceeds [maxPerimeterWidthFraction] are iteratively pruned
     * as long as the graph stays connected.
     */
    fun generatePlanarEdges(
        nodes: List<LandmarkNode>,
        boardAspectRatio: Float = DEFAULT_ASPECT_RATIO,
        maxPerimeterWidthFraction: Float = DEFAULT_MAX_PERIMETER_WIDTH_FRACTION
    ): List<PathEdge> {
        if (nodes.size < 2) return emptyList()
        if (nodes.size == 2) {
            return listOf(
                PathEdge(
                    id = stableEdgeId(nodes[0].id, nodes[1].id),
                    fromNodeId = nodes[0].id,
                    toNodeId = nodes[1].id
                )
            )
        }

        val safeAspect = boardAspectRatio.coerceAtLeast(0.5f)
        // Small deterministic perturbation only inside triangulation to prevent degenerate collinearity.
        val points = nodes.mapIndexed { idx, node ->
            val epsX = ((idx * 7 + 1) % 11 - 5) * 1e-5
            val epsY = ((idx * 13 + 3) % 11 - 5) * 1e-5
            Pt(
                index = idx,
                x = node.normX.toDouble() + epsX,
                y = (node.normY / safeAspect).toDouble() + epsY
            )
        }

        val triangles = bowyerWatson(points)

        // Fallback if all points were still numerically degenerate
        if (triangles.isEmpty()) {
            return buildNearestNeighborChain(nodes, safeAspect)
        }

        // Map unordered edge pair (minIdx, maxIdx) -> triangle incidence count
        val edgeIncidence = linkedMapOf<Pair<Int, Int>, Int>()
        for (tri in triangles) {
            val pairs = listOf(
                orderedPair(tri.a, tri.b),
                orderedPair(tri.b, tri.c),
                orderedPair(tri.c, tri.a)
            )
            for (pair in pairs) {
                edgeIncidence[pair] = (edgeIncidence[pair] ?: 0) + 1
            }
        }

        // Iteratively prune exposed perimeter edges longer than maxPerimeterWidthFraction
        // without disconnecting the graph.
        val activeEdges = edgeIncidence.keys.toMutableSet()
        val activeIncidence = edgeIncidence.toMutableMap()

        var changed = true
        while (changed) {
            changed = false
            val longestPrunable = activeEdges
                .filter { pair -> (activeIncidence[pair] ?: 0) == 1 }
                .map { pair -> pair to widthFractionDistance(nodes[pair.first], nodes[pair.second], safeAspect) }
                .filter { (_, dist) -> dist > maxPerimeterWidthFraction }
                .maxByOrNull { (_, dist) -> dist }
                ?.first

            if (longestPrunable != null) {
                activeEdges.remove(longestPrunable)
                if (isConnected(nodes.size, activeEdges)) {
                    // Any remaining interior edge of the removed boundary triangle becomes exposed
                    for (tri in triangles) {
                        val triEdges = listOf(
                            orderedPair(tri.a, tri.b),
                            orderedPair(tri.b, tri.c),
                            orderedPair(tri.c, tri.a)
                        )
                        if (longestPrunable in triEdges) {
                            for (other in triEdges) {
                                if (other != longestPrunable && other in activeEdges) {
                                    activeIncidence[other] = ((activeIncidence[other] ?: 1) - 1).coerceAtLeast(1)
                                }
                            }
                        }
                    }
                    changed = true
                } else {
                    activeEdges.add(longestPrunable)
                }
            }
        }

        return activeEdges
            .map { (i, j) ->
                val a = nodes[i]
                val b = nodes[j]
                val (fromId, toId) = if (a.id <= b.id) a.id to b.id else b.id to a.id
                PathEdge(
                    id = stableEdgeId(fromId, toId),
                    fromNodeId = fromId,
                    toNodeId = toId
                )
            }
            .sortedBy { it.id }
    }

    fun widthFractionDistance(
        a: LandmarkNode,
        b: LandmarkNode,
        boardAspectRatio: Float = DEFAULT_ASPECT_RATIO
    ): Float {
        val dx = (a.normX - b.normX).toDouble()
        val dy = ((a.normY - b.normY) / boardAspectRatio.coerceAtLeast(0.5f)).toDouble()
        return hypot(dx, dy).toFloat()
    }

    /**
     * Checks whether two open segments (a1-a2) and (b1-b2) properly intersect in normalized board space.
     * Shared endpoints do not count as crossings.
     */
    fun edgesIntersect(
        a1: LandmarkNode,
        a2: LandmarkNode,
        b1: LandmarkNode,
        b2: LandmarkNode
    ): Boolean {
        if (a1.id == b1.id || a1.id == b2.id || a2.id == b1.id || a2.id == b2.id) {
            return false
        }
        val d1 = orient(b1, b2, a1)
        val d2 = orient(b1, b2, a2)
        val d3 = orient(a1, a2, b1)
        val d4 = orient(a1, a2, b2)

        return ((d1 > 1e-6 && d2 < -1e-6) || (d1 < -1e-6 && d2 > 1e-6)) &&
            ((d3 > 1e-6 && d4 < -1e-6) || (d3 < -1e-6 && d4 > 1e-6))
    }

    private fun orient(p: LandmarkNode, q: LandmarkNode, r: LandmarkNode): Double {
        return (q.normX - p.normX).toDouble() * (r.normY - p.normY).toDouble() -
            (q.normY - p.normY).toDouble() * (r.normX - p.normX).toDouble()
    }

    private fun orderedPair(i: Int, j: Int): Pair<Int, Int> = if (i < j) i to j else j to i

    private fun isConnected(nodeCount: Int, edges: Set<Pair<Int, Int>>): Boolean {
        if (nodeCount <= 1) return true
        val adj = Array(nodeCount) { mutableListOf<Int>() }
        for ((u, v) in edges) {
            adj[u].add(v)
            adj[v].add(u)
        }
        val visited = BooleanArray(nodeCount)
        val queue = ArrayDeque<Int>()
        queue.add(0)
        visited[0] = true
        var seen = 0
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            seen++
            for (next in adj[cur]) {
                if (!visited[next]) {
                    visited[next] = true
                    queue.add(next)
                }
            }
        }
        return seen == nodeCount
    }

    private fun buildNearestNeighborChain(nodes: List<LandmarkNode>, aspect: Float): List<PathEdge> {
        val sorted = nodes.sortedBy { it.normX + it.normY / aspect }
        return sorted.zipWithNext().map { (a, b) ->
            PathEdge(
                id = stableEdgeId(a.id, b.id),
                fromNodeId = minOf(a.id, b.id),
                toNodeId = maxOf(a.id, b.id)
            )
        }
    }

    private data class Pt(val index: Int, val x: Double, val y: Double)
    private data class Tri(val a: Int, val b: Int, val c: Int)

    private fun bowyerWatson(inputPoints: List<Pt>): List<Tri> {
        val minX = inputPoints.minOf { it.x }
        val maxX = inputPoints.maxOf { it.x }
        val minY = inputPoints.minOf { it.y }
        val maxY = inputPoints.maxOf { it.y }
        val dx = max(maxX - minX, 1.0)
        val dy = max(maxY - minY, 1.0)
        val deltaMax = max(dx, dy)
        val midX = (minX + maxX) * 0.5
        val midY = (minY + maxY) * 0.5

        val n = inputPoints.size
        val allPoints = inputPoints + listOf(
            Pt(n, midX - 20.0 * deltaMax, midY - deltaMax),
            Pt(n + 1, midX, midY + 20.0 * deltaMax),
            Pt(n + 2, midX + 20.0 * deltaMax, midY - deltaMax)
        )

        var triangulation = mutableListOf(Tri(n, n + 1, n + 2))

        for (p in inputPoints) {
            val badTriangles = triangulation.filter { tri ->
                isPointInCircumcircle(p, allPoints[tri.a], allPoints[tri.b], allPoints[tri.c])
            }
            val badSet = badTriangles.toSet()

            val polygon = mutableListOf<Pair<Int, Int>>()
            for (tri in badTriangles) {
                val edges = listOf(tri.a to tri.b, tri.b to tri.c, tri.c to tri.a)
                for ((u, v) in edges) {
                    val shared = badTriangles.any { other ->
                        other !== tri && hasUndirectedEdge(other, u, v)
                    }
                    if (!shared) {
                        polygon.add(u to v)
                    }
                }
            }

            triangulation = triangulation.filterNot { it in badSet }.toMutableList()
            for ((u, v) in polygon) {
                triangulation.add(Tri(u, v, p.index))
            }
        }

        return triangulation.filter { tri ->
            tri.a < n && tri.b < n && tri.c < n &&
                min(tri.a, min(tri.b, tri.c)) >= 0
        }
    }

    private fun hasUndirectedEdge(tri: Tri, u: Int, v: Int): Boolean {
        val verts = setOf(tri.a, tri.b, tri.c)
        return u in verts && v in verts
    }

    private fun isPointInCircumcircle(p: Pt, a: Pt, b: Pt, c: Pt): Boolean {
        val ax = a.x - p.x
        val ay = a.y - p.y
        val bx = b.x - p.x
        val by = b.y - p.y
        val cx = c.x - p.x
        val cy = c.y - p.y

        val orient = (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)
        val det = (ax * ax + ay * ay) * (bx * cy - cx * by) -
            (bx * bx + by * by) * (ax * cy - cx * ay) +
            (cx * cx + cy * cy) * (ax * by - bx * ay)

        return if (orient > 0.0) det > 1e-12 else det < -1e-12
    }
}
