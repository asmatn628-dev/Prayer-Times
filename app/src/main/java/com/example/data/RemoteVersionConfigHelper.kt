package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.BuildConfig
import com.example.domain.LocationMethodResolver
import com.example.domain.PrayerTimeCalculator
import com.example.model.SavedLocation
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class PakistanHijriAnchor(
  val gregorianStartDate: String, // YYYY-MM-DD
  val hijriYear: Int,
  val hijriMonth: Int, // 1..12
  val hijriDay: Int = 1, // 1..30
  val hijriMonthName: String = "",
  val updatedAt: String = "",
)

data class RemoteVersionConfig(
  val version: String,
  val build: Int,
  val whatsNew: List<String> = emptyList(),
  val playStoreUrl: String? = null,
  val forceUpdate: Boolean = false,
  val pakistanHijri: PakistanHijriAnchor? = null,
)

object RemoteVersionConfigHelper {
  private const val PREFS_NAME = "remote_version_config_v1"
  private const val KEY_RAW_JSON = "raw_version_json"
  private const val KEY_PK_GREG_START = "pk_greg_start"
  private const val KEY_PK_HIJRI_YEAR = "pk_hijri_year"
  private const val KEY_PK_HIJRI_MONTH = "pk_hijri_month"
  private const val KEY_PK_HIJRI_DAY = "pk_hijri_day"
  private const val KEY_PK_HIJRI_NAME = "pk_hijri_name"
  private const val KEY_PK_UPDATED_AT = "pk_updated_at"

  @Volatile private var memoryAnchor: PakistanHijriAnchor? = null
  @Volatile private var memoryAnchorLoaded = false

  fun configuredEndpointUrl(): String = BuildConfig.VERSION_JSON_URL.trim()

  fun configuredReadToken(): String = BuildConfig.R2_READ_TOKEN.trim()

  suspend fun fetchVersionConfig(
    context: Context,
    endpointUrl: String = configuredEndpointUrl(),
    readToken: String = configuredReadToken(),
  ): RemoteVersionConfig? =
    withContext(Dispatchers.IO) {
      val trimmedUrl = endpointUrl.trim()
      if (trimmedUrl.isEmpty() ||
        (!trimmedUrl.startsWith("https://", ignoreCase = true) &&
          !trimmedUrl.startsWith("http://", ignoreCase = true))
      ) {
        return@withContext null
      }

      val trimmedToken = readToken.trim()
      var conn: HttpURLConnection? = null
      val body =
        try {
          conn =
            (URL(trimmedUrl).openConnection() as HttpURLConnection).apply {
              requestMethod = "GET"
              connectTimeout = 8_000
              readTimeout = 8_000
              instanceFollowRedirects = true
              useCaches = false
              setRequestProperty("Accept", "application/json")
              setRequestProperty("Cache-Control", "no-cache")
              setRequestProperty("User-Agent", "PrayerTimesAndroid/${BuildConfig.VERSION_NAME}")
              if (trimmedToken.isNotEmpty()) {
                setRequestProperty("X-Read-Token", trimmedToken)
                setRequestProperty("Authorization", "Bearer $trimmedToken")
              }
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
        } ?: return@withContext null

      val parsed = parseVersionJson(body) ?: return@withContext null
      saveCachedConfig(context, body, parsed)
      parsed
    }

  fun saveCachedConfig(context: Context, rawJson: String, config: RemoteVersionConfig) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val editor = prefs.edit().putString(KEY_RAW_JSON, rawJson)
    val anchor = config.pakistanHijri
    if (anchor != null && parseGregorianDate(anchor.gregorianStartDate) != null) {
      editor
        .putString(KEY_PK_GREG_START, anchor.gregorianStartDate)
        .putInt(KEY_PK_HIJRI_YEAR, anchor.hijriYear)
        .putInt(KEY_PK_HIJRI_MONTH, anchor.hijriMonth)
        .putInt(KEY_PK_HIJRI_DAY, anchor.hijriDay)
        .putString(KEY_PK_HIJRI_NAME, anchor.hijriMonthName)
        .putString(KEY_PK_UPDATED_AT, anchor.updatedAt)
      memoryAnchor = anchor
      memoryAnchorLoaded = true
    } else {
      editor
        .remove(KEY_PK_GREG_START)
        .remove(KEY_PK_HIJRI_YEAR)
        .remove(KEY_PK_HIJRI_MONTH)
        .remove(KEY_PK_HIJRI_DAY)
        .remove(KEY_PK_HIJRI_NAME)
        .remove(KEY_PK_UPDATED_AT)
      memoryAnchor = null
      memoryAnchorLoaded = true
    }
    editor.apply()
  }

  fun getCachedPakistanHijriAnchor(context: Context?): PakistanHijriAnchor? {
    if (memoryAnchorLoaded) return memoryAnchor
    val prefs = context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) ?: return null
    val gregStart = prefs.getString(KEY_PK_GREG_START, null)?.takeIf { it.isNotBlank() }
    val loaded =
      if (gregStart != null && parseGregorianDate(gregStart) != null) {
        val hYear = prefs.getInt(KEY_PK_HIJRI_YEAR, 0)
        val hMonth = prefs.getInt(KEY_PK_HIJRI_MONTH, 0)
        val hDay = prefs.getInt(KEY_PK_HIJRI_DAY, 1)
        if (hYear > 0 && hMonth in 1..12 && hDay in 1..30) {
          PakistanHijriAnchor(
            gregorianStartDate = gregStart,
            hijriYear = hYear,
            hijriMonth = hMonth,
            hijriDay = hDay,
            hijriMonthName = prefs.getString(KEY_PK_HIJRI_NAME, "").orEmpty(),
            updatedAt = prefs.getString(KEY_PK_UPDATED_AT, "").orEmpty(),
          )
        } else {
          null
        }
      } else {
        null
      }
    memoryAnchor = loaded
    memoryAnchorLoaded = true
    return loaded
  }

  fun parseVersionJson(jsonBody: String): RemoteVersionConfig? {
    return try {
      val root = MiniJsonParser(jsonBody).parseValue() as? Map<*, *> ?: return null
      val version = root["version"]?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: return null
      val build =
        when (val rawBuild = root["build"]) {
          is Number -> rawBuild.toInt()
          is String -> rawBuild.trim().toIntOrNull()
          else -> null
        } ?: return null

      val whatsNew =
        when (val rawNotes = root["whatsNew"] ?: root["whats_new"]) {
          is List<*> ->
            rawNotes.mapNotNull { it?.toString()?.trim()?.takeIf { line -> line.isNotEmpty() } }
          is String ->
            rawNotes
              .lines()
              .map { it.trim().removePrefix("-").removePrefix("•").trim() }
              .filter { it.isNotEmpty() }
          else -> emptyList()
        }

      val playStoreUrl =
        (root["playStoreUrl"] ?: root["play_store_url"])
          ?.toString()
          ?.trim()
          ?.takeIf { it.isNotEmpty() }
      val forceUpdate =
        when (val rawForce = root["forceUpdate"] ?: root["force_update"]) {
          is Boolean -> rawForce
          is String -> rawForce.equals("true", ignoreCase = true)
          else -> false
        }

      val pkMap = (root["pakistanHijri"] ?: root["pakistan_hijri"]) as? Map<*, *>
      val pkAnchor = pkMap?.let { parsePakistanAnchor(it) }

      RemoteVersionConfig(
        version = version,
        build = build,
        whatsNew = whatsNew,
        playStoreUrl = playStoreUrl,
        forceUpdate = forceUpdate,
        pakistanHijri = pkAnchor,
      )
    } catch (_: Throwable) {
      null
    }
  }

  private fun parsePakistanAnchor(map: Map<*, *>): PakistanHijriAnchor? {
    val gregStart =
      (map["gregorianStartDate"] ?: map["gregorian_start_date"])
        ?.toString()
        ?.trim()
        ?.takeIf { parseGregorianDate(it) != null } ?: return null
    val hijriYear =
      when (val v = map["hijriYear"] ?: map["hijri_year"]) {
        is Number -> v.toInt()
        is String -> v.trim().toIntOrNull()
        else -> null
      } ?: return null
    val hijriMonth =
      when (val v = map["hijriMonth"] ?: map["hijri_month"]) {
        is Number -> v.toInt()
        is String -> v.trim().toIntOrNull()
        else -> null
      } ?: return null
    val hijriDay =
      when (val v = map["hijriDay"] ?: map["hijri_day"]) {
        is Number -> v.toInt()
        is String -> v.trim().toIntOrNull()
        else -> 1
      } ?: 1
    if (hijriYear <= 0 || hijriMonth !in 1..12 || hijriDay !in 1..30) return null
    val monthName =
      (map["hijriMonthName"] ?: map["hijri_month_name"])?.toString()?.trim().orEmpty()
    val updatedAt = (map["updatedAt"] ?: map["updated_at"])?.toString()?.trim().orEmpty()
    return PakistanHijriAnchor(
      gregorianStartDate = gregStart,
      hijriYear = hijriYear,
      hijriMonth = hijriMonth,
      hijriDay = hijriDay,
      hijriMonthName = monthName,
      updatedAt = updatedAt,
    )
  }

  fun isNewerVersion(
    remote: RemoteVersionConfig,
    installedBuild: Int,
    installedVersion: String,
  ): Boolean {
    if (remote.build > installedBuild) return true
    if (remote.build < installedBuild) return false
    return compareSemver(remote.version, installedVersion) > 0
  }

  private fun compareSemver(a: String, b: String): Int {
    val partsA = a.trim().split(".").map { it.takeWhile { c -> c.isDigit() }.toIntOrNull() ?: 0 }
    val partsB = b.trim().split(".").map { it.takeWhile { c -> c.isDigit() }.toIntOrNull() ?: 0 }
    val maxLen = maxOf(partsA.size, partsB.size)
    for (i in 0 until maxLen) {
      val va = partsA.getOrElse(i) { 0 }
      val vb = partsB.getOrElse(i) { 0 }
      if (va != vb) return va.compareTo(vb)
    }
    return 0
  }

  /**
   * Resolves a Hijri date using the remote Pakistan 1st-of-month anchor.
   * Only called when autoHijriByLocation is enabled and location resolves to Pakistan.
   */
  fun resolvePakistanHijriDate(
    year: Int,
    month: Int,
    day: Int,
    anchor: PakistanHijriAnchor,
    locationKey: String = "",
  ): HijriDateResult? {
    val (ay, am, ad) = parseGregorianDate(anchor.gregorianStartDate) ?: return null
    val dateKey = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
    val daysFromAnchor = julianDayInt(year, month, day) - julianDayInt(ay, am, ad)
    val regionLabel = "Pakistan Moon Sighting"

    val resolvedYmd: Triple<Int, Int, Int> =
      if (daysFromAnchor >= 0) {
        val directDay = anchor.hijriDay + daysFromAnchor
        if (directDay in 1..29) {
          Triple(anchor.hijriYear, anchor.hijriMonth, directDay)
        } else {
          val offset = findAlignedUaqOffsetDays(ay, am, ad, anchor)
          val shifted =
            if (offset != null) {
              PrayerTimeCalculator.toUmmAlQuraHijri(year, month, day, offset)
            } else {
              null
            }
          if (shifted != null) {
            Triple(shifted.year, shifted.monthOneBased, shifted.day)
          } else {
            // Simple fallback if anchor is far outside Umm al-Qura alignment range
            advanceAlternating(anchor.hijriYear, anchor.hijriMonth, anchor.hijriDay, daysFromAnchor)
          }
        }
      } else {
        val baseUaq = PrayerTimeCalculator.toUmmAlQuraHijri(year, month, day, 0) ?: return null
        val anchorKey = anchor.hijriYear * 12 + anchor.hijriMonth
        val baseKey = baseUaq.year * 12 + baseUaq.monthOneBased
        if (baseKey >= anchorKey) {
          // Previous month had 30 days in Pakistan while UAQ rolled early into the anchored month
          val prevMonth = if (anchor.hijriMonth == 1) 12 else anchor.hijriMonth - 1
          val prevYear = if (anchor.hijriMonth == 1) anchor.hijriYear - 1 else anchor.hijriYear
          val adjustedDay = (30 + daysFromAnchor + 1).coerceIn(1, 30)
          Triple(prevYear, prevMonth, adjustedDay)
        } else {
          Triple(baseUaq.year, baseUaq.monthOneBased, baseUaq.day)
        }
      }

    val (hYear, hMonth, hDay) = resolvedYmd
    val monthEn = PrayerTimeCalculator.hijriMonthDisplayByNumber(hMonth, anchor.hijriMonthName)
    val monthAr = PrayerTimeCalculator.hijriArabicUrduByNumber(hMonth, "")
    return HijriDateResult(
      dateKey = dateKey,
      locationKey = locationKey,
      formattedDate = "$hDay $monthEn $hYear AH",
      arabicMonth = monthAr,
      regionLabel = regionLabel,
      isFromWeb = true,
      hijriDay = hDay,
      hijriMonthNumber = hMonth,
      hijriYear = hYear,
    )
  }

  fun shouldApplyPakistanAnchor(
    location: SavedLocation,
    autoHijriByLocation: Boolean,
  ): Boolean = autoHijriByLocation && LocationMethodResolver.isPakistanLocation(location)

  private fun findAlignedUaqOffsetDays(
    anchorYear: Int,
    anchorMonth: Int,
    anchorDay: Int,
    anchor: PakistanHijriAnchor,
  ): Int? {
    for (offset in listOf(0, 1, -1, 2, -2, 3, -3)) {
      val candidate = PrayerTimeCalculator.toUmmAlQuraHijri(anchorYear, anchorMonth, anchorDay, offset)
      if (candidate != null &&
        candidate.year == anchor.hijriYear &&
        candidate.monthOneBased == anchor.hijriMonth &&
        candidate.day == anchor.hijriDay
      ) {
        return offset
      }
    }
    return null
  }

  private fun advanceAlternating(
    startYear: Int,
    startMonth: Int,
    startDay: Int,
    daysToAdd: Int,
  ): Triple<Int, Int, Int> {
    var y = startYear
    var m = startMonth
    var d = startDay
    var rem = daysToAdd
    while (rem > 0) {
      val monthLen = if (m % 2 == 1) 30 else 29
      val leftInMonth = monthLen - d
      if (rem <= leftInMonth) {
        d += rem
        rem = 0
      } else {
        rem -= leftInMonth + 1
        d = 1
        if (m == 12) {
          m = 1
          y += 1
        } else {
          m += 1
        }
      }
    }
    return Triple(y, m, d)
  }

  internal fun parseGregorianDate(dateStr: String): Triple<Int, Int, Int>? {
    val parts = dateStr.trim().split("-")
    if (parts.size != 3) return null
    val y = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    val d = parts[2].toIntOrNull() ?: return null
    if (y !in 1900..2200 || m !in 1..12 || d !in 1..31) return null
    return Triple(y, m, d)
  }

  private fun julianDayInt(year: Int, month: Int, day: Int): Int {
    val a = (14 - month) / 12
    val y = year + 4800 - a
    val m = month + 12 * a - 3
    return day + (153 * m + 2) / 5 + 365 * y + y / 4 - y / 100 + y / 400 - 32045
  }

  fun openPlayStore(context: Context, urlOverride: String? = null) {
    val packageName = context.packageName
    val marketIntent =
      Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    try {
      context.startActivity(marketIntent)
      return
    } catch (_: Throwable) {
      // Fall back to HTTPS Play Store URL
    }

    val fallbackUrl =
      urlOverride?.takeIf { it.startsWith("https://", ignoreCase = true) }
        ?: "https://play.google.com/store/apps/details?id=$packageName"
    try {
      context.startActivity(
        Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      )
    } catch (_: Throwable) {
      // Ignore if no browser/store app is available
    }
  }
}
