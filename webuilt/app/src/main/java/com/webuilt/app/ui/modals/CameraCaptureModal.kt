package com.webuilt.app.ui.modals

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.webuilt.app.data.media.MediaFileManager
import com.webuilt.app.domain.model.GridCell
import com.webuilt.app.ui.theme.LocalWeBuiltColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun CameraCaptureModal(
    sessionId: String,
    cell: GridCell,
    mediaFileManager: MediaFileManager,
    onPhotoSaved: (String) -> Unit,
    onSwitchToIcons: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val colors = LocalWeBuiltColors.current
    val scope = rememberCoroutineScope()

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDenied by remember { mutableStateOf(false) }
    var isCapturing by remember { mutableStateOf(false) }
    var isFrozenFlash by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        if (!granted) permissionDenied = true
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    DisposableEffect(hasPermission, lifecycleOwner) {
        if (hasPermission) {
            val future = ProcessCameraProvider.getInstance(context)
            val executor = ContextCompat.getMainExecutor(context)
            future.addListener({
                try {
                    val provider = future.get()
                    cameraProviderRef = provider
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    provider.unbindAll()
                    provider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        imageCapture
                    )
                } catch (_: Exception) {
                    cameraError = "Camera preview is unavailable on this device."
                }
            }, executor)
        }

        onDispose {
            try {
                cameraProviderRef?.unbindAll()
            } catch (_: Exception) {
            }
        }
    }

    fun triggerCapture() {
        if (!hasPermission || isCapturing || cameraError != null) return
        isCapturing = true
        isFrozenFlash = true

        val tempFile = mediaFileManager.createTempCaptureFile()
        val destFile = mediaFileManager.photoFileForNode(sessionId, cell.x, cell.y)
        val outputOptions = ImageCapture.OutputFileOptions.Builder(tempFile).build()

        imageCapture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    scope.launch {
                        try {
                            val saved = mediaFileManager.saveSquareCroppedJpeg(tempFile, destFile)
                            delay(220L)
                            onPhotoSaved(saved.absolutePath)
                        } catch (_: Exception) {
                            tempFile.delete()
                            isCapturing = false
                            isFrozenFlash = false
                            cameraError = "Could not process photo. Try again or pick an icon."
                        }
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    tempFile.delete()
                    isCapturing = false
                    isFrozenFlash = false
                    cameraError = "Could not capture photo. Try tapping again or pick an icon."
                }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.drawerScrim)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (hasPermission && cameraError == null) {
                    triggerCapture()
                }
            }
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(0.92f),
            shape = RoundedCornerShape(24.dp),
            color = colors.background,
            border = BorderStroke(4.dp, colors.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (isCapturing) "Holding Snapshot..." else "Tap Anywhere on Screen to Capture",
                    color = colors.onBackground,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Volunteer aims the tablet • Patient taps anywhere to snap",
                    color = colors.secondaryText,
                    fontSize = 18.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        !hasPermission && permissionDenied -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Text(
                                    text = "Camera permission is needed to take a bedside photo, or you can use a calm symbolic icon instead.",
                                    color = colors.onBackground,
                                    fontSize = 22.sp,
                                    textAlign = TextAlign.Center
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    Button(
                                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                        modifier = Modifier.height(64.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colors.buttonContainer,
                                            contentColor = colors.buttonContent
                                        )
                                    ) {
                                        Text("Allow Camera", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = onSwitchToIcons,
                                        modifier = Modifier.height(64.dp),
                                        border = BorderStroke(3.dp, colors.border)
                                    ) {
                                        Text("Use Symbolic Icon", color = colors.onBackground, fontSize = 20.sp)
                                    }
                                }
                            }
                        }

                        cameraError != null -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Text(
                                    text = cameraError ?: "Camera unavailable",
                                    color = colors.onBackground,
                                    fontSize = 22.sp,
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = onSwitchToIcons,
                                    modifier = Modifier.height(64.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.buttonContainer,
                                        contentColor = colors.buttonContent
                                    )
                                ) {
                                    Text("Choose Symbolic Icon", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        hasPermission -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(20.dp))
                                    .border(4.dp, colors.accentGold, RoundedCornerShape(20.dp))
                                    .clickable { triggerCapture() }
                            ) {
                                AndroidView(
                                    factory = { previewView },
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (isFrozenFlash) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color.White.copy(alpha = 0.45f))
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hasPermission && cameraError == null) {
                        Button(
                            onClick = { triggerCapture() },
                            enabled = !isCapturing,
                            modifier = Modifier
                                .width(280.dp)
                                .height(64.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.buttonContainer,
                                contentColor = colors.buttonContent
                            )
                        ) {
                            Text(
                                text = if (isCapturing) "Saving..." else "Capture Photo",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .width(200.dp)
                            .height(64.dp),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(2.5.dp, colors.border)
                    ) {
                        Text(
                            text = "Back",
                            color = colors.onBackground,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
