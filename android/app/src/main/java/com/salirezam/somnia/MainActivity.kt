package com.salirezam.somnia

import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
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
import com.salirezam.somnia.media.SomniaPlaybackClient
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
    private lateinit var playbackClient: SomniaPlaybackClient

    private var tts: TextToSpeech? = null
    private var ttsReady by mutableStateOf(false)
    private var lastSpokenKey: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        storage = SomniaStorage(this)
        voiceRecorder = VoiceRecorderController(this)
        playbackClient = SomniaPlaybackClient(
            context = this,
            onPlaybackEnded = { viewModel.onStoryPlaybackFinished() },
            onDurationKnown = { durSec -> viewModel.setPlaybackDurationSeconds(durSec) }
        )
        playbackClient.connect()
        viewModel.attachStorage(storage)

        val authManager = GoogleAuthManager(applicationContext)
        val driveEngine = DriveBackupEngine()
        val shareManager = SomniaShareManager()
        val cm = getSystemService(ConnectivityManager::class.java)
        viewModel.attachCloudServices(
            authManager = authManager,
            backupEngine = driveEngine,
            somniaShareManager = shareManager,
            networkAvailableProvider = { isOnline(cm) }
        )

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
                playbackClient.seekToMs(targetSec * 1000L)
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
                    val voiceName = state.voiceById(state.activeVoiceId).displayName(state.uiLanguage)
                    playbackClient.playOrResumeLocalFile(
                        filePath = localAudioPath,
                        title = story.title,
                        artist = voiceName,
                        artworkPath = story.illustration.localImagePath
                    )
                } else {
                    playbackClient.stopAndClear()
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
                    val vol = viewModel.state.value.playbackVolume
                    if (playbackClient.isPlaying) {
                        if (vol != lastAppliedVolume) {
                            playbackClient.setVolume(vol)
                            lastAppliedVolume = vol
                        }
                        val posMs = playbackClient.currentPositionMs
                        val durMs = playbackClient.durationMs.coerceAtLeast(1000L)
                        viewModel.updatePlaybackPositionMs(posMs, durMs)
                        if (subTicks == 0) {
                            val posSec = (posMs / 1000L).toInt().coerceAtLeast(0)
                            val durSec = (durMs / 1000L).toInt().coerceAtLeast(1)
                            viewModel.tickPlaybackSecond(posSec, durSec)
                        }
                    } else if (subTicks == 0) {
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

    private fun pauseMediaAndTts() {
        playbackClient.pause()
        tts?.stop()
        lastSpokenKey = null
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingShareIntent(intent)
    }

    private var lastHandledShareUri: String? = null

    private fun handleIncomingShareIntent(intent: Intent?) {
        if (intent == null) return
        if ((intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return
        if (intent.action != Intent.ACTION_VIEW) return
        val uri = intent.data ?: return
        if (!uri.scheme.equals("content", ignoreCase = true)) return
        val uriKey = uri.toString()
        if (uriKey == lastHandledShareUri) return
        lastHandledShareUri = uriKey
        viewModel.stageIncomingBundleForConfirmation(applicationContext, uri)
    }

    private fun isOnline(cm: ConnectivityManager?): Boolean {
        val active = cm?.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    override fun onDestroy() {
        voiceRecorder.release()
        // Release only the Activity's MediaController binding; SomniaPlaybackService stays alive
        // across configuration changes and screen-off bedtime playback.
        playbackClient.release()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
