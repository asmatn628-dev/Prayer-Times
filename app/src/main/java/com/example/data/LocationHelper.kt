package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.model.SavedLocation
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import java.util.Locale
import java.util.TimeZone
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class LocationHelper(private val context: Context) {
  fun hasLocationPermission(): Boolean {
    val fine =
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    val coarse =
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    return fine || coarse
  }

  @SuppressLint("MissingPermission")
  suspend fun fetchCurrentGpsLocation(): SavedLocation? {
    if (!hasLocationPermission()) return null

    val location =
      withTimeoutOrNull(8_000L) { fetchFromFusedClient() }
        ?: fetchFromPlatformLocationManager()
        ?: return null

    return resolveSavedLocation(location.latitude, location.longitude, isGps = true)
  }

  @SuppressLint("MissingPermission")
  private suspend fun fetchFromFusedClient(): Location? =
    suspendCancellableCoroutine { cont ->
      try {
        val client = LocationServices.getFusedLocationProviderClient(context)
        val cts = CancellationTokenSource()
        cont.invokeOnCancellation { cts.cancel() }

        client
          .getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
          .addOnSuccessListener { current ->
            if (current != null) {
              if (cont.isActive) cont.resume(current)
            } else {
              client.lastLocation
                .addOnSuccessListener { last -> if (cont.isActive) cont.resume(last) }
                .addOnFailureListener { if (cont.isActive) cont.resume(null) }
            }
          }
          .addOnFailureListener {
            client.lastLocation
              .addOnSuccessListener { last -> if (cont.isActive) cont.resume(last) }
              .addOnFailureListener { if (cont.isActive) cont.resume(null) }
          }
      } catch (_: Throwable) {
        if (cont.isActive) cont.resume(null)
      }
    }

  @SuppressLint("MissingPermission")
  private fun fetchFromPlatformLocationManager(): Location? {
    return try {
      val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
      val providers =
        listOf(
          LocationManager.GPS_PROVIDER,
          LocationManager.NETWORK_PROVIDER,
          LocationManager.PASSIVE_PROVIDER,
        )
      providers
        .mapNotNull { provider ->
          try {
            if (lm.isProviderEnabled(provider)) lm.getLastKnownLocation(provider) else null
          } catch (_: Throwable) {
            null
          }
        }
        .maxByOrNull { it.time }
    } catch (_: Throwable) {
      null
    }
  }

  suspend fun resolveSavedLocation(
    latitude: Double,
    longitude: Double,
    isGps: Boolean,
  ): SavedLocation =
    withContext(Dispatchers.IO) {
      val nearestOffline = OfflineCitiesDirectory.findNearestCity(latitude, longitude)
      val tzId =
        nearestOffline?.timeZoneId
          ?: OfflineCitiesDirectory.inferTimeZoneId(latitude, longitude, TimeZone.getDefault().id)

      val geocoded =
        withTimeoutOrNull(3_000L) {
          try {
            if (!Geocoder.isPresent()) return@withTimeoutOrNull null
            val geocoder = Geocoder(context, Locale.getDefault())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
              suspendCancellableCoroutine { cont ->
                geocoder.getFromLocation(latitude, longitude, 1) { addresses ->
                  if (cont.isActive) cont.resume(addresses.firstOrNull())
                }
              }
            } else {
              @Suppress("DEPRECATION")
              geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
            }
          } catch (_: Throwable) {
            null
          }
        }

      val city =
        geocoded?.locality
          ?: geocoded?.subAdminArea
          ?: geocoded?.adminArea
          ?: nearestOffline?.name
          ?: formatCoordsCity(latitude, longitude)

      val country =
        geocoded?.countryName
          ?: nearestOffline?.country
          ?: "Offline Coordinates"

      SavedLocation(
        latitude = latitude,
        longitude = longitude,
        cityName = city,
        countryName = country,
        timeZoneId = tzId,
        isGps = isGps,
        updatedAtMillis = System.currentTimeMillis(),
      )
    }

  private fun formatCoordsCity(lat: Double, lon: Double): String {
    val latDir = if (lat >= 0) "N" else "S"
    val lonDir = if (lon >= 0) "E" else "W"
    return String.format(Locale.US, "%.2f°%s, %.2f°%s", kotlin.math.abs(lat), latDir, kotlin.math.abs(lon), lonDir)
  }
}
