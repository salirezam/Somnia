package com.salirezam.somnia.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.salirezam.somnia.local.CillaModelStatus
import com.salirezam.somnia.local.LocalCillaMiniEngine
import com.salirezam.somnia.model.CoverEngine
import com.salirezam.somnia.model.IllustrationMotif
import com.salirezam.somnia.model.Playlist
import com.salirezam.somnia.model.PlaylistEntry
import com.salirezam.somnia.model.Story
import com.salirezam.somnia.model.StoryIllustration
import com.salirezam.somnia.model.StoryLanguage
import com.salirezam.somnia.model.StoryScene
import com.salirezam.somnia.model.VoiceEngine
import com.salirezam.somnia.model.VoiceMood
import com.salirezam.somnia.model.VoiceProfile
import com.salirezam.somnia.model.buildStoryScenes
import com.salirezam.somnia.network.PersianVocalizer
import com.salirezam.somnia.ui.SomniaUiState
import com.salirezam.somnia.ui.builtInStoryDefaultText
import com.salirezam.somnia.ui.theme.ThemeMode
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class SomniaStorage(private val context: Context) {
    val filesDir: File get() = context.filesDir
    private val stateFile = File(context.filesDir, "somnia_state.json")
    private val secretStore = SecretStore(File(context.filesDir, "somnia_secrets.enc"))
    val voicesDir = File(context.filesDir, "voices").apply { mkdirs() }
    val audioDir = File(context.filesDir, "audio").apply { mkdirs() }
    val coversDir = File(context.filesDir, "covers").apply { mkdirs() }
    val sharedCacheDir = File(context.cacheDir, "shared").apply { mkdirs() }
    val cillaModelsDir = File(context.filesDir, "models/cilla_mini").apply { mkdirs() }
    val cillaVoiceCacheDir = File(cillaModelsDir, "voice_cache").apply { mkdirs() }

    fun readRawStateJson(): String? =
        if (stateFile.exists()) runCatching { stateFile.readText(Charsets.UTF_8) }.getOrNull() else null

    fun writeRawStateJson(json: String) {
        try {
            val tmpFile = File(context.filesDir, "somnia_state.json.tmp")
            tmpFile.writeText(json, Charsets.UTF_8)
            tmpFile.copyTo(stateFile, overwrite = true)
            tmpFile.delete()
        } catch (_: Exception) {
        }
    }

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

    fun loadOrNull(): SomniaUiState? {
        if (!stateFile.exists()) return null
        return try {
            val root = JSONObject(stateFile.readText(Charsets.UTF_8))
            val uiLang = runCatching { StoryLanguage.valueOf(root.optString("uiLanguage", "FA")) }
                .getOrDefault(StoryLanguage.FA)
            val themeMode = runCatching { ThemeMode.valueOf(root.optString("themeMode", "DARK")) }
                .getOrDefault(ThemeMode.DARK)

            val voices = parseVoices(root.optJSONArray("voices"))
            val stories = parseStories(root.optJSONArray("stories"))
            val playlists = parsePlaylists(root.optJSONArray("playlists"))
            val voiceEngine = VoiceEngine.fromKey(root.optString("selectedVoiceEngine", VoiceEngine.OMNIVOICE.key))
            val coverEngine = CoverEngine.fromKey(root.optString("selectedCoverEngine", CoverEngine.SOMNIA_CARTOON.key))
            val encryptedSecrets = secretStore.load()
            val legacyGeminiKey = root.optString("geminiApiKey", "")
            val legacyCfAccountId = root.optString("cloudflareAccountId", "")
            val legacyCfApiToken = root.optString("cloudflareApiToken", "")
            val hasLegacyPlaintext = legacyGeminiKey.isNotBlank() ||
                legacyCfAccountId.isNotBlank() ||
                legacyCfApiToken.isNotBlank()

            val geminiKey = encryptedSecrets.geminiApiKey.ifBlank { legacyGeminiKey }
            val cfAccountId = encryptedSecrets.cloudflareAccountId.ifBlank { legacyCfAccountId }
            val cfApiToken = encryptedSecrets.cloudflareApiToken.ifBlank { legacyCfApiToken }

            val raaviUrl = root.optString("raaviServerUrl", "")
            val raaviTimeout = root.optInt("raaviTimeoutSeconds", 300).coerceIn(10, 3600)
            val cillaBundleUrl = root.optString("cillaModelBundleUrl", "")
            val driveBackupEnabled = root.optBoolean("driveBackupEnabled", false)
            val includeApiKeysInBackup = root.optBoolean("includeApiKeysInBackup", false)
            val hasPendingCloudSync = root.optBoolean("hasPendingCloudSync", false)
            val lastDriveSyncAtMs = root.optLong("lastDriveSyncAtMs", 0L)

            val defaultState = SomniaUiState()
            val loadedState = defaultState.copy(
                uiLanguage = uiLang,
                themeMode = themeMode,
                voices = voices.ifEmpty { defaultState.voices },
                stories = stories.ifEmpty { defaultState.stories },
                playlists = playlists.ifEmpty { defaultState.playlists },
                activeStoryId = root.optString("activeStoryId", defaultState.activeStoryId),
                activeVoiceId = root.optString("activeVoiceId", defaultState.activeVoiceId),
                selectedVoiceEngine = voiceEngine,
                selectedCoverEngine = coverEngine,
                geminiApiKey = geminiKey,
                raaviServerUrl = raaviUrl,
                raaviTimeoutSeconds = raaviTimeout,
                cillaModelBundleUrl = cillaBundleUrl,
                cloudflareAccountId = cfAccountId,
                cloudflareApiToken = cfApiToken,
                driveBackupEnabled = driveBackupEnabled,
                includeApiKeysInBackup = includeApiKeysInBackup,
                hasPendingCloudSync = hasPendingCloudSync,
                lastDriveSyncAtMs = lastDriveSyncAtMs
            )
            // Migrate any legacy plaintext keys into Android Keystore-encrypted SecretStore and scrub somnia_state.json
            if (hasLegacyPlaintext) {
                save(loadedState)
            }
            loadedState
        } catch (_: Exception) {
            null
        }
    }

    fun save(state: SomniaUiState) {
        try {
            // Persist sensitive API keys exclusively in Android Keystore-backed AES-256-GCM SecretStore
            secretStore.save(
                StoredSecrets(
                    geminiApiKey = state.geminiApiKey,
                    cloudflareAccountId = state.cloudflareAccountId,
                    cloudflareApiToken = state.cloudflareApiToken
                )
            )
            val root = JSONObject().apply {
                put("uiLanguage", state.uiLanguage.name)
                put("themeMode", state.themeMode.name)
                put("activeStoryId", state.activeStoryId)
                put("activeVoiceId", state.activeVoiceId)
                put("selectedVoiceEngine", state.selectedVoiceEngine.key)
                put("selectedCoverEngine", state.selectedCoverEngine.key)
                put("raaviServerUrl", state.raaviServerUrl)
                put("raaviTimeoutSeconds", state.raaviTimeoutSeconds)
                put("cillaModelBundleUrl", state.cillaModelBundleUrl)
                put("driveBackupEnabled", state.driveBackupEnabled)
                put("includeApiKeysInBackup", state.includeApiKeysInBackup)
                put("hasPendingCloudSync", state.hasPendingCloudSync)
                put("lastDriveSyncAtMs", state.lastDriveSyncAtMs)
                put("voices", encodeVoices(state.voices))
                put("stories", encodeStories(state.stories))
                put("playlists", encodePlaylists(state.playlists))
            }
            val tmpFile = File(context.filesDir, "somnia_state.json.tmp")
            tmpFile.writeText(root.toString(), Charsets.UTF_8)
            tmpFile.copyTo(stateFile, overwrite = true)
            tmpFile.delete()
        } catch (_: Exception) {
        }
    }

    private fun encodeVoices(voices: List<VoiceProfile>): JSONArray = JSONArray().apply {
        voices.forEach { v ->
            put(JSONObject().apply {
                put("id", v.id)
                put("nameFa", v.nameFa)
                put("nameEn", v.nameEn)
                put("sampleSeconds", v.sampleSeconds)
                put("isReady", v.isReady)
                if (v.sampleFilePath != null) put("sampleFilePath", v.sampleFilePath)
                if (v.geminiVoiceId.isNotEmpty()) put("geminiVoiceId", v.geminiVoiceId)
                if (v.moodSamples.isNotEmpty()) {
                    val moodObj = JSONObject()
                    v.moodSamples.forEach { (mood, path) -> moodObj.put(mood.key, path) }
                    put("moodSamples", moodObj)
                }
                if (v.customMoodScripts.isNotEmpty()) {
                    val scriptsObj = JSONObject()
                    v.customMoodScripts.forEach { (mood, txt) -> scriptsObj.put(mood.key, txt) }
                    put("moodScripts", scriptsObj)
                }
            })
        }
    }

    private fun parseVoices(arr: JSONArray?): List<VoiceProfile> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            val path = obj.optString("sampleFilePath", "").ifEmpty { null }
            val moodObj = obj.optJSONObject("moodSamples")
            val moods = mutableMapOf<VoiceMood, String>()
            if (moodObj != null) {
                val keys = moodObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val mood = VoiceMood.fromKey(k) ?: continue
                    val p = moodObj.optString(k, "")
                    if (p.isNotEmpty()) moods[mood] = p
                }
            }
            val scriptsObj = obj.optJSONObject("moodScripts")
            val scripts = mutableMapOf<VoiceMood, String>()
            if (scriptsObj != null) {
                val sKeys = scriptsObj.keys()
                while (sKeys.hasNext()) {
                    val k = sKeys.next()
                    val mood = VoiceMood.fromKey(k) ?: continue
                    val txt = scriptsObj.optString(k, "")
                    if (txt.isNotEmpty()) scripts[mood] = txt
                }
            }
            VoiceProfile(
                id = obj.getString("id"),
                nameFa = obj.getString("nameFa"),
                nameEn = obj.getString("nameEn"),
                sampleSeconds = obj.optInt("sampleSeconds", 10),
                isReady = obj.optBoolean("isReady", true),
                sampleFilePath = path,
                moodSamples = moods,
                geminiVoiceId = obj.optString("geminiVoiceId", ""),
                customMoodScripts = scripts
            )
        }
    }

    private fun encodeStories(stories: List<Story>): JSONArray = JSONArray().apply {
        stories.forEach { s ->
            put(JSONObject().apply {
                put("id", s.id)
                put("title", s.title)
                put("text", s.text)
                put("language", s.language.name)
                put("durationMinutes", s.durationMinutes)
                put("enabledVoiceIds", JSONArray(s.enabledVoiceIds))
                put("defaultVoiceId", s.defaultVoiceId)
                put("isAudioReady", s.isAudioReady)
                put("prompt", s.illustration.prompt)
                put("motif", s.illustration.motif.name)
                if (s.illustration.localImagePath != null) {
                    put("localImagePath", s.illustration.localImagePath)
                }
                val scenesArr = JSONArray()
                s.scenes.forEach { sc ->
                    scenesArr.put(JSONObject().apply {
                        put("index", sc.index)
                        put("excerpt", sc.excerpt)
                        put("prompt", sc.prompt)
                        put("motif", sc.motif.name)
                        if (sc.localImagePath != null) put("localImagePath", sc.localImagePath)
                    })
                }
                put("scenes", scenesArr)
                val audioMapObj = JSONObject()
                s.audioPathsByVoice.forEach { (k, v) -> audioMapObj.put(k, v) }
                put("audioPathsByVoice", audioMapObj)
            })
        }
    }

    private fun parseStories(arr: JSONArray?): List<Story> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            val voicesArr = obj.optJSONArray("enabledVoiceIds")
            val enabledVoices = if (voicesArr != null) {
                (0 until voicesArr.length()).mapNotNull { voicesArr.optString(it).ifEmpty { null } }
            } else {
                listOf("voice_dad")
            }
            val audioObj = obj.optJSONObject("audioPathsByVoice")
            val audioMap = mutableMapOf<String, String>()
            if (audioObj != null) {
                val keys = audioObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = audioObj.optString(k, "")
                    if (v.isNotEmpty()) audioMap[k] = v
                }
            }
            val motif = runCatching { IllustrationMotif.valueOf(obj.optString("motif")) }
                .getOrDefault(IllustrationMotif.SLEEPING_FOX)
            val lang = runCatching { StoryLanguage.valueOf(obj.optString("language")) }
                .getOrDefault(StoryLanguage.FA)
            val localImage = obj.optString("localImagePath", "").ifEmpty { null }
            val storyId = obj.getString("id")
            val title = obj.getString("title")
            val rawText = obj.getString("text")
            val upgradedBuiltIn = builtInStoryDefaultText(storyId)
            val wasUpgraded = upgradedBuiltIn != null && rawText.length < 350
            val text = if (wasUpgraded) upgradedBuiltIn ?: rawText else rawText

            val scenesArr = obj.optJSONArray("scenes")
            val existingImagePaths = mutableMapOf<Int, String>()
            if (scenesArr != null) {
                for (sIdx in 0 until scenesArr.length()) {
                    val sObj = scenesArr.optJSONObject(sIdx) ?: continue
                    val p = sObj.optString("localImagePath", "")
                    if (p.isNotEmpty()) existingImagePaths[sObj.optInt("index", sIdx)] = p
                }
            }
            val parsedScenes = if (!wasUpgraded && scenesArr != null && scenesArr.length() >= 4) {
                (0 until scenesArr.length()).mapNotNull { sIdx ->
                    val sObj = scenesArr.optJSONObject(sIdx) ?: return@mapNotNull null
                    val sMotif = runCatching { IllustrationMotif.valueOf(sObj.optString("motif")) }
                        .getOrDefault(motif)
                    StoryScene(
                        index = sObj.optInt("index", sIdx),
                        excerpt = sObj.optString("excerpt", text),
                        prompt = sObj.optString("prompt", ""),
                        motif = sMotif,
                        localImagePath = sObj.optString("localImagePath", "").ifEmpty { null }
                    )
                }
            } else {
                buildStoryScenes(title, text, motif).map { sc ->
                    val savedImg = existingImagePaths[sc.index]
                    if (savedImg != null) sc.copy(localImagePath = savedImg) else sc
                }
            }

            val parsedDefaultVoice = obj.optString("defaultVoiceId", "").ifEmpty { null }
            val defaultVoiceId = if (parsedDefaultVoice != null && parsedDefaultVoice in enabledVoices) {
                parsedDefaultVoice
            } else {
                enabledVoices.firstOrNull() ?: parsedDefaultVoice ?: "voice_dad"
            }

            Story(
                id = storyId,
                title = title,
                text = text,
                language = lang,
                durationMinutes = obj.optInt("durationMinutes", 10),
                enabledVoiceIds = enabledVoices,
                isAudioReady = obj.optBoolean("isAudioReady", audioMap.isNotEmpty()),
                illustration = StoryIllustration(
                    prompt = obj.optString("prompt", parsedScenes.first().prompt),
                    motif = motif,
                    localImagePath = localImage ?: parsedScenes.first().localImagePath
                ),
                scenes = parsedScenes,
                audioPathsByVoice = audioMap,
                defaultVoiceId = defaultVoiceId
            )
        }
    }

    private fun encodePlaylists(playlists: List<Playlist>): JSONArray = JSONArray().apply {
        playlists.forEach { pl ->
            put(JSONObject().apply {
                put("id", pl.id)
                put("titleFa", pl.titleFa)
                put("titleEn", pl.titleEn)
                put("entries", JSONArray().apply {
                    pl.entries.forEach { e ->
                        put(JSONObject().apply {
                            put("storyId", e.storyId)
                            put("voiceId", e.voiceId)
                        })
                    }
                })
            })
        }
    }

    private fun parsePlaylists(arr: JSONArray?): List<Playlist> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            val entriesArr = obj.optJSONArray("entries")
            val entries = if (entriesArr != null) {
                (0 until entriesArr.length()).mapNotNull { i ->
                    val eObj = entriesArr.optJSONObject(i) ?: return@mapNotNull null
                    PlaylistEntry(
                        storyId = eObj.getString("storyId"),
                        voiceId = eObj.getString("voiceId")
                    )
                }
            } else {
                emptyList()
            }
            Playlist(
                id = obj.getString("id"),
                titleFa = obj.getString("titleFa"),
                titleEn = obj.getString("titleEn"),
                entries = entries
            )
        }
    }
}
