package com.salirezam.somnia.model

enum class StoryLanguage(val code: String, val labelFa: String, val labelEn: String) {
    FA("fa", "فارسی", "Farsi"),
    EN("en", "انگلیسی", "English")
}

enum class VoiceEngine(
    val key: String,
    val labelFa: String,
    val labelEn: String,
    val descFa: String,
    val descEn: String,
    val supportsDiacritics: Boolean = false
) {
    RAAVI_TTS(
        key = "raavi_tts",
        labelFa = "راوی پارسی‌گو (Raavi TTS سرور اختصاصی)",
        labelEn = "Raavi Persian TTS (Custom Server)",
        descFa = "سنتز سریع و شبیه‌سازی صدای فارسی با سرور اختصاصی راوی",
        descEn = "Persian neural TTS and voice cloning via dedicated Raavi server",
        supportsDiacritics = false
    ),
    CILLA_MINI_LOCAL(
        key = "cilla_mini_local",
        labelFa = "سیلا مینی آفلاین (Cilla-Mini روی گوشی)",
        labelEn = "Cilla-Mini Local (On-Device Cloning)",
        descFa = "شبیه‌سازی صدای فارسی کاملاً آفلاین روی گوشی با مدل ۱۸ میلیونی Cilla-Mini",
        descEn = "100% offline on-device Persian zero-shot voice cloning (mehdi-hf/cilla-mini)",
        supportsDiacritics = false
    ),
    OMNIVOICE(
        key = "omnivoice",
        labelFa = "OmniVoice (شبیه‌سازی صدای نمونه)",
        labelEn = "OmniVoice (Voice Cloning)",
        descFa = "شبیه‌سازی لحن و صدای نمونه ضبط‌شده با مدل ابری OmniVoice",
        descEn = "Zero-shot voice cloning on Hugging Face OmniVoice Space",
        supportsDiacritics = true
    ),
    POCKET_TTS_FARSI(
        key = "pocket_tts_farsi",
        labelFa = "Pocket-TTS Farsi v2 (شبیه‌سازی صدای فارسی CPU)",
        labelEn = "Pocket-TTS Farsi v2 (Persian Cloning CPU)",
        descFa = "شبیه‌سازی صدای فارسی با مدل nikravan/pocket-tts-farsi-v2 بدون صف GPU",
        descEn = "Native Persian zero-shot voice cloning on CPU (nikravan/pocket-tts-farsi-v2)",
        supportsDiacritics = true
    ),
    GEMINI_FLASH_TTS(
        key = "gemini_flash_tts",
        labelFa = "گوینده استودیویی گوگل (Gemini 3.8 Flash TTS)",
        labelEn = "Google Studio (Gemini 3.8 Flash TTS)",
        descFa = "سنتز صدای باکیفیت و بازسازی صدا با مدل صوتی Gemini 3.8 Flash",
        descEn = "Studio-grade expressive narration & voice cloning via Gemini 3.8 Flash",
        supportsDiacritics = true
    ),
    GOOGLE_TTS(
        key = "google_tts",
        labelFa = "گوینده ابری گوگل (Google TTS)",
        labelEn = "Google Neural TTS (Fast Cloud)",
        descFa = "تولید سریع و پایدار صدای قصه‌گو بدون نوبت GPU",
        descEn = "Fast, reliable neural speech synthesis without GPU queue",
        supportsDiacritics = true
    ),
    LOCAL_SAMPLE(
        key = "local_sample",
        labelFa = "نمونه ضبط‌شده / لالایی آفلاین",
        labelEn = "Recorded Sample / Offline Lullaby",
        descFa = "استفاده مستقیم از فایل ضبط‌شده یا لالایی آرام آفلاین",
        descEn = "Uses your recorded clip directly or offline calm lullaby",
        supportsDiacritics = false
    );

    fun displayName(lang: StoryLanguage): String =
        if (lang == StoryLanguage.FA) labelFa else labelEn

    fun description(lang: StoryLanguage): String =
        if (lang == StoryLanguage.FA) descFa else descEn

    companion object {
        fun fromKey(key: String): VoiceEngine =
            entries.find { it.key.equals(key, ignoreCase = true) || it.name.equals(key, ignoreCase = true) }
                ?: OMNIVOICE
    }
}

enum class CoverEngine(
    val key: String,
    val labelFa: String,
    val labelEn: String,
    val descFa: String,
    val descEn: String
) {
    CLOUDFLARE_FLUX(
        key = "cloudflare_flux",
        labelFa = "تصویرساز ابری کلودفلر (Cloudflare FLUX رایگان)",
        labelEn = "Cloudflare FLUX AI (Free Daily Tier)",
        descFa = "ساخت ۴ تصویر قصه‌گوی سریع و باکیفیت با FLUX.1-schnell کلودفلر (۱۰ هزار واحد رایگان روزانه)",
        descEn = "Fast, reliable FLUX.1-schnell storybook art via Cloudflare Workers AI (10k free daily Neurons)"
    ),
    HF_FLUX_FREE(
        key = "hf_flux_free",
        labelFa = "هوش مصنوعی رایگان FLUX (بدون کلید API)",
        labelEn = "Free FLUX AI Storybook (No API Key)",
        descFa = "ساخت ۴ تصویر قصه‌گوی باکیفیت با مدل FLUX.1-schnell رایگان و بدون نیاز به کلید API",
        descEn = "High-quality 4-scene storybook art via free public FLUX.1-schnell Spaces (no key needed)"
    ),
    GEMINI_IMAGE(
        key = "gemini_image",
        labelFa = "تصویرساز هوشمند جمینای (Gemini Image)",
        labelEn = "Google Gemini Image (AI Storybook)",
        descFa = "ساخت ۴ تصویر قصه‌گوی باکیفیت و هماهنگ با متن قصه با مدل تصویری Gemini",
        descEn = "Rich 4-scene storybook illustrations tailored to your story via Gemini Image API"
    ),
    SOMNIA_CARTOON(
        key = "somnia_cartoon",
        labelFa = "تصویرساز کارتونی سومنیا (آفلاین و سریع)",
        labelEn = "Somnia Storybook Studio (Fast Offline)",
        descFa = "ساخت فوری تصاویر کارتونی ۴ صحنه‌ای روی گوشی",
        descEn = "Instant on-device 4-scene bedtime cartoon illustrator"
    ),
    POLLINATIONS_AI(
        key = "pollinations_ai",
        labelFa = "هوش مصنوعی ابری (Pollinations AI)",
        labelEn = "Pollinations Cloud AI (Flux)",
        descFa = "ساخت تصویر ابری با مدل Flux (نیازمند سهمیه آزاد سرور)",
        descEn = "Cloud AI image generation via Pollinations Flux endpoint"
    );

    fun displayName(lang: StoryLanguage): String =
        if (lang == StoryLanguage.FA) labelFa else labelEn

    fun description(lang: StoryLanguage): String =
        if (lang == StoryLanguage.FA) descFa else descEn

    companion object {
        fun fromKey(key: String): CoverEngine =
            entries.find { it.key.equals(key, ignoreCase = true) || it.name.equals(key, ignoreCase = true) }
                ?: SOMNIA_CARTOON
    }
}

/**
 * Main (calm) voice-sample scripts (~30 s read-aloud). The same text is sent to the cloning engine as the
 * reference transcript, so the user must read it as written. Richer text (all vowels, long and short
 * sentences, a question, numbers, soft and plosive consonants) gives the cloning model more to learn from.
 */
const val CALM_SCRIPT_FA =
    "سَلام عِزیزَم، شَب بِخِیر. اِمشَب می‌خواهَم بَرایَت یک قِصّه‌یِ قَشَنگ تَعریف کُنَم. " +
        "می‌دانی چِرا سِتاره‌ها شَب‌ها چِشمَک می‌زَنَند؟ چون می‌خواهَند بِه بَچّه‌هایی کِه خوب گوش می‌دَهَند، " +
        "رازهایِ کوچَکِشان را بِگویَند. پَس چِشم‌هایَت را آرام بِبَند و نَفَسِ عِمیقی بِکِش. " +
        "یِکی بود، یِکی نَبود، زیرِ گُنبَدِ کَبود، خَرگوشی با گوش‌هایِ بُلَند و نَرم، " +
        "سِه شَب پُشتِ سَرِ هَم اَز میانِ جَنگَلِ سَبز گُذَشت تا ماه را اَز نَزدیک بِبینَد. " +
        "حالا تو هَم راحَت بِخواب؛ مَن هَمین‌جا کِنارَت هَستَم."

const val CALM_SCRIPT_EN =
    "Hello sweetheart, goodnight. Tonight I'm going to tell you a lovely little story. " +
        "Do you know why the stars twinkle at night? Because they want to whisper their tiny secrets " +
        "to children who listen well. So gently close your eyes and take a slow, deep breath. " +
        "Once upon a time, under a velvet blue sky, a little rabbit with long, soft ears " +
        "walked through the green forest for three nights in a row, just to see the moon up close. " +
        "Now you can sleep easily too; I'm right here beside you."

enum class VoiceMood(
    val key: String,
    val labelFa: String,
    val labelEn: String,
    val scriptFa: String,
    val scriptEn: String
) {
    CALM(
        key = "calm",
        labelFa = "آرام (اصلی)",
        labelEn = "Calm (Main)",
        scriptFa = CALM_SCRIPT_FA,
        scriptEn = CALM_SCRIPT_EN
    ),
    EXCITED(
        key = "excited",
        labelFa = "هیجان‌زده",
        labelEn = "Excited",
        scriptFa = "وای! باوَرِت می‌شِه؟ خَرگوشِ کوچولو باﻵخَره دوستِش رو پِیدا کَرد! " +
            "اون‌قَدر خوشحال شُد کِه اَز تَهِ دِل خَندید و دورِ دِرَختِ بَلوطِ بُزُرگ دَوید. " +
            "نِگاه کُن، نِگاه کُن! یِه سِتاره‌یِ طَلایی دُرُست بالایِ سَرِشون می‌دِرَخشِه!",
        scriptEn = "Wow! Can you believe it? The little bunny finally found his friend! " +
            "He was so happy that he laughed out loud and ran around the big oak tree. " +
            "Look, look! A golden star is shining right above their heads!"
    ),
    SCARY(
        key = "scary",
        labelFa = "مرموز / ترسناک",
        labelEn = "Mysterious / Scary",
        scriptFa = "یِه‌دَفعِه، اَز تویِ تاریکی، یِه صِدایِ عَجیب اومَد… " +
            "خِش‌خِشِ بَرگ‌ها ساکِت شُد و باد اَز وَزیدَن ایستاد. " +
            "کَسی آهِستِه، خِیلی آهِستِه، پُشتِ دِرَختِ کُهَنسال قَدَم بَرمی‌داشت… و بَعد، هَمِه‌جا سُکوت شُد.",
        scriptEn = "Suddenly, out of the dark shadows, a strange sound echoed… " +
        "The rustling leaves went quiet and the wind stopped blowing. " +
        "Someone was slowly, very slowly, stepping behind the ancient tree… and then, everything fell silent."
    ),
    SLEEPY(
        key = "sleepy",
        labelFa = "خواب‌آلود",
        labelEn = "Sleepy",
        scriptFa = "حالا دیگِه وَقتِ خوابِه… پِلک‌هام سَنگین شُدِه و نَفَس‌هام آروم و عِمیق… " +
            "چِشم‌هات رو بِبَند… ماه دارِه بالایِ خونِه مُراقِبِ هَمِه‌مونِه… شَب بِخِیر عِزیزَم، خواب‌هایِ قَشَنگ بِبینی.",
        scriptEn = "Now it's time to sleep… my eyelids are heavy and my breaths are slow and deep… " +
            "close your eyes… the moon is watching over all of us… goodnight sweetheart, sweet dreams."
    );

    fun displayName(lang: StoryLanguage): String =
        if (lang == StoryLanguage.FA) labelFa else labelEn

    fun script(lang: StoryLanguage): String =
        if (lang == StoryLanguage.FA) scriptFa else scriptEn

    companion object {
        val optionalMoods: List<VoiceMood> = listOf(EXCITED, SCARY, SLEEPY)

        fun fromKey(key: String): VoiceMood? =
            entries.find { it.key.equals(key, ignoreCase = true) || it.name.equals(key, ignoreCase = true) }
    }
}

enum class IllustrationMotif {
    SLEEPING_FOX,
    MOON_BEAR,
    SILVER_BUNNY,
    STARLIGHT_OWL
}

data class StoryIllustration(
    val prompt: String,
    val motif: IllustrationMotif,
    val localImagePath: String? = null
)

data class StoryScene(
    val index: Int,
    val excerpt: String,
    val prompt: String,
    val motif: IllustrationMotif,
    val localImagePath: String? = null
)

data class VoiceProfile(
    val id: String,
    val nameFa: String,
    val nameEn: String,
    val sampleSeconds: Int,
    val isReady: Boolean,
    val sampleFilePath: String? = null,
    val moodSamples: Map<VoiceMood, String> = emptyMap(),
    val geminiVoiceId: String = "",
    val customMoodScripts: Map<VoiceMood, String> = emptyMap()
) {
    fun displayName(lang: StoryLanguage): String =
        if (lang == StoryLanguage.FA) nameFa else nameEn

    fun samplePathForMood(mood: VoiceMood): String? =
        moodSamples[mood] ?: sampleFilePath

    fun sampleScriptForMood(mood: VoiceMood, lang: StoryLanguage): String =
        customMoodScripts[mood]?.takeIf { it.isNotBlank() } ?: mood.script(lang)

    val recordedOptionalMoods: List<VoiceMood>
        get() = VoiceMood.optionalMoods.filter { !moodSamples[it].isNullOrEmpty() }
}

data class Story(
    val id: String,
    val title: String,
    val text: String,
    val language: StoryLanguage,
    val durationMinutes: Int,
    val enabledVoiceIds: List<String>,
    val isAudioReady: Boolean,
    val illustration: StoryIllustration,
    val scenes: List<StoryScene> = listOf(
        StoryScene(
            index = 0,
            excerpt = text,
            prompt = illustration.prompt,
            motif = illustration.motif,
            localImagePath = illustration.localImagePath
        )
    ),
    val audioPathsByVoice: Map<String, String> = emptyMap(),
    val defaultVoiceId: String = enabledVoiceIds.firstOrNull() ?: "voice_dad"
) {
    fun audioPathForVoice(voiceId: String): String? =
        audioPathsByVoice[voiceId] ?: audioPathsByVoice.values.firstOrNull()

    fun sceneFractionRange(sceneIndex: Int): Pair<Float, Float> {
        if (scenes.isEmpty()) return Pair(0f, 1f)
        val safeIdx = sceneIndex.coerceIn(0, scenes.lastIndex)
        val weights = scenes.map { estimateSpokenDurationUnits(it.excerpt) }
        val totalWeight = weights.sum().coerceAtLeast(1f)
        var acc = 0f
        for (i in 0 until safeIdx) {
            acc += weights[i]
        }
        val start = (acc / totalWeight).coerceIn(0f, 1f)
        val end = ((acc + weights[safeIdx]) / totalWeight).coerceIn(start, 1f)
        return Pair(start, end)
    }

    fun sceneAtFraction(fraction: Float): StoryScene {
        if (scenes.isEmpty()) {
            return StoryScene(
                index = 0,
                excerpt = text,
                prompt = illustration.prompt,
                motif = illustration.motif,
                localImagePath = illustration.localImagePath
            )
        }
        val clamped = fraction.coerceIn(0f, 0.9999f)
        val weights = scenes.map { estimateSpokenDurationUnits(it.excerpt) }
        val totalWeight = weights.sum().coerceAtLeast(1f)
        val targetWeight = clamped * totalWeight
        var acc = 0f
        for (i in scenes.indices) {
            acc += weights[i]
            if (targetWeight < acc || i == scenes.lastIndex) {
                return scenes[i]
            }
        }
        return scenes.last()
    }
}

data class PlaylistEntry(
    val storyId: String,
    val voiceId: String
)

data class Playlist(
    val id: String,
    val titleFa: String,
    val titleEn: String,
    val entries: List<PlaylistEntry>
) {
    fun displayTitle(lang: StoryLanguage): String =
        if (lang == StoryLanguage.FA) titleFa else titleEn
}

fun estimateSpokenDurationUnits(text: String): Float {
    val clean = text.replace(Regex("[\\u064B-\\u065F\\u0670\\u200C\\u200D«»\"'()\\[\\]]"), "").trim()
    if (clean.isEmpty()) return 12f
    var units = 0f
    for (ch in clean) {
        units += when (ch) {
            '.', '!', '?', '؟', '…', '\n' -> 18f   // Sentence/dialogue pause (~0.75s in Persian TTS)
            '،', ',', '؛', ';', ':' -> 6.5f        // Clause pause (~0.28s)
            ' ', '\t' -> 0.6f                      // Inter-word breath
            else -> 1.0f                           // Spoken character
        }
    }
    return units.coerceAtLeast(12f)
}

data class AudioSyncSegment(
    val startMs: Long,
    val endMs: Long,
    val charStart: Int,
    val charEnd: Int
)

data class AudioSyncMap(
    val totalMs: Long,
    val totalChars: Int,
    val segments: List<AudioSyncSegment>
) {
    fun charOffsetAtMs(elapsedMs: Long): Float {
        if (segments.isEmpty() || totalMs <= 0L) return 0f
        val clamped = elapsedMs.coerceIn(0L, totalMs)
        val seg = segments.firstOrNull { clamped <= it.endMs } ?: segments.last()
        val segDur = (seg.endMs - seg.startMs).coerceAtLeast(1L)
        val localFrac = ((clamped - seg.startMs).toFloat() / segDur.toFloat()).coerceIn(0f, 1f)
        return seg.charStart + localFrac * (seg.charEnd - seg.charStart)
    }

    fun msForCharOffset(charOffset: Int): Long {
        if (segments.isEmpty() || totalMs <= 0L) return 0L
        val clamped = charOffset.coerceIn(0, totalChars)
        val seg = segments.firstOrNull { clamped <= it.charEnd } ?: segments.last()
        val segChars = (seg.charEnd - seg.charStart).coerceAtLeast(1)
        val localFrac = ((clamped - seg.charStart).toFloat() / segChars.toFloat()).coerceIn(0f, 1f)
        return seg.startMs + (localFrac * (seg.endMs - seg.startMs)).toLong()
    }
}

private object AudioSyncCache {
    private val cache = java.util.concurrent.ConcurrentHashMap<String, AudioSyncMap?>()
    private val missing = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    fun load(audioPath: String?): AudioSyncMap? {
        if (audioPath.isNullOrBlank()) return null
        val syncFile = java.io.File("$audioPath.sync.json")
        if (!syncFile.exists()) {
            missing.add(audioPath)
            return null
        }
        val key = "${syncFile.absolutePath}_${syncFile.lastModified()}"
        cache[key]?.let { return it }
        return runCatching {
            val root = org.json.JSONObject(syncFile.readText(Charsets.UTF_8))
            val totalMs = root.optLong("totalMs", 0L)
            val totalChars = root.optInt("totalChars", 1)
            val arr = root.optJSONArray("segments") ?: return null
            val list = mutableListOf<AudioSyncSegment>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                list.add(
                    AudioSyncSegment(
                        startMs = o.optLong("startMs", 0L),
                        endMs = o.optLong("endMs", 0L),
                        charStart = o.optInt("charStart", 0),
                        charEnd = o.optInt("charEnd", 0)
                    )
                )
            }
            if (list.isEmpty() || totalMs <= 0L) null
            else AudioSyncMap(totalMs, totalChars, list).also { cache[key] = it }
        }.getOrNull()
    }
}

fun normalizeSyncText(text: String): String =
    text.replace(Regex("[\\u064B-\\u065F\\u0670]"), "")
        .replace(Regex("\\s+"), " ")
        .trim()

fun writeAudioSyncSidecar(
    destAudioFile: java.io.File,
    durationsMs: List<Long>,
    segmentTexts: List<String>
): Boolean {
    if (durationsMs.size != segmentTexts.size || durationsMs.isEmpty()) return false
    val arr = org.json.JSONArray()
    var cursorMs = 0L
    var charCursor = 0
    for (i in durationsMs.indices) {
        val durMs = durationsMs[i].coerceAtLeast(1L)
        val segLen = normalizeSyncText(segmentTexts[i]).length.coerceAtLeast(1)
        val obj = org.json.JSONObject().apply {
            put("startMs", cursorMs)
            put("endMs", cursorMs + durMs)
            put("charStart", charCursor)
            put("charEnd", charCursor + segLen)
        }
        arr.put(obj)
        cursorMs += durMs
        charCursor += segLen + 1 // +1 for space between segments
    }
    if (cursorMs <= 0L) return false
    val root = org.json.JSONObject().apply {
        put("totalMs", cursorMs)
        put("totalChars", (charCursor - 1).coerceAtLeast(1))
        put("segments", arr)
    }
    return runCatching {
        java.io.File("${destAudioFile.absolutePath}.sync.json")
            .writeText(root.toString(), Charsets.UTF_8)
        true
    }.getOrDefault(false)
}

fun Story.normalizedSceneCharRanges(): List<Pair<Int, Int>> {
    if (scenes.isEmpty()) return listOf(Pair(0, text.length.coerceAtLeast(1)))
    val ranges = mutableListOf<Pair<Int, Int>>()
    var cursor = 0
    for (sc in scenes) {
        val cleanLen = normalizeSyncText(sc.excerpt).length.coerceAtLeast(1)
        ranges.add(Pair(cursor, cursor + cleanLen))
        cursor += cleanLen + 1
    }
    return ranges
}

fun Story.syncSceneAndProgress(
    elapsedSeconds: Int,
    totalSeconds: Int,
    audioPath: String?,
    elapsedMs: Long? = null
): Pair<StoryScene, Float> {
    val safeTotal = totalSeconds.coerceAtLeast(1)
    val effectiveMs = (elapsedMs ?: (elapsedSeconds.toLong() * 1000L)).coerceAtLeast(0L)
    val syncMap = AudioSyncCache.load(audioPath)
    if (syncMap != null && scenes.isNotEmpty()) {
        val clampedMs = effectiveMs.coerceIn(0L, syncMap.totalMs)
        val charPos = syncMap.charOffsetAtMs(clampedMs)
        val ranges = normalizedSceneCharRanges()
        val totalRangeChars = ranges.lastOrNull()?.second?.coerceAtLeast(1) ?: 1
        val scaledPos = charPos * (totalRangeChars.toFloat() / syncMap.totalChars.coerceAtLeast(1).toFloat())
        for (i in scenes.indices) {
            val (sStart, sEnd) = ranges[i]
            if (scaledPos <= sEnd || i == scenes.lastIndex) {
                val localProg = ((scaledPos - sStart) / (sEnd - sStart).coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                return Pair(scenes[i], localProg)
            }
        }
    }
    val frac = (effectiveMs.toFloat() / (safeTotal.toFloat() * 1000f)).coerceIn(0f, 1f)
    val scene = sceneAtFraction(frac)
    val (sStart, sEnd) = sceneFractionRange(scene.index)
    val localProg = if (sEnd > sStart) ((frac - sStart) / (sEnd - sStart)).coerceIn(0f, 1f) else 0f
    return Pair(scene, localProg)
}

fun Story.seekFractionForScene(
    sceneIndex: Int,
    audioPath: String?,
    totalSeconds: Int = 0
): Float {
    if (scenes.isEmpty()) return 0f
    val safeIdx = sceneIndex.coerceIn(0, scenes.lastIndex)
    if (safeIdx == 0) return 0f
    val syncMap = AudioSyncCache.load(audioPath)
    if (syncMap != null && syncMap.totalMs > 0L) {
        val ranges = normalizedSceneCharRanges()
        val totalRangeChars = ranges.lastOrNull()?.second?.coerceAtLeast(1) ?: 1
        val sceneStartChar = ranges[safeIdx].first
        val sceneEndChar = ranges[safeIdx].second
        val startMs = syncMap.msForCharOffset(
            (sceneStartChar.toFloat() * (syncMap.totalChars.toFloat() / totalRangeChars.toFloat())).toInt()
        )
        val endMs = syncMap.msForCharOffset(
            (sceneEndChar.toFloat() * (syncMap.totalChars.toFloat() / totalRangeChars.toFloat())).toInt()
        )
        // Round up to the next whole second inside the target scene so integer elapsedSeconds
        // immediately resolves to this exact scene on frame 0 instead of lingering in the previous scene.
        val ceilStartMs = (((startMs + 999L) / 1000L) * 1000L).coerceAtMost(endMs)
        val safeTargetMs = maxOf(startMs, ceilStartMs)
        return (safeTargetMs.toFloat() / syncMap.totalMs.toFloat()).coerceIn(0f, 0.995f)
    }
    val (startFrac, endFrac) = sceneFractionRange(safeIdx)
    val oneSecFrac = if (totalSeconds > 0) (1.05f / totalSeconds.toFloat()) else 0.005f
    val nudged = (startFrac + oneSecFrac).coerceAtMost((startFrac + endFrac) * 0.5f)
    return nudged.coerceIn(0f, 0.995f)
}

fun Int.toLocalizedDigits(lang: StoryLanguage): String {
    if (lang != StoryLanguage.FA) return this.toString()
    val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
    return this.toString().map { ch ->
        if (ch in '0'..'9') persianDigits[ch - '0'] else ch
    }.joinToString("")
}

fun formatSeconds(seconds: Int, lang: StoryLanguage): String {
    val mins = (seconds / 60).coerceAtLeast(0)
    val secs = (seconds % 60).coerceAtLeast(0)
    val mm = mins.toString().padStart(2, '0')
    val ss = secs.toString().padStart(2, '0')
    val raw = "$mm:$ss"
    if (lang != StoryLanguage.FA) return raw
    val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
    return raw.map { ch -> if (ch in '0'..'9') persianDigits[ch - '0'] else ch }.joinToString("")
}

const val STORYBOOK_CARTOON_STYLE =
    "Cozy 2D bedtime storybook cartoon illustration, soft watercolor and colored-pencil texture, " +
        "warm muted night palette with deep indigo sky and soft golden crescent moon glow, " +
        "gentle rounded cute animal characters on mossy hills, peaceful nursery atmosphere, no text, no letters"

fun buildStoryIllustrationPrompt(title: String, sceneExcerpt: String, sceneIndex: Int = 0, totalScenes: Int = 4): String {
    val snippet = sceneExcerpt.take(180).replace("\n", " ").trim()
    val progress = if (totalScenes > 1) sceneIndex.toFloat() / (totalScenes - 1).toFloat() else 0f
    val stageHint = when {
        sceneIndex == 0 -> "Opening scene (${sceneIndex + 1} of $totalScenes): warm twilight introduction"
        progress >= 0.85f -> "Closing scene (${sceneIndex + 1} of $totalScenes): peaceful sleepy ending under stars and crescent moon"
        progress >= 0.5f -> "Scene ${sceneIndex + 1} of $totalScenes: magical glowing evening moment"
        else -> "Scene ${sceneIndex + 1} of $totalScenes: gentle storybook adventure"
    }
    return "$STORYBOOK_CARTOON_STYLE, full-bleed edge-to-edge artwork with no white borders and no frames, $stageHint for story \"$title\": $snippet"
}

fun buildStoryScenes(
    title: String,
    storyText: String,
    baseMotif: IllustrationMotif = IllustrationMotif.SLEEPING_FOX
): List<StoryScene> {
    val rawParagraphs = storyText
        .split(Regex("\\n+"))
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    val maxScenes = 16

    // Merge very short dialogue/exclamation lines into adjacent paragraphs so each scene has real visual content
    val mergedParagraphs = mutableListOf<String>()
    for (p in rawParagraphs) {
        if (mergedParagraphs.isEmpty()) {
            mergedParagraphs.add(p)
        } else if (mergedParagraphs.last().length < 90) {
            mergedParagraphs[mergedParagraphs.lastIndex] = mergedParagraphs.last() + " " + p
        } else if (p.length < 55 && rawParagraphs.size > 6) {
            mergedParagraphs[mergedParagraphs.lastIndex] = mergedParagraphs.last() + " " + p
        } else {
            mergedParagraphs.add(p)
        }
    }

    val chunks: List<String> = when {
        mergedParagraphs.size > maxScenes -> {
            // Evenly group paragraphs into maxScenes buckets
            val result = mutableListOf<String>()
            for (i in 0 until maxScenes) {
                val start = (i * mergedParagraphs.size) / maxScenes
                val end = ((i + 1) * mergedParagraphs.size) / maxScenes
                if (end > start) {
                    result.add(mergedParagraphs.subList(start, end).joinToString(" "))
                }
            }
            result
        }
        mergedParagraphs.size >= 2 -> mergedParagraphs
        else -> {
            // Single-paragraph story: split into up to 4 sentence groups
            val sentences = storyText
                .split(Regex("(?<=[.!?؟…\\n])\\s+"))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            if (sentences.size >= 2) {
                val target = minOf(4, sentences.size)
                val groupSize = (sentences.size + target - 1) / target
                sentences.chunked(groupSize.coerceAtLeast(1))
                    .map { it.joinToString(" ") }
            } else {
                listOf(storyText.ifBlank { title })
            }
        }
    }

    val finalChunks = if (chunks.isEmpty()) listOf(storyText.ifBlank { title }) else chunks
    val motifs = IllustrationMotif.entries
    val startOrdinal = baseMotif.ordinal

    return finalChunks.mapIndexed { idx, chunk ->
        val motif = motifs[(startOrdinal + idx) % motifs.size]
        StoryScene(
            index = idx,
            excerpt = chunk,
            prompt = buildStoryIllustrationPrompt(title, chunk, idx, finalChunks.size),
            motif = motif
        )
    }
}
