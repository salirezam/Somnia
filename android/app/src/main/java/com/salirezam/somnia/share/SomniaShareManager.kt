package com.salirezam.somnia.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.salirezam.somnia.model.IllustrationMotif
import com.salirezam.somnia.model.ImportBundleResult
import com.salirezam.somnia.model.ShareBundleResult
import com.salirezam.somnia.model.ShareBundleType
import com.salirezam.somnia.model.Story
import com.salirezam.somnia.model.StoryIllustration
import com.salirezam.somnia.model.StoryLanguage
import com.salirezam.somnia.model.StoryScene
import com.salirezam.somnia.model.VoiceMood
import com.salirezam.somnia.model.VoiceProfile
import com.salirezam.somnia.model.buildStoryScenes
import com.salirezam.somnia.model.toLocalizedDigits
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Pure Kotlin/Java ZIP bundle exporter and importer for portable `.somniavoice` and `.somniastory`
 * packages. Bundles contain only relative media paths and never include API keys, server URLs,
 * or absolute device paths.
 */
class SomniaShareManager {

    fun exportVoiceBundle(voice: VoiceProfile, outputDir: File): ShareBundleResult =
        Companion.exportVoiceBundle(voice, outputDir)

    fun exportStoryBundle(
        story: Story,
        chosenVoices: List<VoiceProfile>,
        outputDir: File
    ): ShareBundleResult = Companion.exportStoryBundle(story, chosenVoices, outputDir)

    fun importBundle(
        bundleFile: File,
        targetFilesDir: File,
        existingVoiceIds: Set<String> = emptySet(),
        existingStoryIds: Set<String> = emptySet()
    ): ImportBundleResult =
        Companion.importBundle(bundleFile, targetFilesDir, existingVoiceIds, existingStoryIds)

    fun importBundleFromUri(
        context: Context,
        uri: Uri,
        targetFilesDir: File,
        existingVoiceIds: Set<String> = emptySet(),
        existingStoryIds: Set<String> = emptySet()
    ): ImportBundleResult =
        Companion.importBundleFromUri(context, uri, targetFilesDir, existingVoiceIds, existingStoryIds)

    data class BundleImportPreview(
        val uri: Uri,
        val type: ShareBundleType,
        val title: String,
        val voiceCount: Int,
        val sizeBytes: Long
    )

    fun peekBundleFromUri(context: Context, uri: Uri): BundleImportPreview =
        Companion.peekBundleFromUri(context, uri)

    fun createShareIntent(
        context: Context,
        result: ShareBundleResult,
        uiLanguage: StoryLanguage
    ): Intent = Companion.createShareIntent(context, result, uiLanguage)

    companion object {
        const val FORMAT_VERSION = 1
        const val MANIFEST_ENTRY = "manifest.json"
        private const val MAX_MANIFEST_BYTES = 10 * 1024 * 1024 // 10 MB safety cap

        fun exportVoiceBundle(voice: VoiceProfile, outputDir: File): ShareBundleResult {
            outputDir.mkdirs()
            val safeName = safeSlug(voice.nameEn.ifBlank { voice.nameFa }, fallback = "voice")
            val shortId = shortIdOf(voice.id, fallback = "v")
            val bundleFile = File(outputDir, "${safeName}_${shortId}.${ShareBundleType.VOICE.extension}")

            var includedSamplesCount = 0
            val writtenEntries = mutableSetOf<String>()
            val sourceCanonicalToEntry = mutableMapOf<String, String>()

            ZipOutputStream(BufferedOutputStream(FileOutputStream(bundleFile))).use { zos ->
                val voiceJson = encodeVoiceForBundle(
                    voice = voice,
                    pathPrefix = "voices",
                    zos = zos,
                    writtenEntries = writtenEntries,
                    sourceCanonicalToEntry = sourceCanonicalToEntry,
                    onSampleWritten = { includedSamplesCount++ }
                )

                val manifest = JSONObject().apply {
                    put("formatVersion", FORMAT_VERSION)
                    put("bundleType", ShareBundleType.VOICE.name)
                    put("exportedAtMs", System.currentTimeMillis())
                    put("voice", voiceJson)
                }
                writeTextEntry(zos, MANIFEST_ENTRY, manifest.toString(2), writtenEntries)
            }

            return ShareBundleResult(
                file = bundleFile,
                type = ShareBundleType.VOICE,
                displayName = voice.nameEn.ifBlank { voice.nameFa }.ifBlank { voice.id },
                includedVoicesCount = 1,
                includedCoversCount = 0,
                includedAudioCount = includedSamplesCount
            )
        }

        fun exportStoryBundle(
            story: Story,
            chosenVoices: List<VoiceProfile>,
            outputDir: File
        ): ShareBundleResult {
            outputDir.mkdirs()
            val safeTitle = safeSlug(story.title, fallback = "story")
            val shortId = shortIdOf(story.id, fallback = "s")
            val bundleFile = File(outputDir, "${safeTitle}_${shortId}.${ShareBundleType.STORY.extension}")

            val distinctChosenVoices = chosenVoices.distinctBy { it.id }
            val chosenVoiceIds = distinctChosenVoices.map { it.id }
            val chosenVoiceIdSet = chosenVoiceIds.toSet()

            var includedCoversCount = 0
            var includedAudioCount = 0
            val writtenEntries = mutableSetOf<String>()
            val sourceCanonicalToEntry = mutableMapOf<String, String>()

            ZipOutputStream(BufferedOutputStream(FileOutputStream(bundleFile))).use { zos ->
                // 1. Pack scene covers
                val scenesArr = JSONArray()
                story.scenes.forEach { scene ->
                    val coverRelPath = scene.localImagePath
                        ?.let { File(it) }
                        ?.takeIf { it.exists() && it.isFile }
                        ?.let { coverFile ->
                            val canonical = coverFile.canonicalPath
                            val existing = sourceCanonicalToEntry[canonical]
                            if (existing != null) {
                                existing
                            } else {
                                val ext = safeExtension(coverFile, defaultExt = "jpg")
                                val entryName = "covers/s${scene.index}.$ext"
                                if (writeFileEntry(zos, entryName, coverFile, writtenEntries)) {
                                    sourceCanonicalToEntry[canonical] = entryName
                                    includedCoversCount++
                                }
                                entryName
                            }
                        }

                    scenesArr.put(JSONObject().apply {
                        put("index", scene.index)
                        put("excerpt", scene.excerpt)
                        put("prompt", scene.prompt)
                        put("motif", scene.motif.name)
                        if (coverRelPath != null) {
                            put("imagePath", coverRelPath)
                        }
                    })
                }

                // 2. Pack primary illustration cover if distinct from scene covers
                val mainCoverRelPath = story.illustration.localImagePath
                    ?.let { File(it) }
                    ?.takeIf { it.exists() && it.isFile }
                    ?.let { mainCoverFile ->
                        val canonical = mainCoverFile.canonicalPath
                        val existing = sourceCanonicalToEntry[canonical]
                        if (existing != null) {
                            existing
                        } else {
                            val ext = safeExtension(mainCoverFile, defaultExt = "jpg")
                            val entryName = "covers/main.$ext"
                            if (writeFileEntry(zos, entryName, mainCoverFile, writtenEntries)) {
                                sourceCanonicalToEntry[canonical] = entryName
                                includedCoversCount++
                            }
                            entryName
                        }
                    }

                // 3. Pack chosen voices and their sample clips
                val voicesArr = JSONArray()
                distinctChosenVoices.forEachIndexed { idx, voice ->
                    val voiceSlug = safeSlug(voice.id, fallback = "voice_$idx")
                    val voiceJson = encodeVoiceForBundle(
                        voice = voice,
                        pathPrefix = "voices/$voiceSlug",
                        zos = zos,
                        writtenEntries = writtenEntries,
                        sourceCanonicalToEntry = sourceCanonicalToEntry,
                        onSampleWritten = {}
                    )
                    voicesArr.put(voiceJson)
                }

                // 4. Pack story narration audio + .sync.json sidecars for chosen voices only
                val audioPathsObj = JSONObject()
                val syncPathsObj = JSONObject()
                chosenVoiceIds.forEachIndexed { idx, voiceId ->
                    val rawAudioPath = story.audioPathsByVoice[voiceId] ?: return@forEachIndexed
                    val audioFile = File(rawAudioPath)
                    if (!audioFile.exists() || !audioFile.isFile) return@forEachIndexed

                    val safeVoiceId = safeSlug(voiceId, fallback = "voice_$idx")
                    val ext = safeExtension(audioFile, defaultExt = "wav")
                    val audioEntryName = "audio/$safeVoiceId.$ext"
                    if (writeFileEntry(zos, audioEntryName, audioFile, writtenEntries)) {
                        audioPathsObj.put(voiceId, audioEntryName)
                        includedAudioCount++

                        val syncFile = File("${audioFile.absolutePath}.sync.json")
                        if (syncFile.exists() && syncFile.isFile) {
                            val syncEntryName = "$audioEntryName.sync.json"
                            if (writeFileEntry(zos, syncEntryName, syncFile, writtenEntries)) {
                                syncPathsObj.put(voiceId, syncEntryName)
                            }
                        }
                    }
                }

                val exportedDefaultVoiceId = when {
                    story.defaultVoiceId in chosenVoiceIdSet -> story.defaultVoiceId
                    chosenVoiceIds.isNotEmpty() -> chosenVoiceIds.first()
                    else -> ""
                }

                val illustrationObj = JSONObject().apply {
                    put("prompt", story.illustration.prompt)
                    put("motif", story.illustration.motif.name)
                    if (mainCoverRelPath != null) {
                        put("imagePath", mainCoverRelPath)
                    }
                }

                val storyObj = JSONObject().apply {
                    put("id", story.id)
                    put("title", story.title)
                    put("text", story.text)
                    put("language", story.language.name)
                    put("durationMinutes", story.durationMinutes)
                    put("enabledVoiceIds", JSONArray(chosenVoiceIds))
                    put("defaultVoiceId", exportedDefaultVoiceId)
                    put("isAudioReady", includedAudioCount > 0)
                    put("illustration", illustrationObj)
                    put("scenes", scenesArr)
                    put("audioPathsByVoice", audioPathsObj)
                    if (syncPathsObj.length() > 0) {
                        put("syncPathsByVoice", syncPathsObj)
                    }
                }

                val manifest = JSONObject().apply {
                    put("formatVersion", FORMAT_VERSION)
                    put("bundleType", ShareBundleType.STORY.name)
                    put("exportedAtMs", System.currentTimeMillis())
                    put("story", storyObj)
                    put("voices", voicesArr)
                }
                writeTextEntry(zos, MANIFEST_ENTRY, manifest.toString(2), writtenEntries)
            }

            return ShareBundleResult(
                file = bundleFile,
                type = ShareBundleType.STORY,
                displayName = story.title.ifBlank { story.id },
                includedVoicesCount = distinctChosenVoices.size,
                includedCoversCount = includedCoversCount,
                includedAudioCount = includedAudioCount
            )
        }

        /**
         * Inspects ONLY `manifest.json` inside a `content://` bundle URI without writing any files
         * to disk, so the UI can show an explicit confirmation dialog before importing.
         */
        fun peekBundleFromUri(context: Context, uri: Uri): BundleImportPreview {
            if (!uri.scheme.equals("content", ignoreCase = true)) {
                throw SecurityException("Only content:// URIs are allowed for bundle import")
            }
            var sizeBytes = 0L
            runCatching {
                context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)?.use { c ->
                    if (c.moveToFirst()) sizeBytes = c.getLong(0).coerceAtLeast(0L)
                }
            }
            context.contentResolver.openInputStream(uri)?.use { rawIn ->
                java.util.zip.ZipInputStream(rawIn.buffered()).use { zis ->
                    var entry = zis.nextEntry
                    var scanned = 0
                    while (entry != null && scanned < 256) {
                        scanned++
                        if (!entry.isDirectory && entry.name == MANIFEST_ENTRY) {
                            val out = java.io.ByteArrayOutputStream()
                            val buf = ByteArray(8192)
                            var total = 0
                            while (true) {
                                val r = zis.read(buf)
                                if (r <= 0) break
                                total += r
                                if (total > MAX_MANIFEST_BYTES) {
                                    throw IllegalArgumentException("Bundle manifest exceeds size limit")
                                }
                                out.write(buf, 0, r)
                            }
                            val manifest = JSONObject(out.toString(Charsets.UTF_8.name()))
                            val fmt = manifest.optInt("formatVersion", -1)
                            if (fmt != FORMAT_VERSION) {
                                throw IllegalArgumentException("Unsupported bundle formatVersion: $fmt")
                            }
                            val type = when (manifest.optString("bundleType", "").uppercase(Locale.US)) {
                                ShareBundleType.VOICE.name -> ShareBundleType.VOICE
                                ShareBundleType.STORY.name -> ShareBundleType.STORY
                                else -> throw IllegalArgumentException("Unsupported bundleType")
                            }
                            return when (type) {
                                ShareBundleType.VOICE -> {
                                    val v = manifest.optJSONObject("voice")
                                        ?: throw IllegalArgumentException("Missing voice object")
                                    val title = v.optString("nameEn", "").ifBlank { v.optString("nameFa", "Voice") }
                                    BundleImportPreview(uri, type, title, voiceCount = 1, sizeBytes = sizeBytes)
                                }
                                ShareBundleType.STORY -> {
                                    val s = manifest.optJSONObject("story")
                                        ?: throw IllegalArgumentException("Missing story object")
                                    val title = s.optString("title", "").ifBlank { "Untitled Story" }
                                    val vCount = manifest.optJSONArray("voices")?.length() ?: 0
                                    BundleImportPreview(uri, type, title, voiceCount = vCount, sizeBytes = sizeBytes)
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } ?: throw IllegalArgumentException("Could not open bundle URI")
            throw IllegalArgumentException("Invalid Somnia bundle: missing $MANIFEST_ENTRY")
        }

        fun importBundle(
            bundleFile: File,
            targetFilesDir: File,
            existingVoiceIds: Set<String> = emptySet(),
            existingStoryIds: Set<String> = emptySet()
        ): ImportBundleResult {
            if (!bundleFile.exists() || !bundleFile.isFile) {
                throw IllegalArgumentException("Bundle file does not exist: ${bundleFile.name}")
            }

            targetFilesDir.mkdirs()
            val stagingDir = File(targetFilesDir, ".somnia_import_${System.nanoTime()}").apply {
                mkdirs()
            }

            try {
                // 1. Validate zip-slip on ALL entries and unpack to staging
                extractZipSafely(bundleFile, stagingDir)

                // 2. Parse and validate manifest.json
                val manifestFile = File(stagingDir, MANIFEST_ENTRY)
                if (!manifestFile.exists() || !manifestFile.isFile) {
                    throw IllegalArgumentException("Invalid bundle: missing $MANIFEST_ENTRY")
                }
                if (manifestFile.length() > MAX_MANIFEST_BYTES) {
                    throw IllegalArgumentException("Invalid bundle: manifest exceeds size limit")
                }

                val manifest = JSONObject(manifestFile.readText(Charsets.UTF_8))
                val formatVersion = manifest.optInt("formatVersion", -1)
                if (formatVersion != FORMAT_VERSION) {
                    throw IllegalArgumentException("Unsupported bundle formatVersion: $formatVersion")
                }

                val bundleTypeStr = manifest.optString("bundleType", "").uppercase(Locale.US)
                val bundleType = when (bundleTypeStr) {
                    ShareBundleType.VOICE.name -> ShareBundleType.VOICE
                    ShareBundleType.STORY.name -> ShareBundleType.STORY
                    else -> throw IllegalArgumentException("Unsupported bundleType: $bundleTypeStr")
                }

                val voicesDir = File(targetFilesDir, "voices").apply { mkdirs() }
                val coversDir = File(targetFilesDir, "covers").apply { mkdirs() }
                val audioDir = File(targetFilesDir, "audio").apply { mkdirs() }

                val usedVoiceIds = existingVoiceIds.toMutableSet()
                val usedStoryIds = existingStoryIds.toMutableSet()

                return when (bundleType) {
                    ShareBundleType.VOICE -> {
                        val voiceObj = manifest.optJSONObject("voice")
                            ?: throw IllegalArgumentException("Invalid VOICE bundle: missing 'voice' object")
                        val (_, importedVoice) = importVoiceFromManifest(
                            voiceObj = voiceObj,
                            stagingDir = stagingDir,
                            voicesDir = voicesDir,
                            usedVoiceIds = usedVoiceIds
                        )
                        val nameEn = importedVoice.nameEn.ifBlank { importedVoice.nameFa }
                        val nameFa = importedVoice.nameFa.ifBlank { importedVoice.nameEn }
                        ImportBundleResult(
                            type = ShareBundleType.VOICE,
                            importedStory = null,
                            importedVoices = listOf(importedVoice),
                            summaryEn = "Imported voice \"$nameEn\"",
                            summaryFa = "صدای «$nameFa» با موفقیت وارد شد"
                        )
                    }

                    ShareBundleType.STORY -> {
                        val storyObj = manifest.optJSONObject("story")
                            ?: throw IllegalArgumentException("Invalid STORY bundle: missing 'story' object")

                        // Import bundled voices first so we have the full original -> remapped voice ID table
                        val voiceIdMap = mutableMapOf<String, String>()
                        val importedVoices = mutableListOf<VoiceProfile>()
                        val voicesArr = manifest.optJSONArray("voices")
                        if (voicesArr != null) {
                            for (i in 0 until voicesArr.length()) {
                                val vObj = voicesArr.optJSONObject(i) ?: continue
                                val (origId, importedVoice) = importVoiceFromManifest(
                                    voiceObj = vObj,
                                    stagingDir = stagingDir,
                                    voicesDir = voicesDir,
                                    usedVoiceIds = usedVoiceIds
                                )
                                voiceIdMap[origId] = importedVoice.id
                                importedVoices.add(importedVoice)
                            }
                        }

                        val origStoryId = storyObj.optString("id", "").ifBlank { "story" }
                        val newStoryId = allocateUniqueId(origStoryId, usedStoryIds)
                        val safeStoryFilePrefix = safeSlug(newStoryId, fallback = "story")

                        val title = storyObj.optString("title", "").ifBlank { "Untitled Story" }
                        val text = storyObj.optString("text", "")
                        val language = runCatching {
                            StoryLanguage.valueOf(storyObj.optString("language", StoryLanguage.FA.name))
                        }.getOrDefault(StoryLanguage.FA)
                        val durationMinutes = storyObj.optInt("durationMinutes", 10).coerceAtLeast(1)

                        // Remap enabledVoiceIds & defaultVoiceId
                        val rawEnabledIds = mutableListOf<String>()
                        val enabledArr = storyObj.optJSONArray("enabledVoiceIds")
                        if (enabledArr != null) {
                            for (i in 0 until enabledArr.length()) {
                                val rawId = enabledArr.optString(i, "")
                                if (rawId.isNotEmpty()) {
                                    rawEnabledIds.add(voiceIdMap[rawId] ?: rawId)
                                }
                            }
                        }
                        val remappedEnabledIds = if (rawEnabledIds.isNotEmpty()) {
                            rawEnabledIds.distinct()
                        } else {
                            importedVoices.map { it.id }
                        }

                        val rawDefaultVoice = storyObj.optString("defaultVoiceId", "")
                        val mappedDefaultVoice = if (rawDefaultVoice.isNotEmpty()) {
                            voiceIdMap[rawDefaultVoice] ?: rawDefaultVoice
                        } else {
                            ""
                        }
                        val finalDefaultVoiceId = when {
                            mappedDefaultVoice.isNotEmpty() && mappedDefaultVoice in remappedEnabledIds -> mappedDefaultVoice
                            remappedEnabledIds.isNotEmpty() -> remappedEnabledIds.first()
                            mappedDefaultVoice.isNotEmpty() -> mappedDefaultVoice
                            else -> "voice_dad"
                        }

                        // Import illustration + scenes covers
                        val extractedCoverByRelPath = mutableMapOf<String, String>()
                        val illusObj = storyObj.optJSONObject("illustration")
                        val baseMotif = runCatching {
                            IllustrationMotif.valueOf(
                                illusObj?.optString("motif", "")
                                    ?.ifEmpty { storyObj.optString("motif", "") }
                                    ?: IllustrationMotif.SLEEPING_FOX.name
                            )
                        }.getOrDefault(IllustrationMotif.SLEEPING_FOX)

                        val scenesArr = storyObj.optJSONArray("scenes")
                        val importedScenes = if (scenesArr != null && scenesArr.length() > 0) {
                            (0 until scenesArr.length()).mapNotNull { idx ->
                                val sObj = scenesArr.optJSONObject(idx) ?: return@mapNotNull null
                                val sceneIndex = sObj.optInt("index", idx)
                                val sceneMotif = runCatching {
                                    IllustrationMotif.valueOf(sObj.optString("motif", baseMotif.name))
                                }.getOrDefault(baseMotif)
                                val relCover = sObj.optString("imagePath", "").ifEmpty { null }
                                val extractedCover = relCover?.let { rel ->
                                    extractedCoverByRelPath.getOrPut(rel) {
                                        copyStagedMedia(
                                            stagingDir = stagingDir,
                                            relPath = rel,
                                            destDir = coversDir,
                                            baseName = "${safeStoryFilePrefix}_s$sceneIndex",
                                            defaultExt = "jpg"
                                        ) ?: ""
                                    }.ifEmpty { null }
                                }
                                StoryScene(
                                    index = sceneIndex,
                                    excerpt = sObj.optString("excerpt", text),
                                    prompt = sObj.optString("prompt", ""),
                                    motif = sceneMotif,
                                    localImagePath = extractedCover
                                )
                            }
                        } else {
                            buildStoryScenes(title, text, baseMotif)
                        }

                        val mainRelCover = illusObj?.optString("imagePath", "")?.ifEmpty { null }
                        val mainCoverPath = mainRelCover?.let { rel ->
                            extractedCoverByRelPath.getOrPut(rel) {
                                copyStagedMedia(
                                    stagingDir = stagingDir,
                                    relPath = rel,
                                    destDir = coversDir,
                                    baseName = "${safeStoryFilePrefix}_cover",
                                    defaultExt = "jpg"
                                ) ?: ""
                            }.ifEmpty { null }
                        } ?: importedScenes.firstOrNull()?.localImagePath

                        val illustration = StoryIllustration(
                            prompt = illusObj?.optString("prompt", "")
                                ?.ifEmpty { importedScenes.firstOrNull()?.prompt.orEmpty() }
                                ?: importedScenes.firstOrNull()?.prompt.orEmpty(),
                            motif = baseMotif,
                            localImagePath = mainCoverPath
                        )

                        // Import narration audio + .sync.json sidecars with remapped voice IDs
                        val remappedAudioPaths = mutableMapOf<String, String>()
                        val audioObj = storyObj.optJSONObject("audioPathsByVoice")
                        val syncObj = storyObj.optJSONObject("syncPathsByVoice")
                        if (audioObj != null) {
                            val keys = audioObj.keys()
                            while (keys.hasNext()) {
                                val origVoiceId = keys.next()
                                val relAudio = audioObj.optString(origVoiceId, "")
                                if (relAudio.isEmpty()) continue
                                val mappedVoiceId = voiceIdMap[origVoiceId] ?: origVoiceId
                                val safeVoiceFilePart = safeSlug(mappedVoiceId, fallback = "voice")
                                val extractedAudioPath = copyStagedMedia(
                                    stagingDir = stagingDir,
                                    relPath = relAudio,
                                    destDir = audioDir,
                                    baseName = "${safeStoryFilePrefix}_${safeVoiceFilePart}",
                                    defaultExt = "wav"
                                ) ?: continue
                                remappedAudioPaths[mappedVoiceId] = extractedAudioPath

                                // Copy accompanying .sync.json sidecar if present
                                val relSync = syncObj?.optString(origVoiceId, "")?.ifEmpty { null }
                                    ?: "$relAudio.sync.json"
                                val stagedSync = resolveSafeChild(stagingDir, relSync)
                                if (stagedSync != null && stagedSync.exists() && stagedSync.isFile) {
                                    val destSync = File("$extractedAudioPath.sync.json")
                                    stagedSync.copyTo(destSync, overwrite = true)
                                }
                            }
                        }

                        val importedStory = Story(
                            id = newStoryId,
                            title = title,
                            text = text,
                            language = language,
                            durationMinutes = durationMinutes,
                            enabledVoiceIds = remappedEnabledIds,
                            isAudioReady = remappedAudioPaths.isNotEmpty() || storyObj.optBoolean("isAudioReady", false),
                            illustration = illustration,
                            scenes = importedScenes,
                            audioPathsByVoice = remappedAudioPaths,
                            defaultVoiceId = finalDefaultVoiceId
                        )

                        val voiceCount = importedVoices.size
                        val audioCount = remappedAudioPaths.size
                        ImportBundleResult(
                            type = ShareBundleType.STORY,
                            importedStory = importedStory,
                            importedVoices = importedVoices,
                            summaryEn = "Imported story \"$title\" ($voiceCount voice(s), $audioCount audio track(s))",
                            summaryFa = "قصه «$title» با ${voiceCount.toLocalizedDigits(StoryLanguage.FA)} صدا و ${audioCount.toLocalizedDigits(StoryLanguage.FA)} فایل صوتی وارد شد"
                        )
                    }
                }
            } finally {
                stagingDir.deleteRecursively()
            }
        }

        fun importBundleFromUri(
            context: Context,
            uri: Uri,
            targetFilesDir: File,
            existingVoiceIds: Set<String> = emptySet(),
            existingStoryIds: Set<String> = emptySet()
        ): ImportBundleResult {
            val maxCompressedBytes = 200L * 1024L * 1024L // 200 MB compressed bundle cap
            val tmpFile = File.createTempFile("somnia_bundle_import_", ".zip", context.cacheDir)
            return try {
                val inputStream = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("Could not open selected bundle URI")
                val buffer = ByteArray(16_384)
                var totalRead = 0L
                inputStream.use { input ->
                    FileOutputStream(tmpFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            totalRead += read
                            if (totalRead > maxCompressedBytes) {
                                throw SecurityException("Shared bundle exceeds 200 MB size limit")
                            }
                            output.write(buffer, 0, read)
                        }
                    }
                }
                importBundle(
                    bundleFile = tmpFile,
                    targetFilesDir = targetFilesDir,
                    existingVoiceIds = existingVoiceIds,
                    existingStoryIds = existingStoryIds
                )
            } finally {
                runCatching { tmpFile.delete() }
            }
        }

        fun createShareIntent(
            context: Context,
            result: ShareBundleResult,
            uiLanguage: StoryLanguage
        ): Intent {
            val authority = "${context.packageName}.fileprovider"
            val contentUri = FileProvider.getUriForFile(context, authority, result.file)

            val subject = when (result.type) {
                ShareBundleType.VOICE -> if (uiLanguage == StoryLanguage.FA) {
                    "صدای سومنیا: ${result.displayName}"
                } else {
                    "Somnia Voice: ${result.displayName}"
                }
                ShareBundleType.STORY -> if (uiLanguage == StoryLanguage.FA) {
                    "قصه سومنیا: ${result.displayName}"
                } else {
                    "Somnia Story: ${result.displayName}"
                }
            }

            val body = when (result.type) {
                ShareBundleType.VOICE -> if (uiLanguage == StoryLanguage.FA) {
                    "بسته صدای «${result.displayName}» را در اپلیکیشن سومنیا باز کنید."
                } else {
                    "Open this Somnia voice bundle (\"${result.displayName}\") in the Somnia app."
                }
                ShareBundleType.STORY -> if (uiLanguage == StoryLanguage.FA) {
                    "بسته قصه «${result.displayName}» را در اپلیکیشن سومنیا باز کنید."
                } else {
                    "Open this Somnia story bundle (\"${result.displayName}\") in the Somnia app."
                }
            }

            return Intent(Intent.ACTION_SEND).apply {
                type = result.type.mimeType
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
                clipData = ClipData.newRawUri(result.file.name, contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }

        private fun encodeVoiceForBundle(
            voice: VoiceProfile,
            pathPrefix: String,
            zos: ZipOutputStream,
            writtenEntries: MutableSet<String>,
            sourceCanonicalToEntry: MutableMap<String, String>,
            onSampleWritten: () -> Unit
        ): JSONObject {
            val sampleRelPath = voice.sampleFilePath
                ?.let { File(it) }
                ?.takeIf { it.exists() && it.isFile }
                ?.let { sampleFile ->
                    val ext = safeExtension(sampleFile, defaultExt = "wav")
                    val entryName = "$pathPrefix/sample.$ext"
                    if (writeFileEntry(zos, entryName, sampleFile, writtenEntries)) {
                        sourceCanonicalToEntry[sampleFile.canonicalPath] = entryName
                        onSampleWritten()
                    }
                    entryName
                }

            val moodSamplesObj = JSONObject()
            voice.moodSamples.forEach { (mood, rawPath) ->
                val moodFile = File(rawPath)
                if (!moodFile.exists() || !moodFile.isFile) return@forEach
                val ext = safeExtension(moodFile, defaultExt = "wav")
                val entryName = "$pathPrefix/mood_${mood.key}.$ext"
                if (writeFileEntry(zos, entryName, moodFile, writtenEntries)) {
                    onSampleWritten()
                }
                moodSamplesObj.put(mood.key, entryName)
            }

            val customScriptsObj = JSONObject()
            voice.customMoodScripts.forEach { (mood, script) ->
                if (script.isNotBlank()) {
                    customScriptsObj.put(mood.key, script)
                }
            }

            return JSONObject().apply {
                put("id", voice.id)
                put("nameFa", voice.nameFa)
                put("nameEn", voice.nameEn)
                put("sampleSeconds", voice.sampleSeconds)
                put("isReady", voice.isReady)
                if (sampleRelPath != null) {
                    put("samplePath", sampleRelPath)
                }
                if (moodSamplesObj.length() > 0) {
                    put("moodSamples", moodSamplesObj)
                }
                if (voice.geminiVoiceId.isNotEmpty()) {
                    put("geminiVoiceId", voice.geminiVoiceId)
                }
                if (customScriptsObj.length() > 0) {
                    put("customMoodScripts", customScriptsObj)
                }
            }
        }

        private fun importVoiceFromManifest(
            voiceObj: JSONObject,
            stagingDir: File,
            voicesDir: File,
            usedVoiceIds: MutableSet<String>
        ): Pair<String, VoiceProfile> {
            val origId = voiceObj.optString("id", "").ifBlank { "voice" }
            val newId = allocateUniqueId(origId, usedVoiceIds)
            val safeFilePrefix = safeSlug(newId, fallback = "voice")

            val nameFa = voiceObj.optString("nameFa", "").ifBlank { voiceObj.optString("nameEn", "صدا") }
            val nameEn = voiceObj.optString("nameEn", "").ifBlank { nameFa }
            val sampleSeconds = voiceObj.optInt("sampleSeconds", 10).coerceAtLeast(1)
            val isReady = voiceObj.optBoolean("isReady", true)
            val geminiVoiceId = voiceObj.optString("geminiVoiceId", "")

            val sampleRelPath = voiceObj.optString("samplePath", "").ifEmpty { null }
            val extractedSamplePath = sampleRelPath?.let { rel ->
                copyStagedMedia(
                    stagingDir = stagingDir,
                    relPath = rel,
                    destDir = voicesDir,
                    baseName = safeFilePrefix,
                    defaultExt = "wav"
                )
            }

            val importedMoodSamples = mutableMapOf<VoiceMood, String>()
            val moodSamplesObj = voiceObj.optJSONObject("moodSamples")
            if (moodSamplesObj != null) {
                val keys = moodSamplesObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val mood = VoiceMood.fromKey(key) ?: continue
                    val relMoodPath = moodSamplesObj.optString(key, "")
                    if (relMoodPath.isEmpty()) continue
                    val extractedMood = copyStagedMedia(
                        stagingDir = stagingDir,
                        relPath = relMoodPath,
                        destDir = voicesDir,
                        baseName = "${safeFilePrefix}_${mood.key}",
                        defaultExt = "wav"
                    )
                    if (extractedMood != null) {
                        importedMoodSamples[mood] = extractedMood
                    }
                }
            }

            val importedScripts = mutableMapOf<VoiceMood, String>()
            val scriptsObj = voiceObj.optJSONObject("customMoodScripts")
                ?: voiceObj.optJSONObject("moodScripts")
            if (scriptsObj != null) {
                val keys = scriptsObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val mood = VoiceMood.fromKey(key) ?: continue
                    val txt = scriptsObj.optString(key, "")
                    if (txt.isNotBlank()) {
                        importedScripts[mood] = txt
                    }
                }
            }

            val profile = VoiceProfile(
                id = newId,
                nameFa = nameFa,
                nameEn = nameEn,
                sampleSeconds = sampleSeconds,
                isReady = isReady,
                sampleFilePath = extractedSamplePath,
                moodSamples = importedMoodSamples,
                geminiVoiceId = geminiVoiceId,
                customMoodScripts = importedScripts
            )
            return origId to profile
        }

        private fun extractZipSafely(zipFile: File, destDir: File) {
            val maxEntries = 500
            val maxEntryBytes = 100L * 1024L * 1024L        // 100 MB per entry
            val maxTotalBytes = 350L * 1024L * 1024L        // 350 MB total uncompressed
            val destCanonical = destDir.canonicalPath
            val destPrefix = if (destCanonical.endsWith(File.separator)) {
                destCanonical
            } else {
                destCanonical + File.separator
            }

            val seenEntries = HashSet<String>()
            var entryCount = 0
            var totalUncompressed = 0L
            val buffer = ByteArray(16_384)

            ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    entryCount++
                    if (entryCount > maxEntries) {
                        throw SecurityException("ZIP archive exceeds maximum entry count ($maxEntries)")
                    }
                    val name = entry.name
                    validateZipEntryName(name)
                    if (!seenEntries.add(name)) {
                        throw SecurityException("Duplicate ZIP entry rejected: $name")
                    }

                    val outFile = File(destDir, name)
                    val outCanonical = outFile.canonicalPath
                    if (!outCanonical.startsWith(destPrefix)) {
                        throw SecurityException("Zip-slip detected for entry: $name")
                    }

                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        var entryBytes = 0L
                        BufferedOutputStream(FileOutputStream(outFile)).use { out ->
                            while (true) {
                                val read = zis.read(buffer)
                                if (read <= 0) break
                                entryBytes += read
                                totalUncompressed += read
                                if (entryBytes > maxEntryBytes) {
                                    throw SecurityException("ZIP entry '$name' exceeds 100 MB limit")
                                }
                                if (totalUncompressed > maxTotalBytes) {
                                    throw SecurityException("ZIP archive exceeds 350 MB uncompressed limit")
                                }
                                out.write(buffer, 0, read)
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }

        private fun validateZipEntryName(name: String) {
            if (name.isBlank()) {
                throw SecurityException("Unsafe ZIP entry: empty name")
            }
            if (name.contains('\u0000') || name.contains(':')) {
                throw SecurityException("Unsafe ZIP entry path: $name")
            }
            if (name.startsWith("/") || name.startsWith("\\")) {
                throw SecurityException("Unsafe absolute ZIP entry path: $name")
            }
            val segments = name.split('/', '\\')
            if (segments.any { it == ".." }) {
                throw SecurityException("Zip-slip traversal detected in entry: $name")
            }
        }

        private fun resolveSafeChild(rootDir: File, relPath: String): File? {
            if (relPath.isBlank()) return null
            if (relPath.contains('\u0000') || relPath.contains(':') ||
                relPath.startsWith("/") || relPath.startsWith("\\")
            ) {
                return null
            }
            val segments = relPath.split('/', '\\')
            if (segments.any { it == ".." }) return null

            val rootCanonical = rootDir.canonicalPath
            val rootPrefix = if (rootCanonical.endsWith(File.separator)) {
                rootCanonical
            } else {
                rootCanonical + File.separator
            }
            val candidate = File(rootDir, relPath)
            return if (candidate.canonicalPath.startsWith(rootPrefix)) candidate else null
        }

        private fun copyStagedMedia(
            stagingDir: File,
            relPath: String,
            destDir: File,
            baseName: String,
            defaultExt: String
        ): String? {
            val staged = resolveSafeChild(stagingDir, relPath) ?: return null
            if (!staged.exists() || !staged.isFile) return null
            val ext = safeExtension(staged, defaultExt)
            val destFile = allocateNonCollidingFile(destDir, baseName, ext)
            staged.copyTo(destFile, overwrite = false)
            return destFile.absolutePath
        }

        private fun allocateNonCollidingFile(dir: File, baseName: String, ext: String): File {
            val first = File(dir, "$baseName.$ext")
            if (!first.exists()) return first
            var counter = 1
            while (true) {
                val candidate = File(dir, "${baseName}_$counter.$ext")
                if (!candidate.exists()) return candidate
                counter++
            }
        }

        private fun allocateUniqueId(origId: String, usedIds: MutableSet<String>): String {
            val base = origId.ifBlank { "shared" }
            if (base !in usedIds) {
                usedIds.add(base)
                return base
            }
            var suffix = (System.currentTimeMillis() and 0xffffL).toInt()
            var candidate = "${base}_shared_$suffix"
            while (candidate in usedIds) {
                suffix = (suffix + 1) and 0xffff
                candidate = "${base}_shared_$suffix"
            }
            usedIds.add(candidate)
            return candidate
        }

        private fun isSafeExportMediaFile(file: File): Boolean {
            if (!file.exists() || !file.isFile) return false
            val nameLower = file.name.lowercase(Locale.US)
            if (nameLower == "somnia_state.json" || nameLower == "somnia_secrets.enc" || nameLower.endsWith(".jks") || nameLower.endsWith(".enc")) {
                return false
            }
            val allowedExt = nameLower.endsWith(".wav") ||
                nameLower.endsWith(".mp3") ||
                nameLower.endsWith(".m4a") ||
                nameLower.endsWith(".ogg") ||
                nameLower.endsWith(".aac") ||
                nameLower.endsWith(".jpg") ||
                nameLower.endsWith(".jpeg") ||
                nameLower.endsWith(".png") ||
                nameLower.endsWith(".webp") ||
                nameLower.endsWith(".sync.json")
            if (!allowedExt) return false
            val canon = runCatching { file.canonicalPath.replace('\\', '/') }.getOrNull() ?: return false
            // If located inside Android app-private files/, strictly restrict to voices/, audio/, or covers/
            if (canon.contains("/files/")) {
                val afterFiles = canon.substringAfter("/files/")
                if (!afterFiles.startsWith("voices/") && !afterFiles.startsWith("audio/") && !afterFiles.startsWith("covers/")) {
                    return false
                }
            }
            return true
        }

        private fun writeFileEntry(
            zos: ZipOutputStream,
            entryName: String,
            sourceFile: File,
            writtenEntries: MutableSet<String>
        ): Boolean {
            if (!isSafeExportMediaFile(sourceFile)) return false
            val normalized = entryName.replace('\\', '/')
            if (!writtenEntries.add(normalized)) return false
            zos.putNextEntry(ZipEntry(normalized))
            BufferedInputStream(FileInputStream(sourceFile)).use { input ->
                input.copyTo(zos)
            }
            zos.closeEntry()
            return true
        }

        private fun writeTextEntry(
            zos: ZipOutputStream,
            entryName: String,
            content: String,
            writtenEntries: MutableSet<String>
        ) {
            val normalized = entryName.replace('\\', '/')
            if (!writtenEntries.add(normalized)) return
            zos.putNextEntry(ZipEntry(normalized))
            zos.write(content.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }

        private fun safeSlug(raw: String, fallback: String): String {
            val cleaned = raw.trim()
                .replace(Regex("[^A-Za-z0-9_-]+"), "_")
                .trim('_', '-')
                .take(36)
            return cleaned.ifEmpty { fallback }
        }

        private fun shortIdOf(id: String, fallback: String): String {
            val cleaned = id.replace(Regex("[^A-Za-z0-9_-]"), "")
            return if (cleaned.length > 8) cleaned.takeLast(8) else cleaned.ifEmpty { fallback }
        }

        private fun safeExtension(file: File, defaultExt: String): String {
            val ext = file.extension.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
            return ext.ifEmpty { defaultExt }
        }
    }
}
