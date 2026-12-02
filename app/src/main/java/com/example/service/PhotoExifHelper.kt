package com.example.service

import android.content.Context
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.domain.PhotoExifMetadata
import java.io.File
import kotlin.math.atan
import kotlin.math.hypot
import kotlin.math.roundToInt

object PhotoExifHelper {

    private const val FULL_FRAME_DIAG_MM = 43.2666153

    fun createCapturedPhotoUri(context: Context): Uri {
        val dir = File(context.cacheDir, "photos").apply { mkdirs() }
        val file = File(dir, "estenopo_site_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun computeRectilinearFov(
        orientedWidthPx: Int,
        orientedHeightPx: Int,
        focal35mm: Double
    ): Pair<Double, Double> {
        val safeFocal = focal35mm.coerceIn(8.0, 400.0)
        val w = orientedWidthPx.coerceAtLeast(1).toDouble()
        val h = orientedHeightPx.coerceAtLeast(1).toDouble()
        val diagPx = hypot(w, h)
        val sensorW = FULL_FRAME_DIAG_MM * (w / diagPx)
        val sensorH = FULL_FRAME_DIAG_MM * (h / diagPx)
        val fovH = Math.toDegrees(2.0 * atan(sensorW / (2.0 * safeFocal))).coerceIn(10.0, 145.0)
        val fovV = Math.toDegrees(2.0 * atan(sensorH / (2.0 * safeFocal))).coerceIn(10.0, 145.0)
        return fovH to fovV
    }

    fun parseExifRational(raw: String?): Double? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        if (trimmed.contains('/')) {
            val parts = trimmed.split('/')
            if (parts.size == 2) {
                val num = parts[0].trim().toDoubleOrNull() ?: return null
                val den = parts[1].trim().toDoubleOrNull() ?: return null
                if (den == 0.0) return null
                return num / den
            }
        }
        return trimmed.toDoubleOrNull()
    }

    fun formatExposureTime(seconds: Double?): String? {
        if (seconds == null || seconds <= 0.0) return null
        return if (seconds < 0.5) {
            val denom = (1.0 / seconds).roundToInt().coerceAtLeast(1)
            "1/${denom}s"
        } else {
            "${"%.1f".format(seconds)}s"
        }
    }

    fun readExifMetadata(context: Context, uri: Uri): PhotoExifMetadata {
        val resolver = context.contentResolver

        // 1. Decode image dimensions cleanly without allocating pixels
        var rawWidth = 0
        var rawHeight = 0
        try {
            resolver.openInputStream(uri)?.use { stream ->
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeStream(stream, null, opts)
                rawWidth = opts.outWidth
                rawHeight = opts.outHeight
            }
        } catch (_: Exception) {
        }

        // 2. Read EXIF tags
        var make: String? = null
        var model: String? = null
        var focalMm: Double? = null
        var focal35: Double? = null
        var focalPlaneXRes: Double? = null
        var focalPlaneUnit: Int = 0
        var exifW = 0
        var exifH = 0
        var orientation = ExifInterface.ORIENTATION_NORMAL
        var fNumber: Double? = null
        var expTimeSec: Double? = null
        var iso: Int? = null
        var dateTime: String? = null
        var lat: Double? = null
        var lon: Double? = null
        var imgDirection: Double? = null

        try {
            resolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim()?.takeIf { it.isNotEmpty() }
                model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim()?.takeIf { it.isNotEmpty() }
                focalMm = parseExifRational(exif.getAttribute(ExifInterface.TAG_FOCAL_LENGTH))
                    ?.takeIf { it > 0.0 }
                val raw35 = exif.getAttributeInt(ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM, 0)
                if (raw35 > 0) focal35 = raw35.toDouble()

                focalPlaneXRes = parseExifRational(exif.getAttribute(ExifInterface.TAG_FOCAL_PLANE_X_RESOLUTION))
                    ?.takeIf { it > 0.0 }
                focalPlaneUnit = exif.getAttributeInt(ExifInterface.TAG_FOCAL_PLANE_RESOLUTION_UNIT, 0)

                exifW = exif.getAttributeInt(ExifInterface.TAG_PIXEL_X_DIMENSION, 0)
                if (exifW <= 0) exifW = exif.getAttributeInt(ExifInterface.TAG_IMAGE_WIDTH, 0)
                exifH = exif.getAttributeInt(ExifInterface.TAG_PIXEL_Y_DIMENSION, 0)
                if (exifH <= 0) exifH = exif.getAttributeInt(ExifInterface.TAG_IMAGE_LENGTH, 0)

                orientation = exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )

                fNumber = parseExifRational(exif.getAttribute(ExifInterface.TAG_F_NUMBER))
                    ?.takeIf { it > 0.0 }
                expTimeSec = parseExifRational(exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME))
                    ?.takeIf { it > 0.0 }
                val rawIso = exif.getAttributeInt(ExifInterface.TAG_ISO_SPEED_RATINGS, 0)
                    .takeIf { it > 0 }
                    ?: exif.getAttributeInt("PhotographicSensitivity", 0)
                if (rawIso > 0) iso = rawIso

                dateTime = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                    ?: exif.getAttribute(ExifInterface.TAG_DATETIME)

                val latLong = FloatArray(2)
                @Suppress("DEPRECATION")
                if (exif.getLatLong(latLong)) {
                    val dLat = latLong[0].toDouble()
                    val dLon = latLong[1].toDouble()
                    if (dLat in -85.0..85.0 && dLon in -180.0..180.0 && (dLat != 0.0 || dLon != 0.0)) {
                        lat = dLat
                        lon = dLon
                    }
                }

                imgDirection = parseExifRational(exif.getAttribute(ExifInterface.TAG_GPS_IMG_DIRECTION))
                    ?.takeIf { it in 0.0..360.0 }
            }
        } catch (_: Exception) {
        }

        val finalRawW = if (rawWidth > 0) rawWidth else if (exifW > 0) exifW else 4000
        val finalRawH = if (rawHeight > 0) rawHeight else if (exifH > 0) exifH else 3000

        val rotDeg = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90,
            ExifInterface.ORIENTATION_TRANSPOSE -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270,
            ExifInterface.ORIENTATION_TRANSVERSE -> 270
            else -> 0
        }
        val swapDims = rotDeg == 90 || rotDeg == 270
        val orientedW = if (swapDims) finalRawH else finalRawW
        val orientedH = if (swapDims) finalRawW else finalRawH

        // Resolve 35mm-equivalent focal length
        var isEstimated = false
        val resolvedFocal35: Double = when {
            focal35 != null -> focal35!!
            focalMm != null && focalPlaneXRes != null && focalPlaneUnit in listOf(2, 3, 4, 5) -> {
                val unitMm = when (focalPlaneUnit) {
                    2 -> 25.4      // inch
                    3 -> 10.0      // cm
                    4 -> 1.0       // mm
                    5 -> 0.001     // micrometer
                    else -> 25.4
                }
                val longPx = maxOf(finalRawW, finalRawH).toDouble()
                val sensorLongMm = (longPx / focalPlaneXRes!!) * unitMm
                if (sensorLongMm in 2.5..50.0) {
                    (focalMm!! * (36.0 / sensorLongMm)).coerceIn(10.0, 300.0)
                } else {
                    isEstimated = true
                    estimateFocal35FromPhysical(focalMm!!)
                }
            }
            focalMm != null -> {
                isEstimated = true
                estimateFocal35FromPhysical(focalMm!!)
            }
            else -> {
                isEstimated = true
                26.0
            }
        }

        val (fovH, fovV) = computeRectilinearFov(orientedW, orientedH, resolvedFocal35)

        val makeModelLabel = when {
            make != null && model != null -> {
                if (model!!.startsWith(make!!, ignoreCase = true)) model!! else "$make $model"
            }
            model != null -> model
            make != null -> make
            else -> null
        }

        return PhotoExifMetadata(
            uriString = uri.toString(),
            cameraMakeModel = makeModelLabel,
            focalLengthMm = focalMm,
            focalLength35mm = focal35,
            effectiveFocal35mm = resolvedFocal35,
            isFocalEstimated = isEstimated,
            fNumber = fNumber,
            exposureTimeFormatted = formatExposureTime(expTimeSec),
            iso = iso,
            imageWidthPx = orientedW,
            imageHeightPx = orientedH,
            rotationDegrees = rotDeg,
            photoFovHorizontalDeg = fovH,
            photoFovVerticalDeg = fovV,
            exifLatitude = lat,
            exifLongitude = lon,
            exifAzimuthDeg = imgDirection,
            capturedDateTime = dateTime
        )
    }

    private fun estimateFocal35FromPhysical(focalMm: Double): Double {
        return when {
            focalMm < 10.0 -> (focalMm * 5.6).coerceIn(13.0, 85.0)
            focalMm < 20.0 -> (focalMm * 1.6).coerceIn(14.0, 35.0)
            else -> focalMm.coerceIn(18.0, 300.0)
        }
    }
}
