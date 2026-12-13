package com.stepstone.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.stepstone.app.R
import com.stepstone.core.model.Player

interface FoleyFeedback {
    fun playDragFrictionLoop(velocityNorm: Float, normX: Float)
    fun playNodeLockTone(progress: Float, normX: Float)
    fun playStoneSnapTok(normX: Float)
    fun playTurnSignature(player: Player, normX: Float = 0.5f)
    fun stopAll()
    fun pauseAudio()
    fun resumeAudio()
    fun release()
}

/**
 * Low-latency spatial stereo foley engine (<20ms PCM SoundPool playback)
 * mapped across the Redmi Pad 2 Pro landscape quad speakers using normalized X coordinates.
 */
class SensoryFoleyEngine(private val context: Context) : FoleyFeedback {

    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(audioAttributes)
        .build()

    private val loadedSamples = mutableSetOf<Int>()

    init {
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                synchronized(loadedSamples) {
                    loadedSamples.add(sampleId)
                }
            }
        }
    }

    private val soundSlidingSlate: Int = soundPool.load(context, R.raw.foley_sliding_slate_loop, 1)
    private val soundSandTimer: Int = soundPool.load(context, R.raw.foley_sand_timer_rise, 1)
    private val soundStoneLockChime: Int = soundPool.load(context, R.raw.foley_stone_lock_chime, 1)
    private val soundSnapTok: Int = soundPool.load(context, R.raw.foley_snap_tok, 1)
    private val soundPatientMarimba: Int = soundPool.load(context, R.raw.turn_patient_marimba, 1)
    private val soundVolunteerWoodblock: Int = soundPool.load(context, R.raw.turn_volunteer_woodblock, 1)

    private var activeFrictionStreamId: Int = 0
    private var activeHoldStreamId: Int = 0

    private fun isSampleReady(sampleId: Int): Boolean = synchronized(loadedSamples) {
        sampleId in loadedSamples
    }

    // Horizontal stereo panning mapped to physical tablet position (Left <-> Right across landscape speakers)
    private fun getStereoPanning(normX: Float): Pair<Float, Float> {
        val clampedX = normX.coerceIn(0.0f, 1.0f)
        val leftPan = 1.0f - (clampedX * 0.7f)
        val rightPan = 0.3f + (clampedX * 0.7f)
        return Pair(leftPan, rightPan)
    }

    override fun playDragFrictionLoop(velocityNorm: Float, normX: Float) {
        val clampedVel = velocityNorm.coerceIn(0.0f, 1.0f)
        if (clampedVel <= 0.02f) {
            if (activeFrictionStreamId != 0) {
                soundPool.stop(activeFrictionStreamId)
                activeFrictionStreamId = 0
            }
            return
        }
        val baseVolume = (0.2f + clampedVel * 0.8f).coerceIn(0.1f, 1.0f)
        val rate = (0.85f + clampedVel * 0.35f).coerceIn(0.5f, 2.0f)
        val (leftPan, rightPan) = getStereoPanning(normX)
        val leftVol = baseVolume * leftPan
        val rightVol = baseVolume * rightPan
        if (activeFrictionStreamId == 0) {
            if (isSampleReady(soundSlidingSlate)) {
                activeFrictionStreamId = soundPool.play(soundSlidingSlate, leftVol, rightVol, 1, -1, rate)
            }
        } else {
            soundPool.setVolume(activeFrictionStreamId, leftVol, rightVol)
            soundPool.setRate(activeFrictionStreamId, rate)
        }
    }

    override fun playNodeLockTone(progress: Float, normX: Float) {
        val clamped = progress.coerceIn(0.0f, 1.0f)
        val (leftPan, rightPan) = getStereoPanning(normX)
        if (clamped >= 1.0f) {
            if (activeHoldStreamId != 0) {
                soundPool.stop(activeHoldStreamId)
                activeHoldStreamId = 0
            }
            if (isSampleReady(soundStoneLockChime)) {
                soundPool.play(soundStoneLockChime, 0.9f * leftPan, 0.9f * rightPan, 2, 0, 1.0f)
            }
        } else if (clamped > 0.05f) {
            val rate = 0.8f + (clamped * 0.4f)
            val baseVolume = 0.3f + (clamped * 0.6f)
            val leftVol = baseVolume * leftPan
            val rightVol = baseVolume * rightPan
            if (activeHoldStreamId == 0) {
                if (isSampleReady(soundSandTimer)) {
                    activeHoldStreamId = soundPool.play(soundSandTimer, leftVol, rightVol, 1, -1, rate)
                }
            } else {
                soundPool.setVolume(activeHoldStreamId, leftVol, rightVol)
                soundPool.setRate(activeHoldStreamId, rate)
            }
        } else {
            if (activeHoldStreamId != 0) {
                soundPool.stop(activeHoldStreamId)
                activeHoldStreamId = 0
            }
        }
    }

    override fun playStoneSnapTok(normX: Float) {
        val (leftPan, rightPan) = getStereoPanning(normX)
        if (isSampleReady(soundSnapTok)) {
            soundPool.play(soundSnapTok, 1.0f * leftPan, 1.0f * rightPan, 2, 0, 1.0f)
        }
    }

    override fun playTurnSignature(player: Player, normX: Float) {
        val (leftPan, rightPan) = getStereoPanning(normX)
        when (player) {
            Player.PATIENT -> if (isSampleReady(soundPatientMarimba)) {
                soundPool.play(soundPatientMarimba, 0.85f * leftPan, 0.85f * rightPan, 1, 0, 1.0f)
            }
            Player.VOLUNTEER -> if (isSampleReady(soundVolunteerWoodblock)) {
                soundPool.play(soundVolunteerWoodblock, 0.8f * leftPan, 0.8f * rightPan, 1, 0, 1.0f)
            }
        }
    }

    override fun stopAll() {
        if (activeFrictionStreamId != 0) soundPool.stop(activeFrictionStreamId)
        if (activeHoldStreamId != 0) soundPool.stop(activeHoldStreamId)
        activeFrictionStreamId = 0
        activeHoldStreamId = 0
    }

    override fun pauseAudio() {
        stopAll()
        soundPool.autoPause()
    }

    override fun resumeAudio() {
        soundPool.autoResume()
    }

    override fun release() {
        stopAll()
        soundPool.release()
    }
}
