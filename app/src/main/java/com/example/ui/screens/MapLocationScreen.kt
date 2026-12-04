package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.data.DeployedCameraEntity
import com.example.i18n.LocalAppLanguage
import com.example.i18n.LocalAppStrings
import com.example.service.GoogleMapTilesHelper
import com.example.service.PlaceSearchResult
import com.example.ui.components.InteractiveSolarMapPicker
import com.example.ui.components.MapLayerMode
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.MonoMetricSmall
import com.example.viewmodel.EstenopoUiState
import kotlin.math.roundToInt

@Composable
fun MapLocationScreen(
    state: EstenopoUiState,
    isDarkTheme: Boolean,
    googleMapsApiKey: String,
    deployedCameras: List<DeployedCameraEntity> = emptyList(),
    onSaveGoogleMapsApiKey: (String) -> Unit,
    onClearGoogleMapsApiKey: () -> Unit,
    onMapCoordinatePicked: (Double, Double) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onClearSearch: () -> Unit,
    onSelectSearchResult: (PlaceSearchResult) -> Unit,
    onSelectMapDeployment: (Int?) -> Unit,
    onOpenDeploymentInField: (DeployedCameraEntity) -> Unit,
    onRequestGps: () -> Unit,
    onPermissionDenied: () -> Unit,
    onAutoOrient: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activeLang = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    var latText by remember { mutableStateOf("%.4f".format(state.location.latitude)) }
    var lonText by remember { mutableStateOf("%.4f".format(state.location.longitude)) }
    var layerMode by rememberSaveable { mutableStateOf(MapLayerMode.SATELLITE) }
    var showApiKeyDialog by remember { mutableStateOf(false) }
    var pendingGoogleLayerAfterSave by remember { mutableStateOf<MapLayerMode?>(null) }
    var showFullscreenMap by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.location.latitude, state.location.longitude) {
        latText = "%.4f".format(state.location.latitude)
        lonText = "%.4f".format(state.location.longitude)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            onRequestGps()
        } else {
            onPermissionDenied()
        }
    }

    fun triggerGpsLookup() {
        val hasFine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (hasFine || hasCoarse) {
            onRequestGps()
        } else {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    val onRequestMapLayerChange: (MapLayerMode) -> Unit = { requestedMode ->
        if (requestedMode.isGoogleLayer && googleMapsApiKey.isBlank()) {
            pendingGoogleLayerAfterSave = requestedMode
            showApiKeyDialog = true
        } else {
            layerMode = requestedMode
        }
    }
    val onOpenKeyDialog: () -> Unit = {
        pendingGoogleLayerAfterSave = if (layerMode == MapLayerMode.STREET) {
            MapLayerMode.STREET
        } else {
            MapLayerMode.GOOGLE_SATELLITE
        }
        showApiKeyDialog = true
    }

    @Composable
    fun GpsAndOrientRow() {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { triggerGpsLookup() },
                enabled = !state.isLocatingGps,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("map_gps_button")
            ) {
                if (state.isLocatingGps) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.mapBtnLocating)
                } else {
                    Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.mapBtnAutoGps)
                }
            }

            OutlinedButton(
                onClick = onAutoOrient,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("map_auto_orient_button")
            ) {
                Icon(Icons.Default.Explore, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.mapBtnAutoOrient)
            }
        }
    }

    @Composable
    fun SecondaryCardsColumn() {
        // Google Maps API Key Configuration Row
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
            modifier = Modifier.testTag("card_google_maps_api_key")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = null,
                        tint = if (googleMapsApiKey.isNotBlank()) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = strings.mapApiKeyCardTitle,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = GoogleMapTilesHelper.maskApiKey(googleMapsApiKey, activeLang),
                            style = MonoMetricSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        pendingGoogleLayerAfterSave = MapLayerMode.GOOGLE_SATELLITE
                        showApiKeyDialog = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("btn_open_google_maps_key_dialog")
                ) {
                    Text(if (googleMapsApiKey.isBlank()) strings.mapBtnInsertApi else strings.mapBtnChangeApi)
                }
            }
        }

        state.gpsStatusMessage?.let { msg ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                )
            }
        }

        // Manual Coordinates Input Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(strings.mapManualCoordsTitle, style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = latText,
                        onValueChange = { latText = it },
                        label = { Text(strings.mapLatLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_latitude")
                    )
                    OutlinedTextField(
                        value = lonText,
                        onValueChange = { lonText = it },
                        label = { Text(strings.mapLonLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_longitude")
                    )
                }
                OutlinedButton(
                    onClick = {
                        val parsedLat = latText.replace(',', '.').toDoubleOrNull()
                        val parsedLon = lonText.replace(',', '.').toDoubleOrNull()
                        if (parsedLat != null && parsedLon != null) {
                            onMapCoordinatePicked(parsedLat, parsedLon)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_apply_manual_coords")
                ) {
                    Text(strings.mapBtnApplyCoords)
                }
            }
        }

        // Clean Solar Ephemeris Card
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
                        Icon(Icons.Default.WbSunny, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.mapEphemTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = state.ephemeris.hemisphereLabel,
                            style = MonoMetricSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                EphemerisRow(
                    label = strings.mapEphemOptimalOrient,
                    value = "${strings.azShort} ${state.ephemeris.recommendedAzimuthDeg.roundToInt()}° · ${strings.tiltShort} +${state.ephemeris.recommendedTiltDeg.roundToInt()}°"
                )
                EphemerisRow(
                    label = strings.mapEphemSummerSolstice,
                    value = "${"%.1f".format(state.ephemeris.summerMaxAltDeg)}° · ${"%.1f".format(state.ephemeris.summerDaylightHours)} h"
                )
                EphemerisRow(
                    label = strings.mapEphemEquinoxes,
                    value = "${"%.1f".format(state.ephemeris.equinoxMaxAltDeg)}° · 12.0 h"
                )
                EphemerisRow(
                    label = strings.mapEphemWinterSolstice,
                    value = "${"%.1f".format(state.ephemeris.winterMaxAltDeg)}° · ${"%.1f".format(state.ephemeris.winterDaylightHours)} h"
                )
                EphemerisRow(
                    label = strings.mapEphemRiseSetSummer,
                    value = "${state.ephemeris.summerSunriseAzDeg.roundToInt()}° / ${state.ephemeris.summerSunsetAzDeg.roundToInt()}°"
                )
                EphemerisRow(
                    label = strings.mapEphemRiseSetWinter,
                    value = "${state.ephemeris.winterSunriseAzDeg.roundToInt()}° / ${state.ephemeris.winterSunsetAzDeg.roundToInt()}°"
                )
            }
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
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.54f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlaceSearchSection(
                        query = state.placeSearchQuery,
                        results = state.placeSearchResults,
                        isSearching = state.isSearchingPlaces,
                        noResults = state.placeSearchNoResults,
                        onQueryChange = onSearchQueryChange,
                        onSearchSubmit = onSearchSubmit,
                        onClearSearch = onClearSearch,
                        onSelectResult = onSelectSearchResult
                    )
                    InteractiveSolarMapPicker(
                        selectedLatitude = state.location.latitude,
                        selectedLongitude = state.location.longitude,
                        isDarkStyle = isDarkTheme,
                        layerMode = layerMode,
                        googleMapsApiKey = googleMapsApiKey,
                        onLayerModeChange = onRequestMapLayerChange,
                        onRequestGoogleMapsApiKey = onOpenKeyDialog,
                        onCoordinateSelected = onMapCoordinatePicked,
                        cameraAzimuthDeg = state.cameraConfig.azimuthDeg,
                        cameraHorizontalFovDeg = state.metrics.horizontalFovDeg,
                        deployedCameras = deployedCameras,
                        selectedDeploymentId = state.selectedMapDeploymentId,
                        onSelectDeployment = { onSelectMapDeployment(it?.id) },
                        onOpenDeploymentInField = onOpenDeploymentInField,
                        onNavigateExternal = { dep -> launchGeoNavigation(context, dep) },
                        onExpandClick = { showFullscreenMap = true },
                        modifier = Modifier.weight(1f)
                    )
                    GpsAndOrientRow()
                }
                Column(
                    modifier = Modifier
                        .weight(0.46f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SecondaryCardsColumn()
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
                PlaceSearchSection(
                    query = state.placeSearchQuery,
                    results = state.placeSearchResults,
                    isSearching = state.isSearchingPlaces,
                    noResults = state.placeSearchNoResults,
                    onQueryChange = onSearchQueryChange,
                    onSearchSubmit = onSearchSubmit,
                    onClearSearch = onClearSearch,
                    onSelectResult = onSelectSearchResult
                )
                InteractiveSolarMapPicker(
                    selectedLatitude = state.location.latitude,
                    selectedLongitude = state.location.longitude,
                    isDarkStyle = isDarkTheme,
                    layerMode = layerMode,
                    googleMapsApiKey = googleMapsApiKey,
                    onLayerModeChange = onRequestMapLayerChange,
                    onRequestGoogleMapsApiKey = onOpenKeyDialog,
                    onCoordinateSelected = onMapCoordinatePicked,
                    cameraAzimuthDeg = state.cameraConfig.azimuthDeg,
                    cameraHorizontalFovDeg = state.metrics.horizontalFovDeg,
                    deployedCameras = deployedCameras,
                    selectedDeploymentId = state.selectedMapDeploymentId,
                    onSelectDeployment = { onSelectMapDeployment(it?.id) },
                    onOpenDeploymentInField = onOpenDeploymentInField,
                    onNavigateExternal = { dep -> launchGeoNavigation(context, dep) },
                    onExpandClick = { showFullscreenMap = true }
                )
                GpsAndOrientRow()
                SecondaryCardsColumn()
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showFullscreenMap) {
        Dialog(
            onDismissRequest = { showFullscreenMap = false },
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
                color = Color(0xFF06090F),
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlaceSearchSection(
                        query = state.placeSearchQuery,
                        results = state.placeSearchResults,
                        isSearching = state.isSearchingPlaces,
                        noResults = state.placeSearchNoResults,
                        onQueryChange = onSearchQueryChange,
                        onSearchSubmit = onSearchSubmit,
                        onClearSearch = onClearSearch,
                        onSelectResult = onSelectSearchResult
                    )
                    InteractiveSolarMapPicker(
                        selectedLatitude = state.location.latitude,
                        selectedLongitude = state.location.longitude,
                        isDarkStyle = isDarkTheme,
                        layerMode = layerMode,
                        googleMapsApiKey = googleMapsApiKey,
                        onLayerModeChange = onRequestMapLayerChange,
                        onRequestGoogleMapsApiKey = onOpenKeyDialog,
                        onCoordinateSelected = onMapCoordinatePicked,
                        cameraAzimuthDeg = state.cameraConfig.azimuthDeg,
                        cameraHorizontalFovDeg = state.metrics.horizontalFovDeg,
                        deployedCameras = deployedCameras,
                        selectedDeploymentId = state.selectedMapDeploymentId,
                        onSelectDeployment = { onSelectMapDeployment(it?.id) },
                        onOpenDeploymentInField = { dep ->
                            showFullscreenMap = false
                            onOpenDeploymentInField(dep)
                        },
                        onNavigateExternal = { dep -> launchGeoNavigation(context, dep) },
                        isFullscreen = true,
                        onCloseFullscreen = { showFullscreenMap = false },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        }
    }

    if (showApiKeyDialog) {
        GoogleMapsApiKeyDialog(
            initialApiKey = googleMapsApiKey,
            onDismiss = {
                showApiKeyDialog = false
                pendingGoogleLayerAfterSave = null
            },
            onSave = { newKey ->
                onSaveGoogleMapsApiKey(newKey)
                showApiKeyDialog = false
                layerMode = pendingGoogleLayerAfterSave ?: MapLayerMode.GOOGLE_SATELLITE
                pendingGoogleLayerAfterSave = null
            },
            onClear = {
                onClearGoogleMapsApiKey()
                showApiKeyDialog = false
                pendingGoogleLayerAfterSave = null
                if (layerMode.isGoogleLayer) {
                    layerMode = MapLayerMode.SATELLITE
                }
            }
        )
    }
}

@Composable
private fun PlaceSearchSection(
    query: String,
    results: List<PlaceSearchResult>,
    isSearching: Boolean,
    noResults: Boolean,
    onQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onClearSearch: () -> Unit,
    onSelectResult: (PlaceSearchResult) -> Unit
) {
    val strings = LocalAppStrings.current
    val focusManager = LocalFocusManager.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text(strings.mapSearchPlaceholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = true,
            leadingIcon = {
                Icon(Icons.Default.Search, contentDescription = null)
            },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = onClearSearch,
                            modifier = Modifier.testTag("map_search_clear_btn")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = strings.mapKeyDialogClearField)
                        }
                    }
                    TextButton(
                        onClick = {
                            focusManager.clearFocus()
                            onSearchSubmit()
                        },
                        modifier = Modifier.testTag("map_search_submit_btn")
                    ) {
                        Text(strings.mapSearchBtn)
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    focusManager.clearFocus()
                    onSearchSubmit()
                }
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("map_search_input")
        )

        if (isSearching) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        if (results.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    results.forEachIndexed { idx, result ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    focusManager.clearFocus()
                                    onSelectResult(result)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("map_search_result_$idx"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = result.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${"%.4f".format(result.latitude)}°, ${"%.4f".format(result.longitude)}°",
                                    style = MonoMetricSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (idx < results.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        }
                    }
                }
            }
        } else if (noResults && !isSearching) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = strings.mapSearchNoResults,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}

fun launchGeoNavigation(context: Context, deployment: DeployedCameraEntity) {
    val labelEncoded = Uri.encode(deployment.name)
    val geoUri = Uri.parse(
        "geo:${deployment.latitude},${deployment.longitude}?q=${deployment.latitude},${deployment.longitude}($labelEncoded)"
    )
    val mapIntent = Intent(Intent.ACTION_VIEW, geoUri)
    runCatching { context.startActivity(mapIntent) }.onFailure {
        val webUri = Uri.parse(
            "https://www.openstreetmap.org/?mlat=${deployment.latitude}&mlon=${deployment.longitude}#map=16/${deployment.latitude}/${deployment.longitude}"
        )
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, webUri)) }
    }
}

@Composable
private fun GoogleMapsApiKeyDialog(
    initialApiKey: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onClear: () -> Unit
) {
    val strings = LocalAppStrings.current
    var apiKeyInput by remember(initialApiKey) { mutableStateOf(initialApiKey) }
    var showSecret by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Key,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(strings.mapKeyDialogTitle)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = strings.mapKeyDialogDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = {
                        apiKeyInput = it
                        if (validationError != null) validationError = null
                    },
                    label = { Text(strings.mapKeyDialogLabel) },
                    placeholder = { Text(strings.mapKeyDialogPlaceholder) },
                    singleLine = true,
                    isError = validationError != null,
                    supportingText = validationError?.let { msg ->
                        { Text(msg) }
                    },
                    visualTransformation = if (showSecret) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (apiKeyInput.isNotEmpty()) {
                                IconButton(
                                    onClick = { apiKeyInput = "" },
                                    modifier = Modifier.testTag("btn_clear_api_key_input")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = strings.mapKeyDialogClearField
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showSecret = !showSecret },
                                modifier = Modifier.testTag("btn_toggle_api_key_visibility")
                            ) {
                                Icon(
                                    imageVector = if (showSecret) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showSecret) strings.mapKeyDialogHide else strings.mapKeyDialogShow
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_google_maps_api_key")
                )
                if (initialApiKey.isNotBlank()) {
                    TextButton(
                        onClick = onClear,
                        modifier = Modifier.testTag("btn_delete_saved_google_maps_key")
                    ) {
                        Text(
                            text = strings.mapKeyDialogDeleteSaved,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleaned = apiKeyInput.trim()
                    if (cleaned.isEmpty() || cleaned.any { it.isWhitespace() }) {
                        validationError = strings.mapKeyDialogValidationError
                    } else {
                        onSave(cleaned)
                    }
                },
                modifier = Modifier.testTag("btn_save_google_maps_key")
            ) {
                Text(strings.mapKeyDialogSaveBtn)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("btn_cancel_google_maps_key")
            ) {
                Text(strings.btnCancel)
            }
        }
    )
}

@Composable
private fun EphemerisRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.48f)
        )
        Text(
            text = value,
            style = MonoMetricMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.52f)
        )
    }
}
