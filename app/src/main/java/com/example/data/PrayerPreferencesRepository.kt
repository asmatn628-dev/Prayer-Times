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
import com.example.model.AdhanSound
import com.example.model.AsrJuristicMethod
import com.example.model.CalculationMethod
import com.example.model.DhikrPhrase
import com.example.model.HighLatitudeMethod
import com.example.model.PrayerAlertConfig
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

    val CALC_METHOD = stringPreferencesKey("calc_method")
    val ASR_METHOD = stringPreferencesKey("asr_method")
    val HIGH_LAT_METHOD = stringPreferencesKey("high_lat_method")
    val USE_24H = booleanPreferencesKey("use_24h")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val PERSISTENT_PANEL = booleanPreferencesKey("persistent_panel")

    fun alertEnabled(prayer: PrayerType) = booleanPreferencesKey("alert_enabled_${prayer.name}")
    fun alertSound(prayer: PrayerType) = stringPreferencesKey("alert_sound_${prayer.name}")
    fun alertOffset(prayer: PrayerType) = intPreferencesKey("alert_offset_${prayer.name}")

    // Tasbeeh daily dhikr keys
    val TASBEEH_PHRASE = stringPreferencesKey("tasbeeh_phrase")
    val TASBEEH_COUNT = intPreferencesKey("tasbeeh_count")
    val TASBEEH_TARGET = intPreferencesKey("tasbeeh_target")
    val TASBEEH_DAILY_TOTAL = intPreferencesKey("tasbeeh_daily_total")
    val TASBEEH_DATE_KEY = stringPreferencesKey("tasbeeh_date_key")
    val TASBEEH_HAPTIC = booleanPreferencesKey("tasbeeh_haptic")

    // Cached web Hijri date keys
    val HIJRI_DATE_KEY = stringPreferencesKey("web_hijri_date_key")
    val HIJRI_FORMATTED = stringPreferencesKey("web_hijri_formatted")
    val HIJRI_ARABIC_MONTH = stringPreferencesKey("web_hijri_arabic_month")
    val HIJRI_FROM_WEB = booleanPreferencesKey("web_hijri_from_web")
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
          formattedDate = formatted,
          arabicMonth = prefs[Keys.HIJRI_ARABIC_MONTH] ?: "",
          isFromWeb = prefs[Keys.HIJRI_FROM_WEB] ?: false,
        )
      } else {
        null
      }
    }

  suspend fun getCurrentSettings(): PrayerSettings =
    mapPrefsToSettings(context.prayerDataStore.data.first())

  private fun mapPrefsToSettings(prefs: Preferences): PrayerSettings {
    val defaultLoc = SavedLocation()
    val location =
      SavedLocation(
        latitude = prefs[Keys.LAT] ?: defaultLoc.latitude,
        longitude = prefs[Keys.LON] ?: defaultLoc.longitude,
        cityName = prefs[Keys.CITY] ?: defaultLoc.cityName,
        countryName = prefs[Keys.COUNTRY] ?: defaultLoc.countryName,
        timeZoneId = prefs[Keys.TZ] ?: defaultLoc.timeZoneId,
        isGps = prefs[Keys.IS_GPS] ?: defaultLoc.isGps,
        updatedAtMillis = prefs[Keys.UPDATED_AT] ?: defaultLoc.updatedAtMillis,
      )
    val calcMethod =
      prefs[Keys.CALC_METHOD]?.let { name -> CalculationMethod.entries.firstOrNull { it.name == name } }
        ?: CalculationMethod.MWL
    val asrMethod =
      prefs[Keys.ASR_METHOD]?.let { name -> AsrJuristicMethod.entries.firstOrNull { it.name == name } }
        ?: AsrJuristicMethod.STANDARD
    val highLat =
      prefs[Keys.HIGH_LAT_METHOD]?.let { name -> HighLatitudeMethod.entries.firstOrNull { it.name == name } }
        ?: HighLatitudeMethod.ANGLE_BASED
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

    return PrayerSettings(
      location = location,
      calculationMethod = calcMethod,
      asrMethod = asrMethod,
      highLatitudeMethod = highLat,
      use24HourFormat = prefs[Keys.USE_24H] ?: false,
      themeMode = themeMode,
      persistentPanelEnabled = prefs[Keys.PERSISTENT_PANEL] ?: false,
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
    context.prayerDataStore.edit { prefs ->
      prefs[Keys.LAT] = location.latitude
      prefs[Keys.LON] = location.longitude
      prefs[Keys.CITY] = location.cityName
      prefs[Keys.COUNTRY] = location.countryName
      prefs[Keys.TZ] = location.timeZoneId
      prefs[Keys.IS_GPS] = location.isGps
      prefs[Keys.UPDATED_AT] = location.updatedAtMillis
    }
  }

  suspend fun setCalculationMethod(method: CalculationMethod) {
    context.prayerDataStore.edit { it[Keys.CALC_METHOD] = method.name }
  }

  suspend fun setAsrMethod(method: AsrJuristicMethod) {
    context.prayerDataStore.edit { it[Keys.ASR_METHOD] = method.name }
  }

  suspend fun setHighLatitudeMethod(method: HighLatitudeMethod) {
    context.prayerDataStore.edit { it[Keys.HIGH_LAT_METHOD] = method.name }
  }

  suspend fun setUse24HourFormat(use24h: Boolean) {
    context.prayerDataStore.edit { it[Keys.USE_24H] = use24h }
  }

  suspend fun setThemeMode(mode: ThemeMode) {
    context.prayerDataStore.edit { it[Keys.THEME_MODE] = mode.name }
  }

  suspend fun setPersistentPanelEnabled(enabled: Boolean) {
    context.prayerDataStore.edit { it[Keys.PERSISTENT_PANEL] = enabled }
  }

  suspend fun updatePrayerAlert(prayer: PrayerType, config: PrayerAlertConfig) {
    context.prayerDataStore.edit { prefs ->
      prefs[Keys.alertEnabled(prayer)] = config.enabled
      prefs[Keys.alertSound(prayer)] = config.sound.id
      prefs[Keys.alertOffset(prayer)] = config.offsetMinutes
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
      prefs[Keys.HIJRI_FORMATTED] = result.formattedDate
      prefs[Keys.HIJRI_ARABIC_MONTH] = result.arabicMonth
      prefs[Keys.HIJRI_FROM_WEB] = result.isFromWeb
    }
  }

  private fun currentDateKey(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
}
