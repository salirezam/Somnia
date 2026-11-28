package com.salirezam.somnia

import com.salirezam.somnia.model.IllustrationMotif
import com.salirezam.somnia.model.ShareBundleType
import com.salirezam.somnia.model.Story
import com.salirezam.somnia.model.StoryIllustration
import com.salirezam.somnia.model.StoryLanguage
import com.salirezam.somnia.model.StoryScene
import com.salirezam.somnia.model.VoiceMood
import com.salirezam.somnia.model.VoiceProfile
import com.salirezam.somnia.share.SomniaShareManager
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

class SomniaShareManagerTest {

    @Test
    fun voiceBundleRoundTripPreservesMetadataSamplesCustomScriptsAndHandlesIdCollisions() {
        val tempRoot = Files.createTempDirectory("somnia_voice_share_test_").toFile()
        try {
            val srcDir = File(tempRoot, "source").apply { mkdirs() }
            val exportDir = File(tempRoot, "exports").apply { mkdirs() }
            val targetDirNoCollision = File(tempRoot, "receiver_clean").apply { mkdirs() }
            val targetDirWithCollision = File(tempRoot, "receiver_collision").apply { mkdirs() }

            val mainSampleBytes = byteArrayOf(0x52, 0x49, 0x46, 0x46, 1, 2, 3, 4, 5, 6)
            val excitedSampleBytes = byteArrayOf(0x52, 0x49, 0x46, 0x46, 10, 20, 30, 40)
            val sleepySampleBytes = byteArrayOf(0x52, 0x49, 0x46, 0x46, 99, 98, 97)

            val mainSample = File(srcDir, "dad_calm.wav").apply { writeBytes(mainSampleBytes) }
            val excitedSample = File(srcDir, "dad_excited.m4a").apply { writeBytes(excitedSampleBytes) }
            val sleepySample = File(srcDir, "dad_sleepy.wav").apply { writeBytes(sleepySampleBytes) }

            val voice = VoiceProfile(
                id = "voice_dad_01",
                nameFa = "صدای بابا",
                nameEn = "Dad Voice",
                sampleSeconds = 28,
                isReady = true,
                sampleFilePath = mainSample.absolutePath,
                moodSamples = mapOf(
                    VoiceMood.EXCITED to excitedSample.absolutePath,
                    VoiceMood.SLEEPY to sleepySample.absolutePath
                ),
                geminiVoiceId = "preset_warm_dad",
                customMoodScripts = mapOf(
                    VoiceMood.CALM to "متن اختصاصی آرام برای ضبط صدای بابا",
                    VoiceMood.EXCITED to "وای چه قصه هیجان‌انگیزی!"
                )
            )

            // Export
            val exportResult = SomniaShareManager.exportVoiceBundle(voice, exportDir)
            assertEquals(ShareBundleType.VOICE, exportResult.type)
            assertTrue(exportResult.file.exists())
            assertTrue(exportResult.file.name.endsWith(".somniavoice"))
            assertEquals(1, exportResult.includedVoicesCount)
            assertEquals(0, exportResult.includedCoversCount)
            assertEquals(3, exportResult.includedAudioCount)

            // Verify manifest has no absolute local paths
            ZipFile(exportResult.file).use { zf ->
                val manifestEntry = zf.getEntry(SomniaShareManager.MANIFEST_ENTRY)
                assertNotNull(manifestEntry)
                val manifestText = zf.getInputStream(manifestEntry).bufferedReader(Charsets.UTF_8).readText()
                assertFalse("Manifest must not leak source dir path", manifestText.contains(srcDir.absolutePath))
                assertFalse("Manifest must not leak tempRoot path", manifestText.contains(tempRoot.absolutePath))
                assertTrue(manifestText.contains("voices/sample.wav"))
                assertTrue(manifestText.contains("voices/mood_excited.m4a"))
                assertTrue(manifestText.contains("voices/mood_sleepy.wav"))
            }

            // Import without collision
            val cleanImport = SomniaShareManager.importBundle(
                bundleFile = exportResult.file,
                targetFilesDir = targetDirNoCollision
            )
            assertEquals(ShareBundleType.VOICE, cleanImport.type)
            assertNull(cleanImport.importedStory)
            assertEquals(1, cleanImport.importedVoices.size)
            assertTrue(cleanImport.summaryEn.contains("Dad Voice"))
            assertTrue(cleanImport.summaryFa.contains("صدای بابا"))

            val imported = cleanImport.importedVoices.first()
            assertEquals("voice_dad_01", imported.id)
            assertEquals("صدای بابا", imported.nameFa)
            assertEquals("Dad Voice", imported.nameEn)
            assertEquals(28, imported.sampleSeconds)
            assertTrue(imported.isReady)
            assertEquals("preset_warm_dad", imported.geminiVoiceId)
            assertEquals(voice.customMoodScripts, imported.customMoodScripts)

            assertNotNull(imported.sampleFilePath)
            val importedMainFile = File(imported.sampleFilePath!!)
            assertTrue(importedMainFile.exists())
            assertTrue(importedMainFile.canonicalPath.startsWith(File(targetDirNoCollision, "voices").canonicalPath))
            assertArrayEquals(mainSampleBytes, importedMainFile.readBytes())

            val importedExcitedFile = File(imported.moodSamples[VoiceMood.EXCITED]!!)
            assertTrue(importedExcitedFile.exists())
            assertArrayEquals(excitedSampleBytes, importedExcitedFile.readBytes())

            val importedSleepyFile = File(imported.moodSamples[VoiceMood.SLEEPY]!!)
            assertTrue(importedSleepyFile.exists())
            assertArrayEquals(sleepySampleBytes, importedSleepyFile.readBytes())

            // Import WITH ID collision -> must remap voice ID and not overwrite existing file
            val existingVoiceFile = File(File(targetDirWithCollision, "voices").apply { mkdirs() }, "voice_dad_01.wav")
            val sentinelBytes = byteArrayOf(7, 7, 7, 7)
            existingVoiceFile.writeBytes(sentinelBytes)

            val collisionImport = SomniaShareManager.importBundle(
                bundleFile = exportResult.file,
                targetFilesDir = targetDirWithCollision,
                existingVoiceIds = setOf("voice_dad_01")
            )
            val remappedVoice = collisionImport.importedVoices.first()
            assertNotEquals("voice_dad_01", remappedVoice.id)
            assertTrue(remappedVoice.id.startsWith("voice_dad_01_shared_"))
            assertArrayEquals(sentinelBytes, existingVoiceFile.readBytes())
            assertArrayEquals(mainSampleBytes, File(remappedVoice.sampleFilePath!!).readBytes())
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun storyBundleRoundTripWithTwoChosenVoicesPreservesCoversAudioSyncSidecarAndExcludesUnchosen() {
        val tempRoot = Files.createTempDirectory("somnia_story_share_test_").toFile()
        try {
            val srcDir = File(tempRoot, "source").apply { mkdirs() }
            val exportDir = File(tempRoot, "exports").apply { mkdirs() }
            val targetDir = File(tempRoot, "receiver").apply { mkdirs() }

            // Create 3 scene cover images
            val cover0Bytes = byteArrayOf(-1, -40, -1, 10, 11, 12)
            val cover1Bytes = byteArrayOf(-1, -40, -1, 20, 21, 22)
            val cover2Bytes = byteArrayOf(-1, -40, -1, 30, 31, 32)
            val cover0 = File(srcDir, "scene_0.jpg").apply { writeBytes(cover0Bytes) }
            val cover1 = File(srcDir, "scene_1.jpg").apply { writeBytes(cover1Bytes) }
            val cover2 = File(srcDir, "scene_2.jpg").apply { writeBytes(cover2Bytes) }

            // Create voice samples for 3 voices (2 chosen, 1 unchosen)
            val dadSampleBytes = byteArrayOf(1, 2, 3, 4)
            val momSampleBytes = byteArrayOf(5, 6, 7, 8)
            val grandmaSampleBytes = byteArrayOf(9, 10, 11, 12)
            val dadSample = File(srcDir, "dad.wav").apply { writeBytes(dadSampleBytes) }
            val momSample = File(srcDir, "mom.wav").apply { writeBytes(momSampleBytes) }
            val grandmaSample = File(srcDir, "grandma.wav").apply { writeBytes(grandmaSampleBytes) }

            val dadVoice = VoiceProfile(
                id = "voice_dad",
                nameFa = "بابا",
                nameEn = "Dad",
                sampleSeconds = 20,
                isReady = true,
                sampleFilePath = dadSample.absolutePath
            )
            val momVoice = VoiceProfile(
                id = "voice_mom",
                nameFa = "مامان",
                nameEn = "Mom",
                sampleSeconds = 22,
                isReady = true,
                sampleFilePath = momSample.absolutePath
            )
            val grandmaVoice = VoiceProfile(
                id = "voice_grandma",
                nameFa = "مادربزرگ",
                nameEn = "Grandma",
                sampleSeconds = 18,
                isReady = true,
                sampleFilePath = grandmaSample.absolutePath
            )

            // Create generated story audio + .sync.json sidecars for all 3 voices
            val dadAudioBytes = byteArrayOf(0x52, 0x49, 0x46, 0x46, 41, 42, 43)
            val momAudioBytes = byteArrayOf(0x52, 0x49, 0x46, 0x46, 51, 52, 53)
            val grandmaAudioBytes = byteArrayOf(0x52, 0x49, 0x46, 0x46, 61, 62, 63)

            val dadAudio = File(srcDir, "story_dad.wav").apply { writeBytes(dadAudioBytes) }
            val momAudio = File(srcDir, "story_mom.wav").apply { writeBytes(momAudioBytes) }
            val grandmaAudio = File(srcDir, "story_grandma.wav").apply { writeBytes(grandmaAudioBytes) }

            val dadSyncContent = """{"totalMs":12000,"totalChars":120,"segments":[{"startMs":0,"endMs":12000,"charStart":0,"charEnd":120}]}"""
            val momSyncContent = """{"totalMs":13000,"totalChars":120,"segments":[{"startMs":0,"endMs":13000,"charStart":0,"charEnd":120}]}"""
            File("${dadAudio.absolutePath}.sync.json").writeText(dadSyncContent, Charsets.UTF_8)
            File("${momAudio.absolutePath}.sync.json").writeText(momSyncContent, Charsets.UTF_8)
            File("${grandmaAudio.absolutePath}.sync.json").writeText("""{"totalMs":9000,"totalChars":120,"segments":[]}""", Charsets.UTF_8)

            val scenes = listOf(
                StoryScene(0, "Scene one under the silver moon.", "Prompt 0", IllustrationMotif.SILVER_BUNNY, cover0.absolutePath),
                StoryScene(1, "Scene two across the mossy hill.", "Prompt 1", IllustrationMotif.SLEEPING_FOX, cover1.absolutePath),
                StoryScene(2, "Scene three drifting into sweet dreams.", "Prompt 2", IllustrationMotif.MOON_BEAR, cover2.absolutePath)
            )
            val story = Story(
                id = "story_moon_bunny",
                title = "Silver Moon Bunny",
                text = "Scene one under the silver moon.\nScene two across the mossy hill.\nScene three drifting into sweet dreams.",
                language = StoryLanguage.EN,
                durationMinutes = 7,
                enabledVoiceIds = listOf(dadVoice.id, momVoice.id, grandmaVoice.id),
                isAudioReady = true,
                illustration = StoryIllustration(
                    prompt = "Prompt 0",
                    motif = IllustrationMotif.SILVER_BUNNY,
                    localImagePath = cover0.absolutePath
                ),
                scenes = scenes,
                audioPathsByVoice = mapOf(
                    dadVoice.id to dadAudio.absolutePath,
                    momVoice.id to momAudio.absolutePath,
                    grandmaVoice.id to grandmaAudio.absolutePath
                ),
                defaultVoiceId = momVoice.id
            )

            // Export with ONLY dadVoice and momVoice (grandmaVoice is unchosen)
            val exportResult = SomniaShareManager.exportStoryBundle(
                story = story,
                chosenVoices = listOf(dadVoice, momVoice),
                outputDir = exportDir
            )
            assertEquals(ShareBundleType.STORY, exportResult.type)
            assertTrue(exportResult.file.exists())
            assertTrue(exportResult.file.name.endsWith(".somniastory"))
            assertEquals(2, exportResult.includedVoicesCount)
            assertEquals(3, exportResult.includedCoversCount)
            assertEquals(2, exportResult.includedAudioCount)

            // Verify manifest has no absolute paths and no unchosen voice references
            ZipFile(exportResult.file).use { zf ->
                val manifestEntry = zf.getEntry(SomniaShareManager.MANIFEST_ENTRY)
                assertNotNull(manifestEntry)
                val manifestText = zf.getInputStream(manifestEntry).bufferedReader(Charsets.UTF_8).readText()
                assertFalse("Manifest must not contain source absolute path", manifestText.contains(srcDir.absolutePath))
                assertFalse("Manifest must not contain tempRoot absolute path", manifestText.contains(tempRoot.absolutePath))
                assertFalse("Unchosen voice must be excluded from manifest", manifestText.contains("voice_grandma"))
                assertNull("Unchosen voice audio must not be in ZIP", zf.getEntry("audio/voice_grandma.wav"))
                assertNotNull(zf.getEntry("covers/s0.jpg"))
                assertNotNull(zf.getEntry("covers/s1.jpg"))
                assertNotNull(zf.getEntry("covers/s2.jpg"))
                assertNotNull(zf.getEntry("audio/voice_dad.wav"))
                assertNotNull(zf.getEntry("audio/voice_dad.wav.sync.json"))
                assertNotNull(zf.getEntry("audio/voice_mom.wav"))
                assertNotNull(zf.getEntry("audio/voice_mom.wav.sync.json"))
            }

            // Import with existing story ID AND one colliding voice ID (voice_mom)
            val importResult = SomniaShareManager.importBundle(
                bundleFile = exportResult.file,
                targetFilesDir = targetDir,
                existingVoiceIds = setOf("voice_mom"),
                existingStoryIds = setOf("story_moon_bunny")
            )
            assertEquals(ShareBundleType.STORY, importResult.type)
            assertNotNull(importResult.importedStory)
            assertEquals(2, importResult.importedVoices.size)
            assertTrue(importResult.summaryEn.contains("Silver Moon Bunny"))
            assertTrue(importResult.summaryFa.contains("Silver Moon Bunny"))

            val importedStory = importResult.importedStory!!
            assertNotEquals("story_moon_bunny", importedStory.id)
            assertTrue(importedStory.id.startsWith("story_moon_bunny_shared_"))
            assertEquals(story.title, importedStory.title)
            assertEquals(story.text, importedStory.text)
            assertEquals(StoryLanguage.EN, importedStory.language)
            assertEquals(7, importedStory.durationMinutes)
            assertEquals(3, importedStory.scenes.size)

            // Verify all 3 scene covers were extracted intact
            assertArrayEquals(cover0Bytes, File(importedStory.scenes[0].localImagePath!!).readBytes())
            assertArrayEquals(cover1Bytes, File(importedStory.scenes[1].localImagePath!!).readBytes())
            assertArrayEquals(cover2Bytes, File(importedStory.scenes[2].localImagePath!!).readBytes())
            assertEquals(importedStory.scenes[0].localImagePath, importedStory.illustration.localImagePath)

            // Verify voice_dad kept its ID while voice_mom was remapped
            val importedDad = importResult.importedVoices.first { it.nameEn == "Dad" }
            val importedMom = importResult.importedVoices.first { it.nameEn == "Mom" }
            assertEquals("voice_dad", importedDad.id)
            assertNotEquals("voice_mom", importedMom.id)
            assertTrue(importedMom.id.startsWith("voice_mom_shared_"))
            assertArrayEquals(dadSampleBytes, File(importedDad.sampleFilePath!!).readBytes())
            assertArrayEquals(momSampleBytes, File(importedMom.sampleFilePath!!).readBytes())

            // Verify enabledVoiceIds, defaultVoiceId, audioPathsByVoice, and .sync.json sidecars are all remapped
            assertEquals(listOf(importedDad.id, importedMom.id), importedStory.enabledVoiceIds)
            assertEquals(importedMom.id, importedStory.defaultVoiceId)
            assertFalse(importedStory.audioPathsByVoice.containsKey("voice_grandma"))

            val importedDadAudioPath = importedStory.audioPathsByVoice[importedDad.id]
            val importedMomAudioPath = importedStory.audioPathsByVoice[importedMom.id]
            assertNotNull(importedDadAudioPath)
            assertNotNull(importedMomAudioPath)
            assertArrayEquals(dadAudioBytes, File(importedDadAudioPath!!).readBytes())
            assertArrayEquals(momAudioBytes, File(importedMomAudioPath!!).readBytes())

            val importedDadSync = File("$importedDadAudioPath.sync.json")
            val importedMomSync = File("$importedMomAudioPath.sync.json")
            assertTrue(importedDadSync.exists())
            assertTrue(importedMomSync.exists())
            assertEquals(dadSyncContent, importedDadSync.readText(Charsets.UTF_8))
            assertEquals(momSyncContent, importedMomSync.readText(Charsets.UTF_8))
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun maliciousZipSlipBundleIsRejectedWithoutWritingOutsideTargetDir() {
        val tempRoot = Files.createTempDirectory("somnia_zipslip_test_").toFile()
        try {
            val maliciousZip = File(tempRoot, "evil.somniavoice")
            val targetDir = File(tempRoot, "app_files").apply { mkdirs() }
            val escapedFile = File(tempRoot, "pwned.txt")

            ZipOutputStream(FileOutputStream(maliciousZip)).use { zos ->
                zos.putNextEntry(ZipEntry("../pwned.txt"))
                zos.write("malicious payload".toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                zos.putNextEntry(ZipEntry(SomniaShareManager.MANIFEST_ENTRY))
                zos.write("""{"formatVersion":1,"bundleType":"VOICE","voice":{"id":"v1","nameFa":"تست","nameEn":"Test"}}""".toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            try {
                SomniaShareManager.importBundle(maliciousZip, targetDir)
                fail("Expected SecurityException for zip-slip entry")
            } catch (_: SecurityException) {
                // Expected
            }

            assertFalse("Escaped file must never be created", escapedFile.exists())
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
