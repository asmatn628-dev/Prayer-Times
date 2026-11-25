package com.example.domain

import android.icu.util.IslamicCalendar
import com.example.model.AsrJuristicMethod
import com.example.model.CalculationMethod
import com.example.model.DailyPrayerSchedule
import com.example.model.HighLatitudeMethod
import com.example.model.JamatConfig
import com.example.model.PrayerSettings
import com.example.model.PrayerType
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.*

data class NextPrayerInfo(
  val prayerType: PrayerType,
  val targetEpochMillis: Long,
  val formattedTime: String,
  val isTomorrow: Boolean,
)

data class JamatInfo(
  val prayerType: PrayerType,
  val jamatEpochMillis: Long,
  val formattedTime: String,
  val isInActiveJamatWindow: Boolean,
  val isTomorrow: Boolean,
)

object PrayerTimeCalculator {
  private const val KAABA_LAT = 21.422487
  private const val KAABA_LON = 39.826206

  private val HIJRI_MONTHS =
    arrayOf(
      "Muharram",
      "Safar",
      "Rabi al-Awwal",
      "Rabi al-Thani",
      "Jumada al-Awwal",
      "Jumada al-Thani",
      "Rajab",
      "Sha'ban",
      "Ramadan",
      "Shawwal",
      "Dhu al-Qi'dah",
      "Dhu al-Hijjah",
    )

  fun calculateDay(
    year: Int,
    month: Int, // 1..12
    day: Int,
    latitude: Double,
    longitude: Double,
    timeZoneId: String,
    method: CalculationMethod,
    asrMethod: AsrJuristicMethod,
    highLatitudeMethod: HighLatitudeMethod,
    hijriDayAdjustment: Int = 0,
  ): DailyPrayerSchedule {
    val tz = TimeZone.getTimeZone(timeZoneId)
    val cal = Calendar.getInstance(tz).apply {
      set(Calendar.YEAR, year)
      set(Calendar.MONTH, month - 1)
      set(Calendar.DAY_OF_MONTH, day)
      set(Calendar.HOUR_OF_DAY, 12)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val tzOffsetHours = tz.getOffset(cal.timeInMillis) / 3_600_000.0
    val jd = julianDate(year, month, day) - longitude / 360.0

    // Initial seed times (fraction of day)
    var fajr = 5.0 / 24.0
    var sunrise = 6.0 / 24.0
    var dhuhr = 12.0 / 24.0
    var asr = 15.0 / 24.0
    var sunset = 18.0 / 24.0
    var isha = 19.0 / 24.0

    // Two iterations refine solar declination for each specific prayer time
    repeat(2) {
      fajr = sunAngleTime(jd, fajr, latitude, method.fajrAngle, isMorning = true)
      sunrise = sunAngleTime(jd, sunrise, latitude, 0.833, isMorning = true)
      dhuhr = midDay(jd, dhuhr)
      asr = asrTime(jd, asr, latitude, asrMethod.shadowFactor)
      sunset = sunAngleTime(jd, sunset, latitude, 0.833, isMorning = false)
      isha =
        if (method.ishaIntervalMinutes != null) {
          sunset + method.ishaIntervalMinutes / (24.0 * 60.0)
        } else {
          sunAngleTime(jd, isha, latitude, method.ishaAngle, isMorning = false)
        }
    }

    var maghrib =
      if (method.maghribAngle != null) {
        sunAngleTime(jd, sunset, latitude, method.maghribAngle, isMorning = false)
      } else {
        sunset
      }

    // Convert fraction of day to local hours
    fun toLocalHours(dayFraction: Double): Double =
      if (dayFraction.isNaN()) Double.NaN else (dayFraction * 24.0) + tzOffsetHours - longitude / 15.0

    var fajrH = toLocalHours(fajr)
    val sunriseH = toLocalHours(sunrise)
    val dhuhrH = toLocalHours(dhuhr) + method.dhuhrOffsetMinutes / 60.0
    val asrH = toLocalHours(asr)
    val sunsetH = toLocalHours(sunset)
    var maghribH = toLocalHours(maghrib) + method.maghribOffsetMinutes / 60.0
    var ishaH = toLocalHours(isha)

    // Apply high-latitude adjustments when night/twilight angles don't intersect
    if (!sunriseH.isNaN() && !sunsetH.isNaN()) {
      val nightDuration = positiveMod(sunriseH - sunsetH, 24.0)

      if (fajrH.isNaN() || positiveMod(sunriseH - fajrH, 24.0) > nightDuration * 0.75) {
        val portion = nightPortion(method.fajrAngle, nightDuration, highLatitudeMethod)
        fajrH = sunriseH - portion
      }

      if (method.ishaIntervalMinutes != null) {
        ishaH = sunsetH + method.ishaIntervalMinutes / 60.0
      } else if (ishaH.isNaN() || positiveMod(ishaH - sunsetH, 24.0) > nightDuration * 0.75) {
        val portion = nightPortion(method.ishaAngle, nightDuration, highLatitudeMethod)
        ishaH = sunsetH + portion
      }

      if (method.maghribAngle != null && maghribH.isNaN()) {
        val portion = nightPortion(method.maghribAngle, nightDuration, highLatitudeMethod)
        maghribH = sunsetH + portion + method.maghribOffsetMinutes / 60.0
      }
    }

    // Normalize into minutes from midnight [0, 1440)
    fun toMinutes(hours: Double, fallbackHours: Double): Double {
      val h = if (hours.isNaN()) fallbackHours else hours
      return positiveMod(h, 24.0) * 60.0
    }

    val hijri = formatHijriDate(year, month, day, hijriDayAdjustment)
    return DailyPrayerSchedule(
      year = year,
      month = month,
      day = day,
      hijriDateText = hijri,
      fajrMinutes = toMinutes(fajrH, 5.0),
      sunriseMinutes = toMinutes(sunriseH, 6.0),
      dhuhrMinutes = toMinutes(dhuhrH, 12.0),
      asrMinutes = toMinutes(asrH, 15.0),
      maghribMinutes = toMinutes(maghribH, 18.0),
      ishaMinutes = toMinutes(ishaH, 19.5),
    )
  }

  fun calculateMonth(
    year: Int,
    month: Int,
    latitude: Double,
    longitude: Double,
    timeZoneId: String,
    method: CalculationMethod,
    asrMethod: AsrJuristicMethod,
    highLatitudeMethod: HighLatitudeMethod,
    hijriDayAdjustment: Int = 0,
  ): List<DailyPrayerSchedule> {
    val cal = Calendar.getInstance().apply {
      set(Calendar.YEAR, year)
      set(Calendar.MONTH, month - 1)
      set(Calendar.DAY_OF_MONTH, 1)
    }
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    return (1..daysInMonth).map { day ->
      calculateDay(
        year,
        month,
        day,
        latitude,
        longitude,
        timeZoneId,
        method,
        asrMethod,
        highLatitudeMethod,
        hijriDayAdjustment,
      )
    }
  }

  fun findNextPrayer(
    nowMillis: Long,
    todaySchedule: DailyPrayerSchedule,
    tomorrowSchedule: DailyPrayerSchedule,
    timeZoneId: String,
    use24HourFormat: Boolean,
  ): NextPrayerInfo {
    val tz = TimeZone.getTimeZone(timeZoneId)
    for (prayer in PrayerType.obligatoryPrayers) {
      val targetMillis = prayerEpochMillis(todaySchedule, prayer, tz)
      if (targetMillis > nowMillis) {
        return NextPrayerInfo(
          prayerType = prayer,
          targetEpochMillis = targetMillis,
          formattedTime = formatMinutes(todaySchedule.minutesFor(prayer), use24HourFormat),
          isTomorrow = false,
        )
      }
    }
    val tomorrowFajrMillis = prayerEpochMillis(tomorrowSchedule, PrayerType.FAJR, tz)
    return NextPrayerInfo(
      prayerType = PrayerType.FAJR,
      targetEpochMillis = tomorrowFajrMillis,
      formattedTime = formatMinutes(tomorrowSchedule.minutesFor(PrayerType.FAJR), use24HourFormat),
      isTomorrow = true,
    )
  }

  fun prayerEpochMillis(schedule: DailyPrayerSchedule, prayer: PrayerType, tz: TimeZone): Long {
    val totalMinutes = schedule.minutesFor(prayer).roundToInt()
    val hour = (totalMinutes / 60).coerceIn(0, 23)
    val minute = (totalMinutes % 60).coerceIn(0, 59)
    val cal = Calendar.getInstance(tz).apply {
      set(Calendar.YEAR, schedule.year)
      set(Calendar.MONTH, schedule.month - 1)
      set(Calendar.DAY_OF_MONTH, schedule.day)
      set(Calendar.HOUR_OF_DAY, hour)
      set(Calendar.MINUTE, minute)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
  }

  fun jamatMinutesFor(schedule: DailyPrayerSchedule, prayer: PrayerType, config: JamatConfig): Double {
    return if (config.useFixedTime) {
      (config.fixedHour * 60 + config.fixedMinute).toDouble()
    } else {
      schedule.minutesFor(prayer) + config.offsetMinutes
    }
  }

  fun jamatEpochMillis(
    schedule: DailyPrayerSchedule,
    prayer: PrayerType,
    config: JamatConfig,
    tz: TimeZone,
  ): Long {
    val totalMinutes = jamatMinutesFor(schedule, prayer, config).roundToInt()
    val dayCarry = if (totalMinutes >= 1440) 1 else 0
    val modMinutes = ((totalMinutes % 1440) + 1440) % 1440
    val cal = Calendar.getInstance(tz).apply {
      set(Calendar.YEAR, schedule.year)
      set(Calendar.MONTH, schedule.month - 1)
      set(Calendar.DAY_OF_MONTH, schedule.day)
      add(Calendar.DAY_OF_MONTH, dayCarry)
      set(Calendar.HOUR_OF_DAY, modMinutes / 60)
      set(Calendar.MINUTE, modMinutes % 60)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
  }

  fun findActiveOrNextJamat(
    nowMillis: Long,
    todaySchedule: DailyPrayerSchedule,
    tomorrowSchedule: DailyPrayerSchedule,
    settings: PrayerSettings,
  ): JamatInfo {
    val tz = TimeZone.getTimeZone(settings.location.timeZoneId)
    for (prayer in PrayerType.obligatoryPrayers) {
      val config = settings.jamatFor(prayer)
      val startMillis = prayerEpochMillis(todaySchedule, prayer, tz)
      val jamatMillis = jamatEpochMillis(todaySchedule, prayer, config, tz)
      if (jamatMillis > nowMillis) {
        val inWindow = nowMillis >= startMillis
        return JamatInfo(
          prayerType = prayer,
          jamatEpochMillis = jamatMillis,
          formattedTime = formatMinutes(jamatMinutesFor(todaySchedule, prayer, config), settings.use24HourFormat),
          isInActiveJamatWindow = inWindow,
          isTomorrow = false,
        )
      }
    }
    val fajrConfig = settings.jamatFor(PrayerType.FAJR)
    val tomorrowJamatMillis = jamatEpochMillis(tomorrowSchedule, PrayerType.FAJR, fajrConfig, tz)
    return JamatInfo(
      prayerType = PrayerType.FAJR,
      jamatEpochMillis = tomorrowJamatMillis,
      formattedTime = formatMinutes(jamatMinutesFor(tomorrowSchedule, PrayerType.FAJR, fajrConfig), settings.use24HourFormat),
      isInActiveJamatWindow = false,
      isTomorrow = true,
    )
  }

  fun calculatePrayerWindowProgress(
    nowMillis: Long,
    todaySchedule: DailyPrayerSchedule,
    tomorrowSchedule: DailyPrayerSchedule,
    timeZoneId: String,
  ): Float {
    val tz = TimeZone.getTimeZone(timeZoneId)
    val points = PrayerType.obligatoryPrayers.map { prayerEpochMillis(todaySchedule, it, tz) }
    val nextIdx = points.indexOfFirst { it > nowMillis }
    return when {
      nextIdx == 0 -> {
        val fajr = points.first()
        val prevIsha = fajr - 8 * 3_600_000L
        ((nowMillis - prevIsha).toFloat() / (fajr - prevIsha).coerceAtLeast(1L)).coerceIn(0f, 1f)
      }
      nextIdx > 0 -> {
        val prev = points[nextIdx - 1]
        val next = points[nextIdx]
        ((nowMillis - prev).toFloat() / (next - prev).coerceAtLeast(1L)).coerceIn(0f, 1f)
      }
      else -> {
        val isha = points.last()
        val tomorrowFajr = prayerEpochMillis(tomorrowSchedule, PrayerType.FAJR, tz)
        ((nowMillis - isha).toFloat() / (tomorrowFajr - isha).coerceAtLeast(1L)).coerceIn(0f, 1f)
      }
    }
  }

  fun formatMinutes(minutesFromMidnight: Double, use24HourFormat: Boolean): String {
    val rounded = minutesFromMidnight.roundToInt().let { ((it % 1440) + 1440) % 1440 }
    val hour24 = rounded / 60
    val minute = rounded % 60
    return if (use24HourFormat) {
      String.format(Locale.US, "%02d:%02d", hour24, minute)
    } else {
      val amPm = if (hour24 < 12) "AM" else "PM"
      val hour12 = when {
        hour24 == 0 -> 12
        hour24 > 12 -> hour24 - 12
        else -> hour24
      }
      String.format(Locale.US, "%d:%02d %s", hour12, minute, amPm)
    }
  }

  fun formatCountdown(millisRemaining: Long): String {
    val totalSeconds = max(0L, millisRemaining / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
  }

  /**
   * Initial great-circle bearing in degrees clockwise from True North [0, 360).
   */
  fun calculateQiblaBearing(latitude: Double, longitude: Double): Double {
    val lat1 = Math.toRadians(latitude)
    val lon1 = Math.toRadians(longitude)
    val lat2 = Math.toRadians(KAABA_LAT)
    val lon2 = Math.toRadians(KAABA_LON)
    val dLon = lon2 - lon1
    val y = sin(dLon) * cos(lat2)
    val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
    val bearing = Math.toDegrees(atan2(y, x))
    return positiveMod(bearing, 360.0)
  }

  fun calculateDistanceToMakkahKm(latitude: Double, longitude: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(KAABA_LAT - latitude)
    val dLon = Math.toRadians(KAABA_LON - longitude)
    val a =
      sin(dLat / 2).pow(2) +
        cos(Math.toRadians(latitude)) * cos(Math.toRadians(KAABA_LAT)) * sin(dLon / 2).pow(2)
    return 2.0 * r * asin(min(1.0, sqrt(a)))
  }

  fun formatHijriDate(year: Int, month: Int, day: Int, adjustmentDays: Int = 0): String {
    return try {
      val gregCal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month - 1)
        set(Calendar.DAY_OF_MONTH, day)
        set(Calendar.HOUR_OF_DAY, 12)
        if (adjustmentDays != 0) {
          add(Calendar.DAY_OF_MONTH, adjustmentDays)
        }
      }
      val islamic =
        IslamicCalendar().apply {
          calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
          timeInMillis = gregCal.timeInMillis
        }
      val hDay = islamic.get(IslamicCalendar.DAY_OF_MONTH)
      val hMonthIdx = islamic.get(IslamicCalendar.MONTH).coerceIn(0, 11)
      val hYear = islamic.get(IslamicCalendar.YEAR)
      "$hDay ${HIJRI_MONTHS[hMonthIdx]} $hYear AH"
    } catch (_: Throwable) {
      ""
    }
  }

  fun formatHijriDayOnly(year: Int, month: Int, day: Int, adjustmentDays: Int = 0): String {
    return try {
      val gregCal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month - 1)
        set(Calendar.DAY_OF_MONTH, day)
        set(Calendar.HOUR_OF_DAY, 12)
        if (adjustmentDays != 0) {
          add(Calendar.DAY_OF_MONTH, adjustmentDays)
        }
      }
      val islamic =
        IslamicCalendar().apply {
          calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
          timeInMillis = gregCal.timeInMillis
        }
      islamic.get(IslamicCalendar.DAY_OF_MONTH).toString()
    } catch (_: Throwable) {
      ""
    }
  }

  // --- Astronomical primitives ---

  private fun julianDate(year: Int, month: Int, day: Int): Double {
    var y = year
    var m = month
    if (m <= 2) {
      y -= 1
      m += 12
    }
    val a = floor(y / 100.0)
    val b = 2.0 - a + floor(a / 4.0)
    return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
  }

  private data class SolarPosition(val declinationRad: Double, val eqOfTimeHours: Double)

  private fun sunPosition(jd: Double): SolarPosition {
    val d = jd - 2451545.0
    val g = Math.toRadians(positiveMod(357.529 + 0.98560028 * d, 360.0))
    val q = positiveMod(280.459 + 0.98564736 * d, 360.0)
    val l = Math.toRadians(positiveMod(q + 1.915 * sin(g) + 0.020 * sin(2.0 * g), 360.0))
    val e = Math.toRadians(23.439 - 0.00000036 * d)
    val raHours = positiveMod(Math.toDegrees(atan2(cos(e) * sin(l), cos(l))) / 15.0, 24.0)
    val decl = asin(sin(e) * sin(l))
    var eqT = q / 15.0 - raHours
    if (eqT > 12.0) eqT -= 24.0
    if (eqT < -12.0) eqT += 24.0
    return SolarPosition(declinationRad = decl, eqOfTimeHours = eqT)
  }

  private fun midDay(jd: Double, dayFraction: Double): Double {
    val eqT = sunPosition(jd + dayFraction).eqOfTimeHours
    val noon = positiveMod(12.0 - eqT, 24.0)
    return noon / 24.0
  }

  private fun sunAngleTime(
    jd: Double,
    dayFraction: Double,
    latitudeDeg: Double,
    depressionAngleDeg: Double,
    isMorning: Boolean,
  ): Double {
    val decl = sunPosition(jd + dayFraction).declinationRad
    val latRad = Math.toRadians(latitudeDeg)
    val noonFrac = midDay(jd, dayFraction)
    val cosH =
      (-sin(Math.toRadians(depressionAngleDeg)) - sin(latRad) * sin(decl)) /
        (cos(latRad) * cos(decl))
    if (cosH < -1.0 || cosH > 1.0) return Double.NaN
    val hourAngleFrac = Math.toDegrees(acos(cosH)) / 360.0
    return if (isMorning) noonFrac - hourAngleFrac else noonFrac + hourAngleFrac
  }

  private fun asrTime(jd: Double, dayFraction: Double, latitudeDeg: Double, shadowFactor: Int): Double {
    val decl = sunPosition(jd + dayFraction).declinationRad
    val latRad = Math.toRadians(latitudeDeg)
    val noonFrac = midDay(jd, dayFraction)
    val elevationRad = atan(1.0 / (shadowFactor + tan(abs(latRad - decl))))
    val cosH = (sin(elevationRad) - sin(latRad) * sin(decl)) / (cos(latRad) * cos(decl))
    if (cosH < -1.0 || cosH > 1.0) return Double.NaN
    val hourAngleFrac = Math.toDegrees(acos(cosH)) / 360.0
    return noonFrac + hourAngleFrac
  }

  private fun nightPortion(angle: Double, nightHours: Double, method: HighLatitudeMethod): Double {
    val factor =
      when (method) {
        HighLatitudeMethod.MIDDLE_OF_NIGHT -> 0.5
        HighLatitudeMethod.ONE_SEVENTH -> 1.0 / 7.0
        HighLatitudeMethod.ANGLE_BASED -> angle / 60.0
      }
    return factor * nightHours
  }

  private fun positiveMod(value: Double, mod: Double): Double = ((value % mod) + mod) % mod
}
