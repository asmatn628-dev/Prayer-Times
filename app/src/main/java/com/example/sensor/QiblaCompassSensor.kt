package com.example.sensor

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class CompassReading(
  val trueNorthAzimuthDeg: Float = 0f,
  val accuracy: Int = SensorManager.SENSOR_STATUS_UNRELIABLE,
  val hasCompassSensor: Boolean = true,
)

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

    if (rotationSensor == null && (accelSensor == null || magnetSensor == null)) {
      trySend(CompassReading(hasCompassSensor = false))
      awaitClose {}
      return@callbackFlow
    }

    val geomagneticField =
      GeomagneticField(
        latitude.toFloat(),
        longitude.toFloat(),
        0f,
        System.currentTimeMillis(),
      )
    val declination = geomagneticField.declination

    val rotationMatrix = FloatArray(9)
    val orientation = FloatArray(3)
    val gravity = FloatArray(3)
    val geomagnetic = FloatArray(3)
    var hasGravity = false
    var hasMagnetic = false
    var currentAccuracy = SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM
    var smoothedSin = 0.0
    var smoothedCos = 1.0
    var initialized = false

    fun emitAzimuth(magneticAzimuthDeg: Float, accuracy: Int) {
      val trueAzimuth = ((magneticAzimuthDeg + declination) % 360f + 360f) % 360f
      val rad = Math.toRadians(trueAzimuth.toDouble())
      if (!initialized) {
        smoothedSin = kotlin.math.sin(rad)
        smoothedCos = kotlin.math.cos(rad)
        initialized = true
      } else {
        val alpha = 0.18
        smoothedSin = smoothedSin * (1.0 - alpha) + kotlin.math.sin(rad) * alpha
        smoothedCos = smoothedCos * (1.0 - alpha) + kotlin.math.cos(rad) * alpha
      }
      val smoothedDeg =
        ((Math.toDegrees(kotlin.math.atan2(smoothedSin, smoothedCos)).toFloat() % 360f) + 360f) %
          360f
      trySend(
        CompassReading(
          trueNorthAzimuthDeg = smoothedDeg,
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
              emitAzimuth(deg, currentAccuracy)
            }
            Sensor.TYPE_ACCELEROMETER -> {
              System.arraycopy(event.values, 0, gravity, 0, 3)
              hasGravity = true
              if (hasMagnetic && SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)) {
                SensorManager.getOrientation(rotationMatrix, orientation)
                val deg = Math.toDegrees(orientation[0].toDouble()).toFloat()
                emitAzimuth(deg, currentAccuracy)
              }
            }
            Sensor.TYPE_MAGNETIC_FIELD -> {
              System.arraycopy(event.values, 0, geomagnetic, 0, 3)
              hasMagnetic = true
              if (hasGravity && SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)) {
                SensorManager.getOrientation(rotationMatrix, orientation)
                val deg = Math.toDegrees(orientation[0].toDouble()).toFloat()
                emitAzimuth(deg, currentAccuracy)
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
