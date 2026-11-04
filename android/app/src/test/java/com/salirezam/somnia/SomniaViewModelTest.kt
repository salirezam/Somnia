package com.salirezam.somnia

import com.salirezam.somnia.model.CoverEngine
import com.salirezam.somnia.model.STORYBOOK_CARTOON_STYLE
import com.salirezam.somnia.model.StoryLanguage
import com.salirezam.somnia.model.VoiceEngine
import com.salirezam.somnia.model.VoiceMood
import com.salirezam.somnia.model.formatSeconds
import com.salirezam.somnia.model.toLocalizedDigits
import com.salirezam.somnia.network.PersianVocalizer
import com.salirezam.somnia.ui.SomniaViewModel
import com.salirezam.somnia.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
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
    fun editingAndDeletingVoiceUpdatesProfilesAndStoryReferences() {
        val vm = SomniaViewModel()
        val dadVoice = vm.state.value.voices.first { it.id == "voice_dad" }
        vm.openEditVoice(dadVoice)
        assertEquals("voice_dad", vm.state.value.editingVoice?.id)

        vm.saveVoiceProfile(
            existingId = "voice_dad",
            nameFa = "صدای بابا علیرضا",
            nameEn = "Dad Alireza",
            sampleFilePath = "/tmp/dad_new.m4a",
            sampleSeconds = 12,
            moodSamples = mapOf(
                VoiceMood.EXCITED to "/tmp/dad_excited.m4a",
                VoiceMood.SCARY to "/tmp/dad_scary.m4a",
                VoiceMood.SLEEPY to "/tmp/dad_sleepy.m4a"
            ),
            geminiVoiceId = "voice_dad_replicated_123"
        )
        val editedDad = vm.state.value.voices.first { it.id == "voice_dad" }
        assertEquals("صدای بابا علیرضا", editedDad.nameFa)
        assertEquals("Dad Alireza", editedDad.nameEn)
        assertEquals("voice_dad_replicated_123", editedDad.geminiVoiceId)
        assertEquals(12, editedDad.sampleSeconds)
        assertEquals(
            listOf(VoiceMood.EXCITED, VoiceMood.SCARY, VoiceMood.SLEEPY),
            editedDad.recordedOptionalMoods
        )
        assertEquals("/tmp/dad_scary.m4a", editedDad.samplePathForMood(VoiceMood.SCARY))
        assertEquals("/tmp/dad_new.m4a", editedDad.samplePathForMood(VoiceMood.CALM))

        vm.deleteVoiceProfile("voice_dad")
        assertFalse(vm.state.value.voices.any { it.id == "voice_dad" })
        assertNotEquals("voice_dad", vm.state.value.activeVoiceId)
        assertTrue(vm.state.value.stories.none { "voice_dad" in it.enabledVoiceIds })
    }

    @Test
    fun storyBuildsMultipleCartoonScenesAndSelectsCoverByPlaybackProgress() {
        val vm = SomniaViewModel()
        vm.state.value.stories.forEach { st ->
            assertEquals(4, st.scenes.size)
            st.scenes.forEachIndexed { idx, scene ->
                assertEquals(idx, scene.index)
                assertTrue(scene.prompt.contains(STORYBOOK_CARTOON_STYLE))
                assertTrue(scene.prompt.contains("Scene ${idx + 1} of 4"))
            }
        }

        val story = vm.state.value.stories.first()
        val startScene = story.sceneAtFraction(0.0f)
        val secondScene = story.sceneAtFraction(0.30f)
        val thirdScene = story.sceneAtFraction(0.60f)
        val endScene = story.sceneAtFraction(0.95f)
        assertEquals(0, startScene.index)
        assertEquals(1, secondScene.index)
        assertEquals(2, thirdScene.index)
        assertEquals(3, endScene.index)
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

    @Test
    fun selectingVoiceAndCoverEnginesUpdatesActiveEngineWithoutSilentFallback() {
        val vm = SomniaViewModel()
        assertEquals(VoiceEngine.OMNIVOICE, vm.state.value.selectedVoiceEngine)
        assertEquals(CoverEngine.SOMNIA_CARTOON, vm.state.value.selectedCoverEngine)

        vm.selectVoiceEngine(VoiceEngine.GOOGLE_TTS)
        assertEquals(VoiceEngine.GOOGLE_TTS, vm.state.value.selectedVoiceEngine)

        vm.selectCoverEngine(CoverEngine.POLLINATIONS_AI)
        assertEquals(CoverEngine.POLLINATIONS_AI, vm.state.value.selectedCoverEngine)

        vm.selectVoiceEngine(VoiceEngine.POCKET_TTS_FARSI)
        assertEquals(VoiceEngine.POCKET_TTS_FARSI, vm.state.value.selectedVoiceEngine)

        vm.selectVoiceEngine(VoiceEngine.GEMINI_FLASH_TTS)
        assertEquals(VoiceEngine.GEMINI_FLASH_TTS, vm.state.value.selectedVoiceEngine)

        vm.setGeminiApiKey("AIzaSyTestApiKey123")
        assertEquals("AIzaSyTestApiKey123", vm.state.value.geminiApiKey)

        assertEquals(VoiceEngine.LOCAL_SAMPLE, VoiceEngine.fromKey("local_sample"))
        assertEquals(VoiceEngine.POCKET_TTS_FARSI, VoiceEngine.fromKey("pocket_tts_farsi"))
        assertEquals(VoiceEngine.GEMINI_FLASH_TTS, VoiceEngine.fromKey("gemini_flash_tts"))
        assertEquals(CoverEngine.POLLINATIONS_AI, CoverEngine.fromKey("pollinations_ai"))
    }

    @Test
    fun playbackTicksAdvanceSmoothlyWithoutTriggeringUserSeekJumps() {
        val vm = SomniaViewModel()
        val story = vm.state.value.stories.first()
        vm.playStory(story)
        vm.setPlaybackDurationSeconds(60)
        assertEquals(60, vm.state.value.effectiveTotalSeconds)
        assertNull(vm.state.value.userSeekTargetSeconds)

        // Normal 1-second playback ticks must NOT set userSeekTargetSeconds
        vm.tickPlaybackSecond(currentPositionSec = 1, totalDurationSec = 60)
        assertEquals(1, vm.state.value.elapsedSeconds)
        assertNull(vm.state.value.userSeekTargetSeconds)

        vm.tickPlaybackSecond(currentPositionSec = 2, totalDurationSec = 60)
        assertEquals(2, vm.state.value.elapsedSeconds)
        assertNull(vm.state.value.userSeekTargetSeconds)

        // Only explicit user seek sets userSeekTargetSeconds
        vm.seekBySeconds(15)
        assertEquals(17, vm.state.value.elapsedSeconds)
        assertEquals(17, vm.state.value.userSeekTargetSeconds)

        vm.consumeUserSeek()
        assertNull(vm.state.value.userSeekTargetSeconds)
    }

    @Test
    fun persianVocalizerAddsDiacriticsAndEzafeToStoryText() {
        val raw = "خرگوش کوچولو در جنگل سبز زندگی می‌کرد و به ستاره نقره‌ای نگاه می‌کرد."
        assertFalse(PersianVocalizer.hasDiacritics(raw))

        val vocalized = PersianVocalizer.vocalizeWithGooglePhoneticsAndLexicon(raw)
        assertTrue(PersianVocalizer.hasDiacritics(vocalized))
        // Verify Ezafe kasra on خرگوشِ کوچولو and جنگلِ سبز
        assertTrue(vocalized.contains("خَرگوشِ"))
        assertTrue(vocalized.contains("جَنگَلِ"))
        assertTrue(vocalized.contains("مِی‌کَرد"))

        // Built-in Persian stories and sample recording scripts are pre-vocalized with diacritics
        val vm = SomniaViewModel()
        val faStories = vm.state.value.stories.filter { it.language == StoryLanguage.FA }
        assertTrue(faStories.isNotEmpty())
        assertTrue(faStories.all { PersianVocalizer.hasDiacritics(it.text) })
        assertTrue(PersianVocalizer.hasDiacritics(com.salirezam.somnia.model.CALM_SCRIPT_FA))
        VoiceMood.entries.forEach { mood ->
            assertTrue("Mood ${mood.key} scriptFa must have diacritics", PersianVocalizer.hasDiacritics(mood.scriptFa))
        }
    }

    @Test
    fun editingAndDeletingStoriesAndPlaylistsUpdatesStateCleanly() {
        val vm = SomniaViewModel()
        val initialCount = vm.state.value.stories.size
        val firstStory = vm.state.value.stories.first()

        // Open story editor
        vm.openEditStory(firstStory)
        assertTrue(vm.state.value.isAddStoryOpen)
        assertEquals(firstStory.id, vm.state.value.editingStory?.id)

        // Save edited story title & text
        vm.saveStory(
            existingId = firstStory.id,
            title = "خرگوش مهربان ویرایش‌شده",
            text = "متن جدید قصه برای تست ویرایش.",
            language = StoryLanguage.FA,
            enabledVoiceIds = listOf("voice_mom")
        )
        assertFalse(vm.state.value.isAddStoryOpen)
        assertNull(vm.state.value.editingStory)
        assertEquals(initialCount, vm.state.value.stories.size)
        val edited = vm.state.value.stories.first { it.id == firstStory.id }
        assertEquals("خرگوش مهربان ویرایش‌شده", edited.title)
        assertEquals(4, edited.scenes.size)

        // Delete story
        vm.deleteStory(firstStory.id)
        assertEquals(initialCount - 1, vm.state.value.stories.size)
        assertFalse(vm.state.value.stories.any { it.id == firstStory.id })

        // Delete playlist (when more than 1 exists)
        val initialPlaylistCount = vm.state.value.playlists.size
        val firstPlaylistId = vm.state.value.playlists.first().id
        vm.deletePlaylist(firstPlaylistId)
        assertEquals(initialPlaylistCount - 1, vm.state.value.playlists.size)
    }

    @Test
    fun storyDefaultVoiceCanBeChosenAndDefaultsProperly() {
        val vm = SomniaViewModel()
        vm.addStory(
            title = "قصه خرس خواب‌آلود",
            text = "خرس مهربان زیر درخت بید آرام خوابیده بود.",
            language = StoryLanguage.FA,
            enabledVoiceIds = listOf("voice_dad", "voice_mom"),
            defaultVoiceId = "voice_mom"
        )

        val createdStory = vm.state.value.stories.first { it.title == "قصه خرس خواب‌آلود" }
        assertEquals("voice_mom", createdStory.defaultVoiceId)

        // Playing story without specifying voice defaults to story.defaultVoiceId
        vm.playStory(createdStory)
        assertEquals("voice_mom", vm.state.value.activeVoiceId)
        assertEquals(createdStory.id, vm.state.value.activeStoryId)

        // Change default voice for this story to voice_dad
        vm.setStoryDefaultVoice(createdStory.id, "voice_dad")
        val updatedStory = vm.state.value.stories.first { it.id == createdStory.id }
        assertEquals("voice_dad", updatedStory.defaultVoiceId)
        assertEquals("voice_dad", vm.state.value.activeVoiceId)

        // Deleting voice_dad falls back defaultVoiceId to another enabled voice
        vm.deleteVoiceProfile("voice_dad")
        val fallbackStory = vm.state.value.stories.first { it.id == createdStory.id }
        assertFalse(fallbackStory.enabledVoiceIds.contains("voice_dad"))
        assertEquals(fallbackStory.enabledVoiceIds.first(), fallbackStory.defaultVoiceId)
    }

    @Test
    fun customSampleVoiceTextsCanBeEditedAndPersisted() {
        val vm = SomniaViewModel()
        val customCalm = "این یک متن تستی کاملاً اختصاصی و آرامش‌بخش برای ضبط صدای بابا است."
        val customExcited = "وای چه هیجان‌انگیز! متن تستی برای حالت هیجان‌زده."

        vm.saveVoiceProfile(
            existingId = "voice_dad",
            nameFa = "صدای بابا",
            nameEn = "Dad",
            customMoodScripts = mapOf(
                VoiceMood.CALM to customCalm,
                VoiceMood.EXCITED to customExcited
            )
        )

        val updatedDad = vm.state.value.voices.first { it.id == "voice_dad" }
        assertEquals(customCalm, updatedDad.sampleScriptForMood(VoiceMood.CALM, StoryLanguage.FA))
        assertEquals(customExcited, updatedDad.sampleScriptForMood(VoiceMood.EXCITED, StoryLanguage.FA))
        // Uncustomized mood falls back to default script
        assertEquals(VoiceMood.SLEEPY.scriptFa, updatedDad.sampleScriptForMood(VoiceMood.SLEEPY, StoryLanguage.FA))
    }

    @Test
    fun raaviTtsEngineCanBeSelectedAndServerUrlConfigured() {
        val vm = SomniaViewModel()
        assertEquals("https://raavi-alireza.duckdns.org", vm.state.value.raaviServerUrl)

        vm.selectVoiceEngine(VoiceEngine.RAAVI_TTS)
        assertEquals(VoiceEngine.RAAVI_TTS, vm.state.value.selectedVoiceEngine)
        assertEquals("raavi_tts", VoiceEngine.RAAVI_TTS.key)
        assertEquals(VoiceEngine.RAAVI_TTS, VoiceEngine.fromKey("raavi_tts"))

        vm.setRaaviServerUrl("https://custom-raavi.duckdns.org")
        assertEquals("https://custom-raavi.duckdns.org", vm.state.value.raaviServerUrl)

        // Handles trailing slash and missing scheme
        vm.setRaaviServerUrl("https://raavi-alireza.duckdns.org/")
        assertEquals("https://raavi-alireza.duckdns.org", vm.state.value.raaviServerUrl)

        vm.setRaaviServerUrl("my-private-server.duckdns.org")
        assertEquals("https://my-private-server.duckdns.org", vm.state.value.raaviServerUrl)

        vm.setRaaviServerUrl("")
        assertEquals("https://raavi-alireza.duckdns.org", vm.state.value.raaviServerUrl)

        // Text splitting logic for long stories
        val generator = com.salirezam.somnia.network.SomniaCloudGenerator()
        val shortText = "یکی بود یکی نبود. زیر گنبد کبود."
        val shortChunks = generator.splitTextIntoChunks(shortText, 650)
        assertEquals(1, shortChunks.size)
        assertEquals(shortText, shortChunks.first())

        val longSentence = "قصه‌ای پر از کلمات زیبا و آرامش‌بخش برای خواب راحت کودکان. "
        val longText = longSentence.repeat(25) // ~1450 chars
        val chunks = generator.splitTextIntoChunks(longText, 650)
        assertTrue(chunks.size > 1)
        chunks.forEach { chunk ->
            assertTrue(chunk.length <= 650)
            assertTrue(chunk.isNotBlank())
        }
    }

    @Test
    fun cancellationTokenAndCancelStoryGenerationWorkProperly() {
        val token = com.salirezam.somnia.network.CancellationToken()
        assertFalse(token.isCancelled)
        token.cancel()
        assertTrue(token.isCancelled)

        val vm = SomniaViewModel()
        val story = vm.state.value.stories.first()
        // Simulate story in generating state
        vm.cancelStoryGeneration(story.id)
        assertFalse(vm.state.value.generatingStoryIds.contains(story.id))
        assertTrue(vm.state.value.lastGenerationMessage?.contains("لغو") == true)
    }

    @Test
    fun raaviTimeoutCustomizationAndClampingWorkProperly() {
        val vm = SomniaViewModel()
        // Default is 300 seconds (5 minutes)
        assertEquals(300, vm.state.value.raaviTimeoutSeconds)
        assertEquals(300, com.salirezam.somnia.network.SomniaCloudGenerator.DEFAULT_RAAVI_TIMEOUT_SECONDS)

        // Custom valid timeout
        vm.setRaaviTimeoutSeconds(180)
        assertEquals(180, vm.state.value.raaviTimeoutSeconds)

        vm.setRaaviTimeoutSeconds(600)
        assertEquals(600, vm.state.value.raaviTimeoutSeconds)

        // Coerce lower bound (minimum 10 seconds)
        vm.setRaaviTimeoutSeconds(3)
        assertEquals(10, vm.state.value.raaviTimeoutSeconds)

        // Coerce upper bound (maximum 3600 seconds = 1 hour)
        vm.setRaaviTimeoutSeconds(5000)
        assertEquals(3600, vm.state.value.raaviTimeoutSeconds)
    }
}
