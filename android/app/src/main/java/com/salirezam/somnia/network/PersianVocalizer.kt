package com.salirezam.somnia.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Adds Persian diacritic marks (اعراب‌گذاری / حرکت‌گذاری فارسی: فتحه َ، کسره ِ، ضمه ُ، تشدید ّ، تنوین ً، کسره اضافه)
 * to Persian story text using Google services:
 * 1. Google Gemini API (`generativelanguage.googleapis.com`) when a Gemini API key is provided.
 * 2. Google Translate Neural Phonetics (`translate.googleapis.com/translate_a/single?dt=rm`) +
 *    curated Persian vocalization lexicon & contextual Ezafe (`ِ` / `ٔ`) engine (works out-of-the-box with no API key).
 */
object PersianVocalizer {

    private const val FATHA = '\u064E'   // َ  (a)
    private const val KASRA = '\u0650'   // ِ  (e)
    private const val DAMMA = '\u064F'   // ُ  (o)
    private const val SHADDA = '\u0651'  // ّ  (gemination)
    private const val SUKUN = '\u0652'   // ْ
    private const val TANVIN_FATH = '\u064B' // ً
    private const val HAMZA_ABOVE = '\u0654' // ٔ (ezafe over ه)

    private val DIACRITIC_REGEX = Regex("[\\u064B-\\u0655\\u0670]")

    fun stripDiacritics(text: String): String = text.replace(DIACRITIC_REGEX, "")

    fun hasDiacritics(text: String): Boolean = DIACRITIC_REGEX.containsMatchIn(text)

    suspend fun vocalizePersianText(
        text: String,
        geminiApiKey: String = ""
    ): String = withContext(Dispatchers.IO) {
        val cleanInput = text.trim()
        if (cleanInput.isEmpty()) return@withContext cleanInput

        // 1. If a Google Gemini API key is configured, try Google Gemini AI first
        val trimmedKey = geminiApiKey.trim()
        if (trimmedKey.isNotEmpty()) {
            val geminiResult = tryGoogleGeminiVocalize(cleanInput, trimmedKey)
            if (!geminiResult.isNullOrBlank() && hasDiacritics(geminiResult)) {
                return@withContext geminiResult
            }
        }

        // 2. Use Google Translate Neural Phonetics (dt=rm) + Persian Lexicon & Ezafe engine
        val googlePhoneticsMap = fetchGooglePhoneticHints(stripDiacritics(cleanInput))
        vocalizeWithGooglePhoneticsAndLexicon(cleanInput, googlePhoneticsMap)
    }

    internal fun tryGoogleGeminiVocalize(text: String, apiKey: String): String? {
        return try {
            val url = URL(
                "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=" +
                    URLEncoder.encode(apiKey, "UTF-8")
            )
            val prompt = buildString {
                appendLine("متن داستان کودکانه فارسی زیر را به صورت کامل، دقیق و استاندارد اعراب‌گذاری (حرکت‌گذاری) کن تا برای خوانش صوتی (TTS) کاملاً واضح باشد.")
                appendLine("قوانین:")
                appendLine("۱. تمام حرکات کوتاه (فتحه َ، کسره ِ، ضمه ُ، تشدید ّ، تنوین ً) و به ویژه کسرهٔ اضافه (ِ یا ٔ) بین موصوف و صفت و مضاف و مضاف‌الیه را بگذار.")
                appendLine("۲. هیچ کلمه‌ای را تغییر نده، اضافه یا کم نکن و فقط متن اعراب‌گذاری‌شده را بدون هیچ توضیح اضافه‌ای برگردان.")
                appendLine()
                append(stripDiacritics(text))
            }
            val payload = JSONObject().apply {
                put(
                    "contents",
                    JSONArray().put(
                        JSONObject().put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", prompt))
                        )
                    )
                )
            }
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 35_000
                doOutput = true
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode !in 200..299) return null
            val resp = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val root = JSONObject(resp)
            val candidates = root.optJSONArray("candidates") ?: return null
            val first = candidates.optJSONObject(0) ?: return null
            val content = first.optJSONObject("content") ?: return null
            val parts = content.optJSONArray("parts") ?: return null
            val outText = parts.optJSONObject(0)?.optString("text", "")?.trim()
            outText?.takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Queries Google's free `translate.googleapis.com/translate_a/single` endpoint with `dt=rm`
     * to obtain contextual Persian romanization (vowels a/e/o + ezafe) for words in the text.
     */
    internal fun fetchGooglePhoneticHints(plainText: String): Map<String, String> {
        val hints = mutableMapOf<String, String>()
        try {
            val paragraphs = plainText.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
            for (para in paragraphs) {
                val encoded = URLEncoder.encode(para, "UTF-8")
                val url = URL(
                    "https://translate.googleapis.com/translate_a/single?client=gtx&sl=fa&tl=en&dt=t&dt=rm&q=$encoded"
                )
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "Mozilla/5.0")
                }
                if (conn.responseCode !in 200..299) continue
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val outer = JSONArray(body)
                val sentencesArr = outer.optJSONArray(0) ?: continue
                val romanBuilder = StringBuilder()
                for (i in 0 until sentencesArr.length()) {
                    val item = sentencesArr.optJSONArray(i) ?: continue
                    val roman = item.optString(3, "")
                    if (roman.isNotBlank() && roman != "null") {
                        romanBuilder.append(' ').append(roman)
                    }
                }
                val romanWords = romanBuilder.toString()
                    .lowercase()
                    .replace(Regex("[^a-z\\s\\u200c'-]"), " ")
                    .trim()
                    .split(Regex("\\s+"))
                    .filter { it.isNotEmpty() }

                val faWords = para
                    .replace(Regex("[.،؛!؟?«»()\\[\\]\"…—–-]"), " ")
                    .trim()
                    .split(Regex("\\s+"))
                    .filter { it.isNotEmpty() }

                if (faWords.size == romanWords.size) {
                    for (idx in faWords.indices) {
                        hints[faWords[idx]] = romanWords[idx]
                    }
                }
            }
        } catch (_: Exception) {
            // Offline or blocked: fall back cleanly to built-in lexicon & morphological rules
        }
        return hints
    }

    /**
     * Combines our curated Persian lexicon, morphological rules, contextual Ezafe detection,
     * and Google phonetic vowel projection.
     */
    internal fun vocalizeWithGooglePhoneticsAndLexicon(
        inputText: String,
        googleHints: Map<String, String> = emptyMap()
    ): String {
        val clean = stripDiacritics(inputText)
        val lines = clean.split('\n')
        return lines.joinToString("\n") { line ->
            vocalizeLine(line, googleHints)
        }
    }

    private val TOKEN_REGEX = Regex("([\\u0600-\\u06FF\\u200C]+)|([^\\u0600-\\u06FF\\u200C]+)")

    private fun vocalizeLine(line: String, googleHints: Map<String, String>): String {
        val matches = TOKEN_REGEX.findAll(line).toList()
        val rawTokens = matches.map { it.value }
        val isWord = matches.map { it.groups[1] != null }

        // Collect word indices for contextual lookahead (Ezafe detection)
        val wordIndices = isWord.mapIndexedNotNull { index, b -> if (b) index else null }
        val resultTokens = rawTokens.toMutableList()

        for (wPos in wordIndices.indices) {
            val tokenIdx = wordIndices[wPos]
            val word = rawTokens[tokenIdx]
            val nextWord = if (wPos + 1 < wordIndices.size) {
                val nextTokenIdx = wordIndices[wPos + 1]
                // Only consider adjacent words separated by whitespace (no punctuation in between)
                val between = rawTokens.subList(tokenIdx + 1, nextTokenIdx).joinToString("")
                if (between.all { it.isWhitespace() }) rawTokens[nextTokenIdx] else null
            } else null

            val vocalized = vocalizeWordInContext(word, nextWord, googleHints[word])
            resultTokens[tokenIdx] = vocalized
        }

        return resultTokens.joinToString("")
    }

    private fun vocalizeWordInContext(
        word: String,
        nextWord: String?,
        googleRoman: String?
    ): String {
        // Check if the word ends with explicit Ezafe suffix "ه‌ی" or "هٔ"
        if (word.endsWith("ه‌ی")) {
            val stem = word.removeSuffix("ه‌ی") + "ه"
            val vocStem = vocalizeSingleWord(stem, googleRoman)
            return vocStem + "‌یِ"
        }
        if (word.endsWith("هٔ")) {
            val stem = word.removeSuffix("هٔ") + "ه"
            val vocStem = vocalizeSingleWord(stem, googleRoman)
            return vocStem + HAMZA_ABOVE + KASRA
        }

        val baseVocalized = vocalizeSingleWord(word, googleRoman)

        // Check if contextual Ezafe (کسره اضافه) should link this word to nextWord
        if (nextWord != null && shouldAddEzafe(word, nextWord, googleRoman)) {
            return appendEzafe(baseVocalized, word)
        }

        return baseVocalized
    }

    private fun appendEzafe(vocalizedWord: String, plainWord: String): String {
        if (vocalizedWord.endsWith(KASRA) || vocalizedWord.endsWith("$HAMZA_ABOVE$KASRA")) {
            return vocalizedWord
        }
        return when {
            plainWord.endsWith("ه") && !plainWord.endsWith("اه") && !plainWord.endsWith("وه") ->
                vocalizedWord + HAMZA_ABOVE + KASRA
            plainWord.endsWith("ا") || plainWord.endsWith("و") ->
                vocalizedWord + "یِ"
            else ->
                vocalizedWord + KASRA
        }
    }

    private fun shouldAddEzafe(word: String, nextWord: String, googleRoman: String?): Boolean {
        if (word in NON_EZAFE_WORDS || nextWord in NEVER_FOLLOWS_EZAFE) return false
        if (word.startsWith("می‌") || word.startsWith("نمی‌") || word.startsWith("ب")) {
            if (word in VERB_FORMS || word.endsWith("ند") || word.endsWith("ید") || word.endsWith("یم") || word.endsWith("ست")) {
                return false
            }
        }
        if (word.endsWith("ی") && word.length > 3 && !word.endsWith("های") && word !in NOUNS_ENDING_IN_YE) {
            // Indefinite "ی" (یاء نکره) does not take ezafe
            return false
        }
        // Plural construct "های" always takes ezafe before a modifier/possessor
        if (word.endsWith("های")) return true

        // Google phonetic hint ending with "-e" or "-ye" indicates ezafe
        if (googleRoman != null && (googleRoman.endsWith("-e") || googleRoman.endsWith("-ye"))) {
            return true
        }

        // Noun + Adjective or Noun + Possessor Noun
        if (word in EZAFE_HEAD_NOUNS && (nextWord in ADJECTIVES || nextWord in EZAFE_HEAD_NOUNS || nextWord in POSSESSOR_NOUNS)) {
            return true
        }
        if (word in PREPOSITIONS_WITH_EZAFE) {
            return true
        }
        return false
    }

    private fun vocalizeSingleWord(word: String, googleRoman: String?): String {
        LEXICON[word]?.let { return it }

        // Handle compound words with ZWNJ (نیم‌فاصله) such as "می‌کرد", "کم‌نور", "شاخه‌های"
        if ('\u200C' in word) {
            val parts = word.split('\u200C')
            if (parts.size == 2) {
                val p1 = parts[0]
                val p2 = parts[1]
                if (p1 == "می" || p1 == "نمی") {
                    val vPrefix = if (p1 == "می") "مِی" else "نِمِی"
                    val vStem = LEXICON[p2] ?: vocalizeVerbStem(p2, googleRoman)
                    return "$vPrefix\u200C$vStem"
                }
                if (p2 in SUFFIX_MAP) {
                    val vStem = vocalizeSingleWord(p1, null)
                    return "$vStem\u200C${SUFFIX_MAP[p2]}"
                }
                val v1 = vocalizeSingleWord(p1, null)
                val v2 = vocalizeSingleWord(p2, null)
                return "$v1\u200C$v2"
            }
        }

        // Handle common attached suffixes (های، ها، شان، مان، تان، اش، ات، ام، تر، ترین)
        for ((suffix, vocSuffix) in ATTACHED_SUFFIXES) {
            if (word.length > suffix.length + 1 && word.endsWith(suffix)) {
                val stem = word.removeSuffix(suffix)
                LEXICON[stem]?.let { vocStem ->
                    return vocStem + vocSuffix
                }
            }
        }

        // Fallback: project Google phonetic hint onto consonant skeleton, or apply Persian default vowel pattern
        if (!googleRoman.isNullOrBlank()) {
            return projectRomanVowels(word, googleRoman)
        }
        return applyDefaultPersianPattern(word)
    }

    private fun vocalizeVerbStem(stem: String, googleRoman: String?): String {
        LEXICON[stem]?.let { return it }
        if (!googleRoman.isNullOrBlank()) {
            return projectRomanVowels(stem, googleRoman.removePrefix("mi").removePrefix("nemi"))
        }
        return applyDefaultPersianPattern(stem)
    }

    private fun projectRomanVowels(persianWord: String, roman: String): String {
        if (persianWord.isEmpty()) return persianWord
        val cleanRoman = roman.filter { it in 'a'..'z' }
        val vowels = cleanRoman.filter { it in "aeou" }
        if (vowels.isEmpty()) return applyDefaultPersianPattern(persianWord)

        val sb = StringBuilder()
        var vIdx = 0
        for (i in persianWord.indices) {
            val ch = persianWord[i]
            sb.append(ch)
            val isLast = i == persianWord.lastIndex
            val nextCh = if (!isLast) persianWord[i + 1] else ' '
            val isLongVowel = ch in "آاوی"
            val nextIsLongVowel = nextCh in "آاوی"

            if (!isLast && !isLongVowel && !nextIsLongVowel && ch != '\u200C' && vIdx < vowels.length) {
                val v = vowels[vIdx]
                vIdx++
                when (v) {
                    'a' -> sb.append(FATHA)
                    'e' -> sb.append(KASRA)
                    'o', 'u' -> sb.append(DAMMA)
                }
            }
        }
        return sb.toString()
    }

    private fun applyDefaultPersianPattern(word: String): String {
        if (word.length <= 1) return word
        val sb = StringBuilder()
        for (i in word.indices) {
            val ch = word[i]
            sb.append(ch)
            if (i == 0 && ch !in "آاوی" && word.getOrNull(1) !in listOf('ا', 'و', 'ی', 'آ', '\u200C')) {
                sb.append(FATHA)
            }
        }
        return sb.toString()
    }

    private val SUFFIX_MAP = mapOf(
        "ها" to "ها",
        "های" to "هایِ",
        "هایی" to "هایی",
        "هایش" to "هایَش",
        "هایشان" to "هایِشان",
        "هایم" to "هایَم",
        "هایت" to "هایَت",
        "اش" to "اَش",
        "ام" to "اَم",
        "ات" to "اَت",
        "شان" to "شان",
        "تان" to "تان",
        "مان" to "مان",
        "تر" to "تَر",
        "ترین" to "تَرین"
    )

    private val ATTACHED_SUFFIXES = listOf(
        "هایشان" to "هایِشان",
        "هایش" to "هایَش",
        "هایت" to "هایَت",
        "هایم" to "هایَم",
        "های" to "هایِ",
        "ها" to "ها",
        "شان" to "ِشان",
        "تان" to "ِتان",
        "مان" to "ِمان",
        "ترین" to "تَرین",
        "تر" to "تَر",
        "ش" to "َش",
        "ت" to "َت",
        "م" to "َم"
    )

    private val NON_EZAFE_WORDS = setOf(
        "و", "در", "به", "از", "با", "تا", "که", "را", "این", "آن", "یک", "هر", "همه",
        "هیچ", "چند", "یا", "اما", "ولی", "اگر", "چون", "وقتی", "حالا", "دیگر", "امشب",
        "دیروز", "فردا", "همیشه", "ناگهان", "آهسته", "دوباره", "خیلی", "بسیار", "چقدر",
        "بود", "شد", "است", "نیست", "دارد", "داشت", "کرد", "رفت", "آمد", "دید", "گفت",
        "بست", "کشید", "گذاشت", "پرید", "نشست", "ایستاد", "برگشت", "رسید", "خوابید",
        "نترسد", "ببیند", "بخواند", "ببرد", "ببند", "بگذار", "کن", "شود", "می‌شوند"
    )

    private val NEVER_FOLLOWS_EZAFE = setOf(
        "و", "را", "به", "از", "در", "با", "تا", "که", "است", "بود", "شد", "نیست",
        "داشت", "کرد", "رفت", "آمد", "دید", "گفت", "نشست", "ایستاد", "پرید", "کشید",
        "بست", "گذاشت", "رسید", "برگشت", "می‌کرد", "می‌داد", "می‌زند", "می‌پیچید",
        "می‌خورند", "می‌سازند", "می‌گذرد", "می‌رسد", "می‌کنند", "نترسد", "ببیند"
    )

    private val PREPOSITIONS_WITH_EZAFE = setOf(
        "زیر", "روی", "کنار", "پشت", "بالای", "جلوی", "میان", "دور", "سمت", "فراز",
        "لابه‌لای", "درون", "بیرون", "نزدیک", "وسط"
    )

    private val NOUNS_ENDING_IN_YE = setOf(
        "لالایی", "جایی", "صدایی", "آشنایی", "روشنایی", "تاریکی", "خوشحالی", "مهربانی", "زندگی"
    )

    private val EZAFE_HEAD_NOUNS = setOf(
        "خرگوش", "گنبد", "جنگل", "گوش", "گوش‌ها", "گوش‌های", "روز", "تپه", "تپه‌های",
        "جویبار", "صدای", "صدا", "آسمان", "ستاره", "ستاره‌ها", "ستاره‌های", "درخت", "بلوط",
        "نور", "شاخه", "شاخه‌ها", "شاخه‌های", "کرم", "کرم‌ها", "کرم‌های", "راه", "لانه",
        "فانوس", "فانوس‌ها", "فانوس‌های", "خواب", "بچه", "بچه‌ها", "بچه‌های", "دل", "پتو",
        "پتوی", "آرزو", "آرزوها", "آرزوهای", "نسیم", "چشم", "چشم‌ها", "چشم‌های", "لبخند",
        "دامنه", "کوهستان", "خرس", "کلبه", "چراغ", "شال‌گردن", "گردن", "پنجره", "ماه",
        "ابر", "اتاق", "قایق", "دریا", "دریای", "میانه", "بوی", "تخت‌خواب", "پلک", "پلک‌ها",
        "پلک‌های", "سر", "بالش", "سفر", "سفرها", "سفرهای", "خانه", "خانه‌ها", "خانه‌های",
        "سکوت", "شب", "لالایی", "برگ", "برگ‌ها", "برگ‌های", "وزش", "آهنگ", "جغد", "پر",
        "پرها", "پرهای", "پرنده", "سنجاب", "سنجاب‌ها", "سنجاب‌های", "تاریکی", "درختان",
        "نت", "گل", "گل‌ها", "گل‌های", "عطر", "هوا", "جوجه", "جوجه‌ها", "جوجه‌های",
        "وقت", "دنیا", "دنیای", "رویا", "رویاها", "رویاهای", "قصه", "قصه‌ها", "قصه‌های"
    )

    private val ADJECTIVES = setOf(
        "کوچولو", "کوچولویی", "کوچک", "کوچکی", "کبود", "سبز", "آرام", "آرامی", "دراز",
        "نرم", "نرمی", "مخملی", "درخشان", "نقره‌ای", "کهنسال", "خزه‌پوش", "گرم", "گرمش",
        "مهربان", "مهربانی", "تاریک", "طلایی", "قشنگ", "قشنگش", "قشنگت", "برگی", "برگی‌اش",
        "شبانه", "شبانه‌اش", "شیرین", "عمیق", "برفی", "قهوه‌ای", "چوبی", "نفتی", "پشمی",
        "پشمی‌اش", "گرد", "پنبه‌ای", "سفید", "سرمه‌ای", "بلورین", "ملایم", "ملایم‌تر",
        "سنگین", "قدیمی", "خنک", "بید", "بلندترین", "دانا", "دل‌نشین", "شب‌بو", "خوش",
        "خوشی", "زیبا", "قشنگ", "روشن"
    )

    private val POSSESSOR_NOUNS = setOf(
        "پنبه", "فندق", "آب", "جنگل", "خورشید", "آسمان", "درخت", "بلوط", "بید", "شب",
        "ماه", "ستاره", "فانوس", "بچه‌ها", "نسیم", "کوهستان", "مادرش", "اتاق", "خرس",
        "کاج", "عسل", "پر", "صبح", "خانه‌ها", "جغد", "تاریکی", "درختان", "لالایی", "خواب",
        "رویاها", "خدا", "عزیزم"
    )

    private val VERB_FORMS = setOf(
        "بود", "نبود", "داشت", "کرد", "می‌کرد", "نشست", "می‌نشست", "داد", "می‌داد",
        "شده", "دید", "زند", "می‌زند", "رفت", "ببیند", "آمد", "کردند", "گفتند",
        "است", "برگشت", "کشید", "بست", "پیچید", "می‌پیچید", "ایستاد", "پرید", "برگرداند",
        "گذاشت", "می‌شوند", "می‌کند", "بخواند", "می‌خورند", "می‌سازند", "نشسته", "نترسد",
        "می‌گذرد", "می‌رسد", "می‌کنند", "بسته‌اند", "ببند", "بگذار", "ببرد"
    )

    private val LEXICON: Map<String, String> = mapOf(
        // Common bedtime & story words
        "یکی" to "یِکی",
        "بود" to "بود",
        "نبود" to "نَبود",
        "زیر" to "زیرِ",
        "گنبد" to "گُنبَد",
        "کبود" to "کَبود",
        "در" to "دَر",
        "جنگل" to "جَنگَل",
        "جنگلی" to "جَنگَلی",
        "سبز" to "سَبز",
        "و" to "وَ",
        "آرام" to "آرام",
        "آرامی" to "آرامی",
        "خرگوش" to "خَرگوش",
        "کوچولو" to "کوچولو",
        "کوچولویی" to "کوچولویی",
        "به" to "بِه",
        "اسم" to "اِسمِ",
        "پنبه" to "پَنبِه",
        "زندگی" to "زِندِگی",
        "می‌کرد" to "مِی‌کَرد",
        "گوش" to "گوش",
        "گوش‌های" to "گوش‌هایِ",
        "دراز" to "دِراز",
        "نرم" to "نَرم",
        "نرمی" to "نَرمی",
        "داشت" to "داشت",
        "هر" to "هَر",
        "روز" to "روز",
        "عصر" to "عَصر",
        "وقتی" to "وَقتی",
        "خورشید" to "خُورشید",
        "پشت" to "پُشتِ",
        "تپه" to "تَپِّه",
        "تپه‌های" to "تَپِّه‌هایِ",
        "تپه‌ی" to "تَپِّه‌یِ",
        "مخملی" to "مَخمَلی",
        "غروب" to "غُروب",
        "کنار" to "کِنارِ",
        "جویبار" to "جویبار",
        "می‌نشست" to "مِی‌نِشَست",
        "صدای" to "صِدایِ",
        "صدا" to "صِدا",
        "صدایی" to "صِدایی",
        "آب" to "آب",
        "می‌داد" to "مِی‌داد",
        "یک" to "یِک",
        "شب" to "شَب",
        "که" to "کِه",
        "آسمان" to "آسِمان",
        "پر" to "پُر",
        "از" to "اَز",
        "ستاره" to "سِتارِه",
        "ستاره‌ها" to "سِتارِه‌ها",
        "ستاره‌های" to "سِتارِه‌هایِ",
        "ستاره‌ی" to "سِتارِه‌یِ",
        "درخشان" to "دِرَخشان",
        "شده" to "شُدِه",
        "دید" to "دید",
        "نقره‌ای" to "نُقرِه‌ای",
        "بالای" to "بالایِ",
        "درخت" to "دِرَخت",
        "درختان" to "دِرَختان",
        "بلوط" to "بَلوط",
        "کهنسال" to "کُهَنسال",
        "چشمک" to "چِشمَک",
        "می‌زند" to "مِی‌زَنَد",
        "او" to "او",
        "با" to "با",
        "کنجکاوی" to "کُنجکاوی",
        "شادی" to "شادی",
        "خزه‌پوش" to "خَزِه‌پوش",
        "بالا" to "بالا",
        "رفت" to "رَفت",
        "تا" to "تا",
        "نزدیک" to "نَزدیک",
        "نزدیک‌تر" to "نَزدیک‌تَر",
        "شود" to "شَوَد",
        "نور" to "نور",
        "نورشان" to "نورِشان",
        "گرم" to "گَرم",
        "گرمش" to "گَرمَش",
        "مهربان" to "مِهرَبان",
        "مهربانش" to "مِهرَبانَش",
        "مهربانی" to "مِهرَبانی",
        "را" to "را",
        "ببیند" to "بِبینَد",
        "ناگهان" to "ناگَهان",
        "لابه‌لای" to "لابِه‌لایِ",
        "شاخه" to "شاخِه",
        "شاخه‌های" to "شاخِه‌هایِ",
        "شاخه‌ی" to "شاخِه‌یِ",
        "تاریک" to "تاریک",
        "تاریکی" to "تاریکی",
        "خش‌خش" to "خِش‌خِشِ",
        "آمد" to "آمَد",
        "چند" to "چَند",
        "کرم" to "کِرمِ",
        "کرم‌های" to "کِرم‌هایِ",
        "شب‌تاب" to "شَب‌تاب",
        "طلایی" to "طَلایی",
        "دور" to "دُورِ",
        "شروع" to "شُروع",
        "رقصیدن" to "رَقصیدَن",
        "کردند" to "کَردَند",
        "راه" to "راه",
        "لانه" to "لانِه",
        "لانه‌ی" to "لانِه‌یِ",
        "لانه‌هایشان" to "لانِه‌هایِشان",
        "مثل" to "مِثلِ",
        "فانوس" to "فانوس",
        "فانوس‌های" to "فانوس‌هایِ",
        "کوچک" to "کوچَک",
        "کوچکش" to "کوچَکَش",
        "کوچکی" to "کوچَکی",
        "برایش" to "بَرایَش",
        "روشن" to "رُوشَن",
        "گفتند" to "گُفتَند",
        "مراقب" to "مُراقِبِ",
        "خواب" to "خواب",
        "همه" to "هَمِه",
        "همه‌ی" to "هَمِه‌یِ",
        "همه‌جا" to "هَمِه‌جا",
        "بچه" to "بَچِّه",
        "بچه‌ها" to "بَچِّه‌ها",
        "بچه‌های" to "بَچِّه‌هایِ",
        "است" to "اَست",
        "دلی" to "دِلی",
        "نرمش" to "نَرمَش",
        "برگشت" to "بَرگَشت",
        "پتوی" to "پَتویِ",
        "برگی‌اش" to "بَرگی‌اَش",
        "روی" to "رویِ",
        "خودش" to "خُودَش",
        "کشید" to "کِشید",
        "آرزوهای" to "آرزوهایِ",
        "قشنگ" to "قَشَنگ",
        "قشنگش" to "قَشَنگَش",
        "قشنگت" to "قَشَنگَت",
        "آهسته" to "آهِستِه",
        "نسیم" to "نَسیم",
        "شبانه" to "شَبانِه",
        "شبانه‌اش" to "شَبانِه‌اَش",
        "زمزمه" to "زَمزَمِه",
        "کرد" to "کَرد",
        "چشم" to "چِشم",
        "چشم‌های" to "چِشم‌هایِ",
        "چشم‌هایش" to "چِشم‌هایَش",
        "چشم‌هایت" to "چِشم‌هایَت",
        "چشم‌هایشان" to "چِشم‌هایِشان",
        "بست" to "بَست",
        "بسته‌اند" to "بَستِه‌اَند",
        "لبخندی" to "لَبخَندی",
        "شیرین" to "شیرین",
        "خوابی" to "خوابی",
        "عمیق" to "عَمیق",
        "فرو" to "فُرو",
        // Bear story words
        "دامنه" to "دامَنِه",
        "دامنه‌ی" to "دامَنِه‌یِ",
        "کوهستان" to "کوهِستان",
        "برفی" to "بَرفی",
        "خرس" to "خِرس",
        "قهوه‌ای" to "قَهوِه‌ای",
        "فندق" to "فَندُق",
        "کلبه" to "کُلبِه",
        "کلبه‌ی" to "کُلبِه‌یِ",
        "چوبی" to "چوبی",
        "مادرش" to "مادَرَش",
        "چراغ" to "چِراغ",
        "چراغ‌های" to "چِراغ‌هایِ",
        "نفتی" to "نَفتی",
        "کم‌نور" to "کَم‌نور",
        "شال‌گردن" to "شال‌گَردَن",
        "پشمی‌اش" to "پَشمی‌اَش",
        "گردنش" to "گَردَنَش",
        "می‌پیچید" to "مِی‌پیچید",
        "پنجره" to "پَنجِرِه",
        "پنجره‌ی" to "پَنجِرِه‌یِ",
        "ماه" to "ماه",
        "گرد" to "گِرد",
        "نگاه" to "نِگاه",
        "امشب" to "اِمشَب",
        "ابر" to "اَبر",
        "ابرهای" to "اَبرهایِ",
        "پنبه‌ای" to "پَنبِه‌ای",
        "سفید" to "سِفید",
        "درست" to "دُرُست",
        "جلوی" to "جُلُویِ",
        "اتاق" to "اُتاق",
        "پایین" to "پایین",
        "ایستاد" to "ایستاد",
        "خوشحالی" to "خُوشحالی",
        "پرید" to "پَرید",
        "قایق" to "قایِق",
        "دریای" to "دَریایِ",
        "سرمه‌ای" to "سُرمِه‌ای",
        "سمت" to "سَمتِ",
        "حرکت" to "حَرِکَت",
        "میانه" to "میانِه",
        "میانه‌ی" to "میانِه‌یِ",
        "میان" to "میانِ",
        "جمع" to "جَمع",
        "شدند" to "شُدَند",
        "بلورین" to "بُلورین",
        "برای" to "بَرایِ",
        "قصه" to "قِصِّه",
        "قصه‌ی" to "قِصِّه‌یِ",
        "قصه‌های" to "قِصِّه‌هایِ",
        "بوی" to "بویِ",
        "کاج" to "کاج",
        "عسل" to "عَسَل",
        "تمام" to "تَمامِ",
        "ملایم" to "مُلایِم",
        "ملایم‌تر" to "مُلایِم‌تَر",
        "دوباره" to "دُوبارِه",
        "تخت‌خواب" to "تَخت‌خواب",
        "برگرداند" to "بَرگَرداند",
        "پلک‌های" to "پِلک‌هایِ",
        "سنگین" to "سَنگین",
        "خمیازه" to "خَمیازِه",
        "خمیازه‌ی" to "خَمیازِه‌یِ",
        "سرش" to "سَرَش",
        "بالش" to "بالِش",
        "گذاشت" to "گُذاشت",
        "صبح" to "صُبح",
        "سفرهای" to "سَفَرهایِ",
        // Lullaby story words
        "خانه‌ها" to "خانِه‌ها",
        "یکی‌یکی" to "یِکی‌یِکی",
        "خاموش" to "خاموش",
        "می‌شوند" to "مِی‌شَوَند",
        "سکوت" to "سُکوت",
        "می‌کند" to "مِی‌کُنَد",
        "قدیمی" to "قَدیمی",
        "بیدار" to "بیدار",
        "می‌شود" to "مِی‌شَوَد",
        "لالایی" to "لالایی",
        "بخواند" to "بِخوانَد",
        "برگ‌های" to "بَرگ‌هایِ",
        "بید" to "بید",
        "وزش" to "وَزِش",
        "خنک" to "خُنُک",
        "هم" to "هَم",
        "می‌خورند" to "مِی‌خُورَند",
        "آهنگی" to "آهَنگی",
        "می‌سازند" to "مِی‌سازَند",
        "بر" to "بَر",
        "فراز" to "فَرازِ",
        "بلندترین" to "بُلَندتَرین",
        "جغد" to "جُغد",
        "دانا" to "دانا",
        "پرهای" to "پَرهایِ",
        "نشسته" to "نِشَستِه",
        "هیچ" to "هیچ",
        "پرنده" to "پَرَندِه",
        "سنجاب" to "سَنجاب",
        "سنجاب‌های" to "سَنجاب‌هایِ",
        "نترسد" to "نَتَرسَد",
        "آرام‌ترین" to "آرام‌تَرین",
        "آغاز" to "آغاز",
        "دل‌نشین" to "دِل‌نِشین",
        "می‌گذرد" to "مِی‌گُذَرَد",
        "می‌رسد" to "مِی‌رِسَد",
        "نت" to "نُت",
        "این" to "این",
        "گل‌های" to "گُل‌هایِ",
        "شب‌بو" to "شَب‌بو",
        "عطر" to "عِطر",
        "خوشی" to "خُوشی",
        "هوا" to "هَوا",
        "پخش" to "پَخش",
        "می‌کنند" to "مِی‌کُنَند",
        "حالا" to "حالا",
        "دیگر" to "دیگَر",
        "جوجه‌ها" to "جوجِه‌ها",
        "وقت" to "وَقت",
        "عزیزم" to "عَزیزَم",
        "ببند" to "بِبَند",
        "بگذار" to "بُگذار",
        "تو" to "تُو",
        "دنیای" to "دُنیایِ",
        "رویاهای" to "رُویاهایِ",
        "ببرد" to "بِبَرَد",
        "سلام" to "سَلام",
        "می‌خواهم" to "مِی‌خواهَم",
        "برایت" to "بَرایَت",
        "تعریف" to "تَعریف",
        "کنم" to "کُنَم",
        "خوب" to "خوب",
        "کن" to "کُن",
        "غیر" to "غَیر",
        "خدا" to "خُدا",
        "هیچ‌کس" to "هیچ‌کَس",
        "کوچولوی" to "کوچولویِ",
        "مهتابی" to "مَهتابی",
        "سفر" to "سَفَر",
        "خواب‌آلود" to "خواب‌آلود",
        "افسانه" to "اَفسانِه",
        "افسانه‌ی" to "اَفسانِه‌یِ"
    )
}
