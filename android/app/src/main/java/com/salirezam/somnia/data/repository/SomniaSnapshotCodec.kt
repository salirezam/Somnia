package com.salirezam.somnia.data.repository

import com.salirezam.somnia.data.StoredSecrets
import com.salirezam.somnia.data.preferences.AppSettings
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
import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure domain snapshot of all persisted Somnia state.
 * Used for one-time migration from legacy `somnia_state.json` and on-demand JSON
 * serialization/deserialization for Google Drive backup & restore.
 * Zero imports from the `ui` package.
 */
data class SomniaSnapshot(
    val settings: AppSettings,
    val voices: List<VoiceProfile>,
    val stories: List<Story>,
    val playlists: List<Playlist>,
    val hadLegacyPlaintextSecrets: Boolean = false
)

object SomniaSnapshotCodec {

    fun encodeJson(
        settings: AppSettings,
        voices: List<VoiceProfile>,
        stories: List<Story>,
        playlists: List<Playlist>
    ): String {
        val root = JSONObject().apply {
            put("uiLanguage", settings.uiLanguage.name)
            put("themeMode", settings.themeModeName)
            put("activeStoryId", settings.activeStoryId)
            put("activeVoiceId", settings.activeVoiceId)
            put("selectedVoiceEngine", settings.selectedVoiceEngine.key)
            put("selectedCoverEngine", settings.selectedCoverEngine.key)
            put("raaviServerUrl", settings.raaviServerUrl)
            put("raaviTimeoutSeconds", settings.raaviTimeoutSeconds)
            put("cillaModelBundleUrl", settings.cillaModelBundleUrl)
            put("driveBackupEnabled", settings.driveBackupEnabled)
            put("includeApiKeysInBackup", settings.includeApiKeysInBackup)
            put("hasPendingCloudSync", settings.hasPendingCloudSync)
            put("lastDriveSyncAtMs", settings.lastDriveSyncAtMs)
            put("voices", encodeVoices(voices))
            put("stories", encodeStories(stories))
            put("playlists", encodePlaylists(playlists))
        }
        return root.toString()
    }

    fun decodeJson(
        rawJson: String,
        encryptedSecrets: StoredSecrets = StoredSecrets(),
        builtInStoryTextProvider: (String) -> String? = { null }
    ): SomniaSnapshot? {
        return try {
            val root = JSONObject(rawJson)
            val uiLang = runCatching { StoryLanguage.valueOf(root.optString("uiLanguage", "FA")) }
                .getOrDefault(StoryLanguage.FA)
            val themeModeName = root.optString("themeMode", "DARK").ifBlank { "DARK" }

            val voices = parseVoices(root.optJSONArray("voices"))
            val stories = parseStories(root.optJSONArray("stories"), builtInStoryTextProvider)
            val playlists = parsePlaylists(root.optJSONArray("playlists"))

            val legacyGeminiKey = root.optString("geminiApiKey", "")
            val legacyCfAccountId = root.optString("cloudflareAccountId", "")
            val legacyCfApiToken = root.optString("cloudflareApiToken", "")
            val hasLegacyPlaintext = legacyGeminiKey.isNotBlank() ||
                legacyCfAccountId.isNotBlank() ||
                legacyCfApiToken.isNotBlank()

            val settings = AppSettings(
                uiLanguage = uiLang,
                themeModeName = themeModeName,
                activeStoryId = root.optString("activeStoryId", "story_1"),
                activeVoiceId = root.optString("activeVoiceId", "voice_dad"),
                selectedVoiceEngine = VoiceEngine.fromKey(root.optString("selectedVoiceEngine", VoiceEngine.OMNIVOICE.key)),
                selectedCoverEngine = CoverEngine.fromKey(root.optString("selectedCoverEngine", CoverEngine.SOMNIA_CARTOON.key)),
                geminiApiKey = encryptedSecrets.geminiApiKey.ifBlank { legacyGeminiKey },
                raaviServerUrl = root.optString("raaviServerUrl", ""),
                raaviTimeoutSeconds = root.optInt("raaviTimeoutSeconds", 300).coerceIn(10, 3600),
                cillaModelBundleUrl = root.optString("cillaModelBundleUrl", ""),
                cloudflareAccountId = encryptedSecrets.cloudflareAccountId.ifBlank { legacyCfAccountId },
                cloudflareApiToken = encryptedSecrets.cloudflareApiToken.ifBlank { legacyCfApiToken },
                driveBackupEnabled = root.optBoolean("driveBackupEnabled", false),
                includeApiKeysInBackup = root.optBoolean("includeApiKeysInBackup", false),
                hasPendingCloudSync = root.optBoolean("hasPendingCloudSync", false),
                lastDriveSyncAtMs = root.optLong("lastDriveSyncAtMs", 0L)
            )
            SomniaSnapshot(
                settings = settings,
                voices = voices,
                stories = stories,
                playlists = playlists,
                hadLegacyPlaintextSecrets = hasLegacyPlaintext
            )
        } catch (_: Exception) {
            null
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

    private fun parseStories(
        arr: JSONArray?,
        builtInStoryTextProvider: (String) -> String?
    ): List<Story> {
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
            val upgradedBuiltIn = builtInStoryTextProvider(storyId)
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
