package com.stepstone.core.graph

import com.stepstone.core.model.LandmarkNode
import com.stepstone.core.model.PathEdge
import com.stepstone.core.model.Player

data class WinChainResult(
    val winner: Player,
    val winningNodeIds: Set<String>,
    val winningEdgeIds: Set<String>
)

/**
 * Evaluates 3-node contiguous chain wins, stalemate draws, and eligible edge placements.
 */
object ChainWinEvaluator {

    const val WIN_CHAIN_LENGTH = 3

    /**
     * Checks if [player] owns a contiguous connected component of >= 3 [LandmarkNode]s
     * linked via [PathEdge]s also owned by [player].
     */
    fun findWinningChain(
        player: Player,
        nodes: List<LandmarkNode>,
        edges: List<PathEdge>
    ): WinChainResult? {
        val ownedNodeIds = nodes.asSequence()
            .filter { it.owner == player }
            .map { it.id }
            .toSet()

        if (ownedNodeIds.size < WIN_CHAIN_LENGTH) return null

        val ownedEdges = edges.filter { edge ->
            edge.owner == player &&
                edge.fromNodeId in ownedNodeIds &&
                edge.toNodeId in ownedNodeIds
        }

        val adj = ownedNodeIds.associateWith { mutableListOf<PathEdge>() }
        for (edge in ownedEdges) {
            adj[edge.fromNodeId]?.add(edge)
            adj[edge.toNodeId]?.add(edge)
        }

        val visited = mutableSetOf<String>()
        for (startId in ownedNodeIds) {
            if (startId in visited) continue

            val compNodes = mutableSetOf<String>()
            val compEdges = mutableSetOf<String>()
            val queue = ArrayDeque<String>()
            queue.add(startId)
            visited.add(startId)

            while (queue.isNotEmpty()) {
                val cur = queue.removeFirst()
                compNodes.add(cur)
                for (edge in adj[cur].orEmpty()) {
                    compEdges.add(edge.id)
                    val next = if (edge.fromNodeId == cur) edge.toNodeId else edge.fromNodeId
                    if (next !in visited) {
                        visited.add(next)
                        queue.add(next)
                    }
                }
            }

            if (compNodes.size >= WIN_CHAIN_LENGTH) {
                return WinChainResult(
                    winner = player,
                    winningNodeIds = compNodes,
                    winningEdgeIds = compEdges
                )
            }
        }

        return null
    }

    /**
     * Returns true iff neither player can possibly complete a contiguous 3-node chain
     * using their already owned nodes/edges plus any remaining unclaimed nodes/edges.
     */
    fun isStalemateDraw(
        nodes: List<LandmarkNode>,
        edges: List<PathEdge>
    ): Boolean {
        return !canPlayerPotentiallyWin(Player.PATIENT, nodes, edges) &&
            !canPlayerPotentiallyWin(Player.VOLUNTEER, nodes, edges)
    }

    fun canPlayerPotentiallyWin(
        player: Player,
        nodes: List<LandmarkNode>,
        edges: List<PathEdge>
    ): Boolean {
        val optimisticNodeIds = nodes.asSequence()
            .filter { it.owner == player || it.owner == null }
            .map { it.id }
            .toSet()

        if (optimisticNodeIds.size < WIN_CHAIN_LENGTH) return false

        val adj = optimisticNodeIds.associateWith { mutableListOf<String>() }
        for (edge in edges) {
            if ((edge.owner == player || edge.owner == null) &&
                edge.fromNodeId in optimisticNodeIds &&
                edge.toNodeId in optimisticNodeIds
            ) {
                adj[edge.fromNodeId]?.add(edge.toNodeId)
                adj[edge.toNodeId]?.add(edge.fromNodeId)
            }
        }

        val visited = mutableSetOf<String>()
        for (startId in optimisticNodeIds) {
            if (startId in visited) continue
            var compSize = 0
            val queue = ArrayDeque<String>()
            queue.add(startId)
            visited.add(startId)

            while (queue.isNotEmpty()) {
                val cur = queue.removeFirst()
                compSize++
                if (compSize >= WIN_CHAIN_LENGTH) return true
                for (next in adj[cur].orEmpty()) {
                    if (next !in visited) {
                        visited.add(next)
                        queue.add(next)
                    }
                }
            }
        }
        return false
    }

    /**
     * Returns edge IDs eligible for stone placement by [player].
     *
     * Spec Flow C: Any unclaimed edge connected to at least one node already claimed by [player],
     * or any unclaimed edge on the board if [player] has not claimed any nodes yet.
     */
    fun eligibleEdgesForPlayer(
        player: Player,
        nodes: List<LandmarkNode>,
        edges: List<PathEdge>
    ): Set<String> {
        val ownedNodeIds = nodes.asSequence()
            .filter { it.owner == player }
            .map { it.id }
            .toSet()

        return edges.asSequence()
            .filter { edge ->
                edge.owner == null && (
                    ownedNodeIds.isEmpty() ||
                        edge.fromNodeId in ownedNodeIds ||
                        edge.toNodeId in ownedNodeIds
                    )
            }
            .map { it.id }
            .toSet()
    }
}
