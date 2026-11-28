package com.salirezam.somnia

import com.salirezam.somnia.audio.WavIo
import com.salirezam.somnia.network.SafeHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class WavIoAndSafeHttpTest {

    @Test
    fun wavIo_writeAndPatchHeaderProducesExactDuration() {
        val dir = Files.createTempDirectory("somnia_wavio_test").toFile()
        try {
            val wavFile = File(dir, "sample.wav")
            // 1.5 seconds of 24kHz mono 16-bit PCM = 72,000 bytes
            val pcm = ByteArray(72_000)
            WavIo.writePcmToWav(wavFile, pcm, sampleRate = 24000, channels = 1)
            assertEquals(72_044L, wavFile.length())
            assertEquals(1500L, WavIo.readWavDurationMs(wavFile))

            // Simulate streaming capture: placeholder header -> append 2 seconds (96,000 bytes) -> patch header
            val streamed = File(dir, "streamed.wav")
            streamed.outputStream().use { out ->
                out.write(WavIo.buildWavHeader(0, sampleRate = 24000, channels = 1))
                out.write(ByteArray(96_000))
            }
            WavIo.patchWavHeaderSizes(streamed, 96_000)
            assertEquals(2000L, WavIo.readWavDurationMs(streamed))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun safeHttpClient_enforcesHttpsScheme() {
        assertTrue(SafeHttpClient.isHttpsUrl("https://github.com/salirezam/Somnia"))
        assertFalse(SafeHttpClient.isHttpsUrl("http://github.com/salirezam/Somnia"))
        assertFalse(SafeHttpClient.isHttpsUrl("file:///etc/passwd"))
        assertFalse(SafeHttpClient.isHttpsUrl("not-a-url"))
    }
}
