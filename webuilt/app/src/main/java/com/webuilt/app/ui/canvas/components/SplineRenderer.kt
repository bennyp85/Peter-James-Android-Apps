package com.webuilt.app.ui.canvas.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.webuilt.app.domain.model.ConnectionPoint
import com.webuilt.app.domain.model.SplinePath
import com.webuilt.app.ui.theme.LocalWeBuiltColors
import com.webuilt.app.util.SplineInterpolator
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Renders persisted stepping-stone paths with glowing lantern blooms along the Catmull-Rom spline,
 * as well as the live co-op drag curve with 8dp-18dp pressure-modulated thickness.
 */
@Composable
fun SplineRenderer(
    paths: List<SplinePath>,
    activeDragPoints: List<ConnectionPoint>,
    canvasSize: IntSize,
    modifier: Modifier = Modifier
) {
    if (canvasSize.width <= 0 || canvasSize.height <= 0) return

    val colors = LocalWeBuiltColors.current
    val infiniteTransition = rememberInfiniteTransition(label = "lanternPulse")
    val lanternPulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "lanternScale"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // 1. Render committed co-op stepping-stone paths with lantern blooms
        for (splinePath in paths) {
            val rawOffsets = splinePath.normalizedPoints.map { pt ->
                Offset(pt.x * w, pt.y * h)
            }
            if (rawOffsets.size < 2) continue

            val decimated = SplineInterpolator.decimateTremorPoints(rawOffsets, minDistancePx = 12f)
            val smoothed = SplineInterpolator.computeSpline(decimated, subdivisions = 12)
            if (smoothed.size < 2) continue

            val path = Path().apply {
                moveTo(smoothed.first().x, smoothed.first().y)
                for (i in 1 until smoothed.size) {
                    lineTo(smoothed[i].x, smoothed[i].y)
                }
            }

            // Soft outer aura glow
            drawPath(
                path = path,
                color = colors.lanternGlow.copy(alpha = 0.28f),
                style = Stroke(
                    width = 20.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            // Main luminous path spine
            drawPath(
                path = path,
                color = colors.pathStroke.copy(alpha = 0.85f),
                style = Stroke(
                    width = 8.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            // Stepping-stones & glowing lantern blooms spaced along arc length
            val stoneSpacingPx = 56.dp.toPx()
            val branchOffsetPx = 24.dp.toPx()
            var accumulated = 0f
            var stoneIndex = 0

            for (i in 1 until smoothed.size) {
                val pPrev = smoothed[i - 1]
                val pCurr = smoothed[i]
                val segLen = hypot(pCurr.x - pPrev.x, pCurr.y - pPrev.y)
                accumulated += segLen
                if (accumulated >= stoneSpacingPx) {
                    accumulated = 0f
                    stoneIndex++

                    // Illuminated stepping-stone bead
                    drawCircle(
                        color = colors.cardSurface,
                        radius = 7.dp.toPx(),
                        center = pCurr
                    )
                    drawCircle(
                        color = colors.accentGold,
                        radius = 5.dp.toPx(),
                        center = pCurr
                    )

                    // Alternating lantern bloom branching off the spline
                    if (stoneIndex % 2 == 0) {
                        val angle = atan2(pCurr.y - pPrev.y, pCurr.x - pPrev.x)
                        val side = if ((stoneIndex / 2) % 2 == 0) 1f else -1f
                        val normalAngle = angle + side * (Math.PI.toFloat() / 2f)
                        val bloomCenter = Offset(
                            x = pCurr.x + cos(normalAngle) * branchOffsetPx,
                            y = pCurr.y + sin(normalAngle) * branchOffsetPx
                        )

                        drawLine(
                            color = colors.pathStroke.copy(alpha = 0.65f),
                            start = pCurr,
                            end = bloomCenter,
                            strokeWidth = 3.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawCircle(
                            color = colors.lanternGlow.copy(alpha = 0.35f),
                            radius = 16.dp.toPx() * lanternPulse,
                            center = bloomCenter
                        )
                        drawCircle(
                            color = colors.lanternGlow,
                            radius = 7.dp.toPx() * lanternPulse,
                            center = bloomCenter
                        )
                    }
                }
            }
        }

        // 2. Render live in-progress co-op drag curve (8dp..18dp pressure modulated)
        if (activeDragPoints.size >= 2) {
            val rawOffsets = activeDragPoints.map { Offset(it.x * w, it.y * h) }
            val decimated = SplineInterpolator.decimateTremorPoints(rawOffsets, minDistancePx = 10f)
            val smoothed = SplineInterpolator.computeSpline(decimated, subdivisions = 8)

            // Map smoothed segments back to nearest normalized pressures
            for (i in 1 until smoothed.size) {
                val pStart = smoothed[i - 1]
                val pEnd = smoothed[i]
                val progress = i.toFloat() / smoothed.size.toFloat()
                val ptIdx = ((activeDragPoints.size - 1) * progress).toInt()
                    .coerceIn(0, activeDragPoints.lastIndex)
                val pressure = activeDragPoints[ptIdx].pressure.coerceIn(0.1f, 1.0f)
                val strokeDp = 8f + (10f * pressure) // 8dp to 18dp

                drawLine(
                    color = colors.lanternGlow.copy(alpha = 0.30f),
                    start = pStart,
                    end = pEnd,
                    strokeWidth = (strokeDp + 10f).dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = colors.pathStroke.copy(alpha = 0.92f),
                    start = pStart,
                    end = pEnd,
                    strokeWidth = strokeDp.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
