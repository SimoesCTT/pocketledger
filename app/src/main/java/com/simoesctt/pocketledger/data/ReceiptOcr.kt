package com.simoesctt.pocketledger.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File

/**
 * On-device receipt OCR using the bundled ML Kit Latin text model.
 * The model ships inside the APK: no Play services download, no network,
 * no INTERNET permission, and the image never leaves the phone.
 */
object ReceiptOcr {

    fun recognise(context: Context, uri: Uri, onResult: (Result<String>) -> Unit) {
        val bitmap = runCatching { decodeDownsampled(context, uri) }.getOrElse {
            onResult(Result.failure(it)); return
        }
        if (bitmap == null) {
            onResult(Result.failure(IllegalStateException("Could not read that image.")))
            return
        }
        val recogniser = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recogniser.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { text ->
                recogniser.close()
                if (text.text.isBlank()) {
                    onResult(Result.failure(IllegalStateException("No text found — try a sharper, well-lit photo, or paste the receipt text.")))
                } else onResult(Result.success(text.text))
            }
            .addOnFailureListener { error ->
                recogniser.close()
                onResult(Result.failure(error))
            }
    }

    /** Decodes at most ~2048px on the long edge and applies EXIF rotation. */
    private fun decodeDownsampled(context: Context, uri: Uri): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1024) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: return null

        val rotation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)
        if (rotation == 0f) return bitmap
        val matrix = Matrix().apply { postRotate(rotation) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    /** Temp file for the system camera app; deleted by the caller after OCR. */
    fun newReceiptFile(context: Context): File {
        val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
        return File(dir, "receipt-${System.currentTimeMillis()}.jpg")
    }
}
