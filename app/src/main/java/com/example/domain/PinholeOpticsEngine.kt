package com.example.domain

import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.math.tan

object PinholeOpticsEngine {

    // Lord Rayleigh constant c = 1.9, reference green wavelength lambda = 550 nm (0.00055 mm)
    private const val RAYLEIGH_CONSTANT = 1.9
    private const val WAVELENGTH_MM = 0.00055

    fun calculateRayleighDiameterMm(focalLengthMm: Double): Double {
        val safeFocal = focalLengthMm.coerceAtLeast(5.0)
        return RAYLEIGH_CONSTANT * sqrt(safeFocal * WAVELENGTH_MM)
    }

    fun calculateOptimalBoxFocalMm(paperWidthMm: Double, targetHorizontalFovDeg: Double): Double {
        val safeFov = targetHorizontalFovDeg.coerceIn(45.0, 125.0)
        val halfFovRad = Math.toRadians(safeFov / 2.0)
        return (paperWidthMm / (2.0 * tan(halfFovRad))).coerceIn(15.0, 350.0)
    }

    fun recommendNeedle(diameterMm: Double): String = when {
        diameterMm <= 0.24 -> "Microbroca 0.20 mm / Aguja #12"
        diameterMm <= 0.31 -> "Aguja de costura #11 (~0.30 mm)"
        diameterMm <= 0.38 -> "Aguja de costura #10 (~0.35 mm)"
        diameterMm <= 0.45 -> "Aguja de costura #9 (~0.42 mm)"
        diameterMm <= 0.53 -> "Aguja de costura #8 (~0.50 mm)"
        diameterMm <= 0.65 -> "Aguja de costura #7 (~0.60 mm)"
        else -> "Alfiler / Broca ${"%.2f".format(diameterMm)} mm"
    }

    fun recommendStandardPaper(widthMm: Double, heightMm: Double): String {
        val maxDim = maxOf(widthMm, heightMm)
        val minDim = minOf(widthMm, heightMm)
        return when {
            minDim <= 36 && maxDim <= 40 -> "Tira 35 mm / recorte 13×18"
            minDim <= 102 && maxDim <= 127 -> "4×5\" (102×127 mm)"
            minDim <= 105 && maxDim <= 152 -> "10×15 cm (102×152 mm)"
            minDim <= 130 && maxDim <= 180 -> "13×18 cm (130×180 mm)"
            minDim <= 180 && maxDim <= 240 -> "18×24 cm (180×240 mm)"
            minDim <= 203 && maxDim <= 254 -> "8×10\" (203×254 mm)"
            else -> "24×30 cm o rollo"
        }
    }

    fun computeMetrics(config: CameraConfig): OpticsMetrics {
        val focalLength = config.diameterOrDepthMm.coerceAtLeast(10.0)
        val rayleigh = calculateRayleighDiameterMm(focalLength)
        val actualPinhole = config.pinholeDiameterMm.coerceAtLeast(0.08)
        val fStop = focalLength / actualPinhole
        val optimalFStop = focalLength / rayleigh

        // Optimal paper cut dimensions & optimal focal length
        val optimalPaperWidth: Double
        val optimalPaperHeight: Double
        val optimalFocalLength: Double
        val optimalFocalNote: String
        val horizontalFovDeg: Double
        val verticalFovDeg: Double
        val circleOfIllumination: Double
        var warning: String? = null

        if (config.geometry == ContainerGeometry.CYLINDER) {
            val arcDeg = config.paperArcDegrees.coerceIn(120.0, 320.0)
            // Leave ~10 mm rim clearance top + bottom inside beverage can
            val rimClearance = if (config.heightMm > 60.0) 10.0 else 4.0
            val maxContainerPaperHeight = (config.heightMm - rimClearance).coerceAtLeast(20.0)
            optimalPaperWidth = (PI * focalLength * (arcDeg / 360.0))
            optimalPaperHeight = (config.cylinderPaperHeightMm ?: maxContainerPaperHeight)
                .coerceIn(20.0, maxContainerPaperHeight)

            // For a cylindrical pinhole camera, optimal focal distance equals cylinder diameter.
            // To keep both solstices comfortably framed with standard ~115-168 mm height,
            // ideal diameter is ~0.45x to 0.65x the can height.
            optimalFocalLength = (maxContainerPaperHeight * 0.62).coerceIn(50.0, 120.0)
            optimalFocalNote = "En cilindro la focal equivale al diámetro (${focalLength.roundToInt()} mm). Ideal para esta altura: ${optimalFocalLength.roundToInt()} mm."

            // Inscribed angle theorem: central arc angle = 2 * horizontal FOV half-angle => total FOV = arcDeg / 2
            horizontalFovDeg = arcDeg / 2.0
            val halfHeight = optimalPaperHeight / 2.0
            verticalFovDeg = Math.toDegrees(2.0 * atan(halfHeight / focalLength))
            circleOfIllumination = 2.0 * focalLength * tan(Math.toRadians(63.0))

            if (arcDeg > 310.0) {
                warning = "El arco de papel (>310°) puede acercarse demasiado al estenopo y bloquear luz lateral."
            } else if (actualPinhole > rayleigh * 1.65) {
                warning = "Estenopo grande respecto al óptimo de Rayleigh (${"%.2f".format(rayleigh)} mm): trazas más suaves."
            } else if (actualPinhole < rayleigh * 0.6) {
                warning = "Estenopo muy pequeño (<${"%.2f".format(rayleigh * 0.6)} mm): posible difracción y exposición más lenta."
            }
        } else {
            val safeWidth = config.widthMm.coerceAtLeast(20.0)
            val safeHeight = config.heightMm.coerceAtLeast(20.0)
            optimalPaperWidth = safeWidth
            optimalPaperHeight = safeHeight

            optimalFocalLength = calculateOptimalBoxFocalMm(safeWidth, config.targetBoxFovDeg)
            val paperDiagonal = sqrt(safeWidth * safeWidth + safeHeight * safeHeight)
            circleOfIllumination = 2.0 * focalLength * tan(Math.toRadians(62.0)) // ~124° acceptance cone
            optimalFocalNote = "Para ${config.targetBoxFovDeg.roundToInt()}° gran angular con papel ${safeWidth.roundToInt()}×${safeHeight.roundToInt()} mm, profundidad óptima = ${optimalFocalLength.roundToInt()} mm."

            horizontalFovDeg = Math.toDegrees(2.0 * atan((safeWidth / 2.0) / focalLength))
            verticalFovDeg = Math.toDegrees(2.0 * atan((safeHeight / 2.0) / focalLength))

            if (paperDiagonal > circleOfIllumination) {
                warning = "Viñeteo mecánico: la diagonal del papel (${paperDiagonal.roundToInt()} mm) supera el círculo de luz (${circleOfIllumination.roundToInt()} mm). Aumenta la profundidad focal."
            } else if (actualPinhole > rayleigh * 1.65) {
                warning = "Estenopo mayor al óptimo Rayleigh (${"%.2f".format(rayleigh)} mm): menor nitidez geométrica."
            }
        }

        // Edge illumination falloff (cos^4 for flat sensor corner, cos^2 vertical for curved cylinder)
        val halfVertRad = Math.toRadians(verticalFovDeg / 2.0).coerceIn(0.0, 1.48)
        val edgeIllumRatio = if (config.geometry == ContainerGeometry.FLAT_BOX) {
            val halfW = optimalPaperWidth / 2.0
            val halfH = optimalPaperHeight / 2.0
            val cornerRayLen = sqrt(focalLength * focalLength + halfW * halfW + halfH * halfH)
            val cosCorner = (focalLength / cornerRayLen).coerceIn(0.0, 1.0)
            cosCorner.pow(4.0)
        } else {
            val cosVert = cos(halfVertRad)
            cosVert.pow(2.0) * 0.92
        }
        val edgeIlluminationPercent = (edgeIllumRatio * 100.0).coerceIn(4.0, 100.0)

        // Combined geometric + Rayleigh Airy diffraction blur spot diameter (mm)
        val diffractionBlurMm = (2.44 * WAVELENGTH_MM * focalLength) / actualPinhole
        val blurCircleMm = sqrt(actualPinhole * actualPinhole + diffractionBlurMm * diffractionBlurMm)

        // Daylight Sunny 16 baseline exposure: at f/16, t_16 = 1 / ISO
        val exposureFactor = (fStop / 16.0).pow(2.0)
        val baseSunny16Sec = (1.0 / config.paperType.isoEquivalent) * exposureFactor
        val p = config.paperType.reciprocityExponent
        val sunnyReciprocity = applyReciprocity(baseSunny16Sec, p)
        // Overcast is +3 stops (8x), Golden Hour is +5 stops (32x)
        val overcastReciprocity = applyReciprocity(baseSunny16Sec * 8.0, p)
        val goldenHourReciprocity = applyReciprocity(baseSunny16Sec * 32.0, p)

        val sheetPack = calculateSheetPacking(
            sheet = config.targetSheet,
            cutWidthMm = optimalPaperWidth,
            cutHeightMm = optimalPaperHeight
        )
        val commercialFormatSummary = if (sheetPack.piecesPerSheet > 0) {
            "${config.targetSheet.label} · ${sheetPack.piecesPerSheet} ${if (sheetPack.piecesPerSheet == 1) "ud" else "uds"} (${sheetPack.utilizationPercent}%)"
        } else {
            "No cabe en ${config.targetSheet.label} → ${recommendStandardPaper(optimalPaperWidth, optimalPaperHeight)}"
        }

        return OpticsMetrics(
            focalLengthMm = focalLength,
            optimalFocalLengthMm = optimalFocalLength,
            optimalFocalNote = optimalFocalNote,
            rayleighPinholeMm = rayleigh,
            needleRecommendation = recommendNeedle(rayleigh),
            fStop = fStop,
            optimalFStop = optimalFStop,
            horizontalFovDeg = horizontalFovDeg,
            verticalFovDeg = verticalFovDeg,
            optimalPaperWidthMm = optimalPaperWidth,
            optimalPaperHeightMm = optimalPaperHeight,
            nearestStandardPaper = commercialFormatSummary,
            circleOfIlluminationMm = circleOfIllumination,
            edgeIlluminationPercent = edgeIlluminationPercent,
            blurCircleMm = blurCircleMm,
            exposureFactorVsF16 = exposureFactor,
            sunny16Seconds = baseSunny16Sec,
            sunny16ReciprocitySeconds = sunnyReciprocity,
            overcastReciprocitySeconds = overcastReciprocity,
            goldenHourReciprocitySeconds = goldenHourReciprocity,
            opticalWarning = warning
        )
    }

    private fun applyReciprocity(baseSeconds: Double, exponent: Double): Double {
        return if (baseSeconds <= 1.0) baseSeconds else baseSeconds.pow(exponent)
    }

    fun formatDurationSpanish(seconds: Double): String {
        if (seconds < 1.0) {
            val frac = (1.0 / seconds).roundToInt().coerceAtLeast(1)
            return "1/$frac s"
        }
        if (seconds < 60.0) {
            return "${"%.1f".format(seconds)} s"
        }
        val minutes = seconds / 60.0
        if (minutes < 60.0) {
            val wholeMin = minutes.toInt()
            val remSec = ((minutes - wholeMin) * 60).roundToInt()
            return if (remSec == 0) "${wholeMin} min" else "${wholeMin}m ${remSec}s"
        }
        val hours = minutes / 60.0
        return "${"%.1f".format(hours)} h"
    }

    fun calculateSheetPacking(
        sheet: StandardDarkroomSheet,
        cutWidthMm: Double,
        cutHeightMm: Double
    ): SheetPackingResult {
        val w = cutWidthMm.coerceAtLeast(5.0)
        val h = cutHeightMm.coerceAtLeast(5.0)
        val sw = sheet.widthMm
        val sh = sheet.heightMm

        val colsNormal = floor((sw + 0.5) / w).toInt().coerceAtLeast(0)
        val rowsNormal = floor((sh + 0.5) / h).toInt().coerceAtLeast(0)
        val countNormal = colsNormal * rowsNormal

        val colsRotated = floor((sw + 0.5) / h).toInt().coerceAtLeast(0)
        val rowsRotated = floor((sh + 0.5) / w).toInt().coerceAtLeast(0)
        val countRotated = colsRotated * rowsRotated

        val useRotated = countRotated > countNormal ||
            (countRotated == countNormal && countRotated > 0 && (sw - colsRotated * h) < (sw - colsNormal * w))

        val cols = if (useRotated) colsRotated else colsNormal
        val rows = if (useRotated) rowsRotated else rowsNormal
        val pieceW = if (useRotated) h else w
        val pieceH = if (useRotated) w else h
        val pieces = cols * rows

        val usedArea = pieces * w * h
        val sheetArea = sw * sh
        val utilPct = ((usedArea / sheetArea) * 100.0).roundToInt().coerceIn(0, 100)
        val wastePct = (100 - utilPct).coerceIn(0, 100)

        val offcut = if (pieces == 0) {
            "No cabe en ${sheet.label} (${sw.roundToInt()}×${sh.roundToInt()} mm). Prueba una hoja mayor."
        } else {
            val remW = (sw - cols * pieceW).coerceAtLeast(0.0)
            val remH = (sh - rows * pieceH).coerceAtLeast(0.0)
            when {
                wastePct <= 3 -> "Aprovechamiento casi total: $pieces trozos sin restos útiles."
                remW >= 15.0 && remH >= 15.0 ->
                    "Sobra banda de ${"%.1f".format(remW / 10.0)}×${"%.1f".format(sh / 10.0)} cm y ${"%.1f".format((cols * pieceW) / 10.0)}×${"%.1f".format(remH / 10.0)} cm."
                remW >= 10.0 ->
                    "Sobra una tira lateral de ${"%.1f".format(remW / 10.0)} × ${"%.1f".format(sh / 10.0)} cm."
                remH >= 10.0 ->
                    "Sobra una tira inferior de ${"%.1f".format(sw / 10.0)} × ${"%.1f".format(remH / 10.0)} cm."
                else -> "Restos mínimos de recorte ($wastePct% desperdicio)."
            }
        }

        return SheetPackingResult(
            sheet = sheet,
            pieceWidthMm = pieceW,
            pieceHeightMm = pieceH,
            rotatedPieces = useRotated,
            cols = cols,
            rows = rows,
            piecesPerSheet = pieces,
            utilizationPercent = utilPct,
            wastePercent = wastePct,
            offcutDescription = offcut
        )
    }

    fun buildCylinderCutPresets(config: CameraConfig): List<CylinderPaperCutPreset> {
        val diameter = config.diameterOrDepthMm.coerceAtLeast(25.0)
        val rimClearance = if (config.heightMm > 60.0) 10.0 else 4.0
        val maxH = (config.heightMm - rimClearance).coerceAtLeast(20.0)
        val maxW = PI * diameter * (300.0 / 360.0)
        val stdMaxW = PI * diameter * (280.0 / 360.0)
        val sheet = config.targetSheet

        fun fovForWidth(wMm: Double): Int {
            val arcDeg = (wMm / (PI * diameter)) * 360.0
            return (arcDeg / 2.0).roundToInt()
        }

        val presets = mutableListOf<CylinderPaperCutPreset>()

        // 1. Optimal 2x split of the user's selected sheet along its long side (e.g. 13x18 -> two 9x13 cm)
        val splitHeightA = (sheet.heightMm / 2.0).coerceAtMost(maxH)
        val splitWidthA = sheet.widthMm.coerceAtMost(maxW)
        if (splitWidthA >= 80.0 && splitHeightA >= 60.0) {
            val packA = calculateSheetPacking(sheet, splitWidthA, splitHeightA)
            presets.add(
                CylinderPaperCutPreset(
                    id = "half_sheet_a",
                    title = "${packA.piecesPerSheet}× en ${sheet.label} (${"%.0f".format(splitHeightA / 10.0)}×${"%.0f".format(splitWidthA / 10.0)} cm)",
                    widthMm = splitWidthA,
                    heightMm = splitHeightA,
                    fovHorizontalDeg = fovForWidth(splitWidthA),
                    note = "Corte óptimo para ${sheet.label}: ${packA.piecesPerSheet} fotos por hoja (${packA.utilizationPercent}% aprovechamiento, ${packA.wastePercent}% restos) con ${fovForWidth(splitWidthA)}° FOV."
                )
            )
        }

        // 2. Classic 9x14 cm cut seen in solargraphy tutorials
        val classicW = 140.0.coerceAtMost(maxW)
        val classicH = 90.0.coerceAtMost(maxH)
        if (classicW >= 100.0 && classicH >= 75.0) {
            val packClassic = calculateSheetPacking(sheet, classicW, classicH)
            presets.add(
                CylinderPaperCutPreset(
                    id = "classic_9x14",
                    title = "Clásico 9×14 cm",
                    widthMm = classicW,
                    heightMm = classicH,
                    fovHorizontalDeg = fovForWidth(classicW),
                    note = "Encaja en la pared recta de lata 330 ml (${fovForWidth(classicW)}° FOV). En ${sheet.label}: ${packClassic.piecesPerSheet} ud (${packClassic.utilizationPercent}% uso)."
                )
            )
        }

        // 3. Panoramic 2x strip split along short side of sheet (e.g. 13x18 -> 6.5x16.1 cm strips)
        val stripHeight = (sheet.widthMm / 2.0)
        val stripWidth = stdMaxW.coerceAtMost(sheet.heightMm)
        if (stripHeight >= 55.0 && stripHeight <= maxH && stripWidth >= 110.0) {
            val packStrip = calculateSheetPacking(sheet, stripWidth, stripHeight)
            if (packStrip.piecesPerSheet >= 2) {
                presets.add(
                    CylinderPaperCutPreset(
                        id = "panoramic_strips",
                        title = "${packStrip.piecesPerSheet}× tiras (${"%.1f".format(stripHeight / 10.0)}×${"%.1f".format(stripWidth / 10.0)} cm)",
                        widthMm = stripWidth,
                        heightMm = stripHeight,
                        fovHorizontalDeg = fovForWidth(stripWidth),
                        note = "2 tiras panorámicas por hoja ${sheet.label} (${packStrip.utilizationPercent}% uso) manteniendo ${fovForWidth(stripWidth)}° FOV horizontal."
                    )
                )
            }
        }

        // 4. Maximum container cut (280 deg arc, full inner height)
        val packMax = calculateSheetPacking(sheet, stdMaxW, maxH)
        presets.add(
            CylinderPaperCutPreset(
                id = "max_can",
                title = "Máximo lata (${"%.1f".format(stdMaxW / 10.0)}×${"%.1f".format(maxH / 10.0)} cm)",
                widthMm = stdMaxW,
                heightMm = maxH,
                fovHorizontalDeg = 140,
                note = "Máxima altura interior y 280° de arco (140° FOV). En ${sheet.label}: ${packMax.piecesPerSheet} ud (${packMax.utilizationPercent}% uso, ${packMax.wastePercent}% retales)."
            )
        )

        return presets
    }
}
