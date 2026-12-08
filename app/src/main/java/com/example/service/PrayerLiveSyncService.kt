package com.example.service

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.example.data.PrayerPreferencesRepository
import com.example.widget.PrayerWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class PrayerLiveSyncService : Service() {
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var receiverRegistered = false

  private val timeTickReceiver =
    object : BroadcastReceiver() {
      override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action
        val needsAlarmReschedule =
          action == Intent.ACTION_DATE_CHANGED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        refreshNow(rescheduleAlarms = needsAlarmReschedule)
      }
    }

  override fun onCreate() {
    super.onCreate()
    registerTickReceiver()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    val appContext = applicationContext
    PrayerNotificationManager.ensureChannels(appContext)
    val initialSettings =
      kotlinx.coroutines.runBlocking(Dispatchers.IO) {
        try {
          PrayerPreferencesRepository(appContext).getCurrentSettings()
        } catch (_: Throwable) {
          null
        }
      }

    if (
      initialSettings == null ||
        !initialSettings.persistentPanelEnabled ||
        !PrayerNotificationManager.hasNotificationPermission(appContext)
    ) {
      stopSelf()
      return START_NOT_STICKY
    }

    val notification = PrayerNotificationManager.buildPersistentPanelNotification(appContext, initialSettings)
    val fgsType =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
      } else {
        0
      }
    try {
      ServiceCompat.startForeground(
        this,
        PrayerNotificationManager.ONGOING_PANEL_NOTIFICATION_ID,
        notification,
        fgsType,
      )
    } catch (_: Throwable) {
      PrayerNotificationManager.updatePersistentPanel(appContext, initialSettings)
      stopSelf()
      return START_NOT_STICKY
    }

    PrayerWidgetProvider.updateAllWidgets(appContext, initialSettings)
    return START_STICKY
  }

  private fun refreshNow(rescheduleAlarms: Boolean) {
    val appContext = applicationContext
    serviceScope.launch {
      try {
        val settings = PrayerPreferencesRepository(appContext).getCurrentSettings()
        if (!settings.persistentPanelEnabled || !PrayerNotificationManager.hasNotificationPermission(appContext)) {
          PrayerNotificationManager.cancelPersistentPanel(appContext)
          stopSelf()
          return@launch
        }
        PrayerNotificationManager.updatePersistentPanel(appContext, settings)
        PrayerWidgetProvider.updateAllWidgets(appContext, settings)
        if (rescheduleAlarms) {
          PrayerAlarmScheduler.scheduleUpcomingAlarms(appContext, settings)
        }
      } catch (_: Throwable) {
        // Keep service alive; next tick will retry
      }
    }
  }

  private fun registerTickReceiver() {
    if (receiverRegistered) return
    val filter =
      IntentFilter().apply {
        addAction(Intent.ACTION_TIME_TICK)
        addAction(Intent.ACTION_TIME_CHANGED)
        addAction(Intent.ACTION_TIMEZONE_CHANGED)
        addAction(Intent.ACTION_DATE_CHANGED)
        addAction(Intent.ACTION_SCREEN_ON)
        addAction(Intent.ACTION_USER_PRESENT)
      }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      registerReceiver(timeTickReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
    } else {
      registerReceiver(timeTickReceiver, filter)
    }
    receiverRegistered = true
  }

  override fun onDestroy() {
    if (receiverRegistered) {
      try {
        unregisterReceiver(timeTickReceiver)
      } catch (_: Throwable) {
        // Ignore if already unregistered
      }
      receiverRegistered = false
    }
    serviceScope.cancel()
    super.onDestroy()
  }

  override fun onBind(intent: Intent?): IBinder? = null
}
