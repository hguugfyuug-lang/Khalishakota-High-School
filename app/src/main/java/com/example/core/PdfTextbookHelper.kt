package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

object PdfTextbookHelper {
    private const val TAG = "PdfTextbookHelper"

    suspend fun getPageCount(context: Context, uriString: String): Int = withContext(Dispatchers.IO) {
        if (uriString.isBlank()) return@withContext 0
        try {
            val uri = Uri.parse(uriString)
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    return@withContext renderer.pageCount
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read PDF page count", e)
        }
        0
    }

    suspend fun renderPdfPage(
        context: Context,
        uriString: String,
        pageIndexZeroBased: Int,
        maxWidthPx: Int = 1080,
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (uriString.isBlank()) return@withContext null
        try {
            val uri = Uri.parse(uriString)
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount <= 0) return@withContext null
                    val safeIndex = pageIndexZeroBased.coerceIn(0, renderer.pageCount - 1)
                    renderer.openPage(safeIndex).use { page ->
                        val scale = maxWidthPx.toFloat() / page.width.coerceAtLeast(1)
                        val width = (page.width * scale).toInt().coerceIn(320, 1400)
                        val height = (page.height * scale).toInt().coerceIn(320, 2000)
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bitmap)
                        canvas.drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        return@withContext bitmap
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to render PDF page $pageIndexZeroBased", e)
        }
        null
    }

    suspend fun loadScaledBitmapFromUri(
        context: Context,
        uri: Uri,
        maxDimPx: Int = 1280,
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val raw = android.graphics.BitmapFactory.decodeStream(input) ?: return@withContext null
                val maxSide = maxOf(raw.width, raw.height)
                if (maxSide <= maxDimPx) return@withContext raw
                val ratio = maxDimPx.toFloat() / maxSide.toFloat()
                val targetW = (raw.width * ratio).toInt().coerceAtLeast(1)
                val targetH = (raw.height * ratio).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(raw, targetW, targetH, true)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode image uri", e)
            null
        }
    }

    fun bitmapToJpegBytes(bitmap: Bitmap, quality: Int = 80): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return out.toByteArray()
    }
}
