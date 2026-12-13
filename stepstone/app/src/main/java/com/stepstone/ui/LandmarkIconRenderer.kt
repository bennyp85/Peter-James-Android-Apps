package com.stepstone.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.stepstone.core.model.LandmarkIconType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders non-text physical bedside landmark icons using strict 2-fold or 4-fold radial symmetry
 * so neither the patient nor the volunteer experiences upside-down orientation bias across the table.
 */
object LandmarkIconRenderer {

    fun DrawScope.drawLandmarkIcon(
        type: LandmarkIconType,
        center: Offset,
        radiusPx: Float,
        tint: Color
    ) {
        val strokeWidth = (radiusPx * 0.11f).coerceAtLeast(2.2f)
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val r = radiusPx * 0.66f

        when (type) {
            LandmarkIconType.WINDOW -> drawWindow(center, r, stroke, tint)
            LandmarkIconType.CEILING_LIGHT -> drawCeilingLight(center, r, stroke, strokeWidth, tint)
            LandmarkIconType.CURTAIN -> drawCurtain(center, r, stroke, tint)
            LandmarkIconType.CLOCK -> drawClock(center, r, stroke, strokeWidth, tint)
            LandmarkIconType.FOOTBOARD -> drawFootboard(center, r, stroke, strokeWidth, tint)
            LandmarkIconType.DOOR -> drawDoor(center, r, stroke, strokeWidth, tint)
        }
    }

    /** 4-fold symmetric 4-pane window frame. */
    private fun DrawScope.drawWindow(center: Offset, r: Float, stroke: Stroke, tint: Color) {
        val topLeft = Offset(center.x - r, center.y - r)
        drawRoundRect(
            color = tint,
            topLeft = topLeft,
            size = Size(r * 2f, r * 2f),
            cornerRadius = CornerRadius(r * 0.18f, r * 0.18f),
            style = stroke
        )
        drawLine(
            color = tint,
            start = Offset(center.x - r, center.y),
            end = Offset(center.x + r, center.y),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(center.x, center.y - r),
            end = Offset(center.x, center.y + r),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round
        )
    }

    /** 8-ray radial ceiling lamp with warm central disc (complete rotational symmetry). */
    private fun DrawScope.drawCeilingLight(
        center: Offset,
        r: Float,
        stroke: Stroke,
        strokeWidth: Float,
        tint: Color
    ) {
        drawCircle(
            color = tint,
            radius = r * 0.42f,
            center = center,
            style = stroke
        )
        drawCircle(
            color = tint,
            radius = r * 0.16f,
            center = center
        )
        for (i in 0 until 8) {
            val angle = (i * PI / 4.0).toFloat()
            val inner = r * 0.64f
            val outer = r * 0.98f
            drawLine(
                color = tint,
                start = Offset(center.x + cos(angle) * inner, center.y + sin(angle) * inner),
                end = Offset(center.x + cos(angle) * outer, center.y + sin(angle) * outer),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }
    }

    /** 2-fold symmetric hospital privacy curtain drapes & central vertical parting. */
    private fun DrawScope.drawCurtain(center: Offset, r: Float, stroke: Stroke, tint: Color) {
        // Horizontal rail at top & mirrored rail at bottom for strict 2-fold symmetry
        drawLine(
            color = tint,
            start = Offset(center.x - r, center.y - r * 0.82f),
            end = Offset(center.x + r, center.y - r * 0.82f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(center.x - r, center.y + r * 0.82f),
            end = Offset(center.x + r, center.y + r * 0.82f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round
        )
        // Symmetrical pleated waves
        for (xFactor in listOf(-0.68f, -0.24f, 0.24f, 0.68f)) {
            val x = center.x + r * xFactor
            val path = Path().apply {
                moveTo(x, center.y - r * 0.78f)
                cubicTo(
                    x - r * 0.14f, center.y - r * 0.25f,
                    x + r * 0.14f, center.y + r * 0.25f,
                    x, center.y + r * 0.78f
                )
            }
            drawPath(path = path, color = tint, style = stroke)
        }
    }

    /** Radial clock face with 12/3/6/9 ticks and symmetric quarter-hour hands. */
    private fun DrawScope.drawClock(
        center: Offset,
        r: Float,
        stroke: Stroke,
        strokeWidth: Float,
        tint: Color
    ) {
        drawCircle(
            color = tint,
            radius = r * 0.92f,
            center = center,
            style = stroke
        )
        for (i in 0 until 4) {
            val angle = (i * PI / 2.0).toFloat()
            drawLine(
                color = tint,
                start = Offset(center.x + cos(angle) * r * 0.68f, center.y + sin(angle) * r * 0.68f),
                end = Offset(center.x + cos(angle) * r * 0.86f, center.y + sin(angle) * r * 0.86f),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }
        // Central pivot + balanced 90-degree hands
        drawCircle(color = tint, radius = strokeWidth * 0.7f, center = center)
        drawLine(
            color = tint,
            start = center,
            end = Offset(center.x, center.y - r * 0.48f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = center,
            end = Offset(center.x + r * 0.36f, center.y),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
    }

    /** 2-fold symmetric hospital bed footboard rail & vertical spindles. */
    private fun DrawScope.drawFootboard(
        center: Offset,
        r: Float,
        stroke: Stroke,
        strokeWidth: Float,
        tint: Color
    ) {
        val left = center.x - r * 0.92f
        val right = center.x + r * 0.92f
        val top = center.y - r * 0.56f
        val bottom = center.y + r * 0.56f

        drawRoundRect(
            color = tint,
            topLeft = Offset(left, top),
            size = Size(right - left, bottom - top),
            cornerRadius = CornerRadius(r * 0.24f, r * 0.24f),
            style = stroke
        )
        for (xFrac in listOf(-0.46f, 0f, 0.46f)) {
            val x = center.x + r * xFrac
            drawLine(
                color = tint,
                start = Offset(x, top + strokeWidth * 0.5f),
                end = Offset(x, bottom - strokeWidth * 0.5f),
                strokeWidth = strokeWidth * 0.85f,
                cap = StrokeCap.Round
            )
        }
    }

    /** 2-fold symmetric doorway portal with mirrored center latch points. */
    private fun DrawScope.drawDoor(
        center: Offset,
        r: Float,
        stroke: Stroke,
        strokeWidth: Float,
        tint: Color
    ) {
        val w = r * 1.18f
        val h = r * 1.72f
        drawRoundRect(
            color = tint,
            topLeft = Offset(center.x - w * 0.5f, center.y - h * 0.5f),
            size = Size(w, h),
            cornerRadius = CornerRadius(r * 0.14f, r * 0.14f),
            style = stroke
        )
        // Symmetrical inset panels (top & bottom)
        val panelW = w * 0.58f
        val panelH = h * 0.28f
        drawRoundRect(
            color = tint,
            topLeft = Offset(center.x - panelW * 0.5f, center.y - h * 0.36f),
            size = Size(panelW, panelH),
            cornerRadius = CornerRadius(r * 0.06f, r * 0.06f),
            style = Stroke(width = strokeWidth * 0.72f)
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(center.x - panelW * 0.5f, center.y + h * 0.08f),
            size = Size(panelW, panelH),
            cornerRadius = CornerRadius(r * 0.06f, r * 0.06f),
            style = Stroke(width = strokeWidth * 0.72f)
        )
        // Mirrored handles
        drawCircle(color = tint, radius = strokeWidth * 0.6f, center = Offset(center.x + w * 0.30f, center.y))
        drawCircle(color = tint, radius = strokeWidth * 0.6f, center = Offset(center.x - w * 0.30f, center.y))
    }
}
