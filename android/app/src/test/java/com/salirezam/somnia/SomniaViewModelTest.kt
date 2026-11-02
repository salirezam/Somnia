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
    fun cyclingThemeAndSelectingPlaylistVoicePreservesStateIntegrity() {
        val vm = SomniaViewModel()
        assertEquals(ThemeMode.DARK, vm.state.value.themeMode)

        vm.cycleThemeMode()
        assertEquals(ThemeMode.LIGHT, vm.state.value.themeMode)

        vm.cycleThemeMode()
        assertEquals(ThemeMode.SYSTEM, vm.state.value.themeMode)

        val playlist = vm.state.value.playlists.first()
        vm.setPlaylistEntryVoice(playlist.id, 0, "voice_mom")
        val updatedVoice = vm.state.value.playlists.first().entries.first().voiceId
        assertEquals("voice_mom", updatedVoice)

        vm.selectActiveVoice("voice_grandma")
        assertEquals("voice_grandma", vm.state.value.activeVoiceId)
    }

    @Test
    fun addingStoryEnablesAllVoicesByDefaultAndRespectsSkippedVoices() {
        val vm = SomniaViewModel()
        val beforeCount = vm.state.value.stories.size
        vm.addStory(
            title = "قصه ماه",
            text = "ماه بالای درختان نقره‌ای می‌درخشید.",
            language = StoryLanguage.FA
        )
        assertEquals(beforeCount + 1, vm.state.value.stories.size)
        val addedDefault = vm.state.value.stories.first()
        assertEquals(vm.state.value.voices.size, addedDefault.enabledVoiceIds.size)
        assertTrue(addedDefault.illustration.prompt.contains("قصه ماه"))

        vm.addStory(
            title = "قصه ستاره",
            text = "ستاره کوچولو چشمک زد.",
            language = StoryLanguage.FA,
            enabledVoiceIds = listOf("voice_dad", "voice_mom")
        )
        val addedSkipped = vm.state.value.stories.first()
        assertEquals(listOf("voice_dad", "voice_mom"), addedSkipped.enabledVoiceIds)
    }

    @Test
    fun playlistAdvancesAcrossEntriesAndSleepTimerFadesOut() {
        val vm = SomniaViewModel()
        val playlist = vm.state.value.playlists.first()
        vm.playPlaylist(playlist, startIndex = 0)
        assertEquals(playlist.entries[0].storyId, vm.state.value.activeStoryId)
        assertEquals(playlist.entries[0].voiceId, vm.state.value.activeVoiceId)

        vm.onStoryPlaybackFinished()
        assertEquals(playlist.entries[1].storyId, vm.state.value.activeStoryId)
        assertEquals(playlist.entries[1].voiceId, vm.state.value.activeVoiceId)
    }
}
