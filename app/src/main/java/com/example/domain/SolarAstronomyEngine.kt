package com.example.domain

import java.util.Calendar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

object SolarAstronomyEngine {

    private val monthDays = intArrayOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
    private val monthNamesShort = arrayOf(
        "Ene", "Feb", "Mar", "Abr", "May", "Jun",
        "Jul", "Ago", "Sep", "Oct", "Nov", "Dic"
    )

    const val DAY_MARCH_EQUINOX = 79     // ~20 Mar
    const val DAY_JUNE_SOLSTICE = 172    // ~21 Jun
    const val DAY_SEPT_EQUINOX = 265     // ~22 Sep
    const val DAY_DEC_SOLSTICE = 355     // ~21 Dec

    fun todayDayOfYear(): Int {
        return Calendar.getInstance().get(Calendar.DAY_OF_YEAR).coerceIn(1, 365)
    }

    fun solarDeclinationDeg(dayOfYear: Int): Double {
        val gamma = 2.0 * PI * (dayOfYear - 1) / 365.0
        val declRad = 0.006918 -
            0.399912 * cos(gamma) + 0.070257 * sin(gamma) -
            0.006758 * cos(2 * gamma) + 0.000907 * sin(2 * gamma) -
            0.002697 * cos(3 * gamma) + 0.00148 * sin(3 * gamma)
        return Math.toDegrees(declRad)
    }

    /**
     * Bennett's standard atmospheric refraction formula (in degrees).
     * Lifts the apparent solar disc by ~0.57 deg (34') at the geometric horizon,
     * fading smoothly to ~0 at zenith.
     */
    fun atmosphericRefractionDeg(trueAltitudeDeg: Double): Double {
        if (trueAltitudeDeg < -1.5 || trueAltitudeDeg >= 89.5) return 0.0
        val clamped = trueAltitudeDeg.coerceAtLeast(-1.0)
        val argDeg = clamped + (10.3 / (clamped + 5.11))
        val tanVal = tan(Math.toRadians(argDeg)).coerceAtLeast(1e-4)
        val arcMinutes = 1.02 / tanVal
        return (arcMinutes / 60.0).coerceIn(0.0, 0.85)
    }

    /**
     * Deterministic multi-octave cloud transmission field per day and solar hour,
     * seeded from the exposure start date so the pattern stays stable as you pan/zoom or tweak optics.
     * Returns 0f for dense cloud (breaks the trail), 0.2..0.85 for thin cloud (fades burn), 1f for clear sky.
     */
    fun cloudTransmission(
        startDaySeed: Int,
        dayOfYear: Int,
        solarHour: Double,
        cloudCoverPercent: Int
    ): Float {
        if (cloudCoverPercent <= 0) return 1f
        if (cloudCoverPercent >= 100) return 0f

        val daySeed = (startDaySeed * 31 + dayOfYear * 17).toDouble()
        val p1 = fract(sin(daySeed * 12.9898 + 78.233) * 43758.5453) * 2.0 * PI
        val p2 = fract(sin(daySeed * 93.9898 + 19.13) * 24634.6345) * 2.0 * PI
        val p3 = fract(sin(daySeed * 45.164 + 63.726) * 19582.1234) * 2.0 * PI
        val dayBias = (fract(sin(daySeed * 7.13 + 3.71) * 15731.743) - 0.5) * 0.34

        // Smooth cloud deck variation across the day (large weather fronts + medium cumulus + wispy cirrus)
        val slowFront = sin(solarHour * 0.42 + p1) * 0.48
        val midCumulus = sin(solarHour * 1.18 + p2) * 0.32
        val fineWisp = sin(solarHour * 2.75 + p3) * 0.20

        // Normalize combined noise to [0..1], where higher value means denser cloud
        val cloudDensity = (0.5 + 0.5 * (slowFront + midCumulus + fineWisp) + dayBias).coerceIn(0.0, 1.0)
        val coverFrac = cloudCoverPercent / 100.0

        // Dense clouds block direct sun completely; thin clouds in a soft band around the threshold fade the burn
        val denseThreshold = 1.0 - coverFrac * 0.82
        val thinThreshold = (denseThreshold - 0.22).coerceAtLeast(0.0)

        return when {
            cloudDensity >= denseThreshold -> 0f
            cloudDensity <= thinThreshold -> 1f
            else -> {
                val t = ((denseThreshold - cloudDensity) / (denseThreshold - thinThreshold).coerceAtLeast(1e-4))
                (0.18 + 0.82 * t).toFloat().coerceIn(0f, 1f)
            }
        }
    }

    private fun fract(v: Double): Double = v - kotlin.math.floor(v)

    fun effectiveCloudCoverForDay(dayOfYear: Int, atmosphere: AtmosphereSettings): Int {
        if (atmosphere.useHistoricalClimate && atmosphere.historicalDailyCloudCover.size >= 365) {
            val idx = wrapDay(dayOfYear) - 1
            return atmosphere.historicalDailyCloudCover[idx].roundToInt().coerceIn(0, 95)
        }
        return atmosphere.cloudCoverPercent.coerceIn(0, 95)
    }

    fun formatDayOfYear(dayOfYear: Int): String {
        var remaining = ((dayOfYear - 1) % 365 + 365) % 365 + 1
        for (i in monthDays.indices) {
            if (remaining <= monthDays[i]) {
                return "$remaining ${monthNamesShort[i]}"
            }
            remaining -= monthDays[i]
        }
        return "31 Dic"
    }

    fun wrapDay(day: Int): Int = ((day - 1) % 365 + 365) % 365 + 1

    fun buildWindowForType(
        type: AstronomicalWindowType,
        year: Int,
        isNorthernHemisphere: Boolean
    ): AstronomicalWindow {
        val summerSolstice = if (isNorthernHemisphere) DAY_JUNE_SOLSTICE else DAY_DEC_SOLSTICE
        val winterSolstice = if (isNorthernHemisphere) DAY_DEC_SOLSTICE else DAY_JUNE_SOLSTICE
        val springEquinox = if (isNorthernHemisphere) DAY_MARCH_EQUINOX else DAY_SEPT_EQUINOX
        val autumnEquinox = if (isNorthernHemisphere) DAY_SEPT_EQUINOX else DAY_MARCH_EQUINOX

        return when (type) {
            AstronomicalWindowType.SOLSTICE_TO_SOLSTICE -> AstronomicalWindow(
                type = type,
                year = year,
                startDayOfYear = DAY_JUNE_SOLSTICE,
                endDayOfYear = DAY_DEC_SOLSTICE
            )
            AstronomicalWindowType.EQUINOX_TO_SOLSTICE -> AstronomicalWindow(
                type = type,
                year = year,
                startDayOfYear = DAY_MARCH_EQUINOX,
                endDayOfYear = DAY_JUNE_SOLSTICE
            )
            AstronomicalWindowType.SUMMER_SOLSTICE -> AstronomicalWindow(
                type = type,
                year = year,
                startDayOfYear = wrapDay(summerSolstice - 14),
                endDayOfYear = wrapDay(summerSolstice + 14)
            )
            AstronomicalWindowType.WINTER_SOLSTICE -> AstronomicalWindow(
                type = type,
                year = year,
                startDayOfYear = wrapDay(winterSolstice - 15),
                endDayOfYear = wrapDay(winterSolstice + 15)
            )
            AstronomicalWindowType.SPRING_EQUINOX -> AstronomicalWindow(
                type = type,
                year = year,
                startDayOfYear = wrapDay(springEquinox - 14),
                endDayOfYear = wrapDay(springEquinox + 14)
            )
            AstronomicalWindowType.AUTUMN_EQUINOX -> AstronomicalWindow(
                type = type,
                year = year,
                startDayOfYear = wrapDay(autumnEquinox - 14),
                endDayOfYear = wrapDay(autumnEquinox + 14)
            )
            AstronomicalWindowType.EXPRESS_WEEK -> AstronomicalWindow(
                type = type,
                year = year,
                startDayOfYear = DAY_MARCH_EQUINOX,
                endDayOfYear = DAY_MARCH_EQUINOX + 7
            )
            AstronomicalWindowType.FULL_YEAR -> AstronomicalWindow(
                type = type,
                year = year,
                startDayOfYear = 1,
                endDayOfYear = 365
            )
            AstronomicalWindowType.CUSTOM -> AstronomicalWindow(
                type = type,
                year = year,
                startDayOfYear = DAY_MARCH_EQUINOX,
                endDayOfYear = DAY_JUNE_SOLSTICE
            )
        }
    }

    fun sunPosition(
        latitudeDeg: Double,
        dayOfYear: Int,
        solarHour: Double,
        applyRefraction: Boolean = false
    ): Pair<Double, Double> {
        val latRad = Math.toRadians(latitudeDeg.coerceIn(-89.5, 89.5))
        val declRad = Math.toRadians(solarDeclinationDeg(dayOfYear))
        val hourAngleRad = Math.toRadians((solarHour - 12.0) * 15.0)

        val sinAlt = (sin(latRad) * sin(declRad) + cos(latRad) * cos(declRad) * cos(hourAngleRad))
            .coerceIn(-1.0, 1.0)
        val altRad = asin(sinAlt)

        val cosAlt = cos(altRad).coerceAtLeast(1e-6)
        val cosAz = ((sin(declRad) - sin(latRad) * sinAlt) / (cos(latRad) * cosAlt))
            .coerceIn(-1.0, 1.0)
        var azDeg = Math.toDegrees(acos(cosAz))
        if (hourAngleRad > 0.0) {
            azDeg = 360.0 - azDeg
        }
        val trueAltDeg = Math.toDegrees(altRad)
        val apparentAltDeg = if (applyRefraction) {
            trueAltDeg + atmosphericRefractionDeg(trueAltDeg)
        } else {
            trueAltDeg
        }
        return apparentAltDeg to azDeg
    }

    fun computeEphemerisSummary(latitudeDeg: Double): SolarEphemerisSummary {
        val isNorth = latitudeDeg >= 0.0
        val absLat = abs(latitudeDeg).coerceIn(0.0, 89.0)
        val summerDecl = 23.44
        val winterDecl = -23.44

        val summerMaxAlt = (90.0 - abs(absLat - summerDecl)).coerceIn(0.0, 90.0)
        val winterMaxAlt = (90.0 - abs(absLat - winterDecl)).coerceIn(-25.0, 90.0)
        val equinoxMaxAlt = (90.0 - absLat).coerceIn(0.0, 90.0)

        val summerDaylight = daylightHours(absLat, summerDecl)
        val winterDaylight = daylightHours(absLat, winterDecl)

        val summerRiseAz = sunriseAzimuthDeg(latitudeDeg, if (isNorth) summerDecl else winterDecl)
        val winterRiseAz = sunriseAzimuthDeg(latitudeDeg, if (isNorth) winterDecl else summerDecl)

        val recAzimuth = if (isNorth) 180.0 else 0.0
        val recTilt = (summerMaxAlt * 0.52).coerceIn(5.0, 50.0)

        return SolarEphemerisSummary(
            hemisphereLabel = if (isNorth) "Hemisferio Norte" else "Hemisferio Sur",
            isNorthernHemisphere = isNorth,
            recommendedAzimuthDeg = recAzimuth,
            recommendedTiltDeg = recTilt,
            summerMaxAltDeg = summerMaxAlt,
            winterMaxAltDeg = winterMaxAlt,
            equinoxMaxAltDeg = equinoxMaxAlt,
            summerSunriseAzDeg = summerRiseAz,
            summerSunsetAzDeg = (360.0 - summerRiseAz) % 360.0,
            winterSunriseAzDeg = winterRiseAz,
            winterSunsetAzDeg = (360.0 - winterRiseAz) % 360.0,
            summerDaylightHours = summerDaylight,
            winterDaylightHours = winterDaylight
        )
    }

    private fun daylightHours(absLatDeg: Double, declDeg: Double): Double {
        val cosH0 = -tan(Math.toRadians(absLatDeg)) * tan(Math.toRadians(declDeg))
        return when {
            cosH0 <= -1.0 -> 24.0
            cosH0 >= 1.0 -> 0.0
            else -> 2.0 * Math.toDegrees(acos(cosH0)) / 15.0
        }
    }

    private fun sunriseAzimuthDeg(latDeg: Double, declDeg: Double): Double {
        val cosAz = (sin(Math.toRadians(declDeg)) / cos(Math.toRadians(latDeg.coerceIn(-89.0, 89.0))))
            .coerceIn(-1.0, 1.0)
        return Math.toDegrees(acos(cosAz))
    }

    fun horizonElevationAtAzimuth(azDeg: Double, profile: HorizonObstructionProfile): Double {
        val sectors = profile.sectorElevationsDeg
        if (sectors.size != 8) return 0.0
        val normAz = ((azDeg % 360.0) + 360.0) % 360.0
        val pos = normAz / 45.0
        val idx0 = pos.toInt() % 8
        val idx1 = (idx0 + 1) % 8
        val frac = pos - pos.toInt()
        val e0 = sectors[idx0].toDouble()
        val e1 = sectors[idx1].toDouble()
        return e0 + (e1 - e0) * frac
    }

    /**
     * Computes the optimal vertical camera tilt (in -20°..60°) to frame both the highest and
     * lowest solar trails across the active capture window inside the camera's paper bounds (v in 0..1),
     * discarding horizon obstructions and below-horizon ground space.
     */
    fun computeOptimalFramingTiltDeg(
        config: CameraConfig,
        metrics: OpticsMetrics,
        location: GeoLocation,
        window: AstronomicalWindow,
        atmosphere: AtmosphereSettings = AtmosphereSettings(),
        targetAzimuthDeg: Double = computeEphemerisSummary(location.latitude).recommendedAzimuthDeg
    ): Double {
        val totalDays = window.durationDays.coerceIn(1, 365)
        val trackCount = totalDays.coerceAtMost(16)
        val sampledDays = LinkedHashSet<Int>()
        for (i in 0 until trackCount) {
            val offset = if (trackCount == 1) 0 else ((i.toDouble() / (trackCount - 1)) * (totalDays - 1)).toInt()
            sampledDays.add(wrapDay(window.startDayOfYear + offset))
        }
        listOf(DAY_MARCH_EQUINOX, DAY_JUNE_SOLSTICE, DAY_SEPT_EQUINOX, DAY_DEC_SOLSTICE).forEach { milestone ->
            if (isDayInWindow(milestone, window.startDayOfYear, window.endDayOfYear)) {
                sampledDays.add(milestone)
            }
        }

        val horizonCutoffDeg = if (atmosphere.atmosphericRefraction) -0.25 else 0.0
        val skyVectors = mutableListOf<Triple<Double, Double, Double>>() // fwdHoriz, rightHoriz, upHoriz

        for (day in sampledDays) {
            var hour = 0.0
            while (hour <= 24.0) {
                val (altDeg, azDeg) = sunPosition(
                    latitudeDeg = location.latitude,
                    dayOfYear = day,
                    solarHour = hour,
                    applyRefraction = atmosphere.atmosphericRefraction
                )
                if (altDeg >= horizonCutoffDeg) {
                    val altRad = Math.toRadians(altDeg)
                    val deltaAzRad = Math.toRadians(azDeg - targetAzimuthDeg)
                    skyVectors.add(
                        Triple(
                            cos(altRad) * cos(deltaAzRad),
                            cos(altRad) * sin(deltaAzRad),
                            sin(altRad)
                        )
                    )
                }
                hour += 0.25
            }
        }

        val fallbackTilt = computeEphemerisSummary(location.latitude).recommendedTiltDeg
        if (skyVectors.isEmpty()) return fallbackTilt

        val paperW = metrics.optimalPaperWidthMm
        val paperH = metrics.optimalPaperHeightMm
        val focal = metrics.focalLengthMm
        val halfHorizFovDeg = metrics.horizontalFovDeg / 2.0 + 1e-4

        var bestTilt = fallbackTilt
        var bestWorstClip = Float.POSITIVE_INFINITY
        var bestTotalClip = Float.POSITIVE_INFINITY
        var bestCenterError = Float.POSITIVE_INFINITY
        var foundAny = false

        for (candidateTilt in -20..60) {
            val tiltRad = Math.toRadians(candidateTilt.toDouble())
            val cosTilt = cos(tiltRad)
            val sinTilt = sin(tiltRad)

            var minV = Float.POSITIVE_INFINITY
            var maxV = Float.NEGATIVE_INFINITY
            var projectedCount = 0

            for ((fwdHoriz, rightHoriz, upHoriz) in skyVectors) {
                val camFwd = fwdHoriz * cosTilt + upHoriz * sinTilt
                if (camFwd <= 0.05) continue

                val localAzRad = atan2(rightHoriz, camFwd)
                if (abs(Math.toDegrees(localAzRad)) > halfHorizFovDeg) continue

                val camUp = -fwdHoriz * sinTilt + upHoriz * cosTilt
                val horizDist = kotlin.math.hypot(camFwd, rightHoriz)
                val localElevRad = atan2(camUp, horizDist)

                val (u, v) = projectRayOntoPaper(
                    geometry = config.geometry,
                    localAzRad = localAzRad,
                    localElevRad = localElevRad,
                    focalMm = focal,
                    paperWidthMm = paperW,
                    paperHeightMm = paperH,
                    paperArcDeg = config.paperArcDegrees,
                    pinholeOffsetMm = config.pinholeVerticalOffsetMm
                )
                if (u in 0f..1f) {
                    if (v < minV) minV = v
                    if (v > maxV) maxV = v
                    projectedCount++
                }
            }

            if (projectedCount == 0) continue

            val topClip = (-minV).coerceAtLeast(0f)
            val bottomClip = (maxV - 1f).coerceAtLeast(0f)
            val worstClip = maxOf(topClip, bottomClip)
            val totalClip = topClip + bottomClip
            val centerError = abs(((minV + maxV) * 0.5f) - 0.5f)

            val isBetter = !foundAny ||
                worstClip < bestWorstClip - 1e-4f ||
                (abs(worstClip - bestWorstClip) <= 1e-4f && totalClip < bestTotalClip - 1e-4f) ||
                (abs(worstClip - bestWorstClip) <= 1e-4f && abs(totalClip - bestTotalClip) <= 1e-4f && centerError < bestCenterError)

            if (isBetter) {
                foundAny = true
                bestTilt = candidateTilt.toDouble()
                bestWorstClip = worstClip
                bestTotalClip = totalClip
                bestCenterError = centerError
            }
        }

        return bestTilt
    }

    fun simulateSunTrails(
        config: CameraConfig,
        metrics: OpticsMetrics,
        location: GeoLocation,
        window: AstronomicalWindow,
        atmosphere: AtmosphereSettings = AtmosphereSettings(),
        horizonProfile: HorizonObstructionProfile = HorizonObstructionProfile.CLEAR
    ): Pair<List<SolarTrailCurve>, SolarCoverageStats> {
        val totalDays = window.durationDays.coerceIn(1, 365)
        // Richer track density for realistic solargraphy paper rendering while remaining silky fast
        val trackCount = when {
            totalDays <= 14 -> totalDays
            totalDays <= 45 -> 18
            else -> 26
        }

        val sampledDays = LinkedHashSet<Int>()
        for (i in 0 until trackCount) {
            val offset = if (trackCount == 1) 0 else ((i.toDouble() / (trackCount - 1)) * (totalDays - 1)).toInt()
            sampledDays.add(wrapDay(window.startDayOfYear + offset))
        }
        listOf(DAY_MARCH_EQUINOX, DAY_JUNE_SOLSTICE, DAY_SEPT_EQUINOX, DAY_DEC_SOLSTICE).forEach { milestone ->
            if (isDayInWindow(milestone, window.startDayOfYear, window.endDayOfYear)) {
                sampledDays.add(milestone)
            }
        }

        val camTiltRad = Math.toRadians(config.tiltDeg)
        val cosTilt = cos(camTiltRad)
        val sinTilt = sin(camTiltRad)

        val paperW = metrics.optimalPaperWidthMm
        val paperH = metrics.optimalPaperHeightMm
        val focal = metrics.focalLengthMm

        val curves = mutableListOf<SolarTrailCurve>()
        var totalVisibleSunSamples = 0
        var insideFrameSamples = 0
        var clipsTop = false
        var clipsBottom = false

        val isNorth = location.latitude >= 0.0
        // Apparent solar limb reaches horizon at -0.27° with refraction, 0.0° geometric without
        val horizonCutoffDeg = if (atmosphere.atmosphericRefraction) -0.25 else 0.0

        for (day in sampledDays) {
            val decl = solarDeclinationDeg(day)
            val seasonProgress = if (isNorth) {
                ((decl + 23.44) / 46.88).toFloat().coerceIn(0f, 1f)
            } else {
                ((-decl + 23.44) / 46.88).toFloat().coerceIn(0f, 1f)
            }

            val eventTag = when {
                abs(day - DAY_JUNE_SOLSTICE) <= 1 -> if (isNorth) "Solst. Verano" else "Solst. Invierno"
                abs(day - DAY_DEC_SOLSTICE) <= 1 -> if (isNorth) "Solst. Invierno" else "Solst. Verano"
                abs(day - DAY_MARCH_EQUINOX) <= 1 -> if (isNorth) "Eq. Primavera" else "Eq. Otoño"
                abs(day - DAY_SEPT_EQUINOX) <= 1 -> if (isNorth) "Eq. Otoño" else "Eq. Primavera"
                else -> null
            }

            val points = mutableListOf<SolarTrailPoint>()
            // 10-minute step for crisp cloud breaks & smooth horizon refraction curve
            var hour = 0.0
            while (hour <= 24.0) {
                val (altDeg, azDeg) = sunPosition(
                    latitudeDeg = location.latitude,
                    dayOfYear = day,
                    solarHour = hour,
                    applyRefraction = atmosphere.atmosphericRefraction
                )
                val obsElevDeg = horizonElevationAtAzimuth(azDeg, horizonProfile)
                val effectiveCutoffDeg = maxOf(horizonCutoffDeg, obsElevDeg)
                if (altDeg >= effectiveCutoffDeg) {
                    val altRad = Math.toRadians(altDeg)
                    val deltaAzRad = Math.toRadians(azDeg - config.azimuthDeg)

                    val fwdHoriz = cos(altRad) * cos(deltaAzRad)
                    val rightHoriz = cos(altRad) * sin(deltaAzRad)
                    val upHoriz = sin(altRad)

                    val camFwd = fwdHoriz * cosTilt + upHoriz * sinTilt
                    val camUp = -fwdHoriz * sinTilt + upHoriz * cosTilt
                    val camRight = rightHoriz

                    if (camFwd > 0.05) {
                        val localAzRad = atan2(camRight, camFwd)
                        val horizDist = kotlin.math.hypot(camFwd, camRight)
                        val localElevRad = atan2(camUp, horizDist)

                        val (u, v) = projectRayOntoPaper(
                            geometry = config.geometry,
                            localAzRad = localAzRad,
                            localElevRad = localElevRad,
                            focalMm = focal,
                            paperWidthMm = paperW,
                            paperHeightMm = paperH,
                            paperArcDeg = config.paperArcDegrees,
                            pinholeOffsetMm = config.pinholeVerticalOffsetMm
                        )

                        val inBounds = u in 0f..1f && v in 0f..1f
                        if (abs(Math.toDegrees(localAzRad)) <= metrics.horizontalFovDeg / 2.0) {
                            totalVisibleSunSamples++
                            if (inBounds) insideFrameSamples++
                            if (v < 0f && u in 0.05f..0.95f) clipsTop = true
                            if (v > 1f && u in 0.05f..0.95f) clipsBottom = true
                        }

                        // Atmospheric extinction near horizon + cloud transmission
                        val horizonExtinction = (altDeg / 8.0).coerceIn(0.35, 1.0).toFloat()
                        val cloudTrans = if (atmosphere.cloudyWeather) {
                            cloudTransmission(
                                startDaySeed = window.startDayOfYear,
                                dayOfYear = day,
                                solarHour = hour,
                                cloudCoverPercent = effectiveCloudCoverForDay(day, atmosphere)
                            )
                        } else {
                            1f
                        }

                        if (u in -0.15f..1.15f && v in -0.15f..1.15f) {
                            points.add(
                                SolarTrailPoint(
                                    u = u,
                                    v = v,
                                    altitudeDeg = altDeg,
                                    azimuthDeg = azDeg,
                                    inBounds = inBounds,
                                    transmission = (cloudTrans * horizonExtinction).coerceIn(0f, 1f)
                                )
                            )
                        }
                    }
                }
                hour += 0.1667
            }

            if (points.size >= 2) {
                curves.add(
                    SolarTrailCurve(
                        dayOfYear = day,
                        dateLabel = formatDayOfYear(day),
                        seasonProgress = seasonProgress,
                        isHighlightEvent = eventTag != null,
                        eventTag = eventTag,
                        points = points
                    )
                )
            }
        }

        val coveragePct = if (totalVisibleSunSamples > 0) {
            ((insideFrameSamples.toDouble() / totalVisibleSunSamples) * 100.0).toInt().coerceIn(0, 100)
        } else 0

        val ephem = computeEphemerisSummary(location.latitude)
        val optimalTiltDeg = computeOptimalFramingTiltDeg(
            config = config,
            metrics = metrics,
            location = location,
            window = window,
            atmosphere = atmosphere,
            targetAzimuthDeg = ephem.recommendedAzimuthDeg
        )
        val framingMsg = when {
            totalVisibleSunSamples == 0 -> "El sol no entra en el encuadre. Orienta hacia ${if (isNorth) "el Sur (180°)" else "el Norte (0°)"}."
            clipsTop && clipsBottom -> "Las trazas exceden el alto del papel. Usa mayor altura o menor focal."
            clipsTop -> "Trazas superiores recortadas. Aumenta la inclinación vertical (+5° a +15°)."
            clipsBottom -> "Trazas bajas recortadas. Reduce ligeramente la inclinación."
            coveragePct >= 85 -> "Encuadre óptimo: $coveragePct% de las trazas dentro del papel."
            else -> "Cobertura del $coveragePct%. Ajusta acimut o inclinación."
        }

        return curves to SolarCoverageStats(
            percentInsideFrame = coveragePct,
            clipsTop = clipsTop,
            clipsBottom = clipsBottom,
            recommendedTiltDeg = optimalTiltDeg,
            framingMessage = framingMsg
        )
    }

    private fun projectRayOntoPaper(
        geometry: ContainerGeometry,
        localAzRad: Double,
        localElevRad: Double,
        focalMm: Double,
        paperWidthMm: Double,
        paperHeightMm: Double,
        paperArcDeg: Double,
        pinholeOffsetMm: Double
    ): Pair<Float, Float> {
        return if (geometry == ContainerGeometry.CYLINDER) {
            val halfArcRad = Math.toRadians(paperArcDeg / 2.0)
            val u = 0.5 + (2.0 * localAzRad) / (2.0 * halfArcRad)
            val rayHorizLength = focalMm * cos(localAzRad)
            val yMm = rayHorizLength * tan(localElevRad) - pinholeOffsetMm
            val v = 0.5 - (yMm / paperHeightMm)
            u.toFloat() to v.toFloat()
        } else {
            val xMm = focalMm * tan(localAzRad)
            val rayDist = focalMm / cos(localAzRad).coerceAtLeast(0.1)
            val yMm = rayDist * tan(localElevRad) - pinholeOffsetMm
            val u = 0.5 + (xMm / paperWidthMm)
            val v = 0.5 - (yMm / paperHeightMm)
            u.toFloat() to v.toFloat()
        }
    }

    fun computeHorizonCurve(
        config: CameraConfig,
        metrics: OpticsMetrics,
        horizonProfile: HorizonObstructionProfile = HorizonObstructionProfile.CLEAR
    ): List<Pair<Float, Float>> {
        val tiltRad = Math.toRadians(config.tiltDeg)
        val cosTilt = cos(tiltRad)
        val sinTilt = sin(tiltRad)
        val halfFov = metrics.horizontalFovDeg / 2.0 + 4.0
        val points = mutableListOf<Pair<Float, Float>>()

        var deg = -halfFov
        while (deg <= halfFov) {
            val worldAz = (config.azimuthDeg + deg + 360.0) % 360.0
            val obsElevDeg = horizonElevationAtAzimuth(worldAz, horizonProfile)
            val obsElevRad = Math.toRadians(obsElevDeg)
            val azRad = Math.toRadians(deg)

            val fwdH = cos(obsElevRad) * cos(azRad)
            val rightH = cos(obsElevRad) * sin(azRad)
            val upH = sin(obsElevRad)

            val camFwd = fwdH * cosTilt + upH * sinTilt
            val camUp = -fwdH * sinTilt + upH * cosTilt
            if (camFwd > 0.05) {
                val localAz = atan2(rightH, camFwd)
                val localEl = atan2(camUp, kotlin.math.hypot(camFwd, rightH))
                val (u, v) = projectRayOntoPaper(
                    geometry = config.geometry,
                    localAzRad = localAz,
                    localElevRad = localEl,
                    focalMm = metrics.focalLengthMm,
                    paperWidthMm = metrics.optimalPaperWidthMm,
                    paperHeightMm = metrics.optimalPaperHeightMm,
                    paperArcDeg = config.paperArcDegrees,
                    pinholeOffsetMm = config.pinholeVerticalOffsetMm
                )
                points.add(u to v)
            }
            deg += 2.0
        }
        return points
    }

    /**
     * Inverse-projects normalized paper coordinates (u, v) in [0..1] back through the pinhole
     * into a 3D unit vector on the celestial dome (+Y = Zenith, -Z = North, +X = East, +Z = South).
     */
    fun inverseProjectPaperRay(
        u: Float,
        v: Float,
        config: CameraConfig,
        metrics: OpticsMetrics
    ): Triple<Float, Float, Float> {
        val focalMm = metrics.focalLengthMm.coerceAtLeast(10.0)
        val paperWidthMm = metrics.optimalPaperWidthMm
        val paperHeightMm = metrics.optimalPaperHeightMm

        val yMm = (0.5 - v.toDouble()) * paperHeightMm + config.pinholeVerticalOffsetMm
        val localAzRad: Double
        val localElevRad: Double

        if (config.geometry == ContainerGeometry.CYLINDER) {
            val halfArcRad = Math.toRadians(config.paperArcDegrees.coerceIn(120.0, 320.0) / 2.0)
            localAzRad = (u.toDouble() - 0.5) * halfArcRad
            val rayHorizLen = (focalMm * cos(localAzRad)).coerceAtLeast(1.0)
            localElevRad = atan2(yMm, rayHorizLen)
        } else {
            val xMm = (u.toDouble() - 0.5) * paperWidthMm
            localAzRad = atan2(xMm, focalMm)
            val rayDist = kotlin.math.hypot(focalMm, xMm).coerceAtLeast(1.0)
            localElevRad = atan2(yMm, rayDist)
        }

        val cosEl = cos(localElevRad)
        val localFwd = cosEl * cos(localAzRad)
        val localRight = cosEl * sin(localAzRad)
        val localUp = sin(localElevRad)

        val azRad = Math.toRadians(config.azimuthDeg)
        val tiltRad = Math.toRadians(config.tiltDeg)
        val cosAz = cos(azRad)
        val sinAz = sin(azRad)
        val cosTilt = cos(tiltRad)
        val sinTilt = sin(tiltRad)

        // Camera basis vectors in world space (+Y = Zenith, -Z = North, +X = East, +Z = South)
        val fwdX = cosTilt * sinAz
        val fwdY = sinTilt
        val fwdZ = -cosTilt * cosAz

        val rightX = cosAz
        val rightY = 0.0
        val rightZ = sinAz

        val upX = -sinTilt * sinAz
        val upY = cosTilt
        val upZ = sinTilt * cosAz

        val wx = localFwd * fwdX + localRight * rightX + localUp * upX
        val wy = localFwd * fwdY + localRight * rightY + localUp * upY
        val wz = localFwd * fwdZ + localRight * rightZ + localUp * upZ

        val len = kotlin.math.sqrt(wx * wx + wy * wy + wz * wz).coerceAtLeast(1e-6)
        return Triple((wx / len).toFloat(), (wy / len).toFloat(), (wz / len).toFloat())
    }

    /**
     * Generates 3D celestial vault solar arcs (unit sphere coordinates) for the selected window,
     * applying Bennett atmospheric refraction and deterministic cloud cover transmission.
     */
    fun simulateDomeArcs3D(
        location: GeoLocation,
        window: AstronomicalWindow,
        atmosphere: AtmosphereSettings,
        horizonProfile: HorizonObstructionProfile = HorizonObstructionProfile.CLEAR
    ): List<SolarDomeArc3D> {
        val totalDays = window.durationDays.coerceIn(1, 365)
        val trackCount = when {
            totalDays <= 14 -> totalDays
            totalDays <= 45 -> 16
            else -> 22
        }

        val sampledDays = LinkedHashSet<Int>()
        for (i in 0 until trackCount) {
            val offset = if (trackCount == 1) 0 else ((i.toDouble() / (trackCount - 1)) * (totalDays - 1)).toInt()
            sampledDays.add(wrapDay(window.startDayOfYear + offset))
        }
        listOf(DAY_MARCH_EQUINOX, DAY_JUNE_SOLSTICE, DAY_SEPT_EQUINOX, DAY_DEC_SOLSTICE).forEach { milestone ->
            if (isDayInWindow(milestone, window.startDayOfYear, window.endDayOfYear)) {
                sampledDays.add(milestone)
            }
        }

        val isNorth = location.latitude >= 0.0
        val horizonCutoffDeg = if (atmosphere.atmosphericRefraction) -0.25 else 0.0
        val arcs = mutableListOf<SolarDomeArc3D>()

        for (day in sampledDays) {
            val decl = solarDeclinationDeg(day)
            val seasonProgress = if (isNorth) {
                ((decl + 23.44) / 46.88).toFloat().coerceIn(0f, 1f)
            } else {
                ((-decl + 23.44) / 46.88).toFloat().coerceIn(0f, 1f)
            }
            val isHighlight = abs(day - DAY_JUNE_SOLSTICE) <= 1 ||
                abs(day - DAY_DEC_SOLSTICE) <= 1 ||
                abs(day - DAY_MARCH_EQUINOX) <= 1 ||
                abs(day - DAY_SEPT_EQUINOX) <= 1

            val pts = mutableListOf<SolarDomePoint3D>()
            var hour = 0.0
            while (hour <= 24.0) {
                val (altDeg, azDeg) = sunPosition(
                    latitudeDeg = location.latitude,
                    dayOfYear = day,
                    solarHour = hour,
                    applyRefraction = atmosphere.atmosphericRefraction
                )
                val obsElevDeg = horizonElevationAtAzimuth(azDeg, horizonProfile)
                val effectiveCutoffDeg = maxOf(horizonCutoffDeg, obsElevDeg)
                if (altDeg >= effectiveCutoffDeg) {
                    val altRad = Math.toRadians(altDeg.coerceAtLeast(0.0))
                    val azRad = Math.toRadians(azDeg)
                    val x = (cos(altRad) * sin(azRad)).toFloat()
                    val y = sin(altRad).toFloat()
                    val z = (-cos(altRad) * cos(azRad)).toFloat()

                    val horizonExt = (altDeg / 8.0).coerceIn(0.35, 1.0).toFloat()
                    val cloudTrans = if (atmosphere.cloudyWeather) {
                        cloudTransmission(
                            startDaySeed = window.startDayOfYear,
                            dayOfYear = day,
                            solarHour = hour,
                            cloudCoverPercent = effectiveCloudCoverForDay(day, atmosphere)
                        )
                    } else 1f

                    pts.add(
                        SolarDomePoint3D(
                            x = x,
                            y = y,
                            z = z,
                            altitudeDeg = altDeg,
                            transmission = (cloudTrans * horizonExt).coerceIn(0f, 1f)
                        )
                    )
                }
                hour += 0.2
            }

            if (pts.size >= 2) {
                arcs.add(
                    SolarDomeArc3D(
                        dayOfYear = day,
                        seasonProgress = seasonProgress,
                        isHighlightEvent = isHighlight,
                        points = pts
                    )
                )
            }
        }
        return arcs
    }

    /**
     * Computes exact 3D sun direction and inverted pinhole ray impact inside the camera container
     * for the animated 3D sun-ray scrubber.
     */
    fun computeSunRaySample3D(
        dayOfYear: Int,
        solarHour: Double,
        config: CameraConfig,
        metrics: OpticsMetrics,
        location: GeoLocation,
        atmosphere: AtmosphereSettings,
        horizonProfile: HorizonObstructionProfile = HorizonObstructionProfile.CLEAR
    ): SunRaySample3D {
        val (altDeg, azDeg) = sunPosition(
            latitudeDeg = location.latitude,
            dayOfYear = wrapDay(dayOfYear),
            solarHour = solarHour,
            applyRefraction = atmosphere.atmosphericRefraction
        )
        val horizonCutoffDeg = if (atmosphere.atmosphericRefraction) -0.25 else 0.0
        val obsElevDeg = horizonElevationAtAzimuth(azDeg, horizonProfile)
        val isAboveHorizon = altDeg >= maxOf(horizonCutoffDeg, obsElevDeg)

        val altRad = Math.toRadians(altDeg)
        val azRad = Math.toRadians(azDeg)
        val sunX = (cos(altRad) * sin(azRad)).toFloat()
        val sunY = sin(altRad).toFloat()
        val sunZ = (-cos(altRad) * cos(azRad)).toFloat()

        val camTiltRad = Math.toRadians(config.tiltDeg)
        val cosTilt = cos(camTiltRad)
        val sinTilt = sin(camTiltRad)
        val deltaAzRad = Math.toRadians(azDeg - config.azimuthDeg)

        val fwdH = cos(altRad) * cos(deltaAzRad)
        val rightH = cos(altRad) * sin(deltaAzRad)
        val upH = sin(altRad)

        val camFwd = fwdH * cosTilt + upH * sinTilt
        val camUp = -fwdH * sinTilt + upH * cosTilt
        val camRight = rightH

        if (!isAboveHorizon || camFwd <= 0.05) {
            return SunRaySample3D(
                dayOfYear = wrapDay(dayOfYear),
                solarHour = solarHour,
                sunX = sunX,
                sunY = sunY,
                sunZ = sunZ,
                altitudeDeg = altDeg,
                azimuthDeg = azDeg,
                isAboveHorizon = isAboveHorizon,
                paperU = null,
                paperV = null,
                hitLocalX = null,
                hitLocalY = null,
                hitLocalZ = null,
                isInsidePaper = false
            )
        }

        val localAzRad = atan2(camRight, camFwd)
        val localElevRad = atan2(camUp, kotlin.math.hypot(camFwd, camRight))
        val (u, v) = projectRayOntoPaper(
            geometry = config.geometry,
            localAzRad = localAzRad,
            localElevRad = localElevRad,
            focalMm = metrics.focalLengthMm,
            paperWidthMm = metrics.optimalPaperWidthMm,
            paperHeightMm = metrics.optimalPaperHeightMm,
            paperArcDeg = config.paperArcDegrees,
            pinholeOffsetMm = config.pinholeVerticalOffsetMm
        )
        val inside = u in 0f..1f && v in 0f..1f

        // Compute inverted physical impact point in camera-local 3D model coordinates
        // (matching SolarDome3DRenderer.build3DCameraModel scale)
        val scaleMm = 1.35f / maxOf(metrics.focalLengthMm.toFloat(), 55f)
        val hitX: Float
        val hitY: Float
        val hitZ: Float

        if (config.geometry == ContainerGeometry.CYLINDER) {
            val radius = (config.diameterOrDepthMm.toFloat() / 2f) * scaleMm
            val halfH = (config.heightMm.toFloat() / 2f) * scaleMm
            val paperR = radius * 0.92f
            val paperHalfH = halfH * 0.88f
            val centerZ = -radius
            val halfPaperArc = Math.toRadians(config.paperArcDegrees.coerceIn(120.0, 320.0) / 2.0)
            val angle = ((u - 0.5f) * 2.0 * halfPaperArc)
            hitX = -(paperR * sin(angle)).toFloat()
            hitZ = centerZ - (paperR * cos(angle)).toFloat()
            hitY = (v - 0.5f) * 2f * paperHalfH
        } else {
            val depth = config.diameterOrDepthMm.toFloat() * scaleMm
            val halfW = (config.widthMm.toFloat() / 2f) * scaleMm
            val halfH = (config.heightMm.toFloat() / 2f) * scaleMm
            hitX = -(u - 0.5f) * 2f * halfW * 0.92f
            hitY = (v - 0.5f) * 2f * halfH * 0.92f
            hitZ = -depth * 0.98f
        }

        return SunRaySample3D(
            dayOfYear = wrapDay(dayOfYear),
            solarHour = solarHour,
            sunX = sunX,
            sunY = sunY,
            sunZ = sunZ,
            altitudeDeg = altDeg,
            azimuthDeg = azDeg,
            isAboveHorizon = isAboveHorizon,
            paperU = u,
            paperV = v,
            hitLocalX = hitX,
            hitLocalY = hitY,
            hitLocalZ = hitZ,
            isInsidePaper = inside
        )
    }

    /**
     * Projects a 3D world sky direction (+Y = Zenith, -Z = North, +X = East, +Z = South)
     * onto normalized rectilinear photo coordinates (u, v) in [0..1] for a camera pointed at
     * (photoAzimuthDeg, photoTiltDeg) with angular FOV (photoFovH, photoFovV).
     */
    fun projectWorldDirectionToRectilinearUv(
        wx: Double,
        wy: Double,
        wz: Double,
        photoAzimuthDeg: Double,
        photoTiltDeg: Double,
        photoFovH: Double,
        photoFovV: Double
    ): Pair<Float, Float>? {
        val azRad = Math.toRadians(photoAzimuthDeg)
        val tiltRad = Math.toRadians(photoTiltDeg)
        val cosAz = cos(azRad)
        val sinAz = sin(azRad)
        val cosTilt = cos(tiltRad)
        val sinTilt = sin(tiltRad)

        val fwdX = cosTilt * sinAz
        val fwdY = sinTilt
        val fwdZ = -cosTilt * cosAz

        val rightX = cosAz
        val rightZ = sinAz

        val upX = -sinTilt * sinAz
        val upY = cosTilt
        val upZ = sinTilt * cosAz

        val camFwd = wx * fwdX + wy * fwdY + wz * fwdZ
        if (camFwd <= 0.08) return null

        val camRight = wx * rightX + wz * rightZ
        val camUp = wx * upX + wy * upY + wz * upZ

        val tanHalfH = tan(Math.toRadians(photoFovH.coerceIn(10.0, 150.0) / 2.0)).coerceAtLeast(0.05)
        val tanHalfV = tan(Math.toRadians(photoFovV.coerceIn(10.0, 150.0) / 2.0)).coerceAtLeast(0.05)

        val ndcX = (camRight / camFwd) / tanHalfH
        val ndcY = (camUp / camFwd) / tanHalfV
        val u = (0.5 + 0.5 * ndcX).toFloat()
        val v = (0.5 - 0.5 * ndcY).toFloat()
        return u to v
    }

    /**
     * Simulates solar trails projected into a rectilinear camera photograph (using EXIF focal FOV).
     */
    fun simulateRectilinearPhotoTrails(
        photoAzimuthDeg: Double,
        photoTiltDeg: Double,
        photoFovH: Double,
        photoFovV: Double,
        location: GeoLocation,
        window: AstronomicalWindow,
        atmosphere: AtmosphereSettings = AtmosphereSettings(),
        horizonProfile: HorizonObstructionProfile = HorizonObstructionProfile.CLEAR
    ): List<SolarTrailCurve> {
        val totalDays = window.durationDays.coerceIn(1, 365)
        val trackCount = when {
            totalDays <= 14 -> totalDays
            totalDays <= 45 -> 18
            else -> 26
        }

        val sampledDays = LinkedHashSet<Int>()
        for (i in 0 until trackCount) {
            val offset = if (trackCount == 1) 0 else ((i.toDouble() / (trackCount - 1)) * (totalDays - 1)).toInt()
            sampledDays.add(wrapDay(window.startDayOfYear + offset))
        }
        listOf(DAY_MARCH_EQUINOX, DAY_JUNE_SOLSTICE, DAY_SEPT_EQUINOX, DAY_DEC_SOLSTICE).forEach { milestone ->
            if (isDayInWindow(milestone, window.startDayOfYear, window.endDayOfYear)) {
                sampledDays.add(milestone)
            }
        }

        val isNorth = location.latitude >= 0.0
        val horizonCutoffDeg = if (atmosphere.atmosphericRefraction) -0.25 else 0.0
        val curves = mutableListOf<SolarTrailCurve>()

        for (day in sampledDays) {
            val decl = solarDeclinationDeg(day)
            val seasonProgress = if (isNorth) {
                ((decl + 23.44) / 46.88).toFloat().coerceIn(0f, 1f)
            } else {
                ((-decl + 23.44) / 46.88).toFloat().coerceIn(0f, 1f)
            }
            val eventTag = when {
                abs(day - DAY_JUNE_SOLSTICE) <= 1 -> if (isNorth) "Solst. Verano" else "Solst. Invierno"
                abs(day - DAY_DEC_SOLSTICE) <= 1 -> if (isNorth) "Solst. Invierno" else "Solst. Verano"
                abs(day - DAY_MARCH_EQUINOX) <= 1 -> if (isNorth) "Eq. Primavera" else "Eq. Otoño"
                abs(day - DAY_SEPT_EQUINOX) <= 1 -> if (isNorth) "Eq. Otoño" else "Eq. Primavera"
                else -> null
            }

            val points = mutableListOf<SolarTrailPoint>()
            var hour = 0.0
            while (hour <= 24.0) {
                val (altDeg, azDeg) = sunPosition(
                    latitudeDeg = location.latitude,
                    dayOfYear = day,
                    solarHour = hour,
                    applyRefraction = atmosphere.atmosphericRefraction
                )
                val obsElevDeg = horizonElevationAtAzimuth(azDeg, horizonProfile)
                val effectiveCutoffDeg = maxOf(horizonCutoffDeg, obsElevDeg)
                if (altDeg >= effectiveCutoffDeg) {
                    val altRad = Math.toRadians(altDeg)
                    val azRad = Math.toRadians(azDeg)
                    val wx = cos(altRad) * sin(azRad)
                    val wy = sin(altRad)
                    val wz = -cos(altRad) * cos(azRad)

                    val uv = projectWorldDirectionToRectilinearUv(
                        wx = wx,
                        wy = wy,
                        wz = wz,
                        photoAzimuthDeg = photoAzimuthDeg,
                        photoTiltDeg = photoTiltDeg,
                        photoFovH = photoFovH,
                        photoFovV = photoFovV
                    )
                    if (uv != null) {
                        val (u, v) = uv
                        if (u in -0.25f..1.25f && v in -0.25f..1.25f) {
                            val horizonExt = (altDeg / 8.0).coerceIn(0.35, 1.0).toFloat()
                            val cloudTrans = if (atmosphere.cloudyWeather) {
                                cloudTransmission(
                                    startDaySeed = window.startDayOfYear,
                                    dayOfYear = day,
                                    solarHour = hour,
                                    cloudCoverPercent = effectiveCloudCoverForDay(day, atmosphere)
                                )
                            } else 1f
                            points.add(
                                SolarTrailPoint(
                                    u = u,
                                    v = v,
                                    altitudeDeg = altDeg,
                                    azimuthDeg = azDeg,
                                    inBounds = u in 0f..1f && v in 0f..1f,
                                    transmission = (cloudTrans * horizonExt).coerceIn(0f, 1f)
                                )
                            )
                        }
                    }
                }
                hour += 0.1667
            }

            if (points.size >= 2) {
                curves.add(
                    SolarTrailCurve(
                        dayOfYear = day,
                        dateLabel = formatDayOfYear(day),
                        seasonProgress = seasonProgress,
                        isHighlightEvent = eventTag != null,
                        eventTag = eventTag,
                        points = points
                    )
                )
            }
        }
        return curves
    }

    /**
     * Projects the horizon & obstacle profile onto rectilinear photo (u, v) coordinates.
     */
    fun computeRectilinearHorizonCurve(
        photoAzimuthDeg: Double,
        photoTiltDeg: Double,
        photoFovH: Double,
        photoFovV: Double,
        horizonProfile: HorizonObstructionProfile = HorizonObstructionProfile.CLEAR
    ): List<Pair<Float, Float>> {
        val halfFov = (photoFovH / 2.0 + 10.0).coerceAtMost(80.0)
        val points = mutableListOf<Pair<Float, Float>>()
        var deg = -halfFov
        while (deg <= halfFov) {
            val worldAz = (photoAzimuthDeg + deg + 360.0) % 360.0
            val obsElevDeg = horizonElevationAtAzimuth(worldAz, horizonProfile)
            val altRad = Math.toRadians(obsElevDeg)
            val azRad = Math.toRadians(worldAz)
            val wx = cos(altRad) * sin(azRad)
            val wy = sin(altRad)
            val wz = -cos(altRad) * cos(azRad)

            val uv = projectWorldDirectionToRectilinearUv(
                wx = wx,
                wy = wy,
                wz = wz,
                photoAzimuthDeg = photoAzimuthDeg,
                photoTiltDeg = photoTiltDeg,
                photoFovH = photoFovH,
                photoFovV = photoFovV
            )
            if (uv != null) points.add(uv)
            deg += 2.0
        }
        return points
    }

    /**
     * Projects the pinhole camera's paper perimeter onto the rectilinear photo overlay,
     * returning polyline chains (split whenever a point falls behind the photo camera plane).
     */
    fun computeRectilinearPinholeFrameOutline(
        config: CameraConfig,
        metrics: OpticsMetrics,
        photoAzimuthDeg: Double,
        photoTiltDeg: Double,
        photoFovH: Double,
        photoFovV: Double
    ): List<List<Pair<Float, Float>>> {
        val boundarySamples = mutableListOf<Pair<Float, Float>>()
        val steps = 16
        for (i in 0..steps) boundarySamples.add(i / steps.toFloat() to 0f)
        for (i in 1..steps) boundarySamples.add(1f to i / steps.toFloat())
        for (i in 1..steps) boundarySamples.add(1f - i / steps.toFloat() to 1f)
        for (i in 1..steps) boundarySamples.add(0f to 1f - i / steps.toFloat())

        val chains = mutableListOf<List<Pair<Float, Float>>>()
        var current = mutableListOf<Pair<Float, Float>>()
        for ((pu, pv) in boundarySamples) {
            val (wx, wy, wz) = inverseProjectPaperRay(pu, pv, config, metrics)
            val uv = projectWorldDirectionToRectilinearUv(
                wx = wx.toDouble(),
                wy = wy.toDouble(),
                wz = wz.toDouble(),
                photoAzimuthDeg = photoAzimuthDeg,
                photoTiltDeg = photoTiltDeg,
                photoFovH = photoFovH,
                photoFovV = photoFovV
            )
            if (uv != null) {
                current.add(uv)
            } else if (current.size >= 2) {
                chains.add(current)
                current = mutableListOf()
            } else {
                current.clear()
            }
        }
        if (current.size >= 2) chains.add(current)
        return chains
    }

    /**
     * Inverse-projects normalized rectilinear photo coordinates (u, v) in [0..1]
     * back to world (azimuthDeg [0..360), altitudeDeg [-90..90]).
     */
    fun inverseProjectRectilinearUvToAzAlt(
        u: Float,
        v: Float,
        photoAzimuthDeg: Double,
        photoTiltDeg: Double,
        photoFovH: Double,
        photoFovV: Double
    ): Pair<Double, Double> {
        val tanHalfH = tan(Math.toRadians(photoFovH.coerceIn(10.0, 150.0) / 2.0)).coerceAtLeast(0.05)
        val tanHalfV = tan(Math.toRadians(photoFovV.coerceIn(10.0, 150.0) / 2.0)).coerceAtLeast(0.05)

        val ndcX = (2.0 * u.toDouble() - 1.0)
        val ndcY = (1.0 - 2.0 * v.toDouble())
        val localRight = ndcX * tanHalfH
        val localUp = ndcY * tanHalfV

        val azRad = Math.toRadians(photoAzimuthDeg)
        val tiltRad = Math.toRadians(photoTiltDeg)
        val cosAz = cos(azRad)
        val sinAz = sin(azRad)
        val cosTilt = cos(tiltRad)
        val sinTilt = sin(tiltRad)

        val fwdX = cosTilt * sinAz
        val fwdY = sinTilt
        val fwdZ = -cosTilt * cosAz

        val rightX = cosAz
        val rightZ = sinAz

        val upX = -sinTilt * sinAz
        val upY = cosTilt
        val upZ = sinTilt * cosAz

        val wx = fwdX + localRight * rightX + localUp * upX
        val wy = fwdY + localUp * upY
        val wz = fwdZ + localRight * rightZ + localUp * upZ

        val len = kotlin.math.sqrt(wx * wx + wy * wy + wz * wz).coerceAtLeast(1e-6)
        val altDeg = Math.toDegrees(asin((wy / len).coerceIn(-1.0, 1.0)))
        val azDeg = ((Math.toDegrees(atan2(wx, -wz)) % 360.0) + 360.0) % 360.0
        return azDeg to altDeg
    }

    /**
     * Converts skyline stroke points drawn on the photo overlay (u, v) into
     * updated 8-sector horizon elevations on the base profile.
     */
    fun calibrateHorizonFromPhotoPoints(
        pointsUv: List<Pair<Float, Float>>,
        photoAzimuthDeg: Double,
        photoTiltDeg: Double,
        photoFovH: Double,
        photoFovV: Double,
        baseProfile: HorizonObstructionProfile = HorizonObstructionProfile.CLEAR
    ): HorizonObstructionProfile {
        if (pointsUv.isEmpty()) return baseProfile
        val updated = baseProfile.sectorElevationsDeg.toMutableList()
        if (updated.size != 8) return baseProfile

        val sectorSamples = Array(8) { mutableListOf<Float>() }
        val worldPoints = pointsUv.map { (u, v) ->
            val (az, alt) = inverseProjectRectilinearUvToAzAlt(
                u = u.coerceIn(0f, 1f),
                v = v.coerceIn(0f, 1f),
                photoAzimuthDeg = photoAzimuthDeg,
                photoTiltDeg = photoTiltDeg,
                photoFovH = photoFovH,
                photoFovV = photoFovV
            )
            az to alt.coerceIn(0.0, 55.0).toFloat()
        }

        fun recordSample(azDeg: Double, elevDeg: Float) {
            val normAz = ((azDeg % 360.0) + 360.0) % 360.0
            val idx = (((normAz + 22.5) % 360.0) / 45.0).toInt().coerceIn(0, 7)
            sectorSamples[idx].add(elevDeg)
        }

        worldPoints.forEachIndexed { idx, (az, alt) ->
            recordSample(az, alt)
            if (idx > 0) {
                val (prevAz, prevAlt) = worldPoints[idx - 1]
                var dAz = az - prevAz
                if (dAz > 180.0) dAz -= 360.0
                if (dAz < -180.0) dAz += 360.0
                val steps = (abs(dAz) / 6.0).toInt().coerceIn(0, 12)
                for (s in 1 until steps) {
                    val t = s.toDouble() / steps
                    val interpAz = ((prevAz + dAz * t) % 360.0 + 360.0) % 360.0
                    val interpAlt = (prevAlt + (alt - prevAlt) * t.toFloat()).coerceIn(0f, 55f)
                    recordSample(interpAz, interpAlt)
                }
            }
        }

        for (i in 0 until 8) {
            if (sectorSamples[i].isNotEmpty()) {
                updated[i] = sectorSamples[i].average().toFloat().coerceIn(0f, 55f)
            }
        }
        return HorizonObstructionProfile(updated)
    }

    private fun isDayInWindow(day: Int, start: Int, end: Int): Boolean {
        return if (start <= end) day in start..end else (day >= start || day <= end)
    }
}
