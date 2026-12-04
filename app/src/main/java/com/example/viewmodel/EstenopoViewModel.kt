package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActiveSimulatorSession
import com.example.data.BackupRestoreManager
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
import com.example.i18n.AppLanguage
import com.example.i18n.DomainLocalizer
import com.example.i18n.ExposureSeedLocalizer
import com.example.i18n.OpticsLocalizer
import com.example.i18n.ViewModelMessages
import com.example.i18n.stringsFor
import com.example.service.HistoricalWeatherService
import com.example.service.ImageExportHelper
import com.example.service.LocationHelper
import com.example.service.PdfBlueprintData
import com.example.service.PdfReportGenerator
import com.example.service.PhotoExifHelper
import com.example.service.PickupReminderScheduler
import com.example.service.PlaceSearchResult
import com.example.service.PlaceSearchService
import com.example.service.VisualizationBitmapRenderer
import com.example.ui.components.Camera3DViewMode
import com.example.ui.components.ViewerDisplayMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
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

data class PdfExportOptions(
    val includePaper: Boolean = false,
    val include3D: Boolean = false,
    val includePhoto: Boolean = false,
    val includeTrails: Boolean = true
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
    val placeSearchQuery: String = "",
    val placeSearchResults: List<PlaceSearchResult> = emptyList(),
    val isSearchingPlaces: Boolean = false,
    val placeSearchNoResults: Boolean = false,
    val selectedMapDeploymentId: Int? = null,
    val paperNegativeView: Boolean = false,
    val viewMode3D: Camera3DViewMode = Camera3DViewMode.ORBIT,
    val pdfExportOptions: PdfExportOptions = PdfExportOptions(),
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

    val appLanguage: StateFlow<AppLanguage> = repository.appLanguage
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppLanguage.SYSTEM)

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
    private var sessionSaveJob: Job? = null
    private var placeSearchJob: Job? = null
    private var persistSessionEnabled = false
    private val climatologyCache = mutableMapOf<String, LocationClimatology>()
    private var cachedArcsKey: DomeArcsCacheKey? = null
    private var cachedDomeArcs: List<SolarDomeArc3D> = emptyList()
    private var lastResolvedLanguage: AppLanguage = AppLanguage.resolve(AppLanguage.SYSTEM)

    private fun activeLang(): AppLanguage = lastResolvedLanguage

    init {
        val s = _uiState.value
        runCatching {
            recalculateAll(
                config = s.cameraConfig,
                location = s.location,
                window = s.window,
                atmosphere = s.atmosphere,
                horizonProfile = s.horizonProfile,
                languageOverride = lastResolvedLanguage
            )
        }
        viewModelScope.launch {
            try {
                repository.ensureSeeded()
                val restored = repository.readActiveSessionOnce()
                if (restored != null) {
                    recalculateAll(
                        config = restored.cameraConfig,
                        location = restored.location,
                        window = restored.window,
                        atmosphere = restored.atmosphere,
                        horizonProfile = restored.horizonProfile,
                        languageOverride = lastResolvedLanguage
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep default initial simulator state if local storage recovery fails
            } finally {
                persistSessionEnabled = true
            }
        }
        viewModelScope.launch {
            repository.appLanguage
                .catch { emit(AppLanguage.SYSTEM) }
                .distinctUntilChanged()
                .collect { selected ->
                    val resolved = AppLanguage.resolve(selected)
                    if (resolved != lastResolvedLanguage) {
                        lastResolvedLanguage = resolved
                        val cur = _uiState.value
                        recalculateAll(
                            config = cur.cameraConfig,
                            location = cur.location,
                            window = cur.window,
                            atmosphere = cur.atmosphere,
                            horizonProfile = cur.horizonProfile,
                            languageOverride = resolved
                        )
                    }
                }
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun toggleNegativePaper() {
        _uiState.update { it.copy(paperNegativeView = !it.paperNegativeView) }
    }

    fun setViewMode3D(mode: Camera3DViewMode) {
        _uiState.update { it.copy(viewMode3D = mode) }
    }

    fun updatePdfExportOptions(transform: (PdfExportOptions) -> PdfExportOptions) {
        _uiState.update { it.copy(pdfExportOptions = transform(it.pdfExportOptions)) }
    }

    fun toggleTheme() {
        viewModelScope.launch {
            repository.setDarkTheme(!isDarkTheme.value)
        }
    }

    fun setAppLanguage(language: AppLanguage) {
        val resolved = AppLanguage.resolve(language)
        lastResolvedLanguage = resolved
        val cur = _uiState.value
        recalculateAll(
            config = cur.cameraConfig,
            location = cur.location,
            window = cur.window,
            atmosphere = cur.atmosphere,
            horizonProfile = cur.horizonProfile,
            languageOverride = resolved
        )
        viewModelScope.launch {
            repository.setAppLanguage(language)
        }
    }

    fun saveGoogleMapsApiKey(apiKey: String) {
        val cleaned = apiKey.trim()
        val lang = activeLang()
        viewModelScope.launch {
            repository.setGoogleMapsApiKey(cleaned)
            postSnackbar(
                if (cleaned.isNotEmpty()) ViewModelMessages.mapsKeySaved(lang)
                else ViewModelMessages.mapsKeyRemoved(lang)
            )
        }
    }

    fun clearGoogleMapsApiKey() {
        val lang = activeLang()
        viewModelScope.launch {
            repository.setGoogleMapsApiKey("")
            postSnackbar(ViewModelMessages.mapsKeyRemoved(lang))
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
        postSnackbar(ViewModelMessages.cutApplied(activeLang(), label, widthMm.toInt(), heightMm.toInt()))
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
            val lang = activeLang()
            val rawSummary = HistoricalWeatherService.summarizeWindow(cached, current.window)
            val summary = DomainLocalizer.localizeClimateSummary(rawSummary, cached, lang)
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
            postSnackbar(ViewModelMessages.era5Applied(lang, summary.meanCloudCoverPercent))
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
            val lang = activeLang()
            result.fold(
                onSuccess = { clim ->
                    climatologyCache[clim.gridKey] = clim
                    val latest = _uiState.value
                    val currentGridKey = HistoricalWeatherService.gridKeyFor(latest.location.latitude, latest.location.longitude)
                    if (currentGridKey == clim.gridKey) {
                        val rawSummary = HistoricalWeatherService.summarizeWindow(clim, latest.window)
                        val summary = DomainLocalizer.localizeClimateSummary(rawSummary, clim, lang)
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
                            postSnackbar(
                                ViewModelMessages.era5Downloaded(
                                    lang, clim.startYear, clim.endYear, summary.meanCloudCoverPercent
                                )
                            )
                        }
                    } else {
                        _uiState.update { it.copy(isLoadingClimate = false) }
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoadingClimate = false,
                            climateError = ViewModelMessages.climateError(lang, error.message)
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
        postSnackbar(ViewModelMessages.rayleighApplied(activeLang(), "%.2f".format(rounded)))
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
        postSnackbar(ViewModelMessages.optimalFocalApplied(activeLang(), roundedFocal.toInt(), "%.2f".format(rayleigh)))
    }

    fun updateLocation(
        latitude: Double,
        longitude: Double,
        autoOrient: Boolean = false,
        customLabel: String? = null
    ) {
        val clampedLat = latitude.coerceIn(-85.0, 85.0)
        val clampedLon = longitude.coerceIn(-180.0, 180.0)
        val resolvedLabel = customLabel?.takeIf { it.isNotBlank() }
            ?: "${"%.4f".format(clampedLat)}°, ${"%.4f".format(clampedLon)}°"
        val newLocation = GeoLocation(clampedLat, clampedLon, resolvedLabel)
        val ephem = SolarAstronomyEngine.computeEphemerisSummary(clampedLat)
        val current = _uiState.value
        val newWindow = if (current.window.type != AstronomicalWindowType.CUSTOM) {
            SolarAstronomyEngine.buildWindowForType(
                type = current.window.type,
                year = current.window.year,
                isNorthernHemisphere = ephem.isNorthernHemisphere
            )
        } else {
            current.window
        }
        val newConfig = if (autoOrient) {
            val baseConfig = current.cameraConfig.copy(azimuthDeg = ephem.recommendedAzimuthDeg)
            val metrics = PinholeOpticsEngine.computeMetrics(baseConfig)
            val optimalTilt = round(
                SolarAstronomyEngine.computeOptimalFramingTiltDeg(
                    config = baseConfig,
                    metrics = metrics,
                    location = newLocation,
                    window = newWindow,
                    atmosphere = current.atmosphere,
                    targetAzimuthDeg = ephem.recommendedAzimuthDeg
                )
            )
            baseConfig.copy(tiltDeg = optimalTilt)
        } else {
            current.cameraConfig
        }
        _uiState.update { it.copy(selectedMapDeploymentId = null) }
        recalculateAll(newConfig, newLocation, newWindow, current.atmosphere, current.horizonProfile)
    }

    fun updatePlaceSearchQuery(query: String) {
        _uiState.update {
            it.copy(
                placeSearchQuery = query,
                placeSearchNoResults = false,
                placeSearchResults = if (query.isBlank()) emptyList() else it.placeSearchResults
            )
        }
    }

    fun clearPlaceSearch() {
        placeSearchJob?.cancel()
        _uiState.update {
            it.copy(
                placeSearchQuery = "",
                placeSearchResults = emptyList(),
                isSearchingPlaces = false,
                placeSearchNoResults = false
            )
        }
    }

    fun searchPlaces(rawQuery: String = _uiState.value.placeSearchQuery) {
        val query = rawQuery.trim()
        if (query.length < 2) {
            _uiState.update { it.copy(placeSearchResults = emptyList(), placeSearchNoResults = false) }
            return
        }
        placeSearchJob?.cancel()
        _uiState.update { it.copy(isSearchingPlaces = true, placeSearchNoResults = false) }
        placeSearchJob = viewModelScope.launch {
            val lang = activeLang()
            val result = PlaceSearchService.searchPlaces(getApplication(), query, lang)
            result.fold(
                onSuccess = { list ->
                    _uiState.update {
                        it.copy(
                            placeSearchResults = list,
                            isSearchingPlaces = false,
                            placeSearchNoResults = list.isEmpty()
                        )
                    }
                },
                onFailure = {
                    _uiState.update { it.copy(isSearchingPlaces = false, placeSearchResults = emptyList()) }
                    postSnackbar(ViewModelMessages.placeSearchError(lang))
                }
            )
        }
    }

    fun selectPlaceSearchResult(place: PlaceSearchResult) {
        val shortLabel = place.displayName
            .split(",")
            .take(2)
            .joinToString(",")
            .trim()
            .take(48)
        _uiState.update {
            it.copy(
                placeSearchQuery = shortLabel,
                placeSearchResults = emptyList(),
                placeSearchNoResults = false
            )
        }
        updateLocation(place.latitude, place.longitude, autoOrient = false, customLabel = shortLabel)
    }

    fun selectMapDeployment(deploymentId: Int?) {
        _uiState.update { it.copy(selectedMapDeploymentId = deploymentId) }
    }

    fun openFieldCameraOnMap(dep: DeployedCameraEntity) {
        val loc = GeoLocation(dep.latitude, dep.longitude, dep.locationLabel)
        val current = _uiState.value
        _uiState.update {
            it.copy(
                selectedMapDeploymentId = dep.id,
                activeTab = AppTab.MAP
            )
        }
        recalculateAll(current.cameraConfig, loc, current.window, current.atmosphere, current.horizonProfile)
    }

    fun autoOrientCameraForLocation() {
        val current = _uiState.value
        val ephem = current.ephemeris
        val baseConfig = current.cameraConfig.copy(azimuthDeg = ephem.recommendedAzimuthDeg)
        val metrics = PinholeOpticsEngine.computeMetrics(baseConfig)
        val optimalTilt = round(
            SolarAstronomyEngine.computeOptimalFramingTiltDeg(
                config = baseConfig,
                metrics = metrics,
                location = current.location,
                window = current.window,
                atmosphere = current.atmosphere,
                targetAzimuthDeg = ephem.recommendedAzimuthDeg
            )
        )
        val updated = baseConfig.copy(tiltDeg = optimalTilt)
        recalculateAll(updated, current.location, current.window, current.atmosphere, current.horizonProfile)
        postSnackbar(
            ViewModelMessages.autoOriented(activeLang(), ephem.isNorthernHemisphere, optimalTilt.toInt())
        )
    }

    fun requestGpsLocation() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLocatingGps = true, gpsStatusMessage = null) }
            val coords = withContext(Dispatchers.IO) {
                LocationHelper.fetchCurrentCoordinates(getApplication())
            }
            val lang = activeLang()
            if (coords != null) {
                val (lat, lon) = coords
                updateLocation(latitude = lat, longitude = lon, autoOrient = true)
                _uiState.update {
                    it.copy(
                        isLocatingGps = false,
                        gpsStatusMessage = ViewModelMessages.gpsUpdated(lang)
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isLocatingGps = false,
                        gpsStatusMessage = ViewModelMessages.gpsUnavailable(lang)
                    )
                }
            }
        }
    }

    fun notifyLocationPermissionDenied() {
        _uiState.update {
            it.copy(
                isLocatingGps = false,
                gpsStatusMessage = ViewModelMessages.gpsDenied(activeLang())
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
        val updated = current.window.copy(year = year.coerceIn(2020, 2040))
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
        val lang = activeLang()
        val strings = stringsFor(lang)
        val localized = ExposureSeedLocalizer.localize(preset, lang, strings)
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
                customLabel = localized.title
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
            preset.recommendedPaper.contains("Película", ignoreCase = true) ||
                preset.recommendedPaper.contains("Film", ignoreCase = true) ||
                preset.recommendedPaper.contains("Película", ignoreCase = true) -> PaperType.FILM_BW_100
            else -> current.cameraConfig.paperType
        }

        val updatedConfig = current.cameraConfig.copy(paperType = matchedPaper)
        recalculateAll(updatedConfig, current.location, newWindow, current.atmosphere, current.horizonProfile)
        _uiState.update {
            it.copy(
                activeTab = AppTab.SIMULATOR,
                snackbarMessage = ViewModelMessages.presetApplied(lang, localized.title)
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
        val lang = activeLang()
        val strings = stringsFor(lang)
        viewModelScope.launch {
            val days = if (endDay >= startDay) (endDay - startDay) + 1 else (365 - startDay) + endDay + 1
            val entity = ExposurePresetEntity(
                title = title.trim(),
                category = category,
                windowTypeName = AstronomicalWindowType.CUSTOM.name,
                startDayOfYear = startDay,
                endDayOfYear = endDay,
                durationLabel = "$days ${strings.daysUnit} (${DomainLocalizer.formatDayOfYear(startDay, lang)} – ${DomainLocalizer.formatDayOfYear(endDay, lang)})",
                idealFStopRange = idealFStop.ifBlank { "f/180 – f/240" },
                recommendedPaper = paper,
                climateNote = ViewModelMessages.customClimateNote(lang),
                description = notes.ifBlank { ViewModelMessages.customDefaultDesc(lang) },
                isCustom = true
            )
            repository.insertCustomExposure(entity)
            postSnackbar(ViewModelMessages.exposureSaved(lang))
        }
    }

    fun deleteCustomExposure(id: Int) {
        val lang = activeLang()
        viewModelScope.launch {
            repository.deleteCustomExposure(id)
            postSnackbar(ViewModelMessages.recordDeleted(lang))
        }
    }

    fun saveCurrentCameraProfile(customName: String) {
        val state = _uiState.value
        val cfg = state.cameraConfig
        val loc = state.location
        val lang = activeLang()
        viewModelScope.launch {
            repository.saveCamera(
                SavedCameraEntity(
                    name = customName.trim().ifBlank { DomainLocalizer.containerPresetName(cfg.presetId, cfg.name, lang) },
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
            postSnackbar(ViewModelMessages.profileSaved(lang))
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
        postSnackbar(ViewModelMessages.profileLoaded(activeLang(), saved.name))
    }

    fun deleteSavedCamera(id: Int) {
        val lang = activeLang()
        viewModelScope.launch {
            repository.deleteSavedCamera(id)
            postSnackbar(ViewModelMessages.profileDeleted(lang))
        }
    }

    fun registerFieldDeployment(
        spotName: String,
        durationDays: Int,
        scheduleReminder: Boolean,
        notes: String,
        spotPhotoUri: String = ""
    ) {
        val state = _uiState.value
        val cfg = state.cameraConfig
        val loc = state.location
        val now = System.currentTimeMillis()
        val pickupAt = now + durationDays.coerceAtLeast(1) * 86_400_000L
        val lang = activeLang()
        val localizedCamName = DomainLocalizer.containerPresetName(cfg.presetId, cfg.name, lang)
        val cleanName = spotName.trim().ifBlank { "$localizedCamName (${loc.label})" }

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
                    notes = notes.trim(),
                    spotPhotoUri = spotPhotoUri.trim()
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
            postSnackbar(ViewModelMessages.deploymentRegistered(lang, scheduleReminder, durationDays))
        }
    }

    fun updateDeploymentDetails(id: Int, notes: String, spotPhotoUri: String) {
        val lang = activeLang()
        viewModelScope.launch {
            repository.updateDeploymentDetails(id, notes.trim(), spotPhotoUri.trim())
            postSnackbar(ViewModelMessages.deploymentUpdated(lang))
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
        _uiState.update {
            it.copy(
                activeTab = AppTab.SIMULATOR,
                snackbarMessage = ViewModelMessages.deploymentLoaded(activeLang(), dep.name)
            )
        }
    }

    fun setDeploymentCollected(id: Int, collected: Boolean) {
        val lang = activeLang()
        viewModelScope.launch {
            repository.setDeploymentCollected(id, collected)
            if (collected) {
                PickupReminderScheduler.cancelReminder(getApplication(), id)
            } else {
                val dep = repository.getDeploymentById(id)
                if (dep != null && dep.reminderEnabled && dep.pickupAtMillis > System.currentTimeMillis()) {
                    PickupReminderScheduler.schedulePickupReminder(
                        context = getApplication(),
                        deploymentId = dep.id,
                        cameraName = dep.name,
                        locationLabel = dep.locationLabel,
                        pickupAtMillis = dep.pickupAtMillis
                    )
                }
            }
            postSnackbar(ViewModelMessages.deploymentCollectedChanged(lang, collected))
        }
    }

    fun deleteDeployment(id: Int) {
        val lang = activeLang()
        viewModelScope.launch {
            PickupReminderScheduler.cancelReminder(getApplication(), id)
            repository.deleteDeployment(id)
            _uiState.update {
                if (it.selectedMapDeploymentId == id) it.copy(selectedMapDeploymentId = null) else it
            }
            postSnackbar(ViewModelMessages.deploymentDeleted(lang))
        }
    }

    fun exportPdfToUri(uri: Uri, captured3DBitmap: Bitmap? = null) {
        val lang = activeLang()
        viewModelScope.launch {
            val data = buildPdfData(captured3DBitmap)
            val ok = withContext(Dispatchers.IO) {
                PdfReportGenerator.writePdfToUri(getApplication(), uri, data)
            }
            postSnackbar(ViewModelMessages.pdfSavedResult(lang, ok))
        }
    }

    suspend fun generateShareablePdf(captured3DBitmap: Bitmap? = null): File? {
        val data = buildPdfData(captured3DBitmap)
        return withContext(Dispatchers.IO) {
            PdfReportGenerator.generateShareablePdfFile(getApplication(), data)
        }
    }

    suspend fun renderVisualizationBitmap(
        mode: ViewerDisplayMode,
        isNegativePaper: Boolean,
        viewMode3D: Camera3DViewMode,
        captured3DBitmap: Bitmap? = null
    ): Bitmap? {
        val s = _uiState.value
        val lang = activeLang()
        if (mode == ViewerDisplayMode.PHOTO_OVERLAY && s.photoOverlay.metadata == null) {
            postSnackbar(ViewModelMessages.photoRequiredForDownload(lang))
            return null
        }
        return withContext(Dispatchers.Default) {
            when (mode) {
                ViewerDisplayMode.PAPER_REAL -> VisualizationBitmapRenderer.renderPaperBitmap(
                    config = s.cameraConfig,
                    metrics = s.metrics,
                    window = s.window,
                    curves = s.curves,
                    horizonCurve = s.horizonCurve,
                    horizonProfile = s.horizonProfile,
                    isNegativeView = isNegativePaper
                )
                ViewerDisplayMode.SIM_3D -> {
                    if (captured3DBitmap != null && !captured3DBitmap.isRecycled) {
                        captured3DBitmap
                    } else {
                        VisualizationBitmapRenderer.renderDome3DBitmap(
                            config = s.cameraConfig,
                            metrics = s.metrics,
                            domeArcs = s.domeArcs3D,
                            horizonProfile = s.horizonProfile,
                            sunRaySample = if (s.sunRayEnabled) s.sunRaySample else null,
                            viewMode = viewMode3D,
                            compassDirections = stringsFor(lang).compassDirections
                        )
                    }
                }
                ViewerDisplayMode.PHOTO_OVERLAY -> VisualizationBitmapRenderer.renderPhotoOverlayBitmap(
                    context = getApplication(),
                    photoOverlay = s.photoOverlay,
                    photoCurves = s.photoCurves,
                    photoHorizonCurve = s.photoHorizonCurve,
                    photoPinholeOutline = s.photoPinholeOutline
                )
                ViewerDisplayMode.TECHNICAL_TRAILS -> VisualizationBitmapRenderer.renderTechnicalTrailsBitmap(
                    metrics = s.metrics,
                    curves = s.curves,
                    horizonCurve = s.horizonCurve
                )
            }
        }
    }

    suspend fun saveBitmapToGallery(bitmap: Bitmap, mode: ViewerDisplayMode): String {
        val lang = activeLang()
        val filename = ImageExportHelper.buildSuggestedFilename(mode, _uiState.value.cameraConfig.name)
        val ok = withContext(Dispatchers.IO) {
            try {
                ImageExportHelper.saveBitmapToGallery(getApplication(), bitmap, filename)
            } finally {
                if (!bitmap.isRecycled) bitmap.recycle()
            }
        }
        val msg = if (ok) ViewModelMessages.imageSavedToGallery(lang) else ViewModelMessages.imageSaveError(lang)
        postSnackbar(msg)
        return msg
    }

    fun saveBitmapToUri(uri: Uri, bitmap: Bitmap, onComplete: ((String) -> Unit)? = null) {
        val lang = activeLang()
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    ImageExportHelper.writeBitmapToUri(getApplication(), uri, bitmap)
                } finally {
                    if (!bitmap.isRecycled) bitmap.recycle()
                }
            }
            val msg = if (ok) ViewModelMessages.imageSavedToGallery(lang) else ViewModelMessages.imageSaveError(lang)
            postSnackbar(msg)
            onComplete?.invoke(msg)
        }
    }

    private fun buildPdfData(captured3DBitmap: Bitmap? = null): PdfBlueprintData {
        val s = _uiState.value
        val opts = s.pdfExportOptions
        return PdfBlueprintData(
            config = s.cameraConfig,
            metrics = s.metrics,
            location = s.location,
            window = s.window,
            ephemeris = s.ephemeris,
            curves = s.curves,
            coverage = s.coverage,
            horizonProfile = s.horizonProfile,
            language = activeLang(),
            includePaper = opts.includePaper,
            paperNegativeView = s.paperNegativeView,
            include3D = opts.include3D,
            includePhoto = opts.includePhoto && s.photoOverlay.metadata != null,
            includeTrails = opts.includeTrails,
            photoOverlay = s.photoOverlay,
            photoCurves = s.photoCurves,
            photoHorizonCurve = s.photoHorizonCurve,
            photoPinholeOutline = s.photoPinholeOutline,
            domeArcs3D = s.domeArcs3D,
            viewMode3D = s.viewMode3D,
            sunRaySample = if (s.sunRayEnabled) s.sunRaySample else null,
            captured3DBitmap = captured3DBitmap
        )
    }

    fun createTempPhotoUri(): Uri = PhotoExifHelper.createCapturedPhotoUri(getApplication())

    fun loadPhotoWithExif(uri: Uri) {
        val lang = activeLang()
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

            val modelTag = meta.cameraMakeModel ?: ViewModelMessages.photoLoadedTag(lang)
            val estSuffix = stringsFor(lang).photoEstTag
            val exifSuffix = stringsFor(lang).photoExifTag
            val focalTag = if (meta.isFocalEstimated) {
                "~${meta.effectiveFocal35mm.toInt()} mm $estSuffix"
            } else {
                "${meta.effectiveFocal35mm.toInt()} mm $exifSuffix"
            }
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
        postSnackbar(ViewModelMessages.photoGpsApplied(activeLang()))
    }

    fun syncSimulatorToPhotoOrientation() {
        val overlay = _uiState.value.photoOverlay
        if (overlay.metadata == null) return
        val az = ((overlay.overlayAzimuthDeg % 360.0) + 360.0) % 360.0
        val tilt = overlay.overlayTiltDeg.coerceIn(-20.0, 60.0)
        updateCameraConfig { it.copy(azimuthDeg = az, tiltDeg = tilt) }
        postSnackbar(ViewModelMessages.photoOrientationSynced(activeLang(), az.toInt(), tilt.toInt()))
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

    fun calibrateHorizonFromPhotoPoints(pointsUv: List<Pair<Float, Float>>) {
        val s = _uiState.value
        val meta = s.photoOverlay.metadata ?: return
        if (pointsUv.isEmpty()) return
        val (fovH, fovV) = PhotoExifHelper.computeRectilinearFov(
            orientedWidthPx = meta.imageWidthPx,
            orientedHeightPx = meta.imageHeightPx,
            focal35mm = s.photoOverlay.activeFocal35mm
        )
        val calibrated = SolarAstronomyEngine.calibrateHorizonFromPhotoPoints(
            pointsUv = pointsUv,
            photoAzimuthDeg = s.photoOverlay.overlayAzimuthDeg,
            photoTiltDeg = s.photoOverlay.overlayTiltDeg,
            photoFovH = fovH,
            photoFovV = fovV,
            baseProfile = s.horizonProfile
        )
        val overlayWithGuide = s.photoOverlay.copy(showHorizonGuide = true)
        _uiState.update { it.copy(photoOverlay = overlayWithGuide) }
        recalculateAll(s.cameraConfig, s.location, s.window, s.atmosphere, calibrated)
        postSnackbar(ViewModelMessages.horizonCalibratedFromPhoto(activeLang()))
    }

    fun exportBackupToUri(uri: Uri) {
        val lang = activeLang()
        val s = _uiState.value
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val session = ActiveSimulatorSession(
                        cameraConfig = s.cameraConfig,
                        location = s.location,
                        window = s.window,
                        atmosphere = s.atmosphere,
                        horizonProfile = s.horizonProfile
                    )
                    val payload = repository.exportBackupPayload(session)
                    val json = BackupRestoreManager.serializeBackup(payload)
                    val out = getApplication<Application>().contentResolver.openOutputStream(uri)
                        ?: error("Cannot open output stream")
                    out.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                    payload.savedCameras.size + payload.deployedCameras.size + payload.customExposures.size
                }
            }
            res.fold(
                onSuccess = { count -> postSnackbar(ViewModelMessages.backupExported(lang, count)) },
                onFailure = { postSnackbar(ViewModelMessages.backupInvalid(lang)) }
            )
        }
    }

    fun importBackupFromUri(uri: Uri) {
        val lang = activeLang()
        viewModelScope.launch {
            val payload = withContext(Dispatchers.IO) {
                runCatching {
                    val text = getApplication<Application>().contentResolver.openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                        ?: return@runCatching null
                    BackupRestoreManager.deserializeBackup(text)
                }.getOrNull()
            }
            if (payload == null) {
                postSnackbar(ViewModelMessages.backupInvalid(lang))
                return@launch
            }
            val summary = repository.restoreBackupPayload(payload)
            payload.activeSession?.let { restored ->
                recalculateAll(
                    config = restored.cameraConfig,
                    location = restored.location,
                    window = restored.window,
                    atmosphere = restored.atmosphere,
                    horizonProfile = restored.horizonProfile
                )
            }
            val pendingReminders = repository.getPendingReminders()
            pendingReminders.forEach { dep ->
                PickupReminderScheduler.schedulePickupReminder(
                    context = getApplication(),
                    deploymentId = dep.id,
                    cameraName = dep.name,
                    locationLabel = dep.locationLabel,
                    pickupAtMillis = dep.pickupAtMillis
                )
            }
            val addedTotal = summary.savedAdded + summary.deployedAdded + summary.exposuresAdded
            postSnackbar(ViewModelMessages.backupImported(lang, addedTotal))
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
        val rawCurves = SolarAstronomyEngine.simulateRectilinearPhotoTrails(
            photoAzimuthDeg = overlay.overlayAzimuthDeg,
            photoTiltDeg = overlay.overlayTiltDeg,
            photoFovH = fovH,
            photoFovV = fovV,
            location = location,
            window = window,
            atmosphere = atmosphere,
            horizonProfile = horizonProfile
        )
        val curves = localizeTrailCurves(
            curves = rawCurves,
            isNorth = location.latitude >= 0.0,
            language = activeLang()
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

    private fun localizeTrailCurves(
        curves: List<SolarTrailCurve>,
        isNorth: Boolean,
        language: AppLanguage
    ): List<SolarTrailCurve> {
        val resolved = AppLanguage.resolve(language)
        if (resolved == AppLanguage.ES) return curves
        return curves.map { c ->
            c.copy(
                dateLabel = DomainLocalizer.formatDayOfYear(c.dayOfYear, resolved),
                eventTag = DomainLocalizer.solarEventTag(c.dayOfYear, isNorth, resolved)
            )
        }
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
        horizonProfile: HorizonObstructionProfile,
        languageOverride: AppLanguage? = null
    ) {
        val lang = AppLanguage.resolve(languageOverride ?: activeLang())
        val rawMetrics = PinholeOpticsEngine.computeMetrics(config)
        val metrics = OpticsLocalizer.localizeMetrics(config, rawMetrics, lang)
        val rawEphemeris = SolarAstronomyEngine.computeEphemerisSummary(location.latitude)
        val ephemeris = rawEphemeris.copy(
            hemisphereLabel = DomainLocalizer.hemisphereLabel(rawEphemeris.isNorthernHemisphere, lang)
        )

        val gridKey = HistoricalWeatherService.gridKeyFor(location.latitude, location.longitude)
        val cachedClim = climatologyCache[gridKey]
            ?: _uiState.value.climatology?.takeIf { it.gridKey == gridKey }
        val summary = cachedClim?.let {
            DomainLocalizer.localizeClimateSummary(
                HistoricalWeatherService.summarizeWindow(it, window),
                it,
                lang
            )
        }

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

        if (persistSessionEnabled) {
            sessionSaveJob?.cancel()
            sessionSaveJob = viewModelScope.launch {
                delay(400L)
                repository.saveActiveSession(
                    ActiveSimulatorSession(
                        cameraConfig = config,
                        location = location,
                        window = window,
                        atmosphere = effectiveAtmosphere,
                        horizonProfile = horizonProfile
                    )
                )
            }
        }

        val currentDay = _uiState.value.sunRayDayOfYear
        val currentHour = _uiState.value.sunRayHour
        val sunRayEnabled = _uiState.value.sunRayEnabled
        val currentOverlay = _uiState.value.photoOverlay

        recalcJob?.cancel()
        recalcJob = viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                val (rawCurves, rawCoverage) = SolarAstronomyEngine.simulateSunTrails(
                    config = config,
                    metrics = metrics,
                    location = location,
                    window = window,
                    atmosphere = effectiveAtmosphere,
                    horizonProfile = horizonProfile
                )
                val curves = localizeTrailCurves(rawCurves, ephemeris.isNorthernHemisphere, lang)
                val coverage = OpticsLocalizer.localizeCoverage(rawCoverage, ephemeris.isNorthernHemisphere, lang)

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
                    ephemeris = it.ephemeris.copy(recommendedTiltDeg = curvesPair.second.recommendedTiltDeg),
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

