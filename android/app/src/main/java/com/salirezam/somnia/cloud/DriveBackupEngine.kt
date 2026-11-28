package com.salirezam.somnia.cloud

import com.salirezam.somnia.model.DriveConflictPrompt
import com.salirezam.somnia.model.DriveRestoreMode
import com.salirezam.somnia.model.DriveSyncProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.UUID

data class LocalFileEntry(
    val relativePath: String,
    val file: File,
    val sha256: String,
    val size: Long
)

data class LocalBackupSnapshot(
    val formatVersion: Int = DriveBackupEngine.FORMAT_VERSION,
    val updatedAtMs: Long,
    val manifestDigest: String,
    val normalizedStateJson: JSONObject,
    val files: Map<String, LocalFileEntry>
)

data class RemoteFileEntry(
    val relativePath: String,
    val sha256: String,
    val size: Long,
    val driveFileId: String
)

data class RemoteBackupManifest(
    val driveManifestFileId: String,
    val formatVersion: Int,
    val updatedAtMs: Long,
    val manifestDigest: String,
    val stateJson: JSONObject,
    val files: Map<String, RemoteFileEntry>
)

data class BackupDiff(
    val isAlreadyInSync: Boolean,
    val filesToUpload: List<String>,
    val filesToDelete: List<String>,
    val reusedDriveFileIds: Map<String, String> = emptyMap()
)

enum class RemoteCheckResult {
    NO_REMOTE_BACKUP,
    IN_SYNC,
    DIFFERS
}

data class RemoteSyncCheck(
    val status: RemoteCheckResult,
    val conflictPrompt: DriveConflictPrompt? = null,
    val remoteManifest: RemoteBackupManifest? = null
)

data class RestoredStateResult(
    val mergedStateJson: String,
    val manifestDigest: String,
    val downloadedFilesCount: Int,
    val skippedFilesCount: Int,
    val remoteUpdatedAtMs: Long
)

class DriveBackupEngine {

    fun buildLocalSnapshot(
        filesDir: File,
        rawStateJson: String,
        includeApiKeys: Boolean
    ): LocalBackupSnapshot = Companion.buildLocalSnapshot(filesDir, rawStateJson, includeApiKeys)

    fun computeIncrementalDiff(
        local: LocalBackupSnapshot,
        remoteManifest: RemoteBackupManifest?
    ): BackupDiff = Companion.computeIncrementalDiff(local, remoteManifest)

    suspend fun checkRemoteStatus(
        accessToken: String,
        filesDir: File,
        rawStateJson: String,
        includeApiKeys: Boolean
    ): Result<RemoteSyncCheck> = withContext(Dispatchers.IO) {
        runCatching {
            val local = Companion.buildLocalSnapshot(filesDir, rawStateJson, includeApiKeys)
            val remote = fetchRemoteManifest(accessToken)
                ?: return@runCatching RemoteSyncCheck(
                    status = RemoteCheckResult.NO_REMOTE_BACKUP,
                    conflictPrompt = null,
                    remoteManifest = null
                )

            if (remote.manifestDigest == local.manifestDigest) {
                RemoteSyncCheck(
                    status = RemoteCheckResult.IN_SYNC,
                    conflictPrompt = null,
                    remoteManifest = remote
                )
            } else {
                val prompt = DriveConflictPrompt(
                    remoteStoryCount = remote.stateJson.optJSONArray("stories")?.length() ?: 0,
                    remoteVoiceCount = remote.stateJson.optJSONArray("voices")?.length() ?: 0,
                    remotePlaylistCount = remote.stateJson.optJSONArray("playlists")?.length() ?: 0,
                    remoteUpdatedAtMs = remote.updatedAtMs,
                    remoteDigest = remote.manifestDigest
                )
                RemoteSyncCheck(
                    status = RemoteCheckResult.DIFFERS,
                    conflictPrompt = prompt,
                    remoteManifest = remote
                )
            }
        }
    }

    suspend fun backupToDrive(
        accessToken: String,
        filesDir: File,
        rawStateJson: String,
        includeApiKeys: Boolean,
        onProgress: ((DriveSyncProgress) -> Unit)? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            onProgress?.invoke(DriveSyncProgress(0, 1, "Preparing local backup snapshot"))
            val local = Companion.buildLocalSnapshot(filesDir, rawStateJson, includeApiKeys)
            val remote = fetchRemoteManifest(accessToken)
            val diff = Companion.computeIncrementalDiff(local, remote)

            if (diff.isAlreadyInSync) {
                onProgress?.invoke(DriveSyncProgress(1, 1, "Already in sync"))
                return@runCatching local.manifestDigest
            }

            // Total steps: uploads + manifest update + orphan deletions
            val totalSteps = (diff.filesToUpload.size + 1 + diff.filesToDelete.size).coerceAtLeast(1)
            var completedSteps = 0

            val finalDriveIds = LinkedHashMap<String, String>(diff.reusedDriveFileIds)

            for (relPath in diff.filesToUpload) {
                val localEntry = local.files[relPath] ?: continue
                onProgress?.invoke(
                    DriveSyncProgress(
                        completed = completedSteps,
                        total = totalSteps,
                        label = "Uploading $relPath"
                    )
                )
                val existingRemoteId = remote?.files?.get(relPath)?.driveFileId?.takeIf { it.isNotBlank() }
                val mimeType = guessMimeType(relPath)
                val uploadedId = if (existingRemoteId != null) {
                    updateAppDataFile(
                        accessToken = accessToken,
                        driveFileId = existingRemoteId,
                        name = relPath,
                        mimeType = mimeType,
                        file = localEntry.file
                    )
                } else {
                    uploadFileMultipart(
                        accessToken = accessToken,
                        name = relPath,
                        mimeType = mimeType,
                        parentFolder = APP_DATA_FOLDER,
                        file = localEntry.file
                    )
                }
                finalDriveIds[relPath] = uploadedId
                completedSteps++
            }

            // Upload or update somnia_backup_manifest.json
            onProgress?.invoke(
                DriveSyncProgress(
                    completed = completedSteps,
                    total = totalSteps,
                    label = "Updating backup manifest"
                )
            )
            val manifestBytes = buildManifestJson(local, finalDriveIds).toString().toByteArray(Charsets.UTF_8)
            val existingManifestId = remote?.driveManifestFileId?.takeIf { it.isNotBlank() }
            if (existingManifestId != null) {
                updateAppDataBytes(
                    accessToken = accessToken,
                    driveFileId = existingManifestId,
                    name = MANIFEST_FILE_NAME,
                    mimeType = MIME_JSON,
                    bytes = manifestBytes
                )
            } else {
                uploadBytesMultipart(
                    accessToken = accessToken,
                    name = MANIFEST_FILE_NAME,
                    mimeType = MIME_JSON,
                    parentFolder = APP_DATA_FOLDER,
                    bytes = manifestBytes
                )
            }
            completedSteps++

            // Clean up orphaned Drive files after manifest is safely updated
            for (staleId in diff.filesToDelete) {
                onProgress?.invoke(
                    DriveSyncProgress(
                        completed = completedSteps,
                        total = totalSteps,
                        label = "Cleaning up removed files"
                    )
                )
                runCatching { deleteDriveFile(accessToken, staleId) }
                completedSteps++
            }

            onProgress?.invoke(DriveSyncProgress(totalSteps, totalSteps, "Backup complete"))
            local.manifestDigest
        }
    }

    suspend fun restoreFromDrive(
        accessToken: String,
        filesDir: File,
        localStateJson: String?,
        mode: DriveRestoreMode,
        onProgress: ((DriveSyncProgress) -> Unit)? = null
    ): Result<RestoredStateResult> = withContext(Dispatchers.IO) {
        runCatching {
            onProgress?.invoke(DriveSyncProgress(0, 1, "Fetching backup manifest"))
            val remote = fetchRemoteManifest(accessToken)
                ?: throw IOException("No Somnia backup found in Google Drive")

            val fileEntries = remote.files.values.toList()
            val totalSteps = (fileEntries.size + 1).coerceAtLeast(1)
            var completedSteps = 0
            var downloadedCount = 0
            var skippedCount = 0

            val baseCanonical = runCatching { filesDir.canonicalFile }.getOrElse { filesDir.absoluteFile }

            for (entry in fileEntries) {
                onProgress?.invoke(
                    DriveSyncProgress(
                        completed = completedSteps,
                        total = totalSteps,
                        label = "Restoring ${entry.relativePath}"
                    )
                )
                val destFile = safeResolveUnder(baseCanonical, entry.relativePath)
                if (destFile == null) {
                    skippedCount++
                    completedSteps++
                    continue
                }

                val alreadyMatches = destFile.exists() &&
                    destFile.isFile &&
                    (entry.size <= 0L || destFile.length() == entry.size) &&
                    entry.sha256.isNotBlank() &&
                    sha256File(destFile) == entry.sha256

                if (alreadyMatches) {
                    skippedCount++
                } else {
                    if (entry.driveFileId.isBlank()) {
                        throw IOException("Missing Drive file ID for ${entry.relativePath}")
                    }
                    downloadFileTo(accessToken, entry.driveFileId, destFile)
                    downloadedCount++
                }
                completedSteps++
            }

            onProgress?.invoke(
                DriveSyncProgress(
                    completed = completedSteps,
                    total = totalSteps,
                    label = "Applying restored library state"
                )
            )
            val resultStateJson = when (mode) {
                DriveRestoreMode.REPLACE_LOCAL ->
                    resolveStatePaths(remote.stateJson, filesDir).toString()
                DriveRestoreMode.MERGE ->
                    mergeStateJson(localStateJson, remote.stateJson, filesDir)
            }

            onProgress?.invoke(DriveSyncProgress(totalSteps, totalSteps, "Restore complete"))
            RestoredStateResult(
                mergedStateJson = resultStateJson,
                manifestDigest = remote.manifestDigest,
                downloadedFilesCount = downloadedCount,
                skippedFilesCount = skippedCount,
                remoteUpdatedAtMs = remote.updatedAtMs
            )
        }
    }

    suspend fun uploadShareableBundle(
        accessToken: String,
        bundleFile: File
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!bundleFile.exists() || !bundleFile.isFile) {
                throw IOException("Bundle file does not exist: ${bundleFile.absolutePath}")
            }
            val fileId = uploadFileMultipart(
                accessToken = accessToken,
                name = bundleFile.name,
                mimeType = MIME_OCTET_STREAM,
                parentFolder = null,
                file = bundleFile
            )
            setAnyoneReaderPermission(accessToken, fileId)
            "https://drive.google.com/file/d/$fileId/view?usp=sharing"
        }
    }

    private fun fetchRemoteManifest(accessToken: String): RemoteBackupManifest? {
        val query = "name='$MANIFEST_FILE_NAME' and trashed=false"
        val encodedQuery = URLEncoder.encode(query, "UTF-8")
        val encodedFields = URLEncoder.encode("files(id,name,modifiedTime,size)", "UTF-8")
        val encodedOrder = URLEncoder.encode("modifiedTime desc", "UTF-8")
        val url = "$DRIVE_API_BASE/files?spaces=$APP_DATA_FOLDER" +
            "&q=$encodedQuery&fields=$encodedFields&orderBy=$encodedOrder&pageSize=1"

        val listJson = JSONObject(executeGetString(accessToken, url))
        val filesArr = listJson.optJSONArray("files") ?: return null
        if (filesArr.length() == 0) return null

        val manifestMeta = filesArr.optJSONObject(0) ?: return null
        val manifestFileId = manifestMeta.optString("id", "")
        if (manifestFileId.isBlank()) return null

        val contentUrl = "$DRIVE_API_BASE/files/$manifestFileId?alt=media"
        val rawManifest = executeGetString(accessToken, contentUrl)
        return parseRemoteManifest(manifestFileId, rawManifest)
    }

    private fun executeGetString(accessToken: String, urlStr: String): String {
        val conn = openConnection(urlStr, "GET", accessToken, READ_TIMEOUT_MS)
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw buildHttpException("GET", urlStr, code, conn)
            }
            conn.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
        } finally {
            conn.disconnect()
        }
    }

    private fun downloadFileTo(accessToken: String, driveFileId: String, destFile: File) {
        val urlStr = "$DRIVE_API_BASE/files/$driveFileId?alt=media"
        val conn = openConnection(urlStr, "GET", accessToken, TRANSFER_TIMEOUT_MS)
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw buildHttpException("GET", urlStr, code, conn)
            }
            destFile.parentFile?.mkdirs()
            val tmpFile = File(destFile.parentFile, "${destFile.name}.download.tmp")
            conn.inputStream.use { input ->
                FileOutputStream(tmpFile).use { out ->
                    val buf = ByteArray(IO_BUFFER_SIZE)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                    }
                    out.flush()
                }
            }
            if (destFile.exists()) {
                destFile.delete()
            }
            if (!tmpFile.renameTo(destFile)) {
                tmpFile.copyTo(destFile, overwrite = true)
                tmpFile.delete()
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun uploadFileMultipart(
        accessToken: String,
        name: String,
        mimeType: String,
        parentFolder: String?,
        file: File
    ): String {
        val urlStr = "$DRIVE_UPLOAD_BASE/files?uploadType=multipart&fields=id,name,size"
        val metadata = JSONObject().apply {
            put("name", name)
            put("mimeType", mimeType)
            if (parentFolder != null) {
                put("parents", JSONArray().put(parentFolder))
            }
        }
        return sendMultipartRequest(
            accessToken = accessToken,
            urlStr = urlStr,
            isPatch = false,
            metadata = metadata,
            mimeType = mimeType
        ) { out ->
            BufferedInputStream(FileInputStream(file), IO_BUFFER_SIZE).use { input ->
                val buf = ByteArray(IO_BUFFER_SIZE)
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    out.write(buf, 0, n)
                }
            }
        }
    }

    private fun updateAppDataFile(
        accessToken: String,
        driveFileId: String,
        name: String,
        mimeType: String,
        file: File
    ): String {
        val urlStr = "$DRIVE_UPLOAD_BASE/files/$driveFileId?uploadType=multipart&fields=id,name,size"
        val metadata = JSONObject().apply {
            put("name", name)
            put("mimeType", mimeType)
        }
        return sendMultipartRequest(
            accessToken = accessToken,
            urlStr = urlStr,
            isPatch = true,
            metadata = metadata,
            mimeType = mimeType
        ) { out ->
            BufferedInputStream(FileInputStream(file), IO_BUFFER_SIZE).use { input ->
                val buf = ByteArray(IO_BUFFER_SIZE)
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    out.write(buf, 0, n)
                }
            }
        }
    }

    private fun uploadBytesMultipart(
        accessToken: String,
        name: String,
        mimeType: String,
        parentFolder: String?,
        bytes: ByteArray
    ): String {
        val urlStr = "$DRIVE_UPLOAD_BASE/files?uploadType=multipart&fields=id,name,size"
        val metadata = JSONObject().apply {
            put("name", name)
            put("mimeType", mimeType)
            if (parentFolder != null) {
                put("parents", JSONArray().put(parentFolder))
            }
        }
        return sendMultipartRequest(
            accessToken = accessToken,
            urlStr = urlStr,
            isPatch = false,
            metadata = metadata,
            mimeType = mimeType
        ) { out ->
            out.write(bytes)
        }
    }

    private fun updateAppDataBytes(
        accessToken: String,
        driveFileId: String,
        name: String,
        mimeType: String,
        bytes: ByteArray
    ): String {
        val urlStr = "$DRIVE_UPLOAD_BASE/files/$driveFileId?uploadType=multipart&fields=id,name,size"
        val metadata = JSONObject().apply {
            put("name", name)
            put("mimeType", mimeType)
        }
        return sendMultipartRequest(
            accessToken = accessToken,
            urlStr = urlStr,
            isPatch = true,
            metadata = metadata,
            mimeType = mimeType
        ) { out ->
            out.write(bytes)
        }
    }

    private fun sendMultipartRequest(
        accessToken: String,
        urlStr: String,
        isPatch: Boolean,
        metadata: JSONObject,
        mimeType: String,
        writePayload: (OutputStream) -> Unit
    ): String {
        val boundary = "somnia_boundary_${UUID.randomUUID().toString().replace("-", "")}"
        val conn = openConnection(urlStr, "POST", accessToken, TRANSFER_TIMEOUT_MS)
        if (isPatch) {
            // HttpURLConnection rejects PATCH on standard JDK/older Android; Google APIs support method override.
            conn.setRequestProperty("X-HTTP-Method-Override", "PATCH")
        }
        conn.doOutput = true
        conn.setChunkedStreamingMode(IO_BUFFER_SIZE)
        conn.setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")

        return try {
            conn.outputStream.use { out ->
                val metaPart = buildString {
                    append("--").append(boundary).append("\r\n")
                    append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                    append(metadata.toString()).append("\r\n")
                    append("--").append(boundary).append("\r\n")
                    append("Content-Type: ").append(mimeType).append("\r\n\r\n")
                }
                out.write(metaPart.toByteArray(Charsets.UTF_8))
                writePayload(out)
                val closing = "\r\n--$boundary--\r\n"
                out.write(closing.toByteArray(Charsets.UTF_8))
                out.flush()
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                throw buildHttpException(if (isPatch) "PATCH" else "POST", urlStr, code, conn)
            }
            val respBody = conn.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
            val respJson = JSONObject(respBody)
            val id = respJson.optString("id", "")
            if (id.isBlank()) {
                throw IOException("Google Drive upload succeeded without returning file id")
            }
            id
        } finally {
            conn.disconnect()
        }
    }

    private fun deleteDriveFile(accessToken: String, driveFileId: String) {
        val urlStr = "$DRIVE_API_BASE/files/$driveFileId"
        val conn = openConnection(urlStr, "DELETE", accessToken, READ_TIMEOUT_MS)
        try {
            val code = conn.responseCode
            if (code !in 200..299 && code != 404) {
                throw buildHttpException("DELETE", urlStr, code, conn)
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun setAnyoneReaderPermission(accessToken: String, driveFileId: String) {
        val urlStr = "$DRIVE_API_BASE/files/$driveFileId/permissions"
        val conn = openConnection(urlStr, "POST", accessToken, READ_TIMEOUT_MS)
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        try {
            val body = JSONObject().apply {
                put("role", "reader")
                put("type", "anyone")
            }.toString().toByteArray(Charsets.UTF_8)
            conn.outputStream.use { it.write(body) }
            val code = conn.responseCode
            if (code !in 200..299) {
                throw buildHttpException("POST", urlStr, code, conn)
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun openConnection(
        urlStr: String,
        method: String,
        accessToken: String,
        readTimeoutMs: Int
    ): HttpURLConnection {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection)
        conn.requestMethod = method
        conn.connectTimeout = CONNECT_TIMEOUT_MS
        conn.readTimeout = readTimeoutMs
        conn.setRequestProperty("Authorization", "Bearer $accessToken")
        conn.setRequestProperty("Accept", "application/json")
        return conn
    }

    private fun buildHttpException(
        method: String,
        urlStr: String,
        code: Int,
        conn: HttpURLConnection
    ): IOException {
        val errText = runCatching {
            conn.errorStream?.use { it.readBytes().toString(Charsets.UTF_8) }
        }.getOrNull().orEmpty().take(500)
        return IOException("Google Drive API $method failed (HTTP $code) for $urlStr: $errText")
    }

    companion object {
        const val FORMAT_VERSION = 1
        const val MANIFEST_FILE_NAME = "somnia_backup_manifest.json"
        private const val APP_DATA_FOLDER = "appDataFolder"
        private const val DRIVE_API_BASE = "https://www.googleapis.com/drive/v3"
        private const val DRIVE_UPLOAD_BASE = "https://www.googleapis.com/upload/drive/v3"
        private const val MIME_JSON = "application/json"
        private const val MIME_OCTET_STREAM = "application/octet-stream"
        private const val CONNECT_TIMEOUT_MS = 20_000
        private const val READ_TIMEOUT_MS = 60_000
        private const val TRANSFER_TIMEOUT_MS = 120_000
        private const val IO_BUFFER_SIZE = 16 * 1024

        private val API_KEY_FIELDS = listOf(
            "geminiApiKey",
            "cloudflareAccountId",
            "cloudflareApiToken"
        )

        /**
         * Pure function: normalizes absolute [filesDir] paths inside [rawStateJson] to relative paths,
         * discovers all referenced media files (including `.sync.json` sidecars for audio files),
         * computes SHA-256 of each file, strips API keys if [includeApiKeys] is false, and computes
         * a deterministic [LocalBackupSnapshot.manifestDigest].
         */
        fun buildLocalSnapshot(
            filesDir: File,
            rawStateJson: String,
            includeApiKeys: Boolean
        ): LocalBackupSnapshot {
            val normalizedState = JSONObject(rawStateJson)
            if (!includeApiKeys) {
                for (field in API_KEY_FIELDS) {
                    normalizedState.remove(field)
                }
            }

            val referencedRelPaths = LinkedHashSet<String>()

            // 1. Voices: sampleFilePath + moodSamples
            val voicesArr = normalizedState.optJSONArray("voices")
            if (voicesArr != null) {
                for (i in 0 until voicesArr.length()) {
                    val vObj = voicesArr.optJSONObject(i) ?: continue
                    val samplePath = vObj.optString("sampleFilePath", "")
                    if (samplePath.isNotBlank()) {
                        val rel = toRelativePath(filesDir, samplePath)
                        if (rel != null) {
                            vObj.put("sampleFilePath", rel)
                            referencedRelPaths.add(rel)
                        }
                    }
                    val moodObj = vObj.optJSONObject("moodSamples")
                    if (moodObj != null) {
                        val moodKeys = moodObj.keys().asSequence().toList()
                        for (k in moodKeys) {
                            val mPath = moodObj.optString(k, "")
                            if (mPath.isNotBlank()) {
                                val rel = toRelativePath(filesDir, mPath)
                                if (rel != null) {
                                    moodObj.put(k, rel)
                                    referencedRelPaths.add(rel)
                                }
                            }
                        }
                    }
                }
            }

            // 2. Stories: localImagePath, scenes[].localImagePath, audioPathsByVoice (+ .sync.json sidecars)
            val storiesArr = normalizedState.optJSONArray("stories")
            if (storiesArr != null) {
                for (i in 0 until storiesArr.length()) {
                    val sObj = storiesArr.optJSONObject(i) ?: continue
                    val coverPath = sObj.optString("localImagePath", "")
                    if (coverPath.isNotBlank()) {
                        val rel = toRelativePath(filesDir, coverPath)
                        if (rel != null) {
                            sObj.put("localImagePath", rel)
                            referencedRelPaths.add(rel)
                        }
                    }
                    val scenesArr = sObj.optJSONArray("scenes")
                    if (scenesArr != null) {
                        for (sIdx in 0 until scenesArr.length()) {
                            val scObj = scenesArr.optJSONObject(sIdx) ?: continue
                            val scImg = scObj.optString("localImagePath", "")
                            if (scImg.isNotBlank()) {
                                val rel = toRelativePath(filesDir, scImg)
                                if (rel != null) {
                                    scObj.put("localImagePath", rel)
                                    referencedRelPaths.add(rel)
                                }
                            }
                        }
                    }
                    val audioObj = sObj.optJSONObject("audioPathsByVoice")
                    if (audioObj != null) {
                        val voiceKeys = audioObj.keys().asSequence().toList()
                        for (vk in voiceKeys) {
                            val aPath = audioObj.optString(vk, "")
                            if (aPath.isNotBlank()) {
                                val rel = toRelativePath(filesDir, aPath)
                                if (rel != null) {
                                    audioObj.put(vk, rel)
                                    referencedRelPaths.add(rel)
                                    val sidecarRel = "$rel.sync.json"
                                    val sidecarFile = File(filesDir, sidecarRel)
                                    if (sidecarFile.exists() && sidecarFile.isFile) {
                                        referencedRelPaths.add(sidecarRel)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val filesMap = LinkedHashMap<String, LocalFileEntry>()
            for (rel in referencedRelPaths.sorted()) {
                val diskFile = File(filesDir, rel)
                if (diskFile.exists() && diskFile.isFile) {
                    filesMap[rel] = LocalFileEntry(
                        relativePath = rel,
                        file = diskFile,
                        sha256 = sha256File(diskFile),
                        size = diskFile.length()
                    )
                }
            }

            val digest = computeManifestDigest(normalizedState, filesMap)
            return LocalBackupSnapshot(
                formatVersion = FORMAT_VERSION,
                updatedAtMs = System.currentTimeMillis(),
                manifestDigest = digest,
                normalizedStateJson = normalizedState,
                files = filesMap
            )
        }

        /**
         * Pure function: compares [local] snapshot with [remoteManifest] to determine whether they are
         * already in sync, which relative paths need uploading, and which stale Drive file IDs can be deleted.
         */
        fun computeIncrementalDiff(
            local: LocalBackupSnapshot,
            remoteManifest: RemoteBackupManifest?
        ): BackupDiff {
            val isAlreadyInSync = remoteManifest != null &&
                remoteManifest.manifestDigest.isNotBlank() &&
                remoteManifest.manifestDigest == local.manifestDigest

            val filesToUpload = mutableListOf<String>()
            val reusedIds = LinkedHashMap<String, String>()
            val remoteFiles = remoteManifest?.files.orEmpty()

            for ((relPath, localEntry) in local.files) {
                val remoteEntry = remoteFiles[relPath]
                if (remoteEntry != null &&
                    remoteEntry.sha256 == localEntry.sha256 &&
                    remoteEntry.driveFileId.isNotBlank()
                ) {
                    reusedIds[relPath] = remoteEntry.driveFileId
                } else {
                    filesToUpload.add(relPath)
                }
            }

            val filesToDelete = mutableListOf<String>()
            for ((relPath, remoteEntry) in remoteFiles) {
                if (relPath !in local.files && remoteEntry.driveFileId.isNotBlank()) {
                    filesToDelete.add(remoteEntry.driveFileId)
                }
            }

            return BackupDiff(
                isAlreadyInSync = isAlreadyInSync,
                filesToUpload = filesToUpload,
                filesToDelete = filesToDelete,
                reusedDriveFileIds = reusedIds
            )
        }

        /**
         * Pure function: merges [remoteStateObj] (with relative paths resolved against [filesDir])
         * into [localJson] by ID for `voices`, `stories`, and `playlists`, preserving local-only items
         * and merging `audioPathsByVoice` maps on shared story IDs.
         */
        fun mergeStateJson(
            localJson: String?,
            remoteStateObj: JSONObject,
            filesDir: File
        ): String {
            val resolvedRemote = resolveStatePaths(remoteStateObj, filesDir)
            if (localJson.isNullOrBlank()) {
                return resolvedRemote.toString()
            }
            val localObj = runCatching { JSONObject(localJson) }.getOrNull()
                ?: return resolvedRemote.toString()

            val merged = JSONObject(localObj.toString())

            // Fill in missing or blank top-level scalar settings from an explicit non-sensitive allow-list only
            val mergeableSettingsAllowList = setOf(
                "uiLanguage",
                "themeMode",
                "selectedVoiceEngine",
                "selectedCoverEngine",
                "raaviTimeoutSeconds"
            )
            for (key in mergeableSettingsAllowList) {
                val remoteVal = resolvedRemote.opt(key) ?: continue
                val localVal = merged.opt(key)
                if (localVal == null || localVal == JSONObject.NULL) {
                    merged.put(key, remoteVal)
                } else if (localVal is String && localVal.isBlank() && remoteVal is String && remoteVal.isNotBlank()) {
                    merged.put(key, remoteVal)
                }
            }

            merged.put("voices", mergeVoicesArray(localObj.optJSONArray("voices"), resolvedRemote.optJSONArray("voices")))
            merged.put("stories", mergeStoriesArray(localObj.optJSONArray("stories"), resolvedRemote.optJSONArray("stories")))
            merged.put("playlists", mergePlaylistsArray(localObj.optJSONArray("playlists"), resolvedRemote.optJSONArray("playlists")))

            return merged.toString()
        }

        fun resolveStatePaths(stateObj: JSONObject, filesDir: File): JSONObject {
            val copy = JSONObject(stateObj.toString())

            val voicesArr = copy.optJSONArray("voices")
            if (voicesArr != null) {
                for (i in 0 until voicesArr.length()) {
                    val vObj = voicesArr.optJSONObject(i) ?: continue
                    val samplePath = vObj.optString("sampleFilePath", "")
                    if (samplePath.isNotBlank()) {
                        vObj.put("sampleFilePath", toAbsolutePath(filesDir, samplePath))
                    }
                    val moodObj = vObj.optJSONObject("moodSamples")
                    if (moodObj != null) {
                        val keys = moodObj.keys().asSequence().toList()
                        for (k in keys) {
                            val mPath = moodObj.optString(k, "")
                            if (mPath.isNotBlank()) {
                                moodObj.put(k, toAbsolutePath(filesDir, mPath))
                            }
                        }
                    }
                }
            }

            val storiesArr = copy.optJSONArray("stories")
            if (storiesArr != null) {
                for (i in 0 until storiesArr.length()) {
                    val sObj = storiesArr.optJSONObject(i) ?: continue
                    val coverPath = sObj.optString("localImagePath", "")
                    if (coverPath.isNotBlank()) {
                        sObj.put("localImagePath", toAbsolutePath(filesDir, coverPath))
                    }
                    val scenesArr = sObj.optJSONArray("scenes")
                    if (scenesArr != null) {
                        for (sIdx in 0 until scenesArr.length()) {
                            val scObj = scenesArr.optJSONObject(sIdx) ?: continue
                            val scImg = scObj.optString("localImagePath", "")
                            if (scImg.isNotBlank()) {
                                scObj.put("localImagePath", toAbsolutePath(filesDir, scImg))
                            }
                        }
                    }
                    val audioObj = sObj.optJSONObject("audioPathsByVoice")
                    if (audioObj != null) {
                        val keys = audioObj.keys().asSequence().toList()
                        for (vk in keys) {
                            val aPath = audioObj.optString(vk, "")
                            if (aPath.isNotBlank()) {
                                audioObj.put(vk, toAbsolutePath(filesDir, aPath))
                            }
                        }
                    }
                }
            }

            return copy
        }

        internal fun buildManifestJson(
            local: LocalBackupSnapshot,
            driveFileIds: Map<String, String>
        ): JSONObject {
            val filesObj = JSONObject()
            for ((relPath, entry) in local.files) {
                filesObj.put(relPath, JSONObject().apply {
                    put("sha256", entry.sha256)
                    put("size", entry.size)
                    put("driveFileId", driveFileIds[relPath].orEmpty())
                })
            }
            return JSONObject().apply {
                put("formatVersion", local.formatVersion)
                put("updatedAtMs", local.updatedAtMs)
                put("manifestDigest", local.manifestDigest)
                put("stateJson", local.normalizedStateJson)
                put("files", filesObj)
            }
        }

        internal fun parseRemoteManifest(
            driveManifestFileId: String,
            rawManifestJson: String
        ): RemoteBackupManifest {
            val root = JSONObject(rawManifestJson)
            val formatVersion = root.optInt("formatVersion", FORMAT_VERSION)
            val updatedAtMs = root.optLong("updatedAtMs", 0L)
            val manifestDigest = root.optString("manifestDigest", "")
            val stateJson = root.optJSONObject("stateJson") ?: JSONObject()
            val filesObj = root.optJSONObject("files")
            val filesMap = LinkedHashMap<String, RemoteFileEntry>()
            if (filesObj != null) {
                val keys = filesObj.keys()
                while (keys.hasNext()) {
                    val relPath = keys.next()
                    val fObj = filesObj.optJSONObject(relPath) ?: continue
                    filesMap[relPath] = RemoteFileEntry(
                        relativePath = relPath,
                        sha256 = fObj.optString("sha256", ""),
                        size = fObj.optLong("size", 0L),
                        driveFileId = fObj.optString("driveFileId", "")
                    )
                }
            }
            return RemoteBackupManifest(
                driveManifestFileId = driveManifestFileId,
                formatVersion = formatVersion,
                updatedAtMs = updatedAtMs,
                manifestDigest = manifestDigest,
                stateJson = stateJson,
                files = filesMap
            )
        }

        private fun mergeVoicesArray(localArr: JSONArray?, remoteArr: JSONArray?): JSONArray {
            val byId = LinkedHashMap<String, JSONObject>()
            if (localArr != null) {
                for (i in 0 until localArr.length()) {
                    val obj = localArr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "")
                    if (id.isNotBlank()) byId[id] = JSONObject(obj.toString())
                }
            }
            if (remoteArr != null) {
                for (i in 0 until remoteArr.length()) {
                    val rObj = remoteArr.optJSONObject(i) ?: continue
                    val id = rObj.optString("id", "")
                    if (id.isBlank()) continue
                    val lObj = byId[id]
                    if (lObj == null) {
                        byId[id] = JSONObject(rObj.toString())
                    } else {
                        val merged = JSONObject(rObj.toString())
                        // Preserve local sampleFilePath if remote doesn't provide one
                        if (merged.optString("sampleFilePath", "").isBlank()) {
                            val localSample = lObj.optString("sampleFilePath", "")
                            if (localSample.isNotBlank()) merged.put("sampleFilePath", localSample)
                        }
                        if (merged.optString("geminiVoiceId", "").isBlank()) {
                            val localGemini = lObj.optString("geminiVoiceId", "")
                            if (localGemini.isNotBlank()) merged.put("geminiVoiceId", localGemini)
                        }
                        merged.put("isReady", lObj.optBoolean("isReady", false) || rObj.optBoolean("isReady", false))

                        // Merge moodSamples map
                        val mergedMoods = mergeStringMaps(
                            lObj.optJSONObject("moodSamples"),
                            rObj.optJSONObject("moodSamples")
                        )
                        if (mergedMoods.length() > 0) merged.put("moodSamples", mergedMoods)

                        // Merge moodScripts map
                        val mergedScripts = mergeStringMaps(
                            lObj.optJSONObject("moodScripts"),
                            rObj.optJSONObject("moodScripts")
                        )
                        if (mergedScripts.length() > 0) merged.put("moodScripts", mergedScripts)

                        byId[id] = merged
                    }
                }
            }
            return JSONArray().apply { byId.values.forEach { put(it) } }
        }

        private fun mergeStoriesArray(localArr: JSONArray?, remoteArr: JSONArray?): JSONArray {
            val byId = LinkedHashMap<String, JSONObject>()
            if (localArr != null) {
                for (i in 0 until localArr.length()) {
                    val obj = localArr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "")
                    if (id.isNotBlank()) byId[id] = JSONObject(obj.toString())
                }
            }
            if (remoteArr != null) {
                for (i in 0 until remoteArr.length()) {
                    val rObj = remoteArr.optJSONObject(i) ?: continue
                    val id = rObj.optString("id", "")
                    if (id.isBlank()) continue
                    val lObj = byId[id]
                    if (lObj == null) {
                        byId[id] = JSONObject(rObj.toString())
                    } else {
                        val merged = JSONObject(rObj.toString())

                        // Merge audioPathsByVoice: keep local entries and add/update remote entries
                        val mergedAudio = mergeStringMaps(
                            lObj.optJSONObject("audioPathsByVoice"),
                            rObj.optJSONObject("audioPathsByVoice")
                        )
                        merged.put("audioPathsByVoice", mergedAudio)

                        // Merge enabledVoiceIds (union, order-preserving)
                        val voiceIdSet = LinkedHashSet<String>()
                        lObj.optJSONArray("enabledVoiceIds")?.let { arr ->
                            for (idx in 0 until arr.length()) {
                                arr.optString(idx, "").takeIf { it.isNotBlank() }?.let { voiceIdSet.add(it) }
                            }
                        }
                        rObj.optJSONArray("enabledVoiceIds")?.let { arr ->
                            for (idx in 0 until arr.length()) {
                                arr.optString(idx, "").takeIf { it.isNotBlank() }?.let { voiceIdSet.add(it) }
                            }
                        }
                        val audioKeys = mergedAudio.keys()
                        while (audioKeys.hasNext()) {
                            val vk = audioKeys.next()
                            if (vk.isNotBlank()) voiceIdSet.add(vk)
                        }
                        if (voiceIdSet.isNotEmpty()) {
                            merged.put("enabledVoiceIds", JSONArray(voiceIdSet.toList()))
                        }

                        merged.put(
                            "isAudioReady",
                            lObj.optBoolean("isAudioReady", false) ||
                                rObj.optBoolean("isAudioReady", false) ||
                                mergedAudio.length() > 0
                        )

                        // Preserve local cover image if remote has none
                        if (merged.optString("localImagePath", "").isBlank()) {
                            val localImg = lObj.optString("localImagePath", "")
                            if (localImg.isNotBlank()) merged.put("localImagePath", localImg)
                        }

                        // Preserve local scene images if remote scene lacks localImagePath
                        val localSceneImages = mutableMapOf<Int, String>()
                        lObj.optJSONArray("scenes")?.let { lScenes ->
                            for (sIdx in 0 until lScenes.length()) {
                                val sc = lScenes.optJSONObject(sIdx) ?: continue
                                val img = sc.optString("localImagePath", "")
                                if (img.isNotBlank()) {
                                    localSceneImages[sc.optInt("index", sIdx)] = img
                                }
                            }
                        }
                        merged.optJSONArray("scenes")?.let { mScenes ->
                            for (sIdx in 0 until mScenes.length()) {
                                val sc = mScenes.optJSONObject(sIdx) ?: continue
                                if (sc.optString("localImagePath", "").isBlank()) {
                                    val fallback = localSceneImages[sc.optInt("index", sIdx)]
                                    if (fallback != null) sc.put("localImagePath", fallback)
                                }
                            }
                        }

                        byId[id] = merged
                    }
                }
            }
            return JSONArray().apply { byId.values.forEach { put(it) } }
        }

        private fun mergePlaylistsArray(localArr: JSONArray?, remoteArr: JSONArray?): JSONArray {
            val byId = LinkedHashMap<String, JSONObject>()
            if (localArr != null) {
                for (i in 0 until localArr.length()) {
                    val obj = localArr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "")
                    if (id.isNotBlank()) byId[id] = JSONObject(obj.toString())
                }
            }
            if (remoteArr != null) {
                for (i in 0 until remoteArr.length()) {
                    val rObj = remoteArr.optJSONObject(i) ?: continue
                    val id = rObj.optString("id", "")
                    if (id.isBlank()) continue
                    val lObj = byId[id]
                    if (lObj == null) {
                        byId[id] = JSONObject(rObj.toString())
                    } else {
                        val merged = JSONObject(rObj.toString())
                        val seenEntries = LinkedHashSet<Pair<String, String>>()
                        val mergedEntries = JSONArray()
                        listOf(lObj.optJSONArray("entries"), rObj.optJSONArray("entries")).forEach { arr ->
                            if (arr != null) {
                                for (eIdx in 0 until arr.length()) {
                                    val eObj = arr.optJSONObject(eIdx) ?: continue
                                    val key = Pair(
                                        eObj.optString("storyId", ""),
                                        eObj.optString("voiceId", "")
                                    )
                                    if (key.first.isNotBlank() && seenEntries.add(key)) {
                                        mergedEntries.put(JSONObject(eObj.toString()))
                                    }
                                }
                            }
                        }
                        merged.put("entries", mergedEntries)
                        byId[id] = merged
                    }
                }
            }
            return JSONArray().apply { byId.values.forEach { put(it) } }
        }

        private fun mergeStringMaps(localMap: JSONObject?, remoteMap: JSONObject?): JSONObject {
            val result = JSONObject()
            if (localMap != null) {
                val keys = localMap.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = localMap.optString(k, "")
                    if (v.isNotBlank()) result.put(k, v)
                }
            }
            if (remoteMap != null) {
                val keys = remoteMap.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = remoteMap.optString(k, "")
                    if (v.isNotBlank()) result.put(k, v)
                }
            }
            return result
        }

        internal fun toRelativePath(filesDir: File, rawPath: String): String? {
            if (rawPath.isBlank()) return null
            val normalizedRaw = rawPath.replace('\\', '/')
            val isAbsolute = File(rawPath).isAbsolute ||
                normalizedRaw.startsWith("/") ||
                Regex("^[A-Za-z]:/").containsMatchIn(normalizedRaw)
            if (!isAbsolute) {
                val clean = normalizedRaw.trimStart('/').replace(Regex("/+"), "/")
                return if (clean.isEmpty() || clean.split('/').any { it == ".." }) null else clean
            }

            val baseCanonical = runCatching { filesDir.canonicalFile }.getOrElse { filesDir.absoluteFile }
            val targetCanonical = runCatching { File(rawPath).canonicalFile }.getOrElse { File(rawPath).absoluteFile }
            val baseCanonStr = baseCanonical.path.replace('\\', '/').trimEnd('/')
            val targetCanonStr = targetCanonical.path.replace('\\', '/')
            if (targetCanonStr.startsWith("$baseCanonStr/")) {
                return targetCanonStr.removePrefix("$baseCanonStr/")
            }

            val baseAbsStr = filesDir.absolutePath.replace('\\', '/').trimEnd('/')
            val targetAbsStr = File(rawPath).absolutePath.replace('\\', '/')
            if (targetAbsStr.startsWith("$baseAbsStr/")) {
                return targetAbsStr.removePrefix("$baseAbsStr/")
            }
            return null
        }

        internal fun toAbsolutePath(filesDir: File, rawOrRelPath: String): String {
            if (rawOrRelPath.isBlank()) return ""
            val normalized = rawOrRelPath.replace('\\', '/')
            // Reject absolute paths and path traversal; only accept relative paths under voices/, audio/, covers/
            val isAbsolute = File(rawOrRelPath).isAbsolute ||
                normalized.startsWith("/") ||
                Regex("^[A-Za-z]:/").containsMatchIn(normalized)
            if (isAbsolute) return ""
            val clean = normalized.trimStart('/')
            val allowedPrefix = clean.startsWith("voices/") ||
                clean.startsWith("audio/") ||
                clean.startsWith("covers/")
            if (!allowedPrefix) return ""
            val baseCanonical = runCatching { filesDir.canonicalFile }.getOrElse { filesDir.absoluteFile }
            return safeResolveUnder(baseCanonical, clean)?.absolutePath.orEmpty()
        }

        private fun safeResolveUnder(baseCanonical: File, relativePath: String): File? {
            val clean = relativePath.replace('\\', '/').trimStart('/')
            if (clean.isEmpty() || clean.split('/').any { it == ".." }) return null
            val candidate = File(baseCanonical, clean)
            val candidateCanonical = runCatching { candidate.canonicalFile }.getOrElse { candidate.absoluteFile }
            val baseStr = baseCanonical.path.replace('\\', '/').trimEnd('/')
            val candStr = candidateCanonical.path.replace('\\', '/')
            return if (candStr.startsWith("$baseStr/")) candidate else null
        }

        internal fun computeManifestDigest(
            normalizedStateJson: JSONObject,
            files: Map<String, LocalFileEntry>
        ): String {
            val sb = StringBuilder()
            sb.append("v").append(FORMAT_VERSION).append('\n')
            sb.append(canonicalJsonString(normalizedStateJson)).append('\n')
            for (rel in files.keys.sorted()) {
                val entry = files[rel] ?: continue
                sb.append(rel).append(':').append(entry.sha256).append(':').append(entry.size).append('\n')
            }
            return sha256Bytes(sb.toString().toByteArray(Charsets.UTF_8))
        }

        internal fun canonicalJsonString(value: Any?): String = when (value) {
            null, JSONObject.NULL -> "null"
            is JSONObject -> {
                val sortedKeys = value.keys().asSequence().toList().sorted()
                sortedKeys.joinToString(prefix = "{", postfix = "}", separator = ",") { key ->
                    "${JSONObject.quote(key)}:${canonicalJsonString(value.opt(key))}"
                }
            }
            is JSONArray -> {
                (0 until value.length()).joinToString(prefix = "[", postfix = "]", separator = ",") { idx ->
                    canonicalJsonString(value.opt(idx))
                }
            }
            is String -> JSONObject.quote(value)
            is Boolean, is Number -> value.toString()
            else -> JSONObject.quote(value.toString())
        }

        internal fun sha256File(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            BufferedInputStream(FileInputStream(file), IO_BUFFER_SIZE).use { input ->
                val buf = ByteArray(IO_BUFFER_SIZE)
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    digest.update(buf, 0, n)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }

        internal fun sha256Bytes(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256")
            return digest.digest(bytes).joinToString("") { "%02x".format(it) }
        }

        private fun guessMimeType(relativePath: String): String {
            val lower = relativePath.lowercase()
            return when {
                lower.endsWith(".json") -> MIME_JSON
                lower.endsWith(".wav") -> "audio/wav"
                lower.endsWith(".mp3") -> "audio/mpeg"
                lower.endsWith(".m4a") -> "audio/mp4"
                lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
                lower.endsWith(".png") -> "image/png"
                lower.endsWith(".webp") -> "image/webp"
                else -> MIME_OCTET_STREAM
            }
        }
    }
}
