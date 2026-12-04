package com.example.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.ExifInterface
import android.net.Uri
import android.opengl.Matrix as GlMatrix
import android.os.Build
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.example.domain.AstronomicalWindow
import com.example.domain.CameraConfig
import com.example.domain.ContainerGeometry
import com.example.domain.HorizonObstructionProfile
import com.example.domain.OpticsMetrics
import com.example.domain.PhotoOverlayState
import com.example.domain.SolarAstronomyEngine
import com.example.domain.SolarDomeArc3D
import com.example.domain.SolarTrailCurve
import com.example.domain.SunRaySample3D
import com.example.ui.components.Camera3DViewMode
import com.example.ui.theme.CelestialCyan
import com.example.ui.theme.PaperEmulsionHorizon
import com.example.ui.theme.PaperEmulsionMid
import com.example.ui.theme.PaperEmulsionTop
import com.example.ui.theme.PaperGroundSilhouette
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.TrailEquinoxCopper
import com.example.ui.theme.TrailSummerGold
import com.example.ui.theme.TrailWinterCyan
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

object VisualizationBitmapRenderer {

    fun renderPaperBitmap(
        config: CameraConfig,
        metrics: OpticsMetrics,
        window: AstronomicalWindow,
        curves: List<SolarTrailCurve>,
        horizonCurve: List<Pair<Float, Float>>,
        horizonProfile: HorizonObstructionProfile,
        isNegativeView: Boolean,
        widthPx: Int = 1600
    ): Bitmap {
        val aspect = (metrics.optimalPaperWidthMm / metrics.optimalPaperHeightMm)
            .toFloat()
            .coerceIn(1.15f, 2.15f)
        val safeW = widthPx.coerceIn(320, 2400)
        val safeH = (safeW / aspect).roundToInt().coerceIn(240, 2000)

        val bitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawRealisticPaperToCanvas(
            canvas = canvas,
            rect = RectF(0f, 0f, safeW.toFloat(), safeH.toFloat()),
            config = config,
            metrics = metrics,
            window = window,
            curves = curves,
            horizonCurve = horizonCurve,
            horizonProfile = horizonProfile,
            isNegativeView = isNegativeView
        )
        return bitmap
    }

    fun drawRealisticPaperToCanvas(
        canvas: Canvas,
        rect: RectF,
        config: CameraConfig,
        metrics: OpticsMetrics,
        window: AstronomicalWindow,
        curves: List<SolarTrailCurve>,
        horizonCurve: List<Pair<Float, Float>>,
        horizonProfile: HorizonObstructionProfile,
        isNegativeView: Boolean
    ) {
        val w = rect.width()
        val h = rect.height()
        val profile = config.paperType.visualProfile

        canvas.save()
        canvas.clipRect(rect)

        val durationLog = (ln(window.durationDays.toDouble().coerceAtLeast(1.0) + 1.0) / ln(185.0))
            .toFloat().coerceIn(0.25f, 1.25f)
        val isoOverexposure = (config.paperType.isoEquivalent / 6.0).toFloat().coerceIn(0.7f, 4.5f)
        val fStopAttenuation = (180.0 / metrics.fStop.coerceAtLeast(40.0)).toFloat().coerceIn(0.45f, 1.8f)
        val burnIntensity = (durationLog * fStopAttenuation * profile.contrastBoost).coerceIn(0.35f, 1.55f)

        // 1. Sky emulsion gradient
        val skyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = if (!isNegativeView) {
                LinearGradient(
                    rect.left, rect.top, rect.left, rect.bottom,
                    intArrayOf(
                        profile.skyZenithColor.toArgb(),
                        profile.skyMidColor.toArgb(),
                        profile.skyHorizonColor.toArgb(),
                        profile.groundTintColor.toArgb()
                    ),
                    floatArrayOf(0f, 0.58f, 0.92f, 1f),
                    Shader.TileMode.CLAMP
                )
            } else {
                val midNeg = lerp(profile.negativeSkyTint, profile.negativePaperBase, 0.45f)
                LinearGradient(
                    rect.left, rect.top, rect.left, rect.bottom,
                    intArrayOf(
                        profile.negativeSkyTint.toArgb(),
                        midNeg.toArgb(),
                        profile.negativePaperBase.toArgb()
                    ),
                    floatArrayOf(0f, 0.65f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        }
        canvas.drawRect(rect, skyPaint)

        // 2. Horizon & obstacle silhouette
        if (horizonCurve.size >= 2) {
            val groundPath = Path()
            val hasObstructions = horizonProfile.hasObstructions
            horizonCurve.forEachIndexed { idx, (u, v) ->
                val px = rect.left + u * w
                val hillUndulation = if (hasObstructions) 0f else {
                    (sin(u * 13.0) * 0.012 + cos(u * 29.0) * 0.006).toFloat() * h
                }
                val py = rect.top + v * h + hillUndulation
                if (idx == 0) groundPath.moveTo(px, py) else groundPath.lineTo(px, py)
            }
            groundPath.lineTo(rect.left + w * 1.15f, rect.top + h * 1.2f)
            groundPath.lineTo(rect.left - w * 0.15f, rect.top + h * 1.2f)
            groundPath.close()

            val groundColor = if (!isNegativeView) {
                profile.groundTintColor.copy(alpha = if (hasObstructions) 0.96f else 0.90f).toArgb()
            } else {
                profile.negativePaperBase.copy(alpha = 0.88f).toArgb()
            }
            canvas.drawPath(groundPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = groundColor })

            val midHorizonY = rect.top + (horizonCurve[horizonCurve.size / 2].second * h).coerceIn(0f, h)
            val glowTop = (midHorizonY - h * 0.14f).coerceAtLeast(rect.top)
            val glowBot = (midHorizonY + h * 0.10f).coerceAtMost(rect.bottom)
            if (glowBot > glowTop + 1f) {
                val glowColor = (if (!isNegativeView) profile.skyHorizonColor else profile.negativeSkyTint)
                    .copy(alpha = 0.28f).toArgb()
                val horizonGlowPaint = Paint().apply {
                    shader = LinearGradient(
                        rect.left, glowTop, rect.left, glowBot,
                        intArrayOf(Color.TRANSPARENT, glowColor, Color.TRANSPARENT),
                        floatArrayOf(0f, 0.5f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(rect.left, glowTop, rect.right, glowBot, horizonGlowPaint)
            }
        }

        // 3. Physical sun disc + Rayleigh diffraction blur spot width
        val blurScale = (metrics.blurCircleMm / metrics.rayleighPinholeMm.coerceAtLeast(0.1)).toFloat().coerceIn(0.85f, 3.0f)
        val coreWidthPx = (w * 0.0040f * blurScale).coerceIn(1.5f, 14f)
        val haloWidthPx = coreWidthPx * 2.9f * profile.halationSpread * (if (isoOverexposure > 2f) 1.7f else 1f)

        val halfTanH = tan(Math.toRadians(metrics.horizontalFovDeg / 2.0).coerceIn(0.1, 1.45)).toFloat()
        val halfTanV = tan(Math.toRadians(metrics.verticalFovDeg / 2.0).coerceIn(0.1, 1.45)).toFloat()

        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = if (isNegativeView) haloWidthPx * 0.85f else haloWidthPx
        }
        val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = coreWidthPx
        }

        for (curve in curves) {
            val pts = curve.points
            if (pts.size < 2) continue
            for (i in 0 until pts.size - 1) {
                val p0 = pts[i]
                val p1 = pts[i + 1]
                val trans = (p0.transmission + p1.transmission) * 0.5f
                if (trans <= 0.05f) continue

                val midU = (p0.u + p1.u) * 0.5f
                val midV = (p0.v + p1.v) * 0.5f
                val dy = ((midV - 0.5f) * 2f) * halfTanV
                val cosFalloff = if (config.geometry == ContainerGeometry.FLAT_BOX) {
                    val dx = ((midU - 0.5f) * 2f) * halfTanH
                    val cosTh = 1f / sqrt(1f + dx * dx + dy * dy)
                    cosTh.pow(4f).coerceIn(0.18f, 1.0f)
                } else {
                    val cosTh = 1f / sqrt(1f + dy * dy)
                    cosTh.pow(2f).coerceIn(0.35f, 1.0f)
                }

                val x0 = rect.left + p0.u * w
                val y0 = rect.top + p0.v * h
                val x1 = rect.left + p1.u * w
                val y1 = rect.top + p1.v * h
                val segBurn = burnIntensity * cosFalloff

                if (!isNegativeView) {
                    val hColor = lerp(profile.trailFadedColor, profile.trailGlowColor, trans)
                    val cColor = lerp(profile.trailGlowColor, profile.trailCoreColor, trans)
                    haloPaint.color = hColor.copy(alpha = (0.20f * trans * segBurn).coerceIn(0.03f, 0.55f)).toArgb()
                    corePaint.color = cColor.copy(alpha = (0.80f * trans * segBurn).coerceIn(0.10f, 0.96f)).toArgb()
                } else {
                    haloPaint.color = profile.negativeBurnColor.copy(alpha = (0.22f * trans * segBurn).coerceIn(0.04f, 0.55f)).toArgb()
                    corePaint.color = profile.negativeBurnColor.copy(alpha = (0.84f * trans * segBurn).coerceIn(0.12f, 0.95f)).toArgb()
                }
                canvas.drawLine(x0, y0, x1, y1, haloPaint)
                canvas.drawLine(x0, y0, x1, y1, corePaint)
            }
        }

        // 4. Natural pinhole cos^4 vignetting
        val edgeDarkening = (1.0f - (metrics.edgeIlluminationPercent / 100.0).toFloat()).coerceIn(0.05f, 0.55f)
        val vigAlpha = (profile.vignetteStrength * 0.65f + edgeDarkening * 0.72f).coerceIn(0.18f, 0.78f)
        val vigColor = (if (!isNegativeView) androidx.compose.ui.graphics.Color.Black else androidx.compose.ui.graphics.Color(0xFF4A3F38))
            .copy(alpha = vigAlpha).toArgb()
        val vigPaint = Paint().apply {
            shader = RadialGradient(
                rect.centerX(), rect.centerY(),
                max(w, h) * 0.74f,
                intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, vigColor),
                floatArrayOf(0f, 0.42f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, vigPaint)

        // 5. Micro-grain specks
        val grainCount = (220 + (profile.grainStrength * 340)).toInt()
        val grainDotColor = if (!isNegativeView) Color.WHITE else Color.rgb(62, 53, 46)
        val grainMaxAlpha = 0.085f * profile.grainStrength
        val dotRadius = (w * 0.0012f).coerceIn(0.8f, 2.2f) * (if (profile.grainStrength > 0.5f) 1.25f else 0.95f)
        val grainPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until grainCount) {
            val fx = fractFloat(sin(i * 12.9898f + 1.23f) * 43758.545f)
            val fy = fractFloat(sin(i * 78.233f + 4.56f) * 24634.635f)
            val fa = fractFloat(sin(i * 45.164f + 7.89f) * 19582.123f)
            grainPaint.color = Color.argb(
                ((fa * grainMaxAlpha) * 255f).toInt().coerceIn(0, 255),
                Color.red(grainDotColor),
                Color.green(grainDotColor),
                Color.blue(grainDotColor)
            )
            canvas.drawCircle(rect.left + fx * w, rect.top + fy * h, dotRadius, grainPaint)
        }

        // 6. Darkroom margin frame
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = (if (!isNegativeView) Color.argb(140, 6, 8, 13) else Color.argb(140, 246, 242, 234))
            style = Paint.Style.STROKE
            strokeWidth = (w * 0.006f).coerceIn(2f, 10f)
        }
        canvas.drawRect(rect, framePaint)
        canvas.restore()
    }

    fun renderTechnicalTrailsBitmap(
        metrics: OpticsMetrics,
        curves: List<SolarTrailCurve>,
        horizonCurve: List<Pair<Float, Float>>,
        widthPx: Int = 1600
    ): Bitmap {
        val aspect = (metrics.optimalPaperWidthMm / metrics.optimalPaperHeightMm)
            .toFloat()
            .coerceIn(1.15f, 2.15f)
        val safeW = widthPx.coerceIn(320, 2400)
        val safeH = (safeW / aspect).roundToInt().coerceIn(240, 2000)

        val bitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawTechnicalTrailsToCanvas(
            canvas = canvas,
            rect = RectF(0f, 0f, safeW.toFloat(), safeH.toFloat()),
            curves = curves,
            horizonCurve = horizonCurve
        )
        return bitmap
    }

    fun drawTechnicalTrailsToCanvas(
        canvas: Canvas,
        rect: RectF,
        curves: List<SolarTrailCurve>,
        horizonCurve: List<Pair<Float, Float>>
    ) {
        val w = rect.width()
        val h = rect.height()
        canvas.save()
        canvas.clipRect(rect)

        // Emulsion background gradient
        val bgPaint = Paint().apply {
            shader = LinearGradient(
                rect.left, rect.top, rect.left, rect.bottom,
                intArrayOf(
                    PaperEmulsionTop.toArgb(),
                    PaperEmulsionMid.toArgb(),
                    PaperEmulsionHorizon.toArgb()
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, bgPaint)

        // Coordinate grid
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(24, 255, 255, 255)
            strokeWidth = (w * 0.001f).coerceIn(0.8f, 2f)
        }
        for (i in 1..5) {
            val gx = rect.left + w * (i / 6f)
            canvas.drawLine(gx, rect.top, gx, rect.bottom, gridPaint)
        }
        for (j in 1..3) {
            val gy = rect.top + h * (j / 4f)
            canvas.drawLine(rect.left, gy, rect.right, gy, gridPaint)
        }
        val centerMeridianPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(46, 255, 255, 255)
            strokeWidth = (w * 0.0012f).coerceIn(1f, 2.2f)
            pathEffect = DashPathEffect(floatArrayOf(w * 0.01f, w * 0.01f), 0f)
        }
        canvas.drawLine(rect.centerX(), rect.top, rect.centerX(), rect.bottom, centerMeridianPaint)

        // Horizon silhouette + dashed line
        if (horizonCurve.size >= 2) {
            val hPath = Path()
            horizonCurve.forEachIndexed { idx, (u, v) ->
                val px = rect.left + u * w
                val py = rect.top + v * h
                if (idx == 0) hPath.moveTo(px, py) else hPath.lineTo(px, py)
            }
            val groundPath = Path(hPath).apply {
                lineTo(rect.left + w * 1.15f, rect.top + h * 1.2f)
                lineTo(rect.left - w * 0.15f, rect.top + h * 1.2f)
                close()
            }
            canvas.drawPath(groundPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = PaperGroundSilhouette.copy(alpha = 0.85f).toArgb()
            })
            canvas.drawPath(
                hPath,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(130, 148, 163, 184)
                    style = Paint.Style.STROKE
                    strokeWidth = (w * 0.0018f).coerceIn(1f, 3f)
                    pathEffect = DashPathEffect(floatArrayOf(w * 0.01f, w * 0.008f), 0f)
                }
            )
        }

        // Seasonal curves
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        val scale = (w / 600f).coerceIn(0.6f, 2.8f)

        for (curve in curves) {
            val baseColor = if (curve.seasonProgress < 0.5f) {
                lerp(TrailWinterCyan, TrailEquinoxCopper, curve.seasonProgress * 2f)
            } else {
                lerp(TrailEquinoxCopper, TrailSummerGold, (curve.seasonProgress - 0.5f) * 2f)
            }
            glowPaint.strokeWidth = (if (curve.isHighlightEvent) 7.5f else 4.2f) * scale
            corePaint.strokeWidth = (if (curve.isHighlightEvent) 2.6f else 1.5f) * scale
            val glowAlpha = if (curve.isHighlightEvent) 0.34f else 0.15f
            val coreAlpha = if (curve.isHighlightEvent) 0.96f else 0.62f

            val pts = curve.points
            for (i in 0 until pts.size - 1) {
                val p0 = pts[i]
                val p1 = pts[i + 1]
                val trans = (p0.transmission + p1.transmission) * 0.5f
                if (trans <= 0.05f) continue

                val x0 = rect.left + p0.u * w
                val y0 = rect.top + p0.v * h
                val x1 = rect.left + p1.u * w
                val y1 = rect.top + p1.v * h

                glowPaint.color = baseColor.copy(alpha = (glowAlpha * trans).coerceIn(0.02f, 1f)).toArgb()
                corePaint.color = baseColor.copy(alpha = (coreAlpha * trans).coerceIn(0.05f, 1f)).toArgb()
                canvas.drawLine(x0, y0, x1, y1, glowPaint)
                canvas.drawLine(x0, y0, x1, y1, corePaint)
            }
        }
        canvas.restore()
    }

    fun renderPhotoOverlayBitmap(
        context: Context,
        photoOverlay: PhotoOverlayState,
        photoCurves: List<SolarTrailCurve>,
        photoHorizonCurve: List<Pair<Float, Float>>,
        photoPinholeOutline: List<List<Pair<Float, Float>>>,
        maxWidthPx: Int = 1600
    ): Bitmap? {
        val meta = photoOverlay.metadata ?: return null
        val baseBitmap = decodeOrientedPhotoBitmap(context, Uri.parse(meta.uriString), maxWidthPx)
            ?: return null

        val w = baseBitmap.width.toFloat()
        val h = baseBitmap.height.toFloat()
        val canvas = Canvas(baseBitmap)
        val scale = (w / 700f).coerceIn(0.6f, 2.5f)
        val opacity = photoOverlay.trailOpacity.coerceIn(0.15f, 1f)

        // 1. Horizon guide
        if (photoOverlay.showHorizonGuide && photoHorizonCurve.size >= 2) {
            val hPath = Path()
            photoHorizonCurve.forEachIndexed { idx, (u, v) ->
                val px = u * w
                val py = v * h
                if (idx == 0) hPath.moveTo(px, py) else hPath.lineTo(px, py)
            }
            val dashH = DashPathEffect(floatArrayOf(10f * scale, 8f * scale), 0f)
            canvas.drawPath(
                hPath,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb((0.55f * opacity * 255f).toInt(), 0, 0, 0)
                    style = Paint.Style.STROKE
                    strokeWidth = 5f * scale
                    pathEffect = dashH
                }
            )
            canvas.drawPath(
                hPath,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb((0.90f * opacity * 255f).toInt(), 226, 232, 240)
                    style = Paint.Style.STROKE
                    strokeWidth = 2.6f * scale
                    pathEffect = dashH
                }
            )
        }

        // 2. Projected pinhole camera outline
        if (photoOverlay.showPinholeFrame) {
            val dashF = DashPathEffect(floatArrayOf(12f * scale, 8f * scale), 0f)
            val frameShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((0.45f * opacity * 255f).toInt(), 0, 0, 0)
                style = Paint.Style.STROKE
                strokeWidth = 4.8f * scale
                pathEffect = dashF
            }
            val frameCyan = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = CelestialCyan.copy(alpha = 0.90f * opacity).toArgb()
                style = Paint.Style.STROKE
                strokeWidth = 2.4f * scale
                pathEffect = dashF
            }
            for (chain in photoPinholeOutline) {
                if (chain.size < 2) continue
                val fPath = Path()
                chain.forEachIndexed { idx, (u, v) ->
                    if (idx == 0) fPath.moveTo(u * w, v * h) else fPath.lineTo(u * w, v * h)
                }
                canvas.drawPath(fPath, frameShadow)
                canvas.drawPath(fPath, frameCyan)
            }
        }

        // 3. Projected rectilinear solar arcs
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        for (curve in photoCurves) {
            val baseColor = if (curve.seasonProgress < 0.5f) {
                lerp(TrailWinterCyan, TrailEquinoxCopper, curve.seasonProgress * 2f)
            } else {
                lerp(TrailEquinoxCopper, TrailSummerGold, (curve.seasonProgress - 0.5f) * 2f)
            }
            shadowPaint.strokeWidth = (if (curve.isHighlightEvent) 9.5f else 5.8f) * scale
            glowPaint.strokeWidth = (if (curve.isHighlightEvent) 7.5f else 4.2f) * scale
            corePaint.strokeWidth = (if (curve.isHighlightEvent) 3.0f else 1.7f) * scale
            val coreAlpha = (if (curve.isHighlightEvent) 0.98f else 0.78f) * opacity
            val glowAlpha = (if (curve.isHighlightEvent) 0.42f else 0.22f) * opacity

            val pts = curve.points
            for (i in 0 until pts.size - 1) {
                val p0 = pts[i]
                val p1 = pts[i + 1]
                val trans = (p0.transmission + p1.transmission) * 0.5f
                if (trans <= 0.05f) continue

                val x0 = p0.u * w
                val y0 = p0.v * h
                val x1 = p1.u * w
                val y1 = p1.v * h

                shadowPaint.color = Color.argb((0.34f * trans * opacity * 255f).toInt().coerceIn(0, 255), 0, 0, 0)
                glowPaint.color = baseColor.copy(alpha = (glowAlpha * trans).coerceIn(0f, 1f)).toArgb()
                corePaint.color = baseColor.copy(alpha = (coreAlpha * trans).coerceIn(0f, 1f)).toArgb()
                canvas.drawLine(x0, y0, x1, y1, shadowPaint)
                canvas.drawLine(x0, y0, x1, y1, glowPaint)
                canvas.drawLine(x0, y0, x1, y1, corePaint)
            }
        }

        // 4. Center reticle crosshair
        val reticlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(90, 255, 255, 255)
            strokeWidth = 1.6f * scale
        }
        val cx = w * 0.5f
        val cy = h * 0.5f
        val rLen = 10f * scale
        canvas.drawLine(cx - rLen, cy, cx + rLen, cy, reticlePaint)
        canvas.drawLine(cx, cy - rLen, cx, cy + rLen, reticlePaint)

        return baseBitmap
    }

    /**
     * Software 3D celestial vault renderer guaranteeing sharp 3D exports & PDF diagrams
     * even when an active OpenGL surface is off-screen or paused.
     */
    fun renderDome3DBitmap(
        config: CameraConfig,
        metrics: OpticsMetrics,
        domeArcs: List<SolarDomeArc3D>,
        horizonProfile: HorizonObstructionProfile,
        sunRaySample: SunRaySample3D? = null,
        viewMode: Camera3DViewMode = Camera3DViewMode.ORBIT,
        compassDirections: List<String> = listOf("N", "E", "S", "O"),
        widthPx: Int = 1600,
        heightPx: Int = 1060
    ): Bitmap {
        val safeW = widthPx.coerceIn(400, 2400)
        val safeH = heightPx.coerceIn(300, 2000)
        val bitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val w = safeW.toFloat()
        val h = safeH.toFloat()

        // Background celestial sphere sky gradient
        val bgPaint = Paint().apply {
            shader = RadialGradient(
                w * 0.5f, h * 0.42f, max(w, h) * 0.72f,
                intArrayOf(Color.rgb(18, 32, 60), Color.rgb(8, 13, 25), Color.rgb(4, 7, 14)),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        val proj = FloatArray(16)
        val view = FloatArray(16)
        val mvp = FloatArray(16)
        val aspect = (w / h).coerceIn(0.4f, 3f)

        val camAzDeg = config.azimuthDeg.toFloat()
        val camTiltDeg = config.tiltDeg.toFloat()
        when (viewMode) {
            Camera3DViewMode.PINHOLE_PERSPECTIVE -> {
                val pFov = (metrics.verticalFovDeg.toFloat() * 1.18f).coerceIn(48f, 108f)
                GlMatrix.perspectiveM(proj, 0, pFov, aspect, 0.1f, 60f)
                val azRad = Math.toRadians(camAzDeg.toDouble())
                val tiltRad = Math.toRadians(camTiltDeg.toDouble())
                val lx = (cos(tiltRad) * sin(azRad)).toFloat()
                val ly = sin(tiltRad).toFloat()
                val lz = (-cos(tiltRad) * cos(azRad)).toFloat()
                GlMatrix.setLookAtM(view, 0, lx * -0.35f, ly * -0.35f + 0.08f, lz * -0.35f, lx * 10f, ly * 10f, lz * 10f, 0f, 1f, 0f)
            }
            Camera3DViewMode.ZENITH -> {
                GlMatrix.perspectiveM(proj, 0, 48f, aspect, 0.2f, 80f)
                val azRad = Math.toRadians(camAzDeg.toDouble())
                val pRad = Math.toRadians(86.0)
                val dist = 22.0f
                GlMatrix.setLookAtM(
                    view, 0,
                    (dist * cos(pRad) * sin(azRad)).toFloat(),
                    (dist * sin(pRad)).toFloat(),
                    (-dist * cos(pRad) * cos(azRad)).toFloat(),
                    0f, 0f, 0f, 0f, 0f, -1f
                )
            }
            Camera3DViewMode.ORBIT -> {
                GlMatrix.perspectiveM(proj, 0, 46f, aspect, 0.2f, 80f)
                val orbitAz = Math.toRadians((camAzDeg + 180f + 28f).toDouble())
                val pRad = Math.toRadians(26.0)
                val dist = 19.5f
                GlMatrix.setLookAtM(
                    view, 0,
                    (dist * cos(pRad) * sin(orbitAz)).toFloat(),
                    (dist * sin(pRad)).toFloat() + 1.6f,
                    (-dist * cos(pRad) * cos(orbitAz)).toFloat(),
                    0f, 1.6f, 0f, 0f, 1f, 0f
                )
            }
        }
        GlMatrix.multiplyMM(mvp, 0, proj, 0, view, 0)

        fun project(x: Float, y: Float, z: Float): Pair<Float, Float>? {
            val res = FloatArray(4)
            GlMatrix.multiplyMV(res, 0, mvp, 0, floatArrayOf(x, y, z, 1f), 0)
            if (res[3] <= 0.1f) return null
            val ndcX = res[0] / res[3]
            val ndcY = res[1] / res[3]
            return ((ndcX + 1f) * 0.5f * w) to ((1f - ndcY) * 0.5f * h)
        }

        val scale = (w / 700f).coerceIn(0.6f, 2.5f)
        val gridR = 9.96f
        val projR = 9.84f
        val trailR = 9.91f
        val wallR = 9.88f

        // 1. Ground disc polygon
        val groundPath = Path()
        var started = false
        for (i in 0..48) {
            val a = (i.toDouble() / 48) * 2.0 * PI
            val pt = project((10f * sin(a)).toFloat(), -0.02f, (-10f * cos(a)).toFloat())
            if (pt != null) {
                if (!started) {
                    groundPath.moveTo(pt.first, pt.second)
                    started = true
                } else {
                    groundPath.lineTo(pt.first, pt.second)
                }
            }
        }
        groundPath.close()
        canvas.drawPath(groundPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(185, 9, 13, 22) })

        // 2. Celestial grid altitude rings & azimuth ribs
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        for (altDeg in listOf(0, 15, 30, 45, 60, 75)) {
            val isHorizon = altDeg == 0
            linePaint.color = if (isHorizon) Color.argb(170, 142, 166, 200) else Color.argb(55, 90, 116, 165)
            linePaint.strokeWidth = (if (isHorizon) 1.8f else 1.0f) * scale
            val altRad = Math.toRadians(altDeg.toDouble())
            val y = (gridR * sin(altRad)).toFloat()
            val ringR = (gridR * cos(altRad)).toFloat()
            for (s in 0 until 72) {
                val a0 = (s.toDouble() / 72) * 2.0 * PI
                val a1 = ((s + 1).toDouble() / 72) * 2.0 * PI
                val p0 = project((ringR * sin(a0)).toFloat(), y, (-ringR * cos(a0)).toFloat()) ?: continue
                val p1 = project((ringR * sin(a1)).toFloat(), y, (-ringR * cos(a1)).toFloat()) ?: continue
                canvas.drawLine(p0.first, p0.second, p1.first, p1.second, linePaint)
            }
        }

        for (k in 0 until 8) {
            val azRad = Math.toRadians(k * 45.0)
            val isNorth = k == 0
            val isSouth = k == 4
            linePaint.color = when {
                isSouth -> SolarAmber.copy(alpha = 0.55f).toArgb()
                isNorth -> CelestialCyan.copy(alpha = 0.55f).toArgb()
                else -> Color.argb(46, 90, 116, 165)
            }
            linePaint.strokeWidth = (if (isNorth || isSouth) 1.6f else 1.0f) * scale
            val o = project(0f, 0.01f, 0f)
            val end = project((gridR * sin(azRad)).toFloat(), 0.01f, (-gridR * cos(azRad)).toFloat())
            if (o != null && end != null) canvas.drawLine(o.first, o.second, end.first, end.second, linePaint)

            for (s in 0 until 24) {
                val e0 = (s.toDouble() / 24) * (PI / 2.0)
                val e1 = ((s + 1).toDouble() / 24) * (PI / 2.0)
                val p0 = project((gridR * cos(e0) * sin(azRad)).toFloat(), (gridR * sin(e0)).toFloat(), (-gridR * cos(e0) * cos(azRad)).toFloat()) ?: continue
                val p1 = project((gridR * cos(e1) * sin(azRad)).toFloat(), (gridR * sin(e1)).toFloat(), (-gridR * cos(e1) * cos(azRad)).toFloat()) ?: continue
                canvas.drawLine(p0.first, p0.second, p1.first, p1.second, linePaint)
            }
        }

        // 3. Horizon obstruction wall if present
        if (horizonProfile.hasObstructions) {
            val wallFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(95, 72, 87, 112) }
            val wallRidge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(200, 184, 204, 230)
                strokeWidth = 1.8f * scale
            }
            for (s in 0 until 72) {
                val az0 = (s.toDouble() / 72) * 360.0
                val az1 = ((s + 1).toDouble() / 72) * 360.0
                val el0 = SolarAstronomyEngine.horizonElevationAtAzimuth(az0, horizonProfile)
                val el1 = SolarAstronomyEngine.horizonElevationAtAzimuth(az1, horizonProfile)
                if (el0 <= 0.1 && el1 <= 0.1) continue
                val r0 = Math.toRadians(az0)
                val r1 = Math.toRadians(az1)
                val b0 = project((wallR * sin(r0)).toFloat(), 0f, (-wallR * cos(r0)).toFloat()) ?: continue
                val b1 = project((wallR * sin(r1)).toFloat(), 0f, (-wallR * cos(r1)).toFloat()) ?: continue
                val t0 = project((wallR * cos(Math.toRadians(el0)) * sin(r0)).toFloat(), (wallR * sin(Math.toRadians(el0))).toFloat(), (-wallR * cos(Math.toRadians(el0)) * cos(r0)).toFloat()) ?: continue
                val t1 = project((wallR * cos(Math.toRadians(el1)) * sin(r1)).toFloat(), (wallR * sin(Math.toRadians(el1))).toFloat(), (-wallR * cos(Math.toRadians(el1)) * cos(r1)).toFloat()) ?: continue

                val quad = Path().apply {
                    moveTo(b0.first, b0.second)
                    lineTo(b1.first, b1.second)
                    lineTo(t1.first, t1.second)
                    lineTo(t0.first, t0.second)
                    close()
                }
                canvas.drawPath(quad, wallFill)
                canvas.drawLine(t0.first, t0.second, t1.first, t1.second, wallRidge)
            }
        }

        // 4. Projected camera paper patch on sky dome + volumetric FOV frustum
        val uSteps = 16
        val vSteps = 10
        val rayGrid = Array(uSteps + 1) { Array(vSteps + 1) { Triple(0f, 0f, 0f) } }
        for (iu in 0..uSteps) {
            val u = iu.toFloat() / uSteps
            for (iv in 0..vSteps) {
                val v = iv.toFloat() / vSteps
                rayGrid[iu][iv] = SolarAstronomyEngine.inverseProjectPaperRay(u, v, config, metrics)
            }
        }

        val patchFillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (iu in 0 until uSteps) {
            for (iv in 0 until vSteps) {
                val r00 = rayGrid[iu][iv]
                val r10 = rayGrid[iu + 1][iv]
                val r11 = rayGrid[iu + 1][iv + 1]
                val r01 = rayGrid[iu][iv + 1]
                val p00 = project(r00.first * projR, r00.second * projR, r00.third * projR) ?: continue
                val p10 = project(r10.first * projR, r10.second * projR, r10.third * projR) ?: continue
                val p11 = project(r11.first * projR, r11.second * projR, r11.third * projR) ?: continue
                val p01 = project(r01.first * projR, r01.second * projR, r01.third * projR) ?: continue

                val avgY = (r00.second + r10.second + r11.second + r01.second) * 0.25f
                patchFillPaint.color = if (avgY >= 0f) Color.argb(48, 56, 189, 248) else Color.argb(26, 115, 56, 76)
                val qPath = Path().apply {
                    moveTo(p00.first, p00.second)
                    lineTo(p10.first, p10.second)
                    lineTo(p11.first, p11.second)
                    lineTo(p01.first, p01.second)
                    close()
                }
                canvas.drawPath(qPath, patchFillPaint)
            }
        }

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 2.2f * scale }
        for (iu in 0 until uSteps) {
            listOf(rayGrid[iu][0] to rayGrid[iu + 1][0], rayGrid[iu][vSteps] to rayGrid[iu + 1][vSteps]).forEach { (a, b) ->
                val pa = project(a.first * projR, a.second * projR, a.third * projR)
                val pb = project(b.first * projR, b.second * projR, b.third * projR)
                if (pa != null && pb != null) {
                    val above = (a.second + b.second) * 0.5f >= 0f
                    borderPaint.color = if (above) Color.argb(240, 89, 229, 255) else Color.argb(145, 235, 97, 122)
                    canvas.drawLine(pa.first, pa.second, pb.first, pb.second, borderPaint)
                }
            }
        }
        for (iv in 0 until vSteps) {
            listOf(rayGrid[0][iv] to rayGrid[0][iv + 1], rayGrid[uSteps][iv] to rayGrid[uSteps][iv + 1]).forEach { (a, b) ->
                val pa = project(a.first * projR, a.second * projR, a.third * projR)
                val pb = project(b.first * projR, b.second * projR, b.third * projR)
                if (pa != null && pb != null) {
                    val above = (a.second + b.second) * 0.5f >= 0f
                    borderPaint.color = if (above) Color.argb(240, 89, 229, 255) else Color.argb(145, 235, 97, 122)
                    canvas.drawLine(pa.first, pa.second, pb.first, pb.second, borderPaint)
                }
            }
        }

        val originPt = project(0f, 0f, 0f)
        if (originPt != null) {
            val rayEdgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = SolarAmber.copy(alpha = 0.72f).toArgb()
                strokeWidth = 1.6f * scale
            }
            listOf(rayGrid[0][0], rayGrid[uSteps][0], rayGrid[0][vSteps], rayGrid[uSteps][vSteps]).forEach { corner ->
                val pc = project(corner.first * projR, corner.second * projR, corner.third * projR)
                if (pc != null) canvas.drawLine(originPt.first, originPt.second, pc.first, pc.second, rayEdgePaint)
            }
            val centerRay = rayGrid[uSteps / 2][vSteps / 2]
            val pCenter = project(centerRay.first * projR, centerRay.second * projR, centerRay.third * projR)
            if (pCenter != null) {
                canvas.drawLine(
                    originPt.first, originPt.second, pCenter.first, pCenter.second,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb(230, 255, 220, 108)
                        strokeWidth = 2.0f * scale
                    }
                )
                canvas.drawCircle(pCenter.first, pCenter.second, 4.5f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(255, 220, 108)
                })
            }
        }

        // 5. Solar dome arcs
        val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (arc in domeArcs) {
            val p = arc.seasonProgress
            val baseCol = if (p < 0.5f) {
                lerp(TrailWinterCyan, TrailEquinoxCopper, p * 2f)
            } else {
                lerp(TrailEquinoxCopper, TrailSummerGold, (p - 0.5f) * 2f)
            }
            arcPaint.strokeWidth = (if (arc.isHighlightEvent) 3.0f else 1.5f) * scale
            val baseAlpha = if (arc.isHighlightEvent) 0.96f else 0.55f

            val pts = arc.points
            for (i in 0 until pts.size - 1) {
                val a0 = pts[i]
                val a1 = pts[i + 1]
                val trans = (a0.transmission + a1.transmission) * 0.5f
                if (trans <= 0.05f) continue
                val p0 = project(a0.x * trailR, a0.y * trailR, a0.z * trailR) ?: continue
                val p1 = project(a1.x * trailR, a1.y * trailR, a1.z * trailR) ?: continue
                arcPaint.color = baseCol.copy(alpha = (baseAlpha * trans).coerceIn(0.08f, 1f)).toArgb()
                canvas.drawLine(p0.first, p0.second, p1.first, p1.second, arcPaint)
            }
            if (arc.isHighlightEvent && pts.isNotEmpty()) {
                val noon = pts.maxByOrNull { it.y } ?: pts[pts.size / 2]
                val np = project(noon.x * trailR, noon.y * trailR, noon.z * trailR)
                if (np != null) {
                    dotPaint.color = baseCol.toArgb()
                    canvas.drawCircle(np.first, np.second, 4.5f * scale, dotPaint)
                }
            }
        }

        // 6. Camera body + pinhole beacon at origin
        val camAzRad = Math.toRadians(config.azimuthDeg)
        val camTiltRad = Math.toRadians(config.tiltDeg)
        val cosAz = cos(camAzRad).toFloat()
        val sinAz = sin(camAzRad).toFloat()
        val cosT = cos(camTiltRad).toFloat()
        val sinT = sin(camTiltRad).toFloat()
        val fwd = floatArrayOf(cosT * sinAz, sinT, -cosT * cosAz)
        val right = floatArrayOf(cosAz, 0f, sinAz)
        val up = floatArrayOf(-sinT * sinAz, cosT, sinT * cosAz)
        fun camToWorld(lx: Float, ly: Float, lz: Float): Triple<Float, Float, Float> = Triple(
            lx * right[0] + ly * up[0] + lz * fwd[0],
            lx * right[1] + ly * up[1] + lz * fwd[1],
            lx * right[2] + ly * up[2] + lz * fwd[2]
        )

        val scaleMm = 1.35f / max(metrics.focalLengthMm.toFloat(), 55f)
        val camFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(150, 46, 61, 89) }
        val camEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 130, 160, 200)
            style = Paint.Style.STROKE
            strokeWidth = 1.6f * scale
        }
        if (config.geometry == ContainerGeometry.CYLINDER) {
            val radius = (config.diameterOrDepthMm.toFloat() / 2f) * scaleMm
            val halfH = (config.heightMm.toFloat() / 2f) * scaleMm
            val centerZ = -radius
            val segs = 20
            for (s in 0 until segs) {
                val th0 = (s.toDouble() / segs) * 2.0 * PI
                val th1 = ((s + 1).toDouble() / segs) * 2.0 * PI
                val x0 = (radius * sin(th0)).toFloat()
                val z0 = centerZ - (radius * cos(th0)).toFloat()
                val x1 = (radius * sin(th1)).toFloat()
                val z1 = centerZ - (radius * cos(th1)).toFloat()
                val w0b = camToWorld(x0, -halfH, z0)
                val w1b = camToWorld(x1, -halfH, z1)
                val w1t = camToWorld(x1, halfH, z1)
                val w0t = camToWorld(x0, halfH, z0)
                val pb0 = project(w0b.first, w0b.second, w0b.third) ?: continue
                val pb1 = project(w1b.first, w1b.second, w1b.third) ?: continue
                val pt1 = project(w1t.first, w1t.second, w1t.third) ?: continue
                val pt0 = project(w0t.first, w0t.second, w0t.third) ?: continue
                val qp = Path().apply {
                    moveTo(pb0.first, pb0.second)
                    lineTo(pb1.first, pb1.second)
                    lineTo(pt1.first, pt1.second)
                    lineTo(pt0.first, pt0.second)
                    close()
                }
                canvas.drawPath(qp, camFill)
                canvas.drawLine(pt0.first, pt0.second, pt1.first, pt1.second, camEdge)
                canvas.drawLine(pb0.first, pb0.second, pb1.first, pb1.second, camEdge)
            }
        } else {
            val depth = config.diameterOrDepthMm.toFloat() * scaleMm
            val halfW = (config.widthMm.toFloat() / 2f) * scaleMm
            val halfH = (config.heightMm.toFloat() / 2f) * scaleMm
            val corners3d = listOf(
                camToWorld(-halfW, -halfH, 0f), camToWorld(halfW, -halfH, 0f),
                camToWorld(halfW, halfH, 0f), camToWorld(-halfW, halfH, 0f),
                camToWorld(-halfW, -halfH, -depth), camToWorld(halfW, -halfH, -depth),
                camToWorld(halfW, halfH, -depth), camToWorld(-halfW, halfH, -depth)
            )
            val c2 = corners3d.map { project(it.first, it.second, it.third) }
            val edges = listOf(
                0 to 1, 1 to 2, 2 to 3, 3 to 0,
                4 to 5, 5 to 6, 6 to 7, 7 to 4,
                0 to 4, 1 to 5, 2 to 6, 3 to 7
            )
            edges.forEach { (i, j) ->
                val a = c2[i]
                val b = c2[j]
                if (a != null && b != null) canvas.drawLine(a.first, a.second, b.first, b.second, camEdge)
            }
        }

        if (originPt != null) {
            canvas.drawCircle(originPt.first, originPt.second, 5.5f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = SolarAmber.toArgb()
            })
        }

        // 7. Animated 3D Sun Ray if active
        if (sunRaySample != null) {
            val sunP = project(sunRaySample.sunX * trailR, sunRaySample.sunY * trailR, sunRaySample.sunZ * trailR)
            if (sunP != null) {
                canvas.drawCircle(
                    sunP.first, sunP.second, 9f * scale,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (sunRaySample.isAboveHorizon) SolarAmber.toArgb() else Color.rgb(120, 96, 84)
                    }
                )
                if (sunRaySample.isAboveHorizon && originPt != null) {
                    canvas.drawLine(
                        sunP.first, sunP.second, originPt.first, originPt.second,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.argb(235, 255, 214, 72)
                            strokeWidth = 2.8f * scale
                        }
                    )
                }
            }
        }

        // 8. Cardinal N/E/S/O badges
        val safeDirs = if (compassDirections.size == 4) compassDirections else listOf("N", "E", "S", "O")
        val compassCoords = listOf(
            Triple(0f, 0.08f, -11.15f) to Color.rgb(56, 189, 248),
            Triple(11.15f, 0.08f, 0f) to Color.rgb(203, 213, 225),
            Triple(0f, 0.08f, 11.15f) to Color.rgb(245, 166, 35),
            Triple(-11.15f, 0.08f, 0f) to Color.rgb(203, 213, 225)
        )
        val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(220, 12, 18, 32) }
        val badgeStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.6f * scale
        }
        val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 11.5f * scale
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val fm = badgeText.fontMetrics
        val badgeR = 13f * scale
        compassCoords.forEachIndexed { idx, (pos, col) ->
            val p2 = project(pos.first, pos.second, pos.third) ?: return@forEachIndexed
            badgeStroke.color = col
            badgeText.color = col
            canvas.drawCircle(p2.first, p2.second, badgeR, badgeBg)
            canvas.drawCircle(p2.first, p2.second, badgeR, badgeStroke)
            val baseline = p2.second - (fm.ascent + fm.descent) * 0.5f
            canvas.drawText(safeDirs[idx], p2.first, baseline, badgeText)
        }

        return bitmap
    }

    private fun decodeOrientedPhotoBitmap(context: Context, uri: Uri, maxWidthPx: Int): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val src = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                    val rawMax = max(info.size.width, info.size.height).coerceAtLeast(1)
                    if (rawMax > maxWidthPx) {
                        val ratio = maxWidthPx.toFloat() / rawMax.toFloat()
                        decoder.setTargetSize(
                            (info.size.width * ratio).roundToInt().coerceAtLeast(1),
                            (info.size.height * ratio).roundToInt().coerceAtLeast(1)
                        )
                    }
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = true
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                var sampleSize = 1
                val rawMax = max(bounds.outWidth, bounds.outHeight)
                while (rawMax / sampleSize > maxWidthPx * 2) {
                    sampleSize *= 2
                }
                val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, BitmapFactory.Options().apply {
                        inSampleSize = sampleSize
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    })
                } ?: return null

                val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL

                val matrix = Matrix()
                when (orientation) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                    ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                    ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
                    ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
                    ExifInterface.ORIENTATION_TRANSPOSE -> {
                        matrix.postRotate(90f); matrix.postScale(-1f, 1f)
                    }
                    ExifInterface.ORIENTATION_TRANSVERSE -> {
                        matrix.postRotate(270f); matrix.postScale(-1f, 1f)
                    }
                }
                val oriented = if (!matrix.isIdentity) {
                    val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                    if (rotated != decoded) decoded.recycle()
                    rotated
                } else {
                    decoded
                }
                if (oriented.isMutable) oriented else oriented.copy(Bitmap.Config.ARGB_8888, true).also {
                    oriented.recycle()
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fractFloat(v: Float): Float = v - floor(v)
}
