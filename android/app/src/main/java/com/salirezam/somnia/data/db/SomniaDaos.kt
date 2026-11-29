package com.salirezam.somnia.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface StoryDao {
    @Transaction
    @Query("SELECT * FROM stories ORDER BY sortOrder ASC")
    fun observeAllWithDetails(): Flow<List<StoryWithDetails>>

    @Transaction
    @Query("SELECT * FROM stories ORDER BY sortOrder ASC")
    suspend fun getAllWithDetails(): List<StoryWithDetails>

    @Query("SELECT COUNT(*) FROM stories")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStory(story: StoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStories(stories: List<StoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScenes(scenes: List<StorySceneEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTracks(tracks: List<StoryVoiceTrackEntity>)

    @Query("DELETE FROM story_scenes WHERE storyId = :storyId")
    suspend fun deleteScenesForStory(storyId: String)

    @Query("DELETE FROM story_voice_tracks WHERE storyId = :storyId")
    suspend fun deleteTracksForStory(storyId: String)

    @Query("DELETE FROM stories WHERE id = :storyId")
    suspend fun deleteStoryById(storyId: String)

    @Query("DELETE FROM stories")
    suspend fun deleteAllStories()

    @Transaction
    suspend fun replaceAll(
        stories: List<StoryEntity>,
        scenes: List<StorySceneEntity>,
        tracks: List<StoryVoiceTrackEntity>
    ) {
        deleteAllStories()
        if (stories.isNotEmpty()) upsertStories(stories)
        if (scenes.isNotEmpty()) upsertScenes(scenes)
        if (tracks.isNotEmpty()) upsertTracks(tracks)
    }

    @Transaction
    suspend fun upsertStoryFull(
        story: StoryEntity,
        scenes: List<StorySceneEntity>,
        tracks: List<StoryVoiceTrackEntity>
    ) {
        upsertStory(story)
        deleteScenesForStory(story.id)
        deleteTracksForStory(story.id)
        if (scenes.isNotEmpty()) upsertScenes(scenes)
        if (tracks.isNotEmpty()) upsertTracks(tracks)
    }
}

@Dao
interface VoiceDao {
    @Transaction
    @Query("SELECT * FROM voice_profiles ORDER BY sortOrder ASC")
    fun observeAllWithMoods(): Flow<List<VoiceWithMoods>>

    @Transaction
    @Query("SELECT * FROM voice_profiles ORDER BY sortOrder ASC")
    suspend fun getAllWithMoods(): List<VoiceWithMoods>

    @Query("SELECT COUNT(*) FROM voice_profiles")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVoice(voice: VoiceProfileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVoices(voices: List<VoiceProfileEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMoods(moods: List<VoiceMoodSampleEntity>)

    @Query("DELETE FROM voice_mood_samples WHERE voiceId = :voiceId")
    suspend fun deleteMoodsForVoice(voiceId: String)

    @Query("DELETE FROM voice_profiles WHERE id = :voiceId")
    suspend fun deleteVoiceById(voiceId: String)

    @Query("DELETE FROM voice_profiles")
    suspend fun deleteAllVoices()

    @Transaction
    suspend fun replaceAll(
        voices: List<VoiceProfileEntity>,
        moods: List<VoiceMoodSampleEntity>
    ) {
        deleteAllVoices()
        if (voices.isNotEmpty()) upsertVoices(voices)
        if (moods.isNotEmpty()) upsertMoods(moods)
    }

    @Transaction
    suspend fun upsertVoiceFull(
        voice: VoiceProfileEntity,
        moods: List<VoiceMoodSampleEntity>
    ) {
        upsertVoice(voice)
        deleteMoodsForVoice(voice.id)
        if (moods.isNotEmpty()) upsertMoods(moods)
    }
}

@Dao
interface PlaylistDao {
    @Transaction
    @Query("SELECT * FROM playlists ORDER BY sortOrder ASC")
    fun observeAllWithEntries(): Flow<List<PlaylistWithEntries>>

    @Transaction
    @Query("SELECT * FROM playlists ORDER BY sortOrder ASC")
    suspend fun getAllWithEntries(): List<PlaylistWithEntries>

    @Query("SELECT COUNT(*) FROM playlists")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylist(playlist: PlaylistEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylists(playlists: List<PlaylistEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntries(entries: List<PlaylistEntryEntity>)

    @Query("DELETE FROM playlist_entries WHERE playlistId = :playlistId")
    suspend fun deleteEntriesForPlaylist(playlistId: String)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylistById(playlistId: String)

    @Query("DELETE FROM playlists")
    suspend fun deleteAllPlaylists()

    @Transaction
    suspend fun replaceAll(
        playlists: List<PlaylistEntity>,
        entries: List<PlaylistEntryEntity>
    ) {
        deleteAllPlaylists()
        if (playlists.isNotEmpty()) upsertPlaylists(playlists)
        if (entries.isNotEmpty()) upsertEntries(entries)
    }

    @Transaction
    suspend fun upsertPlaylistFull(
        playlist: PlaylistEntity,
        entries: List<PlaylistEntryEntity>
    ) {
        upsertPlaylist(playlist)
        deleteEntriesForPlaylist(playlist.id)
        if (entries.isNotEmpty()) upsertEntries(entries)
    }
}
