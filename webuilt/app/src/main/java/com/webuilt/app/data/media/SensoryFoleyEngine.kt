package com.webuilt.app.data.media

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.webuilt.app.R
import java.util.concurrent.ConcurrentHashMap

/**
 * Low-latency spatial acoustic feedback engine (replacing hardware vibration motors).
 * Dynamically pans stereo left/right volume across the Redmi Pad 2 Pro quad-speaker array
 * using horizontal viewport coordinates (normX in [0f, 1f]).
 */
class SensoryFoleyEngine(context: Context) {

    private val loadedSounds = ConcurrentHashMap.newKeySet<Int>()

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(8)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()
        .apply {
            setOnLoadCompleteListener { _, sampleId, status ->
                if (status == 0) {
                    loadedSounds.add(sampleId)
                }
            }
        }

    private val soundDrawerOpen = soundPool.load(context, R.raw.foley_drawer_open, 1)
    private val soundAnchorLoop = soundPool.load(context, R.raw.foley_anchor_loop, 1)
    private val soundDragTrickle = soundPool.load(context, R.raw.foley_drag_trickle, 1)
    private val soundLatchChord = soundPool.load(context, R.raw.foley_latch_chord, 1)
    private val soundConnectChime = soundPool.load(context, R.raw.chime_connect, 1)

    @Volatile
    private var activeLoopStreamId: Int = 0

    @Volatile
    private var lastTrickleTimestampMs: Long = 0L

    fun playDrawerChime() {
        if (!loadedSounds.contains(soundDrawerOpen)) return
        soundPool.play(soundDrawerOpen, 0.8f, 0.8f, 1, 0, 1.0f)
    }

    fun startAnchorLoop(normX: Float) {
        stopAnchorLoop()
        if (!loadedSounds.contains(soundAnchorLoop)) return
        val clampedX = normX.coerceIn(0f, 1f)
        val left = (1.0f - clampedX).coerceIn(0.2f, 1.0f)
        val right = clampedX.coerceIn(0.2f, 1.0f)
        activeLoopStreamId = soundPool.play(
            soundAnchorLoop,
            left * 0.7f,
            right * 0.7f,
            1,
            -1,
            1.0f
        )
    }

    fun stopAnchorLoop() {
        val streamId = activeLoopStreamId
        if (streamId != 0) {
            soundPool.stop(streamId)
            activeLoopStreamId = 0
        }
    }

    /**
     * Plays a velocity- and pressure-modulated soft water-droplet / wind-chime trickle,
     * throttled to at most once every 80ms so 240Hz/360Hz digitizer streams never saturate SoundPool.
     */
    fun playDragTrickle(normX: Float, velocityNorm: Float, pressure: Float) {
        if (!loadedSounds.contains(soundDragTrickle)) return
        val now = System.currentTimeMillis()
        if (now - lastTrickleTimestampMs < 80L) return
        lastTrickleTimestampMs = now

        val clampedX = normX.coerceIn(0f, 1f)
        val clampedPressure = pressure.coerceIn(0.1f, 1.0f)
        val left = ((1.0f - clampedX) * clampedPressure).coerceIn(0.1f, 1.0f)
        val right = (clampedX * clampedPressure).coerceIn(0.1f, 1.0f)
        val rate = (0.9f + (velocityNorm.coerceIn(0f, 1f) * 0.3f)).coerceIn(0.8f, 1.3f)
        soundPool.play(soundDragTrickle, left, right, 0, 0, rate)
    }

    fun playLatchChord(normX: Float) {
        stopAnchorLoop()
        val clampedX = normX.coerceIn(0f, 1f)
        val left = (1.0f - clampedX).coerceIn(0.3f, 1.0f)
        val right = clampedX.coerceIn(0.3f, 1.0f)
        if (loadedSounds.contains(soundLatchChord)) {
            soundPool.play(soundLatchChord, left, right, 2, 0, 1.0f)
        }
        if (loadedSounds.contains(soundConnectChime)) {
            soundPool.play(soundConnectChime, left, right, 1, 0, 1.0f)
        }
    }

    fun stopAll() {
        stopAnchorLoop()
        soundPool.autoPause()
    }

    fun resumeAudio() {
        soundPool.autoResume()
    }

    fun release() {
        stopAnchorLoop()
        soundPool.release()
    }
}
