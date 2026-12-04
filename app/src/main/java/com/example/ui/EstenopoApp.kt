package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.i18n.AppLanguage
import com.example.i18n.AppStrings
import com.example.i18n.DomainLocalizer
import com.example.i18n.LocalAppLanguage
import com.example.i18n.LocalAppStrings
import com.example.i18n.ViewModelMessages
import com.example.i18n.stringsFor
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

private fun buildNavItems(strings: AppStrings): List<NavItemSpec> = listOf(
    NavItemSpec(AppTab.SIMULATOR, strings.navSimulator, Icons.Filled.WbSunny, Icons.Outlined.WbSunny, "nav_simulator"),
    NavItemSpec(AppTab.CAMERA, strings.navCamera, Icons.Filled.CameraAlt, Icons.Outlined.CameraAlt, "nav_camera"),
    NavItemSpec(AppTab.MAP, strings.navMap, Icons.Filled.Map, Icons.Outlined.Map, "nav_map"),
    NavItemSpec(AppTab.EXPOSURES, strings.navExposures, Icons.AutoMirrored.Filled.MenuBook, Icons.AutoMirrored.Outlined.MenuBook, "nav_exposures")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EstenopoApp(viewModel: EstenopoViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isDarkTheme by viewModel.isDarkTheme.collectAsStateWithLifecycle()
    val appLanguage by viewModel.appLanguage.collectAsStateWithLifecycle()
    val googleMapsApiKey by viewModel.googleMapsApiKey.collectAsStateWithLifecycle()
    val exposurePresets by viewModel.exposurePresets.collectAsStateWithLifecycle()
    val savedCameras by viewModel.savedCameras.collectAsStateWithLifecycle()
    val deployedCameras by viewModel.deployedCameras.collectAsStateWithLifecycle()

    val activeLang = AppLanguage.resolve(appLanguage)
    val strings = remember(activeLang) { stringsFor(activeLang) }
    val navItems = remember(strings) { buildNavItems(strings) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showPdfSheet by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var openFieldTabNonce by remember { mutableIntStateOf(0) }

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
        AppTab.SIMULATOR -> strings.appBrandName
        AppTab.CAMERA -> strings.topTitleCamera
        AppTab.MAP -> strings.topTitleMap
        AppTab.EXPOSURES -> strings.topTitleExposures
    }

    CompositionLocalProvider(
        LocalAppLanguage provides activeLang,
        LocalAppStrings provides strings
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp
            val isCompactLandscape = maxWidth > maxHeight && maxHeight < 520.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        expandedHeight = if (isCompactLandscape) 46.dp else TopAppBarDefaults.TopAppBarExpandedHeight,
                        title = {
                            if (isCompactLandscape) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(text = topTitle, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "· ${state.cameraConfig.name} · ${state.location.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            } else {
                                Column {
                                    Text(text = topTitle, style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        text = "${state.cameraConfig.name} · ${state.location.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { showLanguageDialog = true },
                                modifier = Modifier.testTag("topbar_language_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Language,
                                    contentDescription = strings.cdLanguageSelector
                                )
                            }
                            IconButton(
                                onClick = { showPdfSheet = true },
                                modifier = Modifier.testTag("topbar_pdf_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = strings.cdExportPdf,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = { viewModel.toggleTheme() },
                                modifier = Modifier.testTag("topbar_theme_toggle")
                            ) {
                                Icon(
                                    imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                    contentDescription = strings.cdToggleTheme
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
                            modifier = Modifier
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                        ) {
                            Spacer(modifier = Modifier.height(if (isCompactLandscape) 4.dp else 12.dp))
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
                            onOpenExposuresTab = { viewModel.selectTab(AppTab.EXPOSURES) },
                            onUpdateAtmosphere = { viewModel.updateAtmosphere(it) },
                            onSetManualCloudCover = { viewModel.setManualCloudCover(it) },
                            onEstimateHistoricalClimate = { viewModel.estimateHistoricalClimate() },
                            onUpdateHorizonProfile = { viewModel.updateHorizonProfile(it) },
                            onCalibrateHorizonFromPhoto = { pts -> viewModel.calibrateHorizonFromPhotoPoints(pts) },
                            onSunRayChange = { enabled, day, hour -> viewModel.updateSunRayScrubber(enabled, day, hour) },
                            onCreateTempPhotoUri = { viewModel.createTempPhotoUri() },
                            onPhotoSelected = { uri -> viewModel.loadPhotoWithExif(uri) },
                            onUpdatePhotoOverlay = { transform -> viewModel.updatePhotoOverlay(transform) },
                            onApplyExifGps = { viewModel.applyExifGpsToLocation() },
                            onSyncSimulatorToPhotoOrientation = { viewModel.syncSimulatorToPhotoOrientation() },
                            onClearPhotoOverlay = { viewModel.clearPhotoOverlay() },
                            onRegisterDeployment = { spot, days, remind, notes, spotPhotoUri ->
                                viewModel.registerFieldDeployment(spot, days, remind, notes, spotPhotoUri)
                            },
                            onOpenPdfExport = { showPdfSheet = true },
                            onToggleNegativePaper = { viewModel.toggleNegativePaper() },
                            onSelectViewMode3D = { viewModel.setViewMode3D(it) },
                            onRenderVisualizationBitmap = { mode, neg, vm3d, glBmp ->
                                viewModel.renderVisualizationBitmap(mode, neg, vm3d, glBmp)
                            },
                            onSaveBitmapToGallery = { bmp, mode ->
                                viewModel.saveBitmapToGallery(bmp, mode)
                            },
                            onSaveBitmapToUri = { uri, bmp, cb ->
                                viewModel.saveBitmapToUri(uri, bmp, cb)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        AppTab.CAMERA -> CameraSetupScreen(
                            state = state,
                            savedCameras = savedCameras,
                            deployedCameras = deployedCameras,
                            openFieldTabNonce = openFieldTabNonce,
                            onSelectPreset = { viewModel.selectContainerPreset(it) },
                            onUpdateConfig = { viewModel.updateCameraConfig(it) },
                            onApplyCylinderPaperCut = { w, h, title -> viewModel.applyCylinderPaperCut(w, h, title) },
                            onApplyRayleighOptimal = { viewModel.applyRayleighOptimalPinhole() },
                            onApplyOptimalBoxFocal = { viewModel.applyOptimalBoxFocalLength() },
                            onSaveCameraProfile = { viewModel.saveCurrentCameraProfile(it) },
                            onLoadSavedCamera = { viewModel.loadSavedCamera(it) },
                            onDeleteSavedCamera = { viewModel.deleteSavedCamera(it) },
                            onCreateTempPhotoUri = { viewModel.createTempPhotoUri() },
                            onRegisterDeployment = { spot, days, remind, notes, spotPhotoUri ->
                                viewModel.registerFieldDeployment(spot, days, remind, notes, spotPhotoUri)
                            },
                            onUpdateDeploymentDetails = { id, notes, spotPhotoUri ->
                                viewModel.updateDeploymentDetails(id, notes, spotPhotoUri)
                            },
                            onLoadDeployment = { viewModel.loadDeploymentToSimulator(it) },
                            onSetDeploymentCollected = { id, collected -> viewModel.setDeploymentCollected(id, collected) },
                            onDeleteDeployment = { viewModel.deleteDeployment(it) },
                            onViewDeploymentOnMap = { viewModel.openFieldCameraOnMap(it) },
                            onExportBackupToUri = { viewModel.exportBackupToUri(it) },
                            onImportBackupFromUri = { viewModel.importBackupFromUri(it) },
                            modifier = Modifier.weight(1f)
                        )
                        AppTab.MAP -> MapLocationScreen(
                            state = state,
                            isDarkTheme = isDarkTheme,
                            googleMapsApiKey = googleMapsApiKey,
                            deployedCameras = deployedCameras,
                            onSaveGoogleMapsApiKey = { viewModel.saveGoogleMapsApiKey(it) },
                            onClearGoogleMapsApiKey = { viewModel.clearGoogleMapsApiKey() },
                            onMapCoordinatePicked = { lat, lon ->
                                viewModel.updateLocation(lat, lon, autoOrient = false)
                            },
                            onSearchQueryChange = { viewModel.updatePlaceSearchQuery(it) },
                            onSearchSubmit = { viewModel.searchPlaces() },
                            onClearSearch = { viewModel.clearPlaceSearch() },
                            onSelectSearchResult = { viewModel.selectPlaceSearchResult(it) },
                            onSelectMapDeployment = { viewModel.selectMapDeployment(it) },
                            onOpenDeploymentInField = { dep ->
                                openFieldTabNonce++
                                viewModel.selectMapDeployment(dep.id)
                                viewModel.selectTab(AppTab.CAMERA)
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

        if (showLanguageDialog) {
            LanguageSelectorDialog(
                selectedLanguage = appLanguage,
                strings = strings,
                onSelectLanguage = { chosen ->
                    viewModel.setAppLanguage(chosen)
                    showLanguageDialog = false
                },
                onDismiss = { showLanguageDialog = false }
            )
        }

        if (showPdfSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            val localizedPaperShort = DomainLocalizer.paperShortName(state.cameraConfig.paperType, activeLang)
            val startStr = DomainLocalizer.formatDayOfYear(state.window.startDayOfYear, activeLang)
            val endStr = DomainLocalizer.formatDayOfYear(state.window.endDayOfYear, activeLang)
            val pdfOpts = state.pdfExportOptions
            val hasLoadedPhoto = state.photoOverlay.metadata != null

            ModalBottomSheet(
                onDismissRequest = { showPdfSheet = false },
                sheetState = sheetState
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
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
                            Text(strings.pdfSheetTitle, style = MaterialTheme.typography.titleLarge)
                            Text(
                                strings.pdfSheetSubtitle,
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
                            Text("• ${state.cameraConfig.name} · $localizedPaperShort", style = MonoMetricSmall)
                            Text("• f=${state.metrics.focalLengthMm.roundToInt()} mm · Ø ${"%.2f".format(state.cameraConfig.pinholeDiameterMm)} mm (f/${state.metrics.fStop.roundToInt()})", style = MonoMetricSmall)
                            Text("• ${strings.pdfLabelPaper}: ${state.metrics.optimalPaperWidthMm.roundToInt()} × ${state.metrics.optimalPaperHeightMm.roundToInt()} mm", style = MonoMetricSmall)
                            Text("• ${strings.pdfLabelGps}: ${state.location.label}", style = MonoMetricSmall)
                            Text(
                                "• ${strings.pdfLabelWindow}: $startStr – $endStr (${state.window.durationDays} ${strings.daysUnit})",
                                style = MonoMetricSmall
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = strings.pdfVisualizationsTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                            )
                            val paperTone = if (state.paperNegativeView) strings.pdfOptNegSuffix else strings.pdfOptPosSuffix
                            PdfVisCheckRow(
                                label = "${strings.pdfOptPaperLabel} ($paperTone)",
                                checked = pdfOpts.includePaper,
                                enabled = true,
                                testTag = "pdf_opt_paper",
                                onToggle = {
                                    viewModel.updatePdfExportOptions { it.copy(includePaper = !it.includePaper) }
                                }
                            )
                            PdfVisCheckRow(
                                label = strings.pdfOpt3dLabel,
                                checked = pdfOpts.include3D,
                                enabled = true,
                                testTag = "pdf_opt_3d",
                                onToggle = {
                                    viewModel.updatePdfExportOptions { it.copy(include3D = !it.include3D) }
                                }
                            )
                            PdfVisCheckRow(
                                label = strings.pdfOptPhotoLabel,
                                subtitle = if (!hasLoadedPhoto) strings.pdfOptPhotoMissing else null,
                                checked = pdfOpts.includePhoto && hasLoadedPhoto,
                                enabled = hasLoadedPhoto,
                                testTag = "pdf_opt_photo",
                                onToggle = {
                                    if (hasLoadedPhoto) {
                                        viewModel.updatePdfExportOptions { it.copy(includePhoto = !it.includePhoto) }
                                    }
                                }
                            )
                            PdfVisCheckRow(
                                label = strings.pdfOptTrailsLabel,
                                checked = pdfOpts.includeTrails,
                                enabled = true,
                                testTag = "pdf_opt_trails",
                                onToggle = {
                                    viewModel.updatePdfExportOptions { it.copy(includeTrails = !it.includeTrails) }
                                }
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
                        Text(strings.pdfSaveDeviceBtn)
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
                                        putExtra(Intent.EXTRA_SUBJECT, "${strings.pdfShareSubjectPrefix} · ${state.cameraConfig.name}")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, strings.pdfShareChooserTitle))
                                } else {
                                    viewModel.postSnackbar(ViewModelMessages.pdfGenerateError(activeLang))
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("pdf_share_btn")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.pdfShareBtn)
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
private fun PdfVisCheckRow(
    label: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean,
    testTag: String,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onToggle)
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            enabled = enabled,
            onCheckedChange = if (enabled) { { onToggle() } } else null
        )
        Spacer(modifier = Modifier.width(4.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                )
            }
        }
    }
}

@Composable
private fun LanguageSelectorDialog(
    selectedLanguage: AppLanguage,
    strings: AppStrings,
    onSelectLanguage: (AppLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    val systemResolved = AppLanguage.resolve(AppLanguage.SYSTEM)

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Language,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text(strings.langDialogTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = strings.langDialogSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                AppLanguage.selectableEntries.forEach { lang ->
                    val isSelected = selectedLanguage == lang
                    val label = if (lang == AppLanguage.SYSTEM) {
                        "${strings.langSystemTitle} (${strings.langSystemCurrentPrefix}: ${systemResolved.nativeName})"
                    } else {
                        lang.nativeName
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectLanguage(lang) }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("lang_option_${lang.code}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = { onSelectLanguage(lang) }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("lang_dialog_close_btn")
            ) {
                Text(strings.langClose)
            }
        }
    )
}
