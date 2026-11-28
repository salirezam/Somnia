package com.salirezam.somnia.network

import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import android.media.MediaMetadataRetriever
import com.salirezam.somnia.model.CoverEngine
import com.salirezam.somnia.model.IllustrationMotif
import com.salirezam.somnia.model.StoryLanguage
import com.salirezam.somnia.model.StoryScene
import com.salirezam.somnia.model.VoiceEngine
import com.salirezam.somnia.model.estimateSpokenDurationUnits
import com.salirezam.somnia.model.normalizeSyncText
import com.salirezam.somnia.model.writeAudioSyncSidecar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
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

class CancellationToken {
    @Volatile
    var isCancelled: Boolean = false
        private set

    @Volatile
    private var activeConn: HttpURLConnection? = null

    fun registerConnection(conn: HttpURLConnection) {
        synchronized(this) {
            if (isCancelled) {
                runCatching { conn.disconnect() }
                return
            }
            activeConn = conn
        }
    }

    fun unregisterConnection(conn: HttpURLConnection) {
        synchronized(this) {
            if (activeConn == conn) {
                activeConn = null
            }
        }
    }

    fun cancel() {
        synchronized(this) {
            isCancelled = true
            val conn = activeConn
            activeConn = null
            runCatching { conn?.disconnect() }
        }
    }
}

class SomniaCloudGenerator(
    private val baseUrl: String = DEFAULT_OMNIVOICE_SPACE_URL
) {
    @Volatile
    var lastCoverErrorDetail: String? = null
        private set

    @Volatile
    var lastRaaviErrorDetail: String? = null
        private set

    suspend fun generateAllSceneCovers(
        scenes: List<StoryScene>,
        destFiles: List<File>,
        baseMotif: IllustrationMotif,
        variationSeed: Int = 0,
        engine: CoverEngine = CoverEngine.SOMNIA_CARTOON,
        storyTitle: String = "",
        storyText: String = "",
        geminiApiKey: String = "",
        cloudflareAccountId: String = "",
        cloudflareApiToken: String = "",
        onProgress: ((completed: Int, total: Int) -> Unit)? = null
    ): Int = withContext(Dispatchers.IO) {
        lastCoverErrorDetail = null
        if (scenes.isEmpty() || destFiles.size < scenes.size) return@withContext 0
        onProgress?.invoke(0, scenes.size)
        when (engine) {
            CoverEngine.CLOUDFLARE_FLUX -> {
                tryCloudflareFluxParagraphScenes(
                    storyTitle = storyTitle,
                    scenes = scenes,
                    baseMotif = baseMotif,
                    destFiles = destFiles.take(scenes.size),
                    accountId = cloudflareAccountId,
                    apiToken = cloudflareApiToken,
                    onProgress = onProgress
                )
            }
            CoverEngine.HF_FLUX_FREE -> {
                tryHfFluxParagraphScenes(
                    storyTitle = storyTitle,
                    scenes = scenes,
                    baseMotif = baseMotif,
                    destFiles = destFiles.take(scenes.size),
                    variationSeed = variationSeed,
                    onProgress = onProgress
                )
            }
            CoverEngine.GEMINI_IMAGE -> {
                tryGeminiParagraphScenes(
                    storyTitle = storyTitle,
                    scenes = scenes,
                    baseMotif = baseMotif,
                    destFiles = destFiles.take(scenes.size),
                    geminiApiKey = geminiApiKey,
                    onProgress = onProgress
                )
            }
            CoverEngine.SOMNIA_CARTOON -> {
                var count = 0
                scenes.forEachIndexed { idx, scene ->
                    val ok = renderStorybookCartoonBitmap(
                        prompt = scene.prompt,
                        motif = scene.motif,
                        sceneIndex = idx,
                        totalScenes = scenes.size,
                        variationSeed = variationSeed + idx * 37,
                        destFile = destFiles[idx]
                    )
                    if (ok) count += 1
                    onProgress?.invoke(idx + 1, scenes.size)
                }
                count
            }
            CoverEngine.POLLINATIONS_AI -> {
                tryPollinationsFourPanelGrid(
                    baseMotif = baseMotif,
                    destFiles = destFiles.take(scenes.size),
                    variationSeed = variationSeed
                )
            }
        }
    }

    suspend fun generateCoverImage(
        prompt: String,
        destFile: File,
        variationSeed: Int = 0,
        motif: IllustrationMotif = IllustrationMotif.SLEEPING_FOX,
        sceneIndex: Int = 0,
        totalScenes: Int = 4,
        engine: CoverEngine = CoverEngine.SOMNIA_CARTOON,
        geminiApiKey: String = "",
        cloudflareAccountId: String = "",
        cloudflareApiToken: String = ""
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            when (engine) {
                CoverEngine.CLOUDFLARE_FLUX -> tryCloudflareFluxSingleCover(
                    prompt = prompt,
                    destFile = destFile,
                    accountId = cloudflareAccountId,
                    apiToken = cloudflareApiToken
                )
                CoverEngine.HF_FLUX_FREE -> tryHfFluxSingleCover(
                    prompt = prompt,
                    destFile = destFile,
                    variationSeed = variationSeed + sceneIndex * 101
                )
                CoverEngine.GEMINI_IMAGE -> tryGeminiSingleCover(
                    prompt = prompt,
                    destFile = destFile,
                    geminiApiKey = geminiApiKey
                )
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

    /**
     * Detects and trims white, light-cream, or uniform solid borders/gutters from generated images
     * so every cover renders full-bleed edge-to-edge with no white frame.
     */
    private fun trimUniformOrLightBorder(src: Bitmap, isGridPanel: Boolean = false): Bitmap {
        val w = src.width
        val h = src.height
        if (w < 64 || h < 64) return src

        fun isLightOrWhite(px: Int): Boolean {
            val r = Color.red(px)
            val g = Color.green(px)
            val b = Color.blue(px)
            val maxC = maxOf(r, maxOf(g, b))
            val minC = minOf(r, minOf(g, b))
            return minC >= 218 && (maxC - minC) <= 28
        }

        fun isNearColor(px: Int, refR: Int, refG: Int, refB: Int): Boolean {
            return kotlin.math.abs(Color.red(px) - refR) <= 18 &&
                kotlin.math.abs(Color.green(px) - refG) <= 18 &&
                kotlin.math.abs(Color.blue(px) - refB) <= 18
        }

        fun isBorderRow(y: Int): Boolean {
            val samples = 24
            val refPx = src.getPixel(w / 2, y)
            val refR = Color.red(refPx)
            val refG = Color.green(refPx)
            val refB = Color.blue(refPx)
            var lightCount = 0
            var uniformCount = 0
            for (s in 0 until samples) {
                val x = ((s + 0.5f) * w / samples).toInt().coerceIn(0, w - 1)
                val px = src.getPixel(x, y)
                if (isLightOrWhite(px)) lightCount++
                if (isNearColor(px, refR, refG, refB)) uniformCount++
            }
            return lightCount >= (samples * 0.78f) || uniformCount >= (samples * 0.88f)
        }

        fun isBorderCol(x: Int): Boolean {
            val samples = 24
            val refPx = src.getPixel(x, h / 2)
            val refR = Color.red(refPx)
            val refG = Color.green(refPx)
            val refB = Color.blue(refPx)
            var lightCount = 0
            var uniformCount = 0
            for (s in 0 until samples) {
                val y = ((s + 0.5f) * h / samples).toInt().coerceIn(0, h - 1)
                val px = src.getPixel(x, y)
                if (isLightOrWhite(px)) lightCount++
                if (isNearColor(px, refR, refG, refB)) uniformCount++
            }
            return lightCount >= (samples * 0.78f) || uniformCount >= (samples * 0.88f)
        }

        val maxTrimY = (h * 0.18f).toInt()
        val maxTrimX = (w * 0.18f).toInt()

        var top = 0
        while (top < maxTrimY && isBorderRow(top)) top++
        var bottom = h - 1
        while (bottom > h - 1 - maxTrimY && isBorderRow(bottom)) bottom--
        var left = 0
        while (left < maxTrimX && isBorderCol(left)) left++
        var right = w - 1
        while (right > w - 1 - maxTrimX && isBorderCol(right)) right--

        // Extra safety shave to eliminate anti-aliased white/gutter halos
        val shaveY = if (top > 0 || isGridPanel) maxOf(4, (h * 0.025f).toInt()) else 0
        val shaveBottom = if (bottom < h - 1 || isGridPanel) maxOf(4, (h * 0.025f).toInt()) else 0
        val shaveX = if (left > 0 || isGridPanel) maxOf(4, (w * 0.025f).toInt()) else 0
        val shaveRight = if (right < w - 1 || isGridPanel) maxOf(4, (w * 0.025f).toInt()) else 0

        top = (top + shaveY).coerceAtMost(maxTrimY)
        bottom = (bottom - shaveBottom).coerceAtLeast(h - 1 - maxTrimY)
        left = (left + shaveX).coerceAtMost(maxTrimX)
        right = (right - shaveRight).coerceAtLeast(w - 1 - maxTrimX)

        val newW = (right - left + 1).coerceAtLeast(32)
        val newH = (bottom - top + 1).coerceAtLeast(32)
        if (left == 0 && top == 0 && newW == w && newH == h) return src
        return Bitmap.createBitmap(src, left, top, newW, newH)
    }

    private fun saveBorderlessJpeg(src: Bitmap, destFile: File, isGridPanel: Boolean = false): Boolean {
        val trimmed = trimUniformOrLightBorder(src, isGridPanel)
        return try {
            FileOutputStream(destFile).use { out ->
                trimmed.compress(Bitmap.CompressFormat.JPEG, 94, out)
                out.flush()
            }
            destFile.exists() && destFile.length() > 1024
        } finally {
            if (trimmed !== src) trimmed.recycle()
        }
    }

    private fun splitGridBitmapIntoFiles(fullBmp: Bitmap, destFiles: List<File>): Int {
        val halfW = (fullBmp.width / 2).coerceAtLeast(1)
        val halfH = (fullBmp.height / 2).coerceAtLeast(1)
        val quadrants = listOf(
            Pair(0, 0),
            Pair(halfW, 0),
            Pair(0, halfH),
            Pair(halfW, halfH)
        )
        var saved = 0
        for (i in destFiles.indices) {
            if (i >= quadrants.size) break
            val (x, y) = quadrants[i]
            val cropW = minOf(halfW, fullBmp.width - x).coerceAtLeast(1)
            val cropH = minOf(halfH, fullBmp.height - y).coerceAtLeast(1)
            val panel = Bitmap.createBitmap(fullBmp, x, y, cropW, cropH)
            try {
                if (saveBorderlessJpeg(panel, destFiles[i], isGridPanel = true)) {
                    saved += 1
                }
            } finally {
                panel.recycle()
            }
        }
        return saved
    }

    private fun describeParagraphVisuals(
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

    private fun tryCloudflareFluxParagraphScenes(
        storyTitle: String,
        scenes: List<StoryScene>,
        baseMotif: IllustrationMotif,
        destFiles: List<File>,
        accountId: String,
        apiToken: String,
        onProgress: ((completed: Int, total: Int) -> Unit)? = null
    ): Int {
        val cleanAcc = accountId.trim()
        val cleanTok = apiToken.trim()
        if (cleanAcc.isEmpty() || cleanTok.isEmpty()) {
            lastCoverErrorDetail = "Cloudflare Account ID and API Token are required"
            return 0
        }
        var saved = 0
        for (i in scenes.indices) {
            val destFile = destFiles.getOrNull(i) ?: break
            val prompt = describeParagraphVisuals(storyTitle, scenes[i].excerpt, i, scenes.size, baseMotif)
            val imageBytes = callCloudflareFluxApi(prompt, cleanAcc, cleanTok)
            if (imageBytes != null) {
                val bmp = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
                if (bmp != null) {
                    try {
                        if (saveBorderlessJpeg(bmp, destFile, isGridPanel = false)) {
                            saved += 1
                        }
                    } finally {
                        bmp.recycle()
                    }
                }
            }
            onProgress?.invoke(i + 1, scenes.size)
        }
        return saved
    }

    private fun tryCloudflareFluxSingleCover(
        prompt: String,
        destFile: File,
        accountId: String,
        apiToken: String
    ): Boolean {
        val cleanAcc = accountId.trim()
        val cleanTok = apiToken.trim()
        if (cleanAcc.isEmpty() || cleanTok.isEmpty()) {
            lastCoverErrorDetail = "Cloudflare Account ID and API Token are required"
            return false
        }
        val styled = "Full-bleed edge-to-edge children's bedtime storybook illustration filling the entire frame, no white borders, no margins, soft Pixar and Studio Ghibli watercolor gouache lighting, strictly no text, no letters: $prompt"
        val imageBytes = callCloudflareFluxApi(styled, cleanAcc, cleanTok) ?: return false
        val bmp = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size) ?: return false
        return try {
            saveBorderlessJpeg(bmp, destFile, isGridPanel = false)
        } finally {
            bmp.recycle()
        }
    }

    private fun callCloudflareFluxApi(prompt: String, accountId: String, apiToken: String): ByteArray? {
        try {
            val endpoint = URL(
                "https://api.cloudflare.com/client/v4/accounts/${URLEncoder.encode(accountId, "UTF-8")}/ai/run/@cf/black-forest-labs/flux-1-schnell"
            )
            val body = JSONObject().apply {
                put("prompt", prompt)
                put("steps", 4)
            }
            val conn = (endpoint.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = 60_000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $apiToken")
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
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
                lastCoverErrorDetail = "Cloudflare HTTP $code: ${parsedErr ?: errText.take(140)}"
                return null
            }

            if (contentType.startsWith("image/")) {
                val raw = conn.inputStream.use { it.readBytes() }
                if (raw.size > 1024) {
                    lastCoverErrorDetail = null
                    return raw
                }
            } else {
                val respText = conn.inputStream.use {
                    BufferedReader(InputStreamReader(it, Charsets.UTF_8)).readText()
                }
                val root = JSONObject(respText)
                val b64 = root.optJSONObject("result")?.optString("image", "")
                    ?: root.optString("image", "")
                if (b64.length > 200) {
                    val decoded = android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
                    if (decoded.size > 1024) {
                        lastCoverErrorDetail = null
                        return decoded
                    }
                }
                lastCoverErrorDetail = "Cloudflare returned unexpected response"
            }
        } catch (e: Exception) {
            lastCoverErrorDetail = e.localizedMessage ?: e.javaClass.simpleName
        }
        return null
    }

    private fun tryHfFluxParagraphScenes(
        storyTitle: String,
        scenes: List<StoryScene>,
        baseMotif: IllustrationMotif,
        destFiles: List<File>,
        variationSeed: Int,
        onProgress: ((completed: Int, total: Int) -> Unit)? = null
    ): Int {
        var totalSaved = 0
        var offset = 0
        while (offset < scenes.size) {
            val batchEnd = minOf(offset + 4, scenes.size)
            val batchScenes = scenes.subList(offset, batchEnd)
            val batchFiles = destFiles.subList(offset, batchEnd)
            if (batchScenes.size == 1) {
                val prompt = describeParagraphVisuals(storyTitle, batchScenes[0].excerpt, offset, scenes.size, baseMotif)
                if (tryHfFluxSingleCover(prompt, batchFiles[0], variationSeed + offset * 37)) {
                    totalSaved += 1
                }
            } else {
                val panelPrompts = batchScenes.mapIndexed { idx, sc ->
                    val pos = listOf("top-left", "top-right", "bottom-left", "bottom-right")[idx]
                    val snippet = sc.excerpt.replace(Regex("[\\u064B-\\u065F\\u0670]"), "").replace("\n", " ").trim().take(80)
                    "$pos panel: $snippet"
                }.joinToString("; ")
                val prompt = "Seamless edge-to-edge 2x2 square grid with ZERO white borders, ZERO white gutters, ZERO frames, ZERO text. " +
                    "Pixar and Studio Ghibli children's storybook watercolor gouache illustrations for \"$storyTitle\": $panelPrompts."
                val imageBytes = callPublicFluxSpaces(prompt, variationSeed + offset * 37)
                val fullBmp = imageBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                if (fullBmp != null) {
                    try {
                        totalSaved += splitGridBitmapIntoFiles(fullBmp, batchFiles)
                    } finally {
                        fullBmp.recycle()
                    }
                }
            }
            offset = batchEnd
            onProgress?.invoke(offset, scenes.size)
        }
        return totalSaved
    }

    private fun tryHfFluxSingleCover(
        prompt: String,
        destFile: File,
        variationSeed: Int
    ): Boolean {
        val styled = "Full-bleed edge-to-edge children's bedtime storybook illustration filling the entire frame, no white borders, no margins, soft Pixar and Studio Ghibli watercolor gouache lighting, strictly no text, no letters: $prompt"
        val imageBytes = callPublicFluxSpaces(styled, variationSeed) ?: return false
        val bmp = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size) ?: return false
        return try {
            saveBorderlessJpeg(bmp, destFile, isGridPanel = false)
        } finally {
            bmp.recycle()
        }
    }

    private fun callPublicFluxSpaces(prompt: String, variationSeed: Int): ByteArray? {
        data class FluxSpaceSpec(val baseUrl: String, val hasGuidanceScale: Boolean, val steps: Int)
        val spaces = listOf(
            FluxSpaceSpec("https://black-forest-labs-flux-1-schnell.hf.space", false, 4),
            FluxSpaceSpec("https://evalstate-flux1-schnell.hf.space", false, 4),
            FluxSpaceSpec("https://multimodalart-flux-1-merged.hf.space", true, 8)
        )
        val seed = ((prompt.hashCode() and 0x7fffffff) + variationSeed).coerceAtLeast(1) % 2_000_000_000

        for (space in spaces) {
            try {
                val randomIp = "${11 + Random().nextInt(200)}.${1 + Random().nextInt(250)}.${1 + Random().nextInt(250)}.${1 + Random().nextInt(250)}"
                val dataArray = JSONArray().apply {
                    put(prompt)
                    put(seed)
                    put(false) // randomize_seed
                    put(1024)  // width
                    put(1024)  // height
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
                postConn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }

                val postCode = postConn.responseCode
                val postResp = (if (postCode in 200..299) postConn.inputStream else postConn.errorStream)?.use {
                    BufferedReader(InputStreamReader(it, Charsets.UTF_8)).readText()
                }.orEmpty()
                if (postCode !in 200..299) {
                    lastCoverErrorDetail = "FLUX POST HTTP $postCode (${space.baseUrl.removePrefix("https://")})"
                    continue
                }
                val eventId = JSONObject(postResp).optString("event_id", "")
                if (eventId.isBlank()) continue

                // Read SSE stream for completion image URL
                val sseConn = (URL("${space.baseUrl}/gradio_api/call/infer/$eventId").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 20_000
                    readTimeout = 90_000
                    setRequestProperty("Accept", "text/event-stream")
                    setRequestProperty("User-Agent", "Mozilla/5.0")
                }
                if (sseConn.responseCode !in 200..299) {
                    lastCoverErrorDetail = "FLUX SSE HTTP ${sseConn.responseCode}"
                    continue
                }

                var imageUrl: String? = null
                var currentEvent = ""
                BufferedReader(InputStreamReader(sseConn.inputStream, Charsets.UTF_8)).use { reader ->
                    var line = reader.readLine()
                    while (line != null) {
                        when {
                            line.startsWith("event:") -> currentEvent = line.removePrefix("event:").trim()
                            line.startsWith("data:") -> {
                                val dataStr = line.removePrefix("data:").trim()
                                if (currentEvent == "error") {
                                    lastCoverErrorDetail = "FLUX Space busy: ${dataStr.take(100)}"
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

                val targetUrl = imageUrl ?: continue
                val imgConn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 20_000
                    readTimeout = 45_000
                    setRequestProperty("User-Agent", "Mozilla/5.0")
                }
                if (imgConn.responseCode in 200..299) {
                    val bytes = imgConn.inputStream.use { it.readBytes() }
                    if (bytes.size > 2048) {
                        lastCoverErrorDetail = null
                        return bytes
                    }
                }
            } catch (e: Exception) {
                lastCoverErrorDetail = e.localizedMessage ?: e.javaClass.simpleName
            }
        }
        return null
    }

    private fun buildFluxStoryGridPrompt(
        storyTitle: String,
        storyText: String,
        baseMotif: IllustrationMotif
    ): String {
        val textLower = "$storyTitle $storyText".lowercase()
        val heroDesc = when {
            textLower.contains("خرگوش") || textLower.contains("bunny") || textLower.contains("rabbit") ->
                "an adorable cream-white little bunny with long soft ears"
            textLower.contains("خرس") || textLower.contains("bear") ->
                "a cozy little brown bear cub wearing a warm knitted scarf"
            textLower.contains("جغد") || textLower.contains("owl") ->
                "a gentle silver-feathered baby owl holding a tiny golden lantern"
            textLower.contains("روباه") || textLower.contains("fox") ->
                "a cute little woodland fox with a fluffy white-tipped tail"
            textLower.contains("گربه") || textLower.contains("cat") || textLower.contains("پیشی") ->
                "a fluffy little sleepy kitten with warm golden eyes"
            textLower.contains("ستاره") || textLower.contains("ماه") || textLower.contains("star") ->
                "a magical glowing little star traveler floating in the night sky"
            textLower.contains("پرنده") || textLower.contains("گنجشک") || textLower.contains("bird") ->
                "a tiny warm-feathered little songbird in a cozy nest"
            else -> when (baseMotif) {
                IllustrationMotif.SILVER_BUNNY -> "an adorable cream-white little bunny with long soft ears"
                IllustrationMotif.MOON_BEAR -> "a cozy little brown bear cub wearing a warm knitted scarf"
                IllustrationMotif.STARLIGHT_OWL -> "a gentle silver-feathered baby owl with a golden lantern"
                IllustrationMotif.SLEEPING_FOX -> "a cute little woodland fox with a fluffy white-tipped tail"
            }
        }
        return "Edge-to-edge 2x2 four-panel square grid (no white borders, no frames, no text, no letters) " +
            "of lush, heartwarming children's bedtime storybook illustrations in Pixar and Studio Ghibli watercolor gouache style, " +
            "featuring $heroDesc across 4 sequential twilight scenes: " +
            "top-left panel sitting peacefully beside a shimmering forest stream at golden sunset; " +
            "top-right panel gazing up in wonder at glowing golden constellations and soft clouds in a deep midnight-blue sky; " +
            "bottom-left panel surrounded by warm magical fireflies in an enchanted meadow; " +
            "bottom-right panel curled up fast asleep in a cozy glowing mossy bed under twinkling stars. " +
            "Rich cinematic soft lighting, painterly texture, strictly zero text."
    }

    private fun tryGeminiParagraphScenes(
        storyTitle: String,
        scenes: List<StoryScene>,
        baseMotif: IllustrationMotif,
        destFiles: List<File>,
        geminiApiKey: String,
        onProgress: ((completed: Int, total: Int) -> Unit)? = null
    ): Int {
        val cleanKey = geminiApiKey.trim()
        if (cleanKey.isEmpty()) {
            lastCoverErrorDetail = "Gemini API key is empty"
            return 0
        }
        var totalSaved = 0
        var offset = 0
        while (offset < scenes.size) {
            val batchEnd = minOf(offset + 4, scenes.size)
            val batchScenes = scenes.subList(offset, batchEnd)
            val batchFiles = destFiles.subList(offset, batchEnd)
            if (batchScenes.size == 1) {
                val prompt = describeParagraphVisuals(storyTitle, batchScenes[0].excerpt, offset, scenes.size, baseMotif)
                if (tryGeminiSingleCover(prompt, batchFiles[0], cleanKey)) {
                    totalSaved += 1
                }
            } else {
                val panelPrompts = batchScenes.mapIndexed { idx, sc ->
                    val pos = listOf("top-left", "top-right", "bottom-left", "bottom-right")[idx]
                    val snippet = sc.excerpt.replace(Regex("[\\u064B-\\u065F\\u0670]"), "").replace("\n", " ").trim().take(90)
                    "$pos panel: $snippet"
                }.joinToString("; ")
                val prompt = "Seamless full-bleed 2x2 square grid with ZERO white borders, ZERO gutters, ZERO frames, ZERO text. " +
                    "Warm cozy children's bedtime storybook watercolor gouache illustrations for \"$storyTitle\": $panelPrompts."
                val imageBytes = callGeminiImageApi(prompt, cleanKey)
                val fullBmp = imageBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                if (fullBmp != null) {
                    try {
                        totalSaved += splitGridBitmapIntoFiles(fullBmp, batchFiles)
                    } finally {
                        fullBmp.recycle()
                    }
                }
            }
            offset = batchEnd
            onProgress?.invoke(offset, scenes.size)
        }
        return totalSaved
    }

    private fun tryGeminiSingleCover(
        prompt: String,
        destFile: File,
        geminiApiKey: String
    ): Boolean {
        val cleanKey = geminiApiKey.trim()
        if (cleanKey.isEmpty()) {
            lastCoverErrorDetail = "Gemini API key is empty"
            return false
        }
        val styledPrompt = "Full-bleed edge-to-edge warm cozy children's bedtime storybook illustration, no white borders, no frames, soft painterly gouache & watercolor lighting, no text, no letters: $prompt"
        val imageBytes = callGeminiImageApi(styledPrompt, cleanKey) ?: return false
        val bmp = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size) ?: return false
        return try {
            saveBorderlessJpeg(bmp, destFile, isGridPanel = false)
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

    private fun callGeminiImageApi(prompt: String, apiKey: String): ByteArray? {
        val discovered = discoverGeminiImageModels(apiKey)
        val fallbackModels = listOf(
            "gemini-3.1-flash-image",
            "gemini-3.1-flash-lite-image",
            "gemini-3.1-flash-image-preview",
            "gemini-2.5-flash-image"
        )
        val models = (discovered + fallbackModels).distinct()
        for (model in models) {
            try {
                val endpoint = URL(
                    "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
                )
                val body = JSONObject().apply {
                    put(
                        "contents",
                        JSONArray().put(
                            JSONObject().put(
                                "parts",
                                JSONArray().put(JSONObject().put("text", prompt))
                            )
                        )
                    )
                    put(
                        "generationConfig",
                        JSONObject().put(
                            "responseModalities",
                            JSONArray().put("IMAGE").put("TEXT")
                        )
                    )
                }

                val conn = (endpoint.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 25_000
                    readTimeout = 75_000
                    doOutput = true
                    setRequestProperty("x-goog-api-key", apiKey.trim())
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                }
                conn.outputStream.use { out ->
                    out.write(body.toString().toByteArray(Charsets.UTF_8))
                }

                val code = conn.responseCode
                val rawResp = (if (code in 200..299) conn.inputStream else conn.errorStream)?.use {
                    BufferedReader(InputStreamReader(it, Charsets.UTF_8)).readText()
                }.orEmpty()

                if (code !in 200..299) {
                    val errMsg = runCatching {
                        JSONObject(rawResp).optJSONObject("error")?.optString("message")
                    }.getOrNull()
                    lastCoverErrorDetail = "HTTP $code ($model): ${errMsg ?: rawResp.take(140)}"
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
                            if (decoded.size > 1024) {
                                lastCoverErrorDetail = null
                                return decoded
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                lastCoverErrorDetail = e.localizedMessage ?: e.javaClass.simpleName
            }
        }
        return null
    }

    private fun tryPollinationsFourPanelGrid(
        baseMotif: IllustrationMotif,
        destFiles: List<File>,
        variationSeed: Int
    ): Int {
        return try {
            val characterDesc = when (baseMotif) {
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
            val seed = ((gridPrompt.hashCode() and 0x7fffffff) + variationSeed).coerceAtLeast(1)
            val url = URL("https://image.pollinations.ai/prompt/$encoded?width=1024&height=1024&nologo=true&seed=$seed")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 25_000
                readTimeout = 45_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            if (conn.responseCode !in 200..299) return 0
            val bytes = conn.inputStream.use { it.readBytes() }
            if (bytes.size <= 2048) return 0

            val fullBmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return 0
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

            var written = 0
            destFiles.forEachIndexed { idx, file ->
                val (qx, qy) = coords[idx % coords.size]
                val panelBmp = Bitmap.createBitmap(fullBmp, qx, qy, cropW, cropH)
                FileOutputStream(file).use { out ->
                    panelBmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
                    out.flush()
                }
                panelBmp.recycle()
                if (file.exists() && file.length() > 512) {
                    written += 1
                }
            }
            fullBmp.recycle()
            written
        } catch (_: Exception) {
            0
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
        val stage = sceneIndex.mod(4)

        // 4 distinct stage palettes:
        // Stage 0 (Scene 1): Warm Sunset Dusk by the Brook
        // Stage 1 (Scene 2): Starlight Constellation Journey on Cloud / Hilltop
        // Stage 2 (Scene 3): Enchanted Forest & Golden Firefly Ring
        // Stage 3 (Scene 4): Deep Midnight Sleep Under Crescent Moon
        val skyTop = when (stage) {
            0 -> Color.rgb(42, 34, 68)
            1 -> Color.rgb(20, 32, 66)
            2 -> Color.rgb(18, 38, 48)
            else -> Color.rgb(14, 18, 36)
        }
        val skyBottom = when (stage) {
            0 -> Color.rgb(138, 78, 76)
            1 -> Color.rgb(52, 68, 108)
            2 -> Color.rgb(46, 72, 66)
            else -> Color.rgb(34, 38, 58)
        }

        paint.shader = LinearGradient(
            0f, 0f, 0f, size.toFloat(),
            skyTop, skyBottom, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        paint.shader = null

        // Moon / Sunset Sun position progresses across the 4 scenes
        val progress = if (totalScenes > 1) sceneIndex.toFloat() / (totalScenes - 1).toFloat() else 0.5f
        val moonX = size * (0.20f + progress * 0.58f)
        val moonY = size * (0.34f - sin(progress * Math.PI).toFloat() * 0.14f)
        val moonRadius = size * (0.095f + stage * 0.008f)

        paint.shader = RadialGradient(
            moonX, moonY, moonRadius * 3.6f,
            if (stage == 0) Color.argb(135, 250, 176, 110) else Color.argb(115, 245, 217, 150),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(moonX, moonY, moonRadius * 3.6f, paint)
        paint.shader = null

        paint.color = if (stage == 0) Color.rgb(252, 202, 138) else Color.rgb(245, 221, 162)
        canvas.drawCircle(moonX, moonY, moonRadius, paint)
        if (stage > 0) {
            paint.color = skyTop
            canvas.drawCircle(moonX + moonRadius * 0.36f, moonY - moonRadius * 0.16f, moonRadius * 0.84f, paint)
        }

        // Twinkling stars & constellation lines in Scene 2+
        val starCount = 16 + (stage * 10)
        var prevStarX = -1f
        var prevStarY = -1f
        for (i in 0 until starCount) {
            val sx = rng.nextFloat() * size
            val sy = rng.nextFloat() * (size * 0.54f)
            val sr = 2.2f + rng.nextFloat() * 4.5f
            paint.color = Color.argb(150 + rng.nextInt(100), 248, 228, 176)
            canvas.drawCircle(sx, sy, sr, paint)
            if (stage == 1 && i < 6) {
                if (prevStarX >= 0f) {
                    paint.strokeWidth = 2.2f
                    paint.color = Color.argb(95, 248, 228, 176)
                    canvas.drawLine(prevStarX, prevStarY, sx, sy, paint)
                }
                prevStarX = sx
                prevStarY = sy
            }
        }

        // Distant storybook hills
        paint.style = Paint.Style.FILL
        paint.color = when (stage) {
            0 -> Color.rgb(64, 48, 66)
            1 -> Color.rgb(36, 48, 74)
            2 -> Color.rgb(30, 52, 48)
            else -> Color.rgb(34, 38, 54)
        }
        canvas.drawOval(RectF(-size * 0.2f, size * 0.54f, size * 0.78f, size * 0.92f), paint)
        paint.color = when (stage) {
            0 -> Color.rgb(82, 58, 68)
            1 -> Color.rgb(46, 58, 84)
            2 -> Color.rgb(38, 62, 56)
            else -> Color.rgb(44, 48, 64)
        }
        canvas.drawOval(RectF(size * 0.22f, size * 0.56f, size * 1.2f, size * 0.96f), paint)

        // Stage-specific background elements
        val treeCount = if (stage == 2) 8 else 5
        paint.color = if (stage == 2) Color.rgb(24, 40, 38) else Color.rgb(32, 37, 48)
        for (t in 0 until treeCount) {
            val tx = (t + 0.35f) * (size / treeCount.toFloat()) + (rng.nextFloat() - 0.5f) * 28f
            val baseH = size * (0.65f + (t % 2) * 0.03f)
            val topY = baseH - size * (if (stage == 2) 0.24f else 0.15f)
            val treePath = Path().apply {
                moveTo(tx, topY)
                lineTo(tx - 42f, baseH)
                lineTo(tx + 42f, baseH)
                close()
            }
            canvas.drawPath(treePath, paint)
        }

        // Foreground hill / cloud boat
        paint.color = when (stage) {
            0 -> Color.rgb(86, 68, 56)
            1 -> Color.rgb(64, 72, 92)
            2 -> Color.rgb(58, 74, 56)
            else -> Color.rgb(70, 62, 54)
        }
        canvas.drawOval(RectF(size * 0.04f, size * 0.62f, size * 0.96f, size * 0.96f), paint)

        // Scene 1 (stage 0): Shimmering silver brook across the foreground meadow
        if (stage == 0) {
            val brookPath = Path().apply {
                moveTo(size * 0.08f, size * 0.88f)
                quadTo(size * 0.36f, size * 0.74f, size * 0.62f, size * 0.82f)
                quadTo(size * 0.82f, size * 0.88f, size * 0.95f, size * 0.75f)
                lineTo(size * 0.95f, size * 0.94f)
                quadTo(size * 0.52f, size * 0.96f, size * 0.08f, size * 0.94f)
                close()
            }
            paint.color = Color.argb(185, 132, 174, 214)
            canvas.drawPath(brookPath, paint)
        }

        // Scene 2 (stage 1): Fluffy storybook cloud boat under the character
        if (stage == 1) {
            paint.color = Color.argb(230, 236, 232, 224)
            canvas.drawOval(RectF(size * 0.22f, size * 0.64f, size * 0.78f, size * 0.82f), paint)
            canvas.drawCircle(size * 0.34f, size * 0.66f, 64f, paint)
            canvas.drawCircle(size * 0.50f, size * 0.63f, 76f, paint)
            canvas.drawCircle(size * 0.66f, size * 0.66f, 60f, paint)
        }

        // Character colors by motif
        val creatureMain = when (motif) {
            IllustrationMotif.SLEEPING_FOX -> Color.rgb(186, 116, 72)
            IllustrationMotif.MOON_BEAR -> Color.rgb(134, 98, 76)
            IllustrationMotif.SILVER_BUNNY -> Color.rgb(228, 222, 214)
            IllustrationMotif.STARLIGHT_OWL -> Color.rgb(148, 118, 94)
        }
        val creatureLight = Color.rgb(242, 228, 208)

        val cx = when (stage) {
            0 -> size * 0.36f
            1 -> size * 0.50f
            2 -> size * 0.44f
            else -> size * 0.48f
        }
        val cy = when (stage) {
            1 -> size * 0.58f
            else -> size * 0.66f
        }

        if (stage == 3) {
            // Scene 4: Curled up peacefully fast asleep in a cozy leaf nest
            paint.color = Color.rgb(98, 78, 56)
            canvas.drawOval(RectF(cx - 195f, cy + 5f, cx + 195f, cy + 115f), paint)

            paint.color = creatureMain
            canvas.drawOval(RectF(cx - 155f, cy - 65f, cx + 155f, cy + 90f), paint)
            paint.color = creatureLight
            canvas.drawOval(RectF(cx + 35f, cy - 10f, cx + 145f, cy + 72f), paint)
            paint.color = creatureMain
            canvas.drawCircle(cx - 80f, cy - 15f, 72f, paint)

            // Closed sleeping eyelids
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 5f
            paint.color = Color.rgb(54, 44, 38)
            canvas.drawArc(RectF(cx - 115f, cy - 25f, cx - 85f, cy - 5f), 15f, 150f, false, paint)
            canvas.drawArc(RectF(cx - 72f, cy - 25f, cx - 42f, cy - 5f), 15f, 150f, false, paint)
            paint.style = Paint.Style.FILL
        } else {
            // Scenes 1, 2, 3: Distinct upright character with motif-specific ears/wings
            paint.color = creatureMain
            canvas.drawOval(RectF(cx - 110f, cy - 90f, cx + 110f, cy + 92f), paint)
            paint.color = creatureLight
            canvas.drawOval(RectF(cx - 64f, cy - 50f, cx + 64f, cy + 74f), paint)

            val headY = cy - 122f
            paint.color = creatureMain

            when (motif) {
                IllustrationMotif.SILVER_BUNNY -> {
                    // Long upright bunny ears
                    canvas.drawOval(RectF(cx - 54f, headY - 155f, cx - 12f, headY - 15f), paint)
                    canvas.drawOval(RectF(cx + 12f, headY - 155f, cx + 54f, headY - 15f), paint)
                    paint.color = Color.rgb(232, 182, 182)
                    canvas.drawOval(RectF(cx - 42f, headY - 135f, cx - 22f, headY - 30f), paint)
                    canvas.drawOval(RectF(cx + 22f, headY - 135f, cx + 42f, headY - 30f), paint)
                    paint.color = creatureMain
                }
                IllustrationMotif.MOON_BEAR -> {
                    // Round bear cub ears + cozy scarf
                    canvas.drawCircle(cx - 54f, headY - 52f, 28f, paint)
                    canvas.drawCircle(cx + 54f, headY - 52f, 28f, paint)
                    paint.color = Color.rgb(212, 118, 68)
                    canvas.drawRoundRect(RectF(cx - 72f, headY + 42f, cx + 72f, headY + 72f), 16f, 16f, paint)
                    paint.color = creatureMain
                }
                IllustrationMotif.STARLIGHT_OWL -> {
                    // Owl wings & ear tufts
                    canvas.drawOval(RectF(cx - 132f, cy - 65f, cx - 70f, cy + 55f), paint)
                    canvas.drawOval(RectF(cx + 70f, cy - 65f, cx + 132f, cy + 55f), paint)
                }
                IllustrationMotif.SLEEPING_FOX -> {
                    // Pointed fox ears + fluffy tail
                    val earPath = Path().apply {
                        moveTo(cx - 58f, headY - 25f)
                        lineTo(cx - 34f, headY - 124f)
                        lineTo(cx - 6f, headY - 35f)
                        close()
                        moveTo(cx + 6f, headY - 35f)
                        lineTo(cx + 34f, headY - 124f)
                        lineTo(cx + 58f, headY - 25f)
                        close()
                    }
                    canvas.drawPath(earPath, paint)
                    canvas.drawOval(RectF(cx + 65f, cy - 10f, cx + 175f, cy + 75f), paint)
                }
            }

            canvas.drawCircle(cx, headY, 66f, paint)

            // Gentle eyes
            paint.color = Color.rgb(44, 36, 32)
            canvas.drawCircle(cx - 24f, headY - 6f, 7.5f, paint)
            canvas.drawCircle(cx + 24f, headY - 6f, 7.5f, paint)
            paint.color = Color.rgb(252, 246, 232)
            canvas.drawCircle(cx - 22f, headY - 8f, 2.8f, paint)
            canvas.drawCircle(cx + 26f, headY - 8f, 2.8f, paint)

            // Scene 3 (stage 2): Warm glowing forest lantern beside the character
            if (stage == 2) {
                val lanternX = cx + 165f
                val lanternY = cy - 55f
                paint.shader = RadialGradient(
                    lanternX, lanternY, 130f,
                    Color.argb(185, 248, 194, 106),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(lanternX, lanternY, 130f, paint)
                paint.shader = null
                paint.color = Color.rgb(252, 214, 132)
                canvas.drawRoundRect(RectF(lanternX - 18f, lanternY - 26f, lanternX + 18f, lanternY + 26f), 8f, 8f, paint)
            }
        }

        // Golden fireflies floating around the scene
        val fireflies = when (stage) {
            2 -> 14
            else -> 6 + stage * 2
        }
        for (f in 0 until fireflies) {
            val angle = (f.toFloat() / fireflies) * (Math.PI * 2.0) + variationSeed + stage
            val radiusX = 140 + (f % 3) * 48
            val fx = (cx + cos(angle) * radiusX).toFloat()
            val fy = (cy - 65 + sin(angle) * 90).toFloat()
            paint.color = Color.argb(215, 248, 210, 122)
            canvas.drawCircle(fx, fy, 6.0f, paint)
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
        engine: VoiceEngine = VoiceEngine.OMNIVOICE,
        geminiApiKey: String = "",
        geminiVoiceId: String = "",
        raaviServerUrl: String = DEFAULT_RAAVI_SERVER_URL,
        raaviTimeoutSeconds: Int = DEFAULT_RAAVI_TIMEOUT_SECONDS,
        localCillaEngine: com.salirezam.somnia.local.LocalCillaMiniEngine? = null,
        cancellationToken: CancellationToken? = null,
        onProgress: ((completed: Int, total: Int) -> Unit)? = null
    ): Boolean = withContext(Dispatchers.IO) {
        if (cancellationToken?.isCancelled == true) return@withContext false
        if (engine == VoiceEngine.RAAVI_TTS) {
            return@withContext tryRaaviTts(
                storyText = storyText,
                voiceSampleFile = voiceSampleFile,
                destAudioFile = destAudioFile,
                isFemaleVoice = isFemaleVoice,
                serverUrl = raaviServerUrl,
                timeoutSeconds = raaviTimeoutSeconds,
                cancelToken = cancellationToken,
                onProgress = onProgress
            )
        }
        // Modern neural TTS engines (Gemini 3.8 Flash TTS, Pocket-TTS Farsi, OmniVoice, Raavi, Cilla-Mini)
        // understand natural Persian context natively and sound cleaner without synthetic fallback diacritics.
        // Only legacy Google Translate TTS (tl=ar) benefits from automatic vocalization.
        val vocalizedStoryText = if (
            engine == VoiceEngine.GOOGLE_TTS &&
            language == StoryLanguage.FA &&
            !PersianVocalizer.hasDiacritics(storyText)
        ) {
            PersianVocalizer.vocalizePersianText(storyText, geminiApiKey)
        } else {
            storyText
        }
        val vocalizedRefText = refText

        when (engine) {
            VoiceEngine.RAAVI_TTS -> false

            VoiceEngine.CILLA_MINI_LOCAL -> {
                var tempWav: File? = null
                try {
                    val preparedVoice = if (voiceSampleFile != null && voiceSampleFile.exists() && voiceSampleFile.length() > 512) {
                        ensureWavFormat(voiceSampleFile).also {
                            if (it != voiceSampleFile) tempWav = it
                        }
                    } else {
                        null
                    }
                    localCillaEngine?.synthesizeStory(
                        storyText = storyText,
                        voiceSampleFile = preparedVoice,
                        destAudioFile = destAudioFile,
                        cancellationToken = cancellationToken,
                        onProgress = onProgress
                    ) ?: false
                } finally {
                    runCatching { tempWav?.delete() }
                }
            }

            VoiceEngine.OMNIVOICE -> tryOmniVoiceCloud(
                storyText = vocalizedStoryText,
                language = language,
                voiceSampleFile = voiceSampleFile,
                refText = vocalizedRefText,
                destAudioFile = destAudioFile,
                isFemaleVoice = isFemaleVoice
            ).also { ok ->
                if (ok) runCatching { generateSilenceAlignedSyncSidecar(destAudioFile, storyText) }
            }

            VoiceEngine.POCKET_TTS_FARSI -> tryPocketTtsFarsiCloud(
                storyText = vocalizedStoryText,
                voiceSampleFile = voiceSampleFile,
                destAudioFile = destAudioFile,
                isFemaleVoice = isFemaleVoice
            ).also { ok ->
                if (ok) runCatching { generateSilenceAlignedSyncSidecar(destAudioFile, storyText) }
            }

            VoiceEngine.GEMINI_FLASH_TTS -> tryGeminiFlashTts(
                storyText = vocalizedStoryText,
                rawStoryText = storyText,
                geminiApiKey = geminiApiKey,
                geminiVoiceId = geminiVoiceId,
                destAudioFile = destAudioFile,
                isFemaleVoice = isFemaleVoice,
                cancelToken = cancellationToken,
                onProgress = onProgress
            )

            VoiceEngine.GOOGLE_TTS -> tryGoogleTranslateTts(
                storyText = vocalizedStoryText,
                language = language,
                destAudioFile = destAudioFile,
                cancelToken = cancellationToken,
                onProgress = onProgress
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
            val cleanStoryText = storyText.replace(Regex("\\s+"), " ").trim()
            val randomIp = "${11 + Random().nextInt(200)}.${1 + Random().nextInt(250)}.${1 + Random().nextInt(250)}.${1 + Random().nextInt(250)}"

            val eventId = if (voiceSampleFile != null && voiceSampleFile.exists()) {
                val wavFile = ensureWavFormat(voiceSampleFile).also {
                    if (it != voiceSampleFile) tempWav = it
                }
                val uploadedPath = uploadAudioSample(wavFile, randomIp) ?: return false
                startCloneCall(cleanStoryText, langName, uploadedPath, refText, randomIp)
            } else {
                startDesignCall(cleanStoryText, langName, isFemaleVoice, randomIp)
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

    private fun tryPocketTtsFarsiCloud(
        storyText: String,
        voiceSampleFile: File?,
        destAudioFile: File,
        isFemaleVoice: Boolean
    ): Boolean {
        var tempWav: File? = null
        return try {
            val cleanStoryText = storyText.replace(Regex("\\s+"), " ").trim()
            val randomIp = "${11 + Random().nextInt(200)}.${1 + Random().nextInt(250)}.${1 + Random().nextInt(250)}.${1 + Random().nextInt(250)}"
            val wavFile = if (voiceSampleFile != null && voiceSampleFile.exists() && voiceSampleFile.length() > 512) {
                ensureWavFormat(voiceSampleFile).also {
                    if (it != voiceSampleFile) tempWav = it
                }
            } else null

            // 1. Primary Space: nikravan/pocket-tts-farsi-v2 (CPU)
            val primaryOk = runCatching {
                val uploadedPath = if (wavFile != null) {
                    uploadAudioSample(wavFile, randomIp, POCKET_TTS_FARSI_SPACE_URL)
                } else null

                val voiceSource = if (uploadedPath != null) {
                    "__CLONE_VOICE__"
                } else if (isFemaleVoice) {
                    POCKET_TTS_PRESET_NEWS
                } else {
                    POCKET_TTS_PRESET_HELLO
                }
                val uploadedVoiceObj: Any = if (uploadedPath != null) {
                    JSONObject().apply {
                        put("path", uploadedPath)
                        put("meta", JSONObject().put("_type", "gradio.FileData"))
                    }
                } else {
                    JSONObject.NULL
                }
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
                val eventId = postGradioCall(
                    endpoint = "synthesize",
                    payload = JSONObject().put("data", dataArr),
                    forwardedIp = randomIp,
                    spaceUrl = POCKET_TTS_FARSI_SPACE_URL
                ) ?: return@runCatching false

                val audioUrl = awaitGradioResultUrl(
                    endpoint = "synthesize",
                    eventId = eventId,
                    forwardedIp = randomIp,
                    spaceUrl = POCKET_TTS_FARSI_SPACE_URL,
                    sseTimeoutMs = 180_000
                ) ?: return@runCatching false

                downloadFile(audioUrl, destAudioFile)
            }.getOrDefault(false)

            if (primaryOk) return true

            // 2. Backup Mirror Space: hugging-apps/pocket-tts-farsi-demo
            runCatching {
                val uploadedPath = if (wavFile != null) {
                    uploadAudioSample(wavFile, randomIp, POCKET_TTS_FARSI_BACKUP_SPACE_URL)
                } else null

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
                val eventId = postGradioCall(
                    endpoint = "synthesize",
                    payload = JSONObject().put("data", dataArr),
                    forwardedIp = randomIp,
                    spaceUrl = POCKET_TTS_FARSI_BACKUP_SPACE_URL
                ) ?: return@runCatching false

                val audioUrl = awaitGradioResultUrl(
                    endpoint = "synthesize",
                    eventId = eventId,
                    forwardedIp = randomIp,
                    spaceUrl = POCKET_TTS_FARSI_BACKUP_SPACE_URL,
                    sseTimeoutMs = 180_000
                ) ?: return@runCatching false

                downloadFile(audioUrl, destAudioFile)
            }.getOrDefault(false)
        } catch (_: Exception) {
            false
        } finally {
            tempWav?.delete()
        }
    }

    private fun tryGeminiFlashTts(
        storyText: String,
        rawStoryText: String = storyText,
        geminiApiKey: String,
        geminiVoiceId: String,
        destAudioFile: File,
        isFemaleVoice: Boolean,
        cancelToken: CancellationToken? = null,
        onProgress: ((completed: Int, total: Int) -> Unit)? = null
    ): Boolean {
        if (geminiApiKey.isBlank() || cancelToken?.isCancelled == true) return false
        val tempChunkFiles = mutableListOf<File>()
        val tempConvFiles = mutableListOf<File>()
        return try {
            val chunks = splitStoryIntoParagraphChunks(storyText, maxChars = 420)
            if (chunks.isEmpty() || cancelToken?.isCancelled == true) return false
            onProgress?.invoke(0, chunks.size)

            // Custom Google AI Studio voice ID if set; otherwise expressive bedtime storyteller
            val voiceName = if (geminiVoiceId.isNotBlank()) {
                geminiVoiceId.trim()
            } else if (isFemaleVoice) {
                "Kore"
            } else {
                "Puck"
            }

            destAudioFile.parentFile?.mkdirs()
            val wavChunkFiles = mutableListOf<File>()
            val segmentTexts = mutableListOf<String>()

            for ((idx, chunkText) in chunks.withIndex()) {
                if (cancelToken?.isCancelled == true) return false
                val result = requestGeminiFlashTtsChunk(
                    chunkText = chunkText,
                    geminiApiKey = geminiApiKey,
                    voiceName = voiceName,
                    cancelToken = cancelToken
                ) ?: return false

                val (audioBytes, mimeType) = result
                val wavFile = File(
                    destAudioFile.parentFile,
                    "${destAudioFile.nameWithoutExtension}_gem_$idx.wav"
                ).also { tempChunkFiles.add(it) }

                val savedWav = saveGeminiAudioBytesAsWav(audioBytes, mimeType, wavFile, tempConvFiles)
                if (!savedWav) return false

                wavChunkFiles.add(wavFile)
                segmentTexts.add(chunkText)
                onProgress?.invoke(idx + 1, chunks.size)
            }

            if (cancelToken?.isCancelled == true || wavChunkFiles.isEmpty()) return false

            val concatOk = concatenateWavFiles(wavChunkFiles, destAudioFile, interChunkSilenceMs = 200)
            if (!concatOk) return false

            runCatching {
                writeGeminiSyncSidecar(
                    destAudioFile = destAudioFile,
                    chunkWavFiles = wavChunkFiles,
                    segmentTexts = segmentTexts,
                    interChunkSilenceMs = 200L
                )
            }

            (cancelToken?.isCancelled != true) && destAudioFile.exists() && destAudioFile.length() > 512
        } catch (_: Exception) {
            false
        } finally {
            tempChunkFiles.forEach { runCatching { it.delete() } }
            tempConvFiles.forEach { runCatching { it.delete() } }
            if (cancelToken?.isCancelled == true) {
                runCatching { destAudioFile.delete() }
            }
        }
    }

    private fun requestGeminiFlashTtsChunk(
        chunkText: String,
        geminiApiKey: String,
        voiceName: String,
        cancelToken: CancellationToken?
    ): Pair<ByteArray, String>? {
        val cleanText = chunkText.replace(Regex("\\s+"), " ").trim()
        if (cleanText.isBlank()) return null

        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash-tts:generateContent")

        val payload = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", cleanText)
                        })
                    })
                })
            })
            put("generationConfig", JSONObject().apply {
                put("responseModalities", JSONArray().apply {
                    put("AUDIO")
                })
                put("speechConfig", JSONObject().apply {
                    put("voiceConfig", JSONObject().apply {
                        put("prebuiltVoiceConfig", JSONObject().apply {
                            put("voiceName", voiceName)
                        })
                    })
                })
            })
        }
        val payloadBytes = payload.toString().toByteArray(Charsets.UTF_8)

        val maxAttempts = 3
        for (attempt in 1..maxAttempts) {
            if (cancelToken?.isCancelled == true) return null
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
                if (cancelToken?.isCancelled == true) return null
                if (code !in 200..299) {
                    runCatching { conn.errorStream?.bufferedReader()?.use { it.readText() } }
                    val retryable = code == 429 || code in 500..599
                    if (retryable && attempt < maxAttempts && cancelToken?.isCancelled != true) {
                        Thread.sleep(if (code == 429) attempt * 4000L else attempt * 2000L)
                        continue
                    }
                    return null
                }

                val responseStr = conn.inputStream.bufferedReader().use { it.readText() }
                val root = JSONObject(responseStr)
                val candidates = root.optJSONArray("candidates") ?: return null
                if (candidates.length() == 0) return null
                val firstCandidate = candidates.getJSONObject(0)
                val content = firstCandidate.optJSONObject("content") ?: return null
                val parts = content.optJSONArray("parts") ?: return null

                for (i in 0 until parts.length()) {
                    val part = parts.getJSONObject(i)
                    val inlineData = part.optJSONObject("inlineData")
                    if (inlineData != null) {
                        val b64 = inlineData.optString("data", "")
                        val mime = inlineData.optString("mimeType", "")
                        if (b64.isNotEmpty()) {
                            val decoded = runCatching {
                                java.util.Base64.getDecoder().decode(b64)
                            }.getOrElse {
                                android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
                            }
                            if (decoded.size >= 512) {
                                return Pair(decoded, mime)
                            }
                        }
                    }
                }
                return null
            } catch (_: Exception) {
                if (attempt < maxAttempts && cancelToken?.isCancelled != true) {
                    Thread.sleep(attempt * 2000L)
                    continue
                }
                return null
            } finally {
                cancelToken?.unregisterConnection(conn)
            }
        }
        return null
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
            writePcmToWav(destWav, audioBytes, sampleRate = sampleRate, channels = 1)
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
        val converted = ensureWavFormat(rawTemp)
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
            val chunkDurMs = readWavDurationMs(chunkFile).coerceAtLeast(1L)
            val trailingSilence = if (i < chunkWavFiles.lastIndex) interChunkSilenceMs else 0L

            // Sub-align multi-sentence chunks using RMS silence valleys so highlighting tracks every sentence
            val sentences = splitIntoSentencesForSync(chunkText)
            if (sentences.size > 1) {
                val subDurations = alignSentencesToWavSilences(chunkFile, sentences, chunkDurMs)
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

    private fun tryGoogleTranslateTts(
        storyText: String,
        language: StoryLanguage,
        destAudioFile: File,
        cancelToken: CancellationToken? = null,
        onProgress: ((completed: Int, total: Int) -> Unit)? = null
    ): Boolean {
        val tempChunkFiles = mutableListOf<File>()
        return try {
            // Google Translate TTS uses tl=ar for vocalized Perso-Arabic script (tl=fa returns HTTP 400)
            val langCode = if (language == StoryLanguage.FA) "ar" else "en"
            val sentences = storyText
                .split(Regex("(?<=[.!?؟…\\n])\\s+"))
                .flatMap { s -> s.chunked(150) }
                .map { it.trim() }
                .filter { it.isNotEmpty() }

            if (sentences.isEmpty() || cancelToken?.isCancelled == true) return false
            onProgress?.invoke(0, sentences.size)
            val combined = ByteArrayOutputStream()
            val chunkDurationsMs = mutableListOf<Long>()
            val chunkTexts = mutableListOf<String>()
            destAudioFile.parentFile?.mkdirs()

            for ((idx, chunk) in sentences.withIndex()) {
                if (cancelToken?.isCancelled == true) return false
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
                            val tmp = File(destAudioFile.parentFile, "${destAudioFile.nameWithoutExtension}_gtts_$idx.mp3").also {
                                tempChunkFiles.add(it)
                                it.writeBytes(chunkBytes)
                            }
                            val durMs = readMediaDurationMs(tmp)
                            if (durMs > 0L) {
                                chunkDurationsMs.add(durMs)
                                chunkTexts.add(chunk)
                            }
                        }
                    }
                } finally {
                    cancelToken?.unregisterConnection(conn)
                }
                onProgress?.invoke(idx + 1, sentences.size)
            }

            val bytes = combined.toByteArray()
            if (bytes.size > 1024 && cancelToken?.isCancelled != true) {
                FileOutputStream(destAudioFile).use { it.write(bytes) }
                if (chunkDurationsMs.size == chunkTexts.size && chunkDurationsMs.isNotEmpty()) {
                    runCatching { writeAudioSyncSidecar(destAudioFile, chunkDurationsMs, chunkTexts) }
                }
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        } finally {
            tempChunkFiles.forEach { runCatching { it.delete() } }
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

    private fun uploadAudioSample(
        sampleFile: File,
        forwardedIp: String,
        spaceUrl: String = baseUrl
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

    private fun postGradioCall(
        endpoint: String,
        payload: JSONObject,
        forwardedIp: String = "",
        spaceUrl: String = baseUrl
    ): String? {
        val url = URL("$spaceUrl/gradio_api/call/$endpoint")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 30_000
            doOutput = true
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json")
        }
        conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        if (conn.responseCode !in 200..299) return null
        val resp = conn.inputStream.bufferedReader().use { it.readText() }
        return JSONObject(resp).optString("event_id").ifEmpty { null }
    }

    private fun awaitGradioResultUrl(
        endpoint: String,
        eventId: String,
        forwardedIp: String = "",
        spaceUrl: String = baseUrl,
        sseTimeoutMs: Int = 45_000
    ): String? {
        val expectedHost = runCatching { URL(spaceUrl).host.lowercase() }.getOrNull()
        val url = URL("$spaceUrl/gradio_api/call/$endpoint/$eventId")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = sseTimeoutMs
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
        return null
    }

    private fun downloadFile(fileUrl: String, destFile: File, maxBytes: Long = 100L * 1024L * 1024L): Boolean {
        val conn = (URL(fileUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 30_000
            readTimeout = 120_000
            requestMethod = "GET"
        }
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
        return destFile.exists() && destFile.length() > 512
    }

    private fun tryRaaviTts(
        storyText: String,
        voiceSampleFile: File?,
        destAudioFile: File,
        isFemaleVoice: Boolean,
        serverUrl: String,
        timeoutSeconds: Int = DEFAULT_RAAVI_TIMEOUT_SECONDS,
        cancelToken: CancellationToken? = null,
        onProgress: ((completed: Int, total: Int) -> Unit)? = null
    ): Boolean {
        var tempWav: File? = null
        val tempChunkFiles = mutableListOf<File>()
        lastRaaviErrorDetail = null
        return try {
            if (cancelToken?.isCancelled == true) return false
            val baseUrl = normalizeRaaviUrl(serverUrl)
            if (baseUrl.isBlank()) {
                lastRaaviErrorDetail = "Raavi server URL is empty"
                return false
            }

            // 1. Determine voice: upload sample if present, or fallback to builtin voice
            var chosenVoice = if (isFemaleVoice) "female_narration.wav" else "male_hello.wav"
            if (voiceSampleFile != null && voiceSampleFile.exists() && voiceSampleFile.length() > 512) {
                val wavFile = ensureWavFormat(voiceSampleFile).also {
                    if (it != voiceSampleFile) tempWav = it
                }
                val uploadedId = uploadVoiceToRaavi(wavFile, baseUrl, timeoutSeconds, cancelToken)
                if (cancelToken?.isCancelled == true) return false
                if (!uploadedId.isNullOrBlank()) {
                    chosenVoice = uploadedId
                }
            }

            // 2. Strip synthetic diacritics (Raavi runs its own Persian G2P) and split into balanced chunks (<= 250 chars)
            // On Colab T4 GPU each 250-char chunk takes ~15-20s (well under Cloudflare's 100s proxy timeout)
            // and cuts long stories from 75+ requests down to ~25. If any chunk times out (e.g. on CPU),
            // it automatically splits in half and retries.
            val cleanForRaavi = storyText
                .replace(Regex("[\\u064B-\\u065F\\u0670]"), "")
                .replace(Regex("\\s+"), " ")
                .trim()
            val chunks = splitTextIntoChunks(cleanForRaavi, maxChars = 250)
            if (chunks.isEmpty() || cancelToken?.isCancelled == true) {
                if (chunks.isEmpty()) lastRaaviErrorDetail = "Story text is empty"
                return false
            }
            onProgress?.invoke(0, chunks.size)

            // 3. Synthesize chunks with Connection:close, 4 retries + backoff, and automatic half-split fallback
            var chunkFileCounter = 0
            val segmentTexts = mutableListOf<String>()
            fun synthesizeSegment(segText: String, chunkIdx: Int, totalChunks: Int, depth: Int): Boolean {
                if (cancelToken?.isCancelled == true) return false
                var audioId: String? = null
                val maxAttempts = if (depth == 0) 4 else 2
                for (attempt in 1..maxAttempts) {
                    if (cancelToken?.isCancelled == true) return false
                    audioId = requestRaaviTts(segText, chosenVoice, baseUrl, timeoutSeconds, cancelToken, chunkIdx, totalChunks)
                    if (audioId != null) break
                    if (attempt < maxAttempts && cancelToken?.isCancelled != true) {
                        Thread.sleep(attempt * 2000L)
                    }
                }
                if (audioId == null) {
                    // Adaptive fallback: split oversized/problematic chunk in half and try each half
                    if (depth < 2 && segText.length > 75 && cancelToken?.isCancelled != true) {
                        val halves = splitTextIntoChunks(segText, maxChars = (segText.length / 2).coerceAtLeast(45))
                        if (halves.size > 1) {
                            lastRaaviErrorDetail = null
                            return halves.all { half -> synthesizeSegment(half, chunkIdx, totalChunks, depth + 1) }
                        }
                    }
                    return false
                }

                val fileIdx = chunkFileCounter++
                val chunkDest = File(destAudioFile.parentFile, "${destAudioFile.nameWithoutExtension}_raavi_$fileIdx.wav").also {
                    tempChunkFiles.add(it)
                    segmentTexts.add(segText)
                }
                var ok = false
                for (attempt in 1..3) {
                    if (cancelToken?.isCancelled == true) return false
                    ok = downloadRaaviAudio(audioId, chunkDest, baseUrl, timeoutSeconds, cancelToken, chunkIdx, totalChunks)
                    if (ok && chunkDest.exists() && chunkDest.length() > 512) break
                    if (attempt < 3 && cancelToken?.isCancelled != true) {
                        Thread.sleep(attempt * 1500L)
                    }
                }
                if (!ok || cancelToken?.isCancelled == true || !chunkDest.exists() || chunkDest.length() <= 512) {
                    if (lastRaaviErrorDetail == null && cancelToken?.isCancelled != true) {
                        lastRaaviErrorDetail = "Audio chunk $chunkIdx/$totalChunks empty or invalid"
                    }
                    return false
                }
                return true
            }

            for ((idx, chunk) in chunks.withIndex()) {
                if (cancelToken?.isCancelled == true) return false
                if (!synthesizeSegment(chunk, idx + 1, chunks.size, depth = 0)) {
                    return false
                }
                onProgress?.invoke(idx + 1, chunks.size)
            }

            // 4. Merge synthesized WAV segment(s) into destAudioFile and write exact .sync.json timestamps
            if (cancelToken?.isCancelled == true || tempChunkFiles.isEmpty()) return false
            val concatOk = concatenateWavFiles(tempChunkFiles, destAudioFile)
            if (!concatOk) {
                lastRaaviErrorDetail = "Failed to merge ${tempChunkFiles.size} WAV chunks"
                return false
            }
            runCatching {
                writeWavSyncSidecar(destAudioFile, tempChunkFiles, segmentTexts)
            }

            (cancelToken?.isCancelled != true) && destAudioFile.exists() && destAudioFile.length() > 512
        } catch (e: Exception) {
            if (lastRaaviErrorDetail == null) {
                lastRaaviErrorDetail = "${e.javaClass.simpleName}: ${e.message ?: "unknown error"}"
            }
            false
        } finally {
            tempWav?.delete()
            tempChunkFiles.forEach { runCatching { it.delete() } }
            if (cancelToken?.isCancelled == true) {
                runCatching { destAudioFile.delete() }
            }
        }
    }

    private fun uploadVoiceToRaavi(
        sampleFile: File,
        baseUrl: String,
        timeoutSeconds: Int = DEFAULT_RAAVI_TIMEOUT_SECONDS,
        cancelToken: CancellationToken? = null
    ): String? {
        if (cancelToken?.isCancelled == true) return null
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
            if (cancelToken?.isCancelled == true) return null
            if (code !in 200..299) {
                lastRaaviErrorDetail = "Voice upload HTTP $code"
                return null
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            json.optString("id", "").ifEmpty { null }
        } catch (e: Exception) {
            lastRaaviErrorDetail = "Voice upload error: ${e.javaClass.simpleName}: ${e.message ?: ""}".trim()
            null
        } finally {
            cancelToken?.unregisterConnection(conn)
        }
    }

    private fun requestRaaviTts(
        text: String,
        voice: String,
        baseUrl: String,
        timeoutSeconds: Int = DEFAULT_RAAVI_TIMEOUT_SECONDS,
        cancelToken: CancellationToken? = null,
        chunkIndex: Int = 1,
        totalChunks: Int = 1
    ): String? {
        if (cancelToken?.isCancelled == true) return null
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
            if (cancelToken?.isCancelled == true) return null
            if (code !in 200..299) {
                val errSnippet = runCatching {
                    conn.errorStream?.bufferedReader()?.use { it.readText() }?.take(120)
                }.getOrNull().orEmpty().replace("\n", " ").trim()
                lastRaaviErrorDetail = "TTS chunk $chunkIndex/$totalChunks HTTP $code" +
                    if (errSnippet.isNotEmpty()) " ($errSnippet)" else ""
                return null
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            json.optString("id", "").ifEmpty {
                lastRaaviErrorDetail = "TTS chunk $chunkIndex/$totalChunks missing audio id"
                null
            }
        } catch (e: Exception) {
            lastRaaviErrorDetail = "TTS chunk $chunkIndex/$totalChunks: ${e.javaClass.simpleName}: ${e.message ?: ""}".trim()
            null
        } finally {
            cancelToken?.unregisterConnection(conn)
        }
    }

    private fun downloadRaaviAudio(
        audioId: String,
        destFile: File,
        baseUrl: String,
        timeoutSeconds: Int = DEFAULT_RAAVI_TIMEOUT_SECONDS,
        cancelToken: CancellationToken? = null,
        chunkIndex: Int = 1,
        totalChunks: Int = 1
    ): Boolean {
        if (cancelToken?.isCancelled == true) return false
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
            if (cancelToken?.isCancelled == true) return false
            if (code !in 200..299) {
                lastRaaviErrorDetail = "Download chunk $chunkIndex/$totalChunks HTTP $code"
                return false
            }
            conn.inputStream.use { input ->
                destFile.outputStream().use { output -> input.copyTo(output) }
            }
            (cancelToken?.isCancelled != true) && destFile.exists() && destFile.length() > 512
        } catch (e: Exception) {
            lastRaaviErrorDetail = "Download chunk $chunkIndex/$totalChunks: ${e.javaClass.simpleName}: ${e.message ?: ""}".trim()
            false
        } finally {
            cancelToken?.unregisterConnection(conn)
        }
    }

    internal fun splitTextIntoChunks(text: String, maxChars: Int = 650): List<String> {
        val clean = text.trim()
        if (clean.length <= maxChars) return listOf(clean)
        val rawSentences = clean.split(Regex("(?<=[.!?؟…\\n])\\s+")).filter { it.isNotBlank() }
        if (rawSentences.isEmpty()) return listOf(clean)

        // Break any single long sentence on clause punctuation or word boundaries so no chunk exceeds maxChars
        val units = mutableListOf<String>()
        for (sentence in rawSentences) {
            if (sentence.length <= maxChars) {
                units.add(sentence.trim())
            } else {
                val clauses = sentence.split(Regex("(?<=[،؛,:])\\s+")).filter { it.isNotBlank() }
                for (clause in clauses) {
                    if (clause.length <= maxChars) {
                        units.add(clause.trim())
                    } else {
                        val words = clause.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                        val part = StringBuilder()
                        for (w in words) {
                            if (part.isNotEmpty() && part.length + w.length + 1 > maxChars) {
                                units.add(part.toString().trim())
                                part.clear()
                            }
                            if (part.isNotEmpty()) part.append(" ")
                            part.append(w)
                        }
                        if (part.isNotEmpty()) units.add(part.toString().trim())
                    }
                }
            }
        }

        val chunks = mutableListOf<String>()
        val current = StringBuilder()
        for (s in units) {
            if (current.isNotEmpty() && current.length + s.length + 1 > maxChars) {
                chunks.add(current.toString().trim())
                current.clear()
            }
            if (current.isNotEmpty()) current.append(" ")
            current.append(s)
        }
        if (current.isNotEmpty()) chunks.add(current.toString().trim())
        return chunks
    }

    internal fun splitStoryIntoParagraphChunks(text: String, maxChars: Int = 420): List<String> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return emptyList()
        val paragraphs = trimmed.split(Regex("\\n+"))
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .filter { it.isNotEmpty() }
        if (paragraphs.isEmpty()) return emptyList()

        val result = mutableListOf<String>()
        for (p in paragraphs) {
            if (p.length <= maxChars) {
                result.add(p)
            } else {
                result.addAll(splitTextIntoChunks(p, maxChars = maxChars))
            }
        }
        return result
    }

    internal fun splitIntoSentencesForSync(text: String): List<String> {
        val clean = text.replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) return emptyList()
        return clean.split(Regex("(?<=[.!?؟…])\\s+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    private fun readMediaDurationMs(audioFile: File): Long {
        if (!audioFile.exists() || audioFile.length() <= 44) return 0L
        val wavDur = readWavDurationMs(audioFile)
        if (wavDur > 0L) return wavDur
        return runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(audioFile.absolutePath)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrDefault(0L)
    }

    /**
     * Generates a `.sync.json` sidecar for single-shot TTS audio files (e.g. Pocket-TTS Farsi, OmniVoice)
     * by detecting natural speech pauses (RMS silence valleys) and aligning paragraph/sentence boundaries.
     */
    private fun generateSilenceAlignedSyncSidecar(audioFile: File, storyText: String): Boolean {
        if (!audioFile.exists() || audioFile.length() <= 512) return false
        val sentences = storyText.split(Regex("\\n+"))
            .flatMap { splitIntoSentencesForSync(it) }
            .filter { normalizeSyncText(it).isNotEmpty() }
        if (sentences.isEmpty()) return false

        var tempWav: File? = null
        return try {
            val wavFile = if (readWavDurationMs(audioFile) > 0L) {
                audioFile
            } else {
                ensureWavFormat(audioFile).also { if (it != audioFile) tempWav = it }
            }
            val totalDurMs = readWavDurationMs(wavFile)
            if (totalDurMs <= 0L) return false

            val durationsMs = if (sentences.size > 1) {
                alignSentencesToWavSilences(wavFile, sentences, totalDurMs)
            } else {
                listOf(totalDurMs)
            } ?: return false

            writeAudioSyncSidecar(audioFile, durationsMs, sentences)
        } catch (_: Exception) {
            false
        } finally {
            runCatching { tempWav?.delete() }
        }
    }

    private fun alignSentencesToWavSilences(
        wavFile: File,
        sentences: List<String>,
        totalDurationMs: Long
    ): List<Long>? {
        if (sentences.isEmpty() || totalDurationMs <= 0L) return null
        if (sentences.size == 1) return listOf(totalDurationMs)
        val frameRms = computeWavFrameRms(wavFile, frameMs = 20) ?: return null
        return alignSegmentsToRmsEnvelope(sentences, frameRms, frameMs = 20, totalDurationMs = totalDurationMs)
    }

    private fun computeWavFrameRms(wavFile: File, frameMs: Int = 20): FloatArray? {
        if (!wavFile.exists() || wavFile.length() <= 44) return null
        val bytes = wavFile.readBytes()
        val dataOff = findWavDataOffset(bytes)
        if (dataOff < 0 || dataOff + 4 > bytes.size || bytes.size < 36) return null
        val channels = ByteBuffer.wrap(bytes, 22, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt().coerceAtLeast(1)
        val sampleRate = ByteBuffer.wrap(bytes, 24, 4).order(ByteOrder.LITTLE_ENDIAN).int.coerceAtLeast(8000)
        val bitsPerSample = ByteBuffer.wrap(bytes, 34, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt()
        if (bitsPerSample != 16) return null

        val chunkSize = ByteBuffer.wrap(bytes, dataOff, 4).order(ByteOrder.LITTLE_ENDIAN).int
        val pcmLen = if (chunkSize in 1..(bytes.size - dataOff - 4)) chunkSize else (bytes.size - dataOff - 4)
        val bytesPerFrame = 2 * channels
        val totalSamples = pcmLen / bytesPerFrame
        val samplesPerWindow = (sampleRate * frameMs / 1000).coerceAtLeast(1)
        val numFrames = (totalSamples / samplesPerWindow).coerceAtLeast(1)
        val rms = FloatArray(numFrames)

        var byteIdx = dataOff + 4
        val pcmEnd = dataOff + 4 + pcmLen
        for (f in 0 until numFrames) {
            var sumSq = 0.0
            var count = 0
            for (s in 0 until samplesPerWindow) {
                if (byteIdx + 1 >= pcmEnd) break
                val lo = bytes[byteIdx].toInt() and 0xFF
                val hi = bytes[byteIdx + 1].toInt()
                val sample = ((hi shl 8) or lo).toShort().toFloat() / 32768f
                sumSq += (sample * sample).toDouble()
                count++
                byteIdx += bytesPerFrame
            }
            rms[f] = if (count > 0) kotlin.math.sqrt(sumSq / count).toFloat() else 0f
        }
        return rms
    }

    internal fun alignSegmentsToRmsEnvelope(
        segments: List<String>,
        frameRms: FloatArray,
        frameMs: Int,
        totalDurationMs: Long
    ): List<Long> {
        if (segments.size <= 1 || frameRms.isEmpty() || totalDurationMs <= 0L) {
            return listOf(totalDurationMs.coerceAtLeast(1L))
        }

        // 1. Compute adaptive silence threshold from median active-speech RMS
        val nonZero = frameRms.filter { it > 0.001f }.sorted()
        val medianRms = if (nonZero.isNotEmpty()) nonZero[nonZero.size / 2] else 0.05f
        val silenceThreshold = (medianRms * 0.22f).coerceIn(0.002f, 0.04f)

        // 2. Detect silence valleys (runs >= 140ms) and record each valley's midpoint ms & duration
        val minSilenceFrames = (140 / frameMs.coerceAtLeast(1)).coerceAtLeast(3)
        data class SilenceValley(val midMs: Long, val durationMs: Long)
        val valleys = mutableListOf<SilenceValley>()
        var runStart = -1
        for (i in frameRms.indices) {
            if (frameRms[i] <= silenceThreshold) {
                if (runStart < 0) runStart = i
            } else {
                if (runStart >= 0) {
                    val runLen = i - runStart
                    if (runLen >= minSilenceFrames && runStart > 2 && i < frameRms.size - 2) {
                        val midFrame = (runStart + i) / 2
                        val midMs = (midFrame.toLong() * frameMs).coerceIn(1L, totalDurationMs - 1L)
                        val durMs = runLen.toLong() * frameMs
                        valleys.add(SilenceValley(midMs, durMs))
                    }
                    runStart = -1
                }
            }
        }

        // 3. Compute expected cumulative boundary timestamps from spoken duration weights
        val weights = segments.map { estimateSpokenDurationUnits(it) }
        val totalWeight = weights.sum().coerceAtLeast(1f)
        val boundariesMs = mutableListOf<Long>(0L)
        var accWeight = 0f
        var prevMs = 0L

        for (i in 0 until segments.lastIndex) {
            accWeight += weights[i]
            val expectedMs = ((accWeight / totalWeight) * totalDurationMs.toFloat()).toLong()
                .coerceIn(prevMs + 100L, totalDurationMs - ((segments.lastIndex - i) * 100L))

            // Search for the best silence valley within +-22% of expected position (capped at +-3.5s)
            val segExpectedDur = ((weights[i] / totalWeight) * totalDurationMs).toLong()
            val windowMs = (segExpectedDur * 0.45).toLong().coerceIn(600L, 3500L)
            val minBound = maxOf(prevMs + 120L, expectedMs - windowMs)
            val maxBound = minOf(totalDurationMs - 120L, expectedMs + windowMs)

            val bestValley = valleys
                .filter { it.midMs in minBound..maxBound }
                .maxByOrNull { v ->
                    val distFrac = kotlin.math.abs(v.midMs - expectedMs).toFloat() / windowMs.coerceAtLeast(1L).toFloat()
                    val pauseBonus = (v.durationMs.toFloat() / 600f).coerceAtMost(1.5f)
                    pauseBonus - distFrac * 1.1f
                }

            val chosenMs = (bestValley?.midMs ?: expectedMs).coerceIn(prevMs + 1L, totalDurationMs - 1L)
            boundariesMs.add(chosenMs)
            prevMs = chosenMs
        }
        boundariesMs.add(totalDurationMs)

        return (0 until segments.size).map { idx ->
            (boundariesMs[idx + 1] - boundariesMs[idx]).coerceAtLeast(1L)
        }
    }

    private fun readWavDurationMs(wavFile: File): Long {
        if (!wavFile.exists() || wavFile.length() <= 44) return 0L
        val bytes = wavFile.readBytes()
        val dataOff = findWavDataOffset(bytes)
        if (dataOff < 0 || dataOff + 4 > bytes.size || bytes.size < 36) return 0L
        val channels = ByteBuffer.wrap(bytes, 22, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt().coerceAtLeast(1)
        val sampleRate = ByteBuffer.wrap(bytes, 24, 4).order(ByteOrder.LITTLE_ENDIAN).int.coerceAtLeast(8000)
        val bitsPerSample = ByteBuffer.wrap(bytes, 34, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt().coerceAtLeast(8)
        val chunkSize = ByteBuffer.wrap(bytes, dataOff, 4).order(ByteOrder.LITTLE_ENDIAN).int
        val pcmBytes = if (chunkSize in 1..(bytes.size - dataOff - 4)) chunkSize else (bytes.size - dataOff - 4)
        val bytesPerSec = sampleRate.toLong() * channels.toLong() * (bitsPerSample / 8).coerceAtLeast(1).toLong()
        return if (bytesPerSec > 0L) (pcmBytes.toLong() * 1000L) / bytesPerSec else 0L
    }

    private fun writeWavSyncSidecar(destAudioFile: File, chunkFiles: List<File>, segmentTexts: List<String>) {
        if (chunkFiles.size != segmentTexts.size || chunkFiles.isEmpty()) return
        val durations = chunkFiles.map { readWavDurationMs(it).coerceAtLeast(1L) }
        writeAudioSyncSidecar(destAudioFile, durations, segmentTexts)
    }

    private fun concatenateWavFiles(files: List<File>, destFile: File, interChunkSilenceMs: Int = 0): Boolean {
        val validFiles = files.filter { it.exists() && it.length() > 44 }
        if (validFiles.isEmpty()) return false
        if (validFiles.size == 1) {
            validFiles.first().copyTo(destFile, overwrite = true)
            return destFile.exists() && destFile.length() > 512
        }

        val firstBytes = validFiles.first().readBytes()
        val dataOffset = findWavDataOffset(firstBytes)
        if (dataOffset < 0) {
            validFiles.first().copyTo(destFile, overwrite = true)
            return destFile.exists()
        }

        val channels = ByteBuffer.wrap(firstBytes, 22, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt().coerceAtLeast(1)
        val sampleRate = ByteBuffer.wrap(firstBytes, 24, 4).order(ByteOrder.LITTLE_ENDIAN).int.coerceAtLeast(8000)
        val bitsPerSample = ByteBuffer.wrap(firstBytes, 34, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt().coerceAtLeast(8)
        val silenceBytes = if (interChunkSilenceMs > 0) {
            val bytesPerMs = (sampleRate * channels * (bitsPerSample / 8).coerceAtLeast(1)) / 1000
            ByteArray((bytesPerMs * interChunkSilenceMs).coerceAtLeast(0))
        } else {
            ByteArray(0)
        }

        val pcmStreams = mutableListOf<ByteArray>()
        var totalPcmSize = 0
        for ((idx, f) in validFiles.withIndex()) {
            val bytes = f.readBytes()
            val off = findWavDataOffset(bytes)
            if (off >= 0 && off + 4 <= bytes.size) {
                val chunkSize = ByteBuffer.wrap(bytes, off, 4).order(ByteOrder.LITTLE_ENDIAN).int
                val actualDataSize = if (chunkSize in 1..(bytes.size - off - 4)) chunkSize else (bytes.size - off - 4)
                val pcm = bytes.copyOfRange(off + 4, off + 4 + actualDataSize)
                pcmStreams.add(pcm)
                totalPcmSize += pcm.size
                if (silenceBytes.isNotEmpty() && idx < validFiles.lastIndex) {
                    pcmStreams.add(silenceBytes)
                    totalPcmSize += silenceBytes.size
                }
            }
        }

        val header = firstBytes.copyOf(dataOffset + 4)
        val riffSize = header.size + totalPcmSize - 8
        ByteBuffer.wrap(header, 4, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(riffSize)
        ByteBuffer.wrap(header, dataOffset, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(totalPcmSize)

        destFile.outputStream().use { out ->
            out.write(header)
            for (pcm in pcmStreams) {
                out.write(pcm)
            }
            out.flush()
        }
        return destFile.exists() && destFile.length() > 512
    }

    private fun findWavDataOffset(bytes: ByteArray): Int {
        for (i in 12 until bytes.size - 8) {
            if (bytes[i] == 'd'.code.toByte() &&
                bytes[i + 1] == 'a'.code.toByte() &&
                bytes[i + 2] == 't'.code.toByte() &&
                bytes[i + 3] == 'a'.code.toByte()
            ) {
                return i + 4
            }
        }
        return -1
    }

    suspend fun testRaaviServer(serverUrl: String): Result<Int> = withContext(Dispatchers.IO) {
        val baseUrl = normalizeRaaviUrl(serverUrl)
        try {
            val conn = (URL("$baseUrl/api/voices").openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 10_000
                requestMethod = "GET"
            }
            val code = conn.responseCode
            if (code in 200..299) {
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val root = JSONObject(body)
                val count = root.optJSONArray("voices")?.length() ?: 0
                Result.success(count)
            } else {
                Result.failure(IOException("HTTP $code"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        const val DEFAULT_RAAVI_SERVER_URL = ""
        const val DEFAULT_RAAVI_TIMEOUT_SECONDS = 300

        fun buildGeminiStoryGridPrompt(
            storyTitle: String,
            storyText: String,
            baseMotif: IllustrationMotif
        ): String {
            val fallbackHero = when (baseMotif) {
                IllustrationMotif.SILVER_BUNNY -> "a gentle little cream-white bunny"
                IllustrationMotif.MOON_BEAR -> "a cozy little brown bear cub with a knitted scarf"
                IllustrationMotif.STARLIGHT_OWL -> "a wise gentle silver-feathered owl with a warm lantern"
                IllustrationMotif.SLEEPING_FOX -> "a cute little woodland fox with a fluffy tail"
            }
            val cleanTitle = storyTitle.trim()
            val excerpt = storyText.replace(Regex("\\s+"), " ").trim().take(420)
            val storyContext = buildString {
                if (cleanTitle.isNotEmpty()) append("Story title: \"$cleanTitle\". ")
                if (excerpt.isNotEmpty()) append("Story summary: $excerpt. ")
                if (cleanTitle.isEmpty() && excerpt.isEmpty()) append("Hero: $fallbackHero. ")
            }
            return "Create a seamless edge-to-edge 2x2 four-panel square grid (no white borders, no margins, no frames, no captions, no text or letters anywhere) " +
                "of enchanting, warm children's bedtime storybook illustrations in lush Pixar/Studio Ghibli gouache watercolor style. " +
                storyContext +
                "Depict 4 sequential moments from this story with consistent characters and magical twilight lighting: " +
                "top-left panel = beginning of the story at warm golden dusk; " +
                "top-right panel = the gentle journey or discovery under a starry sky; " +
                "bottom-left panel = a magical heartwarming moment glowing with soft warm light; " +
                "bottom-right panel = peaceful cozy bedtime ending fast asleep under twinkling stars. " +
                "Strictly zero text, zero speech bubbles, zero borders."
        }

        fun normalizeRaaviUrl(url: String): String {
            val trimmed = url.trim()
            if (trimmed.isEmpty()) return DEFAULT_RAAVI_SERVER_URL
            val withScheme = if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
                "https://$trimmed"
            } else {
                trimmed
            }
            return withScheme.removeSuffix("/")
        }
        const val DEFAULT_OMNIVOICE_SPACE_URL = "https://k2-fsa-omnivoice.hf.space"
        const val POCKET_TTS_FARSI_SPACE_URL = "https://nikravan-pocket-tts-farsi-v2.hf.space"
        const val POCKET_TTS_FARSI_BACKUP_SPACE_URL = "https://hugging-apps-pocket-tts-farsi-demo.hf.space"
        private const val POCKET_TTS_SNAPSHOT_DIR =
            "/root/.cache/huggingface/hub/models--mehdi-hf--pocket-tts-farsi-v2/snapshots/e87097ed98edb8bd9c9bcabe9b575a51a466d0e4/samples"
        const val POCKET_TTS_PRESET_HELLO = "$POCKET_TTS_SNAPSHOT_DIR/hello.wav"
        const val POCKET_TTS_PRESET_NEWS = "$POCKET_TTS_SNAPSHOT_DIR/news_paragraph.wav"
        // Must stay identical to the calm sample script users read aloud (VoiceMood.CALM).
        const val DEFAULT_REF_TEXT_FA = com.salirezam.somnia.model.CALM_SCRIPT_FA
        const val DEFAULT_REF_TEXT_EN = com.salirezam.somnia.model.CALM_SCRIPT_EN
    }
}
