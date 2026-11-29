package com.salirezam.somnia.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.salirezam.somnia.model.CoverEngine
import com.salirezam.somnia.model.VoiceEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit

/**
 * Facade over AndroidX [WorkManager] for scheduling resilient background story generation
 * and network-constrained Google Drive backups.
 */
class SomniaWorkScheduler(context: Context) {
    private val workManager = WorkManager.getInstance(context.applicationContext)

    fun enqueueDriveBackup(initialDelaySeconds: Long = 3L) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<DriveBackupWorker>()
            .setConstraints(constraints)
            .setInitialDelay(initialDelaySeconds, TimeUnit.SECONDS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30L, TimeUnit.SECONDS)
            .addTag(TAG_DRIVE_BACKUP)
            .build()
        workManager.enqueueUniqueWork(
            DriveBackupWorker.UNIQUE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun enqueueStoryVoiceGeneration(
        storyId: String,
        engine: VoiceEngine,
        targetVoiceIds: List<String> = emptyList(),
        forceRegenerate: Boolean = true
    ) {
        val needsNetwork = engine != VoiceEngine.CILLA_MINI_LOCAL && engine != VoiceEngine.LOCAL_SAMPLE
        val constraints = Constraints.Builder().apply {
            if (needsNetwork) setRequiredNetworkType(NetworkType.CONNECTED)
        }.build()
        val input = workDataOf(
            StoryAssetGenerationWorker.KEY_STORY_ID to storyId,
            StoryAssetGenerationWorker.KEY_MODE to StoryAssetGenerationWorker.MODE_VOICE,
            StoryAssetGenerationWorker.KEY_VOICE_ENGINE to engine.key,
            StoryAssetGenerationWorker.KEY_TARGET_VOICE_IDS to targetVoiceIds.toTypedArray(),
            StoryAssetGenerationWorker.KEY_FORCE_REGENERATE to forceRegenerate
        )
        val request = OneTimeWorkRequestBuilder<StoryAssetGenerationWorker>()
            .setInputData(input)
            .setConstraints(constraints)
            .addTag(tagForStory(storyId))
            .build()
        workManager.enqueueUniqueWork(
            uniqueWorkNameForStory(storyId),
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    fun enqueueStoryCoverGeneration(
        storyId: String,
        engine: CoverEngine,
        variationSeed: Int,
        forceRegenerate: Boolean = true
    ) {
        val needsNetwork = engine != CoverEngine.SOMNIA_CARTOON
        val constraints = Constraints.Builder().apply {
            if (needsNetwork) setRequiredNetworkType(NetworkType.CONNECTED)
        }.build()
        val input = workDataOf(
            StoryAssetGenerationWorker.KEY_STORY_ID to storyId,
            StoryAssetGenerationWorker.KEY_MODE to StoryAssetGenerationWorker.MODE_COVER,
            StoryAssetGenerationWorker.KEY_COVER_ENGINE to engine.key,
            StoryAssetGenerationWorker.KEY_VARIATION_SEED to variationSeed,
            StoryAssetGenerationWorker.KEY_FORCE_REGENERATE to forceRegenerate
        )
        val request = OneTimeWorkRequestBuilder<StoryAssetGenerationWorker>()
            .setInputData(input)
            .setConstraints(constraints)
            .addTag(tagForStory(storyId))
            .build()
        workManager.enqueueUniqueWork(
            uniqueWorkNameForStory(storyId),
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    fun cancelStoryGeneration(storyId: String) {
        workManager.cancelUniqueWork(uniqueWorkNameForStory(storyId))
    }

    fun observeStoryWork(storyId: String): Flow<WorkInfo?> =
        workManager.getWorkInfosForUniqueWorkFlow(uniqueWorkNameForStory(storyId))
            .map { it.firstOrNull() }

    companion object {
        const val TAG_DRIVE_BACKUP = "somnia_drive_backup"
        fun uniqueWorkNameForStory(storyId: String): String = "somnia_gen_$storyId"
        fun tagForStory(storyId: String): String = "somnia_story_$storyId"
    }
}
