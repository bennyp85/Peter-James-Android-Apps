package com.webuilt.app.ui.canvas.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.webuilt.app.data.local.entity.MapNodeEntity
import com.webuilt.app.domain.model.SafeBubbleIcon
import com.webuilt.app.ui.theme.LocalWeBuiltColors
import java.io.File

/**
 * Prominent high-contrast Safe Bubble tile with 4dp solid border, 16dp corners,
 * photo/vector preview, ambient voice waveform badge, and 0.95x anchor hold scale.
 */
@Composable
fun NodeCard(
    node: MapNodeEntity?,
    isAnchored: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalWeBuiltColors.current
    val scale by animateFloatAsState(
        targetValue = if (isAnchored) 0.95f else 1.0f,
        animationSpec = spring(stiffness = 500f),
        label = "nodeAnchorScale"
    )

    if (node == null) {
        val dashedBorderColor = colors.subtleDashedBorder
        Box(
            modifier = modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surface.copy(alpha = 0.55f))
                .drawBehind {
                    val strokeWidth = 2.5.dp.toPx()
                    drawRoundRect(
                        color = dashedBorderColor,
                        style = Stroke(
                            width = strokeWidth,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 12f), 0f)
                        ),
                        cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx())
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "+",
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
                color = colors.secondaryText.copy(alpha = 0.7f)
            )
        }
        return
    }

    val icon = SafeBubbleIcon.fromStorageKey(node.iconType)
    val borderColor = if (isAnchored) colors.haloGold else colors.border
    val borderWidth = if (isAnchored) 5.dp else 4.dp

    Surface(
        modifier = modifier
            .fillMaxSize()
            .scale(scale),
        shape = RoundedCornerShape(16.dp),
        color = colors.cardSurface,
        border = BorderStroke(borderWidth, borderColor),
        shadowElevation = if (isAnchored) 10.dp else 4.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val photoPath = node.photoUri
            if (!photoPath.isNullOrBlank() && File(photoPath).exists()) {
                AsyncImage(
                    model = File(photoPath),
                    contentDescription = icon?.displayLabel ?: "Bedside Anchor",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (icon != null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    SafeBubbleVectorIcon(
                        icon = icon,
                        tint = colors.onBackground,
                        accent = colors.accentGold,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = icon.displayLabel,
                        color = colors.onBackground,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Ambient waveform badge signifying attached voice audio
            if (!node.audioUri.isNullOrBlank()) {
                AmbientWaveformBadge(
                    backgroundColor = colors.buttonContainer,
                    barColor = colors.buttonContent,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                )
            }
        }
    }
}

@Composable
fun AmbientWaveformBadge(
    backgroundColor: Color,
    barColor: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "waveformBadge")
    val pulse by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "waveformPulse"
    )

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(backgroundColor.copy(alpha = 0.9f))
            .border(1.5.dp, barColor.copy(alpha = 0.6f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        val heights = listOf(8.dp, 14.dp * pulse + 4.dp, 10.dp, 16.dp * (1.2f - pulse * 0.4f))
        for (h in heights) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(h)
                    .clip(CircleShape)
                    .background(barColor)
            )
        }
    }
}

/**
 * High-contrast geometric vector symbols for the 6 bedside Safe Bubble anchors.
 */
@Composable
fun SafeBubbleVectorIcon(
    icon: SafeBubbleIcon,
    tint: Color,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (icon) {
            SafeBubbleIcon.BED -> {
                // Bed frame, headboard, pillow
                drawLine(tint, Offset(w * 0.1f, h * 0.28f), Offset(w * 0.1f, h * 0.8f), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.9f, h * 0.48f), Offset(w * 0.9f, h * 0.8f), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.1f, h * 0.65f), Offset(w * 0.9f, h * 0.65f), stroke.width, StrokeCap.Round)
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(w * 0.18f, h * 0.42f),
                    size = Size(w * 0.22f, h * 0.16f),
                    cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.43f, h * 0.46f),
                    size = Size(w * 0.42f, h * 0.14f),
                    cornerRadius = CornerRadius(w * 0.05f, w * 0.05f),
                    style = stroke
                )
            }

            SafeBubbleIcon.WINDOW -> {
                // 4-pane daylight window with sun circle
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.14f, h * 0.14f),
                    size = Size(w * 0.72f, h * 0.72f),
                    cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
                    style = stroke
                )
                drawLine(tint, Offset(w * 0.5f, h * 0.14f), Offset(w * 0.5f, h * 0.86f), stroke.width * 0.8f)
                drawLine(tint, Offset(w * 0.14f, h * 0.5f), Offset(w * 0.86f, h * 0.5f), stroke.width * 0.8f)
                drawCircle(color = accent, radius = w * 0.09f, center = Offset(w * 0.34f, h * 0.33f))
            }

            SafeBubbleIcon.WATER_JUG -> {
                // Bedside pitcher / jug with handle and water wave
                val body = Path().apply {
                    moveTo(w * 0.32f, h * 0.2f)
                    lineTo(w * 0.64f, h * 0.2f)
                    lineTo(w * 0.70f, h * 0.84f)
                    lineTo(w * 0.26f, h * 0.84f)
                    close()
                }
                drawPath(body, color = tint, style = stroke)
                drawArc(
                    color = tint,
                    startAngle = -90f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(w * 0.56f, h * 0.30f),
                    size = Size(w * 0.24f, h * 0.32f),
                    style = stroke
                )
                drawLine(accent, Offset(w * 0.32f, h * 0.58f), Offset(w * 0.64f, h * 0.58f), stroke.width, StrokeCap.Round)
            }

            SafeBubbleIcon.CURTAIN -> {
                // Curtain rod and pleated drape panels
                drawLine(tint, Offset(w * 0.1f, h * 0.18f), Offset(w * 0.9f, h * 0.18f), stroke.width, StrokeCap.Round)
                val leftDrape = Path().apply {
                    moveTo(w * 0.18f, h * 0.22f)
                    lineTo(w * 0.44f, h * 0.22f)
                    quadraticTo(w * 0.34f, h * 0.55f, w * 0.24f, h * 0.84f)
                    lineTo(w * 0.18f, h * 0.84f)
                    close()
                }
                val rightDrape = Path().apply {
                    moveTo(w * 0.56f, h * 0.22f)
                    lineTo(w * 0.82f, h * 0.22f)
                    lineTo(w * 0.82f, h * 0.84f)
                    lineTo(w * 0.76f, h * 0.84f)
                    quadraticTo(w * 0.66f, h * 0.55f, w * 0.56f, h * 0.22f)
                    close()
                }
                drawPath(leftDrape, color = accent, style = stroke)
                drawPath(rightDrape, color = tint, style = stroke)
            }

            SafeBubbleIcon.FAMILY -> {
                // Nightstand picture frame with heart/figures
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.16f, h * 0.16f),
                    size = Size(w * 0.68f, h * 0.68f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                    style = stroke
                )
                drawCircle(color = accent, radius = w * 0.09f, center = Offset(w * 0.39f, h * 0.40f))
                drawCircle(color = accent, radius = w * 0.08f, center = Offset(w * 0.61f, h * 0.42f))
                drawArc(
                    color = tint,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(w * 0.27f, h * 0.54f),
                    size = Size(w * 0.24f, h * 0.24f),
                    style = stroke
                )
                drawArc(
                    color = tint,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(w * 0.49f, h * 0.56f),
                    size = Size(w * 0.24f, h * 0.22f),
                    style = stroke
                )
            }

            SafeBubbleIcon.CLOCK -> {
                // High-contrast wall clock face
                drawCircle(
                    color = tint,
                    radius = w * 0.38f,
                    center = Offset(w * 0.5f, h * 0.5f),
                    style = stroke
                )
                drawLine(tint, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.5f, h * 0.26f), stroke.width, StrokeCap.Round)
                drawLine(accent, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.70f, h * 0.50f), stroke.width, StrokeCap.Round)
                drawCircle(color = accent, radius = w * 0.05f, center = Offset(w * 0.5f, h * 0.5f))
            }
        }
    }
}
