package com.example

import android.app.Application
import com.example.data.PrayerPreferencesRepository
import com.example.service.PrayerAlarmScheduler
import com.example.service.PrayerNotificationManager
import com.example.widget.PrayerWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PrayerTimesApp : Application() {
  private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  override fun onCreate() {
    super.onCreate()
    PrayerNotificationManager.ensureChannels(this)
    appScope.launch {
      try {
        val settings = PrayerPreferencesRepository(applicationContext).getCurrentSettings()
        PrayerNotificationManager.syncPersistentPanel(applicationContext, settings, allowStartService = true)
        PrayerWidgetProvider.updateAllWidgets(applicationContext, settings)
        PrayerAlarmScheduler.scheduleUpcomingAlarms(applicationContext, settings)
      } catch (_: Throwable) {
        // Ignore transient startup failures; UI flow will sync on resume
      }
    }
  }
}
