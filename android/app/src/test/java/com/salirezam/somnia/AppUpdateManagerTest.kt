package com.salirezam.somnia

import com.salirezam.somnia.update.AppUpdateManager
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {

    @Test
    fun isAllowedDownloadUrl_enforcesHttpsAndGitHubHostsOnly() {
        assertTrue(AppUpdateManager.isAllowedDownloadUrl("https://github.com/salirezam/Somnia/releases/download/v0.2.1/Somnia-0.2.1-arm64-v8a.apk"))
        assertTrue(AppUpdateManager.isAllowedDownloadUrl("https://objects.githubusercontent.com/github-production-release-asset-123/file.apk"))
        assertTrue(AppUpdateManager.isAllowedDownloadUrl("https://release-assets.githubusercontent.com/some-asset.apk"))

        assertFalse(AppUpdateManager.isAllowedDownloadUrl("http://github.com/salirezam/Somnia/releases/download/v0.2.1/app.apk"))
        assertFalse(AppUpdateManager.isAllowedDownloadUrl("https://evil.example.com/Somnia.apk"))
        assertFalse(AppUpdateManager.isAllowedDownloadUrl("https://github.com.evil.com/Somnia.apk"))
        assertFalse(AppUpdateManager.isAllowedDownloadUrl("file:///data/local/tmp/evil.apk"))
    }

    @Test
    fun parseExpectedSha256_extractsMatchingDigestFromSumsOrSingleFile() {
        val hashA = "a".repeat(64)
        val hashB = "b".repeat(64)
        val sums = "$hashA  Somnia-0.2.1-arm64-v8a.apk\n$hashB  Somnia-0.2.1-universal.apk\n"
        assertEquals(hashA, AppUpdateManager.parseExpectedSha256(sums, "Somnia-0.2.1-arm64-v8a.apk"))
        assertEquals(hashB, AppUpdateManager.parseExpectedSha256(sums, "Somnia-0.2.1-universal.apk"))
        assertNull(AppUpdateManager.parseExpectedSha256(sums, "Somnia-0.2.1-x86.apk"))
        assertEquals(hashA, AppUpdateManager.parseExpectedSha256("$hashA\n", "any.apk"))
    }

    @Test
    fun compareSemVer_handlesMajorMinorPatchAndVPrefix() {
        assertTrue(AppUpdateManager.compareSemVer("v0.2.1", "0.2.0") > 0)
        assertTrue(AppUpdateManager.compareSemVer("0.3.0", "0.2.9") > 0)
        assertTrue(AppUpdateManager.compareSemVer("1.0.0", "v0.9.9") > 0)
        assertEquals(0, AppUpdateManager.compareSemVer("v0.2.0", "0.2.0"))
        assertTrue(AppUpdateManager.compareSemVer("0.1.30", "0.2.0") < 0)
    }

    @Test
    fun selectBestApkAsset_prefersMatchingAbiThenUniversal() {
        val assets = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("name", "Somnia-0.2.1-armeabi-v7a.apk")
                    put("browser_download_url", "https://github.com/salirezam/Somnia/releases/download/v0.2.1/v7a.apk")
                    put("size", 20_000_000L)
                }
            )
            put(
                JSONObject().apply {
                    put("name", "Somnia-0.2.1-arm64-v8a.apk")
                    put("browser_download_url", "https://github.com/salirezam/Somnia/releases/download/v0.2.1/arm64.apk")
                    put("size", 22_000_000L)
                }
            )
            put(
                JSONObject().apply {
                    put("name", "Somnia-0.2.1-universal.apk")
                    put("browser_download_url", "https://github.com/salirezam/Somnia/releases/download/v0.2.1/universal.apk")
                    put("size", 45_000_000L)
                }
            )
            put(
                JSONObject().apply {
                    put("name", "Somnia-0.2.1-arm64-v8a.apk.sha256")
                    put("browser_download_url", "https://github.com/salirezam/Somnia/releases/download/v0.2.1/arm64.sha256")
                    put("size", 90L)
                }
            )
        }

        val arm64Choice = AppUpdateManager.selectBestApkAsset(assets, listOf("arm64-v8a", "armeabi-v7a"))
        assertNotNull(arm64Choice)
        assertEquals("Somnia-0.2.1-arm64-v8a.apk", arm64Choice!!.first)

        val fallbackChoice = AppUpdateManager.selectBestApkAsset(assets, listOf("riscv64"))
        assertNotNull(fallbackChoice)
        assertEquals("Somnia-0.2.1-universal.apk", fallbackChoice!!.first)
    }
}
