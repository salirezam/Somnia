package com.salirezam.somnia.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.salirezam.somnia.R
import com.salirezam.somnia.data.SomniaStorage
import com.salirezam.somnia.local.LocalCillaMiniEngine
import com.salirezam.somnia.model.CoverEngine
import com.salirezam.somnia.model.StoryLanguage
import com.salirezam.somnia.model.VoiceEngine
import com.salirezam.somnia.model.VoiceMood
import com.salirezam.somnia.model.buildStoryScenes
import com.salirezam.somnia.network.CancellationToken
import com.salirezam.somnia.network.CoverArtRequest
import com.salirezam.somnia.network.SomniaCloudGenerator
import com.salirezam.somnia.network.TtsRequest
import kotlinx.coroutines.CancellationException
import java.io.File

/**
 * WorkManager [CoroutineWorker] that performs long-running story audio synthesis and/or scene
 * cover generation in a foreground service (`FOREGROUND_SERVICE_TYPE_DATA_SYNC`) so jobs survive
 * app backgrounding and process recreation, persisting results directly into Room.
 */
class StoryAssetGenerationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val storyId = inputData.getString(KEY_STORY_ID)?.takeIf { it.isNotBlank() }
            ?: return Result.failure(workDataOf(KEY_ERROR to "Missing storyId"))
        val mode = inputData.getString(KEY_MODE) ?: MODE_VOICE
        val voiceEngineKey = inputData.getString(KEY_VOICE_ENGINE)
        val coverEngineKey = inputData.getString(KEY_COVER_ENGINE)
        val targetVoiceIds = inputData.getStringArray(KEY_TARGET_VOICE_IDS)?.toList().orEmpty()
        val forceRegenerate = inputData.getBoolean(KEY_FORCE_REGENERATE, true)
        val variationSeed = inputData.getInt(KEY_VARIATION_SEED, (System.currentTimeMillis() and 0x7fff).toInt())

        val storage = SomniaStorage(applicationContext)
        val snapshot = storage.repository.loadSnapshotOrNull()
            ?: return Result.failure(workDataOf(KEY_ERROR to "No persisted stories found"))
        val story = snapshot.stories.find { it.id == storyId }
            ?: return Result.failure(workDataOf(KEY_ERROR to "Story not found: $storyId"))
        val settings = snapshot.settings
        val isCover = mode == MODE_COVER

        ensureNotificationChannel()
        runCatching {
            setForeground(
                createForegroundInfo(
                    storyTitle = story.title,
                    isCover = isCover,
                    completed = 0,
                    total = 0
                )
            )
        }

        val generator = SomniaCloudGenerator()
        val cancelToken = CancellationToken()

        return try {
            if (isCover) {
                val engine = coverEngineKey?.let { CoverEngine.fromKey(it) } ?: settings.selectedCoverEngine
                val scenesToProcess = if (!forceRegenerate && story.scenes.isNotEmpty()) {
                    story.scenes
                } else {
                    buildStoryScenes(story.title, story.text, story.illustration.motif)
                }
                val stamp = if (forceRegenerate) "_v$variationSeed" else ""
                val destFiles = scenesToProcess.map { sc ->
                    File(storage.coversDir, "cover_${story.id}_s${sc.index}$stamp.jpg")
                }
                val coverRes = generator.generateAllSceneCoversResult(
                    CoverArtRequest(
                        scenes = scenesToProcess,
                        destFiles = destFiles,
                        baseMotif = story.illustration.motif,
                        variationSeed = variationSeed,
                        engine = engine,
                        storyTitle = story.title,
                        storyText = story.text,
                        geminiApiKey = settings.geminiApiKey,
                        cloudflareAccountId = settings.cloudflareAccountId,
                        cloudflareApiToken = settings.cloudflareApiToken,
                        cancellationToken = cancelToken,
                        onProgress = { completed, total ->
                            setProgressAsync(
                                workDataOf(
                                    KEY_STORY_ID to storyId,
                                    KEY_COMPLETED to completed,
                                    KEY_TOTAL to total,
                                    KEY_IS_COVER to true
                                )
                            )
                        }
                    )
                )
                val generatedCount = coverRes.getOrNull()?.count ?: 0
                if (generatedCount > 0) {
                    val updatedScenes = scenesToProcess.mapIndexed { idx, sc ->
                        val f = destFiles.getOrNull(idx)
                        if (f != null && f.exists() && f.length() > 512L) {
                            sc.copy(localImagePath = f.absolutePath)
                        } else sc
                    }
                    val firstCover = updatedScenes.firstOrNull()?.localImagePath ?: story.illustration.localImagePath
                    val updatedStory = story.copy(
                        illustration = story.illustration.copy(localImagePath = firstCover),
                        scenes = updatedScenes
                    )
                    val sortIdx = snapshot.stories.indexOfFirst { it.id == storyId }.coerceAtLeast(0)
                    storage.repository.stories.upsertStory(updatedStory, sortIdx)
                    Result.success(
                        workDataOf(
                            KEY_STORY_ID to storyId,
                            KEY_GENERATED_COUNT to generatedCount,
                            KEY_IS_COVER to true
                        )
                    )
                } else {
                    Result.failure(
                        workDataOf(
                            KEY_STORY_ID to storyId,
                            KEY_ERROR to (coverRes.exceptionOrNull()?.message ?: "Cover generation failed")
                        )
                    )
                }
            } else {
                val engine = voiceEngineKey?.let { VoiceEngine.fromKey(it) } ?: settings.selectedVoiceEngine
                val voicesMap = snapshot.voices.associateBy { it.id }
                val refText = if (story.language == StoryLanguage.FA) {
                    SomniaCloudGenerator.DEFAULT_REF_TEXT_FA
                } else {
                    SomniaCloudGenerator.DEFAULT_REF_TEXT_EN
                }
                val localCilla = if (engine == VoiceEngine.CILLA_MINI_LOCAL) {
                    LocalCillaMiniEngine(storage.cillaModelsDir, storage.cillaVoiceCacheDir)
                } else null

                val voiceIds = targetVoiceIds.ifEmpty { story.enabledVoiceIds }
                var latestStory = story
                var anySuccess = false
                var lastErr: String? = null

                for (voiceId in voiceIds) {
                    if (isStopped) {
                        cancelToken.cancel()
                        return Result.failure(workDataOf(KEY_ERROR to "Cancelled"))
                    }
                    val existingPath = latestStory.audioPathsByVoice[voiceId]
                    if (!forceRegenerate && existingPath != null && File(existingPath).exists()) {
                        anySuccess = true
                        continue
                    }
                    val voiceProfile = voicesMap[voiceId]
                    val customScript = voiceProfile?.customMoodScripts?.get(VoiceMood.CALM)?.takeIf { it.isNotBlank() }
                    val sampleFile = voiceProfile?.sampleFilePath?.let { File(it) }?.takeIf { it.exists() }
                    val stamp = if (forceRegenerate) "_${System.currentTimeMillis() and 0xffff}" else ""
                    val ext = if (engine == VoiceEngine.GOOGLE_TTS) "mp3" else "wav"
                    val destAudio = File(storage.audioDir, "${latestStory.id}_${voiceId}${stamp}.$ext")
                    val isFemale = voiceId.contains("mom") || voiceId.contains("grandma") ||
                        voiceProfile?.nameFa?.contains("مامان") == true ||
                        voiceProfile?.nameFa?.contains("مادر") == true

                    val audioRes = generator.generateStoryAudioResult(
                        TtsRequest(
                            storyText = latestStory.text,
                            language = latestStory.language,
                            voiceSampleFile = sampleFile,
                            refText = customScript ?: refText,
                            destAudioFile = destAudio,
                            isFemaleVoice = isFemale,
                            engine = engine,
                            geminiApiKey = settings.geminiApiKey,
                            geminiVoiceId = voiceProfile?.geminiVoiceId ?: "",
                            raaviServerUrl = settings.raaviServerUrl,
                            raaviTimeoutSeconds = settings.raaviTimeoutSeconds,
                            localCillaEngine = localCilla,
                            cancellationToken = cancelToken,
                            onProgress = { completed, total ->
                                setProgressAsync(
                                    workDataOf(
                                        KEY_STORY_ID to storyId,
                                        KEY_COMPLETED to completed,
                                        KEY_TOTAL to total,
                                        KEY_IS_COVER to false
                                    )
                                )
                            }
                        )
                    )
                    if (audioRes.isSuccess) {
                        anySuccess = true
                        if (forceRegenerate && existingPath != null && existingPath != destAudio.absolutePath) {
                            runCatching { File(existingPath).delete() }
                        }
                        val updatedMap = latestStory.audioPathsByVoice + (voiceId to destAudio.absolutePath)
                        val updatedEnabled = if (voiceId in latestStory.enabledVoiceIds) {
                            latestStory.enabledVoiceIds
                        } else {
                            latestStory.enabledVoiceIds + voiceId
                        }
                        latestStory = latestStory.copy(
                            enabledVoiceIds = updatedEnabled,
                            audioPathsByVoice = updatedMap,
                            isAudioReady = true
                        )
                        val sortIdx = snapshot.stories.indexOfFirst { it.id == storyId }.coerceAtLeast(0)
                        storage.repository.stories.upsertStory(latestStory, sortIdx)
                    } else {
                        lastErr = audioRes.exceptionOrNull()?.message ?: lastErr
                    }
                }

                if (anySuccess) {
                    Result.success(workDataOf(KEY_STORY_ID to storyId, KEY_IS_COVER to false))
                } else {
                    Result.failure(
                        workDataOf(
                            KEY_STORY_ID to storyId,
                            KEY_ERROR to (lastErr ?: "TTS synthesis failed")
                        )
                    )
                }
            }
        } catch (ce: CancellationException) {
            cancelToken.cancel()
            throw ce
        } catch (e: Exception) {
            Result.failure(workDataOf(KEY_STORY_ID to storyId, KEY_ERROR to (e.message ?: "Generation failed")))
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Somnia Story Generation",
                NotificationManager.IMPORTANCE_LOW
            )
            mgr.createNotificationChannel(channel)
        }
    }

    private fun createForegroundInfo(
        storyTitle: String,
        isCover: Boolean,
        completed: Int,
        total: Int
    ): ForegroundInfo {
        val cancelIntent = WorkManager.getInstance(applicationContext).createCancelPendingIntent(id)
        val title = if (isCover) "Generating illustrations: $storyTitle" else "Synthesizing audio: $storyTitle"
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setOngoing(true)
            .setProgress(total.coerceAtLeast(0), completed.coerceAtLeast(0), total <= 0)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel", cancelIntent)
            .build()
        val notifId = (storyTitle.hashCode() and 0x7fff) + 2000
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(notifId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(notifId, notification)
        }
    }

    companion object {
        const val CHANNEL_ID = "somnia_generation"
        const val KEY_STORY_ID = "story_id"
        const val KEY_MODE = "mode"
        const val MODE_VOICE = "voice"
        const val MODE_COVER = "cover"
        const val KEY_VOICE_ENGINE = "voice_engine"
        const val KEY_COVER_ENGINE = "cover_engine"
        const val KEY_TARGET_VOICE_IDS = "target_voice_ids"
        const val KEY_FORCE_REGENERATE = "force_regenerate"
        const val KEY_VARIATION_SEED = "variation_seed"
        const val KEY_COMPLETED = "completed"
        const val KEY_TOTAL = "total"
        const val KEY_IS_COVER = "is_cover"
        const val KEY_GENERATED_COUNT = "generated_count"
        const val KEY_ERROR = "error"
    }
}
