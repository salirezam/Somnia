package com.salirezam.somnia.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaPlayer
import android.media.MediaRecorder
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

class VoiceRecorderController(private val context: Context) {
    private var audioRecord: AudioRecord? = null
    private var recordingThread: Thread? = null
    @Volatile
    private var isCapturingPcm: Boolean = false
    private var pcmBuffer: ByteArrayOutputStream? = null

    private var previewPlayer: MediaPlayer? = null
    private var currentPreviewPath: String? = null
    private var onPreviewStateChanged: ((Boolean) -> Unit)? = null
    private var currentOutputFile: File? = null
    private var startTimeMs: Long = 0L

    @SuppressLint("MissingPermission")
    fun startRecording(outputFile: File): Boolean {
        stopRecording()
        stopPreview()
        return try {
            val sampleRate = 24000
            val channelConfig = AudioFormat.CHANNEL_IN_MONO
            val audioFormat = AudioFormat.ENCODING_PCM_16BIT
            val minBuf = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat)
                .coerceAtLeast(4096)

            val record = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                channelConfig,
                audioFormat,
                minBuf * 2
            )
            if (record.state != AudioRecord.STATE_INITIALIZED) {
                record.release()
                return false
            }

            val stream = ByteArrayOutputStream()
            pcmBuffer = stream
            currentOutputFile = outputFile
            startTimeMs = System.currentTimeMillis()
            isCapturingPcm = true
            audioRecord = record
            record.startRecording()

            recordingThread = Thread {
                val buf = ByteArray(2048)
                while (isCapturingPcm) {
                    val read = record.read(buf, 0, buf.size)
                    if (read > 0) {
                        synchronized(stream) {
                            stream.write(buf, 0, read)
                        }
                    }
                }
            }.apply { start() }
            true
        } catch (_: Exception) {
            isCapturingPcm = false
            audioRecord = null
            false
        }
    }

    fun stopRecording(): Pair<File, Int>? {
        val activeRecord = audioRecord ?: return null
        isCapturingPcm = false
        val file = currentOutputFile
        val elapsedSec = ((System.currentTimeMillis() - startTimeMs) / 1000L).toInt().coerceAtLeast(1)
        return try {
            recordingThread?.join(1000L)
            recordingThread = null
            activeRecord.stop()
            activeRecord.release()
            audioRecord = null

            val pcmBytes = pcmBuffer?.let {
                synchronized(it) { it.toByteArray() }
            } ?: ByteArray(0)
            pcmBuffer = null

            if (file != null && pcmBytes.isNotEmpty()) {
                writeWavFile(file, pcmBytes, sampleRate = 24000, channels = 1)
                if (file.exists()) file to elapsedSec else null
            } else {
                null
            }
        } catch (_: Exception) {
            try {
                activeRecord.release()
            } catch (_: Exception) {
            }
            audioRecord = null
            null
        }
    }

    private fun writeWavFile(destFile: File, pcmData: ByteArray, sampleRate: Int, channels: Int) {
        val byteRate = sampleRate * channels * 2
        val totalDataLen = pcmData.size + 36
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1) // PCM
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort((channels * 2).toShort())
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcmData.size)
        }.array()

        FileOutputStream(destFile).use { out ->
            out.write(header)
            out.write(pcmData)
            out.flush()
        }
    }

    fun togglePreview(filePath: String, onStateChanged: (Boolean) -> Unit = {}) {
        val activePlayer = previewPlayer
        if (activePlayer != null && currentPreviewPath == filePath) {
            stopPreview()
            onStateChanged(false)
            return
        }
        playPreview(filePath, onStateChanged)
    }

    fun playPreview(filePath: String, onStateChanged: (Boolean) -> Unit = {}) {
        stopPreview()
        if (!File(filePath).exists()) {
            onStateChanged(false)
            return
        }
        try {
            currentPreviewPath = filePath
            onPreviewStateChanged = onStateChanged
            previewPlayer = MediaPlayer().apply {
                setDataSource(filePath)
                setOnCompletionListener {
                    stopPreview()
                }
                prepare()
                start()
            }
            onStateChanged(true)
        } catch (_: Exception) {
            stopPreview()
            onStateChanged(false)
        }
    }

    fun stopPreview() {
        val callback = onPreviewStateChanged
        onPreviewStateChanged = null
        currentPreviewPath = null
        try {
            previewPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            previewPlayer?.release()
        } catch (_: Exception) {
        }
        previewPlayer = null
        callback?.invoke(false)
    }

    fun release() {
        stopRecording()
        stopPreview()
    }
}
