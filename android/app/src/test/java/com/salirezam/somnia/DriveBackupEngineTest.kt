package com.salirezam.somnia

import com.salirezam.somnia.cloud.DriveBackupEngine
import com.salirezam.somnia.cloud.RemoteBackupManifest
import com.salirezam.somnia.cloud.RemoteFileEntry
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DriveBackupEngineTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun buildLocalSnapshot_normalizesPaths_discoversSyncSidecars_stripsApiKeys_andProducesStableDigest() {
        val filesDir = tempFolder.newFolder("somnia_files")
        val voicesDir = File(filesDir, "voices").apply { mkdirs() }
        val audioDir = File(filesDir, "audio").apply { mkdirs() }
        val coversDir = File(filesDir, "covers").apply { mkdirs() }

        val voiceFile = File(voicesDir, "voice_dad.wav").apply { writeText("RIFF_VOICE_DAD") }
        val moodFile = File(voicesDir, "voice_dad_sleepy.wav").apply { writeText("RIFF_VOICE_DAD_SLEEPY") }
        val audioFile = File(audioDir, "story_1_voice_dad.wav").apply { writeText("RIFF_STORY_1_AUDIO") }
        val syncSidecar = File(audioDir, "story_1_voice_dad.wav.sync.json").apply {
            writeText("""{"totalMs":12000,"totalChars":100,"segments":[{"startMs":0,"endMs":12000,"charStart":0,"charEnd":100}]}""")
        }
        val coverFile = File(coversDir, "cover_1_s0.jpg").apply { writeText("JPEG_COVER_0") }

        val rawState = JSONObject().apply {
            put("uiLanguage", "FA")
            put("themeMode", "DARK")
            put("geminiApiKey", "AIza-SECRET-GEMINI-KEY")
            put("cloudflareAccountId", "cf-account-secret")
            put("cloudflareApiToken", "cf-token-secret")
            put("voices", JSONArray().put(JSONObject().apply {
                put("id", "voice_dad")
                put("nameFa", "بابا")
                put("nameEn", "Dad")
                put("sampleSeconds", 15)
                put("isReady", true)
                put("sampleFilePath", voiceFile.absolutePath)
                put("moodSamples", JSONObject().apply {
                    put("sleepy", moodFile.absolutePath)
                })
            }))
            put("stories", JSONArray().put(JSONObject().apply {
                put("id", "story_1")
                put("title", "Sleeping Fox")
                put("text", "Once upon a time...")
                put("language", "EN")
                put("durationMinutes", 5)
                put("enabledVoiceIds", JSONArray().put("voice_dad"))
                put("defaultVoiceId", "voice_dad")
                put("isAudioReady", true)
                put("localImagePath", coverFile.absolutePath)
                put("scenes", JSONArray().put(JSONObject().apply {
                    put("index", 0)
                    put("excerpt", "Once upon a time...")
                    put("prompt", "Cozy fox")
                    put("motif", "SLEEPING_FOX")
                    put("localImagePath", coverFile.absolutePath)
                }))
                put("audioPathsByVoice", JSONObject().apply {
                    put("voice_dad", audioFile.absolutePath)
                })
            }))
            put("playlists", JSONArray())
        }.toString()

        val snapNoKeys = DriveBackupEngine.buildLocalSnapshot(filesDir, rawState, includeApiKeys = false)
        val snapNoKeysAgain = DriveBackupEngine.buildLocalSnapshot(filesDir, rawState, includeApiKeys = false)
        val snapWithKeys = DriveBackupEngine.buildLocalSnapshot(filesDir, rawState, includeApiKeys = true)

        // API keys stripped when includeApiKeys = false, kept when true
        assertFalse(snapNoKeys.normalizedStateJson.has("geminiApiKey"))
        assertFalse(snapNoKeys.normalizedStateJson.has("cloudflareAccountId"))
        assertFalse(snapNoKeys.normalizedStateJson.has("cloudflareApiToken"))
        assertEquals("AIza-SECRET-GEMINI-KEY", snapWithKeys.normalizedStateJson.getString("geminiApiKey"))
        assertEquals("cf-account-secret", snapWithKeys.normalizedStateJson.getString("cloudflareAccountId"))
        assertEquals("cf-token-secret", snapWithKeys.normalizedStateJson.getString("cloudflareApiToken"))

        // Paths normalized to forward-slash relative paths
        val normalizedVoice = snapNoKeys.normalizedStateJson.getJSONArray("voices").getJSONObject(0)
        assertEquals("voices/voice_dad.wav", normalizedVoice.getString("sampleFilePath"))
        assertEquals(
            "voices/voice_dad_sleepy.wav",
            normalizedVoice.getJSONObject("moodSamples").getString("sleepy")
        )

        val normalizedStory = snapNoKeys.normalizedStateJson.getJSONArray("stories").getJSONObject(0)
        assertEquals("covers/cover_1_s0.jpg", normalizedStory.getString("localImagePath"))
        assertEquals(
            "covers/cover_1_s0.jpg",
            normalizedStory.getJSONArray("scenes").getJSONObject(0).getString("localImagePath")
        )
        assertEquals(
            "audio/story_1_voice_dad.wav",
            normalizedStory.getJSONObject("audioPathsByVoice").getString("voice_dad")
        )

        // All referenced files + .sync.json sidecar discovered
        val expectedKeys = setOf(
            "voices/voice_dad.wav",
            "voices/voice_dad_sleepy.wav",
            "audio/story_1_voice_dad.wav",
            "audio/story_1_voice_dad.wav.sync.json",
            "covers/cover_1_s0.jpg"
        )
        assertEquals(expectedKeys, snapNoKeys.files.keys)
        assertEquals(syncSidecar.length(), snapNoKeys.files["audio/story_1_voice_dad.wav.sync.json"]?.size)

        // Stable deterministic manifestDigest across repeated calls; differs when API keys are included
        assertEquals(snapNoKeys.manifestDigest, snapNoKeysAgain.manifestDigest)
        assertNotEquals(snapNoKeys.manifestDigest, snapWithKeys.manifestDigest)
    }

    @Test
    fun computeIncrementalDiff_skipsUnchanged_uploadsNewAndModified_deletesRemoved_andDetectsInSync() {
        val filesDir = tempFolder.newFolder("somnia_diff")
        val audioDir = File(filesDir, "audio").apply { mkdirs() }
        val coversDir = File(filesDir, "covers").apply { mkdirs() }

        val unchangedAudio = File(audioDir, "story_1_voice_dad.wav").apply { writeText("UNCHANGED_AUDIO") }
        val modifiedCover = File(coversDir, "cover_1_s0.jpg").apply { writeText("COVER_V1") }

        fun makeState(includeNewAudio: Boolean, newAudioFile: File? = null): String {
            val audioMap = JSONObject().apply {
                put("voice_dad", unchangedAudio.absolutePath)
                if (includeNewAudio && newAudioFile != null) {
                    put("voice_mom", newAudioFile.absolutePath)
                }
            }
            return JSONObject().apply {
                put("voices", JSONArray())
                put("stories", JSONArray().put(JSONObject().apply {
                    put("id", "story_1")
                    put("title", "Moon Bear")
                    put("text", "Goodnight moon bear.")
                    put("language", "EN")
                    put("localImagePath", modifiedCover.absolutePath)
                    put("scenes", JSONArray())
                    put("audioPathsByVoice", audioMap)
                }))
                put("playlists", JSONArray())
            }.toString()
        }

        val initialSnap = DriveBackupEngine.buildLocalSnapshot(filesDir, makeState(false), includeApiKeys = false)

        // Remote matches initialSnap exactly -> isAlreadyInSync == true, nothing to upload or delete
        val matchingRemote = RemoteBackupManifest(
            driveManifestFileId = "manifest_drive_id",
            formatVersion = 1,
            updatedAtMs = 1000L,
            manifestDigest = initialSnap.manifestDigest,
            stateJson = initialSnap.normalizedStateJson,
            files = mapOf(
                "audio/story_1_voice_dad.wav" to RemoteFileEntry(
                    relativePath = "audio/story_1_voice_dad.wav",
                    sha256 = initialSnap.files.getValue("audio/story_1_voice_dad.wav").sha256,
                    size = initialSnap.files.getValue("audio/story_1_voice_dad.wav").size,
                    driveFileId = "drive_id_audio_dad"
                ),
                "covers/cover_1_s0.jpg" to RemoteFileEntry(
                    relativePath = "covers/cover_1_s0.jpg",
                    sha256 = initialSnap.files.getValue("covers/cover_1_s0.jpg").sha256,
                    size = initialSnap.files.getValue("covers/cover_1_s0.jpg").size,
                    driveFileId = "drive_id_cover_1"
                )
            )
        )

        val inSyncDiff = DriveBackupEngine.computeIncrementalDiff(initialSnap, matchingRemote)
        assertTrue(inSyncDiff.isAlreadyInSync)
        assertTrue(inSyncDiff.filesToUpload.isEmpty())
        assertTrue(inSyncDiff.filesToDelete.isEmpty())
        assertEquals("drive_id_audio_dad", inSyncDiff.reusedDriveFileIds["audio/story_1_voice_dad.wav"])

        // Now modify cover, add a new audio file, and include an obsolete file in remote
        modifiedCover.writeText("COVER_V2_MODIFIED")
        val newMomAudio = File(audioDir, "story_1_voice_mom.wav").apply { writeText("NEW_MOM_AUDIO") }
        val updatedSnap = DriveBackupEngine.buildLocalSnapshot(filesDir, makeState(true, newMomAudio), includeApiKeys = false)

        val remoteWithOrphan = matchingRemote.copy(
            files = matchingRemote.files + (
                "audio/old_deleted_story.wav" to RemoteFileEntry(
                    relativePath = "audio/old_deleted_story.wav",
                    sha256 = "deadbeef",
                    size = 42L,
                    driveFileId = "drive_id_orphan"
                )
            )
        )

        val changedDiff = DriveBackupEngine.computeIncrementalDiff(updatedSnap, remoteWithOrphan)
        assertFalse(changedDiff.isAlreadyInSync)
        assertEquals(
            setOf("covers/cover_1_s0.jpg", "audio/story_1_voice_mom.wav"),
            changedDiff.filesToUpload.toSet()
        )
        assertFalse("audio/story_1_voice_dad.wav" in changedDiff.filesToUpload)
        assertEquals(listOf("drive_id_orphan"), changedDiff.filesToDelete)
        assertEquals("drive_id_audio_dad", changedDiff.reusedDriveFileIds["audio/story_1_voice_dad.wav"])
    }

    @Test
    fun mergeStateJson_preservesLocalOnly_addsRemoteOnly_mergesAudioMaps_andResolvesRelativePaths() {
        val filesDir = tempFolder.newFolder("somnia_merge")

        val localDadAudio = File(filesDir, "audio/story_shared_voice_dad.wav").absolutePath
        val localVoicePath = File(filesDir, "voices/voice_local_only.wav").absolutePath

        val localJson = JSONObject().apply {
            put("uiLanguage", "FA")
            put("geminiApiKey", "local-gemini-key")
            put("voices", JSONArray().apply {
                put(JSONObject().apply {
                    put("id", "voice_local_only")
                    put("nameFa", "عمو")
                    put("nameEn", "Uncle")
                    put("sampleSeconds", 12)
                    put("isReady", true)
                    put("sampleFilePath", localVoicePath)
                })
                put(JSONObject().apply {
                    put("id", "voice_dad")
                    put("nameFa", "بابا")
                    put("nameEn", "Dad")
                    put("sampleSeconds", 15)
                    put("isReady", true)
                    put("sampleFilePath", File(filesDir, "voices/voice_dad.wav").absolutePath)
                })
            })
            put("stories", JSONArray().apply {
                put(JSONObject().apply {
                    put("id", "story_local_only")
                    put("title", "Local Lullaby")
                    put("text", "Local story text")
                    put("language", "EN")
                    put("enabledVoiceIds", JSONArray().put("voice_local_only"))
                    put("isAudioReady", false)
                    put("scenes", JSONArray())
                    put("audioPathsByVoice", JSONObject())
                })
                put(JSONObject().apply {
                    put("id", "story_shared")
                    put("title", "Shared Story")
                    put("text", "Shared text")
                    put("language", "EN")
                    put("enabledVoiceIds", JSONArray().put("voice_dad"))
                    put("isAudioReady", true)
                    put("scenes", JSONArray())
                    put("audioPathsByVoice", JSONObject().apply {
                        put("voice_dad", localDadAudio)
                    })
                })
            })
            put("playlists", JSONArray().put(JSONObject().apply {
                put("id", "pl_local")
                put("titleFa", "شبانه")
                put("titleEn", "Bedtime")
                put("entries", JSONArray().put(JSONObject().apply {
                    put("storyId", "story_local_only")
                    put("voiceId", "voice_local_only")
                }))
            }))
        }.toString()

        // Remote state uses relative paths (as stored in Drive manifest)
        val remoteStateObj = JSONObject().apply {
            put("uiLanguage", "EN")
            put("voices", JSONArray().apply {
                put(JSONObject().apply {
                    put("id", "voice_remote_only")
                    put("nameFa", "مامان")
                    put("nameEn", "Mom")
                    put("sampleSeconds", 20)
                    put("isReady", true)
                    put("sampleFilePath", "voices/voice_remote_only.wav")
                })
            })
            put("stories", JSONArray().apply {
                put(JSONObject().apply {
                    put("id", "story_shared")
                    put("title", "Shared Story")
                    put("text", "Shared text")
                    put("language", "EN")
                    put("enabledVoiceIds", JSONArray().put("voice_remote_only"))
                    put("isAudioReady", true)
                    put("localImagePath", "covers/shared_cover.jpg")
                    put("scenes", JSONArray().put(JSONObject().apply {
                        put("index", 0)
                        put("excerpt", "Shared text")
                        put("prompt", "Moon")
                        put("motif", "MOON_BEAR")
                        put("localImagePath", "covers/shared_cover.jpg")
                    }))
                    put("audioPathsByVoice", JSONObject().apply {
                        put("voice_remote_only", "audio/story_shared_voice_mom.wav")
                    })
                })
                put(JSONObject().apply {
                    put("id", "story_remote_only")
                    put("title", "Remote Star")
                    put("text", "Twinkle twinkle")
                    put("language", "EN")
                    put("enabledVoiceIds", JSONArray().put("voice_remote_only"))
                    put("isAudioReady", true)
                    put("scenes", JSONArray())
                    put("audioPathsByVoice", JSONObject().apply {
                        put("voice_remote_only", "audio/story_remote_only_mom.wav")
                    })
                })
            })
            put("playlists", JSONArray().put(JSONObject().apply {
                put("id", "pl_remote")
                put("titleFa", "ستاره‌ها")
                put("titleEn", "Stars")
                put("entries", JSONArray().put(JSONObject().apply {
                    put("storyId", "story_remote_only")
                    put("voiceId", "voice_remote_only")
                }))
            }))
        }

        val mergedJsonStr = DriveBackupEngine.mergeStateJson(localJson, remoteStateObj, filesDir)
        val merged = JSONObject(mergedJsonStr)

        // Preserves local settings & API keys
        assertEquals("FA", merged.getString("uiLanguage"))
        assertEquals("local-gemini-key", merged.getString("geminiApiKey"))

        // Voices: local-only + dad + remote-only (with relative path resolved to filesDir)
        val voicesArr = merged.getJSONArray("voices")
        val voicesById = (0 until voicesArr.length()).associate {
            val o = voicesArr.getJSONObject(it)
            o.getString("id") to o
        }
        assertEquals(setOf("voice_local_only", "voice_dad", "voice_remote_only"), voicesById.keys)
        assertEquals(
            File(filesDir, "voices/voice_remote_only.wav").absolutePath,
            voicesById.getValue("voice_remote_only").getString("sampleFilePath")
        )

        // Stories: local-only + shared + remote-only
        val storiesArr = merged.getJSONArray("stories")
        val storiesById = (0 until storiesArr.length()).associate {
            val o = storiesArr.getJSONObject(it)
            o.getString("id") to o
        }
        assertEquals(setOf("story_local_only", "story_shared", "story_remote_only"), storiesById.keys)

        // Shared story merges audioPathsByVoice from both local & remote and resolves relative paths
        val sharedStory = storiesById.getValue("story_shared")
        val sharedAudioMap = sharedStory.getJSONObject("audioPathsByVoice")
        assertEquals(localDadAudio, sharedAudioMap.getString("voice_dad"))
        assertEquals(
            File(filesDir, "audio/story_shared_voice_mom.wav").absolutePath,
            sharedAudioMap.getString("voice_remote_only")
        )
        assertEquals(
            File(filesDir, "covers/shared_cover.jpg").absolutePath,
            sharedStory.getString("localImagePath")
        )
        assertEquals(
            File(filesDir, "covers/shared_cover.jpg").absolutePath,
            sharedStory.getJSONArray("scenes").getJSONObject(0).getString("localImagePath")
        )

        // Playlists: both local-only and remote-only preserved
        val playlistsArr = merged.getJSONArray("playlists")
        val playlistIds = (0 until playlistsArr.length()).map { playlistsArr.getJSONObject(it).getString("id") }.toSet()
        assertEquals(setOf("pl_local", "pl_remote"), playlistIds)
    }
}
