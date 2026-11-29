package com.salirezam.somnia.ui.settings


import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import com.salirezam.somnia.local.CillaModelStatus
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.FormatClear
import androidx.compose.material.icons.outlined.Forward5
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MicNone
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.Replay5
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.salirezam.somnia.BuildConfig
import com.salirezam.somnia.audio.VoiceRecorderController
import com.salirezam.somnia.update.AppUpdateInfo
import com.salirezam.somnia.update.AppUpdateManager
import kotlinx.coroutines.launch
import java.io.File
import com.salirezam.somnia.data.SomniaStorage
import com.salirezam.somnia.model.CoverEngine
import com.salirezam.somnia.model.Playlist
import com.salirezam.somnia.model.Story
import com.salirezam.somnia.model.StoryLanguage
import com.salirezam.somnia.model.VoiceEngine
import com.salirezam.somnia.model.VoiceMood
import com.salirezam.somnia.model.VoiceProfile
import com.salirezam.somnia.model.estimateSpokenDurationUnits
import com.salirezam.somnia.model.formatSeconds
import com.salirezam.somnia.model.seekFractionForScene
import com.salirezam.somnia.model.syncSceneAndProgress
import com.salirezam.somnia.model.toLocalizedDigits
import com.salirezam.somnia.network.SomniaCloudGenerator
import com.salirezam.somnia.share.SomniaShareManager
import com.salirezam.somnia.ui.theme.LocalSomniaColors
import com.salirezam.somnia.ui.theme.SomniaTheme
import com.salirezam.somnia.ui.theme.ThemeMode
import com.salirezam.somnia.ui.viewmodel.AppUpdateViewModel
import kotlinx.coroutines.delay
import com.salirezam.somnia.ui.*
import com.salirezam.somnia.ui.components.*
import com.salirezam.somnia.ui.stories.*
import com.salirezam.somnia.ui.playlists.*
import com.salirezam.somnia.ui.voices.*
import com.salirezam.somnia.ui.player.*
import com.salirezam.somnia.ui.settings.*

@Composable
internal fun GeminiApiKeyInputWithGuide(
    apiKey: String,
    onApiKeyChange: (String) -> Unit,
    uiLanguage: StoryLanguage,
    modifier: Modifier = Modifier
) {
    val colors = LocalSomniaColors.current
    val isFa = uiLanguage == StoryLanguage.FA
    val uriHandler = LocalUriHandler.current
    var isGuideExpanded by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = apiKey,
            onValueChange = onApiKeyChange,
            label = {
                Text(
                    text = if (isFa) "کلید Google Gemini API" else "Google Gemini API Key",
                    color = colors.textSecondary
                )
            },
            placeholder = {
                Text(
                    text = if (isFa) "شروع با AIzaSy... (یا خالی برای تست)" else "Starts with AIzaSy...",
                    color = colors.textSecondary.copy(alpha = 0.6f)
                )
            },
            trailingIcon = {
                if (apiKey.isNotEmpty()) {
                    IconButton(onClick = { onApiKeyChange("") }) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Clear",
                            tint = colors.textSecondary
                        )
                    }
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Instructional Guide Box
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.background.copy(alpha = 0.55f))
                .border(1.dp, colors.divider, RoundedCornerShape(12.dp))
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isGuideExpanded = !isGuideExpanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isFa) "💡 راهنمای دریافت رایگان کلید API" else "💡 How to get a free API Key",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.accent
                )
                Text(
                    text = if (isGuideExpanded) "▲" else "▼",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }

            if (isGuideExpanded) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (isFa) {
                        "۱. با حساب گوگل (Gmail) وارد Google AI Studio شوید.\n" +
                        "۲. دکمه آبی‌رنگ «Create API key» را لمس کنید.\n" +
                        "۳. کلید ایجادشده را کپی کرده و در کادر بالا قرار دهید.\n" +
                        "• ساخت کلید کاملاً رایگان است و نیازی به کارت اعتباری ندارد."
                    } else {
                        "1. Sign in to Google AI Studio with your Google account.\n" +
                        "2. Click the blue 'Create API key' button.\n" +
                        "3. Copy the key and paste it into the field above.\n" +
                        "• 100% free with generous daily quotas for personal use."
                    },
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.accent)
                        .clickable {
                            runCatching {
                                uriHandler.openUri("https://aistudio.google.com/app/apikey")
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isFa) "🔗 باز کردن صفحه دریافت کلید در گوگل" else "🔗 Open Google AI Studio",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onAccent
                    )
                }
            }
        }
    }
}


@Composable
internal fun GeminiVoiceReplicationGuide(
    voiceId: String,
    onVoiceIdChange: (String) -> Unit,
    uiLanguage: StoryLanguage,
    modifier: Modifier = Modifier
) {
    val colors = LocalSomniaColors.current
    val isFa = uiLanguage == StoryLanguage.FA
    val uriHandler = LocalUriHandler.current
    var isGuideExpanded by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = voiceId,
            onValueChange = onVoiceIdChange,
            label = {
                Text(
                    text = if (isFa) "شناسه شبیه‌سازی صدای جمینای (Gemini Voice ID)" else "Gemini Voice ID",
                    color = colors.textSecondary
                )
            },
            placeholder = {
                Text(
                    text = if (isFa) "شروع با voice_... (یا خالی برای گوینده پیش‌فرض)" else "e.g. voice_... (or blank for default)",
                    color = colors.textSecondary.copy(alpha = 0.6f)
                )
            },
            trailingIcon = {
                if (voiceId.isNotEmpty()) {
                    IconButton(onClick = { onVoiceIdChange("") }) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Clear",
                            tint = colors.textSecondary
                        )
                    }
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Instructional Guide Box
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.background.copy(alpha = 0.55f))
                .border(1.dp, colors.divider, RoundedCornerShape(12.dp))
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isGuideExpanded = !isGuideExpanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isFa) "🎙️ راهنمای شبیه‌سازی صدای شما در Google AI Studio" else "🎙️ How to replicate your voice in Gemini",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.accent
                )
                Text(
                    text = if (isGuideExpanded) "▲" else "▼",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }

            if (isGuideExpanded) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (isFa) {
                        "۱. دکمه زیر را لمس کنید تا صفحه تولید صدای گوگل باز شود.\n" +
                        "۲. وارد حساب گوگل شوید. در منوی «Create new voice»:\n" +
                        "   • گزینه «Voice replication»: برای شبیه‌سازی از روی نمونه صدا.\n" +
                        "   • گزینه «Voice design»: ساخت صدای دلخواه بر اساس توصیف متنی (مثلاً صدای گرم و آرام پدرانه برای قصه شب).\n" +
                        "۳. شناسه ساخته‌شده (شروع با voice_...) را کپی کرده و در کادر بالا قرار دهید.\n\n" +
                        "⚠️ چرا گزینه Voice Replication در گوگل غیرفعال (Disabled) است؟\n" +
                        "• گوگل به دلایل قوانین حریم خصوصی بیومتریک، قابلیت Voice Replication را در بریتانیا (UK)، اتحادیه اروپا (EEA) و هند غیرفعال کرده است.\n" +
                        "• همچنین ذخیره دائم شناسه صدا در گوگل ممکن است به پروژه متصل به صورت‌حساب (Paid Cloud Project) نیاز داشته باشد.\n\n" +
                        "💡 راه‌حل‌های پیشنهادی:\n" +
                        "۱. از گزینه «Voice design» در همان صفحه برای توصیف و ساخت صدای دلخواه استفاده کنید.\n" +
                        "۲. برای شبیه‌سازی ۱۰۰٪ واقعی از صدای خودتان، موتور صدا را روی «OmniVoice» بگذارید که درون خود برنامه و بدون هیچ محدودیت منطقه‌ای یا هزینه‌ای کار می‌کند.\n" +
                        "۳. کادر بالا را خالی بگذارید تا جمینای با گوینده استاندارد و باکیفیت استودیویی (Puck / Kore) قصه را بخواند."
                    } else {
                        "1. Tap the button below to open Google AI Studio Voice Generator.\n" +
                        "2. Under 'Create new voice':\n" +
                        "   • 'Voice replication': Clones voice from recorded audio.\n" +
                        "   • 'Voice design': Creates custom voice from text prompt descriptions.\n" +
                        "3. Copy the generated Voice ID (starts with voice_...) and paste it above.\n\n" +
                        "⚠️ Why is 'Voice replication' disabled / grayed out?\n" +
                        "• Google restricts biometric voice cloning in the UK, EU/EEA, and India due to regional privacy laws.\n" +
                        "• Persistent custom voice IDs may also require a linked paid Google Cloud project.\n\n" +
                        "💡 Recommended Alternatives:\n" +
                        "1. Select 'Voice design' to create a custom persona via natural language descriptions.\n" +
                        "2. Switch the engine to 'OmniVoice' in Somnia for direct, region-free cloning from your mic recordings.\n" +
                        "3. Leave blank to enjoy Gemini's natural studio narrators (Puck / Kore)."
                    },
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.accent)
                        .clickable {
                            runCatching {
                                uriHandler.openUri("https://aistudio.google.com/generate-speech")
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isFa) "🔗 باز کردن صفحه شبیه‌سازی صدا در Google AI Studio" else "🔗 Open Google AI Studio Voice Replicator",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onAccent
                    )
                }
            }
        }
    }
}


@Composable
internal fun RaaviServerConfigBox(
    serverUrl: String,
    onServerUrlChange: (String) -> Unit,
    timeoutSeconds: Int = 300,
    onTimeoutSecondsChange: (Int) -> Unit = {},
    uiLanguage: StoryLanguage,
    onTestConnection: ((String, (Boolean, String) -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = LocalSomniaColors.current
    val uriHandler = LocalUriHandler.current
    val isFa = uiLanguage == StoryLanguage.FA
    var isExpanded by remember { mutableStateOf(false) }
    var isTesting by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var timeoutDraft by remember(timeoutSeconds) { mutableStateOf(timeoutSeconds.toString()) }

    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = serverUrl,
            onValueChange = {
                testResult = null
                onServerUrlChange(it)
            },
            label = {
                Text(
                    text = if (isFa) "دامنه یا آدرس سرور راوی (Private Server URL)" else "Raavi Private Server URL",
                    color = colors.textSecondary
                )
            },
            placeholder = {
                Text(
                    text = "https://your-raavi-server.trycloudflare.com",
                    color = colors.textSecondary.copy(alpha = 0.6f)
                )
            },
            trailingIcon = {
                if (serverUrl.isNotBlank() && serverUrl != SomniaCloudGenerator.DEFAULT_RAAVI_SERVER_URL) {
                    IconButton(onClick = {
                        testResult = null
                        onServerUrlChange(SomniaCloudGenerator.DEFAULT_RAAVI_SERVER_URL)
                    }) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Reset default URL",
                            tint = colors.textSecondary
                        )
                    }
                }
            },
            supportingText = {
                Text(
                    text = if (isFa) {
                        "لینک Google Colab یا آدرس سرور شخصی راوی (مثال: https://your-raavi-server.trycloudflare.com)"
                    } else {
                        "Google Colab tunnel URL or private Raavi server (e.g. https://your-raavi-server.trycloudflare.com)"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Customizable Timeout in Seconds
        OutlinedTextField(
            value = timeoutDraft,
            onValueChange = { input ->
                val digits = input.filter { it.isDigit() }.take(5)
                timeoutDraft = digits
                val parsed = digits.toIntOrNull()
                if (parsed != null && parsed in 10..3600) {
                    onTimeoutSecondsChange(parsed)
                }
            },
            label = {
                Text(
                    text = if (isFa) "مهلت زمانی سرور (ثانیه)" else "Server Timeout (seconds)",
                    color = colors.textSecondary
                )
            },
            placeholder = {
                Text(text = "300", color = colors.textSecondary.copy(alpha = 0.6f))
            },
            trailingIcon = {
                if (timeoutSeconds != 300) {
                    IconButton(onClick = {
                        timeoutDraft = "300"
                        onTimeoutSecondsChange(300)
                    }) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Reset default timeout",
                            tint = colors.textSecondary
                        )
                    }
                }
            },
            supportingText = {
                Text(
                    text = if (isFa) {
                        "حداکثر زمان انتظار برای ساخت صدا به ثانیه (پیش‌فرض: ۳۰۰ ثانیه / ۵ دقیقه)"
                    } else {
                        "Max wait time for speech synthesis in seconds (default: 300s / 5 min)"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(6.dp))

        // Preset chips for common timeouts
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val presets = listOf(
                60 to if (isFa) "۶۰ ثانیه" else "60s",
                180 to if (isFa) "۳ دقیقه" else "180s",
                300 to if (isFa) "۵ دقیقه" else "300s",
                600 to if (isFa) "۱۰ دقیقه" else "600s"
            )
            presets.forEach { (sec, label) ->
                val isSelected = timeoutSeconds == sec
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) colors.accent.copy(alpha = 0.2f) else colors.background.copy(alpha = 0.5f))
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) colors.accent else colors.divider,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable {
                            timeoutDraft = sec.toString()
                            onTimeoutSecondsChange(sec)
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) colors.accent else colors.textSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (onTestConnection != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuietPillButton(
                    text = if (isTesting) {
                        if (isFa) "در حال بررسی اتصال..." else "Testing connection..."
                    } else {
                        if (isFa) "⚡ بررسی اتصال به سرور" else "⚡ Test Connection"
                    },
                    onClick = {
                        if (isTesting) return@QuietPillButton
                        isTesting = true
                        testResult = null
                        onTestConnection(serverUrl) { success, msg ->
                            isTesting = false
                            testResult = Pair(success, msg)
                        }
                    }
                )

                if (serverUrl != SomniaCloudGenerator.DEFAULT_RAAVI_SERVER_URL) {
                    TextButton(onClick = {
                        testResult = null
                        onServerUrlChange(SomniaCloudGenerator.DEFAULT_RAAVI_SERVER_URL)
                    }) {
                        Text(
                            text = if (isFa) "بازنشانی پیش‌فرض" else "Reset default",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }

            testResult?.let { (success, message) ->
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (success) colors.accent.copy(alpha = 0.15f)
                            else MaterialTheme.colorScheme.error.copy(alpha = 0.15f)
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = (if (success) "✓ " else "⚠ ") + message,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (success) colors.accent else MaterialTheme.colorScheme.error
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.background.copy(alpha = 0.55f))
                .border(1.dp, colors.divider, RoundedCornerShape(12.dp))
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = !isExpanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isFa) "🚀 راهنمای راه‌اندازی سرور رایگان راوی در Google Colab" else "🚀 Free Raavi GPU Setup (Google Colab)",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.accent
                )
                Text(
                    text = if (isExpanded) "▲" else "▼",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }

            if (isExpanded) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (isFa) {
                        "مراحل اجرای سریع روی GPU رایگان Google Colab:\n" +
                        "۱. روی دکمه زیر بزنید تا نوت‌بوک راوی در Google Colab باز شود.\n" +
                        "۲. در منوی بالا مسیر Runtime ← Change runtime type ← T4 GPU را انتخاب و Save کنید.\n" +
                        "۳. از منوی بالا Runtime ← Run all را بزنید (بار اول حدود ۲ دقیقه طول می‌کشد).\n" +
                        "۴. لینک https://....trycloudflare.com چاپ‌شده را کپی کرده و در کادر آدرس سرور بالا قرار دهید.\n" +
                        "۵. صدای قصه را بسازید — پس از ساخت، فایل صوتی برای همیشه در گوشی ذخیره می‌شود و دیگر نیازی به باز بودن Colab نیست."
                    } else {
                        "Quick steps to run Raavi on a free Google Colab T4 GPU:\n" +
                        "1. Tap the button below to open the Raavi notebook in Google Colab.\n" +
                        "2. Select Runtime → Change runtime type → T4 GPU → Save.\n" +
                        "3. Click Runtime → Run all (~2 minutes the first time).\n" +
                        "4. Copy the printed https://....trycloudflare.com URL and paste it into the Raavi Private Server URL field above.\n" +
                        "5. Generate your story voice — once generated, Somnia saves the audio permanently on your phone so you don't need Colab again until you add new stories."
                    },
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                    color = colors.textSecondary
                )

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.accent)
                        .clickable {
                            runCatching {
                                uriHandler.openUri("https://colab.research.google.com/github/salirezam/Somnia/blob/main/tools/raavi_colab.ipynb")
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isFa) "🔗 باز کردن نوت‌بوک راوی در Google Colab" else "🔗 Open Raavi GPU Notebook in Google Colab",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onAccent
                    )
                }
            }
        }
    }
}


@Composable
internal fun CillaMiniConfigBox(
    status: CillaModelStatus,
    bundleUrl: String,
    onImportZip: ((Uri, (Boolean, String) -> Unit) -> Unit)? = null,
    onDownloadBundle: ((String, (Boolean, String) -> Unit) -> Unit)? = null,
    uiLanguage: StoryLanguage,
    modifier: Modifier = Modifier
) {
    val colors = LocalSomniaColors.current
    val isFa = uiLanguage == StoryLanguage.FA
    var urlDraft by remember(bundleUrl) { mutableStateOf(bundleUrl) }
    var isBusy by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var isExpanded by remember { mutableStateOf(false) }

    val zipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null && onImportZip != null) {
            isBusy = true
            statusBanner = null
            onImportZip(uri) { ok, msg ->
                isBusy = false
                statusBanner = Pair(ok, msg)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.background.copy(alpha = 0.55f))
            .border(1.dp, colors.divider, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isFa) "🧠 سیلا مینی آفلاین (mehdi-hf/cilla-mini)" else "🧠 Cilla-Mini Local (mehdi-hf/cilla-mini)",
                style = MaterialTheme.typography.labelLarge,
                color = colors.accent
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (status.isReady) colors.accent.copy(alpha = 0.18f)
                        else MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                val mb = String.format("%.1f", status.totalMegabytes)
                Text(
                    text = if (status.isReady) {
                        if (isFa) "✓ آماده ($mb MB)" else "✓ Ready ($mb MB)"
                    } else {
                        if (isFa) "نیاز به فایل مدل" else "Not installed"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (status.isReady) colors.accent else MaterialTheme.colorScheme.error
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (!status.isReady && status.missingFiles.isNotEmpty()) {
            Text(
                text = if (isFa) {
                    "فایل‌های مورد نیاز (${status.missingFiles.size} فایل باقی‌مانده): ${status.missingFiles.joinToString("، ")}"
                } else {
                    "Missing ONNX files (${status.missingFiles.size}): ${status.missingFiles.joinToString(", ")}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (onImportZip != null) {
            QuietPillButton(
                text = if (isBusy) {
                    if (isFa) "در حال نصب فایل مدل..." else "Installing model bundle..."
                } else {
                    if (isFa) "📦 انتخاب فایل ZIP مدل (ONNX)" else "📦 Import ONNX Bundle (.zip)"
                },
                onClick = {
                    if (!isBusy) {
                        zipPicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                    }
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (onDownloadBundle != null) {
            OutlinedTextField(
                value = urlDraft,
                onValueChange = { urlDraft = it },
                label = {
                    Text(
                        text = if (isFa) "لینک مستقیم دانلود ZIP مدل (اختیاری)" else "Direct ZIP Bundle URL (optional)",
                        color = colors.textSecondary
                    )
                },
                placeholder = {
                    Text(
                        text = "https://your-server/cilla_mini_onnx.zip",
                        color = colors.textSecondary.copy(alpha = 0.6f)
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(6.dp))
            QuietPillButton(
                text = if (isBusy) {
                    if (isFa) "در حال دانلود..." else "Downloading..."
                } else {
                    if (isFa) "⬇️ دانلود و نصب از لینک" else "⬇️ Download & Install"
                },
                onClick = {
                    if (!isBusy && urlDraft.isNotBlank()) {
                        isBusy = true
                        statusBanner = null
                        onDownloadBundle(urlDraft) { ok, msg ->
                            isBusy = false
                            statusBanner = Pair(ok, msg)
                        }
                    }
                }
            )
            Spacer(modifier = Modifier.height(6.dp))
        }

        statusBanner?.let { (ok, msg) ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (ok) colors.accent.copy(alpha = 0.15f)
                        else MaterialTheme.colorScheme.error.copy(alpha = 0.15f)
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = (if (ok) "✓ " else "⚠ ") + msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (ok) colors.accent else MaterialTheme.colorScheme.error
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { isExpanded = !isExpanded }
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isFa) "راهنمای تبدیل و نصب مدل Cilla-Mini" else "How to export & install Cilla-Mini",
                style = MaterialTheme.typography.labelMedium,
                color = colors.accent
            )
            Text(
                text = if (isExpanded) "▲" else "▼",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
        }

        if (isExpanded) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (isFa) {
                    "• مدل ۱۸ میلیونی Cilla-Mini کاملاً روی CPU گوشی و بدون اینترنت صدای ضبط‌شده شما را شبیه‌سازی می‌کند.\n" +
                    "• به دلیل محدودیت دسترسی Hugging Face، کافی است یک بار روی کامپیوتر شرایط صفحه mehdi-hf/cilla-mini را تایید کرده و اسکریپت tools/export_cilla_mini_onnx.py --quantize-int8 --zip را اجرا کنید.\n" +
                    "• سپس فایل cilla_mini_onnx.zip را از دکمه بالا انتخاب کنید (یا داخل assets/cilla_mini در پروژه قرار دهید)."
                } else {
                    "• Cilla-Mini (18.2M params) clones your recorded voice 100% offline on your phone via ONNX Runtime.\n" +
                    "• Because mehdi-hf/cilla-mini is gated on Hugging Face, accept its terms once and run: python tools/export_cilla_mini_onnx.py --quantize-int8 --zip\n" +
                    "• Then tap Import ONNX Bundle above to select cilla_mini_onnx.zip (or place the files in assets/cilla_mini/)."
                },
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                color = colors.textSecondary
            )
        }
    }
}

