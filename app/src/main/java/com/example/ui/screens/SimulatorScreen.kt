package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.AtmosphereSettings
import com.example.domain.HorizonObstructionProfile
import com.example.domain.PhotoOverlayState
import com.example.domain.WindowClimateSummary
import com.example.i18n.DomainLocalizer
import com.example.i18n.LocalAppLanguage
import com.example.i18n.LocalAppStrings
import com.example.i18n.ViewModelMessages
import com.example.service.ImageExportHelper
import com.example.service.OrientationSensorHelper
import com.example.service.PhotoExifHelper
import com.example.ui.components.Camera3DViewMode
import com.example.ui.components.ExpandedVisualizationDialog
import com.example.ui.components.PhotoTouchMode
import com.example.ui.components.RegisterFieldDeploymentDialog
import com.example.ui.components.SolarDome3DCaptureController
import com.example.ui.components.SolarVisualizationCard
import com.example.ui.components.ViewerDisplayMode
import com.example.ui.components.compassShortLabel
import com.example.ui.components.rememberSolarDome3DCaptureController
import com.example.ui.theme.CelestialCyan
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.MonoMetricSmall
import com.example.ui.theme.SolarAmber
import com.example.viewmodel.EstenopoUiState
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun SimulatorScreen(
    state: EstenopoUiState,
    onAzimuthChange: (Double) -> Unit,
    onTiltChange: (Double) -> Unit,
    onAutoOrient: () -> Unit,
    onOpenExposuresTab: () -> Unit,
    onUpdateAtmosphere: ((AtmosphereSettings) -> AtmosphereSettings) -> Unit,
    onSetManualCloudCover: (Int) -> Unit,
    onEstimateHistoricalClimate: () -> Unit,
    onUpdateHorizonProfile: (HorizonObstructionProfile) -> Unit,
    onCalibrateHorizonFromPhoto: (List<Pair<Float, Float>>) -> Unit,
    onSunRayChange: (Boolean, Int, Double) -> Unit,
    onCreateTempPhotoUri: () -> Uri,
    onPhotoSelected: (Uri) -> Unit,
    onUpdatePhotoOverlay: ((PhotoOverlayState) -> PhotoOverlayState) -> Unit,
    onApplyExifGps: () -> Unit,
    onSyncSimulatorToPhotoOrientation: () -> Unit,
    onClearPhotoOverlay: () -> Unit,
    onRegisterDeployment: (spotName: String, durationDays: Int, scheduleReminder: Boolean, notes: String, spotPhotoUri: String) -> Unit,
    onOpenPdfExport: () -> Unit,
    onToggleNegativePaper: () -> Unit,
    onSelectViewMode3D: (Camera3DViewMode) -> Unit,
    onRenderVisualizationBitmap: suspend (ViewerDisplayMode, Boolean, Camera3DViewMode, Bitmap?) -> Bitmap?,
    onSaveBitmapToGallery: suspend (Bitmap, ViewerDisplayMode) -> String,
    onSaveBitmapToUri: (Uri, Bitmap, (String) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activeLang = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    val coroutineScope = rememberCoroutineScope()
    val hasSensors = remember(context) { OrientationSensorHelper.hasOrientationSensors(context) }

    var displayMode by rememberSaveable { mutableStateOf(ViewerDisplayMode.SIM_3D) }
    var photoTouchMode by rememberSaveable { mutableStateOf(PhotoTouchMode.ALIGN_TRAILS) }
    var showExpandedViewer by rememberSaveable { mutableStateOf(false) }
    var autoRotate3D by rememberSaveable { mutableStateOf(false) }
    var liveCompassActive by rememberSaveable { mutableStateOf(false) }
    var showHorizonEditor by rememberSaveable { mutableStateOf(false) }
    var showRegisterDialog by remember { mutableStateOf(false) }
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }

    val inlineCaptureController3D = rememberSolarDome3DCaptureController()
    var pendingExportBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingExportFeedback by remember { mutableStateOf<(String) -> Unit>({}) }
    var isExportingImage by remember { mutableStateOf(false) }

    val createImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        val bmp = pendingExportBitmap
        val feedbackCb = pendingExportFeedback
        pendingExportBitmap = null
        pendingExportFeedback = {}
        if (uri != null && bmp != null) {
            onSaveBitmapToUri(uri, bmp, feedbackCb)
        } else if (bmp != null && !bmp.isRecycled) {
            bmp.recycle()
        }
    }

    val handleDownloadImage: (
        ViewerDisplayMode,
        Boolean,
        Camera3DViewMode,
        SolarDome3DCaptureController?,
        (String) -> Unit
    ) -> Unit = { targetMode, isNegative, targetViewMode3D, controller3D, onFeedback ->
        if (!isExportingImage) {
            isExportingImage = true
            val finalizeBitmap: (Bitmap?) -> Unit = { capturedGlBitmap ->
                coroutineScope.launch {
                    try {
                        val bmp = onRenderVisualizationBitmap(
                            targetMode,
                            isNegative,
                            targetViewMode3D,
                            capturedGlBitmap
                        )
                        if (bmp == null) {
                            onFeedback(ViewModelMessages.photoRequiredForDownload(activeLang))
                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            val msg = onSaveBitmapToGallery(bmp, targetMode)
                            onFeedback(msg)
                        } else {
                            if (pendingExportBitmap?.isRecycled == false) {
                                pendingExportBitmap?.recycle()
                            }
                            pendingExportBitmap = bmp
                            pendingExportFeedback = onFeedback
                            createImageLauncher.launch(
                                ImageExportHelper.buildSuggestedFilename(targetMode, state.cameraConfig.name)
                            )
                        }
                    } finally {
                        isExportingImage = false
                    }
                }
            }
            if (targetMode == ViewerDisplayMode.SIM_3D && controller3D != null) {
                controller3D.captureSnapshot { glBmp ->
                    finalizeBitmap(glBmp)
                }
            } else {
                finalizeBitmap(null)
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            pendingCaptureUri?.let { uri ->
                onPhotoSelected(uri)
                displayMode = ViewerDisplayMode.PHOTO_OVERLAY
            }
        }
    }

    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPhotoSelected(uri)
            displayMode = ViewerDisplayMode.PHOTO_OVERLAY
        }
    }

    val triggerTakePhoto = {
        val captureUri = onCreateTempPhotoUri()
        pendingCaptureUri = captureUri
        takePictureLauncher.launch(captureUri)
    }

    val triggerPickPhoto = {
        pickPhotoLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val latestAzimuthChange by rememberUpdatedState(onAzimuthChange)
    val latestTiltChange by rememberUpdatedState(onTiltChange)

    LaunchedEffect(liveCompassActive, hasSensors) {
        if (liveCompassActive && hasSensors) {
            OrientationSensorHelper.observeOrientation(context).collect { reading ->
                latestAzimuthChange(reading.azimuthDeg)
                latestTiltChange(reading.tiltDeg)
            }
        }
    }

    @Composable
    fun ModeSelectorRow() {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            ViewerDisplayMode.entries.forEachIndexed { idx, mode ->
                SegmentedButton(
                    selected = displayMode == mode,
                    onClick = { displayMode = mode },
                    shape = SegmentedButtonDefaults.itemShape(idx, ViewerDisplayMode.entries.size),
                    modifier = Modifier.testTag("sim_mode_${mode.name}")
                ) {
                    Text(
                        text = mode.label(strings),
                        maxLines = 1,
                        softWrap = false,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }

    @Composable
    fun HeroVisualization(isCompactHeight: Boolean) {
        SolarVisualizationCard(
            mode = displayMode,
            showNegativePaper = state.paperNegativeView,
            onToggleNegativePaper = onToggleNegativePaper,
            onExpandClick = { showExpandedViewer = true },
            config = state.cameraConfig,
            metrics = state.metrics,
            window = state.window,
            atmosphere = state.atmosphere,
            curves = state.curves,
            domeArcs3D = state.domeArcs3D,
            horizonCurve = state.horizonCurve,
            horizonProfile = state.horizonProfile,
            sunRayEnabled = state.sunRayEnabled,
            sunRayDayOfYear = state.sunRayDayOfYear,
            sunRayHour = state.sunRayHour,
            sunRaySample = state.sunRaySample,
            onSunRayChange = onSunRayChange,
            photoOverlay = state.photoOverlay,
            photoCurves = state.photoCurves,
            photoHorizonCurve = state.photoHorizonCurve,
            photoPinholeOutline = state.photoPinholeOutline,
            photoTouchMode = photoTouchMode,
            onSelectPhotoTouchMode = { photoTouchMode = it },
            onTakePhotoClick = triggerTakePhoto,
            onPickPhotoClick = triggerPickPhoto,
            onDragPhotoOrientation = { dAz, dTilt ->
                onUpdatePhotoOverlay { ov ->
                    ov.copy(
                        overlayAzimuthDeg = ((ov.overlayAzimuthDeg + dAz) % 360.0 + 360.0) % 360.0,
                        overlayTiltDeg = (ov.overlayTiltDeg + dTilt).coerceIn(-30.0, 75.0)
                    )
                }
            },
            onHorizonStrokeFinished = onCalibrateHorizonFromPhoto,
            viewMode3D = state.viewMode3D,
            autoRotate3D = autoRotate3D,
            onSelectViewMode3D = onSelectViewMode3D,
            onToggleAutoRotate3D = { autoRotate3D = !autoRotate3D },
            onDownloadImage = {
                handleDownloadImage(
                    displayMode,
                    state.paperNegativeView,
                    state.viewMode3D,
                    inlineCaptureController3D
                ) { /* snackbar handled by ViewModel */ }
            },
            captureController3D = inlineCaptureController3D,
            isCompactHeight = isCompactHeight
        )
    }

    @Composable
    fun OpticalSummaryStrip() {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CompactReadout(strings.readoutAperture, "f/${state.metrics.fStop.roundToInt()}", Modifier.weight(1f))
                CompactReadout(strings.readoutPinhole, "${"%.2f".format(state.cameraConfig.pinholeDiameterMm)} mm", Modifier.weight(1f))
                CompactReadout(
                    strings.readoutPaper,
                    "${state.metrics.optimalPaperWidthMm.roundToInt()}×${state.metrics.optimalPaperHeightMm.roundToInt()}",
                    Modifier.weight(1.15f)
                )
                CompactReadout(strings.readoutFocal, "${state.metrics.focalLengthMm.roundToInt()} mm", Modifier.weight(0.95f))
            }
        }
    }

    @Composable
    fun SecondaryControlsColumn() {
        // EXIF Photo Overlay Inspection & Calibration Card
        if (displayMode == ViewerDisplayMode.PHOTO_OVERLAY && state.photoOverlay.metadata != null) {
            PhotoExifOverlayCard(
                photoOverlay = state.photoOverlay,
                onUpdatePhotoOverlay = onUpdatePhotoOverlay,
                onApplyExifGps = onApplyExifGps,
                onSyncSimulator = onSyncSimulatorToPhotoOrientation,
                onTakePhoto = triggerTakePhoto,
                onPickPhoto = triggerPickPhoto,
                onClear = onClearPhotoOverlay
            )
        }

        // Unified Orientation Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Explore, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.orientationTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (hasSensors) {
                            FilterChip(
                                selected = liveCompassActive,
                                onClick = { liveCompassActive = !liveCompassActive },
                                leadingIcon = {
                                    Icon(Icons.Default.Sensors, contentDescription = null, modifier = Modifier.size(15.dp))
                                },
                                label = { Text(if (liveCompassActive) strings.sensorActiveChip else strings.liveCompassChip) },
                                modifier = Modifier.testTag("sim_live_compass_btn")
                            )
                        }
                        TextButton(
                            onClick = {
                                liveCompassActive = false
                                onAutoOrient()
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("sim_auto_orient_btn")
                        ) {
                            Text(strings.autoBtn)
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(strings.azimuthLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "${state.cameraConfig.azimuthDeg.roundToInt()}° (${compassShortLabel(state.cameraConfig.azimuthDeg, strings)})",
                        style = MonoMetricSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = state.cameraConfig.azimuthDeg.toFloat(),
                    onValueChange = {
                        liveCompassActive = false
                        onAzimuthChange(it.toDouble())
                    },
                    valueRange = 0f..360f,
                    modifier = Modifier.testTag("sim_azimuth_slider")
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(strings.tiltSliderLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "${if (state.cameraConfig.tiltDeg >= 0) "+" else ""}${state.cameraConfig.tiltDeg.roundToInt()}°",
                        style = MonoMetricSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Slider(
                    value = state.cameraConfig.tiltDeg.toFloat(),
                    onValueChange = {
                        liveCompassActive = false
                        onTiltChange(it.toDouble())
                    },
                    valueRange = -20f..60f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.secondary,
                        activeTrackColor = MaterialTheme.colorScheme.secondary
                    ),
                    modifier = Modifier.testTag("sim_tilt_slider")
                )

                if (liveCompassActive) {
                    LiveAlignmentAssistantHud(
                        liveAzimuthDeg = state.cameraConfig.azimuthDeg,
                        liveTiltDeg = state.cameraConfig.tiltDeg,
                        targetAzimuthDeg = state.ephemeris.recommendedAzimuthDeg,
                        targetTiltDeg = state.coverage.recommendedTiltDeg,
                        onLockAndStop = { liveCompassActive = false }
                    )
                }

                Text(
                    text = state.coverage.framingMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Atmosphere & Cloud Cover Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.atmosphereTitle, style = MaterialTheme.typography.titleMedium)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            onUpdateAtmosphere { it.copy(atmosphericRefraction = !it.atmosphericRefraction) }
                        }
                        .padding(vertical = 2.dp)
                        .testTag("checkbox_refraction"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = state.atmosphere.atmosphericRefraction,
                        onCheckedChange = { checked ->
                            onUpdateAtmosphere { it.copy(atmosphericRefraction = checked) }
                        },
                        colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.secondary)
                    )
                    Text(strings.refractionCheck, style = MaterialTheme.typography.bodyMedium)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            onUpdateAtmosphere { it.copy(cloudyWeather = !it.cloudyWeather) }
                        }
                        .padding(vertical = 2.dp)
                        .testTag("checkbox_cloudy_weather"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = state.atmosphere.cloudyWeather,
                        onCheckedChange = { checked ->
                            onUpdateAtmosphere { it.copy(cloudyWeather = checked) }
                        },
                        colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.secondary)
                    )
                    Text(strings.cloudyCheck, style = MaterialTheme.typography.bodyMedium)
                }

                OutlinedButton(
                    onClick = onEstimateHistoricalClimate,
                    enabled = !state.isLoadingClimate,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("btn_estimate_climate")
                ) {
                    Icon(
                        imageVector = Icons.Default.Public,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            state.isLoadingClimate -> strings.climateBtnLoading
                            state.atmosphere.useHistoricalClimate && state.windowClimateSummary != null ->
                                strings.climateBtnActive
                            else -> strings.climateBtnEstimate
                        },
                        maxLines = 1
                    )
                }

                if (state.isLoadingClimate) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                    )
                }

                state.climateError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                state.windowClimateSummary?.let { climateSummary ->
                    HistoricalClimateSummaryBox(
                        summary = climateSummary,
                        isHistoricalActive = state.atmosphere.useHistoricalClimate,
                        onActivateHistorical = onEstimateHistoricalClimate
                    )
                }

                AnimatedVisibility(visible = state.atmosphere.cloudyWeather) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (state.atmosphere.useHistoricalClimate) {
                                    strings.cloudHeaderHistorical
                                } else {
                                    strings.cloudHeaderManual
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${state.atmosphere.cloudCoverPercent}%",
                                style = MonoMetricSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = state.atmosphere.cloudCoverPercent.toFloat(),
                            onValueChange = { v -> onSetManualCloudCover(v.roundToInt()) },
                            valueRange = 0f..95f,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.secondary,
                                activeTrackColor = MaterialTheme.colorScheme.secondary
                            ),
                            modifier = Modifier.testTag("slider_cloud_cover")
                        )
                        Text(
                            text = if (state.atmosphere.useHistoricalClimate) {
                                strings.cloudDescHistorical
                            } else {
                                strings.cloudDescManual
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                // Collapsible Horizon Obstruction Profile
                val maxObstruction = state.horizonProfile.sectorElevationsDeg.maxOrNull()?.roundToInt() ?: 0
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showHorizonEditor = !showHorizonEditor }
                        .padding(vertical = 4.dp)
                        .testTag("horizon_profile_toggle"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Terrain, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(strings.horizonTitle, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (!state.horizonProfile.hasObstructions) strings.horizonClearStatus
                                else "${strings.horizonActivePrefix} · ${maxObstruction}°",
                                style = MonoMetricSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = if (showHorizonEditor) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = strings.cdExpandHorizon
                    )
                }

                AnimatedVisibility(visible = showHorizonEditor) {
                    Column(
                        modifier = Modifier.padding(top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = state.horizonProfile == HorizonObstructionProfile.CLEAR,
                                    onClick = { onUpdateHorizonProfile(HorizonObstructionProfile.CLEAR) },
                                    label = { Text(strings.horizonPresetClear) },
                                    modifier = Modifier.testTag("horizon_preset_clear")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = state.horizonProfile == HorizonObstructionProfile.LOW_BUILDINGS,
                                    onClick = { onUpdateHorizonProfile(HorizonObstructionProfile.LOW_BUILDINGS) },
                                    label = { Text(strings.horizonPresetLow) },
                                    modifier = Modifier.testTag("horizon_preset_low")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = state.horizonProfile == HorizonObstructionProfile.URBAN_CANYON,
                                    onClick = { onUpdateHorizonProfile(HorizonObstructionProfile.URBAN_CANYON) },
                                    label = { Text(strings.horizonPresetUrban) },
                                    modifier = Modifier.testTag("horizon_preset_urban")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = state.horizonProfile == HorizonObstructionProfile.SOUTH_MOUNTAIN,
                                    onClick = { onUpdateHorizonProfile(HorizonObstructionProfile.SOUTH_MOUNTAIN) },
                                    label = { Text(strings.horizonPresetMountain) },
                                    modifier = Modifier.testTag("horizon_preset_mountain")
                                )
                            }
                        }

                        // Compact 8-sector Skyline Bar Preview + Calibrate on Photo CTA
                        HorizonSkylinePreviewRow(
                            profile = state.horizonProfile,
                            sectorLabels = strings.compassEight
                        )

                        OutlinedButton(
                            onClick = {
                                photoTouchMode = PhotoTouchMode.PAINT_HORIZON
                                displayMode = ViewerDisplayMode.PHOTO_OVERLAY
                                if (state.photoOverlay.metadata == null) {
                                    triggerPickPhoto()
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("btn_calibrate_horizon_photo")
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.horizonCalibratePhotoBtn)
                        }
                    }
                }
            }
        }

        // Compact Capture Period Summary Bar (full editor lives in Exposures tab)
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(strings.capturePeriodTitle, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${DomainLocalizer.formatDayOfYear(state.window.startDayOfYear, activeLang)} → ${DomainLocalizer.formatDayOfYear(state.window.endDayOfYear, activeLang)} (${state.window.durationDays}${strings.dayShortSuffix} · ${state.window.year})",
                            style = MonoMetricSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                OutlinedButton(
                    onClick = onOpenExposuresTab,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("sim_edit_period_btn")
                ) {
                    Icon(Icons.Default.EditCalendar, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.simPeriodEditBtn)
                }
            }
        }

        // Field Deployment & Export PDF CTAs
        OutlinedButton(
            onClick = { showRegisterDialog = true },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("sim_register_field_btn")
        ) {
            Icon(Icons.Default.AddLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.ctaRegisterField)
        }

        Button(
            onClick = onOpenPdfExport,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("sim_export_pdf_button")
        ) {
            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.ctaExportPdf)
        }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isLandscapeTwoPane = maxWidth >= 600.dp && maxWidth > maxHeight
        if (isLandscapeTwoPane) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.54f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ModeSelectorRow()
                    HeroVisualization(isCompactHeight = true)
                    OpticalSummaryStrip()
                    Spacer(modifier = Modifier.height(6.dp))
                }
                Column(
                    modifier = Modifier
                        .weight(0.46f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SecondaryControlsColumn()
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ModeSelectorRow()
                HeroVisualization(isCompactHeight = false)
                OpticalSummaryStrip()
                SecondaryControlsColumn()
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showExpandedViewer) {
        ExpandedVisualizationDialog(
            initialMode = displayMode,
            initialNegative = state.paperNegativeView,
            initialViewMode3D = state.viewMode3D,
            initialAutoRotate3D = autoRotate3D,
            initialPhotoTouchMode = photoTouchMode,
            config = state.cameraConfig,
            metrics = state.metrics,
            window = state.window,
            atmosphere = state.atmosphere,
            curves = state.curves,
            domeArcs3D = state.domeArcs3D,
            horizonCurve = state.horizonCurve,
            horizonProfile = state.horizonProfile,
            sunRayEnabled = state.sunRayEnabled,
            sunRayDayOfYear = state.sunRayDayOfYear,
            sunRayHour = state.sunRayHour,
            sunRaySample = state.sunRaySample,
            onSunRayChange = onSunRayChange,
            photoOverlay = state.photoOverlay,
            photoCurves = state.photoCurves,
            photoHorizonCurve = state.photoHorizonCurve,
            photoPinholeOutline = state.photoPinholeOutline,
            onTakePhotoClick = triggerTakePhoto,
            onPickPhotoClick = triggerPickPhoto,
            onDragPhotoOrientation = { dAz, dTilt ->
                onUpdatePhotoOverlay { ov ->
                    ov.copy(
                        overlayAzimuthDeg = ((ov.overlayAzimuthDeg + dAz) % 360.0 + 360.0) % 360.0,
                        overlayTiltDeg = (ov.overlayTiltDeg + dTilt).coerceIn(-30.0, 75.0)
                    )
                }
            },
            onHorizonStrokeFinished = onCalibrateHorizonFromPhoto,
            onDownloadImage = { dMode, dNeg, dViewMode, dCtrl, onFeedback ->
                handleDownloadImage(dMode, dNeg, dViewMode, dCtrl, onFeedback)
            },
            onDismiss = { showExpandedViewer = false }
        )
    }

    if (showRegisterDialog) {
        RegisterFieldDeploymentDialog(
            defaultName = state.cameraConfig.name,
            defaultDurationDays = state.window.durationDays,
            locationLabel = state.location.label,
            onCreateTempPhotoUri = onCreateTempPhotoUri,
            onDismiss = { showRegisterDialog = false },
            onConfirm = { spotName, days, remind, notes, spotPhotoUri ->
                onRegisterDeployment(spotName, days, remind, notes, spotPhotoUri)
                showRegisterDialog = false
            }
        )
    }
}

@Composable
private fun PhotoExifOverlayCard(
    photoOverlay: PhotoOverlayState,
    onUpdatePhotoOverlay: ((PhotoOverlayState) -> PhotoOverlayState) -> Unit,
    onApplyExifGps: () -> Unit,
    onSyncSimulator: () -> Unit,
    onTakePhoto: () -> Unit,
    onPickPhoto: () -> Unit,
    onClear: () -> Unit
) {
    val strings = LocalAppStrings.current
    val meta = photoOverlay.metadata ?: return
    val (fovH, fovV) = PhotoExifHelper.computeRectilinearFov(
        orientedWidthPx = meta.imageWidthPx,
        orientedHeightPx = meta.imageHeightPx,
        focal35mm = photoOverlay.activeFocal35mm
    )

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("photo_exif_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.PhotoCamera, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.photoExifTitle, style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    text = "${meta.imageWidthPx}×${meta.imageHeightPx}",
                    style = MonoMetricSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Parsed EXIF summary box
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = meta.cameraMakeModel ?: strings.photoNoMakeModel,
                        style = MaterialTheme.typography.titleSmall
                    )
                    val focalText = buildString {
                        meta.focalLengthMm?.let { append("${strings.photoRealFocal}: ${"%.1f".format(it)} mm · ") }
                        append("${strings.photoEq35}: ${photoOverlay.activeFocal35mm.roundToInt()} mm")
                        append(
                            if (photoOverlay.manualFocal35mmOverride != null) " (${strings.photoManualTag})"
                            else if (meta.isFocalEstimated) " (${strings.photoEstTag})"
                            else " (${strings.photoExifTag})"
                        )
                        append(" · FOV ${fovH.roundToInt()}°×${fovV.roundToInt()}°")
                    }
                    Text(
                        text = focalText,
                        style = MonoMetricSmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    val exposureBits = buildList {
                        meta.fNumber?.let { add("f/${"%.1f".format(it)}") }
                        meta.exposureTimeFormatted?.let { add(it) }
                        meta.iso?.let { add("ISO $it") }
                        meta.capturedDateTime?.let { add(it) }
                    }
                    if (exposureBits.isNotEmpty()) {
                        Text(
                            text = exposureBits.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (meta.exifLatitude != null && meta.exifLongitude != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "GPS EXIF: ${"%.4f".format(meta.exifLatitude)}°, ${"%.4f".format(meta.exifLongitude)}°",
                        style = MonoMetricSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                    AssistChip(
                        onClick = onApplyExifGps,
                        leadingIcon = { Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(strings.photoUseGpsBtn) },
                        modifier = Modifier.testTag("photo_apply_exif_gps_btn")
                    )
                }
            }

            // Alignment Sliders
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(strings.photoAzimuthLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "${photoOverlay.overlayAzimuthDeg.roundToInt()}° (${compassShortLabel(photoOverlay.overlayAzimuthDeg, strings)})",
                    style = MonoMetricSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = photoOverlay.overlayAzimuthDeg.toFloat(),
                onValueChange = { az -> onUpdatePhotoOverlay { it.copy(overlayAzimuthDeg = az.toDouble()) } },
                valueRange = 0f..360f,
                modifier = Modifier.testTag("photo_az_slider")
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(strings.photoTiltLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "${if (photoOverlay.overlayTiltDeg >= 0) "+" else ""}${photoOverlay.overlayTiltDeg.roundToInt()}°",
                    style = MonoMetricSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Slider(
                value = photoOverlay.overlayTiltDeg.toFloat(),
                onValueChange = { tilt -> onUpdatePhotoOverlay { it.copy(overlayTiltDeg = tilt.toDouble()) } },
                valueRange = -30f..75f,
                modifier = Modifier.testTag("photo_tilt_slider")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.photoFocal35Label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${photoOverlay.activeFocal35mm.roundToInt()} mm",
                        style = MonoMetricSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (photoOverlay.manualFocal35mmOverride != null) {
                        TextButton(
                            onClick = { onUpdatePhotoOverlay { it.copy(manualFocal35mmOverride = null) } },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                        ) {
                            Text(strings.photoExifTag, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            Slider(
                value = photoOverlay.activeFocal35mm.toFloat().coerceIn(12f, 85f),
                onValueChange = { f35 -> onUpdatePhotoOverlay { it.copy(manualFocal35mmOverride = f35.roundToInt().toDouble()) } },
                valueRange = 12f..85f,
                modifier = Modifier.testTag("photo_focal_slider")
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(strings.photoOpacityLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "${(photoOverlay.trailOpacity * 100f).roundToInt()}%",
                    style = MonoMetricSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Slider(
                value = photoOverlay.trailOpacity,
                onValueChange = { op -> onUpdatePhotoOverlay { it.copy(trailOpacity = op) } },
                valueRange = 0.2f..1f,
                modifier = Modifier.testTag("photo_opacity_slider")
            )

            // Toggles + Sync
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = photoOverlay.showPinholeFrame,
                        onClick = { onUpdatePhotoOverlay { it.copy(showPinholeFrame = !it.showPinholeFrame) } },
                        label = { Text(strings.legendPinholeFrame) }
                    )
                }
                item {
                    FilterChip(
                        selected = photoOverlay.showHorizonGuide,
                        onClick = { onUpdatePhotoOverlay { it.copy(showHorizonGuide = !it.showHorizonGuide) } },
                        label = { Text(strings.legendHorizon) }
                    )
                }
                item {
                    AssistChip(
                        onClick = onSyncSimulator,
                        leadingIcon = { Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(strings.photoApplyToCamBtn) },
                        modifier = Modifier.testTag("photo_sync_orient_btn")
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onTakePhoto,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f).testTag("photo_retake_btn")
                ) {
                    Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.photoNewBtn, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onPickPhoto,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f).testTag("photo_gallery_btn")
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.photoGalleryBtn, maxLines = 1)
                }
                TextButton(
                    onClick = onClear,
                    modifier = Modifier.testTag("photo_clear_btn")
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = strings.photoCdClear, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun CompactReadout(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Text(
            text = value,
            style = MonoMetricMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun HistoricalClimateSummaryBox(
    summary: WindowClimateSummary,
    isHistoricalActive: Boolean,
    onActivateHistorical: () -> Unit
) {
    val strings = LocalAppStrings.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (isHistoricalActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("historical_climate_summary_box")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = summary.climateClassification,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = summary.yearsLabel,
                        style = MonoMetricSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!isHistoricalActive) {
                    TextButton(
                        onClick = onActivateHistorical,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(strings.climateReactivateBtn, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CompactReadout(strings.climateCloudsReadout, "${summary.meanCloudCoverPercent}%", Modifier.weight(1f))
                CompactReadout(strings.climateSunDayReadout, "${"%.1f".format(summary.meanDailySunshineHours)} h", Modifier.weight(1f))
                CompactReadout(strings.climateRadReadout, "${"%.1f".format(summary.meanShortwaveMjM2)} MJ", Modifier.weight(1f))
                CompactReadout(strings.climateClearDaysReadout, "${summary.clearDaysEstimated}/${summary.totalWindowDays}${strings.dayShortSuffix}", Modifier.weight(1f))
            }

            if (summary.monthlyStats.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(summary.monthlyStats) { stat ->
                        val barFraction = (stat.meanCloudCoverPercent / 100f).coerceIn(0.08f, 1f)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.width(34.dp)
                        ) {
                            Text(
                                text = "${stat.meanCloudCoverPercent}%",
                                style = MonoMetricSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Box(
                                modifier = Modifier
                                    .width(14.dp)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height((34f * barFraction).dp)
                                        .background(
                                            if (stat.meanCloudCoverPercent <= 40) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.secondary
                                        )
                                )
                            }
                            Text(
                                text = stat.monthShortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Text(
                text = summary.solargraphyAdvice,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LiveAlignmentAssistantHud(
    liveAzimuthDeg: Double,
    liveTiltDeg: Double,
    targetAzimuthDeg: Double,
    targetTiltDeg: Double,
    onLockAndStop: () -> Unit
) {
    val strings = LocalAppStrings.current
    val dAz = ((targetAzimuthDeg - liveAzimuthDeg + 540.0) % 360.0) - 180.0
    val dTilt = targetTiltDeg - liveTiltDeg
    val isAzAligned = abs(dAz) <= 5.0
    val isTiltAligned = abs(dTilt) <= 4.0
    val isOptimal = isAzAligned && isTiltAligned

    val accentColor = when {
        isOptimal -> Color(0xFF34D399)
        abs(dAz) <= 15.0 && abs(dTilt) <= 10.0 -> SolarAmber
        else -> CelestialCyan
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("live_alignment_hud")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${strings.alignTargetLabel}: ${targetAzimuthDeg.roundToInt()}° (${compassShortLabel(targetAzimuthDeg, strings)}) · ${if (targetTiltDeg >= 0) "+" else ""}${targetTiltDeg.roundToInt()}°",
                    style = MonoMetricSmall,
                    color = accentColor
                )
                if (isOptimal) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Compass Arc + Tilt Level Canvas
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(68.dp)
                ) {
                    val compassCx = size.width * 0.36f
                    val compassCy = size.height * 0.85f
                    val radius = minOf(compassCx * 0.85f, size.height * 0.72f)

                    // 120-deg compass arc (-150° to -30°)
                    drawArc(
                        color = Color(0xFF334155),
                        startAngle = -150f,
                        sweepAngle = 120f,
                        useCenter = false,
                        topLeft = Offset(compassCx - radius, compassCy - radius),
                        size = Size(radius * 2f, radius * 2f),
                        style = Stroke(width = 6f, cap = StrokeCap.Round)
                    )
                    // Target optimal notch at top (-90°)
                    drawLine(
                        color = Color(0xFF34D399),
                        start = startAngleLine(compassCx, compassCy, radius - 7f, -90f),
                        end = startAngleLine(compassCx, compassCy, radius + 7f, -90f),
                        strokeWidth = 3.5f
                    )
                    // Live azimuth needle mapped relative to target
                    val clampedDelta = (-dAz).toFloat().coerceIn(-58f, 58f)
                    val needleAngle = -90f + clampedDelta
                    drawLine(
                        color = accentColor,
                        start = Offset(compassCx, compassCy),
                        end = startAngleLine(compassCx, compassCy, radius - 2f, needleAngle),
                        strokeWidth = 4.5f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(color = accentColor, radius = 4.5f, center = Offset(compassCx, compassCy))

                    // Vertical Tilt Gauge on right
                    val barX = size.width * 0.80f
                    val barTop = size.height * 0.12f
                    val barBot = size.height * 0.88f
                    val barMid = (barTop + barBot) / 2f
                    drawLine(
                        color = Color(0xFF334155),
                        start = Offset(barX, barTop),
                        end = Offset(barX, barBot),
                        strokeWidth = 6f,
                        cap = StrokeCap.Round
                    )
                    // Target tilt horizontal tick at center
                    drawLine(
                        color = Color(0xFF34D399),
                        start = Offset(barX - 14f, barMid),
                        end = Offset(barX + 14f, barMid),
                        strokeWidth = 2.5f
                    )
                    // Live tilt marker
                    val tiltFrac = (dTilt / 35.0).toFloat().coerceIn(-1f, 1f)
                    val markerY = barMid + tiltFrac * ((barBot - barTop) / 2f)
                    drawCircle(
                        color = accentColor,
                        radius = 7f,
                        center = Offset(barX, markerY)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val azGuidance = when {
                        isAzAligned -> "Azimuth ✓"
                        dAz > 0 -> "${strings.alignTurnRight} ${abs(dAz).roundToInt()}°"
                        else -> "${strings.alignTurnLeft} ${abs(dAz).roundToInt()}°"
                    }
                    val tiltGuidance = when {
                        isTiltAligned -> "Tilt ✓"
                        dTilt > 0 -> "${strings.alignTiltUp} ${abs(dTilt).roundToInt()}°"
                        else -> "${strings.alignTiltDown} ${abs(dTilt).roundToInt()}°"
                    }
                    Text(
                        text = if (isOptimal) strings.alignOptimalReady else azGuidance,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isOptimal || isAzAligned) accentColor else MaterialTheme.colorScheme.onSurface
                    )
                    if (!isOptimal) {
                        Text(
                            text = tiltGuidance,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isTiltAligned) Color(0xFF34D399) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onLockAndStop,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_lock_stop_compass")
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.alignLockStopBtn, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }
        }
    }
}

private fun startAngleLine(cx: Float, cy: Float, radius: Float, angleDeg: Float): Offset {
    val rad = Math.toRadians(angleDeg.toDouble())
    return Offset(
        x = cx + (radius * cos(rad)).toFloat(),
        y = cy + (radius * sin(rad)).toFloat()
    )
}

@Composable
private fun HorizonSkylinePreviewRow(
    profile: HorizonObstructionProfile,
    sectorLabels: List<String>
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            for (idx in 0 until 8) {
                val deg = profile.sectorElevationsDeg.getOrElse(idx) { 0f }.coerceIn(0f, 55f)
                val barFraction = (deg / 45f).coerceIn(0.06f, 1f)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "${deg.roundToInt()}°",
                        style = MonoMetricSmall,
                        color = if (deg > 1f) SolarAmber else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height((32f * barFraction).dp)
                                .background(
                                    if (deg > 1f) SolarAmber else CelestialCyan.copy(alpha = 0.35f)
                                )
                        )
                    }
                    Text(
                        text = sectorLabels.getOrElse(idx) { "" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
