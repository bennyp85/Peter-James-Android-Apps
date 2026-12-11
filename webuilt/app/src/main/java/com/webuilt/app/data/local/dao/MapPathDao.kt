package com.webuilt.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.webuilt.app.data.local.entity.MapPathEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MapPathDao {
    @Query("SELECT * FROM map_paths WHERE session_id = :sessionId")
    fun getPathsForSession(sessionId: String): Flow<List<MapPathEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPath(path: MapPathEntity)

    @Query("DELETE FROM map_paths WHERE session_id = :sessionId")
    suspend fun deletePathsForSession(sessionId: String)
}
