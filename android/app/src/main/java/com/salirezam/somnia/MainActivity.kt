package com.salirezam.somnia

import android.content.Intent
import android.media.MediaPlayer
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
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
import com.salirezam.somnia.cloud.DriveBackupEngine
import com.salirezam.somnia.cloud.GoogleAuthManager
import com.salirezam.somnia.data.SomniaStorage
import com.salirezam.somnia.model.StoryLanguage
import com.salirezam.somnia.share.SomniaShareManager
import com.salirezam.somnia.ui.SomniaApp
import com.salirezam.somnia.ui.SomniaViewModel
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val viewModel: SomniaViewModel by viewModels()
    private lateinit var storage: SomniaStorage
    private lateinit var voiceRecorder: VoiceRecorderController
    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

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

        val authManager = GoogleAuthManager(applicationContext)
        val driveEngine = DriveBackupEngine()
        val shareManager = SomniaShareManager()
        val cm = getSystemService(ConnectivityManager::class.java)
        connectivityManager = cm
        viewModel.attachCloudServices(
            authManager = authManager,
            backupEngine = driveEngine,
            somniaShareManager = shareManager,
            networkAvailableProvider = { isOnline(cm) }
        )

        if (cm != null) {
            val cb = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    viewModel.onNetworkAvailable()
                }
            }
            networkCallback = cb
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            runCatching { cm.registerNetworkCallback(req, cb) }
        }

        handleIncomingShareIntent(intent)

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

            LaunchedEffect(state.userSeekTargetSeconds) {
                val targetSec = state.userSeekTargetSeconds ?: return@LaunchedEffect
                val mp = mediaPlayer
                if (mp != null && mp.duration > 0) {
                    val targetMs = (targetSec * 1000).coerceIn(0, mp.duration)
                    runCatching { mp.seekTo(targetMs) }
                }
                viewModel.consumeUserSeek()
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

                var lastAppliedVolume = -1f
                var subTicks = 0
                while (state.isPlaying) {
                    delay(250L)
                    subTicks = (subTicks + 1) % 4
                    val mp = mediaPlayer
                    val vol = viewModel.state.value.playbackVolume
                    if (mp != null && mp.isPlaying) {
                        if (vol != lastAppliedVolume) {
                            mp.setVolume(vol, vol)
                            lastAppliedVolume = vol
                        }
                        val posMs = mp.currentPosition.toLong().coerceAtLeast(0L)
                        val durMs = mp.duration.toLong().coerceAtLeast(1000L)
                        viewModel.updatePlaybackPositionMs(posMs, durMs)
                        if (subTicks == 0) {
                            val posSec = (posMs / 1000L).toInt().coerceAtLeast(0)
                            val durSec = (durMs / 1000L).toInt().coerceAtLeast(1)
                            viewModel.tickPlaybackSecond(posSec, durSec)
                        }
                    } else if (tts?.isSpeaking == true && subTicks == 0) {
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
                val durSec = (duration / 1000).coerceAtLeast(1)
                viewModel.setPlaybackDurationSeconds(durSec)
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingShareIntent(intent)
    }

    private var lastHandledShareUri: String? = null

    private fun handleIncomingShareIntent(intent: Intent?) {
        if (intent == null) return
        // Ignore re-delivered intents when reopening from Android Recents
        if ((intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return
        if (intent.action != Intent.ACTION_VIEW) return
        val uri = intent.data ?: return
        // Strictly reject file:// and any non-content:// scheme
        if (!uri.scheme.equals("content", ignoreCase = true)) return
        val uriKey = uri.toString()
        if (uriKey == lastHandledShareUri) return
        lastHandledShareUri = uriKey
        // Stage preview and ask user to confirm before importing anything
        viewModel.stageIncomingBundleForConfirmation(applicationContext, uri)
    }

    private fun isOnline(cm: ConnectivityManager?): Boolean {
        val active = cm?.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    override fun onDestroy() {
        networkCallback?.let { cb ->
            runCatching { connectivityManager?.unregisterNetworkCallback(cb) }
        }
        networkCallback = null
        voiceRecorder.release()
        releaseMediaPlayer()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
