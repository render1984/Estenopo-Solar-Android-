package com.example.i18n

import com.example.domain.AstronomicalWindowType
import com.example.domain.CaptureBoundaryPreset
import com.example.domain.CaptureDurationOffsetPreset
import com.example.domain.ContainerGeometry
import com.example.domain.LocationClimatology
import com.example.domain.MonthlyClimateStat
import com.example.domain.PaperType
import com.example.domain.SolarAstronomyEngine
import com.example.domain.StandardDarkroomSheet
import com.example.domain.WindowClimateSummary
import kotlin.math.abs
import kotlin.math.roundToInt

object DomainLocalizer {

    private val monthDays = intArrayOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)

    fun formatDayOfYear(dayOfYear: Int, language: AppLanguage): String {
        val months = stringsFor(language).monthNamesShort
        var remaining = ((dayOfYear - 1) % 365 + 365) % 365 + 1
        for (i in monthDays.indices) {
            if (remaining <= monthDays[i]) {
                return "$remaining ${months[i]}"
            }
            remaining -= monthDays[i]
        }
        return "31 ${months.last()}"
    }

    fun compassShortLabel(azimuthDeg: Double, strings: AppStrings): String {
        val dirs = strings.compassEight
        val norm = ((azimuthDeg % 360.0) + 360.0) % 360.0
        val idx = ((norm + 22.5) / 45.0).toInt() % 8
        return dirs[idx]
    }

    fun geometryLabel(geometry: ContainerGeometry, language: AppLanguage): String {
        val lang = AppLanguage.resolve(language)
        return when (geometry) {
            ContainerGeometry.CYLINDER -> when (lang) {
                AppLanguage.ES -> "Cilíndrica"
                AppLanguage.EN -> "Cylindrical"
                AppLanguage.FR -> "Cylindrique"
                AppLanguage.DE -> "Zylindrisch"
                AppLanguage.PT -> "Cilíndrica"
                else -> "Cylindrical"
            }
            ContainerGeometry.FLAT_BOX -> when (lang) {
                AppLanguage.ES -> "Caja plana"
                AppLanguage.EN -> "Flat box"
                AppLanguage.FR -> "Boîte plate"
                AppLanguage.DE -> "Flache Box"
                AppLanguage.PT -> "Caixa plana"
                else -> "Flat box"
            }
        }
    }

    fun paperDisplayName(paper: PaperType, language: AppLanguage): String {
        val lang = AppLanguage.resolve(language)
        return when (paper) {
            PaperType.FOMASPEED_PAN_N_312 -> when (lang) {
                AppLanguage.ES -> "Fomaspeed Pan N 312 (Papel RC)"
                AppLanguage.EN -> "Fomaspeed Pan N 312 (RC Paper)"
                AppLanguage.FR -> "Fomaspeed Pan N 312 (Papier RC)"
                AppLanguage.DE -> "Fomaspeed Pan N 312 (RC-Papier)"
                AppLanguage.PT -> "Fomaspeed Pan N 312 (Papel RC)"
                else -> paper.displayName
            }
            PaperType.ILFORD_MG_RC -> paper.displayName
            PaperType.FOMASPEED_VARIANT -> paper.displayName
            PaperType.ADOX_MCC -> when (lang) {
                AppLanguage.ES -> "Adox MCC / Baritado FB"
                AppLanguage.EN -> "Adox MCC / Fiber Base FB"
                AppLanguage.FR -> "Adox MCC / Baryté FB"
                AppLanguage.DE -> "Adox MCC / Baryt FB"
                AppLanguage.PT -> "Adox MCC / Baritado FB"
                else -> paper.displayName
            }
            PaperType.KENTMERE_VC -> paper.displayName
            PaperType.FILM_BW_100 -> when (lang) {
                AppLanguage.ES -> "Película B&N (ISO 100)"
                AppLanguage.EN -> "B&W Film (ISO 100)"
                AppLanguage.FR -> "Film N&B (ISO 100)"
                AppLanguage.DE -> "S/W-Film (ISO 100)"
                AppLanguage.PT -> "Película P&B (ISO 100)"
                else -> paper.displayName
            }
        }
    }

    fun paperShortName(paper: PaperType, language: AppLanguage): String {
        if (paper != PaperType.FILM_BW_100) return paper.shortName
        return when (AppLanguage.resolve(language)) {
            AppLanguage.ES -> "Película B&N 100"
            AppLanguage.EN -> "B&W Film 100"
            AppLanguage.FR -> "Film N&B 100"
            AppLanguage.DE -> "S/W Film 100"
            AppLanguage.PT -> "Película P&B 100"
            else -> paper.shortName
        }
    }

    fun paperSurfaceFinish(paper: PaperType, language: AppLanguage): String {
        val lang = AppLanguage.resolve(language)
        return when (paper) {
            PaperType.FOMASPEED_PAN_N_312 -> when (lang) {
                AppLanguage.ES -> "RC Mate (N 312)"
                AppLanguage.EN -> "RC Matte (N 312)"
                AppLanguage.FR -> "RC Mat (N 312)"
                AppLanguage.DE -> "RC Matt (N 312)"
                AppLanguage.PT -> "RC Mate (N 312)"
                else -> paper.visualProfile.surfaceFinish
            }
            PaperType.ILFORD_MG_RC -> when (lang) {
                AppLanguage.ES -> "RC Brillo / Perla"
                AppLanguage.EN -> "RC Glossy / Pearl"
                AppLanguage.FR -> "RC Brillant / Perlé"
                AppLanguage.DE -> "RC Glänzend / Perl"
                AppLanguage.PT -> "RC Brilho / Pérola"
                else -> paper.visualProfile.surfaceFinish
            }
            PaperType.FOMASPEED_VARIANT -> when (lang) {
                AppLanguage.ES -> "RC Brillo (311)"
                AppLanguage.EN -> "RC Glossy (311)"
                AppLanguage.FR -> "RC Brillant (311)"
                AppLanguage.DE -> "RC Glänzend (311)"
                AppLanguage.PT -> "RC Brilho (311)"
                else -> paper.visualProfile.surfaceFinish
            }
            PaperType.ADOX_MCC -> when (lang) {
                AppLanguage.ES -> "Fibra Baritada (FB)"
                AppLanguage.EN -> "Fiber Base (FB)"
                AppLanguage.FR -> "Fibre Barytée (FB)"
                AppLanguage.DE -> "Barytpapier (FB)"
                AppLanguage.PT -> "Fibra Baritada (FB)"
                else -> paper.visualProfile.surfaceFinish
            }
            PaperType.KENTMERE_VC -> when (lang) {
                AppLanguage.ES -> "RC Brillo / Satinado"
                AppLanguage.EN -> "RC Glossy / Satin"
                AppLanguage.FR -> "RC Brillant / Satiné"
                AppLanguage.DE -> "RC Glänzend / Seidenmatt"
                AppLanguage.PT -> "RC Brilho / Acetinado"
                else -> paper.visualProfile.surfaceFinish
            }
            PaperType.FILM_BW_100 -> when (lang) {
                AppLanguage.ES -> "Negativo B&N ISO 100"
                AppLanguage.EN -> "B&W Negative ISO 100"
                AppLanguage.FR -> "Négatif N&B ISO 100"
                AppLanguage.DE -> "S/W-Negativ ISO 100"
                AppLanguage.PT -> "Negativo P&B ISO 100"
                else -> paper.visualProfile.surfaceFinish
            }
        }
    }

    fun paperSolargraphyNote(paper: PaperType, language: AppLanguage): String {
        val lang = AppLanguage.resolve(language)
        return when (paper) {
            PaperType.FOMASPEED_PAN_N_312 -> when (lang) {
                AppLanguage.ES -> paper.solargraphyNote
                AppLanguage.EN -> "Normal-contrast matte RC paper (N 312): velvety petrol-blue sky, magenta-copper highlights, and soft amber trails without glare."
                AppLanguage.FR -> "Papier RC mat à contraste normal (N 312) : ciel bleu pétrole velouté, reflets cuivre-magenta et traces ambre sans reflets."
                AppLanguage.DE -> "Mattes RC-Papier mit normalem Kontrast (N 312): samtiger Petrolhimmel, Kupfer-Magenta-Töne und weiche Bernsteinbahnen ohne Reflexe."
                AppLanguage.PT -> "Papel RC mate de contraste normal (N 312): céu azul-petróleo aveludado, reflexos cobre-magenta e rastos âmbar suaves sem brilhos."
                else -> paper.solargraphyNote
            }
            PaperType.ILFORD_MG_RC -> when (lang) {
                AppLanguage.ES -> paper.solargraphyNote
                AppLanguage.EN -> "Gold standard for solargraphy: deep cobalt-blue sky, bright golden trails, and high moisture resistance."
                AppLanguage.FR -> "Référence absolue en solarigraphie : ciel bleu cobalt profond, traces dorées lumineuses et forte résistance à l'humidité."
                AppLanguage.DE -> "Goldstandard der Solarigrafie: tiefes Kobaltblau, leuchtend goldene Bahnen und hohe Feuchtigkeitsbeständigkeit."
                AppLanguage.PT -> "Padrão de ouro na solarigrafia: céu azul-cobalto profundo, rastos dourados brilhantes e grande resistência à humidade."
                else -> paper.solargraphyNote
            }
            PaperType.FOMASPEED_VARIANT -> when (lang) {
                AppLanguage.ES -> paper.solargraphyNote
                AppLanguage.EN -> "Wide latitude and rich cyan-turquoise gradients with warm copper solarization over 1 to 6 month exposures."
                AppLanguage.FR -> "Grande latitude et dégradés cyan-turquoise intenses avec solarisation cuivre chaleureuse sur 1 à 6 mois."
                AppLanguage.DE -> "Hoher Belichtungsspielraum und intensive Cyan-Türkis-Verläufe mit warmer Kupfersolarisation über 1 bis 6 Monate."
                AppLanguage.PT -> "Grande latitude e degradês ciano-turquesa intensos com solarização cobre quente em exposições de 1 a 6 meses."
                else -> paper.solargraphyNote
            }
            PaperType.ADOX_MCC -> when (lang) {
                AppLanguage.ES -> paper.solargraphyNote
                AppLanguage.EN -> "High-contrast fiber-base baryta support with deep blacks. Sharp results for 3 to 6 month exposures."
                AppLanguage.FR -> "Support fibre baryté à haut contraste et noirs profonds. Excellente netteté sur 3 à 6 mois."
                AppLanguage.DE -> "Kontrastreiches Baryt-Faserpapier mit tiefen Schwärzen. Hervorragende Schärfe bei 3 bis 6 Monaten."
                AppLanguage.PT -> "Suporte de fibra baritada de alto contraste e pretos profundos. Excelente nitidez em exposições de 3 a 6 meses."
                else -> paper.solargraphyNote
            }
            PaperType.KENTMERE_VC -> when (lang) {
                AppLanguage.ES -> paper.solargraphyNote
                AppLanguage.EN -> "Versatile, budget-friendly RC paper with cool steel-blue tones and bright arcs, ideal for 1 week to 3 month tests."
                AppLanguage.FR -> "Papier RC polyvalent et économique aux tons bleu acier froids et arcs clairs, idéal de 1 semaine à 3 mois."
                AppLanguage.DE -> "Vielseitiges RC-Papier mit kühlen Stahlblautönen und klaren Bögen, ideal für Tests von 1 Woche bis 3 Monaten."
                AppLanguage.PT -> "Papel RC versátil e económico com tons azul-aço frios e arcos claros, ideal para testes de 1 semana a 3 meses."
                else -> paper.solargraphyNote
            }
            PaperType.FILM_BW_100 -> when (lang) {
                AppLanguage.ES -> paper.solargraphyNote
                AppLanguage.EN -> "Fast monochrome emulsion for daylight pinhole photography (multi-week exposures severely overexpose with strong halation)."
                AppLanguage.FR -> "Émulsion monochrome rapide pour sténopé diurne (surexpose fortement avec fort halo sur plusieurs semaines)."
                AppLanguage.DE -> "Empfindliche S/W-Emulsion für Tageslicht-Lochkameras (überbelichtet bei Wochen-Exposition stark mit Lichthöfen)."
                AppLanguage.PT -> "Emulsão monocromática rápida para fotografia estenopeica diurna (semanas de exposição sobreaquecem com forte halação)."
                else -> paper.solargraphyNote
            }
        }
    }

    fun containerPresetName(presetId: String, fallbackName: String, language: AppLanguage): String {
        val lang = AppLanguage.resolve(language)
        if (lang == AppLanguage.ES) return fallbackName
        return when (presetId) {
            "soda_330" -> when (lang) {
                AppLanguage.EN -> "Soda can 330 ml"
                AppLanguage.FR -> "Canette soda 330 ml"
                AppLanguage.DE -> "Limodose 330 ml"
                AppLanguage.PT -> "Lata refrigerante 330 ml"
                else -> fallbackName
            }
            "beer_500" -> when (lang) {
                AppLanguage.EN -> "Tall can 500 ml"
                AppLanguage.FR -> "Grande canette 500 ml"
                AppLanguage.DE -> "Hohe Dose 500 ml"
                AppLanguage.PT -> "Lata alta 500 ml"
                else -> fallbackName
            }
            "can_473" -> when (lang) {
                AppLanguage.EN -> "473 ml Can (16 oz)"
                AppLanguage.FR -> "Canette 473 ml (16 oz)"
                AppLanguage.DE -> "Dose 473 ml (16 oz)"
                AppLanguage.PT -> "Lata 473 ml (16 oz)"
                else -> fallbackName
            }
            "sleek_330" -> when (lang) {
                AppLanguage.EN -> "Sleek can 330 ml"
                AppLanguage.FR -> "Canette Sleek 330 ml"
                AppLanguage.DE -> "Sleek-Dose 330 ml"
                AppLanguage.PT -> "Lata Sleek 330 ml"
                else -> fallbackName
            }
            "pringles_tube" -> when (lang) {
                AppLanguage.EN -> "Pringles tube"
                AppLanguage.FR -> "Tube Pringles"
                AppLanguage.DE -> "Pringles-Röhre"
                AppLanguage.PT -> "Tubo Pringles"
                else -> fallbackName
            }
            "coffee_tin" -> when (lang) {
                AppLanguage.EN -> "Coffee / cocoa tin"
                AppLanguage.FR -> "Boîte café / cacao"
                AppLanguage.DE -> "Kaffee- / Kakaodose"
                AppLanguage.PT -> "Lata café / cacau"
                else -> fallbackName
            }
            "matchbox_35" -> when (lang) {
                AppLanguage.EN -> "Matchbox"
                AppLanguage.FR -> "Boîte d'allumettes"
                AppLanguage.DE -> "Streichholzschachtel"
                AppLanguage.PT -> "Caixa de fósforos"
                else -> fallbackName
            }
            "box_10x15" -> when (lang) {
                AppLanguage.EN -> "Postal box 10×15 cm"
                AppLanguage.FR -> "Boîte postale 10×15 cm"
                AppLanguage.DE -> "Postbox 10×15 cm"
                AppLanguage.PT -> "Caixa postal 10×15 cm"
                else -> fallbackName
            }
            "shoebox_4x5" -> when (lang) {
                AppLanguage.EN -> "Shoebox 4×5\""
                AppLanguage.FR -> "Boîte à chaussures 4×5\""
                AppLanguage.DE -> "Schuhkarton 4×5\""
                AppLanguage.PT -> "Caixa sapatos 4×5\""
                else -> fallbackName
            }
            "custom" -> when (lang) {
                AppLanguage.EN -> "Custom"
                AppLanguage.FR -> "Personnalisée"
                AppLanguage.DE -> "Benutzerdefiniert"
                AppLanguage.PT -> "Personalizada"
                else -> fallbackName
            }
            else -> fallbackName
        }
    }

    fun containerPresetSubtitle(presetId: String, fallbackSubtitle: String, language: AppLanguage): String {
        val lang = AppLanguage.resolve(language)
        if (lang == AppLanguage.ES) return fallbackSubtitle
        return when (presetId) {
            "soda_330" -> "EU · Ø 66 × 115 mm"
            "beer_500" -> when (lang) {
                AppLanguage.EN -> "Beer · Ø 66 × 168 mm"
                AppLanguage.FR -> "Bière · Ø 66 × 168 mm"
                AppLanguage.DE -> "Bier · Ø 66 × 168 mm"
                AppLanguage.PT -> "Cerveja · Ø 66 × 168 mm"
                else -> fallbackSubtitle
            }
            "can_473" -> "US · Ø 66 × 157 mm"
            "sleek_330" -> when (lang) {
                AppLanguage.EN -> "Slim · Ø 58 × 146 mm"
                AppLanguage.FR -> "Fine · Ø 58 × 146 mm"
                AppLanguage.DE -> "Schmal · Ø 58 × 146 mm"
                AppLanguage.PT -> "Fina · Ø 58 × 146 mm"
                else -> fallbackSubtitle
            }
            "pringles_tube" -> when (lang) {
                AppLanguage.EN -> "Cylinder · Ø 75 × 230 mm"
                AppLanguage.FR -> "Cylindre · Ø 75 × 230 mm"
                AppLanguage.DE -> "Zylinder · Ø 75 × 230 mm"
                AppLanguage.PT -> "Cilindro · Ø 75 × 230 mm"
                else -> fallbackSubtitle
            }
            "coffee_tin" -> when (lang) {
                AppLanguage.EN -> "Wide · Ø 100 × 130 mm"
                AppLanguage.FR -> "Large · Ø 100 × 130 mm"
                AppLanguage.DE -> "Breit · Ø 100 × 130 mm"
                AppLanguage.PT -> "Largo · Ø 100 × 130 mm"
                else -> fallbackSubtitle
            }
            "matchbox_35" -> when (lang) {
                AppLanguage.EN -> "Flat · 25 × 36 × 24 mm"
                AppLanguage.FR -> "Plate · 25 × 36 × 24 mm"
                AppLanguage.DE -> "Flach · 25 × 36 × 24 mm"
                AppLanguage.PT -> "Plana · 25 × 36 × 24 mm"
                else -> fallbackSubtitle
            }
            "box_10x15" -> when (lang) {
                AppLanguage.EN -> "Flat · Depth 75 mm"
                AppLanguage.FR -> "Plate · Prof. 75 mm"
                AppLanguage.DE -> "Flach · Tiefe 75 mm"
                AppLanguage.PT -> "Plana · Prof. 75 mm"
                else -> fallbackSubtitle
            }
            "shoebox_4x5" -> when (lang) {
                AppLanguage.EN -> "Flat · Depth 110 mm"
                AppLanguage.FR -> "Plate · Prof. 110 mm"
                AppLanguage.DE -> "Flach · Tiefe 110 mm"
                AppLanguage.PT -> "Plana · Prof. 110 mm"
                else -> fallbackSubtitle
            }
            "custom" -> when (lang) {
                AppLanguage.EN -> "Free manual sizing"
                AppLanguage.FR -> "Dimensions manuelles"
                AppLanguage.DE -> "Manuelle Maße"
                AppLanguage.PT -> "Medida manual livre"
                else -> fallbackSubtitle
            }
            else -> fallbackSubtitle
        }
    }

    fun standardSheetLabel(sheet: StandardDarkroomSheet, language: AppLanguage): String {
        if (sheet == StandardDarkroomSheet.SHEET_5X7 && AppLanguage.resolve(language) == AppLanguage.EN) {
            return "5×7\" (12.7×17.8)"
        }
        return sheet.label
    }

    fun windowDisplayName(type: AstronomicalWindowType, language: AppLanguage): String {
        val lang = AppLanguage.resolve(language)
        return when (type) {
            AstronomicalWindowType.SOLSTICE_TO_SOLSTICE -> when (lang) {
                AppLanguage.ES -> type.displayName
                AppLanguage.EN -> "Solstice to Solstice (6 months)"
                AppLanguage.FR -> "Solstice à Solstice (6 mois)"
                AppLanguage.DE -> "Sonnenwende zu Sonnenwende (6 Mon.)"
                AppLanguage.PT -> "Solstício a Solstício (6 meses)"
                else -> type.displayName
            }
            AstronomicalWindowType.EQUINOX_TO_SOLSTICE -> when (lang) {
                AppLanguage.ES -> type.displayName
                AppLanguage.EN -> "Equinox to Solstice (3 months)"
                AppLanguage.FR -> "Équinoxe à Solstice (3 mois)"
                AppLanguage.DE -> "Tagundnachtgleiche zu Sonnenwende (3 Mon.)"
                AppLanguage.PT -> "Equinócio a Solstício (3 meses)"
                else -> type.displayName
            }
            AstronomicalWindowType.SUMMER_SOLSTICE -> when (lang) {
                AppLanguage.ES -> type.displayName
                AppLanguage.EN -> "Summer Solstice Window"
                AppLanguage.FR -> "Fenêtre Solstice d'Été"
                AppLanguage.DE -> "Sommersonnenwende-Fenster"
                AppLanguage.PT -> "Janela Solstício de Verão"
                else -> type.displayName
            }
            AstronomicalWindowType.WINTER_SOLSTICE -> when (lang) {
                AppLanguage.ES -> type.displayName
                AppLanguage.EN -> "Winter Solstice Window"
                AppLanguage.FR -> "Fenêtre Solstice d'Hiver"
                AppLanguage.DE -> "Wintersonnenwende-Fenster"
                AppLanguage.PT -> "Janela Solstício de Inverno"
                else -> type.displayName
            }
            AstronomicalWindowType.SPRING_EQUINOX -> when (lang) {
                AppLanguage.ES -> type.displayName
                AppLanguage.EN -> "Spring Equinox Window"
                AppLanguage.FR -> "Fenêtre Équinoxe Printemps"
                AppLanguage.DE -> "Frühlings-Äquinoktium-Fenster"
                AppLanguage.PT -> "Janela Equinócio Primavera"
                else -> type.displayName
            }
            AstronomicalWindowType.AUTUMN_EQUINOX -> when (lang) {
                AppLanguage.ES -> type.displayName
                AppLanguage.EN -> "Autumn Equinox Window"
                AppLanguage.FR -> "Fenêtre Équinoxe Automne"
                AppLanguage.DE -> "Herbst-Äquinoktium-Fenster"
                AppLanguage.PT -> "Janela Equinócio Outono"
                else -> type.displayName
            }
            AstronomicalWindowType.EXPRESS_WEEK -> when (lang) {
                AppLanguage.ES -> type.displayName
                AppLanguage.EN -> "Express Solargraphy (7 days)"
                AppLanguage.FR -> "Solarigraphie Express (7 jours)"
                AppLanguage.DE -> "Express-Solarigrafie (7 Tage)"
                AppLanguage.PT -> "Solarigrafia Express (7 dias)"
                else -> type.displayName
            }
            AstronomicalWindowType.FULL_YEAR -> when (lang) {
                AppLanguage.ES -> type.displayName
                AppLanguage.EN -> "Full Year (365 days)"
                AppLanguage.FR -> "Année Complète (365 jours)"
                AppLanguage.DE -> "Ganzes Jahr (365 Tage)"
                AppLanguage.PT -> "Ano Completo (365 dias)"
                else -> type.displayName
            }
            AstronomicalWindowType.CUSTOM -> when (lang) {
                AppLanguage.ES -> type.displayName
                AppLanguage.EN -> "Custom range"
                AppLanguage.FR -> "Plage personnalisée"
                AppLanguage.DE -> "Benutzerdefinierter Bereich"
                AppLanguage.PT -> "Intervalo personalizado"
                else -> type.displayName
            }
        }
    }

    fun windowShortLabel(type: AstronomicalWindowType, language: AppLanguage): String {
        val lang = AppLanguage.resolve(language)
        return when (type) {
            AstronomicalWindowType.SOLSTICE_TO_SOLSTICE -> when (lang) {
                AppLanguage.ES -> "6 meses"; AppLanguage.EN -> "6 months"; AppLanguage.FR -> "6 mois"; AppLanguage.DE -> "6 Monate"; AppLanguage.PT -> "6 meses"; else -> "6 months"
            }
            AstronomicalWindowType.EQUINOX_TO_SOLSTICE -> when (lang) {
                AppLanguage.ES -> "3 meses"; AppLanguage.EN -> "3 months"; AppLanguage.FR -> "3 mois"; AppLanguage.DE -> "3 Monate"; AppLanguage.PT -> "3 meses"; else -> "3 months"
            }
            AstronomicalWindowType.SUMMER_SOLSTICE -> when (lang) {
                AppLanguage.ES -> "Solst. Verano"; AppLanguage.EN -> "Summer Solst."; AppLanguage.FR -> "Solst. Été"; AppLanguage.DE -> "Sommersolst."; AppLanguage.PT -> "Solst. Verão"; else -> "Summer Solst."
            }
            AstronomicalWindowType.WINTER_SOLSTICE -> when (lang) {
                AppLanguage.ES -> "Solst. Invierno"; AppLanguage.EN -> "Winter Solst."; AppLanguage.FR -> "Solst. Hiver"; AppLanguage.DE -> "Wintersolst."; AppLanguage.PT -> "Solst. Inverno"; else -> "Winter Solst."
            }
            AstronomicalWindowType.SPRING_EQUINOX -> when (lang) {
                AppLanguage.ES -> "Eq. Primavera"; AppLanguage.EN -> "Spring Eq."; AppLanguage.FR -> "Éq. Printemps"; AppLanguage.DE -> "Frühlingsäq."; AppLanguage.PT -> "Eq. Primavera"; else -> "Spring Eq."
            }
            AstronomicalWindowType.AUTUMN_EQUINOX -> when (lang) {
                AppLanguage.ES -> "Eq. Otoño"; AppLanguage.EN -> "Autumn Eq."; AppLanguage.FR -> "Éq. Automne"; AppLanguage.DE -> "Herbstäq."; AppLanguage.PT -> "Eq. Outono"; else -> "Autumn Eq."
            }
            AstronomicalWindowType.EXPRESS_WEEK -> when (lang) {
                AppLanguage.ES -> "7 días"; AppLanguage.EN -> "7 days"; AppLanguage.FR -> "7 jours"; AppLanguage.DE -> "7 Tage"; AppLanguage.PT -> "7 dias"; else -> "7 days"
            }
            AstronomicalWindowType.FULL_YEAR -> when (lang) {
                AppLanguage.ES -> "1 año"; AppLanguage.EN -> "1 year"; AppLanguage.FR -> "1 an"; AppLanguage.DE -> "1 Jahr"; AppLanguage.PT -> "1 ano"; else -> "1 year"
            }
            AstronomicalWindowType.CUSTOM -> when (lang) {
                AppLanguage.ES -> "Personalizado"; AppLanguage.EN -> "Custom"; AppLanguage.FR -> "Personnalisé"; AppLanguage.DE -> "Manuell"; AppLanguage.PT -> "Personalizado"; else -> "Custom"
            }
        }
    }

    fun boundaryPresetLabel(preset: CaptureBoundaryPreset, language: AppLanguage): String {
        val lang = AppLanguage.resolve(language)
        return when (preset) {
            CaptureBoundaryPreset.TODAY -> when (lang) {
                AppLanguage.ES -> "Hoy"; AppLanguage.EN -> "Today"; AppLanguage.FR -> "Auj."; AppLanguage.DE -> "Heute"; AppLanguage.PT -> "Hoje"; else -> "Today"
            }
            CaptureBoundaryPreset.JAN_1 -> "1 ${stringsFor(lang).monthNamesShort[0]}"
            CaptureBoundaryPreset.MARCH_EQUINOX -> "20 ${stringsFor(lang).monthNamesShort[2]} (Eq.)"
            CaptureBoundaryPreset.JUNE_SOLSTICE -> "21 ${stringsFor(lang).monthNamesShort[5]} (${stringsFor(lang).shortSummer})"
            CaptureBoundaryPreset.SEPT_EQUINOX -> "22 ${stringsFor(lang).monthNamesShort[8]} (Eq.)"
            CaptureBoundaryPreset.DEC_SOLSTICE -> "21 ${stringsFor(lang).monthNamesShort[11]} (${stringsFor(lang).shortWinter})"
        }
    }

    fun durationOffsetLabel(preset: CaptureDurationOffsetPreset, language: AppLanguage): String {
        val lang = AppLanguage.resolve(language)
        return when (preset) {
            CaptureDurationOffsetPreset.PLUS_7D -> when (lang) {
                AppLanguage.ES -> "+7 días"; AppLanguage.EN -> "+7 days"; AppLanguage.FR -> "+7 jours"; AppLanguage.DE -> "+7 Tage"; AppLanguage.PT -> "+7 dias"; else -> "+7 days"
            }
            CaptureDurationOffsetPreset.PLUS_1M -> when (lang) {
                AppLanguage.ES -> "+1 mes"; AppLanguage.EN -> "+1 month"; AppLanguage.FR -> "+1 mois"; AppLanguage.DE -> "+1 Monat"; AppLanguage.PT -> "+1 mês"; else -> "+1 month"
            }
            CaptureDurationOffsetPreset.PLUS_3M -> when (lang) {
                AppLanguage.ES -> "+3 meses"; AppLanguage.EN -> "+3 months"; AppLanguage.FR -> "+3 mois"; AppLanguage.DE -> "+3 Monate"; AppLanguage.PT -> "+3 meses"; else -> "+3 months"
            }
            CaptureDurationOffsetPreset.PLUS_6M -> when (lang) {
                AppLanguage.ES -> "+6 meses"; AppLanguage.EN -> "+6 months"; AppLanguage.FR -> "+6 mois"; AppLanguage.DE -> "+6 Monate"; AppLanguage.PT -> "+6 meses"; else -> "+6 months"
            }
        }
    }

    fun hemisphereLabel(isNorth: Boolean, language: AppLanguage): String {
        val lang = AppLanguage.resolve(language)
        return if (isNorth) {
            when (lang) {
                AppLanguage.ES -> "Hemisferio Norte"
                AppLanguage.EN -> "Northern Hemisphere"
                AppLanguage.FR -> "Hémisphère Nord"
                AppLanguage.DE -> "Nordhalbkugel"
                AppLanguage.PT -> "Hemisfério Norte"
                else -> "Northern Hemisphere"
            }
        } else {
            when (lang) {
                AppLanguage.ES -> "Hemisferio Sur"
                AppLanguage.EN -> "Southern Hemisphere"
                AppLanguage.FR -> "Hémisphère Sud"
                AppLanguage.DE -> "Südhalbkugel"
                AppLanguage.PT -> "Hemisfério Sul"
                else -> "Southern Hemisphere"
            }
        }
    }

    fun solarEventTag(dayOfYear: Int, isNorth: Boolean, language: AppLanguage): String? {
        val lang = AppLanguage.resolve(language)
        return when {
            abs(dayOfYear - SolarAstronomyEngine.DAY_JUNE_SOLSTICE) <= 1 ->
                if (isNorth) summerSolsticeTag(lang) else winterSolsticeTag(lang)
            abs(dayOfYear - SolarAstronomyEngine.DAY_DEC_SOLSTICE) <= 1 ->
                if (isNorth) winterSolsticeTag(lang) else summerSolsticeTag(lang)
            abs(dayOfYear - SolarAstronomyEngine.DAY_MARCH_EQUINOX) <= 1 ->
                if (isNorth) springEqTag(lang) else autumnEqTag(lang)
            abs(dayOfYear - SolarAstronomyEngine.DAY_SEPT_EQUINOX) <= 1 ->
                if (isNorth) autumnEqTag(lang) else springEqTag(lang)
            else -> null
        }
    }

    private fun summerSolsticeTag(lang: AppLanguage) = when (lang) {
        AppLanguage.ES -> "Solst. Verano"; AppLanguage.EN -> "Summer Solst."; AppLanguage.FR -> "Solst. Été"; AppLanguage.DE -> "Sommersolst."; AppLanguage.PT -> "Solst. Verão"; else -> "Summer Solst."
    }

    private fun winterSolsticeTag(lang: AppLanguage) = when (lang) {
        AppLanguage.ES -> "Solst. Invierno"; AppLanguage.EN -> "Winter Solst."; AppLanguage.FR -> "Solst. Hiver"; AppLanguage.DE -> "Wintersolst."; AppLanguage.PT -> "Solst. Inverno"; else -> "Winter Solst."
    }

    private fun springEqTag(lang: AppLanguage) = when (lang) {
        AppLanguage.ES -> "Eq. Primavera"; AppLanguage.EN -> "Spring Eq."; AppLanguage.FR -> "Éq. Printemps"; AppLanguage.DE -> "Frühlingsäq."; AppLanguage.PT -> "Eq. Primavera"; else -> "Spring Eq."
    }

    private fun autumnEqTag(lang: AppLanguage) = when (lang) {
        AppLanguage.ES -> "Eq. Otoño"; AppLanguage.EN -> "Autumn Eq."; AppLanguage.FR -> "Éq. Automne"; AppLanguage.DE -> "Herbstäq."; AppLanguage.PT -> "Eq. Outono"; else -> "Autumn Eq."
    }

    fun localizeClimateSummary(
        summary: WindowClimateSummary,
        climatology: LocationClimatology,
        language: AppLanguage
    ): WindowClimateSummary {
        val lang = AppLanguage.resolve(language)
        if (lang == AppLanguage.ES) return summary

        val months = stringsFor(lang).monthNamesShort
        val localizedMonths = summary.monthlyStats.map { stat ->
            val label = months.getOrElse(stat.monthNumber - 1) { stat.monthShortLabel }
            MonthlyClimateStat(
                monthNumber = stat.monthNumber,
                monthShortLabel = label,
                meanCloudCoverPercent = stat.meanCloudCoverPercent,
                meanSunshineHours = stat.meanSunshineHours
            )
        }

        val meanCloud = summary.meanCloudCoverPercent
        val meanSun = summary.meanDailySunshineHours
        val rainTotal = summary.expectedRainMm
        val classification = when (lang) {
            AppLanguage.EN -> when {
                meanCloud <= 25 -> "Very clear climate"
                meanCloud <= 45 -> "Sunny with breaks"
                meanCloud <= 65 -> "Variable cloudiness"
                else -> "Atlantic / very cloudy"
            }
            AppLanguage.FR -> when {
                meanCloud <= 25 -> "Climat très dégagé"
                meanCloud <= 45 -> "Ensoleillé avec passages"
                meanCloud <= 65 -> "Nébulosité variable"
                else -> "Climat atlantique / très nuageux"
            }
            AppLanguage.DE -> when {
                meanCloud <= 25 -> "Sehr klares Klima"
                meanCloud <= 45 -> "Sonnig mit Wolkenfeldern"
                meanCloud <= 65 -> "Wechselhaft bewölkt"
                else -> "Atlantisch / stark bewölkt"
            }
            AppLanguage.PT -> when {
                meanCloud <= 25 -> "Clima muito limpo"
                meanCloud <= 45 -> "Ensolarado com intervalos"
                meanCloud <= 65 -> "Nebulosidade variável"
                else -> "Clima atlântico / muito nublado"
            }
            else -> summary.climateClassification
        }

        val advice = when (lang) {
            AppLanguage.EN -> when {
                meanCloud <= 25 -> "High historical sunshine ($meanCloud% clouds). Continuous arcs; avoid large pinholes (>0.45 mm) to prevent heavy paper overexposure."
                meanCloud <= 45 -> "Optimal balance ($meanCloud% clouds, ${"%.1f".format(meanSun)} h sun/day): solid solar arcs with natural atmospheric breaks."
                meanCloud <= 65 -> "Moderate cloudiness ($meanCloud%): frequent breaks in trails. An f/160–f/220 pinhole or sensitive RC paper boosts contrast."
                else -> "Very cloudy region ($meanCloud% clouds, ~${rainTotal.roundToInt()} mm rain). Seal camera tightly against moisture and aim for ≥3 months."
            }
            AppLanguage.FR -> when {
                meanCloud <= 25 -> "Fort ensoleillement historique ($meanCloud% nuages). Traces continues ; évitez les grands sténopés (>0.45 mm)."
                meanCloud <= 45 -> "Équilibre optimal ($meanCloud% nuages, ${"%.1f".format(meanSun)} h soleil/j) : arcs solides avec coupures naturelles."
                meanCloud <= 65 -> "Nébulosité modérée ($meanCloud%) : coupures fréquentes. Un f/160–f/220 ou papier RC sensible améliore le contraste."
                else -> "Zone très nuageuse ($meanCloud% nuages, ~${rainTotal.roundToInt()} mm pluie). Étanchéifiez bien contre l'humidité et visez ≥3 mois."
            }
            AppLanguage.DE -> when {
                meanCloud <= 25 -> "Hohe Sonnenscheindauer ($meanCloud% Wolken). Durchgehende Bögen; große Lochblenden (>0.45 mm) meiden."
                meanCloud <= 45 -> "Optimales Gleichgewicht ($meanCloud% Wolken, ${"%.1f".format(meanSun)} h Sonne/Tag): klare Bögen mit natürlichen Lücken."
                meanCloud <= 65 -> "Mäßige Bewölkung ($meanCloud%): häufige Wolkenlücken. f/160–f/220 oder empfindliches RC-Papier erhöht den Kontrast."
                else -> "Sehr bewölkte Region ($meanCloud% Wolken, ~${rainTotal.roundToInt()} mm Regen). Gut gegen Feuchtigkeit abdichten, mind. ≥3 Monate wählen."
            }
            AppLanguage.PT -> when {
                meanCloud <= 25 -> "Alta insolação histórica ($meanCloud% nuvens). Rastos muito contínuos; evite estenopos grandes (>0.45 mm)."
                meanCloud <= 45 -> "Equilíbrio ótimo ($meanCloud% nuvens, ${"%.1f".format(meanSun)} h sol/dia): arcos sólidos com cortes naturais."
                meanCloud <= 65 -> "Nebulosidade moderada ($meanCloud%): cortes frequentes nos arcos. f/160–f/220 ou papel RC sensível melhora o contraste."
                else -> "Zona muito nublada ($meanCloud% nuvens, ~${rainTotal.roundToInt()} mm chuva). Sele bem contra humidade e prefira janelas ≥3 meses."
            }
            else -> summary.solargraphyAdvice
        }

        val yearsCount = (climatology.endYear - climatology.startYear + 1).coerceAtLeast(1)
        val yearsWord = when (lang) {
            AppLanguage.EN -> "years"
            AppLanguage.FR -> "ans"
            AppLanguage.DE -> "Jahre"
            AppLanguage.PT -> "anos"
            else -> "años"
        }
        return summary.copy(
            yearsLabel = "ERA5 ${climatology.startYear}–${climatology.endYear} ($yearsCount $yearsWord)",
            monthlyStats = localizedMonths,
            climateClassification = classification,
            solargraphyAdvice = advice
        )
    }
}
