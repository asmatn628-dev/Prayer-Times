package com.example.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.MainActivity
import com.example.domain.PrayerTimeCalculator
import com.example.model.PrayerSettings
import com.example.model.PrayerType
import java.util.Calendar
import java.util.TimeZone

object PrayerAlarmScheduler {
  const val ACTION_PRAYER_ALARM = "com.timing.prayer.ACTION_PRAYER_ALARM"
  const val ACTION_FAJR_END_REMINDER = "com.timing.prayer.ACTION_FAJR_END_REMINDER"
  const val ACTION_MIDNIGHT_REFRESH = "com.timing.prayer.ACTION_MIDNIGHT_REFRESH"
  const val EXTRA_PRAYER_TYPE = "extra_prayer_type"
  const val EXTRA_FORMATTED_TIME = "extra_formatted_time"
  const val EXTRA_CITY_NAME = "extra_city_name"
  const val EXTRA_SOUND_ID = "extra_sound_id"
  const val EXTRA_OFFSET_MINUTES = "extra_offset_minutes"
  const val EXTRA_END_TIME_FORMATTED = "extra_end_time_formatted"

  const val FAJR_END_REMINDER_REQUEST_CODE = 2095
  private const val MIDNIGHT_REQUEST_CODE = 2099
  private const val SUNRISE_REFRESH_REQUEST_CODE = 2098
  private const val NEXT_PRAYER_REFRESH_REQUEST_CODE = 2097
  private const val NEXT_JAMAT_REFRESH_REQUEST_CODE = 2096

  fun canScheduleExactAlarms(context: Context): Boolean {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      alarmManager.canScheduleExactAlarms()
    } else {
      true
    }
  }

  fun scheduleUpcomingAlarms(context: Context, settings: PrayerSettings) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
    val tz = TimeZone.getTimeZone(settings.location.timeZoneId)
    val nowMillis = System.currentTimeMillis()

    val todayCal = Calendar.getInstance(tz).apply { timeInMillis = nowMillis }
    val today =
      PrayerTimeCalculator.calculateDay(
        year = todayCal.get(Calendar.YEAR),
        month = todayCal.get(Calendar.MONTH) + 1,
        day = todayCal.get(Calendar.DAY_OF_MONTH),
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

    for (prayer in PrayerType.obligatoryPrayers) {
      val config = settings.alertFor(prayer)
      cancelPrayerAlarm(context, alarmManager, prayer)
      if (!config.enabled) continue

      val offsetMillis = config.offsetMinutes * 60_000L
      val todayPrayerMillis = PrayerTimeCalculator.prayerEpochMillis(today, prayer, tz)
      val todayTrigger = todayPrayerMillis - offsetMillis

      val (triggerMillis, prayerFormatted) =
        if (todayTrigger > nowMillis) {
          todayTrigger to PrayerTimeCalculator.formatMinutes(today.minutesFor(prayer), settings.use24HourFormat)
        } else {
          val tomorrowPrayerMillis = PrayerTimeCalculator.prayerEpochMillis(tomorrow, prayer, tz)
          (tomorrowPrayerMillis - offsetMillis) to
            PrayerTimeCalculator.formatMinutes(tomorrow.minutesFor(prayer), settings.use24HourFormat)
        }

      val intent =
        Intent(context, PrayerAlarmReceiver::class.java).apply {
          action = ACTION_PRAYER_ALARM
          putExtra(EXTRA_PRAYER_TYPE, prayer.name)
          putExtra(EXTRA_FORMATTED_TIME, prayerFormatted)
          putExtra(EXTRA_CITY_NAME, settings.location.cityName)
          putExtra(EXTRA_SOUND_ID, config.sound.id)
          putExtra(EXTRA_OFFSET_MINUTES, config.offsetMinutes)
        }
      val pendingIntent =
        PendingIntent.getBroadcast(
          context,
          prayer.notificationRequestCode,
          intent,
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

      scheduleExactAlarmClock(context, alarmManager, triggerMillis, pendingIntent)
    }

    // Schedule Fajr end-time reminder (default 15 min before Sunrise)
    cancelFajrEndReminder(context, alarmManager)
    val todaySunriseMillis = PrayerTimeCalculator.prayerEpochMillis(today, PrayerType.SUNRISE, tz)
    if (settings.fajrEndReminderEnabled) {
      val minutesBefore = settings.fajrEndReminderMinutesBefore.coerceIn(5, 60)
      val offsetMillis = minutesBefore * 60_000L
      val todayEndReminderTrigger = todaySunriseMillis - offsetMillis
      val (triggerMillis, endFormatted) =
        if (todayEndReminderTrigger > nowMillis) {
          todayEndReminderTrigger to
            PrayerTimeCalculator.formatMinutes(today.sunriseMinutes, settings.use24HourFormat)
        } else {
          val tomorrowSunriseMillis = PrayerTimeCalculator.prayerEpochMillis(tomorrow, PrayerType.SUNRISE, tz)
          (tomorrowSunriseMillis - offsetMillis) to
            PrayerTimeCalculator.formatMinutes(tomorrow.sunriseMinutes, settings.use24HourFormat)
        }
      val endIntent =
        Intent(context, PrayerAlarmReceiver::class.java).apply {
          action = ACTION_FAJR_END_REMINDER
          putExtra(EXTRA_END_TIME_FORMATTED, endFormatted)
          putExtra(EXTRA_CITY_NAME, settings.location.cityName)
          putExtra(EXTRA_SOUND_ID, settings.fajrEndReminderSound.id)
          putExtra(EXTRA_OFFSET_MINUTES, minutesBefore)
        }
      val endPendingIntent =
        PendingIntent.getBroadcast(
          context,
          FAJR_END_REMINDER_REQUEST_CODE,
          endIntent,
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
      scheduleExactAlarmClock(context, alarmManager, triggerMillis, endPendingIntent)
    }

    // Schedule Sunrise refresh immediately after Sunrise starts so Fajr "Current" label clears reliably
    val sunriseTriggerMillis =
      if (todaySunriseMillis + 250L > nowMillis) {
        todaySunriseMillis + 250L
      } else {
        PrayerTimeCalculator.prayerEpochMillis(tomorrow, PrayerType.SUNRISE, tz) + 250L
      }
    scheduleTransitionRefresh(context, alarmManager, SUNRISE_REFRESH_REQUEST_CODE, sunriseTriggerMillis)

    // Schedule silent refresh immediately after the next obligatory prayer begins
    val nextPrayerInfo =
      PrayerTimeCalculator.findNextPrayer(
        nowMillis = nowMillis,
        todaySchedule = today,
        tomorrowSchedule = tomorrow,
        timeZoneId = settings.location.timeZoneId,
        use24HourFormat = settings.use24HourFormat,
      )
    scheduleTransitionRefresh(
      context,
      alarmManager,
      NEXT_PRAYER_REFRESH_REQUEST_CODE,
      nextPrayerInfo.targetEpochMillis + 250L,
    )

    // Schedule silent refresh immediately after the active/next Jamat window ends
    val nextJamatInfo =
      PrayerTimeCalculator.findActiveOrNextJamat(
        nowMillis = nowMillis,
        todaySchedule = today,
        tomorrowSchedule = tomorrow,
        settings = settings,
      )
    scheduleTransitionRefresh(
      context,
      alarmManager,
      NEXT_JAMAT_REFRESH_REQUEST_CODE,
      nextJamatInfo.jamatEpochMillis + 250L,
    )

    // Schedule midnight refresh (00:00:01) for widget and ongoing notification panel
    val midnightCal =
      Calendar.getInstance(tz).apply {
        timeInMillis = nowMillis
        add(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 1)
        set(Calendar.MILLISECOND, 0)
      }
    scheduleTransitionRefresh(context, alarmManager, MIDNIGHT_REQUEST_CODE, midnightCal.timeInMillis)
  }

  private fun scheduleTransitionRefresh(
    context: Context,
    alarmManager: AlarmManager,
    requestCode: Int,
    triggerMillis: Long,
  ) {
    val refreshIntent =
      Intent(context, PrayerAlarmReceiver::class.java).apply {
        action = ACTION_MIDNIGHT_REFRESH
      }
    val pendingIntent =
      PendingIntent.getBroadcast(
        context,
        requestCode,
        refreshIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    scheduleExactIdle(context, alarmManager, triggerMillis, pendingIntent)
  }

  private fun cancelPrayerAlarm(context: Context, alarmManager: AlarmManager, prayer: PrayerType) {
    val intent =
      Intent(context, PrayerAlarmReceiver::class.java).apply {
        action = ACTION_PRAYER_ALARM
      }
    val pi =
      PendingIntent.getBroadcast(
        context,
        prayer.notificationRequestCode,
        intent,
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
      )
    if (pi != null) {
      alarmManager.cancel(pi)
      pi.cancel()
    }
  }

  private fun cancelFajrEndReminder(context: Context, alarmManager: AlarmManager) {
    val intent =
      Intent(context, PrayerAlarmReceiver::class.java).apply {
        action = ACTION_FAJR_END_REMINDER
      }
    val pi =
      PendingIntent.getBroadcast(
        context,
        FAJR_END_REMINDER_REQUEST_CODE,
        intent,
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
      )
    if (pi != null) {
      alarmManager.cancel(pi)
      pi.cancel()
    }
  }

  private fun scheduleExactAlarmClock(
    context: Context,
    alarmManager: AlarmManager,
    triggerMillis: Long,
    pendingIntent: PendingIntent,
  ) {
    val canExact = canScheduleExactAlarms(context)
    if (canExact) {
      try {
        val showIntent =
          PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
              flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
          )
        alarmManager.setAlarmClock(
          AlarmManager.AlarmClockInfo(triggerMillis, showIntent),
          pendingIntent,
        )
        return
      } catch (_: SecurityException) {
        // Fall through to exact idle / inexact fallback
      }
    }
    scheduleExactIdle(context, alarmManager, triggerMillis, pendingIntent)
  }

  private fun scheduleExactIdle(
    context: Context,
    alarmManager: AlarmManager,
    triggerMillis: Long,
    pendingIntent: PendingIntent,
  ) {
    val canExact = canScheduleExactAlarms(context)
    try {
      if (canExact) {
        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
      } else {
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
      }
    } catch (_: SecurityException) {
      alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
    }
  }
}
