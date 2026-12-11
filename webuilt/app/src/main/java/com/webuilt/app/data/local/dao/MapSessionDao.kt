package com.webuilt.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.webuilt.app.data.local.entity.MapSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MapSessionDao {
    @Query("SELECT * FROM map_sessions ORDER BY created_at DESC")
    fun getAllSessions(): Flow<List<MapSessionEntity>>

    @Query("SELECT * FROM map_sessions ORDER BY created_at DESC LIMIT 1")
    fun getLatestSession(): Flow<MapSessionEntity?>

    @Query("SELECT * FROM map_sessions WHERE session_id = :sessionId LIMIT 1")
    suspend fun getSessionById(sessionId: String): MapSessionEntity?

    @Query("SELECT * FROM map_sessions ORDER BY created_at DESC LIMIT 1")
    suspend fun getLatestSessionOnce(): MapSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: MapSessionEntity)

    @Query("UPDATE map_sessions SET theme_mode = :themeMode WHERE session_id = :sessionId")
    suspend fun updateThemeMode(sessionId: String, themeMode: String)

    @Query("UPDATE map_sessions SET patient_alias = :patientAlias WHERE session_id = :sessionId")
    suspend fun updatePatientAlias(sessionId: String, patientAlias: String)

    @Query("DELETE FROM map_sessions WHERE session_id = :sessionId")
    suspend fun deleteSessionById(sessionId: String)

    @Query("DELETE FROM map_sessions")
    suspend fun deleteAllSessions()
}
