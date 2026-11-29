package com.salirezam.somnia.data.repository

import com.salirezam.somnia.data.SecretStore
import com.salirezam.somnia.data.preferences.AppSettings
import com.salirezam.somnia.data.preferences.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Coordinates Room repositories (stories, voices, playlists), DataStore + Keystore settings,
 * one-time migration from legacy `somnia_state.json`, and on-demand JSON export/import for Drive backup.
 * Zero imports from the `ui` package.
 */
class SomniaDataRepository(
    val stories: StoryRepository,
    val voices: VoiceRepository,
    val playlists: PlaylistRepository,
    val settings: SettingsRepository
) {
    private val persistMutex = Mutex()

    suspend fun migrateFromLegacyJsonIfNeeded(
        legacyStateFile: File,
        secretStore: SecretStore,
        builtInStoryTextProvider: (String) -> String? = { null }
    ): Boolean = withContext(Dispatchers.IO) {
        persistMutex.withLock {
            if (!legacyStateFile.exists()) return@withLock false
            val alreadyPopulated = stories.count() > 0 || voices.count() > 0 || playlists.count() > 0
            if (alreadyPopulated) return@withLock false

            val raw = runCatching { legacyStateFile.readText(Charsets.UTF_8) }.getOrNull() ?: return@withLock false
            val snapshot = SomniaSnapshotCodec.decodeJson(
                rawJson = raw,
                encryptedSecrets = secretStore.load(),
                builtInStoryTextProvider = builtInStoryTextProvider
            ) ?: return@withLock false

            writeSnapshotUnlocked(snapshot)

            // If legacy file contained plaintext secrets, delete it outright; otherwise archive as .migrated
            if (snapshot.hadLegacyPlaintextSecrets) {
                runCatching { legacyStateFile.delete() }
            } else {
                val migrated = File(legacyStateFile.parentFile, "${legacyStateFile.name}.migrated")
                if (!legacyStateFile.renameTo(migrated)) {
                    runCatching { legacyStateFile.delete() }
                }
            }
            true
        }
    }

    suspend fun loadSnapshotOrNull(): SomniaSnapshot? = withContext(Dispatchers.IO) {
        val loadedStories = stories.getStories()
        val loadedVoices = voices.getVoices()
        val loadedPlaylists = playlists.getPlaylists()
        if (loadedStories.isEmpty() && loadedVoices.isEmpty() && loadedPlaylists.isEmpty()) {
            return@withContext null
        }
        val loadedSettings = settings.getSettings()
        SomniaSnapshot(
            settings = loadedSettings,
            voices = loadedVoices,
            stories = loadedStories,
            playlists = loadedPlaylists
        )
    }

    suspend fun persistSnapshot(snapshot: SomniaSnapshot) = withContext(Dispatchers.IO) {
        persistMutex.withLock {
            writeSnapshotUnlocked(snapshot)
        }
    }

    suspend fun exportStateJson(): String = withContext(Dispatchers.IO) {
        val loadedSettings = settings.getSettings()
        val loadedVoices = voices.getVoices()
        val loadedStories = stories.getStories()
        val loadedPlaylists = playlists.getPlaylists()
        SomniaSnapshotCodec.encodeJson(
            settings = loadedSettings,
            voices = loadedVoices,
            stories = loadedStories,
            playlists = loadedPlaylists
        )
    }

    suspend fun importStateJson(
        rawJson: String,
        secretStore: SecretStore,
        builtInStoryTextProvider: (String) -> String? = { null }
    ): SomniaSnapshot? = withContext(Dispatchers.IO) {
        persistMutex.withLock {
            val decoded = SomniaSnapshotCodec.decodeJson(
                rawJson = rawJson,
                encryptedSecrets = secretStore.load(),
                builtInStoryTextProvider = builtInStoryTextProvider
            ) ?: return@withLock null
            writeSnapshotUnlocked(decoded)
            decoded
        }
    }

    private suspend fun writeSnapshotUnlocked(snapshot: SomniaSnapshot) {
        settings.updateSettings(snapshot.settings)
        voices.replaceAll(snapshot.voices)
        stories.replaceAll(snapshot.stories)
        playlists.replaceAll(snapshot.playlists)
    }
}
