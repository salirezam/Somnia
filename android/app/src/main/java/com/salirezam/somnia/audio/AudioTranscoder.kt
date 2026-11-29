package com.salirezam.somnia.audio

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.exp
import kotlin.math.sin

/**
 * Audio transcoding, media duration inspection, and offline lullaby synthesis utilities.
 */
object AudioTranscoder {

    fun ensureWavFormat(inputFile: File): File {
        if (inputFile.extension.equals("wav", ignoreCase = true)) return inputFile
        val outWav = File(inputFile.parentFile, "${inputFile.nameWithoutExtension}_conv.wav")
        return try {
            val extractor = MediaExtractor()
            extractor.setDataSource(inputFile.absolutePath)
            var trackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    trackIndex = i
                    format = f
                    break
                }
            }
            if (trackIndex < 0 || format == null) {
                extractor.release()
                return inputFile
            }
            extractor.selectTrack(trackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME)!!
            val sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else 44100
            val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else 1

            val codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val pcmOut = ByteArrayOutputStream()
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)!!
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIdx = codec.dequeueOutputBuffer(info, 10_000)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0) {
                        val chunk = ByteArray(info.size)
                        outBuf.get(chunk)
                        outBuf.clear()
                        pcmOut.write(chunk)
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                }
            }
            codec.stop()
            codec.release()
            extractor.release()

            val pcmBytes = pcmOut.toByteArray()
            if (pcmBytes.isNotEmpty()) {
                WavIo.writePcmToWav(outWav, pcmBytes, sampleRate, channels)
                outWav
            } else {
                inputFile
            }
        } catch (_: Exception) {
            inputFile
        }
    }

    fun readMediaDurationMs(audioFile: File): Long {
        if (!audioFile.exists() || audioFile.length() <= 44) return 0L
        val wavDur = WavIo.readWavDurationMs(audioFile)
        if (wavDur > 0L) return wavDur
        return runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(audioFile.absolutePath)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrDefault(0L)
    }

    fun writeCalmLullabyWav(destFile: File, durationSeconds: Int): Boolean {
        return try {
            val sampleRate = 24000
            val totalSamples = sampleRate * durationSeconds
            val pcm = ByteArray(totalSamples * 2)
            val notes = doubleArrayOf(261.63, 329.63, 392.00, 523.25, 392.00, 329.63)
            for (i in 0 until totalSamples) {
                val t = i.toDouble() / sampleRate.toDouble()
                val noteIdx = ((t / 2.0).toInt()) % notes.size
                val freq = notes[noteIdx]
                val localT = t % 2.0
                val env = exp(-localT * 1.4) * (1.0 - exp(-localT * 18.0))
                val sample = (sin(2.0 * Math.PI * freq * t) * 0.25 * env * 32767.0).toInt()
                    .coerceIn(-32767, 32767).toShort()
                pcm[i * 2] = (sample.toInt() and 0xff).toByte()
                pcm[i * 2 + 1] = ((sample.toInt() shr 8) and 0xff).toByte()
            }
            WavIo.writePcmToWav(destFile, pcm, sampleRate, 1)
            destFile.exists() && destFile.length() > 1024
        } catch (_: Exception) {
            false
        }
    }
}
