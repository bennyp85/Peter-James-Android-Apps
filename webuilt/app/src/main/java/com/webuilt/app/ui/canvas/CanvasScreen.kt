package com.webuilt.app.ui.canvas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.webuilt.app.domain.model.GridCell
import com.webuilt.app.ui.canvas.components.AnchorHaloRipple
import com.webuilt.app.ui.canvas.components.CaregiverHoldRing
import com.webuilt.app.ui.canvas.components.SplineRenderer
import com.webuilt.app.ui.canvas.gestures.detectCoOpPathGesture
import com.webuilt.app.ui.drawer.VolunteerDrawerSheet
import com.webuilt.app.ui.modals.AudioTagModal
import com.webuilt.app.ui.modals.CameraCaptureModal
import com.webuilt.app.ui.modals.IconPickerModal
import com.webuilt.app.ui.modals.NodeDetailPlaybackModal
import com.webuilt.app.ui.theme.LocalWeBuiltColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun CanvasScreen(
    viewModel: CanvasViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LocalWeBuiltColors.current

    var currentTimeLabel by remember { mutableStateOf(formatBedsideTime()) }
    LaunchedEffect(Unit) {
        while (true) {
            currentTimeLabel = formatBedsideTime()
            delay(15_000L)
        }
    }

    val cellBounds = remember { mutableStateMapOf<GridCell, Rect>() }
    var interactiveCanvasCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var interactiveCanvasSize by remember { mutableStateOf(IntSize.Zero) }
    var caregiverHoldProgress by remember { mutableFloatStateOf(0f) }

    val latestUiState by rememberUpdatedState(uiState)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        val topZoneHeight = maxHeight * 0.25f
        val bottomGridHeight = maxHeight * 0.75f

        Column(modifier = Modifier.fillMaxSize()) {
            // TOP 25%: Ambient orientation strip + volunteer touch margins
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(topZoneHeight)
                    .padding(horizontal = 28.dp, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.Center) {
                        Text(
                            text = uiState.activeSession?.patientAlias ?: "Bedside Safe Bubble",
                            color = colors.onBackground,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val guidanceText = when {
                            uiState.anchoredNodeId != null ->
                                "Hold steady together — glide across to another anchor to connect"
                            uiState.nodesById.size >= 2 ->
                                "Tap a tile to listen • Hold one tile together and trace to another"
                            else ->
                                "Tap any open space below to place a bedside photo or symbol together"
                        }
                        Text(
                            text = guidanceText,
                            color = colors.secondaryText,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = currentTimeLabel,
                            color = colors.onBackground,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = daypartLabel(),
                            color = colors.accentGold,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // BOTTOM 75%: Ergonomic 4x3 Safe Bubble Canvas (~122mm vertical reach on Redmi Pad 2 Pro)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(bottomGridHeight)
                    .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 18.dp)
                    .onGloballyPositioned { coords ->
                        interactiveCanvasCoords = coords
                        interactiveCanvasSize = coords.size
                    }
                    .pointerInput(Unit) {
                        detectCoOpPathGesture(
                            isNodeAtOffset = { offset ->
                                val matchedCell = cellBounds.entries
                                    .firstOrNull { (_, rect) -> rect.contains(offset) }
                                    ?.key
                                if (matchedCell == null) {
                                    null
                                } else {
                                    latestUiState.nodesByCell[matchedCell]?.nodeId
                                        ?: CanvasViewModel.cellKey(matchedCell)
                                }
                            },
                            isOccupiedNode = { key ->
                                latestUiState.nodesById.containsKey(key)
                            },
                            onSingleTap = { key ->
                                viewModel.onCellOrNodeTapped(key)
                            },
                            onAnchorHeld = { nodeId ->
                                val node = latestUiState.nodesById[nodeId]
                                val centerX = if (node != null) {
                                    cellBounds[GridCell(node.gridX, node.gridY)]?.center?.x
                                        ?: (interactiveCanvasSize.width / 2f)
                                } else {
                                    interactiveCanvasSize.width / 2f
                                }
                                viewModel.onAnchorHeld(
                                    nodeId = nodeId,
                                    anchorCenterX = centerX,
                                    canvasWidth = interactiveCanvasSize.width.toFloat()
                                )
                            },
                            onDragPoint = { offset, pressure ->
                                viewModel.onCoOpDragPoint(
                                    offset = offset,
                                    pressure = pressure,
                                    canvasSize = interactiveCanvasSize
                                )
                            },
                            onPathComplete = { startNodeId, endNodeId ->
                                val startNode = latestUiState.nodesById[startNodeId]
                                val endNode = latestUiState.nodesById[endNodeId]
                                val startCenter = startNode?.let {
                                    cellBounds[GridCell(it.gridX, it.gridY)]?.center
                                }
                                val endCenter = endNode?.let {
                                    cellBounds[GridCell(it.gridX, it.gridY)]?.center
                                }
                                viewModel.onCoOpPathComplete(
                                    startNodeId = startNodeId,
                                    endNodeId = endNodeId,
                                    startCenter = startCenter,
                                    endCenter = endCenter,
                                    canvasSize = interactiveCanvasSize
                                )
                            },
                            onGestureCancelled = {
                                viewModel.onCoOpGestureCancelled()
                            }
                        )
                    }
            ) {
                CanvasGrid(
                    nodesByCell = uiState.nodesByCell,
                    anchoredNodeId = uiState.anchoredNodeId,
                    canvasLayoutCoordinates = { interactiveCanvasCoords },
                    onCellBoundsMeasured = { cell, rect ->
                        cellBounds[cell] = rect
                    }
                )

                SplineRenderer(
                    paths = uiState.paths,
                    activeDragPoints = uiState.activeDragPoints,
                    canvasSize = interactiveCanvasSize
                )

                val anchoredCenter = uiState.anchoredNodeId?.let { id ->
                    uiState.nodesById[id]?.let { node ->
                        cellBounds[GridCell(node.gridX, node.gridY)]?.center
                    }
                }
                AnchorHaloRipple(anchorCenter = anchoredCenter)
            }
        }

        // Hidden top-left 48dp x 48dp Caregiver Access Zone (continuous 3000ms hold; taps ignored)
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .size(48.dp)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val pointerId = down.id
                        val startTime = System.currentTimeMillis()
                        var triggered = false

                        while (true) {
                            val elapsed = System.currentTimeMillis() - startTime
                            caregiverHoldProgress = (elapsed / 3000f).coerceIn(0f, 1f)
                            if (elapsed >= 3000L && !triggered) {
                                triggered = true
                                caregiverHoldProgress = 0f
                                viewModel.openDrawerWithChime()
                                break
                            }

                            val nextEvent = withTimeoutOrNull(45L) {
                                awaitPointerEvent()
                            }
                            if (nextEvent != null) {
                                val change = nextEvent.changes.firstOrNull { it.id == pointerId }
                                if (change == null || !change.pressed) {
                                    break
                                }
                            }
                        }
                        caregiverHoldProgress = 0f
                    }
                }
        ) {
            CaregiverHoldRing(
                progress = caregiverHoldProgress,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Flow Modals (Zero-Fail Sandbox)
        when (val modal = uiState.activeModal) {
            is ActiveCanvasModal.PlacementChooser -> {
                PlacementChooserModal(
                    onTakePhoto = { viewModel.onChooseTakePhoto(modal.cell) },
                    onChooseIcon = { viewModel.onChooseSymbolicIcon(modal.cell) },
                    onDismiss = { viewModel.dismissModal() }
                )
            }

            is ActiveCanvasModal.CameraCapture -> {
                val sessionId = uiState.activeSession?.sessionId ?: "default"
                CameraCaptureModal(
                    sessionId = sessionId,
                    cell = modal.cell,
                    mediaFileManager = viewModel.mediaFileManager,
                    onPhotoSaved = { path -> viewModel.onPhotoCaptured(modal.cell, path) },
                    onSwitchToIcons = { viewModel.onChooseSymbolicIcon(modal.cell) },
                    onDismiss = { viewModel.dismissModal() }
                )
            }

            is ActiveCanvasModal.IconPicker -> {
                IconPickerModal(
                    onIconSelected = { icon -> viewModel.onIconSelected(modal.cell, icon) },
                    onDismiss = { viewModel.dismissModal() }
                )
            }

            is ActiveCanvasModal.AudioTag -> {
                val sessionId = uiState.activeSession?.sessionId ?: "default"
                AudioTagModal(
                    sessionId = sessionId,
                    cell = modal.cell,
                    photoUri = modal.photoUri,
                    iconType = modal.iconType,
                    mediaFileManager = viewModel.mediaFileManager,
                    onComplete = { audioPath ->
                        viewModel.onSaveAnchorNode(
                            cell = modal.cell,
                            photoUri = modal.photoUri,
                            iconType = modal.iconType,
                            audioUri = audioPath
                        )
                    },
                    onDismiss = { viewModel.dismissModal() }
                )
            }

            is ActiveCanvasModal.NodeDetailPlayback -> {
                NodeDetailPlaybackModal(
                    node = modal.node,
                    onDismiss = { viewModel.dismissModal() }
                )
            }

            null -> Unit
        }

        // Volunteer Caregiver Drawer
        VolunteerDrawerSheet(
            isOpen = uiState.isDrawerOpen,
            activeSession = uiState.activeSession,
            allSessions = uiState.allSessions,
            themeMode = uiState.themeMode,
            onClose = { viewModel.closeDrawer() },
            onSelectTheme = { mode -> viewModel.toggleThemeMode(mode) },
            onUpdateAlias = { alias -> viewModel.updateSessionAlias(alias) },
            onNewSession = { alias -> viewModel.createNewSession(alias) },
            onSelectSession = { session -> viewModel.loadSession(session) },
            onPurgeAllPatientData = { viewModel.purgeAllPatientData() }
        )
    }
}

@Composable
private fun PlacementChooserModal(
    onTakePhoto: () -> Unit,
    onChooseIcon: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalWeBuiltColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.drawerScrim)
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.76f),
            shape = RoundedCornerShape(24.dp),
            color = colors.background,
            border = BorderStroke(4.dp, colors.border),
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Text(
                    text = "Add a Bedside Anchor Together",
                    color = colors.onBackground,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Choose something within reach around the bed",
                    color = colors.secondaryText,
                    fontSize = 20.sp,
                    textAlign = TextAlign.Center
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Button(
                        onClick = onTakePhoto,
                        modifier = Modifier
                            .weight(1f)
                            .height(140.dp),
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.buttonContainer,
                            contentColor = colors.buttonContent
                        )
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Take Physical Photo",
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Aim tablet & tap anywhere",
                                fontSize = 16.sp,
                                color = colors.buttonContent.copy(alpha = 0.85f)
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onChooseIcon,
                        modifier = Modifier
                            .weight(1f)
                            .height(140.dp),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(4.dp, colors.border),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colors.cardSurface,
                            contentColor = colors.onBackground
                        )
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Choose Symbolic Icon",
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Bed, Window, Water Jug & more",
                                fontSize = 16.sp,
                                color = colors.secondaryText
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .width(220.dp)
                        .height(64.dp),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(2.5.dp, colors.border)
                ) {
                    Text(
                        text = "Back to Canvas",
                        color = colors.onBackground,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

private fun formatBedsideTime(): String {
    val formatter = SimpleDateFormat("h:mm a", Locale.getDefault())
    return formatter.format(Date())
}

private fun daypartLabel(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..11 -> "Morning Light"
        in 12..16 -> "Afternoon"
        in 17..20 -> "Evening Calm"
        else -> "Quiet Night"
    }
}
