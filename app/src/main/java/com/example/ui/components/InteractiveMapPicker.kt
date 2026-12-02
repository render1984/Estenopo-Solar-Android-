package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CelestialCyan
import com.example.ui.theme.MonoMetricSmall
import com.example.ui.theme.SolarAmber
import kotlinx.coroutines.Dispatchers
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
import kotlin.math.sinh
import kotlin.math.tan

private object MapTileCache {
    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    val cache = LruCache<String, ImageBitmap>(120)

    suspend fun loadTile(z: Int, x: Int, y: Int, darkStyle: Boolean): ImageBitmap? {
        val styleKey = if (darkStyle) "dark_all" else "rastertiles/voyager"
        val cacheKey = "$styleKey/$z/$x/$y"
        cache.get(cacheKey)?.let { return it }

        return withContext(Dispatchers.IO) {
            try {
                val sub = listOf("a", "b", "c", "d")[((x + y) and 3)]
                val url = "https://$sub.basemaps.cartocdn.com/$styleKey/$z/$x/$y.png"
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "EstenopoSolarAndroid/1.0")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext null
                    val bytes = resp.body?.bytes() ?: return@withContext null
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext null
                    val img = bmp.asImageBitmap()
                    cache.put(cacheKey, img)
                    img
                }
            } catch (_: Exception) {
                null
            }
        }
    }
}

private const val TILE_PX = 256.0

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
    onCoordinateSelected: (Double, Double) -> Unit,
    modifier: Modifier = Modifier
) {
    var zoom by remember { mutableIntStateOf(4) }
    var centerLat by remember { mutableDoubleStateOf(selectedLatitude) }
    var centerLon by remember { mutableDoubleStateOf(selectedLongitude) }
    var canvasSize by remember { mutableIntStateOf(0) }
    var canvasHeight by remember { mutableIntStateOf(0) }

    // Sync map viewport when user triggers GPS or picks a city outside current selection
    LaunchedEffect(selectedLatitude, selectedLongitude) {
        val distLat = kotlin.math.abs(centerLat - selectedLatitude)
        val distLon = kotlin.math.abs(centerLon - selectedLongitude)
        if (distLat > 15.0 || distLon > 15.0) {
            centerLat = selectedLatitude
            centerLon = selectedLongitude
        }
    }

    val loadedTiles = remember { mutableStateMapOf<String, ImageBitmap>() }

    // Determine visible tiles for current viewport
    val centerWorldX = lonToWorldX(centerLon, zoom)
    val centerWorldY = latToWorldY(centerLat, zoom)
    val halfW = (if (canvasSize > 0) canvasSize else 800) / 2.0
    val halfH = (if (canvasHeight > 0) canvasHeight else 520) / 2.0
    val maxTileIdx = (1 shl zoom) - 1

    val minTileX = floor((centerWorldX - halfW) / TILE_PX).toInt()
    val maxTileX = ceil((centerWorldX + halfW) / TILE_PX).toInt()
    val minTileY = floor((centerWorldY - halfH) / TILE_PX).toInt().coerceIn(0, maxTileIdx)
    val maxTileY = ceil((centerWorldY + halfH) / TILE_PX).toInt().coerceIn(0, maxTileIdx)

    val visibleTileKeys = remember(zoom, minTileX, maxTileX, minTileY, maxTileY, isDarkStyle) {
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

    LaunchedEffect(visibleTileKeys, isDarkStyle) {
        val stylePrefix = if (isDarkStyle) "d" else "l"
        for ((tz, tx, ty) in visibleTileKeys) {
            val key = "$stylePrefix/$tz/$tx/$ty"
            if (!loadedTiles.containsKey(key)) {
                val bmp = MapTileCache.loadTile(tz, tx, ty, isDarkStyle)
                if (bmp != null) {
                    loadedTiles[key] = bmp
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(310.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (isDarkStyle) Color(0xFF0B111E) else Color(0xFFE4ECF4))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
            .onSizeChanged {
                canvasSize = it.width
                canvasHeight = it.height
            }
            .testTag("interactive_map_canvas")
            .pointerInput(zoom, centerLat, centerLon, canvasSize, canvasHeight) {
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
            val stylePrefix = if (isDarkStyle) "d" else "l"

            clipRect {
                // 1. Draw raster tiles
                for (ty in minTileY..maxTileY) {
                    for (tx in minTileX..maxTileX) {
                        val normX = ((tx % totalTiles) + totalTiles) % totalTiles
                        val key = "$stylePrefix/$zoom/$normX/$ty"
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
                            // Crisp grid placeholder cell while tile fetches
                            drawRect(
                                color = if (isDarkStyle) Color(0xFF10192B) else Color(0xFFD8E4F0),
                                topLeft = Offset(screenX.toFloat(), screenY.toFloat()),
                                size = androidx.compose.ui.geometry.Size(TILE_PX.toFloat(), TILE_PX.toFloat()),
                                style = Stroke(width = 0.8f)
                            )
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
                        color = CelestialCyan.copy(alpha = 0.5f),
                        start = Offset(0f, eqY),
                        end = Offset(w, eqY),
                        strokeWidth = 1.8f,
                        pathEffect = dash
                    )
                }
                if (tropicNorthY in 0f..h) {
                    drawLine(
                        color = SolarAmber.copy(alpha = 0.4f),
                        start = Offset(0f, tropicNorthY),
                        end = Offset(w, tropicNorthY),
                        strokeWidth = 1.4f,
                        pathEffect = dash
                    )
                }
                if (tropicSouthY in 0f..h) {
                    drawLine(
                        color = SolarAmber.copy(alpha = 0.4f),
                        start = Offset(0f, tropicSouthY),
                        end = Offset(w, tropicSouthY),
                        strokeWidth = 1.4f,
                        pathEffect = dash
                    )
                }

                // 3. Selected GPS Coordinate Pin + Astronomical Reticle
                val pinWorldX = lonToWorldX(selectedLongitude, zoom)
                val pinWorldY = latToWorldY(selectedLatitude, zoom)
                val worldSpan = totalTiles * TILE_PX
                var dx = pinWorldX - cxWorld
                if (dx > worldSpan / 2.0) dx -= worldSpan
                if (dx < -worldSpan / 2.0) dx += worldSpan

                val pinX = (w / 2.0 + dx).toFloat()
                val pinY = (h / 2.0 + (pinWorldY - cyWorld)).toFloat()

                // Crosshair lines through pin
                drawLine(
                    color = SolarAmber.copy(alpha = 0.35f),
                    start = Offset(pinX - 36f, pinY),
                    end = Offset(pinX + 36f, pinY),
                    strokeWidth = 1.6f
                )
                drawLine(
                    color = SolarAmber.copy(alpha = 0.35f),
                    start = Offset(pinX, pinY - 36f),
                    end = Offset(pinX, pinY + 36f),
                    strokeWidth = 1.6f
                )
                // Glowing beacon rings
                drawCircle(
                    color = SolarAmber.copy(alpha = 0.25f),
                    radius = 22f,
                    center = Offset(pinX, pinY)
                )
                drawCircle(
                    color = SolarAmber,
                    radius = 12f,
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

        // Right-side map zoom & recenter controls
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MapControlIconButton(
                onClick = { zoom = (zoom + 1).coerceAtMost(14) },
                contentDescription = "Acercar mapa",
                testTag = "map_zoom_in"
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Color.White)
            }
            MapControlIconButton(
                onClick = { zoom = (zoom - 1).coerceAtLeast(2) },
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
        }

        // Bottom hint & attribution strip
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color(0xB80A0D14))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Toca para fijar punto · Arrastra para mover",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFD0D9E8)
            )
            Text(
                text = "Z$zoom · OSM/CARTO",
                style = MonoMetricSmall,
                color = Color(0xFF94A3B8)
            )
        }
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
