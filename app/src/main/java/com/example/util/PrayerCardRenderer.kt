package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.MetricAffectingSpan
import androidx.annotation.DrawableRes
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.DailyHadith
import com.example.domain.PrayerTimeCalculator
import com.example.model.HadithLanguage
import com.example.model.PrayerType
import com.example.ui.viewmodel.PrayerUiState
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt
import org.json.JSONArray
import org.json.JSONObject

enum class ShareBackgroundOption(
  val title: String,
  @DrawableRes val drawableRes: Int,
) {
  EMERALD_HORIZON("Emerald Sky", R.drawable.img_prayer_sky_header_1795572860120),
  GOLDEN_ARCH("Golden Arch", R.drawable.img_share_bg_arch_1795577930531),
  CRESCENT_NIGHT("Crescent Night", R.drawable.img_share_bg_crescent_1795577930307),
  DAWN_VALLEY("Dawn Valley", R.drawable.img_share_bg_dawn_1795577931506),
  MADINAH_DUSK("Madinah Dusk", R.drawable.img_share_bg_madinah_1795626706491),
  STARRY_LANTERN("Starry Lantern", R.drawable.img_share_bg_lantern_1795626707227),
  GOLD_MOSAIC("Gold Mosaic", R.drawable.img_share_bg_mosaic_1795626709214),
}

data class SavedCustomBackground(
  val id: String,
  val title: String,
  val filePath: String,
  val source: String, // "GALLERY" or "WEB"
)

data class CuratedWebBackground(
  val id: String,
  val title: String,
  val primaryUrl: String,
  val fallbackUrl: String,
)

object ShareBackgroundStore {
  private const val PREFS_NAME = "prayer_share_card_prefs"
  private const val KEY_SAVED_BGS_JSON = "saved_custom_bgs_json"
  private const val KEY_WEB_CYCLE_INDEX = "islamic_web_cycle_index"
  private const val DIR_NAME = "share_backgrounds"

  // Strictly Islamic architecture, geometric mosaics, mosque domes, mihrabs, lanterns & desert skies (zero humans, zero animals)
  val curatedWebBackgrounds: List<CuratedWebBackground> =
    listOf(
      CuratedWebBackground(
        id = "islamic_sanctuary_arches",
        title = "Sanctuary Arches",
        primaryUrl = "https://images.unsplash.com/photo-1564769625905-50e93615e769?auto=format&fit=crop&w=1080&q=85",
        fallbackUrl = "https://images.unsplash.com/photo-1584551246679-0daf3d275d0f?auto=format&fit=crop&w=1080&q=85",
      ),
      CuratedWebBackground(
        id = "islamic_mosque_dome",
        title = "Mosque Dome",
        primaryUrl = "https://images.unsplash.com/photo-1584551246679-0daf3d275d0f?auto=format&fit=crop&w=1080&q=85",
        fallbackUrl = "https://images.unsplash.com/photo-1542816417-0983c9c9ad53?auto=format&fit=crop&w=1080&q=85",
      ),
      CuratedWebBackground(
        id = "islamic_golden_minaret",
        title = "Twilight Minaret",
        primaryUrl = "https://images.unsplash.com/photo-1542816417-0983c9c9ad53?auto=format&fit=crop&w=1080&q=85",
        fallbackUrl = "https://images.unsplash.com/photo-1564769625905-50e93615e769?auto=format&fit=crop&w=1080&q=85",
      ),
      CuratedWebBackground(
        id = "islamic_geometric_mosaic",
        title = "Islamic Mosaic",
        primaryUrl = "https://images.unsplash.com/photo-1577083552431-6e5fd01aa342?auto=format&fit=crop&w=1080&q=85",
        fallbackUrl = "https://images.unsplash.com/photo-1584551246679-0daf3d275d0f?auto=format&fit=crop&w=1080&q=85",
      ),
      CuratedWebBackground(
        id = "islamic_ramadan_lantern",
        title = "Fanous Lantern",
        primaryUrl = "https://images.unsplash.com/photo-1519817650390-64a93db51149?auto=format&fit=crop&w=1080&q=85",
        fallbackUrl = "https://images.unsplash.com/photo-1542816417-0983c9c9ad53?auto=format&fit=crop&w=1080&q=85",
      ),
      CuratedWebBackground(
        id = "islamic_arabesque_arch",
        title = "Arabesque Arch",
        primaryUrl = "https://images.unsplash.com/photo-1535914254981-b5012eebbd15?auto=format&fit=crop&w=1080&q=85",
        fallbackUrl = "https://images.unsplash.com/photo-1564769625905-50e93615e769?auto=format&fit=crop&w=1080&q=85",
      ),
      CuratedWebBackground(
        id = "islamic_desert_night",
        title = "Arabian Dunes",
        primaryUrl = "https://images.unsplash.com/photo-1509316975850-ff9c5deb0cd9?auto=format&fit=crop&w=1080&q=85",
        fallbackUrl = "https://images.unsplash.com/photo-1542401886-65d6c61db217?auto=format&fit=crop&w=1080&q=85",
      ),
      CuratedWebBackground(
        id = "islamic_fajr_sky",
        title = "Fajr Starry Sky",
        primaryUrl = "https://images.unsplash.com/photo-1519681393784-d120267933ba?auto=format&fit=crop&w=1080&q=85",
        fallbackUrl = "https://images.unsplash.com/photo-1509316975850-ff9c5deb0cd9?auto=format&fit=crop&w=1080&q=85",
      ),
    )

  private val forbiddenKeywords =
    listOf(
      "person",
      "people",
      "human",
      "man",
      "men",
      "woman",
      "women",
      "child",
      "children",
      "boy",
      "girl",
      "portrait",
      "face",
      "crowd",
      "tourist",
      "visitor",
      "pilgrim",
      "worshipper",
      "animal",
      "bird",
      "pigeon",
      "cat",
      "dog",
      "camel",
      "horse",
      "lion",
      "wildlife",
      "statue",
      "sculpture",
      "figurative",
    )

  private val wikimediaIslamicCategories =
    listOf(
      "Category:Islamic_geometric_patterns" to "Islamic Geometric Art",
      "Category:Muqarnas" to "Muqarnas Vaulting",
      "Category:Zellij" to "Zellij Tilework",
      "Category:Mosque_ceilings" to "Mosque Dome Ceiling",
      "Category:Mihrabs" to "Mosque Mihrab",
    )

  fun loadSavedBackgrounds(context: Context): List<SavedCustomBackground> {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val rawJson = prefs.getString(KEY_SAVED_BGS_JSON, null) ?: return emptyList()
    val result = mutableListOf<SavedCustomBackground>()
    var purgedLegacyRandom = false
    try {
      val arr = JSONArray(rawJson)
      for (i in 0 until arr.length()) {
        val obj = arr.getJSONObject(i)
        val id = obj.optString("id")
        val filePath = obj.optString("filePath")
        // Purge any legacy non-Islamic random picsum images (web_discover_*)
        if (id.startsWith("web_discover_") || id.startsWith("web_")) {
          if (curatedWebBackgrounds.none { it.id == id }) {
            try {
              if (filePath.isNotBlank()) File(filePath).delete()
            } catch (_: Throwable) {}
            purgedLegacyRandom = true
            continue
          }
        }
        if (filePath.isNotBlank() && File(filePath).exists()) {
          result.add(
            SavedCustomBackground(
              id = id,
              title = obj.optString("title", "Custom"),
              filePath = filePath,
              source = obj.optString("source", "GALLERY"),
            )
          )
        }
      }
      if (purgedLegacyRandom) {
        persistList(context, result)
      }
    } catch (_: Throwable) {
      // Ignore corrupt preferences
    }
    return result
  }

  private fun persistList(context: Context, list: List<SavedCustomBackground>) {
    val arr = JSONArray()
    for (item in list) {
      val obj =
        JSONObject().apply {
          put("id", item.id)
          put("title", item.title)
          put("filePath", item.filePath)
          put("source", item.source)
        }
      arr.put(obj)
    }
    context
      .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putString(KEY_SAVED_BGS_JSON, arr.toString())
      .apply()
  }

  fun importFromGalleryUri(context: Context, uri: Uri): SavedCustomBackground? {
    return try {
      val rawBitmap =
        context.contentResolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream)
        } ?: return null

      val scaled = scaleDownIfNeeded(rawBitmap, maxDimension = 1480)
      if (scaled != rawBitmap) rawBitmap.recycle()

      val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
      val ts = System.currentTimeMillis()
      val id = "gallery_$ts"
      val outFile = File(dir, "$id.jpg")
      FileOutputStream(outFile).use { fos ->
        scaled.compress(Bitmap.CompressFormat.JPEG, 92, fos)
      }
      scaled.recycle()

      val existing = loadSavedBackgrounds(context).toMutableList()
      val galleryIndex = existing.count { it.source == "GALLERY" } + 1
      val entry =
        SavedCustomBackground(
          id = id,
          title = "My Photo $galleryIndex",
          filePath = outFile.absolutePath,
          source = "GALLERY",
        )
      existing.add(0, entry)
      persistList(context, existing)
      entry
    } catch (_: Throwable) {
      null
    }
  }

  fun downloadCuratedWebBackground(
    context: Context,
    preset: CuratedWebBackground,
  ): SavedCustomBackground? {
    val existing = loadSavedBackgrounds(context).toMutableList()
    val alreadySaved = existing.firstOrNull { it.id == preset.id && File(it.filePath).exists() }
    if (alreadySaved != null) return alreadySaved

    val bitmap =
      fetchBitmapFromUrl(preset.primaryUrl)
        ?: fetchBitmapFromUrl(preset.fallbackUrl)
        ?: return null

    return try {
      val scaled = scaleDownIfNeeded(bitmap, maxDimension = 1480)
      if (scaled != bitmap) bitmap.recycle()

      val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
      val outFile = File(dir, "${preset.id}.jpg")
      FileOutputStream(outFile).use { fos ->
        scaled.compress(Bitmap.CompressFormat.JPEG, 92, fos)
      }
      scaled.recycle()

      val entry =
        SavedCustomBackground(
          id = preset.id,
          title = preset.title,
          filePath = outFile.absolutePath,
          source = "WEB",
        )
      existing.removeAll { it.id == preset.id }
      existing.add(0, entry)
      persistList(context, existing)
      entry
    } catch (_: Throwable) {
      null
    }
  }

  fun downloadRandomWebBackground(context: Context): SavedCustomBackground? {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val existing = loadSavedBackgrounds(context)

    // 1. First prefer any un-downloaded preset from our strictly verified Islamic catalog
    val nextUndownloaded =
      curatedWebBackgrounds.firstOrNull { preset ->
        existing.none { it.id == preset.id && File(it.filePath).exists() }
      }
    if (nextUndownloaded != null) {
      val downloaded = downloadCuratedWebBackground(context, nextUndownloaded)
      if (downloaded != null) return downloaded
    }

    // 2. Fetch an authentic non-figurative Islamic geometric / mosque ceiling / mihrab image from Wikimedia Commons
    val cycleIdx = prefs.getInt(KEY_WEB_CYCLE_INDEX, 0)
    prefs.edit().putInt(KEY_WEB_CYCLE_INDEX, cycleIdx + 1).apply()

    val wikiDownloaded = fetchWikimediaIslamicBackground(context, cycleIdx)
    if (wikiDownloaded != null) return wikiDownloaded

    // 3. Fallback: cycle through our verified Islamic catalog
    val fallbackPreset = curatedWebBackgrounds[cycleIdx % curatedWebBackgrounds.size]
    return downloadCuratedWebBackground(context, fallbackPreset)
  }

  private fun fetchWikimediaIslamicBackground(
    context: Context,
    cycleIdx: Int,
  ): SavedCustomBackground? {
    val (category, labelPrefix) =
      wikimediaIslamicCategories[cycleIdx % wikimediaIslamicCategories.size]
    val apiUrl =
      "https://commons.wikimedia.org/w/api.php?action=query&generator=categorymembers" +
        "&gcmtitle=$category&gcmtype=file&gcmlimit=18&prop=imageinfo&iiprop=url|mime" +
        "&iiurlwidth=1080&format=json"

    var conn: HttpURLConnection? = null
    try {
      conn =
        (URL(apiUrl).openConnection() as HttpURLConnection).apply {
          connectTimeout = 8_000
          readTimeout = 10_000
          setRequestProperty("User-Agent", "PrayerTimesAndroid/1.0")
        }
      if (conn.responseCode !in 200..299) return null
      val body = conn.inputStream.bufferedReader().use { it.readText() }
      val pages =
        JSONObject(body).optJSONObject("query")?.optJSONObject("pages") ?: return null

      val candidates = mutableListOf<Pair<String, String>>()
      val keys = pages.keys()
      while (keys.hasNext()) {
        val key = keys.next()
        val page = pages.optJSONObject(key) ?: continue
        val title = page.optString("title", "").lowercase()
        if (forbiddenKeywords.any { title.contains(it) }) continue
        val infoArr = page.optJSONArray("imageinfo") ?: continue
        if (infoArr.length() == 0) continue
        val info = infoArr.getJSONObject(0)
        val mime = info.optString("mime", "")
        if (mime != "image/jpeg" && mime != "image/png") continue
        val thumbUrl = info.optString("thumburl").ifBlank { info.optString("url") }
        if (thumbUrl.isNotBlank()) {
          candidates.add(key to thumbUrl)
        }
      }
      if (candidates.isEmpty()) return null

      val existing = loadSavedBackgrounds(context).toMutableList()
      val chosen =
        candidates.firstOrNull { (pageId, _) ->
          existing.none { it.id == "islamic_wiki_$pageId" }
        } ?: candidates[cycleIdx % candidates.size]

      val (pageId, imageUrl) = chosen
      val id = "islamic_wiki_$pageId"
      val already = existing.firstOrNull { it.id == id && File(it.filePath).exists() }
      if (already != null) return already

      val bitmap = fetchBitmapFromUrl(imageUrl) ?: return null
      val scaled = scaleDownIfNeeded(bitmap, maxDimension = 1480)
      if (scaled != bitmap) bitmap.recycle()

      val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
      val outFile = File(dir, "$id.jpg")
      FileOutputStream(outFile).use { fos ->
        scaled.compress(Bitmap.CompressFormat.JPEG, 92, fos)
      }
      scaled.recycle()

      val entry =
        SavedCustomBackground(
          id = id,
          title = labelPrefix,
          filePath = outFile.absolutePath,
          source = "WEB",
        )
      existing.removeAll { it.id == id }
      existing.add(0, entry)
      persistList(context, existing)
      return entry
    } catch (_: Throwable) {
      return null
    } finally {
      conn?.disconnect()
    }
  }

  fun removeSavedBackground(context: Context, id: String): List<SavedCustomBackground> {
    val existing = loadSavedBackgrounds(context).toMutableList()
    val target = existing.firstOrNull { it.id == id }
    if (target != null) {
      try {
        File(target.filePath).delete()
      } catch (_: Throwable) {}
      existing.removeAll { it.id == id }
      persistList(context, existing)
    }
    return existing
  }

  private fun fetchBitmapFromUrl(urlString: String): Bitmap? {
    var conn: HttpURLConnection? = null
    return try {
      val url = URL(urlString)
      conn =
        (url.openConnection() as HttpURLConnection).apply {
          connectTimeout = 9_000
          readTimeout = 12_000
          instanceFollowRedirects = true
          setRequestProperty("User-Agent", "PrayerTimesAndroid/1.0")
        }
      if (conn.responseCode in 200..299) {
        conn.inputStream.use { stream -> BitmapFactory.decodeStream(stream) }
      } else {
        null
      }
    } catch (_: Throwable) {
      null
    } finally {
      conn?.disconnect()
    }
  }

  private fun scaleDownIfNeeded(src: Bitmap, maxDimension: Int): Bitmap {
    val maxSide = maxOf(src.width, src.height)
    if (maxSide <= maxDimension) return src
    val ratio = maxDimension.toFloat() / maxSide.toFloat()
    val w = (src.width * ratio).roundToInt().coerceAtLeast(1)
    val h = (src.height * ratio).roundToInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(src, w, h, true)
  }
}

object PrayerCardRenderer {
  private const val CARD_WIDTH = 1080
  private const val CARD_HEIGHT = 1480

  fun sharePrayerCard(
    context: Context,
    uiState: PrayerUiState,
    background: ShareBackgroundOption,
    includeJamat: Boolean,
    includeBikrami: Boolean,
    includeHadith: Boolean,
    includeJummahBanner: Boolean = uiState.isFriday,
    customBackgroundFilePath: String? = null,
    backgroundOpacity: Float = 0.45f,
  ): Boolean {
    val bitmap =
      renderCardBitmap(
        context = context,
        uiState = uiState,
        background = background,
        includeJamat = includeJamat,
        includeBikrami = includeBikrami,
        includeHadith = includeHadith,
        includeJummahBanner = includeJummahBanner,
        customBackgroundFilePath = customBackgroundFilePath,
        backgroundOpacity = backgroundOpacity,
      )
    return try {
      val shareDir = File(context.cacheDir, "share").apply { mkdirs() }
      val outFile = File(shareDir, "prayer_times_share.png")
      FileOutputStream(outFile).use { fos ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 96, fos)
      }
      bitmap.recycle()

      val authority = "${context.packageName}.fileprovider"
      val contentUri = FileProvider.getUriForFile(context, authority, outFile)

      val sendIntent =
        Intent(Intent.ACTION_SEND).apply {
          type = "image/png"
          putExtra(Intent.EXTRA_STREAM, contentUri)
          putExtra(
            Intent.EXTRA_SUBJECT,
            "${uiState.settings.location.cityName} Prayer Times · ${uiState.todayHijriDisplay}",
          )
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

      val chooser =
        Intent.createChooser(sendIntent, "Share Prayer Times Card").apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      context.startActivity(chooser)
      true
    } catch (_: Throwable) {
      bitmap.recycle()
      false
    }
  }

  private fun renderCardBitmap(
    context: Context,
    uiState: PrayerUiState,
    background: ShareBackgroundOption,
    includeJamat: Boolean,
    includeBikrami: Boolean,
    includeHadith: Boolean,
    includeJummahBanner: Boolean,
    customBackgroundFilePath: String?,
    backgroundOpacity: Float,
  ): Bitmap {
    val bmp = Bitmap.createBitmap(CARD_WIDTH, CARD_HEIGHT, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val schedule = uiState.todaySchedule
    val settings = uiState.settings
    val arabicTypeface = ResourcesCompat.getFont(context, R.font.amiri) ?: Typeface.DEFAULT
    val arabicBoldTypeface = ResourcesCompat.getFont(context, R.font.amiri_bold) ?: arabicTypeface
    val urduTypeface = ResourcesCompat.getFont(context, R.font.noto_nastaliq_urdu) ?: Typeface.DEFAULT
    val urduBoldTypeface = ResourcesCompat.getFont(context, R.font.noto_nastaliq_urdu_bold) ?: urduTypeface

    val clampedOpacity = backgroundOpacity.coerceIn(0.05f, 1.0f)

    // Base deep sanctuary backdrop
    canvas.drawColor(Color.parseColor("#071614"))

    // 1. Center-cropped Background Artwork (Custom saved image from Gallery/Web or Built-in Drawable)
    val bgBitmap =
      if (!customBackgroundFilePath.isNullOrBlank() && File(customBackgroundFilePath).exists()) {
        BitmapFactory.decodeFile(customBackgroundFilePath)
          ?: BitmapFactory.decodeResource(context.resources, background.drawableRes)
      } else {
        BitmapFactory.decodeResource(context.resources, background.drawableRes)
      }
    if (bgBitmap != null) {
      drawCenterCrop(
        canvas = canvas,
        src = bgBitmap,
        destW = CARD_WIDTH.toFloat(),
        destH = CARD_HEIGHT.toFloat(),
        alpha = (clampedOpacity * 255f).roundToInt().coerceIn(10, 255),
      )
      bgBitmap.recycle()
    }

    // 2. Refined Dark Sanctuary Gradient Scrim scaled by backgroundOpacity for guaranteed text legibility
    val overlayFactor = (1.0f - clampedOpacity * 0.72f).coerceIn(0.18f, 0.96f)
    val scrimPaint = Paint().apply {
      shader =
        LinearGradient(
          0f,
          0f,
          0f,
          CARD_HEIGHT.toFloat(),
          intArrayOf(
            Color.argb((210 * overlayFactor).roundToInt().coerceIn(25, 245), 8, 22, 20),
            Color.argb((175 * overlayFactor).roundToInt().coerceIn(20, 235), 8, 24, 21),
            Color.argb((225 * overlayFactor).roundToInt().coerceIn(35, 248), 6, 18, 16),
            Color.argb((248 * overlayFactor).roundToInt().coerceIn(55, 252), 5, 14, 13),
          ),
          floatArrayOf(0f, 0.35f, 0.72f, 1f),
          Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, CARD_WIDTH.toFloat(), CARD_HEIGHT.toFloat(), scrimPaint)

    val margin = 64f
    val contentWidth = CARD_WIDTH - margin * 2f
    val gold = Color.parseColor("#E5C158")
    val softWhite = Color.argb(215, 255, 255, 255)
    val mutedWhite = Color.argb(165, 255, 255, 255)

    // Subtle decorative gold frame inset
    val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = 2f
      color = Color.argb(75, 229, 193, 88)
    }
    canvas.drawRoundRect(
      RectF(28f, 28f, CARD_WIDTH - 28f, CARD_HEIGHT - 28f),
      38f,
      38f,
      framePaint,
    )

    var y = 84f

    // 3. Location Pill + Header Tag
    val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(95, 255, 255, 255)
      style = Paint.Style.STROKE
      strokeWidth = 1.5f
    }
    val pillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(65, 13, 38, 34)
    }
    val locText = uiState.settings.location.displayLabel
    val locPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      textSize = 28f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val locWidth = locPaint.measureText(locText)
    val pillRect = RectF(margin, y, (margin + locWidth + 56f).coerceAtMost(CARD_WIDTH - margin), y + 54f)
    canvas.drawRoundRect(pillRect, 27f, 27f, pillBgPaint)
    canvas.drawRoundRect(pillRect, 27f, 27f, pillPaint)
    canvas.drawText(locText, margin + 28f, y + 37f, locPaint)

    val methodPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = mutedWhite
      textSize = 24f
      textAlign = Paint.Align.RIGHT
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }
    canvas.drawText(
      settings.calculationMethod.shortName.uppercase(),
      CARD_WIDTH - margin,
      y + 36f,
      methodPaint,
    )

    y += 74f

    // 3b. Jummah Mubarak Golden Banner (automatically rendered on Fridays)
    if (includeJummahBanner) {
      val bannerRect = RectF(margin, y, CARD_WIDTH - margin, y + 66f)
      val bannerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(65, 229, 193, 88)
      }
      val bannerStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = Color.argb(200, 229, 193, 88)
      }
      canvas.drawRoundRect(bannerRect, 20f, 20f, bannerBgPaint)
      canvas.drawRoundRect(bannerRect, 20f, 20f, bannerStrokePaint)

      val bannerTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = gold
        textSize = 26f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
      canvas.drawText("✦ JUMU'AH MUBARAK ✦", margin + 26f, y + 43f, bannerTitlePaint)

      val greetingSpannable = SpannableStringBuilder()
      val arStart = 0
      greetingSpannable.append("جمعة مباركة")
      greetingSpannable.setSpan(
        CustomTypefaceSpan(arabicBoldTypeface),
        arStart,
        greetingSpannable.length,
        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
      )
      greetingSpannable.append(" · ")
      val urStart = greetingSpannable.length
      greetingSpannable.append("جمعہ مبارک")
      greetingSpannable.setSpan(
        CustomTypefaceSpan(urduBoldTypeface),
        urStart,
        greetingSpannable.length,
        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
      )

      val greetingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 25f
      }
      val greetingLayout =
        StaticLayout.Builder.obtain(
            greetingSpannable,
            0,
            greetingSpannable.length,
            greetingPaint,
            (contentWidth / 2f).toInt(),
          )
          .setAlignment(Layout.Alignment.ALIGN_OPPOSITE)
          .setMaxLines(1)
          .build()
      canvas.save()
      canvas.translate(CARD_WIDTH - margin - 26f - (contentWidth / 2f), y + 14f)
      greetingLayout.draw(canvas)
      canvas.restore()

      y += 84f
    } else {
      y += 22f
    }

    // 4. Hijri Date (Gold), Gregorian Date & Bikrami (Desi) Date
    val hijriPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = gold
      textSize = 40f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val hijriSpannable = SpannableStringBuilder(uiState.todayHijriDisplay.ifBlank { schedule?.hijriDateText ?: "" })
    if (uiState.todayHijriArabicMonth.isNotBlank()) {
      hijriSpannable.append(" · ")
      val parts = uiState.todayHijriArabicMonth.split(" / ", limit = 2)
      val arStart = hijriSpannable.length
      hijriSpannable.append(parts[0])
      hijriSpannable.setSpan(
        CustomTypefaceSpan(arabicBoldTypeface),
        arStart,
        hijriSpannable.length,
        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
      )
      if (parts.size > 1) {
        hijriSpannable.append(" / ")
        val urStart = hijriSpannable.length
        hijriSpannable.append(parts[1])
        hijriSpannable.setSpan(
          CustomTypefaceSpan(urduBoldTypeface),
          urStart,
          hijriSpannable.length,
          Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
      }
    }
    val hijriLayout =
      StaticLayout.Builder.obtain(hijriSpannable, 0, hijriSpannable.length, hijriPaint, contentWidth.toInt())
        .setLineSpacing(0f, 1.15f)
        .setMaxLines(2)
        .build()
    canvas.save()
    canvas.translate(margin, y)
    hijriLayout.draw(canvas)
    canvas.restore()
    y += hijriLayout.height + 10f

    val gregPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = softWhite
      textSize = 28f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }
    canvas.drawText(uiState.gregorianDateText, margin, y + 25f, gregPaint)
    y += 38f

    if (includeBikrami && uiState.todayBikramiDisplay.isNotBlank()) {
      val desiPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(230, 178, 223, 212)
        textSize = 27f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
      val desiSpannable = SpannableStringBuilder("Desi: ${uiState.todayBikramiDisplay}")
      if (uiState.todayBikramiUrduMonth.isNotBlank()) {
        desiSpannable.append(" · ")
        val urStart = desiSpannable.length
        desiSpannable.append(uiState.todayBikramiUrduMonth)
        desiSpannable.setSpan(
          CustomTypefaceSpan(urduTypeface),
          urStart,
          desiSpannable.length,
          Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
      }
      val desiLayout =
        StaticLayout.Builder.obtain(desiSpannable, 0, desiSpannable.length, desiPaint, contentWidth.toInt())
          .setLineSpacing(0f, 1.15f)
          .setMaxLines(1)
          .build()
      canvas.save()
      canvas.translate(margin, y)
      desiLayout.draw(canvas)
      canvas.restore()
      y += desiLayout.height + 6f
    }

    y += 12f

    // 5. Glassmorphic Prayer Schedule Table (clean uniform rows without next-salah highlight bar)
    val showSeparateJumuahRow = includeJamat && !uiState.isFriday && !includeJummahBanner
    val totalRows = PrayerType.entries.size + if (showSeparateJumuahRow) 1 else 0
    val rowHeight = if (includeJummahBanner && showSeparateJumuahRow) 66f else if (includeJummahBanner || showSeparateJumuahRow) 70f else 76f
    val headerExtra = if (includeJamat) 38f else 16f
    val tableHeight = headerExtra + totalRows * rowHeight + 12f
    val tableRect = RectF(margin, y, CARD_WIDTH - margin, y + tableHeight)
    val tableBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(145, 10, 26, 23)
    }
    val tableBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = 1.8f
      color = Color.argb(70, 255, 255, 255)
    }
    canvas.drawRoundRect(tableRect, 30f, 30f, tableBgPaint)
    canvas.drawRoundRect(tableRect, 30f, 30f, tableBorderPaint)

    var rowY = y + if (includeJamat) 36f else 14f
    if (includeJamat) {
      val colPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = mutedWhite
        textSize = 21f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
      canvas.drawText("PRAYER", margin + 32f, rowY - 8f, colPaint)
      colPaint.textAlign = Paint.Align.RIGHT
      canvas.drawText("BEGINS", CARD_WIDTH - margin - 210f, rowY - 8f, colPaint)
      colPaint.color = gold
      canvas.drawText("JAMAT", CARD_WIDTH - margin - 32f, rowY - 8f, colPaint)
      rowY += 8f
    }

    val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      textSize = 30f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val arabicNamePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = mutedWhite
      textSize = 26f
      typeface = arabicTypeface
    }
    val timePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      textSize = 30f
      textAlign = Paint.Align.RIGHT
      typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    val jamatPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = gold
      textSize = 29f
      textAlign = Paint.Align.RIGHT
      typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    val dividerPaint = Paint().apply {
      color = Color.argb(42, 255, 255, 255)
      strokeWidth = 1.2f
    }

    PrayerType.entries.forEachIndexed { idx, prayer ->
      val isFridayJumuah = (uiState.isFriday || includeJummahBanner) && prayer == PrayerType.DHUHR
      val centerY = rowY + rowHeight / 2f + 10f
      val displayName = if (isFridayJumuah) "Jumu'ah" else prayer.displayName
      val arabicLabel = if (isFridayJumuah) "الجمعة" else prayer.arabicName
      namePaint.color = if (prayer.isObligatory) Color.WHITE else softWhite
      canvas.drawText(displayName, margin + 32f, centerY, namePaint)
      val nameW = namePaint.measureText(displayName)
      canvas.drawText("   $arabicLabel", margin + 32f + nameW, centerY - 1f, arabicNamePaint)

      val timeText =
        if (schedule != null) {
          PrayerTimeCalculator.formatMinutes(schedule.minutesFor(prayer), settings.use24HourFormat)
        } else {
          "--:--"
        }

      if (includeJamat) {
        timePaint.color = Color.WHITE
        canvas.drawText(timeText, CARD_WIDTH - margin - 210f, centerY, timePaint)
        val jText =
          if (prayer.isObligatory && schedule != null) {
            val jConfig = if (isFridayJumuah) settings.jumuahJamatConfig else settings.jamatFor(prayer)
            PrayerTimeCalculator.formatMinutes(
              PrayerTimeCalculator.jamatMinutesFor(schedule, prayer, jConfig),
              settings.use24HourFormat,
            )
          } else {
            "—"
          }
        canvas.drawText(jText, CARD_WIDTH - margin - 32f, centerY, jamatPaint)
      } else {
        timePaint.color = Color.WHITE
        canvas.drawText(timeText, CARD_WIDTH - margin - 32f, centerY, timePaint)
      }

      if (idx < PrayerType.entries.lastIndex || showSeparateJumuahRow) {
        canvas.drawLine(
          margin + 28f,
          rowY + rowHeight,
          CARD_WIDTH - margin - 28f,
          rowY + rowHeight,
          dividerPaint,
        )
      }
      rowY += rowHeight
    }

    if (showSeparateJumuahRow) {
      val centerY = rowY + rowHeight / 2f + 10f
      namePaint.color = gold
      canvas.drawText("Jumu'ah", margin + 32f, centerY, namePaint)
      val nameW = namePaint.measureText("Jumu'ah")
      canvas.drawText("   الجمعة", margin + 32f + nameW, centerY - 1f, arabicNamePaint)

      val jumuahStart =
        if (schedule != null) {
          PrayerTimeCalculator.formatMinutes(schedule.minutesFor(PrayerType.DHUHR), settings.use24HourFormat)
        } else {
          "--:--"
        }
      val jumuahJamat =
        if (schedule != null) {
          PrayerTimeCalculator.formatMinutes(
            PrayerTimeCalculator.jamatMinutesFor(schedule, PrayerType.DHUHR, settings.jumuahJamatConfig),
            settings.use24HourFormat,
          )
        } else {
          "--:--"
        }
      timePaint.color = softWhite
      canvas.drawText(jumuahStart, CARD_WIDTH - margin - 210f, centerY, timePaint)
      canvas.drawText(jumuahJamat, CARD_WIDTH - margin - 32f, centerY, jamatPaint)
      rowY += rowHeight
    }

    y = tableRect.bottom + 18f

    // 6. Hadith of the Day Box (toggled ON by default)
    val footerTop = CARD_HEIGHT - 160f
    if (includeHadith && y + 110f < footerTop) {
      val hadith: DailyHadith = uiState.dailyHadith
      val isRtl = hadith.language.isRtl
      val maxBoxHeight = (footerTop - y - 16f).coerceAtLeast(130f)
      val hadithBodyTypeface =
        when {
          hadith.language == HadithLanguage.ARABIC -> arabicTypeface
          hadith.language.usesNastaliq -> urduTypeface
          hadith.language == HadithLanguage.HINDI -> Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
          else -> Typeface.create(Typeface.SERIF, Typeface.ITALIC)
        }
      val hadithTitleTypeface =
        when {
          hadith.language == HadithLanguage.ARABIC -> arabicBoldTypeface
          hadith.language.usesNastaliq -> urduBoldTypeface
          else -> Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

      val hadithBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = softWhite
        textSize =
          when {
            hadith.language.usesNastaliq -> 23f
            hadith.language == HadithLanguage.ARABIC -> 26f
            else -> 24f
          }
        typeface = hadithBodyTypeface
      }
      val quoteText = if (isRtl) hadith.text else "“${hadith.text}”"
      val textAvailWidth = (contentWidth - 60f).toInt()
      val hadithLayout =
        StaticLayout.Builder.obtain(quoteText, 0, quoteText.length, hadithBodyPaint, textAvailWidth)
          .setTextDirection(
            if (isRtl) android.text.TextDirectionHeuristics.RTL
            else android.text.TextDirectionHeuristics.LTR
          )
          .setAlignment(Layout.Alignment.ALIGN_NORMAL)
          .setLineSpacing(
            0f,
            when {
              hadith.language.usesNastaliq -> 1.24f
              hadith.language == HadithLanguage.ARABIC -> 1.15f
              else -> 1.08f
            },
          )
          .setMaxLines(if (hadith.language.usesNastaliq) 3 else 4)
          .setEllipsize(android.text.TextUtils.TruncateAt.END)
          .build()

      // Header row has both Section Title and Hadith Reference on opposite ends so the reference never overlaps body text
      val headerHeight = if (hadith.language.usesNastaliq) 58f else 48f
      val bottomPad = if (hadith.language.usesNastaliq) 24f else 20f
      val boxHeight = (headerHeight + hadithLayout.height + bottomPad).coerceAtMost(maxBoxHeight)
      val hadithRect = RectF(margin, y, CARD_WIDTH - margin, y + boxHeight)

      val hBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(135, 15, 38, 34)
      }
      val hStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.6f
        color = Color.argb(95, 229, 193, 88)
      }
      canvas.drawRoundRect(hadithRect, 24f, 24f, hBgPaint)
      canvas.drawRoundRect(hadithRect, 24f, 24f, hStrokePaint)

      val headerBaselineY = y + if (hadith.language.usesNastaliq) 42f else 34f
      val hTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = gold
        textSize = if (isRtl) 22f else 20f
        textAlign = if (isRtl) Paint.Align.RIGHT else Paint.Align.LEFT
        typeface = hadithTitleTypeface
      }
      val titleStr =
        if (isRtl) "\u200F${hadith.language.sectionTitle}" else hadith.language.sectionTitle
      canvas.drawText(
        titleStr,
        if (isRtl) CARD_WIDTH - margin - 30f else margin + 30f,
        headerBaselineY,
        hTitlePaint,
      )

      val hRefPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = mutedWhite
        textSize = if (isRtl) 20f else 19f
        textAlign = if (isRtl) Paint.Align.LEFT else Paint.Align.RIGHT
        typeface = hadithBodyTypeface
      }
      val refStr = if (isRtl) "\u200F${hadith.reference}" else hadith.reference
      canvas.drawText(
        refStr,
        if (isRtl) margin + 30f else CARD_WIDTH - margin - 30f,
        headerBaselineY,
        hRefPaint,
      )

      canvas.save()
      canvas.translate(margin + 30f, y + headerHeight)
      hadithLayout.draw(canvas)
      canvas.restore()
    }

    // 7. Footer Branding Bar: App Logo + App Name + Google Play Store Icon Badge
    val brandTop = CARD_HEIGHT - 144f
    val brandLinePaint = Paint().apply {
      color = Color.argb(55, 255, 255, 255)
      strokeWidth = 1.5f
    }
    canvas.drawLine(margin, brandTop, CARD_WIDTH - margin, brandTop, brandLinePaint)

    val logoSize = 84f
    val logoLeft = margin
    val logoTop = brandTop + 22f
    val logoBitmap = BitmapFactory.decodeResource(context.resources, R.drawable.prayer_app_icon_fg_1795572859891)
    val logoRect = RectF(logoLeft, logoTop, logoLeft + logoSize, logoTop + logoSize)
    if (logoBitmap != null) {
      drawRoundedBitmap(canvas, logoBitmap, logoRect, 20f)
      logoBitmap.recycle()
    }
    val logoBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = 2f
      color = Color.argb(140, 229, 193, 88)
    }
    canvas.drawRoundRect(logoRect, 20f, 20f, logoBorderPaint)

    val appNamePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      textSize = 34f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val appTaglinePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = mutedWhite
      textSize = 22f
    }
    canvas.drawText(context.getString(R.string.app_name), logoLeft + logoSize + 20f, logoTop + 36f, appNamePaint)
    canvas.drawText("Daily Salah · Qibla · Hijri & Desi", logoLeft + logoSize + 20f, logoTop + 68f, appTaglinePaint)

    // Google Play Store Badge on bottom right
    drawPlayStoreBadge(canvas, rightX = CARD_WIDTH - margin, topY = logoTop + 4f)

    return bmp
  }

  private fun drawCenterCrop(canvas: Canvas, src: Bitmap, destW: Float, destH: Float, alpha: Int = 255) {
    val scale = maxOf(destW / src.width.toFloat(), destH / src.height.toFloat())
    val dx = (destW - src.width * scale) / 2f
    val dy = (destH - src.height * scale) / 2f
    val matrix = Matrix().apply {
      setScale(scale, scale)
      postTranslate(dx, dy)
    }
    val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply { this.alpha = alpha }
    canvas.drawBitmap(src, matrix, paint)
  }

  private fun drawRoundedBitmap(canvas: Canvas, src: Bitmap, dest: RectF, radius: Float) {
    val scaled = Bitmap.createScaledBitmap(src, dest.width().toInt(), dest.height().toInt(), true)
    val shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    val shaderMatrix = Matrix().apply { setTranslate(dest.left, dest.top) }
    shader.setLocalMatrix(shaderMatrix)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.shader = shader }
    canvas.drawRoundRect(dest, radius, radius, paint)
    if (scaled != src) scaled.recycle()
  }

  private fun drawPlayStoreBadge(canvas: Canvas, rightX: Float, topY: Float) {
    val badgeW = 292f
    val badgeH = 78f
    val rect = RectF(rightX - badgeW, topY, rightX, topY + badgeH)

    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(235, 16, 18, 22) }
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = 1.8f
      color = Color.argb(145, 255, 255, 255)
    }
    canvas.drawRoundRect(rect, 16f, 16f, bgPaint)
    canvas.drawRoundRect(rect, 16f, 16f, borderPaint)

    // Multi-color Play Store Triangle Logo
    val iconLeft = rect.left + 20f
    val iconTop = rect.top + 17f
    val iconSize = 44f
    val cx = iconLeft
    val cy = iconTop
    val midY = cy + iconSize / 2f

    // Blue left facet
    val bluePath = Path().apply {
      moveTo(cx, cy + 2f)
      lineTo(cx, cy + iconSize - 2f)
      lineTo(cx + iconSize * 0.56f, midY)
      close()
    }
    canvas.drawPath(bluePath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#4285F4") })

    // Green top facet
    val greenPath = Path().apply {
      moveTo(cx, cy + 2f)
      lineTo(cx + iconSize * 0.72f, midY - iconSize * 0.16f)
      lineTo(cx + iconSize * 0.56f, midY)
      close()
    }
    canvas.drawPath(greenPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#34A853") })

    // Red/Coral bottom facet
    val redPath = Path().apply {
      moveTo(cx, cy + iconSize - 2f)
      lineTo(cx + iconSize * 0.56f, midY)
      lineTo(cx + iconSize * 0.72f, midY + iconSize * 0.16f)
      close()
    }
    canvas.drawPath(redPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EA4335") })

    // Yellow tip facet
    val yellowPath = Path().apply {
      moveTo(cx + iconSize * 0.56f, midY)
      lineTo(cx + iconSize * 0.72f, midY - iconSize * 0.16f)
      lineTo(cx + iconSize, midY)
      lineTo(cx + iconSize * 0.72f, midY + iconSize * 0.16f)
      close()
    }
    canvas.drawPath(yellowPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FBBC05") })

    val getItOnPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(190, 255, 255, 255)
      textSize = 15f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val playTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      textSize = 28f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val textX = iconLeft + iconSize + 14f
    canvas.drawText("GET IT ON", textX, rect.top + 30f, getItOnPaint)
    canvas.drawText("Google Play", textX, rect.top + 59f, playTitlePaint)
  }

  private class CustomTypefaceSpan(private val customTypeface: Typeface) : MetricAffectingSpan() {
    override fun updateDrawState(tp: TextPaint) {
      tp.typeface = customTypeface
    }

    override fun updateMeasureState(tp: TextPaint) {
      tp.typeface = customTypeface
    }
  }
}
