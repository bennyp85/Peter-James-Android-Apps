package com.webuilt.app.data.repository

import com.webuilt.app.data.local.AppDatabase
import com.webuilt.app.data.local.entity.MapNodeEntity
import com.webuilt.app.data.local.entity.MapPathEntity
import com.webuilt.app.data.local.entity.MapSessionEntity
import com.webuilt.app.data.media.MediaFileManager
import com.webuilt.app.domain.model.ConnectionPoint
import com.webuilt.app.domain.model.GridCell
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class SessionRepository(
    private val database: AppDatabase,
    private val mediaFileManager: MediaFileManager
) {
    private val sessionDao = database.mapSessionDao()
    private val nodeDao = database.mapNodeDao()
    private val pathDao = database.mapPathDao()

    fun observeAllSessions(): Flow<List<MapSessionEntity>> = sessionDao.getAllSessions()

    fun observeNodesForSession(sessionId: String): Flow<List<MapNodeEntity>> =
        nodeDao.getNodesForSession(sessionId)

    fun observePathsForSession(sessionId: String): Flow<List<MapPathEntity>> =
        pathDao.getPathsForSession(sessionId)

    suspend fun ensureActiveSession(defaultThemeMode: String = "PARCHMENT"): MapSessionEntity {
        val existing = sessionDao.getLatestSessionOnce()
        if (existing != null) return existing
        return createNewSession(patientAlias = "Bedside Safe Bubble", themeMode = defaultThemeMode)
    }

    suspend fun getSessionById(sessionId: String): MapSessionEntity? {
        return sessionDao.getSessionById(sessionId)
    }

    suspend fun createNewSession(
        patientAlias: String = "Bedside Safe Bubble",
        themeMode: String = "PARCHMENT"
    ): MapSessionEntity {
        val session = MapSessionEntity(
            sessionId = UUID.randomUUID().toString(),
            patientAlias = patientAlias,
            createdAt = System.currentTimeMillis(),
            themeMode = themeMode
        )
        sessionDao.insertSession(session)
        return session
    }

    suspend fun updateThemeMode(sessionId: String, themeMode: String) {
        sessionDao.updateThemeMode(sessionId, themeMode)
    }

    suspend fun updatePatientAlias(sessionId: String, alias: String) {
        sessionDao.updatePatientAlias(sessionId, alias.ifBlank { "Bedside Safe Bubble" })
    }

    suspend fun saveNode(
        sessionId: String,
        cell: GridCell,
        photoUri: String?,
        iconType: String?,
        audioUri: String?
    ): MapNodeEntity {
        val node = MapNodeEntity(
            nodeId = UUID.randomUUID().toString(),
            sessionId = sessionId,
            gridX = cell.x,
            gridY = cell.y,
            photoUri = photoUri,
            iconType = iconType,
            audioUri = audioUri
        )
        nodeDao.insertNode(node)
        return node
    }

    suspend fun savePath(
        sessionId: String,
        startNodeId: String,
        endNodeId: String,
        normalizedPoints: List<ConnectionPoint>
    ): MapPathEntity {
        val path = MapPathEntity(
            pathId = UUID.randomUUID().toString(),
            sessionId = sessionId,
            startNodeId = startNodeId,
            endNodeId = endNodeId,
            controlPointsJson = ConnectionPoint.toJson(normalizedPoints)
        )
        pathDao.insertPath(path)
        return path
    }

    suspend fun deleteSession(sessionId: String) {
        sessionDao.deleteSessionById(sessionId)
    }

    suspend fun purgeAllPatientData(onComplete: (freshSession: MapSessionEntity) -> Unit) {
        sessionDao.deleteAllSessions()
        mediaFileManager.purgeAllPatientData { }
        val fresh = createNewSession(
            patientAlias = "Bedside Safe Bubble",
            themeMode = "PARCHMENT"
        )
        onComplete(fresh)
    }
}
