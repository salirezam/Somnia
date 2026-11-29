package com.salirezam.somnia.ui.player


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
internal fun MiniPlayerBar(
    story: Story,
    playbackFraction: Float,
    voiceName: String,
    uiLanguage: StoryLanguage,
    isPlaying: Boolean,
    onBarClick: () -> Unit,
    onPlayPause: () -> Unit
) {
    val colors = LocalSomniaColors.current
    val isFa = uiLanguage == StoryLanguage.FA
    val mins = story.durationMinutes.toLocalizedDigits(uiLanguage)
    val unit = if (isFa) "دقیقه" else "min"
    val activeScene = story.sceneAtFraction(playbackFraction)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clickable(onClick = onBarClick),
        color = colors.surface,
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StoryIllustrationArtwork(
                motif = activeScene.motif,
                size = 46.dp,
                cornerRadius = 10.dp,
                localImagePath = activeScene.localImagePath ?: story.illustration.localImagePath
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = story.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$mins $unit  •  $voiceName",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(colors.accent)
                    .clickable(onClick = onPlayPause),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = colors.onAccent
                )
            }
        }
    }
}

private enum class RegenerateConfirmTarget {
    COVERS,
    VOICE,
    VOCALIZE
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NowPlayingSheet(
    story: Story,
    voices: List<VoiceProfile>,
    activeVoiceId: String,
    voiceName: String,
    uiLanguage: StoryLanguage,
    isPlaying: Boolean,
    isGenerating: Boolean,
    generationProgress: GenerationProgress? = null,
    elapsedSeconds: Int,
    elapsedMs: Long = elapsedSeconds.toLong() * 1000L,
    totalDurationSeconds: Int,
    sleepTimerMinutes: Int?,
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
    onCancelGeneration: (String) -> Unit = {},
    lastGenerationMessage: String?,
    onClearGenerationMessage: () -> Unit,
    onClose: () -> Unit,
    onOpenFullScreenStorybook: () -> Unit = {},
    onPlayPause: () -> Unit,
    onSeekBy: (Int) -> Unit,
    onSeekFraction: (Float) -> Unit,
    onCycleSleepTimer: () -> Unit,
    onSelectVoice: (String) -> Unit,
    onRegenerateVoice: (List<String>, VoiceEngine, String, String) -> Unit,
    onRegenerateCovers: (CoverEngine, String, String, String) -> Unit,
    onVocalizeStoryText: (String, Boolean, VoiceEngine) -> Unit,
    onStripStoryDiacritics: () -> Unit = {},
    onSaveVoiceGeminiId: (String, String) -> Unit = { _, _ -> },
    canDeleteStory: Boolean,
    onEditStory: () -> Unit,
    onDeleteStory: () -> Unit,
    onSetStoryDefaultVoice: (String) -> Unit = {}
) {
    val colors = LocalSomniaColors.current
    val isFa = uiLanguage == StoryLanguage.FA
    val totalSeconds = totalDurationSeconds.coerceAtLeast(1)
    val fraction = (elapsedSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
    val activeAudioPath = story.audioPathForVoice(activeVoiceId)
    val (currentScene, _) = story.syncSceneAndProgress(elapsedSeconds, totalSeconds, activeAudioPath, elapsedMs)
    val sceneCount = story.scenes.size.coerceAtLeast(1)
    val sceneNumStr = (currentScene.index + 1).toLocalizedDigits(uiLanguage)
    val totalScenesStr = sceneCount.toLocalizedDigits(uiLanguage)
    var showStoryText by remember { mutableStateOf(false) }
    var showFullStoryText by remember { mutableStateOf(true) }
    var showFullScreenStorybook by remember { mutableStateOf(false) }
    var isVoicePickerOpen by remember { mutableStateOf(false) }
    var isOptionsMenuOpen by remember { mutableStateOf(false) }
    var confirmTarget by remember { mutableStateOf<RegenerateConfirmTarget?>(null) }
    var confirmDeleteCurrentStory by remember { mutableStateOf(false) }
    var pendingActiveVoiceChange by remember { mutableStateOf<String?>(null) }
    var selectedRegenVoiceIds by remember(activeVoiceId) {
        mutableStateOf(setOf(activeVoiceId))
    }
    var chosenVoiceEngine by remember(selectedVoiceEngine) {
        mutableStateOf(selectedVoiceEngine)
    }
    var chosenCoverEngine by remember(selectedCoverEngine) {
        mutableStateOf(selectedCoverEngine)
    }
    var apiKeyDraft by remember(geminiApiKey) {
        mutableStateOf(geminiApiKey)
    }
    var cfAccountIdDraft by remember(cloudflareAccountId) {
        mutableStateOf(cloudflareAccountId)
    }
    var cfApiTokenDraft by remember(cloudflareApiToken) {
        mutableStateOf(cloudflareApiToken)
    }
    var raaviUrlDraft by remember(raaviServerUrl) {
        mutableStateOf(raaviServerUrl)
    }
    var chosenVoiceGeminiVoiceId by remember(activeVoiceId) {
        mutableStateOf(voices.find { it.id == activeVoiceId }?.geminiVoiceId ?: "")
    }
    var alsoRegenVoiceAfterVocalize by remember {
        mutableStateOf(true)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 28.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                IconButton(onClick = { isOptionsMenuOpen = true }) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = if (isFa) "گزینه‌های بیشتر" else "More options",
                        tint = colors.textSecondary
                    )
                }
                DropdownMenu(
                    expanded = isOptionsMenuOpen,
                    onDismissRequest = { isOptionsMenuOpen = false },
                    modifier = Modifier
                        .background(colors.surface)
                        .clip(RoundedCornerShape(16.dp))
                ) {
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        text = {
                            Text(
                                text = if (isFa) "ویرایش قصه" else "Edit Story",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary
                            )
                        },
                        enabled = !isGenerating,
                        onClick = {
                            isOptionsMenuOpen = false
                            onEditStory()
                        }
                    )
                    val isCurrentDefault = activeVoiceId == story.defaultVoiceId
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = if (isCurrentDefault) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        text = {
                            Text(
                                text = if (isCurrentDefault) {
                                    if (isFa) "این صدا پیش‌فرض قصه است" else "Current voice is story default"
                                } else {
                                    if (isFa) "تنظیم این صدا به عنوان پیش‌فرض قصه" else "Set as story default voice"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isCurrentDefault) colors.textSecondary else colors.textPrimary
                            )
                        },
                        enabled = !isCurrentDefault && !isGenerating,
                        onClick = {
                            isOptionsMenuOpen = false
                            onSetStoryDefaultVoice(activeVoiceId)
                        }
                    )
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.GraphicEq,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        text = {
                            Text(
                                text = if (isFa) "تولید مجدد صدا" else "Regenerate Voice",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary
                            )
                        },
                        enabled = !isGenerating,
                        onClick = {
                            isOptionsMenuOpen = false
                            selectedRegenVoiceIds = setOf(activeVoiceId)
                            chosenVoiceEngine = selectedVoiceEngine
                            confirmTarget = RegenerateConfirmTarget.VOICE
                        }
                    )
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Image,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        text = {
                            Text(
                                text = if (isFa) "تولید مجدد تصاویر صحنه‌ها" else "Regenerate Scene Covers",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary
                            )
                        },
                        enabled = !isGenerating,
                        onClick = {
                            isOptionsMenuOpen = false
                            chosenCoverEngine = selectedCoverEngine
                            confirmTarget = RegenerateConfirmTarget.COVERS
                        }
                    )
                    if (canDeleteStory) {
                        HorizontalDivider(color = colors.divider, thickness = 0.5.dp)
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            text = {
                                Text(
                                    text = if (isFa) "حذف قصه" else "Delete Story",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                            },
                            enabled = !isGenerating,
                            onClick = {
                                isOptionsMenuOpen = false
                                confirmDeleteCurrentStory = true
                            }
                        )
                    }
                }
            }

            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Close",
                    tint = colors.textSecondary
                )
            }
        }

        Text(
            text = story.title,
            style = MaterialTheme.typography.titleLarge,
            color = colors.textPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = voiceName,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary
        )

        Spacer(modifier = Modifier.height(24.dp))

        if (showStoryText) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.background.copy(alpha = 0.60f))
                    .border(1.dp, colors.divider, RoundedCornerShape(20.dp))
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (showFullStoryText) colors.accent else colors.surface)
                                .clickable { showFullStoryText = true }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (isFa) "متن کامل قصه" else "Full Story",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (showFullStoryText) colors.onAccent else colors.textSecondary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (!showFullStoryText) colors.accent else colors.surface)
                                .clickable { showFullStoryText = false }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (isFa) "بخش صحنه $sceneNumStr" else "Scene $sceneNumStr",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (!showFullStoryText) colors.onAccent else colors.textSecondary
                            )
                        }
                    }

                    IconButton(
                        onClick = { showStoryText = false },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = if (isFa) "نمایش تصویر قصه" else "View Cover",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                ) {
                    val displayText = if (showFullStoryText) {
                        story.text.ifBlank { currentScene.excerpt }
                    } else {
                        currentScene.excerpt.ifBlank { story.text }
                    }
                    Text(
                        text = displayText,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            lineHeight = 28.sp
                        ),
                        color = colors.textPrimary
                    )
                }
            }

            if (!isGenerating) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QuietPillButton(
                        text = if (isFa) "نمایش تصویر قصه" else "Show Artwork",
                        onClick = { showStoryText = false }
                    )
                    QuietPillButton(
                        text = if (isFa) "ویرایش متن قصه" else "Edit Story",
                        onClick = onEditStory
                    )
                    if (story.language == StoryLanguage.FA) {
                        QuietPillButton(
                            text = if (isFa) "اعراب‌گذاری هوشمند" else "AI Vocalize",
                            onClick = {
                                apiKeyDraft = geminiApiKey
                                chosenVoiceEngine = selectedVoiceEngine
                                confirmTarget = RegenerateConfirmTarget.VOCALIZE
                            }
                        )
                    }
                }
            }
        } else {
            val mainArtPx = with(LocalDensity.current) { 210.dp.roundToPx().coerceAtLeast(256) }
            LaunchedEffect(story.id, story.scenes) {
                story.scenes.forEach { sc ->
                    val path = sc.localImagePath
                        ?: if (sc.index == 0) story.illustration.localImagePath else null
                    if (path != null) {
                        CoverBitmapCache.loadOrGet(path, mainArtPx)
                    }
                }
            }
            Crossfade(
                targetState = currentScene,
                animationSpec = tween(durationMillis = 240),
                label = "SceneCoverCrossfade"
            ) { sceneToShow ->
                StoryIllustrationArtwork(
                    motif = sceneToShow.motif,
                    size = 210.dp,
                    cornerRadius = 36.dp,
                    localImagePath = sceneToShow.localImagePath
                        ?: if (sceneToShow.index == 0) story.illustration.localImagePath else null,
                    modifier = Modifier.clickable { onOpenFullScreenStorybook() }
                )
            }
        }

        if (story.scenes.size > 1) {
            Spacer(modifier = Modifier.height(10.dp))
            val sceneStripState = rememberLazyListState()
            LaunchedEffect(story.id, currentScene.index) {
                val targetIndex = (currentScene.index - 1).coerceAtLeast(0)
                runCatching { sceneStripState.animateScrollToItem(targetIndex) }
            }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                LazyRow(
                    state = sceneStripState,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(story.scenes, key = { "${story.id}_sc_${it.index}" }) { scene ->
                        val isActiveScene = scene.index == currentScene.index
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    width = if (isActiveScene) 2.dp else 1.dp,
                                    color = if (isActiveScene) colors.accent else colors.divider,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    val targetFrac = story.seekFractionForScene(scene.index, activeAudioPath, totalSeconds)
                                    onSeekFraction(targetFrac)
                                }
                        ) {
                            StoryIllustrationArtwork(
                                motif = scene.motif,
                                size = 46.dp,
                                cornerRadius = 12.dp,
                                localImagePath = scene.localImagePath
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (showStoryText) {
                if (isFa) "در حال مطالعه متن قصه · صحنه $sceneNumStr از $totalScenesStr"
                else "Reading story text · Scene $sceneNumStr of $totalScenesStr"
            } else {
                if (isFa) "صحنه $sceneNumStr از $totalScenesStr · برای نمایش تمام‌صفحه روی تصویر بزنید"
                else "Scene $sceneNumStr of $totalScenesStr · Tap picture for full-screen story"
            },
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.clickable {
                if (showStoryText) showStoryText = false else onOpenFullScreenStorybook()
            }
        )

        Spacer(modifier = Modifier.height(20.dp))

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Slider(
                    value = fraction,
                    onValueChange = onSeekFraction,
                    colors = SliderDefaults.colors(
                        thumbColor = colors.accent,
                        activeTrackColor = colors.accent,
                        inactiveTrackColor = colors.divider
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatSeconds(elapsedSeconds, uiLanguage),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    Text(
                        text = formatSeconds(totalSeconds, uiLanguage),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(28.dp)
            ) {
                IconButton(
                    onClick = { onSeekBy(-15) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Replay10,
                        contentDescription = "Rewind 15 seconds",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                        .clickable(onClick = onPlayPause),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = colors.onAccent,
                        modifier = Modifier.size(34.dp)
                    )
                }

                IconButton(
                    onClick = { onSeekBy(15) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Forward10,
                        contentDescription = "Forward 15 seconds",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        val sleepLabel = if (sleepTimerMinutes == null) {
            if (isFa) "زمان‌بند خواب · خاموش" else "Sleep timer · Off"
        } else {
            val mins = sleepTimerMinutes.toLocalizedDigits(uiLanguage)
            if (isFa) "زمان‌بند خواب · $mins دقیقه" else "Sleep timer · ${mins}m"
        }
        val isDefaultVoice = activeVoiceId == story.defaultVoiceId
        val voicePillLabel = if (isFa) {
            if (isDefaultVoice) "صدا · ⭐ $voiceName (پیش‌فرض)" else "صدا · $voiceName"
        } else {
            if (isDefaultVoice) "Voice · ⭐ $voiceName (Default)" else "Voice · $voiceName"
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
        ) {
            QuietPillButton(text = sleepLabel, onClick = onCycleSleepTimer)
            QuietPillButton(text = voicePillLabel, onClick = { isVoicePickerOpen = true })
        }

        if (isGenerating) {
            val playerHostView = LocalView.current
            DisposableEffect(Unit) {
                playerHostView.keepScreenOn = true
                onDispose { playerHostView.keepScreenOn = false }
            }
            val isCoverGen = generationProgress?.isCover == true
            Spacer(modifier = Modifier.height(14.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, colors.accent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .background(colors.surface)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val statusLabel = if (generationProgress != null && generationProgress.total > 0) {
                        val pct = ((generationProgress.completed.toFloat() / generationProgress.total.toFloat()) * 100f)
                            .toInt().coerceIn(0, 100)
                        val doneStr = generationProgress.completed.toLocalizedDigits(uiLanguage)
                        val totalStr = generationProgress.total.toLocalizedDigits(uiLanguage)
                        val pctStr = pct.toLocalizedDigits(uiLanguage)
                        if (isCoverGen) {
                            if (isFa) "تصویر $doneStr از $totalStr ($pctStr٪)" else "Image $doneStr / $totalStr ($pctStr%)"
                        } else {
                            if (isFa) "بخش $doneStr از $totalStr ($pctStr٪)" else "Chunk $doneStr / $totalStr ($pctStr%)"
                        }
                    } else {
                        if (isCoverGen) {
                            if (isFa) "در حال ساخت تصاویر..." else "Generating illustrations..."
                        } else {
                            if (isFa) "در حال آماده‌سازی صدا..." else "Preparing audio..."
                        }
                    }
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accent
                    )
                    TextButton(
                        onClick = { onCancelGeneration(story.id) }
                    ) {
                        Text(
                            text = if (isFa) "✕ لغو" else "✕ Cancel",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                if (generationProgress != null && generationProgress.total > 0) {
                    LinearProgressIndicator(
                        progress = { (generationProgress.completed.toFloat() / generationProgress.total.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = colors.accent,
                        trackColor = colors.divider
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = colors.accent,
                        trackColor = colors.divider
                    )
                }
            }
        } else if (lastGenerationMessage != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = lastGenerationMessage,
                style = MaterialTheme.typography.labelMedium,
                color = colors.accent,
                textAlign = TextAlign.Center,
                modifier = Modifier.clickable { onClearGenerationMessage() }
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

    if (showFullScreenStorybook) {
        FullScreenStorybookDialog(
            story = story,
            activeAudioPath = activeAudioPath,
            uiLanguage = uiLanguage,
            isPlaying = isPlaying,
            elapsedSeconds = elapsedSeconds,
            elapsedMs = elapsedMs,
            totalSeconds = totalSeconds,
            onPlayPause = onPlayPause,
            onSeekBy = onSeekBy,
            onSeekFraction = onSeekFraction,
            onDismiss = { showFullScreenStorybook = false }
        )
    }

    val pendingTarget = confirmTarget
    if (pendingTarget != null) {
        val dialogTitle = when (pendingTarget) {
            RegenerateConfirmTarget.COVERS ->
                if (isFa) "انتخاب موتور تصویرسازی صحنه‌ها" else "Choose cover illustration engine"
            RegenerateConfirmTarget.VOICE ->
                if (isFa) "انتخاب موتور و صدا برای ساخت مجدد" else "Choose voice engine & narrators"
            RegenerateConfirmTarget.VOCALIZE ->
                if (isFa) "اعراب‌گذاری کامل فارسی (Persian-G2P-Tiny)" else "Full Persian Diacritics (Persian-G2P-Tiny)"
        }

        AlertDialog(
            onDismissRequest = { confirmTarget = null },
            containerColor = colors.surface,
            title = {
                Text(
                    text = dialogTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
            },
            text = {
                if (pendingTarget == RegenerateConfirmTarget.VOCALIZE) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = if (isFa) {
                                "آیا مطمئن هستید که می‌خواهید نشانه‌های اعراب و تلفظ (فتحه َ، کسره ِ، ضمه ُ و کسره اضافه) با سرویس هوش مصنوعی گوگل به متن قصه اضافه شود؟"
                            } else {
                                "Add Persian vocalization diacritics (a, e, o, ezafe) to this story's text using Google AI services?"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        GeminiApiKeyInputWithGuide(
                            apiKey = apiKeyDraft,
                            onApiKeyChange = { apiKeyDraft = it },
                            uiLanguage = uiLanguage
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { alsoRegenVoiceAfterVocalize = !alsoRegenVoiceAfterVocalize }
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isFa) {
                                    "بازسازی خودکار صدای قصه پس از اعراب‌گذاری"
                                } else {
                                    "Regenerate story audio after vocalizing"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(if (alsoRegenVoiceAfterVocalize) colors.accent else colors.divider)
                            )
                        }
                    }
                } else if (pendingTarget == RegenerateConfirmTarget.COVERS) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = if (isFa) {
                                "کدام موتور برای ساخت تصاویر ۴ صحنه این قصه استفاده شود؟"
                            } else {
                                "Select which engine to use to generate the 4 scene covers:"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        CoverEngine.entries.forEach { engine ->
                            val isSelected = engine == chosenCoverEngine
                            val engineIcon = when (engine) {
                                CoverEngine.CLOUDFLARE_FLUX -> Icons.Outlined.AutoAwesome
                                CoverEngine.HF_FLUX_FREE -> Icons.Outlined.Bolt
                                CoverEngine.GEMINI_IMAGE -> Icons.Outlined.AutoAwesome
                                CoverEngine.SOMNIA_CARTOON -> Icons.Outlined.Palette
                                CoverEngine.POLLINATIONS_AI -> Icons.Outlined.Image
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isSelected) colors.accent.copy(alpha = 0.12f) else colors.background.copy(alpha = 0.45f))
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) colors.accent else colors.divider,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { chosenCoverEngine = engine }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = engineIcon,
                                        contentDescription = null,
                                        tint = if (isSelected) colors.accent else colors.textSecondary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Column {
                                        Text(
                                            text = engine.displayName(uiLanguage),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (isSelected) colors.accent else colors.textPrimary
                                        )
                                        Text(
                                            text = engine.description(uiLanguage),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = if (isSelected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (isSelected) colors.accent else colors.divider,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        if (chosenCoverEngine == CoverEngine.CLOUDFLARE_FLUX) {
                            val cfUriHandler = LocalUriHandler.current
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = cfAccountIdDraft,
                                onValueChange = { cfAccountIdDraft = it },
                                label = {
                                    Text(
                                        text = if (isFa) "شناسه اکانت کلودفلر (Account ID)" else "Cloudflare Account ID",
                                        color = colors.textSecondary
                                    )
                                },
                                placeholder = {
                                    Text(text = "32-char hex Account ID", color = colors.textSecondary.copy(alpha = 0.6f))
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = cfApiTokenDraft,
                                onValueChange = { cfApiTokenDraft = it },
                                label = {
                                    Text(
                                        text = if (isFa) "توکن Workers AI کلودفلر (API Token)" else "Cloudflare Workers AI API Token",
                                        color = colors.textSecondary
                                    )
                                },
                                supportingText = {
                                    Text(
                                        text = if (isFa) {
                                            "رایگان بدون کارت بانکی (۱۰ هزار واحد روزانه):\n" +
                                                "۱. روی دکمه «ساخت توکن» بزنید ← Create Token ← Create Custom Token ← مجوز Account / Workers AI: Edit را اضافه کنید.\n" +
                                                "۲. از دکمه «مشاهده Account ID» شناسه ۳۲ کاراکتری اکانت را کپی کنید."
                                        } else {
                                            "Free (10,000 Neurons/day, no card):\n" +
                                                "1. Tap Create Token below → Create Token → Create Custom Token → add permission Account / Workers AI: Edit.\n" +
                                                "2. Tap View Account ID to copy your 32-char Account ID."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    QuietPillButton(
                                        text = if (isFa) "🔑 ساخت توکن" else "🔑 Create Token",
                                        onClick = {
                                            cfUriHandler.openUri("https://dash.cloudflare.com/profile/api-tokens")
                                        }
                                    )
                                }
                                Box(modifier = Modifier.weight(1f)) {
                                    QuietPillButton(
                                        text = if (isFa) "🆔 Account ID" else "🆔 Account ID",
                                        onClick = {
                                            cfUriHandler.openUri("https://dash.cloudflare.com/?to=/:account/ai/workers-ai")
                                        }
                                    )
                                }
                            }
                        }

                        if (chosenCoverEngine == CoverEngine.GEMINI_IMAGE) {
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = apiKeyDraft,
                                onValueChange = { apiKeyDraft = it },
                                label = {
                                    Text(
                                        text = if (isFa) "کلید API جمینای (Google AI Studio)" else "Gemini API Key (Google AI Studio)",
                                        color = colors.textSecondary
                                    )
                                },
                                placeholder = {
                                    Text(text = "AIza...", color = colors.textSecondary.copy(alpha = 0.6f))
                                },
                                supportingText = {
                                    Text(
                                        text = if (isFa) {
                                            "با یک درخواست Gemini Image، هر ۴ صحنه قصه هماهنگ با متن داستان ساخته می‌شود."
                                        } else {
                                            "Generates all 4 story-matched illustrations in one Gemini Image request."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                } else {
                    val candidateVoices = voices.filter { it.id in story.enabledVoiceIds }.ifEmpty { voices }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = if (isFa) "۱. موتور تولید صدا:" else "1. Voice generation engine:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        VoiceEngine.entries.forEach { engine ->
                            val isSelected = engine == chosenVoiceEngine
                            val engineIcon = when (engine) {
                                VoiceEngine.OMNIVOICE -> Icons.Outlined.RecordVoiceOver
                                VoiceEngine.POCKET_TTS_FARSI -> Icons.Outlined.Bolt
                                VoiceEngine.GEMINI_FLASH_TTS -> Icons.Outlined.AutoAwesome
                                VoiceEngine.RAAVI_TTS -> Icons.Outlined.GraphicEq
                                VoiceEngine.CILLA_MINI_LOCAL -> Icons.Outlined.AutoAwesome
                                VoiceEngine.GOOGLE_TTS -> Icons.AutoMirrored.Outlined.VolumeUp
                                VoiceEngine.LOCAL_SAMPLE -> Icons.Outlined.MicNone
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isSelected) colors.accent.copy(alpha = 0.12f) else colors.background.copy(alpha = 0.45f))
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) colors.accent else colors.divider,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { chosenVoiceEngine = engine }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = engineIcon,
                                        contentDescription = null,
                                        tint = if (isSelected) colors.accent else colors.textSecondary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Column {
                                        Text(
                                            text = engine.displayName(uiLanguage),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (isSelected) colors.accent else colors.textPrimary
                                        )
                                        Text(
                                            text = engine.description(uiLanguage),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (engine.supportsDiacritics) {
                                            Spacer(modifier = Modifier.height(4.dp))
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
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = if (isSelected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (isSelected) colors.accent else colors.divider,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        if (chosenVoiceEngine == VoiceEngine.GEMINI_FLASH_TTS) {
                            Spacer(modifier = Modifier.height(10.dp))
                            GeminiApiKeyInputWithGuide(
                                apiKey = apiKeyDraft,
                                onApiKeyChange = { apiKeyDraft = it },
                                uiLanguage = uiLanguage
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            GeminiVoiceReplicationGuide(
                                voiceId = chosenVoiceGeminiVoiceId,
                                onVoiceIdChange = {
                                    chosenVoiceGeminiVoiceId = it
                                    onSaveVoiceGeminiId(activeVoiceId, it)
                                },
                                uiLanguage = uiLanguage
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        if (chosenVoiceEngine == VoiceEngine.RAAVI_TTS) {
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
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        if (chosenVoiceEngine == VoiceEngine.CILLA_MINI_LOCAL) {
                            Spacer(modifier = Modifier.height(10.dp))
                            CillaMiniConfigBox(
                                status = cillaModelStatus,
                                bundleUrl = cillaModelBundleUrl,
                                onImportZip = onImportCillaModelZip,
                                onDownloadBundle = onDownloadCillaModelBundle,
                                uiLanguage = uiLanguage
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isFa) {
                                    "۲. انتخاب گوینده برای ساخت صدا:"
                                } else {
                                    "2. Select voice narrator(s):"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            if (candidateVoices.size > 1) {
                                val allSelected = selectedRegenVoiceIds.size == candidateVoices.size
                                TextButton(
                                    onClick = {
                                        selectedRegenVoiceIds = if (allSelected) {
                                            setOf(activeVoiceId)
                                        } else {
                                            candidateVoices.map { it.id }.toSet()
                                        }
                                    }
                                ) {
                                    Text(
                                        text = if (allSelected) {
                                            if (isFa) "فقط فعلی" else "Only current"
                                        } else {
                                            if (isFa) "همه صداها" else "All voices"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.accent
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))

                        candidateVoices.forEach { voice ->
                            val isChosen = voice.id in selectedRegenVoiceIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isChosen) colors.accent.copy(alpha = 0.10f) else colors.background.copy(alpha = 0.35f))
                                    .border(
                                        width = if (isChosen) 1.5.dp else 1.dp,
                                        color = if (isChosen) colors.accent else colors.divider,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable {
                                        selectedRegenVoiceIds = if (isChosen && selectedRegenVoiceIds.size > 1) {
                                            selectedRegenVoiceIds - voice.id
                                        } else {
                                            selectedRegenVoiceIds + voice.id
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.RecordVoiceOver,
                                        contentDescription = null,
                                        tint = if (isChosen) colors.accent else colors.textSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = voice.displayName(uiLanguage),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isChosen) colors.accent else colors.textPrimary
                                    )
                                }
                                Icon(
                                    imageVector = if (isChosen) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (isChosen) colors.accent else colors.divider,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                QuietPillButton(
                    text = when (pendingTarget) {
                        RegenerateConfirmTarget.VOCALIZE ->
                            if (isFa) "بله، اعراب‌گذاری شود" else "Yes, vocalize"
                        else ->
                            if (isFa) "بله، ساخته شود" else "Yes, generate"
                    },
                    onClick = {
                        val action = pendingTarget
                        val chosenIds = voices.map { it.id }.filter { it in selectedRegenVoiceIds }
                        confirmTarget = null
                        when (action) {
                            RegenerateConfirmTarget.COVERS -> onRegenerateCovers(
                        chosenCoverEngine,
                        apiKeyDraft,
                        cfAccountIdDraft,
                        cfApiTokenDraft
                    )
                            RegenerateConfirmTarget.VOICE -> onRegenerateVoice(chosenIds, chosenVoiceEngine, apiKeyDraft, raaviUrlDraft)
                            RegenerateConfirmTarget.VOCALIZE ->
                                onVocalizeStoryText(apiKeyDraft, alsoRegenVoiceAfterVocalize, chosenVoiceEngine)
                        }
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { confirmTarget = null }) {
                    Text(
                        text = if (isFa) "انصراف" else "Cancel",
                        color = colors.textSecondary
                    )
                }
            }
        )
    }

    if (isVoicePickerOpen) {
        val storyVoices = voices.filter { it.id in story.enabledVoiceIds }.ifEmpty { voices }
        ModalBottomSheet(
            onDismissRequest = { isVoicePickerOpen = false },
            containerColor = colors.surface,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            VoicePickerSheet(
                voices = storyVoices,
                selectedVoiceId = activeVoiceId,
                uiLanguage = uiLanguage,
                defaultVoiceId = story.defaultVoiceId,
                onSetAsDefault = { voiceId ->
                    onSetStoryDefaultVoice(voiceId)
                },
                onSelectVoice = { chosenId ->
                    isVoicePickerOpen = false
                    if (chosenId != activeVoiceId) {
                        pendingActiveVoiceChange = chosenId
                    }
                }
            )
        }
    }

    val targetNewVoiceId = pendingActiveVoiceChange
    if (targetNewVoiceId != null) {
        val newVoiceName = voices.find { it.id == targetNewVoiceId }?.displayName(uiLanguage) ?: targetNewVoiceId
        SomniaConfirmDialog(
            title = if (isFa) "تغییر گوینده قصه؟" else "Change story narrator?",
            message = if (isFa) {
                "آیا صدای گوینده به «$newVoiceName» تغییر کند؟"
            } else {
                "Switch the active narrator voice to \"$newVoiceName\"?"
            },
            confirmLabel = if (isFa) "بله، تغییر کند" else "Yes, change",
            cancelLabel = if (isFa) "انصراف" else "Cancel",
            onConfirm = {
                pendingActiveVoiceChange = null
                onSelectVoice(targetNewVoiceId)
            },
            onDismiss = { pendingActiveVoiceChange = null }
        )
    }

    if (confirmDeleteCurrentStory) {
        SomniaConfirmDialog(
            title = if (isFa) "حذف قصه؟" else "Delete story?",
            message = if (isFa) {
                "آیا از حذف قصه «${story.title}» و تمام فایل‌های صوتی و تصویری آن مطمئن هستید؟"
            } else {
                "Are you sure you want to delete \"${story.title}\" and all of its generated audio and cover files?"
            },
            confirmLabel = if (isFa) "بله، حذف شود" else "Yes, delete",
            cancelLabel = if (isFa) "انصراف" else "Cancel",
            onConfirm = {
                confirmDeleteCurrentStory = false
                onDeleteStory()
            },
            onDismiss = { confirmDeleteCurrentStory = false }
        )
    }
}


@Composable
internal fun FullScreenStorybookDialog(
    story: Story,
    activeAudioPath: String? = null,
    uiLanguage: StoryLanguage,
    isPlaying: Boolean,
    elapsedSeconds: Int,
    elapsedMs: Long = elapsedSeconds.toLong() * 1000L,
    totalSeconds: Int,
    onPlayPause: () -> Unit,
    onSeekBy: (Int) -> Unit,
    onSeekFraction: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalSomniaColors.current
    val isFa = uiLanguage == StoryLanguage.FA
    val storyIsRtl = story.language == StoryLanguage.FA
    val safeTotal = totalSeconds.coerceAtLeast(1)
    val fraction = (elapsedMs.toFloat() / (safeTotal.toFloat() * 1000f)).coerceIn(0f, 1f)
    val (currentScene, localSceneProgress) = story.syncSceneAndProgress(elapsedSeconds, safeTotal, activeAudioPath, elapsedMs)
    val sceneCount = story.scenes.size.coerceAtLeast(1)

    val hostView = LocalView.current
    DisposableEffect(isPlaying) {
        hostView.keepScreenOn = isPlaying
        onDispose { hostView.keepScreenOn = false }
    }

    val textScrollState = rememberScrollState()
    LaunchedEffect(currentScene.index) {
        textScrollState.scrollTo(0)
    }
    LaunchedEffect(currentScene.index, localSceneProgress, textScrollState.maxValue) {
        if (textScrollState.maxValue > 0) {
            val targetScroll = (localSceneProgress * textScrollState.maxValue).toInt()
                .coerceIn(0, textScrollState.maxValue)
            textScrollState.animateScrollTo(targetScroll)
        }
    }

    val sceneText = currentScene.excerpt.ifBlank { story.text }.trim()
    val highlightedText = remember(sceneText, localSceneProgress, colors) {
        val words = sceneText.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) {
            buildAnnotatedString { append(sceneText) }
        } else {
            // Weight each word by its actual spoken duration (letters + punctuation pauses)
            val wordWeights = words.map { estimateSpokenDurationUnits(it) }
            val totalWeight = wordWeights.sum().coerceAtLeast(1f)
            val targetWeight = localSceneProgress * totalWeight
            var acc = 0f
            var activeWordIdx = words.lastIndex
            for (i in words.indices) {
                acc += wordWeights[i]
                if (targetWeight <= acc) {
                    activeWordIdx = i
                    break
                }
            }
            // Find the sentence containing activeWordIdx for gentle sentence-level context
            var sentStart = activeWordIdx
            while (sentStart > 0 && !words[sentStart - 1].any { it in ".!?؟…" }) {
                sentStart--
            }
            var sentEnd = activeWordIdx
            while (sentEnd < words.lastIndex && !words[sentEnd].any { it in ".!?؟…" }) {
                sentEnd++
            }
            val highlightStart = (activeWordIdx - 1).coerceAtLeast(sentStart)
            val highlightEnd = (activeWordIdx + 1).coerceAtMost(sentEnd)
            buildAnnotatedString {
                words.forEachIndexed { idx, word ->
                    if (idx > 0) append(" ")
                    when {
                        idx in highlightStart..highlightEnd -> {
                            withStyle(
                                SpanStyle(
                                    color = colors.accent,
                                    background = colors.accent.copy(alpha = 0.22f),
                                    fontWeight = FontWeight.Bold
                                )
                            ) {
                                append(word)
                            }
                        }
                        idx in sentStart..sentEnd -> {
                            withStyle(
                                SpanStyle(
                                    color = colors.textPrimary,
                                    background = colors.accent.copy(alpha = 0.08f)
                                )
                            ) {
                                append(word)
                            }
                        }
                        idx < sentStart -> {
                            withStyle(
                                SpanStyle(color = colors.textPrimary.copy(alpha = 0.80f))
                            ) {
                                append(word)
                            }
                        }
                        else -> {
                            withStyle(
                                SpanStyle(color = colors.textSecondary.copy(alpha = 0.68f))
                            ) {
                                append(word)
                            }
                        }
                    }
                }
            }
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        color = colors.background
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            val dynamicArtSize = minOf(maxWidth - 8.dp, maxHeight * 0.44f).coerceIn(170.dp, 380.dp)
            val fullArtPx = with(LocalDensity.current) { dynamicArtSize.roundToPx().coerceAtLeast(384) }

            LaunchedEffect(story.id, story.scenes, fullArtPx) {
                story.scenes.forEach { sc ->
                    val path = sc.localImagePath
                        ?: if (sc.index == 0) story.illustration.localImagePath else null
                    if (path != null) {
                        CoverBitmapCache.loadOrGet(path, fullArtPx)
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = story.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val sceneNumStr = (currentScene.index + 1).toLocalizedDigits(uiLanguage)
                        val totalScenesStr = sceneCount.toLocalizedDigits(uiLanguage)
                        Text(
                            text = if (isFa) "صحنه $sceneNumStr از $totalScenesStr" else "Scene $sceneNumStr of $totalScenesStr",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accent
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = if (isFa) "بستن" else "Close",
                            tint = colors.textPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Slidable big picture (swipe left/right to change scenes, auto-slides with voice)
                val scenesList = remember(story.id, story.scenes) {
                    if (story.scenes.isNotEmpty()) story.scenes else listOf(currentScene)
                }
                val pagerState = rememberPagerState(
                    initialPage = currentScene.index.coerceIn(0, scenesList.lastIndex),
                    pageCount = { scenesList.size }
                )
                var lastSyncedSceneIdx by remember(story.id) {
                    mutableIntStateOf(currentScene.index.coerceIn(0, scenesList.lastIndex))
                }

                // Voice advanced to a new scene -> smoothly slide pager to it
                LaunchedEffect(currentScene.index) {
                    val target = currentScene.index.coerceIn(0, scenesList.lastIndex)
                    if (target != lastSyncedSceneIdx) {
                        lastSyncedSceneIdx = target
                        if (pagerState.currentPage != target) {
                            runCatching { pagerState.animateScrollToPage(target) }
                        }
                    }
                }

                // User swiped to a different picture -> seek audio to that scene
                LaunchedEffect(pagerState.settledPage) {
                    val settled = pagerState.settledPage.coerceIn(0, scenesList.lastIndex)
                    if (settled != lastSyncedSceneIdx && !pagerState.isScrollInProgress) {
                        lastSyncedSceneIdx = settled
                        val targetFrac = story.seekFractionForScene(settled, activeAudioPath, safeTotal)
                        onSeekFraction(targetFrac)
                    }
                }

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(dynamicArtSize),
                        pageSpacing = 12.dp
                    ) { pageIdx ->
                        val sceneToShow = scenesList[pageIdx]
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            StoryIllustrationArtwork(
                                motif = sceneToShow.motif,
                                size = dynamicArtSize,
                                cornerRadius = 22.dp,
                                localImagePath = sceneToShow.localImagePath
                                    ?: if (sceneToShow.index == 0) story.illustration.localImagePath else null
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Highlighted story text (takes remaining middle space)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surface.copy(alpha = 0.72f))
                        .border(1.dp, colors.divider, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .verticalScroll(textScrollState)
                ) {
                    CompositionLocalProvider(
                        LocalLayoutDirection provides if (storyIsRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                    ) {
                        Text(
                            text = highlightedText,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 18.sp,
                                lineHeight = 30.sp
                            ),
                            textAlign = if (storyIsRtl) TextAlign.Right else TextAlign.Left,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Bottom slider + timestamps + -5s / Play-Pause / +5s buttons
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Slider(
                            value = fraction,
                            onValueChange = onSeekFraction,
                            colors = SliderDefaults.colors(
                                thumbColor = colors.accent,
                                activeTrackColor = colors.accent,
                                inactiveTrackColor = colors.divider
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(28.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatSeconds(elapsedSeconds, uiLanguage),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                            Text(
                                text = formatSeconds(safeTotal, uiLanguage),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                        ) {
                            IconButton(
                                onClick = { onSeekBy(-5) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Replay5,
                                    contentDescription = if (isFa) "۵ ثانیه قبل" else "Back 5 seconds",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(colors.accent)
                                    .clickable(onClick = onPlayPause),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = colors.onAccent,
                                    modifier = Modifier.size(32.dp)
                                )
                            }

                            IconButton(
                                onClick = { onSeekBy(5) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Forward5,
                                    contentDescription = if (isFa) "۵ ثانیه بعد" else "Forward 5 seconds",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
