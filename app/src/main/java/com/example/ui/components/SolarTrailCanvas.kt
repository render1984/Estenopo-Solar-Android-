package com.example.ui.components

import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.domain.AstronomicalWindow
import com.example.domain.AtmosphereSettings
import com.example.domain.CameraConfig
import com.example.domain.ContainerGeometry
import com.example.domain.HorizonObstructionProfile
import com.example.domain.OpticsMetrics
import com.example.domain.PhotoOverlayState
import com.example.domain.SolarDomeArc3D
import com.example.domain.SolarTrailCurve
import com.example.domain.SunRaySample3D
import com.example.i18n.AppStrings
import com.example.i18n.DomainLocalizer
import com.example.i18n.LocalAppLanguage
import com.example.i18n.LocalAppStrings
import com.example.service.PhotoExifHelper
import com.example.ui.theme.CelestialCyan
import com.example.ui.theme.MonoMetricSmall
import com.example.ui.theme.PaperEmulsionHorizon
import com.example.ui.theme.PaperEmulsionMid
import com.example.ui.theme.PaperEmulsionTop
import com.example.ui.theme.PaperGroundSilhouette
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.TrailEquinoxCopper
import com.example.ui.theme.TrailSummerGold
import com.example.ui.theme.TrailWinterCyan
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

enum class ViewerDisplayMode {
    PAPER_REAL,
    SIM_3D,
    PHOTO_OVERLAY,
    TECHNICAL_TRAILS;

    fun label(strings: AppStrings): String = when (this) {
        PAPER_REAL -> strings.modePaper
        SIM_3D -> strings.mode3d
        PHOTO_OVERLAY -> strings.modePhoto
        TECHNICAL_TRAILS -> strings.modeTrails
    }
}

@Composable
fun SolarVisualizationCard(
    mode: ViewerDisplayMode,
    showNegativePaper: Boolean,
    onToggleNegativePaper: () -> Unit,
    onExpandClick: () -> Unit,
    config: CameraConfig,
    metrics: OpticsMetrics,
    window: AstronomicalWindow,
    atmosphere: AtmosphereSettings,
    curves: List<SolarTrailCurve>,
    domeArcs3D: List<SolarDomeArc3D>,
    horizonCurve: List<Pair<Float, Float>>,
    horizonProfile: HorizonObstructionProfile,
    sunRayEnabled: Boolean,
    sunRayDayOfYear: Int,
    sunRayHour: Double,
    sunRaySample: SunRaySample3D?,
    onSunRayChange: (Boolean, Int, Double) -> Unit,
    photoOverlay: PhotoOverlayState,
    photoCurves: List<SolarTrailCurve>,
    photoHorizonCurve: List<Pair<Float, Float>>,
    photoPinholeOutline: List<List<Pair<Float, Float>>>,
    photoTouchMode: PhotoTouchMode = PhotoTouchMode.ALIGN_TRAILS,
    onSelectPhotoTouchMode: (PhotoTouchMode) -> Unit = {},
    onTakePhotoClick: () -> Unit,
    onPickPhotoClick: () -> Unit,
    onDragPhotoOrientation: (Double, Double) -> Unit,
    onHorizonStrokeFinished: (List<Pair<Float, Float>>) -> Unit = {},
    viewMode3D: Camera3DViewMode,
    autoRotate3D: Boolean,
    onSelectViewMode3D: (Camera3DViewMode) -> Unit,
    onToggleAutoRotate3D: () -> Unit,
    onDownloadImage: () -> Unit = {},
    captureController3D: SolarDome3DCaptureController? = null,
    modifier: Modifier = Modifier,
    isCompactHeight: Boolean = false
) {
    val activeLang = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    val paperAspect = (metrics.optimalPaperWidthMm / metrics.optimalPaperHeightMm)
        .toFloat()
        .coerceIn(1.15f, 2.15f)
    val photoAspect = photoOverlay.metadata?.orientedAspectRatio ?: 1.33f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF070A12))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
            .padding(10.dp)
    ) {
        // Minimal top telemetry strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = when (mode) {
                    ViewerDisplayMode.PAPER_REAL ->
                        "${DomainLocalizer.paperShortName(config.paperType, activeLang)} · ${if (showNegativePaper) strings.paperNegative else strings.paperPositive}"
                    ViewerDisplayMode.SIM_3D ->
                        "${strings.strip3dPrefix} · ${strings.azShort} ${config.azimuthDeg.roundToInt()}° · ${strings.tiltShort} ${config.tiltDeg.roundToInt()}°"
                    ViewerDisplayMode.PHOTO_OVERLAY -> {
                        val m = photoOverlay.metadata
                        if (m == null) strings.stripPhotoDefault
                        else "${m.cameraMakeModel ?: strings.modePhoto} · ${photoOverlay.activeFocal35mm.roundToInt()} ${strings.mmEqShort}"
                    }
                    ViewerDisplayMode.TECHNICAL_TRAILS ->
                        "${strings.stripPaperPrefix} ${metrics.optimalPaperWidthMm.roundToInt()}×${metrics.optimalPaperHeightMm.roundToInt()} mm"
                },
                style = MonoMetricSmall,
                color = Color(0xFFE7DFD0),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (mode == ViewerDisplayMode.PAPER_REAL) {
                    Surface(
                        color = Color(0xFF1A2336),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onToggleNegativePaper)
                            .testTag("toggle_negative_paper")
                    ) {
                        Text(
                            text = if (showNegativePaper) strings.paperViewPositive else strings.paperViewNegative,
                            style = MonoMetricSmall,
                            color = SolarAmber,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                val topFovLabel = if (mode == ViewerDisplayMode.PHOTO_OVERLAY && photoOverlay.metadata != null) {
                    val m = photoOverlay.metadata
                    val (fh, fv) = PhotoExifHelper.computeRectilinearFov(m.imageWidthPx, m.imageHeightPx, photoOverlay.activeFocal35mm)
                    "${fh.roundToInt()}°×${fv.roundToInt()}°"
                } else {
                    "${metrics.horizontalFovDeg.roundToInt()}°×${metrics.verticalFovDeg.roundToInt()}°"
                }
                Text(
                    text = topFovLabel,
                    style = MonoMetricSmall,
                    color = CelestialCyan
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Main Canvas Container with Expand / Zoom Button
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    when {
                        mode == ViewerDisplayMode.SIM_3D ->
                            Modifier.height(if (isCompactHeight) (if (sunRayEnabled) 250.dp else 210.dp) else (if (sunRayEnabled) 336.dp else 290.dp))
                        mode == ViewerDisplayMode.PHOTO_OVERLAY && photoOverlay.metadata == null ->
                            Modifier.height(if (isCompactHeight) 205.dp else 260.dp)
                        mode == ViewerDisplayMode.PHOTO_OVERLAY && isCompactHeight ->
                            Modifier.heightIn(max = 240.dp)
                        mode == ViewerDisplayMode.PHOTO_OVERLAY ->
                            Modifier.aspectRatio(photoAspect)
                        else ->
                            Modifier.aspectRatio(paperAspect)
                    }
                )
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF05070D))
                .border(1.dp, Color(0xFF28344D), RoundedCornerShape(12.dp))
                .then(
                    if (mode != ViewerDisplayMode.SIM_3D && mode != ViewerDisplayMode.PHOTO_OVERLAY) {
                        Modifier.clickable(onClick = onExpandClick)
                    } else {
                        Modifier
                    }
                )
                .testTag("visualization_canvas_box"),
            contentAlignment = Alignment.Center
        ) {
            val contentModifier = if (mode == ViewerDisplayMode.PHOTO_OVERLAY && photoOverlay.metadata != null && isCompactHeight) {
                val boxAspect = if (maxHeight > 0.dp) maxWidth / maxHeight else photoAspect
                if (boxAspect > photoAspect) {
                    Modifier.fillMaxHeight().aspectRatio(photoAspect)
                } else {
                    Modifier.fillMaxWidth().aspectRatio(photoAspect)
                }
            } else {
                Modifier.fillMaxSize()
            }
            when (mode) {
                ViewerDisplayMode.PAPER_REAL -> RealisticPaperCanvas(
                    config = config,
                    metrics = metrics,
                    window = window,
                    curves = curves,
                    horizonCurve = horizonCurve,
                    horizonProfile = horizonProfile,
                    isNegativeView = showNegativePaper,
                    modifier = contentModifier
                )
                ViewerDisplayMode.SIM_3D -> SolarDome3DCanvas(
                    config = config,
                    metrics = metrics,
                    domeArcs = domeArcs3D,
                    horizonProfile = horizonProfile,
                    sunRayEnabled = sunRayEnabled,
                    sunRayDayOfYear = sunRayDayOfYear,
                    sunRayHour = sunRayHour,
                    sunRaySample = sunRaySample,
                    onSunRayChange = onSunRayChange,
                    viewMode = viewMode3D,
                    autoRotate = autoRotate3D,
                    onToggleAutoRotate = onToggleAutoRotate3D,
                    onSelectViewMode = onSelectViewMode3D,
                    captureController = captureController3D,
                    modifier = Modifier.fillMaxSize()
                )
                ViewerDisplayMode.PHOTO_OVERLAY -> PhotoOverlayCanvas(
                    photoOverlay = photoOverlay,
                    photoCurves = photoCurves,
                    photoHorizonCurve = photoHorizonCurve,
                    photoPinholeOutline = photoPinholeOutline,
                    config = config,
                    metrics = metrics,
                    interactiveDragEnabled = true,
                    touchMode = photoTouchMode,
                    onTakePhotoClick = onTakePhotoClick,
                    onPickPhotoClick = onPickPhotoClick,
                    onDragOrientation = onDragPhotoOrientation,
                    onHorizonStrokeFinished = onHorizonStrokeFinished,
                    modifier = contentModifier
                )
                ViewerDisplayMode.TECHNICAL_TRAILS -> TechnicalTrailsCanvas(
                    config = config,
                    metrics = metrics,
                    curves = curves,
                    horizonCurve = horizonCurve,
                    modifier = contentModifier
                )
            }

            if (mode == ViewerDisplayMode.PHOTO_OVERLAY && photoOverlay.metadata != null) {
                Surface(
                    color = Color(0xCC0A0D14),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 8.dp, bottom = 28.dp)
                        .border(1.dp, Color(0xFF2D3B55), RoundedCornerShape(10.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val alignSelected = photoTouchMode != PhotoTouchMode.PAINT_HORIZON
                        Surface(
                            color = if (alignSelected) SolarAmber else Color.Transparent,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelectPhotoTouchMode(PhotoTouchMode.ALIGN_TRAILS) }
                                .testTag("photo_inline_mode_align")
                        ) {
                            Text(
                                text = strings.photoModeAlign,
                                style = MonoMetricSmall,
                                color = if (alignSelected) Color(0xFF0A0D14) else Color(0xFFE2E8F0),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        val horizonSelected = photoTouchMode == PhotoTouchMode.PAINT_HORIZON
                        Surface(
                            color = if (horizonSelected) SolarAmber else Color.Transparent,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelectPhotoTouchMode(PhotoTouchMode.PAINT_HORIZON) }
                                .testTag("photo_inline_mode_horizon")
                        ) {
                            Text(
                                text = strings.photoModeHorizon,
                                style = MonoMetricSmall,
                                color = if (horizonSelected) Color(0xFF0A0D14) else Color(0xFFE2E8F0),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Top-right action buttons: PNG Download + Expand / Zoom (48dp touch targets)
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!(mode == ViewerDisplayMode.PHOTO_OVERLAY && photoOverlay.metadata == null)) {
                    Surface(
                        color = Color(0xCC0A0D14),
                        shape = CircleShape,
                        modifier = Modifier
                            .size(48.dp)
                            .border(1.dp, Color(0xFF33415C), CircleShape)
                    ) {
                        IconButton(
                            onClick = onDownloadImage,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("btn_download_visualization")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = strings.cdDownloadImage,
                                tint = SolarAmber,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
                Surface(
                    color = Color(0xCC0A0D14),
                    shape = CircleShape,
                    modifier = Modifier
                        .size(48.dp)
                        .border(1.dp, Color(0xFF33415C), CircleShape)
                ) {
                    IconButton(
                        onClick = onExpandClick,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("btn_expand_visualization")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fullscreen,
                            contentDescription = strings.cdExpandViewer,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Bottom subtle orientation / atmosphere bar
            if (!(mode == ViewerDisplayMode.PHOTO_OVERLAY && photoOverlay.metadata == null)) {
                val activeAz = if (mode == ViewerDisplayMode.PHOTO_OVERLAY) photoOverlay.overlayAzimuthDeg else config.azimuthDeg
                val activeFovH = if (mode == ViewerDisplayMode.PHOTO_OVERLAY && photoOverlay.metadata != null) {
                    PhotoExifHelper.computeRectilinearFov(
                        photoOverlay.metadata.imageWidthPx,
                        photoOverlay.metadata.imageHeightPx,
                        photoOverlay.activeFocal35mm
                    ).first
                } else {
                    metrics.horizontalFovDeg
                }
                val centerDir = compassShortLabel(activeAz, strings)
                val leftDir = compassShortLabel((activeAz - activeFovH / 2.0 + 360.0) % 360.0, strings)
                val rightDir = compassShortLabel((activeAz + activeFovH / 2.0) % 360.0, strings)

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.50f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(leftDir, style = MonoMetricSmall, color = Color(0xFFB4C0D4))
                    Text(
                        "$centerDir ${activeAz.roundToInt()}° · ${if (atmosphere.cloudyWeather) "${strings.cloudsLabel} ${atmosphere.cloudCoverPercent}%" else strings.clearSkyLabel}",
                        style = MonoMetricSmall,
                        color = SolarAmber
                    )
                    Text(rightDir, style = MonoMetricSmall, color = Color(0xFFB4C0D4))
                }
            }
        }

        // Compact footer caption
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (mode) {
                ViewerDisplayMode.TECHNICAL_TRAILS -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        LegendDot(TrailSummerGold, strings.legendSummer)
                        LegendDot(TrailEquinoxCopper, strings.legendEquinox)
                        LegendDot(TrailWinterCyan, strings.legendWinter)
                    }
                }
                ViewerDisplayMode.SIM_3D -> {
                    Text(
                        text = strings.sim3dHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFAAB7CE),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                ViewerDisplayMode.PHOTO_OVERLAY -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LegendDot(TrailSummerGold, strings.legendSun)
                        LegendDot(CelestialCyan, strings.legendPinholeFrame)
                        LegendDot(Color(0xFFE2E8F0), strings.legendHorizon)
                    }
                }
                ViewerDisplayMode.PAPER_REAL -> {
                    Text(
                        text = "${DomainLocalizer.paperSurfaceFinish(config.paperType, activeLang)} · ISO ${config.paperType.isoEquivalent.roundToInt()} · ${strings.tapToExpand}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFAAB7CE),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (mode != ViewerDisplayMode.PAPER_REAL && mode != ViewerDisplayMode.SIM_3D && mode != ViewerDisplayMode.PHOTO_OVERLAY) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = strings.tapToExpand,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF8C9AB3)
                )
            }
        }
    }
}

@Composable
fun ExpandedVisualizationDialog(
    initialMode: ViewerDisplayMode,
    initialNegative: Boolean,
    initialViewMode3D: Camera3DViewMode,
    initialAutoRotate3D: Boolean,
    initialPhotoTouchMode: PhotoTouchMode = PhotoTouchMode.ALIGN_TRAILS,
    config: CameraConfig,
    metrics: OpticsMetrics,
    window: AstronomicalWindow,
    atmosphere: AtmosphereSettings,
    curves: List<SolarTrailCurve>,
    domeArcs3D: List<SolarDomeArc3D>,
    horizonCurve: List<Pair<Float, Float>>,
    horizonProfile: HorizonObstructionProfile,
    sunRayEnabled: Boolean,
    sunRayDayOfYear: Int,
    sunRayHour: Double,
    sunRaySample: SunRaySample3D?,
    onSunRayChange: (Boolean, Int, Double) -> Unit,
    photoOverlay: PhotoOverlayState,
    photoCurves: List<SolarTrailCurve>,
    photoHorizonCurve: List<Pair<Float, Float>>,
    photoPinholeOutline: List<List<Pair<Float, Float>>>,
    onTakePhotoClick: () -> Unit,
    onPickPhotoClick: () -> Unit,
    onDragPhotoOrientation: (Double, Double) -> Unit = { _, _ -> },
    onHorizonStrokeFinished: (List<Pair<Float, Float>>) -> Unit = {},
    onDownloadImage: (
        mode: ViewerDisplayMode,
        isNegativePaper: Boolean,
        viewMode3D: Camera3DViewMode,
        captureController3D: SolarDome3DCaptureController?,
        onFeedback: (String) -> Unit
    ) -> Unit = { _, _, _, _, _ -> },
    onDismiss: () -> Unit
) {
    val activeLang = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    val dialogCaptureController3D = rememberSolarDome3DCaptureController()
    var mode by remember { mutableStateOf(initialMode) }
    var isNegative by remember { mutableStateOf(initialNegative) }
    var viewMode3D by remember { mutableStateOf(initialViewMode3D) }
    var autoRotate3D by remember { mutableStateOf(initialAutoRotate3D) }
    var fullscreenPhotoMode by remember { mutableStateOf(initialPhotoTouchMode) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(feedbackMessage) {
        if (feedbackMessage != null) {
            delay(2600L)
            feedbackMessage = null
        }
    }

    val paperAspect = (metrics.optimalPaperWidthMm / metrics.optimalPaperHeightMm)
        .toFloat()
        .coerceIn(1.1f, 2.2f)
    val photoAspect = photoOverlay.metadata?.orientedAspectRatio ?: 1.33f

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val view = LocalView.current
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        DisposableEffect(dialogWindow) {
            if (dialogWindow != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val lp = dialogWindow.attributes
                    lp.layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    dialogWindow.attributes = lp
                }
                val controller = WindowCompat.getInsetsController(dialogWindow, view)
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.isAppearanceLightStatusBars = false
                controller.hide(WindowInsetsCompat.Type.systemBars())
            }
            onDispose {
                if (dialogWindow != null) {
                    val controller = WindowCompat.getInsetsController(dialogWindow, view)
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
            }
        }

        Surface(
            color = Color(0xFF030509),
            modifier = Modifier.fillMaxSize()
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isLandscapeCompact = maxWidth > maxHeight && maxHeight < 520.dp

                // 1. True edge-to-edge full-screen viewport layer
                if (mode == ViewerDisplayMode.SIM_3D) {
                    SolarDome3DCanvas(
                        config = config,
                        metrics = metrics,
                        domeArcs = domeArcs3D,
                        horizonProfile = horizonProfile,
                        sunRayEnabled = sunRayEnabled,
                        sunRayDayOfYear = sunRayDayOfYear,
                        sunRayHour = sunRayHour,
                        sunRaySample = sunRaySample,
                        onSunRayChange = onSunRayChange,
                        viewMode = viewMode3D,
                        autoRotate = autoRotate3D,
                        onToggleAutoRotate = { autoRotate3D = !autoRotate3D },
                        onSelectViewMode = { viewMode3D = it },
                        overlayTopPadding = if (isLandscapeCompact) 54.dp else 88.dp,
                        overlayBottomPadding = if (isLandscapeCompact) 28.dp else 36.dp,
                        captureController = dialogCaptureController3D,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val targetAspect = when (mode) {
                        ViewerDisplayMode.PHOTO_OVERLAY -> photoAspect
                        else -> paperAspect
                    }
                    val allowZoomGestures = mode != ViewerDisplayMode.PHOTO_OVERLAY ||
                        photoOverlay.metadata == null ||
                        fullscreenPhotoMode == PhotoTouchMode.ZOOM_PAN
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF030509))
                            .then(
                                if (allowZoomGestures) {
                                    Modifier.pointerInput(mode, fullscreenPhotoMode) {
                                        detectTransformGestures { _, pan, zoom, _ ->
                                            val newScale = (scale * zoom).coerceIn(1f, 5f)
                                            scale = newScale
                                            if (newScale <= 1.02f) {
                                                offset = Offset.Zero
                                            } else {
                                                val maxPanX = size.width * (newScale - 1f) / 2f
                                                val maxPanY = size.height * (newScale - 1f) / 2f
                                                offset = Offset(
                                                    x = (offset.x + pan.x).coerceIn(-maxPanX, maxPanX),
                                                    y = (offset.y + pan.y).coerceIn(-maxPanY, maxPanY)
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Modifier
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        val fitModifier = if (mode == ViewerDisplayMode.PHOTO_OVERLAY && photoOverlay.metadata == null) {
                            Modifier.fillMaxSize()
                        } else {
                            val containerAspect = if (maxHeight > 0.dp) maxWidth / maxHeight else targetAspect
                            if (containerAspect > targetAspect) {
                                Modifier.fillMaxHeight().aspectRatio(targetAspect)
                            } else {
                                Modifier.fillMaxWidth().aspectRatio(targetAspect)
                            }
                        }
                        Box(
                            modifier = fitModifier
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offset.x,
                                    translationY = offset.y
                                )
                        ) {
                            when (mode) {
                                ViewerDisplayMode.PAPER_REAL -> RealisticPaperCanvas(
                                    config = config,
                                    metrics = metrics,
                                    window = window,
                                    curves = curves,
                                    horizonCurve = horizonCurve,
                                    horizonProfile = horizonProfile,
                                    isNegativeView = isNegative,
                                    modifier = Modifier.fillMaxSize()
                                )
                                ViewerDisplayMode.PHOTO_OVERLAY -> PhotoOverlayCanvas(
                                    photoOverlay = photoOverlay,
                                    photoCurves = photoCurves,
                                    photoHorizonCurve = photoHorizonCurve,
                                    photoPinholeOutline = photoPinholeOutline,
                                    config = config,
                                    metrics = metrics,
                                    interactiveDragEnabled = true,
                                    touchMode = fullscreenPhotoMode,
                                    onTakePhotoClick = onTakePhotoClick,
                                    onPickPhotoClick = onPickPhotoClick,
                                    onDragOrientation = onDragPhotoOrientation,
                                    onHorizonStrokeFinished = onHorizonStrokeFinished,
                                    modifier = Modifier.fillMaxSize()
                                )
                                ViewerDisplayMode.TECHNICAL_TRAILS -> TechnicalTrailsCanvas(
                                    config = config,
                                    metrics = metrics,
                                    curves = curves,
                                    horizonCurve = horizonCurve,
                                    modifier = Modifier.fillMaxSize()
                                )
                                ViewerDisplayMode.SIM_3D -> Unit
                            }
                        }
                    }
                }

                // 2. Top floating translucent HUD bar (respecting display cutouts via safeDrawingPadding)
                Surface(
                    color = Color(0xB806090F),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .safeDrawingPadding()
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .fillMaxWidth()
                        .border(1.dp, Color(0xFF28344D), RoundedCornerShape(14.dp))
                ) {
                    if (isLandscapeCompact) {
                        // Single ultra-compact row on landscape phones so viewport gets maximum vertical area
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LazyRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                items(ViewerDisplayMode.entries) { m ->
                                    FilterChip(
                                        selected = mode == m,
                                        onClick = {
                                            mode = m
                                            scale = 1f
                                            offset = Offset.Zero
                                        },
                                        label = { Text(m.label(strings), maxLines = 1) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFF3A280A),
                                            selectedLabelColor = SolarAmber,
                                            labelColor = Color(0xFFD0D9E8)
                                        )
                                    )
                                }
                                if (mode == ViewerDisplayMode.PAPER_REAL) {
                                    item {
                                        FilterChip(
                                            selected = isNegative,
                                            onClick = { isNegative = !isNegative },
                                            label = {
                                                Text(
                                                    if (isNegative) strings.paperNegative else strings.paperPositive,
                                                    maxLines = 1
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = Color(0xFF0C2D42),
                                                selectedLabelColor = CelestialCyan,
                                                labelColor = Color(0xFFD0D9E8)
                                            )
                                        )
                                    }
                                }
                            }
                            Text(
                                text = if (mode == ViewerDisplayMode.SIM_3D) {
                                    "${metrics.horizontalFovDeg.roundToInt()}°×${metrics.verticalFovDeg.roundToInt()}°"
                                } else {
                                    "${strings.expandedZoomLabel} ${"%.1f".format(scale)}×"
                                },
                                style = MonoMetricSmall,
                                color = SolarAmber
                            )
                            if (!(mode == ViewerDisplayMode.PHOTO_OVERLAY && photoOverlay.metadata == null)) {
                                IconButton(
                                    onClick = {
                                        onDownloadImage(
                                            mode,
                                            isNegative,
                                            viewMode3D,
                                            dialogCaptureController3D
                                        ) { msg -> feedbackMessage = msg }
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("btn_download_expanded_viewer")
                                ) {
                                    Icon(
                                        Icons.Default.Download,
                                        contentDescription = strings.cdDownloadImage,
                                        tint = SolarAmber
                                    )
                                }
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("btn_close_expanded_viewer")
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = strings.cdCloseExpandedViewer,
                                    tint = Color.White
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (mode == ViewerDisplayMode.PAPER_REAL) {
                                            "${DomainLocalizer.paperDisplayName(config.paperType, activeLang)} (${if (isNegative) strings.paperNegativeDirect else strings.paperPositiveScanned})"
                                        } else {
                                            "${config.name} · ${mode.label(strings)}"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color(0xFFF5EFE6),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (mode == ViewerDisplayMode.SIM_3D) {
                                            strings.expanded3dSubtitle
                                        } else {
                                            "${strings.expandedZoomLabel} ${"%.1f".format(scale)}×${strings.expandedZoomHint}"
                                        },
                                        style = MonoMetricSmall,
                                        color = SolarAmber,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (!(mode == ViewerDisplayMode.PHOTO_OVERLAY && photoOverlay.metadata == null)) {
                                    IconButton(
                                        onClick = {
                                            onDownloadImage(
                                                mode,
                                                isNegative,
                                                viewMode3D,
                                                dialogCaptureController3D
                                            ) { msg -> feedbackMessage = msg }
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("btn_download_expanded_viewer")
                                    ) {
                                        Icon(
                                            Icons.Default.Download,
                                            contentDescription = strings.cdDownloadImage,
                                            tint = SolarAmber
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("btn_close_expanded_viewer")
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = strings.cdCloseExpandedViewer,
                                        tint = Color.White
                                    )
                                }
                            }
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                items(ViewerDisplayMode.entries) { m ->
                                    FilterChip(
                                        selected = mode == m,
                                        onClick = {
                                            mode = m
                                            scale = 1f
                                            offset = Offset.Zero
                                        },
                                        label = { Text(m.label(strings)) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFF3A280A),
                                            selectedLabelColor = SolarAmber,
                                            labelColor = Color(0xFFB4C0D4)
                                        )
                                    )
                                }
                                if (mode == ViewerDisplayMode.PAPER_REAL) {
                                    item {
                                        FilterChip(
                                            selected = isNegative,
                                            onClick = { isNegative = !isNegative },
                                            label = { Text(if (isNegative) strings.paperNegative else strings.paperPositive) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = Color(0xFF0C2D42),
                                                selectedLabelColor = CelestialCyan,
                                                labelColor = Color(0xFFB4C0D4)
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Bottom floating HUD bar (zoom controls or 3D legend)
                Surface(
                    color = Color(0xB806090F),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .safeDrawingPadding()
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .fillMaxWidth()
                        .border(1.dp, Color(0xFF28344D), RoundedCornerShape(14.dp))
                ) {
                    if (mode == ViewerDisplayMode.SIM_3D) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                LegendDot(CelestialCyan, strings.legendPaperDome)
                                LegendDot(SolarAmber, strings.legendFovAngle)
                                LegendDot(TrailSummerGold, strings.legendSolarTrails)
                            }
                            Text(
                                text = "FOV ${metrics.horizontalFovDeg.roundToInt()}°×${metrics.verticalFovDeg.roundToInt()}°",
                                style = MonoMetricSmall,
                                color = CelestialCyan
                            )
                        }
                    } else if (mode == ViewerDisplayMode.PHOTO_OVERLAY && photoOverlay.metadata != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LazyRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                item {
                                    FilterChip(
                                        selected = fullscreenPhotoMode == PhotoTouchMode.ALIGN_TRAILS,
                                        onClick = { fullscreenPhotoMode = PhotoTouchMode.ALIGN_TRAILS },
                                        label = { Text(strings.photoModeAlign) },
                                        modifier = Modifier.testTag("expanded_photo_mode_align")
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = fullscreenPhotoMode == PhotoTouchMode.PAINT_HORIZON,
                                        onClick = { fullscreenPhotoMode = PhotoTouchMode.PAINT_HORIZON },
                                        label = { Text(strings.photoModeHorizon) },
                                        modifier = Modifier.testTag("expanded_photo_mode_horizon")
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = fullscreenPhotoMode == PhotoTouchMode.ZOOM_PAN,
                                        onClick = { fullscreenPhotoMode = PhotoTouchMode.ZOOM_PAN },
                                        label = { Text(strings.photoModeZoom) },
                                        modifier = Modifier.testTag("expanded_photo_mode_zoom")
                                    )
                                }
                            }
                            if (scale > 1.05f || offset != Offset.Zero) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFF141B2B),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            scale = 1f
                                            offset = Offset.Zero
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, tint = CelestialCyan, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(strings.resetBtn, style = MonoMetricSmall, color = CelestialCyan)
                                    }
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(1f to "1×", 2f to "2×", 3.5f to "3.5×").forEach { (z, lbl) ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (kotlin.math.abs(scale - z) < 0.25f) Color(0xFF3A280A) else Color(0xFF141B2B),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                scale = z
                                                if (z == 1f) offset = Offset.Zero
                                            }
                                    ) {
                                        Text(
                                            text = lbl,
                                            style = MonoMetricSmall,
                                            color = if (kotlin.math.abs(scale - z) < 0.25f) SolarAmber else Color(0xFFD0D9E8),
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF141B2B),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        scale = 1f
                                        offset = Offset.Zero
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, tint = CelestialCyan, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.resetBtn, style = MonoMetricSmall, color = CelestialCyan)
                                }
                            }
                        }
                    }
                }

                // 4. Floating download status toast pill inside dialog
                AnimatedVisibility(
                    visible = feedbackMessage != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .safeDrawingPadding()
                        .padding(bottom = 72.dp, start = 20.dp, end = 20.dp)
                ) {
                    feedbackMessage?.let { msg ->
                        Surface(
                            color = Color(0xEE0F172A),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.border(1.dp, SolarAmber.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFF8FAFC),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Physically informed realistic recreation of how the solargraphy / pinhole exposure
 * burns onto the selected photographic paper emulsion (e.g. Fomaspeed Pan N 312 RC Matte,
 * Ilford Multigrade V RC, Adox MCC, or B&W Film ISO 100).
 */
@Composable
fun RealisticPaperCanvas(
    config: CameraConfig,
    metrics: OpticsMetrics,
    window: AstronomicalWindow,
    curves: List<SolarTrailCurve>,
    horizonCurve: List<Pair<Float, Float>>,
    horizonProfile: HorizonObstructionProfile,
    isNegativeView: Boolean,
    modifier: Modifier = Modifier
) {
    val profile = config.paperType.visualProfile
    // Deterministic micro-grain specks scaled by paper surface texture (e.g. matte N 312 vs glossy)
    val grainSeeds = remember(config.paperType) {
        val count = (220 + (profile.grainStrength * 340)).toInt()
        List(count) { i ->
            val fx = fractFloat(sin(i * 12.9898f + 1.23f) * 43758.545f)
            val fy = fractFloat(sin(i * 78.233f + 4.56f) * 24634.635f)
            val alpha = fractFloat(sin(i * 45.164f + 7.89f) * 19582.123f)
            Triple(fx, fy, alpha)
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        clipRect {
            // 1. Paper physical exposure density factor based on duration, f-stop, and ISO
            val durationLog = (ln(window.durationDays.toDouble().coerceAtLeast(1.0) + 1.0) / ln(185.0))
                .toFloat().coerceIn(0.25f, 1.25f)
            val isoOverexposure = (config.paperType.isoEquivalent / 6.0).toFloat().coerceIn(0.7f, 4.5f)
            val fStopAttenuation = (180.0 / metrics.fStop.coerceAtLeast(40.0)).toFloat().coerceIn(0.45f, 1.8f)
            val burnIntensity = (durationLog * fStopAttenuation * profile.contrastBoost).coerceIn(0.35f, 1.55f)

            // 2. Sky emulsion background (inverted positive scan OR direct unfixed paper negative)
            if (!isNegativeView) {
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to profile.skyZenithColor,
                        0.58f to profile.skyMidColor,
                        0.92f to profile.skyHorizonColor,
                        1f to profile.groundTintColor
                    )
                )
            } else {
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to profile.negativeSkyTint,
                        0.65f to lerp(profile.negativeSkyTint, profile.negativePaperBase, 0.45f),
                        1f to profile.negativePaperBase
                    )
                )
            }

            // 3. Soft horizon & obstacle/landscape silhouette (buildings, mountains or distant hills)
            if (horizonCurve.size >= 2) {
                val groundPath = Path()
                val hasObstructions = horizonProfile.hasObstructions
                horizonCurve.forEachIndexed { idx, (u, v) ->
                    val px = u * w
                    val hillUndulation = if (hasObstructions) 0f else {
                        (sin(u * 13.0) * 0.012 + cos(u * 29.0) * 0.006).toFloat() * h
                    }
                    val py = v * h + hillUndulation
                    if (idx == 0) groundPath.moveTo(px, py) else groundPath.lineTo(px, py)
                }
                groundPath.lineTo(w * 1.15f, h * 1.2f)
                groundPath.lineTo(-w * 0.15f, h * 1.2f)
                groundPath.close()

                val groundColor = if (!isNegativeView) {
                    profile.groundTintColor.copy(alpha = if (hasObstructions) 0.96f else 0.90f)
                } else {
                    profile.negativePaperBase.copy(alpha = 0.88f)
                }
                drawPath(groundPath, color = groundColor)

                val midHorizonY = (horizonCurve[horizonCurve.size / 2].second * h).coerceIn(0f, h)
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            (if (!isNegativeView) profile.skyHorizonColor else profile.negativeSkyTint).copy(alpha = 0.28f),
                            Color.Transparent
                        ),
                        startY = (midHorizonY - h * 0.14f).coerceAtLeast(0f),
                        endY = (midHorizonY + h * 0.10f).coerceAtMost(h)
                    )
                )
            }

            // 4. Physical sun disc + combined geometric & Rayleigh diffraction blur spot width
            val blurScale = (metrics.blurCircleMm / metrics.rayleighPinholeMm.coerceAtLeast(0.1)).toFloat().coerceIn(0.85f, 3.0f)
            val coreWidthPx = (w * 0.0040f * blurScale).coerceIn(1.5f, 11f)
            val haloWidthPx = coreWidthPx * 2.9f * profile.halationSpread * (if (isoOverexposure > 2f) 1.7f else 1f)

            val halfTanH = tan(Math.toRadians(metrics.horizontalFovDeg / 2.0).coerceIn(0.1, 1.45)).toFloat()
            val halfTanV = tan(Math.toRadians(metrics.verticalFovDeg / 2.0).coerceIn(0.1, 1.45)).toFloat()

            // 5. Render each daily sun trail segment weighted by cloud transmission & cos^4(theta) / cos^2(theta) falloff
            for (curve in curves) {
                val pts = curve.points
                if (pts.size < 2) continue

                for (i in 0 until pts.size - 1) {
                    val p0 = pts[i]
                    val p1 = pts[i + 1]
                    val trans = (p0.transmission + p1.transmission) * 0.5f
                    if (trans <= 0.05f) continue

                    val midU = (p0.u + p1.u) * 0.5f
                    val midV = (p0.v + p1.v) * 0.5f
                    val dy = ((midV - 0.5f) * 2f) * halfTanV
                    val cosFalloff = if (config.geometry == ContainerGeometry.FLAT_BOX) {
                        val dx = ((midU - 0.5f) * 2f) * halfTanH
                        val cosTh = 1f / sqrt(1f + dx * dx + dy * dy)
                        cosTh.pow(4f).coerceIn(0.18f, 1.0f)
                    } else {
                        val cosTh = 1f / sqrt(1f + dy * dy)
                        cosTh.pow(2f).coerceIn(0.35f, 1.0f)
                    }

                    val start = Offset(p0.u * w, p0.v * h)
                    val end = Offset(p1.u * w, p1.v * h)
                    val segBurn = burnIntensity * cosFalloff

                    if (!isNegativeView) {
                        val haloColor = lerp(profile.trailFadedColor, profile.trailGlowColor, trans)
                        val coreColor = lerp(profile.trailGlowColor, profile.trailCoreColor, trans)

                        drawLine(
                            color = haloColor.copy(alpha = (0.20f * trans * segBurn).coerceIn(0.03f, 0.55f)),
                            start = start,
                            end = end,
                            strokeWidth = haloWidthPx,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = coreColor.copy(alpha = (0.80f * trans * segBurn).coerceIn(0.10f, 0.96f)),
                            start = start,
                            end = end,
                            strokeWidth = coreWidthPx,
                            cap = StrokeCap.Round
                        )
                    } else {
                        drawLine(
                            color = profile.negativeBurnColor.copy(alpha = (0.22f * trans * segBurn).coerceIn(0.04f, 0.55f)),
                            start = start,
                            end = end,
                            strokeWidth = haloWidthPx * 0.85f,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = profile.negativeBurnColor.copy(alpha = (0.84f * trans * segBurn).coerceIn(0.12f, 0.95f)),
                            start = start,
                            end = end,
                            strokeWidth = coreWidthPx,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            // 6. Natural pinhole optical vignetting driven by real cos^4(theta) edge illumination ratio
            val edgeDarkening = (1.0f - (metrics.edgeIlluminationPercent / 100.0).toFloat()).coerceIn(0.05f, 0.55f)
            val vigAlpha = (profile.vignetteStrength * 0.65f + edgeDarkening * 0.72f).coerceIn(0.18f, 0.78f)
            drawRect(
                brush = Brush.radialGradient(
                    0.42f to Color.Transparent,
                    1.0f to (if (!isNegativeView) Color.Black else Color(0xFF4A3F38)).copy(alpha = vigAlpha),
                    center = Offset(w * 0.5f, h * 0.5f),
                    radius = maxOf(w, h) * 0.74f
                )
            )

            // 7. Physical paper surface micro-grain / matte RC texture (especially visible on Fomaspeed Pan N 312)
            val grainDotColor = if (!isNegativeView) Color.White else Color(0xFF3E352E)
            val grainMaxAlpha = 0.085f * profile.grainStrength
            val dotRadius = if (profile.grainStrength > 0.5f) 1.35f else 0.95f
            for ((gx, gy, ga) in grainSeeds) {
                drawCircle(
                    color = grainDotColor.copy(alpha = ga * grainMaxAlpha),
                    radius = dotRadius,
                    center = Offset(gx * w, gy * h)
                )
            }

            // 8. Subtle darkroom paper margin / tape mask border
            drawRect(
                color = (if (!isNegativeView) Color(0xFF06080D) else Color(0xFFF6F2EA)).copy(alpha = 0.55f),
                style = Stroke(width = 6f)
            )
        }
    }
}

@Composable
fun TechnicalTrailsCanvas(
    config: CameraConfig,
    metrics: OpticsMetrics,
    curves: List<SolarTrailCurve>,
    horizonCurve: List<Pair<Float, Float>>,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        clipRect {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(PaperEmulsionTop, PaperEmulsionMid, PaperEmulsionHorizon)
                )
            )

            // Reticle grid
            val gridColor = Color.White.copy(alpha = 0.08f)
            for (i in 1..5) {
                val gx = w * (i / 6f)
                drawLine(gridColor, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
            }
            for (j in 1..3) {
                val gy = h * (j / 4f)
                drawLine(gridColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
            }

            val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            drawLine(
                color = Color.White.copy(alpha = 0.16f),
                start = Offset(w / 2f, 0f),
                end = Offset(w / 2f, h),
                strokeWidth = 1f,
                pathEffect = dash
            )

            // Horizon line & ground silhouette
            if (horizonCurve.size >= 2) {
                val hPath = Path()
                horizonCurve.forEachIndexed { idx, (u, v) ->
                    val px = u * w
                    val py = v * h
                    if (idx == 0) hPath.moveTo(px, py) else hPath.lineTo(px, py)
                }
                val groundPath = Path().apply {
                    addPath(hPath)
                    lineTo(w * 1.15f, h * 1.2f)
                    lineTo(-w * 0.15f, h * 1.2f)
                    close()
                }
                drawPath(groundPath, color = PaperGroundSilhouette.copy(alpha = 0.85f))
                drawPath(
                    path = hPath,
                    color = Color(0xFF94A3B8).copy(alpha = 0.48f),
                    style = Stroke(width = 1.6f, pathEffect = dash)
                )
            }

            // Segmented sun trails weighted by cloud cover transmission
            for (curve in curves) {
                val baseColor = if (curve.seasonProgress < 0.5f) {
                    lerp(TrailWinterCyan, TrailEquinoxCopper, curve.seasonProgress * 2f)
                } else {
                    lerp(TrailEquinoxCopper, TrailSummerGold, (curve.seasonProgress - 0.5f) * 2f)
                }

                val glowWidth = if (curve.isHighlightEvent) 7.5f else 4.2f
                val coreWidth = if (curve.isHighlightEvent) 2.6f else 1.5f
                val glowMaxAlpha = if (curve.isHighlightEvent) 0.34f else 0.15f
                val coreMaxAlpha = if (curve.isHighlightEvent) 0.96f else 0.62f

                val pts = curve.points
                for (i in 0 until pts.size - 1) {
                    val p0 = pts[i]
                    val p1 = pts[i + 1]
                    val trans = (p0.transmission + p1.transmission) * 0.5f
                    if (trans <= 0.05f) continue

                    val start = Offset(p0.u * w, p0.v * h)
                    val end = Offset(p1.u * w, p1.v * h)

                    drawLine(
                        color = baseColor.copy(alpha = glowMaxAlpha * trans),
                        start = start,
                        end = end,
                        strokeWidth = glowWidth,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = baseColor.copy(alpha = coreMaxAlpha * trans),
                        start = start,
                        end = end,
                        strokeWidth = coreWidth,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

@Composable
fun OpticalDiagramCanvas(
    config: CameraConfig,
    metrics: OpticsMetrics,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.background(Color(0xFF0C1220))) {
        drawOpticsSchematic(config, metrics)
    }
}

private fun DrawScope.drawOpticsSchematic(config: CameraConfig, metrics: OpticsMetrics) {
    val w = size.width
    val h = size.height
    val cx = w * 0.52f
    val cy = h * 0.50f
    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)

    if (config.geometry == ContainerGeometry.CYLINDER) {
        val radius = minOf(w, h) * 0.34f
        val pinholePos = Offset(cx - radius, cy)
        val halfFovRad = Math.toRadians(metrics.horizontalFovDeg / 2.0)
        val rayLenOut = radius * 0.85f
        val topIn = Offset(
            pinholePos.x - (rayLenOut * cos(halfFovRad)).toFloat(),
            pinholePos.y - (rayLenOut * sin(halfFovRad)).toFloat()
        )
        val botIn = Offset(
            pinholePos.x - (rayLenOut * cos(halfFovRad)).toFloat(),
            pinholePos.y + (rayLenOut * sin(halfFovRad)).toFloat()
        )

        val sweepDeg = config.paperArcDegrees.toFloat().coerceIn(120f, 320f)
        val topHitAngle = Math.toRadians(sweepDeg / 2.0)
        val botHitAngle = Math.toRadians(-sweepDeg / 2.0)
        val topHit = Offset(cx + (radius * cos(topHitAngle)).toFloat(), cy + (radius * sin(topHitAngle)).toFloat())
        val botHit = Offset(cx + (radius * cos(botHitAngle)).toFloat(), cy + (radius * sin(botHitAngle)).toFloat())

        val conePath = Path().apply {
            moveTo(pinholePos.x, pinholePos.y)
            lineTo(topHit.x, topHit.y)
            lineTo(cx + radius, cy)
            lineTo(botHit.x, botHit.y)
            close()
        }
        drawPath(conePath, color = SolarAmber.copy(alpha = 0.14f))
        drawCircle(color = Color(0xFF475569), radius = radius, center = Offset(cx, cy), style = Stroke(width = 3.5f))
        drawArc(
            color = CelestialCyan,
            startAngle = -sweepDeg / 2f,
            sweepAngle = sweepDeg,
            useCenter = false,
            topLeft = Offset(cx - radius + 5f, cy - radius + 5f),
            size = Size((radius - 5f) * 2f, (radius - 5f) * 2f),
            style = Stroke(width = 6f, cap = StrokeCap.Round)
        )
        drawLine(SolarAmber.copy(alpha = 0.8f), topIn, topHit, strokeWidth = 2f)
        drawLine(SolarAmber.copy(alpha = 0.8f), botIn, botHit, strokeWidth = 2f)
        drawLine(Color.White.copy(alpha = 0.55f), pinholePos, Offset(cx + radius, cy), strokeWidth = 1.6f, pathEffect = dash)
        drawCircle(color = Color(0xFF0C1220), radius = 7f, center = pinholePos)
        drawCircle(color = SolarAmber, radius = 4.5f, center = pinholePos)
    } else {
        val maxBoxW = w * 0.48f
        val maxBoxH = h * 0.68f
        val aspectDepthToWidth = (metrics.focalLengthMm / config.widthMm.coerceAtLeast(10.0))
            .toFloat().coerceIn(0.35f, 1.8f)

        val boxH = maxBoxH
        val boxW = (boxH * aspectDepthToWidth).coerceIn(w * 0.2f, maxBoxW)
        val left = cx - boxW * 0.45f
        val top = cy - boxH / 2f
        val pinholePos = Offset(left, cy)
        val paperTop = Offset(left + boxW, top + 6f)
        val paperBot = Offset(left + boxW, top + boxH - 6f)

        val cone = Path().apply {
            moveTo(pinholePos.x, pinholePos.y)
            lineTo(paperTop.x, paperTop.y)
            lineTo(paperBot.x, paperBot.y)
            close()
        }
        drawPath(cone, color = SolarAmber.copy(alpha = 0.14f))

        val extX = left - w * 0.16f
        val slope = (paperBot.y - pinholePos.y) / boxW
        drawLine(SolarAmber.copy(alpha = 0.8f), Offset(extX, pinholePos.y - slope * (w * 0.16f)), paperBot, strokeWidth = 2f)
        drawLine(SolarAmber.copy(alpha = 0.8f), Offset(extX, pinholePos.y + slope * (w * 0.16f)), paperTop, strokeWidth = 2f)
        drawRect(color = Color(0xFF475569), topLeft = Offset(left, top), size = Size(boxW, boxH), style = Stroke(width = 3.5f))

        val optRatio = (metrics.optimalFocalLengthMm / metrics.focalLengthMm).toFloat().coerceIn(0.3f, 1.5f)
        val optX = (left + boxW * optRatio).coerceIn(left + 12f, w - 16f)
        drawLine(Color(0xFF34D399).copy(alpha = 0.7f), Offset(optX, top - 8f), Offset(optX, top + boxH + 8f), strokeWidth = 1.8f, pathEffect = dash)
        drawLine(CelestialCyan, paperTop, paperBot, strokeWidth = 6.5f, cap = StrokeCap.Round)
        drawLine(Color.White.copy(alpha = 0.5f), pinholePos, Offset(left + boxW, cy), strokeWidth = 1.5f, pathEffect = dash)
        drawCircle(color = Color(0xFF0C1220), radius = 7f, center = pinholePos)
        drawCircle(color = SolarAmber, radius = 4.5f, center = pinholePos)
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
        Spacer(modifier = Modifier.width(5.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = Color(0xFFB8C4D8))
    }
}

private fun fractFloat(v: Float): Float = v - kotlin.math.floor(v)

fun compassShortLabel(azimuthDeg: Double, strings: AppStrings? = null): String {
    if (strings != null) {
        return DomainLocalizer.compassShortLabel(azimuthDeg, strings)
    }
    val norm = ((azimuthDeg % 360.0) + 360.0) % 360.0
    return when {
        norm < 22.5 || norm >= 337.5 -> "N"
        norm < 67.5 -> "NE"
        norm < 112.5 -> "E"
        norm < 157.5 -> "SE"
        norm < 202.5 -> "S"
        norm < 247.5 -> "SO"
        norm < 292.5 -> "O"
        else -> "NO"
    }
}
