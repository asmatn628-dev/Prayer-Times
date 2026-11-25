package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.PrayerPreferencesRepository
import com.example.domain.PrayerTimeCalculator
import com.example.model.PrayerSettings
import com.example.model.PrayerType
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
        val settings = PrayerPreferencesRepository(context.applicationContext).getCurrentSettings()
        for (appWidgetId in appWidgetIds) {
          updateSingleWidget(context.applicationContext, appWidgetManager, appWidgetId, settings)
        }
      } finally {
        pendingResult.finish()
      }
    }
  }

  override fun onReceive(context: Context, intent: Intent) {
    super.onReceive(context, intent)
    if (
      intent.action == Intent.ACTION_TIME_CHANGED ||
        intent.action == Intent.ACTION_TIMEZONE_CHANGED
    ) {
      val pendingResult = goAsync()
      CoroutineScope(Dispatchers.IO).launch {
        try {
          val settings = PrayerPreferencesRepository(context.applicationContext).getCurrentSettings()
          updateAllWidgets(context.applicationContext, settings)
        } finally {
          pendingResult.finish()
        }
      }
    }
  }

  companion object {
    fun updateAllWidgets(context: Context, settings: PrayerSettings) {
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
      val tz = TimeZone.getTimeZone(settings.location.timeZoneId)
      val nowCal = Calendar.getInstance(tz)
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
      val next =
        PrayerTimeCalculator.findNextPrayer(
          nowMillis = System.currentTimeMillis(),
          todaySchedule = today,
          tomorrowSchedule = tomorrow,
          timeZoneId = settings.location.timeZoneId,
          use24HourFormat = settings.use24HourFormat,
        )

      val gregFmt = SimpleDateFormat("EEE, MMM d", Locale.getDefault()).apply { timeZone = tz }
      val dateLabel = "${gregFmt.format(nowCal.time)} · ${today.hijriDateText}"

      val views =
        RemoteViews(context.packageName, R.layout.widget_prayer_times).apply {
          setTextViewText(R.id.widget_city, settings.location.displayLabel)
          setTextViewText(R.id.widget_date, dateLabel)
          setTextViewText(
            R.id.widget_next_label,
            "Next: ${next.prayerType.displayName} ${next.formattedTime}",
          )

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

          val colMap =
            mapOf(
              PrayerType.FAJR to R.id.widget_col_fajr,
              PrayerType.DHUHR to R.id.widget_col_dhuhr,
              PrayerType.ASR to R.id.widget_col_asr,
              PrayerType.MAGHRIB to R.id.widget_col_maghrib,
              PrayerType.ISHA to R.id.widget_col_isha,
            )
          for ((type, viewId) in colMap) {
            val bg = if (!next.isTomorrow && type == next.prayerType) R.drawable.widget_highlight_bg else 0
            setInt(viewId, "setBackgroundResource", bg)
          }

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
