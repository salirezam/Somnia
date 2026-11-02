package com.salirezam.somnia.network

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import com.salirezam.somnia.model.CoverEngine
import com.salirezam.somnia.model.IllustrationMotif
import com.salirezam.somnia.model.StoryLanguage
import com.salirezam.somnia.model.VoiceEngine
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
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Random
import java.util.UUID
import kotlin.math.cos
import kotlin.math.sin

class SomniaCloudGenerator(
    private val baseUrl: String = DEFAULT_OMNIVOICE_SPACE_URL
) {
    suspend fun generateCoverImage(
        prompt: String,
        destFile: File,
        variationSeed: Int = 0,
        motif: IllustrationMotif = IllustrationMotif.SLEEPING_FOX,
        sceneIndex: Int = 0,
        totalScenes: Int = 4,
        engine: CoverEngine = CoverEngine.SOMNIA_CARTOON
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            when (engine) {
                CoverEngine.SOMNIA_CARTOON -> renderStorybookCartoonBitmap(
                    prompt = prompt,
                    motif = motif,
                    sceneIndex = sceneIndex,
                    totalScenes = totalScenes,
                    variationSeed = variationSeed,
                    destFile = destFile
                )
                CoverEngine.POLLINATIONS_AI -> tryPollinationsCover(
                    prompt = prompt,
                    destFile = destFile,
                    variationSeed = variationSeed + sceneIndex * 101
                )
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun tryPollinationsCover(
        prompt: String,
        destFile: File,
        variationSeed: Int
    ): Boolean {
        return try {
            val encoded = URLEncoder.encode(prompt, "UTF-8")
            val seed = ((prompt.hashCode() and 0x7fffffff) + variationSeed).coerceAtLeast(1)
            val url = URL("https://image.pollinations.ai/prompt/$encoded?width=768&height=768&nologo=true&seed=$seed")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 35_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.use { input ->
                    destFile.outputStream().use { output -> input.copyTo(output) }
                }
                destFile.exists() && destFile.length() > 1024
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun renderStorybookCartoonBitmap(
        prompt: String,
        motif: IllustrationMotif,
        sceneIndex: Int,
        totalScenes: Int,
        variationSeed: Int,
        destFile: File
    ): Boolean {
        val size = 768
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val seed = (prompt.hashCode() xor (variationSeed * 7919) xor (sceneIndex * 104729)).toLong()
        val rng = Random(seed)

        // Stage-dependent night palettes (Dusk -> Starlight -> Firefly Magic -> Deep Sleep)
        val paletteVariant = ((variationSeed / 7) + sceneIndex).mod(4)
        val skyTopColors = intArrayOf(
            Color.rgb(24, 29, 52),
            Color.rgb(18, 24, 46),
            Color.rgb(31, 26, 56),
            Color.rgb(15, 22, 40)
        )
        val skyBottomColors = intArrayOf(
            Color.rgb(66, 53, 68),
            Color.rgb(44, 52, 74),
            Color.rgb(58, 46, 66),
            Color.rgb(38, 42, 58)
        )
        val skyTop = skyTopColors[paletteVariant]
        val skyBottom = skyBottomColors[paletteVariant]

        paint.shader = LinearGradient(
            0f, 0f, 0f, size.toFloat(),
            skyTop, skyBottom, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        paint.shader = null

        // Soft aurora / storybook cloud wash
        val cloudY = size * (0.28f + rng.nextFloat() * 0.14f)
        paint.shader = RadialGradient(
            size * 0.5f, cloudY, size * 0.55f,
            Color.argb(48, 242, 184, 102),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(size * 0.5f, cloudY, size * 0.55f, paint)
        paint.shader = null

        // Moon position progresses across the sky from Scene 1 to Scene 4
        val progress = if (totalScenes > 1) sceneIndex.toFloat() / (totalScenes - 1).toFloat() else 0.5f
        val moonX = size * (0.24f + progress * 0.50f + (rng.nextFloat() - 0.5f) * 0.08f)
        val moonY = size * (0.30f - sin(progress * Math.PI).toFloat() * 0.10f)
        val moonRadius = size * 0.105f

        paint.shader = RadialGradient(
            moonX, moonY, moonRadius * 3.4f,
            Color.argb(110, 245, 217, 150),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(moonX, moonY, moonRadius * 3.4f, paint)
        paint.shader = null

        paint.color = Color.rgb(245, 221, 162)
        canvas.drawCircle(moonX, moonY, moonRadius, paint)
        paint.color = skyTop
        canvas.drawCircle(moonX + moonRadius * 0.38f, moonY - moonRadius * 0.16f, moonRadius * 0.86f, paint)

        // Twinkling stars & constellations
        val starCount = 22 + (sceneIndex * 6)
        for (i in 0 until starCount) {
            val sx = rng.nextFloat() * size
            val sy = rng.nextFloat() * (size * 0.58f)
            val sr = 2.2f + rng.nextFloat() * 4.5f
            paint.color = Color.argb(140 + rng.nextInt(110), 248, 228, 176)
            canvas.drawCircle(sx, sy, sr, paint)
        }

        // Distant storybook hills
        paint.color = Color.rgb(42, 46, 62)
        canvas.drawOval(RectF(-size * 0.2f, size * 0.54f, size * 0.75f, size * 0.92f), paint)
        paint.color = Color.rgb(52, 54, 66)
        canvas.drawOval(RectF(size * 0.25f, size * 0.57f, size * 1.2f, size * 0.96f), paint)

        // Background pine / oak silhouettes
        val treeCount = 5 + rng.nextInt(3)
        paint.color = Color.rgb(34, 39, 50)
        for (t in 0 until treeCount) {
            val tx = (t + 0.3f) * (size / treeCount.toFloat()) + (rng.nextFloat() - 0.5f) * 35f
            val baseH = size * (0.64f + (t % 2) * 0.03f)
            val topY = baseH - size * (0.14f + rng.nextFloat() * 0.08f)
            val treePath = Path().apply {
                moveTo(tx, topY)
                lineTo(tx - 38f, baseH)
                lineTo(tx + 38f, baseH)
                close()
            }
            canvas.drawPath(treePath, paint)
        }

        // Foreground cozy mossy hill
        paint.color = Color.rgb(78, 69, 58)
        canvas.drawOval(RectF(size * 0.06f, size * 0.62f, size * 0.94f, size * 0.95f), paint)

        // Character colors by motif + subtle variation
        val creatureMain = when (motif) {
            IllustrationMotif.SLEEPING_FOX -> Color.rgb(176, 118, 78)
            IllustrationMotif.MOON_BEAR -> Color.rgb(129, 102, 84)
            IllustrationMotif.SILVER_BUNNY -> Color.rgb(216, 210, 200)
            IllustrationMotif.STARLIGHT_OWL -> Color.rgb(146, 118, 92)
        }
        val creatureLight = Color.rgb(235, 220, 198)

        val isSleepingEndScene = (sceneIndex >= totalScenes - 1)
        val cx = size * (0.46f + (sceneIndex - 1) * 0.03f)
        val cy = size * 0.66f

        if (isSleepingEndScene) {
            // Scene 4: Curled up peacefully asleep
            paint.color = creatureMain
            canvas.drawOval(RectF(cx - 165f, cy - 70f, cx + 165f, cy + 95f), paint)
            paint.color = creatureLight
            canvas.drawOval(RectF(cx + 45f, cy - 10f, cx + 150f, cy + 75f), paint)
            paint.color = creatureMain
            canvas.drawCircle(cx - 85f, cy - 15f, 74f, paint)
        } else {
            // Scenes 1-3: Sitting / exploring / looking at stars or lantern
            paint.color = creatureMain
            canvas.drawOval(RectF(cx - 115f, cy - 95f, cx + 115f, cy + 95f), paint)
            paint.color = creatureLight
            canvas.drawOval(RectF(cx - 65f, cy - 55f, cx + 65f, cy + 75f), paint)
            val headY = cy - 125f
            paint.color = creatureMain
            val earPath = Path().apply {
                moveTo(cx - 58f, headY - 25f)
                lineTo(cx - 32f, headY - 128f)
                lineTo(cx - 4f, headY - 35f)
                close()
                moveTo(cx + 4f, headY - 35f)
                lineTo(cx + 36f, headY - 128f)
                lineTo(cx + 58f, headY - 25f)
                close()
            }
            canvas.drawPath(earPath, paint)
            canvas.drawCircle(cx, headY, 68f, paint)

            // Warm glowing lantern or fireflies in middle scenes
            val lanternX = cx + 155f
            val lanternY = cy - 45f
            paint.shader = RadialGradient(
                lanternX, lanternY, 110f,
                Color.argb(165, 242, 184, 102),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(lanternX, lanternY, 110f, paint)
            paint.shader = null
            paint.color = Color.rgb(248, 208, 128)
            canvas.drawCircle(lanternX, lanternY, 16f, paint)
        }

        // Golden fireflies floating around the scene
        val fireflies = 5 + sceneIndex * 2
        for (f in 0 until fireflies) {
            val angle = (f.toFloat() / fireflies) * (Math.PI * 2.0) + variationSeed
            val fx = (cx + cos(angle) * (140 + (f % 3) * 45)).toFloat()
            val fy = (cy - 60 + sin(angle) * 85).toFloat()
            paint.color = Color.argb(200, 246, 206, 120)
            canvas.drawCircle(fx, fy, 5.5f, paint)
        }

        FileOutputStream(destFile).use { out ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
            out.flush()
        }
        bmp.recycle()
        return destFile.exists() && destFile.length() > 1024
    }

    suspend fun generateStoryAudio(
        storyText: String,
        language: StoryLanguage,
        voiceSampleFile: File?,
        refText: String,
        destAudioFile: File,
        isFemaleVoice: Boolean = false,
        engine: VoiceEngine = VoiceEngine.OMNIVOICE
    ): Boolean = withContext(Dispatchers.IO) {
        when (engine) {
            VoiceEngine.OMNIVOICE -> tryOmniVoiceCloud(
                storyText = storyText,
                language = language,
                voiceSampleFile = voiceSampleFile,
                refText = refText,
                destAudioFile = destAudioFile,
                isFemaleVoice = isFemaleVoice
            )

            VoiceEngine.GOOGLE_TTS -> tryGoogleTranslateTts(
                storyText = storyText,
                language = language,
                destAudioFile = destAudioFile
            )

            VoiceEngine.LOCAL_SAMPLE -> {
                if (voiceSampleFile != null && voiceSampleFile.exists() && voiceSampleFile.length() > 512) {
                    runCatching {
                        voiceSampleFile.copyTo(destAudioFile, overwrite = true)
                        destAudioFile.exists() && destAudioFile.length() > 512
                    }.getOrDefault(false)
                } else {
                    writeCalmLullabyWav(destAudioFile, durationSeconds = 12)
                }
            }
        }
    }

    private fun tryOmniVoiceCloud(
        storyText: String,
        language: StoryLanguage,
        voiceSampleFile: File?,
        refText: String,
        destAudioFile: File,
        isFemaleVoice: Boolean
    ): Boolean {
        var tempWav: File? = null
        return try {
            val langName = if (language == StoryLanguage.FA) "Persian" else "English"
            val randomIp = "${11 + Random().nextInt(200)}.${1 + Random().nextInt(250)}.${1 + Random().nextInt(250)}.${1 + Random().nextInt(250)}"

            val eventId = if (voiceSampleFile != null && voiceSampleFile.exists()) {
                val wavFile = ensureWavFormat(voiceSampleFile).also {
                    if (it != voiceSampleFile) tempWav = it
                }
                val uploadedPath = uploadAudioSample(wavFile, randomIp) ?: return false
                startCloneCall(storyText, langName, uploadedPath, refText, randomIp)
            } else {
                startDesignCall(storyText, langName, isFemaleVoice, randomIp)
            } ?: return false

            val endpoint = if (voiceSampleFile != null && voiceSampleFile.exists()) "_clone_fn" else "_design_fn"
            val audioUrl = awaitGradioResultUrl(endpoint, eventId, randomIp) ?: return false
            downloadFile(audioUrl, destAudioFile)
        } catch (_: Exception) {
            false
        } finally {
            tempWav?.delete()
        }
    }

    private fun tryGoogleTranslateTts(
        storyText: String,
        language: StoryLanguage,
        destAudioFile: File
    ): Boolean {
        return try {
            val langCode = if (language == StoryLanguage.FA) "fa" else "en"
            val sentences = storyText
                .split(Regex("(?<=[.!?؟…\\n])\\s+"))
                .flatMap { s -> s.chunked(150) }
                .map { it.trim() }
                .filter { it.isNotEmpty() }

            if (sentences.isEmpty()) return false
            val combined = ByteArrayOutputStream()

            for (chunk in sentences) {
                val encoded = URLEncoder.encode(chunk, "UTF-8")
                val url = URL("https://translate.google.com/translate_tts?ie=UTF-8&q=$encoded&tl=$langCode&client=tw-ob")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 20_000
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "Mozilla/5.0")
                    setRequestProperty("Referer", "https://translate.google.com/")
                }
                if (conn.responseCode in 200..299) {
                    conn.inputStream.use { input -> input.copyTo(combined) }
                } else if (language == StoryLanguage.FA) {
                    // Fallback to Arabic script phonetic reader if fa is unavailable on regional edge
                    val urlAr = URL("https://translate.google.com/translate_tts?ie=UTF-8&q=$encoded&tl=ar&client=tw-ob")
                    val connAr = (urlAr.openConnection() as HttpURLConnection).apply {
                        connectTimeout = 15_000
                        readTimeout = 20_000
                        requestMethod = "GET"
                        setRequestProperty("User-Agent", "Mozilla/5.0")
                        setRequestProperty("Referer", "https://translate.google.com/")
                    }
                    if (connAr.responseCode in 200..299) {
                        connAr.inputStream.use { input -> input.copyTo(combined) }
                    }
                }
            }

            val bytes = combined.toByteArray()
            if (bytes.size > 1024) {
                FileOutputStream(destAudioFile).use { it.write(bytes) }
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun ensureWavFormat(inputFile: File): File {
        if (inputFile.extension.equals("wav", ignoreCase = true)) return inputFile
        val outWav = File(inputFile.parentFile, "${inputFile.nameWithoutExtension}_conv.wav")
        return try {
            val extractor = MediaExtractor()
            extractor.setDataSource(inputFile.absolutePath)
            var trackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    trackIndex = i
                    format = f
                    break
                }
            }
            if (trackIndex < 0 || format == null) {
                extractor.release()
                return inputFile
            }
            extractor.selectTrack(trackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME)!!
            val sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else 44100
            val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else 1

            val codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val pcmOut = ByteArrayOutputStream()
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)!!
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIdx = codec.dequeueOutputBuffer(info, 10_000)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0) {
                        val chunk = ByteArray(info.size)
                        outBuf.get(chunk)
                        outBuf.clear()
                        pcmOut.write(chunk)
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                }
            }
            codec.stop()
            codec.release()
            extractor.release()

            val pcmBytes = pcmOut.toByteArray()
            if (pcmBytes.isNotEmpty()) {
                writePcmToWav(outWav, pcmBytes, sampleRate, channels)
                outWav
            } else {
                inputFile
            }
        } catch (_: Exception) {
            inputFile
        }
    }

    private fun writePcmToWav(destFile: File, pcmData: ByteArray, sampleRate: Int, channels: Int) {
        val byteRate = sampleRate * channels * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(pcmData.size + 36)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1)
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort((channels * 2).toShort())
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcmData.size)
        }.array()
        FileOutputStream(destFile).use { out ->
            out.write(header)
            out.write(pcmData)
        }
    }

    private fun writeCalmLullabyWav(destFile: File, durationSeconds: Int): Boolean {
        return try {
            val sampleRate = 24000
            val totalSamples = sampleRate * durationSeconds
            val pcm = ByteArray(totalSamples * 2)
            val notes = doubleArrayOf(261.63, 329.63, 392.00, 523.25, 392.00, 329.63)
            for (i in 0 until totalSamples) {
                val t = i.toDouble() / sampleRate.toDouble()
                val noteIdx = ((t / 2.0).toInt()) % notes.size
                val freq = notes[noteIdx]
                val localT = t % 2.0
                val env = kotlin.math.exp(-localT * 1.4) * (1.0 - kotlin.math.exp(-localT * 18.0))
                val sample = (sin(2.0 * Math.PI * freq * t) * 0.25 * env * 32767.0).toInt()
                    .coerceIn(-32767, 32767).toShort()
                pcm[i * 2] = (sample.toInt() and 0xff).toByte()
                pcm[i * 2 + 1] = ((sample.toInt() shr 8) and 0xff).toByte()
            }
            writePcmToWav(destFile, pcm, sampleRate, 1)
            destFile.exists() && destFile.length() > 1024
        } catch (_: Exception) {
            false
        }
    }

    private fun uploadAudioSample(sampleFile: File, forwardedIp: String): String? {
        val boundary = "----SomniaBoundary${UUID.randomUUID()}"
        val url = URL("$baseUrl/gradio_api/upload")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 30_000
            doOutput = true
            requestMethod = "POST"
            setRequestProperty("X-Forwarded-For", forwardedIp)
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        }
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
        return if (arr.length() > 0) arr.optString(0).ifEmpty { null } else null
    }

    private fun startCloneCall(
        storyText: String,
        langName: String,
        uploadedServerPath: String,
        refText: String,
        forwardedIp: String
    ): String? {
        val fileData = JSONObject().apply {
            put("path", uploadedServerPath)
            put("meta", JSONObject().put("_type", "gradio.FileData"))
        }
        val dataArr = JSONArray().apply {
            put(storyText)
            put(langName)
            put(fileData)
            put(refText)
            put("")
            put(24)
            put(2.0)
            put(true)
            put(1.0)
            put(JSONObject.NULL)
            put(true)
            put(true)
        }
        return postGradioCall("_clone_fn", JSONObject().put("data", dataArr), forwardedIp)
    }

    private fun startDesignCall(
        storyText: String,
        langName: String,
        isFemaleVoice: Boolean,
        forwardedIp: String
    ): String? {
        val genderAttr = if (isFemaleVoice) "Female / 女" else "Male / 男"
        val dataArr = JSONArray().apply {
            put(storyText)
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
        return postGradioCall("_design_fn", JSONObject().put("data", dataArr), forwardedIp)
    }

    private fun postGradioCall(endpoint: String, payload: JSONObject, forwardedIp: String): String? {
        val url = URL("$baseUrl/gradio_api/call/$endpoint")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 30_000
            doOutput = true
            requestMethod = "POST"
            setRequestProperty("X-Forwarded-For", forwardedIp)
            setRequestProperty("Content-Type", "application/json")
        }
        conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        if (conn.responseCode !in 200..299) return null
        val resp = conn.inputStream.bufferedReader().use { it.readText() }
        return JSONObject(resp).optString("event_id").ifEmpty { null }
    }

    private fun awaitGradioResultUrl(endpoint: String, eventId: String, forwardedIp: String): String? {
        val url = URL("$baseUrl/gradio_api/call/$endpoint/$eventId")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 45_000
            requestMethod = "GET"
            setRequestProperty("X-Forwarded-For", forwardedIp)
            setRequestProperty("Accept", "text/event-stream")
        }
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
                        if (directUrl.startsWith("http")) return directUrl
                        val serverPath = fileObj.optString("path", "")
                        if (serverPath.isNotEmpty()) {
                            return "$baseUrl/gradio_api/file=$serverPath"
                        }
                        return null
                    } else if (lastEvent == "error") {
                        return null
                    }
                }
            }
        }
        return null
    }

    private fun downloadFile(fileUrl: String, destFile: File): Boolean {
        val conn = (URL(fileUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 30_000
            readTimeout = 120_000
            requestMethod = "GET"
        }
        if (conn.responseCode !in 200..299) return false
        conn.inputStream.use { input ->
            destFile.outputStream().use { output -> input.copyTo(output) }
        }
        return destFile.exists() && destFile.length() > 512
    }

    companion object {
        const val DEFAULT_OMNIVOICE_SPACE_URL = "https://k2-fsa-omnivoice.hf.space"
        const val DEFAULT_REF_TEXT_FA =
            "سلام عزیزم. امشب می‌خواهم برایت یک قصه‌ی قشنگ تعریف کنم. چشم‌هایت را ببند و خوب گوش کن. یکی بود، یکی نبود، غیر از خدا هیچ‌کس نبود."
        const val DEFAULT_REF_TEXT_EN =
            "Hello sweetheart. Tonight I'm going to tell you a lovely little story. Close your eyes, get cozy, and listen carefully."
    }
}
