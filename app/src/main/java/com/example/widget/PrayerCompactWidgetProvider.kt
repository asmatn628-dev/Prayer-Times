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
import com.example.data.PrayerPreferencesRepository
import com.example.domain.PrayerTimeCalculator
import com.example.model.PrayerSettings
import com.example.model.PrayerType
import com.example.service.PrayerAlarmScheduler
import com.example.service.PrayerNotificationManager
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PrayerCompactWidgetProvider : AppWidgetProvider() {
  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    val pendingResult = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
      try {
        val appContext = context.applicationContext
        val settings = PrayerPreferencesRepository(appContext).getCurrentSettings()
        for (appWidgetId in appWidgetIds) {
          updateSingleCompactWidget(appContext, appWidgetManager, appWidgetId, settings)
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
      intent.action == ACTION_WIDGET_REFRESH ||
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
          updateAllCompactWidgets(appContext, settings)
          PrayerWidgetProvider.updateAllStandardWidgetsOnly(appContext, settings)
          PrayerNotificationManager.syncPersistentPanel(appContext, settings)
          PrayerAlarmScheduler.scheduleUpcomingAlarms(appContext, settings)
        } finally {
          pendingResult.finish()
        }
      }
    }
  }

  companion object {
    const val ACTION_WIDGET_REFRESH = "com.timing.prayer.ACTION_WIDGET_REFRESH"

    fun updateAllCompactWidgets(context: Context, settings: PrayerSettings) {
      val appWidgetManager = AppWidgetManager.getInstance(context)
      val component = ComponentName(context, PrayerCompactWidgetProvider::class.java)
      val ids = appWidgetManager.getAppWidgetIds(component)
      for (id in ids) {
        updateSingleCompactWidget(context, appWidgetManager, id, settings)
      }
    }

    private fun updateSingleCompactWidget(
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

      val fajrEndWindow =
        PrayerTimeCalculator.calculateFajrEndWindowState(
          nowMillis = nowMillis,
          todaySchedule = today,
          timeZoneId = settings.location.timeZoneId,
          use24HourFormat = settings.use24HourFormat,
        )
      val showFajrEnd = fajrEndWindow.isVisible
      val fajrEndFormatted = fajrEndWindow.formattedEndTime
      val fajrChronoBase = elapsedNow + fajrEndWindow.signedRemainingMillis

      val nextLabelText =
        when {
          showFajrEnd && fajrEndWindow.isAfterSunrise && settings.showJamatTimings -> "Fajr ended"
          showFajrEnd && fajrEndWindow.isAfterSunrise -> "Fajr ended $fajrEndFormatted"
          showFajrEnd && settings.showJamatTimings -> "Fajr ends"
          showFajrEnd -> "Fajr ends $fajrEndFormatted"
          settings.showJamatTimings -> "Next: $nextDisplayName"
          else -> "Next: $nextDisplayName ${next.formattedTime}"
        }
      val primaryChronoBase = if (showFajrEnd) fajrChronoBase else nextChronoBase
      val jamatLabelText =
        if (jamatInfo.isInActiveJamatWindow || jamatInfo.prayerType != next.prayerType) {
          "Jamat: $jamatDisplayName ${jamatInfo.formattedTime}"
        } else {
          "Jamat: ${jamatInfo.formattedTime}"
        }

      val views =
        RemoteViews(context.packageName, R.layout.widget_prayer_compact_4x1).apply {
          setTextViewText(R.id.widget_compact_next, nextLabelText)
          setChronometerCountDown(R.id.widget_compact_next_countdown, true)
          setChronometer(R.id.widget_compact_next_countdown, primaryChronoBase, "(%s)", true)

          setTextViewText(R.id.widget_compact_jamat, jamatLabelText)
          setChronometerCountDown(R.id.widget_compact_jamat_countdown, true)
          setChronometer(R.id.widget_compact_jamat_countdown, jamatChronoBase, "(%s)", true)
          setViewVisibility(
            R.id.widget_compact_jamat_group,
            if (settings.showJamatTimings) View.VISIBLE else View.GONE,
          )
          setTextViewText(R.id.widget_compact_label_dhuhr, if (todayIsFriday) "Jumu'ah" else "Dhuhr")

          setTextViewText(
            R.id.widget_compact_time_fajr,
            PrayerTimeCalculator.formatMinutes(today.fajrMinutes, settings.use24HourFormat),
          )
          setTextViewText(
            R.id.widget_compact_time_dhuhr,
            PrayerTimeCalculator.formatMinutes(today.dhuhrMinutes, settings.use24HourFormat),
          )
          setTextViewText(
            R.id.widget_compact_time_asr,
            PrayerTimeCalculator.formatMinutes(today.asrMinutes, settings.use24HourFormat),
          )
          setTextViewText(
            R.id.widget_compact_time_maghrib,
            PrayerTimeCalculator.formatMinutes(today.maghribMinutes, settings.use24HourFormat),
          )
          setTextViewText(
            R.id.widget_compact_time_isha,
            PrayerTimeCalculator.formatMinutes(today.ishaMinutes, settings.use24HourFormat),
          )

          val colMap =
            mapOf(
              PrayerType.FAJR to (R.id.widget_compact_col_fajr to R.id.widget_compact_tag_fajr),
              PrayerType.DHUHR to (R.id.widget_compact_col_dhuhr to R.id.widget_compact_tag_dhuhr),
              PrayerType.ASR to (R.id.widget_compact_col_asr to R.id.widget_compact_tag_asr),
              PrayerType.MAGHRIB to
                (R.id.widget_compact_col_maghrib to R.id.widget_compact_tag_maghrib),
              PrayerType.ISHA to (R.id.widget_compact_col_isha to R.id.widget_compact_tag_isha),
            )
          for ((type, ids) in colMap) {
            val (colViewId, tagViewId) = ids
            val isCurrent = type == currentPrayer
            val bg = if (isCurrent) R.drawable.widget_highlight_bg else 0
            setInt(colViewId, "setBackgroundResource", bg)
            setViewVisibility(tagViewId, if (isCurrent) View.VISIBLE else View.GONE)
          }

          val refreshIntent =
            Intent(context, PrayerCompactWidgetProvider::class.java).apply {
              action = ACTION_WIDGET_REFRESH
            }
          val refreshPendingIntent =
            PendingIntent.getBroadcast(
              context,
              appWidgetId + 8000,
              refreshIntent,
              PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
          setOnClickPendingIntent(R.id.widget_compact_refresh_btn, refreshPendingIntent)

          val launchIntent = Intent(context, MainActivity::class.java)
          val launchPendingIntent =
            PendingIntent.getActivity(
              context,
              appWidgetId + 4000,
              launchIntent,
              PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
          setOnClickPendingIntent(R.id.widget_compact_root, launchPendingIntent)
        }

      appWidgetManager.updateAppWidget(appWidgetId, views)
    }
  }
}
