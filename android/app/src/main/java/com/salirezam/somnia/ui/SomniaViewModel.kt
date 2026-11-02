package com.salirezam.somnia.ui

import androidx.lifecycle.ViewModel
import com.salirezam.somnia.model.IllustrationMotif
import com.salirezam.somnia.model.Playlist
import com.salirezam.somnia.model.PlaylistEntry
import com.salirezam.somnia.model.Story
import com.salirezam.somnia.model.StoryIllustration
import com.salirezam.somnia.model.StoryLanguage
import com.salirezam.somnia.model.VoiceProfile
import com.salirezam.somnia.model.buildStoryIllustrationPrompt
import com.salirezam.somnia.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class SomniaTab {
    STORIES,
    PLAYLISTS,
    VOICES
}

data class SomniaUiState(
    val uiLanguage: StoryLanguage = StoryLanguage.FA,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val currentTab: SomniaTab = SomniaTab.STORIES,
    val stories: List<Story> = initialStories(),
    val voices: List<VoiceProfile> = initialVoices(),
    val playlists: List<Playlist> = initialPlaylists(),
    val activeStoryId: String = "story_bunny",
    val activeVoiceId: String = "voice_dad",
    val isPlaying: Boolean = false,
    val elapsedSeconds: Int = 255,
    val sleepTimerMinutes: Int? = 20,
    val isPlayerSheetOpen: Boolean = false,
    val isAddStoryOpen: Boolean = false,
    val isRecordVoiceOpen: Boolean = false
) {
    val activeStory: Story?
        get() = stories.find { it.id == activeStoryId } ?: stories.firstOrNull()

    fun voiceById(id: String): VoiceProfile =
        voices.find { it.id == id } ?: voices.first()
}

class SomniaViewModel : ViewModel() {
    private val _state = MutableStateFlow(SomniaUiState())
    val state: StateFlow<SomniaUiState> = _state.asStateFlow()

    fun selectTab(tab: SomniaTab) {
        _state.update { it.copy(currentTab = tab) }
    }

    fun toggleLanguage() {
        _state.update { current ->
            val next = if (current.uiLanguage == StoryLanguage.FA) StoryLanguage.EN else StoryLanguage.FA
            current.copy(uiLanguage = next)
        }
    }

    fun cycleThemeMode() {
        _state.update { current ->
            val next = when (current.themeMode) {
                ThemeMode.SYSTEM -> ThemeMode.DARK
                ThemeMode.DARK -> ThemeMode.LIGHT
                ThemeMode.LIGHT -> ThemeMode.SYSTEM
            }
            current.copy(themeMode = next)
        }
    }

    fun playStory(story: Story, voiceId: String = story.defaultVoiceId, openSheet: Boolean = true) {
        val isSameStory = _state.value.activeStoryId == story.id && _state.value.activeVoiceId == voiceId
        _state.update { current ->
            current.copy(
                activeStoryId = story.id,
                activeVoiceId = voiceId,
                isPlaying = true,
                elapsedSeconds = if (isSameStory) current.elapsedSeconds else 0,
                isPlayerSheetOpen = openSheet
            )
        }
    }

    fun togglePlayPause() {
        _state.update { it.copy(isPlaying = !it.isPlaying) }
    }

    fun seekBySeconds(deltaSeconds: Int) {
        _state.update { current ->
            val totalSeconds = (current.activeStory?.durationMinutes ?: 10) * 60
            val next = (current.elapsedSeconds + deltaSeconds).coerceIn(0, totalSeconds)
            current.copy(elapsedSeconds = next)
        }
    }

    fun seekToFraction(fraction: Float) {
        _state.update { current ->
            val totalSeconds = (current.activeStory?.durationMinutes ?: 10) * 60
            val next = (totalSeconds * fraction).toInt().coerceIn(0, totalSeconds)
            current.copy(elapsedSeconds = next)
        }
    }

    fun cycleSleepTimer() {
        val options = listOf(null, 15, 20, 30, 45)
        _state.update { current ->
            val index = options.indexOf(current.sleepTimerMinutes)
            val next = options[(index + 1) % options.size]
            current.copy(sleepTimerMinutes = next)
        }
    }

    fun selectActiveVoice(voiceId: String) {
        _state.update { current ->
            if (current.voices.none { it.id == voiceId }) current
            else current.copy(activeVoiceId = voiceId)
        }
    }

    fun setPlaylistEntryVoice(playlistId: String, entryIndex: Int, voiceId: String) {
        _state.update { current ->
            if (current.voices.none { it.id == voiceId }) return@update current
            val updatedPlaylists = current.playlists.map { pl ->
                if (pl.id != playlistId) return@map pl
                val updatedEntries = pl.entries.mapIndexed { idx, entry ->
                    if (idx == entryIndex) entry.copy(voiceId = voiceId) else entry
                }
                pl.copy(entries = updatedEntries)
            }
            current.copy(playlists = updatedPlaylists)
        }
    }

    fun openPlayerSheet(open: Boolean) {
        _state.update { it.copy(isPlayerSheetOpen = open) }
    }

    fun openAddStory(open: Boolean) {
        _state.update { it.copy(isAddStoryOpen = open) }
    }

    fun openRecordVoice(open: Boolean) {
        _state.update { it.copy(isRecordVoiceOpen = open) }
    }

    fun addStory(
        title: String,
        text: String,
        language: StoryLanguage,
        enabledVoiceIds: List<String> = _state.value.voices.map { it.id }
    ) {
        val cleanTitle = title.trim()
        val cleanText = text.trim()
        if (cleanTitle.isEmpty() || cleanText.isEmpty()) return

        val motifs = IllustrationMotif.entries
        val motif = motifs[_state.value.stories.size % motifs.size]
        val wordCount = cleanText.split(Regex("\\s+")).size
        val estimatedMinutes = (wordCount / 110).coerceAtLeast(3)
        val finalVoices = enabledVoiceIds.ifEmpty { _state.value.voices.map { it.id } }

        val newStory = Story(
            id = "story_${System.currentTimeMillis()}",
            title = cleanTitle,
            text = cleanText,
            language = language,
            durationMinutes = estimatedMinutes,
            enabledVoiceIds = finalVoices,
            isAudioReady = false,
            illustration = StoryIllustration(
                prompt = buildStoryIllustrationPrompt(cleanTitle, cleanText),
                motif = motif
            )
        )
        _state.update { current ->
            current.copy(
                stories = listOf(newStory) + current.stories,
                isAddStoryOpen = false
            )
        }
    }

    fun addVoiceProfile(nameFa: String, nameEn: String) {
        val cleanFa = nameFa.trim().ifEmpty { nameEn.trim() }
        val cleanEn = nameEn.trim().ifEmpty { cleanFa }
        if (cleanFa.isEmpty()) return
        val newVoice = VoiceProfile(
            id = "voice_${System.currentTimeMillis()}",
            nameFa = cleanFa,
            nameEn = cleanEn,
            sampleSeconds = 10,
            isReady = true
        )
        _state.update { current ->
            current.copy(
                voices = current.voices + newVoice,
                isRecordVoiceOpen = false
            )
        }
    }
}

private fun initialVoices(): List<VoiceProfile> = listOf(
    VoiceProfile(
        id = "voice_dad",
        nameFa = "صدای بابا",
        nameEn = "Dad's Voice",
        sampleSeconds = 12,
        isReady = true
    ),
    VoiceProfile(
        id = "voice_mom",
        nameFa = "صدای مامان",
        nameEn = "Mom's Voice",
        sampleSeconds = 11,
        isReady = true
    ),
    VoiceProfile(
        id = "voice_grandma",
        nameFa = "صدای مادربزرگ",
        nameEn = "Grandma's Voice",
        sampleSeconds = 10,
        isReady = false
    )
)

private fun initialStories(): List<Story> {
    val allVoices = listOf("voice_dad", "voice_mom", "voice_grandma")
    return listOf(
        Story(
            id = "story_bunny",
            title = "خرگوش کوچولو و ستاره نقره‌ای",
            text = "یکی بود، یکی نبود. در جنگلی سبز و آرام، خرگوش کوچولویی به اسم پنبه زندگی می‌کرد. هر شب وقتی ماه بالا می‌آمد، پنبه به ستاره‌ی نقره‌ای بالای درخت بلوط نگاه می‌کرد و آرزوهای قشنگش را آهسته در گوش باد می‌گفت.",
            language = StoryLanguage.FA,
            durationMinutes = 15,
            enabledVoiceIds = allVoices,
            isAudioReady = true,
            illustration = StoryIllustration(
                prompt = "Warm muted storybook watercolor of a sleeping little fox/bunny curled on moss under a crescent moon and silver stars",
                motif = IllustrationMotif.SLEEPING_FOX
            )
        ),
        Story(
            id = "story_bear",
            title = "سفر خرس خواب‌آلود به ماه",
            text = "خرس کوچولو خمیازه‌ای کشید و شال‌گردن پشمی‌اش را دور گردنش پیچید. امشب قرار بود روی یک ابر نرم بنشیند و تا خود ماه سفر کند تا ببیند ماه شب‌ها چه لالایی‌ای می‌خواند.",
            language = StoryLanguage.FA,
            durationMinutes = 20,
            enabledVoiceIds = listOf("voice_mom", "voice_dad"),
            isAudioReady = true,
            illustration = StoryIllustration(
                prompt = "Warm muted bedtime storybook illustration of a sleepy brown bear resting on a soft cloud beneath the crescent moon",
                motif = IllustrationMotif.MOON_BEAR
            )
        ),
        Story(
            id = "story_lullaby",
            title = "افسانه لالایی شبانه",
            text = "وقتی چراغ‌های اتاق خاموش می‌شوند و نسیم خنک شب از کنار پرده رد می‌شود، جغد مهربان روی شاخه‌ی بید می‌نشیند و آرام‌ترین لالایی جنگل را برای بچه‌ها می‌خواند.",
            language = StoryLanguage.FA,
            durationMinutes = 12,
            enabledVoiceIds = allVoices,
            isAudioReady = false,
            illustration = StoryIllustration(
                prompt = "Soft storybook watercolor of a gentle owl perched on a willow branch at night with warm lantern light",
                motif = IllustrationMotif.STARLIGHT_OWL
            )
        ),
        Story(
            id = "story_cotton_en",
            title = "Cotton and the Quiet Forest",
            text = "Once upon a time, in a quiet green forest, there lived a little bunny named Cotton. Every evening when the lamp was dimmed, the forest grew still and the silver stars came out one by one.",
            language = StoryLanguage.EN,
            durationMinutes = 10,
            enabledVoiceIds = allVoices,
            isAudioReady = true,
            illustration = StoryIllustration(
                prompt = "Warm muted storybook watercolor of a white bunny resting under a starry night sky in a quiet forest",
                motif = IllustrationMotif.SILVER_BUNNY
            )
        )
    )
}

private fun initialPlaylists(): List<Playlist> = listOf(
    Playlist(
        id = "playlist_bedtime",
        titleFa = "لالایی‌های امشب",
        titleEn = "Tonight's Bedtime",
        entries = listOf(
            PlaylistEntry(storyId = "story_bunny", voiceId = "voice_dad"),
            PlaylistEntry(storyId = "story_bear", voiceId = "voice_mom"),
            PlaylistEntry(storyId = "story_cotton_en", voiceId = "voice_dad")
        )
    ),
    Playlist(
        id = "playlist_short",
        titleFa = "قصه‌های کوتاه خواب",
        titleEn = "Short Nap Stories",
        entries = listOf(
            PlaylistEntry(storyId = "story_lullaby", voiceId = "voice_dad"),
            PlaylistEntry(storyId = "story_cotton_en", voiceId = "voice_mom")
        )
    )
)
