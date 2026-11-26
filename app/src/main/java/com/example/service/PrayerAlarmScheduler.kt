package com.example.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.domain.PrayerTimeCalculator
import com.example.model.PrayerSettings
import com.example.model.PrayerType
import java.util.Calendar
import java.util.TimeZone

object PrayerAlarmScheduler {
  const val ACTION_PRAYER_ALARM = "com.timing.prayer.ACTION_PRAYER_ALARM"
  const val ACTION_MIDNIGHT_REFRESH = "com.timing.prayer.ACTION_MIDNIGHT_REFRESH"
  const val EXTRA_PRAYER_TYPE = "extra_prayer_type"
  const val EXTRA_FORMATTED_TIME = "extra_formatted_time"
  const val EXTRA_CITY_NAME = "extra_city_name"
  const val EXTRA_SOUND_ID = "extra_sound_id"
  const val EXTRA_OFFSET_MINUTES = "extra_offset_minutes"
  private const val MIDNIGHT_REQUEST_CODE = 2099

  fun scheduleUpcomingAlarms(context: Context, settings: PrayerSettings) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
    val tz = TimeZone.getTimeZone(settings.location.timeZoneId)
    val nowMillis = System.currentTimeMillis()

    val todayCal = Calendar.getInstance(tz)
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
        if (todayTrigger > nowMillis + 2_000L) {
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

      scheduleSafe(alarmManager, triggerMillis, pendingIntent)
    }

    // Schedule Sunrise refresh 1.5s after Sunrise starts so Fajr "Current" label clears reliably
    val todaySunriseMillis = PrayerTimeCalculator.prayerEpochMillis(today, PrayerType.SUNRISE, tz)
    val sunriseTriggerMillis =
      if (todaySunriseMillis + 1_500L > nowMillis + 2_000L) {
        todaySunriseMillis + 1_500L
      } else {
        PrayerTimeCalculator.prayerEpochMillis(tomorrow, PrayerType.SUNRISE, tz) + 1_500L
      }
    val sunriseRefreshIntent =
      Intent(context, PrayerAlarmReceiver::class.java).apply {
        action = ACTION_MIDNIGHT_REFRESH
      }
    val sunriseRefreshPendingIntent =
      PendingIntent.getBroadcast(
        context,
        MIDNIGHT_REQUEST_CODE - 1,
        sunriseRefreshIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    scheduleSafe(alarmManager, sunriseTriggerMillis, sunriseRefreshPendingIntent)

    // Schedule silent refresh 1.5s after the next obligatory prayer begins (even if alerts are muted)
    val nextPrayerInfo =
      PrayerTimeCalculator.findNextPrayer(
        nowMillis = nowMillis,
        todaySchedule = today,
        tomorrowSchedule = tomorrow,
        timeZoneId = settings.location.timeZoneId,
        use24HourFormat = settings.use24HourFormat,
      )
    val nextTransitionIntent =
      Intent(context, PrayerAlarmReceiver::class.java).apply {
        action = ACTION_MIDNIGHT_REFRESH
      }
    val nextTransitionPendingIntent =
      PendingIntent.getBroadcast(
        context,
        MIDNIGHT_REQUEST_CODE - 2,
        nextTransitionIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    scheduleSafe(alarmManager, nextPrayerInfo.targetEpochMillis + 1_500L, nextTransitionPendingIntent)

    // Schedule midnight refresh for widget and ongoing notification panel
    val midnightCal =
      Calendar.getInstance(tz).apply {
        add(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 1)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
      }
    val refreshIntent =
      Intent(context, PrayerAlarmReceiver::class.java).apply {
        action = ACTION_MIDNIGHT_REFRESH
      }
    val refreshPendingIntent =
      PendingIntent.getBroadcast(
        context,
        MIDNIGHT_REQUEST_CODE,
        refreshIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    scheduleSafe(alarmManager, midnightCal.timeInMillis, refreshPendingIntent)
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
    }
  }

  private fun scheduleSafe(alarmManager: AlarmManager, triggerMillis: Long, pendingIntent: PendingIntent) {
    val canExact =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        alarmManager.canScheduleExactAlarms()
      } else {
        true
      }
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
