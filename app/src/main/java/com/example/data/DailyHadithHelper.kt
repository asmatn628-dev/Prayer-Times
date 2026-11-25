package com.example.data

import com.example.model.HadithLanguage
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DailyHadith(
  val dateKey: String,
  val text: String,
  val reference: String,
  val language: HadithLanguage = HadithLanguage.ENGLISH,
  val isFromWeb: Boolean = false,
)

class DailyHadithHelper {
  suspend fun fetchDailyHadith(
    dateKey: String,
    language: HadithLanguage = HadithLanguage.ENGLISH,
    forceAlternateOffset: Int = 0,
  ): DailyHadith =
    withContext(Dispatchers.IO) {
      val seed = abs(dateKey.hashCode()) + forceAlternateOffset
      val attempts = listOf(0, 3, 7)

      when (language) {
        HadithLanguage.ENGLISH -> {
          for (step in attempts) {
            val hadithNum = ((seed + step) % 42) + 1
            val urls =
              listOf(
                "https://cdn.jsdelivr.net/gh/fawazahmed0/hadith-api@1/editions/eng-nawawi/$hadithNum.min.json",
                "https://cdn.jsdelivr.net/gh/fawazahmed0/hadith-api@1/editions/eng-nawawi/$hadithNum.json",
              )
            for (queryUrl in urls) {
              val fetched = fetchAndParse(dateKey, queryUrl, language)
              if (fetched != null) return@withContext fetched
            }
          }
        }
        HadithLanguage.ARABIC -> {
          for (step in attempts) {
            val hadithNum = ((seed + step) % 42) + 1
            val urls =
              listOf(
                "https://cdn.jsdelivr.net/gh/fawazahmed0/hadith-api@1/editions/ara-nawawi/$hadithNum.min.json",
                "https://cdn.jsdelivr.net/gh/fawazahmed0/hadith-api@1/editions/ara-nawawi/$hadithNum.json",
              )
            for (queryUrl in urls) {
              val fetched = fetchAndParse(dateKey, queryUrl, language)
              if (fetched != null) return@withContext fetched
            }
          }
        }
        HadithLanguage.URDU -> {
          for (step in attempts) {
            val bukhariId = SHORT_BUKHARI_IDS[(seed + step) % SHORT_BUKHARI_IDS.size]
            val urls =
              listOf(
                "https://cdn.jsdelivr.net/gh/fawazahmed0/hadith-api@1/editions/urd-bukhari/$bukhariId.min.json",
                "https://cdn.jsdelivr.net/gh/fawazahmed0/hadith-api@1/editions/urd-bukhari/$bukhariId.json",
              )
            for (queryUrl in urls) {
              val fetched = fetchAndParse(dateKey, queryUrl, language)
              if (fetched != null) return@withContext fetched
            }
          }
        }
        HadithLanguage.HINDI -> {
          for (step in attempts) {
            val hadithNum = ((seed + step) % 42) + 1
            val urls =
              listOf(
                "https://cdn.jsdelivr.net/gh/fawazahmed0/hadith-api@1/editions/eng-nawawi/$hadithNum.min.json",
                "https://cdn.jsdelivr.net/gh/fawazahmed0/hadith-api@1/editions/eng-nawawi/$hadithNum.json",
              )
            for (queryUrl in urls) {
              val engFetched = fetchAndParse(dateKey, queryUrl, HadithLanguage.ENGLISH)
              if (engFetched != null) {
                val translatedHi = translateEnglishToHindi(engFetched.text)
                if (!translatedHi.isNullOrBlank()) {
                  return@withContext DailyHadith(
                    dateKey = dateKey,
                    text = cleanHadithText(translatedHi),
                    reference = "अन-नववी हदीस #$hadithNum",
                    language = HadithLanguage.HINDI,
                    isFromWeb = true,
                  )
                }
              }
            }
          }
        }
      }

      fallbackHadithForDate(dateKey, language, forceAlternateOffset)
    }

  private fun fetchAndParse(
    dateKey: String,
    queryUrl: String,
    language: HadithLanguage,
  ): DailyHadith? {
    val body = httpGetText(queryUrl) ?: return null
    return parseHadithJson(dateKey, body, language)
  }

  private fun translateEnglishToHindi(englishText: String): String? {
    return try {
      val encoded = URLEncoder.encode(englishText, "UTF-8")
      val url =
        "https://translate.googleapis.com/translate_a/single?client=gtx&sl=en&tl=hi&dt=t&q=$encoded"
      val body = httpGetText(url) ?: return null
      parseGoogleTranslateHindi(body)
    } catch (_: Throwable) {
      null
    }
  }

  private fun httpGetText(queryUrl: String): String? {
    return try {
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
          BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
        } else {
          null
        }
      } finally {
        conn.disconnect()
      }
    } catch (_: Throwable) {
      null
    }
  }

  companion object {
    private val SHORT_BUKHARI_IDS =
      listOf(1, 6, 9, 10, 11, 13, 14, 15, 29, 44, 52, 55, 69, 527, 2989, 5027, 6116, 6502)

    private val OFFLINE_EN =
      listOf(
        "The most beloved deed to Allah is the prayer offered on its earliest stated time." to "Sahih al-Bukhari 527",
        "The five daily prayers and one Jumu'ah to the next are expiation for whatever sins come between them." to "Sahih Muslim 233",
        "Actions are judged by intentions, and every person will have what they intended." to "Sahih al-Bukhari 1",
        "Purity is half of faith, and Alhamdulillah fills the scale." to "Sahih Muslim 223",
        "The closest that a servant comes to his Lord is when he is prostrating, so make plenty of supplication." to "Sahih Muslim 482",
        "Make things easy and do not make them difficult; give glad tidings and do not repel people." to "Sahih al-Bukhari 69",
        "Remember Allah in times of ease and He will remember you in times of hardship." to "Jami' at-Tirmidhi 2516",
        "Charity does not decrease wealth, and Allah increases the honor of one who forgives." to "Sahih Muslim 2588",
        "The best among you are those who learn the Quran and teach it." to "Sahih al-Bukhari 5027",
        "Whoever prays Fajr in congregation is under the protection of Allah." to "Sahih Muslim 657",
      )

    private val OFFLINE_AR =
      listOf(
        "أَحَبُّ الأَعْمَالِ إِلَى اللَّهِ الصَّلاَةُ عَلَى وَقْتِهَا." to "صحيح البخاري ٥٢٧",
        "الصَّلَوَاتُ الْخَمْسُ وَالْجُمُعَةُ إِلَى الْجُمُعَةِ كَفَّارَةٌ لِمَا بَيْنَهُنَّ." to "صحيح مسلم ٢٣٣",
        "إِنَّمَا الأَعْمَالُ بِالنِّيَّاتِ، وَإِنَّمَا لِكُلِّ امْرِئٍ مَا نَوَى." to "صحيح البخاري ١",
        "الطُّهُورُ شَطْرُ الإِيمَانِ وَالْحَمْدُ لِلَّهِ تَمْلأُ الْمِيزَانَ." to "صحيح مسلم ٢٢٣",
        "أَقْرَبُ مَا يَكُونُ الْعَبْدُ مِنْ رَبِّهِ وَهُوَ سَاجِدٌ فَأَكْثِرُوا الدُّعَاءَ." to "صحيح مسلم ٤٨٢",
        "يَسِّرُوا وَلاَ تُعَسِّرُوا، وَبَشِّرُوا وَلاَ تُنَفِّرُوا." to "صحيح البخاري ٦٩",
        "تَعَرَّفْ إِلَى اللَّهِ فِي الرَّخَاءِ يَعْرِفْكَ فِي الشِّدَّةِ." to "جامع الترمذي ٢٥١٦",
        "مَا نَقَصَتْ صَدَقَةٌ مِنْ مَالٍ، وَمَا زَادَ اللَّهُ عَبْدًا بِعَفْوٍ إِلَّا عِزًّا." to "صحيح مسلم ٢٥٨٨",
        "خَيْرُكُمْ مَنْ تَعَلَّمَ الْقُرْآنَ وَعَلَّمَهُ." to "صحيح البخاري ٥٠٢٧",
        "مَنْ صَلَّى الصُّبْحَ فَهُوَ فِي ذِمَّةِ اللَّهِ." to "صحيح مسلم ٦٥٧",
      )

    private val OFFLINE_UR =
      listOf(
        "اللہ کے نزدیک سب سے محبوب عمل نماز کو اس کے وقت پر ادا کرنا ہے۔" to "صحیح البخاری 527",
        "پانچوں نمازیں اور ایک جمعہ دوسرے جمعہ تک درمیان کے گناہوں کا کفارہ ہیں۔" to "صحیح مسلم 233",
        "اعمال کا دارومدار نیتوں پر ہے اور ہر شخص کو وہی ملے گا جس کی اس نے نیت کی۔" to "صحیح البخاری 1",
        "پاکیزگی آدھا ایمان ہے اور الحمد للہ ترازو کو بھر دیتا ہے۔" to "صحیح مسلم 223",
        "بندہ اپنے رب کے سب سے زیادہ قریب سجدے کی حالت میں ہوتا ہے، لہٰذا کثرت سے دعا کرو۔" to "صحیح مسلم 482",
        "آسانی پیدا کرو اور تنگی نہ ڈالو، خوشخبری سناؤ اور نفرت نہ پھیلاؤ۔" to "صحیح البخاری 69",
        "آسانی کے وقت اللہ کو یاد رکھو، وہ مشکل میں تمہیں یاد رکھے گا۔" to "جامع الترمذی 2516",
        "صدقہ مال کو کم نہیں کرتا اور معاف کرنے سے اللہ بندے کی عزت بڑھاتا ہے۔" to "صحیح مسلم 2588",
        "تم میں سے بہترین وہ ہے جو قرآن سیکھے اور سکھائے۔" to "صحیح البخاری 5027",
        "جس نے فجر کی نماز باجماعت ادا کی وہ اللہ کی حفاظت میں ہے۔" to "صحیح مسلم 657",
      )

    private val OFFLINE_HI =
      listOf(
        "अल्लाह को सबसे प्रिय कार्य समय पर अदा की गई नमाज़ है।" to "सहीह अल-बुख़ारी 527",
        "पाँचों वक़्त की नमाज़ें और एक जुमा से अगला जुमा बीच के गुनाहों का कफ़्फ़ारा हैं।" to "सहीह मुस्लिम 233",
        "सभी कर्म नीयत पर निर्भर करते हैं, और हर व्यक्ति को वही मिलता है जिसकी वह नीयत करता है।" to "सहीह अल-बुख़ारी 1",
        "पाकीज़गी आधा ईमान है, और अल्हम्दुलिल्लाह तराज़ू को भर देता है।" to "सहीह मुस्लिम 223",
        "बंदा अपने रब के सबसे क़रीब सजदे में होता है, इसलिए खूब दुआ किया करो।" to "सहीह मुस्लिम 482",
        "आसानी पैदा करो और कठिनाई न डालो, खुशख़बरी दो और लोगों को दूर न करो।" to "सहीह अल-बुख़ारी 69",
        "आसानी के समय अल्लाह को याद रखो, कठिनाई में वह तुम्हें याद रखेगा।" to "तिर्मिज़ी 2516",
        "सदक़ा धन को कम नहीं करता, और माफ़ करने से अल्लाह सम्मान बढ़ाता है।" to "सहीह मुस्लिम 2588",
        "तुममें सबसे बेहतर वह है जो क़ुरआन सीखे और सिखाए।" to "सहीह अल-बुख़ारी 5027",
        "जिसने फ़ज्र की नमाज़ जमात से पढ़ी वह अल्लाह की हिफ़ाज़त में है।" to "सहीह मुस्लिम 657",
      )

    fun fallbackHadithForDate(
      dateKey: String,
      language: HadithLanguage = HadithLanguage.ENGLISH,
      offset: Int = 0,
    ): DailyHadith {
      val list =
        when (language) {
          HadithLanguage.ENGLISH -> OFFLINE_EN
          HadithLanguage.ARABIC -> OFFLINE_AR
          HadithLanguage.URDU -> OFFLINE_UR
          HadithLanguage.HINDI -> OFFLINE_HI
        }
      val idx = (abs(dateKey.hashCode()) + offset) % list.size
      val (text, ref) = list[idx]
      return DailyHadith(
        dateKey = dateKey,
        text = text,
        reference = ref,
        language = language,
        isFromWeb = false,
      )
    }

    internal fun parseHadithJson(
      dateKey: String,
      jsonBody: String,
      language: HadithLanguage = HadithLanguage.ENGLISH,
    ): DailyHadith? {
      return try {
        val root = MiniJsonParser(jsonBody).parseValue() as? Map<*, *> ?: return null
        val metadata = root["metadata"] as? Map<*, *>
        val bookName = metadata?.get("name")?.toString()?.trim().orEmpty()
        val hadiths = root["hadiths"] as? List<*> ?: return null
        val first = hadiths.firstOrNull() as? Map<*, *> ?: return null
        val rawText = first["text"]?.toString()?.trim().orEmpty()
        if (rawText.isBlank()) return null

        val number = first["hadithnumber"]?.toString()?.trim().orEmpty()
        val cleanedText = cleanHadithText(rawText)
        val localizedBook =
          when (language) {
            HadithLanguage.ARABIC ->
              if (bookName.contains("Nawawi", ignoreCase = true) || bookName.contains("نووي")) "الأربعون النووية"
              else if (bookName.contains("Bukhari", ignoreCase = true) || bookName.contains("البخاري")) "صحيح البخاري"
              else bookName.ifBlank { "الحديث النبوي" }
            HadithLanguage.URDU ->
              if (bookName.contains("Bukhari", ignoreCase = true)) "صحیح البخاری"
              else bookName.ifBlank { "احادیثِ مبارکہ" }
            HadithLanguage.HINDI ->
              if (bookName.contains("Bukhari", ignoreCase = true)) "सहीह अल-बुख़ारी"
              else "हदीस"
            HadithLanguage.ENGLISH -> bookName
          }

        val refLabel =
          when {
            localizedBook.isNotBlank() && number.isNotBlank() -> "$localizedBook #$number"
            localizedBook.isNotBlank() -> localizedBook
            number.isNotBlank() -> "Hadith #$number"
            else -> language.sectionTitle
          }

        DailyHadith(
          dateKey = dateKey,
          text = cleanedText,
          reference = refLabel,
          language = language,
          isFromWeb = true,
        )
      } catch (_: Throwable) {
        null
      }
    }

    internal fun parseGoogleTranslateHindi(jsonBody: String): String? {
      return try {
        val outer = MiniJsonParser(jsonBody).parseValue() as? List<*> ?: return null
        val sentences = outer.firstOrNull() as? List<*> ?: return null
        val sb = StringBuilder()
        for (entry in sentences) {
          val pair = entry as? List<*> ?: continue
          val part = pair.firstOrNull()?.toString() ?: continue
          sb.append(part)
        }
        val result = sb.toString().trim()
        result.ifBlank { null }
      } catch (_: Throwable) {
        null
      }
    }

    internal fun cleanHadithText(raw: String, maxChars: Int = 220): String {
      val collapsed =
        raw
          .replace(Regex("\\s+"), " ")
          .replace(Regex("^It was narrated [^:]*:\\s*"), "")
          .trim()
      if (collapsed.length <= maxChars) return collapsed
      val clipped = collapsed.substring(0, maxChars - 1)
      val lastPeriod = maxOf(clipped.lastIndexOf('.'), clipped.lastIndexOf('۔'), clipped.lastIndexOf('।'))
      if (lastPeriod >= maxChars / 2) {
        return clipped.substring(0, lastPeriod + 1)
      }
      val lastSpace = clipped.lastIndexOf(' ')
      return if (lastSpace > 40) "${clipped.substring(0, lastSpace).trimEnd(',', ';', ':', '،')}…"
      else "$clipped…"
    }
  }
}
