package com.example.ops

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

data class CompressedMediaResult(
    val webpFile: File?,
    val webpBytes: ByteArray,
    val originalBytes: Long,
    val compressedBytes: Long,
    val width: Int,
    val height: Int,
    val qualityUsed: Int,
    val mimeType: String = "image/webp"
)

/**
 * Compresses & converts images into WebP (max 1280px edge, adaptive <= 350 KB)
 * before storing or preparing for future CDN/cloud upload.
 */
object MediaOptimizer {
    private const val MAX_EDGE_PX = 1280
    private const val TARGET_MAX_BYTES = 350 * 1024

    @Suppress("DEPRECATION")
    internal fun selectedCompressFormat(): Bitmap.CompressFormat =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            Bitmap.CompressFormat.WEBP
        }

    suspend fun compressUriToWebp(
        context: Context,
        uri: Uri,
        saveToInternalStorage: Boolean = true,
        fileNamePrefix: String = "receipt"
    ): Result<CompressedMediaResult> = withContext(Dispatchers.IO) {
        runCatching {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("تعذر قراءة الصورة المختارة")
            compressBytesToWebp(
                context = context,
                rawBytes = rawBytes,
                saveToInternalStorage = saveToInternalStorage,
                fileNamePrefix = fileNamePrefix
            )
        }
    }

    fun compressBytesToWebp(
        context: Context?,
        rawBytes: ByteArray,
        saveToInternalStorage: Boolean = false,
        fileNamePrefix: String = "media"
    ): CompressedMediaResult {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
        val sampleSize = computeInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, MAX_EDGE_PX, MAX_EDGE_PX)

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
            ?: error("صيغة الصورة غير مدعومة")

        return try {
            compressBitmapToWebp(
                context = context,
                bitmap = decoded,
                originalBytes = rawBytes.size.toLong(),
                saveToInternalStorage = saveToInternalStorage,
                fileNamePrefix = fileNamePrefix
            )
        } finally {
            decoded.recycle()
        }
    }

    fun compressBitmapToWebp(
        context: Context?,
        bitmap: Bitmap,
        originalBytes: Long = bitmap.byteCount.toLong(),
        saveToInternalStorage: Boolean = false,
        fileNamePrefix: String = "media"
    ): CompressedMediaResult {
        val scaled = scaleDownIfNeeded(bitmap, MAX_EDGE_PX)
        val format = selectedCompressFormat()
        return try {
            var quality = 82
            val baos = ByteArrayOutputStream()
            scaled.compress(format, quality, baos)
            while (baos.size() > TARGET_MAX_BYTES && quality > 45) {
                quality -= 10
                baos.reset()
                scaled.compress(format, quality, baos)
            }
            val outBytes = baos.toByteArray()

            val savedFile = if (saveToInternalStorage && context != null) {
                val dir = File(context.filesDir, "media_webp").apply { mkdirs() }
                val outFile = File(dir, "${fileNamePrefix}_${System.currentTimeMillis()}.webp")
                FileOutputStream(outFile).use { it.write(outBytes) }
                outFile
            } else null

            CompressedMediaResult(
                webpFile = savedFile,
                webpBytes = outBytes,
                originalBytes = originalBytes,
                compressedBytes = outBytes.size.toLong(),
                width = scaled.width,
                height = scaled.height,
                qualityUsed = quality
            )
        } finally {
            if (scaled !== bitmap) scaled.recycle()
        }
    }

    private fun computeInSampleSize(srcW: Int, srcH: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (srcH > reqH || srcW > reqW) {
            val halfH = srcH / 2
            val halfW = srcW / 2
            while ((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun scaleDownIfNeeded(bmp: Bitmap, maxEdge: Int): Bitmap {
        val w = bmp.width
        val h = bmp.height
        val maxDim = maxOf(w, h)
        if (maxDim <= maxEdge || maxDim <= 0) return bmp
        val ratio = maxEdge.toFloat() / maxDim.toFloat()
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bmp, newW, newH, true)
    }
}
