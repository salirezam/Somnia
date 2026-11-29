package com.salirezam.somnia.audio

import com.salirezam.somnia.model.estimateSpokenDurationUnits
import com.salirezam.somnia.model.normalizeSyncText
import com.salirezam.somnia.model.writeAudioSyncSidecar
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * WAV chunk concatenation, text chunking, and RMS silence-valley sync sidecar alignment.
 */
object WavMerger {

    fun splitTextIntoChunks(text: String, maxChars: Int = 650): List<String> {
        val clean = text.trim()
        if (clean.length <= maxChars) return listOf(clean)
        val rawSentences = clean.split(Regex("(?<=[.!?؟…\\n])\\s+")).filter { it.isNotBlank() }
        if (rawSentences.isEmpty()) return listOf(clean)

        val units = mutableListOf<String>()
        for (sentence in rawSentences) {
            if (sentence.length <= maxChars) {
                units.add(sentence.trim())
            } else {
                val clauses = sentence.split(Regex("(?<=[،؛,:])\\s+")).filter { it.isNotBlank() }
                for (clause in clauses) {
                    if (clause.length <= maxChars) {
                        units.add(clause.trim())
                    } else {
                        val words = clause.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                        val part = StringBuilder()
                        for (w in words) {
                            if (part.isNotEmpty() && part.length + w.length + 1 > maxChars) {
                                units.add(part.toString().trim())
                                part.clear()
                            }
                            if (part.isNotEmpty()) part.append(" ")
                            part.append(w)
                        }
                        if (part.isNotEmpty()) units.add(part.toString().trim())
                    }
                }
            }
        }

        val chunks = mutableListOf<String>()
        val current = StringBuilder()
        for (s in units) {
            if (current.isNotEmpty() && current.length + s.length + 1 > maxChars) {
                chunks.add(current.toString().trim())
                current.clear()
            }
            if (current.isNotEmpty()) current.append(" ")
            current.append(s)
        }
        if (current.isNotEmpty()) chunks.add(current.toString().trim())
        return chunks
    }

    fun splitStoryIntoParagraphChunks(text: String, maxChars: Int = 420): List<String> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return emptyList()
        val paragraphs = trimmed.split(Regex("\\n+"))
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .filter { it.isNotEmpty() }
        if (paragraphs.isEmpty()) return emptyList()

        val result = mutableListOf<String>()
        for (p in paragraphs) {
            if (p.length <= maxChars) {
                result.add(p)
            } else {
                result.addAll(splitTextIntoChunks(p, maxChars = maxChars))
            }
        }
        return result
    }

    fun splitIntoSentencesForSync(text: String): List<String> {
        val clean = text.replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) return emptyList()
        return clean.split(Regex("(?<=[.!?؟…])\\s+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    fun generateSilenceAlignedSyncSidecar(audioFile: File, storyText: String): Boolean {
        if (!audioFile.exists() || audioFile.length() <= 512) return false
        val sentences = storyText.split(Regex("\\n+"))
            .flatMap { splitIntoSentencesForSync(it) }
            .filter { normalizeSyncText(it).isNotEmpty() }
        if (sentences.isEmpty()) return false

        var tempWav: File? = null
        return try {
            val wavFile = if (WavIo.readWavDurationMs(audioFile) > 0L) {
                audioFile
            } else {
                AudioTranscoder.ensureWavFormat(audioFile).also { if (it != audioFile) tempWav = it }
            }
            val totalDurMs = WavIo.readWavDurationMs(wavFile)
            if (totalDurMs <= 0L) return false

            val durationsMs = if (sentences.size > 1) {
                alignSentencesToWavSilences(wavFile, sentences, totalDurMs)
            } else {
                listOf(totalDurMs)
            } ?: return false

            writeAudioSyncSidecar(audioFile, durationsMs, sentences)
        } catch (_: Exception) {
            false
        } finally {
            runCatching { tempWav?.delete() }
        }
    }

    fun alignSentencesToWavSilences(
        wavFile: File,
        sentences: List<String>,
        totalDurationMs: Long
    ): List<Long>? {
        if (sentences.isEmpty() || totalDurationMs <= 0L) return null
        if (sentences.size == 1) return listOf(totalDurationMs)
        val frameRms = computeWavFrameRms(wavFile, frameMs = 20) ?: return null
        return alignSegmentsToRmsEnvelope(sentences, frameRms, frameMs = 20, totalDurationMs = totalDurationMs)
    }

    fun computeWavFrameRms(wavFile: File, frameMs: Int = 20): FloatArray? {
        if (!wavFile.exists() || wavFile.length() <= 44) return null
        val bytes = wavFile.readBytes()
        val dataOff = WavIo.findWavDataOffset(bytes)
        if (dataOff < 0 || dataOff + 4 > bytes.size || bytes.size < 36) return null
        val channels = ByteBuffer.wrap(bytes, 22, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt().coerceAtLeast(1)
        val sampleRate = ByteBuffer.wrap(bytes, 24, 4).order(ByteOrder.LITTLE_ENDIAN).int.coerceAtLeast(8000)
        val bitsPerSample = ByteBuffer.wrap(bytes, 34, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt()
        if (bitsPerSample != 16) return null

        val chunkSize = ByteBuffer.wrap(bytes, dataOff, 4).order(ByteOrder.LITTLE_ENDIAN).int
        val pcmLen = if (chunkSize in 1..(bytes.size - dataOff - 4)) chunkSize else (bytes.size - dataOff - 4)
        val bytesPerFrame = 2 * channels
        val totalSamples = pcmLen / bytesPerFrame
        val samplesPerWindow = (sampleRate * frameMs / 1000).coerceAtLeast(1)
        val numFrames = (totalSamples / samplesPerWindow).coerceAtLeast(1)
        val rms = FloatArray(numFrames)

        var byteIdx = dataOff + 4
        val pcmEnd = dataOff + 4 + pcmLen
        for (f in 0 until numFrames) {
            var sumSq = 0.0
            var count = 0
            for (s in 0 until samplesPerWindow) {
                if (byteIdx + 1 >= pcmEnd) break
                val lo = bytes[byteIdx].toInt() and 0xFF
                val hi = bytes[byteIdx + 1].toInt()
                val sample = ((hi shl 8) or lo).toShort().toFloat() / 32768f
                sumSq += (sample * sample).toDouble()
                count++
                byteIdx += bytesPerFrame
            }
            rms[f] = if (count > 0) sqrt(sumSq / count).toFloat() else 0f
        }
        return rms
    }

    fun alignSegmentsToRmsEnvelope(
        segments: List<String>,
        frameRms: FloatArray,
        frameMs: Int,
        totalDurationMs: Long
    ): List<Long> {
        if (segments.size <= 1 || frameRms.isEmpty() || totalDurationMs <= 0L) {
            return listOf(totalDurationMs.coerceAtLeast(1L))
        }

        val nonZero = frameRms.filter { it > 0.001f }.sorted()
        val medianRms = if (nonZero.isNotEmpty()) nonZero[nonZero.size / 2] else 0.05f
        val silenceThreshold = (medianRms * 0.22f).coerceIn(0.002f, 0.04f)

        val minSilenceFrames = (140 / frameMs.coerceAtLeast(1)).coerceAtLeast(3)
        data class SilenceValley(val midMs: Long, val durationMs: Long)
        val valleys = mutableListOf<SilenceValley>()
        var runStart = -1
        for (i in frameRms.indices) {
            if (frameRms[i] <= silenceThreshold) {
                if (runStart < 0) runStart = i
            } else {
                if (runStart >= 0) {
                    val runLen = i - runStart
                    if (runLen >= minSilenceFrames && runStart > 2 && i < frameRms.size - 2) {
                        val midFrame = (runStart + i) / 2
                        val midMs = (midFrame.toLong() * frameMs).coerceIn(1L, totalDurationMs - 1L)
                        val durMs = runLen.toLong() * frameMs
                        valleys.add(SilenceValley(midMs, durMs))
                    }
                    runStart = -1
                }
            }
        }

        val weights = segments.map { estimateSpokenDurationUnits(it) }
        val totalWeight = weights.sum().coerceAtLeast(1f)
        val boundariesMs = mutableListOf(0L)
        var accWeight = 0f
        var prevMs = 0L

        for (i in 0 until segments.lastIndex) {
            accWeight += weights[i]
            val expectedMs = ((accWeight / totalWeight) * totalDurationMs.toFloat()).toLong()
                .coerceIn(prevMs + 100L, totalDurationMs - ((segments.lastIndex - i) * 100L))

            val segExpectedDur = ((weights[i] / totalWeight) * totalDurationMs).toLong()
            val windowMs = (segExpectedDur * 0.45).toLong().coerceIn(600L, 3500L)
            val minBound = maxOf(prevMs + 120L, expectedMs - windowMs)
            val maxBound = minOf(totalDurationMs - 120L, expectedMs + windowMs)

            val bestValley = valleys
                .filter { it.midMs in minBound..maxBound }
                .maxByOrNull { v ->
                    val distFrac = abs(v.midMs - expectedMs).toFloat() / windowMs.coerceAtLeast(1L).toFloat()
                    val pauseBonus = (v.durationMs.toFloat() / 600f).coerceAtMost(1.5f)
                    pauseBonus - distFrac * 1.1f
                }

            val chosenMs = (bestValley?.midMs ?: expectedMs).coerceIn(prevMs + 1L, totalDurationMs - 1L)
            boundariesMs.add(chosenMs)
            prevMs = chosenMs
        }
        boundariesMs.add(totalDurationMs)

        return (0 until segments.size).map { idx ->
            (boundariesMs[idx + 1] - boundariesMs[idx]).coerceAtLeast(1L)
        }
    }

    fun writeWavSyncSidecar(destAudioFile: File, chunkFiles: List<File>, segmentTexts: List<String>) {
        if (chunkFiles.size != segmentTexts.size || chunkFiles.isEmpty()) return
        val durations = chunkFiles.map { WavIo.readWavDurationMs(it).coerceAtLeast(1L) }
        writeAudioSyncSidecar(destAudioFile, durations, segmentTexts)
    }

    fun concatenateWavFiles(files: List<File>, destFile: File, interChunkSilenceMs: Int = 0): Boolean {
        val validFiles = files.filter { it.exists() && it.length() > 44 }
        if (validFiles.isEmpty()) return false
        if (validFiles.size == 1) {
            validFiles.first().copyTo(destFile, overwrite = true)
            return destFile.exists() && destFile.length() > 512
        }

        val firstBytes = validFiles.first().readBytes()
        val dataOffset = WavIo.findWavDataOffset(firstBytes)
        if (dataOffset < 0) {
            validFiles.first().copyTo(destFile, overwrite = true)
            return destFile.exists()
        }

        val channels = ByteBuffer.wrap(firstBytes, 22, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt().coerceAtLeast(1)
        val sampleRate = ByteBuffer.wrap(firstBytes, 24, 4).order(ByteOrder.LITTLE_ENDIAN).int.coerceAtLeast(8000)
        val bitsPerSample = ByteBuffer.wrap(firstBytes, 34, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt().coerceAtLeast(8)
        val silenceBytes = if (interChunkSilenceMs > 0) {
            val bytesPerMs = (sampleRate * channels * (bitsPerSample / 8).coerceAtLeast(1)) / 1000
            ByteArray((bytesPerMs * interChunkSilenceMs).coerceAtLeast(0))
        } else {
            ByteArray(0)
        }

        val pcmStreams = mutableListOf<ByteArray>()
        var totalPcmSize = 0
        for ((idx, f) in validFiles.withIndex()) {
            val bytes = f.readBytes()
            val off = WavIo.findWavDataOffset(bytes)
            if (off >= 0 && off + 4 <= bytes.size) {
                val chunkSize = ByteBuffer.wrap(bytes, off, 4).order(ByteOrder.LITTLE_ENDIAN).int
                val actualDataSize = if (chunkSize in 1..(bytes.size - off - 4)) chunkSize else (bytes.size - off - 4)
                val pcm = bytes.copyOfRange(off + 4, off + 4 + actualDataSize)
                pcmStreams.add(pcm)
                totalPcmSize += pcm.size
                if (silenceBytes.isNotEmpty() && idx < validFiles.lastIndex) {
                    pcmStreams.add(silenceBytes)
                    totalPcmSize += silenceBytes.size
                }
            }
        }

        val header = firstBytes.copyOf(dataOffset + 4)
        val riffSize = header.size + totalPcmSize - 8
        ByteBuffer.wrap(header, 4, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(riffSize)
        ByteBuffer.wrap(header, dataOffset, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(totalPcmSize)

        destFile.outputStream().use { out ->
            out.write(header)
            for (pcm in pcmStreams) {
                out.write(pcm)
            }
            out.flush()
        }
        return destFile.exists() && destFile.length() > 512
    }
}
