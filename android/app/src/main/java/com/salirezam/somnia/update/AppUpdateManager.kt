package com.salirezam.somnia.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val versionName: String,
    val tagName: String,
    val releaseUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long,
    val releaseNotes: String
)

object AppUpdateManager {
    const val GITHUB_OWNER = "salirezam"
    const val GITHUB_REPO = "Somnia"
    const val GITHUB_REPO_URL = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO"
    const val AUTHOR_NAME_EN = "Alireza Mohammadi"
    const val AUTHOR_NAME_FA = "علیرضا محمدی"
    const val AUTHOR_GITHUB_URL = "https://github.com/$GITHUB_OWNER"
    const val LICENSE_URL = "$GITHUB_REPO_URL/blob/main/LICENSE"
    private const val LATEST_RELEASE_API_URL =
        "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"

    /**
     * Compares two semantic version strings (e.g., "v0.2.1" vs "0.2.0").
     * Returns > 0 if [latest] is newer than [current], 0 if equal, < 0 if older.
     */
    fun compareSemVer(latest: String, current: String): Int {
        fun parseParts(v: String): List<Int> = v.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .split('.')
            .map { it.toIntOrNull() ?: 0 }

        val a = parseParts(latest)
        val b = parseParts(current)
        val maxLen = maxOf(a.size, b.size)
        for (i in 0 until maxLen) {
            val ai = a.getOrElse(i) { 0 }
            val bi = b.getOrElse(i) { 0 }
            if (ai != bi) return ai.compareTo(bi)
        }
        return 0
    }

    /**
     * Selects the best matching APK asset from GitHub Release assets for the device's [supportedAbis],
     * falling back to `universal.apk` or the first `.apk` asset.
     */
    internal fun selectBestApkAsset(
        assets: JSONArray,
        supportedAbis: List<String>
    ): Triple<String, String, Long>? {
        val apkAssets = mutableListOf<Triple<String, String, Long>>()
        for (i in 0 until assets.length()) {
            val obj = assets.optJSONObject(i) ?: continue
            val name = obj.optString("name", "")
            val url = obj.optString("browser_download_url", "")
            val size = obj.optLong("size", 0L)
            if (name.endsWith(".apk", ignoreCase = true) && url.startsWith("http")) {
                apkAssets.add(Triple(name, url, size))
            }
        }
        if (apkAssets.isEmpty()) return null

        for (abi in supportedAbis) {
            val match = apkAssets.firstOrNull { (name, _, _) ->
                name.contains(abi, ignoreCase = true)
            }
            if (match != null) return match
        }

        return apkAssets.firstOrNull { (name, _, _) ->
            name.contains("universal", ignoreCase = true)
        } ?: apkAssets.first()
    }

    /**
     * Queries GitHub Releases `/releases/latest` and returns [AppUpdateInfo] if a newer version
     * than [currentVersion] is available, or `null` if already on the latest version.
     */
    suspend fun checkForUpdate(
        currentVersion: String,
        supportedAbis: List<String> = Build.SUPPORTED_ABIS.toList()
    ): Result<AppUpdateInfo?> = withContext(Dispatchers.IO) {
        try {
            val conn = (URL(LATEST_RELEASE_API_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 15_000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Somnia-Android/$currentVersion")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return@withContext Result.failure(IllegalStateException("GitHub API HTTP $code"))
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            conn.disconnect()

            val root = JSONObject(body)
            val tagName = root.optString("tag_name", "").trim()
            if (tagName.isEmpty()) return@withContext Result.success(null)
            val cleanVersion = tagName.removePrefix("v").removePrefix("V")

            if (compareSemVer(cleanVersion, currentVersion) <= 0) {
                return@withContext Result.success(null)
            }

            val releaseUrl = root.optString("html_url", "$GITHUB_REPO_URL/releases/latest")
            val releaseNotes = root.optString("body", "").trim()
            val assets = root.optJSONArray("assets") ?: JSONArray()
            val bestApk = selectBestApkAsset(assets, supportedAbis)

            Result.success(
                AppUpdateInfo(
                    versionName = cleanVersion,
                    tagName = tagName,
                    releaseUrl = releaseUrl,
                    apkDownloadUrl = bestApk?.second,
                    apkFileName = bestApk?.first,
                    apkSizeBytes = bestApk?.third ?: 0L,
                    releaseNotes = releaseNotes
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Downloads the release APK atomically into `cacheDir/updates/` with live byte progress.
     */
    suspend fun downloadUpdateApk(
        context: Context,
        update: AppUpdateInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val downloadUrl = update.apkDownloadUrl
            ?: return@withContext Result.failure(IllegalStateException("No APK asset in release"))
        val fileName = (update.apkFileName ?: "Somnia-${update.versionName}.apk")
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")

        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val destFile = File(updatesDir, fileName)
        val tmpFile = File(updatesDir, "$fileName.tmp")

        try {
            var currentUrl = downloadUrl
            var conn: HttpURLConnection? = null
            for (redirect in 0..5) {
                val c = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20_000
                    readTimeout = 120_000
                    instanceFollowRedirects = false
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "Somnia-Android")
                }
                val code = c.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val loc = c.getHeaderField("Location") ?: break
                    c.disconnect()
                    currentUrl = if (loc.startsWith("http")) loc else URL(URL(currentUrl), loc).toString()
                    continue
                }
                conn = c
                break
            }
            val activeConn = conn ?: return@withContext Result.failure(IllegalStateException("Connection failed"))
            if (activeConn.responseCode !in 200..299) {
                val errCode = activeConn.responseCode
                activeConn.disconnect()
                return@withContext Result.failure(IllegalStateException("Download HTTP $errCode"))
            }

            val totalBytes = activeConn.contentLengthLong.takeIf { it > 0L } ?: update.apkSizeBytes
            var downloaded = 0L
            val buffer = ByteArray(32_768)
            activeConn.inputStream.use { input ->
                tmpFile.outputStream().use { output ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        onProgress(downloaded, totalBytes)
                    }
                    output.flush()
                }
            }
            activeConn.disconnect()

            if (!tmpFile.exists() || tmpFile.length() < 1_000_000L) {
                tmpFile.delete()
                return@withContext Result.failure(IllegalStateException("Downloaded APK is incomplete"))
            }
            if (destFile.exists()) destFile.delete()
            if (!tmpFile.renameTo(destFile)) {
                tmpFile.copyTo(destFile, overwrite = true)
                tmpFile.delete()
            }
            Result.success(destFile)
        } catch (e: Exception) {
            runCatching { tmpFile.delete() }
            Result.failure(e)
        }
    }

    /**
     * Launches Android's package installer for [apkFile]. If "Install unknown apps" permission
     * is not yet granted on Android 8+, opens the exact app permission settings screen instead.
     * Returns `true` if the installer launched, or `false` if permission settings were opened.
     */
    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(settingsIntent)
            return false
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
        return true
    }
}
