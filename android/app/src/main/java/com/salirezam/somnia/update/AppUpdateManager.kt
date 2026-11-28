package com.salirezam.somnia.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.salirezam.somnia.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class AppUpdateInfo(
    val versionName: String,
    val tagName: String,
    val releaseUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long,
    val releaseNotes: String,
    val sha256DownloadUrl: String? = null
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

    private val SEMVER_TAG_REGEX = Regex("^v\\d+\\.\\d+\\.\\d+$")
    private val ALLOWED_DOWNLOAD_HOSTS = setOf(
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com"
    )

    /**
     * Validates that [urlStr] uses HTTPS and targets an allow-listed GitHub release asset host.
     */
    fun isAllowedDownloadUrl(urlStr: String): Boolean {
        val parsed = runCatching { URL(urlStr.trim()) }.getOrNull() ?: return false
        if (!parsed.protocol.equals("https", ignoreCase = true)) return false
        val host = parsed.host.lowercase()
        return host in ALLOWED_DOWNLOAD_HOSTS
    }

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
     * Parses a `<sha256>  <filename>` or bare `<sha256>` checksum text and returns the expected
     * lowercase 64-char hex digest for [apkFileName], or `null` if not found.
     */
    internal fun parseExpectedSha256(checksumText: String, apkFileName: String): String? {
        val hexRegex = Regex("^[0-9a-fA-F]{64}$")
        val lines = checksumText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        for (line in lines) {
            val parts = line.split(Regex("\\s+"))
            if (parts.size >= 2 && hexRegex.matches(parts[0])) {
                val filePart = parts.last().removePrefix("*")
                if (filePart.equals(apkFileName, ignoreCase = true)) {
                    return parts[0].lowercase()
                }
            }
        }
        // Single-file `.sha256` containing only a 64-char digest
        if (lines.size == 1 && hexRegex.matches(lines[0])) {
            return lines[0].lowercase()
        }
        return null
    }

    /**
     * Selects the best matching APK asset from GitHub Release assets for the device's [supportedAbis],
     * falling back to `universal.apk` or the first `.apk` asset. Only allows allow-listed HTTPS URLs.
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
            if (name.endsWith(".apk", ignoreCase = true) && isAllowedDownloadUrl(url)) {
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

    internal fun findChecksumAssetUrl(assets: JSONArray, apkFileName: String): String? {
        var sumsUrl: String? = null
        for (i in 0 until assets.length()) {
            val obj = assets.optJSONObject(i) ?: continue
            val name = obj.optString("name", "")
            val url = obj.optString("browser_download_url", "")
            if (!isAllowedDownloadUrl(url)) continue
            if (name.equals("$apkFileName.sha256", ignoreCase = true)) {
                return url
            }
            if (name.equals("SHA256SUMS.txt", ignoreCase = true)) {
                sumsUrl = url
            }
        }
        return sumsUrl
    }

    /**
     * Queries GitHub Releases `/releases/latest` and returns [AppUpdateInfo] if a newer stable
     * release than [currentVersion] is available, or `null` if already on the latest version.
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
            if (root.optBoolean("draft", false) || root.optBoolean("prerelease", false)) {
                return@withContext Result.success(null)
            }
            val tagName = root.optString("tag_name", "").trim()
            if (!SEMVER_TAG_REGEX.matches(tagName)) {
                return@withContext Result.success(null)
            }
            val cleanVersion = tagName.removePrefix("v")

            if (compareSemVer(cleanVersion, currentVersion) <= 0) {
                return@withContext Result.success(null)
            }

            val releaseUrl = root.optString("html_url", "$GITHUB_REPO_URL/releases/latest")
            val releaseNotes = root.optString("body", "").trim()
            val assets = root.optJSONArray("assets") ?: JSONArray()
            val bestApk = selectBestApkAsset(assets, supportedAbis)
            val shaUrl = bestApk?.first?.let { findChecksumAssetUrl(assets, it) }

            Result.success(
                AppUpdateInfo(
                    versionName = cleanVersion,
                    tagName = tagName,
                    releaseUrl = releaseUrl,
                    apkDownloadUrl = bestApk?.second,
                    apkFileName = bestApk?.first,
                    apkSizeBytes = bestApk?.third ?: 0L,
                    releaseNotes = releaseNotes,
                    sha256DownloadUrl = shaUrl
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun openAllowedHttpsConnection(initialUrl: String, readTimeoutMs: Int): HttpURLConnection {
        var currentUrl = initialUrl
        for (redirect in 0..5) {
            if (!isAllowedDownloadUrl(currentUrl)) {
                throw SecurityException("Blocked disallowed update URL host/scheme")
            }
            val c = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = readTimeoutMs
                instanceFollowRedirects = false
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Somnia-Android")
            }
            val code = c.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val loc = c.getHeaderField("Location")
                    ?: throw IllegalStateException("Redirect missing Location header")
                c.disconnect()
                currentUrl = if (loc.startsWith("http", ignoreCase = true)) {
                    loc
                } else {
                    URL(URL(currentUrl), loc).toString()
                }
                continue
            }
            return c
        }
        throw IllegalStateException("Too many redirects while downloading update")
    }

    /**
     * Downloads the release APK atomically into `cacheDir/updates/`, verifies its SHA-256 checksum
     * (when published) and strictly verifies its package name, versionCode (> installed), and
     * signing certificate SHA-256 against the currently running app before returning.
     */
    suspend fun downloadUpdateApk(
        context: Context,
        update: AppUpdateInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val downloadUrl = update.apkDownloadUrl
            ?: return@withContext Result.failure(IllegalStateException("No verified APK asset in release"))
        if (!isAllowedDownloadUrl(downloadUrl)) {
            return@withContext Result.failure(SecurityException("Disallowed APK download URL"))
        }
        val rawFileName = update.apkFileName ?: "Somnia-${update.versionName}.apk"
        val fileName = rawFileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")

        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val destFile = File(updatesDir, fileName)
        val tmpFile = File(updatesDir, "$fileName.tmp")

        try {
            // Optional defense-in-depth: fetch expected SHA-256 from release checksum asset
            val expectedSha256: String? = update.sha256DownloadUrl?.let { shaUrl ->
                val shaConn = openAllowedHttpsConnection(shaUrl, readTimeoutMs = 15_000)
                try {
                    if (shaConn.responseCode in 200..299) {
                        val txt = shaConn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                        parseExpectedSha256(txt, rawFileName)
                    } else null
                } finally {
                    shaConn.disconnect()
                }
            }

            val activeConn = openAllowedHttpsConnection(downloadUrl, readTimeoutMs = 120_000)
            if (activeConn.responseCode !in 200..299) {
                val errCode = activeConn.responseCode
                activeConn.disconnect()
                return@withContext Result.failure(IllegalStateException("Download HTTP $errCode"))
            }

            val totalBytes = activeConn.contentLengthLong.takeIf { it > 0L } ?: update.apkSizeBytes
            var downloaded = 0L
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(32_768)
            activeConn.inputStream.use { input ->
                tmpFile.outputStream().use { output ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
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

            val actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
            if (expectedSha256 != null && !actualSha256.equals(expectedSha256, ignoreCase = true)) {
                tmpFile.delete()
                return@withContext Result.failure(
                    SecurityException("APK SHA-256 checksum mismatch; file deleted")
                )
            }

            if (destFile.exists()) destFile.delete()
            if (!tmpFile.renameTo(destFile)) {
                tmpFile.copyTo(destFile, overwrite = true)
                tmpFile.delete()
            }

            // Mandatory cryptographic verification: package name, monotonic versionCode, and pinned signer
            val verifyError = verifyDownloadedApk(context, destFile)
            if (verifyError != null) {
                runCatching { destFile.delete() }
                return@withContext Result.failure(SecurityException(verifyError))
            }

            Result.success(destFile)
        } catch (e: Exception) {
            runCatching { tmpFile.delete() }
            runCatching { destFile.delete() }
            Result.failure(e)
        }
    }

    /**
     * Verifies [apkFile] before installation:
     * 1. `packageName == context.packageName`
     * 2. `versionCode > BuildConfig.VERSION_CODE` (prevents downgrade attacks)
     * 3. Signing certificate SHA-256 matches the currently installed app's own signing certificate.
     *
     * Returns `null` if valid, or a descriptive error message if verification fails.
     */
    fun verifyDownloadedApk(context: Context, apkFile: File): String? {
        if (!apkFile.exists() || apkFile.length() < 1_000_000L) {
            return "Update APK missing or corrupted"
        }
        val pm = context.packageManager
        val installedSigners = getInstalledSigningSha256s(pm, context.packageName)
        if (installedSigners.isEmpty()) {
            return "Could not read installed app signing certificate"
        }

        val archiveInfo = getArchivePackageInfo(pm, apkFile.absolutePath)
            ?: return "Downloaded file is not a valid Android APK"

        if (archiveInfo.packageName != context.packageName) {
            return "APK package name mismatch (${archiveInfo.packageName})"
        }

        val archiveVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archiveInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            archiveInfo.versionCode.toLong()
        }
        if (archiveVersionCode <= BuildConfig.VERSION_CODE.toLong()) {
            return "Update APK versionCode ($archiveVersionCode) is not newer than installed (${BuildConfig.VERSION_CODE})"
        }

        val archiveSigners = extractSigningSha256s(archiveInfo)
        if (archiveSigners.isEmpty()) {
            return "Update APK has no verifiable signing certificate"
        }
        val signerMatches = archiveSigners.any { it in installedSigners }
        if (!signerMatches) {
            return "Update APK signing certificate does not match installed Somnia app"
        }
        return null
    }

    private fun getInstalledSigningSha256s(pm: PackageManager, packageName: String): Set<String> {
        val pkgInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
            }
        }.getOrNull() ?: return emptySet()
        return extractSigningSha256s(pkgInfo)
    }

    private fun getArchivePackageInfo(pm: PackageManager, apkPath: String): PackageInfo? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageArchiveInfo(apkPath, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkPath, PackageManager.GET_SIGNATURES)
            }
        }.getOrNull()
    }

    private fun extractSigningSha256s(info: PackageInfo): Set<String> {
        val sigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo ?: return emptySet()
            if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners
            else signingInfo.signingCertificateHistory
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        } ?: return emptySet()

        val md = MessageDigest.getInstance("SHA-256")
        return sigs.map { sig ->
            md.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
        }.toSet()
    }

    /**
     * Re-verifies [apkFile] signature & version, then launches Android's package installer.
     * Returns `true` if the installer launched, or `false` if permission settings were opened.
     */
    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        val verifyError = verifyDownloadedApk(context, apkFile)
        if (verifyError != null) {
            runCatching { apkFile.delete() }
            throw SecurityException(verifyError)
        }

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
