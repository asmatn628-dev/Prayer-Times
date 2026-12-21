package com.example.data

import android.content.Context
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
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class HijriDateResult(
  val dateKey: String,
  val locationKey: String = "",
  val formattedDate: String,
  val arabicMonth: String = "",
  val regionLabel: String = "",
  val isFromWeb: Boolean = false,
  val hijriDay: Int = 0,
  val hijriMonthNumber: Int = 0,
  val hijriYear: Int = 0,
)

class HijriDateHelper(private val context: Context? = null) {
  internal data class CachedHijriRaw(
    val day: Int,
    val monthNumber: Int,
    val year: Int,
    val abbr: String,
    val fallbackEn: String = "",
    val fallbackAr: String = "",
  )

  fun getCachedHijriDate(
    year: Int,
    month: Int,
    day: Int,
    location: SavedLocation,
    authority: HijriCalendarAuthority? = null,
    adjustmentDays: Int? = null,
    allowRemotePakistanAnchor: Boolean = false,
  ): HijriDateResult? {
    val resolved = LocationMethodResolver.resolveForLocation(location)
    val effectiveAuthority = authority ?: resolved.hijriAuthority
    val effectiveAdjustment = adjustmentDays ?: resolved.hijriDayAdjustment
    val locKey = buildLocationKey(location, effectiveAuthority, effectiveAdjustment)
    if (RemoteVersionConfigHelper.shouldApplyPakistanAnchor(location, allowRemotePakistanAnchor)) {
      val anchor = RemoteVersionConfigHelper.getCachedPakistanHijriAnchor(context)
      if (anchor != null) {
        RemoteVersionConfigHelper.resolvePakistanHijriDate(year, month, day, anchor, locKey)?.let {
          return it
        }
      }
    }
    val dateKey = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
    val shiftedCal = shiftedCalendar(year, month, day, effectiveAdjustment)
    val shiftedKey =
      String.format(
        Locale.US,
        "%04d-%02d-%02d",
        shiftedCal.get(Calendar.YEAR),
        shiftedCal.get(Calendar.MONTH) + 1,
        shiftedCal.get(Calendar.DAY_OF_MONTH),
      )
    val raw = readCachedRaw(effectiveAuthority.apiParam, shiftedKey) ?: return null
    val regionLabel = formatRegionLabel(effectiveAuthority, effectiveAdjustment)
    return buildResultFromRaw(
      dateKey = dateKey,
      locationKey = locKey,
      regionLabel = regionLabel,
      raw = raw,
    )
  }

  suspend fun fetchHijriDateForLocation(
    year: Int,
    month: Int,
    day: Int,
    location: SavedLocation,
    authority: HijriCalendarAuthority? = null,
    adjustmentDays: Int? = null,
    forceRefresh: Boolean = false,
    allowRemotePakistanAnchor: Boolean = false,
  ): HijriDateResult =
    withContext(Dispatchers.IO) {
      val resolved = LocationMethodResolver.resolveForLocation(location)
      val effectiveAuthority = authority ?: resolved.hijriAuthority
      val effectiveAdjustment = adjustmentDays ?: resolved.hijriDayAdjustment
      val dateKey = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
      val locKey = buildLocationKey(location, effectiveAuthority, effectiveAdjustment)

      if (RemoteVersionConfigHelper.shouldApplyPakistanAnchor(location, allowRemotePakistanAnchor)) {
        val anchor = RemoteVersionConfigHelper.getCachedPakistanHijriAnchor(context)
        if (anchor != null) {
          RemoteVersionConfigHelper.resolvePakistanHijriDate(year, month, day, anchor, locKey)?.let {
            return@withContext it
          }
        }
      }

      // Shift Gregorian lookup date by regional moon-sighting offset so we preserve true 29/30-day
      // astronomical month lengths from UAQ/HJCoSA/DIYANET instead of fixed tabular MATHEMATICAL.
      val shiftedCal = shiftedCalendar(year, month, day, effectiveAdjustment)
      val shiftedYear = shiftedCal.get(Calendar.YEAR)
      val shiftedMonth = shiftedCal.get(Calendar.MONTH) + 1
      val shiftedDay = shiftedCal.get(Calendar.DAY_OF_MONTH)
      val shiftedDateKey =
        String.format(Locale.US, "%04d-%02d-%02d", shiftedYear, shiftedMonth, shiftedDay)
      val apiDate =
        String.format(Locale.US, "%02d-%02d-%04d", shiftedDay, shiftedMonth, shiftedYear)

      val regionLabel = formatRegionLabel(effectiveAuthority, effectiveAdjustment)

      // 1. Return fresh cached entry immediately unless user forced a refresh
      if (!forceRefresh && isMonthCacheFresh(effectiveAuthority.apiParam, shiftedYear, shiftedMonth)) {
        val freshCached = readCachedRaw(effectiveAuthority.apiParam, shiftedDateKey)
        if (freshCached != null) {
          return@withContext buildResultFromRaw(
            dateKey = dateKey,
            locationKey = locKey,
            regionLabel = regionLabel,
            raw = freshCached,
          )
        }
      }

      // 2. Primary: Fetch the entire Gregorian month via /v1/gToHCalendar so all ~30 days (including
      //    Maghrib rollovers, ±1 day shifts, and monthly calendar screen) are cached in one request.
      fetchAndCacheMonthInternal(shiftedYear, shiftedMonth, effectiveAuthority.apiParam)

      // Near month-end (or before Maghrib rollover on the last day of the month), also prefetch next month
      if (shiftedDay >= 27 || day >= 27) {
        val nextMonthCal =
          (shiftedCal.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, 1)
          }
        val ny = nextMonthCal.get(Calendar.YEAR)
        val nm = nextMonthCal.get(Calendar.MONTH) + 1
        if (forceRefresh || !isMonthCacheFresh(effectiveAuthority.apiParam, ny, nm)) {
          fetchAndCacheMonthInternal(ny, nm, effectiveAuthority.apiParam)
        }
      }

      readCachedRaw(effectiveAuthority.apiParam, shiftedDateKey)?.let { rawFromMonth ->
        return@withContext buildResultFromRaw(
          dateKey = dateKey,
          locationKey = locKey,
          regionLabel = regionLabel,
          raw = rawFromMonth,
        )
      }

      // 3. Fallback 1: Single-day /v1/gToH endpoint
      val singleDayRaw =
        httpGet(
          "https://api.aladhan.com/v1/gToH/$apiDate?calendarMethod=${effectiveAuthority.apiParam}"
        )?.let { parseAlAdhanRaw(it) }
          // 4. Fallback 2: Location-based /v1/timings endpoint
          ?: httpGet(
            String.format(
              Locale.US,
              "https://api.aladhan.com/v1/timings/%s?latitude=%.4f&longitude=%.4f&calendarMethod=%s",
              apiDate,
              location.latitude,
              location.longitude,
              effectiveAuthority.apiParam,
            )
          )?.let { parseAlAdhanRaw(it) }

      if (singleDayRaw != null) {
        writeCachedRaw(effectiveAuthority.apiParam, shiftedDateKey, singleDayRaw)
        return@withContext buildResultFromRaw(
          dateKey = dateKey,
          locationKey = locKey,
          regionLabel = regionLabel,
          raw = singleDayRaw,
        )
      }

      // 5. Fallback 3: Return stale cached web entry if available (offline resilience)
      readCachedRaw(effectiveAuthority.apiParam, shiftedDateKey)?.let { staleCached ->
        return@withContext buildResultFromRaw(
          dateKey = dateKey,
          locationKey = locKey,
          regionLabel = regionLabel,
          raw = staleCached,
        )
      }

      // 6. Final fallback: Built-in offline Umm al-Qura chronology
      HijriDateResult(
        dateKey = dateKey,
        locationKey = locKey,
        formattedDate = PrayerTimeCalculator.formatHijriDate(year, month, day, effectiveAdjustment),
        arabicMonth = PrayerTimeCalculator.formatHijriArabicMonth(year, month, day, effectiveAdjustment),
        regionLabel = regionLabel,
        isFromWeb = false,
      )
    }

  suspend fun prefetchMonth(
    year: Int,
    month: Int,
    location: SavedLocation,
    authority: HijriCalendarAuthority? = null,
    adjustmentDays: Int? = null,
    forceRefresh: Boolean = false,
  ): Boolean =
    withContext(Dispatchers.IO) {
      val resolved = LocationMethodResolver.resolveForLocation(location)
      val effectiveAuthority = authority ?: resolved.hijriAuthority
      val effectiveAdjustment = adjustmentDays ?: resolved.hijriDayAdjustment
      val apiParam = effectiveAuthority.apiParam
      var fetchedAny = false

      if (forceRefresh || !isMonthCacheFresh(apiParam, year, month)) {
        if (fetchAndCacheMonthInternal(year, month, apiParam)) {
          fetchedAny = true
        }
      }

      if (effectiveAdjustment != 0) {
        val boundaryCal =
          Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, if (effectiveAdjustment > 0) getActualMaximum(Calendar.DAY_OF_MONTH) else 1)
            add(Calendar.DAY_OF_MONTH, effectiveAdjustment)
          }
        val by = boundaryCal.get(Calendar.YEAR)
        val bm = boundaryCal.get(Calendar.MONTH) + 1
        if ((by != year || bm != month) && (forceRefresh || !isMonthCacheFresh(apiParam, by, bm))) {
          if (fetchAndCacheMonthInternal(by, bm, apiParam)) {
            fetchedAny = true
          }
        }
      }

      fetchedAny
    }

  private fun fetchAndCacheMonthInternal(year: Int, month: Int, apiParam: String): Boolean {
    val url = "https://api.aladhan.com/v1/gToHCalendar/$month/$year?calendarMethod=$apiParam"
    val body = httpGet(url) ?: return false
    val entries = parseAlAdhanCalendarResponse(body)
    if (entries.isEmpty()) return false
    entries.forEach { (gregKey, raw) ->
      writeCachedRaw(apiParam, gregKey, raw)
    }
    markMonthCacheFresh(apiParam, year, month)
    return true
  }

  private fun httpGet(urlString: String): String? {
    var conn: HttpURLConnection? = null
    return try {
      val url = URL(urlString)
      conn =
        (url.openConnection() as HttpURLConnection).apply {
          requestMethod = "GET"
          connectTimeout = 8_000
          readTimeout = 8_000
          instanceFollowRedirects = true
          setRequestProperty("Accept", "application/json")
          setRequestProperty("User-Agent", "PrayerTimesAndroid/1.0")
        }
      if (conn.responseCode in 200..299) {
        BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
      } else {
        null
      }
    } catch (_: Throwable) {
      null
    } finally {
      conn?.disconnect()
    }
  }

  private fun shiftedCalendar(year: Int, month: Int, day: Int, adjustmentDays: Int): Calendar {
    return Calendar.getInstance().apply {
      set(Calendar.YEAR, year)
      set(Calendar.MONTH, month - 1)
      set(Calendar.DAY_OF_MONTH, day)
      set(Calendar.HOUR_OF_DAY, 12)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
      if (adjustmentDays != 0) {
        add(Calendar.DAY_OF_MONTH, adjustmentDays)
      }
    }
  }

  private fun formatRegionLabel(authority: HijriCalendarAuthority, adjustmentDays: Int): String =
    if (adjustmentDays != 0) {
      val sign = if (adjustmentDays > 0) "+" else ""
      "${authority.displayName} (${sign}${adjustmentDays}d)"
    } else {
      authority.displayName
    }

  private fun buildResultFromRaw(
    dateKey: String,
    locationKey: String,
    regionLabel: String,
    raw: CachedHijriRaw,
  ): HijriDateResult {
    val monthEn = PrayerTimeCalculator.hijriMonthDisplayByNumber(raw.monthNumber, raw.fallbackEn)
    val monthAr = PrayerTimeCalculator.hijriArabicUrduByNumber(raw.monthNumber, raw.fallbackAr)
    return HijriDateResult(
      dateKey = dateKey,
      locationKey = locationKey,
      formattedDate = "${raw.day} $monthEn ${raw.year} ${raw.abbr}",
      arabicMonth = monthAr,
      regionLabel = regionLabel,
      isFromWeb = true,
      hijriDay = raw.day,
      hijriMonthNumber = raw.monthNumber,
      hijriYear = raw.year,
    )
  }

  private fun readCachedRaw(apiParam: String, gregDateKey: String): CachedHijriRaw? {
    val cacheKey = "$apiParam|$gregDateKey"
    memoryDayCache[cacheKey]?.let { return it }
    val prefs =
      context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) ?: return null
    val encoded = prefs.getString("day|$cacheKey", null) ?: return null
    val decoded = decodeRaw(encoded) ?: return null
    memoryDayCache[cacheKey] = decoded
    return decoded
  }

  private fun writeCachedRaw(apiParam: String, gregDateKey: String, raw: CachedHijriRaw) {
    val cacheKey = "$apiParam|$gregDateKey"
    memoryDayCache[cacheKey] = raw
    val prefs = context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) ?: return
    prefs.edit().putString("day|$cacheKey", encodeRaw(raw)).apply()
  }

  private fun isMonthCacheFresh(apiParam: String, year: Int, month: Int): Boolean {
    val mKey = String.format(Locale.US, "%s|%04d-%02d", apiParam, year, month)
    val memTs = memoryMonthTs[mKey]
    val ts =
      memTs
        ?: context
          ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
          ?.getLong("ts|$mKey", 0L)
          ?.also { if (it > 0L) memoryMonthTs[mKey] = it }
        ?: 0L
    if (ts <= 0L) return false
    return (System.currentTimeMillis() - ts) < CACHE_TTL_MILLIS
  }

  private fun markMonthCacheFresh(apiParam: String, year: Int, month: Int) {
    val now = System.currentTimeMillis()
    val mKey = String.format(Locale.US, "%s|%04d-%02d", apiParam, year, month)
    memoryMonthTs[mKey] = now
    val prefs = context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) ?: return
    prefs.edit().putLong("ts|$mKey", now).apply()
  }

  companion object {
    private const val PREFS_NAME = "hijri_calendar_cache_v1"
    private const val CACHE_TTL_MILLIS = 12L * 3600_000L

    private val memoryDayCache = ConcurrentHashMap<String, CachedHijriRaw>()
    private val memoryMonthTs = ConcurrentHashMap<String, Long>()

    private fun encodeRaw(raw: CachedHijriRaw): String {
      val cleanEn = raw.fallbackEn.replace("|", " ")
      val cleanAr = raw.fallbackAr.replace("|", " ")
      val cleanAbbr = raw.abbr.replace("|", " ").ifBlank { "AH" }
      return "${raw.day}|${raw.monthNumber}|${raw.year}|$cleanAbbr|$cleanEn|$cleanAr"
    }

    private fun decodeRaw(encoded: String): CachedHijriRaw? {
      val parts = encoded.split("|")
      if (parts.size < 4) return null
      val day = parts[0].toIntOrNull() ?: return null
      val monthNum = parts[1].toIntOrNull() ?: return null
      val year = parts[2].toIntOrNull() ?: return null
      val abbr = parts[3].ifBlank { "AH" }
      val en = parts.getOrNull(4).orEmpty()
      val ar = parts.getOrNull(5).orEmpty()
      return CachedHijriRaw(day, monthNum, year, abbr, en, ar)
    }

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

    internal fun parseAlAdhanCalendarResponse(jsonBody: String): Map<String, CachedHijriRaw> {
      return try {
        val root = MiniJsonParser(jsonBody).parseValue() as? Map<*, *> ?: return emptyMap()
        val code = (root["code"] as? Number)?.toInt() ?: -1
        if (code != 200) return emptyMap()
        val dataList = root["data"] as? List<*> ?: return emptyMap()
        val out = LinkedHashMap<String, CachedHijriRaw>(dataList.size)
        for (item in dataList) {
          val entry = item as? Map<*, *> ?: continue
          val hijriMap = entry["hijri"] as? Map<*, *> ?: continue
          val gregMap = entry["gregorian"] as? Map<*, *> ?: continue
          val gregKey = extractGregorianKey(gregMap) ?: continue
          val rawHijri = extractHijriRaw(hijriMap) ?: continue
          out[gregKey] = rawHijri
        }
        out
      } catch (_: Throwable) {
        emptyMap()
      }
    }

    internal fun parseAlAdhanResponse(
      dateKey: String,
      jsonBody: String,
      locationKey: String = "",
      regionLabel: String = "",
    ): HijriDateResult? {
      val raw = parseAlAdhanRaw(jsonBody) ?: return null
      val monthEn = PrayerTimeCalculator.hijriMonthDisplayByNumber(raw.monthNumber, raw.fallbackEn)
      val monthAr = PrayerTimeCalculator.hijriArabicUrduByNumber(raw.monthNumber, raw.fallbackAr)
      return HijriDateResult(
        dateKey = dateKey,
        locationKey = locationKey,
        formattedDate = "${raw.day} $monthEn ${raw.year} ${raw.abbr}",
        arabicMonth = monthAr,
        regionLabel = regionLabel,
        isFromWeb = true,
        hijriDay = raw.day,
        hijriMonthNumber = raw.monthNumber,
        hijriYear = raw.year,
      )
    }

    private fun parseAlAdhanRaw(jsonBody: String): CachedHijriRaw? {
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
        extractHijriRaw(hijri)
      } catch (_: Throwable) {
        null
      }
    }

    private fun extractHijriRaw(hijri: Map<*, *>): CachedHijriRaw? {
      val rawDay = hijri["day"]?.toString() ?: return null
      val hDay = rawDay.toIntOrNull() ?: return null
      val monthObj = hijri["month"] as? Map<*, *> ?: return null
      val monthNumber = (monthObj["number"] as? Number)?.toInt() ?: 0
      val rawMonthEn = monthObj["en"]?.toString() ?: return null
      val rawMonthAr = monthObj["ar"]?.toString() ?: ""
      val hYear = hijri["year"]?.toString()?.toIntOrNull() ?: return null
      val designation = hijri["designation"] as? Map<*, *>
      val abbr = designation?.get("abbreviated")?.toString()?.ifBlank { "AH" } ?: "AH"
      return CachedHijriRaw(
        day = hDay,
        monthNumber = monthNumber,
        year = hYear,
        abbr = abbr,
        fallbackEn = rawMonthEn,
        fallbackAr = rawMonthAr,
      )
    }

    private fun extractGregorianKey(greg: Map<*, *>): String? {
      val y = greg["year"]?.toString()?.toIntOrNull()
      val m = ((greg["month"] as? Map<*, *>)?.get("number") as? Number)?.toInt()
      val d = greg["day"]?.toString()?.toIntOrNull()
      if (y != null && m != null && d != null) {
        return String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
      }
      val dateStr = greg["date"]?.toString() ?: return null
      val parts = dateStr.split("-")
      if (parts.size == 3) {
        val pd = parts[0].toIntOrNull()
        val pm = parts[1].toIntOrNull()
        val py = parts[2].toIntOrNull()
        if (pd != null && pm != null && py != null) {
          return String.format(Locale.US, "%04d-%02d-%02d", py, pm, pd)
        }
      }
      return null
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
