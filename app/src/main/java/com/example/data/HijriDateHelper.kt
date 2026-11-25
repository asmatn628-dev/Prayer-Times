package com.example.data

import com.example.domain.HijriCalendarAuthority
import com.example.domain.LocationMethodResolver
import com.example.domain.PrayerTimeCalculator
import com.example.model.SavedLocation
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class HijriDateResult(
  val dateKey: String,
  val locationKey: String = "",
  val formattedDate: String,
  val arabicMonth: String = "",
  val regionLabel: String = "",
  val isFromWeb: Boolean = false,
)

class HijriDateHelper {
  suspend fun fetchHijriDateForLocation(
    year: Int,
    month: Int,
    day: Int,
    location: SavedLocation,
    authority: HijriCalendarAuthority? = null,
    adjustmentDays: Int? = null,
  ): HijriDateResult =
    withContext(Dispatchers.IO) {
      val resolved = LocationMethodResolver.resolveForLocation(location)
      val effectiveAuthority = authority ?: resolved.hijriAuthority
      val effectiveAdjustment = adjustmentDays ?: resolved.hijriDayAdjustment
      val dateKey = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

      // Shift Gregorian lookup date by regional moon-sighting offset so we preserve true 29/30-day
      // astronomical month lengths from UAQ/HJCoSA/DIYANET instead of fixed tabular MATHEMATICAL.
      val shiftedCal =
        Calendar.getInstance().apply {
          set(Calendar.YEAR, year)
          set(Calendar.MONTH, month - 1)
          set(Calendar.DAY_OF_MONTH, day)
          set(Calendar.HOUR_OF_DAY, 12)
          if (effectiveAdjustment != 0) {
            add(Calendar.DAY_OF_MONTH, effectiveAdjustment)
          }
        }
      val apiDate =
        String.format(
          Locale.US,
          "%02d-%02d-%04d",
          shiftedCal.get(Calendar.DAY_OF_MONTH),
          shiftedCal.get(Calendar.MONTH) + 1,
          shiftedCal.get(Calendar.YEAR),
        )

      val locKey = buildLocationKey(location, effectiveAuthority, effectiveAdjustment)
      val regionLabel =
        if (effectiveAdjustment != 0) {
          val sign = if (effectiveAdjustment > 0) "+" else ""
          "${effectiveAuthority.displayName} (${sign}${effectiveAdjustment}d)"
        } else {
          effectiveAuthority.displayName
        }

      val webResult =
        try {
          val queryUrl =
            "https://api.aladhan.com/v1/gToH/$apiDate?calendarMethod=${effectiveAuthority.apiParam}"
          val url = URL(queryUrl)
          val conn =
            (url.openConnection() as HttpURLConnection).apply {
              requestMethod = "GET"
              connectTimeout = 4_000
              readTimeout = 4_000
              setRequestProperty("Accept", "application/json")
            }
          try {
            if (conn.responseCode == HttpURLConnection.HTTP_OK) {
              val body = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
              parseAlAdhanResponse(
                dateKey = dateKey,
                locationKey = locKey,
                regionLabel = regionLabel,
                jsonBody = body,
              )
            } else {
              null
            }
          } finally {
            conn.disconnect()
          }
        } catch (_: Throwable) {
          null
        }

      webResult
        ?: HijriDateResult(
          dateKey = dateKey,
          locationKey = locKey,
          formattedDate = PrayerTimeCalculator.formatHijriDate(year, month, day, effectiveAdjustment),
          arabicMonth = PrayerTimeCalculator.formatHijriArabicMonth(year, month, day, effectiveAdjustment),
          regionLabel = regionLabel,
          isFromWeb = false,
        )
    }

  companion object {
    fun buildLocationKey(
      location: SavedLocation,
      authority: HijriCalendarAuthority,
      adjustmentDays: Int,
    ): String =
      String.format(
        Locale.US,
        "v3|%s|%s|%s|%d",
        location.countryName.lowercase(Locale.US),
        location.timeZoneId,
        authority.name,
        adjustmentDays,
      )

    internal fun parseAlAdhanResponse(
      dateKey: String,
      jsonBody: String,
      locationKey: String = "",
      regionLabel: String = "",
    ): HijriDateResult? {
      return try {
        val root = MiniJsonParser(jsonBody).parseValue() as? Map<*, *> ?: return null
        val code = (root["code"] as? Number)?.toInt() ?: -1
        if (code != 200) return null
        val data = root["data"] as? Map<*, *> ?: return null
        // Supports both /v1/timings (data.date.hijri) and /v1/gToH (data.hijri)
        val hijri =
          (data["hijri"] as? Map<*, *>)
            ?: ((data["date"] as? Map<*, *>)?.get("hijri") as? Map<*, *>)
            ?: return null
        val rawDay = hijri["day"]?.toString() ?: return null
        val hDay = rawDay.toIntOrNull()?.toString() ?: rawDay
        val monthObj = hijri["month"] as? Map<*, *> ?: return null
        val monthNumber = (monthObj["number"] as? Number)?.toInt() ?: 0
        val rawMonthEn = monthObj["en"]?.toString() ?: return null
        val rawMonthAr = monthObj["ar"]?.toString() ?: ""
        val monthEn = PrayerTimeCalculator.hijriMonthDisplayByNumber(monthNumber, rawMonthEn)
        val monthAr = PrayerTimeCalculator.hijriArabicUrduByNumber(monthNumber, rawMonthAr)
        val hYear = hijri["year"]?.toString() ?: return null
        val designation = hijri["designation"] as? Map<*, *>
        val abbr = designation?.get("abbreviated")?.toString() ?: "AH"

        HijriDateResult(
          dateKey = dateKey,
          locationKey = locationKey,
          formattedDate = "$hDay $monthEn $hYear $abbr",
          arabicMonth = monthAr,
          regionLabel = regionLabel,
          isFromWeb = true,
        )
      } catch (_: Throwable) {
        null
      }
    }
  }
}

internal class MiniJsonParser(private val src: String) {
  private var pos = 0

  fun parseValue(): Any? {
    skipWs()
    if (pos >= src.length) return null
    return when (val ch = src[pos]) {
      '{' -> parseObject()
      '[' -> parseArray()
      '"' -> parseString()
      't', 'f' -> parseBoolean()
      'n' -> parseNull()
      '-', in '0'..'9' -> parseNumber()
      else -> throw IllegalArgumentException("Unexpected char $ch at $pos")
    }
  }

  private fun parseObject(): Map<String, Any?> {
    pos++ // '{'
    val map = LinkedHashMap<String, Any?>()
    skipWs()
    if (pos < src.length && src[pos] == '}') {
      pos++
      return map
    }
    while (pos < src.length) {
      skipWs()
      val key = parseString()
      skipWs()
      if (pos < src.length && src[pos] == ':') pos++
      val value = parseValue()
      map[key] = value
      skipWs()
      if (pos < src.length && src[pos] == ',') {
        pos++
      } else if (pos < src.length && src[pos] == '}') {
        pos++
        break
      } else {
        break
      }
    }
    return map
  }

  private fun parseArray(): List<Any?> {
    pos++ // '['
    val list = ArrayList<Any?>()
    skipWs()
    if (pos < src.length && src[pos] == ']') {
      pos++
      return list
    }
    while (pos < src.length) {
      list.add(parseValue())
      skipWs()
      if (pos < src.length && src[pos] == ',') {
        pos++
      } else if (pos < src.length && src[pos] == ']') {
        pos++
        break
      } else {
        break
      }
    }
    return list
  }

  private fun parseString(): String {
    pos++ // '"'
    val sb = StringBuilder()
    while (pos < src.length) {
      val ch = src[pos++]
      when (ch) {
        '"' -> return sb.toString()
        '\\' -> {
          if (pos >= src.length) break
          when (val esc = src[pos++]) {
            '"', '\\', '/' -> sb.append(esc)
            'b' -> sb.append('\b')
            'f' -> sb.append('\u000C')
            'n' -> sb.append('\n')
            'r' -> sb.append('\r')
            't' -> sb.append('\t')
            'u' -> {
              if (pos + 4 <= src.length) {
                val hex = src.substring(pos, pos + 4)
                sb.append(hex.toInt(16).toChar())
                pos += 4
              }
            }
          }
        }
        else -> sb.append(ch)
      }
    }
    return sb.toString()
  }

  private fun parseNumber(): Number {
    val start = pos
    while (pos < src.length && (src[pos].isDigit() || src[pos] in "-+.eE")) {
      pos++
    }
    val raw = src.substring(start, pos)
    return if (raw.contains('.') || raw.contains('e', ignoreCase = true)) {
      raw.toDouble()
    } else {
      raw.toLong()
    }
  }

  private fun parseBoolean(): Boolean {
    return if (src.startsWith("true", pos)) {
      pos += 4
      true
    } else {
      pos += 5
      false
    }
  }

  private fun parseNull(): Any? {
    pos += 4
    return null
  }

  private fun skipWs() {
    while (pos < src.length && src[pos].isWhitespace()) pos++
  }
}
