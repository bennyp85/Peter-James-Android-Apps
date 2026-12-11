package com.webuilt.app.ui.canvas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.webuilt.app.data.local.entity.MapNodeEntity
import com.webuilt.app.domain.model.GridCell
import com.webuilt.app.ui.canvas.components.NodeCard

/**
 * Pure geometry helper to verify bottom-75% ergonomic 4x3 grid sizing across
 * 10-inch, 11-inch, and 12.1-inch (Redmi Pad 2 Pro 2560x1600) landscape tablets.
 */
data class Bottom75GridMetrics(
    val topReservedHeightDp: Float,
    val gridContainerHeightDp: Float,
    val cellWidthDp: Float,
    val cellHeightDp: Float,
    val estimatedCellWidthMm: Float,
    val estimatedCellHeightMm: Float,
    val estimatedGridHeightMm: Float
)

fun computeBottom75GridMetrics(
    viewportWidthDp: Float,
    viewportHeightDp: Float,
    horizontalPaddingDp: Float = 24f,
    verticalPaddingDp: Float = 16f,
    spacingDp: Float = 8f,
    dpiForPhysicalEstimate: Float = 249f, // Redmi Pad 2 Pro 12.1" ~249 ppi
    densityScale: Float = 1.55f
): Bottom75GridMetrics {
    val topReserved = viewportHeightDp * 0.25f
    val gridContainerHeight = viewportHeightDp * 0.75f
    val usableWidth = (viewportWidthDp - (horizontalPaddingDp * 2f) - (spacingDp * (GridCell.COLUMNS - 1)))
        .coerceAtLeast(1f)
    val usableHeight = (gridContainerHeight - (verticalPaddingDp * 2f) - (spacingDp * (GridCell.ROWS - 1)))
        .coerceAtLeast(1f)

    val cellW = usableWidth / GridCell.COLUMNS
    val cellH = usableHeight / GridCell.ROWS

    val dpToMm = (densityScale * 25.4f) / dpiForPhysicalEstimate
    return Bottom75GridMetrics(
        topReservedHeightDp = topReserved,
        gridContainerHeightDp = gridContainerHeight,
        cellWidthDp = cellW,
        cellHeightDp = cellH,
        estimatedCellWidthMm = cellW * dpToMm,
        estimatedCellHeightMm = cellH * dpToMm,
        estimatedGridHeightMm = gridContainerHeight * dpToMm
    )
}

/**
 * Ergonomic 4x3 Safe Bubble grid compressed into the bottom 75% of the viewport
 * with 8dp grid spacing.
 */
@Composable
fun CanvasGrid(
    nodesByCell: Map<GridCell, MapNodeEntity>,
    anchoredNodeId: String?,
    canvasLayoutCoordinates: () -> LayoutCoordinates?,
    onCellBoundsMeasured: (GridCell, Rect) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (row in 0 until GridCell.ROWS) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (col in 0 until GridCell.COLUMNS) {
                    val cell = GridCell(col, row)
                    val node = nodesByCell[cell]
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .onGloballyPositioned { cellCoords ->
                                val parentCoords = canvasLayoutCoordinates()
                                if (parentCoords != null && parentCoords.isAttached && cellCoords.isAttached) {
                                    val topLeft = parentCoords.localPositionOf(cellCoords, Offset.Zero)
                                    val rect = Rect(
                                        left = topLeft.x,
                                        top = topLeft.y,
                                        right = topLeft.x + cellCoords.size.width,
                                        bottom = topLeft.y + cellCoords.size.height
                                    )
                                    onCellBoundsMeasured(cell, rect)
                                }
                            }
                    ) {
                        NodeCard(
                            node = node,
                            isAnchored = node != null && node.nodeId == anchoredNodeId
                        )
                    }
                }
            }
        }
    }
}
