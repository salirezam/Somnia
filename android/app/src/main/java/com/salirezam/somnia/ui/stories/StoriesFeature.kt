package com.salirezam.somnia.ui.stories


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
internal fun StoriesScreen(
    stories: List<Story>,
    activeStoryId: String,
    generatingStoryIds: Set<String>,
    uiLanguage: StoryLanguage,
    resolveVoiceName: (String) -> String,
    onStoryClick: (Story) -> Unit,
    onShareStory: (Story) -> Unit = {},
    onEditStory: (Story) -> Unit,
    onDeleteStory: (String) -> Unit,
    onCancelGeneration: (String) -> Unit = {},
    onAddStoryClick: () -> Unit
) {
    val colors = LocalSomniaColors.current
    val isFa = uiLanguage == StoryLanguage.FA
    var storyPendingDeletion by remember { mutableStateOf<Story?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        HorizontalDivider(color = colors.divider, thickness = 1.dp)

        LazyColumn(modifier = Modifier.weight(1f)) {
            items(stories, key = { it.id }) { story ->
                val isCurrent = story.id == activeStoryId
                val isGenerating = story.id in generatingStoryIds
                val minsText = story.durationMinutes.toLocalizedDigits(uiLanguage)
                val durationUnit = if (isFa) "دقیقه" else "min"
                val defaultVoiceName = resolveVoiceName(story.defaultVoiceId)
                val otherVoicesCount = story.enabledVoiceIds.filterNot { it == story.defaultVoiceId }.size
                val voiceSummary = if (otherVoicesCount > 0) {
                    if (isFa) "⭐ $defaultVoiceName (+${otherVoicesCount.toLocalizedDigits(uiLanguage)} صدای دیگر)"
                    else "⭐ $defaultVoiceName (+${otherVoicesCount} more)"
                } else {
                    "⭐ $defaultVoiceName"
                }
                val metaLine = if (isGenerating) {
                    if (isFa) "در حال ساخت خودکار صدا و تصویر..." else "Generating OmniVoice audio & cover..."
                } else {
                    "$minsText $durationUnit  •  $voiceSummary"
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onStoryClick(story) }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val coverScene = story.scenes.firstOrNull()
                    StoryIllustrationArtwork(
                        motif = coverScene?.motif ?: story.illustration.motif,
                        size = 52.dp,
                        cornerRadius = 12.dp,
                        localImagePath = coverScene?.localImagePath ?: story.illustration.localImagePath
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (story.isAudioReady || isCurrent || isGenerating) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isCurrent || isGenerating) colors.accent
                                            else colors.accent.copy(alpha = 0.55f)
                                        )
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                            }
                            Text(
                                text = story.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = metaLine,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isGenerating) colors.accent else colors.textSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isGenerating) {
                            QuietPillButton(
                                text = if (isFa) "✕ لغو" else "✕ Cancel",
                                onClick = { onCancelGeneration(story.id) }
                            )
                        } else {
                            IconButton(
                                onClick = { onShareStory(story) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Share,
                                    contentDescription = if (isFa) "اشتراک‌گذاری" else "Share",
                                    tint = colors.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            QuietPillButton(
                                text = if (isFa) "ویرایش" else "Edit",
                                onClick = { onEditStory(story) }
                            )
                            if (stories.size > 1) {
                                QuietPillButton(
                                    text = if (isFa) "حذف" else "Delete",
                                    onClick = { storyPendingDeletion = story }
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = colors.divider, thickness = 1.dp)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        QuietActionRow(
            label = if (isFa) "افزودن قصه جدید" else "Add story",
            onClick = onAddStoryClick
        )
        Spacer(modifier = Modifier.height(12.dp))
    }

    val targetDelete = storyPendingDeletion
    if (targetDelete != null) {
        SomniaConfirmDialog(
            title = if (isFa) "حذف قصه؟" else "Delete story?",
            message = if (isFa) {
                "آیا از حذف قصه «${targetDelete.title}» و تمام فایل‌های صوتی و تصویری آن مطمئن هستید؟"
            } else {
                "Are you sure you want to delete \"${targetDelete.title}\" and all of its generated audio and cover files?"
            },
            confirmLabel = if (isFa) "بله، حذف شود" else "Yes, delete",
            cancelLabel = if (isFa) "انصراف" else "Cancel",
            onConfirm = {
                storyPendingDeletion = null
                onDeleteStory(targetDelete.id)
            },
            onDismiss = { storyPendingDeletion = null }
        )
    }
}


@Composable
internal fun AddStorySheet(
    uiLanguage: StoryLanguage,
    editingStory: Story?,
    canDelete: Boolean,
    voices: List<VoiceProfile>,
    selectedVoiceEngine: VoiceEngine,
    selectedCoverEngine: CoverEngine,
    geminiApiKey: String,
    cloudflareAccountId: String = "",
    cloudflareApiToken: String = "",
    raaviServerUrl: String = SomniaCloudGenerator.DEFAULT_RAAVI_SERVER_URL,
    onSaveRaaviServerUrl: (String) -> Unit = {},
    raaviTimeoutSeconds: Int = 300,
    onSaveRaaviTimeoutSeconds: (Int) -> Unit = {},
    onTestRaaviServer: ((String, (Boolean, String) -> Unit) -> Unit)? = null,
    cillaModelStatus: CillaModelStatus = CillaModelStatus(),
    cillaModelBundleUrl: String = "",
    onImportCillaModelZip: ((Uri, (Boolean, String) -> Unit) -> Unit)? = null,
    onDownloadCillaModelBundle: ((String, (Boolean, String) -> Unit) -> Unit)? = null,
    isVocalizing: Boolean,
    onVocalizeDraft: (String, String, (String) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onSave: (String?, String, String, StoryLanguage, List<String>, VoiceEngine, CoverEngine, Boolean, String) -> Unit,
    onDeleteStory: (String) -> Unit
) {
    val colors = LocalSomniaColors.current
    val isFa = uiLanguage == StoryLanguage.FA
    var title by remember(editingStory?.id) { mutableStateOf(editingStory?.title ?: "") }
    var text by remember(editingStory?.id) { mutableStateOf(editingStory?.text ?: "") }
    var storyLang by remember(editingStory?.id) { mutableStateOf(editingStory?.language ?: uiLanguage) }
    var enabledVoiceIds by remember(editingStory?.id) {
        mutableStateOf(
            editingStory?.enabledVoiceIds?.toSet()?.takeIf { it.isNotEmpty() }
                ?: voices.map { it.id }.toSet()
        )
    }
    var defaultVoiceId by remember(editingStory?.id) {
        mutableStateOf(
            editingStory?.defaultVoiceId
                ?: voices.firstOrNull()?.id
                ?: "voice_dad"
        )
    }
    var voiceEngine by remember(selectedVoiceEngine) { mutableStateOf(selectedVoiceEngine) }
    var coverEngine by remember(selectedCoverEngine) { mutableStateOf(selectedCoverEngine) }
    var raaviUrlDraft by remember(raaviServerUrl) { mutableStateOf(raaviServerUrl) }
    var confirmVocalizeDraft by remember { mutableStateOf(false) }
    var confirmSaveStoryEdit by remember { mutableStateOf(false) }
    var confirmDeleteStory by remember { mutableStateOf(false) }
    var regenerateAudioOnSave by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Text(
            text = if (editingStory != null) {
                if (isFa) "ویرایش قصه" else "Edit bedtime story"
            } else {
                if (isFa) "افزودن قصه جدید" else "Add a bedtime story"
            },
            style = MaterialTheme.typography.titleLarge,
            color = colors.textPrimary
        )
        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(if (isFa) "عنوان قصه" else "Story title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text(if (isFa) "متن قصه" else "Story text") },
            minLines = 5,
            maxLines = 8,
            modifier = Modifier.fillMaxWidth()
        )
        if (storyLang == StoryLanguage.FA) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (com.salirezam.somnia.network.PersianVocalizer.hasDiacritics(text)) {
                    QuietPillButton(
                        text = if (isFa) "حذف اعراب" else "Remove Diacritics",
                        onClick = {
                            text = com.salirezam.somnia.network.PersianVocalizer.stripDiacritics(text)
                        }
                    )
                }
                QuietPillButton(
                    text = if (isVocalizing) {
                        if (isFa) "در حال اعراب‌گذاری..." else "Vocalizing..."
                    } else {
                        if (isFa) "اعراب‌گذاری هوشمند" else "Smart Diacritics"
                    },
                    onClick = {
                        if (text.isNotBlank() && !isVocalizing) {
                            confirmVocalizeDraft = true
                        }
                    }
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isFa) "زبان قصه" else "Story language",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
            QuietPillButton(
                text = if (isFa) storyLang.labelFa else storyLang.labelEn,
                onClick = {
                    storyLang = if (storyLang == StoryLanguage.FA) StoryLanguage.EN else StoryLanguage.FA
                }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isFa) "موتور صدا" else "Voice engine",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            QuietPillButton(
                text = voiceEngine.displayName(uiLanguage),
                modifier = Modifier.widthIn(max = 220.dp),
                onClick = {
                    val all = VoiceEngine.entries
                    voiceEngine = all[(voiceEngine.ordinal + 1) % all.size]
                }
            )
        }
        if (voiceEngine.supportsDiacritics) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = colors.accent.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = if (isFa) "پشتیبانی از اعراب (َ ِ ُ ّ)" else "Supports Diacritics (َ ِ ُ ّ)",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }

        if (voiceEngine == VoiceEngine.RAAVI_TTS) {
            Spacer(modifier = Modifier.height(10.dp))
            RaaviServerConfigBox(
                serverUrl = raaviUrlDraft,
                onServerUrlChange = {
                    raaviUrlDraft = it
                    onSaveRaaviServerUrl(it)
                },
                timeoutSeconds = raaviTimeoutSeconds,
                onTimeoutSecondsChange = onSaveRaaviTimeoutSeconds,
                onTestConnection = onTestRaaviServer,
                uiLanguage = uiLanguage
            )
        }

        if (voiceEngine == VoiceEngine.CILLA_MINI_LOCAL) {
            Spacer(modifier = Modifier.height(10.dp))
            CillaMiniConfigBox(
                status = cillaModelStatus,
                bundleUrl = cillaModelBundleUrl,
                onImportZip = onImportCillaModelZip,
                onDownloadBundle = onDownloadCillaModelBundle,
                uiLanguage = uiLanguage
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isFa) "موتور تصویر" else "Cover engine",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            QuietPillButton(
                text = coverEngine.displayName(uiLanguage),
                modifier = Modifier.widthIn(max = 220.dp),
                onClick = {
                    val all = CoverEngine.entries
                    coverEngine = all[(coverEngine.ordinal + 1) % all.size]
                }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isFa) "صدای پیش‌فرض قصه" else "Default story voice",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary
                )
                Text(
                    text = if (isFa) "صدایی که هنگام پخش قصه انتخاب می‌شود" else "Voice selected automatically on playback",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            val currentDefaultVoiceName = voices.find { it.id == defaultVoiceId }?.displayName(uiLanguage) ?: defaultVoiceId
            QuietPillButton(
                text = "⭐ $currentDefaultVoiceName",
                modifier = Modifier.widthIn(max = 220.dp),
                onClick = {
                    val enabledList = voices.filter { it.id in enabledVoiceIds }
                    if (enabledList.isNotEmpty()) {
                        val currentIdx = enabledList.indexOfFirst { it.id == defaultVoiceId }
                        val nextIdx = if (currentIdx >= 0) (currentIdx + 1) % enabledList.size else 0
                        defaultVoiceId = enabledList[nextIdx].id
                    }
                }
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = if (isFa) {
                "صداهای فعال (همه به‌طور پیش‌فرض فعال‌اند؛ برای رد کردن لمس کنید)"
            } else {
                "Voices (all enabled by default; tap to skip)"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary
        )
        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = colors.divider, thickness = 1.dp)

        voices.forEach { voice ->
            val isEnabled = voice.id in enabledVoiceIds
            val isDefault = voice.id == defaultVoiceId
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        enabledVoiceIds = if (isEnabled && enabledVoiceIds.size > 1) {
                            val remaining = enabledVoiceIds - voice.id
                            if (defaultVoiceId == voice.id) {
                                defaultVoiceId = remaining.first()
                            }
                            remaining
                        } else {
                            enabledVoiceIds + voice.id
                        }
                    }
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = voice.displayName(uiLanguage),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isEnabled) colors.textPrimary else colors.textSecondary
                    )
                    if (isDefault) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.accent.copy(alpha = 0.15f))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (isFa) "پیش‌فرض" else "Default",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accent
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isEnabled && !isDefault) {
                        QuietPillButton(
                            text = if (isFa) "تنظیم پیش‌فرض" else "Make default",
                            onClick = { defaultVoiceId = voice.id }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = if (isEnabled) {
                            if (isFa) "فعال" else "Enabled"
                        } else {
                            if (isFa) "رد شده" else "Skipped"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isEnabled) colors.accent else colors.textSecondary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(if (isEnabled) colors.accent else colors.divider)
                    )
                }
            }
            HorizontalDivider(color = colors.divider, thickness = 1.dp)
        }

        Spacer(modifier = Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (editingStory != null && canDelete) {
                TextButton(onClick = { confirmDeleteStory = true }) {
                    Text(if (isFa) "حذف قصه" else "Delete story", color = colors.textSecondary)
                }
            } else {
                Spacer(modifier = Modifier.width(8.dp))
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss) {
                    Text(if (isFa) "انصراف" else "Cancel", color = colors.textSecondary)
                }
                Spacer(modifier = Modifier.width(8.dp))
                QuietPillButton(
                    text = if (editingStory != null) {
                        if (isFa) "ذخیره تغییرات" else "Save changes"
                    } else {
                        if (isFa) "ذخیره قصه و ساخت تصویر" else "Save story & cover"
                    },
                    onClick = {
                        if (title.isBlank() || text.isBlank()) return@QuietPillButton
                        if (editingStory != null) {
                            confirmSaveStoryEdit = true
                        } else {
                            val orderedIds = voices.map { it.id }.filter { it in enabledVoiceIds }
                            val finalDefaultVoice = if (defaultVoiceId in orderedIds) defaultVoiceId else (orderedIds.firstOrNull() ?: defaultVoiceId)
                            onSave(null, title, text, storyLang, orderedIds, voiceEngine, coverEngine, true, finalDefaultVoice)
                        }
                    }
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }

    if (confirmVocalizeDraft) {
        SomniaConfirmDialog(
            title = if (isFa) "اعراب‌گذاری متن قصه؟" else "Vocalize story text?",
            message = if (isFa) {
                "آیا می‌خواهید نشانه‌های اعراب (فتحه َ، کسره ِ، ضمه ُ و کسره اضافه) با سرویس هوش مصنوعی گوگل به متن قصه اضافه شود؟"
            } else {
                "Apply Persian vocalization diacritics to the story text using Google AI?"
            },
            confirmLabel = if (isFa) "بله، اعراب‌گذاری شود" else "Yes, vocalize",
            cancelLabel = if (isFa) "انصراف" else "Cancel",
            onConfirm = {
                confirmVocalizeDraft = false
                onVocalizeDraft(text, geminiApiKey) { vocalized ->
                    text = vocalized
                }
            },
            onDismiss = { confirmVocalizeDraft = false }
        )
    }

    if (confirmSaveStoryEdit && editingStory != null) {
        SomniaConfirmDialog(
            title = if (isFa) "ذخیره تغییرات قصه؟" else "Save story changes?",
            message = if (isFa) {
                "آیا از ذخیره تغییرات قصه «$title» مطمئن هستید؟ در صورت تغییر متن، صدای قصه نیز با متن جدید بازسازی می‌شود."
            } else {
                "Are you sure you want to save your changes to \"$title\"? If the text changed, the story audio will also be regenerated."
            },
            confirmLabel = if (isFa) "بله، ذخیره شود" else "Yes, save",
            cancelLabel = if (isFa) "انصراف" else "Cancel",
            onConfirm = {
                confirmSaveStoryEdit = false
                val orderedIds = voices.map { it.id }.filter { it in enabledVoiceIds }
                val finalDefaultVoice = if (defaultVoiceId in orderedIds) defaultVoiceId else (orderedIds.firstOrNull() ?: defaultVoiceId)
                onSave(
                    editingStory.id,
                    title,
                    text,
                    storyLang,
                    orderedIds,
                    voiceEngine,
                    coverEngine,
                    regenerateAudioOnSave,
                    finalDefaultVoice
                )
            },
            onDismiss = { confirmSaveStoryEdit = false }
        )
    }

    if (confirmDeleteStory && editingStory != null) {
        SomniaConfirmDialog(
            title = if (isFa) "حذف قصه؟" else "Delete story?",
            message = if (isFa) {
                "آیا از حذف قصه «${editingStory.title}» مطمئن هستید؟"
            } else {
                "Are you sure you want to delete \"${editingStory.title}\"?"
            },
            confirmLabel = if (isFa) "بله، حذف شود" else "Yes, delete",
            cancelLabel = if (isFa) "انصراف" else "Cancel",
            onConfirm = {
                confirmDeleteStory = false
                onDeleteStory(editingStory.id)
            },
            onDismiss = { confirmDeleteStory = false }
        )
    }
}

