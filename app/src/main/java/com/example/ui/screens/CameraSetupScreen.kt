package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DeployedCameraEntity
import com.example.data.SavedCameraEntity
import com.example.domain.CameraConfig
import com.example.domain.ContainerGeometry
import com.example.domain.ContainerPreset
import com.example.domain.PaperType
import com.example.domain.StandardContainerPresets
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
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun CameraSetupScreen(
    state: EstenopoUiState,
    savedCameras: List<SavedCameraEntity>,
    deployedCameras: List<DeployedCameraEntity>,
    onSelectPreset: (ContainerPreset) -> Unit,
    onUpdateConfig: ((CameraConfig) -> CameraConfig) -> Unit,
    onApplyRayleighOptimal: () -> Unit,
    onApplyOptimalBoxFocal: () -> Unit,
    onSaveCameraProfile: (String) -> Unit,
    onLoadSavedCamera: (SavedCameraEntity) -> Unit,
    onDeleteSavedCamera: (Int) -> Unit,
    onRegisterDeployment: (spotName: String, durationDays: Int, scheduleReminder: Boolean, notes: String) -> Unit,
    onLoadDeployment: (DeployedCameraEntity) -> Unit,
    onSetDeploymentCollected: (Int, Boolean) -> Unit,
    onDeleteDeployment: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSubTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Diseño óptico, 1 = En campo
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveNameInput by remember { mutableStateOf(state.cameraConfig.name) }
    var showRegisterFieldDialog by remember { mutableStateOf(false) }
    val activeFieldCount = remember(deployedCameras) { deployedCameras.count { !it.isCollected } }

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
            // Top mode pill: Diseño óptico | En campo (N)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedSubTab == 0,
                    onClick = { selectedSubTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    modifier = Modifier.testTag("cam_subtab_design")
                ) {
                    Text("Diseño óptico")
                }
                SegmentedButton(
                    selected = selectedSubTab == 1,
                    onClick = { selectedSubTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    modifier = Modifier.testTag("cam_subtab_field")
                ) {
                    Text("En campo ($activeFieldCount)")
                }
            }

            if (selectedSubTab == 0) {
                // 1. Common Container Presets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Contenedor", style = MaterialTheme.typography.titleMedium)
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
                    Text("Guardar perfil")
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

            // 2. Compact Live Optical Diagram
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
                        "CORTE ÓPTICO · ${state.cameraConfig.geometry.label.uppercase()}",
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

            // 3. Dimensions & Pinhole Card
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
                        Text("Medidas y estenopo", style = MaterialTheme.typography.titleMedium)
                    }

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = state.cameraConfig.geometry == ContainerGeometry.CYLINDER,
                            onClick = {
                                onUpdateConfig { it.copy(presetId = "custom", geometry = ContainerGeometry.CYLINDER) }
                            },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                            modifier = Modifier.testTag("cam_geom_cylinder")
                        ) { Text("Cilíndrica (Lata)") }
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
                        ) { Text("Caja plana") }
                    }

                    if (state.cameraConfig.geometry == ContainerGeometry.CYLINDER) {
                        LabeledMetricSlider(
                            label = "Diámetro interno (Focal f)",
                            valueText = "${state.cameraConfig.diameterOrDepthMm.roundToInt()} mm",
                            value = state.cameraConfig.diameterOrDepthMm.toFloat(),
                            range = 35f..160f,
                            testTag = "slider_can_diameter",
                            onValueChange = { v -> onUpdateConfig { it.copy(presetId = "custom", diameterOrDepthMm = v.toDouble()) } }
                        )
                        LabeledMetricSlider(
                            label = "Altura del contenedor",
                            valueText = "${state.cameraConfig.heightMm.roundToInt()} mm",
                            value = state.cameraConfig.heightMm.toFloat(),
                            range = 50f..280f,
                            testTag = "slider_can_height",
                            onValueChange = { v -> onUpdateConfig { it.copy(presetId = "custom", heightMm = v.toDouble()) } }
                        )
                        LabeledMetricSlider(
                            label = "Arco del papel",
                            valueText = "${state.cameraConfig.paperArcDegrees.roundToInt()}°",
                            value = state.cameraConfig.paperArcDegrees.toFloat(),
                            range = 140f..315f,
                            testTag = "slider_paper_arc",
                            onValueChange = { v -> onUpdateConfig { it.copy(presetId = "custom", paperArcDegrees = v.toDouble()) } }
                        )
                    } else {
                        LabeledMetricSlider(
                            label = "Profundidad caja (Focal f)",
                            valueText = "${state.cameraConfig.diameterOrDepthMm.roundToInt()} mm",
                            value = state.cameraConfig.diameterOrDepthMm.toFloat(),
                            range = 20f..250f,
                            testTag = "slider_box_depth",
                            onValueChange = { v -> onUpdateConfig { it.copy(presetId = "custom", diameterOrDepthMm = v.toDouble()) } }
                        )
                        LabeledMetricSlider(
                            label = "Ancho del papel",
                            valueText = "${state.cameraConfig.widthMm.roundToInt()} mm",
                            value = state.cameraConfig.widthMm.toFloat(),
                            range = 36f..254f,
                            testTag = "slider_box_width",
                            onValueChange = { v -> onUpdateConfig { it.copy(presetId = "custom", widthMm = v.toDouble()) } }
                        )
                        LabeledMetricSlider(
                            label = "Alto del papel",
                            valueText = "${state.cameraConfig.heightMm.roundToInt()} mm",
                            value = state.cameraConfig.heightMm.toFloat(),
                            range = 24f..203f,
                            testTag = "slider_box_height",
                            onValueChange = { v -> onUpdateConfig { it.copy(presetId = "custom", heightMm = v.toDouble()) } }
                        )
                        LabeledMetricSlider(
                            label = "FOV objetivo (focal óptima)",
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
                            Text("Aplicar focal óptima (${state.metrics.optimalFocalLengthMm.roundToInt()} mm)")
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                    LabeledMetricSlider(
                        label = "Diámetro del estenopo",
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
                                "Óptimo Rayleigh: ${"%.2f".format(state.metrics.rayleighPinholeMm)} mm",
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
                            label = { Text("Aplicar óptimo") },
                            leadingIcon = { Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("btn_apply_rayleigh")
                        )
                    }
                }
            }

            // 4. Photographic Paper Selector (includes Fomaspeed Pan N 312 RC)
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
                        Text("Papel fotográfico / Emulsión", style = MaterialTheme.typography.titleMedium)
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = state.cameraConfig.paperType.visualProfile.surfaceFinish,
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
                                label = { Text(paper.displayName) },
                                modifier = Modifier.testTag("paper_chip_${paper.name}")
                            )
                        }
                    }

                    Text(
                        text = "ISO eq. ${state.cameraConfig.paperType.isoEquivalent.roundToInt()} · ${state.cameraConfig.paperType.solargraphyNote}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 5. Optimal Paper & Box Focal Blueprint Summary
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
                        Text("Dimensiones óptimas calculadas", style = MaterialTheme.typography.titleMedium)
                    }
                    BlueprintSpecRow(
                        "Corte óptimo de papel",
                        "${state.metrics.optimalPaperWidthMm.roundToInt()} × ${state.metrics.optimalPaperHeightMm.roundToInt()} mm"
                    )
                    BlueprintSpecRow("Formato comercial", state.metrics.nearestStandardPaper)
                    BlueprintSpecRow("Focal óptima", "${state.metrics.optimalFocalLengthMm.roundToInt()} mm")
                    BlueprintSpecRow("Círculo de luz / FOV", "Ø ${state.metrics.circleOfIlluminationMm.roundToInt()} mm · ${state.metrics.horizontalFovDeg.roundToInt()}°×${state.metrics.verticalFovDeg.roundToInt()}°")
                    BlueprintSpecRow(
                        if (state.cameraConfig.geometry == ContainerGeometry.FLAT_BOX) "Caída luz (cos⁴θ)" else "Caída luz (cos²θ)",
                        "${state.metrics.edgeIlluminationPercent.roundToInt()}% en extremos"
                    )
                    BlueprintSpecRow("Desenfoque estenopo", "${"%.2f".format(state.metrics.blurCircleMm)} mm (geom. + difracción)")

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

            // 6. Saved Profiles in Local DB
            if (savedCameras.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Perfiles guardados (${savedCameras.size})", style = MaterialTheme.typography.titleMedium)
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
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Eliminar perfil", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            } else {
                // En campo tab: Deployed Field Cameras + Pickup Reminders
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
                    Text("Registrar cámara actual en campo")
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
                            Text("Sin cámaras desplegadas aún", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Registra dónde dejas cada lata o caja, su acimut/inclinación y programa una notificación local para recordar cuándo volver a recogerla.",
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
                            onDelete = { onDeleteDeployment(dep.id) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Guardar perfil de cámara") },
            text = {
                OutlinedTextField(
                    value = saveNameInput,
                    onValueChange = { saveNameInput = it },
                    label = { Text("Nombre del perfil") },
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
                ) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancelar") }
            }
        )
    }

    if (showRegisterFieldDialog) {
        RegisterFieldDeploymentDialog(
            defaultName = state.cameraConfig.name,
            defaultDurationDays = state.window.durationDays,
            locationLabel = state.location.label,
            onDismiss = { showRegisterFieldDialog = false },
            onConfirm = { spotName, days, remind, notes ->
                onRegisterDeployment(spotName, days, remind, notes)
                showRegisterFieldDialog = false
            }
        )
    }
}

@Composable
private fun DeployedCameraCard(
    deployment: DeployedCameraEntity,
    onLoad: () -> Unit,
    onToggleCollected: () -> Unit,
    onDelete: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale("es", "ES")) }
    val now = System.currentTimeMillis()
    val millisRemaining = deployment.pickupAtMillis - now
    val daysRemaining = kotlin.math.ceil(millisRemaining / 86_400_000.0).toInt()
    val isReady = !deployment.isCollected && millisRemaining <= 0L

    val statusText = when {
        deployment.isCollected -> "Recogida"
        isReady -> "¡Lista para recoger!"
        daysRemaining == 1 -> "Recoger mañana"
        else -> "Faltan $daysRemaining días"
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
                text = "Instalada: ${dateFormat.format(Date(deployment.installedAtMillis))} · Recogida: ${dateFormat.format(Date(deployment.pickupAtMillis))}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "f=${deployment.diameterOrDepthMm.roundToInt()}mm · ${deployment.azimuthDeg.roundToInt()}° ${compassShortLabel(deployment.azimuthDeg)} · tilt ${deployment.tiltDeg.roundToInt()}°",
                    style = MonoMetricSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                if (deployment.reminderEnabled && !deployment.isCollected) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = "Recordatorio activo",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (deployment.notes.isNotBlank()) {
                Text(
                    text = deployment.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                    Text("Cargar")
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
                    label = { Text(if (deployment.isCollected) "Reactivar" else "Recogida") },
                    modifier = Modifier.testTag("deployed_collect_${deployment.id}")
                )
                Spacer(modifier = Modifier.weight(1f))
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("deployed_delete_${deployment.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Eliminar cámara en campo",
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
                text = preset.name,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = preset.subtitle,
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
