package com.example.service

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.domain.AstronomicalWindow
import com.example.domain.CameraConfig
import com.example.domain.ContainerGeometry
import com.example.domain.GeoLocation
import com.example.domain.HorizonObstructionProfile
import com.example.domain.OpticsMetrics
import com.example.domain.PinholeOpticsEngine
import com.example.domain.SolarAstronomyEngine
import com.example.domain.SolarCoverageStats
import com.example.domain.SolarEphemerisSummary
import com.example.domain.SolarTrailCurve
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

data class PdfBlueprintData(
    val config: CameraConfig,
    val metrics: OpticsMetrics,
    val location: GeoLocation,
    val window: AstronomicalWindow,
    val ephemeris: SolarEphemerisSummary,
    val curves: List<SolarTrailCurve>,
    val coverage: SolarCoverageStats,
    val horizonProfile: HorizonObstructionProfile = HorizonObstructionProfile.CLEAR
)

object PdfReportGenerator {

    // Standard A4 size in PostScript points (72 dpi): 595 x 842 pt (1 mm = 2.83465 pt)
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val PT_PER_MM = 2.8346457f

    fun writePdfToUri(context: Context, uri: Uri, data: PdfBlueprintData): Boolean {
        return try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                renderPdf(out, data)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun generateShareablePdfFile(context: Context, data: PdfBlueprintData): File? {
        return try {
            val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            val safeName = data.config.name
                .replace(Regex("[^A-Za-z0-9]+"), "_")
                .trim('_')
                .take(24)
            val file = File(dir, "EstenopoSolar_${safeName}_$timestamp.pdf")
            FileOutputStream(file).use { out ->
                renderPdf(out, data)
            }
            file
        } catch (_: Exception) {
            null
        }
    }

    private fun renderPdf(outputStream: OutputStream, data: PdfBlueprintData) {
        val document = PdfDocument()

        val page1Info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page1 = document.startPage(page1Info)
        drawBlueprintPage(page1.canvas, data)
        document.finishPage(page1)

        val page2Info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 2).create()
        val page2 = document.startPage(page2Info)
        drawCuttingTemplateAndWedgePage(page2.canvas, data)
        document.finishPage(page2)

        document.writeTo(outputStream)
        document.close()
    }

    private fun drawBlueprintPage(canvas: Canvas, data: PdfBlueprintData) {
        val bgPaint = Paint().apply { color = Color.WHITE }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgPaint)

        // Top dark header band
        val headerPaint = Paint().apply { color = Color.rgb(15, 22, 36) }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 88f, headerPaint)

        val accentBarPaint = Paint().apply { color = Color.rgb(245, 166, 35) }
        canvas.drawRect(0f, 84f, PAGE_WIDTH.toFloat(), 88f, accentBarPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(210, 220, 235)
            textSize = 10.5f
            typeface = Typeface.SANS_SERIF
        }
        val monoWhitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 202, 98)
            textSize = 10f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.RIGHT
        }

        val dateStr = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())
        canvas.drawText("ESTENOPO SOLAR · FICHA TÉCNICA", 36f, 38f, titlePaint)
        canvas.drawText(
            "Planificación de Cámara Estenopeica y Solarigrafía · ${data.config.name}",
            36f,
            58f,
            subtitlePaint
        )
        canvas.drawText(
            "Ubicación: ${data.location.label} (${"%.4f".format(data.location.latitude)}°, ${"%.4f".format(data.location.longitude)}°)",
            36f,
            73f,
            subtitlePaint
        )
        canvas.drawText("Generado: $dateStr", PAGE_WIDTH - 36f, 38f, monoWhitePaint)
        canvas.drawText(data.ephemeris.hemisphereLabel, PAGE_WIDTH - 36f, 54f, monoWhitePaint)

        // Section Paints
        val sectionTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 22, 36)
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(85, 95, 115)
            textSize = 9.5f
            typeface = Typeface.SANS_SERIF
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(20, 26, 38)
            textSize = 10f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val cardFillPaint = Paint().apply { color = Color.rgb(247, 248, 251) }
        val cardStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(215, 222, 234)
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }

        // --- SECTION 1: TWO-COLUMN TECHNICAL CARDS ---
        val col1Rect = RectF(36f, 106f, 290f, 316f)
        val col2Rect = RectF(305f, 106f, 559f, 316f)
        canvas.drawRoundRect(col1Rect, 8f, 8f, cardFillPaint)
        canvas.drawRoundRect(col1Rect, 8f, 8f, cardStrokePaint)
        canvas.drawRoundRect(col2Rect, 8f, 8f, cardFillPaint)
        canvas.drawRoundRect(col2Rect, 8f, 8f, cardStrokePaint)

        canvas.drawText("1. PARÁMETROS ÓPTICOS Y PAPEL", 48f, 126f, sectionTitlePaint)
        val opticsRows = listOf(
            "Geometría" to data.config.geometry.label,
            "Distancia focal real" to "${"%.1f".format(data.metrics.focalLengthMm)} mm",
            "Focal óptima sugerida" to "${"%.1f".format(data.metrics.optimalFocalLengthMm)} mm",
            "Estenopo configurado" to "${"%.2f".format(data.config.pinholeDiameterMm)} mm (f/${data.metrics.fStop.roundToInt()})",
            "Óptimo Rayleigh" to "${"%.2f".format(data.metrics.rayleighPinholeMm)} mm (f/${data.metrics.optimalFStop.roundToInt()})",
            "Herramienta sugerida" to data.metrics.needleRecommendation,
            "Papel óptimo (corte)" to "${data.metrics.optimalPaperWidthMm.roundToInt()} × ${data.metrics.optimalPaperHeightMm.roundToInt()} mm",
            "Formato comercial" to data.metrics.nearestStandardPaper,
            "Campo de visión (FOV)" to "${data.metrics.horizontalFovDeg.roundToInt()}° H × ${data.metrics.verticalFovDeg.roundToInt()}° V",
            "Iluminación bordes" to "${data.metrics.edgeIlluminationPercent.roundToInt()}% (cos⁴θ) · ${data.config.paperType.shortName}"
        )
        var y = 144f
        for ((k, v) in opticsRows) {
            canvas.drawText(k, 48f, y, labelPaint)
            val maxChars = 24
            val trimmedV = if (v.length > maxChars) v.take(maxChars - 1) + "…" else v
            canvas.drawText(trimmedV, 162f, y, valuePaint)
            y += 17f
        }

        canvas.drawText("2. ASTRONOMÍA Y EXPOSICIÓN", 317f, 126f, sectionTitlePaint)
        val astroRows = listOf(
            "Ventana elegida" to data.window.type.shortLabel,
            "Fechas (${data.window.year})" to "${SolarAstronomyEngine.formatDayOfYear(data.window.startDayOfYear)} – ${SolarAstronomyEngine.formatDayOfYear(data.window.endDayOfYear)}",
            "Duración total" to "${data.window.durationDays} días",
            "Acimut configurado" to "${data.config.azimuthDeg.roundToInt()}° (Rec: ${data.ephemeris.recommendedAzimuthDeg.roundToInt()}°)",
            "Inclinación vertical" to "${data.config.tiltDeg.roundToInt()}° (Rec: ${data.ephemeris.recommendedTiltDeg.roundToInt()}°)",
            "Alt. Solst. Verano" to "${"%.1f".format(data.ephemeris.summerMaxAltDeg)}° (${"%.1f".format(data.ephemeris.summerDaylightHours)}h luz)",
            "Alt. Equinoccios" to "${"%.1f".format(data.ephemeris.equinoxMaxAltDeg)}°",
            "Alt. Solst. Invierno" to "${"%.1f".format(data.ephemeris.winterMaxAltDeg)}° (${"%.1f".format(data.ephemeris.winterDaylightHours)}h luz)",
            "Diurna Sol (Recip.)" to PinholeOpticsEngine.formatDurationSpanish(data.metrics.sunny16ReciprocitySeconds),
            "Diurna Nublado" to PinholeOpticsEngine.formatDurationSpanish(data.metrics.overcastReciprocitySeconds)
        )
        y = 144f
        for ((k, v) in astroRows) {
            canvas.drawText(k, 317f, y, labelPaint)
            val maxChars = 23
            val trimmedV = if (v.length > maxChars) v.take(maxChars - 1) + "…" else v
            canvas.drawText(trimmedV, 430f, y, valuePaint)
            y += 17f
        }

        // --- SECTION 3: SIMULATED SUN-TRAIL PREVIEW ON PAPER ---
        canvas.drawText("3. SIMULACIÓN DE TRAZAS SOLARES SOBRE EL PAPEL", 36f, 342f, sectionTitlePaint)
        val simRect = RectF(36f, 352f, 559f, 590f)
        drawSolarSimulationPlot(canvas, simRect, data)

        // Framing note under simulation
        val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(55, 65, 85)
            textSize = 9.5f
            typeface = Typeface.SANS_SERIF
        }
        canvas.drawText(
            "Encuadre estimado (${data.coverage.percentInsideFrame}%): ${data.coverage.framingMessage}",
            36f,
            606f,
            notePaint
        )

        // --- SECTION 4: CUTTING GUIDE & 1:1 50mm SCALE BAR ---
        val guideRect = RectF(36f, 622f, 559f, 796f)
        canvas.drawRoundRect(guideRect, 8f, 8f, cardFillPaint)
        canvas.drawRoundRect(guideRect, 8f, 8f, cardStrokePaint)

        canvas.drawText("4. GUÍA DE CORTE DE PAPEL Y ESCALA DE VERIFICACIÓN 1:1", 48f, 642f, sectionTitlePaint)

        val cutW = data.metrics.optimalPaperWidthMm.roundToInt()
        val cutH = data.metrics.optimalPaperHeightMm.roundToInt()
        canvas.drawText(
            "• Cortar papel fotográfico (${data.config.paperType.displayName}) a exactamente $cutW mm × $cutH mm (${"%.1f".format(cutW / 10.0)} × ${"%.1f".format(cutH / 10.0)} cm).",
            48f,
            662f,
            notePaint
        )
        val mountTip = if (data.config.geometry == ContainerGeometry.CYLINDER) {
            "• Envolvente cilíndrico de ${data.config.paperArcDegrees.roundToInt()}° dentro de diámetro ${data.config.diameterOrDepthMm.roundToInt()} mm (dejar espacio libre alrededor del estenopo)."
        } else {
            "• Montar plano en el fondo de la caja a ${data.metrics.focalLengthMm.roundToInt()} mm del estenopo (óptimo gran angular: ${data.metrics.optimalFocalLengthMm.roundToInt()} mm)."
        }
        canvas.drawText(mountTip, 48f, 678f, notePaint)
        canvas.drawText(
            "• Perforar lámina de latón/aluminio a ${"%.2f".format(data.metrics.rayleighPinholeMm)} mm (${data.metrics.needleRecommendation}), lijar rebabas y ennegrecer interior.",
            48f,
            694f,
            notePaint
        )

        // Draw exact 50 mm (5 cm) verification ruler at 1:1 PostScript points (50 * 2.83465 = 141.73 pt)
        val rulerLeft = 48f
        val rulerTop = 720f
        val rulerWidthPt = 50f * PT_PER_MM
        val rulerHeight = 26f
        val rulerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 22, 36)
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }
        canvas.drawRect(rulerLeft, rulerTop, rulerLeft + rulerWidthPt, rulerTop + rulerHeight, rulerPaint)

        val tickLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 22, 36)
            textSize = 8f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
        for (mm in 0..50) {
            val x = rulerLeft + mm * PT_PER_MM
            val tickH = when {
                mm % 10 == 0 -> 14f
                mm % 5 == 0 -> 10f
                else -> 6f
            }
            canvas.drawLine(x, rulerTop, x, rulerTop + tickH, rulerPaint)
            if (mm % 10 == 0) {
                canvas.drawText("${mm}", x, rulerTop + 23f, tickLabelPaint)
            }
        }
        canvas.drawText(
            "Regla de verificación 1:1 (50 mm = 5 cm) · Imprimir al 100% sin escalar",
            rulerLeft,
            rulerTop + 42f,
            labelPaint
        )

        // Proportional paper aspect schematic on the right side of Section 4
        val boxMaxW = 180f
        val boxMaxH = 66f
        val aspect = (data.metrics.optimalPaperWidthMm / data.metrics.optimalPaperHeightMm).toFloat().coerceIn(0.4f, 3.0f)
        val drawW = if (aspect > boxMaxW / boxMaxH) boxMaxW else boxMaxH * aspect
        val drawH = drawW / aspect
        val pLeft = 360f + (boxMaxW - drawW) / 2f
        val pTop = 712f + (boxMaxH - drawH) / 2f
        val paperSchematicPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 244, 220)
            style = Paint.Style.FILL
        }
        val paperDashedStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(184, 107, 0)
            style = Paint.Style.STROKE
            strokeWidth = 1.3f
            pathEffect = DashPathEffect(floatArrayOf(5f, 3f), 0f)
        }
        canvas.drawRect(pLeft, pTop, pLeft + drawW, pTop + drawH, paperSchematicPaint)
        canvas.drawRect(pLeft, pTop, pLeft + drawW, pTop + drawH, paperDashedStroke)
        val dimTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(120, 70, 0)
            textSize = 8.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            "$cutW × $cutH mm",
            pLeft + drawW / 2f,
            pTop + drawH / 2f + 3f,
            dimTextPaint
        )

        // Footer
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(120, 130, 148)
            textSize = 8.5f
            typeface = Typeface.SANS_SERIF
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            "Estenopo Solar · Calculadora Astronómica y Simulador de Cámaras Estenopeicas",
            PAGE_WIDTH / 2f,
            822f,
            footerPaint
        )
    }

    private fun drawSolarSimulationPlot(canvas: Canvas, rect: RectF, data: PdfBlueprintData) {
        canvas.save()
        canvas.clipRect(rect)

        // Deep night-sky emulsion background
        val skyPaint = Paint().apply { color = Color.rgb(12, 18, 32) }
        canvas.drawRect(rect, skyPaint)

        // Subtle coordinate grid
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(45, 160, 185, 225)
            strokeWidth = 0.7f
        }
        for (i in 1..5) {
            val gx = rect.left + rect.width() * (i / 6f)
            canvas.drawLine(gx, rect.top, gx, rect.bottom, gridPaint)
        }
        for (j in 1..3) {
            val gy = rect.top + rect.height() * (j / 4f)
            canvas.drawLine(rect.left, gy, rect.right, gy, gridPaint)
        }

        // Horizon curve (including any user skyline obstructions)
        val horizonPts = SolarAstronomyEngine.computeHorizonCurve(data.config, data.metrics, data.horizonProfile)
        if (horizonPts.size >= 2) {
            val horizonPath = Path()
            horizonPts.forEachIndexed { idx, (u, v) ->
                val px = rect.left + u * rect.width()
                val py = rect.top + v * rect.height()
                if (idx == 0) horizonPath.moveTo(px, py) else horizonPath.lineTo(px, py)
            }
            val groundPath = Path(horizonPath).apply {
                lineTo(rect.right + 10f, rect.bottom + 10f)
                lineTo(rect.left - 10f, rect.bottom + 10f)
                close()
            }
            canvas.drawPath(groundPath, Paint().apply { color = Color.rgb(7, 10, 16) })
            val horizonStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(140, 148, 163, 184)
                style = Paint.Style.STROKE
                strokeWidth = 1f
                pathEffect = DashPathEffect(floatArrayOf(6f, 4f), 0f)
            }
            canvas.drawPath(horizonPath, horizonStroke)
        }

        // Solar trail arcs (respecting cloud cover breaks and fading)
        val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        for (curve in data.curves) {
            val p = curve.seasonProgress
            val r = (56 + (255 - 56) * p).toInt().coerceIn(0, 255)
            val g = (189 + (193 - 189) * p).toInt().coerceIn(0, 255)
            val b = (248 + (69 - 248) * p).toInt().coerceIn(0, 255)
            val baseAlpha = if (curve.isHighlightEvent) 245 else 160
            trailPaint.strokeWidth = if (curve.isHighlightEvent) 2.2f else 1.25f

            for (i in 0 until curve.points.size - 1) {
                val p0 = curve.points[i]
                val p1 = curve.points[i + 1]
                val trans = ((p0.transmission + p1.transmission) * 0.5f)
                if (trans <= 0.05f) continue
                trailPaint.color = Color.argb((baseAlpha * trans).toInt().coerceIn(18, 255), r, g, b)
                canvas.drawLine(
                    rect.left + p0.u * rect.width(),
                    rect.top + p0.v * rect.height(),
                    rect.left + p1.u * rect.width(),
                    rect.top + p1.v * rect.height(),
                    trailPaint
                )
            }
        }

        // Paper border & caption overlay
        val labelBg = Paint().apply { color = Color.argb(175, 10, 13, 20) }
        canvas.drawRect(rect.left, rect.top, rect.right, rect.top + 20f, labelBg)
        val overlayText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(245, 236, 220)
            textSize = 8.5f
            typeface = Typeface.MONOSPACE
        }
        canvas.drawText(
            "Papel ${data.metrics.optimalPaperWidthMm.roundToInt()}×${data.metrics.optimalPaperHeightMm.roundToInt()} mm · Az ${data.config.azimuthDeg.roundToInt()}° · Incl ${data.config.tiltDeg.roundToInt()}° · FOV ${data.metrics.horizontalFovDeg.roundToInt()}°×${data.metrics.verticalFovDeg.roundToInt()}°",
            rect.left + 8f,
            rect.top + 13f,
            overlayText
        )

        canvas.restore()

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(45, 59, 85)
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }
        canvas.drawRect(rect, borderPaint)
    }

    /**
     * Page 2: True 1:1 printable darkroom paper cutting template + foldable cardboard tilt wedge
     * matching the exact configured tilt angle.
     */
    private fun drawCuttingTemplateAndWedgePage(canvas: Canvas, data: PdfBlueprintData) {
        val bgPaint = Paint().apply { color = Color.WHITE }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgPaint)

        // Header bar
        val headerPaint = Paint().apply { color = Color.rgb(15, 22, 36) }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 66f, headerPaint)
        canvas.drawRect(0f, 62f, PAGE_WIDTH.toFloat(), 66f, Paint().apply { color = Color.rgb(56, 189, 248) })

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(205, 218, 238)
            textSize = 9.5f
            typeface = Typeface.SANS_SERIF
        }
        canvas.drawText("PLANTILLA DE CORTE 1:1 Y CUÑA DE INCLINACIÓN", 36f, 30f, titlePaint)
        canvas.drawText(
            "Imprimir al 100% (Sin ajustar a página) · ${data.config.name} · ${data.config.paperType.shortName}",
            36f,
            49f,
            subtitlePaint
        )

        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 22, 36)
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(70, 82, 102)
            textSize = 9f
            typeface = Typeface.SANS_SERIF
        }
        val monoBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 22, 36)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        // --- SECTION A: 1:1 PAPER CUTTING TEMPLATE ---
        val paperWmm = data.metrics.optimalPaperWidthMm.toFloat()
        val paperHmm = data.metrics.optimalPaperHeightMm.toFloat()
        val maxPrintWmm = 185f // leaves comfortable margins on 210mm A4
        val maxPrintHmm = 135f
        val fitsTrueScale = paperWmm <= maxPrintWmm && paperHmm <= maxPrintHmm
        val scaleFactor = if (fitsTrueScale) 1.0f else minOf(maxPrintWmm / paperWmm, maxPrintHmm / paperHmm)

        val scaleLabel = if (fitsTrueScale) {
            "ESCALA REAL 1:1 (${paperWmm.roundToInt()} × ${paperHmm.roundToInt()} mm)"
        } else {
            "ESCALA ${(scaleFactor * 100).roundToInt()}% (Tamaño real ${paperWmm.roundToInt()} × ${paperHmm.roundToInt()} mm excede A4)"
        }
        canvas.drawText("A. PLANTILLA DE PAPEL FOTOGRÁFICO · $scaleLabel", 36f, 92f, sectionPaint)
        canvas.drawText(
            "Recorta por la línea discontinua. La cruz central marca el eje opuesto al estenopo (Ø óptimo ${"%.2f".format(data.metrics.rayleighPinholeMm)} mm).",
            36f,
            106f,
            notePaint
        )

        val drawWPt = paperWmm * scaleFactor * PT_PER_MM
        val drawHPt = paperHmm * scaleFactor * PT_PER_MM
        val tplLeft = (PAGE_WIDTH - drawWPt) / 2f
        val tplTop = 122f + (maxPrintHmm * PT_PER_MM - drawHPt).coerceAtLeast(0f) / 2f
        val tplRect = RectF(tplLeft, tplTop, tplLeft + drawWPt, tplTop + drawHPt)

        val paperBg = Paint().apply { color = Color.rgb(253, 249, 240) }
        val cutStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(180, 90, 0)
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
            pathEffect = DashPathEffect(floatArrayOf(7f, 4f), 0f)
        }
        val cropPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(20, 26, 38)
            strokeWidth = 0.9f
        }
        canvas.drawRect(tplRect, paperBg)
        canvas.drawRect(tplRect, cutStroke)

        // Corner crop marks
        val cropLen = 10f
        listOf(
            tplRect.left to tplRect.top,
            tplRect.right to tplRect.top,
            tplRect.left to tplRect.bottom,
            tplRect.right to tplRect.bottom
        ).forEach { (cx, cy) ->
            canvas.drawLine(cx - cropLen, cy, cx + cropLen, cy, cropPaint)
            canvas.drawLine(cx, cy - cropLen, cx, cy + cropLen, cropPaint)
        }

        // Optical center crosshair inside paper template
        val centerX = tplRect.centerX()
        val centerY = tplRect.centerY()
        canvas.drawLine(centerX - 16f, centerY, centerX + 16f, centerY, cropPaint)
        canvas.drawLine(centerX, centerY - 16f, centerX, centerY + 16f, cropPaint)
        canvas.drawCircle(centerX, centerY, 5f, cropPaint.apply { style = Paint.Style.STROKE })

        val centeredMono = Paint(monoBoldPaint).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText(
            "${paperWmm.roundToInt()} mm × ${paperHmm.roundToInt()} mm",
            centerX,
            tplRect.bottom - 10f,
            centeredMono
        )

        // --- SECTION B: FOLDABLE 1:1 TILT WEDGE TEMPLATE ---
        val wedgeSectionTop = 530f
        canvas.drawLine(36f, wedgeSectionTop - 14f, PAGE_WIDTH - 36f, wedgeSectionTop - 14f, Paint().apply {
            color = Color.rgb(215, 222, 234)
            strokeWidth = 1f
        })
        val absTilt = abs(data.config.tiltDeg).coerceIn(5.0, 55.0)
        val tiltSignLabel = if (data.config.tiltDeg >= 0) "+${data.config.tiltDeg.roundToInt()}° (hacia el cielo)" else "${data.config.tiltDeg.roundToInt()}°"
        canvas.drawText("B. CUÑA PLEGABLE DE INCLINACIÓN 1:1 · ÁNGULO $tiltSignLabel", 36f, wedgeSectionTop + 4f, sectionPaint)
        canvas.drawText(
            "Transfiere este triángulo a cartón rígido o aluminio, recorta y apóyalo bajo la lata/caja para fijar la inclinación exacta.",
            36f,
            wedgeSectionTop + 18f,
            notePaint
        )

        val baseMm = 110f
        val heightMm = (baseMm * tan(Math.toRadians(absTilt))).toFloat().coerceIn(8f, 75f)
        val basePt = baseMm * PT_PER_MM
        val heightPt = heightMm * PT_PER_MM
        val wedgeLeft = 64f
        val wedgeBottom = wedgeSectionTop + 218f
        val wedgeRight = wedgeLeft + basePt
        val wedgeTopY = wedgeBottom - heightPt

        val wedgePath = Path().apply {
            moveTo(wedgeLeft, wedgeBottom)
            lineTo(wedgeRight, wedgeBottom)
            lineTo(wedgeRight, wedgeTopY)
            close()
        }
        canvas.drawPath(wedgePath, Paint().apply { color = Color.rgb(235, 246, 255) })
        canvas.drawPath(wedgePath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 22, 36)
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
        })

        // Foldable support tab at the right vertical edge
        val tabWidthPt = 16f * PT_PER_MM
        val tabRect = RectF(wedgeRight, wedgeTopY, wedgeRight + tabWidthPt, wedgeBottom)
        canvas.drawRect(tabRect, Paint().apply { color = Color.rgb(245, 247, 250) })
        canvas.drawRect(tabRect, cutStroke)
        canvas.drawText("PESTAÑA", wedgeRight + 4f, (wedgeTopY + wedgeBottom) / 2f, notePaint)

        // Angle arc at left vertex
        val arcR = 38f
        val arcRect = RectF(wedgeLeft - arcR, wedgeBottom - arcR, wedgeLeft + arcR, wedgeBottom + arcR)
        canvas.drawArc(arcRect, -absTilt.toFloat(), absTilt.toFloat(), false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(217, 119, 6)
            style = Paint.Style.STROKE
            strokeWidth = 2f
        })
        canvas.drawText(
            "${absTilt.roundToInt()}°",
            wedgeLeft + arcR + 8f,
            wedgeBottom - 8f,
            monoBoldPaint
        )
        canvas.drawText(
            "Base: ${baseMm.roundToInt()} mm · Alzada: ${heightMm.roundToInt()} mm",
            wedgeLeft,
            wedgeBottom + 16f,
            monoBoldPaint
        )
        val midHypX = (wedgeLeft + wedgeRight) / 2f - 28f
        val midHypY = (wedgeBottom + wedgeTopY) / 2f - 8f
        canvas.drawText("APOYAR CÁMARA AQUÍ", midHypX, midHypY, notePaint)

        // --- SECTION C: 100 mm VERIFICATION RULER ---
        val rulerLeft = 36f
        val rulerTop = 776f
        val rulerWidthPt = 100f * PT_PER_MM
        val rulerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 22, 36)
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        canvas.drawRect(rulerLeft, rulerTop, rulerLeft + rulerWidthPt, rulerTop + 22f, rulerPaint)
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 22, 36)
            textSize = 7.5f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
        for (mm in 0..100 step 2) {
            val x = rulerLeft + mm * PT_PER_MM
            val tickH = when {
                mm % 10 == 0 -> 12f
                mm % 5 == 0 -> 8f
                else -> 5f
            }
            canvas.drawLine(x, rulerTop, x, rulerTop + tickH, rulerPaint)
            if (mm % 20 == 0) {
                canvas.drawText("${mm}", x, rulerTop + 20f, tickPaint)
            }
        }
        canvas.drawText("Control de escala 1:1 (100 mm = 10 cm)", rulerLeft, rulerTop + 34f, notePaint)
    }
}
