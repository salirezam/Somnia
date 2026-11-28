package com.salirezam.somnia

import com.salirezam.somnia.update.AppUpdateManager
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {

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
                    put("browser_download_url", "https://example.com/v7a.apk")
                    put("size", 20_000_000L)
                }
            )
            put(
                JSONObject().apply {
                    put("name", "Somnia-0.2.1-arm64-v8a.apk")
                    put("browser_download_url", "https://example.com/arm64.apk")
                    put("size", 22_000_000L)
                }
            )
            put(
                JSONObject().apply {
                    put("name", "Somnia-0.2.1-universal.apk")
                    put("browser_download_url", "https://example.com/universal.apk")
                    put("size", 45_000_000L)
                }
            )
            put(
                JSONObject().apply {
                    put("name", "Somnia-0.2.1-arm64-v8a.apk.sha256")
                    put("browser_download_url", "https://example.com/arm64.sha256")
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
