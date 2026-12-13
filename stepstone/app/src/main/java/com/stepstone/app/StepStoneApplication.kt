package com.stepstone.app

import android.app.Application
import com.stepstone.core.audio.SensoryFoleyEngine
import com.stepstone.data.BoardLayoutRepository

class StepStoneApplication : Application() {

    val sensoryFoleyEngine: SensoryFoleyEngine by lazy {
        SensoryFoleyEngine(applicationContext)
    }

    val boardLayoutRepository: BoardLayoutRepository by lazy {
        BoardLayoutRepository(applicationContext)
    }

    override fun onTerminate() {
        sensoryFoleyEngine.release()
        super.onTerminate()
    }
}
