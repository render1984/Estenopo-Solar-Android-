package com.example.data

import com.example.domain.AstronomicalWindow
import com.example.domain.AstronomicalWindowType
import com.example.domain.AtmosphereSettings
import com.example.domain.CameraConfig
import com.example.domain.ContainerGeometry
import com.example.domain.GeoLocation
import com.example.domain.HorizonObstructionProfile
import com.example.domain.PaperType
import com.example.domain.StandardDarkroomSheet
import com.example.util.SimpleJson
import com.example.util.asJsonArray
import com.example.util.asJsonObject
import com.example.util.optBoolean
import com.example.util.optDouble
import com.example.util.optDoubleOrNull
import com.example.util.optInt
import com.example.util.optLong
import com.example.util.optString
import com.example.util.optStringOrNull

data class ActiveSimulatorSession(
    val cameraConfig: CameraConfig = CameraConfig(),
    val location: GeoLocation = GeoLocation(),
    val window: AstronomicalWindow = AstronomicalWindow(),
    val atmosphere: AtmosphereSettings = AtmosphereSettings(),
    val horizonProfile: HorizonObstructionProfile = HorizonObstructionProfile.CLEAR
)

data class EstenopoBackupPayload(
    val version: Int = 1,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val activeSession: ActiveSimulatorSession? = null,
    val savedCameras: List<SavedCameraEntity> = emptyList(),
    val deployedCameras: List<DeployedCameraEntity> = emptyList(),
    val customExposures: List<ExposurePresetEntity> = emptyList()
)

object BackupRestoreManager {

    private const val BACKUP_FORMAT_ID = "estenopo_solar_backup"
    private const val BACKUP_VERSION = 1

    fun serializeSession(session: ActiveSimulatorSession): String {
        return SimpleJson.stringify(sessionToMap(session), pretty = false)
    }

    fun deserializeSession(jsonText: String): ActiveSimulatorSession? {
        if (jsonText.isBlank()) return null
        return try {
            val obj = SimpleJson.parse(jsonText).asJsonObject() ?: return null
            mapToSession(obj)
        } catch (_: Exception) {
            null
        }
    }

    fun serializeBackup(payload: EstenopoBackupPayload): String {
        val root = linkedMapOf<String, Any?>(
            "format" to BACKUP_FORMAT_ID,
            "version" to BACKUP_VERSION,
            "exportedAtMillis" to payload.exportedAtMillis
        )
        payload.activeSession?.let { root["activeSession"] = sessionToMap(it) }

        root["savedCameras"] = payload.savedCameras.map { cam ->
            linkedMapOf<String, Any?>(
                "name" to cam.name,
                "geometryName" to cam.geometryName,
                "diameterOrDepthMm" to cam.diameterOrDepthMm,
                "widthMm" to cam.widthMm,
                "heightMm" to cam.heightMm,
                "paperArcDegrees" to cam.paperArcDegrees,
                "pinholeDiameterMm" to cam.pinholeDiameterMm,
                "azimuthDeg" to cam.azimuthDeg,
                "tiltDeg" to cam.tiltDeg,
                "paperTypeName" to cam.paperTypeName,
                "latitude" to cam.latitude,
                "longitude" to cam.longitude,
                "locationLabel" to cam.locationLabel,
                "createdAt" to cam.createdAt
            )
        }

        root["deployedCameras"] = payload.deployedCameras.map { dep ->
            linkedMapOf<String, Any?>(
                "name" to dep.name,
                "geometryName" to dep.geometryName,
                "diameterOrDepthMm" to dep.diameterOrDepthMm,
                "widthMm" to dep.widthMm,
                "heightMm" to dep.heightMm,
                "paperArcDegrees" to dep.paperArcDegrees,
                "pinholeDiameterMm" to dep.pinholeDiameterMm,
                "azimuthDeg" to dep.azimuthDeg,
                "tiltDeg" to dep.tiltDeg,
                "paperTypeName" to dep.paperTypeName,
                "latitude" to dep.latitude,
                "longitude" to dep.longitude,
                "locationLabel" to dep.locationLabel,
                "installedAtMillis" to dep.installedAtMillis,
                "pickupAtMillis" to dep.pickupAtMillis,
                "reminderEnabled" to dep.reminderEnabled,
                "isCollected" to dep.isCollected,
                "notes" to dep.notes
            )
        }

        root["customExposures"] = payload.customExposures.map { exp ->
            linkedMapOf<String, Any?>(
                "title" to exp.title,
                "category" to exp.category,
                "windowTypeName" to exp.windowTypeName,
                "startDayOfYear" to exp.startDayOfYear,
                "endDayOfYear" to exp.endDayOfYear,
                "durationLabel" to exp.durationLabel,
                "idealFStopRange" to exp.idealFStopRange,
                "recommendedPaper" to exp.recommendedPaper,
                "climateNote" to exp.climateNote,
                "description" to exp.description
            )
        }

        return SimpleJson.stringify(root, pretty = true)
    }

    fun deserializeBackup(jsonText: String): EstenopoBackupPayload? {
        if (jsonText.isBlank()) return null
        return try {
            val root = SimpleJson.parse(jsonText).asJsonObject() ?: return null
            if (root.optString("format") != BACKUP_FORMAT_ID) return null

            val session = root["activeSession"].asJsonObject()?.let { mapToSession(it) }

            val savedList = root["savedCameras"].asJsonArray().orEmpty().mapNotNull { item ->
                val o = item.asJsonObject() ?: return@mapNotNull null
                SavedCameraEntity(
                    name = o.optString("name", "Camera"),
                    geometryName = o.optString("geometryName", ContainerGeometry.CYLINDER.name),
                    diameterOrDepthMm = o.optDouble("diameterOrDepthMm", 66.0),
                    widthMm = o.optDouble("widthMm", 66.0),
                    heightMm = o.optDouble("heightMm", 115.0),
                    paperArcDegrees = o.optDouble("paperArcDegrees", 280.0),
                    pinholeDiameterMm = o.optDouble("pinholeDiameterMm", 0.36),
                    azimuthDeg = o.optDouble("azimuthDeg", 180.0),
                    tiltDeg = o.optDouble("tiltDeg", 15.0),
                    paperTypeName = o.optString("paperTypeName", PaperType.FOMASPEED_PAN_N_312.name),
                    latitude = o.optDouble("latitude", 40.4168),
                    longitude = o.optDouble("longitude", -3.7038),
                    locationLabel = o.optString("locationLabel", "40.4168°, -3.7038°"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }

            val deployedList = root["deployedCameras"].asJsonArray().orEmpty().mapNotNull { item ->
                val o = item.asJsonObject() ?: return@mapNotNull null
                DeployedCameraEntity(
                    name = o.optString("name", "Field Camera"),
                    geometryName = o.optString("geometryName", ContainerGeometry.CYLINDER.name),
                    diameterOrDepthMm = o.optDouble("diameterOrDepthMm", 66.0),
                    widthMm = o.optDouble("widthMm", 66.0),
                    heightMm = o.optDouble("heightMm", 115.0),
                    paperArcDegrees = o.optDouble("paperArcDegrees", 280.0),
                    pinholeDiameterMm = o.optDouble("pinholeDiameterMm", 0.36),
                    azimuthDeg = o.optDouble("azimuthDeg", 180.0),
                    tiltDeg = o.optDouble("tiltDeg", 15.0),
                    paperTypeName = o.optString("paperTypeName", PaperType.FOMASPEED_PAN_N_312.name),
                    latitude = o.optDouble("latitude", 40.4168),
                    longitude = o.optDouble("longitude", -3.7038),
                    locationLabel = o.optString("locationLabel", "40.4168°, -3.7038°"),
                    installedAtMillis = o.optLong("installedAtMillis", System.currentTimeMillis()),
                    pickupAtMillis = o.optLong("pickupAtMillis", System.currentTimeMillis() + 86_400_000L * 30),
                    reminderEnabled = o.optBoolean("reminderEnabled", false),
                    isCollected = o.optBoolean("isCollected", false),
                    notes = o.optString("notes", ""),
                    spotPhotoUri = ""
                )
            }

            val customExposuresList = root["customExposures"].asJsonArray().orEmpty().mapNotNull { item ->
                val o = item.asJsonObject() ?: return@mapNotNull null
                val title = o.optString("title", "")
                if (title.isBlank()) return@mapNotNull null
                ExposurePresetEntity(
                    title = title,
                    category = o.optString("category", "Solarigrafía"),
                    windowTypeName = o.optString("windowTypeName", AstronomicalWindowType.CUSTOM.name),
                    startDayOfYear = o.optInt("startDayOfYear", 79).coerceIn(1, 365),
                    endDayOfYear = o.optInt("endDayOfYear", 172).coerceIn(1, 365),
                    durationLabel = o.optString("durationLabel", ""),
                    idealFStopRange = o.optString("idealFStopRange", "f/180 – f/240"),
                    recommendedPaper = o.optString("recommendedPaper", "Ilford Multigrade V RC"),
                    climateNote = o.optString("climateNote", ""),
                    description = o.optString("description", ""),
                    isCustom = true
                )
            }

            EstenopoBackupPayload(
                version = root.optInt("version", BACKUP_VERSION),
                exportedAtMillis = root.optLong("exportedAtMillis", System.currentTimeMillis()),
                activeSession = session,
                savedCameras = savedList,
                deployedCameras = deployedList,
                customExposures = customExposuresList
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun sessionToMap(session: ActiveSimulatorSession): Map<String, Any?> {
        val c = session.cameraConfig
        val l = session.location
        val w = session.window
        val a = session.atmosphere
        val camMap = linkedMapOf<String, Any?>(
            "presetId" to c.presetId,
            "name" to c.name,
            "geometry" to c.geometry.name,
            "diameterOrDepthMm" to c.diameterOrDepthMm,
            "widthMm" to c.widthMm,
            "heightMm" to c.heightMm,
            "paperArcDegrees" to c.paperArcDegrees,
            "targetSheet" to c.targetSheet.name,
            "pinholeDiameterMm" to c.pinholeDiameterMm,
            "pinholeVerticalOffsetMm" to c.pinholeVerticalOffsetMm,
            "azimuthDeg" to c.azimuthDeg,
            "tiltDeg" to c.tiltDeg,
            "paperType" to c.paperType.name,
            "targetBoxFovDeg" to c.targetBoxFovDeg
        )
        if (c.cylinderPaperHeightMm != null) {
            camMap["cylinderPaperHeightMm"] = c.cylinderPaperHeightMm
        }
        val winMap = linkedMapOf<String, Any?>(
            "type" to w.type.name,
            "year" to w.year,
            "startDayOfYear" to w.startDayOfYear,
            "endDayOfYear" to w.endDayOfYear
        )
        if (w.customLabel != null) {
            winMap["customLabel"] = w.customLabel
        }
        return linkedMapOf(
            "cameraConfig" to camMap,
            "location" to linkedMapOf(
                "latitude" to l.latitude,
                "longitude" to l.longitude,
                "label" to l.label
            ),
            "window" to winMap,
            "atmosphere" to linkedMapOf(
                "atmosphericRefraction" to a.atmosphericRefraction,
                "cloudyWeather" to a.cloudyWeather,
                "cloudCoverPercent" to a.cloudCoverPercent,
                "useHistoricalClimate" to a.useHistoricalClimate
            ),
            "horizonSectors" to session.horizonProfile.sectorElevationsDeg.map { it.toDouble() }
        )
    }

    private fun mapToSession(obj: Map<String, Any?>): ActiveSimulatorSession {
        val defaults = ActiveSimulatorSession()
        val cObj = obj["cameraConfig"].asJsonObject()
        val cam = if (cObj != null) {
            val geom = runCatching { ContainerGeometry.valueOf(cObj.optString("geometry")) }.getOrDefault(defaults.cameraConfig.geometry)
            val sheet = runCatching { StandardDarkroomSheet.valueOf(cObj.optString("targetSheet")) }.getOrDefault(defaults.cameraConfig.targetSheet)
            val paper = runCatching { PaperType.valueOf(cObj.optString("paperType")) }.getOrDefault(defaults.cameraConfig.paperType)
            CameraConfig(
                presetId = cObj.optString("presetId", defaults.cameraConfig.presetId),
                name = cObj.optString("name", defaults.cameraConfig.name),
                geometry = geom,
                diameterOrDepthMm = cObj.optDouble("diameterOrDepthMm", defaults.cameraConfig.diameterOrDepthMm),
                widthMm = cObj.optDouble("widthMm", defaults.cameraConfig.widthMm),
                heightMm = cObj.optDouble("heightMm", defaults.cameraConfig.heightMm),
                paperArcDegrees = cObj.optDouble("paperArcDegrees", defaults.cameraConfig.paperArcDegrees),
                cylinderPaperHeightMm = cObj.optDoubleOrNull("cylinderPaperHeightMm"),
                targetSheet = sheet,
                pinholeDiameterMm = cObj.optDouble("pinholeDiameterMm", defaults.cameraConfig.pinholeDiameterMm),
                pinholeVerticalOffsetMm = cObj.optDouble("pinholeVerticalOffsetMm", defaults.cameraConfig.pinholeVerticalOffsetMm),
                azimuthDeg = cObj.optDouble("azimuthDeg", defaults.cameraConfig.azimuthDeg),
                tiltDeg = cObj.optDouble("tiltDeg", defaults.cameraConfig.tiltDeg),
                paperType = paper,
                targetBoxFovDeg = cObj.optDouble("targetBoxFovDeg", defaults.cameraConfig.targetBoxFovDeg)
            )
        } else defaults.cameraConfig

        val lObj = obj["location"].asJsonObject()
        val loc = if (lObj != null) {
            GeoLocation(
                latitude = lObj.optDouble("latitude", defaults.location.latitude).coerceIn(-85.0, 85.0),
                longitude = lObj.optDouble("longitude", defaults.location.longitude).coerceIn(-180.0, 180.0),
                label = lObj.optString("label", defaults.location.label)
            )
        } else defaults.location

        val wObj = obj["window"].asJsonObject()
        val win = if (wObj != null) {
            val wType = runCatching { AstronomicalWindowType.valueOf(wObj.optString("type")) }.getOrDefault(defaults.window.type)
            AstronomicalWindow(
                type = wType,
                year = wObj.optInt("year", defaults.window.year).coerceIn(2020, 2040),
                startDayOfYear = wObj.optInt("startDayOfYear", defaults.window.startDayOfYear).coerceIn(1, 365),
                endDayOfYear = wObj.optInt("endDayOfYear", defaults.window.endDayOfYear).coerceIn(1, 365),
                customLabel = wObj.optStringOrNull("customLabel")
            )
        } else defaults.window

        val aObj = obj["atmosphere"].asJsonObject()
        val atm = if (aObj != null) {
            AtmosphereSettings(
                atmosphericRefraction = aObj.optBoolean("atmosphericRefraction", defaults.atmosphere.atmosphericRefraction),
                cloudyWeather = aObj.optBoolean("cloudyWeather", defaults.atmosphere.cloudyWeather),
                cloudCoverPercent = aObj.optInt("cloudCoverPercent", defaults.atmosphere.cloudCoverPercent).coerceIn(0, 95),
                useHistoricalClimate = aObj.optBoolean("useHistoricalClimate", defaults.atmosphere.useHistoricalClimate)
            )
        } else defaults.atmosphere

        val hArr = obj["horizonSectors"].asJsonArray()
        val horizon = if (hArr != null && hArr.size == 8) {
            HorizonObstructionProfile(
                List(8) { i ->
                    ((hArr[i] as? Number)?.toFloat() ?: 0f).coerceIn(0f, 60f)
                }
            )
        } else defaults.horizonProfile

        return ActiveSimulatorSession(
            cameraConfig = cam,
            location = loc,
            window = win,
            atmosphere = atm,
            horizonProfile = horizon
        )
    }
}
