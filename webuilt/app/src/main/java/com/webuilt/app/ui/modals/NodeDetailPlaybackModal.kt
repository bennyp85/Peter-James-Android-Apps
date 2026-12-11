package com.webuilt.app.ui.modals

import android.net.Uri
import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import com.webuilt.app.data.local.entity.MapNodeEntity
import com.webuilt.app.domain.model.SafeBubbleIcon
import com.webuilt.app.ui.canvas.components.AmbientWaveformBadge
import com.webuilt.app.ui.canvas.components.SafeBubbleVectorIcon
import com.webuilt.app.ui.theme.LocalWeBuiltColors
import java.io.File

/**
 * Flow D: Expands tapped tile smoothly to 60% of total screen width over a
 * dimmed/blurred backdrop, auto-playing the attached voice memo via ExoPlayer.
 */
@Composable
fun NodeDetailPlaybackModal(
    node: MapNodeEntity,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalWeBuiltColors.current
    val icon = SafeBubbleIcon.fromStorageKey(node.iconType)
    val audioFile = node.audioUri?.let { File(it) }?.takeIf { it.exists() }

    var expanded by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }

    val cardScale by animateFloatAsState(
        targetValue = if (expanded) 1.0f else 0.72f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "detailZoomScale"
    )

    LaunchedEffect(Unit) {
        expanded = true
    }

    val exoPlayer = remember(node.nodeId, audioFile?.absolutePath) {
        if (audioFile == null) {
            null
        } else {
            ExoPlayer.Builder(context)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                        .build(),
                    true
                )
                .build()
                .apply {
                    volume = 1.0f
                    setMediaItem(MediaItem.fromUri(Uri.fromFile(audioFile)))
                    prepare()
                    playWhenReady = true
                }
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
        }
        exoPlayer?.addListener(listener)
        onDispose {
            exoPlayer?.removeListener(listener)
            exoPlayer?.release()
        }
    }

    val backdropModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier
            .fillMaxSize()
            .background(colors.drawerScrim)
            .blur(12.dp)
    } else {
        Modifier
            .fillMaxSize()
            .background(colors.drawerScrim)
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        // Blurred/dimmed scrim — tapping outside dismisses smoothly
        Box(
            modifier = backdropModifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
        )

        // Expanded card at 60% of total screen width — tapping card also dismisses cleanly
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.60f)
                .scale(cardScale)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            shape = RoundedCornerShape(24.dp),
            color = colors.cardSurface,
            border = BorderStroke(5.dp, colors.border),
            shadowElevation = 16.dp
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                val photoPath = node.photoUri
                if (!photoPath.isNullOrBlank() && File(photoPath).exists()) {
                    AsyncImage(
                        model = File(photoPath),
                        contentDescription = "Bedside anchor photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(260.dp)
                            .clip(RoundedCornerShape(18.dp))
                    )
                } else if (icon != null) {
                    SafeBubbleVectorIcon(
                        icon = icon,
                        tint = colors.onBackground,
                        accent = colors.accentGold,
                        modifier = Modifier.size(160.dp)
                    )
                }

                Text(
                    text = icon?.displayLabel ?: "Bedside Safe Anchor",
                    color = colors.onBackground,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                val dialoguePrompt = icon?.dialogueCue
                    ?: "Look around together—can you spot this familiar anchor right here in the room?"
                Text(
                    text = dialoguePrompt,
                    color = colors.secondaryText,
                    fontSize = 22.sp,
                    lineHeight = 30.sp,
                    textAlign = TextAlign.Center
                )

                if (exoPlayer != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (isPlaying) {
                            AmbientWaveformBadge(
                                backgroundColor = colors.buttonContainer,
                                barColor = colors.buttonContent
                            )
                        }
                        Button(
                            onClick = {
                                exoPlayer.seekTo(0L)
                                exoPlayer.playWhenReady = true
                            },
                            modifier = Modifier.height(54.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.buttonContainer,
                                contentColor = colors.buttonContent
                            )
                        ) {
                            Text(
                                text = if (isPlaying) "Listening Together..." else "Listen Again",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Tap anywhere to return to the map",
                    color = colors.secondaryText.copy(alpha = 0.8f),
                    fontSize = 17.sp
                )
            }
        }
    }
}
