package com.salirezam.somnia.network.providers

import com.salirezam.somnia.audio.AudioTranscoder
import com.salirezam.somnia.audio.WavIo
import com.salirezam.somnia.audio.WavMerger
import com.salirezam.somnia.model.StoryLanguage
import com.salirezam.somnia.model.VoiceEngine
import com.salirezam.somnia.model.writeAudioSyncSidecar
import com.salirezam.somnia.network.CancellationToken
import com.salirezam.somnia.network.PersianVocalizer
import com.salirezam.somnia.network.SomniaCloudGenerator
import com.salirezam.somnia.network.SynthesizedAudio
import com.salirezam.somnia.network.TtsProvider
import com.salirezam.somnia.network.TtsRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

internal object GradioClient {

    fun uploadAudioSample(
        sampleFile: File,
        spaceUrl: String,
        cancelToken: CancellationToken? = null
    ): String? {
        val boundary = "----SomniaBoundary${UUID.randomUUID()}"
        val url = URL("$spaceUrl/gradio_api/upload")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 30_000
            doOutput = true
            requestMethod = "POST"
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        }
        cancelToken?.registerConnection(conn)
        return try {
            conn.outputStream.use { out ->
                val header = buildString {
                    append("--$boundary\r\n")
                    append("Content-Disposition: form-data; name=\"files\"; filename=\"${sampleFile.name}\"\r\n")
                    append("Content-Type: audio/wav\r\n\r\n")
                }
                out.write(header.toByteArray(Charsets.UTF_8))
                sampleFile.inputStream().use { it.copyTo(out) }
                out.write("\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8))
                out.flush()
            }
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = JSONArray(body)
            if (arr.length() > 0) arr.optString(0).ifEmpty { null } else null
        } finally {
            cancelToken?.unregisterConnection(conn)
            runCatching { conn.disconnect() }
        }
    }

    fun postCall(
        endpoint: String,
        payload: JSONObject,
        spaceUrl: String,
        cancelToken: CancellationToken? = null
    ): String? {
        val url = URL("$spaceUrl/gradio_api/call/$endpoint")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 30_000
            doOutput = true
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json")
        }
        cancelToken?.registerConnection(conn)
        return try {
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode !in 200..299) return null
            val resp = conn.inputStream.bufferedReader().use { it.readText() }
            JSONObject(resp).optString("event_id").ifEmpty { null }
        } finally {
            cancelToken?.unregisterConnection(conn)
            runCatching { conn.disconnect() }
        }
    }

    fun awaitResultUrl(
        endpoint: String,
        eventId: String,
        spaceUrl: String,
        sseTimeoutMs: Int = 45_000,
        cancelToken: CancellationToken? = null
    ): String? {
        val expectedHost = runCatching { URL(spaceUrl).host.lowercase() }.getOrNull()
        val url = URL("$spaceUrl/gradio_api/call/$endpoint/$eventId")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = sseTimeoutMs
            requestMethod = "GET"
            setRequestProperty("Accept", "text/event-stream")
        }
        cancelToken?.registerConnection(conn)
        return try {
            if (conn.responseCode !in 200..299) return null
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                var lastEvent = ""
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val current = line ?: continue
                    if (current.startsWith("event:")) {
                        lastEvent = current.removePrefix("event:").trim()
                    } else if (current.startsWith("data:")) {
                        val dataStr = current.removePrefix("data:").trim()
                        if (lastEvent == "complete") {
                            val arr = JSONArray(dataStr)
                            val fileObj = arr.optJSONObject(0) ?: return null
                            val directUrl = fileObj.optString("url", "")
                            if (directUrl.startsWith("https://", ignoreCase = true)) {
                                val resultHost = runCatching { URL(directUrl).host.lowercase() }.getOrNull()
                                if (expectedHost != null && resultHost == expectedHost) {
                                    return directUrl
                                }
                            }
                            val serverPath = fileObj.optString("path", "")
                            if (serverPath.isNotEmpty() && !serverPath.contains("..")) {
                                return "$spaceUrl/gradio_api/file=$serverPath"
                            }
                            return null
                        } else if (lastEvent == "error") {
                            return null
                        }
                    }
                }
            }
            null
        } finally {
            cancelToken?.unregisterConnection(conn)
            runCatching { conn.disconnect() }
        }
    }

    fun downloadFile(
        fileUrl: String,
        destFile: File,
        maxBytes: Long = 100L * 1024L * 1024L,
        cancelToken: CancellationToken? = null
    ): Boolean {
        val conn = (URL(fileUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 30_000
            readTimeout = 120_000
            requestMethod = "GET"
        }
        cancelToken?.registerConnection(conn)
        return try {
            if (conn.responseCode !in 200..299) return false
            if (conn.contentLengthLong > maxBytes) return false
            val buffer = ByteArray(16_384)
            var total = 0L
            conn.inputStream.use { input ->
                destFile.outputStream().use { output ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > maxBytes) {
                            runCatching { destFile.delete() }
                            return false
                        }
                        output.write(buffer, 0, read)
                    }
                }
            }
            destFile.exists() && destFile.length() > 512
        } finally {
            cancelToken?.unregisterConnection(conn)
            runCatching { conn.disconnect() }
        }
    }
}

class RaaviTtsProvider : TtsProvider {
    override suspend fun synthesize(request: TtsRequest): Result<SynthesizedAudio> = withContext(Dispatchers.IO) {
        val cancelToken = request.cancellationToken
        var tempWav: File? = null
        val tempChunkFiles = mutableListOf<File>()
        var lastError: String? = null
        try {
            if (cancelToken?.isCancelled == true) {
                return@withContext Result.failure(IllegalStateException("Cancelled"))
            }
            val baseUrl = SomniaCloudGenerator.normalizeRaaviUrl(request.raaviServerUrl)
            if (baseUrl.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Raavi server URL is empty"))
            }

            var chosenVoice = if (request.isFemaleVoice) "female_narration.wav" else "male_hello.wav"
            val sampleFile = request.voiceSampleFile
            if (sampleFile != null && sampleFile.exists() && sampleFile.length() > 512) {
                val wavFile = AudioTranscoder.ensureWavFormat(sampleFile).also {
                    if (it != sampleFile) tempWav = it
                }
                val uploadRes = uploadVoice(wavFile, baseUrl, request.raaviTimeoutSeconds, cancelToken)
                if (cancelToken?.isCancelled == true) {
                    return@withContext Result.failure(IllegalStateException("Cancelled"))
                }
                uploadRes.onSuccess { id -> if (id.isNotBlank()) chosenVoice = id }
                    .onFailure { lastError = it.message }
            }

            val cleanForRaavi = request.storyText
                .replace(Regex("[\\u064B-\\u065F\\u0670]"), "")
                .replace(Regex("\\s+"), " ")
                .trim()
            val chunks = WavMerger.splitTextIntoChunks(cleanForRaavi, maxChars = 250)
            if (chunks.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Story text is empty"))
            }
            if (cancelToken?.isCancelled == true) {
                return@withContext Result.failure(IllegalStateException("Cancelled"))
            }
            request.onProgress?.invoke(0, chunks.size)

            var chunkFileCounter = 0
            val segmentTexts = mutableListOf<String>()
            fun synthesizeSegment(segText: String, chunkIdx: Int, totalChunks: Int, depth: Int): Boolean {
                if (cancelToken?.isCancelled == true) return false
                var audioId: String? = null
                val maxAttempts = if (depth == 0) 4 else 2
                for (attempt in 1..maxAttempts) {
                    if (cancelToken?.isCancelled == true) return false
                    val reqRes = requestTts(segText, chosenVoice, baseUrl, request.raaviTimeoutSeconds, cancelToken, chunkIdx, totalChunks)
                    audioId = reqRes.getOrNull()
                    if (audioId != null) break
                    lastError = reqRes.exceptionOrNull()?.message ?: lastError
                    if (attempt < maxAttempts && cancelToken?.isCancelled != true) {
                        Thread.sleep(attempt * 2000L)
                    }
                }
                if (audioId == null) {
                    if (depth < 2 && segText.length > 75 && cancelToken?.isCancelled != true) {
                        val halves = WavMerger.splitTextIntoChunks(segText, maxChars = (segText.length / 2).coerceAtLeast(45))
                        if (halves.size > 1) {
                            lastError = null
                            return halves.all { half -> synthesizeSegment(half, chunkIdx, totalChunks, depth + 1) }
                        }
                    }
                    return false
                }

                val fileIdx = chunkFileCounter++
                val chunkDest = File(
                    request.destAudioFile.parentFile,
                    "${request.destAudioFile.nameWithoutExtension}_raavi_$fileIdx.wav"
                ).also {
                    tempChunkFiles.add(it)
                    segmentTexts.add(segText)
                }
                var ok = false
                for (attempt in 1..3) {
                    if (cancelToken?.isCancelled == true) return false
                    val dlRes = downloadAudio(audioId, chunkDest, baseUrl, request.raaviTimeoutSeconds, cancelToken, chunkIdx, totalChunks)
                    ok = dlRes.isSuccess && chunkDest.exists() && chunkDest.length() > 512
                    if (ok) break
                    lastError = dlRes.exceptionOrNull()?.message ?: lastError
                    if (attempt < 3 && cancelToken?.isCancelled != true) {
                        Thread.sleep(attempt * 1500L)
                    }
                }
                if (!ok || cancelToken?.isCancelled == true || !chunkDest.exists() || chunkDest.length() <= 512) {
                    if (lastError == null && cancelToken?.isCancelled != true) {
                        lastError = "Audio chunk $chunkIdx/$totalChunks empty or invalid"
                    }
                    return false
                }
                return true
            }

            for ((idx, chunk) in chunks.withIndex()) {
                if (cancelToken?.isCancelled == true) {
                    return@withContext Result.failure(IllegalStateException("Cancelled"))
                }
                if (!synthesizeSegment(chunk, idx + 1, chunks.size, depth = 0)) {
                    return@withContext Result.failure(IllegalStateException(lastError ?: "Raavi TTS synthesis failed"))
                }
                request.onProgress?.invoke(idx + 1, chunks.size)
            }

            if (cancelToken?.isCancelled == true || tempChunkFiles.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Cancelled"))
            }
            if (!WavMerger.concatenateWavFiles(tempChunkFiles, request.destAudioFile)) {
                return@withContext Result.failure(IllegalStateException("Failed to merge ${tempChunkFiles.size} WAV chunks"))
            }
            runCatching {
                WavMerger.writeWavSyncSidecar(request.destAudioFile, tempChunkFiles, segmentTexts)
            }
            if (cancelToken?.isCancelled != true && request.destAudioFile.exists() && request.destAudioFile.length() > 512) {
                Result.success(
                    SynthesizedAudio(
                        outputFile = request.destAudioFile,
                        engineUsed = VoiceEngine.RAAVI_TTS,
                        durationMs = AudioTranscoder.readMediaDurationMs(request.destAudioFile)
                    )
                )
            } else {
                Result.failure(IllegalStateException(lastError ?: "Raavi output file invalid"))
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException(lastError ?: "${e.javaClass.simpleName}: ${e.message ?: "unknown error"}", e))
        } finally {
            runCatching { tempWav?.delete() }
            tempChunkFiles.forEach { runCatching { it.delete() } }
            if (cancelToken?.isCancelled == true) {
                runCatching { request.destAudioFile.delete() }
            }
        }
    }

    private fun uploadVoice(
        sampleFile: File,
        baseUrl: String,
        timeoutSeconds: Int,
        cancelToken: CancellationToken?
    ): Result<String> {
        if (cancelToken?.isCancelled == true) return Result.failure(IllegalStateException("Cancelled"))
        val boundary = "----SomniaBoundary${UUID.randomUUID()}"
        val url = URL("$baseUrl/api/voice/upload")
        val timeoutMs = (timeoutSeconds * 1000).coerceAtLeast(15_000)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 60_000
            readTimeout = timeoutMs
            doOutput = true
            requestMethod = "POST"
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            setRequestProperty("Connection", "close")
        }
        cancelToken?.registerConnection(conn)
        return try {
            conn.outputStream.use { out ->
                val header = "--$boundary\r\n" +
                    "Content-Disposition: form-data; name=\"file\"; filename=\"${sampleFile.name}\"\r\n" +
                    "Content-Type: audio/wav\r\n\r\n"
                out.write(header.toByteArray(Charsets.UTF_8))
                sampleFile.inputStream().use { it.copyTo(out) }
                out.write("\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8))
                out.flush()
            }
            val code = conn.responseCode
            if (cancelToken?.isCancelled == true) return Result.failure(IllegalStateException("Cancelled"))
            if (code !in 200..299) {
                return Result.failure(IllegalStateException("Voice upload HTTP $code"))
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val id = JSONObject(body).optString("id", "")
            if (id.isNotEmpty()) Result.success(id) else Result.failure(IllegalStateException("Missing voice id"))
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Voice upload error: ${e.javaClass.simpleName}: ${e.message ?: ""}".trim(), e))
        } finally {
            cancelToken?.unregisterConnection(conn)
            runCatching { conn.disconnect() }
        }
    }

    private fun requestTts(
        text: String,
        voice: String,
        baseUrl: String,
        timeoutSeconds: Int,
        cancelToken: CancellationToken?,
        chunkIndex: Int,
        totalChunks: Int
    ): Result<String> {
        if (cancelToken?.isCancelled == true) return Result.failure(IllegalStateException("Cancelled"))
        val url = URL("$baseUrl/api/tts")
        val timeoutMs = (timeoutSeconds * 1000).coerceAtLeast(15_000)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 60_000
            readTimeout = timeoutMs
            doOutput = true
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Connection", "close")
        }
        cancelToken?.registerConnection(conn)
        return try {
            val payload = JSONObject().apply {
                put("text", text)
                put("voice", voice)
                put("pace", 1.0)
                put("mode", "split")
                put("format", "wav")
            }
            conn.outputStream.use { out ->
                out.write(payload.toString().toByteArray(Charsets.UTF_8))
                out.flush()
            }
            val code = conn.responseCode
            if (cancelToken?.isCancelled == true) return Result.failure(IllegalStateException("Cancelled"))
            if (code !in 200..299) {
                val errSnippet = runCatching {
                    conn.errorStream?.bufferedReader()?.use { it.readText() }?.take(120)
                }.getOrNull().orEmpty().replace("\n", " ").trim()
                val msg = "TTS chunk $chunkIndex/$totalChunks HTTP $code" +
                    if (errSnippet.isNotEmpty()) " ($errSnippet)" else ""
                return Result.failure(IllegalStateException(msg))
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val id = JSONObject(body).optString("id", "")
            if (id.isNotEmpty()) {
                Result.success(id)
            } else {
                Result.failure(IllegalStateException("TTS chunk $chunkIndex/$totalChunks missing audio id"))
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("TTS chunk $chunkIndex/$totalChunks: ${e.javaClass.simpleName}: ${e.message ?: ""}".trim(), e))
        } finally {
            cancelToken?.unregisterConnection(conn)
            runCatching { conn.disconnect() }
        }
    }

    private fun downloadAudio(
        audioId: String,
        destFile: File,
        baseUrl: String,
        timeoutSeconds: Int,
        cancelToken: CancellationToken?,
        chunkIndex: Int,
        totalChunks: Int
    ): Result<File> {
        if (cancelToken?.isCancelled == true) return Result.failure(IllegalStateException("Cancelled"))
        val url = URL("$baseUrl/api/audio/$audioId")
        val timeoutMs = (timeoutSeconds * 1000).coerceAtLeast(15_000)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 60_000
            readTimeout = timeoutMs
            requestMethod = "GET"
            setRequestProperty("Connection", "close")
        }
        cancelToken?.registerConnection(conn)
        return try {
            val code = conn.responseCode
            if (cancelToken?.isCancelled == true) return Result.failure(IllegalStateException("Cancelled"))
            if (code !in 200..299) {
                return Result.failure(IllegalStateException("Download chunk $chunkIndex/$totalChunks HTTP $code"))
            }
            conn.inputStream.use { input ->
                destFile.outputStream().use { output -> input.copyTo(output) }
            }
            if (cancelToken?.isCancelled != true && destFile.exists() && destFile.length() > 512) {
                Result.success(destFile)
            } else {
                Result.failure(IllegalStateException("Download chunk $chunkIndex/$totalChunks empty"))
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Download chunk $chunkIndex/$totalChunks: ${e.javaClass.simpleName}: ${e.message ?: ""}".trim(), e))
        } finally {
            cancelToken?.unregisterConnection(conn)
            runCatching { conn.disconnect() }
        }
    }
}

class CillaMiniTtsProvider : TtsProvider {
    override suspend fun synthesize(request: TtsRequest): Result<SynthesizedAudio> = withContext(Dispatchers.IO) {
        val engine = request.localCillaEngine
            ?: return@withContext Result.failure(IllegalStateException("Local Cilla-Mini engine not initialized"))
        var tempWav: File? = null
        try {
            val sample = request.voiceSampleFile
            val preparedVoice = if (sample != null && sample.exists() && sample.length() > 512) {
                AudioTranscoder.ensureWavFormat(sample).also {
                    if (it != sample) tempWav = it
                }
            } else {
                null
            }
            val ok = engine.synthesizeStory(
                storyText = request.storyText,
                voiceSampleFile = preparedVoice,
                destAudioFile = request.destAudioFile,
                cancellationToken = request.cancellationToken,
                onProgress = request.onProgress
            )
            if (ok) {
                Result.success(
                    SynthesizedAudio(
                        outputFile = request.destAudioFile,
                        engineUsed = VoiceEngine.CILLA_MINI_LOCAL,
                        durationMs = AudioTranscoder.readMediaDurationMs(request.destAudioFile)
                    )
                )
            } else {
                Result.failure(IllegalStateException("Cilla-Mini local synthesis failed"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { tempWav?.delete() }
        }
    }
}

class OmniVoiceTtsProvider(
    private val spaceUrl: String = SomniaCloudGenerator.DEFAULT_OMNIVOICE_SPACE_URL
) : TtsProvider {
    override suspend fun synthesize(request: TtsRequest): Result<SynthesizedAudio> = withContext(Dispatchers.IO) {
        var tempWav: File? = null
        try {
            val langName = if (request.language == StoryLanguage.FA) "Persian" else "English"
            val cleanStoryText = request.storyText.replace(Regex("\\s+"), " ").trim()
            val sample = request.voiceSampleFile
            val eventId = if (sample != null && sample.exists()) {
                val wavFile = AudioTranscoder.ensureWavFormat(sample).also {
                    if (it != sample) tempWav = it
                }
                val uploadedPath = GradioClient.uploadAudioSample(wavFile, spaceUrl, request.cancellationToken)
                    ?: return@withContext Result.failure(IllegalStateException("OmniVoice sample upload failed"))
                val fileData = JSONObject().apply {
                    put("path", uploadedPath)
                    put("meta", JSONObject().put("_type", "gradio.FileData"))
                }
                val dataArr = JSONArray().apply {
                    put(cleanStoryText)
                    put(langName)
                    put(fileData)
                    put(request.refText)
                    put("")
                    put(24)
                    put(2.0)
                    put(true)
                    put(1.0)
                    put(JSONObject.NULL)
                    put(true)
                    put(true)
                }
                GradioClient.postCall("_clone_fn", JSONObject().put("data", dataArr), spaceUrl, request.cancellationToken)
            } else {
                val genderAttr = if (request.isFemaleVoice) "Female / 女" else "Male / 男"
                val dataArr = JSONArray().apply {
                    put(cleanStoryText)
                    put(langName)
                    put(24)
                    put(2.0)
                    put(true)
                    put(1.0)
                    put(JSONObject.NULL)
                    put(true)
                    put(true)
                    put(genderAttr)
                    put("Young Adult / 青年")
                    put("Moderate Pitch / 中音调")
                    put("Auto")
                    put("Auto")
                    put("Auto")
                }
                GradioClient.postCall("_design_fn", JSONObject().put("data", dataArr), spaceUrl, request.cancellationToken)
            } ?: return@withContext Result.failure(IllegalStateException("OmniVoice Gradio call failed"))

            val endpoint = if (sample != null && sample.exists()) "_clone_fn" else "_design_fn"
            val audioUrl = GradioClient.awaitResultUrl(endpoint, eventId, spaceUrl, cancelToken = request.cancellationToken)
                ?: return@withContext Result.failure(IllegalStateException("OmniVoice SSE returned no audio"))
            if (!GradioClient.downloadFile(audioUrl, request.destAudioFile, cancelToken = request.cancellationToken)) {
                return@withContext Result.failure(IllegalStateException("OmniVoice audio download failed"))
            }
            runCatching { WavMerger.generateSilenceAlignedSyncSidecar(request.destAudioFile, request.storyText) }
            Result.success(
                SynthesizedAudio(
                    outputFile = request.destAudioFile,
                    engineUsed = VoiceEngine.OMNIVOICE,
                    durationMs = AudioTranscoder.readMediaDurationMs(request.destAudioFile)
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { tempWav?.delete() }
        }
    }
}

class PocketTtsFarsiProvider : TtsProvider {
    override suspend fun synthesize(request: TtsRequest): Result<SynthesizedAudio> = withContext(Dispatchers.IO) {
        var tempWav: File? = null
        try {
            val cleanStoryText = request.storyText.replace(Regex("\\s+"), " ").trim()
            val sample = request.voiceSampleFile
            val wavFile = if (sample != null && sample.exists() && sample.length() > 512) {
                AudioTranscoder.ensureWavFormat(sample).also { if (it != sample) tempWav = it }
            } else null

            val primaryOk = runCatching {
                val uploadedPath = wavFile?.let {
                    GradioClient.uploadAudioSample(it, SomniaCloudGenerator.POCKET_TTS_FARSI_SPACE_URL, request.cancellationToken)
                }
                val voiceSource = when {
                    uploadedPath != null -> "__CLONE_VOICE__"
                    request.isFemaleVoice -> SomniaCloudGenerator.POCKET_TTS_PRESET_NEWS
                    else -> SomniaCloudGenerator.POCKET_TTS_PRESET_HELLO
                }
                val uploadedVoiceObj: Any = if (uploadedPath != null) {
                    JSONObject().apply {
                        put("path", uploadedPath)
                        put("meta", JSONObject().put("_type", "gradio.FileData"))
                    }
                } else JSONObject.NULL

                val dataArr = JSONArray().apply {
                    put(cleanStoryText)
                    put(voiceSource)
                    put(uploadedVoiceObj)
                    put(0.3)
                    put(-2.0)
                    put(24)
                    put(5)
                    put(5.0)
                    put(0.15)
                    put(0.3)
                }
                val eventId = GradioClient.postCall(
                    endpoint = "synthesize",
                    payload = JSONObject().put("data", dataArr),
                    spaceUrl = SomniaCloudGenerator.POCKET_TTS_FARSI_SPACE_URL,
                    cancelToken = request.cancellationToken
                ) ?: return@runCatching false
                val audioUrl = GradioClient.awaitResultUrl(
                    endpoint = "synthesize",
                    eventId = eventId,
                    spaceUrl = SomniaCloudGenerator.POCKET_TTS_FARSI_SPACE_URL,
                    sseTimeoutMs = 180_000,
                    cancelToken = request.cancellationToken
                ) ?: return@runCatching false
                GradioClient.downloadFile(audioUrl, request.destAudioFile, cancelToken = request.cancellationToken)
            }.getOrDefault(false)

            val ok = primaryOk || runCatching {
                val uploadedPath = wavFile?.let {
                    GradioClient.uploadAudioSample(it, SomniaCloudGenerator.POCKET_TTS_FARSI_BACKUP_SPACE_URL, request.cancellationToken)
                }
                val voiceAudioObj = if (uploadedPath != null) {
                    JSONObject().apply {
                        put("path", uploadedPath)
                        put("meta", JSONObject().put("_type", "gradio.FileData"))
                    }
                } else {
                    JSONObject().apply {
                        put("path", "https://github.com/gradio-app/gradio/raw/main/test/test_files/audio_sample.wav")
                        put("url", "https://github.com/gradio-app/gradio/raw/main/test/test_files/audio_sample.wav")
                        put("meta", JSONObject().put("_type", "gradio.FileData"))
                    }
                }
                val dataArr = JSONArray().apply {
                    put(cleanStoryText)
                    put(voiceAudioObj)
                    put(0.3)
                    put(-2.0)
                    put(25)
                    put(5.0)
                    put(0.15)
                    put(true)
                }
                val eventId = GradioClient.postCall(
                    endpoint = "synthesize",
                    payload = JSONObject().put("data", dataArr),
                    spaceUrl = SomniaCloudGenerator.POCKET_TTS_FARSI_BACKUP_SPACE_URL,
                    cancelToken = request.cancellationToken
                ) ?: return@runCatching false
                val audioUrl = GradioClient.awaitResultUrl(
                    endpoint = "synthesize",
                    eventId = eventId,
                    spaceUrl = SomniaCloudGenerator.POCKET_TTS_FARSI_BACKUP_SPACE_URL,
                    sseTimeoutMs = 180_000,
                    cancelToken = request.cancellationToken
                ) ?: return@runCatching false
                GradioClient.downloadFile(audioUrl, request.destAudioFile, cancelToken = request.cancellationToken)
            }.getOrDefault(false)

            if (!ok) {
                return@withContext Result.failure(IllegalStateException("Pocket-TTS Farsi Spaces failed"))
            }
            runCatching { WavMerger.generateSilenceAlignedSyncSidecar(request.destAudioFile, request.storyText) }
            Result.success(
                SynthesizedAudio(
                    outputFile = request.destAudioFile,
                    engineUsed = VoiceEngine.POCKET_TTS_FARSI,
                    durationMs = AudioTranscoder.readMediaDurationMs(request.destAudioFile)
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { tempWav?.delete() }
        }
    }
}

class GeminiTtsProvider : TtsProvider {
    override suspend fun synthesize(request: TtsRequest): Result<SynthesizedAudio> = withContext(Dispatchers.IO) {
        val cancelToken = request.cancellationToken
        if (request.geminiApiKey.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Gemini API key is empty"))
        }
        if (cancelToken?.isCancelled == true) {
            return@withContext Result.failure(IllegalStateException("Cancelled"))
        }
        val tempChunkFiles = mutableListOf<File>()
        val tempConvFiles = mutableListOf<File>()
        try {
            val chunks = WavMerger.splitStoryIntoParagraphChunks(request.storyText, maxChars = 420)
            if (chunks.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Story text is empty"))
            }
            request.onProgress?.invoke(0, chunks.size)

            val voiceName = when {
                request.geminiVoiceId.isNotBlank() -> request.geminiVoiceId.trim()
                request.isFemaleVoice -> "Kore"
                else -> "Puck"
            }

            request.destAudioFile.parentFile?.mkdirs()
            val wavChunkFiles = mutableListOf<File>()
            val segmentTexts = mutableListOf<String>()

            for ((idx, chunkText) in chunks.withIndex()) {
                if (cancelToken?.isCancelled == true) {
                    return@withContext Result.failure(IllegalStateException("Cancelled"))
                }
                val chunkRes = requestChunk(chunkText, request.geminiApiKey, voiceName, cancelToken)
                    .getOrElse { return@withContext Result.failure(it) }
                val (audioBytes, mimeType) = chunkRes
                val wavFile = File(
                    request.destAudioFile.parentFile,
                    "${request.destAudioFile.nameWithoutExtension}_gem_$idx.wav"
                ).also { tempChunkFiles.add(it) }
                if (!saveGeminiAudioBytesAsWav(audioBytes, mimeType, wavFile, tempConvFiles)) {
                    return@withContext Result.failure(IllegalStateException("Failed to decode Gemini audio chunk $idx"))
                }
                wavChunkFiles.add(wavFile)
                segmentTexts.add(chunkText)
                request.onProgress?.invoke(idx + 1, chunks.size)
            }

            if (cancelToken?.isCancelled == true || wavChunkFiles.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Cancelled"))
            }
            if (!WavMerger.concatenateWavFiles(wavChunkFiles, request.destAudioFile, interChunkSilenceMs = 200)) {
                return@withContext Result.failure(IllegalStateException("Failed to concatenate Gemini WAV chunks"))
            }
            runCatching { writeGeminiSyncSidecar(request.destAudioFile, wavChunkFiles, segmentTexts, 200L) }

            if (cancelToken?.isCancelled != true && request.destAudioFile.exists() && request.destAudioFile.length() > 512) {
                Result.success(
                    SynthesizedAudio(
                        outputFile = request.destAudioFile,
                        engineUsed = VoiceEngine.GEMINI_FLASH_TTS,
                        durationMs = AudioTranscoder.readMediaDurationMs(request.destAudioFile)
                    )
                )
            } else {
                Result.failure(IllegalStateException("Gemini TTS output file invalid"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            tempChunkFiles.forEach { runCatching { it.delete() } }
            tempConvFiles.forEach { runCatching { it.delete() } }
            if (cancelToken?.isCancelled == true) {
                runCatching { request.destAudioFile.delete() }
            }
        }
    }

    private fun requestChunk(
        chunkText: String,
        geminiApiKey: String,
        voiceName: String,
        cancelToken: CancellationToken?
    ): Result<Pair<ByteArray, String>> {
        val cleanText = chunkText.replace(Regex("\\s+"), " ").trim()
        if (cleanText.isBlank()) return Result.failure(IllegalArgumentException("Empty chunk"))

        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash-tts:generateContent")
        val payload = JSONObject().apply {
            put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", cleanText)))))
            put("generationConfig", JSONObject().apply {
                put("responseModalities", JSONArray().put("AUDIO"))
                put("speechConfig", JSONObject().put("voiceConfig", JSONObject().put("prebuiltVoiceConfig", JSONObject().put("voiceName", voiceName))))
            })
        }
        val payloadBytes = payload.toString().toByteArray(Charsets.UTF_8)
        val maxAttempts = 3
        var lastError: Throwable? = null

        for (attempt in 1..maxAttempts) {
            if (cancelToken?.isCancelled == true) return Result.failure(IllegalStateException("Cancelled"))
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 25_000
                readTimeout = 75_000
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("x-goog-api-key", geminiApiKey.trim())
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", "application/json")
            }
            cancelToken?.registerConnection(conn)
            try {
                conn.outputStream.use { os ->
                    os.write(payloadBytes)
                    os.flush()
                }
                val code = conn.responseCode
                if (cancelToken?.isCancelled == true) return Result.failure(IllegalStateException("Cancelled"))
                if (code !in 200..299) {
                    val errText = runCatching { conn.errorStream?.bufferedReader()?.use { it.readText() } }.getOrNull().orEmpty()
                    lastError = IllegalStateException("Gemini TTS HTTP $code: ${errText.take(120)}")
                    val retryable = code == 429 || code in 500..599
                    if (retryable && attempt < maxAttempts && cancelToken?.isCancelled != true) {
                        Thread.sleep(if (code == 429) attempt * 4000L else attempt * 2000L)
                        continue
                    }
                    return Result.failure(lastError)
                }

                val responseStr = conn.inputStream.bufferedReader().use { it.readText() }
                val candidates = JSONObject(responseStr).optJSONArray("candidates")
                if (candidates != null && candidates.length() > 0) {
                    val parts = candidates.getJSONObject(0).optJSONObject("content")?.optJSONArray("parts")
                    if (parts != null) {
                        for (i in 0 until parts.length()) {
                            val inlineData = parts.getJSONObject(i).optJSONObject("inlineData") ?: continue
                            val b64 = inlineData.optString("data", "")
                            val mime = inlineData.optString("mimeType", "")
                            if (b64.isNotEmpty()) {
                                val decoded = runCatching {
                                    java.util.Base64.getDecoder().decode(b64)
                                }.getOrElse {
                                    android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
                                }
                                if (decoded.size >= 512) return Result.success(Pair(decoded, mime))
                            }
                        }
                    }
                }
                return Result.failure(IllegalStateException("Gemini TTS returned no audio payload"))
            } catch (e: Exception) {
                lastError = e
                if (attempt < maxAttempts && cancelToken?.isCancelled != true) {
                    Thread.sleep(attempt * 2000L)
                    continue
                }
                return Result.failure(e)
            } finally {
                cancelToken?.unregisterConnection(conn)
                runCatching { conn.disconnect() }
            }
        }
        return Result.failure(lastError ?: IllegalStateException("Gemini TTS failed"))
    }

    private fun saveGeminiAudioBytesAsWav(
        audioBytes: ByteArray,
        mimeType: String,
        destWav: File,
        tempFilesToClean: MutableList<File>
    ): Boolean {
        if (audioBytes.size < 64) return false
        val isRiffWav = audioBytes.size > 12 &&
            audioBytes[0] == 'R'.code.toByte() &&
            audioBytes[1] == 'I'.code.toByte() &&
            audioBytes[2] == 'F'.code.toByte() &&
            audioBytes[3] == 'F'.code.toByte()
        if (isRiffWav) {
            destWav.writeBytes(audioBytes)
            return destWav.exists() && destWav.length() > 44
        }

        val mimeLower = mimeType.lowercase()
        if (mimeLower.contains("pcm") || mimeLower.contains("l16") || mimeLower.isBlank()) {
            val rateMatch = Regex("rate=(\\d+)").find(mimeLower)
            val sampleRate = rateMatch?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(8000, 96000) ?: 24000
            WavIo.writePcmToWav(destWav, audioBytes, sampleRate = sampleRate, channels = 1)
            return destWav.exists() && destWav.length() > 44
        }

        val ext = when {
            mimeLower.contains("mp3") || mimeLower.contains("mpeg") -> "mp3"
            mimeLower.contains("ogg") || mimeLower.contains("opus") -> "ogg"
            mimeLower.contains("mp4") || mimeLower.contains("m4a") || mimeLower.contains("aac") -> "m4a"
            else -> "bin"
        }
        val rawTemp = File(destWav.parentFile, "${destWav.nameWithoutExtension}_raw.$ext").also {
            tempFilesToClean.add(it)
            it.writeBytes(audioBytes)
        }
        val converted = AudioTranscoder.ensureWavFormat(rawTemp)
        if (converted != rawTemp) {
            tempFilesToClean.add(converted)
            converted.copyTo(destWav, overwrite = true)
            return destWav.exists() && destWav.length() > 44
        }
        return false
    }

    private fun writeGeminiSyncSidecar(
        destAudioFile: File,
        chunkWavFiles: List<File>,
        segmentTexts: List<String>,
        interChunkSilenceMs: Long
    ) {
        if (chunkWavFiles.size != segmentTexts.size || chunkWavFiles.isEmpty()) return
        val fineDurationsMs = mutableListOf<Long>()
        val fineTexts = mutableListOf<String>()

        for (i in chunkWavFiles.indices) {
            val chunkFile = chunkWavFiles[i]
            val chunkText = segmentTexts[i]
            val chunkDurMs = WavIo.readWavDurationMs(chunkFile).coerceAtLeast(1L)
            val trailingSilence = if (i < chunkWavFiles.lastIndex) interChunkSilenceMs else 0L

            val sentences = WavMerger.splitIntoSentencesForSync(chunkText)
            if (sentences.size > 1) {
                val subDurations = WavMerger.alignSentencesToWavSilences(chunkFile, sentences, chunkDurMs)
                if (subDurations != null && subDurations.size == sentences.size) {
                    for (sIdx in sentences.indices) {
                        val extra = if (sIdx == sentences.lastIndex) trailingSilence else 0L
                        fineDurationsMs.add((subDurations[sIdx] + extra).coerceAtLeast(1L))
                        fineTexts.add(sentences[sIdx])
                    }
                    continue
                }
            }
            fineDurationsMs.add((chunkDurMs + trailingSilence).coerceAtLeast(1L))
            fineTexts.add(chunkText)
        }
        writeAudioSyncSidecar(destAudioFile, fineDurationsMs, fineTexts)
    }
}

class GoogleTranslateTtsProvider : TtsProvider {
    override suspend fun synthesize(request: TtsRequest): Result<SynthesizedAudio> = withContext(Dispatchers.IO) {
        val cancelToken = request.cancellationToken
        val tempChunkFiles = mutableListOf<File>()
        try {
            val vocalized = if (
                request.language == StoryLanguage.FA &&
                !PersianVocalizer.hasDiacritics(request.storyText)
            ) {
                PersianVocalizer.vocalizePersianText(request.storyText, request.geminiApiKey)
            } else {
                request.storyText
            }
            val langCode = if (request.language == StoryLanguage.FA) "ar" else "en"
            val sentences = vocalized
                .split(Regex("(?<=[.!?؟…\\n])\\s+"))
                .flatMap { s -> s.chunked(150) }
                .map { it.trim() }
                .filter { it.isNotEmpty() }

            if (sentences.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Story text is empty"))
            if (cancelToken?.isCancelled == true) return@withContext Result.failure(IllegalStateException("Cancelled"))
            request.onProgress?.invoke(0, sentences.size)

            val combined = ByteArrayOutputStream()
            val chunkDurationsMs = mutableListOf<Long>()
            val chunkTexts = mutableListOf<String>()
            request.destAudioFile.parentFile?.mkdirs()

            for ((idx, chunk) in sentences.withIndex()) {
                if (cancelToken?.isCancelled == true) return@withContext Result.failure(IllegalStateException("Cancelled"))
                val encoded = URLEncoder.encode(chunk, "UTF-8")
                val url = URL("https://translate.google.com/translate_tts?ie=UTF-8&q=$encoded&tl=$langCode&client=tw-ob")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 20_000
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "Mozilla/5.0")
                    setRequestProperty("Referer", "https://translate.google.com/")
                }
                cancelToken?.registerConnection(conn)
                try {
                    if (conn.responseCode in 200..299) {
                        val chunkBytes = conn.inputStream.use { it.readBytes() }
                        if (chunkBytes.isNotEmpty()) {
                            combined.write(chunkBytes)
                            val tmp = File(
                                request.destAudioFile.parentFile,
                                "${request.destAudioFile.nameWithoutExtension}_gtts_$idx.mp3"
                            ).also {
                                tempChunkFiles.add(it)
                                it.writeBytes(chunkBytes)
                            }
                            val durMs = AudioTranscoder.readMediaDurationMs(tmp)
                            if (durMs > 0L) {
                                chunkDurationsMs.add(durMs)
                                chunkTexts.add(chunk)
                            }
                        }
                    }
                } finally {
                    cancelToken?.unregisterConnection(conn)
                    runCatching { conn.disconnect() }
                }
                request.onProgress?.invoke(idx + 1, sentences.size)
            }

            val bytes = combined.toByteArray()
            if (bytes.size > 1024 && cancelToken?.isCancelled != true) {
                FileOutputStream(request.destAudioFile).use { it.write(bytes) }
                if (chunkDurationsMs.size == chunkTexts.size && chunkDurationsMs.isNotEmpty()) {
                    runCatching { writeAudioSyncSidecar(request.destAudioFile, chunkDurationsMs, chunkTexts) }
                }
                Result.success(
                    SynthesizedAudio(
                        outputFile = request.destAudioFile,
                        engineUsed = VoiceEngine.GOOGLE_TTS,
                        durationMs = AudioTranscoder.readMediaDurationMs(request.destAudioFile)
                    )
                )
            } else {
                Result.failure(IllegalStateException("Google TTS produced no audio"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            tempChunkFiles.forEach { runCatching { it.delete() } }
        }
    }
}

class LocalSampleTtsProvider : TtsProvider {
    override suspend fun synthesize(request: TtsRequest): Result<SynthesizedAudio> = withContext(Dispatchers.IO) {
        val sample = request.voiceSampleFile
        val ok = if (sample != null && sample.exists() && sample.length() > 512) {
            runCatching {
                sample.copyTo(request.destAudioFile, overwrite = true)
                request.destAudioFile.exists() && request.destAudioFile.length() > 512
            }.getOrDefault(false)
        } else {
            AudioTranscoder.writeCalmLullabyWav(request.destAudioFile, durationSeconds = 12)
        }
        if (ok) {
            Result.success(
                SynthesizedAudio(
                    outputFile = request.destAudioFile,
                    engineUsed = VoiceEngine.LOCAL_SAMPLE,
                    durationMs = AudioTranscoder.readMediaDurationMs(request.destAudioFile)
                )
            )
        } else {
            Result.failure(IllegalStateException("Local sample synthesis failed"))
        }
    }
}

class TtsProviderRegistry(
    omniVoiceSpaceUrl: String = SomniaCloudGenerator.DEFAULT_OMNIVOICE_SPACE_URL,
    private val providers: Map<VoiceEngine, TtsProvider> = mapOf(
        VoiceEngine.RAAVI_TTS to RaaviTtsProvider(),
        VoiceEngine.CILLA_MINI_LOCAL to CillaMiniTtsProvider(),
        VoiceEngine.OMNIVOICE to OmniVoiceTtsProvider(omniVoiceSpaceUrl),
        VoiceEngine.POCKET_TTS_FARSI to PocketTtsFarsiProvider(),
        VoiceEngine.GEMINI_FLASH_TTS to GeminiTtsProvider(),
        VoiceEngine.GOOGLE_TTS to GoogleTranslateTtsProvider(),
        VoiceEngine.LOCAL_SAMPLE to LocalSampleTtsProvider()
    )
) {
    fun providerFor(engine: VoiceEngine): TtsProvider =
        providers[engine] ?: providers.getValue(VoiceEngine.LOCAL_SAMPLE)
}
