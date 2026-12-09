package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object ReceiptImageHelper {
    private const val RECEIPTS_DIR = "receipts"
    private const val CAPTURES_DIR = "captures"
    private const val MAX_DIMENSION = 1200

    fun getReceiptFile(context: Context, fileName: String?): File? {
        if (fileName.isNullOrBlank()) return null
        val safeName = File(fileName).name
        val file = File(File(context.filesDir, RECEIPTS_DIR), safeName)
        return if (file.exists() && file.length() > 0L) file else null
    }

    fun createCameraCaptureUri(context: Context): Pair<Uri, File> {
        val captureDir = File(context.cacheDir, CAPTURES_DIR).apply { mkdirs() }
        val captureFile = File(captureDir, "capture_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            captureFile
        )
        return uri to captureFile
    }

    suspend fun saveCompressedReceipt(context: Context, sourceUri: Uri): String? =
        withContext(Dispatchers.IO) {
            try {
                val receiptsDir = File(context.filesDir, RECEIPTS_DIR).apply { mkdirs() }
                val targetName = "rcpt_${UUID.randomUUID().toString().replace("-", "").take(16)}.jpg"
                val targetFile = File(receiptsDir, targetName)

                val decoded = decodeSampledBitmap(context, sourceUri, MAX_DIMENSION)
                    ?: return@withContext null
                val rotated = applyExifRotation(context, sourceUri, decoded)

                FileOutputStream(targetFile).use { out ->
                    rotated.compress(Bitmap.CompressFormat.JPEG, 78, out)
                }
                if (rotated !== decoded) {
                    decoded.recycle()
                }
                rotated.recycle()

                targetName
            } catch (_: Exception) {
                null
            }
        }

    fun deleteReceiptFile(context: Context, fileName: String?) {
        if (fileName.isNullOrBlank()) return
        val safeName = File(fileName).name
        val file = File(File(context.filesDir, RECEIPTS_DIR), safeName)
        if (file.exists()) {
            file.delete()
        }
    }

    fun shareReceiptImage(context: Context, fileName: String?, title: String): Boolean {
        val file = getReceiptFile(context, fileName) ?: return false
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "رسید: $title")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "ذخیره یا اشتراک‌گذاری تصویر رسید").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun decodeSampledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        }
        val origW = options.outWidth
        val origH = options.outHeight
        if (origW <= 0 || origH <= 0) return null

        var sampleSize = 1
        while (origW / sampleSize > maxDim * 2 || origH / sampleSize > maxDim * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val maxCurrent = maxOf(raw.width, raw.height)
        if (maxCurrent <= maxDim) return raw

        val scale = maxDim.toFloat() / maxCurrent.toFloat()
        val targetW = (raw.width * scale).toInt().coerceAtLeast(1)
        val targetH = (raw.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(raw, targetW, targetH, true)
        if (scaled !== raw) {
            raw.recycle()
        }
        return scaled
    }

    private fun applyExifRotation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        val orientation = try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return bitmap

        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
