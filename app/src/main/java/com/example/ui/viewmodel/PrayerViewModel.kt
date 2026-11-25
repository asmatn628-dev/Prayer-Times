package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.HijriDateHelper
import com.example.data.HijriDateResult
import com.example.data.LocationHelper
import com.example.data.OfflineCitiesDirectory
import com.example.data.PrayerPreferencesRepository
import com.example.domain.NextPrayerInfo
import com.example.domain.PrayerTimeCalculator
import com.example.model.AdhanSound
import com.example.model.AsrJuristicMethod
import com.example.model.CalculationMethod
import com.example.model.DailyPrayerSchedule
import com.example.model.DhikrPhrase
import com.example.model.HighLatitudeMethod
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
  val todaySchedule: DailyPrayerSchedule? = null,
  val tomorrowSchedule: DailyPrayerSchedule? = null,
  val nextPrayer: NextPrayerInfo? = null,
  val countdownText: String = "00:00:00",
  val gregorianDateText: String = "",
  val todayHijriDisplay: String = "",
  val todayHijriArabicMonth: String = "",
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
  private val compassSensor = QiblaCompassSensor(appContext)
  private val audioPlayer = AdhanAudioPlayer(appContext)

  private val calendarSelection = MutableStateFlow(PrayerUiState.currentCalendarMonth())
  private val gpsLoading = MutableStateFlow(false)
  private val locationFeedback = MutableStateFlow<String?>(null)
  private val previewingSound = MutableStateFlow<AdhanSound?>(null)
  private val liveHijriResult = MutableStateFlow<HijriDateResult?>(null)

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
    combine(gpsLoading, locationFeedback, previewingSound, liveHijriResult) {
        loading,
        msg,
        sound,
        hijri ->
      StatusBundle(loading, msg, sound, hijri)
    }

  private data class StatusBundle(
    val isFetchingGps: Boolean,
    val locationMessage: String?,
    val previewingSound: AdhanSound?,
    val liveHijri: HijriDateResult?,
  )

  private val persistenceBundleFlow =
    combine(repository.settingsFlow, repository.tasbeehFlow, repository.cachedHijriFlow) {
        settings,
        tasbeeh,
        cachedHijri ->
      Triple(settings, tasbeeh, cachedHijri)
    }

  val uiState: StateFlow<PrayerUiState> =
    combine(
        persistenceBundleFlow,
        tickerFlow,
        compassFlow,
        calendarSelection,
        statusFlow,
      ) { (settings, tasbeeh, cachedHijri), nowMillis, compass, calMonth, status ->
        val tz = TimeZone.getTimeZone(settings.location.timeZoneId)
        val todayCal = Calendar.getInstance(tz).apply { timeInMillis = nowMillis }
        val year = todayCal.get(Calendar.YEAR)
        val month = todayCal.get(Calendar.MONTH) + 1
        val day = todayCal.get(Calendar.DAY_OF_MONTH)
        val todayDateKey = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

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
        val dateFmt = SimpleDateFormat("EEEE, MMM d, yyyy", Locale.getDefault()).apply { timeZone = tz }

        val activeHijri =
          when {
            status.liveHijri?.dateKey == todayDateKey -> status.liveHijri
            cachedHijri?.dateKey == todayDateKey -> cachedHijri
            else -> null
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

        PrayerUiState(
          settings = settings,
          todaySchedule = today,
          tomorrowSchedule = tomorrow,
          nextPrayer = next,
          countdownText = countdown,
          gregorianDateText = dateFmt.format(todayCal.time),
          todayHijriDisplay = activeHijri?.formattedDate ?: today.hijriDateText,
          todayHijriArabicMonth = activeHijri?.arabicMonth ?: "",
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
        PrayerNotificationManager.updatePersistentPanel(appContext, settings)
        PrayerWidgetProvider.updateAllWidgets(appContext, settings)
      }
    }
    refreshTodayHijriFromWeb()
  }

  fun refreshTodayHijriFromWeb() {
    viewModelScope.launch {
      val tz = TimeZone.getTimeZone(uiState.value.settings.location.timeZoneId)
      val cal = Calendar.getInstance(tz)
      val result =
        hijriDateHelper.fetchHijriDateForGregorian(
          year = cal.get(Calendar.YEAR),
          month = cal.get(Calendar.MONTH) + 1,
          day = cal.get(Calendar.DAY_OF_MONTH),
        )
      liveHijriResult.value = result
      if (result.isFromWeb) {
        repository.saveCachedHijriDate(result)
      }
    }
  }

  fun hasLocationPermission(): Boolean = locationHelper.hasLocationPermission()

  fun hasNotificationPermission(): Boolean =
    PrayerNotificationManager.hasNotificationPermission(appContext)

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
      val tzId = nearest?.timeZoneId ?: TimeZone.getDefault().id
      val cityLabel =
        label.trim().ifBlank {
          nearest?.name ?: String.format(Locale.US, "%.2f°, %.2f°", latitude, longitude)
        }
      val saved =
        SavedLocation(
          latitude = latitude.coerceIn(-89.9, 89.9),
          longitude = longitude.coerceIn(-180.0, 180.0),
          cityName = cityLabel,
          countryName = nearest?.country ?: "Manual Coordinates",
          timeZoneId = tzId,
          isGps = false,
          updatedAtMillis = System.currentTimeMillis(),
        )
      repository.saveLocation(saved)
      locationFeedback.value = "Saved offline coordinates: ${saved.cityName}"
    }
  }

  fun clearLocationMessage() {
    locationFeedback.value = null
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

  fun setThemeMode(mode: ThemeMode) {
    viewModelScope.launch { repository.setThemeMode(mode) }
  }

  fun setPersistentPanelEnabled(enabled: Boolean) {
    viewModelScope.launch { repository.setPersistentPanelEnabled(enabled) }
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

  override fun onCleared() {
    super.onCleared()
    audioPlayer.stop()
  }
}
