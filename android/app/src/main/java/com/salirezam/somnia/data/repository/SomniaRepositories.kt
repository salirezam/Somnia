package com.salirezam.somnia.data.repository

import com.salirezam.somnia.data.db.PlaylistDao
import com.salirezam.somnia.data.db.StoryDao
import com.salirezam.somnia.data.db.VoiceDao
import com.salirezam.somnia.data.db.toEntity
import com.salirezam.somnia.data.db.toEntryEntities
import com.salirezam.somnia.data.db.toMoodEntities
import com.salirezam.somnia.data.db.toSceneEntities
import com.salirezam.somnia.data.db.toTrackEntities
import com.salirezam.somnia.model.Playlist
import com.salirezam.somnia.model.Story
import com.salirezam.somnia.model.VoiceProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

interface StoryRepository {
    fun observeStories(): Flow<List<Story>>
    suspend fun getStories(): List<Story>
    suspend fun count(): Int
    suspend fun upsertStory(story: Story, sortOrder: Int = 0)
    suspend fun replaceAll(stories: List<Story>)
    suspend fun deleteStory(storyId: String)
}

interface VoiceRepository {
    fun observeVoices(): Flow<List<VoiceProfile>>
    suspend fun getVoices(): List<VoiceProfile>
    suspend fun count(): Int
    suspend fun upsertVoice(voice: VoiceProfile, sortOrder: Int = 0)
    suspend fun replaceAll(voices: List<VoiceProfile>)
    suspend fun deleteVoice(voiceId: String)
}

interface PlaylistRepository {
    fun observePlaylists(): Flow<List<Playlist>>
    suspend fun getPlaylists(): List<Playlist>
    suspend fun count(): Int
    suspend fun upsertPlaylist(playlist: Playlist, sortOrder: Int = 0)
    suspend fun replaceAll(playlists: List<Playlist>)
    suspend fun deletePlaylist(playlistId: String)
}

class RoomStoryRepository(private val dao: StoryDao) : StoryRepository {
    override fun observeStories(): Flow<List<Story>> =
        dao.observeAllWithDetails().map { list -> list.map { it.toDomain() } }

    override suspend fun getStories(): List<Story> = withContext(Dispatchers.IO) {
        dao.getAllWithDetails().map { it.toDomain() }
    }

    override suspend fun count(): Int = withContext(Dispatchers.IO) { dao.count() }

    override suspend fun upsertStory(story: Story, sortOrder: Int) = withContext(Dispatchers.IO) {
        dao.upsertStoryFull(
            story = story.toEntity(sortOrder),
            scenes = story.toSceneEntities(),
            tracks = story.toTrackEntities()
        )
    }

    override suspend fun replaceAll(stories: List<Story>) = withContext(Dispatchers.IO) {
        val entities = stories.mapIndexed { idx, s -> s.toEntity(idx) }
        val scenes = stories.flatMap { it.toSceneEntities() }
        val tracks = stories.flatMap { it.toTrackEntities() }
        dao.replaceAll(entities, scenes, tracks)
    }

    override suspend fun deleteStory(storyId: String) = withContext(Dispatchers.IO) {
        dao.deleteStoryById(storyId)
    }
}

class RoomVoiceRepository(private val dao: VoiceDao) : VoiceRepository {
    override fun observeVoices(): Flow<List<VoiceProfile>> =
        dao.observeAllWithMoods().map { list -> list.map { it.toDomain() } }

    override suspend fun getVoices(): List<VoiceProfile> = withContext(Dispatchers.IO) {
        dao.getAllWithMoods().map { it.toDomain() }
    }

    override suspend fun count(): Int = withContext(Dispatchers.IO) { dao.count() }

    override suspend fun upsertVoice(voice: VoiceProfile, sortOrder: Int) = withContext(Dispatchers.IO) {
        dao.upsertVoiceFull(
            voice = voice.toEntity(sortOrder),
            moods = voice.toMoodEntities()
        )
    }

    override suspend fun replaceAll(voices: List<VoiceProfile>) = withContext(Dispatchers.IO) {
        val entities = voices.mapIndexed { idx, v -> v.toEntity(idx) }
        val moods = voices.flatMap { it.toMoodEntities() }
        dao.replaceAll(entities, moods)
    }

    override suspend fun deleteVoice(voiceId: String) = withContext(Dispatchers.IO) {
        dao.deleteVoiceById(voiceId)
    }
}

class RoomPlaylistRepository(private val dao: PlaylistDao) : PlaylistRepository {
    override fun observePlaylists(): Flow<List<Playlist>> =
        dao.observeAllWithEntries().map { list -> list.map { it.toDomain() } }

    override suspend fun getPlaylists(): List<Playlist> = withContext(Dispatchers.IO) {
        dao.getAllWithEntries().map { it.toDomain() }
    }

    override suspend fun count(): Int = withContext(Dispatchers.IO) { dao.count() }

    override suspend fun upsertPlaylist(playlist: Playlist, sortOrder: Int) = withContext(Dispatchers.IO) {
        dao.upsertPlaylistFull(
            playlist = playlist.toEntity(sortOrder),
            entries = playlist.toEntryEntities()
        )
    }

    override suspend fun replaceAll(playlists: List<Playlist>) = withContext(Dispatchers.IO) {
        val entities = playlists.mapIndexed { idx, p -> p.toEntity(idx) }
        val entries = playlists.flatMap { it.toEntryEntities() }
        dao.replaceAll(entities, entries)
    }

    override suspend fun deletePlaylist(playlistId: String) = withContext(Dispatchers.IO) {
        dao.deletePlaylistById(playlistId)
    }
}
