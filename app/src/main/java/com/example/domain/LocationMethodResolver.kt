package com.example.domain

import com.example.model.AsrJuristicMethod
import com.example.model.CalculationMethod
import com.example.model.HighLatitudeMethod
import com.example.model.SavedLocation
import kotlin.math.abs

enum class HijriCalendarAuthority(
  val apiParam: String,
  val displayName: String,
  val defaultAdjustment: Int,
) {
  UAQ("UAQ", "Umm al-Qura", 0),
  HJCOSA("HJCoSA", "Global Crescent (HJCoSA)", 0),
  DIYANET("DIYANET", "Diyanet", 0),
  SOUTH_ASIA("UAQ", "Pakistan / South Asia", 0),
}

data class ResolvedCalculationProfile(
  val calculationMethod: CalculationMethod,
  val asrMethod: AsrJuristicMethod,
  val highLatitudeMethod: HighLatitudeMethod,
  val hijriAuthority: HijriCalendarAuthority = HijriCalendarAuthority.HJCOSA,
  val hijriDayAdjustment: Int = hijriAuthority.defaultAdjustment,
  val inferredTimeZoneId: String? = null,
)

object LocationMethodResolver {
  fun resolveForLocation(location: SavedLocation): ResolvedCalculationProfile {
    val country = location.countryName.lowercase()
    val city = location.cityName.lowercase()
    val tz = location.timeZoneId
    val lat = location.latitude
    val lon = location.longitude

    val highLat =
      if (abs(lat) >= 48.0) HighLatitudeMethod.ANGLE_BASED else HighLatitudeMethod.ANGLE_BASED

    // 1. South Asia (Pakistan, India, Bangladesh, Afghanistan, Sri Lanka, Nepal)
    val isPakistanBox = lat in 23.5..37.2 && lon in 60.8..77.8
    val isSouthAsiaCountry =
      country.contains("pakistan") ||
        country.contains("india") ||
        country.contains("bangladesh") ||
        country.contains("afghanistan") ||
        country.contains("sri lanka") ||
        country.contains("nepal")
    val isSouthAsiaTz =
      tz == "Asia/Karachi" ||
        tz == "Asia/Kolkata" ||
        tz == "Asia/Calcutta" ||
        tz == "Asia/Dhaka" ||
        tz == "Asia/Kabul" ||
        tz == "Asia/Colombo" ||
        tz == "Asia/Kathmandu"

    if (isSouthAsiaCountry || isSouthAsiaTz || isPakistanBox || city.contains("rajanpur")) {
      return ResolvedCalculationProfile(
        calculationMethod = CalculationMethod.KARACHI,
        asrMethod = AsrJuristicMethod.HANAFI,
        highLatitudeMethod = highLat,
        hijriAuthority = HijriCalendarAuthority.SOUTH_ASIA,
        hijriDayAdjustment = 0,
        inferredTimeZoneId = if (isPakistanBox) "Asia/Karachi" else null,
      )
    }

    // 2. Saudi Arabia & Arabian Peninsula
    if (
      country.contains("saudi") ||
        country.contains("uae") ||
        country.contains("emirates") ||
        country.contains("qatar") ||
        country.contains("kuwait") ||
        country.contains("bahrain") ||
        country.contains("oman") ||
        country.contains("yemen") ||
        tz in setOf("Asia/Riyadh", "Asia/Dubai", "Asia/Qatar", "Asia/Kuwait", "Asia/Bahrain", "Asia/Muscat")
    ) {
      return ResolvedCalculationProfile(
        calculationMethod = CalculationMethod.MAKKAH,
        asrMethod = AsrJuristicMethod.STANDARD,
        highLatitudeMethod = highLat,
        hijriAuthority = HijriCalendarAuthority.UAQ,
        hijriDayAdjustment = 0,
      )
    }

    // 3. Turkey
    if (country.contains("turkey") || country.contains("türkiye") || tz == "Europe/Istanbul") {
      return ResolvedCalculationProfile(
        calculationMethod = CalculationMethod.TURKEY,
        asrMethod = AsrJuristicMethod.STANDARD,
        highLatitudeMethod = highLat,
        hijriAuthority = HijriCalendarAuthority.DIYANET,
        hijriDayAdjustment = 0,
      )
    }

    // 4. Iran
    if (country.contains("iran") || tz == "Asia/Tehran") {
      return ResolvedCalculationProfile(
        calculationMethod = CalculationMethod.TEHRAN,
        asrMethod = AsrJuristicMethod.STANDARD,
        highLatitudeMethod = highLat,
        hijriAuthority = HijriCalendarAuthority.HJCOSA,
        hijriDayAdjustment = 0,
      )
    }

    // 5. Southeast Asia (Singapore, Malaysia, Indonesia, Brunei)
    if (
      country.contains("singapore") ||
        country.contains("malaysia") ||
        country.contains("indonesia") ||
        country.contains("brunei") ||
        tz in setOf("Asia/Singapore", "Asia/Kuala_Lumpur", "Asia/Jakarta", "Asia/Makassar", "Asia/Jayapura")
    ) {
      return ResolvedCalculationProfile(
        calculationMethod = CalculationMethod.SINGAPORE,
        asrMethod = AsrJuristicMethod.STANDARD,
        highLatitudeMethod = highLat,
        hijriAuthority = HijriCalendarAuthority.UAQ,
        hijriDayAdjustment = 0,
      )
    }

    // 6. Egypt & Levant / North-East Africa
    if (
      country.contains("egypt") ||
        country.contains("jordan") ||
        country.contains("lebanon") ||
        country.contains("palestine") ||
        country.contains("iraq") ||
        country.contains("syria") ||
        country.contains("sudan") ||
        country.contains("libya") ||
        tz in setOf("Africa/Cairo", "Asia/Amman", "Asia/Beirut", "Asia/Jerusalem", "Asia/Baghdad", "Asia/Damascus")
    ) {
      return ResolvedCalculationProfile(
        calculationMethod = CalculationMethod.EGYPT,
        asrMethod = AsrJuristicMethod.STANDARD,
        highLatitudeMethod = highLat,
        hijriAuthority = HijriCalendarAuthority.HJCOSA,
        hijriDayAdjustment = 0,
      )
    }

    // 7. North America (USA, Canada, Mexico)
    if (
      country.contains("usa") ||
        country.contains("united states") ||
        country.contains("canada") ||
        country.contains("mexico") ||
        tz.startsWith("America/")
    ) {
      return ResolvedCalculationProfile(
        calculationMethod = CalculationMethod.ISNA,
        asrMethod = AsrJuristicMethod.STANDARD,
        highLatitudeMethod = highLat,
        hijriAuthority = HijriCalendarAuthority.UAQ,
        hijriDayAdjustment = 0,
      )
    }

    // 8. Default: Muslim World League (Europe, UK, Africa, Oceania, East Asia)
    return ResolvedCalculationProfile(
      calculationMethod = CalculationMethod.MWL,
      asrMethod = AsrJuristicMethod.STANDARD,
      highLatitudeMethod = highLat,
      hijriAuthority = HijriCalendarAuthority.HJCOSA,
      hijriDayAdjustment = 0,
    )
  }

  fun isPakistanLocation(location: SavedLocation): Boolean {
    val country = location.countryName.lowercase()
    val city = location.cityName.lowercase()
    val tz = location.timeZoneId
    val isPakistanBox = location.latitude in 23.5..37.2 && location.longitude in 60.8..77.8
    return country.contains("pakistan") ||
      tz == "Asia/Karachi" ||
      city.contains("rajanpur") ||
      isPakistanBox
  }
}
