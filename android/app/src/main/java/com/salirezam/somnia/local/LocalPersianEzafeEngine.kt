package com.salirezam.somnia.local

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import com.salirezam.somnia.network.PersianVocalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.LongBuffer

/**
 * On-device Persian Ezafe neural model powered by `abreza/persian-ezafe-albert`
 * (fine-tuned `HooshvareLab/albert-fa-zwnj-base-v2` on `MahtaFetrat/HomoRich-G2P-Persian`, 98.73% F1).
 *
 * - Downloads the quantized ONNX model (~38 MB) + SentencePiece Unigram tokenizer (~2.3 MB)
 *   once on first use from Hugging Face (no API key or login required).
 * - Runs 100% offline on-device via ONNX Runtime.
 * - Never alters or drops any Persian letter, punctuation, or ZWNJ; strictly inserts
 *   grammatically verified Persian Ezafe (`ِ` / `ٔ`).
 */
class LocalPersianEzafeEngine(private val modelsRootDir: File) {

    private val modelDir = File(modelsRootDir, "persian_ezafe_albert")
    private val onnxFile = File(modelDir, "model_quantized.onnx")
    private val tokenizerFile = File(modelDir, "tokenizer.json")

    @Volatile
    private var ortEnv: OrtEnvironment? = null

    @Volatile
    private var ortSession: OrtSession? = null

    @Volatile
    private var tokenizer: AlbertUnigramTokenizer? = null

    fun isModelDownloaded(): Boolean =
        onnxFile.exists() && onnxFile.length() > 1_000_000L &&
            tokenizerFile.exists() && tokenizerFile.length() > 100_000L

    private fun verifyPinnedModelHash(): Boolean {
        val ok = LocalPersianG2pDiacritizer.verifyFileSha256(onnxFile, PINNED_ONNX_SHA256)
        if (!ok) runCatching { onnxFile.delete() }
        return ok
    }

    /**
     * Ensures the quantized ALBERT Ezafe ONNX model & tokenizer are downloaded, hash-verified, and loaded.
     */
    suspend fun ensureReady(
        onStatus: ((String) -> Unit)? = null
    ): Boolean = withContext(Dispatchers.IO) {
        if (!isModelDownloaded() || !verifyPinnedModelHash()) {
            modelDir.mkdirs()
            onStatus?.invoke("downloading_tokenizer")
            if (!downloadFileAtomically(TOKENIZER_URL, tokenizerFile, minBytes = 100_000L, maxBytes = 10L * 1024L * 1024L)) {
                return@withContext false
            }
            onStatus?.invoke("downloading_model")
            if (!downloadFileAtomically(ONNX_MODEL_URL, onnxFile, minBytes = 1_000_000L, maxBytes = 60L * 1024L * 1024L)) {
                return@withContext false
            }
            if (!verifyPinnedModelHash()) {
                return@withContext false
            }
        }

        if (tokenizer == null) {
            tokenizer = runCatching { AlbertUnigramTokenizer.fromJsonFile(tokenizerFile) }.getOrNull()
                ?: return@withContext false
        }
        if (ortSession == null) {
            try {
                val env = ortEnv ?: OrtEnvironment.getEnvironment().also { ortEnv = it }
                val opts = OrtSession.SessionOptions().apply {
                    setIntraOpNumThreads(2)
                    setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                }
                ortSession = env.createSession(onnxFile.absolutePath, opts)
            } catch (_: Exception) {
                return@withContext false
            }
        }
        ortSession != null && tokenizer != null
    }

    /**
     * Applies neural Persian Ezafe diacritization line-by-line to [text], stripping any old
     * broken diacritics first and preserving exact base text, ZWNJ, and punctuation.
     */
    suspend fun applyPersianEzafe(
        text: String,
        onStatus: ((String) -> Unit)? = null
    ): String? = withContext(Dispatchers.IO) {
        val clean = PersianVocalizer.stripDiacritics(text).trim()
        if (clean.isEmpty()) return@withContext clean

        if (!ensureReady(onStatus)) return@withContext null
        val env = ortEnv ?: return@withContext null
        val session = ortSession ?: return@withContext null
        val tok = tokenizer ?: return@withContext null

        onStatus?.invoke("running")
        try {
            val lines = clean.split('\n')
            val outLines = lines.map { line ->
                if (line.isBlank()) line else processLine(line, env, session, tok)
            }
            outLines.joinToString("\n")
        } catch (_: Exception) {
            null
        }
    }

    private fun processLine(
        line: String,
        env: OrtEnvironment,
        session: OrtSession,
        tok: AlbertUnigramTokenizer
    ): String {
        val matches = TOKEN_REGEX.findAll(line).toList()
        if (matches.isEmpty()) return line

        val rawTokens = matches.map { it.value }.toMutableList()
        val isWord = matches.map { it.groups[1] != null }
        val wordIndices = isWord.mapIndexedNotNull { idx, b -> if (b) idx else null }
        if (wordIndices.isEmpty()) return line

        // Process in windows of up to 140 words (comfortably under ALBERT's 512 subword limit)
        val maxWordsPerWindow = 140
        var startPos = 0
        while (startPos < wordIndices.size) {
            val endPos = minOf(startPos + maxWordsPerWindow, wordIndices.size)
            val windowWordIndices = wordIndices.subList(startPos, endPos)
            val windowWords = windowWordIndices.map { rawTokens[it] }

            val ezafeFlags = predictEzafeForWords(windowWords, env, session, tok)
            for (i in windowWords.indices) {
                if (!ezafeFlags.getOrElse(i) { false }) continue
                val tokenIdx = windowWordIndices[i]
                val nextWordIdx = windowWordIndices.getOrNull(i + 1) ?: continue
                // Never add Ezafe before punctuation (only when separated purely by whitespace)
                val between = rawTokens.subList(tokenIdx + 1, nextWordIdx).joinToString("")
                if (!between.all { it.isWhitespace() }) continue

                val word = rawTokens[tokenIdx]
                rawTokens[tokenIdx] = appendSmartEzafe(word)
            }
            startPos = endPos
        }

        return rawTokens.joinToString("")
    }

    private fun predictEzafeForWords(
        words: List<String>,
        env: OrtEnvironment,
        session: OrtSession,
        tok: AlbertUnigramTokenizer
    ): List<Boolean> {
        if (words.isEmpty()) return emptyList()

        val inputIds = mutableListOf(tok.clsId)
        val firstTokenIdxPerWord = IntArray(words.size) { -1 }

        for (i in words.indices) {
            val subIds = tok.encodeWord(words[i])
            if (inputIds.size + subIds.size + 1 > MAX_SEQ_LEN) break
            firstTokenIdxPerWord[i] = inputIds.size
            inputIds.addAll(subIds)
        }
        inputIds.add(tok.sepId)

        val seqLen = inputIds.size
        val idsArray = LongArray(seqLen) { inputIds[it].toLong() }
        val maskArray = LongArray(seqLen) { 1L }
        val typeArray = LongArray(seqLen) { 0L }
        val shape = longArrayOf(1L, seqLen.toLong())

        val tensors = mutableMapOf<String, OnnxTensor>()
        return try {
            val expectedInputs = session.inputNames
            tensors["input_ids"] = OnnxTensor.createTensor(env, LongBuffer.wrap(idsArray), shape)
            if ("attention_mask" in expectedInputs) {
                tensors["attention_mask"] = OnnxTensor.createTensor(env, LongBuffer.wrap(maskArray), shape)
            }
            if ("token_type_ids" in expectedInputs) {
                tensors["token_type_ids"] = OnnxTensor.createTensor(env, LongBuffer.wrap(typeArray), shape)
            }

            session.run(tensors).use { result ->
                val outTensor = result[0] as OnnxTensor
                @Suppress("UNCHECKED_CAST")
                val logits = outTensor.value as Array<Array<FloatArray>>
                val seqLogits = logits[0]

                List(words.size) { wIdx ->
                    val tIdx = firstTokenIdxPerWord[wIdx]
                    if (tIdx in 0 until seqLogits.size) {
                        val scores = seqLogits[tIdx]
                        scores.size >= 2 && scores[1] > scores[0]
                    } else {
                        false
                    }
                }
            }
        } finally {
            tensors.values.forEach { runCatching { it.close() } }
        }
    }

    fun close() {
        runCatching { ortSession?.close() }
        ortSession = null
    }

    private fun isAllowedHfUrl(urlStr: String): Boolean {
        val parsed = runCatching { URL(urlStr.trim()) }.getOrNull() ?: return false
        if (!parsed.protocol.equals("https", ignoreCase = true)) return false
        val host = parsed.host.lowercase()
        return host == "huggingface.co" ||
            host.endsWith(".huggingface.co") ||
            host.endsWith(".hf.co") ||
            host.endsWith(".xethub.hf.co")
    }

    private fun downloadFileAtomically(
        urlStr: String,
        destFile: File,
        minBytes: Long,
        maxBytes: Long = 60L * 1024L * 1024L
    ): Boolean {
        val tmpFile = File(destFile.parentFile, "${destFile.name}.tmp")
        return try {
            var currentUrl = urlStr
            var conn: HttpURLConnection? = null
            for (redirect in 0..5) {
                if (!isAllowedHfUrl(currentUrl)) return false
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
            if (activeConn.responseCode !in 200..299 || activeConn.contentLengthLong > maxBytes) {
                activeConn.disconnect()
                return false
            }
            val buf = ByteArray(32_768)
            var total = 0L
            activeConn.inputStream.use { input ->
                tmpFile.outputStream().use { output ->
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > maxBytes) throw SecurityException("Download exceeded $maxBytes byte limit")
                        output.write(buf, 0, read)
                    }
                }
            }
            activeConn.disconnect()
            if (tmpFile.exists() && tmpFile.length() >= minBytes) {
                if (destFile.exists()) destFile.delete()
                tmpFile.renameTo(destFile)
            } else {
                tmpFile.delete()
                false
            }
        } catch (_: Exception) {
            runCatching { tmpFile.delete() }
            false
        }
    }

    companion object {
        private const val PINNED_HF_COMMIT = "e6614371c6cd93fca2ad2e192a978613a14d92d6"
        const val ONNX_MODEL_URL =
            "https://huggingface.co/abreza/persian-ezafe-albert/resolve/$PINNED_HF_COMMIT/quantized/model_quantized.onnx"
        const val TOKENIZER_URL =
            "https://huggingface.co/abreza/persian-ezafe-albert/resolve/$PINNED_HF_COMMIT/quantized/tokenizer.json"
        const val PINNED_ONNX_SHA256 =
            "0c9f87e3caf44b0e9c5fb631c7ca68846cbbcf42d1892e52b299e7ea957eb0b3"

        private const val MAX_SEQ_LEN = 510
        private const val KASRA = '\u0650'
        private const val HAMZA_ABOVE = '\u0654'
        private val TOKEN_REGEX = Regex("([\\u0600-\\u06FF\\u200C]+)|([^\\u0600-\\u06FF\\u200C]+)")

        /**
         * Appends grammatically standard Modern Persian Ezafe to [word] without stacking marks
         * or altering existing letters.
         */
        fun appendSmartEzafe(word: String): String {
            if (word.isEmpty()) return word
            if (word.endsWith(KASRA) || word.endsWith(HAMZA_ABOVE)) return word
            return when {
                word.endsWith("ه‌ی") -> word + KASRA
                word.endsWith("ه") && !word.endsWith("اه") && !word.endsWith("وه") && word.length > 2 ->
                    word + HAMZA_ABOVE
                word.endsWith("ا") || word.endsWith("و") ->
                    word + "یِ"
                else ->
                    word + KASRA
            }
        }
    }
}

/**
 * Pure-Kotlin SentencePiece Unigram tokenizer compatible with `HooshvareLab/albert-fa-zwnj-base-v2`
 * (`abreza/persian-ezafe-albert/quantized/tokenizer.json`).
 */
internal class AlbertUnigramTokenizer(
    private val pieceToIdAndScore: Map<String, Pair<Int, Float>>,
    private val maxPieceLen: Int,
    val unkId: Int,
    val clsId: Int,
    val sepId: Int,
    val zwnjId: Int
) {
    fun encodeWord(rawWord: String): List<Int> {
        val normalized = PersianVocalizer.stripDiacritics(rawWord)
            .replace("ي", "ی")
            .replace("ك", "ک")
            .trim()
        if (normalized.isEmpty()) return emptyList()

        // Match tokenizer.json normalizer: replace '\u200c' with special token [ZWNJ]
        if ('\u200C' in normalized) {
            val parts = normalized.split('\u200C')
            val out = mutableListOf<Int>()
            for ((idx, part) in parts.withIndex()) {
                if (part.isNotEmpty()) {
                    val pieceInput = if (idx == 0) "\u2581$part" else part
                    out.addAll(viterbiSegment(pieceInput))
                }
                if (idx < parts.lastIndex && zwnjId >= 0) {
                    out.add(zwnjId)
                }
            }
            return out.ifEmpty { listOf(unkId) }
        }

        return viterbiSegment("\u2581$normalized")
    }

    private fun viterbiSegment(text: String): List<Int> {
        val n = text.length
        if (n == 0) return emptyList()

        val bestScore = FloatArray(n + 1) { Float.NEGATIVE_INFINITY }
        val bestPrev = IntArray(n + 1) { -1 }
        val bestTokenId = IntArray(n + 1) { unkId }
        bestScore[0] = 0f

        for (i in 0 until n) {
            if (bestScore[i] == Float.NEGATIVE_INFINITY) continue
            val maxEnd = minOf(n, i + maxPieceLen)
            var matchedAny = false
            for (end in (i + 1)..maxEnd) {
                val sub = text.substring(i, end)
                val entry = pieceToIdAndScore[sub]
                if (entry != null) {
                    matchedAny = true
                    val cand = bestScore[i] + entry.second
                    if (cand > bestScore[end]) {
                        bestScore[end] = cand
                        bestPrev[end] = i
                        bestTokenId[end] = entry.first
                    }
                }
            }
            if (!matchedAny) {
                // Unknown single character fallback
                val cand = bestScore[i] - 20f
                if (cand > bestScore[i + 1]) {
                    bestScore[i + 1] = cand
                    bestPrev[i + 1] = i
                    bestTokenId[i + 1] = unkId
                }
            }
        }

        val ids = mutableListOf<Int>()
        var cur = n
        while (cur > 0) {
            ids.add(bestTokenId[cur])
            cur = bestPrev[cur]
            if (cur < 0) break
        }
        ids.reverse()
        return ids
    }

    companion object {
        fun fromJsonFile(file: File): AlbertUnigramTokenizer {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val model = root.getJSONObject("model")
            val unkId = model.optInt("unk_id", 1)
            val vocabArr = model.getJSONArray("vocab")

            val map = HashMap<String, Pair<Int, Float>>(vocabArr.length() * 2)
            var maxLen = 1
            var clsId = 2
            var sepId = 3
            var zwnjId = 11

            for (i in 0 until vocabArr.length()) {
                val entry = vocabArr.getJSONArray(i)
                val piece = entry.getString(0)
                val score = entry.getDouble(1).toFloat()
                map[piece] = Pair(i, score)
                if (piece.length > maxLen) maxLen = piece.length
                when (piece) {
                    "[CLS]" -> clsId = i
                    "[SEP]" -> sepId = i
                    "[ZWNJ]" -> zwnjId = i
                }
            }

            return AlbertUnigramTokenizer(
                pieceToIdAndScore = map,
                maxPieceLen = maxLen,
                unkId = unkId,
                clsId = clsId,
                sepId = sepId,
                zwnjId = zwnjId
            )
        }
    }
}
