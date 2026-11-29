package com.salirezam.somnia.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.salirezam.somnia.data.db.SomniaDatabase
import com.salirezam.somnia.data.preferences.DataStoreSettingsRepository
import com.salirezam.somnia.data.repository.RoomPlaylistRepository
import com.salirezam.somnia.data.repository.RoomStoryRepository
import com.salirezam.somnia.data.repository.RoomVoiceRepository
import com.salirezam.somnia.data.repository.SomniaDataRepository
import com.salirezam.somnia.data.repository.SomniaSnapshot
import com.salirezam.somnia.local.CillaModelStatus
import com.salirezam.somnia.local.LocalCillaMiniEngine
import com.salirezam.somnia.work.SomniaWorkScheduler
import org.json.JSONObject
import java.io.File

/**
 * Manages Somnia's local media directories, bundled ONNX assets, and Room + DataStore + Keystore
 * repositories. Has zero dependencies on the `ui` package.
 */
class SomniaStorage(private val context: Context) {
    val filesDir: File get() = context.filesDir
    val legacyStateFile = File(context.filesDir, "somnia_state.json")
    val secretStore = SecretStore(File(context.filesDir, "somnia_secrets.enc"))
    val voicesDir = File(context.filesDir, "voices").apply { mkdirs() }
    val audioDir = File(context.filesDir, "audio").apply { mkdirs() }
    val coversDir = File(context.filesDir, "covers").apply { mkdirs() }
    val sharedCacheDir = File(context.cacheDir, "shared").apply { mkdirs() }
    val cillaModelsDir = File(context.filesDir, "models/cilla_mini").apply { mkdirs() }
    val cillaVoiceCacheDir = File(cillaModelsDir, "voice_cache").apply { mkdirs() }

    private val database: SomniaDatabase by lazy { SomniaDatabase.getInstance(context) }

    val repository: SomniaDataRepository by lazy {
        SomniaDataRepository(
            stories = RoomStoryRepository(database.storyDao()),
            voices = RoomVoiceRepository(database.voiceDao()),
            playlists = RoomPlaylistRepository(database.playlistDao()),
            settings = DataStoreSettingsRepository(context.applicationContext, secretStore)
        )
    }

    val workScheduler: SomniaWorkScheduler by lazy {
        SomniaWorkScheduler(context.applicationContext)
    }

    suspend fun migrateAndLoadSnapshot(
        builtInStoryTextProvider: (String) -> String? = { null }
    ): SomniaSnapshot? {
        repository.migrateFromLegacyJsonIfNeeded(
            legacyStateFile = legacyStateFile,
            secretStore = secretStore,
            builtInStoryTextProvider = builtInStoryTextProvider
        )
        return repository.loadSnapshotOrNull()
    }

    suspend fun persistSnapshot(snapshot: SomniaSnapshot) {
        repository.persistSnapshot(snapshot)
    }

    suspend fun exportStateJson(): String = repository.exportStateJson()

    suspend fun importStateJson(
        rawJson: String,
        builtInStoryTextProvider: (String) -> String? = { null }
    ): SomniaSnapshot? = repository.importStateJson(
        rawJson = rawJson,
        secretStore = secretStore,
        builtInStoryTextProvider = builtInStoryTextProvider
    )

    /**
     * If the developer bundled exported Cilla-Mini ONNX files under assets/cilla_mini/,
     * unpack any missing files into cillaModelsDir automatically on startup.
     */
    fun copyCillaModelsFromAssetsIfPresent(): Boolean {
        return try {
            val assetFiles = context.assets.list("cilla_mini") ?: return false
            if (assetFiles.isEmpty()) return false
            val assetConfigVersion = runCatching {
                context.assets.open("cilla_mini/${LocalCillaMiniEngine.FILE_CONFIG}").use {
                    JSONObject(it.readBytes().toString(Charsets.UTF_8)).optInt("bundle_version", 1)
                }
            }.getOrDefault(1)
            val localConfigFile = File(cillaModelsDir, LocalCillaMiniEngine.FILE_CONFIG)
            val localConfigVersion = if (localConfigFile.exists()) {
                runCatching {
                    JSONObject(localConfigFile.readText(Charsets.UTF_8)).optInt("bundle_version", 1)
                }.getOrDefault(1)
            } else {
                0
            }
            val needsUpgrade = assetConfigVersion > localConfigVersion
            var copiedAny = false
            for (name in assetFiles) {
                if (name !in LocalCillaMiniEngine.ALLOWED_IMPORT_FILES) continue
                val dest = File(cillaModelsDir, name)
                if (needsUpgrade || !dest.exists() || dest.length() <= 16) {
                    context.assets.open("cilla_mini/$name").use { input ->
                        dest.outputStream().use { out -> input.copyTo(out) }
                    }
                    copiedAny = true
                }
            }
            if (needsUpgrade) {
                cillaVoiceCacheDir.listFiles()?.forEach { runCatching { it.delete() } }
            }
            copiedAny
        } catch (_: Exception) {
            false
        }
    }

    fun importCillaModelZip(uri: Uri, engine: LocalCillaMiniEngine): Result<CillaModelStatus> {
        val tmpZip = File(cillaModelsDir, "cilla_import.zip.tmp")
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                tmpZip.outputStream().use { out -> input.copyTo(out) }
            } ?: return Result.failure(IllegalStateException("Could not open selected file"))
            val status = engine.extractZipIntoModelsDir(tmpZip)
            tmpZip.delete()
            if (status.isReady) {
                Result.success(status)
            } else {
                Result.failure(
                    IllegalStateException("Missing files in ZIP: ${status.missingFiles.joinToString(", ")}")
                )
            }
        } catch (e: Exception) {
            runCatching { tmpZip.delete() }
            Result.failure(e)
        }
    }

    fun newVoiceFile(voiceId: String, ext: String = "wav"): File =
        File(voicesDir, "${voiceId}.$ext")

    fun copyImportedVoiceUri(uri: Uri, voiceId: String): Pair<File, Int>? {
        return try {
            val mime = context.contentResolver.getType(uri).orEmpty()
            val ext = when {
                mime.contains("wav", ignoreCase = true) -> "wav"
                mime.contains("mpeg", ignoreCase = true) || mime.contains("mp3", ignoreCase = true) -> "mp3"
                else -> "m4a"
            }
            val dest = newVoiceFile(voiceId, ext)
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            val durationSec = readAudioDurationSeconds(dest.absolutePath)
            dest to durationSec
        } catch (_: Exception) {
            null
        }
    }

    fun readAudioDurationSeconds(path: String): Int {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 10000L
            ((ms + 500L) / 1000L).toInt().coerceAtLeast(1)
        } catch (_: Exception) {
            10
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }
}
