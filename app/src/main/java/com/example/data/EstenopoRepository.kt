package com.example.data

import android.content.Context
import android.net.Uri
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.i18n.AppLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

private val Context.userPreferencesDataStore by preferencesDataStore(
    name = "estenopo_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

data class BackupRestoreSummary(
    val savedAdded: Int,
    val deployedAdded: Int,
    val exposuresAdded: Int,
    val sessionRestored: Boolean
)

class EstenopoRepository(
    private val context: Context,
    private val exposurePresetDao: ExposurePresetDao,
    private val savedCameraDao: SavedCameraDao,
    private val deployedCameraDao: DeployedCameraDao
) {
    private val keyDarkTheme = booleanPreferencesKey("dark_theme")
    private val keyGoogleMapsApiKey = stringPreferencesKey("google_maps_api_key")
    private val keyAppLanguage = stringPreferencesKey("app_language")
    private val keyActiveSessionJson = stringPreferencesKey("active_session_json")

    val exposurePresets: Flow<List<ExposurePresetEntity>> = exposurePresetDao.getAllExposurePresets()
    val savedCameras: Flow<List<SavedCameraEntity>> = savedCameraDao.getAllSavedCameras()
    val deployedCameras: Flow<List<DeployedCameraEntity>> = deployedCameraDao.getAllDeployments()

    val isDarkTheme: Flow<Boolean> = context.userPreferencesDataStore.data.map { prefs ->
        prefs[keyDarkTheme] ?: true // Dark Mode default for night/darkroom usability
    }

    val googleMapsApiKey: Flow<String> = context.userPreferencesDataStore.data.map { prefs ->
        prefs[keyGoogleMapsApiKey].orEmpty()
    }

    val appLanguage: Flow<AppLanguage> = context.userPreferencesDataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[keyAppLanguage])
    }

    suspend fun ensureSeeded() {
        exposurePresetDao.deleteBuiltInPaperReferenceSeeds()
        val existingTitles = exposurePresetDao.getPresetTitles().toSet()
        val missingSeeds = EstenopoDatabase.defaultExposureSeeds().filter { it.title !in existingTitles }
        if (missingSeeds.isNotEmpty()) {
            exposurePresetDao.insertAll(missingSeeds)
        }
    }

    suspend fun readActiveSessionOnce(): ActiveSimulatorSession? {
        val raw = context.userPreferencesDataStore.data.first()[keyActiveSessionJson] ?: return null
        return BackupRestoreManager.deserializeSession(raw)
    }

    suspend fun saveActiveSession(session: ActiveSimulatorSession) {
        val json = BackupRestoreManager.serializeSession(session)
        context.userPreferencesDataStore.edit { prefs ->
            prefs[keyActiveSessionJson] = json
        }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[keyDarkTheme] = enabled
        }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.getSharedPreferences(LANG_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SAVED_LANG, language.code)
            .apply()
        context.userPreferencesDataStore.edit { prefs ->
            prefs[keyAppLanguage] = language.code
        }
    }

    suspend fun setGoogleMapsApiKey(apiKey: String) {
        val cleaned = apiKey.trim()
        context.userPreferencesDataStore.edit { prefs ->
            if (cleaned.isEmpty()) {
                prefs.remove(keyGoogleMapsApiKey)
            } else {
                prefs[keyGoogleMapsApiKey] = cleaned
            }
        }
    }

    companion object {
        private const val LANG_PREFS_NAME = "estenopo_lang"
        private const val KEY_SAVED_LANG = "app_language"
        private const val SPOT_PHOTOS_DIR = "spot_photos"

        fun getSavedLanguage(context: Context): AppLanguage {
            val code = context.getSharedPreferences(LANG_PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_SAVED_LANG, null)
            return AppLanguage.fromCode(code)
        }
    }

    private fun spotPhotosDir(): File {
        return File(context.filesDir, SPOT_PHOTOS_DIR).apply { if (!exists()) mkdirs() }
    }

    suspend fun saveSpotPhotoLocally(uriString: String): String = withContext(Dispatchers.IO) {
        if (uriString.isBlank()) return@withContext ""
        val parsed = runCatching { Uri.parse(uriString) }.getOrNull() ?: return@withContext ""
        val dir = spotPhotosDir()
        if (parsed.scheme == "file") {
            val existing = parsed.path?.let { File(it) }
            if (existing != null && existing.exists() && existing.parentFile?.absolutePath == dir.absolutePath) {
                return@withContext uriString
            }
        }
        val destFile = File(dir, "spot_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg")
        val copied = runCatching {
            context.contentResolver.openInputStream(parsed)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            destFile.exists() && destFile.length() > 0L
        }.getOrDefault(false)
        if (copied) {
            Uri.fromFile(destFile).toString()
        } else {
            destFile.delete()
            ""
        }
    }

    private fun deleteSpotPhotoFileIfLocal(uriString: String) {
        if (uriString.isBlank()) return
        runCatching {
            val parsed = Uri.parse(uriString)
            if (parsed.scheme == "file") {
                val file = parsed.path?.let { File(it) } ?: return
                val dir = spotPhotosDir()
                if (file.parentFile?.absolutePath == dir.absolutePath && file.exists()) {
                    file.delete()
                }
            }
        }
    }

    suspend fun insertCustomExposure(preset: ExposurePresetEntity) {
        exposurePresetDao.insertPreset(preset.copy(isCustom = true))
    }

    suspend fun deleteCustomExposure(id: Int) {
        exposurePresetDao.deleteCustomPreset(id)
    }

    suspend fun saveCamera(camera: SavedCameraEntity) {
        savedCameraDao.insertCamera(camera)
    }

    suspend fun deleteSavedCamera(id: Int) {
        savedCameraDao.deleteCameraById(id)
    }

    suspend fun insertDeployment(deployment: DeployedCameraEntity): Long {
        val localPhoto = if (deployment.spotPhotoUri.isNotBlank()) {
            saveSpotPhotoLocally(deployment.spotPhotoUri)
        } else {
            ""
        }
        return deployedCameraDao.insertDeployment(deployment.copy(spotPhotoUri = localPhoto))
    }

    suspend fun getDeploymentById(id: Int): DeployedCameraEntity? {
        return deployedCameraDao.getDeploymentById(id)
    }

    suspend fun getPendingReminders(nowMillis: Long = System.currentTimeMillis()): List<DeployedCameraEntity> {
        return deployedCameraDao.getPendingReminders(nowMillis)
    }

    suspend fun setDeploymentCollected(id: Int, collected: Boolean) {
        deployedCameraDao.setCollected(id, collected)
    }

    suspend fun updateDeploymentDetails(id: Int, notes: String, spotPhotoUri: String) {
        val existing = deployedCameraDao.getDeploymentById(id)
        val resolvedPhoto = when {
            spotPhotoUri.isBlank() -> ""
            spotPhotoUri == existing?.spotPhotoUri -> spotPhotoUri
            else -> saveSpotPhotoLocally(spotPhotoUri)
        }
        if (existing != null && existing.spotPhotoUri.isNotBlank() && existing.spotPhotoUri != resolvedPhoto) {
            deleteSpotPhotoFileIfLocal(existing.spotPhotoUri)
        }
        deployedCameraDao.updateDeploymentDetails(id, notes, resolvedPhoto)
    }

    suspend fun deleteDeployment(id: Int) {
        val existing = deployedCameraDao.getDeploymentById(id)
        if (existing != null && existing.spotPhotoUri.isNotBlank()) {
            deleteSpotPhotoFileIfLocal(existing.spotPhotoUri)
        }
        deployedCameraDao.deleteDeploymentById(id)
    }

    suspend fun exportBackupPayload(activeSession: ActiveSimulatorSession): EstenopoBackupPayload {
        return EstenopoBackupPayload(
            exportedAtMillis = System.currentTimeMillis(),
            activeSession = activeSession,
            savedCameras = savedCameraDao.getAllSavedCamerasOnce(),
            deployedCameras = deployedCameraDao.getAllDeploymentsOnce(),
            customExposures = exposurePresetDao.getCustomPresetsOnce()
        )
    }

    suspend fun restoreBackupPayload(payload: EstenopoBackupPayload): BackupRestoreSummary {
        var savedAdded = 0
        var deployedAdded = 0
        var exposuresAdded = 0

        val existingSavedKeys = savedCameraDao.getAllSavedCamerasOnce()
            .map { "${it.name}|${it.createdAt}|${it.geometryName}" }
            .toMutableSet()
        payload.savedCameras.forEach { cam ->
            val key = "${cam.name}|${cam.createdAt}|${cam.geometryName}"
            if (existingSavedKeys.add(key)) {
                savedCameraDao.insertCamera(cam.copy(id = 0))
                savedAdded++
            }
        }

        val existingDeployedKeys = deployedCameraDao.getAllDeploymentsOnce()
            .map { "${it.name}|${it.installedAtMillis}|${it.latitude}|${it.longitude}" }
            .toMutableSet()
        payload.deployedCameras.forEach { dep ->
            val key = "${dep.name}|${dep.installedAtMillis}|${dep.latitude}|${dep.longitude}"
            if (existingDeployedKeys.add(key)) {
                deployedCameraDao.insertDeployment(dep.copy(id = 0, spotPhotoUri = ""))
                deployedAdded++
            }
        }

        val existingTitles = exposurePresetDao.getPresetTitles().toMutableSet()
        payload.customExposures.forEach { exp ->
            if (existingTitles.add(exp.title)) {
                exposurePresetDao.insertPreset(exp.copy(id = 0, isCustom = true))
                exposuresAdded++
            }
        }

        val sessionRestored = payload.activeSession != null
        payload.activeSession?.let { saveActiveSession(it) }

        return BackupRestoreSummary(
            savedAdded = savedAdded,
            deployedAdded = deployedAdded,
            exposuresAdded = exposuresAdded,
            sessionRestored = sessionRestored
        )
    }
}
