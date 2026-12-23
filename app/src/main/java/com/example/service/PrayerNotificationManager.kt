package com.example.service

import android.Manifest
import android.app.Notification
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
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.HijriDateHelper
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
  @Volatile private var channelsInitialized = false

  fun channelIdForSound(sound: AdhanSound): String = "adhan_alert_v2_${sound.id}"

  fun ensureChannels(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
    if (channelsInitialized && nm.getNotificationChannel(ONGOING_CHANNEL_ID) != null) {
      return
    }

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
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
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
    channelsInitialized = true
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
    fajrEndEpochMillis: Long? = null,
    fajrEndFormattedTime: String? = null,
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

    val nowMillis = System.currentTimeMillis()
    val showFajrCountdown =
      prayerType == PrayerType.FAJR &&
        offsetMinutes == 0 &&
        fajrEndEpochMillis != null &&
        fajrEndEpochMillis > nowMillis

    val title =
      if (offsetMinutes > 0) {
        "${prayerType.displayName} in $offsetMinutes min ($formattedTime)"
      } else {
        "Time for ${prayerType.displayName} · $formattedTime"
      }

    val subtitle =
      when {
        offsetMinutes > 0 -> "Upcoming Salah in $cityName · ${sound.displayName}"
        showFajrCountdown && !fajrEndFormattedTime.isNullOrBlank() -> {
          val rem = PrayerTimeCalculator.formatRemainingWithoutSeconds(fajrEndEpochMillis - nowMillis)
          "Ends at $fajrEndFormattedTime ($rem remaining) · Fajr in $cityName"
        }
        else -> "Adhan for ${prayerType.displayName} (${prayerType.arabicName}) in $cityName"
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
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setPriority(
          if (sound == AdhanSound.SILENT) {
            NotificationCompat.PRIORITY_DEFAULT
          } else {
            NotificationCompat.PRIORITY_HIGH
          }
        )

    if (showFajrCountdown && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
      val autoDismissDelayMillis =
        maxOf(
          1_000L,
          (fajrEndEpochMillis + PrayerTimeCalculator.FAJR_POST_SUNRISE_DISPLAY_WINDOW_MILLIS) - nowMillis,
        )
      builder
        .setWhen(fajrEndEpochMillis)
        .setUsesChronometer(true)
        .setChronometerCountDown(true)
        .setTimeoutAfter(autoDismissDelayMillis)
    }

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

  fun showPrayerEndReminder(
    context: Context,
    prayerType: PrayerType,
    endTimeFormatted: String,
    cityName: String,
    sound: AdhanSound,
    minutesBefore: Int,
    endEpochMillis: Long? = null,
    ishaHanafiEnd: Boolean = false,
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
        prayerType.endNotificationRequestCode,
        launchIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val boundaryLabel = prayerType.endBoundaryLabel(ishaHanafiEnd = ishaHanafiEnd)
    val effectiveMinutes =
      if (endEpochMillis != null) {
        val remainingMillis = endEpochMillis - System.currentTimeMillis()
        val configuredWindowMillis = minutesBefore * 60_000L + 30_000L
        if (remainingMillis in 1L..configuredWindowMillis) {
          ((remainingMillis + 30_000L) / 60_000L).toInt().coerceAtLeast(1)
        } else {
          minutesBefore
        }
      } else {
        minutesBefore
      }
    val title = "${prayerType.displayName} ends in $effectiveMinutes min ($endTimeFormatted)"
    val subtitle =
      "$boundaryLabel at $endTimeFormatted in $cityName · Complete ${prayerType.displayName} prayer soon"

    val builder =
      NotificationCompat.Builder(context, channelIdForSound(sound))
        .setSmallIcon(R.drawable.ic_stat_prayer)
        .setColor(NOTIFICATION_BRAND_COLOR)
        .setContentTitle(title)
        .setContentText(subtitle)
        .setStyle(NotificationCompat.BigTextStyle().bigText(subtitle))
        .setContentIntent(contentPendingIntent)
        .setAutoCancel(true)
        .setCategory(NotificationCompat.CATEGORY_ALARM)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setPriority(
          if (sound == AdhanSound.SILENT) {
            NotificationCompat.PRIORITY_DEFAULT
          } else {
            NotificationCompat.PRIORITY_HIGH
          }
        )

    if (endEpochMillis != null) {
      val graceMillis =
        if (prayerType == PrayerType.FAJR) {
          PrayerTimeCalculator.FAJR_POST_SUNRISE_DISPLAY_WINDOW_MILLIS
        } else {
          0L
        }
      val autoDismissDelayMillis =
        maxOf(1_000L, (endEpochMillis + graceMillis) - System.currentTimeMillis())
      builder.setTimeoutAfter(autoDismissDelayMillis)
    }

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
      NotificationManagerCompat.from(context)
        .notify(prayerType.endNotificationRequestCode, builder.build())
    } catch (_: SecurityException) {
      // Permission revoked
    }
  }

  fun showFajrEndReminder(
    context: Context,
    endTimeFormatted: String,
    cityName: String,
    sound: AdhanSound,
    minutesBefore: Int,
    fajrEndEpochMillis: Long? = null,
  ) {
    showPrayerEndReminder(
      context = context,
      prayerType = PrayerType.FAJR,
      endTimeFormatted = endTimeFormatted,
      cityName = cityName,
      sound = sound,
      minutesBefore = minutesBefore,
      endEpochMillis = fajrEndEpochMillis,
    )
  }

  fun showIshraqReminder(
    context: Context,
    ishraqTimeFormatted: String,
    cityName: String,
    sound: AdhanSound,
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
        PrayerAlarmScheduler.ISHRAQ_REMINDER_REQUEST_CODE,
        launchIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val title = "Ishraq Time Started · $ishraqTimeFormatted"
    val subtitle =
      "20 min after Sunrise in $cityName · Prohibited time ended, Ishraq & Qada prayers can now begin"

    val builder =
      NotificationCompat.Builder(context, channelIdForSound(sound))
        .setSmallIcon(R.drawable.ic_stat_prayer)
        .setColor(NOTIFICATION_BRAND_COLOR)
        .setContentTitle(title)
        .setContentText(subtitle)
        .setStyle(NotificationCompat.BigTextStyle().bigText(subtitle))
        .setContentIntent(contentPendingIntent)
        .setAutoCancel(true)
        .setOngoing(false)
        .setCategory(NotificationCompat.CATEGORY_REMINDER)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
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
      NotificationManagerCompat.from(context)
        .notify(PrayerAlarmScheduler.ISHRAQ_REMINDER_REQUEST_CODE, builder.build())
    } catch (_: SecurityException) {
      // Permission revoked
    }
  }

  fun cancelExpiredFajrNotifications(context: Context) {
    val nm = NotificationManagerCompat.from(context)
    nm.cancel(PrayerType.FAJR.notificationRequestCode)
    nm.cancel(PrayerType.FAJR.endNotificationRequestCode)
    nm.cancel(PrayerAlarmScheduler.FAJR_END_REMINDER_REQUEST_CODE)
  }

  fun cancelPersistentPanel(context: Context) {
    NotificationManagerCompat.from(context).cancel(ONGOING_PANEL_NOTIFICATION_ID)
  }

  fun syncPersistentPanel(context: Context, settings: PrayerSettings) {
    val appContext = context.applicationContext
    if (!settings.persistentPanelEnabled || !hasNotificationPermission(appContext)) {
      cancelPersistentPanel(appContext)
      return
    }
    updatePersistentPanel(appContext, settings)
  }

  fun buildPersistentPanelNotification(context: Context, settings: PrayerSettings): Notification {
    ensureChannels(context)

    val nowMillis = System.currentTimeMillis()
    val elapsedNow = SystemClock.elapsedRealtime()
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

    val todayIsFriday = PrayerTimeCalculator.isFriday(today, tz)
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
    val nextRemainingMillis = maxOf(0L, next.targetEpochMillis - nowMillis)
    val nextChronoBase = elapsedNow + nextRemainingMillis
    val nextRemaining = PrayerTimeCalculator.formatRemainingWithoutSeconds(nextRemainingMillis)

    val jamatInfo =
      PrayerTimeCalculator.findActiveOrNextJamat(
        nowMillis = nowMillis,
        todaySchedule = today,
        tomorrowSchedule = tomorrow,
        settings = settings,
      )
    val jamatRemainingMillis = maxOf(0L, jamatInfo.jamatEpochMillis - nowMillis)
    val jamatChronoBase = elapsedNow + jamatRemainingMillis
    val jamatRemaining = PrayerTimeCalculator.formatRemainingWithoutSeconds(jamatRemainingMillis)

    val fajrStr = PrayerTimeCalculator.formatMinutes(today.fajrMinutes, settings.use24HourFormat)
    val dhuhrStr = PrayerTimeCalculator.formatMinutes(today.dhuhrMinutes, settings.use24HourFormat)
    val asrStr = PrayerTimeCalculator.formatMinutes(today.asrMinutes, settings.use24HourFormat)
    val maghribStr = PrayerTimeCalculator.formatMinutes(today.maghribMinutes, settings.use24HourFormat)
    val ishaStr = PrayerTimeCalculator.formatMinutes(today.ishaMinutes, settings.use24HourFormat)

    val hijriCal =
      PrayerTimeCalculator.effectiveHijriCalendar(
        nowMillis = nowMillis,
        todaySchedule = today,
        timeZoneId = settings.location.timeZoneId,
      )
    val hYear = hijriCal.get(Calendar.YEAR)
    val hMonth = hijriCal.get(Calendar.MONTH) + 1
    val hDay = hijriCal.get(Calendar.DAY_OF_MONTH)
    val cachedHijri =
      HijriDateHelper(context.applicationContext).getCachedHijriDate(
        year = hYear,
        month = hMonth,
        day = hDay,
        location = settings.location,
        authority = settings.effectiveHijriAuthority(),
        adjustmentDays = hijriAdj,
        allowRemotePakistanAnchor = settings.autoHijriByLocation,
      )
    val effectiveHijriText =
      cachedHijri?.formattedDate
        ?: PrayerTimeCalculator.formatHijriDate(hYear, hMonth, hDay, hijriAdj)
    val cityHijriHeader = "${settings.location.cityName} · $effectiveHijriText"
    val currentDisplayName =
      when (currentPrayer) {
        PrayerType.DHUHR -> if (todayIsFriday) "Jumu'ah" else "Dhuhr"
        null -> null
        else -> currentPrayer.displayName
      }
    val fajrEndWindow =
      PrayerTimeCalculator.calculateFajrEndWindowState(
        nowMillis = nowMillis,
        todaySchedule = today,
        timeZoneId = settings.location.timeZoneId,
        use24HourFormat = settings.use24HourFormat,
      )
    val showFajrEnd = fajrEndWindow.isVisible
    val fajrEndFormatted = fajrEndWindow.formattedEndTime
    val fajrChronoBase = elapsedNow + fajrEndWindow.signedRemainingMillis
    val fajrRemainingShort =
      PrayerTimeCalculator.formatRemainingWithoutSeconds(maxOf(0L, fajrEndWindow.signedRemainingMillis))

    val currentText = currentDisplayName?.let { "Current: $it" } ?: ""
    val nextDisplayName =
      if (next.prayerType == PrayerType.DHUHR && todayIsFriday && !next.isTomorrow) "Jumu'ah"
      else next.prayerType.displayName
    val nextPrefix = "Next: $nextDisplayName ${next.formattedTime}"
    val collapsedPrimaryPrefix =
      when {
        showFajrEnd && fajrEndWindow.isAfterSunrise -> "Fajr ended $fajrEndFormatted"
        showFajrEnd -> "Fajr ends $fajrEndFormatted"
        else -> nextPrefix
      }
    val collapsedPrimaryChronoBase =
      if (showFajrEnd) fajrChronoBase else nextChronoBase
    val jamatDisplayName =
      if (jamatInfo.prayerType == PrayerType.DHUHR && todayIsFriday && !jamatInfo.isTomorrow) "Jumu'ah"
      else jamatInfo.prayerType.displayName
    val jamatPrefix =
      if (jamatInfo.isInActiveJamatWindow || jamatInfo.prayerType != next.prayerType) {
        "Jamat: $jamatDisplayName ${jamatInfo.formattedTime}"
      } else {
        "Jamat: ${jamatInfo.formattedTime}"
      }

    val collapsedViews =
      RemoteViews(context.packageName, R.layout.notification_prayer_panel_collapsed).apply {
        setTextViewText(R.id.notif_collapsed_city_hijri, cityHijriHeader)
        setTextViewText(R.id.notif_collapsed_current, currentText)
        setViewVisibility(
          R.id.notif_collapsed_current,
          if (currentPrayer != null) View.VISIBLE else View.GONE,
        )
        setTextViewText(R.id.notif_collapsed_next, collapsedPrimaryPrefix)
        setChronometerCountDown(R.id.notif_collapsed_next_countdown, true)
        setChronometer(R.id.notif_collapsed_next_countdown, collapsedPrimaryChronoBase, "(%s)", true)

        setTextViewText(R.id.notif_collapsed_jamat, jamatPrefix)
        setChronometerCountDown(R.id.notif_collapsed_jamat_countdown, true)
        setChronometer(R.id.notif_collapsed_jamat_countdown, jamatChronoBase, "(%s)", true)
        setViewVisibility(
          R.id.notif_collapsed_jamat_group,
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
        setTextViewText(R.id.notif_next, nextPrefix)
        setChronometerCountDown(R.id.notif_next_countdown, true)
        setChronometer(R.id.notif_next_countdown, nextChronoBase, "(%s)", true)

        setTextViewText(R.id.notif_jamat, jamatPrefix)
        setChronometerCountDown(R.id.notif_jamat_countdown, true)
        setChronometer(R.id.notif_jamat_countdown, jamatChronoBase, "(%s)", true)
        setViewVisibility(
          R.id.notif_jamat_group,
          if (settings.showJamatTimings) View.VISIBLE else View.GONE,
        )

        setViewVisibility(
          R.id.notif_fajr_end_group,
          if (showFajrEnd) View.VISIBLE else View.GONE,
        )
        if (showFajrEnd) {
          val fajrEndLabel =
            if (fajrEndWindow.isAfterSunrise) {
              "Fajr ended at $fajrEndFormatted"
            } else {
              "Fajr ends at $fajrEndFormatted"
            }
          setTextViewText(R.id.notif_fajr_end_label, fajrEndLabel)
          setChronometerCountDown(R.id.notif_fajr_end_countdown, true)
          setChronometer(R.id.notif_fajr_end_countdown, fajrChronoBase, "%s", true)
        }

        setTextViewText(R.id.notif_label_dhuhr, if (todayIsFriday) "Jumu'ah" else "Dhuhr")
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
        if (showFajrEnd) {
          if (fajrEndWindow.isAfterSunrise) {
            add("Fajr ended $fajrEndFormatted (${PrayerTimeCalculator.formatSignedCountdown(fajrEndWindow.signedRemainingMillis)})")
          } else {
            add("Fajr ends $fajrEndFormatted (in $fajrRemainingShort)")
          }
        } else if (currentText.isNotBlank()) {
          add(currentText)
        }
        add("$nextPrefix (in $nextRemaining)")
        if (settings.showJamatTimings) add("$jamatPrefix (in $jamatRemaining)")
      }
    val fallbackContentText = fallbackParts.joinToString(" · ")

    return NotificationCompat.Builder(context, ONGOING_CHANNEL_ID)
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
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setPriority(NotificationCompat.PRIORITY_LOW)
      .build()
  }

  fun updatePersistentPanel(context: Context, settings: PrayerSettings) {
    val nm = NotificationManagerCompat.from(context)
    if (!settings.persistentPanelEnabled || !hasNotificationPermission(context)) {
      nm.cancel(ONGOING_PANEL_NOTIFICATION_ID)
      return
    }
    val notification = buildPersistentPanelNotification(context, settings)
    try {
      nm.notify(ONGOING_PANEL_NOTIFICATION_ID, notification)
    } catch (_: SecurityException) {
      // Ignore if permission revoked
    }
  }
}
