package com.salirezam.somnia.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.salirezam.somnia.model.IllustrationMotif
import com.salirezam.somnia.model.Playlist
import com.salirezam.somnia.model.PlaylistEntry
import com.salirezam.somnia.model.Story
import com.salirezam.somnia.model.StoryIllustration
import com.salirezam.somnia.model.StoryLanguage
import com.salirezam.somnia.model.StoryScene
import com.salirezam.somnia.model.VoiceMood
import com.salirezam.somnia.model.VoiceProfile
import org.json.JSONArray

@Entity(tableName = "stories")
data class StoryEntity(
    @PrimaryKey val id: String,
    val title: String,
    val text: String,
    val language: String,
    val durationMinutes: Int,
    val enabledVoiceIdsJson: String,
    val defaultVoiceId: String,
    val isAudioReady: Boolean,
    val illustrationPrompt: String,
    val illustrationMotif: String,
    val illustrationLocalImagePath: String?,
    val sortOrder: Int
)

@Entity(
    tableName = "story_scenes",
    primaryKeys = ["storyId", "sceneIndex"],
    foreignKeys = [
        ForeignKey(
            entity = StoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["storyId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("storyId")]
)
data class StorySceneEntity(
    val storyId: String,
    val sceneIndex: Int,
    val excerpt: String,
    val prompt: String,
    val motif: String,
    val localImagePath: String?
)

@Entity(
    tableName = "story_voice_tracks",
    primaryKeys = ["storyId", "voiceId"],
    foreignKeys = [
        ForeignKey(
            entity = StoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["storyId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("storyId")]
)
data class StoryVoiceTrackEntity(
    val storyId: String,
    val voiceId: String,
    val audioPath: String
)

data class StoryWithDetails(
    @Embedded val story: StoryEntity,
    @Relation(parentColumn = "id", entityColumn = "storyId")
    val scenes: List<StorySceneEntity>,
    @Relation(parentColumn = "id", entityColumn = "storyId")
    val tracks: List<StoryVoiceTrackEntity>
) {
    fun toDomain(): Story {
        val enabledVoices = runCatching {
            val arr = JSONArray(story.enabledVoiceIdsJson)
            (0 until arr.length()).mapNotNull { arr.optString(it).ifEmpty { null } }
        }.getOrDefault(listOf("voice_dad")).ifEmpty { listOf("voice_dad") }
        val lang = runCatching { StoryLanguage.valueOf(story.language) }.getOrDefault(StoryLanguage.FA)
        val motif = runCatching { IllustrationMotif.valueOf(story.illustrationMotif) }
            .getOrDefault(IllustrationMotif.SLEEPING_FOX)
        val domainScenes = scenes.sortedBy { it.sceneIndex }.map { sc ->
            StoryScene(
                index = sc.sceneIndex,
                excerpt = sc.excerpt,
                prompt = sc.prompt,
                motif = runCatching { IllustrationMotif.valueOf(sc.motif) }.getOrDefault(motif),
                localImagePath = sc.localImagePath
            )
        }.ifEmpty {
            listOf(
                StoryScene(
                    index = 0,
                    excerpt = story.text,
                    prompt = story.illustrationPrompt,
                    motif = motif,
                    localImagePath = story.illustrationLocalImagePath
                )
            )
        }
        val audioMap = tracks.associate { it.voiceId to it.audioPath }
        return Story(
            id = story.id,
            title = story.title,
            text = story.text,
            language = lang,
            durationMinutes = story.durationMinutes,
            enabledVoiceIds = enabledVoices,
            isAudioReady = story.isAudioReady,
            illustration = StoryIllustration(
                prompt = story.illustrationPrompt,
                motif = motif,
                localImagePath = story.illustrationLocalImagePath ?: domainScenes.firstOrNull()?.localImagePath
            ),
            scenes = domainScenes,
            audioPathsByVoice = audioMap,
            defaultVoiceId = story.defaultVoiceId.ifBlank { enabledVoices.first() }
        )
    }
}

fun Story.toEntity(sortOrder: Int): StoryEntity = StoryEntity(
    id = id,
    title = title,
    text = text,
    language = language.name,
    durationMinutes = durationMinutes,
    enabledVoiceIdsJson = JSONArray(enabledVoiceIds).toString(),
    defaultVoiceId = defaultVoiceId,
    isAudioReady = isAudioReady,
    illustrationPrompt = illustration.prompt,
    illustrationMotif = illustration.motif.name,
    illustrationLocalImagePath = illustration.localImagePath,
    sortOrder = sortOrder
)

fun Story.toSceneEntities(): List<StorySceneEntity> = scenes.map { sc ->
    StorySceneEntity(
        storyId = id,
        sceneIndex = sc.index,
        excerpt = sc.excerpt,
        prompt = sc.prompt,
        motif = sc.motif.name,
        localImagePath = sc.localImagePath
    )
}

fun Story.toTrackEntities(): List<StoryVoiceTrackEntity> = audioPathsByVoice.map { (voiceId, path) ->
    StoryVoiceTrackEntity(
        storyId = id,
        voiceId = voiceId,
        audioPath = path
    )
}

@Entity(tableName = "voice_profiles")
data class VoiceProfileEntity(
    @PrimaryKey val id: String,
    val nameFa: String,
    val nameEn: String,
    val sampleSeconds: Int,
    val isReady: Boolean,
    val sampleFilePath: String?,
    val geminiVoiceId: String,
    val sortOrder: Int
)

@Entity(
    tableName = "voice_mood_samples",
    primaryKeys = ["voiceId", "moodKey"],
    foreignKeys = [
        ForeignKey(
            entity = VoiceProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["voiceId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("voiceId")]
)
data class VoiceMoodSampleEntity(
    val voiceId: String,
    val moodKey: String,
    val samplePath: String?,
    val customScript: String?
)

data class VoiceWithMoods(
    @Embedded val voice: VoiceProfileEntity,
    @Relation(parentColumn = "id", entityColumn = "voiceId")
    val moods: List<VoiceMoodSampleEntity>
) {
    fun toDomain(): VoiceProfile {
        val sampleMap = mutableMapOf<VoiceMood, String>()
        val scriptMap = mutableMapOf<VoiceMood, String>()
        for (m in moods) {
            val mood = VoiceMood.fromKey(m.moodKey) ?: continue
            if (!m.samplePath.isNullOrEmpty()) sampleMap[mood] = m.samplePath
            if (!m.customScript.isNullOrEmpty()) scriptMap[mood] = m.customScript
        }
        return VoiceProfile(
            id = voice.id,
            nameFa = voice.nameFa,
            nameEn = voice.nameEn,
            sampleSeconds = voice.sampleSeconds,
            isReady = voice.isReady,
            sampleFilePath = voice.sampleFilePath,
            moodSamples = sampleMap,
            geminiVoiceId = voice.geminiVoiceId,
            customMoodScripts = scriptMap
        )
    }
}

fun VoiceProfile.toEntity(sortOrder: Int): VoiceProfileEntity = VoiceProfileEntity(
    id = id,
    nameFa = nameFa,
    nameEn = nameEn,
    sampleSeconds = sampleSeconds,
    isReady = isReady,
    sampleFilePath = sampleFilePath,
    geminiVoiceId = geminiVoiceId,
    sortOrder = sortOrder
)

fun VoiceProfile.toMoodEntities(): List<VoiceMoodSampleEntity> {
    val allMoods = (moodSamples.keys + customMoodScripts.keys).distinct()
    return allMoods.map { mood ->
        VoiceMoodSampleEntity(
            voiceId = id,
            moodKey = mood.key,
            samplePath = moodSamples[mood],
            customScript = customMoodScripts[mood]
        )
    }
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val titleFa: String,
    val titleEn: String,
    val sortOrder: Int
)

@Entity(
    tableName = "playlist_entries",
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playlistId")]
)
data class PlaylistEntryEntity(
    @PrimaryKey(autoGenerate = true) val rowId: Long = 0,
    val playlistId: String,
    val position: Int,
    val storyId: String,
    val voiceId: String
)

data class PlaylistWithEntries(
    @Embedded val playlist: PlaylistEntity,
    @Relation(parentColumn = "id", entityColumn = "playlistId")
    val entries: List<PlaylistEntryEntity>
) {
    fun toDomain(): Playlist = Playlist(
        id = playlist.id,
        titleFa = playlist.titleFa,
        titleEn = playlist.titleEn,
        entries = entries.sortedBy { it.position }.map {
            PlaylistEntry(storyId = it.storyId, voiceId = it.voiceId)
        }
    )
}

fun Playlist.toEntity(sortOrder: Int): PlaylistEntity = PlaylistEntity(
    id = id,
    titleFa = titleFa,
    titleEn = titleEn,
    sortOrder = sortOrder
)

fun Playlist.toEntryEntities(): List<PlaylistEntryEntity> = entries.mapIndexed { idx, entry ->
    PlaylistEntryEntity(
        playlistId = id,
        position = idx,
        storyId = entry.storyId,
        voiceId = entry.voiceId
    )
}
