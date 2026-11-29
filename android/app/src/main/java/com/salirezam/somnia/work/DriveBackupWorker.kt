package com.salirezam.somnia.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.salirezam.somnia.cloud.DriveBackupEngine
import com.salirezam.somnia.cloud.GoogleAuthManager
import com.salirezam.somnia.data.SomniaStorage

/**
 * WorkManager [CoroutineWorker] that backs up Somnia's Room/DataStore snapshot and media files to
 * Google Drive whenever a network connection is available, with automatic WorkManager backoff.
 */
class DriveBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val storage = SomniaStorage(applicationContext)
        val settings = storage.repository.settings.getSettings()
        if (!settings.driveBackupEnabled) {
            return Result.success()
        }

        val auth = GoogleAuthManager(applicationContext)
        if (auth.getSignedInAccount() == null) {
            return Result.success()
        }
        val token = auth.getAccessToken(includeDriveFileScope = true).getOrElse {
            return if (runAttemptCount < 3) Result.retry() else Result.failure()
        }

        val rawState = storage.exportStateJson()
        val engine = DriveBackupEngine()
        val backupRes = engine.backupToDrive(
            accessToken = token,
            filesDir = storage.filesDir,
            rawStateJson = rawState,
            includeApiKeys = settings.includeApiKeysInBackup
        )

        return if (backupRes.isSuccess) {
            storage.repository.settings.updateSettings(
                settings.copy(
                    hasPendingCloudSync = false,
                    lastDriveSyncAtMs = System.currentTimeMillis()
                )
            )
            Result.success()
        } else {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val UNIQUE_WORK_NAME = "somnia_drive_auto_backup"
    }
}
