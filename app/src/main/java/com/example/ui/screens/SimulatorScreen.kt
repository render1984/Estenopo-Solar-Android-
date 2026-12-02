package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Explore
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
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.AstronomicalWindowType
import com.example.domain.AtmosphereSettings
import com.example.domain.CaptureBoundaryPreset
import com.example.domain.CaptureDurationOffsetPreset
import com.example.domain.HorizonObstructionProfile
import com.example.domain.PhotoOverlayState
import com.example.domain.SolarAstronomyEngine
import com.example.domain.WindowClimateSummary
import com.example.service.OrientationSensorHelper
import com.example.service.PhotoExifHelper
import com.example.ui.components.Camera3DViewMode
import com.example.ui.components.ExpandedVisualizationDialog
import com.example.ui.components.RegisterFieldDeploymentDialog
import com.example.ui.components.SolarVisualizationCard
import com.example.ui.components.ViewerDisplayMode
import com.example.ui.components.compassShortLabel
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.MonoMetricSmall
import com.example.viewmodel.EstenopoUiState
import kotlin.math.roundToInt

@Composable
fun SimulatorScreen(
    state: EstenopoUiState,
    onAzimuthChange: (Double) -> Unit,
    onTiltChange: (Double) -> Unit,
    onAutoOrient: () -> Unit,
    onSelectWindowType: (AstronomicalWindowType) -> Unit,
    onApplyStartPreset: (CaptureBoundaryPreset) -> Unit,
    onApplyEndPreset: (CaptureBoundaryPreset) -> Unit,
    onApplyEndOffset: (CaptureDurationOffsetPreset) -> Unit,
    onUpdateAtmosphere: ((AtmosphereSettings) -> AtmosphereSettings) -> Unit,
    onSetManualCloudCover: (Int) -> Unit,
    onEstimateHistoricalClimate: () -> Unit,
    onUpdateHorizonProfile: (HorizonObstructionProfile) -> Unit,
    onSunRayChange: (Boolean, Int, Double) -> Unit,
    onCreateTempPhotoUri: () -> Uri,
    onPhotoSelected: (Uri) -> Unit,
    onUpdatePhotoOverlay: ((PhotoOverlayState) -> PhotoOverlayState) -> Unit,
    onApplyExifGps: () -> Unit,
    onSyncSimulatorToPhotoOrientation: () -> Unit,
    onClearPhotoOverlay: () -> Unit,
    onRegisterDeployment: (spotName: String, durationDays: Int, scheduleReminder: Boolean, notes: String) -> Unit,
    onOpenPdfExport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val hasSensors = remember(context) { OrientationSensorHelper.hasOrientationSensors(context) }

    var displayMode by rememberSaveable { mutableStateOf(ViewerDisplayMode.SIM_3D) }
    var showNegativePaper by rememberSaveable { mutableStateOf(false) }
    var showExpandedViewer by rememberSaveable { mutableStateOf(false) }
    var viewMode3D by rememberSaveable { mutableStateOf(Camera3DViewMode.ORBIT) }
    var autoRotate3D by rememberSaveable { mutableStateOf(false) }
    var liveCompassActive by rememberSaveable { mutableStateOf(false) }
    var showHorizonEditor by rememberSaveable { mutableStateOf(false) }
    var showRegisterDialog by rememberSaveable { mutableStateOf(false) }
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }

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

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Clean 5-mode selector (Papel / 3D / Foto / Trazas / Óptica)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ViewerDisplayMode.entries.forEachIndexed { idx, mode ->
                    SegmentedButton(
                        selected = displayMode == mode,
                        onClick = { displayMode = mode },
                        shape = SegmentedButtonDefaults.itemShape(idx, ViewerDisplayMode.entries.size),
                        modifier = Modifier.testTag("sim_mode_${mode.name}")
                    ) {
                        Text(
                            text = mode.label,
                            maxLines = 1,
                            softWrap = false,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            // 2. Hero Visualization Canvas with GPU 3D / Photo EXIF Overlay / Zoom / Expand
            SolarVisualizationCard(
                mode = displayMode,
                showNegativePaper = showNegativePaper,
                onToggleNegativePaper = { showNegativePaper = !showNegativePaper },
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
                viewMode3D = viewMode3D,
                autoRotate3D = autoRotate3D,
                onSelectViewMode3D = { viewMode3D = it },
                onToggleAutoRotate3D = { autoRotate3D = !autoRotate3D }
            )

            // 3. Compact Single-Row Optical Summary Strip (4 crisp readouts)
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
                    CompactReadout("Apertura", "f/${state.metrics.fStop.roundToInt()}", Modifier.weight(1f))
                    CompactReadout("Estenopo", "${"%.2f".format(state.cameraConfig.pinholeDiameterMm)} mm", Modifier.weight(1f))
                    CompactReadout(
                        "Papel",
                        "${state.metrics.optimalPaperWidthMm.roundToInt()}×${state.metrics.optimalPaperHeightMm.roundToInt()}",
                        Modifier.weight(1.15f)
                    )
                    CompactReadout("Focal", "${state.metrics.focalLengthMm.roundToInt()} mm", Modifier.weight(0.95f))
                }
            }

            // 3B. EXIF Photo Overlay Inspection & Calibration Card (visible in Foto mode when a photo is loaded)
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

            // 4. Unified Orientation Card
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Explore, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Orientación", style = MaterialTheme.typography.titleMedium)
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
                                    label = { Text(if (liveCompassActive) "Sensor activo" else "Brújula vivo") },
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
                                Text("Auto")
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Acimut", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "${state.cameraConfig.azimuthDeg.roundToInt()}° (${compassShortLabel(state.cameraConfig.azimuthDeg)})",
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
                        Text("Inclinación (Tilt)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        Text(
                            text = "Apunta el móvil hacia donde mirará el estenopo para fijar acimut e inclinación reales.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Text(
                        text = state.coverage.framingMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 5. Atmosphere & Cloud Cover Card (Refracción atmosférica + Clima nuboso)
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
                        Text("Atmósfera y nubosidad", style = MaterialTheme.typography.titleMedium)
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
                        Text("Refracción atmosférica", style = MaterialTheme.typography.bodyMedium)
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
                        Text("Clima nuboso (trazas rotas / atenuadas)", style = MaterialTheme.typography.bodyMedium)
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
                                state.isLoadingClimate -> "Consultando datos ERA5 (5 años)…"
                                state.atmosphere.useHistoricalClimate && state.windowClimateSummary != null ->
                                    "Climatología real activa · Actualizar"
                                else -> "Estimar con datos reales (5 años)"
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
                                        "COBERTURA MEDIA HISTÓRICA:"
                                    } else {
                                        "COBERTURA DE NUBES (MANUAL):"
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
                                    "Cada arco solar aplica la nubosidad media diaria real de los últimos 5 años (ERA5) para esta ubicación y rango de fechas. Mover el deslizador pasa a modo manual."
                                } else {
                                    "Las nubes densas bloquean el sol directo (huecos en el arco). Las nubes finas atenúan el quemado sin cortarlo por completo. Cada día usa un campo nuboso estable según tu fecha de inicio."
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
                                Text("Obstáculos del horizonte", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (!state.horizonProfile.hasObstructions) "Despejado (0° en los 8 sectores)"
                                    else "Silueta activa · máx. ${maxObstruction}°",
                                    style = MonoMetricSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            imageVector = if (showHorizonEditor) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = "Expandir o contraer obstáculos"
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
                                        label = { Text("Despejado") },
                                        modifier = Modifier.testTag("horizon_preset_clear")
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = state.horizonProfile == HorizonObstructionProfile.LOW_BUILDINGS,
                                        onClick = { onUpdateHorizonProfile(HorizonObstructionProfile.LOW_BUILDINGS) },
                                        label = { Text("Edificios bajos") },
                                        modifier = Modifier.testTag("horizon_preset_low")
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = state.horizonProfile == HorizonObstructionProfile.URBAN_CANYON,
                                        onClick = { onUpdateHorizonProfile(HorizonObstructionProfile.URBAN_CANYON) },
                                        label = { Text("Ciudad densa") },
                                        modifier = Modifier.testTag("horizon_preset_urban")
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = state.horizonProfile == HorizonObstructionProfile.SOUTH_MOUNTAIN,
                                        onClick = { onUpdateHorizonProfile(HorizonObstructionProfile.SOUTH_MOUNTAIN) },
                                        label = { Text("Montaña Sur") },
                                        modifier = Modifier.testTag("horizon_preset_mountain")
                                    )
                                }
                            }

                            // 2-column compact 8-sector elevation grid
                            val sectors = HorizonObstructionProfile.SECTOR_LABELS
                            for (rowIdx in 0 until 4) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    for (colIdx in 0..1) {
                                        val sectorIdx = rowIdx * 2 + colIdx
                                        val degVal = state.horizonProfile.sectorElevationsDeg.getOrElse(sectorIdx) { 0f }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(sectors[sectorIdx], style = MaterialTheme.typography.labelSmall)
                                                Text("${degVal.roundToInt()}°", style = MonoMetricSmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                            Slider(
                                                value = degVal.coerceIn(0f, 45f),
                                                onValueChange = { newDeg ->
                                                    val updated = state.horizonProfile.sectorElevationsDeg.toMutableList()
                                                    while (updated.size < 8) updated.add(0f)
                                                    updated[sectorIdx] = newDeg.roundToInt().toFloat()
                                                    onUpdateHorizonProfile(HorizonObstructionProfile(updated))
                                                },
                                                valueRange = 0f..45f,
                                                modifier = Modifier.testTag("horizon_sector_slider_$sectorIdx")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. Seasonal + Start / End Boundary Presets Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Periodo de captura", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = "${SolarAstronomyEngine.formatDayOfYear(state.window.startDayOfYear)} → ${SolarAstronomyEngine.formatDayOfYear(state.window.endDayOfYear)} (${state.window.durationDays}d)",
                            style = MonoMetricSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    // Seasonal presets
                    Text("Preajustes estacionales", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val seasonalPresets = listOf(
                        AstronomicalWindowType.SOLSTICE_TO_SOLSTICE,
                        AstronomicalWindowType.EQUINOX_TO_SOLSTICE,
                        AstronomicalWindowType.SUMMER_SOLSTICE,
                        AstronomicalWindowType.WINTER_SOLSTICE,
                        AstronomicalWindowType.SPRING_EQUINOX,
                        AstronomicalWindowType.AUTUMN_EQUINOX,
                        AstronomicalWindowType.FULL_YEAR
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(seasonalPresets) { winType ->
                            FilterChip(
                                selected = state.window.type == winType,
                                onClick = { onSelectWindowType(winType) },
                                label = { Text(winType.shortLabel) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                    // Independent Start Preset Row
                    Text(
                        "Preajuste de inicio (${SolarAstronomyEngine.formatDayOfYear(state.window.startDayOfYear)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CaptureBoundaryPreset.entries) { startPreset ->
                            val targetDay = startPreset.dayOfYear ?: SolarAstronomyEngine.todayDayOfYear()
                            FilterChip(
                                selected = state.window.startDayOfYear == targetDay,
                                onClick = { onApplyStartPreset(startPreset) },
                                label = { Text(startPreset.shortLabel) },
                                modifier = Modifier.testTag("start_preset_${startPreset.name}")
                            )
                        }
                    }

                    // Independent End Preset Row (dates + duration offsets)
                    Text(
                        "Preajuste de fin (${SolarAstronomyEngine.formatDayOfYear(state.window.endDayOfYear)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CaptureDurationOffsetPreset.entries) { offsetPreset ->
                            val expectedEnd = SolarAstronomyEngine.wrapDay(state.window.startDayOfYear + offsetPreset.offsetDays)
                            FilterChip(
                                selected = state.window.endDayOfYear == expectedEnd,
                                onClick = { onApplyEndOffset(offsetPreset) },
                                label = { Text(offsetPreset.shortLabel) },
                                modifier = Modifier.testTag("end_offset_${offsetPreset.name}")
                            )
                        }
                        items(CaptureBoundaryPreset.entries.filter { it != CaptureBoundaryPreset.TODAY }) { endPreset ->
                            val targetDay = endPreset.dayOfYear ?: SolarAstronomyEngine.todayDayOfYear()
                            FilterChip(
                                selected = state.window.endDayOfYear == targetDay,
                                onClick = { onApplyEndPreset(endPreset) },
                                label = { Text(endPreset.shortLabel) },
                                modifier = Modifier.testTag("end_preset_${endPreset.name}")
                            )
                        }
                    }
                }
            }

            // 7. Field Deployment & Export PDF CTAs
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
                Text("Registrar instalación en campo")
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
                Text("Exportar ficha técnica PDF (2 págs.)")
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showExpandedViewer) {
        ExpandedVisualizationDialog(
            initialMode = displayMode,
            initialNegative = showNegativePaper,
            initialViewMode3D = viewMode3D,
            initialAutoRotate3D = autoRotate3D,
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
            onDismiss = { showExpandedViewer = false }
        )
    }

    if (showRegisterDialog) {
        RegisterFieldDeploymentDialog(
            defaultName = state.cameraConfig.name,
            defaultDurationDays = state.window.durationDays,
            locationLabel = state.location.label,
            onDismiss = { showRegisterDialog = false },
            onConfirm = { spotName, days, remind, notes ->
                onRegisterDeployment(spotName, days, remind, notes)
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
                    Text("Datos EXIF y alineación", style = MaterialTheme.typography.titleMedium)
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
                        text = meta.cameraMakeModel ?: "Dispositivo sin etiqueta Make/Model",
                        style = MaterialTheme.typography.titleSmall
                    )
                    val focalText = buildString {
                        meta.focalLengthMm?.let { append("Focal real: ${"%.1f".format(it)} mm · ") }
                        append("Eq. 35 mm: ${photoOverlay.activeFocal35mm.roundToInt()} mm")
                        append(if (photoOverlay.manualFocal35mmOverride != null) " (manual)" else if (meta.isFocalEstimated) " (est.)" else " (EXIF)")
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
                        label = { Text("Usar GPS") },
                        modifier = Modifier.testTag("photo_apply_exif_gps_btn")
                    )
                }
            }

            // Alignment Sliders
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Acimut de la foto", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "${photoOverlay.overlayAzimuthDeg.roundToInt()}° (${compassShortLabel(photoOverlay.overlayAzimuthDeg)})",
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
                Text("Inclinación de la foto", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                Text("Focal eq. 35 mm", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                            Text("EXIF", style = MaterialTheme.typography.labelSmall)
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
                Text("Opacidad de superposición", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        label = { Text("Marco estenopo") }
                    )
                }
                item {
                    FilterChip(
                        selected = photoOverlay.showHorizonGuide,
                        onClick = { onUpdatePhotoOverlay { it.copy(showHorizonGuide = !it.showHorizonGuide) } },
                        label = { Text("Horizonte") }
                    )
                }
                item {
                    AssistChip(
                        onClick = onSyncSimulator,
                        leadingIcon = { Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Aplicar a cámara") },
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
                    Text("Nueva foto", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onPickPhoto,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f).testTag("photo_gallery_btn")
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Galería", maxLines = 1)
                }
                TextButton(
                    onClick = onClear,
                    modifier = Modifier.testTag("photo_clear_btn")
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Quitar foto", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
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
            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                        Text("Reactivar", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CompactReadout("Nubes", "${summary.meanCloudCoverPercent}%", Modifier.weight(1f))
                CompactReadout("Sol/día", "${"%.1f".format(summary.meanDailySunshineHours)} h", Modifier.weight(1f))
                CompactReadout("Rad.", "${"%.1f".format(summary.meanShortwaveMjM2)} MJ", Modifier.weight(1f))
                CompactReadout("Claros", "${summary.clearDaysEstimated}/${summary.totalWindowDays}d", Modifier.weight(1f))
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
