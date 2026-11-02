package com.salirezam.somnia.network

import com.salirezam.somnia.model.StoryLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

class SomniaCloudGenerator(
    private val baseUrl: String = DEFAULT_OMNIVOICE_SPACE_URL
) {
    suspend fun generateCoverImage(
        prompt: String,
        destFile: File,
        variationSeed: Int = 0
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val encoded = URLEncoder.encode(prompt, "UTF-8")
            val seed = ((prompt.hashCode() + variationSeed) and 0x7fffffff)
            val url = URL("https://image.pollinations.ai/prompt/$encoded?width=512&height=512&nologo=true&seed=$seed")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 30_000
                readTimeout = 60_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "SomniaAndroid/0.1")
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

    suspend fun generateStoryAudio(
        storyText: String,
        language: StoryLanguage,
        voiceSampleFile: File?,
        refText: String,
        destAudioFile: File
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val langName = if (language == StoryLanguage.FA) "Persian" else "English"
            val eventId = if (voiceSampleFile != null && voiceSampleFile.exists()) {
                val uploadedPath = uploadAudioSample(voiceSampleFile) ?: return@withContext false
                startCloneCall(storyText, langName, uploadedPath, refText)
            } else {
                startDesignCall(storyText, langName)
            } ?: return@withContext false

            val endpoint = if (voiceSampleFile != null && voiceSampleFile.exists()) "_clone_fn" else "_design_fn"
            val audioUrl = awaitGradioResultUrl(endpoint, eventId) ?: return@withContext false
            downloadFile(audioUrl, destAudioFile)
        } catch (_: Exception) {
            false
        }
    }

    private fun uploadAudioSample(sampleFile: File): String? {
        val boundary = "----SomniaBoundary${UUID.randomUUID()}"
        val url = URL("$baseUrl/gradio_api/upload")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 30_000
            readTimeout = 60_000
            doOutput = true
            requestMethod = "POST"
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        }
        conn.outputStream.use { out ->
            val header = buildString {
                append("--$boundary\r\n")
                append("Content-Disposition: form-data; name=\"files\"; filename=\"${sampleFile.name}\"\r\n")
                append("Content-Type: audio/mp4\r\n\r\n")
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
        refText: String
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
            put(32)
            put(2.0)
            put(true)
            put(1.0)
            put(JSONObject.NULL)
            put(true)
            put(true)
        }
        return postGradioCall("_clone_fn", JSONObject().put("data", dataArr))
    }

    private fun startDesignCall(storyText: String, langName: String): String? {
        val dataArr = JSONArray().apply {
            put(storyText)
            put(langName)
            put(32)
            put(2.0)
            put(true)
            put(1.0)
            put(JSONObject.NULL)
            put(true)
            put(true)
            put("Auto")
            put("Auto")
            put("Auto")
            put("Auto")
            put("Auto")
            put("Auto")
        }
        return postGradioCall("_design_fn", JSONObject().put("data", dataArr))
    }

    private fun postGradioCall(endpoint: String, payload: JSONObject): String? {
        val url = URL("$baseUrl/gradio_api/call/$endpoint")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 30_000
            readTimeout = 60_000
            doOutput = true
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json")
        }
        conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        if (conn.responseCode !in 200..299) return null
        val resp = conn.inputStream.bufferedReader().use { it.readText() }
        return JSONObject(resp).optString("event_id").ifEmpty { null }
    }

    private fun awaitGradioResultUrl(endpoint: String, eventId: String): String? {
        val url = URL("$baseUrl/gradio_api/call/$endpoint/$eventId")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 30_000
            readTimeout = 180_000
            requestMethod = "GET"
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
