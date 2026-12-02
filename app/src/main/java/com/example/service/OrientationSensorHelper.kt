package com.example.service

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import android.view.WindowManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class DeviceOrientationReading(
    val azimuthDeg: Double,
    val tiltDeg: Double,
    val accuracy: Int
)

object OrientationSensorHelper {

    fun hasOrientationSensors(context: Context): Boolean {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return false
        val hasRot = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) != null
        val hasAccelMag = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null &&
            sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) != null
        return hasRot || hasAccelMag
    }

    /**
     * Streams smoothed compass azimuth (0..360°) and camera tilt (-20..60°)
     * assuming the user points the top edge / rear camera of the phone in the direction of the pinhole bore.
     */
    fun observeOrientation(context: Context): Flow<DeviceOrientationReading> = callbackFlow {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        if (sm == null) {
            close()
            return@callbackFlow
        }

        val rotationSensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magSensor = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        if (rotationSensor == null && (accelSensor == null || magSensor == null)) {
            close()
            return@callbackFlow
        }

        val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        val rotMatrix = FloatArray(9)
        val remappedMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        val accelData = FloatArray(3)
        val magData = FloatArray(3)
        var hasAccel = false
        var hasMag = false

        // Circular smoothing state for azimuth + exponential filter for tilt
        var smoothSinAz = 0.0
        var smoothCosAz = 1.0
        var smoothTilt = 15.0
        var initialized = false
        var lastEmitMs = 0L

        fun emitMatrix(matrix: FloatArray, accuracy: Int) {
            val now = System.currentTimeMillis()
            if (now - lastEmitMs < 65L) return // ~15 Hz smooth UI updates
            lastEmitMs = now

            // Remap coordinates so phone held upright / tilted points -Z out the back of device
            @Suppress("DEPRECATION")
            val displayRot = windowManager?.defaultDisplay?.rotation ?: Surface.ROTATION_0
            when (displayRot) {
                Surface.ROTATION_90 -> SensorManager.remapCoordinateSystem(
                    matrix, SensorManager.AXIS_Y, SensorManager.AXIS_MINUS_X, remappedMatrix
                )
                Surface.ROTATION_270 -> SensorManager.remapCoordinateSystem(
                    matrix, SensorManager.AXIS_MINUS_Y, SensorManager.AXIS_X, remappedMatrix
                )
                else -> SensorManager.remapCoordinateSystem(
                    matrix, SensorManager.AXIS_X, SensorManager.AXIS_Z, remappedMatrix
                )
            }

            SensorManager.getOrientation(remappedMatrix, orientation)
            val rawAzDeg = ((Math.toDegrees(orientation[0].toDouble()) % 360.0) + 360.0) % 360.0
            // When remapped with AXIS_Z as vertical device axis, pitch (orientation[1]) gives elevation tilt
            val rawPitchRad = -orientation[1].toDouble()
            val rawTiltDeg = Math.toDegrees(rawPitchRad).coerceIn(-20.0, 60.0)

            val azRad = Math.toRadians(rawAzDeg)
            val alpha = 0.22
            if (!initialized) {
                smoothSinAz = sin(azRad)
                smoothCosAz = cos(azRad)
                smoothTilt = rawTiltDeg
                initialized = true
            } else {
                smoothSinAz = smoothSinAz * (1.0 - alpha) + sin(azRad) * alpha
                smoothCosAz = smoothCosAz * (1.0 - alpha) + cos(azRad) * alpha
                smoothTilt = smoothTilt * (1.0 - alpha) + rawTiltDeg * alpha
            }

            val azOut = ((Math.toDegrees(atan2(smoothSinAz, smoothCosAz)) % 360.0) + 360.0) % 360.0
            val tiltOut = (smoothTilt * 2.0).roundToInt() / 2.0
            trySend(
                DeviceOrientationReading(
                    azimuthDeg = azOut.roundToInt().toDouble() % 360.0,
                    tiltDeg = tiltOut.coerceIn(-20.0, 60.0),
                    accuracy = accuracy
                )
            )
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                        emitMatrix(rotMatrix, event.accuracy)
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, accelData, 0, 3)
                        hasAccel = true
                        if (hasMag && SensorManager.getRotationMatrix(rotMatrix, null, accelData, magData)) {
                            emitMatrix(rotMatrix, event.accuracy)
                        }
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, magData, 0, 3)
                        hasMag = true
                        if (hasAccel && SensorManager.getRotationMatrix(rotMatrix, null, accelData, magData)) {
                            emitMatrix(rotMatrix, event.accuracy)
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        if (rotationSensor != null) {
            sm.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            sm.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
            sm.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_UI)
        }

        awaitClose {
            sm.unregisterListener(listener)
        }
    }
}
