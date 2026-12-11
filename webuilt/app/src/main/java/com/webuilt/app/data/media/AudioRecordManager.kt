package com.webuilt.app.data.media

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File

sealed interface AudioRecordResult {
    data class Success(val file: File, val durationMs: Long) : AudioRecordResult
    data class TooShort(val durationMs: Long) : AudioRecordResult
    data class Error(val message: String) : AudioRecordResult
}

/**
 * Wraps native MediaRecorder targeting high-efficiency AAC (.m4a) encoding
 * with safe handling for <1.0s accidental holds.
 */
class AudioRecordManager(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var startedAtMs: Long = 0L

    fun startRecording(outputFile: File): Boolean {
        cancelRecording()
        return try {
            outputFile.parentFile?.mkdirs()
            if (outputFile.exists()) outputFile.delete()

            val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44100)
                setAudioEncodingBitRate(96000)
                setOutputFile(outputFile.absolutePath)
                prepare()
                start()
            }

            recorder = mediaRecorder
            currentFile = outputFile
            startedAtMs = System.currentTimeMillis()
            true
        } catch (_: Exception) {
            cancelRecording()
            false
        }
    }

    fun stopRecording(minDurationMs: Long = 1000L): AudioRecordResult {
        val activeRecorder = recorder ?: return AudioRecordResult.Error("Recorder not started")
        val targetFile = currentFile
        val elapsedMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)

        recorder = null
        currentFile = null

        return try {
            activeRecorder.stop()
            activeRecorder.release()
            if (elapsedMs < minDurationMs || targetFile == null || !targetFile.exists() || targetFile.length() == 0L) {
                targetFile?.delete()
                AudioRecordResult.TooShort(elapsedMs)
            } else {
                AudioRecordResult.Success(targetFile, elapsedMs)
            }
        } catch (_: RuntimeException) {
            // MediaRecorder.stop() throws RuntimeException if stopped immediately (<~250ms)
            try {
                activeRecorder.release()
            } catch (_: Exception) {
            }
            targetFile?.delete()
            AudioRecordResult.TooShort(elapsedMs)
        } catch (e: Exception) {
            try {
                activeRecorder.release()
            } catch (_: Exception) {
            }
            targetFile?.delete()
            AudioRecordResult.Error(e.message ?: "Recording failed")
        }
    }

    fun cancelRecording() {
        val activeRecorder = recorder
        val targetFile = currentFile
        recorder = null
        currentFile = null
        if (activeRecorder != null) {
            try {
                activeRecorder.stop()
            } catch (_: Exception) {
            }
            try {
                activeRecorder.release()
            } catch (_: Exception) {
            }
        }
        targetFile?.delete()
    }
}
