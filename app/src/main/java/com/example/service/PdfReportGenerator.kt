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
import com.example.i18n.AppLanguage
import com.example.i18n.DomainLocalizer
import com.example.i18n.OpticsLocalizer
import com.example.i18n.pdfStringsFor
import com.example.i18n.stringsFor
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.tan

data class PdfBlueprintData(
    val config: CameraConfig,
    val metrics: OpticsMetrics,
    val location: GeoLocation,
    val window: AstronomicalWindow,
    val ephemeris: SolarEphemerisSummary,
    val curves: List<SolarTrailCurve>,
    val coverage: SolarCoverageStats,
    val horizonProfile: HorizonObstructionProfile = HorizonObstructionProfile.CLEAR,
    val language: AppLanguage = AppLanguage.ES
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

        val lang = AppLanguage.resolve(data.language)
        val p = pdfStringsFor(lang)
        val s = stringsFor(lang)
        val dateStr = SimpleDateFormat("dd/MM/yyyy HH:mm", lang.toJavaLocale()).format(Date())
        val camName = DomainLocalizer.containerPresetName(data.config.presetId, data.config.name, lang)

        canvas.drawText(p.headerTitle, 36f, 38f, titlePaint)
        canvas.drawText(
            "${p.headerSubtitlePrefix} · $camName",
            36f,
            58f,
            subtitlePaint
        )
        canvas.drawText(
            "${p.locationPrefix}: ${data.location.label} (${"%.4f".format(data.location.latitude)}°, ${"%.4f".format(data.location.longitude)}°)",
            36f,
            73f,
            subtitlePaint
        )
        canvas.drawText("${p.generatedPrefix}: $dateStr", PAGE_WIDTH - 36f, 38f, monoWhitePaint)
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

        val paperShort = DomainLocalizer.paperShortName(data.config.paperType, lang)
        val paperDisplay = DomainLocalizer.paperDisplayName(data.config.paperType, lang)

        canvas.drawText(p.sec1Title, 48f, 126f, sectionTitlePaint)
        val opticsRows = listOf(
            p.rowGeometry to DomainLocalizer.geometryLabel(data.config.geometry, lang),
            p.rowRealFocal to "${"%.1f".format(data.metrics.focalLengthMm)} mm",
            p.rowOptimalFocal to "${"%.1f".format(data.metrics.optimalFocalLengthMm)} mm",
            p.rowPinhole to "${"%.2f".format(data.config.pinholeDiameterMm)} mm (f/${data.metrics.fStop.roundToInt()})",
            p.rowRayleigh to "${"%.2f".format(data.metrics.rayleighPinholeMm)} mm (f/${data.metrics.optimalFStop.roundToInt()})",
            p.rowTool to data.metrics.needleRecommendation,
            p.rowOptimalCut to "${data.metrics.optimalPaperWidthMm.roundToInt()} × ${data.metrics.optimalPaperHeightMm.roundToInt()} mm",
            p.rowCommercial to data.metrics.nearestStandardPaper,
            p.rowFov to "${data.metrics.horizontalFovDeg.roundToInt()}° H × ${data.metrics.verticalFovDeg.roundToInt()}° V",
            p.rowEdgeLight to "${data.metrics.edgeIlluminationPercent.roundToInt()}% (cos⁴θ) · $paperShort"
        )
        var y = 144f
        for ((k, v) in opticsRows) {
            canvas.drawText(k, 48f, y, labelPaint)
            val maxChars = 24
            val trimmedV = if (v.length > maxChars) v.take(maxChars - 1) + "…" else v
            canvas.drawText(trimmedV, 162f, y, valuePaint)
            y += 17f
        }

        canvas.drawText(p.sec2Title, 317f, 126f, sectionTitlePaint)
        val astroRows = listOf(
            p.rowWindow to DomainLocalizer.windowShortLabel(data.window.type, lang),
            "${p.rowDatesPrefix} (${data.window.year})" to "${DomainLocalizer.formatDayOfYear(data.window.startDayOfYear, lang)} – ${DomainLocalizer.formatDayOfYear(data.window.endDayOfYear, lang)}",
            p.rowDuration to "${data.window.durationDays} ${s.daysUnit}",
            p.rowAzimuth to "${data.config.azimuthDeg.roundToInt()}° (${p.rowRecShort}: ${data.ephemeris.recommendedAzimuthDeg.roundToInt()}°)",
            p.rowTilt to "${data.config.tiltDeg.roundToInt()}° (${p.rowRecShort}: ${data.ephemeris.recommendedTiltDeg.roundToInt()}°)",
            p.rowSummerAlt to "${"%.1f".format(data.ephemeris.summerMaxAltDeg)}° (${"%.1f".format(data.ephemeris.summerDaylightHours)}${p.lightHoursSuffix})",
            p.rowEquinoxAlt to "${"%.1f".format(data.ephemeris.equinoxMaxAltDeg)}°",
            p.rowWinterAlt to "${"%.1f".format(data.ephemeris.winterMaxAltDeg)}° (${"%.1f".format(data.ephemeris.winterDaylightHours)}${p.lightHoursSuffix})",
            p.rowDaylightSun to OpticsLocalizer.formatDuration(data.metrics.sunny16ReciprocitySeconds, lang),
            p.rowDaylightOvercast to OpticsLocalizer.formatDuration(data.metrics.overcastReciprocitySeconds, lang)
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
        canvas.drawText(p.sec3Title, 36f, 342f, sectionTitlePaint)
        val simRect = RectF(36f, 352f, 559f, 590f)
        drawSolarSimulationPlot(canvas, simRect, data)

        // Framing note under simulation
        val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(55, 65, 85)
            textSize = 9.5f
            typeface = Typeface.SANS_SERIF
        }
        canvas.drawText(
            "${p.framingPrefix} (${data.coverage.percentInsideFrame}%): ${data.coverage.framingMessage}",
            36f,
            606f,
            notePaint
        )

        // --- SECTION 4: CUTTING GUIDE & 1:1 50mm SCALE BAR ---
        val guideRect = RectF(36f, 622f, 559f, 796f)
        canvas.drawRoundRect(guideRect, 8f, 8f, cardFillPaint)
        canvas.drawRoundRect(guideRect, 8f, 8f, cardStrokePaint)

        canvas.drawText(p.sec4Title, 48f, 642f, sectionTitlePaint)

        val cutW = data.metrics.optimalPaperWidthMm.roundToInt()
        val cutH = data.metrics.optimalPaperHeightMm.roundToInt()
        canvas.drawText(
            p.guideCutBullet(paperDisplay, cutW, cutH, "%.1f".format(cutW / 10.0), "%.1f".format(cutH / 10.0)),
            48f,
            662f,
            notePaint
        )
        val mountTip = if (data.config.geometry == ContainerGeometry.CYLINDER) {
            p.guideMountCylBullet(data.config.paperArcDegrees.roundToInt(), data.config.diameterOrDepthMm.roundToInt())
        } else {
            p.guideMountBoxBullet(data.metrics.focalLengthMm.roundToInt(), data.metrics.optimalFocalLengthMm.roundToInt())
        }
        canvas.drawText(mountTip, 48f, 678f, notePaint)
        canvas.drawText(
            p.guideDrillBullet("%.2f".format(data.metrics.rayleighPinholeMm), data.metrics.needleRecommendation),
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
                canvas.drawText("$mm", x, rulerTop + 23f, tickLabelPaint)
            }
        }
        canvas.drawText(
            p.ruler1Label,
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
            p.footerText,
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
        val p = pdfStringsFor(data.language)
        canvas.drawText(
            "${p.plotPaperPrefix} ${data.metrics.optimalPaperWidthMm.roundToInt()}×${data.metrics.optimalPaperHeightMm.roundToInt()} mm · ${p.plotAzShort} ${data.config.azimuthDeg.roundToInt()}° · ${p.plotTiltShort} ${data.config.tiltDeg.roundToInt()}° · ${p.plotFovShort} ${data.metrics.horizontalFovDeg.roundToInt()}°×${data.metrics.verticalFovDeg.roundToInt()}°",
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
        val lang = AppLanguage.resolve(data.language)
        val p = pdfStringsFor(lang)
        val camName = DomainLocalizer.containerPresetName(data.config.presetId, data.config.name, lang)
        val paperShort = DomainLocalizer.paperShortName(data.config.paperType, lang)

        canvas.drawText(p.page2Title, 36f, 30f, titlePaint)
        canvas.drawText(
            "${p.page2SubtitlePrefix} · $camName · $paperShort",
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
            p.scaleTrueLabel(paperWmm.roundToInt(), paperHmm.roundToInt())
        } else {
            p.scaleReducedLabel((scaleFactor * 100).roundToInt(), paperWmm.roundToInt(), paperHmm.roundToInt())
        }
        canvas.drawText("${p.page2SecATitlePrefix} · $scaleLabel", 36f, 92f, sectionPaint)
        canvas.drawText(
            p.page2CutNote("%.2f".format(data.metrics.rayleighPinholeMm)),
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
        val tiltSignLabel = if (data.config.tiltDeg >= 0) "+${data.config.tiltDeg.roundToInt()}° (${p.towardSkyNote})" else "${data.config.tiltDeg.roundToInt()}°"
        canvas.drawText("${p.page2SecBTitlePrefix} $tiltSignLabel", 36f, wedgeSectionTop + 4f, sectionPaint)
        canvas.drawText(
            p.page2WedgeNote,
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
        canvas.drawText(p.tabLabel, wedgeRight + 4f, (wedgeTopY + wedgeBottom) / 2f, notePaint)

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
            p.baseHeightLabel(baseMm.roundToInt(), heightMm.roundToInt()),
            wedgeLeft,
            wedgeBottom + 16f,
            monoBoldPaint
        )
        val midHypX = (wedgeLeft + wedgeRight) / 2f - 28f
        val midHypY = (wedgeBottom + wedgeTopY) / 2f - 8f
        canvas.drawText(p.restCameraHere, midHypX, midHypY, notePaint)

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
                canvas.drawText("$mm", x, rulerTop + 20f, tickPaint)
            }
        }
        canvas.drawText(p.ruler2Label, rulerLeft, rulerTop + 34f, notePaint)
    }
}
