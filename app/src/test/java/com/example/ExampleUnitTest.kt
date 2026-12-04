package com.example

import com.example.data.ActiveSimulatorSession
import com.example.data.BackupRestoreManager
import com.example.data.DeployedCameraEntity
import com.example.data.EstenopoBackupPayload
import com.example.data.EstenopoDatabase
import com.example.data.ExposurePresetEntity
import com.example.data.SavedCameraEntity
import com.example.domain.AstronomicalWindow
import com.example.domain.AstronomicalWindowType
import com.example.domain.AtmosphereSettings
import com.example.domain.CameraConfig
import com.example.domain.ContainerGeometry
import com.example.domain.GeoLocation
import com.example.domain.HorizonObstructionProfile
import com.example.domain.PaperType
import com.example.domain.PhotoExifMetadata
import com.example.domain.PhotoOverlayState
import com.example.domain.PinholeOpticsEngine
import com.example.domain.SolarAstronomyEngine
import com.example.domain.SolarCoverageStats
import com.example.domain.StandardDarkroomSheet
import com.example.i18n.AppLanguage
import com.example.i18n.DomainLocalizer
import com.example.i18n.ExposureSeedLocalizer
import com.example.i18n.OpticsLocalizer
import com.example.i18n.ViewModelMessages
import com.example.i18n.pdfStringsFor
import com.example.i18n.stringsFor
import com.example.service.GoogleMapTilesHelper
import com.example.service.HistoricalWeatherService
import com.example.service.ImageExportHelper
import com.example.service.PdfBlueprintData
import com.example.service.PdfReportGenerator
import com.example.service.PhotoExifHelper
import com.example.service.PlaceSearchService
import com.example.ui.components.MapLayerMode
import com.example.ui.components.ViewerDisplayMode
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
        val sampleKey = "sample_maps_key_123456"
        val payload = GoogleMapTilesHelper.buildCreateSessionPayload()
        assertTrue(payload.contains("\"mapType\":\"roadmap\""))
        assertTrue(payload.contains("\"language\":\"es-ES\""))

        val satellitePayload = GoogleMapTilesHelper.buildCreateSessionPayload(mapType = "satellite")
        assertTrue(satellitePayload.contains("\"mapType\":\"satellite\""))

        val sessionUrl = GoogleMapTilesHelper.buildCreateSessionUrl(sampleKey)
        assertEquals(
            "https://tile.googleapis.com/v1/createSession?key=$sampleKey",
            sessionUrl
        )

        val tileUrl = GoogleMapTilesHelper.build2dTileUrl(
            z = 12,
            x = 2005,
            y = 1543,
            sessionToken = "tok_abc_123",
            apiKey = sampleKey
        )
        assertEquals(
            "https://tile.googleapis.com/v1/2dtiles/12/2005/1543?session=tok_abc_123&key=$sampleKey",
            tileUrl
        )

        val parsed = GoogleMapTilesHelper.parseSession(
            body = """{"session":"sess_xyz","expiry":"2000000000"}""",
            apiKey = sampleKey,
            nowMillis = 1_000_000L,
            mapType = "satellite"
        )
        assertNotNull(parsed)
        assertEquals("sess_xyz", parsed!!.sessionToken)
        assertEquals("satellite", parsed.mapType)
        assertTrue(parsed.expiresAtMillis > 1_000_000L)

        assertFalse(MapLayerMode.SATELLITE.isGoogleLayer)
        assertTrue(MapLayerMode.SATELLITE.isSatelliteLayer)
        assertTrue(MapLayerMode.GOOGLE_SATELLITE.isGoogleLayer)
        assertTrue(MapLayerMode.GOOGLE_SATELLITE.isSatelliteLayer)
        assertEquals("satellite", MapLayerMode.GOOGLE_SATELLITE.googleMapType)
        assertTrue(MapLayerMode.STREET.isGoogleLayer)
        assertFalse(MapLayerMode.STREET.isSatelliteLayer)
        assertEquals("roadmap", MapLayerMode.STREET.googleMapType)

        val errJson = """{"error":{"code":403,"message":"Map Tiles API has not been used"}}"""
        val parsedErr = GoogleMapTilesHelper.parseApiErrorMessage(errJson, 403)
        assertTrue(parsedErr.contains("403"))
        assertTrue(parsedErr.contains("Map Tiles API"))

        assertEquals("Sin API key", GoogleMapTilesHelper.maskApiKey(""))
        assertEquals("sample…3456", GoogleMapTilesHelper.maskApiKey(sampleKey))
    }

    @Test
    fun backupRestoreRoundTripPreservesSessionAndRecordsAndRejectsInvalidJson() {
        val session = ActiveSimulatorSession(
            cameraConfig = CameraConfig(
                presetId = "custom",
                name = "Pringles Sierra",
                geometry = ContainerGeometry.CYLINDER,
                diameterOrDepthMm = 75.0,
                heightMm = 230.0,
                paperArcDegrees = 260.0,
                azimuthDeg = 175.0,
                tiltDeg = 22.0,
                paperType = PaperType.ILFORD_MG_RC
            ),
            location = GeoLocation(40.75, -3.99, "Guadarrama"),
            window = AstronomicalWindow(
                type = AstronomicalWindowType.CUSTOM,
                year = 2027,
                startDayOfYear = 80,
                endDayOfYear = 172,
                customLabel = "Primavera"
            ),
            atmosphere = AtmosphereSettings(
                atmosphericRefraction = true,
                cloudyWeather = true,
                cloudCoverPercent = 35
            ),
            horizonProfile = HorizonObstructionProfile(listOf(4f, 8f, 12f, 18f, 24f, 16f, 10f, 5f))
        )
        val payload = EstenopoBackupPayload(
            exportedAtMillis = 1_750_000_000_000L,
            activeSession = session,
            savedCameras = listOf(
                SavedCameraEntity(
                    name = "Lata 500",
                    geometryName = ContainerGeometry.CYLINDER.name,
                    diameterOrDepthMm = 66.0,
                    widthMm = 160.0,
                    heightMm = 155.0,
                    paperArcDegrees = 280.0,
                    pinholeDiameterMm = 0.36,
                    azimuthDeg = 180.0,
                    tiltDeg = 18.0,
                    paperTypeName = PaperType.FOMASPEED_PAN_N_312.name,
                    latitude = 40.4,
                    longitude = -3.7,
                    locationLabel = "Madrid",
                    createdAt = 1_750_000_000_000L
                )
            ),
            deployedCameras = listOf(
                DeployedCameraEntity(
                    name = "Poste Mirador",
                    geometryName = ContainerGeometry.CYLINDER.name,
                    diameterOrDepthMm = 66.0,
                    widthMm = 160.0,
                    heightMm = 105.0,
                    paperArcDegrees = 280.0,
                    pinholeDiameterMm = 0.36,
                    azimuthDeg = 185.0,
                    tiltDeg = 15.0,
                    paperTypeName = PaperType.ILFORD_MG_RC.name,
                    latitude = 40.5,
                    longitude = -3.8,
                    locationLabel = "Mirador",
                    installedAtMillis = 1_750_000_000_000L,
                    pickupAtMillis = 1_755_000_000_000L,
                    reminderEnabled = true,
                    isCollected = false,
                    notes = "Bajo la barandilla"
                )
            ),
            customExposures = listOf(
                ExposurePresetEntity(
                    title = "Otoño Pirineos",
                    category = "Solarigrafía",
                    windowTypeName = AstronomicalWindowType.CUSTOM.name,
                    startDayOfYear = 266,
                    endDayOfYear = 355,
                    durationLabel = "90 días",
                    idealFStopRange = "f/200",
                    recommendedPaper = "Ilford Multigrade V RC",
                    climateNote = "Mixto",
                    description = "Ruta pirenaica",
                    isCustom = true
                )
            )
        )

        val json = BackupRestoreManager.serializeBackup(payload)
        val restored = BackupRestoreManager.deserializeBackup(json)
        assertNotNull(restored)
        val restoredActive = restored!!.activeSession
        assertNotNull(restoredActive)
        assertEquals("Pringles Sierra", restoredActive!!.cameraConfig.name)
        assertEquals(2027, restoredActive.window.year)
        assertEquals(24f, restoredActive.horizonProfile.sectorElevationsDeg[4], 0.01f)
        assertEquals(1, restored.savedCameras.size)
        assertEquals("Lata 500", restored.savedCameras.first().name)
        assertEquals(1, restored.deployedCameras.size)
        assertEquals("Bajo la barandilla", restored.deployedCameras.first().notes)
        assertEquals(1, restored.customExposures.size)
        assertEquals("Otoño Pirineos", restored.customExposures.first().title)

        val sessionJson = BackupRestoreManager.serializeSession(session)
        val restoredSession = BackupRestoreManager.deserializeSession(sessionJson)
        assertNotNull(restoredSession)
        assertEquals(40.75, restoredSession!!.location.latitude, 0.0001)

        assertNull(BackupRestoreManager.deserializeBackup("not-valid-json"))
        assertNull(BackupRestoreManager.deserializeBackup("""{"format":"other_app"}"""))
    }

    @Test
    fun photoHorizonCalibrationUpdatesSkylineSectorsNearCameraAim() {
        val calibrated = SolarAstronomyEngine.calibrateHorizonFromPhotoPoints(
            pointsUv = listOf(
                0.20f to 0.35f,
                0.50f to 0.30f,
                0.80f to 0.35f
            ),
            photoAzimuthDeg = 180.0, // South -> sector 4
            photoTiltDeg = 10.0,
            photoFovH = 80.0,
            photoFovV = 60.0,
            baseProfile = HorizonObstructionProfile.CLEAR
        )
        // Upper half points (v=0.30..0.35) with camera tilted +10° should raise South sector (> 15°)
        assertTrue(calibrated.sectorElevationsDeg[4] > 15f)
        // North sector (index 0, opposite to camera view) stays unaffected
        assertEquals(0f, calibrated.sectorElevationsDeg[0], 0.01f)
    }

    @Test
    fun placeSearchNominatimParserClampsAndFiltersEntries() {
        val json = """
            [
              {"lat": "40.4168", "lon": "-3.7038", "display_name": "Madrid, España"},
              {"lat": "95.0", "lon": "-200.0", "display_name": "Extreme Polar Point"},
              {"lat": "bad", "lon": "0.0", "display_name": "Invalid"},
              {"lat": "48.8566", "lon": "2.3522", "display_name": ""}
            ]
        """.trimIndent()
        val results = PlaceSearchService.parseNominatimJson(json)
        assertEquals(2, results.size)
        assertEquals("Madrid, España", results[0].displayName)
        assertEquals(85.0, results[1].latitude, 0.001)
        assertEquals(-180.0, results[1].longitude, 0.001)
    }

    @Test
    fun viewerModesExcludeOpticsAndExposureSeedsExcludePaperReferences() {
        assertEquals(4, ViewerDisplayMode.entries.size)
        assertFalse(ViewerDisplayMode.entries.any { it.name == "OPTICS" })

        val seeds = EstenopoDatabase.defaultExposureSeeds()
        assertTrue(seeds.isNotEmpty())
        assertFalse(seeds.any { it.category.contains("Papel", ignoreCase = true) })
    }

    @Test
    fun multiLanguageStringsAndLocalizersAreCompleteAndSafe() {
        assertEquals(AppLanguage.ES, AppLanguage.resolve(AppLanguage.SYSTEM, Locale("es", "ES")))
        assertEquals(AppLanguage.FR, AppLanguage.resolve(AppLanguage.SYSTEM, Locale("fr", "FR")))
        assertEquals(AppLanguage.DE, AppLanguage.resolve(AppLanguage.SYSTEM, Locale("de", "DE")))
        assertEquals(AppLanguage.PT, AppLanguage.resolve(AppLanguage.SYSTEM, Locale("pt", "PT")))
        assertEquals(AppLanguage.EN, AppLanguage.resolve(AppLanguage.SYSTEM, Locale("ja", "JP")))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromCode("unknown_code"))

        val config = CameraConfig()
        val metrics = PinholeOpticsEngine.computeMetrics(config)
        val seeds = EstenopoDatabase.defaultExposureSeeds()

        val concreteLanguages = listOf(
            AppLanguage.ES,
            AppLanguage.EN,
            AppLanguage.FR,
            AppLanguage.DE,
            AppLanguage.PT
        )

        concreteLanguages.forEach { lang ->
            val strings = stringsFor(lang)
            assertEquals("compassDirections count for $lang", 4, strings.compassDirections.size)
            assertEquals("compassEight count for $lang", 8, strings.compassEight.size)
            assertEquals("monthNamesShort count for $lang", 12, strings.monthNamesShort.size)
            assertTrue(strings.mapLayerSatellite.isNotBlank())
            assertTrue(strings.mapLayerGoogleSatellite.isNotBlank())
            assertTrue(strings.mapLayerStreet.isNotBlank())
            assertTrue(DomainLocalizer.formatDayOfYear(1, lang).isNotBlank())
            assertTrue(DomainLocalizer.formatDayOfYear(365, lang).isNotBlank())
            assertTrue(DomainLocalizer.compassShortLabel(-45.0, strings).isNotBlank())
            assertTrue(DomainLocalizer.compassShortLabel(360.0, strings).isNotBlank())

            val localizedMetrics = OpticsLocalizer.localizeMetrics(config, metrics, lang)
            assertTrue(localizedMetrics.optimalFocalNote.isNotBlank())
            assertTrue(localizedMetrics.needleRecommendation.isNotBlank())
            assertTrue(localizedMetrics.nearestStandardPaper.isNotBlank())

            seeds.forEach { seed ->
                val loc = ExposureSeedLocalizer.localize(seed, lang, strings)
                assertTrue(loc.title.isNotBlank())
                assertTrue(loc.categoryLabel.isNotBlank())
                assertTrue(loc.description.isNotBlank())
            }
        }
    }

    @Test
    fun optimalFramingTiltCapturesUpperAndLowerExtremesIgnoringHorizon() {
        val madrid = GeoLocation(40.4168, -3.7038, "Madrid")
        val ephem = SolarAstronomyEngine.computeEphemerisSummary(madrid.latitude)
        val fullWindow = SolarAstronomyEngine.buildWindowForType(
            type = AstronomicalWindowType.SOLSTICE_TO_SOLSTICE,
            year = 2026,
            isNorthernHemisphere = ephem.isNorthernHemisphere
        )
        val baseConfig = CameraConfig(azimuthDeg = ephem.recommendedAzimuthDeg)
        val metrics = PinholeOpticsEngine.computeMetrics(baseConfig)

        val optimalTilt = SolarAstronomyEngine.computeOptimalFramingTiltDeg(
            config = baseConfig,
            metrics = metrics,
            location = madrid,
            window = fullWindow,
            targetAzimuthDeg = ephem.recommendedAzimuthDeg
        )

        val orientedConfig = baseConfig.copy(tiltDeg = optimalTilt)
        val (_, clearCoverage) = SolarAstronomyEngine.simulateSunTrails(
            config = orientedConfig,
            metrics = metrics,
            location = madrid,
            window = fullWindow,
            horizonProfile = HorizonObstructionProfile.CLEAR
        )

        assertFalse("Upper trails must not clip with optimal tilt ($optimalTilt°)", clearCoverage.clipsTop)
        assertFalse("Lower trails must not clip with optimal tilt ($optimalTilt°)", clearCoverage.clipsBottom)
        assertTrue(
            "Expected >= 95% inside frame with optimal tilt ($optimalTilt°), got ${clearCoverage.percentInsideFrame}%",
            clearCoverage.percentInsideFrame >= 95
        )
        assertEquals(optimalTilt, clearCoverage.recommendedTiltDeg, 0.001)

        // Urban/mountain horizon obstructions must NOT alter the automatic optimal framing tilt
        val (_, urbanCoverage) = SolarAstronomyEngine.simulateSunTrails(
            config = orientedConfig,
            metrics = metrics,
            location = madrid,
            window = fullWindow,
            horizonProfile = HorizonObstructionProfile.URBAN_CANYON
        )
        assertEquals(optimalTilt, urbanCoverage.recommendedTiltDeg, 0.001)

        // Window responsiveness: summer solstice tilt must be steeper than winter solstice tilt
        val summerWindow = SolarAstronomyEngine.buildWindowForType(
            type = AstronomicalWindowType.SUMMER_SOLSTICE,
            year = 2026,
            isNorthernHemisphere = ephem.isNorthernHemisphere
        )
        val winterWindow = SolarAstronomyEngine.buildWindowForType(
            type = AstronomicalWindowType.WINTER_SOLSTICE,
            year = 2026,
            isNorthernHemisphere = ephem.isNorthernHemisphere
        )
        val summerTilt = SolarAstronomyEngine.computeOptimalFramingTiltDeg(
            config = baseConfig,
            metrics = metrics,
            location = madrid,
            window = summerWindow,
            targetAzimuthDeg = ephem.recommendedAzimuthDeg
        )
        val winterTilt = SolarAstronomyEngine.computeOptimalFramingTiltDeg(
            config = baseConfig,
            metrics = metrics,
            location = madrid,
            window = winterWindow,
            targetAzimuthDeg = ephem.recommendedAzimuthDeg
        )
        assertTrue("Expected summerTilt ($summerTilt) > winterTilt ($winterTilt)", summerTilt > winterTilt + 10.0)
    }

    @Test
    fun imageExportFilenamesAndPdfPagePlanningWorkAcrossModes() {
        val paperName = ImageExportHelper.buildSuggestedFilename(ViewerDisplayMode.PAPER_REAL, "Lata Cerveza 500ml!")
        assertTrue(paperName.startsWith("Estenopo_Lata_Cerveza_500ml_Papel_"))
        assertTrue(paperName.endsWith(".png"))

        val blankName = ImageExportHelper.buildSuggestedFilename(ViewerDisplayMode.SIM_3D, "   ")
        assertTrue(blankName.startsWith("Estenopo_Estenopo_3D_"))
        assertTrue(blankName.endsWith(".png"))

        val photoName = ImageExportHelper.buildSuggestedFilename(ViewerDisplayMode.PHOTO_OVERLAY, "Mi Cam")
        assertTrue(photoName.contains("_Foto_"))

        val trailsName = ImageExportHelper.buildSuggestedFilename(ViewerDisplayMode.TECHNICAL_TRAILS, "Mi Cam")
        assertTrue(trailsName.contains("_Trazas_"))

        val config = CameraConfig()
        val metrics = PinholeOpticsEngine.computeMetrics(config)
        val location = GeoLocation(40.4168, -3.7038, "Madrid")
        val window = SolarAstronomyEngine.buildWindowForType(AstronomicalWindowType.SOLSTICE_TO_SOLSTICE, 2026, true)
        val ephem = SolarAstronomyEngine.computeEphemerisSummary(location.latitude)
        val coverage = SolarCoverageStats(100, false, false, 15.0, "OK")

        val baseData = PdfBlueprintData(
            config = config,
            metrics = metrics,
            location = location,
            window = window,
            ephemeris = ephem,
            curves = emptyList(),
            coverage = coverage
        )

        // None selected -> 2 pages (specs + 1:1 cutting template)
        val nonePlan = PdfReportGenerator.buildPdfPagePlan(
            baseData.copy(
                includePaper = false,
                include3D = false,
                includePhoto = false,
                includeTrails = false
            )
        )
        assertEquals(2, nonePlan.totalPages)
        assertTrue(nonePlan.visualizationPages.isEmpty())

        // Photo requested without metadata -> safely omitted
        val missingPhotoPlan = PdfReportGenerator.buildPdfPagePlan(
            baseData.copy(
                includePaper = true,
                include3D = false,
                includePhoto = true,
                includeTrails = false
            )
        )
        assertEquals(3, missingPhotoPlan.totalPages)
        assertEquals(listOf(listOf(ViewerDisplayMode.PAPER_REAL)), missingPhotoPlan.visualizationPages)

        // All 4 selected with photo metadata -> 4 pages (2 gallery pages of 2 cards each + page 1 + template)
        val withPhoto = PhotoOverlayState(
            metadata = PhotoExifMetadata(uriString = "content://photo/1", cameraMakeModel = "Pixel")
        )
        val fullPlan = PdfReportGenerator.buildPdfPagePlan(
            baseData.copy(
                includePaper = true,
                include3D = true,
                includePhoto = true,
                includeTrails = true,
                photoOverlay = withPhoto
            )
        )
        assertEquals(4, fullPlan.totalPages)
        assertEquals(
            listOf(
                listOf(ViewerDisplayMode.PAPER_REAL, ViewerDisplayMode.SIM_3D),
                listOf(ViewerDisplayMode.PHOTO_OVERLAY, ViewerDisplayMode.TECHNICAL_TRAILS)
            ),
            fullPlan.visualizationPages
        )
    }

    @Test
    fun downloadAndPdfVisualizationStringsExistInAllLanguages() {
        val languages = listOf(
            AppLanguage.ES,
            AppLanguage.EN,
            AppLanguage.FR,
            AppLanguage.DE,
            AppLanguage.PT
        )
        languages.forEach { lang ->
            val app = stringsFor(lang)
            assertTrue(app.cdDownloadImage.isNotBlank())
            assertTrue(app.pdfVisualizationsTitle.isNotBlank())
            assertTrue(app.pdfOptPaperLabel.isNotBlank())
            assertTrue(app.pdfOpt3dLabel.isNotBlank())
            assertTrue(app.pdfOptPhotoLabel.isNotBlank())
            assertTrue(app.pdfOptTrailsLabel.isNotBlank())
            assertTrue(app.pdfOptPhotoMissing.isNotBlank())
            assertTrue(app.pdfOptNegSuffix.isNotBlank())
            assertTrue(app.pdfOptPosSuffix.isNotBlank())

            val pdf = pdfStringsFor(lang)
            assertTrue(pdf.pageVisTitle.isNotBlank())
            assertTrue(pdf.pageVisSubtitle.isNotBlank())
            assertTrue(pdf.visPaperTitle.isNotBlank())
            assertTrue(pdf.vis3dTitle.isNotBlank())
            assertTrue(pdf.visPhotoTitle.isNotBlank())
            assertTrue(pdf.visTrailsTitle.isNotBlank())
            assertTrue(pdf.visPaperCaption("Ilford", true, 180).isNotBlank())
            assertTrue(pdf.vis3dCaption(180, 20, 120, 80).isNotBlank())
            assertTrue(pdf.visPhotoCaption("Pixel", 24, 180, 15).isNotBlank())
            assertTrue(pdf.visTrailsCaption(98, 180, 20).isNotBlank())
            assertTrue(pdf.pageNumberLabel(1, 3).contains("1"))

            assertTrue(ViewModelMessages.imageSavedToGallery(lang).isNotBlank())
            assertTrue(ViewModelMessages.imageSaveError(lang).isNotBlank())
            assertTrue(ViewModelMessages.photoRequiredForDownload(lang).isNotBlank())
        }
    }
}
