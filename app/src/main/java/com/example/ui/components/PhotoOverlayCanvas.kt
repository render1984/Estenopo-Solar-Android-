package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.CameraConfig
import com.example.domain.OpticsMetrics
import com.example.domain.PhotoOverlayState
import com.example.domain.SolarTrailCurve
import com.example.i18n.LocalAppStrings
import com.example.service.PhotoExifHelper
import com.example.ui.theme.CelestialCyan
import com.example.ui.theme.MonoMetricSmall
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.TrailEquinoxCopper
import com.example.ui.theme.TrailSummerGold
import com.example.ui.theme.TrailWinterCyan
import kotlin.math.roundToInt

enum class PhotoTouchMode {
    ALIGN_TRAILS,
    PAINT_HORIZON,
    ZOOM_PAN
}

@Composable
fun PhotoOverlayCanvas(
    photoOverlay: PhotoOverlayState,
    photoCurves: List<SolarTrailCurve>,
    photoHorizonCurve: List<Pair<Float, Float>>,
    photoPinholeOutline: List<List<Pair<Float, Float>>>,
    config: CameraConfig,
    metrics: OpticsMetrics,
    interactiveDragEnabled: Boolean = true,
    touchMode: PhotoTouchMode = PhotoTouchMode.ALIGN_TRAILS,
    onTakePhotoClick: () -> Unit,
    onPickPhotoClick: () -> Unit,
    onDragOrientation: (deltaAzDeg: Double, deltaTiltDeg: Double) -> Unit,
    onHorizonStrokeFinished: (List<Pair<Float, Float>>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val meta = photoOverlay.metadata
    val latestOnDrag by rememberUpdatedState(onDragOrientation)
    val latestOnHorizonStroke by rememberUpdatedState(onHorizonStrokeFinished)
    var horizonStrokePoints by remember(meta?.uriString, touchMode) {
        mutableStateOf<List<Pair<Float, Float>>>(emptyList())
    }

    if (meta == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color(0xFF0A0F1B))
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PhotoCamera,
                    contentDescription = null,
                    tint = SolarAmber,
                    modifier = Modifier.size(34.dp)
                )
                Text(
                    text = strings.photoEmptyTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color(0xFFF5EFE6),
                    textAlign = TextAlign.Center
                )
                Text(
                    text = strings.photoEmptyDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFAAB7CE),
                    textAlign = TextAlign.Center
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onTakePhotoClick,
                        modifier = Modifier.testTag("photo_overlay_camera_btn")
                    ) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.photoTakeBtn)
                    }
                    OutlinedButton(
                        onClick = onPickPhotoClick,
                        modifier = Modifier.testTag("photo_overlay_gallery_btn")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.photoGalleryBtn)
                    }
                }
            }
        }
        return
    }

    val (fovH, fovV) = PhotoExifHelper.computeRectilinearFov(
        orientedWidthPx = meta.imageWidthPx,
        orientedHeightPx = meta.imageHeightPx,
        focal35mm = photoOverlay.activeFocal35mm
    )

    val gestureModifier = when {
        !interactiveDragEnabled || touchMode == PhotoTouchMode.ZOOM_PAN -> Modifier
        touchMode == PhotoTouchMode.PAINT_HORIZON -> Modifier.pointerInput(meta.uriString, fovH, fovV, touchMode) {
            awaitEachGesture {
                val down = awaitFirstDown()
                down.consume()
                val w = size.width.coerceAtLeast(1).toFloat()
                val h = size.height.coerceAtLeast(1).toFloat()
                val collected = mutableListOf(
                    (down.position.x / w).coerceIn(0f, 1f) to (down.position.y / h).coerceIn(0f, 1f)
                )
                horizonStrokePoints = collected.toList()
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                    if (change == null || !change.pressed) break
                    change.consume()
                    val u = (change.position.x / w).coerceIn(0f, 1f)
                    val v = (change.position.y / h).coerceIn(0f, 1f)
                    val prev = collected.lastOrNull()
                    if (prev == null || kotlin.math.hypot((u - prev.first).toDouble(), (v - prev.second).toDouble()) > 0.008) {
                        collected.add(u to v)
                        horizonStrokePoints = collected.toList()
                    }
                }
                if (collected.isNotEmpty()) {
                    latestOnHorizonStroke(collected.toList())
                }
                horizonStrokePoints = emptyList()
            }
        }
        else -> Modifier.pointerInput(meta.uriString, fovH, fovV, touchMode) {
            detectDragGestures { change, dragAmount ->
                change.consume()
                val w = size.width.coerceAtLeast(1).toDouble()
                val h = size.height.coerceAtLeast(1).toDouble()
                val deltaAz = -(dragAmount.x / w) * fovH
                val deltaTilt = (dragAmount.y / h) * fovV
                latestOnDrag(deltaAz, deltaTilt)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF05070D))
            .then(gestureModifier)
    ) {
        AsyncImage(
            model = meta.uriString,
            contentDescription = strings.photoCdOverlay,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize()
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val opacity = photoOverlay.trailOpacity.coerceIn(0.15f, 1f)
            val dashHorizon = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            val dashFrame = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)

            clipRect {
                // 1. Horizon + obstruction profile guide
                if ((photoOverlay.showHorizonGuide || touchMode == PhotoTouchMode.PAINT_HORIZON) && photoHorizonCurve.size >= 2) {
                    val hPath = Path()
                    photoHorizonCurve.forEachIndexed { idx, (u, v) ->
                        val px = u * w
                        val py = v * h
                        if (idx == 0) hPath.moveTo(px, py) else hPath.lineTo(px, py)
                    }
                    drawPath(
                        path = hPath,
                        color = Color.Black.copy(alpha = 0.55f * opacity),
                        style = Stroke(width = 5f, pathEffect = dashHorizon)
                    )
                    drawPath(
                        path = hPath,
                        color = (if (touchMode == PhotoTouchMode.PAINT_HORIZON) SolarAmber else Color(0xFFE2E8F0)).copy(alpha = 0.90f * opacity),
                        style = Stroke(width = 2.6f, pathEffect = dashHorizon)
                    )
                }

                // 1b. Live user horizon skyline stroke while drawing
                if (horizonStrokePoints.isNotEmpty()) {
                    if (horizonStrokePoints.size == 1) {
                        val (u, v) = horizonStrokePoints.first()
                        drawCircle(
                            color = SolarAmber,
                            radius = 7f,
                            center = Offset(u * w, v * h)
                        )
                    } else {
                        val strokePath = Path()
                        horizonStrokePoints.forEachIndexed { idx, (u, v) ->
                            val px = u * w
                            val py = v * h
                            if (idx == 0) strokePath.moveTo(px, py) else strokePath.lineTo(px, py)
                        }
                        drawPath(
                            path = strokePath,
                            color = Color.Black.copy(alpha = 0.6f),
                            style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        drawPath(
                            path = strokePath,
                            color = SolarAmber,
                            style = Stroke(width = 3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }

                // 2. Pinhole camera paper FOV outline projected onto the photo
                if (photoOverlay.showPinholeFrame) {
                    for (chain in photoPinholeOutline) {
                        if (chain.size < 2) continue
                        val fPath = Path()
                        chain.forEachIndexed { idx, (u, v) ->
                            val px = u * w
                            val py = v * h
                            if (idx == 0) fPath.moveTo(px, py) else fPath.lineTo(px, py)
                        }
                        drawPath(
                            path = fPath,
                            color = Color.Black.copy(alpha = 0.45f * opacity),
                            style = Stroke(width = 4.8f, pathEffect = dashFrame)
                        )
                        drawPath(
                            path = fPath,
                            color = CelestialCyan.copy(alpha = 0.90f * opacity),
                            style = Stroke(width = 2.4f, pathEffect = dashFrame)
                        )
                    }
                }

                // 3. Projected rectilinear solar arcs with daylight contrast halo
                for (curve in photoCurves) {
                    val baseColor = if (curve.seasonProgress < 0.5f) {
                        lerp(TrailWinterCyan, TrailEquinoxCopper, curve.seasonProgress * 2f)
                    } else {
                        lerp(TrailEquinoxCopper, TrailSummerGold, (curve.seasonProgress - 0.5f) * 2f)
                    }

                    val shadowWidth = if (curve.isHighlightEvent) 9.5f else 5.8f
                    val glowWidth = if (curve.isHighlightEvent) 7.5f else 4.2f
                    val coreWidth = if (curve.isHighlightEvent) 3.0f else 1.7f
                    val coreAlpha = (if (curve.isHighlightEvent) 0.98f else 0.78f) * opacity
                    val glowAlpha = (if (curve.isHighlightEvent) 0.42f else 0.22f) * opacity

                    val pts = curve.points
                    for (i in 0 until pts.size - 1) {
                        val p0 = pts[i]
                        val p1 = pts[i + 1]
                        val trans = (p0.transmission + p1.transmission) * 0.5f
                        if (trans <= 0.05f) continue

                        val start = Offset(p0.u * w, p0.v * h)
                        val end = Offset(p1.u * w, p1.v * h)

                        drawLine(
                            color = Color.Black.copy(alpha = 0.34f * trans * opacity),
                            start = start,
                            end = end,
                            strokeWidth = shadowWidth,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = baseColor.copy(alpha = glowAlpha * trans),
                            start = start,
                            end = end,
                            strokeWidth = glowWidth,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = baseColor.copy(alpha = coreAlpha * trans),
                            start = start,
                            end = end,
                            strokeWidth = coreWidth,
                            cap = StrokeCap.Round
                        )
                    }
                }

                // 4. Subtle center reticle for horizon & azimuth calibration
                val cx = w * 0.5f
                val cy = h * 0.5f
                drawLine(Color.White.copy(alpha = 0.35f), Offset(cx - 10f, cy), Offset(cx + 10f, cy), 1.5f)
                drawLine(Color.White.copy(alpha = 0.35f), Offset(cx, cy - 10f), Offset(cx, cy + 10f), 1.5f)
            }
        }

        // Top-left calibration & pinhole vs photo FOV badge
        val pinholeWiderThanPhoto = metrics.horizontalFovDeg > fovH + 5.0
        Surface(
            color = Color(0xB8090D16),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
        ) {
            Text(
                text = buildString {
                    append("${photoOverlay.activeFocal35mm.roundToInt()}${strings.mmEqShort} (${fovH.roundToInt()}°×${fovV.roundToInt()}°)")
                    if (pinholeWiderThanPhoto) {
                        append(" · ${strings.readoutPinhole} ${metrics.horizontalFovDeg.roundToInt()}°")
                    }
                    if (interactiveDragEnabled && touchMode == PhotoTouchMode.ALIGN_TRAILS) {
                        append(" · ${strings.photoDragAlignHint}")
                    } else if (interactiveDragEnabled && touchMode == PhotoTouchMode.PAINT_HORIZON) {
                        append(" · ${strings.photoHorizonPaintHint}")
                    }
                },
                style = MonoMetricSmall,
                color = Color(0xFFE7DFD0),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}
