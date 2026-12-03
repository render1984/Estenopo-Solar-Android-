package com.example.service

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import com.example.i18n.AppLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import com.example.util.SimpleJson
import com.example.util.asJsonArray
import com.example.util.asJsonObject
import com.example.util.optString
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

data class PlaceSearchResult(
    val displayName: String,
    val latitude: Double,
    val longitude: Double
)

object PlaceSearchService {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    suspend fun searchPlaces(
        context: Context,
        query: String,
        language: AppLanguage
    ): Result<List<PlaceSearchResult>> = withContext(Dispatchers.IO) {
        val cleaned = query.trim()
        if (cleaned.length < 2) {
            return@withContext Result.success(emptyList())
        }

        val resolvedLang = AppLanguage.resolve(language)
        val locale = Locale(resolvedLang.code)

        // 1. Try Android Geocoder first when present
        val geocoderResults = runCatching {
            if (Geocoder.isPresent()) {
                geocodeWithPlatform(context, cleaned, locale)
            } else {
                emptyList()
            }
        }.getOrDefault(emptyList())

        if (geocoderResults.isNotEmpty()) {
            return@withContext Result.success(geocoderResults)
        }

        // 2. Fallback to OpenStreetMap Nominatim
        runCatching {
            queryNominatim(cleaned, resolvedLang.code)
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun geocodeWithPlatform(
        context: Context,
        query: String,
        locale: Locale
    ): List<PlaceSearchResult> {
        val geocoder = Geocoder(context, locale)
        val addresses: List<Address> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { cont ->
                geocoder.getFromLocationName(query, 6) { list ->
                    if (cont.isActive) cont.resume(list)
                }
            }
        } else {
            geocoder.getFromLocationName(query, 6).orEmpty()
        }

        return addresses.mapNotNull { addr ->
            val lat = addr.latitude
            val lon = addr.longitude
            if (!lat.isFinite() || !lon.isFinite()) return@mapNotNull null
            val parts = buildList {
                addr.featureName?.takeIf { it.isNotBlank() && it != addr.thoroughfare }?.let { add(it) }
                addr.locality?.takeIf { it.isNotBlank() && it !in this }?.let { add(it) }
                addr.adminArea?.takeIf { it.isNotBlank() && it !in this }?.let { add(it) }
                addr.countryName?.takeIf { it.isNotBlank() && it !in this }?.let { add(it) }
            }
            val label = if (parts.isNotEmpty()) {
                parts.joinToString(", ")
            } else {
                String.format(Locale.US, "%.4f°, %.4f°", lat, lon)
            }
            PlaceSearchResult(
                displayName = label,
                latitude = lat,
                longitude = lon
            )
        }.distinctBy { "${it.latitude}|${it.longitude}" }
    }

    private fun queryNominatim(query: String, langCode: String): List<PlaceSearchResult> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://nominatim.openstreetmap.org/search?format=json&limit=6&accept-language=$langCode&q=$encoded"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "EstenopoSolarAndroid/1.0")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("Nominatim HTTP ${response.code}")
            }
            val body = response.body?.string().orEmpty()
            return parseNominatimJson(body)
        }
    }

    fun parseNominatimJson(jsonText: String): List<PlaceSearchResult> {
        if (jsonText.isBlank()) return emptyList()
        val array = runCatching { SimpleJson.parse(jsonText).asJsonArray() }.getOrNull() ?: return emptyList()
        return buildList {
            for (item in array) {
                val obj = item.asJsonObject() ?: continue
                val lat = obj.optString("lat").toDoubleOrNull() ?: continue
                val lon = obj.optString("lon").toDoubleOrNull() ?: continue
                val displayName = obj.optString("display_name").trim()
                if (displayName.isBlank()) continue
                add(
                    PlaceSearchResult(
                        displayName = displayName,
                        latitude = lat.coerceIn(-85.0, 85.0),
                        longitude = lon.coerceIn(-180.0, 180.0)
                    )
                )
            }
        }
    }
}
