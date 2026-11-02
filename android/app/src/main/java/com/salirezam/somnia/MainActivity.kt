package com.salirezam.somnia

import android.media.MediaPlayer
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.salirezam.somnia.audio.VoiceRecorderController
import com.salirezam.somnia.data.SomniaStorage
import com.salirezam.somnia.model.StoryLanguage
import com.salirezam.somnia.ui.SomniaApp
import com.salirezam.somnia.ui.SomniaViewModel
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    private val viewModel: SomniaViewModel by viewModels()
    private lateinit var storage: SomniaStorage
    private lateinit var voiceRecorder: VoiceRecorderController

    private var mediaPlayer: MediaPlayer? = null
    private var activeMediaFilePath: String? = null
    private var tts: TextToSpeech? = null
    private var ttsReady by mutableStateOf(false)
    private var lastSpokenKey: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        storage = SomniaStorage(this)
        voiceRecorder = VoiceRecorderController(this)
        viewModel.attachStorage(storage)

        tts = TextToSpeech(this) { status ->
            ttsReady = (status == TextToSpeech.SUCCESS)
            if (ttsReady) {
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        runOnUiThread { viewModel.onStoryPlaybackFinished() }
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {}
                })
            }
        }

        setContent {
            val state by viewModel.state.collectAsState()
            val activeStory = state.activeStory
            val localAudioPath = activeStory?.audioPathsByVoice?.get(state.activeVoiceId)
                ?: activeStory?.audioPathForVoice(state.activeVoiceId)

            LaunchedEffect(state.elapsedSeconds) {
                val mp = mediaPlayer ?: return@LaunchedEffect
                if (mp.isPlaying && mp.duration > 0) {
                    val totalStoryVirtualSec = ((activeStory?.durationMinutes ?: 10) * 60).coerceAtLeast(60)
                    val targetFraction = (state.elapsedSeconds.toFloat() / totalStoryVirtualSec.toFloat()).coerceIn(0f, 1f)
                    val mpDurationSec = (mp.duration / 1000).coerceAtLeast(1)
                    val currentPosSec = (mp.currentPosition / 1000).coerceAtLeast(0)
                    // If user scrubbed seekbar, sync MediaPlayer position
                    if (abs(state.elapsedSeconds - currentPosSec) > 3) {
                        val targetMs = if (state.elapsedSeconds <= mpDurationSec) {
                            state.elapsedSeconds * 1000
                        } else {
                            (targetFraction * mp.duration).toInt()
                        }
                        runCatching { mp.seekTo(targetMs.coerceIn(0, mp.duration)) }
                    }
                }
            }

            LaunchedEffect(state.isPlaying, state.activeStoryId, state.activeVoiceId, localAudioPath, ttsReady) {
                val story = state.activeStory
                if (!state.isPlaying || story == null) {
                    pauseMediaAndTts()
                    return@LaunchedEffect
                }

                if (localAudioPath != null && File(localAudioPath).exists()) {
                    tts?.stop()
                    lastSpokenKey = null
                    playOrResumeLocalFile(localAudioPath)
                } else {
                    releaseMediaPlayer()
                    val key = "${story.id}:${state.activeVoiceId}"
                    if (ttsReady && lastSpokenKey != key) {
                        val locale = if (story.language == StoryLanguage.FA) {
                            Locale.forLanguageTag("fa-IR")
                        } else {
                            Locale.US
                        }
                        val params = Bundle().apply {
                            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, state.playbackVolume)
                        }
                        val langResult = tts?.setLanguage(locale) ?: TextToSpeech.LANG_NOT_SUPPORTED
                        if (langResult != TextToSpeech.LANG_MISSING_DATA && langResult != TextToSpeech.LANG_NOT_SUPPORTED) {
                            tts?.setSpeechRate(0.9f)
                            tts?.speak(story.text, TextToSpeech.QUEUE_FLUSH, params, key)
                            lastSpokenKey = key
                        }
                    }
                }

                while (state.isPlaying) {
                    delay(1000L)
                    val mp = mediaPlayer
                    val vol = viewModel.state.value.playbackVolume
                    if (mp != null && mp.isPlaying) {
                        mp.setVolume(vol, vol)
                        val posSec = (mp.currentPosition / 1000).coerceAtLeast(0)
                        val durSec = (mp.duration / 1000).coerceAtLeast(1)
                        val storyVirtualSec = ((viewModel.state.value.activeStory?.durationMinutes ?: 10) * 60).coerceAtLeast(60)
                        val scaledSec = ((posSec.toFloat() / durSec.toFloat()) * storyVirtualSec).toInt()
                        viewModel.tickPlaybackSecond(scaledSec, storyVirtualSec)
                    } else if (tts?.isSpeaking == true) {
                        viewModel.tickPlaybackSecond()
                    }
                }
            }

            SomniaApp(
                viewModel = viewModel,
                storage = storage,
                voiceRecorder = voiceRecorder
            )
        }
    }

    private fun playOrResumeLocalFile(filePath: String) {
        try {
            if (activeMediaFilePath == filePath && mediaPlayer != null) {
                if (mediaPlayer?.isPlaying == false) {
                    mediaPlayer?.start()
                }
                return
            }
            releaseMediaPlayer()
            mediaPlayer = MediaPlayer().apply {
                setDataSource(filePath)
                setOnCompletionListener {
                    activeMediaFilePath = null
                    viewModel.onStoryPlaybackFinished()
                }
                prepare()
                start()
            }
            activeMediaFilePath = filePath
        } catch (_: Exception) {
            releaseMediaPlayer()
        }
    }

    private fun pauseMediaAndTts() {
        try {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
            }
        } catch (_: Exception) {
        }
        tts?.stop()
        lastSpokenKey = null
    }

    private fun releaseMediaPlayer() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        activeMediaFilePath = null
    }

    override fun onDestroy() {
        voiceRecorder.release()
        releaseMediaPlayer()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
