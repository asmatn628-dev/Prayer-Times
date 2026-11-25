package com.example.data

import com.example.model.OfflineCity
import kotlin.math.*

object OfflineCitiesDirectory {
  val cities: List<OfflineCity> =
    listOf(
      OfflineCity("Makkah", "Saudi Arabia", 21.4225, 39.8262, "Asia/Riyadh"),
      OfflineCity("Madinah", "Saudi Arabia", 24.4672, 39.6111, "Asia/Riyadh"),
      OfflineCity("Riyadh", "Saudi Arabia", 24.7136, 46.6753, "Asia/Riyadh"),
      OfflineCity("Jeddah", "Saudi Arabia", 21.4858, 39.1925, "Asia/Riyadh"),
      OfflineCity("Dubai", "UAE", 25.2048, 55.2708, "Asia/Dubai"),
      OfflineCity("Abu Dhabi", "UAE", 24.4539, 54.3773, "Asia/Dubai"),
      OfflineCity("Doha", "Qatar", 25.2854, 51.5310, "Asia/Qatar"),
      OfflineCity("Kuwait City", "Kuwait", 29.3759, 47.9774, "Asia/Kuwait"),
      OfflineCity("Cairo", "Egypt", 30.0444, 31.2357, "Africa/Cairo"),
      OfflineCity("Alexandria", "Egypt", 31.2001, 29.9187, "Africa/Cairo"),
      OfflineCity("Istanbul", "Turkey", 41.0082, 28.9784, "Europe/Istanbul"),
      OfflineCity("Ankara", "Turkey", 39.9334, 32.8597, "Europe/Istanbul"),
      OfflineCity("Amman", "Jordan", 31.9454, 35.9284, "Asia/Amman"),
      OfflineCity("Jerusalem", "Palestine", 31.7683, 35.2137, "Asia/Jerusalem"),
      OfflineCity("Beirut", "Lebanon", 33.8938, 35.5018, "Asia/Beirut"),
      OfflineCity("Baghdad", "Iraq", 33.3152, 44.3661, "Asia/Baghdad"),
      OfflineCity("Tehran", "Iran", 35.6892, 51.3890, "Asia/Tehran"),
      OfflineCity("Karachi", "Pakistan", 24.8607, 67.0011, "Asia/Karachi"),
      OfflineCity("Lahore", "Pakistan", 31.5204, 74.3587, "Asia/Karachi"),
      OfflineCity("Islamabad", "Pakistan", 33.6844, 73.0479, "Asia/Karachi"),
      OfflineCity("Rawalpindi", "Pakistan", 33.5651, 73.0169, "Asia/Karachi"),
      OfflineCity("Rajanpur", "Pakistan", 29.1036, 70.3297, "Asia/Karachi"),
      OfflineCity("Multan", "Pakistan", 30.1575, 71.5249, "Asia/Karachi"),
      OfflineCity("Faisalabad", "Pakistan", 31.4504, 73.1350, "Asia/Karachi"),
      OfflineCity("Peshawar", "Pakistan", 34.0151, 71.5249, "Asia/Karachi"),
      OfflineCity("Quetta", "Pakistan", 30.1798, 66.9750, "Asia/Karachi"),
      OfflineCity("Bahawalpur", "Pakistan", 29.3956, 71.6836, "Asia/Karachi"),
      OfflineCity("Rahim Yar Khan", "Pakistan", 28.4212, 70.2989, "Asia/Karachi"),
      OfflineCity("Dera Ghazi Khan", "Pakistan", 30.0489, 70.6455, "Asia/Karachi"),
      OfflineCity("Sialkot", "Pakistan", 32.4945, 74.5229, "Asia/Karachi"),
      OfflineCity("Hyderabad", "Pakistan", 25.3960, 68.3578, "Asia/Karachi"),
      OfflineCity("Delhi", "India", 28.7041, 77.1025, "Asia/Kolkata"),
      OfflineCity("Mumbai", "India", 19.0760, 72.8777, "Asia/Kolkata"),
      OfflineCity("Hyderabad", "India", 17.3850, 78.4867, "Asia/Kolkata"),
      OfflineCity("Dhaka", "Bangladesh", 23.8103, 90.4125, "Asia/Dhaka"),
      OfflineCity("Jakarta", "Indonesia", -6.2088, 106.8456, "Asia/Jakarta"),
      OfflineCity("Surabaya", "Indonesia", -7.2575, 112.7521, "Asia/Jakarta"),
      OfflineCity("Kuala Lumpur", "Malaysia", 3.1390, 101.6869, "Asia/Kuala_Lumpur"),
      OfflineCity("Singapore", "Singapore", 1.3521, 103.8198, "Asia/Singapore"),
      OfflineCity("Tokyo", "Japan", 35.6762, 139.6503, "Asia/Tokyo"),
      OfflineCity("London", "United Kingdom", 51.5072, -0.1276, "Europe/London"),
      OfflineCity("Birmingham", "United Kingdom", 52.4862, -1.8904, "Europe/London"),
      OfflineCity("Paris", "France", 48.8566, 2.3522, "Europe/Paris"),
      OfflineCity("Berlin", "Germany", 52.5200, 13.4050, "Europe/Berlin"),
      OfflineCity("Amsterdam", "Netherlands", 52.3676, 4.9041, "Europe/Amsterdam"),
      OfflineCity("Madrid", "Spain", 40.4168, -3.7038, "Europe/Madrid"),
      OfflineCity("Rome", "Italy", 41.9028, 12.4964, "Europe/Rome"),
      OfflineCity("Moscow", "Russia", 55.7558, 37.6173, "Europe/Moscow"),
      OfflineCity("Casablanca", "Morocco", 33.5731, -7.5898, "Africa/Casablanca"),
      OfflineCity("Tunis", "Tunisia", 36.8065, 10.1815, "Africa/Tunis"),
      OfflineCity("Algiers", "Algeria", 36.7538, 3.0588, "Africa/Algiers"),
      OfflineCity("Lagos", "Nigeria", 6.5244, 3.3792, "Africa/Lagos"),
      OfflineCity("Nairobi", "Kenya", -1.2921, 36.8219, "Africa/Nairobi"),
      OfflineCity("Johannesburg", "South Africa", -26.2041, 28.0473, "Africa/Johannesburg"),
      OfflineCity("New York", "USA", 40.7128, -74.0060, "America/New_York"),
      OfflineCity("Chicago", "USA", 41.8781, -87.6298, "America/Chicago"),
      OfflineCity("Houston", "USA", 29.7604, -95.3698, "America/Chicago"),
      OfflineCity("Los Angeles", "USA", 34.0522, -118.2437, "America/Los_Angeles"),
      OfflineCity("San Francisco", "USA", 37.7749, -122.4194, "America/Los_Angeles"),
      OfflineCity("Toronto", "Canada", 43.6532, -79.3832, "America/Toronto"),
      OfflineCity("Vancouver", "Canada", 49.2827, -123.1207, "America/Vancouver"),
      OfflineCity("Sydney", "Australia", -33.8688, 151.2093, "Australia/Sydney"),
      OfflineCity("Melbourne", "Australia", -37.8136, 144.9631, "Australia/Melbourne"),
    )

  fun findNearestCity(latitude: Double, longitude: Double, maxDistanceKm: Double = 60.0): OfflineCity? {
    var bestCity: OfflineCity? = null
    var bestDist = Double.MAX_VALUE
    for (city in cities) {
      val d = haversineKm(latitude, longitude, city.latitude, city.longitude)
      if (d < bestDist) {
        bestDist = d
        bestCity = city
      }
    }
    return if (bestDist <= maxDistanceKm) bestCity else null
  }

  fun inferTimeZoneId(latitude: Double, longitude: Double, fallbackZoneId: String): String {
    if (latitude in 23.5..37.2 && longitude in 60.8..77.8) return "Asia/Karachi"
    val regional = findNearestCity(latitude, longitude, maxDistanceKm = 1200.0)
    return regional?.timeZoneId ?: fallbackZoneId
  }

  fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a =
      sin(dLat / 2).pow(2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
    return 2.0 * r * asin(min(1.0, sqrt(a)))
  }
}
