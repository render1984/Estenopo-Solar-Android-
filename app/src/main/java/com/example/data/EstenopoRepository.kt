package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.userPreferencesDataStore by preferencesDataStore(name = "estenopo_prefs")

class EstenopoRepository(
    private val context: Context,
    private val exposurePresetDao: ExposurePresetDao,
    private val savedCameraDao: SavedCameraDao,
    private val deployedCameraDao: DeployedCameraDao
) {
    private val keyDarkTheme = booleanPreferencesKey("dark_theme")

    val exposurePresets: Flow<List<ExposurePresetEntity>> = exposurePresetDao.getAllExposurePresets()
    val savedCameras: Flow<List<SavedCameraEntity>> = savedCameraDao.getAllSavedCameras()
    val deployedCameras: Flow<List<DeployedCameraEntity>> = deployedCameraDao.getAllDeployments()

    val isDarkTheme: Flow<Boolean> = context.userPreferencesDataStore.data.map { prefs ->
        prefs[keyDarkTheme] ?: true // Dark Mode default for night/darkroom usability
    }

    suspend fun ensureSeeded() {
        val existingTitles = exposurePresetDao.getPresetTitles().toSet()
        val missingSeeds = EstenopoDatabase.defaultExposureSeeds().filter { it.title !in existingTitles }
        if (missingSeeds.isNotEmpty()) {
            exposurePresetDao.insertAll(missingSeeds)
        }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[keyDarkTheme] = enabled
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
        return deployedCameraDao.insertDeployment(deployment)
    }

    suspend fun setDeploymentCollected(id: Int, collected: Boolean) {
        deployedCameraDao.setCollected(id, collected)
    }

    suspend fun deleteDeployment(id: Int) {
        deployedCameraDao.deleteDeploymentById(id)
    }
}
