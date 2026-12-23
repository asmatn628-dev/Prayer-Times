package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.DailyHadith
import com.example.data.DailyHadithHelper
import com.example.data.HijriDateHelper
import com.example.data.HijriDateResult
import com.example.data.LocationHelper
import com.example.data.OfflineCitiesDirectory
import com.example.data.PakistanHijriAnchor
import com.example.data.PrayerPreferencesRepository
import com.example.data.RemoteVersionConfig
import com.example.data.RemoteVersionConfigHelper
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
import com.example.model.PrayerEndReminderConfig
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
import kotlinx.coroutines.Job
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
  val yesterdaySchedule: DailyPrayerSchedule? = null,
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
  val isRefreshingHijri: Boolean = false,
  val isAfterMaghrib: Boolean = false,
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
  val availableUpdate: RemoteVersionConfig? = null,
  val showUpdateDialog: Boolean = false,
  val isCheckingUpdate: Boolean = false,
  val updateCheckMessage: String? = null,
  val pakistanHijriAnchor: PakistanHijriAnchor? = null,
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
  private val hijriDateHelper = HijriDateHelper(appContext)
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
  private val hijriLoading = MutableStateFlow(false)
  private val hijriCacheVersion = MutableStateFlow(0L)
  private val exactAlarmsAllowed = MutableStateFlow(PrayerAlarmScheduler.canScheduleExactAlarms(appContext))
  private val updateState = MutableStateFlow(UpdateStatusBundle())
  private var hadithAlternateStep = 0
  private var hijriFetchJob: Job? = null
  private var calendarPrefetchJob: Job? = null
  private var versionCheckJob: Job? = null
  private var lastVersionCheckMillis = 0L

  private data class UpdateStatusBundle(
    val availableUpdate: RemoteVersionConfig? = null,
    val showUpdateDialog: Boolean = false,
    val isCheckingUpdate: Boolean = false,
    val updateCheckMessage: String? = null,
    val pakistanHijriAnchor: PakistanHijriAnchor? = null,
  )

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
        hijriLoading,
        hijriCacheVersion,
        updateState,
      ) { values ->
      StatusBundle(
        isFetchingGps = values[0] as Boolean,
        locationMessage = values[1] as String?,
        previewingSound = values[2] as AdhanSound?,
        liveHijri = values[3] as HijriDateResult?,
        liveHadith = values[4] as DailyHadith?,
        isRefreshingHadith = values[5] as Boolean,
        exactAlarmsAllowed = values[6] as Boolean,
        isRefreshingHijri = values[7] as Boolean,
        hijriCacheVersion = values[8] as Long,
        updateStatus = values[9] as UpdateStatusBundle,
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
    val isRefreshingHijri: Boolean,
    val hijriCacheVersion: Long,
    val updateStatus: UpdateStatusBundle,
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

        val yesterdayCal = (todayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -1) }
        val yesterday =
          PrayerTimeCalculator.calculateDay(
            year = yesterdayCal.get(Calendar.YEAR),
            month = yesterdayCal.get(Calendar.MONTH) + 1,
            day = yesterdayCal.get(Calendar.DAY_OF_MONTH),
            latitude = settings.location.latitude,
            longitude = settings.location.longitude,
            timeZoneId = settings.location.timeZoneId,
            method = settings.calculationMethod,
            asrMethod = settings.asrMethod,
            highLatitudeMethod = settings.highLatitudeMethod,
            hijriDayAdjustment = hijriAdjustment,
          )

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

        val isAfterMaghrib =
          PrayerTimeCalculator.isAfterMaghrib(
            nowMillis = nowMillis,
            todaySchedule = today,
            timeZoneId = settings.location.timeZoneId,
          )
        val hijriLookupCal =
          PrayerTimeCalculator.effectiveHijriCalendar(
            nowMillis = nowMillis,
            todaySchedule = today,
            timeZoneId = settings.location.timeZoneId,
          )
        val hijriGregYear = hijriLookupCal.get(Calendar.YEAR)
        val hijriGregMonth = hijriLookupCal.get(Calendar.MONTH) + 1
        val hijriGregDay = hijriLookupCal.get(Calendar.DAY_OF_MONTH)
        val effectiveHijriDateKey =
          String.format(Locale.US, "%04d-%02d-%02d", hijriGregYear, hijriGregMonth, hijriGregDay)

        val cachedMonthHijri =
          hijriDateHelper.getCachedHijriDate(
            year = hijriGregYear,
            month = hijriGregMonth,
            day = hijriGregDay,
            location = settings.location,
            authority = hijriAuthority,
            adjustmentDays = hijriAdjustment,
            allowRemotePakistanAnchor = settings.autoHijriByLocation,
          )

        val liveHijriMatchesMode =
          status.liveHijri?.let { res ->
            res.dateKey == effectiveHijriDateKey &&
              res.locationKey == hijriLocKey &&
              !(res.regionLabel == "Pakistan Moon Sighting" && !settings.autoHijriByLocation)
          } ?: false
        val cachedHijriMatchesMode =
          cachedHijri?.let { res ->
            res.dateKey == effectiveHijriDateKey &&
              res.locationKey == hijriLocKey &&
              !(res.regionLabel == "Pakistan Moon Sighting" && !settings.autoHijriByLocation)
          } ?: false

        val activeHijri =
          when {
            liveHijriMatchesMode -> status.liveHijri
            cachedMonthHijri != null -> cachedMonthHijri
            cachedHijriMatchesMode -> cachedHijri
            else -> null
          }

        val offlineHijriFormatted =
          PrayerTimeCalculator.formatHijriDate(
            hijriGregYear,
            hijriGregMonth,
            hijriGregDay,
            hijriAdjustment,
          )
        val offlineHijriArabicMonth =
          PrayerTimeCalculator.formatHijriArabicMonth(
            hijriGregYear,
            hijriGregMonth,
            hijriGregDay,
            hijriAdjustment,
          )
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

        val rawMonthSchedules =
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
        val monthSchedules =
          rawMonthSchedules.map { daySched ->
            val cachedDay =
              hijriDateHelper.getCachedHijriDate(
                year = daySched.year,
                month = daySched.month,
                day = daySched.day,
                location = settings.location,
                authority = hijriAuthority,
                adjustmentDays = hijriAdjustment,
                allowRemotePakistanAnchor = settings.autoHijriByLocation,
              )
            if (cachedDay != null) {
              daySched.copy(
                hijriDateText = cachedDay.formattedDate,
                hijriDayNumber = cachedDay.hijriDay.takeIf { it > 0 } ?: daySched.hijriDayNumber,
              )
            } else {
              daySched
            }
          }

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
          yesterdaySchedule = yesterday,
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
          todayHijriDisplay = activeHijri?.formattedDate ?: offlineHijriFormatted,
          todayHijriArabicMonth =
            activeHijri?.arabicMonth?.ifBlank { offlineHijriArabicMonth } ?: offlineHijriArabicMonth,
          todayHijriRegionLabel =
            activeHijri?.regionLabel?.ifBlank { defaultRegionLabel } ?: defaultRegionLabel,
          todayBikramiDisplay = bikrami.formatted,
          todayBikramiUrduMonth = bikrami.monthUrdu,
          isFriday = todayIsFriday,
          dailyHadith = activeHadith,
          isRefreshingHadith = status.isRefreshingHadith,
          isHijriFromWeb = activeHijri?.isFromWeb ?: false,
          isRefreshingHijri = status.isRefreshingHijri,
          isAfterMaghrib = isAfterMaghrib,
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
          availableUpdate = status.updateStatus.availableUpdate,
          showUpdateDialog = status.updateStatus.showUpdateDialog,
          isCheckingUpdate = status.updateStatus.isCheckingUpdate,
          updateCheckMessage = status.updateStatus.updateCheckMessage,
          pakistanHijriAnchor = status.updateStatus.pakistanHijriAnchor,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = PrayerUiState(),
      )

  init {
    updateState.value =
      updateState.value.copy(
        pakistanHijriAnchor = RemoteVersionConfigHelper.getCachedPakistanHijriAnchor(appContext),
      )
    checkRemoteVersionConfig(force = false)
    viewModelScope.launch {
      repository.settingsFlow.collect { settings ->
        PrayerAlarmScheduler.scheduleUpcomingAlarms(appContext, settings)
        PrayerNotificationManager.syncPersistentPanel(appContext, settings)
        PrayerWidgetProvider.updateAllWidgets(appContext, settings)
      }
    }
    viewModelScope.launch {
      uiState
        .combine(MutableStateFlow(Unit)) { state, _ -> state }
        .distinctUntilChanged { old, new ->
          val oldFajrVisible =
            old.todaySchedule?.let {
              PrayerTimeCalculator.calculateFajrEndWindowState(
                nowMillis = old.nowEpochMillis,
                todaySchedule = it,
                timeZoneId = old.settings.location.timeZoneId,
                use24HourFormat = old.settings.use24HourFormat,
              ).isVisible
            } ?: false
          val newFajrVisible =
            new.todaySchedule?.let {
              PrayerTimeCalculator.calculateFajrEndWindowState(
                nowMillis = new.nowEpochMillis,
                todaySchedule = it,
                timeZoneId = new.settings.location.timeZoneId,
                use24HourFormat = new.settings.use24HourFormat,
              ).isVisible
            } ?: false
          (old.todaySchedule == null && new.todaySchedule == null) ||
            (old.todaySchedule != null &&
              new.todaySchedule != null &&
              old.settings == new.settings &&
              old.currentPrayer == new.currentPrayer &&
              oldFajrVisible == newFajrVisible &&
              old.nextPrayer?.prayerType == new.nextPrayer?.prayerType &&
              old.activeOrNextJamat?.prayerType == new.activeOrNextJamat?.prayerType &&
              old.activeOrNextJamat?.isInActiveJamatWindow == new.activeOrNextJamat?.isInActiveJamatWindow &&
              old.todayHijriDisplay == new.todayHijriDisplay &&
              old.isAfterMaghrib == new.isAfterMaghrib &&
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
          val y = cal.get(Calendar.YEAR)
          val m = cal.get(Calendar.MONTH) + 1
          val d = cal.get(Calendar.DAY_OF_MONTH)
          val gregDateKey = String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
          val todaySched =
            PrayerTimeCalculator.calculateDay(
              year = y,
              month = m,
              day = d,
              latitude = settings.location.latitude,
              longitude = settings.location.longitude,
              timeZoneId = settings.location.timeZoneId,
              method = settings.calculationMethod,
              asrMethod = settings.asrMethod,
              highLatitudeMethod = settings.highLatitudeMethod,
              hijriDayAdjustment = settings.effectiveHijriAdjustment(),
            )
          val hijriCal =
            PrayerTimeCalculator.effectiveHijriCalendar(
              nowMillis = nowMillis,
              todaySchedule = todaySched,
              timeZoneId = settings.location.timeZoneId,
            )
          val hijriDateKey =
            String.format(
              Locale.US,
              "%04d-%02d-%02d",
              hijriCal.get(Calendar.YEAR),
              hijriCal.get(Calendar.MONTH) + 1,
              hijriCal.get(Calendar.DAY_OF_MONTH),
            )
          Triple(settings, gregDateKey, hijriDateKey)
        }
        .distinctUntilChanged { (oldSettings, oldGreg, oldHijri), (newSettings, newGreg, newHijri) ->
          oldGreg == newGreg &&
            oldHijri == newHijri &&
            oldSettings.location.latitude == newSettings.location.latitude &&
            oldSettings.location.longitude == newSettings.location.longitude &&
            oldSettings.location.timeZoneId == newSettings.location.timeZoneId &&
            oldSettings.location.countryName == newSettings.location.countryName &&
            oldSettings.calculationMethod == newSettings.calculationMethod &&
            oldSettings.highLatitudeMethod == newSettings.highLatitudeMethod &&
            oldSettings.autoHijriByLocation == newSettings.autoHijriByLocation &&
            oldSettings.hijriDayOffset == newSettings.hijriDayOffset &&
            oldSettings.hadithLanguage == newSettings.hadithLanguage
        }
        .collect { (settings, gregDateKey, _) ->
          refreshTodayHijriFromWeb(settings, forceRefresh = false)
          refreshDailyHadithFromWeb(
            dateKey = gregDateKey,
            language = settings.hadithLanguage,
            forceAlternate = false,
          )
        }
    }
    viewModelScope.launch {
      combine(repository.settingsFlow, calendarSelection) { settings, calMonth ->
          settings to calMonth
        }
        .distinctUntilChanged { (oldS, oldM), (newS, newM) ->
          oldM.year == newM.year &&
            oldM.month == newM.month &&
            oldS.location.countryName == newS.location.countryName &&
            oldS.location.timeZoneId == newS.location.timeZoneId &&
            oldS.autoHijriByLocation == newS.autoHijriByLocation &&
            oldS.hijriDayOffset == newS.hijriDayOffset
        }
        .collect { (settings, calMonth) ->
          calendarPrefetchJob?.cancel()
          calendarPrefetchJob =
            viewModelScope.launch {
              val fetched =
                hijriDateHelper.prefetchMonth(
                  year = calMonth.year,
                  month = calMonth.month,
                  location = settings.location,
                  authority = settings.effectiveHijriAuthority(),
                  adjustmentDays = settings.effectiveHijriAdjustment(),
                )
              if (fetched) {
                hijriCacheVersion.value = hijriCacheVersion.value + 1L
              }
            }
        }
    }
  }

  fun refreshTodayHijriFromWeb(
    settings: PrayerSettings = uiState.value.settings,
    forceRefresh: Boolean = false,
  ) {
    hijriFetchJob?.cancel()
    hijriFetchJob =
      viewModelScope.launch {
        hijriLoading.value = true
        try {
          val tz = TimeZone.getTimeZone(settings.location.timeZoneId)
          val nowMillis = System.currentTimeMillis()
          val nowCal = Calendar.getInstance(tz).apply { timeInMillis = nowMillis }
          val todaySched =
            PrayerTimeCalculator.calculateDay(
              year = nowCal.get(Calendar.YEAR),
              month = nowCal.get(Calendar.MONTH) + 1,
              day = nowCal.get(Calendar.DAY_OF_MONTH),
              latitude = settings.location.latitude,
              longitude = settings.location.longitude,
              timeZoneId = settings.location.timeZoneId,
              method = settings.calculationMethod,
              asrMethod = settings.asrMethod,
              highLatitudeMethod = settings.highLatitudeMethod,
              hijriDayAdjustment = settings.effectiveHijriAdjustment(),
            )
          val hijriCal =
            PrayerTimeCalculator.effectiveHijriCalendar(
              nowMillis = nowMillis,
              todaySchedule = todaySched,
              timeZoneId = settings.location.timeZoneId,
            )
          val result =
            hijriDateHelper.fetchHijriDateForLocation(
              year = hijriCal.get(Calendar.YEAR),
              month = hijriCal.get(Calendar.MONTH) + 1,
              day = hijriCal.get(Calendar.DAY_OF_MONTH),
              location = settings.location,
              authority = settings.effectiveHijriAuthority(),
              adjustmentDays = settings.effectiveHijriAdjustment(),
              forceRefresh = forceRefresh,
              allowRemotePakistanAnchor = settings.autoHijriByLocation,
            )
          liveHijriResult.value = result
          hijriCacheVersion.value = hijriCacheVersion.value + 1L
          if (result.isFromWeb) {
            repository.saveCachedHijriDate(result)
          }
        } finally {
          hijriLoading.value = false
        }
      }
  }

  fun refreshHijriIfOffline() {
    if (!uiState.value.isHijriFromWeb) {
      refreshTodayHijriFromWeb(forceRefresh = false)
    }
  }

  fun checkRemoteVersionOnAppOpen() {
    if (System.currentTimeMillis() - lastVersionCheckMillis < 3_000L) return
    checkRemoteVersionConfig(force = false)
  }

  fun checkForUpdatesManually() {
    checkRemoteVersionConfig(force = true)
  }

  fun dismissUpdateDialog() {
    val current = updateState.value
    if (current.availableUpdate?.forceUpdate == true) return
    updateState.value = current.copy(showUpdateDialog = false)
  }

  fun clearUpdateCheckMessage() {
    updateState.value = updateState.value.copy(updateCheckMessage = null)
  }

  private fun checkRemoteVersionConfig(force: Boolean) {
    val endpoint = RemoteVersionConfigHelper.configuredEndpointUrl()
    if (endpoint.isEmpty()) {
      if (force) {
        updateState.value =
          updateState.value.copy(
            isCheckingUpdate = false,
            updateCheckMessage = "Update URL is not configured yet (set VERSION_JSON_URL).",
          )
      }
      return
    }
    if (!force && versionCheckJob?.isActive == true) return
    lastVersionCheckMillis = System.currentTimeMillis()
    versionCheckJob?.cancel()
    versionCheckJob =
      viewModelScope.launch {
        updateState.value = updateState.value.copy(isCheckingUpdate = true)
        try {
          val config = RemoteVersionConfigHelper.fetchVersionConfig(appContext, endpoint)
          if (config == null) {
            if (force) {
              updateState.value =
                updateState.value.copy(
                  isCheckingUpdate = false,
                  updateCheckMessage = "Could not check for updates right now.",
                )
            } else {
              updateState.value = updateState.value.copy(isCheckingUpdate = false)
            }
            return@launch
          }

          val newAnchor = config.pakistanHijri
          val hasNewer =
            RemoteVersionConfigHelper.isNewerVersion(
              remote = config,
              installedBuild = BuildConfig.VERSION_CODE,
              installedVersion = BuildConfig.VERSION_NAME,
            )

          updateState.value =
            updateState.value.copy(
              isCheckingUpdate = false,
              availableUpdate = if (hasNewer) config else null,
              showUpdateDialog = hasNewer,
              pakistanHijriAnchor = newAnchor,
              updateCheckMessage =
                when {
                  force && hasNewer -> null
                  force && !hasNewer ->
                    "You are on the latest version (v${BuildConfig.VERSION_NAME}, build ${BuildConfig.VERSION_CODE})."
                  else -> null
                },
            )

          // Immediately refresh Hijri date display, notifications, and widgets with updated Pakistan anchor
          liveHijriResult.value = null
          hijriCacheVersion.value = hijriCacheVersion.value + 1L
          val settings = repository.getCurrentSettings()
          PrayerNotificationManager.syncPersistentPanel(appContext, settings)
          PrayerWidgetProvider.updateAllWidgets(appContext, settings)
        } catch (_: Throwable) {
          updateState.value =
            updateState.value.copy(
              isCheckingUpdate = false,
              updateCheckMessage = if (force) "Could not check for updates right now." else null,
            )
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
      PrayerNotificationManager.syncPersistentPanel(appContext, settings)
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
    liveHijriResult.value = null
    hijriCacheVersion.value = hijriCacheVersion.value + 1L
    viewModelScope.launch { repository.setAutoHijriByLocation(enabled) }
  }

  fun setHijriDayOffset(offset: Int) {
    liveHijriResult.value = null
    hijriCacheVersion.value = hijriCacheVersion.value + 1L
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

  fun updateFajrEndReminder(enabled: Boolean, minutesBefore: Int, sound: AdhanSound) {
    viewModelScope.launch { repository.updateFajrEndReminder(enabled, minutesBefore, sound) }
  }

  fun updatePrayerEndReminder(prayer: PrayerType, config: PrayerEndReminderConfig) {
    viewModelScope.launch { repository.updatePrayerEndReminder(prayer, config) }
  }

  fun togglePrayerEndReminderEnabled(prayer: PrayerType) {
    viewModelScope.launch {
      val current = uiState.value.settings.endReminderFor(prayer)
      repository.updatePrayerEndReminder(prayer, current.copy(enabled = !current.enabled))
    }
  }

  fun resetAllEndRemindersToDefaults() {
    viewModelScope.launch { repository.resetAllEndRemindersToDefaults() }
  }

  fun updateIshraqReminder(enabled: Boolean, sound: AdhanSound) {
    viewModelScope.launch { repository.updateIshraqReminder(enabled, sound) }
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
    var fajrEndEpoch: Long? = null
    var fajrEndFormatted: String? = null
    if (prayer == PrayerType.FAJR && today != null) {
      val tz = TimeZone.getTimeZone(settings.location.timeZoneId)
      fajrEndEpoch = PrayerTimeCalculator.prayerEpochMillis(today, PrayerType.SUNRISE, tz)
      fajrEndFormatted = PrayerTimeCalculator.formatMinutes(today.sunriseMinutes, settings.use24HourFormat)
    }
    PrayerNotificationManager.showPrayerReminder(
      context = appContext,
      prayerType = prayer,
      formattedTime = timeText,
      cityName = settings.location.cityName,
      sound = config.sound,
      offsetMinutes = config.offsetMinutes,
      fajrEndEpochMillis = fajrEndEpoch,
      fajrEndFormattedTime = fajrEndFormatted,
    )
  }

  fun sendTestFajrEndNotification() {
    sendTestPrayerEndNotification(PrayerType.FAJR)
  }

  fun sendTestPrayerEndNotification(prayer: PrayerType) {
    val settings = uiState.value.settings
    val today = uiState.value.todaySchedule
    val yesterday = uiState.value.yesterdaySchedule
    val tomorrow = uiState.value.tomorrowSchedule
    val tz = TimeZone.getTimeZone(settings.location.timeZoneId)
    val endConfig = settings.endReminderFor(prayer)
    val ishaHanafiEnd = prayer == PrayerType.ISHA && endConfig.ishaHanafiEnd
    val nowMillis = uiState.value.nowEpochMillis
    val endEpoch =
      if (today != null) {
        if (prayer == PrayerType.ISHA) {
          val resolvedYesterday =
            yesterday ?: run {
              val yCal =
                Calendar.getInstance(tz).apply {
                  set(Calendar.YEAR, today.year)
                  set(Calendar.MONTH, today.month - 1)
                  set(Calendar.DAY_OF_MONTH, today.day)
                  add(Calendar.DAY_OF_MONTH, -1)
                }
              PrayerTimeCalculator.calculateDay(
                year = yCal.get(Calendar.YEAR),
                month = yCal.get(Calendar.MONTH) + 1,
                day = yCal.get(Calendar.DAY_OF_MONTH),
                latitude = settings.location.latitude,
                longitude = settings.location.longitude,
                timeZoneId = settings.location.timeZoneId,
                method = settings.calculationMethod,
                asrMethod = settings.asrMethod,
                highLatitudeMethod = settings.highLatitudeMethod,
              )
            }
          val yesterdayEnd =
            PrayerTimeCalculator.prayerEndEpochMillis(
              schedule = resolvedYesterday,
              prayer = prayer,
              tz = tz,
              nextDaySchedule = today,
              ishaHanafiEnd = ishaHanafiEnd,
            )
          if (yesterdayEnd != null && yesterdayEnd > nowMillis) {
            yesterdayEnd
          } else {
            PrayerTimeCalculator.prayerEndEpochMillis(
              schedule = today,
              prayer = prayer,
              tz = tz,
              nextDaySchedule = tomorrow,
              ishaHanafiEnd = ishaHanafiEnd,
            )
          }
        } else {
          PrayerTimeCalculator.prayerEndEpochMillis(
            schedule = today,
            prayer = prayer,
            tz = tz,
            nextDaySchedule = tomorrow,
            ishaHanafiEnd = false,
          )
        }
      } else {
        null
      }
    val endTimeText =
      if (endEpoch != null) {
        PrayerTimeCalculator.formatEpochTime(endEpoch, tz, settings.use24HourFormat)
      } else {
        "--:--"
      }
    PrayerNotificationManager.showPrayerEndReminder(
      context = appContext,
      prayerType = prayer,
      endTimeFormatted = endTimeText,
      cityName = settings.location.cityName,
      sound = endConfig.sound,
      minutesBefore = endConfig.minutesBefore,
      endEpochMillis = endEpoch,
      ishaHanafiEnd = ishaHanafiEnd,
    )
  }

  fun sendTestIshraqNotification() {
    val settings = uiState.value.settings
    val today = uiState.value.todaySchedule
    val ishraqTimeText =
      if (today != null) {
        PrayerTimeCalculator.formatMinutes(today.sunriseMinutes + 20.0, settings.use24HourFormat)
      } else {
        "--:--"
      }
    PrayerNotificationManager.showIshraqReminder(
      context = appContext,
      ishraqTimeFormatted = ishraqTimeText,
      cityName = settings.location.cityName,
      sound = settings.ishraqReminderSound,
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
