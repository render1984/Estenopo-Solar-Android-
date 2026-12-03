package com.example.domain

import androidx.compose.ui.graphics.Color

enum class ContainerGeometry(val label: String) {
    CYLINDER("Cilíndrica"),
    FLAT_BOX("Caja plana")
}

data class PaperVisualProfile(
    val surfaceFinish: String,
    val skyZenithColor: Color,
    val skyMidColor: Color,
    val skyHorizonColor: Color,
    val groundTintColor: Color,
    val trailCoreColor: Color,
    val trailGlowColor: Color,
    val trailFadedColor: Color,
    val negativePaperBase: Color,
    val negativeSkyTint: Color,
    val negativeBurnColor: Color,
    val grainStrength: Float, // 0.0f..1.0f
    val halationSpread: Float, // 0.6f..2.2f
    val contrastBoost: Float, // 0.8f..1.4f
    val vignetteStrength: Float // 0.15f..0.65f
)

enum class PaperType(
    val displayName: String,
    val shortName: String,
    val isoEquivalent: Double,
    val reciprocityExponent: Double,
    val solargraphyNote: String,
    val visualProfile: PaperVisualProfile
) {
    FOMASPEED_PAN_N_312(
        displayName = "Fomaspeed Pan N 312 (Papel RC)",
        shortName = "Fomaspeed Pan N 312",
        isoEquivalent = 5.0,
        reciprocityExponent = 1.28,
        solargraphyNote = "Papel RC mate de contraste normal (N 312): cielo azul-petróleo aterciopelado, reflejos magenta-cobre y trazas ámbar suaves sin brillos.",
        visualProfile = PaperVisualProfile(
            surfaceFinish = "RC Mate (N 312)",
            skyZenithColor = Color(0xFF0A2438),
            skyMidColor = Color(0xFF1A465C),
            skyHorizonColor = Color(0xFF564454),
            groundTintColor = Color(0xFF121016),
            trailCoreColor = Color(0xFFFFD8A8),
            trailGlowColor = Color(0xFFE07A47),
            trailFadedColor = Color(0xFFC47B72),
            negativePaperBase = Color(0xFFE7DFD2),
            negativeSkyTint = Color(0xFF9C7E76),
            negativeBurnColor = Color(0xFF2B222E),
            grainStrength = 0.55f,
            halationSpread = 1.15f,
            contrastBoost = 1.0f,
            vignetteStrength = 0.36f
        )
    ),
    ILFORD_MG_RC(
        displayName = "Ilford Multigrade V RC",
        shortName = "Ilford MG V RC",
        isoEquivalent = 6.0,
        reciprocityExponent = 1.26,
        solargraphyNote = "Estándar de oro en solarigrafía: cielo azul cobalto profundo, trazas doradas brillantes y gran resistencia a la humedad.",
        visualProfile = PaperVisualProfile(
            surfaceFinish = "RC Brillo / Perla",
            skyZenithColor = Color(0xFF071A3E),
            skyMidColor = Color(0xFF143C78),
            skyHorizonColor = Color(0xFF3E526A),
            groundTintColor = Color(0xFF0B0E17),
            trailCoreColor = Color(0xFFFFF0C2),
            trailGlowColor = Color(0xFFF5A623),
            trailFadedColor = Color(0xFFD68D49),
            negativePaperBase = Color(0xFFECE7DF),
            negativeSkyTint = Color(0xFFA88E72),
            negativeBurnColor = Color(0xFF1E2230),
            grainStrength = 0.28f,
            halationSpread = 1.05f,
            contrastBoost = 1.18f,
            vignetteStrength = 0.30f
        )
    ),
    FOMASPEED_VARIANT(
        displayName = "Fomaspeed Variant III RC",
        shortName = "Fomaspeed Var. III",
        isoEquivalent = 5.0,
        reciprocityExponent = 1.28,
        solargraphyNote = "Alta latitud y degradados intensos cian-turquesa con solarización cálida cobriza en exposiciones de 1 a 6 meses.",
        visualProfile = PaperVisualProfile(
            surfaceFinish = "RC Brillo (311)",
            skyZenithColor = Color(0xFF072836),
            skyMidColor = Color(0xFF115463),
            skyHorizonColor = Color(0xFF6A4A3E),
            groundTintColor = Color(0xFF0E1318),
            trailCoreColor = Color(0xFFFFE1B0),
            trailGlowColor = Color(0xFFFF7A36),
            trailFadedColor = Color(0xFFD9805F),
            negativePaperBase = Color(0xFFEBE4D8),
            negativeSkyTint = Color(0xFF9C7C68),
            negativeBurnColor = Color(0xFF281C24),
            grainStrength = 0.35f,
            halationSpread = 1.10f,
            contrastBoost = 1.12f,
            vignetteStrength = 0.33f
        )
    ),
    ADOX_MCC(
        displayName = "Adox MCC / Baritado FB",
        shortName = "Adox MCC FB",
        isoEquivalent = 4.0,
        reciprocityExponent = 1.30,
        solargraphyNote = "Soporte de fibra baritado de alto contraste y negros profundos. Excelente nitidez en exposiciones largas de 3 a 6 meses.",
        visualProfile = PaperVisualProfile(
            surfaceFinish = "Fibra Baritada (FB)",
            skyZenithColor = Color(0xFF080E1E),
            skyMidColor = Color(0xFF1A2844),
            skyHorizonColor = Color(0xFF423C4A),
            groundTintColor = Color(0xFF07080D),
            trailCoreColor = Color(0xFFFFF5DC),
            trailGlowColor = Color(0xFFE8B968),
            trailFadedColor = Color(0xFFB3916A),
            negativePaperBase = Color(0xFFF0E9DC),
            negativeSkyTint = Color(0xFF8C7D72),
            negativeBurnColor = Color(0xFF1A161C),
            grainStrength = 0.45f,
            halationSpread = 0.90f,
            contrastBoost = 1.32f,
            vignetteStrength = 0.38f
        )
    ),
    KENTMERE_VC(
        displayName = "Kentmere VC Select RC",
        shortName = "Kentmere VC RC",
        isoEquivalent = 6.0,
        reciprocityExponent = 1.25,
        solargraphyNote = "Papel RC versátil y económico con tonos azul acero frío y arcos claros, ideal para pruebas de 1 semana a 3 meses.",
        visualProfile = PaperVisualProfile(
            surfaceFinish = "RC Brillo / Satinado",
            skyZenithColor = Color(0xFF102033),
            skyMidColor = Color(0xFF264463),
            skyHorizonColor = Color(0xFF5A6573),
            groundTintColor = Color(0xFF11141B),
            trailCoreColor = Color(0xFFFFF1CE),
            trailGlowColor = Color(0xFFE5B55C),
            trailFadedColor = Color(0xFFBD9B6B),
            negativePaperBase = Color(0xFFEAE6DE),
            negativeSkyTint = Color(0xFFA09184),
            negativeBurnColor = Color(0xFF252834),
            grainStrength = 0.34f,
            halationSpread = 1.0f,
            contrastBoost = 1.05f,
            vignetteStrength = 0.28f
        )
    ),
    FILM_BW_100(
        displayName = "Película B&N (ISO 100)",
        shortName = "Película B&N 100",
        isoEquivalent = 100.0,
        reciprocityExponent = 1.31,
        solargraphyNote = "Emulsión rápida monocroma para fotografía estenopeica diurna (en exposiciones de semanas sobreexpone con halación intensa).",
        visualProfile = PaperVisualProfile(
            surfaceFinish = "Negativo B&N ISO 100",
            skyZenithColor = Color(0xFF1C1E22),
            skyMidColor = Color(0xFF3A3E45),
            skyHorizonColor = Color(0xFF6B6F75),
            groundTintColor = Color(0xFF0D0E10),
            trailCoreColor = Color(0xFFFFFFFF),
            trailGlowColor = Color(0xFFDADCE0),
            trailFadedColor = Color(0xFFA6AAB0),
            negativePaperBase = Color(0xFFD8D6D2),
            negativeSkyTint = Color(0xFF626468),
            negativeBurnColor = Color(0xFF111214),
            grainStrength = 0.72f,
            halationSpread = 1.95f,
            contrastBoost = 1.25f,
            vignetteStrength = 0.42f
        )
    )
}

data class ContainerPreset(
    val id: String,
    val name: String,
    val subtitle: String,
    val geometry: ContainerGeometry,
    val diameterOrDepthMm: Double,
    val widthMm: Double,
    val heightMm: Double,
    val paperArcDegrees: Double = 270.0,
    val recommendedPinholeMm: Double
)

object StandardContainerPresets {
    val all: List<ContainerPreset> = listOf(
        ContainerPreset(
            id = "soda_330",
            name = "Lata refresco 330 ml",
            subtitle = "EU · Ø 66 × 115 mm",
            geometry = ContainerGeometry.CYLINDER,
            diameterOrDepthMm = 66.0,
            widthMm = 66.0,
            heightMm = 115.0,
            paperArcDegrees = 280.0,
            recommendedPinholeMm = 0.36
        ),
        ContainerPreset(
            id = "beer_500",
            name = "Lata alta 500 ml",
            subtitle = "Cerveza · Ø 66 × 168 mm",
            geometry = ContainerGeometry.CYLINDER,
            diameterOrDepthMm = 66.0,
            widthMm = 66.0,
            heightMm = 168.0,
            paperArcDegrees = 280.0,
            recommendedPinholeMm = 0.36
        ),
        ContainerPreset(
            id = "can_473",
            name = "Lata 473 ml (16 oz)",
            subtitle = "US · Ø 66 × 157 mm",
            geometry = ContainerGeometry.CYLINDER,
            diameterOrDepthMm = 66.0,
            widthMm = 66.0,
            heightMm = 157.0,
            paperArcDegrees = 280.0,
            recommendedPinholeMm = 0.36
        ),
        ContainerPreset(
            id = "sleek_330",
            name = "Lata Sleek 330 ml",
            subtitle = "Fina · Ø 58 × 146 mm",
            geometry = ContainerGeometry.CYLINDER,
            diameterOrDepthMm = 58.0,
            widthMm = 58.0,
            heightMm = 146.0,
            paperArcDegrees = 275.0,
            recommendedPinholeMm = 0.34
        ),
        ContainerPreset(
            id = "pringles_tube",
            name = "Tubo Pringles",
            subtitle = "Cilindro · Ø 75 × 230 mm",
            geometry = ContainerGeometry.CYLINDER,
            diameterOrDepthMm = 75.0,
            widthMm = 75.0,
            heightMm = 230.0,
            paperArcDegrees = 275.0,
            recommendedPinholeMm = 0.39
        ),
        ContainerPreset(
            id = "coffee_tin",
            name = "Bote café / cacao",
            subtitle = "Ancho · Ø 100 × 130 mm",
            geometry = ContainerGeometry.CYLINDER,
            diameterOrDepthMm = 100.0,
            widthMm = 100.0,
            heightMm = 130.0,
            paperArcDegrees = 270.0,
            recommendedPinholeMm = 0.45
        ),
        ContainerPreset(
            id = "matchbox_35",
            name = "Caja de cerillas",
            subtitle = "Plana · 25 × 36 × 24 mm",
            geometry = ContainerGeometry.FLAT_BOX,
            diameterOrDepthMm = 25.0,
            widthMm = 36.0,
            heightMm = 24.0,
            recommendedPinholeMm = 0.22
        ),
        ContainerPreset(
            id = "box_10x15",
            name = "Caja postal 10×15 cm",
            subtitle = "Plana · Prof. 75 mm",
            geometry = ContainerGeometry.FLAT_BOX,
            diameterOrDepthMm = 75.0,
            widthMm = 150.0,
            heightMm = 100.0,
            recommendedPinholeMm = 0.39
        ),
        ContainerPreset(
            id = "shoebox_4x5",
            name = "Caja zapatos 4×5\"",
            subtitle = "Plana · Prof. 110 mm",
            geometry = ContainerGeometry.FLAT_BOX,
            diameterOrDepthMm = 110.0,
            widthMm = 127.0,
            heightMm = 102.0,
            recommendedPinholeMm = 0.47
        ),
        ContainerPreset(
            id = "custom",
            name = "Personalizada",
            subtitle = "Medida manual libre",
            geometry = ContainerGeometry.CYLINDER,
            diameterOrDepthMm = 70.0,
            widthMm = 120.0,
            heightMm = 120.0,
            paperArcDegrees = 270.0,
            recommendedPinholeMm = 0.37
        )
    )
}

enum class AstronomicalWindowType(val displayName: String, val shortLabel: String) {
    SOLSTICE_TO_SOLSTICE("Solsticio a Solsticio (6 meses)", "6 meses"),
    EQUINOX_TO_SOLSTICE("Equinoccio a Solsticio (3 meses)", "3 meses"),
    SUMMER_SOLSTICE("Ventana Solsticio de Verano", "Solst. Verano"),
    WINTER_SOLSTICE("Ventana Solsticio de Invierno", "Solst. Invierno"),
    SPRING_EQUINOX("Ventana Equinoccio Primavera", "Eq. Primavera"),
    AUTUMN_EQUINOX("Ventana Equinoccio Otoño", "Eq. Otoño"),
    EXPRESS_WEEK("Solarigrafía Express (7 días)", "7 días"),
    FULL_YEAR("Año Completo (365 días)", "1 año"),
    CUSTOM("Rango personalizado", "Personalizado")
}

enum class CaptureBoundaryPreset(val shortLabel: String, val dayOfYear: Int?) {
    TODAY("Hoy", null),
    JAN_1("1 Ene", 1),
    MARCH_EQUINOX("20 Mar (Eq.)", SolarAstronomyEngine.DAY_MARCH_EQUINOX),
    JUNE_SOLSTICE("21 Jun (Solst.)", SolarAstronomyEngine.DAY_JUNE_SOLSTICE),
    SEPT_EQUINOX("22 Sep (Eq.)", SolarAstronomyEngine.DAY_SEPT_EQUINOX),
    DEC_SOLSTICE("21 Dic (Solst.)", SolarAstronomyEngine.DAY_DEC_SOLSTICE)
}

enum class CaptureDurationOffsetPreset(val shortLabel: String, val offsetDays: Int) {
    PLUS_7D("+7 días", 7),
    PLUS_1M("+1 mes", 30),
    PLUS_3M("+3 meses", 91),
    PLUS_6M("+6 meses", 182)
}

data class AtmosphereSettings(
    val atmosphericRefraction: Boolean = true,
    val cloudyWeather: Boolean = true,
    val cloudCoverPercent: Int = 45,
    val useHistoricalClimate: Boolean = false,
    val historicalDailyCloudCover: List<Float> = emptyList() // 365 daily values (1..365), 0..100%
)

data class HorizonObstructionProfile(
    val sectorElevationsDeg: List<Float> = List(8) { 0f } // N, NE, E, SE, S, SO, O, NO (0°, 45°, ..., 315°)
) {
    val hasObstructions: Boolean
        get() = sectorElevationsDeg.any { it > 0.5f }

    companion object {
        val SECTOR_LABELS = listOf("N", "NE", "E", "SE", "S", "SO", "O", "NO")
        val CLEAR = HorizonObstructionProfile(List(8) { 0f })
        val LOW_BUILDINGS = HorizonObstructionProfile(listOf(10f, 12f, 14f, 12f, 10f, 12f, 14f, 12f))
        val URBAN_CANYON = HorizonObstructionProfile(listOf(22f, 24f, 20f, 18f, 16f, 22f, 26f, 24f))
        val SOUTH_MOUNTAIN = HorizonObstructionProfile(listOf(4f, 6f, 12f, 20f, 22f, 18f, 10f, 4f))
    }
}

data class CameraConfig(
    val presetId: String = "soda_330",
    val name: String = "Lata refresco 330 ml",
    val geometry: ContainerGeometry = ContainerGeometry.CYLINDER,
    val diameterOrDepthMm: Double = 66.0,
    val widthMm: Double = 66.0,
    val heightMm: Double = 115.0,
    val paperArcDegrees: Double = 280.0,
    val cylinderPaperHeightMm: Double? = null,
    val targetSheet: StandardDarkroomSheet = StandardDarkroomSheet.SHEET_13X18,
    val pinholeDiameterMm: Double = 0.36,
    val pinholeVerticalOffsetMm: Double = 0.0,
    val azimuthDeg: Double = 180.0,
    val tiltDeg: Double = 15.0,
    val paperType: PaperType = PaperType.FOMASPEED_PAN_N_312,
    val targetBoxFovDeg: Double = 95.0
)

data class GeoLocation(
    val latitude: Double = 40.4168,
    val longitude: Double = -3.7038,
    val label: String = "40.4168°, -3.7038°"
)

data class AstronomicalWindow(
    val type: AstronomicalWindowType = AstronomicalWindowType.SOLSTICE_TO_SOLSTICE,
    val year: Int = 2026,
    val startDayOfYear: Int = SolarAstronomyEngine.DAY_JUNE_SOLSTICE,
    val endDayOfYear: Int = SolarAstronomyEngine.DAY_DEC_SOLSTICE,
    val customLabel: String? = null
) {
    val durationDays: Int
        get() = if (endDayOfYear >= startDayOfYear) {
            (endDayOfYear - startDayOfYear) + 1
        } else {
            (365 - startDayOfYear) + endDayOfYear + 1
        }
}

data class OpticsMetrics(
    val focalLengthMm: Double,
    val optimalFocalLengthMm: Double,
    val optimalFocalNote: String,
    val rayleighPinholeMm: Double,
    val needleRecommendation: String,
    val fStop: Double,
    val optimalFStop: Double,
    val horizontalFovDeg: Double,
    val verticalFovDeg: Double,
    val optimalPaperWidthMm: Double,
    val optimalPaperHeightMm: Double,
    val nearestStandardPaper: String,
    val circleOfIlluminationMm: Double,
    val edgeIlluminationPercent: Double,
    val blurCircleMm: Double,
    val exposureFactorVsF16: Double,
    val sunny16Seconds: Double,
    val sunny16ReciprocitySeconds: Double,
    val overcastReciprocitySeconds: Double,
    val goldenHourReciprocitySeconds: Double,
    val opticalWarning: String?
)

data class SolarTrailPoint(
    val u: Float,
    val v: Float,
    val altitudeDeg: Double,
    val azimuthDeg: Double,
    val inBounds: Boolean,
    val transmission: Float = 1f // 0f = blocked by dense cloud, 0.15..0.85 = thin cloud fade, 1f = clear sun
)

data class SolarTrailCurve(
    val dayOfYear: Int,
    val dateLabel: String,
    val seasonProgress: Float,
    val isHighlightEvent: Boolean,
    val eventTag: String? = null,
    val points: List<SolarTrailPoint>
)

data class SolarCoverageStats(
    val percentInsideFrame: Int,
    val clipsTop: Boolean,
    val clipsBottom: Boolean,
    val recommendedTiltDeg: Double,
    val framingMessage: String
)

data class SolarEphemerisSummary(
    val hemisphereLabel: String,
    val isNorthernHemisphere: Boolean,
    val recommendedAzimuthDeg: Double,
    val recommendedTiltDeg: Double,
    val summerMaxAltDeg: Double,
    val winterMaxAltDeg: Double,
    val equinoxMaxAltDeg: Double,
    val summerSunriseAzDeg: Double,
    val summerSunsetAzDeg: Double,
    val winterSunriseAzDeg: Double,
    val winterSunsetAzDeg: Double,
    val summerDaylightHours: Double,
    val winterDaylightHours: Double
)

data class SolarDomePoint3D(
    val x: Float,
    val y: Float,
    val z: Float,
    val altitudeDeg: Double,
    val transmission: Float
)

data class SolarDomeArc3D(
    val dayOfYear: Int,
    val seasonProgress: Float,
    val isHighlightEvent: Boolean,
    val points: List<SolarDomePoint3D>
)

data class SunRaySample3D(
    val dayOfYear: Int,
    val solarHour: Double,
    val sunX: Float,
    val sunY: Float,
    val sunZ: Float,
    val altitudeDeg: Double,
    val azimuthDeg: Double,
    val isAboveHorizon: Boolean,
    val paperU: Float?,
    val paperV: Float?,
    val hitLocalX: Float?,
    val hitLocalY: Float?,
    val hitLocalZ: Float?,
    val isInsidePaper: Boolean
)

data class PhotoExifMetadata(
    val uriString: String,
    val cameraMakeModel: String? = null,
    val focalLengthMm: Double? = null,
    val focalLength35mm: Double? = null,
    val effectiveFocal35mm: Double = 26.0,
    val isFocalEstimated: Boolean = true,
    val fNumber: Double? = null,
    val exposureTimeFormatted: String? = null,
    val iso: Int? = null,
    val imageWidthPx: Int = 4000,
    val imageHeightPx: Int = 3000,
    val rotationDegrees: Int = 0,
    val photoFovHorizontalDeg: Double = 70.0,
    val photoFovVerticalDeg: Double = 55.0,
    val exifLatitude: Double? = null,
    val exifLongitude: Double? = null,
    val exifAzimuthDeg: Double? = null,
    val capturedDateTime: String? = null
) {
    val orientedAspectRatio: Float
        get() {
            val w = imageWidthPx.coerceAtLeast(1).toFloat()
            val h = imageHeightPx.coerceAtLeast(1).toFloat()
            return (w / h).coerceIn(0.45f, 2.4f)
        }
}

data class PhotoOverlayState(
    val metadata: PhotoExifMetadata? = null,
    val overlayAzimuthDeg: Double = 180.0,
    val overlayTiltDeg: Double = 15.0,
    val trailOpacity: Float = 0.88f,
    val showPinholeFrame: Boolean = true,
    val showHorizonGuide: Boolean = true,
    val manualFocal35mmOverride: Double? = null
) {
    val activeFocal35mm: Double
        get() = manualFocal35mmOverride ?: metadata?.effectiveFocal35mm ?: 26.0
}

data class MonthlyClimateStat(
    val monthNumber: Int, // 1..12
    val monthShortLabel: String,
    val meanCloudCoverPercent: Int,
    val meanSunshineHours: Double
)

data class LocationClimatology(
    val gridKey: String,
    val latitude: Double,
    val longitude: Double,
    val startYear: Int,
    val endYear: Int,
    val dailyCloudCover: List<Float>,       // 365 entries (index 0 = Jan 1)
    val smoothedDailyCloudCover: List<Float>, // 365 entries smoothed ±5 days for seasonal rendering
    val dailySunshineHours: List<Float>,    // 365 entries (hours/day)
    val dailyRadiationMjM2: List<Float>,    // 365 entries (MJ/m2/day)
    val dailyPrecipitationMm: List<Float>   // 365 entries (mm/day)
)

data class WindowClimateSummary(
    val yearsLabel: String,
    val meanCloudCoverPercent: Int,
    val meanDailySunshineHours: Double,
    val meanShortwaveMjM2: Double,
    val expectedRainMm: Double,
    val clearDaysEstimated: Int,
    val overcastDaysEstimated: Int,
    val totalWindowDays: Int,
    val monthlyStats: List<MonthlyClimateStat>,
    val climateClassification: String,
    val solargraphyAdvice: String
)

enum class StandardDarkroomSheet(
    val label: String,
    val widthMm: Double,
    val heightMm: Double
) {
    SHEET_13X18("13×18 cm", 130.0, 180.0),
    SHEET_5X7("5×7\" (12,7×17,8)", 127.0, 178.0),
    SHEET_10X15("10×15 cm", 102.0, 152.0),
    SHEET_18X24("18×24 cm", 180.0, 240.0),
    SHEET_20X25("20×25 cm", 203.0, 254.0)
}

data class SheetPackingResult(
    val sheet: StandardDarkroomSheet,
    val pieceWidthMm: Double,
    val pieceHeightMm: Double,
    val rotatedPieces: Boolean,
    val cols: Int,
    val rows: Int,
    val piecesPerSheet: Int,
    val utilizationPercent: Int,
    val wastePercent: Int,
    val offcutDescription: String
)

data class CylinderPaperCutPreset(
    val id: String,
    val title: String,
    val widthMm: Double,
    val heightMm: Double,
    val fovHorizontalDeg: Int,
    val note: String
)
