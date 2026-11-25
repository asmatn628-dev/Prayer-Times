package com.example.sensor

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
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
    val geomagRotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)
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

    val hasVector = rotationSensor != null || geomagRotationSensor != null
    val hasClassicPair = accelSensor != null && magnetSensor != null
    if (!hasVector && !hasClassicPair) {
      trySend(CompassReading(hasCompassSensor = false, declinationDeg = declination))
      awaitClose {}
      return@callbackFlow
    }

    // Emit immediate initial reading so downstream combines never block waiting for first sensor tick
    trySend(
      CompassReading(
        trueNorthAzimuthDeg = 0f,
        declinationDeg = declination,
        accuracy = SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM,
        hasCompassSensor = true,
      )
    )

    val rotationMatrix = FloatArray(9)
    val remappedMatrix = FloatArray(9)
    val levelOrientation = FloatArray(3)
    val headingOrientation = FloatArray(3)
    val gravity = FloatArray(3)
    val geomagnetic = FloatArray(3)
    var hasGravity = false
    var hasMagnetic = false
    var currentAccuracy = SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM
    var lastRotationVectorMs = -10_000L
    var lastGeomagVectorMs = -10_000L

    var smoothedSin = 0.0
    var smoothedCos = 1.0
    var smoothedPitch = 0f
    var smoothedRoll = 0f
    var lastAzimuthDeg = 0f
    var initialized = false

    fun emitFromRotationMatrix(accuracy: Int) {
      SensorManager.getOrientation(rotationMatrix, levelOrientation)
      val rawPitchRad = levelOrientation[1]
      val rawRollRad = levelOrientation[2]

      // Prevent gimbal lock when device is held upright toward the user
      val useRemapped = abs(rotationMatrix[7]) > 0.72f
      val azimuthRad =
        if (useRemapped &&
          SensorManager.remapCoordinateSystem(
            rotationMatrix,
            SensorManager.AXIS_X,
            SensorManager.AXIS_Z,
            remappedMatrix,
          )
        ) {
          SensorManager.getOrientation(remappedMatrix, headingOrientation)
          headingOrientation[0]
        } else {
          levelOrientation[0]
        }

      val magneticAzimuthDeg = Math.toDegrees(azimuthRad.toDouble()).toFloat()
      val trueAzimuth = ((magneticAzimuthDeg + declination) % 360f + 360f) % 360f
      val rad = Math.toRadians(trueAzimuth.toDouble())
      val rawPitchDeg = Math.toDegrees(rawPitchRad.toDouble()).toFloat()
      val rawRollDeg = Math.toDegrees(rawRollRad.toDouble()).toFloat()

      if (!initialized) {
        smoothedSin = sin(rad)
        smoothedCos = cos(rad)
        smoothedPitch = rawPitchDeg
        smoothedRoll = rawRollDeg
        initialized = true
      } else {
        val alpha = 0.25
        smoothedSin = smoothedSin * (1.0 - alpha) + sin(rad) * alpha
        smoothedCos = smoothedCos * (1.0 - alpha) + cos(rad) * alpha
        smoothedPitch = smoothedPitch * 0.78f + rawPitchDeg * 0.22f
        smoothedRoll = smoothedRoll * 0.78f + rawRollDeg * 0.22f
      }
      val smoothedDeg =
        ((Math.toDegrees(atan2(smoothedSin, smoothedCos)).toFloat() % 360f) + 360f) % 360f
      lastAzimuthDeg = smoothedDeg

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
          val nowMs = SystemClock.elapsedRealtime()
          when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
              lastRotationVectorMs = nowMs
              SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
              emitFromRotationMatrix(currentAccuracy)
            }
            Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR -> {
              lastGeomagVectorMs = nowMs
              if (nowMs - lastRotationVectorMs > 500L) {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                emitFromRotationMatrix(currentAccuracy)
              }
            }
            Sensor.TYPE_ACCELEROMETER -> {
              val alpha = 0.28f
              if (!hasGravity) {
                System.arraycopy(event.values, 0, gravity, 0, 3)
                hasGravity = true
              } else {
                for (i in 0..2) {
                  gravity[i] = gravity[i] + alpha * (event.values[i] - gravity[i])
                }
              }
              if (
                hasMagnetic &&
                  nowMs - lastRotationVectorMs > 500L &&
                  nowMs - lastGeomagVectorMs > 500L &&
                  SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)
              ) {
                emitFromRotationMatrix(currentAccuracy)
              }
            }
            Sensor.TYPE_MAGNETIC_FIELD -> {
              val alpha = 0.28f
              if (!hasMagnetic) {
                System.arraycopy(event.values, 0, geomagnetic, 0, 3)
                hasMagnetic = true
              } else {
                for (i in 0..2) {
                  geomagnetic[i] = geomagnetic[i] + alpha * (event.values[i] - geomagnetic[i])
                }
              }
              if (
                hasGravity &&
                  nowMs - lastRotationVectorMs > 500L &&
                  nowMs - lastGeomagVectorMs > 500L &&
                  SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)
              ) {
                emitFromRotationMatrix(currentAccuracy)
              }
            }
          }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
          if (sensor == null) return
          if (
            sensor.type == Sensor.TYPE_ROTATION_VECTOR ||
              sensor.type == Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR ||
              sensor.type == Sensor.TYPE_MAGNETIC_FIELD
          ) {
            currentAccuracy = accuracy
            if (initialized) {
              trySend(
                CompassReading(
                  trueNorthAzimuthDeg = lastAzimuthDeg,
                  pitchDeg = smoothedPitch,
                  rollDeg = smoothedRoll,
                  declinationDeg = declination,
                  accuracy = currentAccuracy,
                  hasCompassSensor = true,
                )
              )
            }
          }
        }
      }

    // Register all available sources so virtual rotation vector stalls fall back seamlessly to accel+mag
    if (rotationSensor != null) {
      sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_GAME)
    }
    if (geomagRotationSensor != null) {
      sensorManager.registerListener(listener, geomagRotationSensor, SensorManager.SENSOR_DELAY_GAME)
    }
    if (accelSensor != null && magnetSensor != null) {
      sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_GAME)
      sensorManager.registerListener(listener, magnetSensor, SensorManager.SENSOR_DELAY_GAME)
    }

    awaitClose { sensorManager.unregisterListener(listener) }
  }
}
