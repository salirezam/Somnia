package com.salirezam.somnia.network

import com.salirezam.somnia.local.LocalCillaMiniEngine
import com.salirezam.somnia.model.CoverEngine
import com.salirezam.somnia.model.IllustrationMotif
import com.salirezam.somnia.model.StoryLanguage
import com.salirezam.somnia.model.StoryScene
import com.salirezam.somnia.model.VoiceEngine
import java.io.File
import java.net.HttpURLConnection
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Thread-safe, multi-connection cancellation token that supports concurrent HTTP requests
 * without overwriting active connections.
 */
class CancellationToken {
    private val cancelled = AtomicBoolean(false)
    private val activeConnections = ConcurrentHashMap.newKeySet<HttpURLConnection>()

    val isCancelled: Boolean
        get() = cancelled.get()

    fun registerConnection(conn: HttpURLConnection) {
        activeConnections.add(conn)
        if (cancelled.get()) {
            activeConnections.remove(conn)
            runCatching { conn.disconnect() }
        }
    }

    fun unregisterConnection(conn: HttpURLConnection) {
        activeConnections.remove(conn)
    }

    fun cancel() {
        cancelled.set(true)
        val snapshot = activeConnections.toList()
        activeConnections.clear()
        snapshot.forEach { conn -> runCatching { conn.disconnect() } }
    }
}

data class TtsRequest(
    val storyText: String,
    val language: StoryLanguage,
    val voiceSampleFile: File?,
    val refText: String,
    val destAudioFile: File,
    val isFemaleVoice: Boolean = false,
    val engine: VoiceEngine = VoiceEngine.OMNIVOICE,
    val geminiApiKey: String = "",
    val geminiVoiceId: String = "",
    val raaviServerUrl: String = SomniaCloudGenerator.DEFAULT_RAAVI_SERVER_URL,
    val raaviTimeoutSeconds: Int = SomniaCloudGenerator.DEFAULT_RAAVI_TIMEOUT_SECONDS,
    val localCillaEngine: LocalCillaMiniEngine? = null,
    val cancellationToken: CancellationToken? = null,
    val onProgress: ((completed: Int, total: Int) -> Unit)? = null
)

data class SynthesizedAudio(
    val outputFile: File,
    val engineUsed: VoiceEngine,
    val durationMs: Long
)

/**
 * Strategy interface for a single Text-to-Speech synthesis backend.
 * Returns a typed [Result] instead of mutating shared error fields.
 */
fun interface TtsProvider {
    suspend fun synthesize(request: TtsRequest): Result<SynthesizedAudio>
}

data class CoverArtRequest(
    val scenes: List<StoryScene>,
    val destFiles: List<File>,
    val baseMotif: IllustrationMotif,
    val variationSeed: Int = 0,
    val engine: CoverEngine = CoverEngine.SOMNIA_CARTOON,
    val storyTitle: String = "",
    val storyText: String = "",
    val geminiApiKey: String = "",
    val cloudflareAccountId: String = "",
    val cloudflareApiToken: String = "",
    val cancellationToken: CancellationToken? = null,
    val onProgress: ((completed: Int, total: Int) -> Unit)? = null
)

data class GeneratedCoverArt(
    val generatedFiles: List<File>,
    val engineUsed: CoverEngine,
    val count: Int
)

/**
 * Strategy interface for a single Cover Art / Storybook Illustration backend.
 * Returns a typed [Result] instead of mutating shared error fields.
 */
fun interface CoverArtProvider {
    suspend fun generateScenes(request: CoverArtRequest): Result<GeneratedCoverArt>
}
