package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DeployedCameraEntity
import com.example.data.EstenopoDatabase
import com.example.data.EstenopoRepository
import com.example.data.ExposurePresetEntity
import com.example.data.SavedCameraEntity
import com.example.domain.AstronomicalWindow
import com.example.domain.AstronomicalWindowType
import com.example.domain.AtmosphereSettings
import com.example.domain.CameraConfig
import com.example.domain.CaptureBoundaryPreset
import com.example.domain.CaptureDurationOffsetPreset
import com.example.domain.ContainerGeometry
import com.example.domain.ContainerPreset
import com.example.domain.GeoLocation
import com.example.domain.HorizonObstructionProfile
import com.example.domain.LocationClimatology
import com.example.domain.OpticsMetrics
import com.example.domain.PaperType
import com.example.domain.PhotoExifMetadata
import com.example.domain.PhotoOverlayState
import com.example.domain.PinholeOpticsEngine
import com.example.domain.SolarAstronomyEngine
import com.example.domain.SolarCoverageStats
import com.example.domain.SolarDomeArc3D
import com.example.domain.SolarEphemerisSummary
import com.example.domain.SolarTrailCurve
import com.example.domain.SunRaySample3D
import com.example.domain.WindowClimateSummary
import com.example.service.HistoricalWeatherService
import com.example.service.LocationHelper
import com.example.service.PdfBlueprintData
import com.example.service.PdfReportGenerator
import com.example.service.PhotoExifHelper
import com.example.service.PickupReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.round

enum class AppTab(val route: String) {
    SIMULATOR("simulator"),
    CAMERA("camera"),
    MAP("map"),
    EXPOSURES("exposures")
}

private data class DomeArcsCacheKey(
    val location: GeoLocation,
    val window: AstronomicalWindow,
    val atmosphere: AtmosphereSettings,
    val horizonProfile: HorizonObstructionProfile
)

data class EstenopoUiState(
    val activeTab: AppTab = AppTab.SIMULATOR,
    val cameraConfig: CameraConfig = CameraConfig(),
    val location: GeoLocation = GeoLocation(),
    val window: AstronomicalWindow = AstronomicalWindow(),
    val atmosphere: AtmosphereSettings = AtmosphereSettings(),
    val horizonProfile: HorizonObstructionProfile = HorizonObstructionProfile.CLEAR,
    val metrics: OpticsMetrics = PinholeOpticsEngine.computeMetrics(CameraConfig()),
    val ephemeris: SolarEphemerisSummary = SolarAstronomyEngine.computeEphemerisSummary(40.4168),
    val curves: List<SolarTrailCurve> = emptyList(),
    val domeArcs3D: List<SolarDomeArc3D> = emptyList(),
    val horizonCurve: List<Pair<Float, Float>> = emptyList(),
    val coverage: SolarCoverageStats = SolarCoverageStats(100, false, false, 15.0, ""),
    val sunRayEnabled: Boolean = false,
    val sunRayDayOfYear: Int = SolarAstronomyEngine.DAY_JUNE_SOLSTICE,
    val sunRayHour: Double = 13.5,
    val sunRaySample: SunRaySample3D? = null,
    val photoOverlay: PhotoOverlayState = PhotoOverlayState(),
    val photoCurves: List<SolarTrailCurve> = emptyList(),
    val photoHorizonCurve: List<Pair<Float, Float>> = emptyList(),
    val photoPinholeOutline: List<List<Pair<Float, Float>>> = emptyList(),
    val isLocatingGps: Boolean = false,
    val gpsStatusMessage: String? = null,
    val climatology: LocationClimatology? = null,
    val windowClimateSummary: WindowClimateSummary? = null,
    val isLoadingClimate: Boolean = false,
    val climateError: String? = null,
    val selectedExposureCategory: String = "Todos",
    val exposureSearchQuery: String = "",
    val snackbarMessage: String? = null
)

class EstenopoViewModel(application: Application) : AndroidViewModel(application) {

    private val database = EstenopoDatabase.getInstance(application)
    private val repository = EstenopoRepository(
        context = application,
        exposurePresetDao = database.exposurePresetDao(),
        savedCameraDao = database.savedCameraDao(),
        deployedCameraDao = database.deployedCameraDao()
    )

    val isDarkTheme: StateFlow<Boolean> = repository.isDarkTheme
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val googleMapsApiKey: StateFlow<String> = repository.googleMapsApiKey
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val exposurePresets: StateFlow<List<ExposurePresetEntity>> = repository.exposurePresets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedCameras: StateFlow<List<SavedCameraEntity>> = repository.savedCameras
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val deployedCameras: StateFlow<List<DeployedCameraEntity>> = repository.deployedCameras
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow(EstenopoUiState())
    val uiState: StateFlow<EstenopoUiState> = _uiState.asStateFlow()

    private var recalcJob: Job? = null
    private var photoRecalcJob: Job? = null
    private var climateJob: Job? = null
    private val climatologyCache = mutableMapOf<String, LocationClimatology>()
    private var cachedArcsKey: DomeArcsCacheKey? = null
    private var cachedDomeArcs: List<SolarDomeArc3D> = emptyList()

    init {
        val s = _uiState.value
        recalculateAll(
            config = s.cameraConfig,
            location = s.location,
            window = s.window,
            atmosphere = s.atmosphere,
            horizonProfile = s.horizonProfile
        )
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun toggleTheme() {
        viewModelScope.launch {
            repository.setDarkTheme(!isDarkTheme.value)
        }
    }

    fun saveGoogleMapsApiKey(apiKey: String) {
        val cleaned = apiKey.trim()
        viewModelScope.launch {
            repository.setGoogleMapsApiKey(cleaned)
            postSnackbar(
                if (cleaned.isNotEmpty()) "API Key de Google Maps guardada"
                else "API Key de Google Maps eliminada"
            )
        }
    }

    fun clearGoogleMapsApiKey() {
        viewModelScope.launch {
            repository.setGoogleMapsApiKey("")
            postSnackbar("API Key de Google Maps eliminada")
        }
    }

    fun selectContainerPreset(preset: ContainerPreset) {
        val current = _uiState.value
        val updated = current.cameraConfig.copy(
            presetId = preset.id,
            name = preset.name,
            geometry = preset.geometry,
            diameterOrDepthMm = preset.diameterOrDepthMm,
            widthMm = preset.widthMm,
            heightMm = preset.heightMm,
            paperArcDegrees = preset.paperArcDegrees,
            cylinderPaperHeightMm = null,
            pinholeDiameterMm = preset.recommendedPinholeMm
        )
        recalculateAll(updated, current.location, current.window, current.atmosphere, current.horizonProfile)
    }

    fun updateCameraConfig(transform: (CameraConfig) -> CameraConfig) {
        val current = _uiState.value
        val updated = transform(current.cameraConfig)
        recalculateAll(updated, current.location, current.window, current.atmosphere, current.horizonProfile)
    }

    fun applyCylinderPaperCut(widthMm: Double, heightMm: Double, label: String) {
        val current = _uiState.value
        val cfg = current.cameraConfig
        val diameter = cfg.diameterOrDepthMm.coerceAtLeast(25.0)
        val arcDeg = ((widthMm / (Math.PI * diameter)) * 360.0).coerceIn(120.0, 315.0)
        val updated = cfg.copy(
            paperArcDegrees = arcDeg,
            cylinderPaperHeightMm = heightMm
        )
        recalculateAll(updated, current.location, current.window, current.atmosphere, current.horizonProfile)
        postSnackbar("Corte aplicado: $label (${widthMm.toInt()}×${heightMm.toInt()} mm)")
    }

    fun updateAtmosphere(transform: (AtmosphereSettings) -> AtmosphereSettings) {
        val current = _uiState.value
        val updated = transform(current.atmosphere)
        recalculateAll(current.cameraConfig, current.location, current.window, updated, current.horizonProfile)
    }

    fun setManualCloudCover(percent: Int) {
        val current = _uiState.value
        val updated = current.atmosphere.copy(
            cloudyWeather = true,
            useHistoricalClimate = false,
            cloudCoverPercent = percent.coerceIn(0, 95)
        )
        recalculateAll(current.cameraConfig, current.location, current.window, updated, current.horizonProfile)
    }

    fun estimateHistoricalClimate() {
        val current = _uiState.value
        val gridKey = HistoricalWeatherService.gridKeyFor(current.location.latitude, current.location.longitude)
        val cached = climatologyCache[gridKey]
        if (cached != null) {
            val summary = HistoricalWeatherService.summarizeWindow(cached, current.window)
            val updatedAtm = current.atmosphere.copy(
                cloudyWeather = true,
                useHistoricalClimate = true,
                cloudCoverPercent = summary.meanCloudCoverPercent,
                historicalDailyCloudCover = cached.smoothedDailyCloudCover
            )
            _uiState.update {
                it.copy(
                    climatology = cached,
                    windowClimateSummary = summary,
                    isLoadingClimate = false,
                    climateError = null
                )
            }
            recalculateAll(current.cameraConfig, current.location, current.window, updatedAtm, current.horizonProfile)
            postSnackbar("Nubosidad ERA5 aplicada: ${summary.meanCloudCoverPercent}% media")
            return
        }
        fetchClimateForLocation(current.location.latitude, current.location.longitude, showSuccessSnackbar = true)
    }

    private fun fetchClimateForLocation(
        latitude: Double,
        longitude: Double,
        showSuccessSnackbar: Boolean
    ) {
        climateJob?.cancel()
        _uiState.update { it.copy(isLoadingClimate = true, climateError = null) }
        climateJob = viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                HistoricalWeatherService.fetchHistoricalClimatology(latitude, longitude)
            }
            result.fold(
                onSuccess = { clim ->
                    climatologyCache[clim.gridKey] = clim
                    val latest = _uiState.value
                    val currentGridKey = HistoricalWeatherService.gridKeyFor(latest.location.latitude, latest.location.longitude)
                    if (currentGridKey == clim.gridKey) {
                        val summary = HistoricalWeatherService.summarizeWindow(clim, latest.window)
                        val updatedAtm = latest.atmosphere.copy(
                            cloudyWeather = true,
                            useHistoricalClimate = true,
                            cloudCoverPercent = summary.meanCloudCoverPercent,
                            historicalDailyCloudCover = clim.smoothedDailyCloudCover
                        )
                        _uiState.update {
                            it.copy(
                                climatology = clim,
                                windowClimateSummary = summary,
                                isLoadingClimate = false,
                                climateError = null
                            )
                        }
                        recalculateAll(latest.cameraConfig, latest.location, latest.window, updatedAtm, latest.horizonProfile)
                        if (showSuccessSnackbar) {
                            postSnackbar("Climatología ERA5 (${clim.startYear}–${clim.endYear}): ${summary.meanCloudCoverPercent}% nubes")
                        }
                    } else {
                        _uiState.update { it.copy(isLoadingClimate = false) }
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoadingClimate = false,
                            climateError = "No se pudieron descargar datos meteorológicos (${error.message ?: "sin conexión"})"
                        )
                    }
                }
            )
        }
    }

    fun updateHorizonProfile(profile: HorizonObstructionProfile) {
        val current = _uiState.value
        recalculateAll(current.cameraConfig, current.location, current.window, current.atmosphere, profile)
    }

    fun updateSunRayScrubber(
        enabled: Boolean = _uiState.value.sunRayEnabled,
        dayOfYear: Int = _uiState.value.sunRayDayOfYear,
        solarHour: Double = _uiState.value.sunRayHour
    ) {
        val s = _uiState.value
        val wrappedDay = SolarAstronomyEngine.wrapDay(dayOfYear)
        val clampedHour = solarHour.coerceIn(4.0, 21.0)
        val sample = if (enabled) {
            SolarAstronomyEngine.computeSunRaySample3D(
                dayOfYear = wrappedDay,
                solarHour = clampedHour,
                config = s.cameraConfig,
                metrics = s.metrics,
                location = s.location,
                atmosphere = s.atmosphere,
                horizonProfile = s.horizonProfile
            )
        } else null
        _uiState.update {
            it.copy(
                sunRayEnabled = enabled,
                sunRayDayOfYear = wrappedDay,
                sunRayHour = clampedHour,
                sunRaySample = sample
            )
        }
    }

    fun applyRayleighOptimalPinhole() {
        val rayleigh = _uiState.value.metrics.rayleighPinholeMm
        val rounded = round(rayleigh * 100.0) / 100.0
        updateCameraConfig { it.copy(pinholeDiameterMm = rounded) }
        postSnackbar("Estenopo ajustado al óptimo de Rayleigh (${"%.2f".format(rounded)} mm)")
    }

    fun applyOptimalBoxFocalLength() {
        val config = _uiState.value.cameraConfig
        val optimalFocal = PinholeOpticsEngine.calculateOptimalBoxFocalMm(
            paperWidthMm = config.widthMm,
            targetHorizontalFovDeg = config.targetBoxFovDeg
        )
        val roundedFocal = round(optimalFocal)
        val rayleigh = round(PinholeOpticsEngine.calculateRayleighDiameterMm(roundedFocal) * 100.0) / 100.0
        updateCameraConfig {
            it.copy(
                presetId = "custom",
                diameterOrDepthMm = roundedFocal,
                pinholeDiameterMm = rayleigh
            )
        }
        postSnackbar("Focal óptima aplicada: ${roundedFocal.toInt()} mm (estenopo ${"%.2f".format(rayleigh)} mm)")
    }

    fun updateLocation(latitude: Double, longitude: Double, autoOrient: Boolean = false) {
        val clampedLat = latitude.coerceIn(-85.0, 85.0)
        val clampedLon = longitude.coerceIn(-180.0, 180.0)
        val resolvedLabel = "${"%.4f".format(clampedLat)}°, ${"%.4f".format(clampedLon)}°"
        val newLocation = GeoLocation(clampedLat, clampedLon, resolvedLabel)
        val ephem = SolarAstronomyEngine.computeEphemerisSummary(clampedLat)
        val current = _uiState.value
        val newConfig = if (autoOrient) {
            current.cameraConfig.copy(
                azimuthDeg = ephem.recommendedAzimuthDeg,
                tiltDeg = round(ephem.recommendedTiltDeg)
            )
        } else {
            current.cameraConfig
        }
        val newWindow = if (current.window.type != AstronomicalWindowType.CUSTOM) {
            SolarAstronomyEngine.buildWindowForType(
                type = current.window.type,
                year = current.window.year,
                isNorthernHemisphere = ephem.isNorthernHemisphere
            )
        } else {
            current.window
        }
        recalculateAll(newConfig, newLocation, newWindow, current.atmosphere, current.horizonProfile)
    }

    fun autoOrientCameraForLocation() {
        val current = _uiState.value
        val ephem = current.ephemeris
        val updated = current.cameraConfig.copy(
            azimuthDeg = ephem.recommendedAzimuthDeg,
            tiltDeg = round(ephem.recommendedTiltDeg)
        )
        recalculateAll(updated, current.location, current.window, current.atmosphere, current.horizonProfile)
        postSnackbar(
            "Orientada hacia ${if (ephem.isNorthernHemisphere) "Sur (180°)" else "Norte (0°)"}, inclinación ${ephem.recommendedTiltDeg.toInt()}°"
        )
    }

    fun requestGpsLocation() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLocatingGps = true, gpsStatusMessage = null) }
            val coords = withContext(Dispatchers.IO) {
                LocationHelper.fetchCurrentCoordinates(getApplication())
            }
            if (coords != null) {
                val (lat, lon) = coords
                updateLocation(latitude = lat, longitude = lon, autoOrient = true)
                _uiState.update {
                    it.copy(
                        isLocatingGps = false,
                        gpsStatusMessage = "GPS actualizado y cámara orientada automáticamente"
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isLocatingGps = false,
                        gpsStatusMessage = "Sin señal GPS activa. Toca cualquier punto del mapa o introduce coordenadas."
                    )
                }
            }
        }
    }

    fun notifyLocationPermissionDenied() {
        _uiState.update {
            it.copy(
                isLocatingGps = false,
                gpsStatusMessage = "Permiso de ubicación denegado. Toca directamente en el mapa."
            )
        }
    }

    fun selectAstronomicalWindowType(type: AstronomicalWindowType) {
        val current = _uiState.value
        val newWindow = SolarAstronomyEngine.buildWindowForType(
            type = type,
            year = current.window.year,
            isNorthernHemisphere = current.ephemeris.isNorthernHemisphere
        )
        recalculateAll(current.cameraConfig, current.location, newWindow, current.atmosphere, current.horizonProfile)
    }

    fun applyStartBoundaryPreset(preset: CaptureBoundaryPreset) {
        val day = preset.dayOfYear ?: SolarAstronomyEngine.todayDayOfYear()
        val current = _uiState.value
        val updated = current.window.copy(
            type = AstronomicalWindowType.CUSTOM,
            startDayOfYear = day
        )
        recalculateAll(current.cameraConfig, current.location, updated, current.atmosphere, current.horizonProfile)
    }

    fun applyEndBoundaryPreset(preset: CaptureBoundaryPreset) {
        val day = preset.dayOfYear ?: SolarAstronomyEngine.todayDayOfYear()
        val current = _uiState.value
        val updated = current.window.copy(
            type = AstronomicalWindowType.CUSTOM,
            endDayOfYear = day
        )
        recalculateAll(current.cameraConfig, current.location, updated, current.atmosphere, current.horizonProfile)
    }

    fun applyEndDurationOffset(offsetPreset: CaptureDurationOffsetPreset) {
        val current = _uiState.value
        val endDay = SolarAstronomyEngine.wrapDay(current.window.startDayOfYear + offsetPreset.offsetDays)
        val updated = current.window.copy(
            type = AstronomicalWindowType.CUSTOM,
            endDayOfYear = endDay
        )
        recalculateAll(current.cameraConfig, current.location, updated, current.atmosphere, current.horizonProfile)
    }

    fun setWindowYear(year: Int) {
        val current = _uiState.value
        val updated = current.window.copy(year = year.coerceIn(2025, 2030))
        recalculateAll(current.cameraConfig, current.location, updated, current.atmosphere, current.horizonProfile)
    }

    fun setCustomWindowRange(startDay: Int, endDay: Int) {
        val current = _uiState.value
        val updated = current.window.copy(
            type = AstronomicalWindowType.CUSTOM,
            startDayOfYear = startDay.coerceIn(1, 365),
            endDayOfYear = endDay.coerceIn(1, 365)
        )
        recalculateAll(current.cameraConfig, current.location, updated, current.atmosphere, current.horizonProfile)
    }

    fun applyExposurePresetToSimulator(preset: ExposurePresetEntity) {
        val current = _uiState.value
        val windowType = try {
            AstronomicalWindowType.valueOf(preset.windowTypeName)
        } catch (_: Exception) {
            AstronomicalWindowType.CUSTOM
        }
        val newWindow = if (windowType == AstronomicalWindowType.CUSTOM) {
            current.window.copy(
                type = AstronomicalWindowType.CUSTOM,
                startDayOfYear = preset.startDayOfYear,
                endDayOfYear = preset.endDayOfYear,
                customLabel = preset.title
            )
        } else {
            SolarAstronomyEngine.buildWindowForType(
                type = windowType,
                year = current.window.year,
                isNorthernHemisphere = current.ephemeris.isNorthernHemisphere
            )
        }
        val matchedPaper = when {
            preset.recommendedPaper.contains("312", ignoreCase = true) -> PaperType.FOMASPEED_PAN_N_312
            preset.recommendedPaper.contains("Variant", ignoreCase = true) -> PaperType.FOMASPEED_VARIANT
            preset.recommendedPaper.contains("Ilford", ignoreCase = true) -> PaperType.ILFORD_MG_RC
            preset.recommendedPaper.contains("Adox", ignoreCase = true) -> PaperType.ADOX_MCC
            preset.recommendedPaper.contains("Kentmere", ignoreCase = true) -> PaperType.KENTMERE_VC
            preset.recommendedPaper.contains("Película", ignoreCase = true) -> PaperType.FILM_BW_100
            else -> current.cameraConfig.paperType
        }

        val updatedConfig = current.cameraConfig.copy(paperType = matchedPaper)
        recalculateAll(updatedConfig, current.location, newWindow, current.atmosphere, current.horizonProfile)
        _uiState.update {
            it.copy(
                activeTab = AppTab.SIMULATOR,
                snackbarMessage = "Aplicado: ${preset.title}"
            )
        }
    }

    fun setExposureCategoryFilter(category: String) {
        _uiState.update { it.copy(selectedExposureCategory = category) }
    }

    fun setExposureSearchQuery(query: String) {
        _uiState.update { it.copy(exposureSearchQuery = query) }
    }

    fun addCustomExposurePreset(
        title: String,
        category: String,
        startDay: Int,
        endDay: Int,
        idealFStop: String,
        paper: String,
        notes: String
    ) {
        viewModelScope.launch {
            val days = if (endDay >= startDay) (endDay - startDay) + 1 else (365 - startDay) + endDay + 1
            val entity = ExposurePresetEntity(
                title = title.trim(),
                category = category,
                windowTypeName = AstronomicalWindowType.CUSTOM.name,
                startDayOfYear = startDay,
                endDayOfYear = endDay,
                durationLabel = "$days días (${SolarAstronomyEngine.formatDayOfYear(startDay)} – ${SolarAstronomyEngine.formatDayOfYear(endDay)})",
                idealFStopRange = idealFStop.ifBlank { "f/180 – f/240" },
                recommendedPaper = paper,
                climateNote = "Configuración personalizada",
                description = notes.ifBlank { "Ventana de exposición creada por el usuario." },
                isCustom = true
            )
            repository.insertCustomExposure(entity)
            postSnackbar("Exposición guardada")
        }
    }

    fun deleteCustomExposure(id: Int) {
        viewModelScope.launch {
            repository.deleteCustomExposure(id)
            postSnackbar("Registro eliminado")
        }
    }

    fun saveCurrentCameraProfile(customName: String) {
        val state = _uiState.value
        val cfg = state.cameraConfig
        val loc = state.location
        viewModelScope.launch {
            repository.saveCamera(
                SavedCameraEntity(
                    name = customName.trim().ifBlank { cfg.name },
                    geometryName = cfg.geometry.name,
                    diameterOrDepthMm = cfg.diameterOrDepthMm,
                    widthMm = cfg.widthMm,
                    heightMm = cfg.heightMm,
                    paperArcDegrees = cfg.paperArcDegrees,
                    pinholeDiameterMm = cfg.pinholeDiameterMm,
                    azimuthDeg = cfg.azimuthDeg,
                    tiltDeg = cfg.tiltDeg,
                    paperTypeName = cfg.paperType.name,
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    locationLabel = loc.label
                )
            )
            postSnackbar("Perfil de cámara guardado")
        }
    }

    fun loadSavedCamera(saved: SavedCameraEntity) {
        val geometry = try {
            ContainerGeometry.valueOf(saved.geometryName)
        } catch (_: Exception) {
            ContainerGeometry.CYLINDER
        }
        val paper = try {
            PaperType.valueOf(saved.paperTypeName)
        } catch (_: Exception) {
            PaperType.FOMASPEED_PAN_N_312
        }
        val config = CameraConfig(
            presetId = "custom",
            name = saved.name,
            geometry = geometry,
            diameterOrDepthMm = saved.diameterOrDepthMm,
            widthMm = saved.widthMm,
            heightMm = saved.heightMm,
            paperArcDegrees = saved.paperArcDegrees,
            pinholeDiameterMm = saved.pinholeDiameterMm,
            azimuthDeg = saved.azimuthDeg,
            tiltDeg = saved.tiltDeg,
            paperType = paper
        )
        val loc = GeoLocation(saved.latitude, saved.longitude, saved.locationLabel)
        val current = _uiState.value
        recalculateAll(config, loc, current.window, current.atmosphere, current.horizonProfile)
        postSnackbar("Perfil cargado: ${saved.name}")
    }

    fun deleteSavedCamera(id: Int) {
        viewModelScope.launch {
            repository.deleteSavedCamera(id)
            postSnackbar("Perfil eliminado")
        }
    }

    fun registerFieldDeployment(
        spotName: String,
        durationDays: Int,
        scheduleReminder: Boolean,
        notes: String
    ) {
        val state = _uiState.value
        val cfg = state.cameraConfig
        val loc = state.location
        val now = System.currentTimeMillis()
        val pickupAt = now + durationDays.coerceAtLeast(1) * 86_400_000L
        val cleanName = spotName.trim().ifBlank { "${cfg.name} (${loc.label})" }

        viewModelScope.launch {
            val rowId = repository.insertDeployment(
                DeployedCameraEntity(
                    name = cleanName,
                    geometryName = cfg.geometry.name,
                    diameterOrDepthMm = cfg.diameterOrDepthMm,
                    widthMm = cfg.widthMm,
                    heightMm = cfg.heightMm,
                    paperArcDegrees = cfg.paperArcDegrees,
                    pinholeDiameterMm = cfg.pinholeDiameterMm,
                    azimuthDeg = cfg.azimuthDeg,
                    tiltDeg = cfg.tiltDeg,
                    paperTypeName = cfg.paperType.name,
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    locationLabel = loc.label,
                    installedAtMillis = now,
                    pickupAtMillis = pickupAt,
                    reminderEnabled = scheduleReminder,
                    isCollected = false,
                    notes = notes.trim()
                )
            )
            if (scheduleReminder) {
                PickupReminderScheduler.schedulePickupReminder(
                    context = getApplication(),
                    deploymentId = rowId.toInt(),
                    cameraName = cleanName,
                    locationLabel = loc.label,
                    pickupAtMillis = pickupAt
                )
            }
            postSnackbar(
                if (scheduleReminder) "Instalación registrada con aviso en $durationDays días"
                else "Instalación registrada en campo"
            )
        }
    }

    fun loadDeploymentToSimulator(dep: DeployedCameraEntity) {
        val geometry = try {
            ContainerGeometry.valueOf(dep.geometryName)
        } catch (_: Exception) {
            ContainerGeometry.CYLINDER
        }
        val paper = try {
            PaperType.valueOf(dep.paperTypeName)
        } catch (_: Exception) {
            PaperType.FOMASPEED_PAN_N_312
        }
        val config = CameraConfig(
            presetId = "custom",
            name = dep.name,
            geometry = geometry,
            diameterOrDepthMm = dep.diameterOrDepthMm,
            widthMm = dep.widthMm,
            heightMm = dep.heightMm,
            paperArcDegrees = dep.paperArcDegrees,
            pinholeDiameterMm = dep.pinholeDiameterMm,
            azimuthDeg = dep.azimuthDeg,
            tiltDeg = dep.tiltDeg,
            paperType = paper
        )
        val loc = GeoLocation(dep.latitude, dep.longitude, dep.locationLabel)
        val current = _uiState.value
        recalculateAll(config, loc, current.window, current.atmosphere, current.horizonProfile)
        _uiState.update { it.copy(activeTab = AppTab.SIMULATOR, snackbarMessage = "Cargada: ${dep.name}") }
    }

    fun setDeploymentCollected(id: Int, collected: Boolean) {
        viewModelScope.launch {
            repository.setDeploymentCollected(id, collected)
            if (collected) {
                PickupReminderScheduler.cancelReminder(getApplication(), id)
            }
            postSnackbar(if (collected) "Cámara marcada como recogida" else "Cámara reactivada en campo")
        }
    }

    fun deleteDeployment(id: Int) {
        viewModelScope.launch {
            PickupReminderScheduler.cancelReminder(getApplication(), id)
            repository.deleteDeployment(id)
            postSnackbar("Registro en campo eliminado")
        }
    }

    fun exportPdfToUri(uri: Uri) {
        viewModelScope.launch {
            val data = buildPdfData()
            val ok = withContext(Dispatchers.IO) {
                PdfReportGenerator.writePdfToUri(getApplication(), uri, data)
            }
            postSnackbar(
                if (ok) "Ficha técnica PDF guardada"
                else "No se pudo guardar el PDF"
            )
        }
    }

    suspend fun generateShareablePdf(): File? {
        val data = buildPdfData()
        return withContext(Dispatchers.IO) {
            PdfReportGenerator.generateShareablePdfFile(getApplication(), data)
        }
    }

    private fun buildPdfData(): PdfBlueprintData {
        val s = _uiState.value
        return PdfBlueprintData(
            config = s.cameraConfig,
            metrics = s.metrics,
            location = s.location,
            window = s.window,
            ephemeris = s.ephemeris,
            curves = s.curves,
            coverage = s.coverage,
            horizonProfile = s.horizonProfile
        )
    }

    fun createTempPhotoUri(): Uri = PhotoExifHelper.createCapturedPhotoUri(getApplication())

    fun loadPhotoWithExif(uri: Uri) {
        viewModelScope.launch {
            val meta = withContext(Dispatchers.IO) {
                PhotoExifHelper.readExifMetadata(getApplication(), uri)
            }
            val current = _uiState.value
            val initialAz = meta.exifAzimuthDeg ?: current.cameraConfig.azimuthDeg
            val initialTilt = current.cameraConfig.tiltDeg
            val updatedOverlay = PhotoOverlayState(
                metadata = meta,
                overlayAzimuthDeg = ((initialAz % 360.0) + 360.0) % 360.0,
                overlayTiltDeg = initialTilt.coerceIn(-30.0, 75.0),
                trailOpacity = current.photoOverlay.trailOpacity,
                showPinholeFrame = current.photoOverlay.showPinholeFrame,
                showHorizonGuide = current.photoOverlay.showHorizonGuide,
                manualFocal35mmOverride = null
            )
            _uiState.update { it.copy(photoOverlay = updatedOverlay) }
            recomputePhotoOverlayGeometry(updatedOverlay)

            val modelTag = meta.cameraMakeModel ?: "Foto cargada"
            val focalTag = if (meta.isFocalEstimated) "~${meta.effectiveFocal35mm.toInt()} mm est." else "${meta.effectiveFocal35mm.toInt()} mm EXIF"
            postSnackbar("$modelTag · $focalTag (FOV ${meta.photoFovHorizontalDeg.toInt()}°×${meta.photoFovVerticalDeg.toInt()}°)")
        }
    }

    fun updatePhotoOverlay(transform: (PhotoOverlayState) -> PhotoOverlayState) {
        val updated = transform(_uiState.value.photoOverlay)
        _uiState.update { it.copy(photoOverlay = updated) }
        recomputePhotoOverlayGeometry(updated)
    }

    fun applyExifGpsToLocation() {
        val meta = _uiState.value.photoOverlay.metadata ?: return
        val lat = meta.exifLatitude ?: return
        val lon = meta.exifLongitude ?: return
        updateLocation(lat, lon, autoOrient = false)
        postSnackbar("Coordenadas GPS aplicadas desde el EXIF de la foto")
    }

    fun syncSimulatorToPhotoOrientation() {
        val overlay = _uiState.value.photoOverlay
        if (overlay.metadata == null) return
        val az = ((overlay.overlayAzimuthDeg % 360.0) + 360.0) % 360.0
        val tilt = overlay.overlayTiltDeg.coerceIn(-20.0, 60.0)
        updateCameraConfig { it.copy(azimuthDeg = az, tiltDeg = tilt) }
        postSnackbar("Orientación del simulador sincronizada con la foto (${az.toInt()}°, ${tilt.toInt()}°)")
    }

    fun clearPhotoOverlay() {
        photoRecalcJob?.cancel()
        _uiState.update {
            it.copy(
                photoOverlay = PhotoOverlayState(),
                photoCurves = emptyList(),
                photoHorizonCurve = emptyList(),
                photoPinholeOutline = emptyList()
            )
        }
    }

    private fun recomputePhotoOverlayGeometry(overlay: PhotoOverlayState) {
        val meta = overlay.metadata ?: return
        val s = _uiState.value
        photoRecalcJob?.cancel()
        photoRecalcJob = viewModelScope.launch {
            val computed = withContext(Dispatchers.Default) {
                computePhotoOverlayData(
                    overlay = overlay,
                    meta = meta,
                    config = s.cameraConfig,
                    metrics = s.metrics,
                    location = s.location,
                    window = s.window,
                    atmosphere = s.atmosphere,
                    horizonProfile = s.horizonProfile
                )
            }
            _uiState.update {
                it.copy(
                    photoCurves = computed.first,
                    photoHorizonCurve = computed.second,
                    photoPinholeOutline = computed.third
                )
            }
        }
    }

    private fun computePhotoOverlayData(
        overlay: PhotoOverlayState,
        meta: PhotoExifMetadata,
        config: CameraConfig,
        metrics: OpticsMetrics,
        location: GeoLocation,
        window: AstronomicalWindow,
        atmosphere: AtmosphereSettings,
        horizonProfile: HorizonObstructionProfile
    ): Triple<List<SolarTrailCurve>, List<Pair<Float, Float>>, List<List<Pair<Float, Float>>>> {
        val (fovH, fovV) = PhotoExifHelper.computeRectilinearFov(
            orientedWidthPx = meta.imageWidthPx,
            orientedHeightPx = meta.imageHeightPx,
            focal35mm = overlay.activeFocal35mm
        )
        val curves = SolarAstronomyEngine.simulateRectilinearPhotoTrails(
            photoAzimuthDeg = overlay.overlayAzimuthDeg,
            photoTiltDeg = overlay.overlayTiltDeg,
            photoFovH = fovH,
            photoFovV = fovV,
            location = location,
            window = window,
            atmosphere = atmosphere,
            horizonProfile = horizonProfile
        )
        val horizon = SolarAstronomyEngine.computeRectilinearHorizonCurve(
            photoAzimuthDeg = overlay.overlayAzimuthDeg,
            photoTiltDeg = overlay.overlayTiltDeg,
            photoFovH = fovH,
            photoFovV = fovV,
            horizonProfile = horizonProfile
        )
        val outline = SolarAstronomyEngine.computeRectilinearPinholeFrameOutline(
            config = config,
            metrics = metrics,
            photoAzimuthDeg = overlay.overlayAzimuthDeg,
            photoTiltDeg = overlay.overlayTiltDeg,
            photoFovH = fovH,
            photoFovV = fovV
        )
        return Triple(curves, horizon, outline)
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun postSnackbar(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    private fun recalculateAll(
        config: CameraConfig,
        location: GeoLocation,
        window: AstronomicalWindow,
        atmosphere: AtmosphereSettings,
        horizonProfile: HorizonObstructionProfile
    ) {
        val metrics = PinholeOpticsEngine.computeMetrics(config)
        val ephemeris = SolarAstronomyEngine.computeEphemerisSummary(location.latitude)

        val gridKey = HistoricalWeatherService.gridKeyFor(location.latitude, location.longitude)
        val cachedClim = climatologyCache[gridKey]
            ?: _uiState.value.climatology?.takeIf { it.gridKey == gridKey }
        val summary = cachedClim?.let { HistoricalWeatherService.summarizeWindow(it, window) }

        val effectiveAtmosphere = if (atmosphere.useHistoricalClimate && cachedClim != null && summary != null) {
            atmosphere.copy(
                cloudCoverPercent = summary.meanCloudCoverPercent,
                historicalDailyCloudCover = cachedClim.smoothedDailyCloudCover
            )
        } else if (cachedClim == null && atmosphere.historicalDailyCloudCover.isNotEmpty()) {
            atmosphere.copy(historicalDailyCloudCover = emptyList())
        } else {
            atmosphere
        }

        val needsClimateRefetch = atmosphere.useHistoricalClimate && cachedClim == null

        // Immediately reflect lightweight UI values so sliders and compass move with zero latency
        _uiState.update {
            it.copy(
                cameraConfig = config,
                location = location,
                window = window,
                atmosphere = effectiveAtmosphere,
                horizonProfile = horizonProfile,
                metrics = metrics,
                ephemeris = ephemeris,
                climatology = cachedClim,
                windowClimateSummary = summary,
                climateError = if (cachedClim != null) null else it.climateError
            )
        }

        if (needsClimateRefetch) {
            fetchClimateForLocation(location.latitude, location.longitude, showSuccessSnackbar = false)
        }

        val currentDay = _uiState.value.sunRayDayOfYear
        val currentHour = _uiState.value.sunRayHour
        val sunRayEnabled = _uiState.value.sunRayEnabled
        val currentOverlay = _uiState.value.photoOverlay

        recalcJob?.cancel()
        recalcJob = viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                val (curves, coverage) = SolarAstronomyEngine.simulateSunTrails(
                    config = config,
                    metrics = metrics,
                    location = location,
                    window = window,
                    atmosphere = effectiveAtmosphere,
                    horizonProfile = horizonProfile
                )

                val arcsKey = DomeArcsCacheKey(location, window, effectiveAtmosphere, horizonProfile)
                val domeArcs3D = if (arcsKey == cachedArcsKey && cachedDomeArcs.isNotEmpty()) {
                    cachedDomeArcs
                } else {
                    SolarAstronomyEngine.simulateDomeArcs3D(
                        location = location,
                        window = window,
                        atmosphere = effectiveAtmosphere,
                        horizonProfile = horizonProfile
                    ).also {
                        cachedArcsKey = arcsKey
                        cachedDomeArcs = it
                    }
                }

                val horizon = SolarAstronomyEngine.computeHorizonCurve(config, metrics, horizonProfile)
                val sunRay = if (sunRayEnabled) {
                    SolarAstronomyEngine.computeSunRaySample3D(
                        dayOfYear = currentDay,
                        solarHour = currentHour,
                        config = config,
                        metrics = metrics,
                        location = location,
                        atmosphere = effectiveAtmosphere,
                        horizonProfile = horizonProfile
                    )
                } else null

                val photoData = currentOverlay.metadata?.let { meta ->
                    computePhotoOverlayData(
                        overlay = currentOverlay,
                        meta = meta,
                        config = config,
                        metrics = metrics,
                        location = location,
                        window = window,
                        atmosphere = effectiveAtmosphere,
                        horizonProfile = horizonProfile
                    )
                }

                listOf(curves to coverage, domeArcs3D, horizon to sunRay, photoData)
            }

            @Suppress("UNCHECKED_CAST")
            val curvesPair = result[0] as Pair<List<SolarTrailCurve>, SolarCoverageStats>
            @Suppress("UNCHECKED_CAST")
            val domeArcs = result[1] as List<SolarDomeArc3D>
            @Suppress("UNCHECKED_CAST")
            val horizonPair = result[2] as Pair<List<Pair<Float, Float>>, SunRaySample3D?>
            @Suppress("UNCHECKED_CAST")
            val photoData = result[3] as Triple<List<SolarTrailCurve>, List<Pair<Float, Float>>, List<List<Pair<Float, Float>>>>?

            _uiState.update {
                it.copy(
                    curves = curvesPair.first,
                    coverage = curvesPair.second,
                    domeArcs3D = domeArcs,
                    horizonCurve = horizonPair.first,
                    sunRaySample = horizonPair.second,
                    photoCurves = photoData?.first ?: emptyList(),
                    photoHorizonCurve = photoData?.second ?: emptyList(),
                    photoPinholeOutline = photoData?.third ?: emptyList()
                )
            }
        }
    }
}

