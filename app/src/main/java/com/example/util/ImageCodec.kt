package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object ImageCodec {
    private const val DATA_URI_PREFIX = "data:image/jpeg;base64,"
    private const val MAX_BASE64_DATA_URI_CHARS = 135_000

    suspend fun compressUriToDataUri(
        context: Context,
        uri: Uri,
        maxDim: Int = 480
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            var inSample = 1
            val longest = max(bounds.outWidth, bounds.outHeight)
            if (longest > maxDim * 2) {
                while ((longest / (inSample * 2)) >= maxDim) {
                    inSample *= 2
                }
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = inSample }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@runCatching null
            compressBitmapToDataUriInternal(decoded, maxDim)
        }.getOrNull()
    }

    suspend fun compressBitmapToDataUri(
        bitmap: Bitmap,
        maxDim: Int = 480
    ): String? = withContext(Dispatchers.IO) {
        runCatching { compressBitmapToDataUriInternal(bitmap, maxDim) }.getOrNull()
    }

    private fun compressBitmapToDataUriInternal(source: Bitmap, maxDim: Int): String? {
        val w = source.width
        val h = source.height
        if (w <= 0 || h <= 0) return null

        val scale = if (w > maxDim || h > maxDim) {
            maxDim.toFloat() / max(w, h).toFloat()
        } else {
            1f
        }
        val target = if (scale < 1f) {
            val matrix = Matrix().apply { postScale(scale, scale) }
            Bitmap.createBitmap(
                source,
                0,
                0,
                w,
                h,
                matrix,
                true
            )
        } else {
            source
        }

        val out = ByteArrayOutputStream()
        var quality = 76
        var encoded: String? = null
        while (quality >= 34) {
            out.reset()
            target.compress(Bitmap.CompressFormat.JPEG, quality, out)
            val candidate = DATA_URI_PREFIX + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            if (candidate.length <= MAX_BASE64_DATA_URI_CHARS) {
                encoded = candidate
                break
            }
            quality -= 12
        }
        if (encoded == null) {
            val smallW = (target.width * 0.65f).roundToInt().coerceAtLeast(160)
            val smallH = (target.height * 0.65f).roundToInt().coerceAtLeast(160)
            val smaller = Bitmap.createScaledBitmap(target, smallW, smallH, true)
            out.reset()
            smaller.compress(Bitmap.CompressFormat.JPEG, 52, out)
            val fallbackCandidate = DATA_URI_PREFIX + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            if (fallbackCandidate.length <= MAX_BASE64_DATA_URI_CHARS) {
                encoded = fallbackCandidate
            }
        }
        return encoded
    }

    fun decodeDataUriToImageBitmap(dataUri: String): ImageBitmap? {
        if (dataUri.isBlank()) return null
        return runCatching {
            val pureBase64 = dataUri.substringAfter("base64,", dataUri).trim()
            val bytes = Base64.decode(pureBase64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }
}
