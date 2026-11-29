package com.salirezam.somnia.ui.i18n

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.salirezam.somnia.R
import com.salirezam.somnia.model.CoverEngine
import com.salirezam.somnia.model.StoryLanguage
import com.salirezam.somnia.model.VoiceEngine
import com.salirezam.somnia.model.VoiceMood
import com.salirezam.somnia.ui.SomniaTab
import java.util.Locale

val LocalLocalizedContext = compositionLocalOf<Context?> { null }

@Composable
fun localizedString(@StringRes resId: Int, vararg formatArgs: Any): String {
    val ctx = LocalLocalizedContext.current ?: LocalContext.current
    return if (formatArgs.isEmpty()) ctx.getString(resId) else ctx.getString(resId, *formatArgs)
}

/**
 * Typed, resource-backed UI message so ViewModels can emit localized status/error messages
 * without hardcoding Farsi/English copy inside domain logic.
 */
sealed interface UiMessage {
    data class Resource(@StringRes val resId: Int, val args: List<Any> = emptyList()) : UiMessage
    data class Plain(val text: String) : UiMessage

    fun resolve(context: Context): String = when (this) {
        is Resource -> if (args.isEmpty()) context.getString(resId) else context.getString(resId, *args.toTypedArray())
        is Plain -> text
    }
}

/**
 * Provides a localized [Context] matching the user's selected in-app [StoryLanguage] so
 * `stringResource(...)` and `pluralStringResource(...)` resolve immediately without recreating
 * the Activity.
 */
@Composable
fun LocalizedContextProvider(
    language: StoryLanguage,
    content: @Composable () -> Unit
) {
    val baseContext = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val localizedContext = remember(baseContext, baseConfig, language) {
        val locale = if (language == StoryLanguage.FA) Locale.forLanguageTag("fa") else Locale.ENGLISH
        val config = Configuration(baseConfig).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
        baseContext.createConfigurationContext(config)
    }
    CompositionLocalProvider(LocalLocalizedContext provides localizedContext) {
        content()
    }
}

@StringRes
fun SomniaTab.labelRes(): Int = when (this) {
    SomniaTab.STORIES -> R.string.tab_stories
    SomniaTab.PLAYLISTS -> R.string.tab_playlists
    SomniaTab.VOICES -> R.string.tab_voices
}

@StringRes
fun VoiceEngine.labelRes(): Int = when (this) {
    VoiceEngine.RAAVI_TTS -> R.string.voice_engine_raavi_label
    VoiceEngine.CILLA_MINI_LOCAL -> R.string.voice_engine_cilla_label
    VoiceEngine.OMNIVOICE -> R.string.voice_engine_omnivoice_label
    VoiceEngine.POCKET_TTS_FARSI -> R.string.voice_engine_pocket_label
    VoiceEngine.GEMINI_FLASH_TTS -> R.string.voice_engine_gemini_label
    VoiceEngine.GOOGLE_TTS -> R.string.voice_engine_google_label
    VoiceEngine.LOCAL_SAMPLE -> R.string.voice_engine_local_sample_label
}

@StringRes
fun VoiceEngine.descriptionRes(): Int = when (this) {
    VoiceEngine.RAAVI_TTS -> R.string.voice_engine_raavi_desc
    VoiceEngine.CILLA_MINI_LOCAL -> R.string.voice_engine_cilla_desc
    VoiceEngine.OMNIVOICE -> R.string.voice_engine_omnivoice_desc
    VoiceEngine.POCKET_TTS_FARSI -> R.string.voice_engine_pocket_desc
    VoiceEngine.GEMINI_FLASH_TTS -> R.string.voice_engine_gemini_desc
    VoiceEngine.GOOGLE_TTS -> R.string.voice_engine_google_desc
    VoiceEngine.LOCAL_SAMPLE -> R.string.voice_engine_local_sample_desc
}

@StringRes
fun CoverEngine.labelRes(): Int = when (this) {
    CoverEngine.CLOUDFLARE_FLUX -> R.string.cover_engine_cloudflare_label
    CoverEngine.HF_FLUX_FREE -> R.string.cover_engine_hf_flux_label
    CoverEngine.GEMINI_IMAGE -> R.string.cover_engine_gemini_label
    CoverEngine.SOMNIA_CARTOON -> R.string.cover_engine_cartoon_label
    CoverEngine.POLLINATIONS_AI -> R.string.cover_engine_pollinations_label
}

@StringRes
fun CoverEngine.descriptionRes(): Int = when (this) {
    CoverEngine.CLOUDFLARE_FLUX -> R.string.cover_engine_cloudflare_desc
    CoverEngine.HF_FLUX_FREE -> R.string.cover_engine_hf_flux_desc
    CoverEngine.GEMINI_IMAGE -> R.string.cover_engine_gemini_desc
    CoverEngine.SOMNIA_CARTOON -> R.string.cover_engine_cartoon_desc
    CoverEngine.POLLINATIONS_AI -> R.string.cover_engine_pollinations_desc
}

@StringRes
fun VoiceMood.labelRes(): Int = when (this) {
    VoiceMood.CALM -> R.string.mood_calm
    VoiceMood.EXCITED -> R.string.mood_excited
    VoiceMood.SCARY -> R.string.mood_scary
    VoiceMood.SLEEPY -> R.string.mood_sleepy
}
