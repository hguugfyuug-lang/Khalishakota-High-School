package com.example.core

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

object CameraImageHelper {
    fun createTempCameraUri(context: Context): Uri {
        val dir = File(context.cacheDir, "camera_scans").apply {
            if (!exists()) mkdirs()
        }
        val imageFile = File(dir, "scan_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            imageFile,
        )
    }
}
