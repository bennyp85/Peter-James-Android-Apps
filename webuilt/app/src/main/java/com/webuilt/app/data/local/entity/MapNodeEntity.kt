package com.webuilt.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "map_nodes",
    foreignKeys = [
        ForeignKey(
            entity = MapSessionEntity::class,
            parentColumns = ["session_id"],
            childColumns = ["session_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["session_id"]),
        Index(value = ["session_id", "grid_x", "grid_y"], unique = true)
    ]
)
data class MapNodeEntity(
    @PrimaryKey
    @ColumnInfo(name = "node_id")
    val nodeId: String,

    @ColumnInfo(name = "session_id")
    val sessionId: String,

    @ColumnInfo(name = "grid_x")
    val gridX: Int, // Allowed range: 0 to 3

    @ColumnInfo(name = "grid_y")
    val gridY: Int, // Allowed range: 0 to 2

    @ColumnInfo(name = "photo_uri")
    val photoUri: String?, // Absolute file path on internal storage

    @ColumnInfo(name = "icon_type")
    val iconType: String?, // Enum value: BED, WINDOW, WATER_JUG, CURTAIN, FAMILY, CLOCK

    @ColumnInfo(name = "audio_uri")
    val audioUri: String? // Absolute file path to the AAC/M4A voice memo
)
