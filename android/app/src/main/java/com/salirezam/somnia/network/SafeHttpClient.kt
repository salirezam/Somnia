package com.salirezam.somnia.network

import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Shared HTTPS download helper enforcing:
 * - HTTPS-only URLs and redirects (up to 6 hops)
 * - Optional host validator predicate on every redirect hop
 * - Streaming maximum byte cap (never unbounded)
 * - Atomic `.tmp` -> rename file persistence + optional SHA-256 digest calculation
 */
object SafeHttpClient {

    data class DownloadResult(
        val file: File,
        val bytesWritten: Long,
        val sha256Hex: String
    )

    fun isHttpsUrl(urlStr: String): Boolean {
        val parsed = runCatching { URL(urlStr.trim()) }.getOrNull() ?: return false
        return parsed.protocol.equals("https", ignoreCase = true)
    }

    fun openSafeHttpsConnection(
        initialUrl: String,
        urlValidator: (String) -> Boolean = ::isHttpsUrl,
        connectTimeoutMs: Int = 20_000,
        readTimeoutMs: Int = 120_000,
        userAgent: String = "Somnia-Android"
    ): HttpURLConnection {
        var currentUrl = initialUrl.trim()
        for (redirect in 0..5) {
            if (!urlValidator(currentUrl)) {
                throw SecurityException("Blocked disallowed download URL host or scheme")
            }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                instanceFollowRedirects = false
                requestMethod = "GET"
                setRequestProperty("User-Agent", userAgent)
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val loc = conn.getHeaderField("Location")
                    ?: throw IllegalStateException("Redirect missing Location header")
                conn.disconnect()
                currentUrl = if (loc.startsWith("http", ignoreCase = true)) {
                    loc
                } else {
                    URL(URL(currentUrl), loc).toString()
                }
                continue
            }
            return conn
        }
        throw IllegalStateException("Too many redirects while downloading")
    }

    fun downloadFileAtomically(
        urlStr: String,
        destFile: File,
        maxBytes: Long,
        minBytes: Long = 1L,
        urlValidator: (String) -> Boolean = ::isHttpsUrl,
        readTimeoutMs: Int = 120_000,
        onProgress: ((downloadedBytes: Long, totalBytes: Long) -> Unit)? = null
    ): DownloadResult {
        destFile.parentFile?.mkdirs()
        val tmpFile = File(destFile.parentFile, "${destFile.name}.tmp")
        val conn = openSafeHttpsConnection(
            initialUrl = urlStr,
            urlValidator = urlValidator,
            readTimeoutMs = readTimeoutMs
        )
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("Download HTTP $code")
            }
            val contentLen = conn.contentLengthLong
            if (contentLen > maxBytes) {
                throw SecurityException("Download exceeds $maxBytes byte limit")
            }
            val md = MessageDigest.getInstance("SHA-256")
            val buf = ByteArray(32_768)
            var total = 0L
            conn.inputStream.use { input ->
                tmpFile.outputStream().use { output ->
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > maxBytes) {
                            throw SecurityException("Download exceeded $maxBytes byte limit")
                        }
                        output.write(buf, 0, read)
                        md.update(buf, 0, read)
                        onProgress?.invoke(total, contentLen)
                    }
                    output.flush()
                }
            }
            if (!tmpFile.exists() || total < minBytes) {
                throw IllegalStateException("Downloaded file is incomplete ($total bytes)")
            }
            if (destFile.exists()) destFile.delete()
            if (!tmpFile.renameTo(destFile)) {
                tmpFile.copyTo(destFile, overwrite = true)
                tmpFile.delete()
            }
            val sha256 = md.digest().joinToString("") { "%02x".format(it) }
            return DownloadResult(file = destFile, bytesWritten = total, sha256Hex = sha256)
        } catch (e: Exception) {
            runCatching { tmpFile.delete() }
            throw e
        } finally {
            conn.disconnect()
        }
    }
}
