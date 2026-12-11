package com.webuilt.app.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

/**
 * Manages strictly local sandboxed media storage inside context.filesDir
 * and atomic patient data sanitization upon discharge.
 */
class MediaFileManager(private val context: Context) {

    fun photoFileForNode(sessionId: String, gridX: Int, gridY: Int): File {
        val safeSessionId = sanitizeId(sessionId)
        return File(context.filesDir, "session_${safeSessionId}_node_${gridX}_${gridY}.jpg")
    }

    fun audioFileForNode(sessionId: String, gridX: Int, gridY: Int): File {
        val safeSessionId = sanitizeId(sessionId)
        return File(context.filesDir, "session_${safeSessionId}_node_${gridX}_${gridY}.m4a")
    }

    fun createTempCaptureFile(): File {
        return File(context.cacheDir, "temp_capture_${System.currentTimeMillis()}.jpg")
    }

    /**
     * Reads EXIF orientation, rotates upright, center-crops to square, scales to at most 1024px,
     * and writes a compressed JPEG to destFile. Deletes sourceTempFile afterward.
     */
    suspend fun saveSquareCroppedJpeg(
        sourceTempFile: File,
        destFile: File
    ): File = withContext(Dispatchers.IO) {
        val options = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(sourceTempFile.absolutePath, options)

        val maxRawDim = maxOf(options.outWidth, options.outHeight)
        var sampleSize = 1
        while (maxRawDim / sampleSize > 2048) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
        }
        val decoded = BitmapFactory.decodeFile(sourceTempFile.absolutePath, decodeOptions)
            ?: throw IllegalStateException("Unable to decode captured photo")

        val upright = applyExifOrientation(decoded, sourceTempFile)
        val size = min(upright.width, upright.height)
        val left = (upright.width - size) / 2
        val top = (upright.height - size) / 2
        val square = Bitmap.createBitmap(upright, left, top, size, size)
        if (square !== upright) {
            upright.recycle()
        }

        val finalBitmap = if (size > 1024) {
            Bitmap.createScaledBitmap(square, 1024, 1024, true).also {
                if (it !== square) square.recycle()
            }
        } else {
            square
        }

        destFile.parentFile?.mkdirs()
        FileOutputStream(destFile).use { out ->
            finalBitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
        }
        finalBitmap.recycle()
        sourceTempFile.delete()
        destFile
    }

    suspend fun purgeAllPatientData(onComplete: () -> Unit) = withContext(Dispatchers.IO) {
        val mediaDir = context.filesDir
        mediaDir.listFiles()?.forEach { file ->
            if (file.extension.lowercase() in listOf("jpg", "jpeg", "png", "m4a", "aac")) {
                file.delete()
            }
        }
        context.cacheDir.listFiles()?.forEach { file ->
            if (file.extension.lowercase() in listOf("jpg", "jpeg", "png", "m4a", "aac")) {
                file.delete()
            }
        }
        withContext(Dispatchers.Main) {
            onComplete()
        }
    }

    private fun applyExifOrientation(bitmap: Bitmap, file: File): Bitmap {
        val exif = ExifInterface(file.absolutePath)
        val orientation = exif.getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) {
            bitmap.recycle()
        }
        return rotated
    }

    private fun sanitizeId(raw: String): String {
        return raw.replace(Regex("[^A-Za-z0-9_-]"), "")
    }
}
