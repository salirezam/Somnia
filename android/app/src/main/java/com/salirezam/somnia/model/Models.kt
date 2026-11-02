package com.salirezam.somnia.model

enum class StoryLanguage(val code: String, val labelFa: String, val labelEn: String) {
    FA("fa", "فارسی", "Farsi"),
    EN("en", "انگلیسی", "English")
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

data class VoiceProfile(
    val id: String,
    val nameFa: String,
    val nameEn: String,
    val sampleSeconds: Int,
    val isReady: Boolean,
    val sampleFilePath: String? = null
) {
    fun displayName(lang: StoryLanguage): String =
        if (lang == StoryLanguage.FA) nameFa else nameEn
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
    val audioPathsByVoice: Map<String, String> = emptyMap()
) {
    val defaultVoiceId: String
        get() = enabledVoiceIds.firstOrNull() ?: "voice_dad"

    fun audioPathForVoice(voiceId: String): String? =
        audioPathsByVoice[voiceId] ?: audioPathsByVoice.values.firstOrNull()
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

fun buildStoryIllustrationPrompt(title: String, storyText: String): String {
    val snippet = storyText.take(120).replace("\n", " ").trim()
    return "Warm muted storybook watercolor illustration for bedtime, soft edges, dark night sky and gentle lamp light, no text: $title — $snippet"
}
