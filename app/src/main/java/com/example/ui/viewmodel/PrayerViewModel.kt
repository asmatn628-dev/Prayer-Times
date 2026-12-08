package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DailyHadith
import com.example.data.DailyHadithHelper
import com.example.data.HijriDateHelper
import com.example.data.HijriDateResult
import com.example.data.LocationHelper
import com.example.data.OfflineCitiesDirectory
import com.example.data.PrayerPreferencesRepository
import com.example.domain.HijriCalendarAuthority
import com.example.domain.JamatInfo
import com.example.domain.LocationMethodResolver
import com.example.domain.NextPrayerInfo
import com.example.domain.PrayerTimeCalculator
import com.example.model.AdhanSound
import com.example.model.AsrJuristicMethod
import com.example.model.CalculationMethod
import com.example.model.DailyPrayerSchedule
import com.example.model.DhikrPhrase
import com.example.model.HadithLanguage
import com.example.model.HighLatitudeMethod
import com.example.model.JamatConfig
import com.example.model.OfflineCity
import com.example.model.PrayerAlertConfig
import com.example.model.PrayerSettings
import com.example.model.PrayerType
import com.example.model.SavedLocation
import com.example.model.TasbeehState
import com.example.model.ThemeMode
import com.example.sensor.CompassReading
import com.example.sensor.QiblaCompassSensor
import com.example.service.AdhanAudioPlayer
import com.example.service.PrayerAlarmScheduler
import com.example.service.PrayerNotificationManager
import com.example.widget.PrayerWidgetProvider
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CalendarMonthState(
  val year: Int,
  val month: Int, // 1..12
  val selectedDay: Int,
)

data class PrayerUiState(
  val settings: PrayerSettings = PrayerSettings(),
  val nowEpochMillis: Long = System.currentTimeMillis(),
  val todaySchedule: DailyPrayerSchedule? = null,
  val tomorrowSchedule: DailyPrayerSchedule? = null,
  val currentPrayer: PrayerType? = null,
  val nextPrayer: NextPrayerInfo? = null,
  val countdownText: String = "00:00:00",
  val activeOrNextJamat: JamatInfo? = null,
  val jamatCountdownText: String = "00:00:00",
  val prayerWindowProgress: Float = 0f,
  val gregorianDateText: String = "",
  val cityLocalTimeText: String = "",
  val todayHijriDisplay: String = "",
  val todayHijriArabicMonth: String = "",
  val todayHijriRegionLabel: String = "",
  val todayBikramiDisplay: String = "",
  val todayBikramiUrduMonth: String = "",
  val isFriday: Boolean = false,
  val dailyHadith: DailyHadith = DailyHadithHelper.fallbackHadithForDate("2026-11-24"),
  val isRefreshingHadith: Boolean = false,
  val isHijriFromWeb: Boolean = false,
  val qiblaBearingDeg: Double = 0.0,
  val distanceToMakkahKm: Double = 0.0,
  val compassReading: CompassReading = CompassReading(),
  val calendarMonth: CalendarMonthState = currentCalendarMonth(),
  val monthlySchedules: List<DailyPrayerSchedule> = emptyList(),
  val tasbeehState: TasbeehState = TasbeehState(),
  val isFetchingGps: Boolean = false,
  val locationMessage: String? = null,
  val previewingSound: AdhanSound? = null,
  val exactAlarmsAllowed: Boolean = true,
) {
  companion object {
    fun currentCalendarMonth(): CalendarMonthState {
      val cal = Calendar.getInstance()
      return CalendarMonthState(
        year = cal.get(Calendar.YEAR),
        month = cal.get(Calendar.MONTH) + 1,
        selectedDay = cal.get(Calendar.DAY_OF_MONTH),
      )
    }
  }
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class PrayerViewModel(application: Application) : AndroidViewModel(application) {
  private val appContext = application.applicationContext
  private val repository = PrayerPreferencesRepository(appContext)
  private val locationHelper = LocationHelper(appContext)
  private val hijriDateHelper = HijriDateHelper()
  private val dailyHadithHelper = DailyHadithHelper()
  private val compassSensor = QiblaCompassSensor(appContext)
  private val audioPlayer = AdhanAudioPlayer(appContext)

  private val calendarSelection = MutableStateFlow(PrayerUiState.currentCalendarMonth())
  private val gpsLoading = MutableStateFlow(false)
  private val locationFeedback = MutableStateFlow<String?>(null)
  private val previewingSound = MutableStateFlow<AdhanSound?>(null)
  private val liveHijriResult = MutableStateFlow<HijriDateResult?>(null)
  private val liveHadithResult = MutableStateFlow<DailyHadith?>(null)
  private val hadithLoading = MutableStateFlow(false)
  private val exactAlarmsAllowed = MutableStateFlow(PrayerAlarmScheduler.canScheduleExactAlarms(appContext))
  private var hadithAlternateStep = 0

  private val tickerFlow = flow {
    while (true) {
      emit(System.currentTimeMillis())
      delay(1_000L)
    }
  }

  private val compassFlow =
    repository.settingsFlow
      .combine(MutableStateFlow(Unit)) { settings, _ ->
        settings.location.latitude to settings.location.longitude
      }
      .distinctUntilChanged()
      .flatMapLatest { (lat, lon) -> compassSensor.observeCompass(lat, lon) }

  private val statusFlow =
    combine(
        gpsLoading,
        locationFeedback,
        previewingSound,
        liveHijriResult,
        liveHadithResult,
        hadithLoading,
        exactAlarmsAllowed,
      ) { values ->
      StatusBundle(
        isFetchingGps = values[0] as Boolean,
        locationMessage = values[1] as String?,
        previewingSound = values[2] as AdhanSound?,
        liveHijri = values[3] as HijriDateResult?,
        liveHadith = values[4] as DailyHadith?,
        isRefreshingHadith = values[5] as Boolean,
        exactAlarmsAllowed = values[6] as Boolean,
      )
    }

  private data class StatusBundle(
    val isFetchingGps: Boolean,
    val locationMessage: String?,
    val previewingSound: AdhanSound?,
    val liveHijri: HijriDateResult?,
    val liveHadith: DailyHadith?,
    val isRefreshingHadith: Boolean,
    val exactAlarmsAllowed: Boolean,
  )

  private val persistenceBundleFlow =
    combine(
        repository.settingsFlow,
        repository.tasbeehFlow,
        repository.cachedHijriFlow,
        repository.cachedHadithFlow,
        repository.hadithOffsetFlow,
      ) { settings, tasbeeh, cachedHijri, cachedHadith, hadithOffset ->
        PersistenceBundle(settings, tasbeeh, cachedHijri, cachedHadith, hadithOffset)
      }

  private data class PersistenceBundle(
    val settings: PrayerSettings,
    val tasbeeh: TasbeehState,
    val cachedHijri: HijriDateResult?,
    val cachedHadith: DailyHadith?,
    val hadithOffset: Pair<String, Int>,
  )

  val uiState: StateFlow<PrayerUiState> =
    combine(
        persistenceBundleFlow,
        tickerFlow,
        compassFlow,
        calendarSelection,
        statusFlow,
      ) { bundle, nowMillis, compass, calMonth, status ->
        val settings = bundle.settings
        val tasbeeh = bundle.tasbeeh
        val cachedHijri = bundle.cachedHijri
        val (savedHadithDate, savedHadithStep) = bundle.hadithOffset
        val tz = TimeZone.getTimeZone(settings.location.timeZoneId)
        val todayCal = Calendar.getInstance(tz).apply { timeInMillis = nowMillis }
        val year = todayCal.get(Calendar.YEAR)
        val month = todayCal.get(Calendar.MONTH) + 1
        val day = todayCal.get(Calendar.DAY_OF_MONTH)
        val todayDateKey = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
        val hijriAuthority = settings.effectiveHijriAuthority()
        val hijriAdjustment = settings.effectiveHijriAdjustment()
        val hijriLocKey =
          HijriDateHelper.buildLocationKey(settings.location, hijriAuthority, hijriAdjustment)

        val today =
          PrayerTimeCalculator.calculateDay(
            year = year,
            month = month,
            day = day,
            latitude = settings.location.latitude,
            longitude = settings.location.longitude,
            timeZoneId = settings.location.timeZoneId,
            method = settings.calculationMethod,
            asrMethod = settings.asrMethod,
            highLatitudeMethod = settings.highLatitudeMethod,
            hijriDayAdjustment = hijriAdjustment,
          )

        val tomorrowCal = (todayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }
        val tomorrow =
          PrayerTimeCalculator.calculateDay(
            year = tomorrowCal.get(Calendar.YEAR),
            month = tomorrowCal.get(Calendar.MONTH) + 1,
            day = tomorrowCal.get(Calendar.DAY_OF_MONTH),
            latitude = settings.location.latitude,
            longitude = settings.location.longitude,
            timeZoneId = settings.location.timeZoneId,
            method = settings.calculationMethod,
            asrMethod = settings.asrMethod,
            highLatitudeMethod = settings.highLatitudeMethod,
            hijriDayAdjustment = hijriAdjustment,
          )

        val currentPrayer =
          PrayerTimeCalculator.findCurrentPrayer(
            nowMillis = nowMillis,
            todaySchedule = today,
            timeZoneId = settings.location.timeZoneId,
          )

        val next =
          PrayerTimeCalculator.findNextPrayer(
            nowMillis = nowMillis,
            todaySchedule = today,
            tomorrowSchedule = tomorrow,
            timeZoneId = settings.location.timeZoneId,
            use24HourFormat = settings.use24HourFormat,
          )

        val countdown = PrayerTimeCalculator.formatCountdown(next.targetEpochMillis - nowMillis)
        val jamatInfo =
          PrayerTimeCalculator.findActiveOrNextJamat(
            nowMillis = nowMillis,
            todaySchedule = today,
            tomorrowSchedule = tomorrow,
            settings = settings,
          )
        val jamatCountdown =
          PrayerTimeCalculator.formatCountdown(jamatInfo.jamatEpochMillis - nowMillis)
        val windowProgress =
          PrayerTimeCalculator.calculatePrayerWindowProgress(
            nowMillis = nowMillis,
            todaySchedule = today,
            tomorrowSchedule = tomorrow,
            timeZoneId = settings.location.timeZoneId,
          )
        val dateFmt = SimpleDateFormat("EEEE, MMM d, yyyy", Locale.getDefault()).apply { timeZone = tz }
        val localTimeFmt =
          SimpleDateFormat(if (settings.use24HourFormat) "HH:mm" else "h:mm a", Locale.US).apply {
            timeZone = tz
          }

        val activeHijri =
          when {
            status.liveHijri?.dateKey == todayDateKey && status.liveHijri.locationKey == hijriLocKey ->
              status.liveHijri
            cachedHijri?.dateKey == todayDateKey && cachedHijri.locationKey == hijriLocKey ->
              cachedHijri
            else -> null
          }

        val offlineHijriArabicMonth =
          PrayerTimeCalculator.formatHijriArabicMonth(year, month, day, hijriAdjustment)
        val bikrami = PrayerTimeCalculator.calculateBikramiDate(year, month, day)

        val effectiveHadithStep =
          if (savedHadithDate == todayDateKey) maxOf(savedHadithStep, hadithAlternateStep)
          else hadithAlternateStep
        val expectedHadithIdx =
          DailyHadithHelper.indexForDateAndOffset(todayDateKey, effectiveHadithStep)

        val activeHadith =
          when {
            status.liveHadith?.dateKey == todayDateKey &&
              status.liveHadith.language == settings.hadithLanguage &&
              status.liveHadith.hadithIndex == expectedHadithIdx -> status.liveHadith
            else ->
              DailyHadithHelper.getSynchronizedHadith(
                dateKey = todayDateKey,
                language = settings.hadithLanguage,
                offset = effectiveHadithStep,
              )
          }

        val monthSchedules =
          PrayerTimeCalculator.calculateMonth(
            year = calMonth.year,
            month = calMonth.month,
            latitude = settings.location.latitude,
            longitude = settings.location.longitude,
            timeZoneId = settings.location.timeZoneId,
            method = settings.calculationMethod,
            asrMethod = settings.asrMethod,
            highLatitudeMethod = settings.highLatitudeMethod,
            hijriDayAdjustment = hijriAdjustment,
          )

        val qiblaBearing =
          PrayerTimeCalculator.calculateQiblaBearing(
            settings.location.latitude,
            settings.location.longitude,
          )
        val distanceKm =
          PrayerTimeCalculator.calculateDistanceToMakkahKm(
            settings.location.latitude,
            settings.location.longitude,
          )

        val defaultRegionLabel =
          if (hijriAdjustment != 0) {
            val sign = if (hijriAdjustment > 0) "+" else ""
            "${hijriAuthority.displayName} (${sign}${hijriAdjustment}d)"
          } else {
            hijriAuthority.displayName
          }

        val todayIsFriday = todayCal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY

        PrayerUiState(
          settings = settings,
          nowEpochMillis = nowMillis,
          todaySchedule = today,
          tomorrowSchedule = tomorrow,
          currentPrayer = currentPrayer,
          nextPrayer = next,
          countdownText = countdown,
          activeOrNextJamat = jamatInfo,
          jamatCountdownText = jamatCountdown,
          prayerWindowProgress = windowProgress,
          gregorianDateText = dateFmt.format(todayCal.time),
          cityLocalTimeText = localTimeFmt.format(todayCal.time),
          todayHijriDisplay = activeHijri?.formattedDate ?: today.hijriDateText,
          todayHijriArabicMonth = activeHijri?.arabicMonth?.ifBlank { offlineHijriArabicMonth } ?: offlineHijriArabicMonth,
          todayHijriRegionLabel = activeHijri?.regionLabel?.ifBlank { defaultRegionLabel } ?: defaultRegionLabel,
          todayBikramiDisplay = bikrami.formatted,
          todayBikramiUrduMonth = bikrami.monthUrdu,
          isFriday = todayIsFriday,
          dailyHadith = activeHadith,
          isRefreshingHadith = status.isRefreshingHadith,
          isHijriFromWeb = activeHijri?.isFromWeb ?: false,
          qiblaBearingDeg = qiblaBearing,
          distanceToMakkahKm = distanceKm,
          compassReading = compass,
          calendarMonth = calMonth,
          monthlySchedules = monthSchedules,
          tasbeehState = tasbeeh,
          isFetchingGps = status.isFetchingGps,
          locationMessage = status.locationMessage,
          previewingSound = status.previewingSound,
          exactAlarmsAllowed = status.exactAlarmsAllowed,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = PrayerUiState(),
      )

  init {
    viewModelScope.launch {
      repository.settingsFlow.collect { settings ->
        PrayerAlarmScheduler.scheduleUpcomingAlarms(appContext, settings)
        PrayerNotificationManager.syncPersistentPanel(appContext, settings, allowStartService = true)
        PrayerWidgetProvider.updateAllWidgets(appContext, settings)
      }
    }
    viewModelScope.launch {
      uiState
        .combine(MutableStateFlow(Unit)) { state, _ -> state }
        .distinctUntilChanged { old, new ->
          (old.todaySchedule == null && new.todaySchedule == null) ||
            (old.todaySchedule != null &&
              new.todaySchedule != null &&
              old.settings == new.settings &&
              old.currentPrayer == new.currentPrayer &&
              old.nextPrayer?.prayerType == new.nextPrayer?.prayerType &&
              old.activeOrNextJamat?.prayerType == new.activeOrNextJamat?.prayerType &&
              old.activeOrNextJamat?.isInActiveJamatWindow == new.activeOrNextJamat?.isInActiveJamatWindow &&
              (old.nowEpochMillis / 60_000L) == (new.nowEpochMillis / 60_000L))
        }
        .collect { state ->
          if (state.todaySchedule != null) {
            PrayerNotificationManager.updatePersistentPanel(appContext, state.settings)
            PrayerWidgetProvider.updateAllWidgets(appContext, state.settings)
          }
        }
    }
    viewModelScope.launch {
      repository.hadithOffsetFlow.collect { (savedDate, savedStep) ->
        val settings = uiState.value.settings
        val tz = TimeZone.getTimeZone(settings.location.timeZoneId)
        val cal = Calendar.getInstance(tz)
        val todayDateKey =
          String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
          )
        if (savedDate == todayDateKey && savedStep > hadithAlternateStep) {
          hadithAlternateStep = savedStep
        }
      }
    }
    viewModelScope.launch {
      combine(repository.settingsFlow, tickerFlow) { settings, nowMillis ->
          val tz = TimeZone.getTimeZone(settings.location.timeZoneId)
          val cal = Calendar.getInstance(tz).apply { timeInMillis = nowMillis }
          val dateKey =
            String.format(
              Locale.US,
              "%04d-%02d-%02d",
              cal.get(Calendar.YEAR),
              cal.get(Calendar.MONTH) + 1,
              cal.get(Calendar.DAY_OF_MONTH),
            )
          settings to dateKey
        }
        .distinctUntilChanged { (oldSettings, oldDate), (newSettings, newDate) ->
          oldDate == newDate &&
            oldSettings.location.latitude == newSettings.location.latitude &&
            oldSettings.location.longitude == newSettings.location.longitude &&
            oldSettings.location.timeZoneId == newSettings.location.timeZoneId &&
            oldSettings.location.countryName == newSettings.location.countryName &&
            oldSettings.autoHijriByLocation == newSettings.autoHijriByLocation &&
            oldSettings.hijriDayOffset == newSettings.hijriDayOffset &&
            oldSettings.hadithLanguage == newSettings.hadithLanguage
        }
        .collect { (settings, dateKey) ->
          refreshTodayHijriFromWeb(settings)
          refreshDailyHadithFromWeb(
            dateKey = dateKey,
            language = settings.hadithLanguage,
            forceAlternate = false,
          )
        }
    }
  }

  fun refreshTodayHijriFromWeb(settings: PrayerSettings = uiState.value.settings) {
    viewModelScope.launch {
      val tz = TimeZone.getTimeZone(settings.location.timeZoneId)
      val cal = Calendar.getInstance(tz)
      val result =
        hijriDateHelper.fetchHijriDateForLocation(
          year = cal.get(Calendar.YEAR),
          month = cal.get(Calendar.MONTH) + 1,
          day = cal.get(Calendar.DAY_OF_MONTH),
          location = settings.location,
          authority = settings.effectiveHijriAuthority(),
          adjustmentDays = settings.effectiveHijriAdjustment(),
        )
      liveHijriResult.value = result
      if (result.isFromWeb) {
        repository.saveCachedHijriDate(result)
      }
    }
  }

  fun setHadithLanguage(language: HadithLanguage) {
    viewModelScope.launch {
      repository.setHadithLanguage(language)
      refreshDailyHadithFromWeb(language = language, forceAlternate = false)
    }
  }

  fun refreshDailyHadithFromWeb(
    dateKey: String? = null,
    language: HadithLanguage? = null,
    forceAlternate: Boolean = false,
  ) {
    viewModelScope.launch {
      hadithLoading.value = true
      try {
        val settings = uiState.value.settings
        val effectiveLanguage = language ?: settings.hadithLanguage
        val tz = TimeZone.getTimeZone(settings.location.timeZoneId)
        val cal = Calendar.getInstance(tz)
        val effectiveDateKey =
          dateKey
            ?: String.format(
              Locale.US,
              "%04d-%02d-%02d",
              cal.get(Calendar.YEAR),
              cal.get(Calendar.MONTH) + 1,
              cal.get(Calendar.DAY_OF_MONTH),
            )
        if (forceAlternate) {
          hadithAlternateStep =
            (hadithAlternateStep + 1) % DailyHadithHelper.AUTHENTIC_HADITH_CATALOG.size
          repository.saveHadithOffsetStep(effectiveDateKey, hadithAlternateStep)
        }
        val fetched =
          dailyHadithHelper.fetchDailyHadith(
            dateKey = effectiveDateKey,
            language = effectiveLanguage,
            forceAlternateOffset = hadithAlternateStep,
          )
        liveHadithResult.value = fetched
        repository.saveCachedHadith(fetched)
      } finally {
        hadithLoading.value = false
      }
    }
  }

  fun hasLocationPermission(): Boolean = locationHelper.hasLocationPermission()

  fun hasNotificationPermission(): Boolean =
    PrayerNotificationManager.hasNotificationPermission(appContext)

  fun refreshExactAlarmStatusAndSync() {
    exactAlarmsAllowed.value = PrayerAlarmScheduler.canScheduleExactAlarms(appContext)
    viewModelScope.launch {
      val settings = repository.getCurrentSettings()
      PrayerAlarmScheduler.scheduleUpcomingAlarms(appContext, settings)
      PrayerNotificationManager.syncPersistentPanel(appContext, settings, allowStartService = true)
      PrayerWidgetProvider.updateAllWidgets(appContext, settings)
    }
  }

  fun refreshGpsLocation() {
    if (gpsLoading.value) return
    viewModelScope.launch {
      gpsLoading.value = true
      locationFeedback.value = null
      try {
        val loc = locationHelper.fetchCurrentGpsLocation()
        if (loc != null) {
          repository.saveLocation(loc)
          locationFeedback.value = "Updated via GPS: ${loc.displayLabel}"
        } else {
          locationFeedback.value = "GPS signal unavailable. Using saved offline location."
        }
      } finally {
        gpsLoading.value = false
      }
    }
  }

  fun selectOfflineCity(city: OfflineCity) {
    viewModelScope.launch {
      val saved =
        SavedLocation(
          latitude = city.latitude,
          longitude = city.longitude,
          cityName = city.name,
          countryName = city.country,
          timeZoneId = city.timeZoneId,
          isGps = false,
          updatedAtMillis = System.currentTimeMillis(),
        )
      repository.saveLocation(saved)
      locationFeedback.value = "Saved offline location: ${saved.displayLabel}"
    }
  }

  fun saveManualCoordinates(latitude: Double, longitude: Double, label: String) {
    viewModelScope.launch {
      val nearest = OfflineCitiesDirectory.findNearestCity(latitude, longitude)
      val baseLoc =
        SavedLocation(
          latitude = latitude.coerceIn(-89.9, 89.9),
          longitude = longitude.coerceIn(-180.0, 180.0),
          cityName = label.trim(),
          countryName = nearest?.country ?: "",
          timeZoneId =
            nearest?.timeZoneId
              ?: OfflineCitiesDirectory.inferTimeZoneId(latitude, longitude, TimeZone.getDefault().id),
          isGps = false,
          updatedAtMillis = System.currentTimeMillis(),
        )
      val profile = LocationMethodResolver.resolveForLocation(baseLoc)
      val resolvedTz = profile.inferredTimeZoneId ?: baseLoc.timeZoneId
      val cityLabel =
        label.trim().ifBlank {
          nearest?.name ?: String.format(Locale.US, "%.2f°, %.2f°", latitude, longitude)
        }
      val saved =
        baseLoc.copy(
          cityName = cityLabel,
          countryName =
            nearest?.country
              ?: if (resolvedTz == "Asia/Karachi") "Pakistan" else "Manual Coordinates",
          timeZoneId = resolvedTz,
        )
      repository.saveLocation(saved)
      locationFeedback.value = "Saved offline coordinates: ${saved.cityName}"
    }
  }

  fun clearLocationMessage() {
    locationFeedback.value = null
  }

  fun setAutoSelectMethodByLocation(enabled: Boolean) {
    viewModelScope.launch { repository.setAutoSelectMethodByLocation(enabled) }
  }

  fun setCalculationMethod(method: CalculationMethod) {
    viewModelScope.launch { repository.setCalculationMethod(method) }
  }

  fun setAsrMethod(method: AsrJuristicMethod) {
    viewModelScope.launch { repository.setAsrMethod(method) }
  }

  fun setHighLatitudeMethod(method: HighLatitudeMethod) {
    viewModelScope.launch { repository.setHighLatitudeMethod(method) }
  }

  fun setUse24HourFormat(use24h: Boolean) {
    viewModelScope.launch { repository.setUse24HourFormat(use24h) }
  }

  fun setAutoHijriByLocation(enabled: Boolean) {
    viewModelScope.launch { repository.setAutoHijriByLocation(enabled) }
  }

  fun setHijriDayOffset(offset: Int) {
    viewModelScope.launch { repository.setHijriDayOffset(offset) }
  }

  fun setThemeMode(mode: ThemeMode) {
    viewModelScope.launch { repository.setThemeMode(mode) }
  }

  fun setPersistentPanelEnabled(enabled: Boolean) {
    viewModelScope.launch { repository.setPersistentPanelEnabled(enabled) }
  }

  fun setShowJamatTimings(enabled: Boolean) {
    viewModelScope.launch { repository.setShowJamatTimings(enabled) }
  }

  fun updateJamatConfig(prayer: PrayerType, config: JamatConfig) {
    viewModelScope.launch { repository.updateJamatConfig(prayer, config) }
  }

  fun updateJumuahJamatConfig(config: JamatConfig) {
    viewModelScope.launch { repository.updateJumuahJamatConfig(config) }
  }

  fun resetAllJamatDefaults() {
    viewModelScope.launch { repository.resetAllJamatDefaults() }
  }

  fun togglePrayerAlertEnabled(prayer: PrayerType) {
    viewModelScope.launch {
      val current = uiState.value.settings.alertFor(prayer)
      repository.updatePrayerAlert(prayer, current.copy(enabled = !current.enabled))
    }
  }

  fun updatePrayerAlert(prayer: PrayerType, config: PrayerAlertConfig) {
    viewModelScope.launch { repository.updatePrayerAlert(prayer, config) }
  }

  // Tasbeeh actions
  fun incrementTasbeeh() {
    viewModelScope.launch { repository.incrementTasbeeh() }
  }

  fun resetTasbeehCycle() {
    viewModelScope.launch { repository.resetTasbeehCycle() }
  }

  fun selectTasbeehPhrase(phrase: DhikrPhrase) {
    viewModelScope.launch { repository.selectTasbeehPhrase(phrase) }
  }

  fun setTasbeehTarget(target: Int) {
    viewModelScope.launch { repository.setTasbeehTarget(target) }
  }

  fun setTasbeehHapticEnabled(enabled: Boolean) {
    viewModelScope.launch { repository.setTasbeehHapticEnabled(enabled) }
  }

  fun previewSound(sound: AdhanSound) {
    if (previewingSound.value == sound) {
      stopSoundPreview()
      return
    }
    previewingSound.value = sound
    audioPlayer.playPreview(sound) {
      if (previewingSound.value == sound) {
        previewingSound.value = null
      }
    }
  }

  fun stopSoundPreview() {
    audioPlayer.stop()
    previewingSound.value = null
  }

  fun sendTestNotification(prayer: PrayerType) {
    val settings = uiState.value.settings
    val config = settings.alertFor(prayer)
    val today = uiState.value.todaySchedule
    val timeText =
      if (today != null) {
        PrayerTimeCalculator.formatMinutes(today.minutesFor(prayer), settings.use24HourFormat)
      } else {
        "--:--"
      }
    PrayerNotificationManager.showPrayerReminder(
      context = appContext,
      prayerType = prayer,
      formattedTime = timeText,
      cityName = settings.location.cityName,
      sound = config.sound,
      offsetMinutes = config.offsetMinutes,
    )
  }

  fun shiftCalendarMonth(deltaMonths: Int) {
    val current = calendarSelection.value
    val cal = Calendar.getInstance().apply {
      set(Calendar.YEAR, current.year)
      set(Calendar.MONTH, current.month - 1)
      set(Calendar.DAY_OF_MONTH, 1)
      add(Calendar.MONTH, deltaMonths)
    }
    val newYear = cal.get(Calendar.YEAR)
    val newMonth = cal.get(Calendar.MONTH) + 1
    val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    calendarSelection.value =
      CalendarMonthState(
        year = newYear,
        month = newMonth,
        selectedDay = current.selectedDay.coerceIn(1, maxDay),
      )
  }

  fun selectCalendarDay(day: Int) {
    calendarSelection.value = calendarSelection.value.copy(selectedDay = day)
  }

  fun jumpCalendarToToday() {
    calendarSelection.value = PrayerUiState.currentCalendarMonth()
  }

  fun setCompassSensorMode(mode: com.example.sensor.CompassSensorMode) {
    compassSensor.setSensorMode(mode)
  }

  fun recalibrateCompass() {
    compassSensor.recalibrateAndResetFilter()
  }

  override fun onCleared() {
    super.onCleared()
    audioPlayer.stop()
  }
}
