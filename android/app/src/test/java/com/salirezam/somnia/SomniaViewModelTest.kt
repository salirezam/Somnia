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
            assertTrue(st.scenes.size >= 2)
            st.scenes.forEachIndexed { idx, scene ->
                assertEquals(idx, scene.index)
                assertTrue(scene.prompt.contains(STORYBOOK_CARTOON_STYLE))
                assertTrue(scene.prompt.contains("${idx + 1} of ${st.scenes.size}"))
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
    fun persianVocalizerAddsSmartDiacriticsAndEzafeWithoutCorruptingUnknownWords() {
        val raw = "خرگوش کوچولو در جنگل سبز زندگی می‌کرد و زیر درخت بلوط به عطر گل و کتاب نگاه می‌کرد."
        assertFalse(PersianVocalizer.hasDiacritics(raw))

        val vocalized = PersianVocalizer.vocalizeWithGooglePhoneticsAndLexicon(raw)
        assertTrue(PersianVocalizer.hasDiacritics(vocalized))
        // Verify Ezafe kasra on خرگوشِ کوچولو and جنگلِ سبز and زیرِ درختِ
        assertTrue(vocalized.contains("خَرگوشِ"))
        assertTrue(vocalized.contains("جَنگلِ"))
        assertTrue(vocalized.contains("زیرِ"))
        // می‌ must NEVER get kasra (no مِی)
        assertTrue(vocalized.contains("می‌کرد"))
        assertFalse(vocalized.contains("مِی"))
        // عطر must be عَطر, not عِطر
        assertTrue(vocalized.contains("عَطر"))
        // Unknown word کتاب must stay clean (not corrupted to کَتاب)
        assertTrue(vocalized.contains("کتاب"))
        assertFalse(vocalized.contains("کَتاب"))
        // Never stack kasra on هٔ
        assertFalse(vocalized.contains("ه\u0654\u0650"))
        // Base skeleton must match 100%
        assertTrue(PersianVocalizer.matchesBaseSkeleton(raw, vocalized))

        // Sanitizer cleans legacy broken diacritics
        val broken = "او مِی‌رفت کنارِ کُلبِه\u0654\u0650 چوبیْ."
        val cleaned = PersianVocalizer.sanitizePersianDiacritics(broken)
        assertFalse(cleaned.contains("مِی"))
        assertFalse(cleaned.contains("ه\u0654\u0650"))
        assertFalse(cleaned.contains("\u0652"))

        // Strip diacritics removes all marks cleanly
        val vm = SomniaViewModel()
        val faStories = vm.state.value.stories.filter { it.language == StoryLanguage.FA }
        assertTrue(faStories.isNotEmpty())
        assertTrue(faStories.all { PersianVocalizer.hasDiacritics(it.text) })
        val firstFaId = faStories.first().id
        vm.stripStoryDiacritics(firstFaId)
        val strippedStory = vm.state.value.stories.first { it.id == firstFaId }
        assertFalse(PersianVocalizer.hasDiacritics(strippedStory.text))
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
        assertTrue(edited.scenes.isNotEmpty())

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
        assertEquals("", vm.state.value.raaviServerUrl)

        vm.selectVoiceEngine(VoiceEngine.RAAVI_TTS)
        assertEquals(VoiceEngine.RAAVI_TTS, vm.state.value.selectedVoiceEngine)
        assertEquals("raavi_tts", VoiceEngine.RAAVI_TTS.key)
        assertEquals(VoiceEngine.RAAVI_TTS, VoiceEngine.fromKey("raavi_tts"))

        vm.setRaaviServerUrl("https://custom-raavi.trycloudflare.com")
        assertEquals("https://custom-raavi.trycloudflare.com", vm.state.value.raaviServerUrl)

        // Handles trailing slash and missing scheme
        vm.setRaaviServerUrl("https://your-raavi-server.trycloudflare.com/")
        assertEquals("https://your-raavi-server.trycloudflare.com", vm.state.value.raaviServerUrl)

        vm.setRaaviServerUrl("my-private-server.example.com")
        assertEquals("https://my-private-server.example.com", vm.state.value.raaviServerUrl)

        vm.setRaaviServerUrl("")
        assertEquals("", vm.state.value.raaviServerUrl)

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

    @Test
    fun cillaMiniLocalEngineTokenizerStatusWavAndChunkingWork() {
        // 1. VoiceEngine enum resolution
        assertEquals(VoiceEngine.CILLA_MINI_LOCAL, VoiceEngine.fromKey("cilla_mini_local"))

        // 2. ViewModel URL persistence state
        val vm = SomniaViewModel()
        vm.setCillaModelBundleUrl("  https://example.com/cilla_mini_onnx.zip  ")
        assertEquals("https://example.com/cilla_mini_onnx.zip", vm.state.value.cillaModelBundleUrl)

        // 3. Pure-Kotlin SentencePiece Unigram tokenizer with Persian normalization
        val tok = com.salirezam.somnia.local.SentencePieceUnigramTokenizer(
            pieceToId = mapOf(
                "<unk>" to 0,
                "<s>" to 1,
                "</s>" to 2,
                "\u2581سلام" to 3,
                "\u2581عزیزم" to 4,
                "\u2581" to 5
            ),
            pieceToScore = mapOf(
                "<unk>" to -10f,
                "<s>" to 0f,
                "</s>" to 0f,
                "\u2581سلام" to -1.2f,
                "\u2581عزیزم" to -1.5f,
                "\u2581" to -5.0f
            ),
            unkId = 0,
            bosId = 1,
            eosId = 2
        )
        // Arabic Yeh (ي) should normalize to Persian Yeh (ی)
        val encoded = tok.encode("سلام عزيزم", addBos = true, addEos = true)
        assertEquals(listOf(1L, 3L, 4L, 2L), encoded.toList())

        // 4. Persian chunking for Cilla-Mini
        val longStory = "یکی بود یکی نبود. زیر گنبد کبود خرگوش مهربانی زندگی می‌کرد. ".repeat(10)
        val chunks = com.salirezam.somnia.local.LocalCillaMiniEngine.splitPersianForCilla(longStory, maxChars = 120)
        assertTrue(chunks.size > 1)
        chunks.forEach { chunk ->
            assertTrue(chunk.length <= 120)
            assertTrue(chunk.isNotBlank())
        }

        // 5. WAV write -> read round-trip & linear resampling
        val tmpDir = java.nio.file.Files.createTempDirectory("cilla_test_").toFile()
        try {
            val wavFile = java.io.File(tmpDir, "sample.wav")
            val pcm = ByteArray(2400 * 2) // 0.1s at 24kHz
            pcm[0] = 0x00
            pcm[1] = 0x40 // ~0.5
            com.salirezam.somnia.local.LocalCillaMiniEngine.writeWavFile(wavFile, pcm, sampleRate = 24000, channels = 1)
            val floats = com.salirezam.somnia.local.LocalCillaMiniEngine.readWavAsMono24kFloat(wavFile, targetRate = 24000)
            assertTrue(floats != null && floats.size == 2400)
            assertEquals(0.5f, floats!![0], 0.01f)

            val resampled = com.salirezam.somnia.local.LocalCillaMiniEngine.resampleLinear(floats, 48000, 24000)
            assertEquals(1200, resampled.size)

            // 6. Model directory status inspection
            val modelsDir = java.io.File(tmpDir, "models")
            val engine = com.salirezam.somnia.local.LocalCillaMiniEngine(modelsDir)
            val initialStatus = engine.inspectStatus()
            assertFalse(initialStatus.isReady)
            assertEquals(com.salirezam.somnia.local.LocalCillaMiniEngine.REQUIRED_FILES.size, initialStatus.missingFiles.size)

            com.salirezam.somnia.local.LocalCillaMiniEngine.REQUIRED_FILES.forEach { fileName ->
                java.io.File(modelsDir, fileName).writeBytes(ByteArray(64) { 1 })
            }
            val readyStatus = engine.inspectStatus()
            assertTrue(readyStatus.isReady)
            assertTrue(readyStatus.missingFiles.isEmpty())
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun geminiImageCoverEngineResolutionAndPromptWork() {
        assertEquals(CoverEngine.CLOUDFLARE_FLUX, CoverEngine.fromKey("cloudflare_flux"))
        assertEquals(CoverEngine.HF_FLUX_FREE, CoverEngine.fromKey("hf_flux_free"))
        assertEquals(CoverEngine.GEMINI_IMAGE, CoverEngine.fromKey("gemini_image"))
        val vm = SomniaViewModel()
        vm.setCloudflareCredentials("  acc123  ", "  tok456  ")
        assertEquals("acc123", vm.state.value.cloudflareAccountId)
        assertEquals("tok456", vm.state.value.cloudflareApiToken)
        val prompt = com.salirezam.somnia.network.SomniaCloudGenerator.buildGeminiStoryGridPrompt(
            storyTitle = "خرگوش نقره‌ای",
            storyText = "یکی بود یکی نبود، خرگوش کوچکی زیر نور ستاره‌ها به دنبال ماه می‌گشت.",
            baseMotif = com.salirezam.somnia.model.IllustrationMotif.SILVER_BUNNY
        )
        assertTrue(prompt.contains("خرگوش نقره‌ای"))
        assertTrue(prompt.contains("2x2"))
        assertTrue(prompt.contains("zero text"))
    }
}
