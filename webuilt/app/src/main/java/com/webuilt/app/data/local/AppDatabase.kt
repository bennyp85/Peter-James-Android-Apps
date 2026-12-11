package com.webuilt.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.webuilt.app.data.local.dao.MapNodeDao
import com.webuilt.app.data.local.dao.MapPathDao
import com.webuilt.app.data.local.dao.MapSessionDao
import com.webuilt.app.data.local.entity.MapNodeEntity
import com.webuilt.app.data.local.entity.MapPathEntity
import com.webuilt.app.data.local.entity.MapSessionEntity

@Database(
    entities = [
        MapSessionEntity::class,
        MapNodeEntity::class,
        MapPathEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun mapSessionDao(): MapSessionDao
    abstract fun mapNodeDao(): MapNodeDao
    abstract fun mapPathDao(): MapPathDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "webuilt_database"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
