package com.salirezam.somnia.audio

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import java.io.File

class VoiceRecorderController(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var previewPlayer: MediaPlayer? = null
    private var currentPreviewPath: String? = null
    private var onPreviewStateChanged: ((Boolean) -> Unit)? = null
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
