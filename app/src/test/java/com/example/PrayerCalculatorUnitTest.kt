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
    assertEquals("14 Jumada al-Thani / Jamadi-us-Sani 1448 AH", parsed?.formattedDate)
    assertEquals("جمادى الآخرة / جمادی الثانی", parsed?.arabicMonth)
    assertEquals(true, parsed?.isFromWeb)
  }

  @Test
  fun `rajanpur pakistan auto selects karachi hanafi and matches local timetable`() {
    val rajanpur =
      com.example.model.SavedLocation(
        latitude = 29.1036,
        longitude = 70.3297,
        cityName = "Rajanpur",
        countryName = "Pakistan",
        timeZoneId = "Asia/Karachi",
      )
    val profile = com.example.domain.LocationMethodResolver.resolveForLocation(rajanpur)
    assertEquals(CalculationMethod.KARACHI, profile.calculationMethod)
    assertEquals(AsrJuristicMethod.HANAFI, profile.asrMethod)

    val nov1 =
      PrayerTimeCalculator.calculateDay(
        year = 2026,
        month = 11,
        day = 1,
        latitude = rajanpur.latitude,
        longitude = rajanpur.longitude,
        timeZoneId = rajanpur.timeZoneId,
        method = profile.calculationMethod,
        asrMethod = profile.asrMethod,
        highLatitudeMethod = profile.highLatitudeMethod,
      )
    assertEquals("5:11 AM", PrayerTimeCalculator.formatMinutes(nov1.fajrMinutes, false))
    assertEquals("6:31 AM", PrayerTimeCalculator.formatMinutes(nov1.sunriseMinutes, false))
    assertEquals("12:07 PM", PrayerTimeCalculator.formatMinutes(nov1.dhuhrMinutes, false))
    assertEquals("3:56 PM", PrayerTimeCalculator.formatMinutes(nov1.asrMinutes, false))
    assertEquals("5:38 PM", PrayerTimeCalculator.formatMinutes(nov1.maghribMinutes, false))
    assertEquals("6:53 PM", PrayerTimeCalculator.formatMinutes(nov1.ishaMinutes, false))

    val nov25 =
      PrayerTimeCalculator.calculateDay(
        year = 2026,
        month = 11,
        day = 25,
        latitude = rajanpur.latitude,
        longitude = rajanpur.longitude,
        timeZoneId = rajanpur.timeZoneId,
        method = profile.calculationMethod,
        asrMethod = profile.asrMethod,
        highLatitudeMethod = profile.highLatitudeMethod,
      )
    assertEquals("5:27 AM", PrayerTimeCalculator.formatMinutes(nov25.fajrMinutes, false))
    assertEquals("6:50 AM", PrayerTimeCalculator.formatMinutes(nov25.sunriseMinutes, false))
    assertEquals("3:44 PM", PrayerTimeCalculator.formatMinutes(nov25.asrMinutes, false))
    assertEquals("5:26 PM", PrayerTimeCalculator.formatMinutes(nov25.maghribMinutes, false))
    assertEquals("6:44 PM", PrayerTimeCalculator.formatMinutes(nov25.ishaMinutes, false))
  }

  @Test
  fun `jamat defaults are 15m after start except maghrib exact and active window detects remaining time`() {
    val settings = com.example.model.PrayerSettings()
    assertEquals(15, settings.jamatFor(com.example.model.PrayerType.FAJR).offsetMinutes)
    assertEquals(15, settings.jamatFor(com.example.model.PrayerType.DHUHR).offsetMinutes)
    assertEquals(15, settings.jamatFor(com.example.model.PrayerType.ASR).offsetMinutes)
    assertEquals(0, settings.jamatFor(com.example.model.PrayerType.MAGHRIB).offsetMinutes)
    assertEquals(15, settings.jamatFor(com.example.model.PrayerType.ISHA).offsetMinutes)

    val schedule =
      PrayerTimeCalculator.calculateDay(
        year = 2026,
        month = 11,
        day = 24,
        latitude = settings.location.latitude,
        longitude = settings.location.longitude,
        timeZoneId = settings.location.timeZoneId,
        method = settings.calculationMethod,
        asrMethod = settings.asrMethod,
        highLatitudeMethod = settings.highLatitudeMethod,
      )
    val tomorrow =
      PrayerTimeCalculator.calculateDay(
        year = 2026,
        month = 11,
        day = 25,
        latitude = settings.location.latitude,
        longitude = settings.location.longitude,
        timeZoneId = settings.location.timeZoneId,
        method = settings.calculationMethod,
        asrMethod = settings.asrMethod,
        highLatitudeMethod = settings.highLatitudeMethod,
      )
    val tz = java.util.TimeZone.getTimeZone(settings.location.timeZoneId)
    val asrStart = PrayerTimeCalculator.prayerEpochMillis(schedule, com.example.model.PrayerType.ASR, tz)
    val fiveMinutesIntoAsr = asrStart + 5 * 60_000L

    val jamatInfo =
      PrayerTimeCalculator.findActiveOrNextJamat(
        nowMillis = fiveMinutesIntoAsr,
        todaySchedule = schedule,
        tomorrowSchedule = tomorrow,
        settings = settings,
      )
    assertEquals(com.example.model.PrayerType.ASR, jamatInfo.prayerType)
    assertEquals(true, jamatInfo.isInActiveJamatWindow)
    assertEquals(10 * 60_000L, jamatInfo.jamatEpochMillis - fiveMinutesIntoAsr)
  }

  @Test
  fun `location based hijri uses regional method and adjustment`() {
    val makkah = com.example.model.SavedLocation()
    val makkahProfile = com.example.domain.LocationMethodResolver.resolveForLocation(makkah)
    assertEquals(com.example.domain.HijriCalendarAuthority.UAQ, makkahProfile.hijriAuthority)
    assertEquals(0, makkahProfile.hijriDayAdjustment)

    val rajanpur =
      com.example.model.SavedLocation(
        latitude = 29.1036,
        longitude = 70.3297,
        cityName = "Rajanpur",
        countryName = "Pakistan",
        timeZoneId = "Asia/Karachi",
      )
    val rajanpurProfile = com.example.domain.LocationMethodResolver.resolveForLocation(rajanpur)
    assertEquals(com.example.domain.HijriCalendarAuthority.SOUTH_ASIA, rajanpurProfile.hijriAuthority)
    assertEquals(0, rajanpurProfile.hijriDayAdjustment)

    val timingsJson =
      """
      {
        "code": 200,
        "status": "OK",
        "data": {
          "timings": { "Fajr": "05:27" },
          "date": {
            "hijri": {
              "day": "14",
              "month": { "number": 6, "en": "Jumada al-Akhirah", "ar": "جمادى الآخرة" },
              "year": "1448",
              "designation": { "abbreviated": "AH" }
            }
          }
        }
      }
      """.trimIndent()
    val parsedTimings =
      com.example.data.HijriDateHelper.parseAlAdhanResponse(
        dateKey = "2026-11-24",
        jsonBody = timingsJson,
        locationKey = "v3|pakistan|Asia/Karachi|SOUTH_ASIA|0",
        regionLabel = "Pakistan / South Asia",
      )
    assertEquals("14 Jumada al-Thani / Jamadi-us-Sani 1448 AH", parsedTimings?.formattedDate)
    assertEquals("جمادى الآخرة / جمادی الثانی", parsedTimings?.arabicMonth)
    assertEquals("Pakistan / South Asia", parsedTimings?.regionLabel)
  }

  @Test
  fun `offline hijri date returns accurate umm al-qura month and day`() {
    assertEquals("14 Jumada al-Thani / Jamadi-us-Sani 1448 AH", PrayerTimeCalculator.formatHijriDate(2026, 11, 24, 0))
    assertEquals("13 Jumada al-Thani / Jamadi-us-Sani 1448 AH", PrayerTimeCalculator.formatHijriDate(2026, 11, 24, -1))
    assertEquals("15 Jumada al-Thani / Jamadi-us-Sani 1448 AH", PrayerTimeCalculator.formatHijriDate(2026, 11, 25, 0))
    assertEquals("جمادى الآخرة / جمادی الثانی", PrayerTimeCalculator.formatHijriArabicMonth(2026, 11, 24, 0))
  }

  @Test
  fun `bikrami desi date matches standard punjabi solar calendar`() {
    val nov24 = PrayerTimeCalculator.calculateBikramiDate(2026, 11, 24)
    assertEquals("11 Maghar 2083 BK", nov24.formatted)
    assertEquals("مگھر", nov24.monthUrdu)

    val chet1 = PrayerTimeCalculator.calculateBikramiDate(2026, 3, 14)
    assertEquals("1 Chet 2083 BK", chet1.formatted)

    val jan5 = PrayerTimeCalculator.calculateBikramiDate(2026, 1, 5)
    assertEquals("23 Poh 2082 BK", jan5.formatted)
  }

  @Test
  fun `parses online daily hadith json and rotates deterministically`() {
    val json =
      """
      {
        "metadata": { "name": "Forty Hadith of an-Nawawi" },
        "hadiths": [
          {
            "hadithnumber": 1,
            "text": "Actions are (judged) by motives (niyyah), so each man will have what he intended."
          }
        ]
      }
      """.trimIndent()
    val parsed = com.example.data.DailyHadithHelper.parseHadithJson("2026-11-24", json)
    assertEquals(true, parsed?.isFromWeb)
    assertEquals("Forty Hadith of an-Nawawi #1", parsed?.reference)
    assertTrue(parsed?.text?.contains("motives") == true)

    val day1 = com.example.data.DailyHadithHelper.fallbackHadithForDate("2026-11-24")
    val day2 = com.example.data.DailyHadithHelper.fallbackHadithForDate("2026-11-25")
    assertTrue(day1.text != day2.text || day1.reference != day2.reference)
  }

  @Test
  fun `supports english arabic urdu and hindi hadiths`() {
    val arJson =
      """
      {
        "metadata": { "name": "Forty Hadith of an-Nawawi" },
        "hadiths": [
          {
            "hadithnumber": 1,
            "text": "إِنَّمَا الأَعْمَالُ بِالنِّيَّاتِ"
          }
        ]
      }
      """.trimIndent()
    val parsedAr =
      com.example.data.DailyHadithHelper.parseHadithJson(
        "2026-11-24",
        arJson,
        com.example.model.HadithLanguage.ARABIC,
      )
    assertEquals(com.example.model.HadithLanguage.ARABIC, parsedAr?.language)
    assertEquals("الأربعون النووية #1", parsedAr?.reference)

    val urJson =
      """
      {
        "metadata": { "name": "Sahih al Bukhari" },
        "hadiths": [
          {
            "hadithnumber": 1,
            "text": "اعمال کا دارومدار نیتوں پر ہے"
          }
        ]
      }
      """.trimIndent()
    val parsedUr =
      com.example.data.DailyHadithHelper.parseHadithJson(
        "2026-11-24",
        urJson,
        com.example.model.HadithLanguage.URDU,
      )
    assertEquals(com.example.model.HadithLanguage.URDU, parsedUr?.language)
    assertEquals("صحیح البخاری #1", parsedUr?.reference)

    val translateJson =
      """[[["सभी कर्म नीयत पर निर्भर करते हैं।","Actions are judged by intentions.",null,null,1]],null,"en"]"""
    val hindiText = com.example.data.DailyHadithHelper.parseGoogleTranslateHindi(translateJson)
    assertEquals("सभी कर्म नीयत पर निर्भर करते हैं।", hindiText)

    com.example.model.HadithLanguage.entries.forEach { lang ->
      val fallback = com.example.data.DailyHadithHelper.fallbackHadithForDate("2026-11-24", lang)
      assertEquals(lang, fallback.language)
      assertTrue(fallback.text.isNotBlank())
      assertTrue(fallback.reference.isNotBlank())
    }
  }

  @Test
  fun `same hadith index is returned across all languages and changes on refresh`() {
    val dateKey = "2026-11-24"
    val en0 = com.example.data.DailyHadithHelper.getSynchronizedHadith(dateKey, com.example.model.HadithLanguage.ENGLISH, 0)
    val ar0 = com.example.data.DailyHadithHelper.getSynchronizedHadith(dateKey, com.example.model.HadithLanguage.ARABIC, 0)
    val ur0 = com.example.data.DailyHadithHelper.getSynchronizedHadith(dateKey, com.example.model.HadithLanguage.URDU, 0)
    val hi0 = com.example.data.DailyHadithHelper.getSynchronizedHadith(dateKey, com.example.model.HadithLanguage.HINDI, 0)

    assertEquals(en0.hadithIndex, ar0.hadithIndex)
    assertEquals(en0.hadithIndex, ur0.hadithIndex)
    assertEquals(en0.hadithIndex, hi0.hadithIndex)

    // Refreshing with offset 1 selects the next Hadith across all languages
    val en1 = com.example.data.DailyHadithHelper.getSynchronizedHadith(dateKey, com.example.model.HadithLanguage.ENGLISH, 1)
    val ar1 = com.example.data.DailyHadithHelper.getSynchronizedHadith(dateKey, com.example.model.HadithLanguage.ARABIC, 1)
    val ur1 = com.example.data.DailyHadithHelper.getSynchronizedHadith(dateKey, com.example.model.HadithLanguage.URDU, 1)
    val hi1 = com.example.data.DailyHadithHelper.getSynchronizedHadith(dateKey, com.example.model.HadithLanguage.HINDI, 1)

    assertTrue(en0.hadithIndex != en1.hadithIndex)
    assertTrue(en0.text != en1.text)
    assertEquals(en1.hadithIndex, ar1.hadithIndex)
    assertEquals(en1.hadithIndex, ur1.hadithIndex)
    assertEquals(en1.hadithIndex, hi1.hadithIndex)
  }

  @Test
  fun `friday uses jumuah jamat config for dhuhr congregation`() {
    val settings = com.example.model.PrayerSettings()
    val tz = java.util.TimeZone.getTimeZone("Asia/Karachi")
    // 2026-11-27 is a Friday
    assertEquals(true, PrayerTimeCalculator.isFriday(2026, 11, 27, tz))
    assertEquals(false, PrayerTimeCalculator.isFriday(2026, 11, 24, tz))

    val fridayDhuhrJamat = settings.effectiveJamatFor(com.example.model.PrayerType.DHUHR, isFriday = true)
    assertEquals(true, fridayDhuhrJamat.useFixedTime)
    assertEquals(13, fridayDhuhrJamat.fixedHour)
    assertEquals(30, fridayDhuhrJamat.fixedMinute)

    val weekdayDhuhrJamat = settings.effectiveJamatFor(com.example.model.PrayerType.DHUHR, isFriday = false)
    assertEquals(false, weekdayDhuhrJamat.useFixedTime)
    assertEquals(15, weekdayDhuhrJamat.offsetMinutes)
  }

  @Test
  fun `fajr is current before sunrise only and clears as soon as sunrise starts`() {
    val tzId = "Asia/Karachi"
    val tz = java.util.TimeZone.getTimeZone(tzId)
    val schedule =
      PrayerTimeCalculator.calculateDay(
        year = 2026,
        month = 11,
        day = 26,
        latitude = 29.1036,
        longitude = 70.3297,
        timeZoneId = tzId,
        method = CalculationMethod.KARACHI,
        asrMethod = AsrJuristicMethod.HANAFI,
        highLatitudeMethod = HighLatitudeMethod.ANGLE_BASED,
      )
    val fajrMillis = PrayerTimeCalculator.prayerEpochMillis(schedule, com.example.model.PrayerType.FAJR, tz)
    val sunriseMillis = PrayerTimeCalculator.prayerEpochMillis(schedule, com.example.model.PrayerType.SUNRISE, tz)
    val dhuhrMillis = PrayerTimeCalculator.prayerEpochMillis(schedule, com.example.model.PrayerType.DHUHR, tz)

    // Before Fajr -> Isha
    assertEquals(
      com.example.model.PrayerType.ISHA,
      PrayerTimeCalculator.findCurrentPrayer(fajrMillis - 60_000L, schedule, tzId),
    )
    // At Fajr start -> Fajr
    assertEquals(
      com.example.model.PrayerType.FAJR,
      PrayerTimeCalculator.findCurrentPrayer(fajrMillis, schedule, tzId),
    )
    // 1 second before Sunrise -> still Fajr
    assertEquals(
      com.example.model.PrayerType.FAJR,
      PrayerTimeCalculator.findCurrentPrayer(sunriseMillis - 1_000L, schedule, tzId),
    )
    // Exact moment Sunrise starts -> null (Fajr no longer current)
    assertEquals(
      null,
      PrayerTimeCalculator.findCurrentPrayer(sunriseMillis, schedule, tzId),
    )
    // Mid-morning after Sunrise, before Dhuhr -> null
    assertEquals(
      null,
      PrayerTimeCalculator.findCurrentPrayer(sunriseMillis + 60 * 60_000L, schedule, tzId),
    )
    // At Dhuhr start -> Dhuhr
    assertEquals(
      com.example.model.PrayerType.DHUHR,
      PrayerTimeCalculator.findCurrentPrayer(dhuhrMillis, schedule, tzId),
    )
  }

  @Test
  fun `islamic hijri date transitions at maghrib time and stays continuous across midnight`() {
    val tzId = "Asia/Karachi"
    val tz = java.util.TimeZone.getTimeZone(tzId)
    val nov24 =
      PrayerTimeCalculator.calculateDay(
        year = 2026,
        month = 11,
        day = 24,
        latitude = 29.1036,
        longitude = 70.3297,
        timeZoneId = tzId,
        method = CalculationMethod.KARACHI,
        asrMethod = AsrJuristicMethod.HANAFI,
        highLatitudeMethod = HighLatitudeMethod.ANGLE_BASED,
      )
    val nov25 =
      PrayerTimeCalculator.calculateDay(
        year = 2026,
        month = 11,
        day = 25,
        latitude = 29.1036,
        longitude = 70.3297,
        timeZoneId = tzId,
        method = CalculationMethod.KARACHI,
        asrMethod = AsrJuristicMethod.HANAFI,
        highLatitudeMethod = HighLatitudeMethod.ANGLE_BASED,
      )

    val maghrib24Millis =
      PrayerTimeCalculator.prayerEpochMillis(nov24, com.example.model.PrayerType.MAGHRIB, tz)

    // 1 second before Maghrib on Nov 24 -> still Gregorian Nov 24 -> 14 Jumada al-Thani
    val beforeMaghribCal =
      PrayerTimeCalculator.effectiveHijriCalendar(maghrib24Millis - 1_000L, nov24, tzId)
    assertEquals(false, PrayerTimeCalculator.isAfterMaghrib(maghrib24Millis - 1_000L, nov24, tzId))
    assertEquals(24, beforeMaghribCal.get(java.util.Calendar.DAY_OF_MONTH))
    assertEquals(
      "14 Jumada al-Thani / Jamadi-us-Sani 1448 AH",
      PrayerTimeCalculator.formatHijriDate(
        beforeMaghribCal.get(java.util.Calendar.YEAR),
        beforeMaghribCal.get(java.util.Calendar.MONTH) + 1,
        beforeMaghribCal.get(java.util.Calendar.DAY_OF_MONTH),
      ),
    )

    // At Maghrib on Nov 24 -> advances to Nov 25 lookup -> 15 Jumada al-Thani
    val atMaghribCal = PrayerTimeCalculator.effectiveHijriCalendar(maghrib24Millis, nov24, tzId)
    assertEquals(true, PrayerTimeCalculator.isAfterMaghrib(maghrib24Millis, nov24, tzId))
    assertEquals(25, atMaghribCal.get(java.util.Calendar.DAY_OF_MONTH))
    assertEquals(
      "15 Jumada al-Thani / Jamadi-us-Sani 1448 AH",
      PrayerTimeCalculator.formatHijriDate(
        atMaghribCal.get(java.util.Calendar.YEAR),
        atMaghribCal.get(java.util.Calendar.MONTH) + 1,
        atMaghribCal.get(java.util.Calendar.DAY_OF_MONTH),
      ),
    )

    // 00:05 after midnight on Nov 25 (before Nov 25 Maghrib) -> stays on 15 Jumada al-Thani
    val afterMidnight25Millis =
      java.util.Calendar.getInstance(tz).apply {
        set(2026, java.util.Calendar.NOVEMBER, 25, 0, 5, 0)
        set(java.util.Calendar.MILLISECOND, 0)
      }.timeInMillis
    val afterMidnightCal =
      PrayerTimeCalculator.effectiveHijriCalendar(afterMidnight25Millis, nov25, tzId)
    assertEquals(false, PrayerTimeCalculator.isAfterMaghrib(afterMidnight25Millis, nov25, tzId))
    assertEquals(25, afterMidnightCal.get(java.util.Calendar.DAY_OF_MONTH))
    assertEquals(
      "15 Jumada al-Thani / Jamadi-us-Sani 1448 AH",
      PrayerTimeCalculator.formatHijriDate(
        afterMidnightCal.get(java.util.Calendar.YEAR),
        afterMidnightCal.get(java.util.Calendar.MONTH) + 1,
        afterMidnightCal.get(java.util.Calendar.DAY_OF_MONTH),
      ),
    )
  }

  @Test
  fun `parses monthly aladhan gToHCalendar json cleanly`() {
    val calendarJson =
      """
      {
        "code": 200,
        "status": "OK",
        "data": [
          {
            "hijri": {
              "day": "14",
              "month": { "number": 6, "en": "Jumada al-Akhirah", "ar": "جمادى الآخرة" },
              "year": "1448",
              "designation": { "abbreviated": "AH" }
            },
            "gregorian": {
              "date": "24-11-2026",
              "day": "24",
              "month": { "number": 11, "en": "November" },
              "year": "2026"
            }
          },
          {
            "hijri": {
              "day": "15",
              "month": { "number": 6, "en": "Jumada al-Akhirah", "ar": "جمادى الآخرة" },
              "year": "1448",
              "designation": { "abbreviated": "AH" }
            },
            "gregorian": {
              "date": "25-11-2026",
              "day": "25",
              "month": { "number": 11, "en": "November" },
              "year": "2026"
            }
          }
        ]
      }
      """.trimIndent()

    val parsed = com.example.data.HijriDateHelper.parseAlAdhanCalendarResponse(calendarJson)
    assertEquals(2, parsed.size)
    assertEquals(14, parsed["2026-11-24"]?.day)
    assertEquals(6, parsed["2026-11-24"]?.monthNumber)
    assertEquals(1448, parsed["2026-11-24"]?.year)
    assertEquals(15, parsed["2026-11-25"]?.day)
  }

  @Test
  fun `end times map to subsequent prayer boundaries and fajr end reminder defaults to 15 min`() {
    val today =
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
    val tomorrow =
      PrayerTimeCalculator.calculateDay(
        year = 2026,
        month = 11,
        day = 25,
        latitude = 21.4225,
        longitude = 39.8262,
        timeZoneId = "Asia/Riyadh",
        method = CalculationMethod.MAKKAH,
        asrMethod = AsrJuristicMethod.STANDARD,
        highLatitudeMethod = HighLatitudeMethod.ANGLE_BASED,
      )

    assertEquals(
      today.sunriseMinutes,
      PrayerTimeCalculator.endMinutesFor(today, com.example.model.PrayerType.FAJR, tomorrow)!!,
      0.001,
    )
    assertEquals(
      null,
      PrayerTimeCalculator.endMinutesFor(today, com.example.model.PrayerType.SUNRISE, tomorrow),
    )
    assertEquals(
      today.asrMinutes,
      PrayerTimeCalculator.endMinutesFor(today, com.example.model.PrayerType.DHUHR, tomorrow)!!,
      0.001,
    )
    assertEquals(
      today.maghribMinutes,
      PrayerTimeCalculator.endMinutesFor(today, com.example.model.PrayerType.ASR, tomorrow)!!,
      0.001,
    )
    assertEquals(
      today.ishaMinutes,
      PrayerTimeCalculator.endMinutesFor(today, com.example.model.PrayerType.MAGHRIB, tomorrow)!!,
      0.001,
    )
    assertEquals(
      tomorrow.fajrMinutes,
      PrayerTimeCalculator.endMinutesFor(today, com.example.model.PrayerType.ISHA, tomorrow)!!,
      0.001,
    )

    val tz = java.util.TimeZone.getTimeZone("Asia/Riyadh")
    val fajrEndEpoch =
      PrayerTimeCalculator.prayerEndEpochMillis(today, com.example.model.PrayerType.FAJR, tz, tomorrow)
    val sunriseEpoch = PrayerTimeCalculator.prayerEpochMillis(today, com.example.model.PrayerType.SUNRISE, tz)
    assertEquals(sunriseEpoch, fajrEndEpoch)

    val ishaEndEpoch =
      PrayerTimeCalculator.prayerEndEpochMillis(today, com.example.model.PrayerType.ISHA, tz, tomorrow)
    val tomorrowFajrEpoch =
      PrayerTimeCalculator.prayerEpochMillis(tomorrow, com.example.model.PrayerType.FAJR, tz)
    assertEquals(tomorrowFajrEpoch, ishaEndEpoch)

    val defaults = com.example.model.PrayerSettings()
    assertEquals(true, defaults.fajrEndReminderEnabled)
    assertEquals(15, defaults.fajrEndReminderMinutesBefore)
  }

  @Test
  fun `parses r2 version json and compares newer builds accurately`() {
    val json =
      """
      {
        "version": "1.2.0",
        "build": 5,
        "playStoreUrl": "https://play.google.com/store/apps/details?id=com.timing.prayer",
        "forceUpdate": false,
        "whatsNew": [
          "Added R2 update check",
          "Added Pakistan Hijri anchor"
        ],
        "pakistanHijri": {
          "gregorianStartDate": "2026-12-10",
          "hijriYear": 1448,
          "hijriMonth": 7,
          "hijriDay": 1,
          "hijriMonthName": "Rajab",
          "updatedAt": "2026-12-10T00:00:00Z"
        }
      }
      """.trimIndent()

    val parsed = com.example.data.RemoteVersionConfigHelper.parseVersionJson(json)
    assertTrue(parsed != null)
    assertEquals("1.2.0", parsed!!.version)
    assertEquals(5, parsed.build)
    assertEquals(2, parsed.whatsNew.size)
    assertEquals("2026-12-10", parsed.pakistanHijri?.gregorianStartDate)
    assertEquals(7, parsed.pakistanHijri?.hijriMonth)
    assertEquals(1, parsed.pakistanHijri?.hijriDay)

    assertEquals(
      true,
      com.example.data.RemoteVersionConfigHelper.isNewerVersion(parsed, installedBuild = 4, installedVersion = "1.2.0"),
    )
    assertEquals(
      false,
      com.example.data.RemoteVersionConfigHelper.isNewerVersion(parsed, installedBuild = 5, installedVersion = "1.2.0"),
    )
    assertEquals(
      false,
      com.example.data.RemoteVersionConfigHelper.isNewerVersion(parsed, installedBuild = 6, installedVersion = "1.0.0"),
    )
    assertEquals(
      true,
      com.example.data.RemoteVersionConfigHelper.isNewerVersion(parsed, installedBuild = 5, installedVersion = "1.1.9"),
    )
  }

  @Test
  fun `pakistan hijri anchor advances from 1st of month and preserves manual user override`() {
    val anchor =
      com.example.data.PakistanHijriAnchor(
        gregorianStartDate = "2026-12-10",
        hijriYear = 1448,
        hijriMonth = 7,
        hijriDay = 1,
        hijriMonthName = "Rajab",
      )

    val day1 = com.example.data.RemoteVersionConfigHelper.resolvePakistanHijriDate(2026, 12, 10, anchor)
    assertEquals(1, day1?.hijriDay)
    assertEquals(7, day1?.hijriMonthNumber)
    assertEquals(1448, day1?.hijriYear)
    assertEquals("1 Rajab 1448 AH", day1?.formattedDate)

    val day15 = com.example.data.RemoteVersionConfigHelper.resolvePakistanHijriDate(2026, 12, 24, anchor)
    assertEquals(15, day15?.hijriDay)
    assertEquals(7, day15?.hijriMonthNumber)

    // 29 days later -> 30 Rajab or 1 Sha'ban depending on aligned lunar month length
    val day30 = com.example.data.RemoteVersionConfigHelper.resolvePakistanHijriDate(2027, 1, 8, anchor)
    assertTrue(day30 != null)
    assertTrue(
      (day30!!.hijriMonthNumber == 7 && day30.hijriDay == 30) ||
        (day30.hijriMonthNumber == 8 && day30.hijriDay == 1),
    )

    // Day after -> strictly advances by 1 lunar day
    val nextDay = com.example.data.RemoteVersionConfigHelper.resolvePakistanHijriDate(2027, 1, 9, anchor)
    assertTrue(nextDay != null)
    assertEquals(8, nextDay!!.hijriMonthNumber)

    val pakistan =
      com.example.model.SavedLocation(
        latitude = 29.1036,
        longitude = 70.3297,
        cityName = "Rajanpur",
        countryName = "Pakistan",
        timeZoneId = "Asia/Karachi",
      )
    val makkah = com.example.model.SavedLocation()

    assertEquals(
      true,
      com.example.data.RemoteVersionConfigHelper.shouldApplyPakistanAnchor(pakistan, autoHijriByLocation = true),
    )
    assertEquals(
      false,
      com.example.data.RemoteVersionConfigHelper.shouldApplyPakistanAnchor(pakistan, autoHijriByLocation = false),
    )
    assertEquals(
      false,
      com.example.data.RemoteVersionConfigHelper.shouldApplyPakistanAnchor(makkah, autoHijriByLocation = true),
    )
  }

  @Test
  fun `fajr end window stays visible in negative countdown up to -20_00 and hides after`() {
    val today =
      PrayerTimeCalculator.calculateDay(
        year = 2026,
        month = 12,
        day = 22,
        latitude = 21.3891,
        longitude = 39.8579,
        timeZoneId = "Asia/Riyadh",
        method = com.example.model.CalculationMethod.MAKKAH,
        asrMethod = com.example.model.AsrJuristicMethod.STANDARD,
        highLatitudeMethod = com.example.model.HighLatitudeMethod.ANGLE_BASED,
      )
    val tz = java.util.TimeZone.getTimeZone("Asia/Riyadh")
    val fajrMillis = PrayerTimeCalculator.prayerEpochMillis(today, com.example.model.PrayerType.FAJR, tz)
    val sunriseMillis = PrayerTimeCalculator.prayerEpochMillis(today, com.example.model.PrayerType.SUNRISE, tz)

    val beforeFajr =
      PrayerTimeCalculator.calculateFajrEndWindowState(
        nowMillis = fajrMillis - 60_000L,
        todaySchedule = today,
        timeZoneId = "Asia/Riyadh",
        use24HourFormat = false,
      )
    assertEquals(false, beforeFajr.isVisible)

    val duringFajr =
      PrayerTimeCalculator.calculateFajrEndWindowState(
        nowMillis = sunriseMillis - 5 * 60_000L,
        todaySchedule = today,
        timeZoneId = "Asia/Riyadh",
        use24HourFormat = false,
      )
    assertEquals(true, duringFajr.isVisible)
    assertEquals(false, duringFajr.isAfterSunrise)
    assertEquals("00:05:00", PrayerTimeCalculator.formatSignedCountdown(duringFajr.signedRemainingMillis))

    val tenMinAfterSunrise =
      PrayerTimeCalculator.calculateFajrEndWindowState(
        nowMillis = sunriseMillis + 10 * 60_000L,
        todaySchedule = today,
        timeZoneId = "Asia/Riyadh",
        use24HourFormat = false,
      )
    assertEquals(true, tenMinAfterSunrise.isVisible)
    assertEquals(true, tenMinAfterSunrise.isAfterSunrise)
    assertEquals("-10:00", PrayerTimeCalculator.formatSignedCountdown(tenMinAfterSunrise.signedRemainingMillis))

    val rightBeforeCutoff =
      PrayerTimeCalculator.calculateFajrEndWindowState(
        nowMillis = sunriseMillis + 19 * 60_000L + 59_000L,
        todaySchedule = today,
        timeZoneId = "Asia/Riyadh",
        use24HourFormat = false,
      )
    assertEquals(true, rightBeforeCutoff.isVisible)
    assertEquals("-19:59", PrayerTimeCalculator.formatSignedCountdown(rightBeforeCutoff.signedRemainingMillis))

    val atCutoff =
      PrayerTimeCalculator.calculateFajrEndWindowState(
        nowMillis = sunriseMillis + 20 * 60_000L,
        todaySchedule = today,
        timeZoneId = "Asia/Riyadh",
        use24HourFormat = false,
      )
    assertEquals(false, atCutoff.isVisible)
  }

  @Test
  fun `prayer end reminder defaults enable fajr 15m and maghrib 30m while others start off`() {
    val settings = com.example.model.PrayerSettings()

    val fajr = settings.endReminderFor(com.example.model.PrayerType.FAJR)
    assertEquals(true, fajr.enabled)
    assertEquals(15, fajr.minutesBefore)

    val maghrib = settings.endReminderFor(com.example.model.PrayerType.MAGHRIB)
    assertEquals(true, maghrib.enabled)
    assertEquals(30, maghrib.minutesBefore)

    listOf(
      com.example.model.PrayerType.DHUHR,
      com.example.model.PrayerType.ASR,
      com.example.model.PrayerType.ISHA,
    ).forEach { prayer ->
      val cfg = settings.endReminderFor(prayer)
      assertEquals(false, cfg.enabled)
      assertEquals(15, cfg.minutesBefore)
    }

    assertEquals(true, settings.ishraqReminderEnabled)

    val requestCodes = com.example.model.PrayerType.entries.map { it.endNotificationRequestCode }.toSet()
    assertEquals(com.example.model.PrayerType.entries.size, requestCodes.size)
  }

  @Test
  fun `isha hanafi end calculates islamic midnight accurately and updates boundary label`() {
    assertEquals("Fajr", com.example.model.PrayerType.ISHA.endBoundaryLabel(ishaHanafiEnd = false))
    assertEquals(
      "Islamic Midnight",
      com.example.model.PrayerType.ISHA.endBoundaryLabel(ishaHanafiEnd = true),
    )

    // Case 1: Maghrib 17:00 (1020m), next Fajr 05:30 (330m) -> night 12h30m (750m) -> midnight 23:15 (1395m)
    val winterDay =
      com.example.model.DailyPrayerSchedule(
        year = 2026,
        month = 12,
        day = 22,
        hijriDateText = "",
        fajrMinutes = 330.0,
        sunriseMinutes = 420.0,
        dhuhrMinutes = 730.0,
        asrMinutes = 900.0,
        maghribMinutes = 1020.0,
        ishaMinutes = 1110.0,
      )
    val winterNext = winterDay.copy(day = 23, fajrMinutes = 330.0)
    assertEquals(
      1395.0,
      PrayerTimeCalculator.endMinutesFor(
        schedule = winterDay,
        prayer = com.example.model.PrayerType.ISHA,
        nextDaySchedule = winterNext,
        ishaHanafiEnd = true,
      )!!,
      0.001,
    )
    assertEquals(
      330.0,
      PrayerTimeCalculator.endMinutesFor(
        schedule = winterDay,
        prayer = com.example.model.PrayerType.ISHA,
        nextDaySchedule = winterNext,
        ishaHanafiEnd = false,
      )!!,
      0.001,
    )

    val tz = java.util.TimeZone.getTimeZone("UTC")
    val maghribEpoch =
      PrayerTimeCalculator.prayerEpochMillis(winterDay, com.example.model.PrayerType.MAGHRIB, tz)
    val nextFajrEpoch =
      PrayerTimeCalculator.prayerEpochMillis(winterNext, com.example.model.PrayerType.FAJR, tz)
    val expectedMidnightEpoch = maghribEpoch + (nextFajrEpoch - maghribEpoch) / 2L
    assertEquals(
      expectedMidnightEpoch,
      PrayerTimeCalculator.prayerEndEpochMillis(
        schedule = winterDay,
        prayer = com.example.model.PrayerType.ISHA,
        tz = tz,
        nextDaySchedule = winterNext,
        ishaHanafiEnd = true,
      ),
    )

    // Case 2: Short summer night wraps past midnight: Maghrib 21:00 (1260m), next Fajr 04:00 (240m) -> 00:30 (30m)
    val summerDay = winterDay.copy(month = 6, day = 21, maghribMinutes = 1260.0, ishaMinutes = 1350.0)
    val summerNext = summerDay.copy(day = 22, fajrMinutes = 240.0)
    assertEquals(
      30.0,
      PrayerTimeCalculator.endMinutesFor(
        schedule = summerDay,
        prayer = com.example.model.PrayerType.ISHA,
        nextDaySchedule = summerNext,
        ishaHanafiEnd = true,
      )!!,
      0.001,
    )

    // Case 3: Fall-back DST night in America/New_York (2026-11-01 clocks repeat 1 AM -> 13h night)
    // Maghrib 17:00 EDT to next Fajr 05:00 EST -> midpoint is 23:30 EDT (6h30m after Maghrib)
    val nyTz = java.util.TimeZone.getTimeZone("America/New_York")
    val dstDay =
      winterDay.copy(
        year = 2026,
        month = 10,
        day = 31,
        maghribMinutes = 17.0 * 60.0,
        ishaMinutes = 18.5 * 60.0,
      )
    val dstNext = dstDay.copy(month = 11, day = 1, fajrMinutes = 5.0 * 60.0)
    val dstMidnightEpoch =
      PrayerTimeCalculator.prayerEndEpochMillis(
        schedule = dstDay,
        prayer = com.example.model.PrayerType.ISHA,
        tz = nyTz,
        nextDaySchedule = dstNext,
        ishaHanafiEnd = true,
      )!!
    assertEquals("11:30 PM", PrayerTimeCalculator.formatEpochTime(dstMidnightEpoch, nyTz, use24HourFormat = false))
    assertEquals("23:30", PrayerTimeCalculator.formatEpochTime(dstMidnightEpoch, nyTz, use24HourFormat = true))

    // Rounding rollover: 23:59:30 UTC rounds to 00:00
    val nearMidnight =
      java.util.Calendar.getInstance(tz).apply {
        set(2026, java.util.Calendar.DECEMBER, 22, 23, 59, 30)
        set(java.util.Calendar.MILLISECOND, 0)
      }.timeInMillis
    assertEquals("00:00", PrayerTimeCalculator.formatEpochTime(nearMidnight, tz, use24HourFormat = true))
  }

  @Test
  fun `resolveActiveIshaEndEpochMillis chooses yesterday night before today fajr and tonight afterward`() {
    val tz = java.util.TimeZone.getTimeZone("UTC")
    val yesterday =
      com.example.model.DailyPrayerSchedule(
        year = 2026,
        month = 6,
        day = 21,
        hijriDateText = "",
        fajrMinutes = 240.0,
        sunriseMinutes = 330.0,
        dhuhrMinutes = 720.0,
        asrMinutes = 960.0,
        maghribMinutes = 1260.0, // 21:00
        ishaMinutes = 1350.0,
      )
    val today = yesterday.copy(day = 22, fajrMinutes = 242.0) // 04:02
    val tomorrow = yesterday.copy(day = 23, fajrMinutes = 244.0) // 04:04

    // At 00:15 on June 22 (before 04:02 Fajr), Hanafi midnight is midpoint of June 21 21:00 -> June 22 04:02 = 00:31 on June 22
    val postMidnightBeforeFajr =
      java.util.Calendar.getInstance(tz).apply {
        set(2026, java.util.Calendar.JUNE, 22, 0, 15, 0)
        set(java.util.Calendar.MILLISECOND, 0)
      }.timeInMillis
    val activeHanafiPostMidnight =
      PrayerTimeCalculator.resolveActiveIshaEndEpochMillis(
        nowMillis = postMidnightBeforeFajr,
        yesterdaySchedule = yesterday,
        todaySchedule = today,
        tomorrowSchedule = tomorrow,
        tz = tz,
        ishaHanafiEnd = true,
      )!!
    assertEquals("00:31", PrayerTimeCalculator.formatEpochTime(activeHanafiPostMidnight, tz, use24HourFormat = true))

    // Standard mode at 00:15 on June 22 ends at today's Fajr (04:02)
    val activeStandardPostMidnight =
      PrayerTimeCalculator.resolveActiveIshaEndEpochMillis(
        nowMillis = postMidnightBeforeFajr,
        yesterdaySchedule = yesterday,
        todaySchedule = today,
        tomorrowSchedule = tomorrow,
        tz = tz,
        ishaHanafiEnd = false,
      )!!
    assertEquals("04:02", PrayerTimeCalculator.formatEpochTime(activeStandardPostMidnight, tz, use24HourFormat = true))

    // At 23:00 on June 22 (after today's Fajr), Hanafi midnight resolves tonight's span (midpoint of June 22 21:00 -> June 23 04:04 = 00:32 on June 23)
    val tonightLate =
      java.util.Calendar.getInstance(tz).apply {
        set(2026, java.util.Calendar.JUNE, 22, 23, 0, 0)
        set(java.util.Calendar.MILLISECOND, 0)
      }.timeInMillis
    val activeHanafiTonight =
      PrayerTimeCalculator.resolveActiveIshaEndEpochMillis(
        nowMillis = tonightLate,
        yesterdaySchedule = yesterday,
        todaySchedule = today,
        tomorrowSchedule = tomorrow,
        tz = tz,
        ishaHanafiEnd = true,
      )!!
    assertEquals("00:32", PrayerTimeCalculator.formatEpochTime(activeHanafiTonight, tz, use24HourFormat = true))
  }
}


