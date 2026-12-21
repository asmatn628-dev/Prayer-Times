package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import com.example.data.PrayerPreferencesRepository
import com.example.model.AdhanSound
import com.example.model.PrayerType
import com.example.widget.PrayerWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PrayerAlarmReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val action = intent?.action ?: return
    val appContext = context.applicationContext
    val pendingResult = goAsync()

    val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
    val wakeLock =
      try {
        powerManager?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PrayerTimes:AlarmWakeLock")?.apply {
          setReferenceCounted(false)
          acquire(15_000L)
        }
      } catch (_: Throwable) {
        null
      }

    CoroutineScope(Dispatchers.IO).launch {
      try {
        val repo = PrayerPreferencesRepository(appContext)
        val settings = repo.getCurrentSettings()

        if (action == PrayerAlarmScheduler.ACTION_PRAYER_ALARM) {
          val prayerName = intent.getStringExtra(PrayerAlarmScheduler.EXTRA_PRAYER_TYPE)
          val prayerType = prayerName?.let { n -> PrayerType.entries.firstOrNull { it.name == n } }
          val formattedTime = intent.getStringExtra(PrayerAlarmScheduler.EXTRA_FORMATTED_TIME) ?: ""
          val cityName = intent.getStringExtra(PrayerAlarmScheduler.EXTRA_CITY_NAME) ?: settings.location.cityName
          val soundId = intent.getStringExtra(PrayerAlarmScheduler.EXTRA_SOUND_ID)
          val offsetMinutes = intent.getIntExtra(PrayerAlarmScheduler.EXTRA_OFFSET_MINUTES, 0)

          if (prayerType != null) {
            val alertConfig = settings.alertFor(prayerType)
            if (alertConfig.enabled) {
              var fajrEndEpoch: Long? = null
              var fajrEndFormatted: String? = null
              if (prayerType == PrayerType.FAJR && offsetMinutes == 0) {
                val tz = java.util.TimeZone.getTimeZone(settings.location.timeZoneId)
                val nowCal = java.util.Calendar.getInstance(tz)
                val today =
                  com.example.domain.PrayerTimeCalculator.calculateDay(
                    year = nowCal.get(java.util.Calendar.YEAR),
                    month = nowCal.get(java.util.Calendar.MONTH) + 1,
                    day = nowCal.get(java.util.Calendar.DAY_OF_MONTH),
                    latitude = settings.location.latitude,
                    longitude = settings.location.longitude,
                    timeZoneId = settings.location.timeZoneId,
                    method = settings.calculationMethod,
                    asrMethod = settings.asrMethod,
                    highLatitudeMethod = settings.highLatitudeMethod,
                  )
                fajrEndEpoch =
                  com.example.domain.PrayerTimeCalculator.prayerEpochMillis(today, PrayerType.SUNRISE, tz)
                fajrEndFormatted =
                  com.example.domain.PrayerTimeCalculator.formatMinutes(today.sunriseMinutes, settings.use24HourFormat)
              }
              PrayerNotificationManager.showPrayerReminder(
                context = appContext,
                prayerType = prayerType,
                formattedTime = formattedTime,
                cityName = cityName,
                sound = if (soundId != null) AdhanSound.fromId(soundId) else alertConfig.sound,
                offsetMinutes = offsetMinutes,
                fajrEndEpochMillis = fajrEndEpoch,
                fajrEndFormattedTime = fajrEndFormatted,
              )
            }
          }
        } else if (action == PrayerAlarmScheduler.ACTION_FAJR_END_REMINDER) {
          if (settings.fajrEndReminderEnabled) {
            val endFormatted = intent.getStringExtra(PrayerAlarmScheduler.EXTRA_END_TIME_FORMATTED) ?: ""
            val cityName = intent.getStringExtra(PrayerAlarmScheduler.EXTRA_CITY_NAME) ?: settings.location.cityName
            val soundId = intent.getStringExtra(PrayerAlarmScheduler.EXTRA_SOUND_ID)
            val minutesBefore =
              intent.getIntExtra(
                PrayerAlarmScheduler.EXTRA_OFFSET_MINUTES,
                settings.fajrEndReminderMinutesBefore,
              )
            PrayerNotificationManager.showFajrEndReminder(
              context = appContext,
              endTimeFormatted = endFormatted,
              cityName = cityName,
              sound = if (soundId != null) AdhanSound.fromId(soundId) else settings.fajrEndReminderSound,
              minutesBefore = minutesBefore,
            )
          }
        }

        // Refresh ongoing quick-view panel, home screen widgets, and schedule next alarms
        PrayerNotificationManager.syncPersistentPanel(appContext, settings)
        PrayerWidgetProvider.updateAllWidgets(appContext, settings)
        PrayerAlarmScheduler.scheduleUpcomingAlarms(appContext, settings)
      } finally {
        try {
          if (wakeLock?.isHeld == true) {
            wakeLock.release()
          }
        } catch (_: Throwable) {
          // Ignore
        }
        pendingResult.finish()
      }
    }
  }
}
