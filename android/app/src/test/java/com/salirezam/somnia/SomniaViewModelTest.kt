package com.salirezam.somnia

import com.salirezam.somnia.model.StoryLanguage
import com.salirezam.somnia.model.formatSeconds
import com.salirezam.somnia.model.toLocalizedDigits
import com.salirezam.somnia.ui.SomniaViewModel
import com.salirezam.somnia.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SomniaViewModelTest {

    @Test
    fun localizedDigitsAndTimeFormattingWorkForFarsiAndEnglish() {
        assertEquals("۱۵", 15.toLocalizedDigits(StoryLanguage.FA))
        assertEquals("15", 15.toLocalizedDigits(StoryLanguage.EN))
        assertEquals("۰۴:۱۵", formatSeconds(255, StoryLanguage.FA))
        assertEquals("04:15", formatSeconds(255, StoryLanguage.EN))
    }

    @Test
    fun cyclingThemeAndPlaylistVoicePreservesStateIntegrity() {
        val vm = SomniaViewModel()
        assertEquals(ThemeMode.DARK, vm.state.value.themeMode)

        vm.cycleThemeMode()
        assertEquals(ThemeMode.LIGHT, vm.state.value.themeMode)

        vm.cycleThemeMode()
        assertEquals(ThemeMode.SYSTEM, vm.state.value.themeMode)

        val playlist = vm.state.value.playlists.first()
        val initialVoice = playlist.entries.first().voiceId
        vm.cyclePlaylistEntryVoice(playlist.id, 0)
        val updatedVoice = vm.state.value.playlists.first().entries.first().voiceId
        assertTrue(initialVoice != updatedVoice)
    }

    @Test
    fun addingStoryCreatesIllustrationPrompt() {
        val vm = SomniaViewModel()
        val beforeCount = vm.state.value.stories.size
        vm.addStory(
            title = "قصه ماه",
            text = "ماه بالای درختان نقره‌ای می‌درخشید.",
            language = StoryLanguage.FA,
            voiceId = "voice_dad"
        )
        assertEquals(beforeCount + 1, vm.state.value.stories.size)
        val added = vm.state.value.stories.first()
        assertTrue(added.illustration.prompt.contains("قصه ماه"))
    }
}
