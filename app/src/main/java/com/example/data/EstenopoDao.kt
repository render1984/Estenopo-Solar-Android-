package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ExposurePresetDao {
    @Query("SELECT * FROM exposure_presets ORDER BY isCustom DESC, id ASC")
    fun getAllExposurePresets(): Flow<List<ExposurePresetEntity>>

    @Query("SELECT COUNT(*) FROM exposure_presets")
    suspend fun getPresetCount(): Int

    @Query("SELECT title FROM exposure_presets")
    suspend fun getPresetTitles(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(presets: List<ExposurePresetEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPreset(preset: ExposurePresetEntity)

    @Query("DELETE FROM exposure_presets WHERE id = :id AND isCustom = 1")
    suspend fun deleteCustomPreset(id: Int)

    @Query("DELETE FROM exposure_presets WHERE isCustom = 0 AND category = 'Papel Fotográfico'")
    suspend fun deleteBuiltInPaperReferenceSeeds()

    @Query("SELECT * FROM exposure_presets WHERE isCustom = 1 ORDER BY id ASC")
    suspend fun getCustomPresetsOnce(): List<ExposurePresetEntity>
}

@Dao
interface SavedCameraDao {
    @Query("SELECT * FROM saved_cameras ORDER BY createdAt DESC")
    fun getAllSavedCameras(): Flow<List<SavedCameraEntity>>

    @Query("SELECT * FROM saved_cameras ORDER BY createdAt DESC")
    suspend fun getAllSavedCamerasOnce(): List<SavedCameraEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCamera(camera: SavedCameraEntity)

    @Query("DELETE FROM saved_cameras WHERE id = :id")
    suspend fun deleteCameraById(id: Int)
}

@Dao
interface DeployedCameraDao {
    @Query("SELECT * FROM deployed_cameras ORDER BY isCollected ASC, pickupAtMillis ASC")
    fun getAllDeployments(): Flow<List<DeployedCameraEntity>>

    @Query("SELECT * FROM deployed_cameras ORDER BY isCollected ASC, pickupAtMillis ASC")
    suspend fun getAllDeploymentsOnce(): List<DeployedCameraEntity>

    @Query("SELECT * FROM deployed_cameras WHERE id = :id LIMIT 1")
    suspend fun getDeploymentById(id: Int): DeployedCameraEntity?

    @Query("SELECT * FROM deployed_cameras WHERE reminderEnabled = 1 AND isCollected = 0 AND pickupAtMillis > :nowMillis")
    suspend fun getPendingReminders(nowMillis: Long): List<DeployedCameraEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeployment(deployment: DeployedCameraEntity): Long

    @Query("UPDATE deployed_cameras SET isCollected = :collected WHERE id = :id")
    suspend fun setCollected(id: Int, collected: Boolean)

    @Query("UPDATE deployed_cameras SET notes = :notes, spotPhotoUri = :spotPhotoUri WHERE id = :id")
    suspend fun updateDeploymentDetails(id: Int, notes: String, spotPhotoUri: String)

    @Query("DELETE FROM deployed_cameras WHERE id = :id")
    suspend fun deleteDeploymentById(id: Int)
}
