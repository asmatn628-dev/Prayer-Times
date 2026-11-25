package com.example

import com.example.domain.PrayerTimeCalculator
import com.example.model.AsrJuristicMethod
import com.example.model.CalculationMethod
import com.example.model.HighLatitudeMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PrayerCalculatorUnitTest {

  @Test
  fun `daily prayers for Makkah are in chronological order with 90m Isha`() {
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
    assertEquals(90.0, schedule.ishaMinutes - schedule.maghribMinutes, 0.5)
  }

  @Test
  fun `hanafi asr is later than standard asr`() {
    val standard =
      PrayerTimeCalculator.calculateDay(
        year = 2026,
        month = 6,
        day = 21,
        latitude = 37.7749,
        longitude = -122.4194,
        timeZoneId = "America/Los_Angeles",
        method = CalculationMethod.ISNA,
        asrMethod = AsrJuristicMethod.STANDARD,
        highLatitudeMethod = HighLatitudeMethod.ANGLE_BASED,
      )
    val hanafi =
      PrayerTimeCalculator.calculateDay(
        year = 2026,
        month = 6,
        day = 21,
        latitude = 37.7749,
        longitude = -122.4194,
        timeZoneId = "America/Los_Angeles",
        method = CalculationMethod.ISNA,
        asrMethod = AsrJuristicMethod.HANAFI,
        highLatitudeMethod = HighLatitudeMethod.ANGLE_BASED,
      )

    assertTrue(hanafi.asrMinutes > standard.asrMinutes + 30.0)
  }

  @Test
  fun `qibla bearing from San Francisco points northeast`() {
    val bearing = PrayerTimeCalculator.calculateQiblaBearing(37.7749, -122.4194)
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
  fun `parses web hijri response cleanly`() {
    val sampleJson =
      """
      {
        "code": 200,
        "status": "OK",
        "data": {
          "hijri": {
            "day": "14",
            "month": { "number": 6, "en": "Jumada al-Akhirah", "ar": "جمادى الآخرة" },
            "year": "1448",
            "designation": { "abbreviated": "AH" }
          }
        }
      }
      """.trimIndent()
    val parsed = com.example.data.HijriDateHelper.parseAlAdhanResponse("2026-11-24", sampleJson)
    assertEquals("14 Jumada al-Akhirah 1448 AH", parsed?.formattedDate)
    assertEquals("جمادى الآخرة", parsed?.arabicMonth)
    assertEquals(true, parsed?.isFromWeb)
  }
}
