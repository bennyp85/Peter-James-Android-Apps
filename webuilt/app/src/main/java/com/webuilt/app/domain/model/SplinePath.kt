package com.webuilt.app.domain.model

data class SplinePath(
    val pathId: String,
    val startNodeId: String,
    val endNodeId: String,
    val normalizedPoints: List<ConnectionPoint>,
    val isNewlyLatched: Boolean = false
)
