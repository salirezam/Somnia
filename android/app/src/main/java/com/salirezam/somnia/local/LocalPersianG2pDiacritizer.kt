package com.salirezam.somnia.local

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import com.salirezam.somnia.network.PersianVocalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.LongBuffer
import java.util.zip.ZipInputStream

/**
 * Full on-device Persian neural diacritizer powered by `mehdi-hf/persian-g2p-tiny`
 * (8.26M params, MIT license, ByT5 trained on HomoRich-G2P-Persian).
 *
 * - Downloads the quantized INT8 ONNX bundle (~9 MB zip) once on first use.
 * - Runs 100% offline on-device via ONNX Runtime with zero tokenizer file (ByT5 byte IDs = utf8 + 3).
 * - Aligns exact Repr. 1 phonemes (`a/e/o` short vowels, doubled consonants -> `ّ`, `-e/-ye` -> Ezafe)
 *   back onto the original Persian letters via dynamic programming, guaranteeing zero altered letters.
 */
class LocalPersianG2pDiacritizer(private val modelsRootDir: File) {

    private val modelDir = File(modelsRootDir, "persian_g2p_tiny")
    private val encoderFile = File(modelDir, "encoder_int8.onnx")
    private val decoderFile = File(modelDir, "decoder_int8.onnx")

    @Volatile
    private var ortEnv: OrtEnvironment? = null

    @Volatile
    private var encSession: OrtSession? = null

    @Volatile
    private var decSession: OrtSession? = null

    fun isModelDownloaded(): Boolean =
        encoderFile.exists() && encoderFile.length() > 500_000L &&
            decoderFile.exists() && decoderFile.length() > 500_000L

    private fun verifyPinnedHashes(): Boolean {
        val encOk = verifyFileSha256(encoderFile, PINNED_ENCODER_SHA256)
        val decOk = verifyFileSha256(decoderFile, PINNED_DECODER_SHA256)
        if (!encOk || !decOk) {
            runCatching { encoderFile.delete() }
            runCatching { decoderFile.delete() }
            return false
        }
        return true
    }

    suspend fun ensureReady(
        onStatus: ((String) -> Unit)? = null
    ): Boolean = withContext(Dispatchers.IO) {
        if (!isModelDownloaded() || !verifyPinnedHashes()) {
            modelDir.mkdirs()
            onStatus?.invoke("downloading_g2p")
            if (!downloadAndUnzipBundle(ONNX_BUNDLE_URL, modelDir)) {
                return@withContext false
            }
            if (!verifyPinnedHashes()) {
                return@withContext false
            }
        }
        if (encSession == null || decSession == null) {
            try {
                val env = ortEnv ?: OrtEnvironment.getEnvironment().also { ortEnv = it }
                val opts = OrtSession.SessionOptions().apply {
                    setIntraOpNumThreads(2)
                    setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                }
                if (encSession == null) {
                    encSession = env.createSession(encoderFile.absolutePath, opts)
                }
                if (decSession == null) {
                    decSession = env.createSession(decoderFile.absolutePath, opts)
                }
            } catch (_: Exception) {
                return@withContext false
            }
        }
        encSession != null && decSession != null
    }

    /**
     * Diacritizes full Persian text (internal short vowels `َ ِ ُ`, gemination `ّ`, homographs,
     * and contextual Ezafe `ِ` / `ٔ`) 100% offline on-device.
     */
    suspend fun diacritizeText(
        text: String,
        onStatus: ((String) -> Unit)? = null
    ): String? = withContext(Dispatchers.IO) {
        val clean = PersianVocalizer.stripDiacritics(text).trim()
        if (clean.isEmpty()) return@withContext clean

        if (!ensureReady(onStatus)) return@withContext null
        val env = ortEnv ?: return@withContext null
        val enc = encSession ?: return@withContext null
        val dec = decSession ?: return@withContext null

        onStatus?.invoke("running_g2p")
        try {
            val lines = clean.split('\n')
            val outLines = lines.map { line ->
                if (line.isBlank()) line else diacritizeLine(line, env, enc, dec)
            }
            PersianVocalizer.sanitizePersianDiacritics(outLines.joinToString("\n"))
        } catch (_: Exception) {
            null
        }
    }

    private fun diacritizeLine(
        line: String,
        env: OrtEnvironment,
        enc: OrtSession,
        dec: OrtSession
    ): String {
        val matches = TOKEN_REGEX.findAll(line).toList()
        if (matches.isEmpty()) return line

        val rawTokens = matches.map { it.value }.toMutableList()
        val isWord = matches.map { it.groups[1] != null }
        val wordIndices = isWord.mapIndexedNotNull { idx, b -> if (b) idx else null }
        if (wordIndices.isEmpty()) return line

        // Split into natural sentence/clause windows (<= 14 words) for fast, accurate ByT5 decoding
        val windows = mutableListOf<List<Int>>()
        val current = mutableListOf<Int>()
        for (pos in wordIndices.indices) {
            val tokenIdx = wordIndices[pos]
            current.add(tokenIdx)
            val nextTokenIdx = wordIndices.getOrNull(pos + 1)
            val hasPunctBreak = if (nextTokenIdx != null) {
                val between = rawTokens.subList(tokenIdx + 1, nextTokenIdx).joinToString("")
                between.any { it in ".!?؟…،؛:\n" }
            } else {
                true
            }
            if (hasPunctBreak || current.size >= 14) {
                windows.add(current.toList())
                current.clear()
            }
        }
        if (current.isNotEmpty()) windows.add(current.toList())

        for (win in windows) {
            val words = win.map { rawTokens[it] }
            val query = words.joinToString(" ")
            val repr1 = runG2pInference(query, env, enc, dec) ?: continue
            val phonWords = repr1.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (phonWords.size == words.size) {
                for (i in words.indices) {
                    val tokenIdx = win[i]
                    val nextTokenIdx = win.getOrNull(i + 1)
                    val allowEzafe = if (nextTokenIdx != null) {
                        rawTokens.subList(tokenIdx + 1, nextTokenIdx).joinToString("").all { it.isWhitespace() }
                    } else {
                        false
                    }
                    rawTokens[tokenIdx] = alignRepr1WordToPersian(words[i], phonWords[i], allowEzafe)
                }
            } else {
                // Rare token-count mismatch (e.g. compound split): align word-by-word safely
                for (i in words.indices) {
                    val tokenIdx = win[i]
                    val singlePhon = runG2pInference(words[i], env, enc, dec)?.trim()?.split(Regex("\\s+"))?.firstOrNull()
                    if (!singlePhon.isNullOrEmpty()) {
                        rawTokens[tokenIdx] = alignRepr1WordToPersian(words[i], singlePhon, allowEzafe = false)
                    }
                }
            }
        }

        return rawTokens.joinToString("")
    }

    private fun runG2pInference(
        text: String,
        env: OrtEnvironment,
        enc: OrtSession,
        dec: OrtSession
    ): String? {
        val utf8 = text.toByteArray(Charsets.UTF_8)
        if (utf8.isEmpty()) return ""
        val encIds = LongArray(utf8.size + 1) { i ->
            if (i < utf8.size) ((utf8[i].toInt() and 0xFF) + 3).toLong() else 1L
        }
        val encMask = LongArray(encIds.size) { 1L }
        val encShape = longArrayOf(1L, encIds.size.toLong())

        val encIdsTensor = OnnxTensor.createTensor(env, LongBuffer.wrap(encIds), encShape)
        val encMaskTensor = OnnxTensor.createTensor(env, LongBuffer.wrap(encMask), encShape)

        return try {
            enc.run(
                mapOf("input_ids" to encIdsTensor, "attention_mask" to encMaskTensor)
            ).use { encRes ->
                val encHiddenTensor = encRes[0] as OnnxTensor
                val maxOutBytes = (utf8.size * 2 + 24).coerceIn(32, 220)
                val decIds = mutableListOf(0L)

                for (step in 0 until maxOutBytes) {
                    val decArr = LongArray(decIds.size) { decIds[it] }
                    val decShape = longArrayOf(1L, decArr.size.toLong())
                    val decTensor = OnnxTensor.createTensor(env, LongBuffer.wrap(decArr), decShape)
                    val nextId = try {
                        dec.run(
                            mapOf(
                                "decoder_input_ids" to decTensor,
                                "encoder_hidden_states" to encHiddenTensor,
                                "encoder_attention_mask" to encMaskTensor
                            )
                        ).use { decRes ->
                            val logitsTensor = decRes[0] as OnnxTensor
                            @Suppress("UNCHECKED_CAST")
                            val logits = logitsTensor.value as Array<Array<FloatArray>>
                            val lastStep = logits[0][logits[0].lastIndex]
                            var bestIdx = 1
                            var bestVal = Float.NEGATIVE_INFINITY
                            for (v in lastStep.indices) {
                                if (lastStep[v] > bestVal) {
                                    bestVal = lastStep[v]
                                    bestIdx = v
                                }
                            }
                            bestIdx.toLong()
                        }
                    } finally {
                        decTensor.close()
                    }
                    if (nextId == 1L) break // EOS
                    decIds.add(nextId)
                }

                val outBytes = ByteArray(decIds.size - 1)
                var count = 0
                for (i in 1 until decIds.size) {
                    val tid = decIds[i].toInt()
                    if (tid in 3..258) {
                        outBytes[count++] = (tid - 3).toByte()
                    }
                }
                String(outBytes, 0, count, Charsets.UTF_8).trim()
            }
        } catch (_: Exception) {
            null
        } finally {
            encIdsTensor.close()
            encMaskTensor.close()
        }
    }

    fun close() {
        runCatching { encSession?.close() }
        runCatching { decSession?.close() }
        encSession = null
        decSession = null
    }

    private fun downloadAndUnzipBundle(urlStr: String, destDir: File): Boolean {
        val maxZipBytes = 30L * 1024L * 1024L       // 30 MB compressed cap
        val maxUncompressed = 40L * 1024L * 1024L   // 40 MB uncompressed cap
        val tmpZip = File(destDir, "persian_g2p_tiny_onnx.zip.tmp")
        return try {
            var currentUrl = urlStr
            var conn: HttpURLConnection? = null
            for (redirect in 0..5) {
                if (!com.salirezam.somnia.update.AppUpdateManager.isAllowedDownloadUrl(currentUrl)) {
                    return false
                }
                val c = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20_000
                    readTimeout = 120_000
                    instanceFollowRedirects = false
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "Somnia-Android/0.2")
                }
                val code = c.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val loc = c.getHeaderField("Location") ?: return false
                    c.disconnect()
                    currentUrl = if (loc.startsWith("http", ignoreCase = true)) loc else URL(URL(currentUrl), loc).toString()
                    continue
                }
                conn = c
                break
            }
            val activeConn = conn ?: return false
            if (activeConn.responseCode !in 200..299 || activeConn.contentLengthLong > maxZipBytes) {
                activeConn.disconnect()
                return false
            }
            val dlBuf = ByteArray(32_768)
            var dlTotal = 0L
            activeConn.inputStream.use { input ->
                tmpZip.outputStream().use { output ->
                    while (true) {
                        val read = input.read(dlBuf)
                        if (read <= 0) break
                        dlTotal += read
                        if (dlTotal > maxZipBytes) throw SecurityException("G2P bundle exceeds 30 MB limit")
                        output.write(dlBuf, 0, read)
                    }
                }
            }
            activeConn.disconnect()

            val canonicalRoot = destDir.canonicalPath
            val seenNames = HashSet<String>()
            var totalOut = 0L
            ZipInputStream(tmpZip.inputStream().buffered()).use { zis ->
                var entry = zis.nextEntry
                var entries = 0
                while (entry != null) {
                    entries++
                    if (entries > 16) throw SecurityException("Too many entries in G2P bundle")
                    if (!entry.isDirectory) {
                        val name = File(entry.name).name
                        if (name == "encoder_int8.onnx" || name == "decoder_int8.onnx") {
                            if (!seenNames.add(name)) throw SecurityException("Duplicate entry: $name")
                            val outFile = File(destDir, name)
                            if (outFile.canonicalPath.startsWith(canonicalRoot)) {
                                outFile.outputStream().use { out ->
                                    while (true) {
                                        val read = zis.read(dlBuf)
                                        if (read <= 0) break
                                        totalOut += read
                                        if (totalOut > maxUncompressed) {
                                            throw SecurityException("G2P bundle exceeds 40 MB uncompressed limit")
                                        }
                                        out.write(dlBuf, 0, read)
                                    }
                                }
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            tmpZip.delete()
            isModelDownloaded()
        } catch (_: Exception) {
            runCatching { tmpZip.delete() }
            false
        }
    }

    companion object {
        const val ONNX_BUNDLE_URL =
            "https://github.com/salirezam/Somnia/releases/download/assets-persian-g2p-v1/persian_g2p_tiny_onnx.zip"
        const val PINNED_ENCODER_SHA256 =
            "18fd3b5717242ae66a934b56d56c781ab836ed47cf2c18e63348468d1247687a"
        const val PINNED_DECODER_SHA256 =
            "266fa1f33d911bb769c886157f44d6e732e42b55baf77653eea0153302296a87"

        internal fun verifyFileSha256(file: File, expectedHex: String): Boolean {
            if (!file.exists() || !file.isFile) return false
            return runCatching {
                val md = java.security.MessageDigest.getInstance("SHA-256")
                val buf = ByteArray(32_768)
                file.inputStream().use { input ->
                    while (true) {
                        val r = input.read(buf)
                        if (r <= 0) break
                        md.update(buf, 0, r)
                    }
                }
                val actual = md.digest().joinToString("") { "%02x".format(it) }
                actual.equals(expectedHex, ignoreCase = true)
            }.getOrDefault(false)
        }

        private const val FATHA = '\u064E'
        private const val KASRA = '\u0650'
        private const val DAMMA = '\u064F'
        private const val SHADDA = '\u0651'
        private val TOKEN_REGEX = Regex("([\\u0600-\\u06FF\\u200C]+)|([^\\u0600-\\u06FF\\u200C]+)")

        /**
         * Projects a Repr. 1 phoneme string from `mehdi-hf/persian-g2p-tiny`
         * (e.g. `ketAb-e`, `gol`, `gel`, `tappe`, `mikard`, `qesse`) onto the exact
         * Persian base letters via DP alignment, restoring `َ ِ ُ ّ` and Ezafe (`ِ` / `ٔ`)
         * without ever altering or dropping a single base letter.
         */
        fun alignRepr1WordToPersian(
            rawPersianWord: String,
            rawRepr1: String,
            allowEzafe: Boolean = true
        ): String {
            val word = PersianVocalizer.stripDiacritics(rawPersianWord)
            if (word.isEmpty() || rawRepr1.isBlank()) return word

            // 1. Detect explicit Ezafe marker (-e / -ye) at the end of Repr. 1
            var hasEzafe = false
            var phon = rawRepr1.trim()
            when {
                phon.endsWith("-ye") -> {
                    hasEzafe = true
                    phon = phon.removeSuffix("-ye")
                }
                phon.endsWith("-e") -> {
                    hasEzafe = true
                    phon = phon.removeSuffix("-e")
                }
            }
            phon = phon.replace("-", "")
            if (phon.isEmpty()) return word

            // 2. Collapse doubled identical consonants in phon into (char, isGeminated) units
            data class PhonUnit(val ch: Char, val geminated: Boolean)
            val units = mutableListOf<PhonUnit>()
            var pIdx = 0
            while (pIdx < phon.length) {
                val c = phon[pIdx]
                val isShortVowel = c == 'a' || c == 'e' || c == 'o'
                val isLongVowel = c == 'A' || c == 'i' || c == 'u'
                if (!isShortVowel && !isLongVowel && pIdx + 1 < phon.length && phon[pIdx + 1] == c) {
                    units.add(PhonUnit(c, geminated = true))
                    pIdx += 2
                } else {
                    units.add(PhonUnit(c, geminated = false))
                    pIdx += 1
                }
            }

            // 3. Extract alignable letter indices (skipping ZWNJ \u200C)
            val letterIndices = word.indices.filter { word[it] != '\u200C' }
            val n = letterIndices.size
            val m = units.size
            if (n == 0 || m == 0) return word

            // DP: dp[i][j] = minimum cost to align first i letters with first j phoneme units
            // Backpointer ops:
            //   1 = match letter[i-1] with unit[j-1]
            //   2 = skip silent letter[i-1] (e.g. silent و in خواب or final silent ه)
            //   3 = attach short vowel unit[j-1] (a/e/o) onto previous matched letter[i-1]
            //   4 = skip unmatched phoneme unit[j-1] (e.g. glottal ? before initial vowel)
            val INF = 1e6f
            val dp = Array(n + 1) { FloatArray(m + 1) { INF } }
            val op = Array(n + 1) { IntArray(m + 1) }
            dp[0][0] = 0f

            for (i in 0..n) {
                for (j in 0..m) {
                    val cur = dp[i][j]
                    if (cur >= INF) continue

                    // Op 1: match letter[i] with unit[j]
                    if (i < n && j < m) {
                        val lIdx = letterIndices[i]
                        val ch = word[lIdx]
                        val u = units[j]
                        val isFirst = (i == 0)
                        val isLast = (i == n - 1)
                        val matchCost = letterPhonemeMatchCost(ch, u.ch, isFirst, isLast)
                        if (matchCost < INF) {
                            val cand = cur + matchCost
                            if (cand < dp[i + 1][j + 1]) {
                                dp[i + 1][j + 1] = cand
                                op[i + 1][j + 1] = 1
                            }
                        }
                    }

                    // Op 2: skip silent Persian letter (e.g. و after خ in خواب/خود, or trailing silent ه)
                    if (i < n) {
                        val lIdx = letterIndices[i]
                        val ch = word[lIdx]
                        val prevCh = if (i > 0) word[letterIndices[i - 1]] else ' '
                        val skipCost = when {
                            ch == 'و' && prevCh == 'خ' -> 0.15f
                            ch == 'ه' && i == n - 1 -> 1.2f
                            else -> 2.8f
                        }
                        val cand = cur + skipCost
                        if (cand < dp[i + 1][j]) {
                            dp[i + 1][j] = cand
                            op[i + 1][j] = 2
                        }
                    }

                    // Op 3: short vowel unit[j] (a/e/o) attaches as diacritic to preceding letter[i-1]
                    if (j < m && i > 0) {
                        val u = units[j]
                        if (u.ch == 'a' || u.ch == 'e' || u.ch == 'o') {
                            val prevLetter = word[letterIndices[i - 1]]
                            val prevIsFirstAlef = (i - 1 == 0 && prevLetter == 'ا')
                            val canCarryShortVowel = prevIsFirstAlef || prevLetter !in "آاوی"
                            if (canCarryShortVowel) {
                                // Small cost so final 'ه' prefers matching 'e' directly when available
                                val cand = cur + 0.25f
                                if (cand < dp[i][j + 1]) {
                                    dp[i][j + 1] = cand
                                    op[i][j + 1] = 3
                                }
                            }
                        }
                    }

                    // Op 4: skip unmatched phoneme unit (e.g. initial glottal '?')
                    if (j < m) {
                        val u = units[j]
                        val skipPhonCost = if (u.ch == '?') 0.15f else 2.6f
                        val cand = cur + skipPhonCost
                        if (cand < dp[i][j + 1]) {
                            dp[i][j + 1] = cand
                            op[i][j + 1] = 4
                        }
                    }
                }
            }

            // Reconstruct diacritics attached to each letter index in `word`
            val shaddaAt = BooleanArray(word.length)
            val vowelAt = CharArray(word.length) { '\u0000' }

            var ci = n
            var cj = m
            while (ci > 0 || cj > 0) {
                when (op[ci][cj]) {
                    1 -> {
                        val lIdx = letterIndices[ci - 1]
                        if (units[cj - 1].geminated) {
                            shaddaAt[lIdx] = true
                        }
                        ci--
                        cj--
                    }
                    2 -> ci--
                    3 -> {
                        val lIdx = letterIndices[ci - 1]
                        val vCh = units[cj - 1].ch
                        // Only attach if not overwriting an already-attached vowel on this letter
                        if (vowelAt[lIdx] == '\u0000') {
                            vowelAt[lIdx] = when (vCh) {
                                'a' -> FATHA
                                'e' -> KASRA
                                'o' -> DAMMA
                                else -> '\u0000'
                            }
                        }
                        cj--
                    }
                    4 -> cj--
                    else -> break
                }
            }

            val sb = StringBuilder(word.length + 8)
            for (idx in word.indices) {
                val ch = word[idx]
                sb.append(ch)
                if (shaddaAt[idx]) sb.append(SHADDA)
                val v = vowelAt[idx]
                if (v != '\u0000') {
                    // Never put kasra directly before final silent ه if it's already silent ه, or on می‌
                    val nextCh = word.getOrNull(idx + 1)
                    val isFinalSilentHeh = (v == KASRA && nextCh == 'ه' && idx + 1 == word.lastIndex)
                    val isMiPrefix = (ch == 'م' && v == KASRA && nextCh == 'ی' && word.getOrNull(idx + 2) == '\u200C')
                    if (!isFinalSilentHeh && !isMiPrefix) {
                        sb.append(v)
                    }
                }
            }

            var out = sb.toString()
            if (hasEzafe && allowEzafe) {
                out = LocalPersianEzafeEngine.appendSmartEzafe(out)
            }
            return out
        }

        private fun letterPhonemeMatchCost(
            persianChar: Char,
            phonChar: Char,
            isFirst: Boolean,
            isLast: Boolean
        ): Float {
            return when (persianChar) {
                'ب' -> if (phonChar == 'b') 0f else 1e6f
                'پ' -> if (phonChar == 'p') 0f else 1e6f
                'ت', 'ط' -> if (phonChar == 't') 0f else 1e6f
                'س', 'ص', 'ث' -> if (phonChar == 's') 0f else 1e6f
                'ج' -> if (phonChar == 'j') 0f else 1e6f
                'چ' -> if (phonChar == 'C') 0f else 1e6f
                'ح' -> if (phonChar == 'h') 0f else 1e6f
                'ه' -> when {
                    phonChar == 'h' -> 0f
                    isLast && phonChar == 'e' -> 0.05f // Silent final ه = -e
                    else -> 1e6f
                }
                'خ' -> if (phonChar == 'x') 0f else 1e6f
                'د' -> if (phonChar == 'd') 0f else 1e6f
                'ز', 'ذ', 'ض', 'ظ' -> if (phonChar == 'z') 0f else 1e6f
                'ر' -> if (phonChar == 'r') 0f else 1e6f
                'ژ' -> if (phonChar == 'Z') 0f else 1e6f
                'ش' -> if (phonChar == 'S') 0f else 1e6f
                'ق', 'غ' -> if (phonChar == 'q') 0f else 1e6f
                'ف' -> if (phonChar == 'f') 0f else 1e6f
                'ک', 'ك' -> if (phonChar == 'k') 0f else 1e6f
                'گ' -> if (phonChar == 'g') 0f else 1e6f
                'ل' -> if (phonChar == 'l') 0f else 1e6f
                'م' -> if (phonChar == 'm') 0f else 1e6f
                'ن' -> when (phonChar) {
                    'n' -> 0f
                    'm' -> 0.1f // Assimilation before ب/پ (پنبه = pambe, گنبد = gombad)
                    else -> 1e6f
                }
                'و' -> when (phonChar) {
                    'v', 'u' -> 0f
                    'o' -> 0.2f // Colloquial/diphthong و (روشن = roSan, تو = to)
                    else -> 1e6f
                }
                'ی', 'ي' -> when (phonChar) {
                    'y', 'i' -> 0f
                    'A' -> if (isLast) 0.2f else 1e6f // الف مقصوره (موسی/علی)
                    else -> 1e6f
                }
                'آ' -> if (phonChar == 'A') 0f else 1e6f
                'ا' -> when {
                    phonChar == 'A' -> 0f
                    isFirst && phonChar == '?' -> 0.05f
                    else -> 1e6f
                }
                'ع', 'ء', 'أ', 'إ', 'ئ', 'ؤ' -> if (phonChar == '?') 0f else 1e6f
                else -> 1e6f
            }
        }
    }
}
