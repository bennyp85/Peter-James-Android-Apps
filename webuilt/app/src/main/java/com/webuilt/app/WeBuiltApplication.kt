package com.webuilt.app

import android.app.Application
import com.webuilt.app.data.local.AppDatabase
import com.webuilt.app.data.media.MediaFileManager
import com.webuilt.app.data.media.SensoryFoleyEngine
import com.webuilt.app.data.repository.SessionRepository

class WeBuiltApplication : Application() {

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val mediaFileManager: MediaFileManager by lazy { MediaFileManager(this) }
    val sensoryFoleyEngine: SensoryFoleyEngine by lazy { SensoryFoleyEngine(this) }
    val sessionRepository: SessionRepository by lazy {
        SessionRepository(
            database = database,
            mediaFileManager = mediaFileManager
        )
    }
}
