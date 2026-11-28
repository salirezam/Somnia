package com.salirezam.somnia.audio

import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Shared PCM/WAV header, duration, and streaming patch utilities.
 */
object WavIo {
    const val HEADER_SIZE_BYTES = 44

    fun buildWavHeader(
        pcmDataSize: Int,
        sampleRate: Int,
        channels: Int = 1,
        bitsPerSample: Int = 16
    ): ByteArray {
        val safePcm = pcmDataSize.coerceAtLeast(0)
        val byteRate = sampleRate * channels * (bitsPerSample / 8)
        val blockAlign = channels * (bitsPerSample / 8)
        return ByteBuffer.allocate(HEADER_SIZE_BYTES).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(safePcm + 36)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1) // PCM
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(safePcm)
        }.array()
    }

    fun writePcmToWav(
        destFile: File,
        pcmData: ByteArray,
        sampleRate: Int,
        channels: Int = 1,
        bitsPerSample: Int = 16
    ) {
        destFile.parentFile?.mkdirs()
        val header = buildWavHeader(pcmData.size, sampleRate, channels, bitsPerSample)
        FileOutputStream(destFile).use { out ->
            out.write(header)
            out.write(pcmData)
            out.flush()
        }
    }

    /**
     * Patches the RIFF chunk size (offset 4) and data chunk size (offset 40) of a streamed WAV file
     * after PCM capture finishes.
     */
    fun patchWavHeaderSizes(wavFile: File, pcmDataSize: Int) {
        val safePcm = pcmDataSize.coerceAtLeast(0)
        val riffSize = safePcm + 36
        RandomAccessFile(wavFile, "rw").use { raf ->
            raf.seek(4L)
            raf.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(riffSize).array())
            raf.seek(40L)
            raf.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(safePcm).array())
        }
    }

    fun findWavDataOffset(bytes: ByteArray): Int {
        for (i in 12 until bytes.size - 8) {
            if (bytes[i] == 'd'.code.toByte() &&
                bytes[i + 1] == 'a'.code.toByte() &&
                bytes[i + 2] == 't'.code.toByte() &&
                bytes[i + 3] == 'a'.code.toByte()
            ) {
                return i + 4
            }
        }
        return -1
    }

    fun readWavDurationMs(wavFile: File): Long {
        if (!wavFile.exists() || wavFile.length() <= HEADER_SIZE_BYTES) return 0L
        val bytes = wavFile.readBytes()
        val dataOff = findWavDataOffset(bytes)
        if (dataOff < 0 || dataOff + 4 > bytes.size || bytes.size < 36) return 0L
        val channels = ByteBuffer.wrap(bytes, 22, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt().coerceAtLeast(1)
        val sampleRate = ByteBuffer.wrap(bytes, 24, 4).order(ByteOrder.LITTLE_ENDIAN).int.coerceAtLeast(8000)
        val bitsPerSample = ByteBuffer.wrap(bytes, 34, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt().coerceAtLeast(8)
        val chunkSize = ByteBuffer.wrap(bytes, dataOff, 4).order(ByteOrder.LITTLE_ENDIAN).int
        val pcmBytes = if (chunkSize in 1..(bytes.size - dataOff - 4)) chunkSize else (bytes.size - dataOff - 4)
        val bytesPerSec = sampleRate.toLong() * channels.toLong() * (bitsPerSample / 8).coerceAtLeast(1).toLong()
        return if (bytesPerSec > 0L) (pcmBytes.toLong() * 1000L) / bytesPerSec else 0L
    }
}
