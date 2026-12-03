package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.DeployedCameraEntity
import com.example.data.SavedCameraEntity
import com.example.domain.CameraConfig
import com.example.domain.ContainerGeometry
import com.example.domain.ContainerPreset
import com.example.domain.PaperType
import com.example.domain.PinholeOpticsEngine
import com.example.domain.SheetPackingResult
import com.example.domain.StandardContainerPresets
import com.example.domain.StandardDarkroomSheet
import com.example.i18n.DomainLocalizer
import com.example.i18n.LocalAppLanguage
import com.example.i18n.LocalAppStrings
import com.example.i18n.OpticsLocalizer
import com.example.ui.components.EditFieldDeploymentDialog
import com.example.ui.components.OpticalDiagramCanvas
import com.example.ui.components.RegisterFieldDeploymentDialog
import com.example.ui.components.compassShortLabel
import com.example.ui.theme.CelestialCyan
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.MonoMetricSmall
import com.example.ui.theme.SolarAmber
import com.example.viewmodel.EstenopoUiState
import java.text.SimpleDateFormat
import java.util.Date
import kotlin.math.roundToInt

@Composable
fun CameraSetupScreen(
    state: EstenopoUiState,
    savedCameras: List<SavedCameraEntity>,
    deployedCameras: List<DeployedCameraEntity>,
    openFieldTabNonce: Int = 0,
    onSelectPreset: (ContainerPreset) -> Unit,
    onUpdateConfig: ((CameraConfig) -> CameraConfig) -> Unit,
    onApplyCylinderPaperCut: (widthMm: Double, heightMm: Double, label: String) -> Unit,
    onApplyRayleighOptimal: () -> Unit,
    onApplyOptimalBoxFocal: () -> Unit,
    onSaveCameraProfile: (String) -> Unit,
    onLoadSavedCamera: (SavedCameraEntity) -> Unit,
    onDeleteSavedCamera: (Int) -> Unit,
    onCreateTempPhotoUri: () -> Uri,
    onRegisterDeployment: (spotName: String, durationDays: Int, scheduleReminder: Boolean, notes: String, spotPhotoUri: String) -> Unit,
    onUpdateDeploymentDetails: (id: Int, notes: String, spotPhotoUri: String) -> Unit,
    onLoadDeployment: (DeployedCameraEntity) -> Unit,
    onSetDeploymentCollected: (Int, Boolean) -> Unit,
    onDeleteDeployment: (Int) -> Unit,
    onViewDeploymentOnMap: (DeployedCameraEntity) -> Unit,
    onExportBackupToUri: (Uri) -> Unit,
    onImportBackupFromUri: (Uri) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activeLang = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    var selectedSubTab by rememberSaveable { mutableIntStateOf(0) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveNameInput by remember { mutableStateOf(state.cameraConfig.name) }
    var showRegisterFieldDialog by remember { mutableStateOf(false) }
    var editingDeployment by remember { mutableStateOf<DeployedCameraEntity?>(null) }
    var previewPhotoUri by remember { mutableStateOf<String?>(null) }
    val activeFieldCount = remember(deployedCameras) { deployedCameras.count { !it.isCollected } }

    LaunchedEffect(openFieldTabNonce) {
        if (openFieldTabNonce > 0) {
            selectedSubTab = 1
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            onExportBackupToUri(uri)
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportBackupFromUri(uri)
        }
    }

    @Composable
    fun SubTabRow() {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = selectedSubTab == 0,
                onClick = { selectedSubTab = 0 },
                shape = SegmentedButtonDefaults.itemShape(0, 2),
                modifier = Modifier.testTag("cam_subtab_design")
            ) {
                Text(strings.camTabDesign)
            }
            SegmentedButton(
                selected = selectedSubTab == 1,
                onClick = { selectedSubTab = 1 },
                shape = SegmentedButtonDefaults.itemShape(1, 2),
                modifier = Modifier.testTag("cam_subtab_field")
            ) {
                Text("${strings.camTabFieldPrefix} ($activeFieldCount)")
            }
        }
    }

    @Composable
    fun ContainerAndMeasuresSection() {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(strings.camContainerTitle, style = MaterialTheme.typography.titleMedium)
            TextButton(
                onClick = {
                    saveNameInput = state.cameraConfig.name
                    showSaveDialog = true
                },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.testTag("cam_save_profile_btn")
            ) {
                Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(strings.camSaveProfileBtn)
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(end = 6.dp)
        ) {
            items(StandardContainerPresets.all, key = { it.id }) { preset ->
                PresetContainerCard(
                    preset = preset,
                    selected = state.cameraConfig.presetId == preset.id,
                    onClick = { onSelectPreset(preset) }
                )
            }
        }

        // Compact Live Optical Diagram
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF070A12))
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                .padding(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "${strings.camOpticCutPrefix} · ${DomainLocalizer.geometryLabel(state.cameraConfig.geometry, activeLang).uppercase()}",
                    style = MonoMetricSmall,
                    color = Color(0xFFE7DFD0)
                )
                Text(
                    "f=${state.metrics.focalLengthMm.roundToInt()} mm · f/${state.metrics.fStop.roundToInt()}",
                    style = MonoMetricSmall,
                    color = CelestialCyan
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            OpticalDiagramCanvas(
                config = state.cameraConfig,
                metrics = state.metrics,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(155.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
        }

        // Dimensions & Pinhole Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.camMeasuresTitle, style = MaterialTheme.typography.titleMedium)
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = state.cameraConfig.geometry == ContainerGeometry.CYLINDER,
                        onClick = {
                            onUpdateConfig { it.copy(presetId = "custom", geometry = ContainerGeometry.CYLINDER) }
                        },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        modifier = Modifier.testTag("cam_geom_cylinder")
                    ) { Text(strings.camGeomCylinderBtn, maxLines = 1) }
                    SegmentedButton(
                        selected = state.cameraConfig.geometry == ContainerGeometry.FLAT_BOX,
                        onClick = {
                            onUpdateConfig {
                                it.copy(
                                    presetId = "custom",
                                    geometry = ContainerGeometry.FLAT_BOX,
                                    widthMm = if (it.widthMm < 80.0) 127.0 else it.widthMm
                                )
                            }
                        },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        modifier = Modifier.testTag("cam_geom_box")
                    ) { Text(strings.camGeomBoxBtn, maxLines = 1) }
                }

                if (state.cameraConfig.geometry == ContainerGeometry.CYLINDER) {
                    LabeledMetricSlider(
                        label = strings.camSliderCanDiam,
                        valueText = "${state.cameraConfig.diameterOrDepthMm.roundToInt()} mm",
                        value = state.cameraConfig.diameterOrDepthMm.toFloat(),
                        range = 35f..160f,
                        testTag = "slider_can_diameter",
                        onValueChange = { v -> onUpdateConfig { it.copy(presetId = "custom", diameterOrDepthMm = v.toDouble()) } }
                    )
                    LabeledMetricSlider(
                        label = strings.camSliderCanHeight,
                        valueText = "${state.cameraConfig.heightMm.roundToInt()} mm",
                        value = state.cameraConfig.heightMm.toFloat(),
                        range = 50f..280f,
                        testTag = "slider_can_height",
                        onValueChange = { v -> onUpdateConfig { it.copy(presetId = "custom", heightMm = v.toDouble()) } }
                    )
                    val maxCanPaperHeight = (state.cameraConfig.heightMm - if (state.cameraConfig.heightMm > 60.0) 10.0 else 4.0)
                        .coerceAtLeast(25.0)
                    LabeledMetricSlider(
                        label = strings.camSliderPaperArc,
                        valueText = "${state.cameraConfig.paperArcDegrees.roundToInt()}° (${state.metrics.optimalPaperWidthMm.roundToInt()} mm)",
                        value = state.cameraConfig.paperArcDegrees.toFloat(),
                        range = 140f..315f,
                        testTag = "slider_paper_arc",
                        onValueChange = { v -> onUpdateConfig { it.copy(presetId = "custom", paperArcDegrees = v.toDouble()) } }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${strings.camPaperHeightMaxPrefix}: ${maxCanPaperHeight.roundToInt()} mm)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${state.metrics.optimalPaperHeightMm.roundToInt()} mm",
                                style = MonoMetricMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (state.cameraConfig.cylinderPaperHeightMm != null) {
                                TextButton(
                                    onClick = { onUpdateConfig { it.copy(cylinderPaperHeightMm = null) } },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                ) {
                                    Text(strings.camMaxBtn, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    Slider(
                        value = state.metrics.optimalPaperHeightMm.toFloat().coerceIn(30f, maxCanPaperHeight.toFloat()),
                        onValueChange = { h ->
                            onUpdateConfig { it.copy(cylinderPaperHeightMm = h.roundToInt().toDouble()) }
                        },
                        valueRange = 30f..maxCanPaperHeight.toFloat().coerceAtLeast(35f),
                        modifier = Modifier.testTag("slider_cylinder_paper_height")
                    )
                } else {
                    LabeledMetricSlider(
                        label = strings.camSliderBoxDepth,
                        valueText = "${state.cameraConfig.diameterOrDepthMm.roundToInt()} mm",
                        value = state.cameraConfig.diameterOrDepthMm.toFloat(),
                        range = 20f..250f,
                        testTag = "slider_box_depth",
                        onValueChange = { v -> onUpdateConfig { it.copy(presetId = "custom", diameterOrDepthMm = v.toDouble()) } }
                    )
                    LabeledMetricSlider(
                        label = strings.camSliderBoxWidth,
                        valueText = "${state.cameraConfig.widthMm.roundToInt()} mm",
                        value = state.cameraConfig.widthMm.toFloat(),
                        range = 36f..254f,
                        testTag = "slider_box_width",
                        onValueChange = { v -> onUpdateConfig { it.copy(presetId = "custom", widthMm = v.toDouble()) } }
                    )
                    LabeledMetricSlider(
                        label = strings.camSliderBoxHeight,
                        valueText = "${state.cameraConfig.heightMm.roundToInt()} mm",
                        value = state.cameraConfig.heightMm.toFloat(),
                        range = 24f..203f,
                        testTag = "slider_box_height",
                        onValueChange = { v -> onUpdateConfig { it.copy(presetId = "custom", heightMm = v.toDouble()) } }
                    )
                    LabeledMetricSlider(
                        label = strings.camSliderBoxTargetFov,
                        valueText = "${state.cameraConfig.targetBoxFovDeg.roundToInt()}°",
                        value = state.cameraConfig.targetBoxFovDeg.toFloat(),
                        range = 55f..120f,
                        testTag = "slider_box_target_fov",
                        onValueChange = { v -> onUpdateConfig { it.copy(targetBoxFovDeg = v.toDouble()) } }
                    )
                    OutlinedButton(
                        onClick = onApplyOptimalBoxFocal,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_apply_optimal_box_focal")
                    ) {
                        Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("${strings.camApplyOptimalFocalPrefix} (${state.metrics.optimalFocalLengthMm.roundToInt()} mm)")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                LabeledMetricSlider(
                    label = strings.camSliderPinholeDiam,
                    valueText = "${"%.2f".format(state.cameraConfig.pinholeDiameterMm)} mm (f/${state.metrics.fStop.roundToInt()})",
                    value = state.cameraConfig.pinholeDiameterMm.toFloat(),
                    range = 0.15f..1.10f,
                    testTag = "slider_pinhole_diameter",
                    onValueChange = { v ->
                        onUpdateConfig { it.copy(pinholeDiameterMm = (v * 100).roundToInt() / 100.0) }
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "${strings.camRayleighOptimalPrefix}: ${"%.2f".format(state.metrics.rayleighPinholeMm)} mm",
                            style = MonoMetricSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            state.metrics.needleRecommendation,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    AssistChip(
                        onClick = onApplyRayleighOptimal,
                        label = { Text(strings.camApplyOptimalChip) },
                        leadingIcon = { Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("btn_apply_rayleigh")
                    )
                }
            }
        }
    }

    @Composable
    fun PaperAndBlueprintSection() {
        // Photographic Paper Selector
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
                    Text(strings.camPaperSectionTitle, style = MaterialTheme.typography.titleMedium)
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = DomainLocalizer.paperSurfaceFinish(state.cameraConfig.paperType, activeLang),
                            style = MonoMetricSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PaperType.entries) { paper ->
                        FilterChip(
                            selected = state.cameraConfig.paperType == paper,
                            onClick = { onUpdateConfig { it.copy(paperType = paper) } },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(paper.visualProfile.skyMidColor)
                                        .border(1.dp, paper.visualProfile.trailGlowColor, CircleShape)
                                )
                            },
                            label = { Text(DomainLocalizer.paperDisplayName(paper, activeLang)) },
                            modifier = Modifier.testTag("paper_chip_${paper.name}")
                        )
                    }
                }

                Text(
                    text = "${strings.camIsoEqPrefix} ${state.cameraConfig.paperType.isoEquivalent.roundToInt()} · ${DomainLocalizer.paperSolargraphyNote(state.cameraConfig.paperType, activeLang)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Optimal Paper & Box Focal Blueprint Summary
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Straighten, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.camBlueprintTitle, style = MaterialTheme.typography.titleMedium)
                }
                BlueprintSpecRow(
                    strings.camSpecActiveCut,
                    "${state.metrics.optimalPaperWidthMm.roundToInt()} × ${state.metrics.optimalPaperHeightMm.roundToInt()} mm (${"%.1f".format(state.metrics.optimalPaperWidthMm / 10.0)}×${"%.1f".format(state.metrics.optimalPaperHeightMm / 10.0)} cm)"
                )
                BlueprintSpecRow(strings.camSpecCommercialFormat, state.metrics.nearestStandardPaper)
                BlueprintSpecRow(strings.camSpecOptimalFocal, "${state.metrics.optimalFocalLengthMm.roundToInt()} mm")
                BlueprintSpecRow(strings.camSpecLightCircleFov, "Ø ${state.metrics.circleOfIlluminationMm.roundToInt()} mm · ${state.metrics.horizontalFovDeg.roundToInt()}°×${state.metrics.verticalFovDeg.roundToInt()}°")
                BlueprintSpecRow(
                    if (state.cameraConfig.geometry == ContainerGeometry.FLAT_BOX) strings.camSpecLightFalloffFlat else strings.camSpecLightFalloffCyl,
                    "${state.metrics.edgeIlluminationPercent.roundToInt()}% ${strings.camSpecEdgesSuffix}"
                )
                BlueprintSpecRow(strings.camSpecPinholeBlur, "${"%.2f".format(state.metrics.blurCircleMm)} mm (${strings.camSpecBlurSuffix})")

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                PaperSheetPackingSection(
                    config = state.cameraConfig,
                    activeWidthMm = state.metrics.optimalPaperWidthMm,
                    activeHeightMm = state.metrics.optimalPaperHeightMm,
                    onSelectTargetSheet = { sheet ->
                        onUpdateConfig { it.copy(targetSheet = sheet) }
                    },
                    onApplyCylinderCut = onApplyCylinderPaperCut
                )

                state.metrics.opticalWarning?.let { warning ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(warning, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                        }
                    }
                }
            }
        }

        // Saved Profiles in Local DB
        if (savedCameras.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${strings.camSavedProfilesTitle} (${savedCameras.size})", style = MaterialTheme.typography.titleMedium)
                savedCameras.forEach { saved ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onLoadSavedCamera(saved) }
                            .testTag("saved_cam_${saved.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(saved.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "f=${saved.diameterOrDepthMm.roundToInt()} mm · Ø ${"%.2f".format(saved.pinholeDiameterMm)} mm · ${saved.locationLabel}",
                                    style = MonoMetricSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onDeleteSavedCamera(saved.id) },
                                modifier = Modifier.testTag("delete_saved_cam_${saved.id}")
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = strings.camCdDeleteProfile, tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        // Local JSON Backup & Restore Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
            modifier = Modifier.testTag("card_backup_restore")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(strings.backupCardTitle, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = strings.backupCardDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val stamp = SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(Date())
                            exportBackupLauncher.launch("EstenopoSolar_backup_$stamp.json")
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_backup_export")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.backupExportBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = {
                            importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_backup_import")
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.backupImportBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isLandscapeTwoPane = maxWidth >= 600.dp && maxWidth > maxHeight

        if (isLandscapeTwoPane) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SubTabRow()
                if (selectedSubTab == 0) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.5f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ContainerAndMeasuresSection()
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        Column(
                            modifier = Modifier
                                .weight(0.5f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PaperAndBlueprintSection()
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { showRegisterFieldDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("field_register_btn")
                        ) {
                            Icon(Icons.Default.AddLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.fieldRegisterBtn)
                        }
                        if (deployedCameras.isEmpty()) {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(strings.fieldEmptyTitle, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        strings.fieldEmptyDesc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            deployedCameras.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    pair.forEach { dep ->
                                        Box(modifier = Modifier.weight(1f)) {
                                            DeployedCameraCard(
                                                deployment = dep,
                                                onLoad = { onLoadDeployment(dep) },
                                                onToggleCollected = { onSetDeploymentCollected(dep.id, !dep.isCollected) },
                                                onEdit = { editingDeployment = dep },
                                                onViewOnMap = { onViewDeploymentOnMap(dep) },
                                                onRoute = { launchGeoNavigation(context, dep) },
                                                onPreviewPhoto = { uri -> previewPhotoUri = uri },
                                                onDelete = { onDeleteDeployment(dep.id) }
                                            )
                                        }
                                    }
                                    if (pair.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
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
                SubTabRow()
                if (selectedSubTab == 0) {
                    ContainerAndMeasuresSection()
                    PaperAndBlueprintSection()
                    Spacer(modifier = Modifier.height(12.dp))
                } else {
                    Button(
                        onClick = { showRegisterFieldDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("field_register_btn")
                    ) {
                        Icon(Icons.Default.AddLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.fieldRegisterBtn)
                    }

                    if (deployedCameras.isEmpty()) {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(strings.fieldEmptyTitle, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    strings.fieldEmptyDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        deployedCameras.forEach { dep ->
                            DeployedCameraCard(
                                deployment = dep,
                                onLoad = { onLoadDeployment(dep) },
                                onToggleCollected = { onSetDeploymentCollected(dep.id, !dep.isCollected) },
                                onEdit = { editingDeployment = dep },
                                onViewOnMap = { onViewDeploymentOnMap(dep) },
                                onRoute = { launchGeoNavigation(context, dep) },
                                onPreviewPhoto = { uri -> previewPhotoUri = uri },
                                onDelete = { onDeleteDeployment(dep.id) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text(strings.camSaveDialogTitle) },
            text = {
                OutlinedTextField(
                    value = saveNameInput,
                    onValueChange = { saveNameInput = it },
                    label = { Text(strings.camSaveDialogLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("save_profile_name_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveCameraProfile(saveNameInput)
                        showSaveDialog = false
                    },
                    modifier = Modifier.testTag("confirm_save_profile_btn")
                ) { Text(strings.btnSave) }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text(strings.btnCancel) }
            }
        )
    }

    if (showRegisterFieldDialog) {
        RegisterFieldDeploymentDialog(
            defaultName = state.cameraConfig.name,
            defaultDurationDays = state.window.durationDays,
            locationLabel = state.location.label,
            onCreateTempPhotoUri = onCreateTempPhotoUri,
            onDismiss = { showRegisterFieldDialog = false },
            onConfirm = { spotName, days, remind, notes, spotPhotoUri ->
                onRegisterDeployment(spotName, days, remind, notes, spotPhotoUri)
                showRegisterFieldDialog = false
            }
        )
    }

    editingDeployment?.let { target ->
        EditFieldDeploymentDialog(
            deployment = target,
            onCreateTempPhotoUri = onCreateTempPhotoUri,
            onDismiss = { editingDeployment = null },
            onConfirm = { notes, spotPhotoUri ->
                onUpdateDeploymentDetails(target.id, notes, spotPhotoUri)
                editingDeployment = null
            }
        )
    }

    previewPhotoUri?.let { uriStr ->
        Dialog(onDismissRequest = { previewPhotoUri = null }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Black,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    AsyncImage(
                        model = Uri.parse(uriStr),
                        contentDescription = strings.deploySpotPhotoLabel,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(380.dp)
                            .clickable { previewPhotoUri = null }
                    )
                }
            }
        }
    }
}

@Composable
private fun DeployedCameraCard(
    deployment: DeployedCameraEntity,
    onLoad: () -> Unit,
    onToggleCollected: () -> Unit,
    onEdit: () -> Unit,
    onViewOnMap: () -> Unit,
    onRoute: () -> Unit,
    onPreviewPhoto: (String) -> Unit,
    onDelete: () -> Unit
) {
    val activeLang = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    val dateFormat = remember(activeLang) { SimpleDateFormat("dd MMM yyyy", activeLang.toJavaLocale()) }
    val now = System.currentTimeMillis()
    val millisRemaining = deployment.pickupAtMillis - now
    val daysRemaining = kotlin.math.ceil(millisRemaining / 86_400_000.0).toInt()
    val isReady = !deployment.isCollected && millisRemaining <= 0L

    val statusText = when {
        deployment.isCollected -> strings.fieldStatusCollected
        isReady -> strings.fieldStatusReady
        daysRemaining == 1 -> strings.fieldStatusTomorrow
        else -> strings.fieldStatusDaysLeft(daysRemaining)
    }
    val statusContainer = when {
        deployment.isCollected -> MaterialTheme.colorScheme.surfaceContainerHighest
        isReady -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val statusContent = when {
        deployment.isCollected -> MaterialTheme.colorScheme.onSurfaceVariant
        isReady -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(
            width = 1.dp,
            color = if (isReady) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("deployed_card_${deployment.id}")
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = deployment.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = deployment.locationLabel,
                        style = MonoMetricSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusContainer
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusContent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "${strings.fieldInstalledPrefix}: ${dateFormat.format(Date(deployment.installedAtMillis))} · ${strings.fieldPickupPrefix}: ${dateFormat.format(Date(deployment.pickupAtMillis))}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "f=${deployment.diameterOrDepthMm.roundToInt()}mm · ${deployment.azimuthDeg.roundToInt()}° ${compassShortLabel(deployment.azimuthDeg, strings)} · ${strings.tiltShort} ${deployment.tiltDeg.roundToInt()}°",
                    style = MonoMetricSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                if (deployment.reminderEnabled && !deployment.isCollected) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = strings.cdReminderActive,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (deployment.spotPhotoUri.isNotBlank()) {
                    AsyncImage(
                        model = Uri.parse(deployment.spotPhotoUri),
                        contentDescription = strings.deploySpotPhotoLabel,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                            .clickable { onPreviewPhoto(deployment.spotPhotoUri) }
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (deployment.notes.isNotBlank()) {
                        Text(
                            text = deployment.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onEdit,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("deployed_edit_${deployment.id}")
                        ) {
                            Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.fieldBtnEditNotes)
                        }
                        TextButton(
                            onClick = onViewOnMap,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("deployed_map_${deployment.id}")
                        ) {
                            Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.fieldBtnViewMap)
                        }
                        TextButton(
                            onClick = onRoute,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("deployed_route_${deployment.id}")
                        ) {
                            Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.fieldBtnRoute)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onLoad,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("deployed_load_${deployment.id}")
                ) {
                    Text(strings.fieldBtnLoad)
                }
                FilterChip(
                    selected = deployment.isCollected,
                    onClick = onToggleCollected,
                    leadingIcon = {
                        Icon(
                            imageVector = if (deployment.isCollected) Icons.Default.Replay else Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(if (deployment.isCollected) strings.fieldBtnReactivate else strings.fieldBtnCollected) },
                    modifier = Modifier.testTag("deployed_collect_${deployment.id}")
                )
                Spacer(modifier = Modifier.weight(1f))
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("deployed_delete_${deployment.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = strings.cdDeleteFieldCam,
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun PresetContainerCard(
    preset: ContainerPreset,
    selected: Boolean,
    onClick: () -> Unit
) {
    val activeLang = LocalAppLanguage.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        ),
        modifier = Modifier
            .width(156.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("preset_card_${preset.id}")
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Icon(
                imageVector = if (preset.geometry == ContainerGeometry.CYLINDER) Icons.Default.LocalDrink else Icons.Default.Inventory2,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else SolarAmber,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = DomainLocalizer.containerPresetName(preset.id, preset.name, activeLang),
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = DomainLocalizer.containerPresetSubtitle(preset.id, preset.subtitle, activeLang),
                style = MaterialTheme.typography.bodySmall,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LabeledMetricSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    testTag: String,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(valueText, style = MonoMetricMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun BlueprintSpecRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.45f))
        Text(value, style = MonoMetricSmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(0.55f))
    }
}

@Composable
private fun PaperSheetPackingSection(
    config: CameraConfig,
    activeWidthMm: Double,
    activeHeightMm: Double,
    onSelectTargetSheet: (StandardDarkroomSheet) -> Unit,
    onApplyCylinderCut: (widthMm: Double, heightMm: Double, label: String) -> Unit
) {
    val activeLang = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    val selectedSheet = config.targetSheet
    val sheetLabel = DomainLocalizer.standardSheetLabel(selectedSheet, activeLang)
    val cutPresets = remember(config.geometry, config.diameterOrDepthMm, config.heightMm, selectedSheet, activeLang) {
        if (config.geometry == ContainerGeometry.CYLINDER) {
            OpticsLocalizer.buildCylinderCutPresets(config, activeLang)
        } else {
            emptyList()
        }
    }
    val packing = remember(selectedSheet, activeWidthMm, activeHeightMm, activeLang) {
        OpticsLocalizer.localizeSheetPacking(
            PinholeOpticsEngine.calculateSheetPacking(
                sheet = selectedSheet,
                cutWidthMm = activeWidthMm,
                cutHeightMm = activeHeightMm
            ),
            activeLang
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (cutPresets.isNotEmpty()) {
            Text(
                text = "${strings.camCutPresetsTitlePrefix} $sheetLabel",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(cutPresets, key = { it.id }) { preset ->
                    val isSelected = kotlin.math.abs(activeWidthMm - preset.widthMm) <= 3.0 &&
                        kotlin.math.abs(activeHeightMm - preset.heightMm) <= 3.0
                    FilterChip(
                        selected = isSelected,
                        onClick = { onApplyCylinderCut(preset.widthMm, preset.heightMm, preset.title) },
                        label = { Text(preset.title) },
                        modifier = Modifier.testTag("cut_preset_${preset.id}")
                    )
                }
            }
            val selectedCutNote = cutPresets.firstOrNull { preset ->
                kotlin.math.abs(activeWidthMm - preset.widthMm) <= 3.0 &&
                    kotlin.math.abs(activeHeightMm - preset.heightMm) <= 3.0
            }?.note
            if (selectedCutNote != null) {
                Text(
                    text = selectedCutNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "${strings.camMySheetPrefix} (${selectedSheet.widthMm.roundToInt()}×${selectedSheet.heightMm.roundToInt()} mm)",
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = "${packing.piecesPerSheet} ${strings.camPhotosWord} · ${packing.utilizationPercent}% ${strings.camUsageWord}",
                style = MonoMetricSmall,
                color = if (packing.piecesPerSheet >= 2 && packing.wastePercent <= 25) SolarAmber else MaterialTheme.colorScheme.secondary
            )
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(StandardDarkroomSheet.entries) { sheet ->
                FilterChip(
                    selected = selectedSheet == sheet,
                    onClick = { onSelectTargetSheet(sheet) },
                    label = { Text(DomainLocalizer.standardSheetLabel(sheet, activeLang)) },
                    modifier = Modifier.testTag("sheet_chip_${sheet.name}")
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SheetPackingCanvas(
                    packing = packing,
                    modifier = Modifier
                        .width(116.dp)
                        .height(82.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "$sheetLabel · ${packing.piecesPerSheet} ${strings.camCutsWord} (${"%.1f".format(activeWidthMm / 10.0)}×${"%.1f".format(activeHeightMm / 10.0)} cm)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = packing.offcutDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val zeroWastePreset = cutPresets.firstOrNull { it.id == "half_sheet_a" }
                    if (zeroWastePreset != null && packing.piecesPerSheet < 2 && config.geometry == ContainerGeometry.CYLINDER) {
                        OutlinedButton(
                            onClick = {
                                onApplyCylinderCut(zeroWastePreset.widthMm, zeroWastePreset.heightMm, zeroWastePreset.title)
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("btn_optimize_zero_waste")
                        ) {
                            Text(strings.camOptimizeZeroWasteBtn, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetPackingCanvas(
    packing: SheetPackingResult,
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val sw = packing.sheet.heightMm.toFloat() // draw landscape for compact aspect
        val sh = packing.sheet.widthMm.toFloat()
        val scale = minOf((size.width - 8f) / sw, (size.height - 8f) / sh)
        val drawW = sw * scale
        val drawH = sh * scale
        val ox = (size.width - drawW) / 2f
        val oy = (size.height - drawH) / 2f

        // Base sheet (waste area background)
        drawRect(
            color = Color(0xFF1F2937),
            topLeft = androidx.compose.ui.geometry.Offset(ox, oy),
            size = androidx.compose.ui.geometry.Size(drawW, drawH)
        )
        drawRect(
            color = Color(0xFF64748B),
            topLeft = androidx.compose.ui.geometry.Offset(ox, oy),
            size = androidx.compose.ui.geometry.Size(drawW, drawH),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f)
        )

        // Note: sheet was drawn landscape (heightMm horizontally, widthMm vertically)
        val pw = packing.pieceHeightMm.toFloat() * scale
        val ph = packing.pieceWidthMm.toFloat() * scale
        for (r in 0 until packing.cols) {
            for (c in 0 until packing.rows) {
                val px = ox + c * pw
                val py = oy + r * ph
                drawRect(
                    color = Color(0xFFF3E7D3),
                    topLeft = androidx.compose.ui.geometry.Offset(px + 1.5f, py + 1.5f),
                    size = androidx.compose.ui.geometry.Size((pw - 3f).coerceAtLeast(2f), (ph - 3f).coerceAtLeast(2f))
                )
                drawRect(
                    color = Color(0xFFF5A623),
                    topLeft = androidx.compose.ui.geometry.Offset(px + 1.5f, py + 1.5f),
                    size = androidx.compose.ui.geometry.Size((pw - 3f).coerceAtLeast(2f), (ph - 3f).coerceAtLeast(2f)),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6f)
                )
            }
        }
    }
}
