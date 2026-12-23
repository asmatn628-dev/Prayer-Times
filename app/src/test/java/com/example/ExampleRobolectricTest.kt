package com.example

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.domain.PrayerTimeCalculator
import com.example.model.AsrJuristicMethod
import com.example.model.CalculationMethod
import com.example.model.HighLatitudeMethod
import com.example.model.PrayerSettings
import com.example.service.PrayerAlarmScheduler
import com.example.service.PrayerNotificationManager
import com.example.widget.PrayerWidgetProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read app name from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Prayer Times", appName)
  }

  @Test
  fun `calculate daily prayers in chronological order`() {
    val schedule =
      PrayerTimeCalculator.calculateDay(
        year = 2026,
        month = 11,
        day = 24,
        latitude = 21.4225,
        longitude = 39.8262,
        timeZoneId = "Asia/Riyadh",
        method = CalculationMethod.MAKKAH,
        asrMethod = AsrJuristicMethod.STANDARD,
        highLatitudeMethod = HighLatitudeMethod.ANGLE_BASED,
      )

    assertTrue(schedule.fajrMinutes < schedule.sunriseMinutes)
    assertTrue(schedule.sunriseMinutes < schedule.dhuhrMinutes)
    assertTrue(schedule.dhuhrMinutes < schedule.asrMinutes)
    assertTrue(schedule.asrMinutes < schedule.maghribMinutes)
    assertTrue(schedule.maghribMinutes < schedule.ishaMinutes)
    // Umm Al-Qura sets Isha 90 minutes after Maghrib
    assertEquals(90.0, schedule.ishaMinutes - schedule.maghribMinutes, 0.5)
  }

  @Test
  fun `qibla bearing from San Francisco points northeast`() {
    val bearing = PrayerTimeCalculator.calculateQiblaBearing(37.7749, -122.4194)
    // Great-circle initial bearing from SF to Makkah is ~19 deg (NNE)
    assertTrue("Expected bearing near 19 deg, got $bearing", bearing in 15.0..25.0)
  }

  @Test
  fun `monthly calendar generates all days offline`() {
    val month =
      PrayerTimeCalculator.calculateMonth(
        year = 2026,
        month = 2,
        latitude = 51.5072,
        longitude = -0.1276,
        timeZoneId = "Europe/London",
        method = CalculationMethod.MWL,
        asrMethod = AsrJuristicMethod.HANAFI,
        highLatitudeMethod = HighLatitudeMethod.ANGLE_BASED,
      )
    assertEquals(28, month.size)
  }

  @Test
  fun `schedules exact prayer alarms and transition refreshes`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    org.robolectric.shadows.ShadowAlarmManager.setCanScheduleExactAlarms(true)
    val shadowAlarm = shadowOf(alarmManager)

    val settings = PrayerSettings()
    PrayerAlarmScheduler.scheduleUpcomingAlarms(context, settings)

    val scheduled = shadowAlarm.scheduledAlarms
    // 5 obligatory prayers + 4 transition refreshes (Sunrise, Next Prayer, Next Jamat, Midnight)
    assertTrue("Expected at least 9 scheduled alarms, got ${scheduled.size}", scheduled.size >= 9)
    assertNotNull(alarmManager.nextAlarmClock)
  }

  @Suppress("DEPRECATION")
  @Test
  fun `builds realtime persistent panel notification and updates widgets`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val settings = PrayerSettings(persistentPanelEnabled = true)
    val notification = PrayerNotificationManager.buildPersistentPanelNotification(context, settings)
    assertNotNull(notification.contentView)
    assertNotNull(notification.bigContentView)

    // Updating both 4x2 and 4x1 widgets completes without error
    PrayerWidgetProvider.updateAllWidgets(context, settings)
  }

  @Test
  fun `isha end reminder schedules alarm with hanafi midnight extra and persists preference`() =
    kotlinx.coroutines.runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val repo = com.example.data.PrayerPreferencesRepository(context)
      val ishaType = com.example.model.PrayerType.ISHA

      repo.updatePrayerEndReminder(
        ishaType,
        com.example.model.PrayerEndReminderConfig(
          enabled = true,
          minutesBefore = 20,
          sound = com.example.model.AdhanSound.SOFT_CHIME,
          ishaHanafiEnd = true,
        ),
      )
      val loaded = repo.getCurrentSettings()
      val loadedIsha = loaded.endReminderFor(ishaType)
      assertTrue(loadedIsha.enabled)
      assertEquals(20, loadedIsha.minutesBefore)
      assertEquals(true, loadedIsha.ishaHanafiEnd)

      val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
      org.robolectric.shadows.ShadowAlarmManager.setCanScheduleExactAlarms(true)
      val shadowAlarm = shadowOf(alarmManager)

      PrayerAlarmScheduler.scheduleUpcomingAlarms(context, loaded)

      val ishaEndAlarm =
        shadowAlarm.scheduledAlarms.firstOrNull { scheduled ->
          val intent = shadowOf(scheduled.operation).savedIntent
          intent.action == PrayerAlarmScheduler.ACTION_FAJR_END_REMINDER &&
            intent.getStringExtra(PrayerAlarmScheduler.EXTRA_PRAYER_TYPE) == ishaType.name
        }
      assertNotNull("Expected Isha end reminder alarm to be scheduled", ishaEndAlarm)
      val savedIntent = shadowOf(ishaEndAlarm!!.operation).savedIntent
      assertEquals(true, savedIntent.getBooleanExtra(PrayerAlarmScheduler.EXTRA_ISHA_HANAFI_END, false))
      assertEquals(20, savedIntent.getIntExtra(PrayerAlarmScheduler.EXTRA_OFFSET_MINUTES, -1))
      assertTrue(savedIntent.getLongExtra(PrayerAlarmScheduler.EXTRA_FAJR_END_EPOCH, -1L) > 0L)

      repo.resetAllEndRemindersToDefaults()
      val afterReset = repo.getCurrentSettings().endReminderFor(ishaType)
      assertEquals(false, afterReset.enabled)
      assertEquals(false, afterReset.ishaHanafiEnd)
    }

  @Test
  fun `isha end reminder notification shows Islamic Midnight boundary when hanafi mode is enabled`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)

    val notificationManager =
      app.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
    val shadowNm = shadowOf(notificationManager)

    PrayerNotificationManager.showPrayerEndReminder(
      context = app,
      prayerType = com.example.model.PrayerType.ISHA,
      endTimeFormatted = "11:30 PM",
      cityName = "Makkah",
      sound = com.example.model.AdhanSound.SOFT_CHIME,
      minutesBefore = 15,
      endEpochMillis = null,
      ishaHanafiEnd = true,
    )

    val posted = shadowNm.getNotification(com.example.model.PrayerType.ISHA.endNotificationRequestCode)
    assertNotNull(posted)
    val title = posted.extras.getString(android.app.Notification.EXTRA_TITLE) ?: ""
    val text = posted.extras.getString(android.app.Notification.EXTRA_TEXT) ?: ""
    assertTrue("Expected title to mention Isha ends in 15 min, got: $title", title.contains("Isha ends in 15 min"))
    assertTrue("Expected text to mention Islamic Midnight, got: $text", text.contains("Islamic Midnight"))
  }
}
