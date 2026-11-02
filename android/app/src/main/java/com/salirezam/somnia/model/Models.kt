package com.salirezam.somnia.model

enum class StoryLanguage(val code: String, val labelFa: String, val labelEn: String) {
    FA("fa", "فارسی", "Farsi"),
    EN("en", "انگلیسی", "English")
}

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
        scriptFa = "سلام عزیزم. امشب می‌خواهم برایت یک قصه‌ی قشنگ تعریف کنم. چشم‌هایت را ببند و خوب گوش کن. یکی بود، یکی نبود، غیر از خدا هیچ‌کس نبود.",
        scriptEn = "Hello sweetheart. Tonight I'm going to tell you a lovely little story. Close your eyes, get cozy, and listen carefully."
    ),
    EXCITED(
        key = "excited",
        labelFa = "هیجان‌زده",
        labelEn = "Excited",
        scriptFa = "وای! باورت می‌شه؟ خرگوش کوچولو بالاخره دوستش رو پیدا کرد!",
        scriptEn = "Wow! Can you believe it? The little bunny finally found his friend!"
    ),
    SCARY(
        key = "scary",
        labelFa = "مرموز / ترسناک",
        labelEn = "Mysterious / Scary",
        scriptFa = "یه‌دفعه، از توی تاریکی، یه صدای عجیب اومد…",
        scriptEn = "Suddenly, out of the dark shadows, a strange sound echoed…"
    ),
    SLEEPY(
        key = "sleepy",
        labelFa = "خواب‌آلود",
        labelEn = "Sleepy",
        scriptFa = "حالا دیگه وقت خوابه… چشم‌هات رو ببند… شب بخیر عزیزم.",
        scriptEn = "Now it's time to sleep… close your eyes… goodnight sweetheart."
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
    val moodSamples: Map<VoiceMood, String> = emptyMap()
) {
    fun displayName(lang: StoryLanguage): String =
        if (lang == StoryLanguage.FA) nameFa else nameEn

    fun samplePathForMood(mood: VoiceMood): String? =
        moodSamples[mood] ?: sampleFilePath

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
    val audioPathsByVoice: Map<String, String> = emptyMap()
) {
    val defaultVoiceId: String
        get() = enabledVoiceIds.firstOrNull() ?: "voice_dad"

    fun audioPathForVoice(voiceId: String): String? =
        audioPathsByVoice[voiceId] ?: audioPathsByVoice.values.firstOrNull()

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
        val idx = (clamped * scenes.size).toInt().coerceIn(0, scenes.lastIndex)
        return scenes[idx]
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

fun buildStoryIllustrationPrompt(title: String, sceneExcerpt: String, sceneIndex: Int = 0, totalScenes: Int = 1): String {
    val snippet = sceneExcerpt.take(140).replace("\n", " ").trim()
    val stageHint = when {
        totalScenes <= 1 -> "main bedtime scene"
        sceneIndex == 0 -> "opening scene introducing the character at dusk"
        sceneIndex == totalScenes - 1 -> "final sleepy scene curled up peacefully asleep under the crescent moon"
        else -> "middle adventure scene under starry night sky"
    }
    return "$STORYBOOK_CARTOON_STYLE, $stageHint for story \"$title\": $snippet"
}

fun buildStoryScenes(
    title: String,
    storyText: String,
    baseMotif: IllustrationMotif = IllustrationMotif.SLEEPING_FOX
): List<StoryScene> {
    val sentences = storyText
        .split(Regex("(?<=[.!?؟…\\n])\\s+"))
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    val targetSceneCount = when {
        sentences.size >= 6 -> 4
        sentences.size >= 3 -> 3
        sentences.size == 2 -> 2
        else -> 3
    }

    val chunks: List<String> = if (sentences.size >= 2) {
        val groupSize = (sentences.size + targetSceneCount - 1) / targetSceneCount
        sentences.chunked(groupSize.coerceAtLeast(1)).map { it.joinToString(" ") }
    } else {
        val words = storyText.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val groupSize = (words.size + 2) / 3
        words.chunked(groupSize.coerceAtLeast(1)).map { it.joinToString(" ") }
    }.ifEmpty { listOf(storyText) }

    val motifs = IllustrationMotif.entries
    val startOrdinal = baseMotif.ordinal

    return chunks.mapIndexed { idx, chunk ->
        val motif = motifs[(startOrdinal + idx) % motifs.size]
        StoryScene(
            index = idx,
            excerpt = chunk,
            prompt = buildStoryIllustrationPrompt(title, chunk, idx, chunks.size),
            motif = motif
        )
    }
}
