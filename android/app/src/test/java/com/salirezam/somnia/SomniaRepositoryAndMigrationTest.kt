package com.salirezam.somnia

import com.salirezam.somnia.data.SecretStore
import com.salirezam.somnia.data.db.PlaylistWithEntries
import com.salirezam.somnia.data.db.StoryWithDetails
import com.salirezam.somnia.data.db.VoiceWithMoods
import com.salirezam.somnia.data.db.toEntity
import com.salirezam.somnia.data.db.toEntryEntities
import com.salirezam.somnia.data.db.toMoodEntities
import com.salirezam.somnia.data.db.toSceneEntities
import com.salirezam.somnia.data.db.toTrackEntities
import com.salirezam.somnia.data.preferences.AppSettings
import com.salirezam.somnia.data.preferences.SettingsRepository
import com.salirezam.somnia.data.repository.PlaylistRepository
import com.salirezam.somnia.data.repository.SomniaDataRepository
import com.salirezam.somnia.data.repository.SomniaSnapshotCodec
import com.salirezam.somnia.data.repository.StoryRepository
import com.salirezam.somnia.data.repository.VoiceRepository
import com.salirezam.somnia.model.CoverEngine
import com.salirezam.somnia.model.IllustrationMotif
import com.salirezam.somnia.model.Playlist
import com.salirezam.somnia.model.PlaylistEntry
import com.salirezam.somnia.model.Story
import com.salirezam.somnia.model.StoryIllustration
import com.salirezam.somnia.model.StoryLanguage
import com.salirezam.somnia.model.StoryScene
import com.salirezam.somnia.model.VoiceEngine
import com.salirezam.somnia.model.VoiceMood
import com.salirezam.somnia.model.VoiceProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SomniaRepositoryAndMigrationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class InMemoryStoryRepo : StoryRepository {
        private val flow = MutableStateFlow<List<Story>>(emptyList())
        override fun observeStories(): Flow<List<Story>> = flow
        override suspend fun getStories(): List<Story> = flow.value
        override suspend fun count(): Int = flow.value.size
        override suspend fun upsertStory(story: Story, sortOrder: Int) {
            flow.value = flow.value.filterNot { it.id == story.id } + story
        }
        override suspend fun replaceAll(stories: List<Story>) { flow.value = stories }
        override suspend fun deleteStory(storyId: String) {
            flow.value = flow.value.filterNot { it.id == storyId }
        }
    }

    private class InMemoryVoiceRepo : VoiceRepository {
        private val flow = MutableStateFlow<List<VoiceProfile>>(emptyList())
        override fun observeVoices(): Flow<List<VoiceProfile>> = flow
        override suspend fun getVoices(): List<VoiceProfile> = flow.value
        override suspend fun count(): Int = flow.value.size
        override suspend fun upsertVoice(voice: VoiceProfile, sortOrder: Int) {
            flow.value = flow.value.filterNot { it.id == voice.id } + voice
        }
        override suspend fun replaceAll(voices: List<VoiceProfile>) { flow.value = voices }
        override suspend fun deleteVoice(voiceId: String) {
            flow.value = flow.value.filterNot { it.id == voiceId }
        }
    }

    private class InMemoryPlaylistRepo : PlaylistRepository {
        private val flow = MutableStateFlow<List<Playlist>>(emptyList())
        override fun observePlaylists(): Flow<List<Playlist>> = flow
        override suspend fun getPlaylists(): List<Playlist> = flow.value
        override suspend fun count(): Int = flow.value.size
        override suspend fun upsertPlaylist(playlist: Playlist, sortOrder: Int) {
            flow.value = flow.value.filterNot { it.id == playlist.id } + playlist
        }
        override suspend fun replaceAll(playlists: List<Playlist>) { flow.value = playlists }
        override suspend fun deletePlaylist(playlistId: String) {
            flow.value = flow.value.filterNot { it.id == playlistId }
        }
    }

    private class InMemorySettingsRepo : SettingsRepository {
        private val flow = MutableStateFlow(AppSettings())
        override fun observeSettings(): Flow<AppSettings> = flow
        override suspend fun getSettings(): AppSettings = flow.value
        override suspend fun updateSettings(settings: AppSettings) { flow.value = settings }
    }

    private fun sampleStory(): Story = Story(
        id = "story_moon",
        title = "Moonlight",
        text = "Para 1.\n\nPara 2.\n\nPara 3.\n\nPara 4.",
        language = StoryLanguage.EN,
        durationMinutes = 8,
        enabledVoiceIds = listOf("voice_dad", "voice_mom"),
        isAudioReady = true,
        illustration = StoryIllustration(
            prompt = "Cozy moon",
            motif = IllustrationMotif.MOON_BEAR,
            localImagePath = "/covers/s0.jpg"
        ),
        scenes = (0..3).map { idx ->
            StoryScene(
                index = idx,
                excerpt = "Para ${idx + 1}.",
                prompt = "Scene $idx",
                motif = IllustrationMotif.MOON_BEAR,
                localImagePath = "/covers/s$idx.jpg"
            )
        },
        audioPathsByVoice = mapOf("voice_dad" to "/audio/dad.wav"),
        defaultVoiceId = "voice_dad"
    )

    private fun sampleVoice(): VoiceProfile = VoiceProfile(
        id = "voice_dad",
        nameFa = "بابا",
        nameEn = "Dad",
        sampleSeconds = 22,
        isReady = true,
        sampleFilePath = "/voices/dad.wav",
        moodSamples = mapOf(VoiceMood.EXCITED to "/voices/dad_excited.wav"),
        geminiVoiceId = "Puck",
        customMoodScripts = mapOf(VoiceMood.SLEEPY to "Goodnight")
    )

    private fun samplePlaylist(): Playlist = Playlist(
        id = "pl_1",
        titleFa = "شب",
        titleEn = "Night",
        entries = listOf(PlaylistEntry(storyId = "story_moon", voiceId = "voice_dad"))
    )

    @Test
    fun roomEntityMappersRoundTripAccurately() {
        val story = sampleStory()
        val storyDomain = StoryWithDetails(
            story = story.toEntity(0),
            scenes = story.toSceneEntities(),
            tracks = story.toTrackEntities()
        ).toDomain()
        assertEquals(story, storyDomain)

        val voice = sampleVoice()
        val voiceDomain = VoiceWithMoods(
            voice = voice.toEntity(0),
            moods = voice.toMoodEntities()
        ).toDomain()
        assertEquals(voice, voiceDomain)

        val playlist = samplePlaylist()
        val playlistDomain = PlaylistWithEntries(
            playlist = playlist.toEntity(0),
            entries = playlist.toEntryEntities()
        ).toDomain()
        assertEquals(playlist, playlistDomain)
    }

    @Test
    fun snapshotCodecRoundTripsFullState() {
        val settings = AppSettings(
            uiLanguage = StoryLanguage.EN,
            themeModeName = "LIGHT",
            activeStoryId = "story_moon",
            activeVoiceId = "voice_dad",
            selectedVoiceEngine = VoiceEngine.GEMINI_FLASH_TTS,
            selectedCoverEngine = CoverEngine.CLOUDFLARE_FLUX,
            raaviServerUrl = "https://example.trycloudflare.com",
            raaviTimeoutSeconds = 180,
            driveBackupEnabled = true,
            lastDriveSyncAtMs = 123456789L
        )
        val json = SomniaSnapshotCodec.encodeJson(
            settings = settings,
            voices = listOf(sampleVoice()),
            stories = listOf(sampleStory()),
            playlists = listOf(samplePlaylist())
        )
        val decoded = SomniaSnapshotCodec.decodeJson(json)
        assertNotNull(decoded)
        assertEquals(settings, decoded!!.settings)
        assertEquals(listOf(sampleVoice()), decoded.voices)
        assertEquals(listOf(sampleStory()), decoded.stories)
        assertEquals(listOf(samplePlaylist()), decoded.playlists)
        assertFalse(decoded.hadLegacyPlaintextSecrets)
    }

    @Test
    fun legacyJsonMigratesOnceAndArchivesFile() = runTest {
        val storiesRepo = InMemoryStoryRepo()
        val voicesRepo = InMemoryVoiceRepo()
        val playlistsRepo = InMemoryPlaylistRepo()
        val settingsRepo = InMemorySettingsRepo()
        val repo = SomniaDataRepository(storiesRepo, voicesRepo, playlistsRepo, settingsRepo)

        val legacyFile = File(tempFolder.root, "somnia_state.json")
        val secretsFile = File(tempFolder.root, "somnia_secrets.enc")
        legacyFile.writeText(
            SomniaSnapshotCodec.encodeJson(
                settings = AppSettings(uiLanguage = StoryLanguage.EN, activeStoryId = "story_moon"),
                voices = listOf(sampleVoice()),
                stories = listOf(sampleStory()),
                playlists = listOf(samplePlaylist())
            )
        )

        val migratedFirst = repo.migrateFromLegacyJsonIfNeeded(legacyFile, SecretStore(secretsFile))
        assertTrue(migratedFirst)
        assertFalse(legacyFile.exists())
        assertTrue(File(tempFolder.root, "somnia_state.json.migrated").exists())
        assertEquals(1, storiesRepo.count())
        assertEquals(1, voicesRepo.count())
        assertEquals(1, playlistsRepo.count())
        assertEquals(StoryLanguage.EN, settingsRepo.getSettings().uiLanguage)

        // Second run is a no-op
        val migratedSecond = repo.migrateFromLegacyJsonIfNeeded(legacyFile, SecretStore(secretsFile))
        assertFalse(migratedSecond)
    }
}
