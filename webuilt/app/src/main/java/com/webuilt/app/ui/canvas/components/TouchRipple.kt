package com.webuilt.app.ui.canvas.components

import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.webuilt.app.ui.theme.LocalWeBuiltColors

/**
 * Expanding warm golden visual halo ripple rendered on Compose Canvas around
 * the held anchor node (replacing physical tablet vibration motors).
 */
@Composable
fun AnchorHaloRipple(
    anchorCenter: Offset?,
    modifier: Modifier = Modifier
) {
    if (anchorCenter == null) return

    val colors = LocalWeBuiltColors.current
    val infiniteTransition = rememberInfiniteTransition(label = "anchorHalo")
    val phase1 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "haloPhase1"
    )
    val phase2 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, delayMillis = 700, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "haloPhase2"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val baseRadius = 56.dp.toPx()
        val maxExpand = 78.dp.toPx()
        val strokePx = 4.dp.toPx()

        for (phase in listOf(phase1, phase2)) {
            val radius = baseRadius + (maxExpand * phase)
            val alpha = (1f - phase).coerceIn(0f, 1f) * 0.7f
            drawCircle(
                color = colors.haloGold.copy(alpha = alpha),
                radius = radius,
                center = anchorCenter,
                style = Stroke(width = strokePx)
            )
        }
    }
}

/**
 * Expanding ring pulse in the top-left 48dp caregiver access corner during the 3000ms hold.
 */
@Composable
fun CaregiverHoldRing(
    progress: Float,
    modifier: Modifier = Modifier
) {
    if (progress <= 0f) return
    val colors = LocalWeBuiltColors.current
    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = (size.minDimension / 2f) * (0.4f + 0.55f * progress.coerceIn(0f, 1f))
        drawCircle(
            color = colors.accentGold.copy(alpha = 0.25f + 0.55f * progress),
            radius = radius,
            center = center,
            style = Stroke(width = 3.dp.toPx())
        )
    }
}
