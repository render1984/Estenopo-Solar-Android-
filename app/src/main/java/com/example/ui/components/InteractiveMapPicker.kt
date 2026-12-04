package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.DeployedCameraEntity
import com.example.i18n.AppLanguage
import com.example.i18n.AppStrings
import com.example.i18n.LocalAppLanguage
import com.example.i18n.LocalAppStrings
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
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.tan

enum class MapLayerMode {
    SATELLITE,
    GOOGLE_SATELLITE,
    STREET;

    val isGoogleLayer: Boolean
        get() = this == GOOGLE_SATELLITE || this == STREET

    val isSatelliteLayer: Boolean
        get() = this == SATELLITE || this == GOOGLE_SATELLITE

    val googleMapType: String
        get() = when (this) {
            GOOGLE_SATELLITE -> "satellite"
            STREET -> "roadmap"
            SATELLITE -> ""
        }

    fun label(strings: AppStrings): String = when (this) {
        SATELLITE -> strings.mapLayerSatellite
        GOOGLE_SATELLITE -> strings.mapLayerGoogleSatellite
        STREET -> strings.mapLayerStreet
    }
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

    fun tileCachePrefix(
        layerMode: MapLayerMode,
        googleMapsApiKey: String,
        language: AppLanguage
    ): String {
        return when (layerMode) {
            MapLayerMode.SATELLITE -> "esri_sat"
            MapLayerMode.GOOGLE_SATELLITE -> {
                val trimmed = googleMapsApiKey.trim()
                if (trimmed.isEmpty()) "gmaps_sat_none" else "gmaps_sat_${language.code}_${trimmed.hashCode()}"
            }
            MapLayerMode.STREET -> {
                val trimmed = googleMapsApiKey.trim()
                if (trimmed.isEmpty()) "gmaps_road_none" else "gmaps_road_${language.code}_${trimmed.hashCode()}"
            }
        }
    }

    suspend fun loadTile(
        z: Int,
        x: Int,
        y: Int,
        layerMode: MapLayerMode,
        googleMapsApiKey: String,
        language: AppLanguage,
        strings: AppStrings
    ): TileLoadResult {
        val prefix = tileCachePrefix(layerMode, googleMapsApiKey, language)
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
                    MapLayerMode.GOOGLE_SATELLITE,
                    MapLayerMode.STREET -> {
                        val cleanedKey = googleMapsApiKey.trim()
                        if (cleanedKey.isEmpty()) {
                            return@withContext TileLoadResult.Error(strings.mapMissingKeyBanner)
                        }
                        val mapType = layerMode.googleMapType
                        when (val sessionRes = GoogleMapTilesHelper.getOrCreateSession(
                            client = client,
                            apiKey = cleanedKey,
                            appLanguage = language,
                            mapType = mapType
                        )) {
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
                                        GoogleMapTilesHelper.invalidateSession(cleanedKey, mapType = mapType)
                                        val errBody = resp.body?.string()
                                        return@withContext TileLoadResult.Error(
                                            GoogleMapTilesHelper.parseApiErrorMessage(errBody, resp.code, language)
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

private fun lonToWorldX(lon: Double, zoom: Double): Double {
    val n = 2.0.pow(zoom)
    return ((lon + 180.0) / 360.0) * n * TILE_PX
}

private fun latToWorldY(lat: Double, zoom: Double): Double {
    val clamped = lat.coerceIn(-85.0, 85.0)
    val rad = Math.toRadians(clamped)
    val n = 2.0.pow(zoom)
    return (1.0 - ln(tan(rad) + 1.0 / cos(rad)) / PI) / 2.0 * n * TILE_PX
}

private fun worldXToLon(worldX: Double, zoom: Double): Double {
    val n = 2.0.pow(zoom) * TILE_PX
    val wrapped = ((worldX % n) + n) % n
    return (wrapped / n) * 360.0 - 180.0
}

private fun worldYToLat(worldY: Double, zoom: Double): Double {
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
    deployedCameras: List<DeployedCameraEntity> = emptyList(),
    selectedDeploymentId: Int? = null,
    onSelectDeployment: (DeployedCameraEntity?) -> Unit = {},
    onOpenDeploymentInField: (DeployedCameraEntity) -> Unit = {},
    onNavigateExternal: (DeployedCameraEntity) -> Unit = {},
    onExpandClick: (() -> Unit)? = null,
    isFullscreen: Boolean = false,
    onCloseFullscreen: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val activeLang = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    val latestDeployed by rememberUpdatedState(deployedCameras)
    val latestOnSelectDeployment by rememberUpdatedState(onSelectDeployment)
    val latestOnCoordSelected by rememberUpdatedState(onCoordinateSelected)
    var zoomFloat by rememberSaveable { mutableDoubleStateOf(5.0) }
    val tileZoom = round(zoomFloat).toInt().coerceIn(MIN_MAP_ZOOM, MAX_MAP_ZOOM)
    val renderedTilePx = TILE_PX * 2.0.pow(zoomFloat - tileZoom)
    var centerLat by remember { mutableDoubleStateOf(selectedLatitude) }
    var centerLon by remember { mutableDoubleStateOf(selectedLongitude) }
    var canvasWidth by remember { mutableIntStateOf(0) }
    var canvasHeight by remember { mutableIntStateOf(0) }
    var googleMapsError by remember(googleMapsApiKey, layerMode, activeLang) { mutableStateOf<String?>(null) }

    // Recenter viewport if selected coordinate moves outside visible canvas (e.g. GPS or manual input)
    LaunchedEffect(selectedLatitude, selectedLongitude, canvasWidth, canvasHeight) {
        val cx = lonToWorldX(centerLon, zoomFloat)
        val cy = latToWorldY(centerLat, zoomFloat)
        val px = lonToWorldX(selectedLongitude, zoomFloat)
        val py = latToWorldY(selectedLatitude, zoomFloat)
        val halfW = (if (canvasWidth > 0) canvasWidth else 800) * 0.45
        val halfH = (if (canvasHeight > 0) canvasHeight else 520) * 0.45
        if (kotlin.math.abs(px - cx) > halfW || kotlin.math.abs(py - cy) > halfH) {
            centerLat = selectedLatitude
            centerLon = selectedLongitude
        }
    }

    val loadedTiles = remember { mutableStateMapOf<String, ImageBitmap>() }
    val activePrefix = MapTileCache.tileCachePrefix(layerMode, googleMapsApiKey, activeLang)

    val centerWorldX = lonToWorldX(centerLon, zoomFloat)
    val centerWorldY = latToWorldY(centerLat, zoomFloat)
    val halfW = (if (canvasWidth > 0) canvasWidth else 800) / 2.0
    val halfH = (if (canvasHeight > 0) canvasHeight else 520) / 2.0
    val maxTileIdx = (1 shl tileZoom) - 1

    val minTileX = floor((centerWorldX - halfW) / renderedTilePx).toInt()
    val maxTileX = ceil((centerWorldX + halfW) / renderedTilePx).toInt()
    val minTileY = floor((centerWorldY - halfH) / renderedTilePx).toInt().coerceIn(0, maxTileIdx)
    val maxTileY = ceil((centerWorldY + halfH) / renderedTilePx).toInt().coerceIn(0, maxTileIdx)

    val visibleTileKeys = remember(tileZoom, minTileX, maxTileX, minTileY, maxTileY, activePrefix) {
        buildList {
            val totalTiles = 1 shl tileZoom
            for (ty in minTileY..maxTileY) {
                for (tx in minTileX..maxTileX) {
                    val normX = ((tx % totalTiles) + totalTiles) % totalTiles
                    add(Triple(tileZoom, normX, ty))
                }
            }
        }
    }

    LaunchedEffect(visibleTileKeys, activePrefix, googleMapsApiKey, layerMode, activeLang) {
        if (layerMode.isGoogleLayer && googleMapsApiKey.isBlank()) {
            googleMapsError = strings.mapMissingKeyBanner
            return@LaunchedEffect
        }

        val missingTiles = visibleTileKeys.filter { (tz, tx, ty) ->
            !loadedTiles.containsKey("$activePrefix/$tz/$tx/$ty")
        }
        if (missingTiles.isEmpty()) return@LaunchedEffect

        val results = coroutineScope {
            missingTiles.map { (tz, tx, ty) ->
                async {
                    MapTileCache.loadTile(tz, tx, ty, layerMode, googleMapsApiKey, activeLang, strings)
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
        } else if (firstError != null && layerMode.isGoogleLayer) {
            googleMapsError = firstError
        }
    }

    val isDarkCanvasBackground = isDarkStyle || layerMode.isSatelliteLayer

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .then(if (isFullscreen) Modifier.fillMaxSize() else Modifier.height(330.dp))
            .clip(if (isFullscreen) RoundedCornerShape(0.dp) else RoundedCornerShape(20.dp))
            .background(if (isDarkCanvasBackground) Color(0xFF0B111E) else Color(0xFFE4ECF4))
            .then(
                if (isFullscreen) Modifier
                else Modifier.border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
            )
            .onSizeChanged {
                canvasWidth = it.width
                canvasHeight = it.height
            }
            .testTag("interactive_map_canvas")
            .pointerInput(Unit) {
                detectTapGestures { tapOffset ->
                    val hitRadiusPx = 28.dp.toPx()
                    val currentZoom = zoomFloat
                    val cxW = lonToWorldX(centerLon, currentZoom)
                    val cyW = latToWorldY(centerLat, currentZoom)
                    val worldSpan = 2.0.pow(currentZoom) * TILE_PX
                    val tappedDep = latestDeployed.firstOrNull { dep ->
                        val dwx = lonToWorldX(dep.longitude, currentZoom)
                        val dwy = latToWorldY(dep.latitude, currentZoom)
                        var ddx = dwx - cxW
                        if (ddx > worldSpan / 2.0) ddx -= worldSpan
                        if (ddx < -worldSpan / 2.0) ddx += worldSpan
                        val sx = (size.width / 2.0 + ddx).toFloat()
                        val sy = (size.height / 2.0 + (dwy - cyW)).toFloat()
                        kotlin.math.hypot((tapOffset.x - sx).toDouble(), (tapOffset.y - sy).toDouble()) <= hitRadiusPx
                    }
                    if (tappedDep != null) {
                        latestOnSelectDeployment(tappedDep)
                    } else {
                        val tapWorldX = cxW + (tapOffset.x - size.width / 2.0)
                        val tapWorldY = cyW + (tapOffset.y - size.height / 2.0)
                        val newLat = worldYToLat(tapWorldY, currentZoom)
                        val newLon = worldXToLon(tapWorldX, currentZoom)
                        latestOnCoordSelected(newLat, newLon)
                    }
                }
            }
            .pointerInput(Unit) {
                detectTransformGestures { centroid, pan, gestureZoom, _ ->
                    val prevZoom = zoomFloat
                    val zoomDelta = if (gestureZoom > 0f && gestureZoom != 1f) {
                        ln(gestureZoom.toDouble()) / ln(2.0)
                    } else 0.0
                    val nextZoom = (prevZoom + zoomDelta).coerceIn(
                        MIN_MAP_ZOOM.toDouble(),
                        MAX_MAP_ZOOM.toDouble()
                    )
                    val actualScale = 2.0.pow(nextZoom - prevZoom)

                    val wPx = if (canvasWidth > 0) canvasWidth.toDouble() else size.width.toDouble()
                    val hPx = if (canvasHeight > 0) canvasHeight.toDouble() else size.height.toDouble()
                    val prevCx = lonToWorldX(centerLon, prevZoom)
                    val prevCy = latToWorldY(centerLat, prevZoom)
                    val focusX = centroid.x.toDouble() - wPx / 2.0
                    val focusY = centroid.y.toDouble() - hPx / 2.0

                    val nextCx = (prevCx + focusX) * actualScale - focusX - pan.x.toDouble()
                    val nextCy = (prevCy + focusY) * actualScale - focusY - pan.y.toDouble()

                    zoomFloat = nextZoom
                    centerLon = worldXToLon(nextCx, nextZoom)
                    centerLat = worldYToLat(nextCy, nextZoom)
                }
            }
    ) {
        val isWideMapOverlay = maxWidth >= 460.dp

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cxWorld = lonToWorldX(centerLon, zoomFloat)
            val cyWorld = latToWorldY(centerLat, zoomFloat)
            val totalTiles = 1 shl tileZoom

            clipRect {
                // 1. Draw raster tiles (with parent-tile fallback while zooming/loading)
                for (ty in minTileY..maxTileY) {
                    for (tx in minTileX..maxTileX) {
                        val normX = ((tx % totalTiles) + totalTiles) % totalTiles
                        val key = "$activePrefix/$tileZoom/$normX/$ty"
                        val screenX = (tx * renderedTilePx - cxWorld + w / 2.0).roundToInt()
                        val screenY = (ty * renderedTilePx - cyWorld + h / 2.0).roundToInt()
                        val screenRight = ((tx + 1) * renderedTilePx - cxWorld + w / 2.0).roundToInt()
                        val screenBottom = ((ty + 1) * renderedTilePx - cyWorld + h / 2.0).roundToInt()
                        val tileDstW = (screenRight - screenX + 1).coerceAtLeast(1)
                        val tileDstH = (screenBottom - screenY + 1).coerceAtLeast(1)

                        val bmp = loadedTiles[key]
                        if (bmp != null) {
                            drawImage(
                                image = bmp,
                                dstOffset = IntOffset(screenX, screenY),
                                dstSize = IntSize(tileDstW, tileDstH)
                            )
                        } else {
                            // Try parent tile at tileZoom - 1 or tileZoom - 2 so pinch-zoom/pans stay smooth
                            var drewFallback = false
                            for (dz in 1..2) {
                                val pz = tileZoom - dz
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
                                        dstSize = IntSize(tileDstW, tileDstH)
                                    )
                                    drewFallback = true
                                    break
                                }
                            }
                            if (!drewFallback) {
                                drawRect(
                                    color = if (isDarkCanvasBackground) Color(0xFF10192B) else Color(0xFFD8E4F0),
                                    topLeft = Offset(screenX.toFloat(), screenY.toFloat()),
                                    size = Size(tileDstW.toFloat(), tileDstH.toFloat()),
                                    style = Stroke(width = 0.8f)
                                )
                            }
                        }
                    }
                }

                // 2. Astronomical reference parallels (Equator 0°, Tropics ±23.44°)
                val eqY = (latToWorldY(0.0, zoomFloat) - cyWorld + h / 2.0).toFloat()
                val tropicNorthY = (latToWorldY(23.44, zoomFloat) - cyWorld + h / 2.0).toFloat()
                val tropicSouthY = (latToWorldY(-23.44, zoomFloat) - cyWorld + h / 2.0).toFloat()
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
                val pinWorldX = lonToWorldX(selectedLongitude, zoomFloat)
                val pinWorldY = latToWorldY(selectedLatitude, zoomFloat)
                val worldSpan = 2.0.pow(zoomFloat) * TILE_PX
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

                // 4. Deployed Field Camera Markers
                for (dep in deployedCameras) {
                    val depWorldX = lonToWorldX(dep.longitude, zoomFloat)
                    val depWorldY = latToWorldY(dep.latitude, zoomFloat)
                    var ddx = depWorldX - cxWorld
                    if (ddx > worldSpan / 2.0) ddx -= worldSpan
                    if (ddx < -worldSpan / 2.0) ddx += worldSpan
                    val depX = (w / 2.0 + ddx).toFloat()
                    val depY = (h / 2.0 + (depWorldY - cyWorld)).toFloat()
                    if (depX < -30f || depX > w + 30f || depY < -30f || depY > h + 30f) continue

                    val isSelected = dep.id == selectedDeploymentId
                    val pinColor = if (dep.isCollected) Color(0xFF94A3B8) else Color(0xFF10B981)
                    if (isSelected) {
                        drawCircle(
                            color = CelestialCyan.copy(alpha = 0.32f),
                            radius = 22f,
                            center = Offset(depX, depY)
                        )
                        drawCircle(
                            color = CelestialCyan,
                            radius = 15f,
                            center = Offset(depX, depY),
                            style = Stroke(width = 2.4f)
                        )
                    }
                    drawCircle(
                        color = Color(0xFF06090F),
                        radius = 11f,
                        center = Offset(depX, depY)
                    )
                    drawCircle(
                        color = pinColor,
                        radius = 8.5f,
                        center = Offset(depX, depY)
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 3.2f,
                        center = Offset(depX, depY)
                    )
                }
            }
        }

        // Top HUD: Coords pill + 3-way Layer Switcher (Free Esri Sat | Google Sat | Google Street)
        val coordPill: @Composable () -> Unit = {
            Surface(
                color = Color(0xCC0A0D14),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "LAT ${"%.4f".format(selectedLatitude)}° · LON ${"%.4f".format(selectedLongitude)}°",
                    style = MonoMetricSmall,
                    color = SolarAmber,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
        val layerSwitcherPill: @Composable () -> Unit = {
            Surface(
                color = Color(0xD80A0D14),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.border(1.dp, Color(0xFF2D3B55), RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    MapLayerPillButton(
                        label = MapLayerMode.SATELLITE.label(strings),
                        icon = Icons.Default.Public,
                        selected = layerMode == MapLayerMode.SATELLITE,
                        testTag = "map_layer_satellite",
                        onClick = { onLayerModeChange(MapLayerMode.SATELLITE) }
                    )
                    MapLayerPillButton(
                        label = MapLayerMode.GOOGLE_SATELLITE.label(strings),
                        icon = Icons.Default.SatelliteAlt,
                        selected = layerMode == MapLayerMode.GOOGLE_SATELLITE,
                        testTag = "map_layer_google_satellite",
                        onClick = { onLayerModeChange(MapLayerMode.GOOGLE_SATELLITE) }
                    )
                    MapLayerPillButton(
                        label = MapLayerMode.STREET.label(strings),
                        icon = Icons.Default.Map,
                        selected = layerMode == MapLayerMode.STREET,
                        testTag = "map_layer_street",
                        onClick = { onLayerModeChange(MapLayerMode.STREET) }
                    )
                }
            }
        }

        if (isWideMapOverlay) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                coordPill()
                layerSwitcherPill()
            }
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 10.dp, top = 10.dp, end = 64.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                coordPill()
                layerSwitcherPill()
            }
        }

        // Selected Field Camera Callout Card OR Google Maps API error banner
        val selectedDep = deployedCameras.firstOrNull { it.id == selectedDeploymentId }
        if (selectedDep != null) {
            val nowMs = System.currentTimeMillis()
            val daysRem = ceil((selectedDep.pickupAtMillis - nowMs) / 86_400_000.0).toInt()
            val statusBadge = when {
                selectedDep.isCollected -> strings.mapFieldCamCollected
                daysRem <= 0 -> "${strings.mapFieldCamActive} · ${strings.fieldStatusReady}"
                daysRem == 1 -> "${strings.mapFieldCamActive} · ${strings.fieldStatusTomorrow}"
                else -> "${strings.mapFieldCamActive} · ${strings.fieldStatusDaysLeft(daysRem)}"
            }
            Surface(
                color = Color(0xEB0A0F1A),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 66.dp, bottom = 36.dp)
                    .border(1.dp, CelestialCyan.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                    .testTag("map_deployment_callout")
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (selectedDep.spotPhotoUri.isNotBlank()) {
                            AsyncImage(
                                model = selectedDep.spotPhotoUri,
                                contentDescription = selectedDep.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedDep.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = Color(0xFFF5EFE6),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = statusBadge,
                                style = MonoMetricSmall,
                                color = if (selectedDep.isCollected) Color(0xFF94A3B8) else Color(0xFF34D399)
                            )
                        }
                        IconButton(
                            onClick = { onSelectDeployment(null) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = strings.langClose, tint = Color(0xFFCBD5E1), modifier = Modifier.size(16.dp))
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onOpenDeploymentInField(selectedDep) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f).testTag("map_callout_open_field")
                        ) {
                            Icon(Icons.Default.OpenInNew, contentDescription = null, tint = CelestialCyan, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.mapOpenInFieldTab, color = CelestialCyan, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onNavigateExternal(selectedDep) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f).testTag("map_callout_navigate")
                        ) {
                            Icon(Icons.Default.Directions, contentDescription = null, tint = SolarAmber, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.mapNavigateExternal, color = SolarAmber, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                }
            }
        } else if (layerMode.isGoogleLayer && googleMapsError != null) {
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
                        Text(strings.mapApiKeyBtn)
                    }
                }
            }
        }

        // Right-side map zoom, recenter & Google Maps API key controls (48dp touch targets)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp, top = if (isWideMapOverlay) 26.dp else 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MapControlIconButton(
                onClick = {
                    zoomFloat = (floor(zoomFloat) + 1.0).coerceIn(
                        MIN_MAP_ZOOM.toDouble(),
                        MAX_MAP_ZOOM.toDouble()
                    )
                },
                testTag = "map_zoom_in"
            ) {
                Icon(Icons.Default.Add, contentDescription = strings.mapCdZoomIn, tint = Color.White)
            }
            MapControlIconButton(
                onClick = {
                    zoomFloat = (ceil(zoomFloat) - 1.0).coerceIn(
                        MIN_MAP_ZOOM.toDouble(),
                        MAX_MAP_ZOOM.toDouble()
                    )
                },
                testTag = "map_zoom_out"
            ) {
                Icon(Icons.Default.Remove, contentDescription = strings.mapCdZoomOut, tint = Color.White)
            }
            MapControlIconButton(
                onClick = {
                    centerLat = selectedLatitude
                    centerLon = selectedLongitude
                },
                testTag = "map_recenter"
            ) {
                Icon(Icons.Default.CenterFocusStrong, contentDescription = strings.mapCdRecenter, tint = SolarAmber)
            }
            MapControlIconButton(
                onClick = onRequestGoogleMapsApiKey,
                testTag = "map_api_key_icon_button"
            ) {
                Icon(
                    imageVector = Icons.Default.Key,
                    contentDescription = strings.mapCdApiKey,
                    tint = if (googleMapsApiKey.isNotBlank()) SolarAmber else Color(0xFFCBD5E1)
                )
            }
            if (!isFullscreen && onExpandClick != null) {
                MapControlIconButton(
                    onClick = onExpandClick,
                    testTag = "map_expand_fullscreen_btn"
                ) {
                    Icon(
                        imageVector = Icons.Default.Fullscreen,
                        contentDescription = strings.cdExpandViewer,
                        tint = Color.White
                    )
                }
            } else if (isFullscreen && onCloseFullscreen != null) {
                MapControlIconButton(
                    onClick = onCloseFullscreen,
                    testTag = "map_close_fullscreen_btn"
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = strings.cdCloseExpandedViewer,
                        tint = Color.White
                    )
                }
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
                text = strings.mapBottomHint,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFD0D9E8),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            Text(
                text = when (layerMode) {
                    MapLayerMode.SATELLITE -> "Z$tileZoom · Tiles © Esri"
                    MapLayerMode.GOOGLE_SATELLITE -> "Z$tileZoom · Sat © Google"
                    MapLayerMode.STREET -> "Z$tileZoom · © Google Maps"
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
            .padding(horizontal = 7.dp, vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) Color(0xFF0A0D14) else Color(0xFFE2E8F0),
            modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) Color(0xFF0A0D14) else Color(0xFFE2E8F0),
            maxLines = 1
        )
    }
}

@Composable
private fun MapControlIconButton(
    onClick: () -> Unit,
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
