package com.example

import com.example.domain.AstronomicalWindow
import com.example.domain.AstronomicalWindowType
import com.example.domain.AtmosphereSettings
import com.example.domain.CameraConfig
import com.example.domain.ContainerGeometry
import com.example.domain.GeoLocation
import com.example.domain.HorizonObstructionProfile
import com.example.domain.PaperType
import com.example.domain.PinholeOpticsEngine
import com.example.domain.SolarAstronomyEngine
import com.example.domain.StandardDarkroomSheet
import com.example.service.GoogleMapTilesHelper
import com.example.service.HistoricalWeatherService
import com.example.service.PhotoExifHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun rayleighOptimalPinholeAndSodaCanDimensionsAreAccurate() {
        val sodaCan = CameraConfig(
            geometry = ContainerGeometry.CYLINDER,
            diameterOrDepthMm = 66.0,
            heightMm = 115.0,
            paperArcDegrees = 280.0,
            pinholeDiameterMm = 0.36,
            paperType = PaperType.FOMASPEED_PAN_N_312
        )
        val metrics = PinholeOpticsEngine.computeMetrics(sodaCan)
        assertEquals(0.362, metrics.rayleighPinholeMm, 0.01)
        assertEquals(161.3, metrics.optimalPaperWidthMm, 1.0)
        assertEquals(105.0, metrics.optimalPaperHeightMm, 0.5)
        assertEquals(140.0, metrics.horizontalFovDeg, 0.5)
    }

    @Test
    fun flatBoxOptimalFocalLengthMatchesWideAngleFormula() {
        val box = CameraConfig(
            geometry = ContainerGeometry.FLAT_BOX,
            diameterOrDepthMm = 110.0,
            widthMm = 127.0,
            heightMm = 102.0,
            targetBoxFovDeg = 90.0
        )
        val metrics = PinholeOpticsEngine.computeMetrics(box)
        assertEquals(63.5, metrics.optimalFocalLengthMm, 0.5)
    }

    @Test
    fun atmosphericRefractionAndCloudCoverBehavePhysically() {
        // Bennett refraction near 0° horizon is ~0.55–0.60 degrees (~34 arcmin)
        val horizonRefr = SolarAstronomyEngine.atmosphericRefractionDeg(0.0)
        assertTrue(horizonRefr in 0.45..0.65)
        val zenithRefr = SolarAstronomyEngine.atmosphericRefractionDeg(80.0)
        assertTrue(zenithRefr < 0.02)

        // Cloud cover 0% -> always clear; 55% -> deterministic mix of blocked and clear points
        assertEquals(1f, SolarAstronomyEngine.cloudTransmission(172, 180, 12.0, 0), 0.001f)
        val samples = (60..180).map { h10 ->
            SolarAstronomyEngine.cloudTransmission(172, 180, h10 / 10.0, 55)
        }
        assertTrue(samples.any { it == 0f })
        assertTrue(samples.any { it > 0.5f })
        // Stable deterministic result across repeated calls
        assertEquals(
            SolarAstronomyEngine.cloudTransmission(172, 180, 12.5, 55),
            SolarAstronomyEngine.cloudTransmission(172, 180, 12.5, 55),
            0.0001f
        )
    }

    @Test
    fun ephemerisAndSolarTrailSimulationWorkWithAtmosphereSettings() {
        val config = CameraConfig()
        val metrics = PinholeOpticsEngine.computeMetrics(config)
        val window = SolarAstronomyEngine.buildWindowForType(
            AstronomicalWindowType.SOLSTICE_TO_SOLSTICE,
            year = 2026,
            isNorthernHemisphere = true
        )
        val (curves, coverage) = SolarAstronomyEngine.simulateSunTrails(
            config = config,
            metrics = metrics,
            location = GeoLocation(40.4168, -3.7038),
            window = window,
            atmosphere = AtmosphereSettings(
                atmosphericRefraction = true,
                cloudyWeather = true,
                cloudCoverPercent = 55
            )
        )
        assertTrue(curves.size >= 20)
        assertTrue(coverage.percentInsideFrame > 50)
        assertTrue(curves.flatMap { it.points }.any { it.transmission == 0f })
    }

    @Test
    fun inverseProjectPaperRayAndDomeArcs3DAreGeometricallyConsistent() {
        val cylConfig = CameraConfig(
            geometry = ContainerGeometry.CYLINDER,
            diameterOrDepthMm = 66.0,
            heightMm = 115.0,
            paperArcDegrees = 280.0,
            azimuthDeg = 180.0, // Facing South (+Z)
            tiltDeg = 20.0
        )
        val cylMetrics = PinholeOpticsEngine.computeMetrics(cylConfig)

        // Center pixel (0.5, 0.5) must point South (+Z) and upward by sin(20°)
        val (cx, cy, cz) = SolarAstronomyEngine.inverseProjectPaperRay(0.5f, 0.5f, cylConfig, cylMetrics)
        assertEquals(0.0f, cx, 0.01f)
        assertEquals(kotlin.math.sin(Math.toRadians(20.0)).toFloat(), cy, 0.01f)
        assertEquals(kotlin.math.cos(Math.toRadians(20.0)).toFloat(), cz, 0.01f)

        // Edge horizontal rays of flat box should span horizontalFovDeg
        val boxConfig = CameraConfig(
            geometry = ContainerGeometry.FLAT_BOX,
            diameterOrDepthMm = 63.5,
            widthMm = 127.0,
            heightMm = 102.0,
            azimuthDeg = 180.0,
            tiltDeg = 0.0
        )
        val boxMetrics = PinholeOpticsEngine.computeMetrics(boxConfig)
        val (lx, ly, lz) = SolarAstronomyEngine.inverseProjectPaperRay(0f, 0.5f, boxConfig, boxMetrics)
        val (rx, ry, rz) = SolarAstronomyEngine.inverseProjectPaperRay(1f, 0.5f, boxConfig, boxMetrics)
        val dot = (lx * rx + ly * ry + lz * rz).toDouble().coerceIn(-1.0, 1.0)
        val spanDeg = Math.toDegrees(kotlin.math.acos(dot))
        assertEquals(boxMetrics.horizontalFovDeg, spanDeg, 1.0)

        // 3D dome arcs are unit-sphere vectors above/on horizon with cloud cover breaks
        val window = SolarAstronomyEngine.buildWindowForType(
            AstronomicalWindowType.SOLSTICE_TO_SOLSTICE,
            year = 2026,
            isNorthernHemisphere = true
        )
        val arcs = SolarAstronomyEngine.simulateDomeArcs3D(
            location = GeoLocation(40.4168, -3.7038),
            window = window,
            atmosphere = AtmosphereSettings(atmosphericRefraction = true, cloudyWeather = true, cloudCoverPercent = 55)
        )
        assertTrue(arcs.size >= 16)
        val allPts = arcs.flatMap { it.points }
        assertTrue(allPts.all { kotlin.math.abs(it.x * it.x + it.y * it.y + it.z * it.z - 1f) < 0.01f })
        assertTrue(allPts.any { it.transmission == 0f })
    }

    @Test
    fun edgeIlluminationCos4FalloffAndBlurCircleArePhysicallyOrdered() {
        val cyl = CameraConfig(
            geometry = ContainerGeometry.CYLINDER,
            diameterOrDepthMm = 66.0,
            heightMm = 115.0,
            paperArcDegrees = 280.0,
            pinholeDiameterMm = 0.36
        )
        val wideBox = CameraConfig(
            geometry = ContainerGeometry.FLAT_BOX,
            diameterOrDepthMm = 45.0,
            widthMm = 150.0,
            heightMm = 100.0,
            pinholeDiameterMm = 0.30
        )
        val cylMetrics = PinholeOpticsEngine.computeMetrics(cyl)
        val boxMetrics = PinholeOpticsEngine.computeMetrics(wideBox)

        assertTrue(boxMetrics.edgeIlluminationPercent < cylMetrics.edgeIlluminationPercent)
        assertTrue(boxMetrics.edgeIlluminationPercent in 4.0..60.0)
        assertTrue(cylMetrics.blurCircleMm >= cyl.pinholeDiameterMm)
        assertTrue(boxMetrics.blurCircleMm >= wideBox.pinholeDiameterMm)
    }

    @Test
    fun horizonObstructionProfileInterpolatesAndClipsLowSolarArcs() {
        val mountain = HorizonObstructionProfile.SOUTH_MOUNTAIN
        // South (180° -> sector 4) is 22°, SE (135° -> sector 3) is 20°; midpoint 157.5° -> 21°
        assertEquals(22.0, SolarAstronomyEngine.horizonElevationAtAzimuth(180.0, mountain), 0.1)
        assertEquals(21.0, SolarAstronomyEngine.horizonElevationAtAzimuth(157.5, mountain), 0.1)

        val config = CameraConfig()
        val metrics = PinholeOpticsEngine.computeMetrics(config)
        val window = SolarAstronomyEngine.buildWindowForType(
            AstronomicalWindowType.SOLSTICE_TO_SOLSTICE,
            year = 2026,
            isNorthernHemisphere = true
        )
        val clearArcs = SolarAstronomyEngine.simulateDomeArcs3D(
            location = GeoLocation(40.4168, -3.7038),
            window = window,
            atmosphere = AtmosphereSettings(atmosphericRefraction = true, cloudyWeather = false),
            horizonProfile = HorizonObstructionProfile.CLEAR
        )
        val blockedArcs = SolarAstronomyEngine.simulateDomeArcs3D(
            location = GeoLocation(40.4168, -3.7038),
            window = window,
            atmosphere = AtmosphereSettings(atmosphericRefraction = true, cloudyWeather = false),
            horizonProfile = HorizonObstructionProfile.URBAN_CANYON
        )
        val clearPointCount = clearArcs.sumOf { it.points.size }
        val blockedPointCount = blockedArcs.sumOf { it.points.size }
        assertTrue(blockedPointCount < clearPointCount)

        val (curvesClear, _) = SolarAstronomyEngine.simulateSunTrails(
            config = config,
            metrics = metrics,
            location = GeoLocation(40.4168, -3.7038),
            window = window,
            atmosphere = AtmosphereSettings(atmosphericRefraction = true, cloudyWeather = false),
            horizonProfile = HorizonObstructionProfile.CLEAR
        )
        val (curvesBlocked, _) = SolarAstronomyEngine.simulateSunTrails(
            config = config,
            metrics = metrics,
            location = GeoLocation(40.4168, -3.7038),
            window = window,
            atmosphere = AtmosphereSettings(atmosphericRefraction = true, cloudyWeather = false),
            horizonProfile = HorizonObstructionProfile.URBAN_CANYON
        )
        assertTrue(curvesBlocked.sumOf { it.points.size } < curvesClear.sumOf { it.points.size })
    }

    @Test
    fun computeSunRaySample3DInvertsSkyElevationOntoInteriorPaper() {
        val config = CameraConfig(
            geometry = ContainerGeometry.CYLINDER,
            diameterOrDepthMm = 66.0,
            heightMm = 115.0,
            azimuthDeg = 180.0,
            tiltDeg = 20.0
        )
        val metrics = PinholeOpticsEngine.computeMetrics(config)
        val sample = SolarAstronomyEngine.computeSunRaySample3D(
            dayOfYear = SolarAstronomyEngine.DAY_MARCH_EQUINOX,
            solarHour = 12.0,
            config = config,
            metrics = metrics,
            location = GeoLocation(40.4168, -3.7038),
            atmosphere = AtmosphereSettings(atmosphericRefraction = true, cloudyWeather = false),
            horizonProfile = HorizonObstructionProfile.CLEAR
        )
        assertTrue(sample.isAboveHorizon)
        assertTrue(sample.altitudeDeg > 45.0)
        assertTrue(sample.isInsidePaper)
        assertNotNull(sample.hitLocalY)
        // Sun is high above camera optical axis (alt ~50° vs tilt 20°) -> inverted ray hits bottom half of internal paper (-Y)
        assertTrue((sample.hitLocalY ?: 0f) < 0f)
    }

    @Test
    fun exifFovAndRectilinearPhotoOverlayProjectionAreConsistent() {
        assertEquals(4.74, PhotoExifHelper.parseExifRational("4740/1000") ?: 0.0, 0.001)
        assertEquals("1/250s", PhotoExifHelper.formatExposureTime(0.004))

        // Full-frame 3:2 with 24 mm lens -> ~73.7° x 53.1°
        val (fovHLandscape, fovVLandscape) = PhotoExifHelper.computeRectilinearFov(6000, 4000, 24.0)
        assertEquals(73.74, fovHLandscape, 0.3)
        assertEquals(53.13, fovVLandscape, 0.3)

        // Portrait 3:4 with 24 mm eq. -> vertical FOV > horizontal FOV
        val (fovHPortrait, fovVPortrait) = PhotoExifHelper.computeRectilinearFov(3000, 4000, 24.0)
        assertTrue(fovVPortrait > fovHPortrait)

        // World direction equal to photo optical axis projects to (0.5, 0.5)
        val centerRad = Math.toRadians(20.0)
        val centerUv = SolarAstronomyEngine.projectWorldDirectionToRectilinearUv(
            wx = 0.0,
            wy = kotlin.math.sin(centerRad),
            wz = kotlin.math.cos(centerRad), // Facing South (180°)
            photoAzimuthDeg = 180.0,
            photoTiltDeg = 20.0,
            photoFovH = fovHLandscape,
            photoFovV = fovVLandscape
        )
        assertNotNull(centerUv)
        assertEquals(0.5f, centerUv!!.first, 0.001f)
        assertEquals(0.5f, centerUv.second, 0.001f)

        // Ultrawide photo (14 mm eq.) captures solar arcs & a narrower 65° box pinhole frame
        val (wideFovH, wideFovV) = PhotoExifHelper.computeRectilinearFov(4000, 3000, 14.0)
        val window = SolarAstronomyEngine.buildWindowForType(
            AstronomicalWindowType.SOLSTICE_TO_SOLSTICE,
            year = 2026,
            isNorthernHemisphere = true
        )
        val photoCurves = SolarAstronomyEngine.simulateRectilinearPhotoTrails(
            photoAzimuthDeg = 180.0,
            photoTiltDeg = 20.0,
            photoFovH = wideFovH,
            photoFovV = wideFovV,
            location = GeoLocation(40.4168, -3.7038),
            window = window,
            atmosphere = AtmosphereSettings(atmosphericRefraction = true, cloudyWeather = false)
        )
        assertTrue(photoCurves.size >= 15)
        assertTrue(photoCurves.flatMap { it.points }.any { it.inBounds })

        val box = CameraConfig(
            geometry = ContainerGeometry.FLAT_BOX,
            diameterOrDepthMm = 90.0,
            widthMm = 110.0,
            heightMm = 90.0,
            azimuthDeg = 180.0,
            tiltDeg = 20.0
        )
        val boxMetrics = PinholeOpticsEngine.computeMetrics(box)
        val outline = SolarAstronomyEngine.computeRectilinearPinholeFrameOutline(
            config = box,
            metrics = boxMetrics,
            photoAzimuthDeg = 180.0,
            photoTiltDeg = 20.0,
            photoFovH = wideFovH,
            photoFovV = wideFovV
        )
        assertTrue(outline.isNotEmpty())
        assertTrue(outline.first().all { (u, v) -> u in 0f..1f && v in 0f..1f })
    }

    @Test
    fun historicalClimatologyParsingAndSeasonalSimulationAreAccurate() {
        val sampleJson = """
            {
              "latitude": 40.42,
              "longitude": -3.70,
              "daily": {
                "time": ["2024-01-15", "2024-07-15", "2024-12-21", "2024-02-29"],
                "cloud_cover_mean": [78.0, 12.0, null, 50.0],
                "sunshine_duration": [14400.0, 43200.0, 10800.0, 21600.0],
                "shortwave_radiation_sum": [7.5, 28.4, 6.2, 12.0],
                "precipitation_sum": [3.4, 0.0, 2.1, 1.0]
              }
            }
        """.trimIndent()

        val parsed = HistoricalWeatherService.parseOpenMeteoArchiveJson(
            jsonText = sampleJson,
            latitude = 40.4168,
            longitude = -3.7038,
            startYear = 2021,
            endYear = 2025
        )
        assertEquals(365, parsed.dailyCloudCover.size)
        assertEquals(365, parsed.smoothedDailyCloudCover.size)
        assertEquals(78f, parsed.dailyCloudCover[14], 0.1f)     // Jan 15
        assertEquals(12f, parsed.dailyCloudCover[195], 0.1f)    // Jul 15
        assertEquals(45f, parsed.dailyCloudCover[354], 0.1f)    // Dec 21 null falls back to 45f
        assertEquals(50f, parsed.dailyCloudCover[58], 0.1f)     // Feb 29 clamped into day 59 (idx 58)

        // Build seasonal climatology: very cloudy in winter (85%), clear in summer (10%)
        val seasonalDaily = List(365) { idx ->
            val doy = idx + 1
            if (doy in 150..240) 10f else 85f
        }
        val seasonalClim = parsed.copy(
            dailyCloudCover = seasonalDaily,
            smoothedDailyCloudCover = seasonalDaily
        )

        // Wraparound window across New Year: Dec 21 (355) -> Jan 10 (10) = 21 days
        val winterWrapWindow = AstronomicalWindow(
            type = AstronomicalWindowType.CUSTOM,
            year = 2026,
            startDayOfYear = 355,
            endDayOfYear = 10
        )
        val winterSummary = HistoricalWeatherService.summarizeWindow(seasonalClim, winterWrapWindow)
        assertEquals(21, winterSummary.totalWindowDays)
        assertEquals(85, winterSummary.meanCloudCoverPercent)
        assertEquals(listOf("Dic", "Ene"), winterSummary.monthlyStats.map { it.monthShortLabel })

        // Summer window: Jun 1 (152) -> Aug 28 (240)
        val summerWindow = AstronomicalWindow(
            type = AstronomicalWindowType.CUSTOM,
            year = 2026,
            startDayOfYear = 152,
            endDayOfYear = 240
        )
        val summerSummary = HistoricalWeatherService.summarizeWindow(seasonalClim, summerWindow)
        assertEquals(10, summerSummary.meanCloudCoverPercent)

        // SolarAstronomyEngine picks per-day cloud cover from historicalDailyCloudCover
        val histAtm = AtmosphereSettings(
            atmosphericRefraction = true,
            cloudyWeather = true,
            cloudCoverPercent = 50,
            useHistoricalClimate = true,
            historicalDailyCloudCover = seasonalDaily
        )
        assertEquals(10, SolarAstronomyEngine.effectiveCloudCoverForDay(172, histAtm))
        assertEquals(85, SolarAstronomyEngine.effectiveCloudCoverForDay(355, histAtm))

        val (curves, _) = SolarAstronomyEngine.simulateSunTrails(
            config = CameraConfig(),
            metrics = PinholeOpticsEngine.computeMetrics(CameraConfig()),
            location = GeoLocation(40.4168, -3.7038),
            window = AstronomicalWindow(
                type = AstronomicalWindowType.SOLSTICE_TO_SOLSTICE,
                year = 2026,
                startDayOfYear = SolarAstronomyEngine.DAY_JUNE_SOLSTICE,
                endDayOfYear = SolarAstronomyEngine.DAY_DEC_SOLSTICE
            ),
            atmosphere = histAtm
        )
        val summerCurve = curves.minByOrNull { kotlin.math.abs(it.dayOfYear - SolarAstronomyEngine.DAY_JUNE_SOLSTICE) }!!
        val winterCurve = curves.minByOrNull { kotlin.math.abs(it.dayOfYear - SolarAstronomyEngine.DAY_DEC_SOLSTICE) }!!
        val summerBlockedRatio = summerCurve.points.count { it.transmission == 0f }.toDouble() / summerCurve.points.size
        val winterBlockedRatio = winterCurve.points.count { it.transmission == 0f }.toDouble() / winterCurve.points.size
        assertTrue(winterBlockedRatio > summerBlockedRatio)
    }

    @Test
    fun cylinderPaperCutAndSheetPackingCalculationsAreAccurate() {
        // Classic 9x14 cm cut on 330 ml can (Ø 66 mm)
        val arcFor140Mm = (140.0 / (kotlin.math.PI * 66.0)) * 360.0
        val classic9x14Config = CameraConfig(
            geometry = ContainerGeometry.CYLINDER,
            diameterOrDepthMm = 66.0,
            heightMm = 115.0,
            paperArcDegrees = arcFor140Mm,
            cylinderPaperHeightMm = 90.0
        )
        val classicMetrics = PinholeOpticsEngine.computeMetrics(classic9x14Config)
        assertEquals(140.0, classicMetrics.optimalPaperWidthMm, 0.5)
        assertEquals(90.0, classicMetrics.optimalPaperHeightMm, 0.1)
        assertEquals(121.5, classicMetrics.horizontalFovDeg, 0.8)

        // Sheet 13x18 cm: 10.5x16.1 cm yields only 1 piece with 28% scrap; 9x13 cm yields 2 pieces with 100% usage
        val maxPack13x18 = PinholeOpticsEngine.calculateSheetPacking(
            sheet = StandardDarkroomSheet.SHEET_13X18,
            cutWidthMm = 161.3,
            cutHeightMm = 105.0
        )
        assertEquals(1, maxPack13x18.piecesPerSheet)

        val halfPack13x18 = PinholeOpticsEngine.calculateSheetPacking(
            sheet = StandardDarkroomSheet.SHEET_13X18,
            cutWidthMm = 130.0,
            cutHeightMm = 90.0
        )
        assertEquals(2, halfPack13x18.piecesPerSheet)
        assertEquals(100, halfPack13x18.utilizationPercent)

        // Sheet 18x24 cm: 9x14 cm yields 2 pieces side-by-side
        val pack9x14On18x24 = PinholeOpticsEngine.calculateSheetPacking(
            sheet = StandardDarkroomSheet.SHEET_18X24,
            cutWidthMm = 140.0,
            cutHeightMm = 90.0
        )
        assertEquals(2, pack9x14On18x24.piecesPerSheet)

        // Cut presets include zero-waste sheet half, classic 9x14 cm, and panoramic strips
        val cutPresets = PinholeOpticsEngine.buildCylinderCutPresets(CameraConfig())
        assertTrue(cutPresets.any { it.id == "classic_9x14" })
        assertTrue(cutPresets.any { it.id == "half_sheet_a" })
        assertTrue(cutPresets.any { it.id == "panoramic_strips" })
        assertTrue(PinholeOpticsEngine.recommendStandardPaper(130.0, 180.0).contains("13×18"))
        assertTrue(classicMetrics.nearestStandardPaper.contains("13×18"))
    }

    @Test
    fun googleMapTilesHelperBuildsUrlsAndParsesSessionsAndErrors() {
        val payload = GoogleMapTilesHelper.buildCreateSessionPayload()
        assertTrue(payload.contains("\"mapType\":\"roadmap\""))
        assertTrue(payload.contains("\"language\":\"es-ES\""))

        val sessionUrl = GoogleMapTilesHelper.buildCreateSessionUrl("AIzaSyTestKey123456")
        assertEquals(
            "https://tile.googleapis.com/v1/createSession?key=AIzaSyTestKey123456",
            sessionUrl
        )

        val tileUrl = GoogleMapTilesHelper.build2dTileUrl(
            z = 12,
            x = 2005,
            y = 1543,
            sessionToken = "tok_abc_123",
            apiKey = "AIzaSyTestKey123456"
        )
        assertEquals(
            "https://tile.googleapis.com/v1/2dtiles/12/2005/1543?session=tok_abc_123&key=AIzaSyTestKey123456",
            tileUrl
        )

        val parsed = GoogleMapTilesHelper.parseSession(
            body = """{"session":"sess_xyz","expiry":"2000000000"}""",
            apiKey = "AIzaSyTestKey123456",
            nowMillis = 1_000_000L
        )
        assertNotNull(parsed)
        assertEquals("sess_xyz", parsed!!.sessionToken)
        assertTrue(parsed.expiresAtMillis > 1_000_000L)

        val errJson = """{"error":{"code":403,"message":"Map Tiles API has not been used"}}"""
        val parsedErr = GoogleMapTilesHelper.parseApiErrorMessage(errJson, 403)
        assertTrue(parsedErr.contains("403"))
        assertTrue(parsedErr.contains("Map Tiles API"))

        assertEquals("Sin API key", GoogleMapTilesHelper.maskApiKey(""))
        assertEquals("AIzaSy…3456", GoogleMapTilesHelper.maskApiKey("AIzaSyTestKey123456"))
    }
}
