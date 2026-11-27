package com.salirezam.somnia.local

import org.json.JSONObject
import java.io.File

/**
 * Pure-Kotlin SentencePiece Unigram tokenizer (Viterbi decoding) with Persian normalization
 * and <0xXX> byte fallback. Parses the lightweight tokenizer.json produced by
 * tools/export_cilla_mini_onnx.py so Somnia needs zero native SentencePiece JNI dependencies.
 */
class SentencePieceUnigramTokenizer(
    private val pieceToId: Map<String, Int>,
    private val pieceToScore: Map<String, Float>,
    private val unkId: Int = 0,
    private val bosId: Int = 1,
    private val eosId: Int = 2
) {
    private val isBpeVocab: Boolean = run {
        // SentencePiece BPE stores merge priorities as 0.0, -1.0, -2.0, ...
        pieceToScore.values.count { it <= -50f } > 10
    }

    private val userDefinedPieces: Set<String> = pieceToId.entries
        .filter { (piece, id) ->
            id >= 3 && (pieceToScore[piece] == 0f) && piece != "\u2581ا"
        }
        .map { it.key }
        .toSet()

    private val maxPieceLength: Int = pieceToId.keys.maxOfOrNull { it.length }?.coerceAtLeast(1) ?: 1

    fun encode(rawText: String, addBos: Boolean = false, addEos: Boolean = false): LongArray {
        val normalized = normalizePersianForCilla(rawText)
        if (normalized.isEmpty()) {
            val empty = mutableListOf<Long>()
            if (addBos && bosId >= 0) empty.add(bosId.toLong())
            if (addEos && eosId >= 0) empty.add(eosId.toLong())
            return empty.toLongArray()
        }

        // SentencePiece NFKC normalizer turns ZWNJ (\u200C) and spaces into '▁' (\u2581)
        val spInput = "\u2581" + normalized.replace('\u200C', ' ').replace(Regex("\\s+"), " ").replace(' ', '\u2581')
        val ids = mutableListOf<Long>()
        if (addBos && bosId >= 0) ids.add(bosId.toLong())

        if (isBpeVocab) {
            encodeBpe(spInput, ids)
        } else {
            encodeUnigram(spInput, ids)
        }

        if (addEos && eosId >= 0) ids.add(eosId.toLong())
        return ids.toLongArray()
    }

    private fun encodeBpe(spInput: String, ids: MutableList<Long>) {
        val syms = ArrayList<String>(spInput.length)
        for (ch in spInput) {
            syms.add(ch.toString())
        }
        while (syms.size >= 2) {
            var bestScore = Float.NEGATIVE_INFINITY
            var bestIdx = -1
            for (i in 0 until syms.size - 1) {
                val a = syms[i]
                val b = syms[i + 1]
                if (a in userDefinedPieces || b in userDefinedPieces) continue
                val merged = a + b
                val sc = pieceToScore[merged]
                if (sc != null && sc > bestScore) {
                    bestScore = sc
                    bestIdx = i
                }
            }
            if (bestIdx < 0) break
            syms[bestIdx] = syms[bestIdx] + syms[bestIdx + 1]
            syms.removeAt(bestIdx + 1)
        }
        for (sym in syms) {
            val id = pieceToId[sym]
            if (id != null) {
                ids.add(id.toLong())
            } else if (unkId >= 0) {
                ids.add(unkId.toLong())
            }
        }
    }

    private fun encodeUnigram(spInput: String, ids: MutableList<Long>) {
        // Viterbi dynamic programming for maximum-likelihood Unigram segmentation
        val n = spInput.length
        val bestScore = FloatArray(n + 1) { Float.NEGATIVE_INFINITY }
        val backPtr = IntArray(n + 1) { -1 }
        val chosenId = IntArray(n + 1) { unkId }
        bestScore[0] = 0f

        for (i in 0 until n) {
            val base = bestScore[i]
            if (base == Float.NEGATIVE_INFINITY) continue

            val maxEnd = minOf(n, i + maxPieceLength)
            var matchedAny = false
            for (end in (i + 1)..maxEnd) {
                val sub = spInput.substring(i, end)
                val id = pieceToId[sub]
                if (id != null) {
                    matchedAny = true
                    val score = base + (pieceToScore[sub] ?: -10f)
                    if (score > bestScore[end]) {
                        bestScore[end] = score
                        backPtr[end] = i
                        chosenId[end] = id
                    }
                }
            }

            if (!matchedAny || bestScore[i + 1] == Float.NEGATIVE_INFINITY) {
                val fallbackScore = base - 25f
                if (fallbackScore > bestScore[i + 1]) {
                    bestScore[i + 1] = fallbackScore
                    backPtr[i + 1] = i
                    chosenId[i + 1] = -2
                }
            }
        }

        val reversedTokens = mutableListOf<Pair<Int, String>>()
        var cur = n
        while (cur > 0) {
            val prev = backPtr[cur]
            if (prev < 0) break
            reversedTokens.add(chosenId[cur] to spInput.substring(prev, cur))
            cur = prev
        }
        reversedTokens.reverse()

        for ((tokId, textPiece) in reversedTokens) {
            if (tokId >= 0) {
                ids.add(tokId.toLong())
            } else {
                val utf8 = textPiece.toByteArray(Charsets.UTF_8)
                var allBytesMapped = true
                val byteIds = ArrayList<Long>(utf8.size)
                for (b in utf8) {
                    val hex = String.format("<0x%02X>", b.toInt() and 0xFF)
                    val byteTokId = pieceToId[hex]
                    if (byteTokId != null) {
                        byteIds.add(byteTokId.toLong())
                    } else {
                        allBytesMapped = false
                        break
                    }
                }
                if (allBytesMapped && byteIds.isNotEmpty()) {
                    ids.addAll(byteIds)
                } else if (unkId >= 0) {
                    ids.add(unkId.toLong())
                }
            }
        }
    }

    companion object {
        private val DIACRITICS_REGEX = Regex("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]")
        private val INVISIBLES_REGEX = Regex("[\\u200B\\u200D\\u200E\\u200F\\u202A-\\u202E\\u2066-\\u2069\\uFEFF\\u00AD]")
        private const val ALLOWED_CHARS =
            "آابپتثجچحخدذرزژسشصضطظعغفقکگلمنوهیئ\u200C.،؛؟!: "

        /**
         * Matches mehdi-hf/cilla-mini's normalize_fa.py:
         * folds Arabic variants onto Persian letters, strips diacritics/controls (keeping ZWNJ),
         * maps punctuation to Persian forms, and removes stray non-Persian characters that would become <unk>.
         */
        fun normalizePersianForCilla(text: String): String {
            val sb = StringBuilder(text.length)
            val cleaned = text
                .replace(DIACRITICS_REGEX, "")
                .replace(INVISIBLES_REGEX, "")
                .replace("…", ".")
            for (ch in cleaned) {
                val mapped = when (ch) {
                    '\u064A', '\u0649', '\u06CD', '\u06D0' -> 'ی'
                    '\u0643', '\u06AA' -> 'ک'
                    '\u0629', '\u06C0', '\u06C2', '\u06C3' -> 'ه'
                    '\u0623', '\u0625', '\u0671', '\u0672', '\u0673' -> 'ا'
                    '\u0624' -> 'و'
                    '\u0621' -> null // bare hamza
                    ',' -> '،'
                    '?' -> '؟'
                    ';' -> '؛'
                    '\u00A0', '\n', '\r', '\t', '»', '«', '“', '”', '‘', '’', '"', '\'', '`',
                    '(', ')', '[', ']', '{', '}', '–', '—', '−', '-', '‐', '/', '\\', '*', '_', '|' -> ' '
                    else -> ch
                }
                if (mapped != null && mapped in ALLOWED_CHARS) {
                    sb.append(mapped)
                }
            }
            return sb.toString()
                .replace(Regex(" \\u200C|\\u200C "), " ")
                .replace(Regex("\\u200C+"), "\u200C")
                .replace(Regex("\\s+"), " ")
                .trim()
        }

        fun fromFile(file: File): SentencePieceUnigramTokenizer {
            return fromJson(file.readText(Charsets.UTF_8))
        }

        fun fromJson(jsonText: String): SentencePieceUnigramTokenizer {
            val root = JSONObject(jsonText)
            val vocabArray = root.getJSONArray("vocab")
            val pieceToId = HashMap<String, Int>(vocabArray.length())
            val pieceToScore = HashMap<String, Float>(vocabArray.length())
            for (i in 0 until vocabArray.length()) {
                val item = vocabArray.getJSONObject(i)
                val piece = item.getString("piece")
                val score = item.optDouble("score", -10.0).toFloat()
                pieceToId[piece] = i
                pieceToScore[piece] = score
            }
            return SentencePieceUnigramTokenizer(
                pieceToId = pieceToId,
                pieceToScore = pieceToScore,
                unkId = root.optInt("unk_id", 0),
                bosId = root.optInt("bos_id", 1),
                eosId = root.optInt("eos_id", 2)
            )
        }
    }
}
