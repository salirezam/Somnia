package com.salirezam.somnia.model

import java.io.File

data class GoogleAccountInfo(
    val email: String,
    val displayName: String,
    val photoUrl: String? = null
)

enum class DriveSyncState {
    IDLE,
    CHECKING,
    SYNCING,
    RESTORING,
    PENDING_OFFLINE,
    ERROR
}

enum class DriveRestoreMode {
    MERGE,
    REPLACE_LOCAL
}

data class DriveSyncProgress(
    val completed: Int = 0,
    val total: Int = 0,
    val label: String = ""
)

data class DriveConflictPrompt(
    val remoteStoryCount: Int,
    val remoteVoiceCount: Int,
    val remotePlaylistCount: Int,
    val remoteUpdatedAtMs: Long,
    val remoteDigest: String
)

enum class ShareBundleType(val extension: String, val mimeType: String) {
    VOICE("somniavoice", "application/octet-stream"),
    STORY("somniastory", "application/octet-stream")
}

data class ShareBundleResult(
    val file: File,
    val type: ShareBundleType,
    val displayName: String,
    val includedVoicesCount: Int,
    val includedCoversCount: Int,
    val includedAudioCount: Int
)

data class ImportBundleResult(
    val type: ShareBundleType,
    val importedStory: Story? = null,
    val importedVoices: List<VoiceProfile> = emptyList(),
    val summaryEn: String,
    val summaryFa: String
)
