package com.example.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.PrayerTimeCalculator
import com.example.model.AdhanSound
import com.example.model.PrayerSettings
import com.example.model.PrayerType
import java.util.Calendar
import java.util.TimeZone

object PrayerNotificationManager {
  const val ONGOING_PANEL_NOTIFICATION_ID = 1001
  private const val ONGOING_CHANNEL_ID = "ongoing_prayer_panel"
  private const val NOTIFICATION_BRAND_COLOR = 0xFF0F4C3A.toInt()

  fun channelIdForSound(sound: AdhanSound): String = "adhan_alert_v2_${sound.id}"

  fun ensureChannels(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

    // Ongoing 5-prayer quick-view panel channel (silent, low importance)
    val ongoingChannel =
      NotificationChannel(
          ONGOING_CHANNEL_ID,
          "Quick-View 5-Prayer Panel",
          NotificationManager.IMPORTANCE_LOW,
        )
        .apply {
          description = "Optional persistent panel displaying all 5 daily prayer timings"
          setSound(null, null)
          enableVibration(false)
          setShowBadge(false)
        }
    nm.createNotificationChannel(ongoingChannel)

    // Create dedicated channels per AdhanSound with USAGE_ALARM so alerts play at full volume
    val audioAttrs =
      AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    for (sound in AdhanSound.entries) {
      // Clean up legacy quiet v1 channel if present so Android registers the boosted v2 channel
      try {
        nm.deleteNotificationChannel("adhan_alert_${sound.id}")
      } catch (_: Throwable) {
        // Ignore
      }
      val importance =
        if (sound == AdhanSound.SILENT) {
          NotificationManager.IMPORTANCE_DEFAULT
        } else {
          NotificationManager.IMPORTANCE_HIGH
        }
      val channel =
        NotificationChannel(channelIdForSound(sound), "Prayer Alert · ${sound.displayName}", importance)
          .apply {
            description = sound.subtitle
            when {
              sound == AdhanSound.SILENT -> {
                setSound(null, null)
                enableVibration(false)
              }
              sound == AdhanSound.DEFAULT_SYSTEM -> {
                setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION), audioAttrs)
                enableVibration(true)
              }
              sound.rawResId != null -> {
                val uri = Uri.parse("android.resource://${context.packageName}/${sound.rawResId}")
                setSound(uri, audioAttrs)
                enableVibration(true)
              }
            }
          }
      nm.createNotificationChannel(channel)
    }
  }

  fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    } else {
      NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
  }

  fun showPrayerReminder(
    context: Context,
    prayerType: PrayerType,
    formattedTime: String,
    cityName: String,
    sound: AdhanSound,
    offsetMinutes: Int,
  ) {
    if (!hasNotificationPermission(context)) return
    ensureChannels(context)

    val launchIntent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
    val contentPendingIntent =
      PendingIntent.getActivity(
        context,
        prayerType.notificationRequestCode,
        launchIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val title =
      if (offsetMinutes > 0) {
        "${prayerType.displayName} in $offsetMinutes min ($formattedTime)"
      } else {
        "Time for ${prayerType.displayName} · $formattedTime"
      }

    val subtitle =
      if (offsetMinutes > 0) {
        "Upcoming Salah in $cityName · ${sound.displayName}"
      } else {
        "Adhan for ${prayerType.displayName} (${prayerType.arabicName}) in $cityName"
      }

    val builder =
      NotificationCompat.Builder(context, channelIdForSound(sound))
        .setSmallIcon(R.drawable.ic_stat_prayer)
        .setColor(NOTIFICATION_BRAND_COLOR)
        .setContentTitle(title)
        .setContentText(subtitle)
        .setContentIntent(contentPendingIntent)
        .setAutoCancel(true)
        .setCategory(NotificationCompat.CATEGORY_ALARM)
        .setPriority(
          if (sound == AdhanSound.SILENT) {
            NotificationCompat.PRIORITY_DEFAULT
          } else {
            NotificationCompat.PRIORITY_HIGH
          }
        )

    if (sound == AdhanSound.SILENT) {
      builder.setSilent(true)
    } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
      when {
        sound == AdhanSound.DEFAULT_SYSTEM ->
          builder.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
        sound.rawResId != null ->
          builder.setSound(Uri.parse("android.resource://${context.packageName}/${sound.rawResId}"))
      }
    }

    try {
      NotificationManagerCompat.from(context).notify(prayerType.notificationRequestCode, builder.build())
    } catch (_: SecurityException) {
      // Permission revoked
    }
  }

  fun updatePersistentPanel(context: Context, settings: PrayerSettings) {
    val nm = NotificationManagerCompat.from(context)
    if (!settings.persistentPanelEnabled || !hasNotificationPermission(context)) {
      nm.cancel(ONGOING_PANEL_NOTIFICATION_ID)
      return
    }
    ensureChannels(context)

    val nowMillis = System.currentTimeMillis()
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
    val nextRemaining =
      PrayerTimeCalculator.formatRemainingWithoutSeconds(next.targetEpochMillis - nowMillis)

    val jamatInfo =
      PrayerTimeCalculator.findActiveOrNextJamat(
        nowMillis = nowMillis,
        todaySchedule = today,
        tomorrowSchedule = tomorrow,
        settings = settings,
      )
    val jamatRemaining =
      PrayerTimeCalculator.formatRemainingWithoutSeconds(jamatInfo.jamatEpochMillis - nowMillis)

    val fajrStr = PrayerTimeCalculator.formatMinutes(today.fajrMinutes, settings.use24HourFormat)
    val dhuhrStr = PrayerTimeCalculator.formatMinutes(today.dhuhrMinutes, settings.use24HourFormat)
    val asrStr = PrayerTimeCalculator.formatMinutes(today.asrMinutes, settings.use24HourFormat)
    val maghribStr = PrayerTimeCalculator.formatMinutes(today.maghribMinutes, settings.use24HourFormat)
    val ishaStr = PrayerTimeCalculator.formatMinutes(today.ishaMinutes, settings.use24HourFormat)

    val cityHijriHeader = "${settings.location.cityName} · ${today.hijriDateText}"
    val currentText = currentPrayer?.let { "Current: ${it.displayName}" } ?: ""
    val nextText = "Next: ${next.prayerType.displayName} ${next.formattedTime} (in $nextRemaining)"
    val jamatText =
      if (jamatInfo.isInActiveJamatWindow || jamatInfo.prayerType != next.prayerType) {
        "Jamat: ${jamatInfo.prayerType.displayName} ${jamatInfo.formattedTime} (in $jamatRemaining)"
      } else {
        "Jamat: ${jamatInfo.formattedTime} (in $jamatRemaining)"
      }

    val collapsedViews =
      RemoteViews(context.packageName, R.layout.notification_prayer_panel_collapsed).apply {
        setTextViewText(R.id.notif_collapsed_city_hijri, cityHijriHeader)
        setTextViewText(R.id.notif_collapsed_current, currentText)
        setViewVisibility(
          R.id.notif_collapsed_current,
          if (currentPrayer != null) View.VISIBLE else View.GONE,
        )
        setTextViewText(R.id.notif_collapsed_next, nextText)
        setTextViewText(R.id.notif_collapsed_jamat, jamatText)
        setViewVisibility(
          R.id.notif_collapsed_jamat,
          if (settings.showJamatTimings) View.VISIBLE else View.GONE,
        )
      }

    val expandedViews =
      RemoteViews(context.packageName, R.layout.notification_prayer_panel).apply {
        setTextViewText(R.id.notif_city, cityHijriHeader)
        setTextViewText(R.id.notif_current, currentText)
        setViewVisibility(
          R.id.notif_current,
          if (currentPrayer != null) View.VISIBLE else View.GONE,
        )
        setTextViewText(R.id.notif_next, nextText)
        setTextViewText(R.id.notif_jamat, jamatText)
        setViewVisibility(
          R.id.notif_jamat,
          if (settings.showJamatTimings) View.VISIBLE else View.GONE,
        )
        setTextViewText(R.id.notif_time_fajr, fajrStr)
        setTextViewText(R.id.notif_time_dhuhr, dhuhrStr)
        setTextViewText(R.id.notif_time_asr, asrStr)
        setTextViewText(R.id.notif_time_maghrib, maghribStr)
        setTextViewText(R.id.notif_time_isha, ishaStr)

        val colMap =
          mapOf(
            PrayerType.FAJR to (R.id.notif_col_fajr to R.id.notif_tag_fajr),
            PrayerType.DHUHR to (R.id.notif_col_dhuhr to R.id.notif_tag_dhuhr),
            PrayerType.ASR to (R.id.notif_col_asr to R.id.notif_tag_asr),
            PrayerType.MAGHRIB to (R.id.notif_col_maghrib to R.id.notif_tag_maghrib),
            PrayerType.ISHA to (R.id.notif_col_isha to R.id.notif_tag_isha),
          )
        for ((type, ids) in colMap) {
          val (colViewId, tagViewId) = ids
          val isCurrent = type == currentPrayer
          val bg = if (isCurrent) R.drawable.widget_highlight_bg else 0
          setInt(colViewId, "setBackgroundResource", bg)
          setViewVisibility(tagViewId, if (isCurrent) View.VISIBLE else View.INVISIBLE)
        }
      }

    val launchIntent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
    val pendingIntent =
      PendingIntent.getActivity(
        context,
        ONGOING_PANEL_NOTIFICATION_ID,
        launchIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val fallbackParts =
      buildList {
        if (currentText.isNotBlank()) add(currentText)
        add(nextText)
        if (settings.showJamatTimings) add(jamatText)
      }
    val fallbackContentText = fallbackParts.joinToString(" · ")

    val notification =
      NotificationCompat.Builder(context, ONGOING_CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_prayer)
        .setColor(NOTIFICATION_BRAND_COLOR)
        .setContentTitle(cityHijriHeader)
        .setContentText(fallbackContentText)
        .setStyle(NotificationCompat.DecoratedCustomViewStyle())
        .setCustomContentView(collapsedViews)
        .setCustomBigContentView(expandedViews)
        .setContentIntent(pendingIntent)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .build()

    try {
      nm.notify(ONGOING_PANEL_NOTIFICATION_ID, notification)
    } catch (_: SecurityException) {
      // Ignore if permission revoked
    }
  }
}
