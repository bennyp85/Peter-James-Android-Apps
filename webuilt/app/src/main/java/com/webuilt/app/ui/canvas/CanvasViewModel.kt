package com.webuilt.app.ui.canvas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.webuilt.app.data.local.entity.MapNodeEntity
import com.webuilt.app.data.local.entity.MapSessionEntity
import com.webuilt.app.data.media.MediaFileManager
import com.webuilt.app.data.media.SensoryFoleyEngine
import com.webuilt.app.data.repository.SessionRepository
import com.webuilt.app.domain.model.ConnectionPoint
import com.webuilt.app.domain.model.GridCell
import com.webuilt.app.domain.model.SafeBubbleIcon
import com.webuilt.app.domain.model.SplinePath
import com.webuilt.app.ui.theme.WeBuiltThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.hypot

sealed interface ActiveCanvasModal {
    data class PlacementChooser(val cell: GridCell) : ActiveCanvasModal
    data class CameraCapture(val cell: GridCell) : ActiveCanvasModal
    data class IconPicker(val cell: GridCell) : ActiveCanvasModal
    data class AudioTag(
        val cell: GridCell,
        val photoUri: String?,
        val iconType: SafeBubbleIcon?
    ) : ActiveCanvasModal

    data class NodeDetailPlayback(val node: MapNodeEntity) : ActiveCanvasModal
}

data class CanvasUiState(
    val activeSession: MapSessionEntity? = null,
    val allSessions: List<MapSessionEntity> = emptyList(),
    val nodesByCell: Map<GridCell, MapNodeEntity> = emptyMap(),
    val nodesById: Map<String, MapNodeEntity> = emptyMap(),
    val paths: List<SplinePath> = emptyList(),
    val themeMode: WeBuiltThemeMode = WeBuiltThemeMode.PARCHMENT,
    val activeModal: ActiveCanvasModal? = null,
    val isDrawerOpen: Boolean = false,
    val anchoredNodeId: String? = null,
    val activeDragPoints: List<ConnectionPoint> = emptyList(),
    val isReady: Boolean = false
)

class CanvasViewModel(
    private val repository: SessionRepository,
    val mediaFileManager: MediaFileManager,
    val sensoryFoleyEngine: SensoryFoleyEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(CanvasUiState())
    val uiState: StateFlow<CanvasUiState> = _uiState.asStateFlow()

    private var sessionDataJob: Job? = null
    private var lastDragOffset: Offset? = null
    private var lastDragTimeMs: Long = 0L

    init {
        viewModelScope.launch {
            repository.observeAllSessions().collectLatest { sessions ->
                _uiState.update { it.copy(allSessions = sessions) }
            }
        }
        viewModelScope.launch {
            val session = repository.ensureActiveSession()
            switchToSession(session)
        }
    }

    private fun switchToSession(session: MapSessionEntity) {
        sessionDataJob?.cancel()
        _uiState.update {
            it.copy(
                activeSession = session,
                themeMode = WeBuiltThemeMode.fromStorageKey(session.themeMode),
                activeModal = null,
                anchoredNodeId = null,
                activeDragPoints = emptyList(),
                isReady = true
            )
        }

        sessionDataJob = viewModelScope.launch {
            launch {
                repository.observeNodesForSession(session.sessionId).collectLatest { nodeList ->
                    val byCell = nodeList.associateBy { GridCell(it.gridX, it.gridY) }
                    val byId = nodeList.associateBy { it.nodeId }
                    _uiState.update { it.copy(nodesByCell = byCell, nodesById = byId) }
                }
            }
            launch {
                repository.observePathsForSession(session.sessionId).collectLatest { pathEntities ->
                    val domainPaths = pathEntities.map { entity ->
                        SplinePath(
                            pathId = entity.pathId,
                            startNodeId = entity.startNodeId,
                            endNodeId = entity.endNodeId,
                            normalizedPoints = ConnectionPoint.fromJson(entity.controlPointsJson)
                        )
                    }
                    _uiState.update { it.copy(paths = domainPaths) }
                }
            }
        }
    }

    fun onCellOrNodeTapped(targetKey: String) {
        // targetKey is either a nodeId (if occupied) or "cell:x:y" (if empty)
        val state = _uiState.value
        val existingNode = state.nodesById[targetKey]
        if (existingNode != null) {
            _uiState.update { it.copy(activeModal = ActiveCanvasModal.NodeDetailPlayback(existingNode)) }
            return
        }
        val cell = parseCellKey(targetKey) ?: return
        _uiState.update { it.copy(activeModal = ActiveCanvasModal.PlacementChooser(cell)) }
    }

    fun onChooseTakePhoto(cell: GridCell) {
        _uiState.update { it.copy(activeModal = ActiveCanvasModal.CameraCapture(cell)) }
    }

    fun onChooseSymbolicIcon(cell: GridCell) {
        _uiState.update { it.copy(activeModal = ActiveCanvasModal.IconPicker(cell)) }
    }

    fun onPhotoCaptured(cell: GridCell, photoPath: String) {
        _uiState.update {
            it.copy(
                activeModal = ActiveCanvasModal.AudioTag(
                    cell = cell,
                    photoUri = photoPath,
                    iconType = null
                )
            )
        }
    }

    fun onIconSelected(cell: GridCell, icon: SafeBubbleIcon) {
        _uiState.update {
            it.copy(
                activeModal = ActiveCanvasModal.AudioTag(
                    cell = cell,
                    photoUri = null,
                    iconType = icon
                )
            )
        }
    }

    fun onSaveAnchorNode(
        cell: GridCell,
        photoUri: String?,
        iconType: SafeBubbleIcon?,
        audioUri: String?
    ) {
        val sessionId = _uiState.value.activeSession?.sessionId ?: return
        viewModelScope.launch {
            repository.saveNode(
                sessionId = sessionId,
                cell = cell,
                photoUri = photoUri,
                iconType = iconType?.storageKey,
                audioUri = audioUri
            )
            _uiState.update { it.copy(activeModal = null) }
        }
    }

    fun dismissModal() {
        _uiState.update { it.copy(activeModal = null) }
    }

    // --- Dual-Pointer Co-Op Gesture Callbacks ---

    fun onAnchorHeld(nodeId: String, anchorCenterX: Float, canvasWidth: Float) {
        val normX = if (canvasWidth > 0f) (anchorCenterX / canvasWidth).coerceIn(0f, 1f) else 0.5f
        lastDragOffset = null
        lastDragTimeMs = System.currentTimeMillis()
        sensoryFoleyEngine.startAnchorLoop(normX)
        _uiState.update {
            it.copy(
                anchoredNodeId = nodeId,
                activeDragPoints = emptyList()
            )
        }
    }

    fun onCoOpDragPoint(offset: Offset, pressure: Float, canvasSize: IntSize) {
        if (canvasSize.width <= 0 || canvasSize.height <= 0) return
        val w = canvasSize.width.toFloat()
        val h = canvasSize.height.toFloat()
        val normX = (offset.x / w).coerceIn(0f, 1f)
        val normY = (offset.y / h).coerceIn(0f, 1f)

        val now = System.currentTimeMillis()
        val prev = lastDragOffset
        val dt = (now - lastDragTimeMs).coerceAtLeast(1L)
        val dist = if (prev != null) hypot(offset.x - prev.x, offset.y - prev.y) else 0f
        val velocityPxPerSec = (dist / dt.toFloat()) * 1000f
        val velocityNorm = (velocityPxPerSec / 1800f).coerceIn(0f, 1f)

        lastDragOffset = offset
        lastDragTimeMs = now

        sensoryFoleyEngine.playDragTrickle(
            normX = normX,
            velocityNorm = velocityNorm,
            pressure = pressure
        )

        val point = ConnectionPoint(x = normX, y = normY, pressure = pressure)
        _uiState.update { state ->
            state.copy(activeDragPoints = state.activeDragPoints + point)
        }
    }

    fun onCoOpPathComplete(
        startNodeId: String,
        endNodeId: String,
        startCenter: Offset?,
        endCenter: Offset?,
        canvasSize: IntSize
    ) {
        val sessionId = _uiState.value.activeSession?.sessionId ?: return
        val currentPoints = _uiState.value.activeDragPoints.toMutableList()
        val w = canvasSize.width.toFloat().coerceAtLeast(1f)
        val h = canvasSize.height.toFloat().coerceAtLeast(1f)

        if (startCenter != null) {
            val startNorm = ConnectionPoint(
                x = (startCenter.x / w).coerceIn(0f, 1f),
                y = (startCenter.y / h).coerceIn(0f, 1f),
                pressure = currentPoints.firstOrNull()?.pressure ?: 0.5f
            )
            if (currentPoints.isEmpty()) {
                currentPoints.add(startNorm)
            } else {
                currentPoints.add(0, startNorm)
            }
        }
        if (endCenter != null) {
            currentPoints.add(
                ConnectionPoint(
                    x = (endCenter.x / w).coerceIn(0f, 1f),
                    y = (endCenter.y / h).coerceIn(0f, 1f),
                    pressure = currentPoints.lastOrNull()?.pressure ?: 0.5f
                )
            )
        }

        val latchNormX = endCenter?.let { (it.x / w).coerceIn(0f, 1f) } ?: 0.5f
        sensoryFoleyEngine.playLatchChord(latchNormX)

        _uiState.update {
            it.copy(
                anchoredNodeId = null,
                activeDragPoints = emptyList()
            )
        }
        lastDragOffset = null

        if (currentPoints.size >= 2) {
            viewModelScope.launch {
                repository.savePath(
                    sessionId = sessionId,
                    startNodeId = startNodeId,
                    endNodeId = endNodeId,
                    normalizedPoints = currentPoints
                )
            }
        }
    }

    fun onCoOpGestureCancelled() {
        sensoryFoleyEngine.stopAnchorLoop()
        lastDragOffset = null
        _uiState.update {
            it.copy(
                anchoredNodeId = null,
                activeDragPoints = emptyList()
            )
        }
    }

    // --- Caregiver Drawer Actions ---

    fun openDrawerWithChime() {
        sensoryFoleyEngine.playDrawerChime()
        _uiState.update { it.copy(isDrawerOpen = true) }
    }

    fun closeDrawer() {
        _uiState.update { it.copy(isDrawerOpen = false) }
    }

    fun toggleThemeMode(mode: WeBuiltThemeMode) {
        val sessionId = _uiState.value.activeSession?.sessionId ?: return
        _uiState.update { it.copy(themeMode = mode) }
        viewModelScope.launch {
            repository.updateThemeMode(sessionId, mode.storageKey)
        }
    }

    fun updateSessionAlias(alias: String) {
        val sessionId = _uiState.value.activeSession?.sessionId ?: return
        viewModelScope.launch {
            repository.updatePatientAlias(sessionId, alias)
            val refreshed = repository.getSessionById(sessionId)
            if (refreshed != null) {
                _uiState.update { it.copy(activeSession = refreshed) }
            }
        }
    }

    fun createNewSession(patientAlias: String = "Bedside Safe Bubble") {
        val currentTheme = _uiState.value.themeMode.storageKey
        viewModelScope.launch {
            val fresh = repository.createNewSession(
                patientAlias = patientAlias.ifBlank { "Bedside Safe Bubble" },
                themeMode = currentTheme
            )
            switchToSession(fresh)
            _uiState.update { it.copy(isDrawerOpen = false) }
        }
    }

    fun loadSession(session: MapSessionEntity) {
        switchToSession(session)
        _uiState.update { it.copy(isDrawerOpen = false) }
    }

    fun purgeAllPatientData() {
        viewModelScope.launch {
            sensoryFoleyEngine.stopAll()
            repository.purgeAllPatientData { freshSession ->
                switchToSession(freshSession)
                _uiState.update { it.copy(isDrawerOpen = false) }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        sensoryFoleyEngine.stopAnchorLoop()
    }

    companion object {
        fun cellKey(cell: GridCell): String = "cell:${cell.x}:${cell.y}"

        private fun parseCellKey(key: String): GridCell? {
            if (!key.startsWith("cell:")) return null
            val parts = key.split(":")
            if (parts.size != 3) return null
            val x = parts[1].toIntOrNull() ?: return null
            val y = parts[2].toIntOrNull() ?: return null
            return if (x in 0..3 && y in 0..2) GridCell(x, y) else null
        }

        fun factory(
            repository: SessionRepository,
            mediaFileManager: MediaFileManager,
            sensoryFoleyEngine: SensoryFoleyEngine
        ): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return CanvasViewModel(
                        repository = repository,
                        mediaFileManager = mediaFileManager,
                        sensoryFoleyEngine = sensoryFoleyEngine
                    ) as T
                }
            }
        }
    }
}
