package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.domain.AstronomicalWindowType
import com.example.domain.CameraConfig
import com.example.domain.ContainerGeometry
import com.example.domain.GeoLocation
import com.example.domain.PinholeOpticsEngine
import com.example.domain.SolarAstronomyEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Estenopo Solar", appName)
    }

    @Test
    fun `rayleigh optimal pinhole and soda can paper dimensions are accurate`() {
        val sodaCan = CameraConfig(
            geometry = ContainerGeometry.CYLINDER,
            diameterOrDepthMm = 66.0,
            heightMm = 115.0,
            paperArcDegrees = 280.0,
            pinholeDiameterMm = 0.36
        )
        val metrics = PinholeOpticsEngine.computeMetrics(sodaCan)
        // Rayleigh for f=66mm: 1.9 * sqrt(66 * 0.00055) ≈ 0.362 mm
        assertEquals(0.362, metrics.rayleighPinholeMm, 0.01)
        // Optimal paper width for Ø66mm, 280 deg: pi * 66 * (280/360) ≈ 161.3 mm
        assertEquals(161.3, metrics.optimalPaperWidthMm, 1.0)
        assertEquals(105.0, metrics.optimalPaperHeightMm, 0.5)
        assertEquals(140.0, metrics.horizontalFovDeg, 0.5)
    }

    @Test
    fun `flat box optimal focal length matches wide-angle formula`() {
        val box = CameraConfig(
            geometry = ContainerGeometry.FLAT_BOX,
            diameterOrDepthMm = 110.0,
            widthMm = 127.0,
            heightMm = 102.0,
            targetBoxFovDeg = 90.0
        )
        val metrics = PinholeOpticsEngine.computeMetrics(box)
        // For 90 deg FOV, tan(45) = 1 -> optimal focal = width / 2 = 63.5 mm
        assertEquals(63.5, metrics.optimalFocalLengthMm, 0.5)
    }

    @Test
    fun `ephemeris and solar trail simulation produce valid curves for northern and southern hemispheres`() {
        val madridEphem = SolarAstronomyEngine.computeEphemerisSummary(40.42)
        assertTrue(madridEphem.isNorthernHemisphere)
        assertEquals(180.0, madridEphem.recommendedAzimuthDeg, 0.1)
        assertEquals(73.0, madridEphem.summerMaxAltDeg, 1.0)

        val buenosAiresEphem = SolarAstronomyEngine.computeEphemerisSummary(-34.60)
        assertTrue(!buenosAiresEphem.isNorthernHemisphere)
        assertEquals(0.0, buenosAiresEphem.recommendedAzimuthDeg, 0.1)

        val config = CameraConfig()
        val metrics = PinholeOpticsEngine.computeMetrics(config)
        val window = SolarAstronomyEngine.buildWindowForType(
            AstronomicalWindowType.SOLSTICE_TO_SOLSTICE,
            year = 2026,
            isNorthernHemisphere = true
        )
        val (curves, coverage) = SolarAstronomyEngine.simulateSunTrails(
            config,
            metrics,
            GeoLocation(40.4168, -3.7038, "Madrid"),
            window
        )
        assertTrue(curves.size >= 15)
        assertTrue(coverage.percentInsideFrame > 50)
    }
}
