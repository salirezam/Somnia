package com.salirezam.somnia.network.providers

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.salirezam.somnia.graphics.BitmapBorderTrimmer
import com.salirezam.somnia.graphics.ProceduralCartoonCoverRenderer
import com.salirezam.somnia.model.CoverEngine
import com.salirezam.somnia.model.IllustrationMotif
import com.salirezam.somnia.network.CancellationToken
import com.salirezam.somnia.network.CoverArtProvider
import com.salirezam.somnia.network.CoverArtRequest
import com.salirezam.somnia.network.GeneratedCoverArt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object CoverPromptBuilder {

    fun describeParagraphVisuals(
        storyTitle: String,
        paragraphText: String,
        sceneIndex: Int,
        totalScenes: Int,
        baseMotif: IllustrationMotif
    ): String {
        val combined = "$storyTitle $paragraphText".lowercase()
        val pLower = paragraphText.lowercase()
        val heroDesc = when {
            combined.contains("زنبور") || combined.contains("عسل") || combined.contains("کندو") || combined.contains("bee") ->
                "a curious little storybook child and a friendly tiny golden honeybee"
            combined.contains("خرگوش") || combined.contains("bunny") || combined.contains("rabbit") ->
                "an adorable cream-white little bunny with long soft ears"
            combined.contains("خرس") || combined.contains("bear") ->
                "a cozy little brown bear cub wearing a warm knitted scarf"
            combined.contains("جغد") || combined.contains("owl") ->
                "a gentle silver-feathered baby owl holding a tiny golden lantern"
            combined.contains("روباه") || combined.contains("fox") ->
                "a cute little woodland fox with a fluffy white-tipped tail"
            combined.contains("گربه") || combined.contains("cat") || combined.contains("پیشی") ->
                "a fluffy little sleepy kitten with warm golden eyes"
            combined.contains("پرنده") || combined.contains("گنجشک") || combined.contains("bird") ->
                "a tiny warm-feathered little songbird"
            else -> when (baseMotif) {
                IllustrationMotif.SILVER_BUNNY -> "an adorable cream-white little bunny with long soft ears"
                IllustrationMotif.MOON_BEAR -> "a cozy little brown bear cub wearing a warm knitted scarf"
                IllustrationMotif.STARLIGHT_OWL -> "a gentle silver-feathered baby owl with a golden lantern"
                IllustrationMotif.SLEEPING_FOX -> "a cute little woodland fox with a fluffy white-tipped tail"
            }
        }

        val cues = mutableListOf<String>()
        if (pLower.contains("کندو") || pLower.contains("موم") || pLower.contains("hive")) cues.add("inside a warm glowing golden honeycomb beehive")
        if (pLower.contains("عسل") || pLower.contains("کاسه") || pLower.contains("honey")) cues.add("small bowls of shimmering golden honey under a big green leaf")
        if (pLower.contains("تمشک") || pLower.contains("بوته") || pLower.contains("berry")) cues.add("sunlit wild raspberry bushes with ripe red berries")
        if (pLower.contains("خرس") || pLower.contains("پنجه") || pLower.contains("bear")) cues.add("a big gentle brown bear beside an old forest tree")
        if (pLower.contains("ملکه") || pLower.contains("queen")) cues.add("a graceful queen bee surrounded by tiny worker bees")
        if (pLower.contains("پرواز") || pLower.contains("بال") || pLower.contains("fly")) cues.add("flying gently through the air over a sunlit enchanted forest")
        if (pLower.contains("جویبار") || pLower.contains("آب") || pLower.contains("رود") || pLower.contains("brook") || pLower.contains("stream")) cues.add("beside a shimmering silver forest brook")
        if (pLower.contains("ستاره") || pLower.contains("ماه") || pLower.contains("آسمان") || pLower.contains("star") || pLower.contains("moon")) cues.add("under a deep twilight sky filled with glowing silver stars and crescent moon")
        if (pLower.contains("کرم") || pLower.contains("فانوس") || pLower.contains("firefl") || pLower.contains("lantern")) cues.add("surrounded by warm glowing golden fireflies and soft lantern light")
        if (pLower.contains("جنگل") || pLower.contains("درخت") || pLower.contains("forest") || pLower.contains("tree")) cues.add("in a lush magical woodland among mossy old trees")
        if (pLower.contains("خواب") || pLower.contains("لالایی") || pLower.contains("شب") || pLower.contains("sleep") || pLower.contains("nest")) cues.add("cozy peaceful sleepy atmosphere in a soft warm nest")
        if (pLower.contains("ابر") || pLower.contains("cloud")) cues.add("floating softly on fluffy twilight clouds")

        val sceneSetting = if (cues.isNotEmpty()) {
            cues.distinct().take(3).joinToString(", ")
        } else {
            val progress = if (totalScenes > 1) sceneIndex.toFloat() / (totalScenes - 1).toFloat() else 0f
            when {
                sceneIndex == 0 -> "peaceful opening moment in an enchanting twilight woodland"
                progress >= 0.85f -> "peaceful sleepy bedtime finale under twinkling stars and crescent moon"
                else -> "magical storybook moment in a warm glowing forest meadow"
            }
        }
        val cleanSnippet = paragraphText.replace(Regex("[\\u064B-\\u065F\\u0670]"), "").replace("\n", " ").trim().take(120)
        return "Full-bleed edge-to-edge children's bedtime storybook illustration filling the entire canvas with zero white borders, no frame, no margins, no text, no letters. " +
            "Soft Pixar and Studio Ghibli watercolor gouache style, rich cinematic warm lighting. " +
            "Scene ${sceneIndex + 1} of $totalScenes featuring $heroDesc, $sceneSetting. Story moment: $cleanSnippet"
    }

    fun buildGeminiStoryGridPrompt(
        storyTitle: String,
        storyText: String,
        baseMotif: IllustrationMotif = IllustrationMotif.SLEEPING_FOX
    ): String {
        val cleanSnippet = storyText.replace(Regex("[\\u064B-\\u065F\\u0670]"), "")
            .replace("\n", " ")
            .trim()
            .take(500)
        return "Create a single square 2x2 four-panel storybook illustration grid (4 equal panels, seamless full-bleed with NO white borders, NO white margins, NO frames, strictly zero text, no letters, no speech bubbles) " +
            "in a warm, cozy Pixar / Studio Ghibli bedtime watercolor & gouache children's book art style. " +
            "All 4 panels must feature the exact same consistent main character(s) from the story \"$storyTitle\" across 4 sequential bedtime scenes: " +
            "Top-Left (Scene 1): Opening twilight introduction; " +
            "Top-Right (Scene 2): Gentle magical journey under starry sky; " +
            "Bottom-Left (Scene 3): Heartwarming glowing climax with fireflies or moonlight; " +
            "Bottom-Right (Scene 4): Peaceful sleepy ending tucked in under crescent moon. " +
            "Story excerpt for character & setting inspiration: $cleanSnippet"
    }
}

class CloudflareFluxCoverProvider : CoverArtProvider {
    override suspend fun generateScenes(request: CoverArtRequest): Result<GeneratedCoverArt> = withContext(Dispatchers.IO) {
        val cleanAcc = request.cloudflareAccountId.trim()
        val cleanTok = request.cloudflareApiToken.trim()
        if (cleanAcc.isEmpty() || cleanTok.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Cloudflare Account ID and API Token are required"))
        }
        val generated = mutableListOf<File>()
        var lastError: Throwable? = null
        for (i in request.scenes.indices) {
            if (request.cancellationToken?.isCancelled == true) {
                return@withContext Result.failure(IllegalStateException("Cancelled"))
            }
            val destFile = request.destFiles.getOrNull(i) ?: break
            val prompt = CoverPromptBuilder.describeParagraphVisuals(
                request.storyTitle, request.scenes[i].excerpt, i, request.scenes.size, request.baseMotif
            )
            val bytesRes = callCloudflareFluxApi(prompt, cleanAcc, cleanTok, request.cancellationToken)
            bytesRes.onSuccess { imageBytes ->
                val bmp = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
                if (bmp != null) {
                    try {
                        if (BitmapBorderTrimmer.saveBorderlessJpeg(bmp, destFile, isGridPanel = false)) {
                            generated.add(destFile)
                        }
                    } finally {
                        bmp.recycle()
                    }
                }
            }.onFailure { err -> lastError = err }
            request.onProgress?.invoke(i + 1, request.scenes.size)
        }
        if (generated.isNotEmpty()) {
            Result.success(GeneratedCoverArt(generated, CoverEngine.CLOUDFLARE_FLUX, generated.size))
        } else {
            Result.failure(lastError ?: IllegalStateException("Cloudflare FLUX generated 0 scenes"))
        }
    }

    internal fun generateSingle(
        prompt: String,
        destFile: File,
        accountId: String,
        apiToken: String,
        cancelToken: CancellationToken? = null
    ): Result<File> {
        val cleanAcc = accountId.trim()
        val cleanTok = apiToken.trim()
        if (cleanAcc.isEmpty() || cleanTok.isEmpty()) {
            return Result.failure(IllegalArgumentException("Cloudflare Account ID and API Token are required"))
        }
        val styled = "Full-bleed edge-to-edge children's bedtime storybook illustration filling the entire frame, no white borders, no margins, soft Pixar and Studio Ghibli watercolor gouache lighting, strictly no text, no letters: $prompt"
        val imageBytes = callCloudflareFluxApi(styled, cleanAcc, cleanTok, cancelToken).getOrElse {
            return Result.failure(it)
        }
        val bmp = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
            ?: return Result.failure(IllegalStateException("Failed to decode Cloudflare image"))
        return try {
            if (BitmapBorderTrimmer.saveBorderlessJpeg(bmp, destFile, isGridPanel = false)) {
                Result.success(destFile)
            } else {
                Result.failure(IllegalStateException("Failed to save Cloudflare image"))
            }
        } finally {
            bmp.recycle()
        }
    }

    private fun callCloudflareFluxApi(
        prompt: String,
        accountId: String,
        apiToken: String,
        cancelToken: CancellationToken?
    ): Result<ByteArray> {
        var conn: HttpURLConnection? = null
        return try {
            val endpoint = URL(
                "https://api.cloudflare.com/client/v4/accounts/${URLEncoder.encode(accountId, "UTF-8")}/ai/run/@cf/black-forest-labs/flux-1-schnell"
            )
            val body = JSONObject().apply {
                put("prompt", prompt)
                put("steps", 4)
            }
            conn = (endpoint.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = 60_000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $apiToken")
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            cancelToken?.registerConnection(conn)
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val contentType = conn.contentType.orEmpty().lowercase()
            if (code !in 200..299) {
                val errText = conn.errorStream?.use {
                    BufferedReader(InputStreamReader(it, Charsets.UTF_8)).readText()
                }.orEmpty()
                val parsedErr = runCatching {
                    JSONObject(errText).optJSONArray("errors")?.optJSONObject(0)?.optString("message")
                }.getOrNull()
                return Result.failure(IllegalStateException("Cloudflare HTTP $code: ${parsedErr ?: errText.take(140)}"))
            }

            if (contentType.startsWith("image/")) {
                val raw = conn.inputStream.use { it.readBytes() }
                if (raw.size > 1024) return Result.success(raw)
            } else {
                val respText = conn.inputStream.use {
                    BufferedReader(InputStreamReader(it, Charsets.UTF_8)).readText()
                }
                val root = JSONObject(respText)
                val b64 = root.optJSONObject("result")?.optString("image", "")
                    ?: root.optString("image", "")
                if (b64.length > 200) {
                    val decoded = android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
                    if (decoded.size > 1024) return Result.success(decoded)
                }
            }
            Result.failure(IllegalStateException("Cloudflare returned unexpected response"))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.let { cancelToken?.unregisterConnection(it) }
            runCatching { conn?.disconnect() }
        }
    }
}

class HfFluxCoverProvider : CoverArtProvider {
    override suspend fun generateScenes(request: CoverArtRequest): Result<GeneratedCoverArt> = withContext(Dispatchers.IO) {
        val generated = mutableListOf<File>()
        var lastError: Throwable? = null
        var offset = 0
        while (offset < request.scenes.size) {
            if (request.cancellationToken?.isCancelled == true) {
                return@withContext Result.failure(IllegalStateException("Cancelled"))
            }
            val batchEnd = minOf(offset + 4, request.scenes.size)
            val batchScenes = request.scenes.subList(offset, batchEnd)
            val batchFiles = request.destFiles.subList(offset, batchEnd)
            if (batchScenes.size == 1) {
                val prompt = CoverPromptBuilder.describeParagraphVisuals(
                    request.storyTitle, batchScenes[0].excerpt, offset, request.scenes.size, request.baseMotif
                )
                generateSingle(prompt, batchFiles[0], request.variationSeed + offset * 37, request.cancellationToken)
                    .onSuccess { generated.add(it) }
                    .onFailure { lastError = it }
            } else {
                val panelPrompts = batchScenes.mapIndexed { idx, sc ->
                    val pos = listOf("top-left", "top-right", "bottom-left", "bottom-right")[idx]
                    val snippet = sc.excerpt.replace(Regex("[\\u064B-\\u065F\\u0670]"), "").replace("\n", " ").trim().take(80)
                    "$pos panel: $snippet"
                }.joinToString("; ")
                val prompt = "Seamless edge-to-edge 2x2 square grid with ZERO white borders, ZERO white gutters, ZERO frames, ZERO text. " +
                    "Pixar and Studio Ghibli children's storybook watercolor gouache illustrations for \"${request.storyTitle}\": $panelPrompts."
                callPublicFluxSpaces(prompt, request.variationSeed + offset * 37, request.cancellationToken)
                    .onSuccess { imageBytes ->
                        val fullBmp = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
                        if (fullBmp != null) {
                            try {
                                val count = BitmapBorderTrimmer.splitGridBitmapIntoFiles(fullBmp, batchFiles)
                                generated.addAll(batchFiles.take(count))
                            } finally {
                                fullBmp.recycle()
                            }
                        }
                    }.onFailure { lastError = it }
            }
            offset = batchEnd
            request.onProgress?.invoke(offset, request.scenes.size)
        }
        if (generated.isNotEmpty()) {
            Result.success(GeneratedCoverArt(generated, CoverEngine.HF_FLUX_FREE, generated.size))
        } else {
            Result.failure(lastError ?: IllegalStateException("HF FLUX Spaces generated 0 scenes"))
        }
    }

    internal fun generateSingle(
        prompt: String,
        destFile: File,
        variationSeed: Int,
        cancelToken: CancellationToken? = null
    ): Result<File> {
        val styled = "Full-bleed edge-to-edge children's bedtime storybook illustration filling the entire frame, no white borders, no margins, soft Pixar and Studio Ghibli watercolor gouache lighting, strictly no text, no letters: $prompt"
        val imageBytes = callPublicFluxSpaces(styled, variationSeed, cancelToken).getOrElse {
            return Result.failure(it)
        }
        val bmp = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
            ?: return Result.failure(IllegalStateException("Failed to decode HF FLUX image"))
        return try {
            if (BitmapBorderTrimmer.saveBorderlessJpeg(bmp, destFile, isGridPanel = false)) {
                Result.success(destFile)
            } else {
                Result.failure(IllegalStateException("Failed to save HF FLUX image"))
            }
        } finally {
            bmp.recycle()
        }
    }

    private fun callPublicFluxSpaces(
        prompt: String,
        variationSeed: Int,
        cancelToken: CancellationToken?
    ): Result<ByteArray> {
        data class FluxSpaceSpec(val baseUrl: String, val hasGuidanceScale: Boolean, val steps: Int)
        val spaces = listOf(
            FluxSpaceSpec("https://black-forest-labs-flux-1-schnell.hf.space", false, 4),
            FluxSpaceSpec("https://evalstate-flux1-schnell.hf.space", false, 4),
            FluxSpaceSpec("https://multimodalart-flux-1-merged.hf.space", true, 8)
        )
        val seed = ((prompt.hashCode() and 0x7fffffff) + variationSeed).coerceAtLeast(1) % 2_000_000_000
        var lastError: Throwable? = null

        for (space in spaces) {
            if (cancelToken?.isCancelled == true) return Result.failure(IllegalStateException("Cancelled"))
            try {
                val dataArray = JSONArray().apply {
                    put(prompt)
                    put(seed)
                    put(false)
                    put(1024)
                    put(1024)
                    if (space.hasGuidanceScale) put(3.5)
                    put(space.steps)
                }
                val payload = JSONObject().put("data", dataArray).toString()

                val postConn = (URL("${space.baseUrl}/gradio_api/call/infer").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 20_000
                    readTimeout = 30_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("User-Agent", "Mozilla/5.0")
                }
                cancelToken?.registerConnection(postConn)
                try {
                    postConn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                    val postCode = postConn.responseCode
                    val postResp = (if (postCode in 200..299) postConn.inputStream else postConn.errorStream)?.use {
                        BufferedReader(InputStreamReader(it, Charsets.UTF_8)).readText()
                    }.orEmpty()
                    if (postCode !in 200..299) {
                        lastError = IllegalStateException("FLUX POST HTTP $postCode (${space.baseUrl.removePrefix("https://")})")
                        continue
                    }
                    val eventId = JSONObject(postResp).optString("event_id", "")
                    if (eventId.isBlank()) continue

                    val sseConn = (URL("${space.baseUrl}/gradio_api/call/infer/$eventId").openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 20_000
                        readTimeout = 90_000
                        setRequestProperty("Accept", "text/event-stream")
                        setRequestProperty("User-Agent", "Mozilla/5.0")
                    }
                    cancelToken?.registerConnection(sseConn)
                    var imageUrl: String? = null
                    try {
                        if (sseConn.responseCode !in 200..299) {
                            lastError = IllegalStateException("FLUX SSE HTTP ${sseConn.responseCode}")
                            continue
                        }
                        var currentEvent = ""
                        BufferedReader(InputStreamReader(sseConn.inputStream, Charsets.UTF_8)).use { reader ->
                            var line = reader.readLine()
                            while (line != null) {
                                when {
                                    line.startsWith("event:") -> currentEvent = line.removePrefix("event:").trim()
                                    line.startsWith("data:") -> {
                                        val dataStr = line.removePrefix("data:").trim()
                                        if (currentEvent == "error") {
                                            lastError = IllegalStateException("FLUX Space busy: ${dataStr.take(100)}")
                                            break
                                        }
                                        if (currentEvent == "complete" && dataStr.startsWith("[")) {
                                            val arr = JSONArray(dataStr)
                                            val first = arr.optJSONObject(0)
                                            val urlStr = first?.optString("url", "")
                                                ?.ifBlank {
                                                    val p = first.optString("path", "")
                                                    if (p.isNotBlank()) "${space.baseUrl}/gradio_api/file=$p" else ""
                                                }
                                            if (!urlStr.isNullOrBlank()) {
                                                imageUrl = urlStr
                                                break
                                            }
                                        }
                                    }
                                }
                                line = reader.readLine()
                            }
                        }
                    } finally {
                        cancelToken?.unregisterConnection(sseConn)
                        runCatching { sseConn.disconnect() }
                    }

                    val targetUrl = imageUrl ?: continue
                    val imgConn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 20_000
                        readTimeout = 45_000
                        setRequestProperty("User-Agent", "Mozilla/5.0")
                    }
                    cancelToken?.registerConnection(imgConn)
                    try {
                        if (imgConn.responseCode in 200..299) {
                            val bytes = imgConn.inputStream.use { it.readBytes() }
                            if (bytes.size > 2048) return Result.success(bytes)
                        }
                    } finally {
                        cancelToken?.unregisterConnection(imgConn)
                        runCatching { imgConn.disconnect() }
                    }
                } finally {
                    cancelToken?.unregisterConnection(postConn)
                    runCatching { postConn.disconnect() }
                }
            } catch (e: Exception) {
                lastError = e
            }
        }
        return Result.failure(lastError ?: IllegalStateException("All public FLUX Spaces failed"))
    }
}

class GeminiCoverProvider : CoverArtProvider {
    override suspend fun generateScenes(request: CoverArtRequest): Result<GeneratedCoverArt> = withContext(Dispatchers.IO) {
        val cleanKey = request.geminiApiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Gemini API key is empty"))
        }
        val generated = mutableListOf<File>()
        var lastError: Throwable? = null
        var offset = 0
        while (offset < request.scenes.size) {
            if (request.cancellationToken?.isCancelled == true) {
                return@withContext Result.failure(IllegalStateException("Cancelled"))
            }
            val batchEnd = minOf(offset + 4, request.scenes.size)
            val batchScenes = request.scenes.subList(offset, batchEnd)
            val batchFiles = request.destFiles.subList(offset, batchEnd)
            if (batchScenes.size == 1) {
                val prompt = CoverPromptBuilder.describeParagraphVisuals(
                    request.storyTitle, batchScenes[0].excerpt, offset, request.scenes.size, request.baseMotif
                )
                generateSingle(prompt, batchFiles[0], cleanKey, request.cancellationToken)
                    .onSuccess { generated.add(it) }
                    .onFailure { lastError = it }
            } else {
                val panelPrompts = batchScenes.mapIndexed { idx, sc ->
                    val pos = listOf("top-left", "top-right", "bottom-left", "bottom-right")[idx]
                    val snippet = sc.excerpt.replace(Regex("[\\u064B-\\u065F\\u0670]"), "").replace("\n", " ").trim().take(90)
                    "$pos panel: $snippet"
                }.joinToString("; ")
                val prompt = "Seamless full-bleed 2x2 square grid with ZERO white borders, ZERO gutters, ZERO frames, ZERO text. " +
                    "Warm cozy children's bedtime storybook watercolor gouache illustrations for \"${request.storyTitle}\": $panelPrompts."
                callGeminiImageApi(prompt, cleanKey, request.cancellationToken)
                    .onSuccess { imageBytes ->
                        val fullBmp = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
                        if (fullBmp != null) {
                            try {
                                val count = BitmapBorderTrimmer.splitGridBitmapIntoFiles(fullBmp, batchFiles)
                                generated.addAll(batchFiles.take(count))
                            } finally {
                                fullBmp.recycle()
                            }
                        }
                    }.onFailure { lastError = it }
            }
            offset = batchEnd
            request.onProgress?.invoke(offset, request.scenes.size)
        }
        if (generated.isNotEmpty()) {
            Result.success(GeneratedCoverArt(generated, CoverEngine.GEMINI_IMAGE, generated.size))
        } else {
            Result.failure(lastError ?: IllegalStateException("Gemini Image generated 0 scenes"))
        }
    }

    internal fun generateSingle(
        prompt: String,
        destFile: File,
        geminiApiKey: String,
        cancelToken: CancellationToken? = null
    ): Result<File> {
        val cleanKey = geminiApiKey.trim()
        if (cleanKey.isEmpty()) {
            return Result.failure(IllegalArgumentException("Gemini API key is empty"))
        }
        val styledPrompt = "Full-bleed edge-to-edge warm cozy children's bedtime storybook illustration, no white borders, no frames, soft painterly gouache & watercolor lighting, no text, no letters: $prompt"
        val imageBytes = callGeminiImageApi(styledPrompt, cleanKey, cancelToken).getOrElse {
            return Result.failure(it)
        }
        val bmp = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
            ?: return Result.failure(IllegalStateException("Failed to decode Gemini image"))
        return try {
            if (BitmapBorderTrimmer.saveBorderlessJpeg(bmp, destFile, isGridPanel = false)) {
                Result.success(destFile)
            } else {
                Result.failure(IllegalStateException("Failed to save Gemini image"))
            }
        } finally {
            bmp.recycle()
        }
    }

    private fun discoverGeminiImageModels(apiKey: String): List<String> {
        return try {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models?pageSize=100")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("x-goog-api-key", apiKey.trim())
            }
            if (conn.responseCode !in 200..299) return emptyList()
            val text = conn.inputStream.use { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).readText() }
            val arr = JSONObject(text).optJSONArray("models") ?: return emptyList()
            val found = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val m = arr.optJSONObject(i) ?: continue
                val rawName = m.optString("name", "").removePrefix("models/")
                val methods = m.optJSONArray("supportedGenerationMethods")
                var supportsGenerateContent = false
                if (methods != null) {
                    for (j in 0 until methods.length()) {
                        if (methods.optString(j) == "generateContent") {
                            supportsGenerateContent = true
                            break
                        }
                    }
                }
                if (supportsGenerateContent && rawName.contains("image", ignoreCase = true)) {
                    found.add(rawName)
                }
            }
            found.sortedByDescending { name ->
                var score = 0
                if (name.contains("3.1")) score += 40
                else if (name.contains("3.0") || name.contains("3-")) score += 30
                else if (name.contains("2.5")) score += 20
                if (name.contains("flash")) score += 10
                if (!name.contains("exp") && !name.contains("preview")) score += 5
                score
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun callGeminiImageApi(
        prompt: String,
        apiKey: String,
        cancelToken: CancellationToken?
    ): Result<ByteArray> {
        val discovered = discoverGeminiImageModels(apiKey)
        val fallbackModels = listOf(
            "gemini-3.1-flash-image",
            "gemini-3.1-flash-lite-image",
            "gemini-3.1-flash-image-preview",
            "gemini-2.5-flash-image"
        )
        val models = (discovered + fallbackModels).distinct()
        var lastError: Throwable? = null
        for (model in models) {
            if (cancelToken?.isCancelled == true) return Result.failure(IllegalStateException("Cancelled"))
            var conn: HttpURLConnection? = null
            try {
                val endpoint = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
                val body = JSONObject().apply {
                    put(
                        "contents",
                        JSONArray().put(
                            JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                        )
                    )
                    put(
                        "generationConfig",
                        JSONObject().put("responseModalities", JSONArray().put("IMAGE").put("TEXT"))
                    )
                }
                conn = (endpoint.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 25_000
                    readTimeout = 75_000
                    doOutput = true
                    setRequestProperty("x-goog-api-key", apiKey.trim())
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                }
                cancelToken?.registerConnection(conn)
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

                val code = conn.responseCode
                val rawResp = (if (code in 200..299) conn.inputStream else conn.errorStream)?.use {
                    BufferedReader(InputStreamReader(it, Charsets.UTF_8)).readText()
                }.orEmpty()
                if (code !in 200..299) {
                    val errMsg = runCatching {
                        JSONObject(rawResp).optJSONObject("error")?.optString("message")
                    }.getOrNull()
                    lastError = IllegalStateException("HTTP $code ($model): ${errMsg ?: rawResp.take(140)}")
                    continue
                }

                val root = JSONObject(rawResp)
                val candidates = root.optJSONArray("candidates") ?: continue
                for (cIdx in 0 until candidates.length()) {
                    val parts = candidates.optJSONObject(cIdx)
                        ?.optJSONObject("content")
                        ?.optJSONArray("parts") ?: continue
                    for (pIdx in 0 until parts.length()) {
                        val part = parts.optJSONObject(pIdx) ?: continue
                        val inlineData = part.optJSONObject("inlineData")
                            ?: part.optJSONObject("inline_data")
                            ?: continue
                        val b64 = inlineData.optString("data", "")
                        if (b64.length > 200) {
                            val decoded = android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
                            if (decoded.size > 1024) return Result.success(decoded)
                        }
                    }
                }
            } catch (e: Exception) {
                lastError = e
            } finally {
                conn?.let { cancelToken?.unregisterConnection(it) }
                runCatching { conn?.disconnect() }
            }
        }
        return Result.failure(lastError ?: IllegalStateException("Gemini Image API returned no image"))
    }
}

class PollinationsCoverProvider : CoverArtProvider {
    override suspend fun generateScenes(request: CoverArtRequest): Result<GeneratedCoverArt> = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val characterDesc = when (request.baseMotif) {
                IllustrationMotif.SILVER_BUNNY -> "cute little white bunny with long soft ears"
                IllustrationMotif.MOON_BEAR -> "cute little brown bear cub wearing a warm knitted scarf"
                IllustrationMotif.STARLIGHT_OWL -> "wise gentle silver-feathered owl with a tiny golden lantern"
                IllustrationMotif.SLEEPING_FOX -> "cute little russet woodland fox with a fluffy white-tipped tail"
            }
            val gridPrompt =
                "2x2 four-panel grid of cozy 2D children bedtime storybook cartoon illustrations featuring a $characterDesc " +
                    "in 4 distinct sequential scenes: " +
                    "top-left panel sitting by a silver brook at warm sunset dusk, " +
                    "top-right panel floating on a fluffy cloud under starry night constellations, " +
                    "bottom-left panel surrounded by glowing golden fireflies in an enchanted forest, " +
                    "bottom-right panel curled up fast asleep in a cozy mossy nest under a golden crescent moon, " +
                    "soft watercolor and colored pencil texture, no text, no letters"

            val encoded = URLEncoder.encode(gridPrompt, "UTF-8")
            val seed = ((gridPrompt.hashCode() and 0x7fffffff) + request.variationSeed).coerceAtLeast(1)
            val url = URL("https://image.pollinations.ai/prompt/$encoded?width=1024&height=1024&nologo=true&seed=$seed")
            conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 25_000
                readTimeout = 45_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            request.cancellationToken?.registerConnection(conn)
            if (conn.responseCode !in 200..299) {
                return@withContext Result.failure(IllegalStateException("Pollinations HTTP ${conn.responseCode}"))
            }
            val bytes = conn.inputStream.use { it.readBytes() }
            if (bytes.size <= 2048) {
                return@withContext Result.failure(IllegalStateException("Pollinations returned empty image"))
            }

            val fullBmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: return@withContext Result.failure(IllegalStateException("Failed to decode Pollinations bitmap"))
            val halfW = (fullBmp.width / 2).coerceAtLeast(1)
            val halfH = (fullBmp.height / 2).coerceAtLeast(1)
            val insetX = (halfW * 0.015f).toInt()
            val insetY = (halfH * 0.015f).toInt()
            val cropW = (halfW - insetX * 2).coerceAtLeast(1)
            val cropH = (halfH - insetY * 2).coerceAtLeast(1)
            val coords = listOf(
                Pair(insetX, insetY),
                Pair(halfW + insetX, insetY),
                Pair(insetX, halfH + insetY),
                Pair(halfW + insetX, halfH + insetY)
            )

            val generated = mutableListOf<File>()
            try {
                request.destFiles.take(request.scenes.size).forEachIndexed { idx, file ->
                    val (qx, qy) = coords[idx % coords.size]
                    val panelBmp = Bitmap.createBitmap(fullBmp, qx, qy, cropW, cropH)
                    try {
                        FileOutputStream(file).use { out ->
                            panelBmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
                            out.flush()
                        }
                    } finally {
                        panelBmp.recycle()
                    }
                    if (file.exists() && file.length() > 512) {
                        generated.add(file)
                    }
                }
            } finally {
                fullBmp.recycle()
            }
            request.onProgress?.invoke(generated.size, request.scenes.size)
            if (generated.isNotEmpty()) {
                Result.success(GeneratedCoverArt(generated, CoverEngine.POLLINATIONS_AI, generated.size))
            } else {
                Result.failure(IllegalStateException("Pollinations saved 0 panels"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.let { request.cancellationToken?.unregisterConnection(it) }
            runCatching { conn?.disconnect() }
        }
    }

    internal fun generateSingle(
        prompt: String,
        destFile: File,
        variationSeed: Int,
        cancelToken: CancellationToken? = null
    ): Result<File> {
        var conn: HttpURLConnection? = null
        return try {
            val encoded = URLEncoder.encode(prompt, "UTF-8")
            val seed = ((prompt.hashCode() and 0x7fffffff) + variationSeed).coerceAtLeast(1)
            val url = URL("https://image.pollinations.ai/prompt/$encoded?width=768&height=768&nologo=true&seed=$seed")
            conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 35_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            cancelToken?.registerConnection(conn)
            if (conn.responseCode in 200..299) {
                conn.inputStream.use { input ->
                    destFile.outputStream().use { output -> input.copyTo(output) }
                }
                if (destFile.exists() && destFile.length() > 1024) {
                    Result.success(destFile)
                } else {
                    Result.failure(IllegalStateException("Pollinations cover file too small"))
                }
            } else {
                Result.failure(IllegalStateException("Pollinations HTTP ${conn.responseCode}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.let { cancelToken?.unregisterConnection(it) }
            runCatching { conn?.disconnect() }
        }
    }
}

class ProceduralCartoonCoverProvider : CoverArtProvider {
    override suspend fun generateScenes(request: CoverArtRequest): Result<GeneratedCoverArt> = withContext(Dispatchers.IO) {
        val generated = mutableListOf<File>()
        request.scenes.forEachIndexed { idx, scene ->
            val destFile = request.destFiles.getOrNull(idx) ?: return@forEachIndexed
            val ok = ProceduralCartoonCoverRenderer.render(
                prompt = scene.prompt,
                motif = scene.motif,
                sceneIndex = idx,
                totalScenes = request.scenes.size,
                variationSeed = request.variationSeed + idx * 37,
                destFile = destFile
            )
            if (ok) generated.add(destFile)
            request.onProgress?.invoke(idx + 1, request.scenes.size)
        }
        if (generated.isNotEmpty()) {
            Result.success(GeneratedCoverArt(generated, CoverEngine.SOMNIA_CARTOON, generated.size))
        } else {
            Result.failure(IllegalStateException("Procedural renderer generated 0 scenes"))
        }
    }
}

class CoverArtProviderRegistry(
    private val providers: Map<CoverEngine, CoverArtProvider> = mapOf(
        CoverEngine.CLOUDFLARE_FLUX to CloudflareFluxCoverProvider(),
        CoverEngine.HF_FLUX_FREE to HfFluxCoverProvider(),
        CoverEngine.GEMINI_IMAGE to GeminiCoverProvider(),
        CoverEngine.POLLINATIONS_AI to PollinationsCoverProvider(),
        CoverEngine.SOMNIA_CARTOON to ProceduralCartoonCoverProvider()
    )
) {
    fun providerFor(engine: CoverEngine): CoverArtProvider =
        providers[engine] ?: providers.getValue(CoverEngine.SOMNIA_CARTOON)
}
