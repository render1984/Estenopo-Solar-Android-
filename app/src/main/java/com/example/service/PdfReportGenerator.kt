package com.example.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.domain.AstronomicalWindow
import com.example.domain.CameraConfig
import com.example.domain.ContainerGeometry
import com.example.domain.GeoLocation
import com.example.domain.HorizonObstructionProfile
import com.example.domain.OpticsMetrics
import com.example.domain.PhotoOverlayState
import com.example.domain.SolarAstronomyEngine
import com.example.domain.SolarCoverageStats
import com.example.domain.SolarDomeArc3D
import com.example.domain.SolarEphemerisSummary
import com.example.domain.SolarTrailCurve
import com.example.domain.SunRaySample3D
import com.example.i18n.AppLanguage
import com.example.i18n.DomainLocalizer
import com.example.i18n.OpticsLocalizer
import com.example.i18n.PdfStrings
import com.example.i18n.pdfStringsFor
import com.example.i18n.stringsFor
import com.example.ui.components.Camera3DViewMode
import com.example.ui.components.ViewerDisplayMode
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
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
    val language: AppLanguage = AppLanguage.ES,
    val includePaper: Boolean = false,
    val paperNegativeView: Boolean = false,
    val include3D: Boolean = false,
    val includePhoto: Boolean = false,
    val includeTrails: Boolean = true,
    val photoOverlay: PhotoOverlayState = PhotoOverlayState(),
    val photoCurves: List<SolarTrailCurve> = emptyList(),
    val photoHorizonCurve: List<Pair<Float, Float>> = emptyList(),
    val photoPinholeOutline: List<List<Pair<Float, Float>>> = emptyList(),
    val domeArcs3D: List<SolarDomeArc3D> = emptyList(),
    val viewMode3D: Camera3DViewMode = Camera3DViewMode.ORBIT,
    val sunRaySample: SunRaySample3D? = null,
    val captured3DBitmap: Bitmap? = null
)

data class PdfPagePlan(
    val totalPages: Int,
    val visualizationPages: List<List<ViewerDisplayMode>>
)

object PdfReportGenerator {

    // Standard A4 size in PostScript points (72 dpi): 595 x 842 pt (1 mm = 2.83465 pt)
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val PT_PER_MM = 2.8346457f
    private const val MARGIN_X = 34f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN_X * 2f // 527 pt
    private const val FOOTER_Y = 816f

    fun buildPdfPagePlan(data: PdfBlueprintData): PdfPagePlan {
        val selected = buildList {
            if (data.includePaper) add(ViewerDisplayMode.PAPER_REAL)
            if (data.include3D) add(ViewerDisplayMode.SIM_3D)
            if (data.includePhoto && data.photoOverlay.metadata != null) add(ViewerDisplayMode.PHOTO_OVERLAY)
            if (data.includeTrails) add(ViewerDisplayMode.TECHNICAL_TRAILS)
        }
        val visPages = selected.chunked(2)
        return PdfPagePlan(
            totalPages = 2 + visPages.size,
            visualizationPages = visPages
        )
    }

    fun writePdfToUri(context: Context, uri: Uri, data: PdfBlueprintData): Boolean {
        return try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                renderPdf(context, out, data)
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
                .ifBlank { "Estenopo" }
                .take(24)
            val file = File(dir, "EstenopoSolar_${safeName}_$timestamp.pdf")
            FileOutputStream(file).use { out ->
                renderPdf(context, out, data)
            }
            file
        } catch (_: Exception) {
            null
        }
    }

    private fun renderPdf(context: Context, outputStream: OutputStream, data: PdfBlueprintData) {
        val document = PdfDocument()
        val plan = buildPdfPagePlan(data)
        val lang = AppLanguage.resolve(data.language)
        val p = pdfStringsFor(lang)
        var pageNum = 1

        // Page 1: Technical Blueprint
        val page1Info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create()
        val page1 = document.startPage(page1Info)
        drawBlueprintPage(page1.canvas, data, pageNum, plan.totalPages, p)
        document.finishPage(page1)
        pageNum++

        // Optional Visualization Pages (2 cards max per A4 page)
        for (modesOnPage in plan.visualizationPages) {
            val visInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create()
            val visPage = document.startPage(visInfo)
            drawVisualizationsPage(context, visPage.canvas, data, modesOnPage, pageNum, plan.totalPages, p)
            document.finishPage(visPage)
            pageNum++
        }

        // Final Page: True 1:1 Paper Cutting Template & Tilt Wedge
        val lastInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create()
        val lastPage = document.startPage(lastInfo)
        drawCuttingTemplateAndWedgePage(lastPage.canvas, data, pageNum, plan.totalPages, p)
        document.finishPage(lastPage)

        document.writeTo(outputStream)
        document.close()
    }

    // -------------------------------------------------------------------------
    // Page 1: Technical Datasheet & 1:1 Mini Verification Bar
    // -------------------------------------------------------------------------

    private fun drawBlueprintPage(
        canvas: Canvas,
        data: PdfBlueprintData,
        pageNumber: Int,
        totalPages: Int,
        p: PdfStrings
    ) {
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), Paint().apply { color = Color.WHITE })

        val lang = AppLanguage.resolve(data.language)
        val s = stringsFor(lang)
        val dateStr = SimpleDateFormat("dd/MM/yyyy HH:mm", lang.toJavaLocale()).format(Date())
        val camName = DomainLocalizer.containerPresetName(data.config.presetId, data.config.name, lang)

        // Header paints
        val titleTp = textPaint(Color.WHITE, 17.5f, Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD))
        val subtitleTp = textPaint(Color.rgb(212, 222, 238), 9.5f, Typeface.SANS_SERIF)
        val locTp = textPaint(Color.rgb(186, 200, 222), 8.6f, Typeface.SANS_SERIF)
        val rightMetaTp = textPaint(Color.rgb(255, 202, 98), 8.8f, Typeface.MONOSPACE)

        val leftColW = 358f
        val rightColW = CONTENT_WIDTH - leftColW - 12f
        val titleLayout = buildLayout(p.headerTitle, titleTp, leftColW)
        val subLayout = buildLayout("${p.headerSubtitlePrefix} · $camName", subtitleTp, leftColW)
        val locText = "${p.locationPrefix}: ${data.location.label} (${"%.4f".format(data.location.latitude)}°, ${"%.4f".format(data.location.longitude)}°)"
        val locLayout = buildLayout(locText, locTp, leftColW)

        val genLayout = buildLayout("${p.generatedPrefix}: $dateStr", rightMetaTp, rightColW, Layout.Alignment.ALIGN_OPPOSITE)
        val hemiLayout = buildLayout(data.ephemeris.hemisphereLabel, rightMetaTp, rightColW, Layout.Alignment.ALIGN_OPPOSITE)

        val leftHeaderH = titleLayout.height + 3f + subLayout.height + 2f + locLayout.height
        val rightHeaderH = genLayout.height + 4f + hemiLayout.height
        val headerContentBottom = 16f + max(leftHeaderH, rightHeaderH)
        val headerHeight = max(86f, headerContentBottom + 12f)

        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), headerHeight, Paint().apply { color = Color.rgb(15, 22, 36) })
        canvas.drawRect(0f, headerHeight - 4f, PAGE_WIDTH.toFloat(), headerHeight, Paint().apply { color = Color.rgb(245, 166, 35) })

        var hy = 16f
        drawLayout(canvas, titleLayout, MARGIN_X, hy)
        hy += titleLayout.height + 3f
        drawLayout(canvas, subLayout, MARGIN_X, hy)
        hy += subLayout.height + 2f
        drawLayout(canvas, locLayout, MARGIN_X, hy)

        val rightX = MARGIN_X + leftColW + 12f
        drawLayout(canvas, genLayout, rightX, 18f)
        drawLayout(canvas, hemiLayout, rightX, 18f + genLayout.height + 4f)

        // Common Typographic Paints
        val sectionTitleTp = textPaint(Color.rgb(15, 22, 36), 10.2f, Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD))
        val keyTp = textPaint(Color.rgb(78, 89, 108), 8.2f, Typeface.SANS_SERIF)
        val valTp = textPaint(Color.rgb(18, 25, 38), 8.3f, Typeface.create(Typeface.MONOSPACE, Typeface.BOLD))
        val noteTp = textPaint(Color.rgb(52, 62, 82), 8.7f, Typeface.SANS_SERIF, spacingMult = 1.18f)
        val cardFill = Paint().apply { color = Color.rgb(247, 249, 252) }
        val cardStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(212, 220, 232)
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val rowSepPaint = Paint().apply {
            color = Color.rgb(230, 236, 245)
            strokeWidth = 0.6f
        }

        // --- SECTION 1 & 2: TWO-COLUMN TECHNICAL TABLES ---
        val colGap = 13f
        val colW = (CONTENT_WIDTH - colGap) / 2f
        val innerPad = 11f
        val innerW = colW - innerPad * 2f
        val keyColW = innerW * 0.44f
        val valColW = innerW - keyColW - 6f

        val paperShort = DomainLocalizer.paperShortName(data.config.paperType, lang)
        val paperDisplay = DomainLocalizer.paperDisplayName(data.config.paperType, lang)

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

        val col1Measured = measureKeyValueCard(p.sec1Title, opticsRows, sectionTitleTp, keyTp, valTp, innerW, keyColW, valColW)
        val col2Measured = measureKeyValueCard(p.sec2Title, astroRows, sectionTitleTp, keyTp, valTp, innerW, keyColW, valColW)
        val cardsHeight = max(col1Measured.totalHeight, col2Measured.totalHeight) + innerPad * 2f

        val cardsTop = headerHeight + 12f
        val col1Rect = RectF(MARGIN_X, cardsTop, MARGIN_X + colW, cardsTop + cardsHeight)
        val col2Rect = RectF(MARGIN_X + colW + colGap, cardsTop, PAGE_WIDTH - MARGIN_X, cardsTop + cardsHeight)

        canvas.drawRoundRect(col1Rect, 8f, 8f, cardFill)
        canvas.drawRoundRect(col1Rect, 8f, 8f, cardStroke)
        canvas.drawRoundRect(col2Rect, 8f, 8f, cardFill)
        canvas.drawRoundRect(col2Rect, 8f, 8f, cardStroke)

        drawMeasuredKeyValueCard(canvas, col1Rect, innerPad, keyColW, col1Measured, rowSepPaint)
        drawMeasuredKeyValueCard(canvas, col2Rect, innerPad, keyColW, col2Measured, rowSepPaint)

        // --- MEASURE SECTION 3 TEXT + SECTION 4 HEIGHTS BEFORE DRAWING SO PLOT NEVER CROWDING ---
        val sec3TitleLayout = buildLayout(p.sec3Title, sectionTitleTp, CONTENT_WIDTH)
        val framingText = "${p.framingPrefix} (${data.coverage.percentInsideFrame}%): ${data.coverage.framingMessage}"
        val framingTp = textPaint(Color.rgb(34, 48, 72), 8.6f, Typeface.SANS_SERIF, spacingMult = 1.15f)
        val framingLayout = buildLayout(framingText, framingTp, CONTENT_WIDTH - 20f)
        val framingBannerH = framingLayout.height + 12f

        val cutW = data.metrics.optimalPaperWidthMm.roundToInt()
        val cutH = data.metrics.optimalPaperHeightMm.roundToInt()
        val mountTip = if (data.config.geometry == ContainerGeometry.CYLINDER) {
            p.guideMountCylBullet(data.config.paperArcDegrees.roundToInt(), data.config.diameterOrDepthMm.roundToInt())
        } else {
            p.guideMountBoxBullet(data.metrics.focalLengthMm.roundToInt(), data.metrics.optimalFocalLengthMm.roundToInt())
        }
        val guideBullets = listOf(
            p.guideCutBullet(paperDisplay, cutW, cutH, "%.1f".format(cutW / 10.0), "%.1f".format(cutH / 10.0)),
            mountTip,
            p.guideDrillBullet("%.2f".format(data.metrics.rayleighPinholeMm), data.metrics.needleRecommendation)
        )
        val sec4InnerW = CONTENT_WIDTH - 24f
        val sec4TitleLayout = buildLayout(p.sec4Title, sectionTitleTp, sec4InnerW)
        val bulletLayouts = guideBullets.map { buildLayout(it, noteTp, sec4InnerW) }
        val bulletsBlockH = bulletLayouts.sumOf { it.height + 4 }

        val rulerColW = 290f
        val rulerLabelLayout = buildLayout(p.ruler1Label, keyTp, rulerColW)
        val rulerSectionH = max(72f, 26f + 6f + rulerLabelLayout.height)
        val sec4Height = 12f + sec4TitleLayout.height + 8f + bulletsBlockH + 10f + rulerSectionH + 12f

        val cardsBottom = cardsTop + cardsHeight
        val maxContentBottom = FOOTER_Y - 12f
        val fixedBelowCards = 12f + sec3TitleLayout.height + 6f + 8f + framingBannerH + 12f + sec4Height
        val plotHeight = (maxContentBottom - cardsBottom - fixedBelowCards).coerceIn(120f, 198f)

        // --- SECTION 3: SIMULATED SUN-TRAIL PLOT + FRAMING BANNER ---
        var curY = cardsBottom + 12f
        drawLayout(canvas, sec3TitleLayout, MARGIN_X, curY)
        curY += sec3TitleLayout.height + 6f

        val simRect = RectF(MARGIN_X, curY, PAGE_WIDTH - MARGIN_X, curY + plotHeight)
        drawSolarSimulationPlot(canvas, simRect, data, p)
        curY = simRect.bottom + 8f

        val framingRect = RectF(MARGIN_X, curY, PAGE_WIDTH - MARGIN_X, curY + framingBannerH)
        canvas.drawRoundRect(framingRect, 6f, 6f, Paint().apply { color = Color.rgb(239, 244, 252) })
        canvas.drawRoundRect(framingRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(196, 210, 232)
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        })
        drawLayout(canvas, framingLayout, MARGIN_X + 10f, curY + 6f)
        curY = framingRect.bottom + 12f

        // --- SECTION 4: CUTTING GUIDE & 1:1 50mm SCALE BAR ---
        val guideRect = RectF(MARGIN_X, curY, PAGE_WIDTH - MARGIN_X, curY + sec4Height)
        canvas.drawRoundRect(guideRect, 8f, 8f, cardFill)
        canvas.drawRoundRect(guideRect, 8f, 8f, cardStroke)

        var gy = curY + 12f
        val gx = MARGIN_X + 12f
        drawLayout(canvas, sec4TitleLayout, gx, gy)
        gy += sec4TitleLayout.height + 8f

        for (bl in bulletLayouts) {
            drawLayout(canvas, bl, gx, gy)
            gy += bl.height + 4f
        }
        gy += 6f

        // Exact 50 mm (5 cm) verification ruler at 1:1 PostScript points
        val rulerTop = gy + 4f
        val rulerWidthPt = 50f * PT_PER_MM
        val rulerHeight = 25f
        val rulerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 22, 36)
            style = Paint.Style.STROKE
            strokeWidth = 1.15f
        }
        canvas.drawRect(gx, rulerTop, gx + rulerWidthPt, rulerTop + rulerHeight, rulerPaint)

        val tickLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 22, 36)
            textSize = 7.8f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
        for (mm in 0..50) {
            val x = gx + mm * PT_PER_MM
            val tickH = when {
                mm % 10 == 0 -> 13f
                mm % 5 == 0 -> 9f
                else -> 5f
            }
            canvas.drawLine(x, rulerTop, x, rulerTop + tickH, rulerPaint)
            if (mm % 10 == 0) {
                canvas.drawText("$mm", x, rulerTop + 22f, tickLabelPaint)
            }
        }
        drawLayout(canvas, rulerLabelLayout, gx, rulerTop + rulerHeight + 6f)

        // Proportional paper schematic on the right side of Section 4
        val boxMaxW = 195f
        val boxMaxH = max(56f, rulerSectionH - 6f)
        val aspect = (data.metrics.optimalPaperWidthMm / data.metrics.optimalPaperHeightMm).toFloat().coerceIn(0.45f, 2.8f)
        val drawW = if (aspect > boxMaxW / boxMaxH) boxMaxW else boxMaxH * aspect
        val drawH = drawW / aspect
        val schematicZoneLeft = PAGE_WIDTH - MARGIN_X - 12f - boxMaxW
        val pLeft = schematicZoneLeft + (boxMaxW - drawW) / 2f
        val pTop = rulerTop + (rulerSectionH - 6f - drawH) / 2f

        val paperDashedStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(184, 107, 0)
            style = Paint.Style.STROKE
            strokeWidth = 1.3f
            pathEffect = DashPathEffect(floatArrayOf(5f, 3f), 0f)
        }
        canvas.drawRect(pLeft, pTop, pLeft + drawW, pTop + drawH, Paint().apply { color = Color.rgb(255, 244, 220) })
        canvas.drawRect(pLeft, pTop, pLeft + drawW, pTop + drawH, paperDashedStroke)

        val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(120, 70, 0)
            textSize = 8.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val dimText = "$cutW × $cutH mm"
        val dimBounds = Rect()
        dimPaint.getTextBounds(dimText, 0, dimText.length, dimBounds)
        if (dimBounds.width() + 10f <= drawW && dimBounds.height() + 8f <= drawH) {
            canvas.drawText(dimText, pLeft + drawW / 2f, pTop + drawH / 2f + dimBounds.height() / 2f, dimPaint)
        } else {
            canvas.drawText(dimText, pLeft + drawW / 2f, pTop + drawH + 11f, dimPaint)
        }

        drawPageFooter(canvas, p, pageNumber, totalPages)
    }

    private fun drawSolarSimulationPlot(canvas: Canvas, rect: RectF, data: PdfBlueprintData, p: PdfStrings) {
        canvas.save()
        canvas.clipRect(rect)

        canvas.drawRect(rect, Paint().apply { color = Color.rgb(12, 18, 32) })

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
            canvas.drawPath(
                horizonPath,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(145, 148, 163, 184)
                    style = Paint.Style.STROKE
                    strokeWidth = 1f
                    pathEffect = DashPathEffect(floatArrayOf(6f, 4f), 0f)
                }
            )
        }

        val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        for (curve in data.curves) {
            val prog = curve.seasonProgress
            val r = (56 + (255 - 56) * prog).toInt().coerceIn(0, 255)
            val g = (189 + (193 - 189) * prog).toInt().coerceIn(0, 255)
            val b = (248 + (69 - 248) * prog).toInt().coerceIn(0, 255)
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

        // Wrapped top overlay strip inside plot
        val capText = "${p.plotPaperPrefix} ${data.metrics.optimalPaperWidthMm.roundToInt()}×${data.metrics.optimalPaperHeightMm.roundToInt()} mm · ${p.plotAzShort} ${data.config.azimuthDeg.roundToInt()}° · ${p.plotTiltShort} ${data.config.tiltDeg.roundToInt()}° · ${p.plotFovShort} ${data.metrics.horizontalFovDeg.roundToInt()}°×${data.metrics.verticalFovDeg.roundToInt()}°"
        val capTp = textPaint(Color.rgb(245, 236, 220), 8.2f, Typeface.MONOSPACE)
        val capLayout = buildLayout(capText, capTp, rect.width() - 16f)
        val stripH = capLayout.height + 8f
        canvas.drawRect(rect.left, rect.top, rect.right, rect.top + stripH, Paint().apply { color = Color.argb(180, 10, 13, 20) })
        drawLayout(canvas, capLayout, rect.left + 8f, rect.top + 4f)

        canvas.restore()

        canvas.drawRect(
            rect,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(45, 59, 85)
                style = Paint.Style.STROKE
                strokeWidth = 1.2f
            }
        )
    }

    // -------------------------------------------------------------------------
    // Visualization Gallery Pages (1 or 2 high-res panels per A4 page)
    // -------------------------------------------------------------------------

    private fun drawVisualizationsPage(
        context: Context,
        canvas: Canvas,
        data: PdfBlueprintData,
        modes: List<ViewerDisplayMode>,
        pageNumber: Int,
        totalPages: Int,
        p: PdfStrings
    ) {
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), Paint().apply { color = Color.WHITE })

        val lang = AppLanguage.resolve(data.language)
        val s = stringsFor(lang)
        val camName = DomainLocalizer.containerPresetName(data.config.presetId, data.config.name, lang)

        val titleTp = textPaint(Color.WHITE, 16f, Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD))
        val subTp = textPaint(Color.rgb(205, 218, 238), 9.2f, Typeface.SANS_SERIF)
        val titleLayout = buildLayout(p.pageVisTitle, titleTp, CONTENT_WIDTH)
        val subLayout = buildLayout("${p.pageVisSubtitle} · $camName", subTp, CONTENT_WIDTH)
        val headerH = max(68f, 14f + titleLayout.height + 3f + subLayout.height + 12f)

        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), headerH, Paint().apply { color = Color.rgb(15, 22, 36) })
        canvas.drawRect(0f, headerH - 4f, PAGE_WIDTH.toFloat(), headerH, Paint().apply { color = Color.rgb(245, 166, 35) })
        drawLayout(canvas, titleLayout, MARGIN_X, 14f)
        drawLayout(canvas, subLayout, MARGIN_X, 14f + titleLayout.height + 3f)

        val availableTop = headerH + 14f
        val availableBottom = FOOTER_Y - 14f
        val gap = 14f
        val slotCount = modes.size.coerceAtLeast(1)
        val cardH = ((availableBottom - availableTop) - gap * (slotCount - 1)) / slotCount

        val horizonCurve = SolarAstronomyEngine.computeHorizonCurve(data.config, data.metrics, data.horizonProfile)
        val paperDisplay = DomainLocalizer.paperDisplayName(data.config.paperType, lang)

        modes.forEachIndexed { idx, mode ->
            val top = availableTop + idx * (cardH + gap)
            val cardRect = RectF(MARGIN_X, top, PAGE_WIDTH - MARGIN_X, top + cardH)
            drawVisualizationCard(
                context = context,
                canvas = canvas,
                cardRect = cardRect,
                mode = mode,
                data = data,
                horizonCurve = horizonCurve,
                paperDisplay = paperDisplay,
                compassDirs = s.compassDirections,
                p = p
            )
        }

        drawPageFooter(canvas, p, pageNumber, totalPages)
    }

    private fun drawVisualizationCard(
        context: Context,
        canvas: Canvas,
        cardRect: RectF,
        mode: ViewerDisplayMode,
        data: PdfBlueprintData,
        horizonCurve: List<Pair<Float, Float>>,
        paperDisplay: String,
        compassDirs: List<String>,
        p: PdfStrings
    ) {
        val cardFill = Paint().apply { color = Color.rgb(247, 249, 252) }
        val cardStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(212, 220, 232)
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        canvas.drawRoundRect(cardRect, 10f, 10f, cardFill)
        canvas.drawRoundRect(cardRect, 10f, 10f, cardStroke)

        val cardTitleTp = textPaint(Color.rgb(15, 22, 36), 10.5f, Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD))
        val captionTp = textPaint(Color.rgb(66, 77, 98), 8.6f, Typeface.SANS_SERIF, spacingMult = 1.15f)
        val innerPad = 12f
        val innerW = cardRect.width() - innerPad * 2f

        val (titleText, captionText) = when (mode) {
            ViewerDisplayMode.PAPER_REAL -> p.visPaperTitle to p.visPaperCaption(
                paperDisplay,
                data.paperNegativeView,
                data.window.durationDays
            )
            ViewerDisplayMode.SIM_3D -> p.vis3dTitle to p.vis3dCaption(
                data.config.azimuthDeg.roundToInt(),
                data.config.tiltDeg.roundToInt(),
                data.metrics.horizontalFovDeg.roundToInt(),
                data.metrics.verticalFovDeg.roundToInt()
            )
            ViewerDisplayMode.PHOTO_OVERLAY -> p.visPhotoTitle to p.visPhotoCaption(
                data.photoOverlay.metadata?.cameraMakeModel,
                data.photoOverlay.activeFocal35mm.roundToInt(),
                data.photoOverlay.overlayAzimuthDeg.roundToInt(),
                data.photoOverlay.overlayTiltDeg.roundToInt()
            )
            ViewerDisplayMode.TECHNICAL_TRAILS -> p.visTrailsTitle to p.visTrailsCaption(
                data.coverage.percentInsideFrame,
                data.config.azimuthDeg.roundToInt(),
                data.config.tiltDeg.roundToInt()
            )
        }

        val titleLayout = buildLayout(titleText, cardTitleTp, innerW)
        val captionLayout = buildLayout(captionText, captionTp, innerW)

        var cy = cardRect.top + 10f
        drawLayout(canvas, titleLayout, cardRect.left + innerPad, cy)
        cy += titleLayout.height + 6f

        val imgMaxBottom = cardRect.bottom - 10f - captionLayout.height - 8f
        val imgZone = RectF(cardRect.left + innerPad, cy, cardRect.right - innerPad, max(cy + 80f, imgMaxBottom))

        var generatedTempBitmap: Bitmap? = null
        val bitmapToDraw: Bitmap? = when (mode) {
            ViewerDisplayMode.PAPER_REAL -> VisualizationBitmapRenderer.renderPaperBitmap(
                config = data.config,
                metrics = data.metrics,
                window = data.window,
                curves = data.curves,
                horizonCurve = horizonCurve,
                horizonProfile = data.horizonProfile,
                isNegativeView = data.paperNegativeView,
                widthPx = 1500
            ).also { generatedTempBitmap = it }
            ViewerDisplayMode.SIM_3D -> {
                val liveBmp = data.captured3DBitmap?.takeUnless { it.isRecycled }
                liveBmp ?: VisualizationBitmapRenderer.renderDome3DBitmap(
                    config = data.config,
                    metrics = data.metrics,
                    domeArcs = data.domeArcs3D,
                    horizonProfile = data.horizonProfile,
                    sunRaySample = data.sunRaySample,
                    viewMode = data.viewMode3D,
                    compassDirections = compassDirs,
                    widthPx = 1500,
                    heightPx = 1000
                ).also { generatedTempBitmap = it }
            }
            ViewerDisplayMode.PHOTO_OVERLAY -> VisualizationBitmapRenderer.renderPhotoOverlayBitmap(
                context = context,
                photoOverlay = data.photoOverlay,
                photoCurves = data.photoCurves,
                photoHorizonCurve = data.photoHorizonCurve,
                photoPinholeOutline = data.photoPinholeOutline,
                maxWidthPx = 1500
            )?.also { generatedTempBitmap = it }
            ViewerDisplayMode.TECHNICAL_TRAILS -> VisualizationBitmapRenderer.renderTechnicalTrailsBitmap(
                metrics = data.metrics,
                curves = data.curves,
                horizonCurve = horizonCurve,
                widthPx = 1500
            ).also { generatedTempBitmap = it }
        }

        try {
            if (bitmapToDraw != null && bitmapToDraw.width > 0 && bitmapToDraw.height > 0) {
                val bmpAspect = bitmapToDraw.width.toFloat() / bitmapToDraw.height.toFloat()
                val zoneAspect = imgZone.width() / imgZone.height()
                val drawRect = if (bmpAspect > zoneAspect) {
                    val h = imgZone.width() / bmpAspect
                    val topOffset = (imgZone.height() - h) * 0.5f
                    RectF(imgZone.left, imgZone.top + topOffset, imgZone.right, imgZone.top + topOffset + h)
                } else {
                    val w = imgZone.height() * bmpAspect
                    val leftOffset = (imgZone.width() - w) * 0.5f
                    RectF(imgZone.left + leftOffset, imgZone.top, imgZone.left + leftOffset + w, imgZone.bottom)
                }
                canvas.drawBitmap(
                    bitmapToDraw,
                    null,
                    drawRect,
                    Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                )
                canvas.drawRect(
                    drawRect,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(36, 48, 72)
                        style = Paint.Style.STROKE
                        strokeWidth = 1f
                    }
                )
            }
        } finally {
            generatedTempBitmap?.let { bmp ->
                if (!bmp.isRecycled) bmp.recycle()
            }
        }

        drawLayout(canvas, captionLayout, cardRect.left + innerPad, imgZone.bottom + 7f)
    }

    // -------------------------------------------------------------------------
    // Final Page: True 1:1 Darkroom Paper Cutting Template & Tilt Wedge
    // -------------------------------------------------------------------------

    private fun drawCuttingTemplateAndWedgePage(
        canvas: Canvas,
        data: PdfBlueprintData,
        pageNumber: Int,
        totalPages: Int,
        p: PdfStrings
    ) {
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), Paint().apply { color = Color.WHITE })

        val lang = AppLanguage.resolve(data.language)
        val camName = DomainLocalizer.containerPresetName(data.config.presetId, data.config.name, lang)
        val paperShort = DomainLocalizer.paperShortName(data.config.paperType, lang)

        val titleTp = textPaint(Color.WHITE, 15.8f, Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD))
        val subtitleTp = textPaint(Color.rgb(205, 218, 238), 9.2f, Typeface.SANS_SERIF)
        val titleLayout = buildLayout(p.page2Title, titleTp, CONTENT_WIDTH)
        val subLayout = buildLayout("${p.page2SubtitlePrefix} · $camName · $paperShort", subtitleTp, CONTENT_WIDTH)
        val headerH = max(68f, 14f + titleLayout.height + 3f + subLayout.height + 12f)

        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), headerH, Paint().apply { color = Color.rgb(15, 22, 36) })
        canvas.drawRect(0f, headerH - 4f, PAGE_WIDTH.toFloat(), headerH, Paint().apply { color = Color.rgb(56, 189, 248) })
        drawLayout(canvas, titleLayout, MARGIN_X, 14f)
        drawLayout(canvas, subLayout, MARGIN_X, 14f + titleLayout.height + 3f)

        val sectionTp = textPaint(Color.rgb(15, 22, 36), 10.6f, Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD))
        val noteTp = textPaint(Color.rgb(66, 78, 98), 8.8f, Typeface.SANS_SERIF, spacingMult = 1.15f)
        val monoBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 22, 36)
            textSize = 9.2f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        // --- SECTION A: 1:1 PAPER CUTTING TEMPLATE ---
        val paperWmm = data.metrics.optimalPaperWidthMm.toFloat()
        val paperHmm = data.metrics.optimalPaperHeightMm.toFloat()
        val maxPrintWmm = 185f
        val maxPrintHmm = 128f
        val fitsTrueScale = paperWmm <= maxPrintWmm && paperHmm <= maxPrintHmm
        val scaleFactor = if (fitsTrueScale) 1.0f else minOf(maxPrintWmm / paperWmm, maxPrintHmm / paperHmm)

        val scaleLabel = if (fitsTrueScale) {
            p.scaleTrueLabel(paperWmm.roundToInt(), paperHmm.roundToInt())
        } else {
            p.scaleReducedLabel((scaleFactor * 100).roundToInt(), paperWmm.roundToInt(), paperHmm.roundToInt())
        }
        val secALayout = buildLayout("${p.page2SecATitlePrefix} · $scaleLabel", sectionTp, CONTENT_WIDTH)
        val secANoteLayout = buildLayout(p.page2CutNote("%.2f".format(data.metrics.rayleighPinholeMm)), noteTp, CONTENT_WIDTH)

        var curY = headerH + 14f
        drawLayout(canvas, secALayout, MARGIN_X, curY)
        curY += secALayout.height + 4f
        drawLayout(canvas, secANoteLayout, MARGIN_X, curY)
        curY += secANoteLayout.height + 10f

        val templateZoneTop = curY
        val templateZoneH = maxPrintHmm * PT_PER_MM
        val drawWPt = paperWmm * scaleFactor * PT_PER_MM
        val drawHPt = paperHmm * scaleFactor * PT_PER_MM
        val tplLeft = (PAGE_WIDTH - drawWPt) / 2f
        val tplTop = templateZoneTop + (templateZoneH - drawHPt).coerceAtLeast(0f) / 2f
        val tplRect = RectF(tplLeft, tplTop, tplLeft + drawWPt, tplTop + drawHPt)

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
        canvas.drawRect(tplRect, Paint().apply { color = Color.rgb(253, 249, 240) })
        canvas.drawRect(tplRect, cutStroke)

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

        val centerX = tplRect.centerX()
        val centerY = tplRect.centerY()
        canvas.drawLine(centerX - 16f, centerY, centerX + 16f, centerY, cropPaint)
        canvas.drawLine(centerX, centerY - 16f, centerX, centerY + 16f, cropPaint)
        canvas.drawCircle(centerX, centerY, 5f, Paint(cropPaint).apply { style = Paint.Style.STROKE })

        val centeredMono = Paint(monoBoldPaint).apply { textAlign = Paint.Align.CENTER }
        val dimText = "${paperWmm.roundToInt()} mm × ${paperHmm.roundToInt()} mm"
        if (tplRect.height() >= 48f) {
            canvas.drawText(dimText, centerX, tplRect.bottom - 9f, centeredMono)
        } else {
            canvas.drawText(dimText, centerX, tplRect.bottom + 12f, centeredMono)
        }

        // --- SECTION B: FOLDABLE 1:1 TILT WEDGE TEMPLATE ---
        val wedgeSectionTop = max(templateZoneTop + templateZoneH + 14f, 514f)
        canvas.drawLine(
            MARGIN_X,
            wedgeSectionTop - 10f,
            PAGE_WIDTH - MARGIN_X,
            wedgeSectionTop - 10f,
            Paint().apply {
                color = Color.rgb(215, 222, 234)
                strokeWidth = 1f
            }
        )

        val absTilt = abs(data.config.tiltDeg).coerceIn(5.0, 55.0)
        val tiltSignLabel = if (data.config.tiltDeg >= 0) "+${data.config.tiltDeg.roundToInt()}° (${p.towardSkyNote})" else "${data.config.tiltDeg.roundToInt()}°"
        val secBLayout = buildLayout("${p.page2SecBTitlePrefix} $tiltSignLabel", sectionTp, CONTENT_WIDTH)
        val secBNoteLayout = buildLayout(p.page2WedgeNote, noteTp, CONTENT_WIDTH)

        var by = wedgeSectionTop
        drawLayout(canvas, secBLayout, MARGIN_X, by)
        by += secBLayout.height + 4f
        drawLayout(canvas, secBNoteLayout, MARGIN_X, by)
        by += secBNoteLayout.height + 8f

        // Compute base & rise ensuring wedge never overlaps 100mm ruler
        val rulerLabelLayout = buildLayout(p.ruler2Label, noteTp, CONTENT_WIDTH)
        val rulerTop = FOOTER_Y - 14f - rulerLabelLayout.height - 24f
        val wedgeZoneBottom = rulerTop - 22f
        val maxWedgeHeightPt = (wedgeZoneBottom - by - 14f).coerceAtLeast(36f)

        val baseMm = 110f
        val rawHeightMm = (baseMm * tan(Math.toRadians(absTilt))).toFloat().coerceIn(10f, 75f)
        val heightMm = rawHeightMm.coerceAtMost(maxWedgeHeightPt / PT_PER_MM)
        val basePt = baseMm * PT_PER_MM
        val heightPt = heightMm * PT_PER_MM

        val wedgeLeft = 64f
        val wedgeBottom = wedgeZoneBottom
        val wedgeRight = wedgeLeft + basePt
        val wedgeTopY = wedgeBottom - heightPt

        val wedgePath = Path().apply {
            moveTo(wedgeLeft, wedgeBottom)
            lineTo(wedgeRight, wedgeBottom)
            lineTo(wedgeRight, wedgeTopY)
            close()
        }
        canvas.drawPath(wedgePath, Paint().apply { color = Color.rgb(235, 246, 255) })
        canvas.drawPath(
            wedgePath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 22, 36)
                style = Paint.Style.STROKE
                strokeWidth = 1.6f
            }
        )

        // Foldable support tab with cleanly rotated vertical label so long translations never overflow
        val tabWidthPt = 16f * PT_PER_MM
        val tabRect = RectF(wedgeRight, wedgeTopY, wedgeRight + tabWidthPt, wedgeBottom)
        canvas.drawRect(tabRect, Paint().apply { color = Color.rgb(245, 247, 250) })
        canvas.drawRect(tabRect, cutStroke)

        val tabTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(66, 78, 98)
            textSize = 7.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.save()
        if (tabRect.height() >= 48f) {
            canvas.rotate(-90f, tabRect.centerX(), tabRect.centerY())
            val fm = tabTextPaint.fontMetrics
            canvas.drawText(p.tabLabel, tabRect.centerX(), tabRect.centerY() - (fm.ascent + fm.descent) / 2f, tabTextPaint)
        } else {
            canvas.drawText(p.tabLabel, tabRect.right + 28f, tabRect.centerY() + 3f, tabTextPaint)
        }
        canvas.restore()

        // Angle arc at left vertex
        val arcR = minOf(38f, basePt * 0.25f)
        val arcRect = RectF(wedgeLeft - arcR, wedgeBottom - arcR, wedgeLeft + arcR, wedgeBottom + arcR)
        canvas.drawArc(
            arcRect,
            -absTilt.toFloat(),
            absTilt.toFloat(),
            false,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(217, 119, 6)
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
        )
        canvas.drawText("${absTilt.roundToInt()}°", wedgeLeft + arcR + 8f, wedgeBottom - 7f, monoBoldPaint)
        canvas.drawText(
            p.baseHeightLabel(baseMm.roundToInt(), heightMm.roundToInt()),
            wedgeLeft,
            wedgeBottom + 14f,
            monoBoldPaint
        )

        // Slope-aligned label above hypotenuse
        val hypMidX = (wedgeLeft + wedgeRight) * 0.5f
        val hypMidY = (wedgeBottom + wedgeTopY) * 0.5f
        val slopeDeg = -Math.toDegrees(kotlin.math.atan2(heightPt.toDouble(), basePt.toDouble())).toFloat()
        val hypLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 8.4f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.save()
        canvas.rotate(slopeDeg, hypMidX, hypMidY)
        canvas.drawText(p.restCameraHere, hypMidX, hypMidY - 8f, hypLabelPaint)
        canvas.restore()

        // --- SECTION C: 100 mm VERIFICATION RULER ---
        val rulerLeft = MARGIN_X
        val rulerWidthPt = 100f * PT_PER_MM
        val rulerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 22, 36)
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        canvas.drawRect(rulerLeft, rulerTop, rulerLeft + rulerWidthPt, rulerTop + 21f, rulerPaint)
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 22, 36)
            textSize = 7.4f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
        for (mm in 0..100 step 2) {
            val x = rulerLeft + mm * PT_PER_MM
            val tickH = when {
                mm % 10 == 0 -> 11f
                mm % 5 == 0 -> 7.5f
                else -> 4.5f
            }
            canvas.drawLine(x, rulerTop, x, rulerTop + tickH, rulerPaint)
            if (mm % 20 == 0) {
                canvas.drawText("$mm", x, rulerTop + 19f, tickPaint)
            }
        }
        drawLayout(canvas, rulerLabelLayout, rulerLeft, rulerTop + 24f)

        drawPageFooter(canvas, p, pageNumber, totalPages)
    }

    // -------------------------------------------------------------------------
    // StaticLayout Measurement & Card Typography Helpers
    // -------------------------------------------------------------------------

    private data class MeasuredRow(
        val keyLayout: StaticLayout,
        val valueLayout: StaticLayout,
        val rowHeight: Float
    )

    private data class MeasuredCard(
        val titleLayout: StaticLayout,
        val rows: List<MeasuredRow>,
        val totalHeight: Float
    )

    private fun measureKeyValueCard(
        title: String,
        entries: List<Pair<String, String>>,
        titleTp: TextPaint,
        keyTp: TextPaint,
        valTp: TextPaint,
        innerW: Float,
        keyColW: Float,
        valColW: Float
    ): MeasuredCard {
        val titleLayout = buildLayout(title, titleTp, innerW)
        val measuredRows = entries.map { (k, v) ->
            val kl = buildLayout(k, keyTp, keyColW)
            val vl = buildLayout(v, valTp, valColW, Layout.Alignment.ALIGN_OPPOSITE)
            val h = max(kl.height, vl.height) + 4.5f
            MeasuredRow(kl, vl, h)
        }
        val contentH = titleLayout.height + 10f + measuredRows.sumOf { it.rowHeight.toDouble() }.toFloat()
        return MeasuredCard(titleLayout, measuredRows, contentH)
    }

    private fun drawMeasuredKeyValueCard(
        canvas: Canvas,
        cardRect: RectF,
        innerPad: Float,
        keyColW: Float,
        card: MeasuredCard,
        rowSepPaint: Paint
    ) {
        val left = cardRect.left + innerPad
        val right = cardRect.right - innerPad
        var y = cardRect.top + innerPad

        drawLayout(canvas, card.titleLayout, left, y)
        y += card.titleLayout.height + 4f

        canvas.drawLine(
            left,
            y,
            right,
            y,
            Paint().apply {
                color = Color.rgb(198, 208, 224)
                strokeWidth = 0.9f
            }
        )
        y += 6f

        val valLeft = left + keyColW + 6f
        card.rows.forEachIndexed { idx, row ->
            drawLayout(canvas, row.keyLayout, left, y + 1.5f)
            drawLayout(canvas, row.valueLayout, valLeft, y + 1.5f)
            y += row.rowHeight
            if (idx < card.rows.lastIndex) {
                canvas.drawLine(left, y - 1f, right, y - 1f, rowSepPaint)
            }
        }
    }

    private fun drawPageFooter(canvas: Canvas, p: PdfStrings, pageNumber: Int, totalPages: Int) {
        canvas.drawLine(
            MARGIN_X,
            FOOTER_Y - 5f,
            PAGE_WIDTH - MARGIN_X,
            FOOTER_Y - 5f,
            Paint().apply {
                color = Color.rgb(220, 226, 236)
                strokeWidth = 0.8f
            }
        )
        val footerTp = textPaint(Color.rgb(112, 124, 144), 8.2f, Typeface.SANS_SERIF)
        val pageTp = textPaint(Color.rgb(72, 85, 108), 8.2f, Typeface.create(Typeface.MONOSPACE, Typeface.BOLD))
        val pageLabel = p.pageNumberLabel(pageNumber, totalPages)
        val pageLabelW = 74f
        val leftLayout = buildLayout(p.footerText, footerTp, CONTENT_WIDTH - pageLabelW - 8f)
        val rightLayout = buildLayout(pageLabel, pageTp, pageLabelW, Layout.Alignment.ALIGN_OPPOSITE)
        drawLayout(canvas, leftLayout, MARGIN_X, FOOTER_Y)
        drawLayout(canvas, rightLayout, PAGE_WIDTH - MARGIN_X - pageLabelW, FOOTER_Y)
    }

    private fun textPaint(
        colorInt: Int,
        sizePt: Float,
        tf: Typeface,
        spacingMult: Float = 1.0f
    ): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colorInt
        textSize = sizePt
        typeface = tf
        // Keep a custom spacing factor via StaticLayout builder
        hinting = Paint.HINTING_OFF
        fontFeatureSettings = if (spacingMult != 1.0f) null else null
    }

    private fun buildLayout(
        text: String,
        paint: TextPaint,
        widthPt: Float,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
        spacingMult: Float = 1.1f
    ): StaticLayout {
        val safeW = widthPt.roundToInt().coerceAtLeast(16)
        return StaticLayout.Builder
            .obtain(text, 0, text.length, paint, safeW)
            .setAlignment(alignment)
            .setLineSpacing(0f, spacingMult)
            .setIncludePad(false)
            .build()
    }

    private fun drawLayout(canvas: Canvas, layout: StaticLayout, x: Float, y: Float) {
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }
}
