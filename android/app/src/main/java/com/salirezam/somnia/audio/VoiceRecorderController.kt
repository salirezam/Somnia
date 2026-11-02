package com.salirezam.somnia.audio

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import java.io.File

class VoiceRecorderController(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var previewPlayer: MediaPlayer? = null
    private var currentOutputFile: File? = null
    private var startTimeMs: Long = 0L

    fun startRecording(outputFile: File): Boolean {
        stopRecording()
        stopPreview()
        return try {
            val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44100)
                setAudioEncodingBitRate(128000)
                setOutputFile(outputFile.absolutePath)
                prepare()
                start()
            }
            recorder = mediaRecorder
            currentOutputFile = outputFile
            startTimeMs = System.currentTimeMillis()
            true
        } catch (_: Exception) {
            recorder = null
            false
        }
    }

    fun stopRecording(): Pair<File, Int>? {
        val activeRecorder = recorder ?: return null
        val file = currentOutputFile
        val elapsedSec = ((System.currentTimeMillis() - startTimeMs) / 1000L).toInt().coerceAtLeast(1)
        return try {
            activeRecorder.stop()
            activeRecorder.release()
            recorder = null
            if (file != null && file.exists()) file to elapsedSec else null
        } catch (_: Exception) {
            try {
                activeRecorder.release()
            } catch (_: Exception) {
            }
            recorder = null
            null
        }
    }

    fun playPreview(filePath: String, onFinished: () -> Unit = {}) {
        stopPreview()
        if (!File(filePath).exists()) {
            onFinished()
            return
        }
        try {
            previewPlayer = MediaPlayer().apply {
                setDataSource(filePath)
                setOnCompletionListener {
                    stopPreview()
                    onFinished()
                }
                prepare()
                start()
            }
        } catch (_: Exception) {
            stopPreview()
            onFinished()
        }
    }

    fun stopPreview() {
        try {
            previewPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            previewPlayer?.release()
        } catch (_: Exception) {
        }
        previewPlayer = null
    }

    fun release() {
        stopRecording()
        stopPreview()
    }
}
