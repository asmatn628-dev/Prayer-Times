package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.HijriDateHelper
import com.example.data.PrayerPreferencesRepository
import com.example.domain.PrayerTimeCalculator
import com.example.model.PrayerSettings
import com.example.model.PrayerType
import com.example.service.PrayerAlarmScheduler
import com.example.service.PrayerNotificationManager
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PrayerWidgetProvider : AppWidgetProvider() {
  override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
    val pendingResult = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
      try {
        val appContext = context.applicationContext
        val settings = PrayerPreferencesRepository(appContext).getCurrentSettings()
        for (appWidgetId in appWidgetIds) {
          updateSingleWidget(appContext, appWidgetManager, appWidgetId, settings)
        }
        PrayerAlarmScheduler.scheduleUpcomingAlarms(appContext, settings)
      } finally {
        pendingResult.finish()
      }
    }
  }

  override fun onReceive(context: Context, intent: Intent) {
    super.onReceive(context, intent)
    if (
      intent.action == PrayerCompactWidgetProvider.ACTION_WIDGET_REFRESH ||
        intent.action == Intent.ACTION_MY_PACKAGE_REPLACED ||
        intent.action == Intent.ACTION_TIME_CHANGED ||
        intent.action == Intent.ACTION_TIMEZONE_CHANGED ||
        intent.action == Intent.ACTION_DATE_CHANGED
    ) {
      val pendingResult = goAsync()
      CoroutineScope(Dispatchers.IO).launch {
        try {
          val appContext = context.applicationContext
          val settings = PrayerPreferencesRepository(appContext).getCurrentSettings()
          updateAllWidgets(appContext, settings)
          PrayerNotificationManager.syncPersistentPanel(appContext, settings)
          PrayerAlarmScheduler.scheduleUpcomingAlarms(appContext, settings)
        } finally {
          pendingResult.finish()
        }
      }
    }
  }

  companion object {
    fun updateAllWidgets(context: Context, settings: PrayerSettings) {
      updateAllStandardWidgetsOnly(context, settings)
      PrayerCompactWidgetProvider.updateAllCompactWidgets(context, settings)
    }

    fun updateAllStandardWidgetsOnly(context: Context, settings: PrayerSettings) {
      val appWidgetManager = AppWidgetManager.getInstance(context)
      val component = ComponentName(context, PrayerWidgetProvider::class.java)
      val ids = appWidgetManager.getAppWidgetIds(component)
      for (id in ids) {
        updateSingleWidget(context, appWidgetManager, id, settings)
      }
    }

    private fun updateSingleWidget(
      context: Context,
      appWidgetManager: AppWidgetManager,
      appWidgetId: Int,
      settings: PrayerSettings,
    ) {
      val nowMillis = System.currentTimeMillis()
      val elapsedNow = SystemClock.elapsedRealtime()
      val tz = TimeZone.getTimeZone(settings.location.timeZoneId)
      val nowCal = Calendar.getInstance(tz).apply { timeInMillis = nowMillis }
      val hijriAdj = settings.effectiveHijriAdjustment()
      val today =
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
          hijriDayAdjustment = hijriAdj,
        )
      val tomorrowCal = (nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }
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
          hijriDayAdjustment = hijriAdj,
        )
      val todayIsFriday = PrayerTimeCalculator.isFriday(today, tz)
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

      val nextRemainingMillis = maxOf(0L, next.targetEpochMillis - nowMillis)
      val nextChronoBase = elapsedNow + nextRemainingMillis

      val jamatInfo =
        PrayerTimeCalculator.findActiveOrNextJamat(
          nowMillis = nowMillis,
          todaySchedule = today,
          tomorrowSchedule = tomorrow,
          settings = settings,
        )
      val jamatRemainingMillis = maxOf(0L, jamatInfo.jamatEpochMillis - nowMillis)
      val jamatChronoBase = elapsedNow + jamatRemainingMillis

      val nextDisplayName =
        if (next.prayerType == PrayerType.DHUHR && todayIsFriday && !next.isTomorrow) "Jumu'ah"
        else next.prayerType.displayName
      val jamatDisplayName =
        if (jamatInfo.prayerType == PrayerType.DHUHR && todayIsFriday && !jamatInfo.isTomorrow) "Jumu'ah"
        else jamatInfo.prayerType.displayName

      val jamatLabelText =
        if (jamatInfo.isInActiveJamatWindow || jamatInfo.prayerType != next.prayerType) {
          "Jamat: $jamatDisplayName ${jamatInfo.formattedTime}"
        } else {
          "Jamat: ${jamatInfo.formattedTime}"
        }

      val hijriCal =
        PrayerTimeCalculator.effectiveHijriCalendar(
          nowMillis = nowMillis,
          todaySchedule = today,
          timeZoneId = settings.location.timeZoneId,
        )
      val hYear = hijriCal.get(Calendar.YEAR)
      val hMonth = hijriCal.get(Calendar.MONTH) + 1
      val hDay = hijriCal.get(Calendar.DAY_OF_MONTH)
      val cachedHijri =
        HijriDateHelper(context.applicationContext).getCachedHijriDate(
          year = hYear,
          month = hMonth,
          day = hDay,
          location = settings.location,
          authority = settings.effectiveHijriAuthority(),
          adjustmentDays = hijriAdj,
          allowRemotePakistanAnchor = settings.autoHijriByLocation,
        )
      val effectiveHijriText =
        cachedHijri?.formattedDate
          ?: PrayerTimeCalculator.formatHijriDate(hYear, hMonth, hDay, hijriAdj)

      val gregFmt = SimpleDateFormat("EEE, MMM d", Locale.getDefault()).apply { timeZone = tz }
      val dateLabel = "${gregFmt.format(nowCal.time)} · $effectiveHijriText"
      val currentDisplayName =
        when (currentPrayer) {
          PrayerType.DHUHR -> if (todayIsFriday) "Jumu'ah" else "Dhuhr"
          null -> null
          else -> currentPrayer.displayName
        }

      fun formatJamatFor(prayer: PrayerType): String {
        val cfg = settings.effectiveJamatFor(prayer, todayIsFriday)
        val mins = PrayerTimeCalculator.jamatMinutesFor(today, prayer, cfg)
        return "J: ${PrayerTimeCalculator.formatMinutes(mins, settings.use24HourFormat)}"
      }

      val views =
        RemoteViews(context.packageName, R.layout.widget_prayer_times).apply {
          setTextViewText(R.id.widget_city, settings.location.displayLabel)
          val dateSubtitle =
            if (currentDisplayName != null) {
              "$dateLabel · Current: $currentDisplayName"
            } else {
              dateLabel
            }
          setTextViewText(R.id.widget_date, dateSubtitle)
          setTextViewText(R.id.widget_next_label, "Next: $nextDisplayName ${next.formattedTime}")
          setChronometerCountDown(R.id.widget_next_countdown, true)
          setChronometer(R.id.widget_next_countdown, nextChronoBase, "(%s)", true)

          setTextViewText(R.id.widget_jamat_label, jamatLabelText)
          setChronometerCountDown(R.id.widget_jamat_countdown, true)
          setChronometer(R.id.widget_jamat_countdown, jamatChronoBase, "(%s)", true)
          setViewVisibility(
            R.id.widget_jamat_group,
            if (settings.showJamatTimings) View.VISIBLE else View.GONE,
          )

          val fajrEndWindow =
            PrayerTimeCalculator.calculateFajrEndWindowState(
              nowMillis = nowMillis,
              todaySchedule = today,
              timeZoneId = settings.location.timeZoneId,
              use24HourFormat = settings.use24HourFormat,
            )
          setViewVisibility(
            R.id.widget_fajr_end_group,
            if (fajrEndWindow.isVisible) View.VISIBLE else View.GONE,
          )
          if (fajrEndWindow.isVisible) {
            val fajrChronoBase = elapsedNow + fajrEndWindow.signedRemainingMillis
            val fajrLabel =
              if (fajrEndWindow.isAfterSunrise) {
                "Fajr ended at ${fajrEndWindow.formattedEndTime}"
              } else {
                "Fajr ends at ${fajrEndWindow.formattedEndTime}"
              }
            setTextViewText(R.id.widget_fajr_end_label, fajrLabel)
            setChronometerCountDown(R.id.widget_fajr_end_countdown, true)
            setChronometer(R.id.widget_fajr_end_countdown, fajrChronoBase, "%s", true)
          }

          setTextViewText(R.id.widget_label_dhuhr, if (todayIsFriday) "Jumu'ah" else "Dhuhr")

          setTextViewText(
            R.id.widget_time_fajr,
            PrayerTimeCalculator.formatMinutes(today.fajrMinutes, settings.use24HourFormat),
          )
          setTextViewText(
            R.id.widget_time_dhuhr,
            PrayerTimeCalculator.formatMinutes(today.dhuhrMinutes, settings.use24HourFormat),
          )
          setTextViewText(
            R.id.widget_time_asr,
            PrayerTimeCalculator.formatMinutes(today.asrMinutes, settings.use24HourFormat),
          )
          setTextViewText(
            R.id.widget_time_maghrib,
            PrayerTimeCalculator.formatMinutes(today.maghribMinutes, settings.use24HourFormat),
          )
          setTextViewText(
            R.id.widget_time_isha,
            PrayerTimeCalculator.formatMinutes(today.ishaMinutes, settings.use24HourFormat),
          )

          val jamatViews =
            listOf(
              PrayerType.FAJR to R.id.widget_jamat_fajr,
              PrayerType.DHUHR to R.id.widget_jamat_dhuhr,
              PrayerType.ASR to R.id.widget_jamat_asr,
              PrayerType.MAGHRIB to R.id.widget_jamat_maghrib,
              PrayerType.ISHA to R.id.widget_jamat_isha,
            )
          val jamatVisibility = if (settings.showJamatTimings) View.VISIBLE else View.GONE
          for ((prayer, viewId) in jamatViews) {
            setTextViewText(viewId, formatJamatFor(prayer))
            setViewVisibility(viewId, jamatVisibility)
          }

          val colMap =
            mapOf(
              PrayerType.FAJR to (R.id.widget_col_fajr to R.id.widget_tag_fajr),
              PrayerType.DHUHR to (R.id.widget_col_dhuhr to R.id.widget_tag_dhuhr),
              PrayerType.ASR to (R.id.widget_col_asr to R.id.widget_tag_asr),
              PrayerType.MAGHRIB to (R.id.widget_col_maghrib to R.id.widget_tag_maghrib),
              PrayerType.ISHA to (R.id.widget_col_isha to R.id.widget_tag_isha),
            )
          for ((type, ids) in colMap) {
            val (colViewId, tagViewId) = ids
            val isCurrent = type == currentPrayer
            val bg = if (isCurrent) R.drawable.widget_highlight_bg else 0
            setInt(colViewId, "setBackgroundResource", bg)
            setViewVisibility(tagViewId, if (isCurrent) View.VISIBLE else View.INVISIBLE)
          }

          val refreshIntent =
            Intent(context, PrayerWidgetProvider::class.java).apply {
              action = PrayerCompactWidgetProvider.ACTION_WIDGET_REFRESH
            }
          val refreshPendingIntent =
            PendingIntent.getBroadcast(
              context,
              appWidgetId + 6000,
              refreshIntent,
              PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
          setOnClickPendingIntent(R.id.widget_refresh_btn, refreshPendingIntent)

          val launchIntent = Intent(context, MainActivity::class.java)
          val pendingIntent =
            PendingIntent.getActivity(
              context,
              appWidgetId,
              launchIntent,
              PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
          setOnClickPendingIntent(R.id.widget_root, pendingIntent)
        }

      appWidgetManager.updateAppWidget(appWidgetId, views)
    }
  }
}
