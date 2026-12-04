package com.example.service

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.ui.components.ViewerDisplayMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ImageExportHelper {

    fun buildSuggestedFilename(mode: ViewerDisplayMode, cameraName: String): String {
        val cleanCam = cameraName
            .replace(Regex("[^A-Za-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "Estenopo" }
            .take(20)
        val modeSlug = when (mode) {
            ViewerDisplayMode.PAPER_REAL -> "Papel"
            ViewerDisplayMode.SIM_3D -> "3D"
            ViewerDisplayMode.PHOTO_OVERLAY -> "Foto"
            ViewerDisplayMode.TECHNICAL_TRAILS -> "Trazas"
        }
        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "Estenopo_${cleanCam}_${modeSlug}_$ts.png"
    }

    /**
     * Zero-permission MediaStore gallery export on Android 10+ (API 29+).
     * Older devices (API 24..28) use SAF CreateDocument via [writeBitmapToUri].
     */
    fun saveBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        filename: String
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/EstenopoSolar")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        return try {
            val written = resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            } ?: false
            if (!written) {
                resolver.delete(uri, null, null)
                return false
            }
            val publishValues = ContentValues().apply {
                put(MediaStore.Images.Media.IS_PENDING, 0)
            }
            resolver.update(uri, publishValues, null, null)
            true
        } catch (_: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            false
        }
    }

    fun writeBitmapToUri(context: Context, uri: Uri, bitmap: Bitmap): Boolean {
        return try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            } ?: false
        } catch (_: Exception) {
            false
        }
    }
}
