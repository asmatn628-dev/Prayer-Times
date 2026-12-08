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
}
