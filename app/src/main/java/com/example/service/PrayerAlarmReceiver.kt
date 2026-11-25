package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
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
    val pendingResult = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
      try {
        val repo = PrayerPreferencesRepository(context.applicationContext)
        val settings = repo.getCurrentSettings()

        if (action == PrayerAlarmScheduler.ACTION_PRAYER_ALARM) {
          val prayerName = intent.getStringExtra(PrayerAlarmScheduler.EXTRA_PRAYER_TYPE)
          val prayerType = prayerName?.let { n -> PrayerType.entries.firstOrNull { it.name == n } }
          val formattedTime = intent.getStringExtra(PrayerAlarmScheduler.EXTRA_FORMATTED_TIME) ?: ""
          val cityName = intent.getStringExtra(PrayerAlarmScheduler.EXTRA_CITY_NAME) ?: settings.location.cityName
          val soundId = intent.getStringExtra(PrayerAlarmScheduler.EXTRA_SOUND_ID)
          val offsetMinutes = intent.getIntExtra(PrayerAlarmScheduler.EXTRA_OFFSET_MINUTES, 0)

          if (prayerType != null) {
            PrayerNotificationManager.showPrayerReminder(
              context = context.applicationContext,
              prayerType = prayerType,
              formattedTime = formattedTime,
              cityName = cityName,
              sound = AdhanSound.fromId(soundId),
              offsetMinutes = offsetMinutes,
            )
          }
        }

        // Refresh ongoing quick-view panel, home screen widget, and schedule next alarms
        PrayerNotificationManager.updatePersistentPanel(context.applicationContext, settings)
        PrayerWidgetProvider.updateAllWidgets(context.applicationContext, settings)
        PrayerAlarmScheduler.scheduleUpcomingAlarms(context.applicationContext, settings)
      } finally {
        pendingResult.finish()
      }
    }
  }
}
