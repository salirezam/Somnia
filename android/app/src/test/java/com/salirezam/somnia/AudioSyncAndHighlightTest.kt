package com.salirezam.somnia

import com.salirezam.somnia.model.IllustrationMotif
import com.salirezam.somnia.model.Story
import com.salirezam.somnia.model.StoryIllustration
import com.salirezam.somnia.model.StoryLanguage
import com.salirezam.somnia.model.StoryScene
import com.salirezam.somnia.model.normalizeSyncText
import com.salirezam.somnia.model.syncSceneAndProgress
import com.salirezam.somnia.model.writeAudioSyncSidecar
import com.salirezam.somnia.network.SomniaCloudGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AudioSyncAndHighlightTest {

    @Test
    fun writeAudioSyncSidecar_stripsDiacriticsAndSyncsMillisecondProgress() {
        val tempDir = createTempDir(prefix = "somnia_sync_test")
        try {
            val audioFile = File(tempDir, "story_gemini.wav").apply { writeBytes(ByteArray(64)) }
            // Vocalized Persian segments (with diacritics) vs unvocalized scene excerpts
            val vocalizedSegments = listOf(
                "یِکی بود یِکی نَبود دَر جَنگَلِ آرام.",
                "خَرگوشِ کوچولو زیرِ ماهِ نُقره‌ای خوابید."
            )
            val durationsMs = listOf(4000L, 6000L)

            val written = writeAudioSyncSidecar(audioFile, durationsMs, vocalizedSegments)
            assertTrue(written)
            assertTrue(File("${audioFile.absolutePath}.sync.json").exists())

            val story = Story(
                id = "s1",
                title = "قصه",
                text = "یکی بود یکی نبود در جنگل آرام.\n\nخرگوش کوچولو زیر ماه نقره‌ای خوابید.",
                language = StoryLanguage.FA,
                durationMinutes = 1,
                enabledVoiceIds = listOf("voice_dad"),
                isAudioReady = true,
                illustration = StoryIllustration(prompt = "prompt", motif = IllustrationMotif.SILVER_BUNNY),
                scenes = listOf(
                    StoryScene(0, "یکی بود یکی نبود در جنگل آرام.", "p1", IllustrationMotif.SILVER_BUNNY),
                    StoryScene(1, "خرگوش کوچولو زیر ماه نقره‌ای خوابید.", "p2", IllustrationMotif.SILVER_BUNNY)
                ),
                audioPathsByVoice = mapOf("voice_dad" to audioFile.absolutePath)
            )

            // At 2000ms (halfway through scene 0's 4000ms duration)
            val (sceneAt2s, progAt2s) = story.syncSceneAndProgress(
                elapsedSeconds = 2,
                totalSeconds = 10,
                audioPath = audioFile.absolutePath,
                elapsedMs = 2000L
            )
            assertEquals(0, sceneAt2s.index)
            assertTrue("Expected ~0.5 progress at 2000ms, got $progAt2s", progAt2s in 0.45f..0.55f)

            // At 2500ms (250ms sub-second precision advances smoothly past 2000ms)
            val (_, progAt2500ms) = story.syncSceneAndProgress(
                elapsedSeconds = 2,
                totalSeconds = 10,
                audioPath = audioFile.absolutePath,
                elapsedMs = 2500L
            )
            assertTrue("Expected progAt2500ms ($progAt2500ms) > progAt2s ($progAt2s)", progAt2500ms > progAt2s)

            // At 7000ms (halfway through scene 1's 6000ms duration: 4000..10000ms)
            val (sceneAt7s, progAt7s) = story.syncSceneAndProgress(
                elapsedSeconds = 7,
                totalSeconds = 10,
                audioPath = audioFile.absolutePath,
                elapsedMs = 7000L
            )
            assertEquals(1, sceneAt7s.index)
            assertTrue("Expected ~0.5 progress at 7000ms, got $progAt7s", progAt7s in 0.45f..0.55f)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun splitStoryIntoParagraphChunks_preservesParagraphsAndSplitsLongOnes() {
        val generator = SomniaCloudGenerator()
        val story = "First short paragraph.\n\nSecond short paragraph.\n\n" +
            "Sentence one is quite long. Sentence two is also quite long. Sentence three finishes the paragraph."

        val chunks = generator.splitStoryIntoParagraphChunks(story, maxChars = 60)
        assertEquals("First short paragraph.", chunks[0])
        assertEquals("Second short paragraph.", chunks[1])
        assertTrue("Long paragraph should be split into >= 2 chunks", chunks.size >= 4)
        assertTrue(chunks.all { it.length <= 60 })
    }

    @Test
    fun alignSegmentsToRmsEnvelope_snapsBoundaryToActualSilenceValley() {
        val generator = SomniaCloudGenerator()
        // Two equal-length sentences, total 10,000ms (500 frames @ 20ms).
        // Suppose narrator speaks sentence 1 slower (0..6200ms), pauses 400ms (6200..6600ms), then speaks sentence 2 faster (6600..10000ms).
        val frameMs = 20
        val totalFrames = 500
        val rms = FloatArray(totalFrames) { idx ->
            val ms = idx * frameMs
            if (ms in 6200..6600) 0.001f else 0.15f
        }
        val sentences = listOf(
            "Once upon a time in a quiet forest.",
            "A little bunny slept under the moon."
        )

        val durations = generator.alignSegmentsToRmsEnvelope(
            segments = sentences,
            frameRms = rms,
            frameMs = frameMs,
            totalDurationMs = 10_000L
        )
        assertEquals(2, durations.size)
        assertEquals(10_000L, durations.sum())
        // Boundary should snap to the silence valley midpoint (~6400ms), NOT linear 5000ms!
        assertTrue("Expected first segment near 6400ms, got ${durations[0]}", durations[0] in 6200L..6600L)
        assertTrue("Expected second segment near 3600ms, got ${durations[1]}", durations[1] in 3400L..3800L)
    }

    @Test
    fun normalizeSyncText_stripsPersianDiacriticsAndNormalizesSpaces() {
        assertEquals("سلام دنیا", normalizeSyncText("سَلامِ   دُنیا"))
    }
}
