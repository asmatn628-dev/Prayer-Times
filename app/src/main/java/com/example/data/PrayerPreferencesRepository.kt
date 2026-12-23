package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.LocationMethodResolver
import com.example.model.AdhanSound
import com.example.model.AsrJuristicMethod
import com.example.model.CalculationMethod
import com.example.model.DhikrPhrase
import com.example.model.HadithLanguage
import com.example.model.HighLatitudeMethod
import com.example.model.JamatConfig
import com.example.model.PrayerAlertConfig
import com.example.model.PrayerEndReminderConfig
import com.example.model.PrayerSettings
import com.example.model.PrayerType
import com.example.model.SavedLocation
import com.example.model.TasbeehState
import com.example.model.ThemeMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.prayerDataStore: DataStore<Preferences> by preferencesDataStore(name = "prayer_settings")

class PrayerPreferencesRepository(private val context: Context) {
  private object Keys {
    val LAT = doublePreferencesKey("loc_lat")
    val LON = doublePreferencesKey("loc_lon")
    val CITY = stringPreferencesKey("loc_city")
    val COUNTRY = stringPreferencesKey("loc_country")
    val TZ = stringPreferencesKey("loc_tz")
    val IS_GPS = booleanPreferencesKey("loc_is_gps")
    val UPDATED_AT = longPreferencesKey("loc_updated_at")

    val AUTO_METHOD = booleanPreferencesKey("auto_select_method")
    val AUTO_HIJRI = booleanPreferencesKey("auto_hijri_by_location")
    val HIJRI_OFFSET = intPreferencesKey("hijri_day_offset")
    val CALC_METHOD = stringPreferencesKey("calc_method")
    val ASR_METHOD = stringPreferencesKey("asr_method")
    val HIGH_LAT_METHOD = stringPreferencesKey("high_lat_method")
    val USE_24H = booleanPreferencesKey("use_24h")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val PERSISTENT_PANEL = booleanPreferencesKey("persistent_panel")
    val SHOW_JAMAT = booleanPreferencesKey("show_jamat_timings")

    fun jamatFixed(prayer: PrayerType) = booleanPreferencesKey("jamat_fixed_${prayer.name}")
    fun jamatOffset(prayer: PrayerType) = intPreferencesKey("jamat_offset_${prayer.name}")
    fun jamatHour(prayer: PrayerType) = intPreferencesKey("jamat_hour_${prayer.name}")
    fun jamatMinute(prayer: PrayerType) = intPreferencesKey("jamat_minute_${prayer.name}")

    val JUMUAH_FIXED = booleanPreferencesKey("jamat_fixed_JUMUAH")
    val JUMUAH_OFFSET = intPreferencesKey("jamat_offset_JUMUAH")
    val JUMUAH_HOUR = intPreferencesKey("jamat_hour_JUMUAH")
    val JUMUAH_MINUTE = intPreferencesKey("jamat_minute_JUMUAH")

    fun alertEnabled(prayer: PrayerType) = booleanPreferencesKey("alert_enabled_${prayer.name}")
    fun alertSound(prayer: PrayerType) = stringPreferencesKey("alert_sound_${prayer.name}")
    fun alertOffset(prayer: PrayerType) = intPreferencesKey("alert_offset_${prayer.name}")

    val FAJR_END_REMINDER_ENABLED = booleanPreferencesKey("fajr_end_reminder_enabled")
    val FAJR_END_REMINDER_MINUTES = intPreferencesKey("fajr_end_reminder_minutes")
    val FAJR_END_REMINDER_SOUND = stringPreferencesKey("fajr_end_reminder_sound")

    fun endReminderEnabled(prayer: PrayerType) = booleanPreferencesKey("end_reminder_enabled_${prayer.name}")
    fun endReminderMinutes(prayer: PrayerType) = intPreferencesKey("end_reminder_minutes_${prayer.name}")
    fun endReminderSound(prayer: PrayerType) = stringPreferencesKey("end_reminder_sound_${prayer.name}")
    val ISHA_HANAFI_END = booleanPreferencesKey("end_reminder_isha_hanafi_end")

    val ISHRAQ_REMINDER_ENABLED = booleanPreferencesKey("ishraq_reminder_enabled")
    val ISHRAQ_REMINDER_SOUND = stringPreferencesKey("ishraq_reminder_sound")

    // Tasbeeh daily dhikr keys
    val TASBEEH_PHRASE = stringPreferencesKey("tasbeeh_phrase")
    val TASBEEH_COUNT = intPreferencesKey("tasbeeh_count")
    val TASBEEH_TARGET = intPreferencesKey("tasbeeh_target")
    val TASBEEH_DAILY_TOTAL = intPreferencesKey("tasbeeh_daily_total")
    val TASBEEH_DATE_KEY = stringPreferencesKey("tasbeeh_date_key")
    val TASBEEH_HAPTIC = booleanPreferencesKey("tasbeeh_haptic")

    // Cached web Hijri date keys
    val HIJRI_DATE_KEY = stringPreferencesKey("web_hijri_date_key")
    val HIJRI_LOCATION_KEY = stringPreferencesKey("web_hijri_location_key")
    val HIJRI_FORMATTED = stringPreferencesKey("web_hijri_formatted")
    val HIJRI_ARABIC_MONTH = stringPreferencesKey("web_hijri_arabic_month")
    val HIJRI_REGION_LABEL = stringPreferencesKey("web_hijri_region_label")
    val HIJRI_FROM_WEB = booleanPreferencesKey("web_hijri_from_web")

    // Cached daily Hadith keys
    val HADITH_DATE_KEY = stringPreferencesKey("web_hadith_date_key")
    val HADITH_TEXT = stringPreferencesKey("web_hadith_text")
    val HADITH_REF = stringPreferencesKey("web_hadith_ref")
    val HADITH_LANG = stringPreferencesKey("web_hadith_lang")
    val HADITH_FROM_WEB = booleanPreferencesKey("web_hadith_from_web")
    val HADITH_SETTING_LANG = stringPreferencesKey("hadith_setting_lang")
    val HADITH_OFFSET_STEP = intPreferencesKey("hadith_offset_step")
    val HADITH_OFFSET_DATE_KEY = stringPreferencesKey("hadith_offset_date_key")
  }

  val settingsFlow: Flow<PrayerSettings> =
    context.prayerDataStore.data.map { prefs -> mapPrefsToSettings(prefs) }

  val tasbeehFlow: Flow<TasbeehState> =
    context.prayerDataStore.data.map { prefs -> mapPrefsToTasbeeh(prefs) }

  val cachedHijriFlow: Flow<HijriDateResult?> =
    context.prayerDataStore.data.map { prefs ->
      val key = prefs[Keys.HIJRI_DATE_KEY]
      val formatted = prefs[Keys.HIJRI_FORMATTED]
      if (key != null && formatted != null) {
        HijriDateResult(
          dateKey = key,
          locationKey = prefs[Keys.HIJRI_LOCATION_KEY] ?: "",
          formattedDate = formatted,
          arabicMonth = prefs[Keys.HIJRI_ARABIC_MONTH] ?: "",
          regionLabel = prefs[Keys.HIJRI_REGION_LABEL] ?: "",
          isFromWeb = prefs[Keys.HIJRI_FROM_WEB] ?: false,
        )
      } else {
        null
      }
    }

  val cachedHadithFlow: Flow<DailyHadith?> =
    context.prayerDataStore.data.map { prefs ->
      val key = prefs[Keys.HADITH_DATE_KEY]
      val text = prefs[Keys.HADITH_TEXT]
      if (key != null && !text.isNullOrBlank()) {
        DailyHadith(
          dateKey = key,
          text = text,
          reference = prefs[Keys.HADITH_REF] ?: "Hadith of the Day",
          language = HadithLanguage.fromCode(prefs[Keys.HADITH_LANG]),
          isFromWeb = prefs[Keys.HADITH_FROM_WEB] ?: false,
        )
      } else {
        null
      }
    }

  val hadithOffsetFlow: Flow<Pair<String, Int>> =
    context.prayerDataStore.data.map { prefs ->
      val dateKey = prefs[Keys.HADITH_OFFSET_DATE_KEY] ?: ""
      val step = prefs[Keys.HADITH_OFFSET_STEP] ?: 0
      dateKey to step
    }

  suspend fun getCurrentSettings(): PrayerSettings =
    mapPrefsToSettings(context.prayerDataStore.data.first())

  private fun mapPrefsToSettings(prefs: Preferences): PrayerSettings {
    val defaultLoc = SavedLocation()
    val rawLocation =
      SavedLocation(
        latitude = prefs[Keys.LAT] ?: defaultLoc.latitude,
        longitude = prefs[Keys.LON] ?: defaultLoc.longitude,
        cityName = prefs[Keys.CITY] ?: defaultLoc.cityName,
        countryName = prefs[Keys.COUNTRY] ?: defaultLoc.countryName,
        timeZoneId = prefs[Keys.TZ] ?: defaultLoc.timeZoneId,
        isGps = prefs[Keys.IS_GPS] ?: defaultLoc.isGps,
        updatedAtMillis = prefs[Keys.UPDATED_AT] ?: defaultLoc.updatedAtMillis,
      )
    val autoMethod = prefs[Keys.AUTO_METHOD] ?: true
    val resolvedProfile = LocationMethodResolver.resolveForLocation(rawLocation)
    val location =
      if (resolvedProfile.inferredTimeZoneId != null && rawLocation.timeZoneId != resolvedProfile.inferredTimeZoneId) {
        rawLocation.copy(timeZoneId = resolvedProfile.inferredTimeZoneId)
      } else {
        rawLocation
      }
    val calcMethod =
      if (autoMethod) {
        resolvedProfile.calculationMethod
      } else {
        prefs[Keys.CALC_METHOD]?.let { name -> CalculationMethod.entries.firstOrNull { it.name == name } }
          ?: resolvedProfile.calculationMethod
      }
    val asrMethod =
      if (autoMethod) {
        resolvedProfile.asrMethod
      } else {
        prefs[Keys.ASR_METHOD]?.let { name -> AsrJuristicMethod.entries.firstOrNull { it.name == name } }
          ?: resolvedProfile.asrMethod
      }
    val highLat =
      if (autoMethod) {
        resolvedProfile.highLatitudeMethod
      } else {
        prefs[Keys.HIGH_LAT_METHOD]?.let { name -> HighLatitudeMethod.entries.firstOrNull { it.name == name } }
          ?: resolvedProfile.highLatitudeMethod
      }
    val themeMode =
      prefs[Keys.THEME_MODE]?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
        ?: ThemeMode.SYSTEM

    val alerts =
      PrayerType.obligatoryPrayers.associateWith { prayer ->
        val def = PrayerSettings.defaultAlertFor(prayer)
        PrayerAlertConfig(
          enabled = prefs[Keys.alertEnabled(prayer)] ?: def.enabled,
          sound = prefs[Keys.alertSound(prayer)]?.let { AdhanSound.fromId(it) } ?: def.sound,
          offsetMinutes = prefs[Keys.alertOffset(prayer)] ?: def.offsetMinutes,
        )
      }

    val jamatConfigs =
      PrayerType.obligatoryPrayers.associateWith { prayer ->
        val def = PrayerSettings.defaultJamatFor(prayer)
        JamatConfig(
          useFixedTime = prefs[Keys.jamatFixed(prayer)] ?: def.useFixedTime,
          offsetMinutes = prefs[Keys.jamatOffset(prayer)] ?: def.offsetMinutes,
          fixedHour = prefs[Keys.jamatHour(prayer)] ?: def.fixedHour,
          fixedMinute = prefs[Keys.jamatMinute(prayer)] ?: def.fixedMinute,
        )
      }

    val defJumuah = PrayerSettings.defaultJumuahJamat()
    val jumuahJamatConfig =
      JamatConfig(
        useFixedTime = prefs[Keys.JUMUAH_FIXED] ?: defJumuah.useFixedTime,
        offsetMinutes = prefs[Keys.JUMUAH_OFFSET] ?: defJumuah.offsetMinutes,
        fixedHour = prefs[Keys.JUMUAH_HOUR] ?: defJumuah.fixedHour,
        fixedMinute = prefs[Keys.JUMUAH_MINUTE] ?: defJumuah.fixedMinute,
      )

    val endReminders =
      PrayerType.obligatoryPrayers.associateWith { prayer ->
        val def = PrayerSettings.defaultEndReminderFor(prayer)
        if (prayer == PrayerType.FAJR) {
          PrayerEndReminderConfig(
            enabled =
              prefs[Keys.endReminderEnabled(prayer)]
                ?: prefs[Keys.FAJR_END_REMINDER_ENABLED]
                ?: def.enabled,
            minutesBefore =
              (prefs[Keys.endReminderMinutes(prayer)]
                ?: prefs[Keys.FAJR_END_REMINDER_MINUTES]
                ?: def.minutesBefore).coerceIn(5, 60),
            sound =
              (prefs[Keys.endReminderSound(prayer)] ?: prefs[Keys.FAJR_END_REMINDER_SOUND])?.let {
                AdhanSound.fromId(it)
              } ?: def.sound,
          )
        } else {
          PrayerEndReminderConfig(
            enabled = prefs[Keys.endReminderEnabled(prayer)] ?: def.enabled,
            minutesBefore = (prefs[Keys.endReminderMinutes(prayer)] ?: def.minutesBefore).coerceIn(5, 60),
            sound = prefs[Keys.endReminderSound(prayer)]?.let { AdhanSound.fromId(it) } ?: def.sound,
            ishaHanafiEnd =
              if (prayer == PrayerType.ISHA) prefs[Keys.ISHA_HANAFI_END] ?: def.ishaHanafiEnd
              else false,
          )
        }
      }
    val fajrEndCfg = endReminders[PrayerType.FAJR] ?: PrayerSettings.defaultEndReminderFor(PrayerType.FAJR)

    return PrayerSettings(
      location = location,
      autoSelectMethodByLocation = autoMethod,
      autoHijriByLocation = prefs[Keys.AUTO_HIJRI] ?: true,
      hijriDayOffset = (prefs[Keys.HIJRI_OFFSET] ?: 0).coerceIn(-2, 2),
      calculationMethod = calcMethod,
      asrMethod = asrMethod,
      highLatitudeMethod = highLat,
      use24HourFormat = prefs[Keys.USE_24H] ?: false,
      themeMode = themeMode,
      persistentPanelEnabled = prefs[Keys.PERSISTENT_PANEL] ?: false,
      showJamatTimings = prefs[Keys.SHOW_JAMAT] ?: true,
      fajrEndReminderEnabled = fajrEndCfg.enabled,
      fajrEndReminderMinutesBefore = fajrEndCfg.minutesBefore,
      fajrEndReminderSound = fajrEndCfg.sound,
      endReminders = endReminders,
      ishraqReminderEnabled = prefs[Keys.ISHRAQ_REMINDER_ENABLED] ?: true,
      ishraqReminderSound =
        prefs[Keys.ISHRAQ_REMINDER_SOUND]?.let { AdhanSound.fromId(it) } ?: AdhanSound.SOFT_CHIME,
      hadithLanguage = HadithLanguage.fromCode(prefs[Keys.HADITH_SETTING_LANG]),
      jamatConfigs = jamatConfigs,
      jumuahJamatConfig = jumuahJamatConfig,
      alerts = alerts,
    )
  }

  private fun mapPrefsToTasbeeh(prefs: Preferences): TasbeehState {
    val todayKey = currentDateKey()
    val savedKey = prefs[Keys.TASBEEH_DATE_KEY] ?: todayKey
    val isSameDay = savedKey == todayKey
    val phrase =
      prefs[Keys.TASBEEH_PHRASE]?.let { name -> DhikrPhrase.entries.firstOrNull { it.name == name } }
        ?: DhikrPhrase.SUBHANALLAH
    return TasbeehState(
      selectedPhrase = phrase,
      currentCount = if (isSameDay) (prefs[Keys.TASBEEH_COUNT] ?: 0) else 0,
      targetCount = prefs[Keys.TASBEEH_TARGET] ?: 33,
      dailyTotalCount = if (isSameDay) (prefs[Keys.TASBEEH_DAILY_TOTAL] ?: 0) else 0,
      lastActiveDateKey = todayKey,
      hapticEnabled = prefs[Keys.TASBEEH_HAPTIC] ?: true,
    )
  }

  suspend fun saveLocation(location: SavedLocation) {
    val profile = LocationMethodResolver.resolveForLocation(location)
    val effectiveTz = profile.inferredTimeZoneId ?: location.timeZoneId
    context.prayerDataStore.edit { prefs ->
      prefs[Keys.LAT] = location.latitude
      prefs[Keys.LON] = location.longitude
      prefs[Keys.CITY] = location.cityName
      prefs[Keys.COUNTRY] = location.countryName
      prefs[Keys.TZ] = effectiveTz
      prefs[Keys.IS_GPS] = location.isGps
      prefs[Keys.UPDATED_AT] = location.updatedAtMillis

      val autoMethod = prefs[Keys.AUTO_METHOD] ?: true
      if (autoMethod) {
        prefs[Keys.CALC_METHOD] = profile.calculationMethod.name
        prefs[Keys.ASR_METHOD] = profile.asrMethod.name
        prefs[Keys.HIGH_LAT_METHOD] = profile.highLatitudeMethod.name
      }
    }
  }

  suspend fun setAutoSelectMethodByLocation(enabled: Boolean) {
    context.prayerDataStore.edit { prefs ->
      prefs[Keys.AUTO_METHOD] = enabled
      if (enabled) {
        val currentLoc = mapPrefsToSettings(prefs).location
        val profile = LocationMethodResolver.resolveForLocation(currentLoc)
        prefs[Keys.CALC_METHOD] = profile.calculationMethod.name
        prefs[Keys.ASR_METHOD] = profile.asrMethod.name
        prefs[Keys.HIGH_LAT_METHOD] = profile.highLatitudeMethod.name
      }
    }
  }

  suspend fun setCalculationMethod(method: CalculationMethod) {
    context.prayerDataStore.edit {
      it[Keys.AUTO_METHOD] = false
      it[Keys.CALC_METHOD] = method.name
    }
  }

  suspend fun setAsrMethod(method: AsrJuristicMethod) {
    context.prayerDataStore.edit {
      it[Keys.AUTO_METHOD] = false
      it[Keys.ASR_METHOD] = method.name
    }
  }

  suspend fun setHighLatitudeMethod(method: HighLatitudeMethod) {
    context.prayerDataStore.edit {
      it[Keys.AUTO_METHOD] = false
      it[Keys.HIGH_LAT_METHOD] = method.name
    }
  }

  suspend fun setUse24HourFormat(use24h: Boolean) {
    context.prayerDataStore.edit { it[Keys.USE_24H] = use24h }
  }

  suspend fun setAutoHijriByLocation(enabled: Boolean) {
    context.prayerDataStore.edit { it[Keys.AUTO_HIJRI] = enabled }
  }

  suspend fun setHijriDayOffset(offset: Int) {
    context.prayerDataStore.edit {
      it[Keys.AUTO_HIJRI] = false
      it[Keys.HIJRI_OFFSET] = offset.coerceIn(-2, 2)
    }
  }

  suspend fun setThemeMode(mode: ThemeMode) {
    context.prayerDataStore.edit { it[Keys.THEME_MODE] = mode.name }
  }

  suspend fun setPersistentPanelEnabled(enabled: Boolean) {
    context.prayerDataStore.edit { it[Keys.PERSISTENT_PANEL] = enabled }
  }

  suspend fun setShowJamatTimings(enabled: Boolean) {
    context.prayerDataStore.edit { it[Keys.SHOW_JAMAT] = enabled }
  }

  suspend fun setHadithLanguage(language: HadithLanguage) {
    context.prayerDataStore.edit { it[Keys.HADITH_SETTING_LANG] = language.code }
  }

  suspend fun updateJamatConfig(prayer: PrayerType, config: JamatConfig) {
    context.prayerDataStore.edit { prefs ->
      prefs[Keys.jamatFixed(prayer)] = config.useFixedTime
      prefs[Keys.jamatOffset(prayer)] = config.offsetMinutes
      prefs[Keys.jamatHour(prayer)] = config.fixedHour
      prefs[Keys.jamatMinute(prayer)] = config.fixedMinute
    }
  }

  suspend fun updateJumuahJamatConfig(config: JamatConfig) {
    context.prayerDataStore.edit { prefs ->
      prefs[Keys.JUMUAH_FIXED] = config.useFixedTime
      prefs[Keys.JUMUAH_OFFSET] = config.offsetMinutes
      prefs[Keys.JUMUAH_HOUR] = config.fixedHour
      prefs[Keys.JUMUAH_MINUTE] = config.fixedMinute
    }
  }

  suspend fun resetAllJamatDefaults() {
    context.prayerDataStore.edit { prefs ->
      for (prayer in PrayerType.obligatoryPrayers) {
        val def = PrayerSettings.defaultJamatFor(prayer)
        prefs[Keys.jamatFixed(prayer)] = def.useFixedTime
        prefs[Keys.jamatOffset(prayer)] = def.offsetMinutes
        prefs[Keys.jamatHour(prayer)] = def.fixedHour
        prefs[Keys.jamatMinute(prayer)] = def.fixedMinute
      }
      val defJumuah = PrayerSettings.defaultJumuahJamat()
      prefs[Keys.JUMUAH_FIXED] = defJumuah.useFixedTime
      prefs[Keys.JUMUAH_OFFSET] = defJumuah.offsetMinutes
      prefs[Keys.JUMUAH_HOUR] = defJumuah.fixedHour
      prefs[Keys.JUMUAH_MINUTE] = defJumuah.fixedMinute
    }
  }

  suspend fun updatePrayerAlert(prayer: PrayerType, config: PrayerAlertConfig) {
    context.prayerDataStore.edit { prefs ->
      prefs[Keys.alertEnabled(prayer)] = config.enabled
      prefs[Keys.alertSound(prayer)] = config.sound.id
      prefs[Keys.alertOffset(prayer)] = config.offsetMinutes
    }
  }

  suspend fun updateFajrEndReminder(enabled: Boolean, minutesBefore: Int, sound: AdhanSound) {
    updatePrayerEndReminder(
      PrayerType.FAJR,
      PrayerEndReminderConfig(
        enabled = enabled,
        minutesBefore = minutesBefore.coerceIn(5, 60),
        sound = sound,
      ),
    )
  }

  suspend fun updatePrayerEndReminder(prayer: PrayerType, config: PrayerEndReminderConfig) {
    val clampedMinutes = config.minutesBefore.coerceIn(5, 60)
    context.prayerDataStore.edit { prefs ->
      prefs[Keys.endReminderEnabled(prayer)] = config.enabled
      prefs[Keys.endReminderMinutes(prayer)] = clampedMinutes
      prefs[Keys.endReminderSound(prayer)] = config.sound.id
      if (prayer == PrayerType.FAJR) {
        prefs[Keys.FAJR_END_REMINDER_ENABLED] = config.enabled
        prefs[Keys.FAJR_END_REMINDER_MINUTES] = clampedMinutes
        prefs[Keys.FAJR_END_REMINDER_SOUND] = config.sound.id
      }
      if (prayer == PrayerType.ISHA) {
        prefs[Keys.ISHA_HANAFI_END] = config.ishaHanafiEnd
      }
    }
  }

  suspend fun resetAllEndRemindersToDefaults() {
    context.prayerDataStore.edit { prefs ->
      for (prayer in PrayerType.obligatoryPrayers) {
        val def = PrayerSettings.defaultEndReminderFor(prayer)
        prefs[Keys.endReminderEnabled(prayer)] = def.enabled
        prefs[Keys.endReminderMinutes(prayer)] = def.minutesBefore
        prefs[Keys.endReminderSound(prayer)] = def.sound.id
        if (prayer == PrayerType.FAJR) {
          prefs[Keys.FAJR_END_REMINDER_ENABLED] = def.enabled
          prefs[Keys.FAJR_END_REMINDER_MINUTES] = def.minutesBefore
          prefs[Keys.FAJR_END_REMINDER_SOUND] = def.sound.id
        }
        if (prayer == PrayerType.ISHA) {
          prefs[Keys.ISHA_HANAFI_END] = def.ishaHanafiEnd
        }
      }
    }
  }

  suspend fun updateIshraqReminder(enabled: Boolean, sound: AdhanSound) {
    context.prayerDataStore.edit { prefs ->
      prefs[Keys.ISHRAQ_REMINDER_ENABLED] = enabled
      prefs[Keys.ISHRAQ_REMINDER_SOUND] = sound.id
    }
  }

  suspend fun incrementTasbeeh() {
    val todayKey = currentDateKey()
    context.prayerDataStore.edit { prefs ->
      val savedKey = prefs[Keys.TASBEEH_DATE_KEY] ?: todayKey
      val isSameDay = savedKey == todayKey
      val target = prefs[Keys.TASBEEH_TARGET] ?: 33
      val prevCount = if (isSameDay) (prefs[Keys.TASBEEH_COUNT] ?: 0) else 0
      val prevDaily = if (isSameDay) (prefs[Keys.TASBEEH_DAILY_TOTAL] ?: 0) else 0

      val nextCount =
        if (target > 0 && prevCount >= target) {
          1
        } else {
          prevCount + 1
        }
      prefs[Keys.TASBEEH_DATE_KEY] = todayKey
      prefs[Keys.TASBEEH_COUNT] = nextCount
      prefs[Keys.TASBEEH_DAILY_TOTAL] = prevDaily + 1
    }
  }

  suspend fun resetTasbeehCycle() {
    val todayKey = currentDateKey()
    context.prayerDataStore.edit { prefs ->
      prefs[Keys.TASBEEH_DATE_KEY] = todayKey
      prefs[Keys.TASBEEH_COUNT] = 0
    }
  }

  suspend fun selectTasbeehPhrase(phrase: DhikrPhrase) {
    val todayKey = currentDateKey()
    context.prayerDataStore.edit { prefs ->
      prefs[Keys.TASBEEH_DATE_KEY] = todayKey
      prefs[Keys.TASBEEH_PHRASE] = phrase.name
      prefs[Keys.TASBEEH_COUNT] = 0
    }
  }

  suspend fun setTasbeehTarget(target: Int) {
    context.prayerDataStore.edit { prefs ->
      prefs[Keys.TASBEEH_TARGET] = target
      val current = prefs[Keys.TASBEEH_COUNT] ?: 0
      if (target > 0 && current > target) {
        prefs[Keys.TASBEEH_COUNT] = current % target
      }
    }
  }

  suspend fun setTasbeehHapticEnabled(enabled: Boolean) {
    context.prayerDataStore.edit { it[Keys.TASBEEH_HAPTIC] = enabled }
  }

  suspend fun saveCachedHijriDate(result: HijriDateResult) {
    context.prayerDataStore.edit { prefs ->
      prefs[Keys.HIJRI_DATE_KEY] = result.dateKey
      prefs[Keys.HIJRI_LOCATION_KEY] = result.locationKey
      prefs[Keys.HIJRI_FORMATTED] = result.formattedDate
      prefs[Keys.HIJRI_ARABIC_MONTH] = result.arabicMonth
      prefs[Keys.HIJRI_REGION_LABEL] = result.regionLabel
      prefs[Keys.HIJRI_FROM_WEB] = result.isFromWeb
    }
  }

  suspend fun saveCachedHadith(hadith: DailyHadith) {
    context.prayerDataStore.edit { prefs ->
      prefs[Keys.HADITH_DATE_KEY] = hadith.dateKey
      prefs[Keys.HADITH_TEXT] = hadith.text
      prefs[Keys.HADITH_REF] = hadith.reference
      prefs[Keys.HADITH_LANG] = hadith.language.code
      prefs[Keys.HADITH_FROM_WEB] = hadith.isFromWeb
    }
  }

  suspend fun saveHadithOffsetStep(dateKey: String, step: Int) {
    context.prayerDataStore.edit { prefs ->
      prefs[Keys.HADITH_OFFSET_DATE_KEY] = dateKey
      prefs[Keys.HADITH_OFFSET_STEP] = step
    }
  }

  private fun currentDateKey(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
}
