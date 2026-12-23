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
  const val ACTION_ISHRAQ_REMINDER = "com.timing.prayer.ACTION_ISHRAQ_REMINDER"
  const val ACTION_MIDNIGHT_REFRESH = "com.timing.prayer.ACTION_MIDNIGHT_REFRESH"
  const val EXTRA_PRAYER_TYPE = "extra_prayer_type"
  const val EXTRA_FORMATTED_TIME = "extra_formatted_time"
  const val EXTRA_CITY_NAME = "extra_city_name"
  const val EXTRA_SOUND_ID = "extra_sound_id"
  const val EXTRA_OFFSET_MINUTES = "extra_offset_minutes"
  const val EXTRA_END_TIME_FORMATTED = "extra_end_time_formatted"
  const val EXTRA_FAJR_END_EPOCH = "extra_fajr_end_epoch"
  const val EXTRA_ISHA_HANAFI_END = "extra_isha_hanafi_end"

  const val FAJR_END_REMINDER_REQUEST_CODE = 2095
  const val ISHRAQ_REMINDER_REQUEST_CODE = 2093
  private const val FAJR_POST_SUNRISE_HIDE_REQUEST_CODE = 2094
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

    val dayAfterCal = (tomorrowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }
    val dayAfter =
      PrayerTimeCalculator.calculateDay(
        year = dayAfterCal.get(Calendar.YEAR),
        month = dayAfterCal.get(Calendar.MONTH) + 1,
        day = dayAfterCal.get(Calendar.DAY_OF_MONTH),
        latitude = settings.location.latitude,
        longitude = settings.location.longitude,
        timeZoneId = settings.location.timeZoneId,
        method = settings.calculationMethod,
        asrMethod = settings.asrMethod,
        highLatitudeMethod = settings.highLatitudeMethod,
      )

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

    // Cancel legacy single-request Fajr end alarm and schedule per-prayer end reminders
    cancelFajrEndReminder(context, alarmManager)
    for (prayer in PrayerType.obligatoryPrayers) {
      cancelPrayerEndReminder(context, alarmManager, prayer)
      val endCfg = settings.endReminderFor(prayer)
      if (!endCfg.enabled) continue

      val minutesBefore = endCfg.minutesBefore.coerceIn(5, 60)
      val offsetMillis = minutesBefore * 60_000L
      val ishaHanafiEnd = prayer == PrayerType.ISHA && endCfg.ishaHanafiEnd

      val candidatePairs =
        if (prayer == PrayerType.ISHA) {
          listOf(yesterday to today, today to tomorrow, tomorrow to dayAfter)
        } else {
          listOf(today to tomorrow, tomorrow to dayAfter)
        }

      var chosen: Triple<Long, String, Long>? = null
      for ((sched, nextSched) in candidatePairs) {
        val endEpoch =
          PrayerTimeCalculator.prayerEndEpochMillis(
            schedule = sched,
            prayer = prayer,
            tz = tz,
            nextDaySchedule = nextSched,
            ishaHanafiEnd = ishaHanafiEnd,
          ) ?: continue
        val trigger = endEpoch - offsetMillis
        if (trigger > nowMillis + 1_000L) {
          chosen =
            Triple(
              trigger,
              PrayerTimeCalculator.formatEpochTime(endEpoch, tz, settings.use24HourFormat),
              endEpoch,
            )
          break
        }
      }
      val (triggerMillis, endFormatted, endEpochMillis) = chosen ?: continue

      val endIntent =
        Intent(context, PrayerAlarmReceiver::class.java).apply {
          action = ACTION_FAJR_END_REMINDER
          putExtra(EXTRA_PRAYER_TYPE, prayer.name)
          putExtra(EXTRA_END_TIME_FORMATTED, endFormatted)
          putExtra(EXTRA_FAJR_END_EPOCH, endEpochMillis)
          putExtra(EXTRA_CITY_NAME, settings.location.cityName)
          putExtra(EXTRA_SOUND_ID, endCfg.sound.id)
          putExtra(EXTRA_OFFSET_MINUTES, minutesBefore)
          putExtra(EXTRA_ISHA_HANAFI_END, ishaHanafiEnd)
        }
      val endPendingIntent =
        PendingIntent.getBroadcast(
          context,
          prayer.endNotificationRequestCode,
          endIntent,
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
      scheduleExactAlarmClock(context, alarmManager, triggerMillis, endPendingIntent)
    }

    // Schedule dismissible Ishraq notification 20 minutes after Sunrise when prohibited time ends
    cancelIshraqReminder(context, alarmManager)
    val todaySunriseMillis = PrayerTimeCalculator.prayerEpochMillis(today, PrayerType.SUNRISE, tz)
    val tomorrowSunriseMillis = PrayerTimeCalculator.prayerEpochMillis(tomorrow, PrayerType.SUNRISE, tz)
    if (settings.ishraqReminderEnabled) {
      val todayIshraqMillis = todaySunriseMillis + PrayerTimeCalculator.FAJR_POST_SUNRISE_DISPLAY_WINDOW_MILLIS
      val (triggerMillis, ishraqFormatted) =
        if (todayIshraqMillis > nowMillis) {
          todayIshraqMillis to
            PrayerTimeCalculator.formatMinutes(today.sunriseMinutes + 20.0, settings.use24HourFormat)
        } else {
          (tomorrowSunriseMillis + PrayerTimeCalculator.FAJR_POST_SUNRISE_DISPLAY_WINDOW_MILLIS) to
            PrayerTimeCalculator.formatMinutes(tomorrow.sunriseMinutes + 20.0, settings.use24HourFormat)
        }
      val ishraqIntent =
        Intent(context, PrayerAlarmReceiver::class.java).apply {
          action = ACTION_ISHRAQ_REMINDER
          putExtra(EXTRA_FORMATTED_TIME, ishraqFormatted)
          putExtra(EXTRA_CITY_NAME, settings.location.cityName)
          putExtra(EXTRA_SOUND_ID, settings.ishraqReminderSound.id)
        }
      val ishraqPendingIntent =
        PendingIntent.getBroadcast(
          context,
          ISHRAQ_REMINDER_REQUEST_CODE,
          ishraqIntent,
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
      scheduleExactAlarmClock(context, alarmManager, triggerMillis, ishraqPendingIntent)
    }

    // Schedule Sunrise refresh immediately after Sunrise starts so Fajr "Current" clears and timer switches to elapsed "-"
    val sunriseTriggerMillis =
      if (todaySunriseMillis + 250L > nowMillis) {
        todaySunriseMillis + 250L
      } else {
        tomorrowSunriseMillis + 250L
      }
    scheduleTransitionRefresh(context, alarmManager, SUNRISE_REFRESH_REQUEST_CODE, sunriseTriggerMillis)

    // Schedule refresh 20 minutes after Sunrise (-20:00) to hide the Fajr end countdown banner across panel & widgets
    val todayHideAtMillis = todaySunriseMillis + PrayerTimeCalculator.FAJR_POST_SUNRISE_DISPLAY_WINDOW_MILLIS + 250L
    val fajrHideTriggerMillis =
      if (todayHideAtMillis > nowMillis) {
        todayHideAtMillis
      } else {
        tomorrowSunriseMillis + PrayerTimeCalculator.FAJR_POST_SUNRISE_DISPLAY_WINDOW_MILLIS + 250L
      }
    scheduleTransitionRefresh(context, alarmManager, FAJR_POST_SUNRISE_HIDE_REQUEST_CODE, fajrHideTriggerMillis)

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

  private fun cancelPrayerEndReminder(context: Context, alarmManager: AlarmManager, prayer: PrayerType) {
    val intent =
      Intent(context, PrayerAlarmReceiver::class.java).apply {
        action = ACTION_FAJR_END_REMINDER
      }
    val pi =
      PendingIntent.getBroadcast(
        context,
        prayer.endNotificationRequestCode,
        intent,
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
      )
    if (pi != null) {
      alarmManager.cancel(pi)
      pi.cancel()
    }
  }

  private fun cancelIshraqReminder(context: Context, alarmManager: AlarmManager) {
    val intent =
      Intent(context, PrayerAlarmReceiver::class.java).apply {
        action = ACTION_ISHRAQ_REMINDER
      }
    val pi =
      PendingIntent.getBroadcast(
        context,
        ISHRAQ_REMINDER_REQUEST_CODE,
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
