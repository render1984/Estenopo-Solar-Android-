package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.service.GoogleMapTilesHelper
import com.example.service.GoogleSessionResult
import com.example.ui.theme.CelestialCyan
import com.example.ui.theme.MonoMetricSmall
import com.example.ui.theme.SolarAmber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.tan

enum class MapLayerMode(val label: String) {
    SATELLITE("Satélite"),
    STREET("Mapa")
}

private sealed class TileLoadResult {
    data class Success(val cacheKey: String, val bitmap: ImageBitmap) : TileLoadResult()
    data class Error(val message: String) : TileLoadResult()
    data object Unavailable : TileLoadResult()
}

private object MapTileCache {
    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    // Ephemeral in-memory LRU cache only (respects Esri World Imagery & Google Maps terms)
    val cache = LruCache<String, ImageBitmap>(180)

    fun tileCachePrefix(layerMode: MapLayerMode, googleMapsApiKey: String): String {
        return when (layerMode) {
            MapLayerMode.SATELLITE -> "esri_sat"
            MapLayerMode.STREET -> {
                val trimmed = googleMapsApiKey.trim()
                if (trimmed.isEmpty()) "gmaps_none" else "gmaps_${trimmed.hashCode()}"
            }
        }
    }

    suspend fun loadTile(
        z: Int,
        x: Int,
        y: Int,
        layerMode: MapLayerMode,
        googleMapsApiKey: String
    ): TileLoadResult {
        val prefix = tileCachePrefix(layerMode, googleMapsApiKey)
        val cacheKey = "$prefix/$z/$x/$y"
        cache.get(cacheKey)?.let { return TileLoadResult.Success(cacheKey, it) }

        return withContext(Dispatchers.IO) {
            try {
                when (layerMode) {
                    MapLayerMode.SATELLITE -> {
                        val url = "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/$z/$y/$x"
                        val req = Request.Builder()
                            .url(url)
                            .header("User-Agent", "EstenopoSolarAndroid/1.0")
                            .build()
                        client.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) return@withContext TileLoadResult.Unavailable
                            val bytes = resp.body?.bytes() ?: return@withContext TileLoadResult.Unavailable
                            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                ?: return@withContext TileLoadResult.Unavailable
                            val img = bmp.asImageBitmap()
                            cache.put(cacheKey, img)
                            TileLoadResult.Success(cacheKey, img)
                        }
                    }
                    MapLayerMode.STREET -> {
                        val cleanedKey = googleMapsApiKey.trim()
                        if (cleanedKey.isEmpty()) {
                            return@withContext TileLoadResult.Error("Falta insertar la API Key de Google Maps.")
                        }
                        when (val sessionRes = GoogleMapTilesHelper.getOrCreateSession(client, cleanedKey)) {
                            is GoogleSessionResult.Error -> TileLoadResult.Error(sessionRes.message)
                            is GoogleSessionResult.Success -> {
                                val tileUrl = GoogleMapTilesHelper.build2dTileUrl(
                                    z = z,
                                    x = x,
                                    y = y,
                                    sessionToken = sessionRes.session.sessionToken,
                                    apiKey = cleanedKey
                                )
                                val req = Request.Builder()
                                    .url(tileUrl)
                                    .header("User-Agent", "EstenopoSolarAndroid/1.0")
                                    .build()
                                client.newCall(req).execute().use { resp ->
                                    if (resp.code == 401 || resp.code == 403) {
                                        GoogleMapTilesHelper.invalidateSession(cleanedKey)
                                        val errBody = resp.body?.string()
                                        return@withContext TileLoadResult.Error(
                                            GoogleMapTilesHelper.parseApiErrorMessage(errBody, resp.code)
                                        )
                                    }
                                    if (!resp.isSuccessful) return@withContext TileLoadResult.Unavailable
                                    val bytes = resp.body?.bytes() ?: return@withContext TileLoadResult.Unavailable
                                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                        ?: return@withContext TileLoadResult.Unavailable
                                    val img = bmp.asImageBitmap()
                                    cache.put(cacheKey, img)
                                    TileLoadResult.Success(cacheKey, img)
                                }
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                TileLoadResult.Unavailable
            }
        }
    }
}

private const val TILE_PX = 256.0
private const val MIN_MAP_ZOOM = 2
private const val MAX_MAP_ZOOM = 18

private fun lonToWorldX(lon: Double, zoom: Int): Double {
    val n = 2.0.pow(zoom)
    return ((lon + 180.0) / 360.0) * n * TILE_PX
}

private fun latToWorldY(lat: Double, zoom: Int): Double {
    val clamped = lat.coerceIn(-85.0, 85.0)
    val rad = Math.toRadians(clamped)
    val n = 2.0.pow(zoom)
    return (1.0 - ln(tan(rad) + 1.0 / cos(rad)) / PI) / 2.0 * n * TILE_PX
}

private fun worldXToLon(worldX: Double, zoom: Int): Double {
    val n = 2.0.pow(zoom) * TILE_PX
    val wrapped = ((worldX % n) + n) % n
    return (wrapped / n) * 360.0 - 180.0
}

private fun worldYToLat(worldY: Double, zoom: Int): Double {
    val n = 2.0.pow(zoom) * TILE_PX
    val clamped = worldY.coerceIn(0.0, n)
    val latRad = atan(sinh(PI * (1.0 - 2.0 * clamped / n)))
    return Math.toDegrees(latRad).coerceIn(-85.0, 85.0)
}

@Composable
fun InteractiveSolarMapPicker(
    selectedLatitude: Double,
    selectedLongitude: Double,
    isDarkStyle: Boolean,
    layerMode: MapLayerMode,
    googleMapsApiKey: String,
    onLayerModeChange: (MapLayerMode) -> Unit,
    onRequestGoogleMapsApiKey: () -> Unit,
    onCoordinateSelected: (Double, Double) -> Unit,
    cameraAzimuthDeg: Double = 180.0,
    cameraHorizontalFovDeg: Double = 140.0,
    modifier: Modifier = Modifier
) {
    var zoom by rememberSaveable { mutableIntStateOf(5) }
    var centerLat by remember { mutableDoubleStateOf(selectedLatitude) }
    var centerLon by remember { mutableDoubleStateOf(selectedLongitude) }
    var canvasWidth by remember { mutableIntStateOf(0) }
    var canvasHeight by remember { mutableIntStateOf(0) }
    var googleMapsError by remember(googleMapsApiKey, layerMode) { mutableStateOf<String?>(null) }

    // Recenter viewport if coordinates move outside visible canvas (e.g. GPS or manual input)
    LaunchedEffect(selectedLatitude, selectedLongitude, zoom, canvasWidth, canvasHeight) {
        val cx = lonToWorldX(centerLon, zoom)
        val cy = latToWorldY(centerLat, zoom)
        val px = lonToWorldX(selectedLongitude, zoom)
        val py = latToWorldY(selectedLatitude, zoom)
        val halfW = (if (canvasWidth > 0) canvasWidth else 800) * 0.45
        val halfH = (if (canvasHeight > 0) canvasHeight else 520) * 0.45
        if (kotlin.math.abs(px - cx) > halfW || kotlin.math.abs(py - cy) > halfH) {
            centerLat = selectedLatitude
            centerLon = selectedLongitude
        }
    }

    val loadedTiles = remember { mutableStateMapOf<String, ImageBitmap>() }
    val activePrefix = MapTileCache.tileCachePrefix(layerMode, googleMapsApiKey)

    val centerWorldX = lonToWorldX(centerLon, zoom)
    val centerWorldY = latToWorldY(centerLat, zoom)
    val halfW = (if (canvasWidth > 0) canvasWidth else 800) / 2.0
    val halfH = (if (canvasHeight > 0) canvasHeight else 520) / 2.0
    val maxTileIdx = (1 shl zoom) - 1

    val minTileX = floor((centerWorldX - halfW) / TILE_PX).toInt()
    val maxTileX = ceil((centerWorldX + halfW) / TILE_PX).toInt()
    val minTileY = floor((centerWorldY - halfH) / TILE_PX).toInt().coerceIn(0, maxTileIdx)
    val maxTileY = ceil((centerWorldY + halfH) / TILE_PX).toInt().coerceIn(0, maxTileIdx)

    val visibleTileKeys = remember(zoom, minTileX, maxTileX, minTileY, maxTileY, activePrefix) {
        buildList {
            val totalTiles = 1 shl zoom
            for (ty in minTileY..maxTileY) {
                for (tx in minTileX..maxTileX) {
                    val normX = ((tx % totalTiles) + totalTiles) % totalTiles
                    add(Triple(zoom, normX, ty))
                }
            }
        }
    }

    LaunchedEffect(visibleTileKeys, activePrefix, googleMapsApiKey, layerMode) {
        if (layerMode == MapLayerMode.STREET && googleMapsApiKey.isBlank()) {
            googleMapsError = "Inserta tu API Key de Google Maps para cargar la capa Mapa."
            return@LaunchedEffect
        }

        val missingTiles = visibleTileKeys.filter { (tz, tx, ty) ->
            !loadedTiles.containsKey("$activePrefix/$tz/$tx/$ty")
        }
        if (missingTiles.isEmpty()) return@LaunchedEffect

        val results = coroutineScope {
            missingTiles.map { (tz, tx, ty) ->
                async {
                    MapTileCache.loadTile(tz, tx, ty, layerMode, googleMapsApiKey)
                }
            }.awaitAll()
        }

        var firstError: String? = null
        var anyLoaded = false
        for (res in results) {
            when (res) {
                is TileLoadResult.Success -> {
                    loadedTiles[res.cacheKey] = res.bitmap
                    anyLoaded = true
                }
                is TileLoadResult.Error -> {
                    if (firstError == null) firstError = res.message
                }
                TileLoadResult.Unavailable -> Unit
            }
        }
        if (anyLoaded) {
            googleMapsError = null
        } else if (firstError != null && layerMode == MapLayerMode.STREET) {
            googleMapsError = firstError
        }
    }

    val isDarkCanvasBackground = isDarkStyle || layerMode == MapLayerMode.SATELLITE

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(330.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (isDarkCanvasBackground) Color(0xFF0B111E) else Color(0xFFE4ECF4))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
            .onSizeChanged {
                canvasWidth = it.width
                canvasHeight = it.height
            }
            .testTag("interactive_map_canvas")
            .pointerInput(zoom, centerLat, centerLon, canvasWidth, canvasHeight) {
                detectTapGestures { tapOffset ->
                    val tapWorldX = lonToWorldX(centerLon, zoom) + (tapOffset.x - size.width / 2.0)
                    val tapWorldY = latToWorldY(centerLat, zoom) + (tapOffset.y - size.height / 2.0)
                    val newLat = worldYToLat(tapWorldY, zoom)
                    val newLon = worldXToLon(tapWorldX, zoom)
                    onCoordinateSelected(newLat, newLon)
                }
            }
            .pointerInput(zoom) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val newWorldX = lonToWorldX(centerLon, zoom) - dragAmount.x
                    val newWorldY = latToWorldY(centerLat, zoom) - dragAmount.y
                    centerLon = worldXToLon(newWorldX, zoom)
                    centerLat = worldYToLat(newWorldY, zoom)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cxWorld = lonToWorldX(centerLon, zoom)
            val cyWorld = latToWorldY(centerLat, zoom)
            val totalTiles = 1 shl zoom

            clipRect {
                // 1. Draw raster tiles (with parent-tile fallback while zooming/loading)
                for (ty in minTileY..maxTileY) {
                    for (tx in minTileX..maxTileX) {
                        val normX = ((tx % totalTiles) + totalTiles) % totalTiles
                        val key = "$activePrefix/$zoom/$normX/$ty"
                        val screenX = (tx * TILE_PX - cxWorld + w / 2.0).roundToInt()
                        val screenY = (ty * TILE_PX - cyWorld + h / 2.0).roundToInt()
                        val bmp = loadedTiles[key]
                        if (bmp != null) {
                            drawImage(
                                image = bmp,
                                dstOffset = IntOffset(screenX, screenY),
                                dstSize = IntSize(TILE_PX.toInt() + 1, TILE_PX.toInt() + 1)
                            )
                        } else {
                            // Try parent tile at zoom - 1 or zoom - 2 so high-zoom pans stay smooth
                            var drewFallback = false
                            for (dz in 1..2) {
                                val pz = zoom - dz
                                if (pz < MIN_MAP_ZOOM) break
                                val pScale = 1 shl dz
                                val pX = normX shr dz
                                val pY = ty shr dz
                                val pKey = "$activePrefix/$pz/$pX/$pY"
                                val parentBmp = loadedTiles[pKey]
                                if (parentBmp != null) {
                                    val subPx = parentBmp.width / pScale
                                    val subPy = parentBmp.height / pScale
                                    val srcX = (normX and (pScale - 1)) * subPx
                                    val srcY = (ty and (pScale - 1)) * subPy
                                    drawImage(
                                        image = parentBmp,
                                        srcOffset = IntOffset(srcX, srcY),
                                        srcSize = IntSize(subPx, subPy),
                                        dstOffset = IntOffset(screenX, screenY),
                                        dstSize = IntSize(TILE_PX.toInt() + 1, TILE_PX.toInt() + 1)
                                    )
                                    drewFallback = true
                                    break
                                }
                            }
                            if (!drewFallback) {
                                drawRect(
                                    color = if (isDarkCanvasBackground) Color(0xFF10192B) else Color(0xFFD8E4F0),
                                    topLeft = Offset(screenX.toFloat(), screenY.toFloat()),
                                    size = Size(TILE_PX.toFloat(), TILE_PX.toFloat()),
                                    style = Stroke(width = 0.8f)
                                )
                            }
                        }
                    }
                }

                // 2. Astronomical reference parallels (Equator 0°, Tropics ±23.44°)
                val eqY = (latToWorldY(0.0, zoom) - cyWorld + h / 2.0).toFloat()
                val tropicNorthY = (latToWorldY(23.44, zoom) - cyWorld + h / 2.0).toFloat()
                val tropicSouthY = (latToWorldY(-23.44, zoom) - cyWorld + h / 2.0).toFloat()
                val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)

                if (eqY in 0f..h) {
                    drawLine(
                        color = CelestialCyan.copy(alpha = 0.55f),
                        start = Offset(0f, eqY),
                        end = Offset(w, eqY),
                        strokeWidth = 1.8f,
                        pathEffect = dash
                    )
                }
                if (tropicNorthY in 0f..h) {
                    drawLine(
                        color = SolarAmber.copy(alpha = 0.45f),
                        start = Offset(0f, tropicNorthY),
                        end = Offset(w, tropicNorthY),
                        strokeWidth = 1.4f,
                        pathEffect = dash
                    )
                }
                if (tropicSouthY in 0f..h) {
                    drawLine(
                        color = SolarAmber.copy(alpha = 0.45f),
                        start = Offset(0f, tropicSouthY),
                        end = Offset(w, tropicSouthY),
                        strokeWidth = 1.4f,
                        pathEffect = dash
                    )
                }

                // 3. Selected GPS Coordinate Pin + Camera Horizontal FOV Sector
                val pinWorldX = lonToWorldX(selectedLongitude, zoom)
                val pinWorldY = latToWorldY(selectedLatitude, zoom)
                val worldSpan = totalTiles * TILE_PX
                var dx = pinWorldX - cxWorld
                if (dx > worldSpan / 2.0) dx -= worldSpan
                if (dx < -worldSpan / 2.0) dx += worldSpan

                val pinX = (w / 2.0 + dx).toFloat()
                val pinY = (h / 2.0 + (pinWorldY - cyWorld)).toFloat()

                // Camera FOV cone radiating toward configured azimuth
                val fovSweep = cameraHorizontalFovDeg.toFloat().coerceIn(20f, 220f)
                val canvasCenterDeg = cameraAzimuthDeg.toFloat() - 90f
                val coneRadius = 64f
                drawArc(
                    color = SolarAmber.copy(alpha = 0.22f),
                    startAngle = canvasCenterDeg - fovSweep / 2f,
                    sweepAngle = fovSweep,
                    useCenter = true,
                    topLeft = Offset(pinX - coneRadius, pinY - coneRadius),
                    size = Size(coneRadius * 2f, coneRadius * 2f)
                )
                drawArc(
                    color = SolarAmber.copy(alpha = 0.72f),
                    startAngle = canvasCenterDeg - fovSweep / 2f,
                    sweepAngle = fovSweep,
                    useCenter = true,
                    topLeft = Offset(pinX - coneRadius, pinY - coneRadius),
                    size = Size(coneRadius * 2f, coneRadius * 2f),
                    style = Stroke(width = 1.4f)
                )
                val aimRad = Math.toRadians(canvasCenterDeg.toDouble())
                drawLine(
                    color = CelestialCyan.copy(alpha = 0.9f),
                    start = Offset(pinX, pinY),
                    end = Offset(
                        pinX + (coneRadius * 1.12f * cos(aimRad)).toFloat(),
                        pinY + (coneRadius * 1.12f * sin(aimRad)).toFloat()
                    ),
                    strokeWidth = 2f
                )

                // Crosshair lines through pin
                drawLine(
                    color = SolarAmber.copy(alpha = 0.45f),
                    start = Offset(pinX - 32f, pinY),
                    end = Offset(pinX + 32f, pinY),
                    strokeWidth = 1.6f
                )
                drawLine(
                    color = SolarAmber.copy(alpha = 0.45f),
                    start = Offset(pinX, pinY - 32f),
                    end = Offset(pinX, pinY + 32f),
                    strokeWidth = 1.6f
                )
                // Glowing beacon rings
                drawCircle(
                    color = SolarAmber.copy(alpha = 0.28f),
                    radius = 20f,
                    center = Offset(pinX, pinY)
                )
                drawCircle(
                    color = SolarAmber,
                    radius = 11f,
                    center = Offset(pinX, pinY),
                    style = Stroke(width = 2.6f)
                )
                drawCircle(
                    color = Color.White,
                    radius = 4.5f,
                    center = Offset(pinX, pinY)
                )
            }
        }

        // Top-left live coordinate pill
        Surface(
            color = Color(0xCC0A0D14),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
        ) {
            Text(
                text = "LAT ${"%.4f".format(selectedLatitude)}° · LON ${"%.4f".format(selectedLongitude)}°",
                style = MonoMetricSmall,
                color = SolarAmber,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }

        // Top-right Satellite / Google Maps Layer Switcher
        Surface(
            color = Color(0xD80A0D14),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .border(1.dp, Color(0xFF2D3B55), RoundedCornerShape(12.dp))
        ) {
            Row(
                modifier = Modifier.padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                MapLayerPillButton(
                    label = MapLayerMode.SATELLITE.label,
                    icon = Icons.Default.SatelliteAlt,
                    selected = layerMode == MapLayerMode.SATELLITE,
                    testTag = "map_layer_satellite",
                    onClick = { onLayerModeChange(MapLayerMode.SATELLITE) }
                )
                MapLayerPillButton(
                    label = MapLayerMode.STREET.label,
                    icon = Icons.Default.Map,
                    selected = layerMode == MapLayerMode.STREET,
                    testTag = "map_layer_street",
                    onClick = { onLayerModeChange(MapLayerMode.STREET) }
                )
            }
        }

        // Google Maps API error/status banner when in STREET mode and Google Maps fails
        if (layerMode == MapLayerMode.STREET && googleMapsError != null) {
            Surface(
                color = Color(0xEB1B1410),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 64.dp, bottom = 36.dp)
                    .border(1.dp, SolarAmber.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = SolarAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = googleMapsError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFDE68A),
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onRequestGoogleMapsApiKey,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        colors = ButtonDefaults.textButtonColors(contentColor = SolarAmber),
                        modifier = Modifier.testTag("map_error_edit_key_btn")
                    ) {
                        Text("API Key")
                    }
                }
            }
        }

        // Right-side map zoom, recenter & Google Maps API key controls (48dp touch targets)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp, top = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MapControlIconButton(
                onClick = { zoom = (zoom + 1).coerceAtMost(MAX_MAP_ZOOM) },
                contentDescription = "Acercar mapa",
                testTag = "map_zoom_in"
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Color.White)
            }
            MapControlIconButton(
                onClick = { zoom = (zoom - 1).coerceAtLeast(MIN_MAP_ZOOM) },
                contentDescription = "Alejar mapa",
                testTag = "map_zoom_out"
            ) {
                Icon(Icons.Default.Remove, contentDescription = null, tint = Color.White)
            }
            MapControlIconButton(
                onClick = {
                    centerLat = selectedLatitude
                    centerLon = selectedLongitude
                },
                contentDescription = "Centrar en marcador",
                testTag = "map_recenter"
            ) {
                Icon(Icons.Default.CenterFocusStrong, contentDescription = null, tint = SolarAmber)
            }
            MapControlIconButton(
                onClick = onRequestGoogleMapsApiKey,
                contentDescription = "API Key de Google Maps",
                testTag = "map_api_key_icon_button"
            ) {
                Icon(
                    imageVector = Icons.Default.Key,
                    contentDescription = null,
                    tint = if (googleMapsApiKey.isNotBlank()) SolarAmber else Color(0xFFCBD5E1)
                )
            }
        }

        // Bottom hint & mandatory attribution strip
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color(0xC80A0D14))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Toca para situar · Cono = FOV cámara",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFD0D9E8)
            )
            Text(
                text = if (layerMode == MapLayerMode.SATELLITE) {
                    "Z$zoom · Tiles © Esri"
                } else {
                    "Z$zoom · © Google Maps"
                },
                style = MonoMetricSmall,
                color = Color(0xFFCBD5E1)
            )
        }
    }
}

@Composable
private fun MapLayerPillButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) SolarAmber else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) Color(0xFF0A0D14) else Color(0xFFE2E8F0),
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) Color(0xFF0A0D14) else Color(0xFFE2E8F0)
        )
    }
}

@Composable
private fun MapControlIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    testTag: String,
    content: @Composable () -> Unit
) {
    Surface(
        color = Color(0xD8121826),
        shape = CircleShape,
        modifier = Modifier
            .size(48.dp)
            .border(1.dp, Color(0xFF2D3B55), CircleShape)
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .fillMaxSize()
                .testTag(testTag)
        ) {
            content()
        }
    }
}
