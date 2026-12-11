package com.webuilt.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.webuilt.app.data.local.entity.MapNodeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MapNodeDao {
    @Query("SELECT * FROM map_nodes WHERE session_id = :sessionId ORDER BY grid_y ASC, grid_x ASC")
    fun getNodesForSession(sessionId: String): Flow<List<MapNodeEntity>>

    @Query("SELECT * FROM map_nodes WHERE node_id = :nodeId LIMIT 1")
    suspend fun getNodeById(nodeId: String): MapNodeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNode(node: MapNodeEntity)

    @Query("UPDATE map_nodes SET audio_uri = :audioUri WHERE node_id = :nodeId")
    suspend fun updateAudioUri(nodeId: String, audioUri: String?)
}
