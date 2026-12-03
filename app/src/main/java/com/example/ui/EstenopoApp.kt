package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.SolarAstronomyEngine
import com.example.ui.screens.CameraSetupScreen
import com.example.ui.screens.ExposureDatabaseScreen
import com.example.ui.screens.MapLocationScreen
import com.example.ui.screens.SimulatorScreen
import com.example.ui.theme.MonoMetricSmall
import com.example.viewmodel.AppTab
import com.example.viewmodel.EstenopoViewModel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class NavItemSpec(
    val tab: AppTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val navItems = listOf(
    NavItemSpec(AppTab.SIMULATOR, "Simulador", Icons.Filled.WbSunny, Icons.Outlined.WbSunny, "nav_simulator"),
    NavItemSpec(AppTab.CAMERA, "Cámara", Icons.Filled.CameraAlt, Icons.Outlined.CameraAlt, "nav_camera"),
    NavItemSpec(AppTab.MAP, "Mapa", Icons.Filled.Map, Icons.Outlined.Map, "nav_map"),
    NavItemSpec(AppTab.EXPOSURES, "Exposiciones", Icons.AutoMirrored.Filled.MenuBook, Icons.AutoMirrored.Outlined.MenuBook, "nav_exposures")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EstenopoApp(viewModel: EstenopoViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isDarkTheme by viewModel.isDarkTheme.collectAsStateWithLifecycle()
    val googleMapsApiKey by viewModel.googleMapsApiKey.collectAsStateWithLifecycle()
    val exposurePresets by viewModel.exposurePresets.collectAsStateWithLifecycle()
    val savedCameras by viewModel.savedCameras.collectAsStateWithLifecycle()
    val deployedCameras by viewModel.deployedCameras.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showPdfSheet by remember { mutableStateOf(false) }

    BackHandler(enabled = state.activeTab != AppTab.SIMULATOR) {
        viewModel.selectTab(AppTab.SIMULATOR)
    }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            viewModel.exportPdfToUri(uri)
        }
    }

    val topTitle = when (state.activeTab) {
        AppTab.SIMULATOR -> "Estenopo Solar"
        AppTab.CAMERA -> "Cámara y Óptica"
        AppTab.MAP -> "Mapa y GPS"
        AppTab.EXPOSURES -> "Exposiciones"
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(text = topTitle, style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "${state.cameraConfig.name} · ${state.location.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showPdfSheet = true },
                            modifier = Modifier.testTag("topbar_pdf_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf,
                                contentDescription = "Exportar informe PDF",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { viewModel.toggleTheme() },
                            modifier = Modifier.testTag("topbar_theme_toggle")
                        ) {
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = "Cambiar modo oscuro o claro"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        navItems.forEach { item ->
                            val selected = state.activeTab == item.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        navItems.forEach { item ->
                            val selected = state.activeTab == item.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                when (state.activeTab) {
                    AppTab.SIMULATOR -> SimulatorScreen(
                        state = state,
                        onAzimuthChange = { az -> viewModel.updateCameraConfig { it.copy(azimuthDeg = az) } },
                        onTiltChange = { tilt -> viewModel.updateCameraConfig { it.copy(tiltDeg = tilt) } },
                        onAutoOrient = { viewModel.autoOrientCameraForLocation() },
                        onSelectWindowType = { viewModel.selectAstronomicalWindowType(it) },
                        onApplyStartPreset = { viewModel.applyStartBoundaryPreset(it) },
                        onApplyEndPreset = { viewModel.applyEndBoundaryPreset(it) },
                        onApplyEndOffset = { viewModel.applyEndDurationOffset(it) },
                        onUpdateAtmosphere = { viewModel.updateAtmosphere(it) },
                        onSetManualCloudCover = { viewModel.setManualCloudCover(it) },
                        onEstimateHistoricalClimate = { viewModel.estimateHistoricalClimate() },
                        onUpdateHorizonProfile = { viewModel.updateHorizonProfile(it) },
                        onSunRayChange = { enabled, day, hour -> viewModel.updateSunRayScrubber(enabled, day, hour) },
                        onCreateTempPhotoUri = { viewModel.createTempPhotoUri() },
                        onPhotoSelected = { uri -> viewModel.loadPhotoWithExif(uri) },
                        onUpdatePhotoOverlay = { transform -> viewModel.updatePhotoOverlay(transform) },
                        onApplyExifGps = { viewModel.applyExifGpsToLocation() },
                        onSyncSimulatorToPhotoOrientation = { viewModel.syncSimulatorToPhotoOrientation() },
                        onClearPhotoOverlay = { viewModel.clearPhotoOverlay() },
                        onRegisterDeployment = { spot, days, remind, notes ->
                            viewModel.registerFieldDeployment(spot, days, remind, notes)
                        },
                        onOpenPdfExport = { showPdfSheet = true },
                        modifier = Modifier.weight(1f)
                    )
                    AppTab.CAMERA -> CameraSetupScreen(
                        state = state,
                        savedCameras = savedCameras,
                        deployedCameras = deployedCameras,
                        onSelectPreset = { viewModel.selectContainerPreset(it) },
                        onUpdateConfig = { viewModel.updateCameraConfig(it) },
                        onApplyCylinderPaperCut = { w, h, title -> viewModel.applyCylinderPaperCut(w, h, title) },
                        onApplyRayleighOptimal = { viewModel.applyRayleighOptimalPinhole() },
                        onApplyOptimalBoxFocal = { viewModel.applyOptimalBoxFocalLength() },
                        onSaveCameraProfile = { viewModel.saveCurrentCameraProfile(it) },
                        onLoadSavedCamera = { viewModel.loadSavedCamera(it) },
                        onDeleteSavedCamera = { viewModel.deleteSavedCamera(it) },
                        onRegisterDeployment = { spot, days, remind, notes ->
                            viewModel.registerFieldDeployment(spot, days, remind, notes)
                        },
                        onLoadDeployment = { viewModel.loadDeploymentToSimulator(it) },
                        onSetDeploymentCollected = { id, collected -> viewModel.setDeploymentCollected(id, collected) },
                        onDeleteDeployment = { viewModel.deleteDeployment(it) },
                        modifier = Modifier.weight(1f)
                    )
                    AppTab.MAP -> MapLocationScreen(
                        state = state,
                        isDarkTheme = isDarkTheme,
                        googleMapsApiKey = googleMapsApiKey,
                        onSaveGoogleMapsApiKey = { viewModel.saveGoogleMapsApiKey(it) },
                        onClearGoogleMapsApiKey = { viewModel.clearGoogleMapsApiKey() },
                        onMapCoordinatePicked = { lat, lon ->
                            viewModel.updateLocation(lat, lon, autoOrient = false)
                        },
                        onRequestGps = { viewModel.requestGpsLocation() },
                        onPermissionDenied = { viewModel.notifyLocationPermissionDenied() },
                        onAutoOrient = { viewModel.autoOrientCameraForLocation() },
                        modifier = Modifier.weight(1f)
                    )
                    AppTab.EXPOSURES -> ExposureDatabaseScreen(
                        state = state,
                        exposurePresets = exposurePresets,
                        onSelectWindowType = { viewModel.selectAstronomicalWindowType(it) },
                        onApplyStartPreset = { viewModel.applyStartBoundaryPreset(it) },
                        onApplyEndPreset = { viewModel.applyEndBoundaryPreset(it) },
                        onApplyEndOffset = { viewModel.applyEndDurationOffset(it) },
                        onSelectYear = { viewModel.setWindowYear(it) },
                        onCustomRangeChange = { s, e -> viewModel.setCustomWindowRange(s, e) },
                        onSelectCategory = { viewModel.setExposureCategoryFilter(it) },
                        onSearchChange = { viewModel.setExposureSearchQuery(it) },
                        onApplyPreset = { viewModel.applyExposurePresetToSimulator(it) },
                        onAddCustomExposure = { title, cat, sDay, eDay, fStop, paper, notes ->
                            viewModel.addCustomExposurePreset(title, cat, sDay, eDay, fStop, paper, notes)
                        },
                        onDeleteCustomExposure = { viewModel.deleteCustomExposure(it) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (showPdfSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPdfSheet = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.PictureAsPdf,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Exportar Ficha Técnica PDF", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "2 páginas A4: ficha solar + plantilla 1:1 y cuña plegable",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("• ${state.cameraConfig.name} · ${state.cameraConfig.paperType.shortName}", style = MonoMetricSmall)
                        Text("• f=${state.metrics.focalLengthMm.roundToInt()} mm · Ø ${"%.2f".format(state.cameraConfig.pinholeDiameterMm)} mm (f/${state.metrics.fStop.roundToInt()})", style = MonoMetricSmall)
                        Text("• Papel: ${state.metrics.optimalPaperWidthMm.roundToInt()} × ${state.metrics.optimalPaperHeightMm.roundToInt()} mm", style = MonoMetricSmall)
                        Text("• GPS: ${state.location.label}", style = MonoMetricSmall)
                        Text(
                            "• Toma: ${SolarAstronomyEngine.formatDayOfYear(state.window.startDayOfYear)} – ${SolarAstronomyEngine.formatDayOfYear(state.window.endDayOfYear)} (${state.window.durationDays} días)",
                            style = MonoMetricSmall
                        )
                    }
                }

                Button(
                    onClick = {
                        val safeName = state.cameraConfig.name
                            .replace(Regex("[^A-Za-z0-9]+"), "_")
                            .trim('_')
                            .take(24)
                        showPdfSheet = false
                        createPdfLauncher.launch("EstenopoSolar_$safeName.pdf")
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("pdf_save_device_btn")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Guardar PDF en el dispositivo")
                }

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val pdfFile = viewModel.generateShareablePdf()
                            showPdfSheet = false
                            if (pdfFile != null) {
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    pdfFile
                                )
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/pdf"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    putExtra(Intent.EXTRA_SUBJECT, "Ficha Técnica Estenopo Solar · ${state.cameraConfig.name}")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Compartir PDF"))
                            } else {
                                viewModel.postSnackbar("No se pudo generar el PDF")
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("pdf_share_btn")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Compartir / Abrir PDF")
                }

                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}
