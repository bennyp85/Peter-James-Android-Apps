package com.webuilt.app.ui.modals

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.webuilt.app.data.media.AudioRecordManager
import com.webuilt.app.data.media.AudioRecordResult
import com.webuilt.app.data.media.MediaFileManager
import com.webuilt.app.domain.model.GridCell
import com.webuilt.app.domain.model.SafeBubbleIcon
import com.webuilt.app.ui.canvas.components.SafeBubbleVectorIcon
import com.webuilt.app.ui.theme.LocalWeBuiltColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

@Composable
fun AudioTagModal(
    sessionId: String,
    cell: GridCell,
    photoUri: String?,
    iconType: SafeBubbleIcon?,
    mediaFileManager: MediaFileManager,
    onComplete: (audioUri: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalWeBuiltColors.current
    val audioRecorder = remember { AudioRecordManager(context) }

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var isRecording by remember { mutableStateOf(false) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var promptMessage by remember {
        mutableStateOf("Press and hold the microphone button while speaking together (1 to 5 seconds)")
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        if (!granted) {
            promptMessage = "Microphone permission was declined. You can allow it or save without voice."
        }
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            audioRecorder.cancelRecording()
        }
    }

    // Pulsating animation for the 160dp circular microphone button
    val infiniteTransition = rememberInfiniteTransition(label = "micPulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = if (isRecording) 1.18f else 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isRecording) 550 else 1200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "micRingScale"
    )

    fun finishStopRecording() {
        isRecording = false
        when (val res = audioRecorder.stopRecording(minDurationMs = 1000L)) {
            is AudioRecordResult.Success -> {
                onComplete(res.file.absolutePath)
            }

            is AudioRecordResult.TooShort -> {
                elapsedMs = 0L
                promptMessage = "Hold to talk together — keep holding for at least 1 second"
            }

            is AudioRecordResult.Error -> {
                elapsedMs = 0L
                promptMessage = "Hold to talk together, or tap Save Without Voice below"
            }
        }
    }

    // Auto-commit at 5.0 seconds
    LaunchedEffect(isRecording) {
        if (isRecording) {
            val started = System.currentTimeMillis()
            while (isRecording) {
                elapsedMs = System.currentTimeMillis() - started
                if (elapsedMs >= 5000L) {
                    finishStopRecording()
                    break
                }
                delay(40L)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.drawerScrim)
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.80f),
            shape = RoundedCornerShape(24.dp),
            color = colors.background,
            border = BorderStroke(4.dp, colors.border),
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Text(
                    text = "Name This Anchor Together",
                    color = colors.onBackground,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(28.dp)
                ) {
                    // Anchor preview thumbnail
                    Surface(
                        modifier = Modifier.size(140.dp),
                        shape = RoundedCornerShape(18.dp),
                        color = colors.cardSurface,
                        border = BorderStroke(3.5.dp, colors.border)
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!photoUri.isNullOrBlank() && File(photoUri).exists()) {
                                AsyncImage(
                                    model = File(photoUri),
                                    contentDescription = "Captured anchor preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else if (iconType != null) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    SafeBubbleVectorIcon(
                                        icon = iconType,
                                        tint = colors.onBackground,
                                        accent = colors.accentGold,
                                        modifier = Modifier.size(64.dp)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = iconType.displayLabel,
                                        color = colors.onBackground,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // Large 160dp circular hold-to-record microphone button with pulsating ring
                    Box(
                        modifier = Modifier.size(200.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val ringColor = if (isRecording) colors.lanternGlow else colors.accentGold
                        val progress = (elapsedMs / 5000f).coerceIn(0f, 1f)

                        Canvas(
                            modifier = Modifier
                                .size(190.dp)
                                .scale(pulseScale)
                        ) {
                            drawCircle(
                                color = ringColor.copy(alpha = if (isRecording) 0.45f else 0.25f),
                                style = Stroke(width = 6.dp.toPx())
                            )
                            if (isRecording && progress > 0f) {
                                drawArc(
                                    color = colors.accentGold,
                                    startAngle = -90f,
                                    sweepAngle = 360f * progress,
                                    useCenter = false,
                                    style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(160.dp)
                                .clip(CircleShape)
                                .background(if (isRecording) colors.accentGold else colors.buttonContainer)
                                .pointerInput(hasPermission) {
                                    if (!hasPermission) return@pointerInput
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        val pointerId = down.id
                                        val outFile = mediaFileManager.audioFileForNode(
                                            sessionId = sessionId,
                                            gridX = cell.x,
                                            gridY = cell.y
                                        )
                                        if (audioRecorder.startRecording(outFile)) {
                                            elapsedMs = 0L
                                            isRecording = true
                                            promptMessage = "Listening together... release when finished"

                                            while (isRecording) {
                                                val event = withTimeoutOrNull(60L) {
                                                    awaitPointerEvent()
                                                }
                                                if (event != null) {
                                                    val change = event.changes.firstOrNull { it.id == pointerId }
                                                    if (change == null || !change.pressed) {
                                                        if (isRecording) {
                                                            finishStopRecording()
                                                        }
                                                        break
                                                    }
                                                }
                                            }
                                        } else {
                                            promptMessage = "Microphone unavailable right now. You can save without voice."
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            val label = when {
                                !hasPermission -> "Allow\nMic"
                                isRecording -> String.format("%.1fs", elapsedMs / 1000f)
                                else -> "Hold to\nTalk"
                            }
                            Text(
                                text = label,
                                color = colors.buttonContent,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                Text(
                    text = promptMessage,
                    color = if (isRecording) colors.accentGold else colors.onBackground,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!hasPermission) {
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                            modifier = Modifier.height(58.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.buttonContainer,
                                contentColor = colors.buttonContent
                            )
                        ) {
                            Text("Allow Microphone", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedButton(
                        onClick = { onComplete(null) },
                        modifier = Modifier.height(58.dp),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(2.5.dp, colors.border)
                    ) {
                        Text(
                            text = "Save Without Voice",
                            color = colors.onBackground,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .width(150.dp)
                            .height(58.dp),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(2.dp, colors.subtleDashedBorder)
                    ) {
                        Text(
                            text = "Back",
                            color = colors.secondaryText,
                            fontSize = 18.sp
                        )
                    }
                }
            }
        }
    }
}
