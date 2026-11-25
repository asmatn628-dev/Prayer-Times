package com.example.data

import com.example.domain.PrayerTimeCalculator
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class HijriDateResult(
  val dateKey: String,
  val formattedDate: String,
  val arabicMonth: String = "",
  val isFromWeb: Boolean = false,
)

class HijriDateHelper {
  suspend fun fetchHijriDateForGregorian(year: Int, month: Int, day: Int): HijriDateResult =
    withContext(Dispatchers.IO) {
      val dateKey = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
      val apiDate = String.format(Locale.US, "%02d-%02d-%04d", day, month, year)

      val webResult =
        try {
          val url = URL("https://api.aladhan.com/v1/gToH/$apiDate?calendarMethod=UAQ")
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
              parseAlAdhanResponse(dateKey, body)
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
          formattedDate = PrayerTimeCalculator.formatHijriDate(year, month, day),
          arabicMonth = "",
          isFromWeb = false,
        )
    }

  companion object {
    internal fun parseAlAdhanResponse(dateKey: String, jsonBody: String): HijriDateResult? {
      return try {
        val root = MiniJsonParser(jsonBody).parseValue() as? Map<*, *> ?: return null
        val code = (root["code"] as? Number)?.toInt() ?: -1
        if (code != 200) return null
        val data = root["data"] as? Map<*, *> ?: return null
        val hijri = data["hijri"] as? Map<*, *> ?: return null
        val rawDay = hijri["day"]?.toString() ?: return null
        val hDay = rawDay.toIntOrNull()?.toString() ?: rawDay
        val monthObj = hijri["month"] as? Map<*, *> ?: return null
        val monthEn = monthObj["en"]?.toString() ?: return null
        val monthAr = monthObj["ar"]?.toString() ?: ""
        val hYear = hijri["year"]?.toString() ?: return null
        val designation = hijri["designation"] as? Map<*, *>
        val abbr = designation?.get("abbreviated")?.toString() ?: "AH"

        HijriDateResult(
          dateKey = dateKey,
          formattedDate = "$hDay $monthEn $hYear $abbr",
          arabicMonth = monthAr,
          isFromWeb = true,
        )
      } catch (_: Throwable) {
        null
      }
    }
  }
}

private class MiniJsonParser(private val src: String) {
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
