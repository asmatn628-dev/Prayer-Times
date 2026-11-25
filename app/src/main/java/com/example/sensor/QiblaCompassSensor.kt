package com.example.sensor

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.abs
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class CompassReading(
  val trueNorthAzimuthDeg: Float = 0f,
  val pitchDeg: Float = 0f,
  val rollDeg: Float = 0f,
  val declinationDeg: Float = 0f,
  val accuracy: Int = SensorManager.SENSOR_STATUS_UNRELIABLE,
  val hasCompassSensor: Boolean = true,
) {
  val isLevel: Boolean
    get() = abs(pitchDeg) <= 18f && abs(rollDeg) <= 18f
}

class QiblaCompassSensor(private val context: Context) {
  fun observeCompass(latitude: Double, longitude: Double): Flow<CompassReading> = callbackFlow {
    val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    if (sensorManager == null) {
      trySend(CompassReading(hasCompassSensor = false))
      close()
      return@callbackFlow
    }

    val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    val magnetSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    val geomagneticField =
      GeomagneticField(
        latitude.toFloat(),
        longitude.toFloat(),
        0f,
        System.currentTimeMillis(),
      )
    val declination = geomagneticField.declination

    if (rotationSensor == null && (accelSensor == null || magnetSensor == null)) {
      trySend(CompassReading(hasCompassSensor = false, declinationDeg = declination))
      awaitClose {}
      return@callbackFlow
    }

    val rotationMatrix = FloatArray(9)
    val orientation = FloatArray(3)
    val gravity = FloatArray(3)
    val geomagnetic = FloatArray(3)
    var hasGravity = false
    var hasMagnetic = false
    var currentAccuracy = SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM
    var smoothedSin = 0.0
    var smoothedCos = 1.0
    var smoothedPitch = 0f
    var smoothedRoll = 0f
    var initialized = false

    fun emitOrientation(
      magneticAzimuthDeg: Float,
      pitchRad: Float,
      rollRad: Float,
      accuracy: Int,
    ) {
      val trueAzimuth = ((magneticAzimuthDeg + declination) % 360f + 360f) % 360f
      val rad = Math.toRadians(trueAzimuth.toDouble())
      val rawPitchDeg = Math.toDegrees(pitchRad.toDouble()).toFloat()
      val rawRollDeg = Math.toDegrees(rollRad.toDouble()).toFloat()

      if (!initialized) {
        smoothedSin = kotlin.math.sin(rad)
        smoothedCos = kotlin.math.cos(rad)
        smoothedPitch = rawPitchDeg
        smoothedRoll = rawRollDeg
        initialized = true
      } else {
        val alpha = 0.18
        smoothedSin = smoothedSin * (1.0 - alpha) + kotlin.math.sin(rad) * alpha
        smoothedCos = smoothedCos * (1.0 - alpha) + kotlin.math.cos(rad) * alpha
        smoothedPitch = smoothedPitch * 0.8f + rawPitchDeg * 0.2f
        smoothedRoll = smoothedRoll * 0.8f + rawRollDeg * 0.2f
      }
      val smoothedDeg =
        ((Math.toDegrees(kotlin.math.atan2(smoothedSin, smoothedCos)).toFloat() % 360f) + 360f) %
          360f
      trySend(
        CompassReading(
          trueNorthAzimuthDeg = smoothedDeg,
          pitchDeg = smoothedPitch,
          rollDeg = smoothedRoll,
          declinationDeg = declination,
          accuracy = accuracy,
          hasCompassSensor = true,
        )
      )
    }

    val listener =
      object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
          when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
              SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
              SensorManager.getOrientation(rotationMatrix, orientation)
              val deg = Math.toDegrees(orientation[0].toDouble()).toFloat()
              emitOrientation(deg, orientation[1], orientation[2], currentAccuracy)
            }
            Sensor.TYPE_ACCELEROMETER -> {
              System.arraycopy(event.values, 0, gravity, 0, 3)
              hasGravity = true
              if (hasMagnetic && SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)) {
                SensorManager.getOrientation(rotationMatrix, orientation)
                val deg = Math.toDegrees(orientation[0].toDouble()).toFloat()
                emitOrientation(deg, orientation[1], orientation[2], currentAccuracy)
              }
            }
            Sensor.TYPE_MAGNETIC_FIELD -> {
              System.arraycopy(event.values, 0, geomagnetic, 0, 3)
              hasMagnetic = true
              if (hasGravity && SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)) {
                SensorManager.getOrientation(rotationMatrix, orientation)
                val deg = Math.toDegrees(orientation[0].toDouble()).toFloat()
                emitOrientation(deg, orientation[1], orientation[2], currentAccuracy)
              }
            }
          }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
          currentAccuracy = accuracy
        }
      }

    if (rotationSensor != null) {
      sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
    } else {
      sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
      sensorManager.registerListener(listener, magnetSensor, SensorManager.SENSOR_DELAY_UI)
    }

    awaitClose { sensorManager.unregisterListener(listener) }
  }
}
