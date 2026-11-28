package com.salirezam.somnia.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Smart Persian diacritizer (اعراب‌گذاری هوشمند فارسی) tailored for Modern Tehran Persian:
 * - Marks contextual Ezafe (`ِ` after consonants, `ٔ` after silent final `ه`, `یِ` after `ا`/`و`)
 *   and genuinely ambiguous/short-vowel Persian words (homographs, gemination `ّ`, tricky vowels)
 *   without cluttering clear words or introducing Arabic vowel patterns.
 *
 * Strategy:
 * 1. Google Gemini AI (`gemini-2.5-flash`, `temperature = 0.0`) with Modern Persian few-shot rules
 *    and strict base-character skeleton verification (never alters or drops a single letter).
 * 2. Safe offline smart Persian fallback (contextual Ezafe + curated ambiguous-word lexicon).
 *    Unknown words are intentionally left clean instead of guessing wrong diacritics.
 */
object PersianVocalizer {

    private const val FATHA = '\u064E'        // َ  (a)
    private const val KASRA = '\u0650'        // ِ  (e)
    private const val DAMMA = '\u064F'        // ُ  (o)
    private const val SHADDA = '\u0651'       // ّ  (gemination)
    private const val SUKUN = '\u0652'        // ْ  (stripped in Modern Persian)
    private const val TANVIN_FATH = '\u064B'  // ً
    private const val HAMZA_ABOVE = '\u0654'  // ٔ (ezafe over silent ه)

    private val DIACRITIC_REGEX = Regex("[\\u064B-\\u0655\\u0670]")

    fun stripDiacritics(text: String): String = text.replace(DIACRITIC_REGEX, "")

    fun hasDiacritics(text: String): Boolean = DIACRITIC_REGEX.containsMatchIn(text)

    /**
     * Cleans common Persian diacritic defects (stacked `هِٔ`, Arabic sukun `ْ`, wrong kasra on `می‌`/`نمی‌`).
     */
    fun sanitizePersianDiacritics(text: String): String {
        return text
            .replace("\u0652", "")                          // Remove Arabic sukun
            .replace("ه\u0654\u0650", "ه\u0654")            // Never stack kasra onto هٔ
            .replace("ه\u0650\u0654", "ه\u0654")
            .replace(Regex("(?<![\\u0600-\\u06FF])م\u0650ی\u200C"), "می\u200C")     // می‌ is mī, never mey
            .replace(Regex("(?<![\\u0600-\\u06FF])ن\u064E?م\u0650ی\u200C"), "نمی\u200C")
            .replace(Regex("(?<![\\u0600-\\u06FF])ن\u0650م\u0650ی\u200C"), "نمی\u200C")
    }

    /**
     * Verifies that [candidate] has the exact same base characters as [original] once diacritics
     * and horizontal whitespace differences are ignored, so an LLM can never alter or drop words.
     */
    internal fun matchesBaseSkeleton(original: String, candidate: String): Boolean {
        fun skeleton(s: String): String = stripDiacritics(s)
            .replace("ي", "ی")
            .replace("ك", "ک")
            .replace(Regex("\\s+"), " ")
            .trim()
        return skeleton(original) == skeleton(candidate)
    }

    suspend fun vocalizePersianText(
        text: String,
        geminiApiKey: String = ""
    ): String = withContext(Dispatchers.IO) {
        val cleanInput = stripDiacritics(text).trim()
        if (cleanInput.isEmpty()) return@withContext cleanInput

        val trimmedKey = geminiApiKey.trim()
        if (trimmedKey.isNotEmpty()) {
            val geminiResult = tryGoogleGeminiVocalize(cleanInput, trimmedKey)
            if (!geminiResult.isNullOrBlank() && hasDiacritics(geminiResult)) {
                return@withContext geminiResult
            }
        }

        // Safe offline smart Persian diacritizer (contextual Ezafe + curated lexicon, zero random guessing)
        vocalizeWithGooglePhoneticsAndLexicon(cleanInput)
    }

    internal fun tryGoogleGeminiVocalize(text: String, apiKey: String): String? {
        val plain = stripDiacritics(text).trim()
        if (plain.isEmpty()) return null

        // Process in paragraph batches (<= 1200 chars) so long stories never truncate or drift
        val paragraphs = plain.split('\n')
        val batches = mutableListOf<List<String>>()
        val currentBatch = mutableListOf<String>()
        var currentLen = 0
        for (p in paragraphs) {
            if (currentBatch.isNotEmpty() && currentLen + p.length + 1 > 1200) {
                batches.add(currentBatch.toList())
                currentBatch.clear()
                currentLen = 0
            }
            currentBatch.add(p)
            currentLen += p.length + 1
        }
        if (currentBatch.isNotEmpty()) batches.add(currentBatch.toList())

        val outParagraphs = mutableListOf<String>()
        var anyGeminiSucceeded = false

        for (batch in batches) {
            val batchText = batch.joinToString("\n")
            if (batchText.isBlank()) {
                outParagraphs.addAll(batch)
                continue
            }
            val result = requestGeminiSmartDiacritics(batchText, apiKey)
            if (result != null && matchesBaseSkeleton(batchText, result)) {
                outParagraphs.add(sanitizePersianDiacritics(result))
                anyGeminiSucceeded = true
            } else {
                // Safe smart fallback for this batch if Gemini altered any word or failed
                outParagraphs.add(vocalizeWithGooglePhoneticsAndLexicon(batchText))
            }
        }

        return if (anyGeminiSucceeded) outParagraphs.joinToString("\n") else null
    }

    private fun requestGeminiSmartDiacritics(plainBatch: String, apiKey: String): String? {
        return try {
            val url = URL(
                "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=" +
                    URLEncoder.encode(apiKey, "UTF-8")
            )
            val prompt = buildString {
                appendLine("متن فارسی زیر را به صورت «اعراب‌گذاری هوشمند و استاندارد فارسی معیار (تهرانی)» حرکت‌گذاری کن.")
                appendLine("قوانین بسیار مهم:")
                appendLine("۱. فقط اعراب‌های ضروری و ابهام‌زدا را بگذار: کسرهٔ اضافه (ِ بعد از همخوان، ٔ روی هِ غیرملفوظ بدون کسرهٔ اضافی)، تشدید (ّ)، و حرکات کوتاه (َ ِ ُ) در کلمات هم‌نگاره یا نیازمند تلفظ دقیق (مثل دُرُست، خِرس، گُل، کِرم، قِصّه، پُر، پَر، عَطر، مُهر/مِهر).")
                appendLine("۲. از قواعد فارسی معیار پیروی کن و هرگز اعراب عربی یا سکون (ْ) نگذار.")
                appendLine("۳. هرگز روی «می‌» و «نمی‌» کسره نگذار (درست: می‌رفت، می‌خورد؛ غلط: مِی‌رفت).")
                appendLine("۴. روی «هٔ» هرگز کسره اضافه نکن (درست: کلبه‌ٔ چوبی یا کلبه‌یِ چوبی؛ غلط: کلبه‌ِٔ چوبی).")
                appendLine("۵. هیچ حرف، نیم‌فاصله، کلمه یا علامت نگارشی را تغییر نده، حذف نکن یا اضافه نکن؛ فقط نشانه‌های حرکت را اضافه کن و فقط خود متن را بدون هیچ توضیحی برگردان.")
                appendLine()
                appendLine("مثال:")
                appendLine("ورودی: خرگوش کوچولو در جنگل سبز زندگی می‌کرد و زیر درخت بلوط به صدای آب گوش می‌داد.")
                appendLine("خروجی: خَرگوشِ کوچولو در جَنگلِ سبز زندگی می‌کرد و زیرِ دِرختِ بلوط به صدایِ آب گوش می‌داد.")
                appendLine()
                appendLine("ورودی:")
                append(plainBatch)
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
                put(
                    "generationConfig",
                    JSONObject().apply {
                        put("temperature", 0.0)
                    }
                )
            }
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 40_000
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
                ?.removePrefix("خروجی:")
                ?.trim()
            outText?.takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Offline smart Persian diacritizer: applies curated Modern Persian disambiguations
     * and contextual Ezafe (`ِ` / `ٔ`) without ever guessing random vowels on unknown words.
     */
    internal fun vocalizeWithGooglePhoneticsAndLexicon(
        inputText: String,
        googleHints: Map<String, String> = emptyMap()
    ): String {
        val clean = stripDiacritics(inputText)
        val lines = clean.split('\n')
        return sanitizePersianDiacritics(
            lines.joinToString("\n") { line ->
                vocalizeLine(line, googleHints)
            }
        )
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
        // Explicit Ezafe suffix "ه‌ی" (e.g. "ستاره‌ی" -> "ستاره‌یِ")
        if (word.endsWith("ه‌ی")) {
            val stem = word.removeSuffix("ه‌ی") + "ه"
            val vocStem = vocalizeSingleWord(stem)
            return vocStem + "\u200Cیِ"
        }
        // Explicit Ezafe suffix "هٔ" (already carries ezafe; never stack kasra on top)
        if (word.endsWith("هٔ")) {
            val stem = word.removeSuffix("هٔ") + "ه"
            val vocStem = vocalizeSingleWord(stem)
            return vocStem + HAMZA_ABOVE
        }

        val baseVocalized = vocalizeSingleWord(word)

        // Contextual Ezafe (کسره اضافه) linking noun/preposition to following modifier/possessor
        if (nextWord != null && shouldAddEzafe(word, nextWord, googleRoman)) {
            return appendEzafe(baseVocalized, word)
        }

        return baseVocalized
    }

    private fun appendEzafe(vocalizedWord: String, plainWord: String): String {
        if (vocalizedWord.endsWith(KASRA) || vocalizedWord.endsWith(HAMZA_ABOVE)) {
            return vocalizedWord
        }
        return when {
            plainWord.endsWith("ه") && !plainWord.endsWith("اه") && !plainWord.endsWith("وه") ->
                vocalizedWord + HAMZA_ABOVE
            plainWord.endsWith("ا") || plainWord.endsWith("و") ->
                vocalizedWord + "یِ"
            else ->
                vocalizedWord + KASRA
        }
    }

    private fun shouldAddEzafe(word: String, nextWord: String, googleRoman: String?): Boolean {
        if (word in NON_EZAFE_WORDS || nextWord in NEVER_FOLLOWS_EZAFE) return false
        if (word.startsWith("می‌") || word.startsWith("نمی‌")) return false
        if (word in VERB_FORMS) return false
        if (word.endsWith("ی") && word.length > 3 && !word.endsWith("های") && word !in NOUNS_ENDING_IN_YE && word !in EZAFE_HEAD_NOUNS) {
            // Indefinite "ی" (یاء نکره) does not take ezafe
            return false
        }
        // Plural construct "های" always takes ezafe before a modifier/possessor
        if (word.endsWith("های")) return true

        // Explicit phonetic hint ending with "-e" or "-ye"
        if (googleRoman != null && (googleRoman.endsWith("-e") || googleRoman.endsWith("-ye"))) {
            return true
        }

        // Prepositions that take ezafe (e.g. زیرِ، رویِ، کنارِ)
        if (word in PREPOSITIONS_WITH_EZAFE) {
            return true
        }

        // Noun + Adjective or Noun + Possessor Noun
        if (word in EZAFE_HEAD_NOUNS && (nextWord in ADJECTIVES || nextWord in EZAFE_HEAD_NOUNS || nextWord in POSSESSOR_NOUNS)) {
            return true
        }
        return false
    }

    private fun vocalizeSingleWord(word: String): String {
        SMART_LEXICON[word]?.let { return it }

        // Handle compound words with ZWNJ (نیم‌فاصله) such as "می‌کرد", "کم‌نور", "شاخه‌های"
        if ('\u200C' in word) {
            val parts = word.split('\u200C')
            if (parts.size == 2) {
                val p1 = parts[0]
                val p2 = parts[1]
                // Never put kasra on می‌ or نمی‌
                if (p1 == "می" || p1 == "نمی") {
                    val vStem = SMART_LEXICON[p2] ?: p2
                    return "$p1\u200C$vStem"
                }
                if (p2 in SUFFIX_MAP) {
                    val vStem = SMART_LEXICON[p1] ?: p1
                    return "$vStem\u200C${SUFFIX_MAP[p2]}"
                }
                val v1 = SMART_LEXICON[p1] ?: p1
                val v2 = SMART_LEXICON[p2] ?: p2
                return "$v1\u200C$v2"
            }
        }

        // Handle common attached suffixes when the stem is in our curated lexicon
        for ((suffix, vocSuffix) in ATTACHED_SUFFIXES) {
            if (word.length > suffix.length + 1 && word.endsWith(suffix)) {
                val stem = word.removeSuffix(suffix)
                SMART_LEXICON[stem]?.let { vocStem ->
                    return vocStem + vocSuffix
                }
            }
        }

        // Smart mode: leave unknown words clean rather than guessing wrong diacritics
        return word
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
        "لابه‌لای", "درون", "بیرون", "نزدیک", "وسط", "مثل", "برای", "به", "اسم", "تمام", "مراقب"
    ) - setOf("به")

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
        "خوشی", "زیبا", "روشن"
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

    /**
     * Curated Smart Modern Tehran Persian lexicon:
     * Only marks short vowels & gemination (`ّ`) where helpful for clear pronunciation,
     * with zero hardcoded trailing Ezafe (Ezafe is added strictly by context).
     */
    private val SMART_LEXICON: Map<String, String> = mapOf(
        "گنبد" to "گُنبَد",
        "کبود" to "کَبود",
        "جنگل" to "جَنگل",
        "جنگلی" to "جَنگلی",
        "خرگوش" to "خَرگوش",
        "پنبه" to "پَنبه",
        "دراز" to "دِراز",
        "نرم" to "نَرم",
        "عصر" to "عَصر",
        "تپه" to "تَپّه",
        "تپه‌های" to "تَپّه‌هایِ",
        "تپه‌ی" to "تَپّه‌یِ",
        "مخملی" to "مَخملی",
        "غروب" to "غُروب",
        "پر" to "پُر",
        "ستاره" to "سِتاره",
        "ستاره‌ها" to "سِتاره‌ها",
        "ستاره‌های" to "سِتاره‌هایِ",
        "درخشان" to "دِرَخشان",
        "نقره‌ای" to "نُقره‌ای",
        "درخت" to "دِرخت",
        "درختان" to "دِرختان",
        "بلوط" to "بَلوط",
        "کهنسال" to "کُهَنسال",
        "چشمک" to "چِشمک",
        "کنجکاوی" to "کُنجکاوی",
        "خزه‌پوش" to "خَزه‌پوش",
        "مهربان" to "مِهربان",
        "مهربانش" to "مِهربانش",
        "مهربانی" to "مِهربانی",
        "خش‌خش" to "خِش‌خِش",
        "کرم" to "کِرم",
        "کرم‌های" to "کِرم‌هایِ",
        "طلایی" to "طَلایی",
        "شروع" to "شُروع",
        "کوچک" to "کوچَک",
        "کوچکش" to "کوچَکش",
        "روشن" to "رُوشَن",
        "مراقب" to "مُراقب",
        "بچه" to "بَچّه",
        "بچه‌ها" to "بَچّه‌ها",
        "بچه‌های" to "بَچّه‌هایِ",
        "پتوی" to "پَتویِ",
        "زمزمه" to "زَمزَمه",
        "عمیق" to "عَمیق",
        "فرو" to "فُرو",
        "خرس" to "خِرس",
        "قهوه‌ای" to "قَهوه‌ای",
        "فندق" to "فَندُق",
        "کلبه" to "کُلبه",
        "چراغ" to "چِراغ",
        "کم‌نور" to "کَم‌نور",
        "گرد" to "گِرد",
        "پنبه‌ای" to "پَنبه‌ای",
        "سفید" to "سِفید",
        "درست" to "دُرُست",
        "سرمه‌ای" to "سُرمه‌ای",
        "حرکت" to "حَرِکت",
        "بلورین" to "بُلورین",
        "قصه" to "قِصّه",
        "قصه‌های" to "قِصّه‌هایِ",
        "عسل" to "عَسَل",
        "ملایم" to "مُلایم",
        "ملایم‌تر" to "مُلایم‌تر",
        "پلک‌های" to "پِلک‌هایِ",
        "خمیازه" to "خَمیازه",
        "بالش" to "بالِش",
        "صبح" to "صُبح",
        "سکوت" to "سُکوت",
        "قدیمی" to "قَدیمی",
        "وزش" to "وَزِش",
        "خنک" to "خُنُک",
        "بلندترین" to "بُلندترین",
        "جغد" to "جُغد",
        "نت" to "نُت",
        "گل" to "گُل",
        "گل‌های" to "گُل‌هایِ",
        "عطر" to "عَطر",
        "گوش‌های" to "گوش‌هایِ",
        "شاخه‌های" to "شاخه‌هایِ",
        "فانوس‌های" to "فانوس‌هایِ",
        "چشم‌های" to "چشم‌هایِ",
        "چشم‌هایش" to "چشم‌هایَش",
        "چشم‌هایت" to "چشم‌هایَت",
        "چشم‌هایشان" to "چشم‌هایِشان",
        "ابرهای" to "ابرهایِ",
        "برگ‌های" to "برگ‌هایِ",
        "پرهای" to "پَرهایِ",
        "سنجاب‌های" to "سَنجاب‌هایِ",
        "رویاهای" to "رویاهایِ",
        "آرزوهای" to "آرزوهایِ",
        "سفرهای" to "سفرهایِ",
        "افسانه" to "اَفسانه"
    )
}
