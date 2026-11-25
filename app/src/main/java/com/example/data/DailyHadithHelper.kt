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
  val hadithIndex: Int = 0,
)

data class AuthenticatedHadithEntry(
  val id: String,
  val bukhariId: Int?,
  val enText: String,
  val enRef: String,
  val arText: String,
  val arRef: String,
  val urText: String,
  val urRef: String,
  val paText: String,
  val paRef: String,
  val skrText: String,
  val skrRef: String,
  val hiText: String,
  val hiRef: String,
) {
  fun textFor(language: HadithLanguage): String =
    when (language) {
      HadithLanguage.ENGLISH -> enText
      HadithLanguage.ARABIC -> arText
      HadithLanguage.URDU -> urText
      HadithLanguage.PUNJABI -> paText
      HadithLanguage.SARAIKI -> skrText
      HadithLanguage.HINDI -> hiText
    }

  fun refFor(language: HadithLanguage): String =
    when (language) {
      HadithLanguage.ENGLISH -> enRef
      HadithLanguage.ARABIC -> arRef
      HadithLanguage.URDU -> urRef
      HadithLanguage.PUNJABI -> paRef
      HadithLanguage.SARAIKI -> skrRef
      HadithLanguage.HINDI -> hiRef
    }
}

class DailyHadithHelper {
  suspend fun fetchDailyHadith(
    dateKey: String,
    language: HadithLanguage = HadithLanguage.ENGLISH,
    forceAlternateOffset: Int = 0,
  ): DailyHadith =
    withContext(Dispatchers.IO) {
      // Return the 100% verified, cross-language synchronized Hadith for the exact index
      // so English, Arabic, Urdu, Punjabi, Saraiki, and Hindi always display the exact same authentic Hadith
      // without clipping or machine-translation distortion.
      getSynchronizedHadith(
        dateKey = dateKey,
        language = language,
        offset = forceAlternateOffset,
      )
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
    val AUTHENTIC_HADITH_CATALOG: List<AuthenticatedHadithEntry> =
      listOf(
        AuthenticatedHadithEntry(
          id = "bukhari_527",
          bukhariId = 527,
          enText = "The most beloved deed to Allah is the prayer offered at its earliest stated time.",
          enRef = "Sahih al-Bukhari 527",
          arText = "أَحَبُّ الأَعْمَالِ إِلَى اللَّهِ الصَّلاَةُ عَلَى وَقْتِهَا.",
          arRef = "صحيح البخاري ٥٢٧",
          urText = "اللہ کے نزدیک سب سے محبوب عمل نماز کو اس کے وقت پر ادا کرنا ہے۔",
          urRef = "صحیح البخاری 527",
          paText = "اللہ دے نیڑے سبھ توں پیارا عمل نماز نوں اوہدے ویلے سر پڑھنا اے۔",
          paRef = "صحیح البخاری 527",
          skrText = "اللہ دے نزدیک ساریاں توں ودھ پیارا عمل نماز کوں اوہدے ویلے تے ادا کرݨ ہے۔",
          skrRef = "صحیح البخاری 527",
          hiText = "अल्लाह को सबसे प्रिय कार्य समय पर अदा की गई नमाज़ है।",
          hiRef = "सहीह अल-बुख़ारी 527",
        ),
        AuthenticatedHadithEntry(
          id = "muslim_233",
          bukhariId = null,
          enText = "The five daily prayers and one Jumu'ah to the next are expiation for whatever minor sins come between them, so long as major sins are avoided.",
          enRef = "Sahih Muslim 233",
          arText = "الصَّلَوَاتُ الْخَمْسُ وَالْجُمُعَةُ إِلَى الْجُمُعَةِ كَفَّارَةٌ لِمَا بَيْنَهُنَّ مَا لَمْ تُغْشَ الْكَبَائِرُ.",
          arRef = "صحيح مسلم ٢٣٣",
          urText = "پانچوں نمازیں اور ایک جمعہ دوسرے جمعہ تک اپنے درمیان کے گناہوں کا کفارہ ہیں، جب تک کبیرہ گناہوں سے بچا جائے۔",
          urRef = "صحیح مسلم 233",
          paText = "پنجے نمازاں تے اک جمعہ دوجے جمعے تائیں وچکارلے گناہواں دا کفارہ نیں، جدوں تائیں وڈے گناہواں توں بچیا جاوے۔",
          paRef = "صحیح مسلم 233",
          skrText = "پنجے نمازاں اتے ہک جمعہ ݙوجھے جمعے تئیں آپݨے وچلے گناہاں دا کفارہ ہن، جے تئیں وݙے گناہاں توں بچیا ونڄے۔",
          skrRef = "صحیح مسلم 233",
          hiText = "पाँचों वक़्त की नमाज़ें और एक जुमा से अगला जुमा बीच के गुनाहों का कफ़्फ़ारा हैं, जब तक बड़े गुनाहों से बचा जाए।",
          hiRef = "सहीह मुस्लिम 233",
        ),
        AuthenticatedHadithEntry(
          id = "bukhari_1",
          bukhariId = 1,
          enText = "Actions are judged by intentions, and every person will have only what they intended.",
          enRef = "Sahih al-Bukhari 1",
          arText = "إِنَّمَا الأَعْمَالُ بِالنِّيَّاتِ، وَإِنَّمَا لِكُلِّ امْرِئٍ مَا نَوَى.",
          arRef = "صحيح البخاري ١",
          urText = "اعمال کا دارومدار نیتوں پر ہے اور ہر شخص کو وہی ملے گا جس کی اس نے نیت کی۔",
          urRef = "صحیح البخاری 1",
          paText = "عملاں دا دارومدار نیتاں اُتے اے تے ہر بندے نوں اوہی ملے گا جیہڑی اوہنے نیت کیتی۔",
          paRef = "صحیح البخاری 1",
          skrText = "عملاں دا دارومدار نیتاں تے ہے اتے ہر بندے کوں اوہو کجھ ملسی جیندے دی اوں نیت کیتی۔",
          skrRef = "صحیح البخاری 1",
          hiText = "सभी कर्म नीयत पर निर्भर करते हैं, और हर व्यक्ति को वही मिलेगा जिसकी उसने नीयत की।",
          hiRef = "सहीह अल-बुख़ारी 1",
        ),
        AuthenticatedHadithEntry(
          id = "muslim_223",
          bukhariId = null,
          enText = "Purity is half of faith, and saying 'Alhamdulillah' (Praise be to Allah) fills the scale of good deeds.",
          enRef = "Sahih Muslim 223",
          arText = "الطُّهُورُ شَطْرُ الإِيمَانِ، وَالْحَمْدُ لِلَّهِ تَمْلأُ الْمِيزَانَ.",
          arRef = "صحيح مسلم ٢٢٣",
          urText = "پاکیزگی آدھا ایمان ہے اور الحمد للہ کہنا نیکیوں کے ترازو کو بھر دیتا ہے۔",
          urRef = "صحیح مسلم 223",
          paText = "پاکیزگی ادھا ایمان اے تے الحمد للہ آکھنا نیکیاں دے ترازو نوں بھر دیندا اے۔",
          paRef = "صحیح مسلم 223",
          skrText = "پاکیزگی ادھا ایمان ہے اتے الحمد للہ آکھݨ نال نیکیاں دا ترازو بھر ویندے۔",
          skrRef = "صحیح مسلم 223",
          hiText = "पाकीज़गी आधा ईमान है, और 'अल्हम्दुलिल्लाह' कहना नेकियों के तराज़ू को भर देता है।",
          hiRef = "सहीह मुस्लिम 223",
        ),
        AuthenticatedHadithEntry(
          id = "muslim_482",
          bukhariId = null,
          enText = "The closest that a servant comes to his Lord is when he is prostrating (in Sajdah), so make plenty of supplication.",
          enRef = "Sahih Muslim 482",
          arText = "أَقْرَبُ مَا يَكُونُ الْعَبْدُ مِنْ رَبِّهِ وَهُوَ سَاجِدٌ فَأَكْثِرُوا الدُّعَاءَ.",
          arRef = "صحيح مسلم ٤٨٢",
          urText = "بندہ اپنے رب کے سب سے زیادہ قریب سجدے کی حالت میں ہوتا ہے، لہٰذا سجدے میں کثرت سے دعا کیا کرو۔",
          urRef = "صحیح مسلم 482",
          paText = "بندہ اپنے رب دے سبھ توں ودھ نیڑے سجدے دی حالت وچ ہوندا اے، ایس لئی سجدے وچ بہتی دعا منگیا کرو۔",
          paRef = "صحیح مسلم 482",
          skrText = "بندہ آپݨے رب دے ساریاں توں ودھ نزدیک سجدے دی حالت اچ ہوندے، ایندے واسطے سجدے اچ ڈھیر دعا منگیا کرو۔",
          skrRef = "صحیح مسلم 482",
          hiText = "बंदा अपने रब के सबसे क़रीब सजदे की हालत में होता है, इसलिए सजदे में खूब दुआ किया करो।",
          hiRef = "सहीह मुस्लिम 482",
        ),
        AuthenticatedHadithEntry(
          id = "bukhari_69",
          bukhariId = 69,
          enText = "Make things easy and do not make them difficult; give glad tidings and do not repel people.",
          enRef = "Sahih al-Bukhari 69",
          arText = "يَسِّرُوا وَلاَ تُعَسِّرُوا، وَبَشِّرُوا وَلاَ تُنَفِّرُوا.",
          arRef = "صحيح البخاري ٦٩",
          urText = "آسانی پیدا کرو اور تنگی نہ ڈالو، خوشخبری سناؤ اور لوگوں کو متنفر نہ کرو۔",
          urRef = "صحیح البخاری 69",
          paText = "آسانی پیدا کرو تے اوکھ نہ پاؤ، خوشخبری سناؤ تے لوکاں نوں دور نہ کرو۔",
          paRef = "صحیح البخاری 69",
          skrText = "سہولت پیدا کرو اتے اوکھ نہ پاؤ، خوشخبری سݨاؤ اتے لوکاں کوں متنفر نہ کرو۔",
          skrRef = "صحیح البخاری 69",
          hiText = "आसानी पैदा करो और कठिनाई न डालो, खुशख़बरी दो और लोगों को दूर न करो।",
          hiRef = "सहीह अल-बुख़ारी 69",
        ),
        AuthenticatedHadithEntry(
          id = "tirmidhi_2516",
          bukhariId = null,
          enText = "Be mindful of Allah and He will protect you. Remember Allah in times of ease and He will remember you in times of hardship.",
          enRef = "Jami' at-Tirmidhi 2516",
          arText = "احْفَظِ اللَّهَ يَحْفَظْكَ، تَعَرَّفْ إِلَى اللَّهِ فِي الرَّخَاءِ يَعْرِفْكَ فِي الشِّدَّةِ.",
          arRef = "جامع الترمذي ٢٥١٦",
          urText = "اللہ کے احکام کی حفاظت کرو، وہ تمہاری حفاظت فرمائے گا؛ آسانی کے وقت اللہ کو یاد رکھو، وہ مشکل میں تمہیں یاد رکھے گا۔",
          urRef = "جامع الترمذی 2516",
          paText = "اللہ دے حکماں دی راکھی کرو، اوہ تہاڈی راکھی کرے گا؛ سوکھے ویلے اللہ نوں یاد رکھو، اوہ اوکھے ویلے تہانوں یاد رکھے گا۔",
          paRef = "جامع الترمذی 2516",
          skrText = "اللہ دے حکماں دی حفاظت کرو، اوہ تہاݙی حفاظت کریسی؛ سوکھے ویلے اللہ کوں یاد رکھو، اوہ اوکھے ویلے تہاکوں یاد رکھیسی۔",
          skrRef = "جامع الترمذی 2516",
          hiText = "अल्लाह के हुक्मों की हिफ़ाज़त करो, वह तुम्हारी हिफ़ाज़त करेगा; आसानी के समय अल्लाह को याद रखो, कठिनाई में वह तुम्हें याद रखेगा।",
          hiRef = "जामिअ तिर्मिज़ी 2516",
        ),
        AuthenticatedHadithEntry(
          id = "muslim_2588",
          bukhariId = null,
          enText = "Charity does not decrease wealth, no one forgives another except that Allah increases his honor, and no one humbles himself for Allah except that Allah raises his rank.",
          enRef = "Sahih Muslim 2588",
          arText = "مَا نَقَصَتْ صَدَقَةٌ مِنْ مَالٍ، وَمَا زَادَ اللَّهُ عَبْدًا بِعَفْوٍ إِلَّا عِزًّا، وَمَا تَوَاضَعَ أَحَدٌ لِلَّهِ إِلَّا رَفَعَهُ اللَّهُ.",
          arRef = "صحيح مسلم ٢٥٨٨",
          urText = "صدقہ مال کو کم نہیں کرتا، معاف کرنے سے اللہ بندے کی عزت ہی بڑھاتا ہے، اور جو اللہ کے لیے عاجزی اختیار کرتا ہے اللہ اس کا مرتبہ بلند فرماتا ہے۔",
          urRef = "صحیح مسلم 2588",
          paText = "صدقہ مال نوں گھٹ نہیں کردا، معاف کرن نال اللہ بندے دی عزت ہور ودھاؤندا اے، تے جیہڑا اللہ لئی عاجزی کردا اے اللہ اوہدا درجہ اُچا فرماؤندا اے۔",
          paRef = "صحیح مسلم 2588",
          skrText = "صدقہ مال کوں گھٹ نئیں کریندا، معاف کرݨ نال اللہ بندے دی عزت ودھیندے، اتے جیہڑا اللہ کیتے عاجزی اختیار کریندے اللہ اوہدا رتبہ اُچا فرمیندے۔",
          skrRef = "صحیح مسلم 2588",
          hiText = "सदक़ा धन को कम नहीं करता, माफ़ करने से अल्लाह बंदे का सम्मान बढ़ाता है, और जो अल्लाह के लिए विनम्रता अपनाता है अल्लाह उसका दर्जा बुलंद करता है।",
          hiRef = "सहीह मुस्लिम 2588",
        ),
        AuthenticatedHadithEntry(
          id = "bukhari_5027",
          bukhariId = 5027,
          enText = "The best among you are those who learn the Qur'an and teach it to others.",
          enRef = "Sahih al-Bukhari 5027",
          arText = "خَيْرُكُمْ مَنْ تَعَلَّمَ الْقُرْآنَ وَعَلَّمَهُ.",
          arRef = "صحيح البخاري ٥٠٢٧",
          urText = "تم میں سے بہترین شخص وہ ہے جو قرآن سیکھے اور دوسرے لوگوں کو سکھائے۔",
          urRef = "صحیح البخاری 5027",
          paText = "تہاڈے وچوں سبھ توں چنگا اوہ اے جیہڑا قرآن سکھے تے دوجیاں نوں سکھاوے۔",
          paRef = "صحیح البخاری 5027",
          skrText = "تہاݙے وچوں ساریاں توں چنگا اوہ ہے جیہڑا قرآن سکھے اتے ٻیاں کوں سکھاوے۔",
          skrRef = "صحیح البخاری 5027",
          hiText = "तुममें सबसे बेहतर वह है जो क़ुरआन सीखे और दूसरों को सिखाए।",
          hiRef = "सहीह अल-बुख़ारी 5027",
        ),
        AuthenticatedHadithEntry(
          id = "muslim_657",
          bukhariId = null,
          enText = "Whoever prays the morning prayer (Fajr) is under the protection and care of Allah.",
          enRef = "Sahih Muslim 657",
          arText = "مَنْ صَلَّى الصُّبْحَ فَهُوَ فِي ذِمَّةِ اللَّهِ.",
          arRef = "صحيح مسلم ٦٥٧",
          urText = "جس شخص نے فجر کی نماز ادا کی وہ اللہ کے ذمہ اور اس کی حفاظت میں ہے۔",
          urRef = "صحیح مسلم 657",
          paText = "جیہڑے بندے نے فجر دی نماز پڑھی اوہ اللہ دے ذمے تے اوہدی راکھی وچ اے۔",
          paRef = "صحیح مسلم 657",
          skrText = "جئیں بندے فجر دی نماز پڑھی اوہ اللہ دے ذمے اتے اوہدی امان اچ ہے۔",
          skrRef = "صحیح مسلم 657",
          hiText = "जिसने फ़ज्र की नमाज़ अदा की वह अल्लाह की ज़िम्मेदारी और हिफ़ाज़त में है।",
          hiRef = "सहीह मुस्लिम 657",
        ),
        AuthenticatedHadithEntry(
          id = "bukhari_6407",
          bukhariId = 6407,
          enText = "The example of the one who remembers his Lord and the one who does not remember his Lord is like that of the living and the dead.",
          enRef = "Sahih al-Bukhari 6407",
          arText = "مَثَلُ الَّذِي يَذْكُرُ رَبَّهُ وَالَّذِي لاَ يَذْكُرُ رَبَّهُ مَثَلُ الْحَيِّ وَالْمَيِّتِ.",
          arRef = "صحيح البخاري ٦٤٠٧",
          urText = "اس شخص کی مثال جو اپنے رب کو یاد کرتا ہے اور جو اپنے رب کو یاد نہیں کرتا، زندہ اور مردہ کی طرح ہے۔",
          urRef = "صحیح البخاری 6407",
          paText = "اوہ بندہ جیہڑا اپنے رب نوں یاد کردا اے تے جیہڑا یاد نہیں کردا، اوہناں دی مثال جیوندے تے موئے جیہی اے۔",
          paRef = "صحیح البخاری 6407",
          skrText = "اوں بندے دی مثال جیہڑا آپݨے رب کوں یاد کریندے اتے جیہڑا یاد نئیں کریندا، جیوندے اتے مردے آلی کار ہے۔",
          skrRef = "صحیح البخاری 6407",
          hiText = "जो व्यक्ति अपने रब को याद करता है और जो अपने रब को याद नहीं करता, उनकी मिसाल ज़िंदा और मुर्दा जैसी है।",
          hiRef = "सहीह अल-बुख़ारी 6407",
        ),
        AuthenticatedHadithEntry(
          id = "bukhari_6405",
          bukhariId = 6405,
          enText = "Two words are light on the tongue, weigh heavily in the balance, and are beloved to the Most Merciful: SubhanAllahi wa bihamdihi, SubhanAllahil-Azim.",
          enRef = "Sahih al-Bukhari 6406",
          arText = "كَلِمَتَانِ خَفِيفَتَانِ عَلَى اللِّسَانِ، ثَقِيلَتَانِ فِي الْمِيزَانِ، حَبِيبَتَانِ إِلَى الرَّحْمَنِ: سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ.",
          arRef = "صحيح البخاري ٦٤٠٦",
          urText = "دو کلمے زبان پر ہلکے، ترازو میں بھاری اور رحمٰن کو بہت محبوب ہیں: سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ۔",
          urRef = "صحیح البخاری 6406",
          paText = "دو بول زبان اُتے ہلکے، ترازو وچ بھارے تے رحمٰن نوں بوہت پیارے نیں: سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ۔",
          paRef = "صحیح البخاری 6406",
          skrText = "ݙو کلمے زبان تے ہلکے، ترازو اچ بھارے اتے رحمٰن کوں ٻہوں پیارے ہن: سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ۔",
          skrRef = "صحیح البخاری 6406",
          hiText = "दो कलमे ज़बान पर हल्के, तराज़ू में भारी और रहमान को बेहद प्रिय हैं: सुब्हानल्लाहि व बिहम्दिही, सुब्हानल्लाहिल-अज़ीम।",
          hiRef = "सहीह अल-बुख़ारी 6406",
        ),
        AuthenticatedHadithEntry(
          id = "bukhari_6502",
          bukhariId = 6502,
          enText = "My servant does not draw nearer to Me with anything more beloved to Me than the religious duties I have enjoined upon him.",
          enRef = "Sahih al-Bukhari 6502",
          arText = "وَمَا تَقَرَّبَ إِلَيَّ عَبْدِي بِشَيْءٍ أَحَبَّ إِلَيَّ مِمَّا افْتَرَضْتُ عَلَيْهِ.",
          arRef = "صحيح البخاري ٦٥٠٢",
          urText = "میرا بندہ جن چیزوں کے ذریعے میرا قرب حاصل کرتا ہے، ان میں مجھے سب سے زیادہ محبوب وہ فرائض ہیں جو میں نے اس پر لازم کیے ہیں۔",
          urRef = "صحیح البخاری 6502",
          paText = "میرا بندہ جنہاں عملاں نال میرے نیڑے ہوندا اے، اوہناں وچوں مینوں سبھ توں پیارے اوہ فرض نیں جیہڑے میں اوہدے اُتے لازم کیتے نیں۔",
          paRef = "صحیح البخاری 6502",
          skrText = "میݙا بندہ جنہاں شیواں نال میݙے نزدیک تھیندے، انہاں وچوں میکوں ساریاں توں ودھ پیارے اوہ فرض ہن جیہڑے میں اوہدے تے لازم کیتے ہن۔",
          skrRef = "صحیح البخاری 6502",
          hiText = "मेरा बंदा जिन चीज़ों से मेरा क़ुर्ब हासिल करता है, उनमें मुझे सबसे अधिक प्रिय वे फ़र्ज़ हैं जो मैंने उस पर अनिवार्य किए हैं।",
          hiRef = "सहीह अल-बुख़ारी 6502",
        ),
        AuthenticatedHadithEntry(
          id = "bukhari_13",
          bukhariId = 13,
          enText = "None of you truly believes until he loves for his brother what he loves for himself.",
          enRef = "Sahih al-Bukhari 13",
          arText = "لاَ يُؤْمِنُ أَحَدُكُمْ حَتَّى يُحِبَّ لأَخِيهِ مَا يُحِبُّ لِنَفْسِهِ.",
          arRef = "صحيح البخاري ١٣",
          urText = "تم میں سے کوئی شخص اس وقت تک کامل مومن نہیں ہو سکتا جب تک اپنے بھائی کے لیے بھی وہی پسند نہ کرے جو اپنے لیے پسند کرتا ہے۔",
          urRef = "صحیح البخاری 13",
          paText = "تہاڈے وچوں کوئی بندہ اودوں تائیں پورا مومن نہیں ہو سکدا جدوں تائیں اپنے بھرا لئی وی اوہی پسند نہ کرے جیہڑا اپنے لئی پسند کردا اے۔",
          paRef = "صحیح البخاری 13",
          skrText = "تہاݙے وچوں کوئی بندہ اوں ویلے تئیں کامل مومن نئیں تھی سڳدا جے تئیں آپݨے بھرا واسطے وی اوہو پسند نہ کرے جیہڑا آپݨے واسطے پسند کریندے۔",
          skrRef = "صحیح البخاری 13",
          hiText = "तुममें से कोई व्यक्ति उस समय तक कामिल मोमिन नहीं हो सकता जब तक अपने भाई के लिए भी वही पसंद न करे जो अपने लिए पसंद करता है।",
          hiRef = "सहीह अल-बुख़ारी 13",
        ),
        AuthenticatedHadithEntry(
          id = "bukhari_6018",
          bukhariId = 6018,
          enText = "Whoever believes in Allah and the Last Day, let him speak good or remain silent.",
          enRef = "Sahih al-Bukhari 6018",
          arText = "مَنْ كَانَ يُؤْمِنُ بِاللَّهِ وَالْيَوْمِ الآخِرِ فَلْيَقُلْ خَيْرًا أَوْ لِيَصْمُتْ.",
          arRef = "صحيح البخاري ٦٠١٨",
          urText = "جو شخص اللہ اور آخرت کے دن پر ایمان رکھتا ہے، اسے چاہیے کہ اچھی بات کہے یا خاموش رہے۔",
          urRef = "صحیح البخاری 6018",
          paText = "جیہڑا بندہ اللہ تے آخرت دے دن اُتے ایمان رکھدا اے، اوہنوں چاہیدا اے کہ چنگی گل آکھے یا چُپ رہوے۔",
          paRef = "صحیح البخاری 6018",
          skrText = "جیہڑا بندہ اللہ اتے آخرت دے ݙینہہ تے ایمان رکھدے، اوکوں چاہیدا ہے جو چنگی ڳالھ کرے یا چُپ راہوے۔",
          skrRef = "صحیح البخاری 6018",
          hiText = "जो व्यक्ति अल्लाह और आख़िरत के दिन पर ईमान रखता है, उसे चाहिए कि भलाई की बात कहे या चुप रहे।",
          hiRef = "सहीह अल-बुख़ारी 6018",
        ),
        AuthenticatedHadithEntry(
          id = "bukhari_6116",
          bukhariId = 6116,
          enText = "A man said to the Prophet (peace be upon him), 'Advise me!' The Prophet said, 'Do not become angry.' He repeated his request several times, and he said, 'Do not become angry.'",
          enRef = "Sahih al-Bukhari 6116",
          arText = "أَنَّ رَجُلاً قَالَ لِلنَّبِيِّ صلى الله عليه وسلم أَوْصِنِي. قَالَ: لاَ تَغْضَبْ. فَرَدَّدَ مِرَارًا، قَالَ: لاَ تَغْضَبْ.",
          arRef = "صحيح البخاري ٦١١٦",
          urText = "ایک شخص نے نبی کریم ﷺ سے عرض کیا: مجھے نصیحت فرمائیے۔ آپ ﷺ نے فرمایا: غصہ نہ کیا کرو۔ اس نے کئی بار عرض کیا، آپ ﷺ نے فرمایا: غصہ نہ کیا کرو۔",
          urRef = "صحیح البخاری 6116",
          paText = "اک بندے نے نبی کریم ﷺ نوں عرض کیتا: مینوں نصیحت کرو۔ آپ ﷺ نے فرمایا: غصہ نہ کریا کرو۔ اوہنے کئی واری پچھیا، آپ ﷺ نے فرمایا: غصہ نہ کریا کرو۔",
          paRef = "صحیح البخاری 6116",
          skrText = "ہک بندے نبی کریم ﷺ کوں عرض کیتی: میکوں نصیحت فرماؤ۔ آپ ﷺ نے فرمایا: کاوڑ نہ کریا کرو۔ اوں کئی واری پچھیا، آپ ﷺ نے فرمایا: کاوڑ نہ کریا کرو۔",
          skrRef = "صحیح البخاری 6116",
          hiText = "एक व्यक्ति ने नबी करीम ﷺ से अर्ज़ किया: मुझे नसीहत कीजिए। आप ﷺ ने फ़रमाया: ग़ुस्सा मत करो। उसने कई बार पूछा, आप ﷺ ने फ़रमाया: ग़ुस्सा मत करो।",
          hiRef = "सहीह अल-बुख़ारी 6116",
        ),
        AuthenticatedHadithEntry(
          id = "bukhari_10",
          bukhariId = 10,
          enText = "A Muslim is the one from whose tongue and hand other Muslims are safe.",
          enRef = "Sahih al-Bukhari 10",
          arText = "الْمُسْلِمُ مَنْ سَلِمَ الْمُسْلِمُونَ مِنْ لِسَانِهِ وَيَدِهِ.",
          arRef = "صحيح البخاري ١٠",
          urText = "مسلمان وہ ہے جس کی زبان اور ہاتھ سے دوسرے مسلمان محفوظ رہیں۔",
          urRef = "صحیح البخاری 10",
          paText = "مسلمان اوہ اے جیہدی زبان تے ہتھ توں دوجے مسلمان محفوظ رہن۔",
          paRef = "صحیح البخاری 10",
          skrText = "مسلمان اوہ ہے جیندی زبان اتے ہتھ توں ٻئے مسلمان محفوظ راہون۔",
          skrRef = "صحیح البخاری 10",
          hiText = "मुसलमान वह है जिसकी ज़बान और हाथ से दूसरे मुसलमान सुरक्षित रहें।",
          hiRef = "सहीह अल-बुख़ारी 10",
        ),
        AuthenticatedHadithEntry(
          id = "bukhari_6463",
          bukhariId = 6463,
          enText = "The most beloved deeds to Allah are those done regularly and consistently, even if they are small.",
          enRef = "Sahih al-Bukhari 6464",
          arText = "أَحَبُّ الأَعْمَالِ إِلَى اللَّهِ أَدْوَمُهَا وَإِنْ قَلَّ.",
          arRef = "صحيح البخاري ٦٤٦٤",
          urText = "اللہ کے نزدیک سب سے محبوب عمل وہ ہے جس پر ہمیشگی اختیار کی جائے، خواہ وہ تھوڑا ہی کیوں نہ ہو۔",
          urRef = "صحیح البخاری 6464",
          paText = "اللہ نوں سبھ توں پیارا عمل اوہ اے جیہڑا لگاتار کیتا جاوے، بھاویں اوہ تھوڑا ای کیوں نہ ہووے۔",
          paRef = "صحیح البخاری 6464",
          skrText = "اللہ دے نزدیک ساریاں توں پیارا عمل اوہ ہے جیہڑا ہمیشہ کیتا ونڄے، بھانویں اوہ تھوڑا ہی کیوں نہ ہووے۔",
          skrRef = "صحیح البخاری 6464",
          hiText = "अल्लाह को सबसे प्रिय अमल वह है जिसे नियमित रूप से किया जाए, चाहे वह थोड़ा ही क्यों न हो।",
          hiRef = "सहीह अल-बुख़ारी 6464",
        ),
        AuthenticatedHadithEntry(
          id = "bukhari_528",
          bukhariId = 528,
          enText = "If there were a river at the door of one of you in which he washed five times a day, would any dirt remain on him? That is the likeness of the five daily prayers by which Allah erases sins.",
          enRef = "Sahih al-Bukhari 528",
          arText = "أَرَأَيْتُمْ لَوْ أَنَّ نَهْرًا بِبَابِ أَحَدِكُمْ يَغْتَسِلُ فِيهِ كُلَّ يَوْمٍ خَمْسًا، مَا تَقُولُ ذَلِكَ يُبْقِي مِنْ دَرَنِهِ؟ فَذَلِكَ مَثَلُ الصَّلَوَاتِ الْخَمْسِ يَمْحُو اللَّهُ بِهِ الْخَطَايَا.",
          arRef = "صحيح البخاري ٥٢٨",
          urText = "اگر تم میں سے کسی کے دروازے پر نہر ہو اور وہ اس میں روزانہ پانچ بار نہائے تو کیا اس کے جسم پر کچھ میل باقی رہے گا؟ یہی پانچ نمازوں کی مثال ہے کہ اللہ ان کے ذریعے گناہوں کو مٹا دیتا ہے۔",
          urRef = "صحیح البخاری 528",
          paText = "جے تہاڈے وچوں کسے دے بوہے اگے نہر ہووے تے اوہ روز پنج واری اوہدے وچ نہاوے تاں کیہ اوہدے اُتے کوئی میل رہ جاوے گی؟ ایہو پنج نمازاں دی مثال اے کہ اللہ ایہناں نال گناہواں نوں مٹا دیندا اے۔",
          paRef = "صحیح البخاری 528",
          skrText = "جے تہاݙے وچوں کہیں دے دروازے تے نہر ہووے اتے اوہ روز پنج واری اوہدے اچ دھووے تاں کیا اوہدے تے کوئی میل باقی رہسی؟ ایہا پنج نمازاں دی مثال ہے جو اللہ انہاں دے ذریعے گناہاں کوں مٹا ݙیندے۔",
          skrRef = "صحیح البخاری 528",
          hiText = "अगर तुममें से किसी के दरवाज़े पर नहर हो और वह उसमें रोज़ पाँच बार नहाए, तो क्या उस पर कोई मैल बाक़ी रहेगा? यही पाँच नमाज़ों की मिसाल है कि अल्लाह उनके ज़रिए गुनाहों को मिटा देता है।",
          hiRef = "सहीह अल-बुख़ारी 528",
        ),
        AuthenticatedHadithEntry(
          id = "muslim_2699",
          bukhariId = null,
          enText = "Whoever follows a path in the pursuit of sacred knowledge, Allah will make easy for him a path to Paradise.",
          enRef = "Sahih Muslim 2699",
          arText = "مَنْ سَلَكَ طَرِيقًا يَلْتَمِسُ فِيهِ عِلْمًا، سَهَّلَ اللَّهُ لَهُ بِهِ طَرِيقًا إِلَى الْجَنَّةِ.",
          arRef = "صحيح مسلم ٢٦٩٩",
          urText = "جو شخص علم حاصل کرنے کے لیے کسی راستے پر چلتا ہے، اللہ اس کے لیے جنت کا راستہ آسان فرما دیتا ہے۔",
          urRef = "صحیح مسلم 2699",
          paText = "جیہڑا بندہ علم سکھن لئی کسے راہ اُتے ٹردا اے، اللہ اوہدے لئی جنت دا راہ سوکھا کر دیندا اے۔",
          paRef = "صحیح مسلم 2699",
          skrText = "جیہڑا بندہ علم حاصل کرݨ کیتے کہیں راہ تے ٹردے، اللہ اوہدے واسطے جنت دا راہ سوکھا کر ݙیندے۔",
          skrRef = "صحیح مسلم 2699",
          hiText = "जो व्यक्ति ज्ञान (इल्म) की तलाश में किसी रास्ते पर चलता है, अल्लाह उसके लिए जन्नत का रास्ता आसान कर देता है।",
          hiRef = "सहीह मुस्लिम 2699",
        ),
        AuthenticatedHadithEntry(
          id = "tirmidhi_1956",
          bukhariId = null,
          enText = "Your smiling in the face of your brother is an act of charity (Sadaqah) for you.",
          enRef = "Jami' at-Tirmidhi 1956",
          arText = "تَبَسُّمُكَ فِي وَجْهِ أَخِيكَ لَكَ صَدَقَةٌ.",
          arRef = "جامع الترمذي ١٩٥٦",
          urText = "اپنے بھائی سے مسکرا کر ملنا بھی تمہارے لیے صدقہ ہے۔",
          urRef = "جامع الترمذی 1956",
          paText = "اپنے بھرا نال ہس کے ملنا وی تہاڈے لئی صدقہ اے۔",
          paRef = "جامع الترمذی 1956",
          skrText = "آپݨے بھرا نال مسکرا کے ملݨ وی تہاݙے واسطے صدقہ ہے۔",
          skrRef = "جامع الترمذی 1956",
          hiText = "अपने भाई से मुस्कुरा कर मिलना भी तुम्हारे लिए सदक़ा है।",
          hiRef = "जामिअ तिर्मिज़ी 1956",
        ),
        AuthenticatedHadithEntry(
          id = "bukhari_650",
          bukhariId = 650,
          enText = "Prayer offered in congregation is twenty-seven times more rewarding than a prayer offered alone.",
          enRef = "Sahih al-Bukhari 645",
          arText = "صَلاَةُ الْجَمَاعَةِ تَفْضُلُ صَلاَةَ الْفَذِّ بِسَبْعٍ وَعِشْرِينَ دَرَجَةً.",
          arRef = "صحيح البخاري ٦٤٥",
          urText = "باجماعت نماز اکیلے شخص کی نماز سے ستائیس درجہ زیادہ فضیلت رکھتی ہے۔",
          urRef = "صحیح البخاری 645",
          paText = "جماعت نال پڑھی گئی نماز کلے بندے دی نماز نالوں ستائی درجے ودھ ثواب رکھدی اے۔",
          paRef = "صحیح البخاری 645",
          skrText = "جماعت نال پڑھی ڳئی نماز کلہے بندے دی نماز توں ستاوی درجے ودھ فضیلت رکھدی ہے۔",
          skrRef = "صحیح البخاری 645",
          hiText = "जमात के साथ पढ़ी गई नमाज़ अकेले पढ़ी गई नमाज़ से सत्ताईस दर्जे अधिक फ़ज़ीलत रखती है।",
          hiRef = "सहीह अल-बुख़ारी 645",
        ),
        AuthenticatedHadithEntry(
          id = "muslim_2564",
          bukhariId = null,
          enText = "Verily, Allah does not look at your outward appearance or your wealth, rather He looks at your hearts and your deeds.",
          enRef = "Sahih Muslim 2564",
          arText = "إِنَّ اللَّهَ لَا يَنْظُرُ إِلَى صُوَرِكُمْ وَأَمْوَالِكُمْ، وَلَكِنْ يَنْظُرُ إِلَى قُلُوبِكُمْ وَأَعْمَالِكُمْ.",
          arRef = "صحيح مسلم ٢٥٦٤",
          urText = "بے شک اللہ تمہاری صورتوں اور تمہارے مالوں کو نہیں دیکھتا، بلکہ وہ تمہارے دلوں اور تمہارے اعمال کو دیکھتا ہے۔",
          urRef = "صحیح مسلم 2564",
          paText = "بے شک اللہ تہاڈیاں شکلاں تے تہاڈے مال نوں نہیں ویکھدا، سگوں اوہ تہاڈے دلاں تے تہاڈے عملاں نوں ویکھدا اے۔",
          paRef = "صحیح مسلم 2564",
          skrText = "بے شک اللہ تہاݙیاں شکلاں اتے تہاݙے مال کوں نئیں ݙیکھدا، بلکہ اوہ تہاݙے دلاں اتے تہاݙے عملاں کوں ݙیکھدے۔",
          skrRef = "صحیح مسلم 2564",
          hiText = "बेशक अल्लाह तुम्हारी सूरतों और तुम्हारे माल को नहीं देखता, बल्कि वह तुम्हारे दिलों और तुम्हारे आमाल को देखता है।",
          hiRef = "सहीह मुस्लिम 2564",
        ),
        AuthenticatedHadithEntry(
          id = "tirmidhi_1924",
          bukhariId = null,
          enText = "The merciful are shown mercy by the Most Merciful. Be merciful to those on earth, and the One above the heavens will have mercy upon you.",
          enRef = "Jami' at-Tirmidhi 1924",
          arText = "الرَّاحِمُونَ يَرْحَمُهُمُ الرَّحْمَنُ، ارْحَمُوا مَنْ فِي الأَرْضِ يَرْحَمْكُمْ مَنْ فِي السَّمَاءِ.",
          arRef = "جامع الترمذي ١٩٢٤",
          urText = "رحم کرنے والوں پر رحمٰن رحم فرماتا ہے؛ تم زمین والوں پر رحم کرو، آسمان والا تم پر رحم فرمائے گا۔",
          urRef = "جامع الترمذی 1924",
          paText = "رحم کرن والیاں اُتے رحمٰن رحم فرماؤندا اے؛ تسی زمین والیاں اُتے رحم کرو، اسمان والا تہاڈے اُتے رحم فرماوے گا۔",
          paRef = "جامع الترمذی 1924",
          skrText = "رحم کرݨ آلیاں تے رحمٰن رحم فرمیندے؛ تساں زمین آلیاں تے رحم کرو، اسمان آلا تہاݙے تے رحم کریسی۔",
          skrRef = "جامع الترمذی 1924",
          hiText = "रहम करने वालों पर रहमान रहम फ़रमाता है; तुम ज़मीन वालों पर रहम करो, आसमान वाला तुम पर रहम फ़रमाएगा।",
          hiRef = "जामिअ तिर्मिज़ी 1924",
        ),
      )

    fun indexForDateAndOffset(dateKey: String, offset: Int = 0): Int {
      val size = AUTHENTIC_HADITH_CATALOG.size
      return ((abs(dateKey.hashCode()) % size) + (offset % size) + size) % size
    }

    fun getSynchronizedHadith(
      dateKey: String,
      language: HadithLanguage = HadithLanguage.ENGLISH,
      offset: Int = 0,
    ): DailyHadith {
      val idx = indexForDateAndOffset(dateKey, offset)
      val entry = AUTHENTIC_HADITH_CATALOG[idx]
      return DailyHadith(
        dateKey = dateKey,
        text = entry.textFor(language),
        reference = entry.refFor(language),
        language = language,
        isFromWeb = false,
        hadithIndex = idx,
      )
    }

    fun fallbackHadithForDate(
      dateKey: String,
      language: HadithLanguage = HadithLanguage.ENGLISH,
      offset: Int = 0,
    ): DailyHadith = getSynchronizedHadith(dateKey, language, offset)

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
            HadithLanguage.URDU,
            HadithLanguage.PUNJABI,
            HadithLanguage.SARAIKI ->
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
