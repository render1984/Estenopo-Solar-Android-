package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "exposure_presets")
data class ExposurePresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val category: String, // "Solsticios y Equinoccios", "Solarigrafía", "Larga Exposición Diurna"
    val windowTypeName: String,
    val startDayOfYear: Int,
    val endDayOfYear: Int,
    val durationLabel: String,
    val idealFStopRange: String,
    val recommendedPaper: String,
    val climateNote: String,
    val description: String,
    val isCustom: Boolean = false
)

@Entity(tableName = "saved_cameras")
data class SavedCameraEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val geometryName: String,
    val diameterOrDepthMm: Double,
    val widthMm: Double,
    val heightMm: Double,
    val paperArcDegrees: Double,
    val pinholeDiameterMm: Double,
    val azimuthDeg: Double,
    val tiltDeg: Double,
    val paperTypeName: String,
    val latitude: Double,
    val longitude: Double,
    val locationLabel: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "deployed_cameras")
data class DeployedCameraEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val geometryName: String,
    val diameterOrDepthMm: Double,
    val widthMm: Double,
    val heightMm: Double,
    val paperArcDegrees: Double,
    val pinholeDiameterMm: Double,
    val azimuthDeg: Double,
    val tiltDeg: Double,
    val paperTypeName: String,
    val latitude: Double,
    val longitude: Double,
    val locationLabel: String,
    val installedAtMillis: Long,
    val pickupAtMillis: Long,
    val reminderEnabled: Boolean = true,
    val isCollected: Boolean = false,
    val notes: String = "",
    val spotPhotoUri: String = ""
)
