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
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest

enum class CompassSensorMode(val displayName: String, val subtitle: String) {
  SMART_AUTO(
    displayName = "Smart Auto (Anti-Drift)",
    subtitle = "Cross-checks gyroscope fusion against raw magnetometer and auto-corrects drift",
  ),
  PURE_MAGNETOMETER(
    displayName = "Direct Magnetometer",
    subtitle = "Uses tilt-compensated accelerometer + magnetometer only (ignores gyroscope drift)",
  ),
}

data class CompassReading(
  val trueNorthAzimuthDeg: Float = 0f,
  val pitchDeg: Float = 0f,
  val rollDeg: Float = 0f,
  val declinationDeg: Float = 0f,
  val accuracy: Int = SensorManager.SENSOR_STATUS_UNRELIABLE,
  val rawSensorAccuracy: Int = SensorManager.SENSOR_STATUS_UNRELIABLE,
  val magneticFieldUt: Float = 0f,
  val expectedFieldUt: Float = 45f,
  val estimatedErrorDeg: Float = 25f,
  val hasMagneticInterference: Boolean = false,
  val hasGyroDrift: Boolean = false,
  val sensorMode: CompassSensorMode = CompassSensorMode.SMART_AUTO,
  val sensorSourceLabel: String = "Calibrating...",
  val hasCompassSensor: Boolean = true,
) {
  val isLevel: Boolean
    get() = abs(pitchDeg) <= 18f && abs(rollDeg) <= 18f

  val statusLabel: String
    get() =
      when {
        !hasCompassSensor -> "No Sensor"
        hasMagneticInterference -> "Interference"
        accuracy == SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> "High (±${estimatedErrorDeg.toInt().coerceAtLeast(2)}°)"
        accuracy == SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM ->
          if (!isLevel) "Medium · Tilt" else "Medium (±${estimatedErrorDeg.toInt().coerceAtLeast(6)}°)"
        accuracy == SensorManager.SENSOR_STATUS_ACCURACY_LOW -> "Low · Calibrate"
        else -> "Calibrate"
      }
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class QiblaCompassSensor(private val context: Context) {
  private val modeFlow = MutableStateFlow(CompassSensorMode.SMART_AUTO)
  private val resetNonceFlow = MutableStateFlow(0)

  fun setSensorMode(mode: CompassSensorMode) {
    modeFlow.value = mode
  }

  fun recalibrateAndResetFilter() {
    resetNonceFlow.value += 1
  }

  fun observeCompass(latitude: Double, longitude: Double): Flow<CompassReading> =
    combine(modeFlow, resetNonceFlow) { mode, nonce -> mode to nonce }
      .flatMapLatest { (mode, _) -> observeCompassInternal(latitude, longitude, mode) }

  private fun observeCompassInternal(
    latitude: Double,
    longitude: Double,
    sensorMode: CompassSensorMode,
  ): Flow<CompassReading> = callbackFlow {
    val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    if (sensorManager == null) {
      trySend(CompassReading(hasCompassSensor = false, sensorMode = sensorMode))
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
    // GeomagneticField.fieldStrength is in nanoteslas (nT); convert to microteslas (µT)
    val expectedFieldUt = (geomagneticField.fieldStrength / 1000f).coerceIn(22f, 70f)

    val hasVector = rotationSensor != null || geomagRotationSensor != null
    val hasClassicPair = accelSensor != null && magnetSensor != null
    if (!hasVector && !hasClassicPair) {
      trySend(
        CompassReading(
          hasCompassSensor = false,
          declinationDeg = declination,
          expectedFieldUt = expectedFieldUt,
          sensorMode = sensorMode,
        )
      )
      awaitClose {}
      return@callbackFlow
    }

    // Start with LOW/Calibrating accuracy until actual magnetometer readings verify field stability
    trySend(
      CompassReading(
        trueNorthAzimuthDeg = 0f,
        declinationDeg = declination,
        accuracy = SensorManager.SENSOR_STATUS_ACCURACY_LOW,
        rawSensorAccuracy = SensorManager.SENSOR_STATUS_ACCURACY_LOW,
        expectedFieldUt = expectedFieldUt,
        sensorMode = sensorMode,
        hasCompassSensor = true,
      )
    )

    val fusedMatrix = FloatArray(9)
    val classicMatrix = FloatArray(9)
    val remappedMatrix = FloatArray(9)
    val orientation = FloatArray(3)
    val remappedOrientation = FloatArray(3)
    val gravity = FloatArray(3)
    val geomagnetic = FloatArray(3)

    var hasGravity = false
    var hasMagnetic = false
    // Track hardware magnetometer accuracy separately from TYPE_ROTATION_VECTOR (which falsely reports HIGH from gyro)
    var magSensorAccuracy =
      if (magnetSensor != null || geomagRotationSensor != null) {
        SensorManager.SENSOR_STATUS_ACCURACY_LOW
      } else {
        SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM
      }
    var rotationVectorHeadingErrorDeg = -1f
    var measuredFieldUt = 0f

    var latestFusedAzimuthDeg: Float? = null
    var latestClassicAzimuthDeg: Float? = null
    var latestPitchDeg = 0f
    var latestRollDeg = 0f
    var lastRotationVectorMs = -10_000L
    var lastGeomagVectorMs = -10_000L

    var smoothedSin = 0.0
    var smoothedCos = 1.0
    var smoothedPitch = 0f
    var smoothedRoll = 0f
    var smoothedJitterDeg = 6f
    var lastRawTrueAzimuthDeg = 0f
    var initialized = false

    fun angularDistanceDeg(a: Float, b: Float): Float {
      val diff = (((a - b) % 360f) + 540f) % 360f - 180f
      return abs(diff)
    }

    fun extractAzimuthAndTilt(matrix: FloatArray): Triple<Float, Float, Float> {
      SensorManager.getOrientation(matrix, orientation)
      val rawPitchRad = orientation[1]
      val rawRollRad = orientation[2]

      // Prevent gimbal lock when device is held upright toward the user
      val useRemapped = abs(matrix[7]) > 0.72f
      val azimuthRad =
        if (useRemapped &&
          SensorManager.remapCoordinateSystem(
            matrix,
            SensorManager.AXIS_X,
            SensorManager.AXIS_Z,
            remappedMatrix,
          )
        ) {
          SensorManager.getOrientation(remappedMatrix, remappedOrientation)
          remappedOrientation[0]
        } else {
          orientation[0]
        }

      val magAzimuthDeg = ((Math.toDegrees(azimuthRad.toDouble()).toFloat() % 360f) + 360f) % 360f
      val pitchDeg = Math.toDegrees(rawPitchRad.toDouble()).toFloat()
      val rollDeg = Math.toDegrees(rawRollRad.toDouble()).toFloat()
      return Triple(magAzimuthDeg, pitchDeg, rollDeg)
    }

    fun computeAndEmit() {
      val classicAz = latestClassicAzimuthDeg
      val fusedAz = latestFusedAzimuthDeg

      // Determine magnetic interference by comparing live µT field magnitude to Earth's expected WMM field at user location
      val fieldDiffUt = if (measuredFieldUt > 0.1f) abs(measuredFieldUt - expectedFieldUt) else 0f
      val hasInterference =
        measuredFieldUt > 0.1f &&
          (fieldDiffUt > 15f || measuredFieldUt < 20f || measuredFieldUt > 76f)
      val moderateFieldAnomaly =
        measuredFieldUt > 0.1f && (fieldDiffUt > 8.5f || measuredFieldUt < 24f || measuredFieldUt > 68f)

      // Detect gyroscope fusion drift: when rotation vector disagrees with tilt-compensated magnetometer by > 13° while magnetic field is clean
      val gyroMagDiscrepancyDeg =
        if (fusedAz != null && classicAz != null) {
          angularDistanceDeg(fusedAz, classicAz)
        } else {
          0f
        }
      val hasGyroDrift =
        fusedAz != null &&
          classicAz != null &&
          !hasInterference &&
          gyroMagDiscrepancyDeg > 13f

      // Choose best magnetic azimuth source
      val (chosenMagAzimuthDeg, sourceLabel) =
        when {
          sensorMode == CompassSensorMode.PURE_MAGNETOMETER && classicAz != null ->
            classicAz to "Direct Magnetometer"
          hasGyroDrift && classicAz != null ->
            classicAz to "Auto-Corrected Magnetometer (Gyro Drift Rejected)"
          fusedAz != null ->
            fusedAz to "Fused 9-Axis Sensor"
          classicAz != null ->
            classicAz to "Tilt-Compensated Magnetometer"
          else -> return
        }

      val trueAzimuth = ((chosenMagAzimuthDeg + declination) % 360f + 360f) % 360f
      val rad = Math.toRadians(trueAzimuth.toDouble())

      if (!initialized) {
        smoothedSin = sin(rad)
        smoothedCos = cos(rad)
        smoothedPitch = latestPitchDeg
        smoothedRoll = latestRollDeg
        lastRawTrueAzimuthDeg = trueAzimuth
        smoothedJitterDeg = 2f
        initialized = true
      } else {
        val stepDelta = angularDistanceDeg(trueAzimuth, lastRawTrueAzimuthDeg)
        lastRawTrueAzimuthDeg = trueAzimuth
        smoothedJitterDeg = smoothedJitterDeg * 0.80f + stepDelta.coerceAtMost(35f) * 0.20f

        // Velocity-adaptive instant response: zero lag when turning, micro-tremor damping only when stationary (< 0.8 deg)
        val alpha =
          when {
            stepDelta >= 1.8f -> 1.0
            stepDelta >= 0.7f -> 0.88
            else -> if (sensorMode == CompassSensorMode.PURE_MAGNETOMETER) 0.65 else 0.78
          }
        smoothedSin = smoothedSin * (1.0 - alpha) + sin(rad) * alpha
        smoothedCos = smoothedCos * (1.0 - alpha) + cos(rad) * alpha
        smoothedPitch = smoothedPitch * 0.20f + latestPitchDeg * 0.80f
        smoothedRoll = smoothedRoll * 0.20f + latestRollDeg * 0.80f
      }

      val smoothedDeg =
        ((Math.toDegrees(atan2(smoothedSin, smoothedCos)).toFloat() % 360f) + 360f) % 360f

      val isCurrentlyLevel = abs(smoothedPitch) <= 18f && abs(smoothedRoll) <= 18f

      // Estimate true heading uncertainty in degrees from all physical indicators
      val baseSensorErr =
        when (magSensorAccuracy) {
          SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> 3.5f
          SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> 9f
          SensorManager.SENSOR_STATUS_ACCURACY_LOW -> 20f
          else -> 30f
        }
      val vectorReportedErr =
        if (rotationVectorHeadingErrorDeg > 0f) rotationVectorHeadingErrorDeg else baseSensorErr
      val anomalyPenalty = if (hasInterference) 22f else if (moderateFieldAnomaly) 9f else 0f
      val driftPenalty =
        if (sensorMode == CompassSensorMode.SMART_AUTO && gyroMagDiscrepancyDeg > 8f) {
          (gyroMagDiscrepancyDeg * 0.45f).coerceAtMost(15f)
        } else {
          0f
        }
      val tiltPenalty = if (!isCurrentlyLevel) 6f else 0f
      val estimatedErrorDeg =
        (max(baseSensorErr, vectorReportedErr * 0.6f) +
            anomalyPenalty +
            driftPenalty +
            tiltPenalty +
            smoothedJitterDeg * 0.8f)
          .coerceIn(2f, 45f)

      // Strict multi-factor effective accuracy: never report HIGH unless hardware, field strength, jitter, and tilt are all verified
      val effectiveAccuracy =
        when {
          hasInterference ||
            magSensorAccuracy == SensorManager.SENSOR_STATUS_UNRELIABLE ||
            magSensorAccuracy == SensorManager.SENSOR_STATUS_ACCURACY_LOW ||
            estimatedErrorDeg >= 18f ->
            SensorManager.SENSOR_STATUS_ACCURACY_LOW
          moderateFieldAnomaly ||
            hasGyroDrift ||
            !isCurrentlyLevel ||
            magSensorAccuracy == SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM ||
            estimatedErrorDeg > 8.5f ||
            smoothedJitterDeg > 4.0f ->
            SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM
          else ->
            SensorManager.SENSOR_STATUS_ACCURACY_HIGH
        }

      trySend(
        CompassReading(
          trueNorthAzimuthDeg = smoothedDeg,
          pitchDeg = smoothedPitch,
          rollDeg = smoothedRoll,
          declinationDeg = declination,
          accuracy = effectiveAccuracy,
          rawSensorAccuracy = magSensorAccuracy,
          magneticFieldUt = measuredFieldUt,
          expectedFieldUt = expectedFieldUt,
          estimatedErrorDeg = estimatedErrorDeg,
          hasMagneticInterference = hasInterference,
          hasGyroDrift = hasGyroDrift,
          sensorMode = sensorMode,
          sensorSourceLabel = sourceLabel,
          hasCompassSensor = true,
        )
      )
    }

    val listener =
      object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
          val nowMs = SystemClock.elapsedRealtime()
          when (event.sensor.type) {
            Sensor.TYPE_MAGNETIC_FIELD -> {
              if (event.accuracy != SensorManager.SENSOR_STATUS_NO_CONTACT) {
                magSensorAccuracy = event.accuracy
              }
              val bx = event.values[0]
              val by = event.values[1]
              val bz = event.values[2]
              val rawUt = sqrt(bx * bx + by * by + bz * bz)
              measuredFieldUt =
                if (measuredFieldUt <= 0.1f) rawUt else measuredFieldUt * 0.82f + rawUt * 0.18f

              val alpha = 0.72f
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
                  SensorManager.getRotationMatrix(classicMatrix, null, gravity, geomagnetic)
              ) {
                val (az, pitch, roll) = extractAzimuthAndTilt(classicMatrix)
                latestClassicAzimuthDeg = az
                if (
                  sensorMode == CompassSensorMode.PURE_MAGNETOMETER ||
                    (nowMs - lastRotationVectorMs > 400L && nowMs - lastGeomagVectorMs > 400L)
                ) {
                  latestPitchDeg = pitch
                  latestRollDeg = roll
                }
                computeAndEmit()
              }
            }

            Sensor.TYPE_ACCELEROMETER -> {
              val alpha = 0.72f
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
                  SensorManager.getRotationMatrix(classicMatrix, null, gravity, geomagnetic)
              ) {
                val (az, pitch, roll) = extractAzimuthAndTilt(classicMatrix)
                latestClassicAzimuthDeg = az
                if (
                  sensorMode == CompassSensorMode.PURE_MAGNETOMETER ||
                    (nowMs - lastRotationVectorMs > 400L && nowMs - lastGeomagVectorMs > 400L)
                ) {
                  latestPitchDeg = pitch
                  latestRollDeg = roll
                  computeAndEmit()
                }
              }
            }

            Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR -> {
              lastGeomagVectorMs = nowMs
              if (magnetSensor == null && event.accuracy != SensorManager.SENSOR_STATUS_NO_CONTACT) {
                magSensorAccuracy = event.accuracy
              }
              if (nowMs - lastRotationVectorMs > 400L) {
                SensorManager.getRotationMatrixFromVector(fusedMatrix, event.values)
                val (az, pitch, roll) = extractAzimuthAndTilt(fusedMatrix)
                latestFusedAzimuthDeg = az
                latestPitchDeg = pitch
                latestRollDeg = roll
                computeAndEmit()
              }
            }

            Sensor.TYPE_ROTATION_VECTOR -> {
              lastRotationVectorMs = nowMs
              // event.values[4] holds estimated heading accuracy in radians on Android API 18+
              if (event.values.size >= 5 && event.values[4] > 0f) {
                rotationVectorHeadingErrorDeg =
                  Math.toDegrees(event.values[4].toDouble()).toFloat()
              }
              SensorManager.getRotationMatrixFromVector(fusedMatrix, event.values)
              val (az, pitch, roll) = extractAzimuthAndTilt(fusedMatrix)
              latestFusedAzimuthDeg = az
              if (sensorMode != CompassSensorMode.PURE_MAGNETOMETER) {
                latestPitchDeg = pitch
                latestRollDeg = roll
                computeAndEmit()
              }
            }
          }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
          if (sensor == null) return
          // Only trust accuracy callbacks from actual magnetometer sensors, NEVER from TYPE_ROTATION_VECTOR
          if (
            sensor.type == Sensor.TYPE_MAGNETIC_FIELD ||
              (magnetSensor == null && sensor.type == Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)
          ) {
            magSensorAccuracy = accuracy
            if (initialized) {
              computeAndEmit()
            }
          }
        }
      }

    if (rotationSensor != null) {
      sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_GAME)
    }
    if (geomagRotationSensor != null) {
      sensorManager.registerListener(listener, geomagRotationSensor, SensorManager.SENSOR_DELAY_GAME)
    }
    if (accelSensor != null) {
      sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_GAME)
    }
    if (magnetSensor != null) {
      sensorManager.registerListener(listener, magnetSensor, SensorManager.SENSOR_DELAY_GAME)
    }

    awaitClose { sensorManager.unregisterListener(listener) }
  }
}
