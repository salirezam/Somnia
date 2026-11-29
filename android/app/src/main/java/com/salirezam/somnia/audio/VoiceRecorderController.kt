package com.salirezam.somnia.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaPlayer
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicInteger

class VoiceRecorderController(private val context: Context) {
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var audioRecord: AudioRecord? = null
    private var recordingJob: Job? = null
    @Volatile
    private var isCapturingPcm: Boolean = false
    private val capturedPcmBytes = AtomicInteger(0)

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
            val sampleRate = SAMPLE_RATE_HZ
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

            outputFile.parentFile?.mkdirs()
            // Write placeholder 44-byte WAV header up front and stream PCM directly to disk
            val outStream = BufferedOutputStream(FileOutputStream(outputFile))
            outStream.write(WavIo.buildWavHeader(0, sampleRate, channels = 1))

            capturedPcmBytes.set(0)
            currentOutputFile = outputFile
            startTimeMs = System.currentTimeMillis()
            isCapturingPcm = true
            audioRecord = record
            record.startRecording()

            recordingJob = ioScope.launch {
                val buf = ByteArray(2048)
                try {
                    outStream.use { stream ->
                        while (isActive && isCapturingPcm) {
                            val read = record.read(buf, 0, buf.size)
                            if (read > 0) {
                                stream.write(buf, 0, read)
                                capturedPcmBytes.addAndGet(read)
                            }
                        }
                        stream.flush()
                    }
                } catch (_: Exception) {
                    runCatching { outStream.close() }
                }
            }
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
            val job = recordingJob
            recordingJob = null
            if (job != null) {
                runBlocking {
                    withTimeoutOrNull(1500L) { job.join() }
                }
            }
            activeRecord.stop()
            activeRecord.release()
            audioRecord = null

            val totalPcm = capturedPcmBytes.get()
            if (file != null && file.exists() && totalPcm > 0) {
                WavIo.patchWavHeaderSizes(file, totalPcm)
                file to elapsedSec
            } else {
                runCatching { file?.delete() }
                null
            }
        } catch (_: Exception) {
            runCatching { activeRecord.release() }
            audioRecord = null
            null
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
                setOnPreparedListener { mp ->
                    if (currentPreviewPath == filePath) {
                        mp.start()
                        onStateChanged(true)
                    } else {
                        runCatching { mp.release() }
                    }
                }
                setOnErrorListener { _, _, _ ->
                    stopPreview()
                    onStateChanged(false)
                    true
                }
                prepareAsync()
            }
        } catch (_: Exception) {
            stopPreview()
            onStateChanged(false)
        }
    }

    fun stopPreview() {
        val callback = onPreviewStateChanged
        onPreviewStateChanged = null
        currentPreviewPath = null
        runCatching { previewPlayer?.stop() }
        runCatching { previewPlayer?.release() }
        previewPlayer = null
        callback?.invoke(false)
    }

    fun release() {
        stopRecording()
        stopPreview()
        ioScope.cancel()
    }

    companion object {
        private const val SAMPLE_RATE_HZ = 24000
    }
}
