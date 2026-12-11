package com.webuilt.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "map_paths",
    foreignKeys = [
        ForeignKey(
            entity = MapSessionEntity::class,
            parentColumns = ["session_id"],
            childColumns = ["session_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = MapNodeEntity::class,
            parentColumns = ["node_id"],
            childColumns = ["start_node_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = MapNodeEntity::class,
            parentColumns = ["node_id"],
            childColumns = ["end_node_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["session_id"]),
        Index(value = ["start_node_id"]),
        Index(value = ["end_node_id"])
    ]
)
data class MapPathEntity(
    @PrimaryKey
    @ColumnInfo(name = "path_id")
    val pathId: String,

    @ColumnInfo(name = "session_id")
    val sessionId: String,

    @ColumnInfo(name = "start_node_id")
    val startNodeId: String,

    @ColumnInfo(name = "end_node_id")
    val endNodeId: String,

    @ColumnInfo(name = "control_points_json")
    val controlPointsJson: String // Serialized List<ConnectionPoint> representation of smoothed spline points
)
