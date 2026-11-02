package com.salirezam.somnia

import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.salirezam.somnia.model.StoryLanguage
import com.salirezam.somnia.ui.SomniaApp
import com.salirezam.somnia.ui.SomniaViewModel
import kotlinx.coroutines.delay
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val viewModel: SomniaViewModel by viewModels()
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var lastSpokenStoryId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // shortcut: built-in Android TTS stand-in for Phase 1, replaced by saved OmniVoice audio in Phase 2/3
        tts = TextToSpeech(this) { status ->
            ttsReady = (status == TextToSpeech.SUCCESS)
        }

        setContent {
            val state by viewModel.state.collectAsState()

            LaunchedEffect(state.isPlaying, state.activeStoryId) {
                val story = state.activeStory
                if (state.isPlaying && story != null) {
                    if (ttsReady && lastSpokenStoryId != story.id) {
                        val locale = if (story.language == StoryLanguage.FA) {
                            Locale.forLanguageTag("fa-IR")
                        } else {
                            Locale.US
                        }
                        tts?.language = locale
                        tts?.setSpeechRate(0.9f)
                        tts?.speak(story.text, TextToSpeech.QUEUE_FLUSH, null, story.id)
                        lastSpokenStoryId = story.id
                    }
                    while (state.isPlaying) {
                        delay(1000L)
                        viewModel.seekBySeconds(1)
                    }
                } else {
                    tts?.stop()
                    lastSpokenStoryId = null
                }
            }

            SomniaApp(viewModel = viewModel)
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
