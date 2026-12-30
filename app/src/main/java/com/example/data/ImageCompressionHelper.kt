package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

data class CompressedPhotoResult(
    val fullBase64: String,
    val coverBase64: String
)

object ImageCompressionHelper {
    private const val FULL_MAX_DIM = 720
    private const val FULL_MAX_BYTES = 110_000 // ~147k base64 chars, well under 220k rule limit
    private const val COVER_MAX_DIM = 420
    private const val COVER_MAX_BYTES = 48_000 // ~64k base64 chars, well under 160k rule limit

    suspend fun compressUri(context: Context, uri: Uri): Result<CompressedPhotoResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                require(bounds.outWidth > 0 && bounds.outHeight > 0) {
                    "Unable to read selected image."
                }

                var sampleSize = 1
                while (max(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > FULL_MAX_DIM * 2) {
                    sampleSize *= 2
                }

                val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val rawBitmap = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                } ?: error("Unable to decode selected image.")

                val fullScaled = scaleDown(rawBitmap, FULL_MAX_DIM)
                val fullBytes = compressUnderLimit(fullScaled, FULL_MAX_BYTES)
                val fullBase64 = Base64.encodeToString(fullBytes, Base64.NO_WRAP)

                val coverScaled = scaleDown(fullScaled, COVER_MAX_DIM)
                val coverBytes = compressUnderLimit(coverScaled, COVER_MAX_BYTES)
                val coverBase64 = Base64.encodeToString(coverBytes, Base64.NO_WRAP)

                if (coverScaled !== fullScaled) coverScaled.recycle()
                if (fullScaled !== rawBitmap) fullScaled.recycle()
                rawBitmap.recycle()

                CompressedPhotoResult(
                    fullBase64 = fullBase64,
                    coverBase64 = coverBase64
                )
            }
        }

    private fun scaleDown(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        val w = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val h = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, w, h, true)
    }

    private fun compressUnderLimit(bitmap: Bitmap, maxBytes: Int): ByteArray {
        val stream = ByteArrayOutputStream()
        var quality = 78
        var bytes: ByteArray
        do {
            stream.reset()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
            bytes = stream.toByteArray()
            quality -= 10
        } while (bytes.size > maxBytes && quality >= 28)
        return bytes
    }
}
