package com.example.i18n

import com.example.domain.CameraConfig
import com.example.domain.ContainerGeometry
import com.example.domain.CylinderPaperCutPreset
import com.example.domain.OpticsMetrics
import com.example.domain.PinholeOpticsEngine
import com.example.domain.SheetPackingResult
import com.example.domain.SolarCoverageStats
import com.example.domain.StandardDarkroomSheet
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.math.tan

object OpticsLocalizer {

    fun formatDuration(seconds: Double, language: AppLanguage): String {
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
            return if (remSec == 0) "$wholeMin min" else "${wholeMin}m ${remSec}s"
        }
        val hours = minutes / 60.0
        return "${"%.1f".format(hours)} h"
    }

    fun recommendNeedle(diameterMm: Double, language: AppLanguage): String {
        val lang = AppLanguage.resolve(language)
        if (lang == AppLanguage.ES) return PinholeOpticsEngine.recommendNeedle(diameterMm)
        return when (lang) {
            AppLanguage.EN -> when {
                diameterMm <= 0.24 -> "Micro drill 0.20 mm / Needle #12"
                diameterMm <= 0.31 -> "Sewing needle #11 (~0.30 mm)"
                diameterMm <= 0.38 -> "Sewing needle #10 (~0.35 mm)"
                diameterMm <= 0.45 -> "Sewing needle #9 (~0.42 mm)"
                diameterMm <= 0.53 -> "Sewing needle #8 (~0.50 mm)"
                diameterMm <= 0.65 -> "Sewing needle #7 (~0.60 mm)"
                else -> "Pin / Drill bit ${"%.2f".format(diameterMm)} mm"
            }
            AppLanguage.FR -> when {
                diameterMm <= 0.24 -> "Micro-foret 0.20 mm / Aiguille #12"
                diameterMm <= 0.31 -> "Aiguille à coudre #11 (~0.30 mm)"
                diameterMm <= 0.38 -> "Aiguille à coudre #10 (~0.35 mm)"
                diameterMm <= 0.45 -> "Aiguille à coudre #9 (~0.42 mm)"
                diameterMm <= 0.53 -> "Aiguille à coudre #8 (~0.50 mm)"
                diameterMm <= 0.65 -> "Aiguille à coudre #7 (~0.60 mm)"
                else -> "Épingle / Foret ${"%.2f".format(diameterMm)} mm"
            }
            AppLanguage.DE -> when {
                diameterMm <= 0.24 -> "Mikrobohrer 0.20 mm / Nadel #12"
                diameterMm <= 0.31 -> "Nähnadel #11 (~0.30 mm)"
                diameterMm <= 0.38 -> "Nähnadel #10 (~0.35 mm)"
                diameterMm <= 0.45 -> "Nähnadel #9 (~0.42 mm)"
                diameterMm <= 0.53 -> "Nähnadel #8 (~0.50 mm)"
                diameterMm <= 0.65 -> "Nähnadel #7 (~0.60 mm)"
                else -> "Stecknadel / Bohrer ${"%.2f".format(diameterMm)} mm"
            }
            AppLanguage.PT -> when {
                diameterMm <= 0.24 -> "Microbroca 0.20 mm / Agulha #12"
                diameterMm <= 0.31 -> "Agulha de costura #11 (~0.30 mm)"
                diameterMm <= 0.38 -> "Agulha de costura #10 (~0.35 mm)"
                diameterMm <= 0.45 -> "Agulha de costura #9 (~0.42 mm)"
                diameterMm <= 0.53 -> "Agulha de costura #8 (~0.50 mm)"
                diameterMm <= 0.65 -> "Agulha de costura #7 (~0.60 mm)"
                else -> "Alfinete / Broca ${"%.2f".format(diameterMm)} mm"
            }
            else -> PinholeOpticsEngine.recommendNeedle(diameterMm)
        }
    }

    fun recommendStandardPaper(widthMm: Double, heightMm: Double, language: AppLanguage): String {
        val lang = AppLanguage.resolve(language)
        if (lang == AppLanguage.ES) return PinholeOpticsEngine.recommendStandardPaper(widthMm, heightMm)
        val maxDim = maxOf(widthMm, heightMm)
        val minDim = minOf(widthMm, heightMm)
        return when {
            minDim <= 36 && maxDim <= 40 -> when (lang) {
                AppLanguage.EN -> "35 mm strip / 13×18 cut"
                AppLanguage.FR -> "Bande 35 mm / découpe 13×18"
                AppLanguage.DE -> "35-mm-Streifen / 13×18-Schnitt"
                AppLanguage.PT -> "Tira 35 mm / recorte 13×18"
                else -> "35 mm strip"
            }
            minDim <= 102 && maxDim <= 127 -> "4×5\" (102×127 mm)"
            minDim <= 105 && maxDim <= 152 -> "10×15 cm (102×152 mm)"
            minDim <= 130 && maxDim <= 180 -> "13×18 cm (130×180 mm)"
            minDim <= 180 && maxDim <= 240 -> "18×24 cm (180×240 mm)"
            minDim <= 203 && maxDim <= 254 -> "8×10\" (203×254 mm)"
            else -> when (lang) {
                AppLanguage.EN -> "24×30 cm or roll"
                AppLanguage.FR -> "24×30 cm ou rouleau"
                AppLanguage.DE -> "24×30 cm oder Rolle"
                AppLanguage.PT -> "24×30 cm ou rolo"
                else -> "24×30 cm or roll"
            }
        }
    }

    fun localizeMetrics(config: CameraConfig, metrics: OpticsMetrics, language: AppLanguage): OpticsMetrics {
        val lang = AppLanguage.resolve(language)
        if (lang == AppLanguage.ES) return metrics

        val focalLength = metrics.focalLengthMm
        val rayleigh = metrics.rayleighPinholeMm
        val actualPinhole = config.pinholeDiameterMm.coerceAtLeast(0.08)

        val optimalFocalNote = if (config.geometry == ContainerGeometry.CYLINDER) {
            when (lang) {
                AppLanguage.EN -> "For cylinders, focal length equals diameter (${focalLength.roundToInt()} mm). Ideal for this height: ${metrics.optimalFocalLengthMm.roundToInt()} mm."
                AppLanguage.FR -> "En cylindre la focale vaut le diamètre (${focalLength.roundToInt()} mm). Idéal pour cette hauteur : ${metrics.optimalFocalLengthMm.roundToInt()} mm."
                AppLanguage.DE -> "Beim Zylinder entspricht die Brennweite dem Durchmesser (${focalLength.roundToInt()} mm). Ideal für diese Höhe: ${metrics.optimalFocalLengthMm.roundToInt()} mm."
                AppLanguage.PT -> "Em cilindro a focal equivale ao diâmetro (${focalLength.roundToInt()} mm). Ideal para esta altura: ${metrics.optimalFocalLengthMm.roundToInt()} mm."
                else -> metrics.optimalFocalNote
            }
        } else {
            val w = metrics.optimalPaperWidthMm.roundToInt()
            val h = metrics.optimalPaperHeightMm.roundToInt()
            val fov = config.targetBoxFovDeg.roundToInt()
            val optF = metrics.optimalFocalLengthMm.roundToInt()
            when (lang) {
                AppLanguage.EN -> "For $fov° wide-angle with ${w}×${h} mm paper, optimal depth = $optF mm."
                AppLanguage.FR -> "Pour un grand-angle de $fov° avec papier ${w}×${h} mm, profondeur optimale = $optF mm."
                AppLanguage.DE -> "Für $fov° Weitwinkel mit ${w}×${h} mm Papier beträgt die optimale Tiefe $optF mm."
                AppLanguage.PT -> "Para $fov° grande-angular com papel ${w}×${h} mm, profundidade ótima = $optF mm."
                else -> metrics.optimalFocalNote
            }
        }

        val warning = if (config.geometry == ContainerGeometry.CYLINDER) {
            val arcDeg = config.paperArcDegrees.coerceIn(120.0, 320.0)
            when {
                arcDeg > 310.0 -> when (lang) {
                    AppLanguage.EN -> "Paper arc (>310°) may get too close to the pinhole and block side light."
                    AppLanguage.FR -> "L'arc du papier (>310°) peut s'approcher du sténopé et bloquer la lumière latérale."
                    AppLanguage.DE -> "Papierbogen (>310°) könnte dem Loch zu nahe kommen und Seitenlicht blockieren."
                    AppLanguage.PT -> "O arco do papel (>310°) pode aproximar-se demasiado do estenopo e bloquear luz lateral."
                    else -> metrics.opticalWarning
                }
                actualPinhole > rayleigh * 1.65 -> when (lang) {
                    AppLanguage.EN -> "Pinhole larger than Rayleigh optimum (${"%.2f".format(rayleigh)} mm): softer solar trails."
                    AppLanguage.FR -> "Sténopé plus grand que l'optimum de Rayleigh (${"%.2f".format(rayleigh)} mm) : traces plus douces."
                    AppLanguage.DE -> "Loch größer als Rayleigh-Optimum (${"%.2f".format(rayleigh)} mm): weichere Sonnenbahnen."
                    AppLanguage.PT -> "Estenopo maior que o ótimo de Rayleigh (${"%.2f".format(rayleigh)} mm): rastos mais suaves."
                    else -> metrics.opticalWarning
                }
                actualPinhole < rayleigh * 0.6 -> when (lang) {
                    AppLanguage.EN -> "Pinhole very small (<${"%.2f".format(rayleigh * 0.6)} mm): possible diffraction and slower exposure."
                    AppLanguage.FR -> "Sténopé très petit (<${"%.2f".format(rayleigh * 0.6)} mm) : diffraction et pose plus lente."
                    AppLanguage.DE -> "Loch sehr klein (<${"%.2f".format(rayleigh * 0.6)} mm): mögliche Beugung und längere Belichtung."
                    AppLanguage.PT -> "Estenopo muito pequeno (<${"%.2f".format(rayleigh * 0.6)} mm): possível difração e exposição mais lenta."
                    else -> metrics.opticalWarning
                }
                else -> null
            }
        } else {
            val safeW = config.widthMm.coerceAtLeast(20.0)
            val safeH = config.heightMm.coerceAtLeast(20.0)
            val diag = sqrt(safeW * safeW + safeH * safeH)
            val circle = 2.0 * focalLength * tan(Math.toRadians(62.0))
            when {
                diag > circle -> when (lang) {
                    AppLanguage.EN -> "Mechanical vignetting: paper diagonal (${diag.roundToInt()} mm) exceeds light circle (${circle.roundToInt()} mm). Increase focal depth."
                    AppLanguage.FR -> "Vignettage mécanique : diagonale du papier (${diag.roundToInt()} mm) supérieure au cercle de lumière (${circle.roundToInt()} mm)."
                    AppLanguage.DE -> "Mechanische Vignettierung: Papierdiagonale (${diag.roundToInt()} mm) größer als Lichtkreis (${circle.roundToInt()} mm)."
                    AppLanguage.PT -> "Vinhetagem mecânica: diagonal do papel (${diag.roundToInt()} mm) supera o círculo de luz (${circle.roundToInt()} mm)."
                    else -> metrics.opticalWarning
                }
                actualPinhole > rayleigh * 1.65 -> when (lang) {
                    AppLanguage.EN -> "Pinhole larger than Rayleigh optimum (${"%.2f".format(rayleigh)} mm): lower geometric sharpness."
                    AppLanguage.FR -> "Sténopé supérieur à l'optimum Rayleigh (${"%.2f".format(rayleigh)} mm) : netteté géométrique réduite."
                    AppLanguage.DE -> "Loch größer als Rayleigh-Optimum (${"%.2f".format(rayleigh)} mm): geringere Schärfe."
                    AppLanguage.PT -> "Estenopo maior que o ótimo de Rayleigh (${"%.2f".format(rayleigh)} mm): menor nitidez geométrica."
                    else -> metrics.opticalWarning
                }
                else -> null
            }
        }

        val pack = PinholeOpticsEngine.calculateSheetPacking(
            sheet = config.targetSheet,
            cutWidthMm = metrics.optimalPaperWidthMm,
            cutHeightMm = metrics.optimalPaperHeightMm
        )
        val sheetLabel = DomainLocalizer.standardSheetLabel(config.targetSheet, lang)
        val unitSingle = when (lang) {
            AppLanguage.EN -> "pc"; AppLanguage.FR -> "pc"; AppLanguage.DE -> "Stk"; AppLanguage.PT -> "un"; else -> "ud"
        }
        val unitPlural = when (lang) {
            AppLanguage.EN -> "pcs"; AppLanguage.FR -> "pcs"; AppLanguage.DE -> "Stk"; AppLanguage.PT -> "uns"; else -> "uds"
        }
        val summaryPaper = if (pack.piecesPerSheet > 0) {
            "$sheetLabel · ${pack.piecesPerSheet} ${if (pack.piecesPerSheet == 1) unitSingle else unitPlural} (${pack.utilizationPercent}%)"
        } else {
            val recPaper = recommendStandardPaper(metrics.optimalPaperWidthMm, metrics.optimalPaperHeightMm, lang)
            when (lang) {
                AppLanguage.EN -> "Doesn't fit $sheetLabel → $recPaper"
                AppLanguage.FR -> "Trop grand pour $sheetLabel → $recPaper"
                AppLanguage.DE -> "Passt nicht auf $sheetLabel → $recPaper"
                AppLanguage.PT -> "Não cabe em $sheetLabel → $recPaper"
                else -> "No cabe en $sheetLabel → $recPaper"
            }
        }

        return metrics.copy(
            optimalFocalNote = optimalFocalNote,
            needleRecommendation = recommendNeedle(rayleigh, lang),
            nearestStandardPaper = summaryPaper,
            opticalWarning = warning
        )
    }

    fun localizeSheetPacking(packing: SheetPackingResult, language: AppLanguage): SheetPackingResult {
        val lang = AppLanguage.resolve(language)
        if (lang == AppLanguage.ES) return packing
        val sw = packing.sheet.widthMm
        val sh = packing.sheet.heightMm
        val sheetLabel = DomainLocalizer.standardSheetLabel(packing.sheet, lang)
        val remW = (sw - packing.cols * packing.pieceWidthMm).coerceAtLeast(0.0)
        val remH = (sh - packing.rows * packing.pieceHeightMm).coerceAtLeast(0.0)

        val offcut = if (packing.piecesPerSheet == 0) {
            when (lang) {
                AppLanguage.EN -> "Does not fit on $sheetLabel (${sw.roundToInt()}×${sh.roundToInt()} mm). Try a larger sheet."
                AppLanguage.FR -> "Ne tient pas sur $sheetLabel (${sw.roundToInt()}×${sh.roundToInt()} mm). Essayez une feuille plus grande."
                AppLanguage.DE -> "Passt nicht auf $sheetLabel (${sw.roundToInt()}×${sh.roundToInt()} mm). Größeres Blatt wählen."
                AppLanguage.PT -> "Não cabe em $sheetLabel (${sw.roundToInt()}×${sh.roundToInt()} mm). Tente uma folha maior."
                else -> packing.offcutDescription
            }
        } else when {
            packing.wastePercent <= 3 -> when (lang) {
                AppLanguage.EN -> "Near-zero waste: ${packing.piecesPerSheet} cuts with no usable offcuts."
                AppLanguage.FR -> "Rendement quasi total : ${packing.piecesPerSheet} coupes sans chute utile."
                AppLanguage.DE -> "Nahezu kein Verschnitt: ${packing.piecesPerSheet} Stücke ohne Reste."
                AppLanguage.PT -> "Aproveitamento quase total: ${packing.piecesPerSheet} cortes sem sobras úteis."
                else -> packing.offcutDescription
            }
            remW >= 15.0 && remH >= 15.0 -> when (lang) {
                AppLanguage.EN -> "Leftover strips of ${"%.1f".format(remW / 10.0)}×${"%.1f".format(sh / 10.0)} cm and ${"%.1f".format((packing.cols * packing.pieceWidthMm) / 10.0)}×${"%.1f".format(remH / 10.0)} cm."
                AppLanguage.FR -> "Chutes de ${"%.1f".format(remW / 10.0)}×${"%.1f".format(sh / 10.0)} cm et ${"%.1f".format((packing.cols * packing.pieceWidthMm) / 10.0)}×${"%.1f".format(remH / 10.0)} cm."
                AppLanguage.DE -> "Reststreifen ${"%.1f".format(remW / 10.0)}×${"%.1f".format(sh / 10.0)} cm und ${"%.1f".format((packing.cols * packing.pieceWidthMm) / 10.0)}×${"%.1f".format(remH / 10.0)} cm."
                AppLanguage.PT -> "Sobras de ${"%.1f".format(remW / 10.0)}×${"%.1f".format(sh / 10.0)} cm e ${"%.1f".format((packing.cols * packing.pieceWidthMm) / 10.0)}×${"%.1f".format(remH / 10.0)} cm."
                else -> packing.offcutDescription
            }
            remW >= 10.0 -> when (lang) {
                AppLanguage.EN -> "Side strip leftover: ${"%.1f".format(remW / 10.0)} × ${"%.1f".format(sh / 10.0)} cm."
                AppLanguage.FR -> "Bande latérale restante : ${"%.1f".format(remW / 10.0)} × ${"%.1f".format(sh / 10.0)} cm."
                AppLanguage.DE -> "Seitenstreifen übrig: ${"%.1f".format(remW / 10.0)} × ${"%.1f".format(sh / 10.0)} cm."
                AppLanguage.PT -> "Sobra tira lateral de ${"%.1f".format(remW / 10.0)} × ${"%.1f".format(sh / 10.0)} cm."
                else -> packing.offcutDescription
            }
            remH >= 10.0 -> when (lang) {
                AppLanguage.EN -> "Bottom strip leftover: ${"%.1f".format(sw / 10.0)} × ${"%.1f".format(remH / 10.0)} cm."
                AppLanguage.FR -> "Bande inférieure restante : ${"%.1f".format(sw / 10.0)} × ${"%.1f".format(remH / 10.0)} cm."
                AppLanguage.DE -> "Unterer Streifen übrig: ${"%.1f".format(sw / 10.0)} × ${"%.1f".format(remH / 10.0)} cm."
                AppLanguage.PT -> "Sobra tira inferior de ${"%.1f".format(sw / 10.0)} × ${"%.1f".format(remH / 10.0)} cm."
                else -> packing.offcutDescription
            }
            else -> when (lang) {
                AppLanguage.EN -> "Minimal trim offcuts (${packing.wastePercent}% waste)."
                AppLanguage.FR -> "Chutes minimales (${packing.wastePercent}% perte)."
                AppLanguage.DE -> "Minimaler Verschnitt (${packing.wastePercent}% Abfall)."
                AppLanguage.PT -> "Sobras mínimas de corte (${packing.wastePercent}% desperdício)."
                else -> packing.offcutDescription
            }
        }
        return packing.copy(offcutDescription = offcut)
    }

    fun buildCylinderCutPresets(config: CameraConfig, language: AppLanguage): List<CylinderPaperCutPreset> {
        val raw = PinholeOpticsEngine.buildCylinderCutPresets(config)
        val lang = AppLanguage.resolve(language)
        if (lang == AppLanguage.ES) return raw
        val sheetLabel = DomainLocalizer.standardSheetLabel(config.targetSheet, lang)
        val diameter = config.diameterOrDepthMm.coerceAtLeast(25.0)
        val rimClearance = if (config.heightMm > 60.0) 10.0 else 4.0
        val maxH = (config.heightMm - rimClearance).coerceAtLeast(20.0)
        val stdMaxW = PI * diameter * (280.0 / 360.0)

        return raw.map { preset ->
            val pack = PinholeOpticsEngine.calculateSheetPacking(config.targetSheet, preset.widthMm, preset.heightMm)
            when (preset.id) {
                "half_sheet_a" -> {
                    val hStr = "%.0f".format(preset.heightMm / 10.0)
                    val wStr = "%.0f".format(preset.widthMm / 10.0)
                    val title = when (lang) {
                        AppLanguage.EN -> "${pack.piecesPerSheet}× on $sheetLabel ($hStr×$wStr cm)"
                        AppLanguage.FR -> "${pack.piecesPerSheet}× sur $sheetLabel ($hStr×$wStr cm)"
                        AppLanguage.DE -> "${pack.piecesPerSheet}× auf $sheetLabel ($hStr×$wStr cm)"
                        AppLanguage.PT -> "${pack.piecesPerSheet}× em $sheetLabel ($hStr×$wStr cm)"
                        else -> preset.title
                    }
                    val note = when (lang) {
                        AppLanguage.EN -> "Optimal cut for $sheetLabel: ${pack.piecesPerSheet} photos per sheet (${pack.utilizationPercent}% used, ${pack.wastePercent}% offcut) at ${preset.fovHorizontalDeg}° FOV."
                        AppLanguage.FR -> "Coupe optimale pour $sheetLabel : ${pack.piecesPerSheet} photos/feuille (${pack.utilizationPercent}% utile, ${pack.wastePercent}% chute) à ${preset.fovHorizontalDeg}° FOV."
                        AppLanguage.DE -> "Optimaler Schnitt für $sheetLabel: ${pack.piecesPerSheet} Fotos/Blatt (${pack.utilizationPercent}% genutzt, ${pack.wastePercent}% Rest) bei ${preset.fovHorizontalDeg}° FOV."
                        AppLanguage.PT -> "Corte ótimo para $sheetLabel: ${pack.piecesPerSheet} fotos/folha (${pack.utilizationPercent}% uso, ${pack.wastePercent}% sobra) com ${preset.fovHorizontalDeg}° FOV."
                        else -> preset.note
                    }
                    preset.copy(title = title, note = note)
                }
                "classic_9x14" -> {
                    val title = when (lang) {
                        AppLanguage.EN -> "Classic 9×14 cm"
                        AppLanguage.FR -> "Classique 9×14 cm"
                        AppLanguage.DE -> "Klassisch 9×14 cm"
                        AppLanguage.PT -> "Clássico 9×14 cm"
                        else -> preset.title
                    }
                    val note = when (lang) {
                        AppLanguage.EN -> "Fits straight wall of 330 ml can (${preset.fovHorizontalDeg}° FOV). On $sheetLabel: ${pack.piecesPerSheet} pc (${pack.utilizationPercent}% used)."
                        AppLanguage.FR -> "Convient à la paroi droite d'une canette 330 ml (${preset.fovHorizontalDeg}° FOV). Sur $sheetLabel : ${pack.piecesPerSheet} pc (${pack.utilizationPercent}%)."
                        AppLanguage.DE -> "Passt an die Wand einer 330-ml-Dose (${preset.fovHorizontalDeg}° FOV). Auf $sheetLabel: ${pack.piecesPerSheet} Stk (${pack.utilizationPercent}%)."
                        AppLanguage.PT -> "Encaixa na parede reta da lata 330 ml (${preset.fovHorizontalDeg}° FOV). Em $sheetLabel: ${pack.piecesPerSheet} un (${pack.utilizationPercent}%)."
                        else -> preset.note
                    }
                    preset.copy(title = title, note = note)
                }
                "panoramic_strips" -> {
                    val hStr = "%.1f".format(preset.heightMm / 10.0)
                    val wStr = "%.1f".format(preset.widthMm / 10.0)
                    val title = when (lang) {
                        AppLanguage.EN -> "${pack.piecesPerSheet}× strips ($hStr×$wStr cm)"
                        AppLanguage.FR -> "${pack.piecesPerSheet}× bandes ($hStr×$wStr cm)"
                        AppLanguage.DE -> "${pack.piecesPerSheet}× Streifen ($hStr×$wStr cm)"
                        AppLanguage.PT -> "${pack.piecesPerSheet}× tiras ($hStr×$wStr cm)"
                        else -> preset.title
                    }
                    val note = when (lang) {
                        AppLanguage.EN -> "2 panoramic strips per $sheetLabel sheet (${pack.utilizationPercent}% used) keeping ${preset.fovHorizontalDeg}° horizontal FOV."
                        AppLanguage.FR -> "2 bandes panoramiques par feuille $sheetLabel (${pack.utilizationPercent}% utile) avec ${preset.fovHorizontalDeg}° FOV horizontal."
                        AppLanguage.DE -> "2 Panoramastreifen pro $sheetLabel-Blatt (${pack.utilizationPercent}% genutzt) bei ${preset.fovHorizontalDeg}° FOV."
                        AppLanguage.PT -> "2 tiras panorâmicas por folha $sheetLabel (${pack.utilizationPercent}% uso) mantendo ${preset.fovHorizontalDeg}° FOV horizontal."
                        else -> preset.note
                    }
                    preset.copy(title = title, note = note)
                }
                else -> {
                    val wStr = "%.1f".format(stdMaxW / 10.0)
                    val hStr = "%.1f".format(maxH / 10.0)
                    val title = when (lang) {
                        AppLanguage.EN -> "Max can ($wStr×$hStr cm)"
                        AppLanguage.FR -> "Max boîtier ($wStr×$hStr cm)"
                        AppLanguage.DE -> "Max Dose ($wStr×$hStr cm)"
                        AppLanguage.PT -> "Máximo lata ($wStr×$hStr cm)"
                        else -> preset.title
                    }
                    val note = when (lang) {
                        AppLanguage.EN -> "Full interior height and 280° arc (140° FOV). On $sheetLabel: ${pack.piecesPerSheet} pc (${pack.utilizationPercent}% used, ${pack.wastePercent}% offcut)."
                        AppLanguage.FR -> "Hauteur interne maximale et arc de 280° (140° FOV). Sur $sheetLabel : ${pack.piecesPerSheet} pc (${pack.utilizationPercent}% utile, ${pack.wastePercent}% chute)."
                        AppLanguage.DE -> "Volle Innenhöhe und 280°-Bogen (140° FOV). Auf $sheetLabel: ${pack.piecesPerSheet} Stk (${pack.utilizationPercent}% genutzt, ${pack.wastePercent}% Rest)."
                        AppLanguage.PT -> "Altura interior máxima e arco de 280° (140° FOV). Em $sheetLabel: ${pack.piecesPerSheet} un (${pack.utilizationPercent}% uso, ${pack.wastePercent}% sobra)."
                        else -> preset.note
                    }
                    preset.copy(title = title, note = note)
                }
            }
        }
    }

    fun localizeCoverage(coverage: SolarCoverageStats, isNorth: Boolean, language: AppLanguage): SolarCoverageStats {
        val lang = AppLanguage.resolve(language)
        if (lang == AppLanguage.ES) return coverage
        val pct = coverage.percentInsideFrame
        val noSunSamples = coverage.framingMessage.startsWith("El sol no entra")
        val msg = when {
            noSunSamples -> when (lang) {
                AppLanguage.EN -> "Sun is outside the frame. Aim toward ${if (isNorth) "South (180°)" else "North (0°)"}."
                AppLanguage.FR -> "Le soleil n'entre pas dans le cadre. Orientez vers ${if (isNorth) "le Sud (180°)" else "le Nord (0°)"}."
                AppLanguage.DE -> "Sonne außerhalb des Bildausschnitts. Richtung ${if (isNorth) "Süden (180°)" else "Norden (0°)"} ausrichten."
                AppLanguage.PT -> "O sol não entra no enquadramento. Aponte para ${if (isNorth) "Sul (180°)" else "Norte (0°)"}."
                else -> coverage.framingMessage
            }
            coverage.clipsTop && coverage.clipsBottom -> when (lang) {
                AppLanguage.EN -> "Trails exceed paper height. Use taller paper or shorter focal length."
                AppLanguage.FR -> "Les traces dépassent la hauteur du papier. Augmentez la hauteur ou réduisez la focale."
                AppLanguage.DE -> "Sonnenbahnen überschreiten die Papierhöhe. Größeres Papier oder kürzere Brennweite wählen."
                AppLanguage.PT -> "Os rastos excedem a altura do papel. Use maior altura ou menor focal."
                else -> coverage.framingMessage
            }
            coverage.clipsTop -> when (lang) {
                AppLanguage.EN -> "Upper trails clipped. Increase vertical tilt (+5° to +15°)."
                AppLanguage.FR -> "Traces supérieures coupées. Augmentez l'inclinaison verticale (+5° à +15°)."
                AppLanguage.DE -> "Obere Bahnen abgeschnitten. Neigung nach oben erhöhen (+5° bis +15°)."
                AppLanguage.PT -> "Rastos superiores cortados. Aumente a inclinação vertical (+5° a +15°)."
                else -> coverage.framingMessage
            }
            coverage.clipsBottom -> when (lang) {
                AppLanguage.EN -> "Lower trails clipped. Reduce tilt slightly."
                AppLanguage.FR -> "Traces inférieures coupées. Réduisez légèrement l'inclinaison."
                AppLanguage.DE -> "Untere Bahnen abgeschnitten. Neigung leicht verringern."
                AppLanguage.PT -> "Rastos inferiores cortados. Reduza ligeiramente a inclinação."
                else -> coverage.framingMessage
            }
            pct >= 85 -> when (lang) {
                AppLanguage.EN -> "Optimal framing: $pct% of trails inside the paper."
                AppLanguage.FR -> "Cadrage optimal : $pct% des traces dans le papier."
                AppLanguage.DE -> "Optimaler Bildausschnitt: $pct% der Bahnen auf dem Papier."
                AppLanguage.PT -> "Enquadramento ótimo: $pct% dos rastos dentro do papel."
                else -> coverage.framingMessage
            }
            else -> when (lang) {
                AppLanguage.EN -> "$pct% coverage. Adjust azimuth or tilt."
                AppLanguage.FR -> "Couverture de $pct%. Ajustez l'azimut ou l'inclinaison."
                AppLanguage.DE -> "$pct% Abdeckung. Azimut oder Neigung anpassen."
                AppLanguage.PT -> "Cobertura de $pct%. Ajuste o azimute ou a inclinação."
                else -> coverage.framingMessage
            }
        }
        return coverage.copy(framingMessage = msg)
    }
}
