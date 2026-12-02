package com.example.service

import com.example.domain.AstronomicalWindow
import com.example.domain.LocationClimatology
import com.example.domain.MonthlyClimateStat
import com.example.domain.SolarAstronomyEngine
import com.example.domain.WindowClimateSummary
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

object HistoricalWeatherService {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    private val monthDays = intArrayOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
    private val monthShortNames = listOf(
        "Ene", "Feb", "Mar", "Abr", "May", "Jun",
        "Jul", "Ago", "Sep", "Oct", "Nov", "Dic"
    )

    fun gridKeyFor(latitude: Double, longitude: Double): String {
        val latRound = (latitude * 20.0).roundToInt() / 20.0
        val lonRound = (longitude * 20.0).roundToInt() / 20.0
        return String.format(Locale.US, "%.2f,%.2f", latRound, lonRound)
    }

    fun fetchHistoricalClimatology(latitude: Double, longitude: Double): Result<LocationClimatology> {
        val currentYear = Calendar.getInstance().get(Calendar.YEAR).coerceIn(2024, 2035)
        val endYear = currentYear - 1
        val startYear = endYear - 4

        val url = String.format(
            Locale.US,
            "https://archive-api.open-meteo.com/v1/archive?latitude=%.4f&longitude=%.4f&start_date=%d-01-01&end_date=%d-12-31&daily=cloud_cover_mean,sunshine_duration,shortwave_radiation_sum,precipitation_sum&timezone=auto",
            latitude,
            longitude,
            startYear,
            endYear
        )

        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "EstenopoSolarAndroid/1.0")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return Result.failure(IllegalStateException("HTTP ${response.code}"))
                }
                val body = response.body?.string()
                    ?: return Result.failure(IllegalStateException("Respuesta vacía"))
                val climatology = parseOpenMeteoArchiveJson(
                    jsonText = body,
                    latitude = latitude,
                    longitude = longitude,
                    startYear = startYear,
                    endYear = endYear
                )
                Result.success(climatology)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun parseOpenMeteoArchiveJson(
        jsonText: String,
        latitude: Double,
        longitude: Double,
        startYear: Int,
        endYear: Int
    ): LocationClimatology {
        val dailyBlock = extractObjectBlock(jsonText, "daily")
            ?: throw IllegalArgumentException("Bloque 'daily' no encontrado en respuesta meteorológica")

        val dates = extractStringArray(dailyBlock, "time")
        if (dates.isEmpty()) {
            throw IllegalArgumentException("Serie temporal vacía")
        }

        val clouds = extractDoubleArray(dailyBlock, "cloud_cover_mean")
        val sunshineSec = extractDoubleArray(dailyBlock, "sunshine_duration")
        val radiation = extractDoubleArray(dailyBlock, "shortwave_radiation_sum")
        val precip = extractDoubleArray(dailyBlock, "precipitation_sum")

        val cloudSums = DoubleArray(365)
        val cloudCounts = IntArray(365)
        val sunSums = DoubleArray(365)
        val sunCounts = IntArray(365)
        val radSums = DoubleArray(365)
        val radCounts = IntArray(365)
        val rainSums = DoubleArray(365)
        val rainCounts = IntArray(365)

        for (i in dates.indices) {
            val doy = dateStringToDayOfYear365(dates[i]) ?: continue
            val idx = doy - 1

            clouds.getOrNull(i)?.let { c ->
                cloudSums[idx] += c.coerceIn(0.0, 100.0)
                cloudCounts[idx]++
            }
            sunshineSec.getOrNull(i)?.let { s ->
                sunSums[idx] += (s / 3600.0).coerceIn(0.0, 24.0)
                sunCounts[idx]++
            }
            radiation.getOrNull(i)?.let { r ->
                radSums[idx] += r.coerceAtLeast(0.0)
                radCounts[idx]++
            }
            precip.getOrNull(i)?.let { p ->
                rainSums[idx] += p.coerceAtLeast(0.0)
                rainCounts[idx]++
            }
        }

        val dailyCloud = MutableList(365) { i ->
            if (cloudCounts[i] > 0) (cloudSums[i] / cloudCounts[i]).toFloat() else 45f
        }
        val dailySun = MutableList(365) { i ->
            if (sunCounts[i] > 0) (sunSums[i] / sunCounts[i]).toFloat() else 6f
        }
        val dailyRad = MutableList(365) { i ->
            if (radCounts[i] > 0) (radSums[i] / radCounts[i]).toFloat() else 14f
        }
        val dailyRain = MutableList(365) { i ->
            if (rainCounts[i] > 0) (rainSums[i] / rainCounts[i]).toFloat() else 1f
        }

        // Smooth ±5 days circularly so solargraphy arcs reflect realistic seasonal climatology
        val smoothedCloud = List(365) { idx ->
            var sum = 0f
            var weightSum = 0f
            for (delta in -5..5) {
                val neighbor = ((idx + delta) % 365 + 365) % 365
                val weight = 6f - kotlin.math.abs(delta)
                sum += dailyCloud[neighbor] * weight
                weightSum += weight
            }
            (sum / weightSum).coerceIn(0f, 100f)
        }

        return LocationClimatology(
            gridKey = gridKeyFor(latitude, longitude),
            latitude = latitude,
            longitude = longitude,
            startYear = startYear,
            endYear = endYear,
            dailyCloudCover = dailyCloud,
            smoothedDailyCloudCover = smoothedCloud,
            dailySunshineHours = dailySun,
            dailyRadiationMjM2 = dailyRad,
            dailyPrecipitationMm = dailyRain
        )
    }

    fun summarizeWindow(
        climatology: LocationClimatology,
        window: AstronomicalWindow
    ): WindowClimateSummary {
        val totalDays = window.durationDays.coerceIn(1, 365)
        var cloudTotal = 0.0
        var sunTotal = 0.0
        var radTotal = 0.0
        var rainTotal = 0.0
        var clearDays = 0
        var overcastDays = 0

        val monthOrder = LinkedHashSet<Int>()
        val monthCloudSums = DoubleArray(13)
        val monthSunSums = DoubleArray(13)
        val monthCounts = IntArray(13)

        for (offset in 0 until totalDays) {
            val doy = SolarAstronomyEngine.wrapDay(window.startDayOfYear + offset)
            val idx = doy - 1
            val c = climatology.dailyCloudCover.getOrElse(idx) { 45f }.toDouble()
            val s = climatology.dailySunshineHours.getOrElse(idx) { 6f }.toDouble()
            val r = climatology.dailyRadiationMjM2.getOrElse(idx) { 14f }.toDouble()
            val p = climatology.dailyPrecipitationMm.getOrElse(idx) { 0f }.toDouble()

            cloudTotal += c
            sunTotal += s
            radTotal += r
            rainTotal += p
            if (c < 30.0) clearDays++
            if (c > 70.0) overcastDays++

            val month = monthOfDay365(doy)
            monthOrder.add(month)
            monthCloudSums[month] += c
            monthSunSums[month] += s
            monthCounts[month]++
        }

        val meanCloud = (cloudTotal / totalDays).roundToInt().coerceIn(0, 100)
        val meanSun = sunTotal / totalDays
        val meanRad = radTotal / totalDays

        val monthlyStats = monthOrder.map { m ->
            val cnt = monthCounts[m].coerceAtLeast(1)
            MonthlyClimateStat(
                monthNumber = m,
                monthShortLabel = monthShortNames[m - 1],
                meanCloudCoverPercent = (monthCloudSums[m] / cnt).roundToInt().coerceIn(0, 100),
                meanSunshineHours = monthSunSums[m] / cnt
            )
        }

        val classification = when {
            meanCloud <= 25 -> "Clima muy despejado"
            meanCloud <= 45 -> "Soleado con intervalos"
            meanCloud <= 65 -> "Nubosidad variable"
            else -> "Clima atlántico / muy nuboso"
        }

        val advice = when {
            meanCloud <= 25 -> "Alta insolación histórica (${meanCloud}% nubes). Trazas muy continuas; evita estenopos grandes (>0.45 mm) para no quemar en exceso el papel."
            meanCloud <= 45 -> "Equilibrio óptimo (${meanCloud}% nubes, ${"%.1f".format(meanSun)} h sol/día): arcos sólidos con cortes atmosféricos naturales."
            meanCloud <= 65 -> "Nubosidad moderada (${meanCloud}%): habrá huecos frecuentes en los arcos. Un f/160–f/220 o papel RC sensible mejora el contraste."
            else -> "Zona muy nubosa (${meanCloud}% nubes, ${rainTotal.roundToInt()} mm lluvia est.). Sella muy bien la cámara contra humedad y prioriza ventanas de ≥3 meses."
        }

        val yearsCount = (climatology.endYear - climatology.startYear + 1).coerceAtLeast(1)
        return WindowClimateSummary(
            yearsLabel = "ERA5 ${climatology.startYear}–${climatology.endYear} ($yearsCount años)",
            meanCloudCoverPercent = meanCloud,
            meanDailySunshineHours = meanSun,
            meanShortwaveMjM2 = meanRad,
            expectedRainMm = rainTotal,
            clearDaysEstimated = clearDays,
            overcastDaysEstimated = overcastDays,
            totalWindowDays = totalDays,
            monthlyStats = monthlyStats,
            climateClassification = classification,
            solargraphyAdvice = advice
        )
    }

    internal fun dateStringToDayOfYear365(isoDate: String): Int? {
        val parts = isoDate.trim().split('-')
        if (parts.size != 3) return null
        val month = parts[1].toIntOrNull()?.coerceIn(1, 12) ?: return null
        val rawDay = parts[2].toIntOrNull() ?: return null
        val clampedDay = rawDay.coerceIn(1, monthDays[month - 1])
        var doy = clampedDay
        for (m in 0 until (month - 1)) {
            doy += monthDays[m]
        }
        return doy.coerceIn(1, 365)
    }

    private fun monthOfDay365(dayOfYear: Int): Int {
        var remaining = dayOfYear.coerceIn(1, 365)
        for (i in monthDays.indices) {
            if (remaining <= monthDays[i]) return i + 1
            remaining -= monthDays[i]
        }
        return 12
    }

    private fun extractObjectBlock(json: String, key: String): String? {
        val keyIndex = json.indexOf("\"$key\"")
        if (keyIndex < 0) return null
        val braceStart = json.indexOf('{', keyIndex + key.length + 2)
        if (braceStart < 0) return null
        var depth = 0
        for (i in braceStart until json.length) {
            when (json[i]) {
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return json.substring(braceStart, i + 1)
                }
            }
        }
        return null
    }

    private fun extractArrayContent(block: String, key: String): String? {
        val keyIndex = block.indexOf("\"$key\"")
        if (keyIndex < 0) return null
        val bracketStart = block.indexOf('[', keyIndex + key.length + 2)
        if (bracketStart < 0) return null
        val bracketEnd = block.indexOf(']', bracketStart + 1)
        if (bracketEnd < 0) return null
        return block.substring(bracketStart + 1, bracketEnd)
    }

    private fun extractStringArray(block: String, key: String): List<String> {
        val raw = extractArrayContent(block, key) ?: return emptyList()
        if (raw.isBlank()) return emptyList()
        return raw.split(',').map { token ->
            token.trim().removePrefix("\"").removeSuffix("\"")
        }
    }

    private fun extractDoubleArray(block: String, key: String): List<Double?> {
        val raw = extractArrayContent(block, key) ?: return emptyList()
        if (raw.isBlank()) return emptyList()
        return raw.split(',').map { token ->
            val trimmed = token.trim()
            if (trimmed == "null" || trimmed.isEmpty()) null else trimmed.toDoubleOrNull()
        }
    }
}
