package com.example.model

import androidx.annotation.RawRes
import com.example.R

enum class PrayerType(
  val displayName: String,
  val arabicName: String,
  val isObligatory: Boolean,
  val notificationRequestCode: Int,
  val endNotificationRequestCode: Int,
) {
  FAJR("Fajr", "الفجر", true, 2001, 2101),
  SUNRISE("Sunrise", "الشروق", false, 2000, 2100),
  DHUHR("Dhuhr", "الظهر", true, 2002, 2102),
  ASR("Asr", "العصر", true, 2003, 2103),
  MAGHRIB("Maghrib", "المغرب", true, 2004, 2104),
  ISHA("Isha", "العشاء", true, 2005, 2105);

  fun endBoundaryLabel(ishaHanafiEnd: Boolean = false): String =
    when (this) {
      FAJR -> "Sunrise"
      SUNRISE -> "Sunrise"
      DHUHR -> "Asr"
      ASR -> "Maghrib"
      MAGHRIB -> "Isha"
      ISHA -> if (ishaHanafiEnd) "Islamic Midnight" else "Fajr"
    }

  companion object {
    val obligatoryPrayers: List<PrayerType> = entries.filter { it.isObligatory }
  }
}

enum class CalculationMethod(
  val displayName: String,
  val shortName: String,
  val fajrAngle: Double,
  val ishaAngle: Double,
  val ishaIntervalMinutes: Int? = null,
  val maghribAngle: Double? = null,
  val dhuhrOffsetMinutes: Int = 0,
  val maghribOffsetMinutes: Int = 0,
) {
  MWL("Muslim World League", "MWL", 18.0, 17.0),
  ISNA("Islamic Society of North America", "ISNA", 15.0, 15.0),
  EGYPT("Egyptian General Authority", "Egypt", 19.5, 17.5),
  MAKKAH("Umm Al-Qura, Makkah", "Makkah", 18.5, 0.0, ishaIntervalMinutes = 90),
  KARACHI(
    displayName = "University of Islamic Sciences, Karachi",
    shortName = "Karachi",
    fajrAngle = 18.0,
    ishaAngle = 18.0,
    dhuhrOffsetMinutes = 5,
    maghribOffsetMinutes = 5,
  ),
  TEHRAN("Institute of Geophysics, Tehran", "Tehran", 17.7, 14.0, maghribAngle = 4.5),
  SINGAPORE("MUIS Singapore", "Singapore", 20.0, 18.0),
  TURKEY("Diyanet İşleri Başkanlığı", "Turkey", 18.0, 17.0),
}

enum class AsrJuristicMethod(val displayName: String, val shadowFactor: Int) {
  STANDARD("Standard (Shafi'i, Maliki, Hanbali)", 1),
  HANAFI("Hanafi", 2),
}

enum class HighLatitudeMethod(val displayName: String) {
  ANGLE_BASED("Angle-Based (Recommended)"),
  ONE_SEVENTH("One-Seventh of Night"),
  MIDDLE_OF_NIGHT("Middle of Night"),
}

enum class AdhanSound(
  val id: String,
  val displayName: String,
  val subtitle: String,
  @RawRes val rawResId: Int?,
) {
  MAKKAH("makkah", "Makkah Hijaz Tone", "Warm resonant melodic cadence", R.raw.adhan_makkah),
  MADINAH("madinah", "Madinah Bayati Tone", "Gentle contemplative call", R.raw.adhan_madinah),
  FAJR_DAWN("fajr_dawn", "Dawn Tranquility", "Calm harmonic fifths for Fajr", R.raw.adhan_fajr),
  SOFT_CHIME("soft_chime", "Minimalist Chime", "Subtle acoustic bell chime", R.raw.adhan_chime),
  DEFAULT_SYSTEM("system", "System Notification Sound", "Uses device default alert tone", null),
  SILENT("silent", "Silent Banner Only", "Visual notification without sound", null);

  companion object {
    fun fromId(id: String?): AdhanSound = entries.firstOrNull { it.id == id } ?: MAKKAH
  }
}

enum class ThemeMode(val displayName: String) {
  SYSTEM("System Default"),
  LIGHT("Light"),
  DARK("Dark"),
}

enum class HadithLanguage(
  val code: String,
  val displayName: String,
  val nativeLabel: String,
  val sectionTitle: String,
  val isRtl: Boolean,
  val usesNastaliq: Boolean = false,
) {
  ENGLISH("en", "English", "English", "HADITH OF THE DAY", false, false),
  ARABIC("ar", "Arabic", "العربية", "حديث اليوم", true, false),
  URDU("ur", "Urdu", "اردو", "آج کی حدیث", true, true),
  PUNJABI("pa", "Punjabi", "پنجابی", "اج دی حدیث", true, true),
  SARAIKI("skr", "Saraiki", "سرائیکی", "اج دی حدیث", true, true),
  HINDI("hi", "Hindi", "हिन्दी", "आज की हदीस", false, false);

  companion object {
    fun fromCode(code: String?): HadithLanguage =
      entries.firstOrNull { it.code == code } ?: ENGLISH
  }
}

data class PrayerAlertConfig(
  val enabled: Boolean = true,
  val sound: AdhanSound = AdhanSound.MAKKAH,
  val offsetMinutes: Int = 0, // 0 = at prayer time, 5/10/15/30 = minutes before
)

data class PrayerEndReminderConfig(
  val enabled: Boolean = false,
  val minutesBefore: Int = 15, // minutes before prayer end time (5..60)
  val sound: AdhanSound = AdhanSound.SOFT_CHIME,
  val ishaHanafiEnd: Boolean = false, // true = Hanafi Isha end (Islamic Midnight), false = Standard (Fajr)
)

data class SavedLocation(
  val latitude: Double = 21.4225,
  val longitude: Double = 39.8262,
  val cityName: String = "Makkah",
  val countryName: String = "Saudi Arabia",
  val timeZoneId: String = "Asia/Riyadh",
  val isGps: Boolean = false,
  val updatedAtMillis: Long = 0L,
) {
  val displayLabel: String
    get() = if (countryName.isNotBlank()) "$cityName, $countryName" else cityName
}

data class OfflineCity(
  val name: String,
  val country: String,
  val latitude: Double,
  val longitude: Double,
  val timeZoneId: String,
)

data class DailyPrayerSchedule(
  val year: Int,
  val month: Int, // 1..12
  val day: Int,
  val hijriDateText: String,
  val fajrMinutes: Double,
  val sunriseMinutes: Double,
  val dhuhrMinutes: Double,
  val asrMinutes: Double,
  val maghribMinutes: Double,
  val ishaMinutes: Double,
  val hijriDayNumber: Int? = null,
) {
  fun minutesFor(type: PrayerType): Double =
    when (type) {
      PrayerType.FAJR -> fajrMinutes
      PrayerType.SUNRISE -> sunriseMinutes
      PrayerType.DHUHR -> dhuhrMinutes
      PrayerType.ASR -> asrMinutes
      PrayerType.MAGHRIB -> maghribMinutes
      PrayerType.ISHA -> ishaMinutes
    }
}

data class JamatConfig(
  val useFixedTime: Boolean = false,
  val offsetMinutes: Int = 15, // Relative minutes after prayer start (0 = exact)
  val fixedHour: Int = 12,     // 0..23 when useFixedTime = true
  val fixedMinute: Int = 30,   // 0..59 when useFixedTime = true
)

data class PrayerSettings(
  val location: SavedLocation = SavedLocation(),
  val autoSelectMethodByLocation: Boolean = true,
  val autoHijriByLocation: Boolean = true,
  val hijriDayOffset: Int = 0,
  val calculationMethod: CalculationMethod = CalculationMethod.MAKKAH,
  val asrMethod: AsrJuristicMethod = AsrJuristicMethod.STANDARD,
  val highLatitudeMethod: HighLatitudeMethod = HighLatitudeMethod.ANGLE_BASED,
  val use24HourFormat: Boolean = false,
  val themeMode: ThemeMode = ThemeMode.SYSTEM,
  val persistentPanelEnabled: Boolean = false,
  val showJamatTimings: Boolean = true,
  val fajrEndReminderEnabled: Boolean = true,
  val fajrEndReminderMinutesBefore: Int = 15,
  val fajrEndReminderSound: AdhanSound = AdhanSound.SOFT_CHIME,
  val endReminders: Map<PrayerType, PrayerEndReminderConfig> = defaultEndReminders(),
  val ishraqReminderEnabled: Boolean = true,
  val ishraqReminderSound: AdhanSound = AdhanSound.SOFT_CHIME,
  val hadithLanguage: HadithLanguage = HadithLanguage.ENGLISH,
  val jamatConfigs: Map<PrayerType, JamatConfig> = defaultJamatConfigs(),
  val jumuahJamatConfig: JamatConfig = defaultJumuahJamat(),
  val alerts: Map<PrayerType, PrayerAlertConfig> = defaultAlerts(),
) {
  fun alertFor(prayerType: PrayerType): PrayerAlertConfig =
    alerts[prayerType] ?: defaultAlertFor(prayerType)

  fun endReminderFor(prayerType: PrayerType): PrayerEndReminderConfig =
    endReminders[prayerType] ?: defaultEndReminderFor(prayerType)

  fun jamatFor(prayerType: PrayerType): JamatConfig =
    jamatConfigs[prayerType] ?: defaultJamatFor(prayerType)

  fun effectiveJamatFor(prayerType: PrayerType, isFriday: Boolean): JamatConfig =
    if (isFriday && prayerType == PrayerType.DHUHR) jumuahJamatConfig else jamatFor(prayerType)

  fun effectiveHijriAuthority(): com.example.domain.HijriCalendarAuthority =
    com.example.domain.LocationMethodResolver.resolveForLocation(location).hijriAuthority

  fun effectiveHijriAdjustment(): Int =
    if (autoHijriByLocation) {
      com.example.domain.LocationMethodResolver.resolveForLocation(location).hijriDayAdjustment
    } else {
      hijriDayOffset
    }

  companion object {
    fun defaultAlertFor(prayerType: PrayerType): PrayerAlertConfig =
      when (prayerType) {
        PrayerType.FAJR -> PrayerAlertConfig(enabled = true, sound = AdhanSound.FAJR_DAWN, offsetMinutes = 0)
        PrayerType.SUNRISE -> PrayerAlertConfig(enabled = false, sound = AdhanSound.SILENT, offsetMinutes = 0)
        else -> PrayerAlertConfig(enabled = true, sound = AdhanSound.MAKKAH, offsetMinutes = 0)
      }

    fun defaultAlerts(): Map<PrayerType, PrayerAlertConfig> =
      PrayerType.obligatoryPrayers.associateWith { defaultAlertFor(it) }

    fun defaultEndReminderFor(prayerType: PrayerType): PrayerEndReminderConfig =
      when (prayerType) {
        PrayerType.FAJR ->
          PrayerEndReminderConfig(enabled = true, minutesBefore = 15, sound = AdhanSound.SOFT_CHIME)
        PrayerType.MAGHRIB ->
          PrayerEndReminderConfig(enabled = true, minutesBefore = 30, sound = AdhanSound.SOFT_CHIME)
        else ->
          PrayerEndReminderConfig(enabled = false, minutesBefore = 15, sound = AdhanSound.SOFT_CHIME)
      }

    fun defaultEndReminders(): Map<PrayerType, PrayerEndReminderConfig> =
      PrayerType.obligatoryPrayers.associateWith { defaultEndReminderFor(it) }

    fun defaultJamatFor(prayerType: PrayerType): JamatConfig =
      when (prayerType) {
        PrayerType.MAGHRIB -> JamatConfig(useFixedTime = false, offsetMinutes = 0, fixedHour = 18, fixedMinute = 0)
        PrayerType.FAJR -> JamatConfig(useFixedTime = false, offsetMinutes = 15, fixedHour = 5, fixedMinute = 30)
        PrayerType.DHUHR -> JamatConfig(useFixedTime = false, offsetMinutes = 15, fixedHour = 13, fixedMinute = 30)
        PrayerType.ASR -> JamatConfig(useFixedTime = false, offsetMinutes = 15, fixedHour = 16, fixedMinute = 15)
        PrayerType.ISHA -> JamatConfig(useFixedTime = false, offsetMinutes = 15, fixedHour = 20, fixedMinute = 0)
        PrayerType.SUNRISE -> JamatConfig(useFixedTime = false, offsetMinutes = 0)
      }

    fun defaultJumuahJamat(): JamatConfig =
      JamatConfig(useFixedTime = true, offsetMinutes = 45, fixedHour = 13, fixedMinute = 30)

    fun defaultJamatConfigs(): Map<PrayerType, JamatConfig> =
      PrayerType.obligatoryPrayers.associateWith { defaultJamatFor(it) }
  }
}

enum class DhikrPhrase(
  val transliteration: String,
  val arabic: String,
  val meaning: String,
) {
  SUBHANALLAH("SubhanAllah", "سُبْحَانَ اللَّهِ", "Glory be to Allah"),
  ALHAMDULILLAH("Alhamdulillah", "الْحَمْدُ لِلَّهِ", "All praise is due to Allah"),
  ALLAHU_AKBAR("Allahu Akbar", "اللَّهُ أَكْبَرُ", "Allah is the Greatest"),
  ASTAGHFIRULLAH("Astaghfirullah", "أَسْتَغْفِرُ اللَّهَ", "I seek forgiveness from Allah"),
  TAHLIL("La ilaha illallah", "لَا إِلَٰهَ إِلَّا اللَّهُ", "There is no deity worthy of worship except Allah"),
  SALAWAT("Salawat", "اللَّهُمَّ صَلِّ عَلَىٰ مُحَمَّدٍ", "Peace and blessings upon Prophet Muhammad"),
}

data class TasbeehState(
  val selectedPhrase: DhikrPhrase = DhikrPhrase.SUBHANALLAH,
  val currentCount: Int = 0,
  val targetCount: Int = 33, // 33, 99, 100, or 0 for unlimited
  val dailyTotalCount: Int = 0,
  val lastActiveDateKey: String = "",
  val hapticEnabled: Boolean = true,
)

