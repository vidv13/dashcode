package com.vidv13.dashcode.mobile.scan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.vidv13.dashcode.shared.QrDecoder
import com.vidv13.dashcode.shared.QrEncoder
import com.vidv13.dashcode.shared.QrIconFinder
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.Base64
import javax.inject.Inject
import kotlin.math.max

sealed interface QrResult {
    data class Found(val content: String, val icon: String? = null) : QrResult
    data class Failed(val message: String) : QrResult
    data object Cancelled : QrResult
}

interface QrSource {
    suspend fun fromCamera(): QrResult
    suspend fun fromImage(uri: Uri): QrResult
}

class DeviceQrSource @Inject constructor(@ApplicationContext private val context: Context) : QrSource {

    // Google Play services shows the camera screen, so the app needs no camera permission
    override suspend fun fromCamera(): QrResult {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .enableAutoZoom()
            .build()
        var task: Task<Barcode>? = null
        return try {
            task = GmsBarcodeScanning.getClient(context, options).startScan()
            val content = task.await().rawValue
            if (content.isNullOrBlank()) QrResult.Failed("That QR code has no text in it") else QrResult.Found(content)
        } catch (e: CancellationException) {
            if (task?.isCanceled == true) QrResult.Cancelled else throw e
        } catch (e: Exception) {
            Log.w(TAG, "Camera scan failed", e)
            QrResult.Failed("The scanner isn't ready. Try again in a minute, or use an image.")
        }
    }

    override suspend fun fromImage(uri: Uri): QrResult = withContext(Dispatchers.Default) {
        try {
            val original = load(uri)
            // Large photos often decode only once scaled down, small codes only at full size
            val found = sequenceOf(1600, 800, 3200).firstNotNullOfOrNull { decode(original, it) }
            if (found == null || found.content.isBlank()) QrResult.Failed("No QR code found in that image") else found
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not read image", e)
            QrResult.Failed("Couldn't open that image")
        }
    }

    private fun load(uri: Uri): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
        val options = BitmapFactory.Options().apply {
            inSampleSize = max(1, max(bounds.outWidth, bounds.outHeight) / MAX_LOADED_SIZE)
        }
        return open(uri).use { BitmapFactory.decodeStream(it, null, options) } ?: throw IOException("Not an image")
    }

    private fun open(uri: Uri): InputStream =
        context.contentResolver.openInputStream(uri) ?: throw IOException("Image is not available")

    private fun decode(original: Bitmap, maxSize: Int): QrResult.Found? {
        val scale = minOf(1f, maxSize.toFloat() / max(original.width, original.height))
        val width = max(1, (original.width * scale).toInt())
        val height = max(1, (original.height * scale).toInt())
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply {
            // Transparent areas would otherwise read as black and hide the code
            drawColor(Color.WHITE)
            drawBitmap(Bitmap.createScaledBitmap(original, width, height, true), 0f, 0f, null)
        }
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        return QrDecoder.decode(pixels, width, height)?.let {
            QrResult.Found(it, findIcon(it, pixels, width, height))
        }
    }

    // The code matters more than its icon, so any trouble here just leaves the icon out
    private fun findIcon(content: String, pixels: IntArray, width: Int, height: Int): String? = try {
        QrIconFinder.find(pixels, width, height)
            ?.takeIf { QrEncoder.encodeWithIcon(content, it.width, it.height) != null }
            ?.let { icon ->
                val bitmap = Bitmap.createBitmap(icon.pixels, icon.width, icon.height, Bitmap.Config.ARGB_8888)
                val bytes = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                Base64.getEncoder().encodeToString(bytes.toByteArray())
            }
    } catch (e: Exception) {
        Log.w(TAG, "Could not read the icon", e)
        null
    }

    private companion object {
        const val TAG = "QrSource"
        const val MAX_LOADED_SIZE = 3200
    }
}
