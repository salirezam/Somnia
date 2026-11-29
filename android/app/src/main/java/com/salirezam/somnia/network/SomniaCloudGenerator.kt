package com.salirezam.somnia.network

import com.salirezam.somnia.audio.WavMerger
import com.salirezam.somnia.graphics.ProceduralCartoonCoverRenderer
import com.salirezam.somnia.local.LocalCillaMiniEngine
import com.salirezam.somnia.model.CoverEngine
import com.salirezam.somnia.model.IllustrationMotif
import com.salirezam.somnia.model.StoryLanguage
import com.salirezam.somnia.model.StoryScene
import com.salirezam.somnia.model.VoiceEngine
import com.salirezam.somnia.network.providers.CloudflareFluxCoverProvider
import com.salirezam.somnia.network.providers.CoverArtProviderRegistry
import com.salirezam.somnia.network.providers.CoverPromptBuilder
import com.salirezam.somnia.network.providers.GeminiCoverProvider
import com.salirezam.somnia.network.providers.HfFluxCoverProvider
import com.salirezam.somnia.network.providers.PollinationsCoverProvider
import com.salirezam.somnia.network.providers.TtsProviderRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Thread-safe facade delegating TTS synthesis and cover-art generation to strategy registries
 * ([TtsProviderRegistry] and [CoverArtProviderRegistry]) with typed [Result] returns and zero
 * mutable error state.
 */
class SomniaCloudGenerator(
    baseUrl: String = DEFAULT_OMNIVOICE_SPACE_URL,
    private val ttsRegistry: TtsProviderRegistry = TtsProviderRegistry(omniVoiceSpaceUrl = baseUrl),
    private val coverRegistry: CoverArtProviderRegistry = CoverArtProviderRegistry()
) {
    suspend fun generateAllSceneCoversResult(request: CoverArtRequest): Result<GeneratedCoverArt> {
        if (request.scenes.isEmpty() || request.destFiles.size < request.scenes.size) {
            return Result.failure(IllegalArgumentException("Scenes or destination files missing"))
        }
        request.onProgress?.invoke(0, request.scenes.size)
        return coverRegistry.providerFor(request.engine).generateScenes(request)
    }

    suspend fun generateStoryAudioResult(request: TtsRequest): Result<SynthesizedAudio> {
        if (request.cancellationToken?.isCancelled == true) {
            return Result.failure(IllegalStateException("Cancelled"))
        }
        return ttsRegistry.providerFor(request.engine).synthesize(request)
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
        when (engine) {
            CoverEngine.CLOUDFLARE_FLUX ->
                CloudflareFluxCoverProvider().generateSingle(prompt, destFile, cloudflareAccountId, cloudflareApiToken).isSuccess
            CoverEngine.HF_FLUX_FREE ->
                HfFluxCoverProvider().generateSingle(prompt, destFile, variationSeed + sceneIndex * 101).isSuccess
            CoverEngine.GEMINI_IMAGE ->
                GeminiCoverProvider().generateSingle(prompt, destFile, geminiApiKey).isSuccess
            CoverEngine.SOMNIA_CARTOON ->
                ProceduralCartoonCoverRenderer.render(prompt, motif, sceneIndex, totalScenes, variationSeed, destFile)
            CoverEngine.POLLINATIONS_AI ->
                PollinationsCoverProvider().generateSingle(prompt, destFile, variationSeed + sceneIndex * 101).isSuccess
        }
    }

    suspend fun testRaaviServer(serverUrl: String): Result<Int> = withContext(Dispatchers.IO) {
        val baseUrl = normalizeRaaviUrl(serverUrl)
        try {
            val conn = (URL("$baseUrl/api/voices").openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                requestMethod = "GET"
            }
            val code = conn.responseCode
            if (code in 200..299) {
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val count = runCatching { JSONArray(body).length() }.getOrDefault(0)
                Result.success(count)
            } else {
                Result.failure(Exception("HTTP $code"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    internal fun splitTextIntoChunks(text: String, maxChars: Int = 650): List<String> =
        WavMerger.splitTextIntoChunks(text, maxChars)

    internal fun splitStoryIntoParagraphChunks(text: String, maxChars: Int = 420): List<String> =
        WavMerger.splitStoryIntoParagraphChunks(text, maxChars)

    internal fun splitIntoSentencesForSync(text: String): List<String> =
        WavMerger.splitIntoSentencesForSync(text)

    internal fun alignSegmentsToRmsEnvelope(
        segments: List<String>,
        frameRms: FloatArray,
        frameMs: Int,
        totalDurationMs: Long
    ): List<Long> = WavMerger.alignSegmentsToRmsEnvelope(segments, frameRms, frameMs, totalDurationMs)

    companion object {
        const val DEFAULT_OMNIVOICE_SPACE_URL = "https://k2-fsa-omnivoice.hf.space"
        const val POCKET_TTS_FARSI_SPACE_URL = "https://nikravan-pocket-tts-farsi-v2.hf.space"
        const val POCKET_TTS_FARSI_BACKUP_SPACE_URL = "https://hugging-apps-pocket-tts-farsi-demo.hf.space"
        const val POCKET_TTS_PRESET_HELLO = "نمونه صدا - سلام (Hello)"
        const val POCKET_TTS_PRESET_NEWS = "نمونه صدا - خبری (News)"
        const val DEFAULT_RAAVI_SERVER_URL = ""
        const val DEFAULT_RAAVI_TIMEOUT_SECONDS = 300
        const val DEFAULT_REF_TEXT_FA = com.salirezam.somnia.model.CALM_SCRIPT_FA
        const val DEFAULT_REF_TEXT_EN = com.salirezam.somnia.model.CALM_SCRIPT_EN

        fun buildGeminiStoryGridPrompt(
            storyTitle: String,
            storyText: String,
            baseMotif: IllustrationMotif = IllustrationMotif.SLEEPING_FOX
        ): String = CoverPromptBuilder.buildGeminiStoryGridPrompt(storyTitle, storyText, baseMotif)

        fun normalizeRaaviUrl(url: String): String {
            var clean = url.trim().trimEnd('/')
            if (clean.isBlank()) return ""
            if (!clean.startsWith("http://", ignoreCase = true) && !clean.startsWith("https://", ignoreCase = true)) {
                clean = "https://$clean"
            }
            return clean
        }
    }
}
