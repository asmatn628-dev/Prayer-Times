package com.example

import android.app.Application
import com.example.service.PrayerNotificationManager

class PrayerTimesApp : Application() {
  override fun onCreate() {
    super.onCreate()
    PrayerNotificationManager.ensureChannels(this)
  }
}
