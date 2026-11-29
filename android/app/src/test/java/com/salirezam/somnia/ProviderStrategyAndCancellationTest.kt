package com.salirezam.somnia

import com.salirezam.somnia.model.CoverEngine
import com.salirezam.somnia.model.IllustrationMotif
import com.salirezam.somnia.model.StoryLanguage
import com.salirezam.somnia.model.StoryScene
import com.salirezam.somnia.model.VoiceEngine
import com.salirezam.somnia.network.CancellationToken
import com.salirezam.somnia.network.CoverArtProvider
import com.salirezam.somnia.network.CoverArtRequest
import com.salirezam.somnia.network.GeneratedCoverArt
import com.salirezam.somnia.network.SomniaCloudGenerator
import com.salirezam.somnia.network.SynthesizedAudio
import com.salirezam.somnia.network.TtsProvider
import com.salirezam.somnia.network.TtsRequest
import com.salirezam.somnia.network.providers.CoverArtProviderRegistry
import com.salirezam.somnia.network.providers.TtsProviderRegistry
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicInteger

class ProviderStrategyAndCancellationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun cancellationTokenDisconnectsMultipleConcurrentConnections() {
        val disconnectCount = AtomicInteger(0)
        fun fakeConn(): HttpURLConnection = object : HttpURLConnection(URL("https://example.com")) {
            override fun connect() {}
            override fun disconnect() { disconnectCount.incrementAndGet() }
            override fun usingProxy(): Boolean = false
        }

        val token = CancellationToken()
        val c1 = fakeConn()
        val c2 = fakeConn()
        val c3 = fakeConn()
        token.registerConnection(c1)
        token.registerConnection(c2)
        token.registerConnection(c3)
        token.unregisterConnection(c2)

        token.cancel()
        assertTrue(token.isCancelled)
        assertEquals(2, disconnectCount.get())

        // Registering after cancel immediately disconnects
        val lateConn = fakeConn()
        token.registerConnection(lateConn)
        assertEquals(3, disconnectCount.get())
    }

    @Test
    fun strategyRegistriesDispatchToInjectedProvidersWithTypedResults() = runTest {
        val outAudio = File(tempFolder.root, "out.wav")
        val ttsRegistry = TtsProviderRegistry(
            providers = mapOf(
                VoiceEngine.RAAVI_TTS to TtsProvider { req ->
                    Result.failure(IllegalStateException("Custom Raavi error for ${req.storyText}"))
                },
                VoiceEngine.LOCAL_SAMPLE to TtsProvider { req ->
                    Result.success(SynthesizedAudio(req.destAudioFile, VoiceEngine.LOCAL_SAMPLE, 1500L))
                }
            )
        )
        val coverRegistry = CoverArtProviderRegistry(
            providers = mapOf(
                CoverEngine.GEMINI_IMAGE to CoverArtProvider { _ ->
                    Result.failure(IllegalArgumentException("Missing Gemini API key"))
                },
                CoverEngine.SOMNIA_CARTOON to CoverArtProvider { req ->
                    Result.success(GeneratedCoverArt(req.destFiles, CoverEngine.SOMNIA_CARTOON, req.destFiles.size))
                }
            )
        )
        val generator = SomniaCloudGenerator(ttsRegistry = ttsRegistry, coverRegistry = coverRegistry)

        val raaviRes = generator.generateStoryAudioResult(
            TtsRequest(
                storyText = "Hello",
                language = StoryLanguage.EN,
                voiceSampleFile = null,
                refText = "",
                destAudioFile = outAudio,
                engine = VoiceEngine.RAAVI_TTS
            )
        )
        assertTrue(raaviRes.isFailure)
        assertEquals("Custom Raavi error for Hello", raaviRes.exceptionOrNull()?.message)

        val coverRes = generator.generateAllSceneCoversResult(
            CoverArtRequest(
                scenes = listOf(StoryScene(0, "Scene 1", "Prompt", IllustrationMotif.SLEEPING_FOX)),
                destFiles = listOf(File(tempFolder.root, "c0.jpg")),
                baseMotif = IllustrationMotif.SLEEPING_FOX,
                engine = CoverEngine.GEMINI_IMAGE
            )
        )
        assertTrue(coverRes.isFailure)
        assertEquals("Missing Gemini API key", coverRes.exceptionOrNull()?.message)
    }
}
