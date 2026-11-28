package com.salirezam.somnia.ui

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
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SomniaApp(
    viewModel: SomniaViewModel,
    storage: SomniaStorage? = null,
    voiceRecorder: VoiceRecorderController? = null
) {
    val state by viewModel.state.collectAsState()
    val isRtl = state.uiLanguage == StoryLanguage.FA

    SomniaTheme(
        themeMode = state.themeMode,
        isRtl = isRtl
    ) {
        val colors = LocalSomniaColors.current
        val context = LocalContext.current
        val activeStory = state.activeStory
        val activeVoice = state.voiceById(state.activeVoiceId)
        var isFullScreenStorybookOpen by remember { mutableStateOf(false) }

        val googleSignInLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult()
        ) { result ->
            viewModel.handleGoogleSignInResult(result.data)
        }

        val scope = androidx.compose.runtime.rememberCoroutineScope()
        var isAboutSheetOpen by remember { mutableStateOf(false) }
        var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
        var isUpdateBannerDismissed by remember { mutableStateOf(false) }
        var isCheckingUpdate by remember { mutableStateOf(false) }
        var isDownloadingUpdate by remember { mutableStateOf(false) }
        var updateDownloadProgress by remember { mutableStateOf(0f) }
        var downloadedUpdateApk by remember { mutableStateOf<File?>(null) }
        var updateStatusMessage by remember { mutableStateOf<String?>(null) }

        fun runUpdateCheck(silent: Boolean) {
            if (isCheckingUpdate) return
            isCheckingUpdate = true
            if (!silent) updateStatusMessage = null
            scope.launch {
                val res = AppUpdateManager.checkForUpdate(BuildConfig.VERSION_NAME)
                isCheckingUpdate = false
                res.onSuccess { info ->
                    availableUpdate = info
                    if (info == null && !silent) {
                        val isFaUi = state.uiLanguage == StoryLanguage.FA
                        updateStatusMessage = if (isFaUi) {
                            "شما آخرین نسخه (v${BuildConfig.VERSION_NAME}) را دارید."
                        } else {
                            "You're already on the latest version (v${BuildConfig.VERSION_NAME})."
                        }
                    }
                }.onFailure { err ->
                    if (!silent) {
                        val isFaUi = state.uiLanguage == StoryLanguage.FA
                        updateStatusMessage = if (isFaUi) {
                            "خطا در بررسی نسخه جدید: ${err.localizedMessage ?: "اتصال ناموفق"}"
                        } else {
                            "Could not check for updates: ${err.localizedMessage ?: "Network error"}"
                        }
                    }
                }
            }
        }

        LaunchedEffect(Unit) {
            runUpdateCheck(silent = true)
        }

        val importBundleLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                viewModel.importSharedBundleFromUri(context, uri)
            }
        }

        if (isFullScreenStorybookOpen && activeStory != null) {
            BackHandler { isFullScreenStorybookOpen = false }
            FullScreenStorybookDialog(
                story = activeStory,
                activeAudioPath = activeStory.audioPathForVoice(state.activeVoiceId),
                uiLanguage = state.uiLanguage,
                isPlaying = state.isPlaying,
                elapsedSeconds = state.elapsedSeconds,
                elapsedMs = state.elapsedMs,
                totalSeconds = state.effectiveTotalSeconds,
                onPlayPause = viewModel::togglePlayPause,
                onSeekBy = viewModel::seekBySeconds,
                onSeekFraction = viewModel::seekToFraction,
                onDismiss = { isFullScreenStorybookOpen = false }
            )
            return@SomniaTheme
        }

        Scaffold(
            containerColor = colors.background,
            bottomBar = {
                Column(modifier = Modifier.background(colors.background)) {
                    if (activeStory != null) {
                        val totalSecs = state.effectiveTotalSeconds
                        val miniFraction = (state.elapsedSeconds.toFloat() / totalSecs.toFloat()).coerceIn(0f, 1f)
                        MiniPlayerBar(
                            story = activeStory,
                            playbackFraction = miniFraction,
                            voiceName = activeVoice.displayName(state.uiLanguage),
                            uiLanguage = state.uiLanguage,
                            isPlaying = state.isPlaying,
                            onBarClick = { viewModel.openPlayerSheet(true) },
                            onPlayPause = viewModel::togglePlayPause
                        )
                    }
                    SomniaBottomBar(
                        currentTab = state.currentTab,
                        uiLanguage = state.uiLanguage,
                        onSelectTab = viewModel::selectTab
                    )
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 24.dp)
            ) {
                SomniaHeader(
                    currentTab = state.currentTab,
                    uiLanguage = state.uiLanguage,
                    themeMode = state.themeMode,
                    isSignedIn = state.signedInAccount != null,
                    hasPendingCloudSync = state.hasPendingCloudSync,
                    hasAppUpdate = availableUpdate != null,
                    onOpenAccountSheet = { viewModel.openAccountSheet(true) },
                    onOpenAboutSheet = { isAboutSheetOpen = true },
                    onToggleLanguage = viewModel::toggleLanguage,
                    onCycleTheme = viewModel::cycleThemeMode
                )

                val pendingUpdate = availableUpdate
                if (pendingUpdate != null && !isUpdateBannerDismissed) {
                    val isFaUi = state.uiLanguage == StoryLanguage.FA
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, colors.accent.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                            .background(colors.accent.copy(alpha = 0.12f))
                            .clickable { isAboutSheetOpen = true }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isFaUi) {
                                "✨ نسخه جدید v${pendingUpdate.versionName} آماده دانلود است"
                            } else {
                                "✨ Update v${pendingUpdate.versionName} available — Tap to download"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accent,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { isUpdateBannerDismissed = true }) {
                            Text(
                                text = "✕",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                        }
                    }
                }

                if (state.generatingStoryIds.isNotEmpty()) {
                    val hostView = LocalView.current
                    DisposableEffect(Unit) {
                        hostView.keepScreenOn = true
                        onDispose { hostView.keepScreenOn = false }
                    }
                    val activeGenId = state.generatingStoryIds.first()
                    val genStory = state.stories.find { it.id == activeGenId }
                    val genTitle = genStory?.title ?: ""
                    val progress = state.generationProgressByStory[activeGenId]
                    val isCoverGen = progress?.isCover == true
                    val isFaUi = state.uiLanguage == StoryLanguage.FA
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, colors.accent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .background(colors.surface)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isCoverGen) {
                                        if (isFaUi) "در حال ساخت تصاویر برای «$genTitle»..."
                                        else "Generating illustrations for \"$genTitle\"..."
                                    } else {
                                        if (isFaUi) "در حال ساخت صدا برای «$genTitle»..."
                                        else "Generating voice for \"$genTitle\"..."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.accent
                                )
                                if (progress != null && progress.total > 0) {
                                    val pct = ((progress.completed.toFloat() / progress.total.toFloat()) * 100f)
                                        .toInt().coerceIn(0, 100)
                                    val doneStr = progress.completed.toLocalizedDigits(state.uiLanguage)
                                    val totalStr = progress.total.toLocalizedDigits(state.uiLanguage)
                                    val pctStr = pct.toLocalizedDigits(state.uiLanguage)
                                    Text(
                                        text = if (isCoverGen) {
                                            if (isFaUi) "تصویر $doneStr از $totalStr ($pctStr٪)"
                                            else "Image $doneStr / $totalStr ($pctStr%)"
                                        } else {
                                            if (isFaUi) "بخش $doneStr از $totalStr ($pctStr٪)"
                                            else "Chunk $doneStr / $totalStr ($pctStr%)"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            TextButton(
                                onClick = { viewModel.cancelStoryGeneration(activeGenId) }
                            ) {
                                Text(
                                    text = if (isFaUi) "✕ لغو" else "✕ Cancel",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        if (progress != null && progress.total > 0) {
                            LinearProgressIndicator(
                                progress = { (progress.completed.toFloat() / progress.total.toFloat()).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = colors.accent,
                                trackColor = colors.divider
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = colors.accent,
                                trackColor = colors.divider
                            )
                        }
                    }
                }

                val genMsg = state.lastGenerationMessage
                if (genMsg != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, colors.accent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .background(colors.surface)
                            .clickable { viewModel.clearGenerationMessage() }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = genMsg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.accent
                        )
                    }
                }

                when (state.currentTab) {
                    SomniaTab.STORIES -> StoriesScreen(
                        stories = state.stories,
                        activeStoryId = state.activeStoryId,
                        generatingStoryIds = state.generatingStoryIds,
                        uiLanguage = state.uiLanguage,
                        resolveVoiceName = { id -> state.voiceById(id).displayName(state.uiLanguage) },
                        onStoryClick = { story -> viewModel.playStory(story) },
                        onShareStory = viewModel::openShareStory,
                        onEditStory = viewModel::openEditStory,
                        onDeleteStory = viewModel::deleteStory,
                        onCancelGeneration = viewModel::cancelStoryGeneration,
                        onAddStoryClick = { viewModel.openAddStory(true) }
                    )

                    SomniaTab.PLAYLISTS -> PlaylistsScreen(
                        playlists = state.playlists,
                        storiesById = state.stories.associateBy { it.id },
                        voices = state.voices,
                        uiLanguage = state.uiLanguage,
                        resolveVoiceName = { id -> state.voiceById(id).displayName(state.uiLanguage) },
                        onPlayPlaylist = { pl -> viewModel.playPlaylist(pl, 0) },
                        onPlayEntry = { pl, idx -> viewModel.playPlaylist(pl, idx) },
                        onSelectEntryVoice = viewModel::setPlaylistEntryVoice,
                        onDeletePlaylist = viewModel::deletePlaylist,
                        onNewPlaylistClick = { viewModel.openNewPlaylist(true) }
                    )

                    SomniaTab.VOICES -> VoicesScreen(
                        voices = state.voices,
                        uiLanguage = state.uiLanguage,
                        raaviServerUrl = state.raaviServerUrl,
                        onSaveRaaviServerUrl = viewModel::setRaaviServerUrl,
                        raaviTimeoutSeconds = state.raaviTimeoutSeconds,
                        onSaveRaaviTimeoutSeconds = viewModel::setRaaviTimeoutSeconds,
                        onTestRaaviServer = viewModel::testRaaviServer,
                        cillaModelStatus = state.cillaModelStatus,
                        cillaModelBundleUrl = state.cillaModelBundleUrl,
                        onImportCillaModelZip = viewModel::importCillaModelZip,
                        onDownloadCillaModelBundle = viewModel::downloadCillaModelBundle,
                        onToggleSample = { path, onStateChanged ->
                            voiceRecorder?.togglePreview(path, onStateChanged)
                        },
                        onEditVoice = viewModel::openEditVoice,
                        onShareVoice = viewModel::openShareVoice,
                        onDeleteVoice = viewModel::deleteVoiceProfile,
                        onRecordNewVoice = { viewModel.openRecordVoice(true) }
                    )
                }
            }
        }

        if (state.isPlayerSheetOpen && activeStory != null) {
            ModalBottomSheet(
                onDismissRequest = { viewModel.openPlayerSheet(false) },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = colors.surface,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
            ) {
                NowPlayingSheet(
                    story = activeStory,
                    voices = state.voices,
                    activeVoiceId = state.activeVoiceId,
                    voiceName = activeVoice.displayName(state.uiLanguage),
                    uiLanguage = state.uiLanguage,
                    isPlaying = state.isPlaying,
                    isGenerating = activeStory.id in state.generatingStoryIds,
                    generationProgress = state.generationProgressByStory[activeStory.id],
                    elapsedSeconds = state.elapsedSeconds,
                    elapsedMs = state.elapsedMs,
                    totalDurationSeconds = state.effectiveTotalSeconds,
                    sleepTimerMinutes = state.sleepTimerMinutes,
                    selectedVoiceEngine = state.selectedVoiceEngine,
                    selectedCoverEngine = state.selectedCoverEngine,
                    geminiApiKey = state.geminiApiKey,
                    cloudflareAccountId = state.cloudflareAccountId,
                    cloudflareApiToken = state.cloudflareApiToken,
                    lastGenerationMessage = state.lastGenerationMessage,
                    onClearGenerationMessage = viewModel::clearGenerationMessage,
                    onClose = { viewModel.openPlayerSheet(false) },
                    onOpenFullScreenStorybook = { isFullScreenStorybookOpen = true },
                    onPlayPause = viewModel::togglePlayPause,
                    onSeekBy = viewModel::seekBySeconds,
                    onSeekFraction = viewModel::seekToFraction,
                    onCycleSleepTimer = viewModel::cycleSleepTimer,
                    raaviServerUrl = state.raaviServerUrl,
                    onSaveRaaviServerUrl = viewModel::setRaaviServerUrl,
                    raaviTimeoutSeconds = state.raaviTimeoutSeconds,
                    onSaveRaaviTimeoutSeconds = viewModel::setRaaviTimeoutSeconds,
                    onTestRaaviServer = viewModel::testRaaviServer,
                    cillaModelStatus = state.cillaModelStatus,
                    cillaModelBundleUrl = state.cillaModelBundleUrl,
                    onImportCillaModelZip = viewModel::importCillaModelZip,
                    onDownloadCillaModelBundle = viewModel::downloadCillaModelBundle,
                    onCancelGeneration = viewModel::cancelStoryGeneration,
                    onSelectVoice = viewModel::selectActiveVoice,
                    onRegenerateVoice = { voiceIds, engine, apiKey, raaviUrl ->
                        if (apiKey.isNotBlank()) viewModel.setGeminiApiKey(apiKey)
                        if (raaviUrl.isNotBlank()) viewModel.setRaaviServerUrl(raaviUrl)
                        viewModel.regenerateStoryVoice(activeStory.id, voiceIds, engine)
                    },
                    onRegenerateCovers = { engine, apiKey, cfAcc, cfTok ->
                        viewModel.regenerateStoryCovers(activeStory.id, engine, apiKey, cfAcc, cfTok)
                    },
                    onSaveVoiceGeminiId = { voiceId, geminiId ->
                        val v = state.voices.find { it.id == voiceId }
                        if (v != null) {
                            viewModel.saveVoiceProfile(
                                existingId = v.id,
                                nameFa = v.nameFa,
                                nameEn = v.nameEn,
                                sampleFilePath = v.sampleFilePath,
                                sampleSeconds = v.sampleSeconds,
                                moodSamples = v.moodSamples,
                                geminiVoiceId = geminiId
                            )
                        }
                    },
                    onVocalizeStoryText = { apiKey, alsoRegenVoice, engine ->
                        viewModel.vocalizeStoryText(activeStory.id, apiKey, alsoRegenVoice, engine)
                    },
                    onStripStoryDiacritics = {
                        viewModel.stripStoryDiacritics(activeStory.id)
                    },
                    canDeleteStory = state.stories.size > 1,
                    onEditStory = {
                        viewModel.openPlayerSheet(false)
                        viewModel.openEditStory(activeStory)
                    },
                    onDeleteStory = {
                        viewModel.deleteStory(activeStory.id)
                    },
                    onSetStoryDefaultVoice = { voiceId ->
                        viewModel.setStoryDefaultVoice(activeStory.id, voiceId)
                    }
                )
            }
        }

        if (state.isAddStoryOpen) {
            ModalBottomSheet(
                onDismissRequest = { viewModel.openAddStory(false) },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = colors.surface,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
            ) {
                AddStorySheet(
                    uiLanguage = state.uiLanguage,
                    editingStory = state.editingStory,
                    canDelete = state.stories.size > 1,
                    voices = state.voices,
                    selectedVoiceEngine = state.selectedVoiceEngine,
                    selectedCoverEngine = state.selectedCoverEngine,
                    geminiApiKey = state.geminiApiKey,
                    raaviServerUrl = state.raaviServerUrl,
                    onSaveRaaviServerUrl = viewModel::setRaaviServerUrl,
                    raaviTimeoutSeconds = state.raaviTimeoutSeconds,
                    onSaveRaaviTimeoutSeconds = viewModel::setRaaviTimeoutSeconds,
                    onTestRaaviServer = viewModel::testRaaviServer,
                    cillaModelStatus = state.cillaModelStatus,
                    cillaModelBundleUrl = state.cillaModelBundleUrl,
                    onImportCillaModelZip = viewModel::importCillaModelZip,
                    onDownloadCillaModelBundle = viewModel::downloadCillaModelBundle,
                    isVocalizing = state.isVocalizingText,
                    onVocalizeDraft = { draftText, apiKey, onDone ->
                        viewModel.vocalizeDraftText(draftText, apiKey, onDone)
                    },
                    onDismiss = { viewModel.openAddStory(false) },
                    onSave = { existingId, title, text, lang, voicesList, vEngine, cEngine, regen, defaultVoice ->
                        viewModel.saveStory(
                            existingId = existingId,
                            title = title,
                            text = text,
                            language = lang,
                            enabledVoiceIds = voicesList,
                            voiceEngine = vEngine,
                            coverEngine = cEngine,
                            regenerateAssetsOnEdit = regen,
                            defaultVoiceId = defaultVoice
                        )
                    },
                    onDeleteStory = viewModel::deleteStory
                )
            }
        }

        if (state.isRecordVoiceOpen) {
            ModalBottomSheet(
                onDismissRequest = { viewModel.openRecordVoice(false) },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = colors.surface,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
            ) {
                RecordVoiceSheet(
                    uiLanguage = state.uiLanguage,
                    editingVoice = state.editingVoice,
                    canDelete = state.voices.size > 1,
                    selectedVoiceEngine = state.selectedVoiceEngine,
                    storage = storage,
                    voiceRecorder = voiceRecorder,
                    raaviServerUrl = state.raaviServerUrl,
                    onSaveRaaviServerUrl = viewModel::setRaaviServerUrl,
                    raaviTimeoutSeconds = state.raaviTimeoutSeconds,
                    onSaveRaaviTimeoutSeconds = viewModel::setRaaviTimeoutSeconds,
                    onTestRaaviServer = viewModel::testRaaviServer,
                    cillaModelStatus = state.cillaModelStatus,
                    cillaModelBundleUrl = state.cillaModelBundleUrl,
                    onImportCillaModelZip = viewModel::importCillaModelZip,
                    onDownloadCillaModelBundle = viewModel::downloadCillaModelBundle,
                    onDismiss = { viewModel.openRecordVoice(false) },
                    onSaveVoice = { id, nameFa, nameEn, path, secs, moods, engine, geminiId, scripts ->
                        viewModel.saveVoiceProfile(
                            existingId = id,
                            nameFa = nameFa,
                            nameEn = nameEn,
                            sampleFilePath = path,
                            sampleSeconds = secs,
                            moodSamples = moods,
                            engine = engine,
                            geminiVoiceId = geminiId,
                            customMoodScripts = scripts
                        )
                    },
                    onDeleteVoice = viewModel::deleteVoiceProfile
                )
            }
        }

        if (state.isNewPlaylistOpen) {
            ModalBottomSheet(
                onDismissRequest = { viewModel.openNewPlaylist(false) },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = colors.surface,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
            ) {
                NewPlaylistSheet(
                    uiLanguage = state.uiLanguage,
                    stories = state.stories,
                    defaultVoiceId = state.voices.firstOrNull()?.id ?: "voice_dad",
                    onDismiss = { viewModel.openNewPlaylist(false) },
                    onSave = viewModel::addPlaylist
                )
            }
        }

        val pendingBundle = state.pendingIncomingBundle
        if (pendingBundle != null) {
            val isFaUi = state.uiLanguage == StoryLanguage.FA
            val sizeLabel = if (pendingBundle.sizeBytes > 0L) {
                String.format("%.1f MB", pendingBundle.sizeBytes / 1_048_576f)
            } else ""
            val kindLabel = if (pendingBundle.type == com.salirezam.somnia.model.ShareBundleType.STORY) {
                if (isFaUi) "قصه اشتراکی" else "Shared Story"
            } else {
                if (isFaUi) "صدای اشتراکی" else "Shared Voice"
            }
            AlertDialog(
                onDismissRequest = viewModel::dismissPendingBundleImport,
                containerColor = colors.surface,
                title = {
                    Text(
                        text = if (isFaUi) "وارد کردن $kindLabel؟" else "Import $kindLabel?",
                        color = colors.textPrimary
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (isFaUi) "عنوان: ${pendingBundle.title}" else "Title: ${pendingBundle.title}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary
                        )
                        if (pendingBundle.type == com.salirezam.somnia.model.ShareBundleType.STORY) {
                            Text(
                                text = if (isFaUi) {
                                    "تعداد صداهای همراه: ${pendingBundle.voiceCount.toLocalizedDigits(state.uiLanguage)}"
                                } else {
                                    "Bundled voices: ${pendingBundle.voiceCount}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        if (sizeLabel.isNotEmpty()) {
                            Text(
                                text = if (isFaUi) "حجم فایل: $sizeLabel" else "File size: $sizeLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        Text(
                            text = if (isFaUi) {
                                "فقط فایل‌هایی را وارد کنید که از افراد مورد اعتماد دریافت کرده‌اید."
                            } else {
                                "Only import bundles received from people you trust."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { viewModel.confirmPendingBundleImport(context) }) {
                        Text(
                            text = if (isFaUi) "وارد کردن" else "Import",
                            color = colors.accent
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::dismissPendingBundleImport) {
                        Text(
                            text = if (isFaUi) "انصراف" else "Cancel",
                            color = colors.textSecondary
                        )
                    }
                }
            )
        }

        if (isAboutSheetOpen) {
            ModalBottomSheet(
                onDismissRequest = { isAboutSheetOpen = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = colors.surface,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
            ) {
                AboutAndUpdateSheet(
                    uiLanguage = state.uiLanguage,
                    availableUpdate = availableUpdate,
                    isCheckingUpdate = isCheckingUpdate,
                    isDownloadingUpdate = isDownloadingUpdate,
                    downloadProgress = updateDownloadProgress,
                    downloadedApkFile = downloadedUpdateApk,
                    updateStatusMessage = updateStatusMessage,
                    onCheckForUpdate = { runUpdateCheck(silent = false) },
                    onDownloadAndInstall = { info ->
                        if (isDownloadingUpdate) return@AboutAndUpdateSheet
                        isDownloadingUpdate = true
                        updateDownloadProgress = 0f
                        updateStatusMessage = null
                        scope.launch {
                            val res = AppUpdateManager.downloadUpdateApk(context, info) { dl, total ->
                                if (total > 0L) {
                                    updateDownloadProgress = (dl.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                }
                            }
                            isDownloadingUpdate = false
                            res.onSuccess { apkFile ->
                                downloadedUpdateApk = apkFile
                                val launched = AppUpdateManager.launchApkInstaller(context, apkFile)
                                val isFaUi = state.uiLanguage == StoryLanguage.FA
                                updateStatusMessage = if (launched) {
                                    if (isFaUi) "نصب‌کننده اندروید باز شد." else "Android installer opened."
                                } else {
                                    if (isFaUi) {
                                        "لطفاً اجازه «نصب از منابع ناشناس» را برای سومنیا فعال کنید و سپس دوباره روی «نصب نسخه جدید» بزنید."
                                    } else {
                                        "Please allow 'Install unknown apps' for Somnia, then tap 'Install Update' again."
                                    }
                                }
                            }.onFailure { err ->
                                val isFaUi = state.uiLanguage == StoryLanguage.FA
                                updateStatusMessage = if (isFaUi) {
                                    "خطا در دانلود نسخه جدید: ${err.localizedMessage ?: "نامشخص"}"
                                } else {
                                    "Download failed: ${err.localizedMessage ?: "Unknown error"}"
                                }
                            }
                        }
                    },
                    onInstallDownloadedApk = { apkFile ->
                        val launched = AppUpdateManager.launchApkInstaller(context, apkFile)
                        if (!launched) {
                            val isFaUi = state.uiLanguage == StoryLanguage.FA
                            updateStatusMessage = if (isFaUi) {
                                "لطفاً اجازه نصب برنامه را فعال کرده و دوباره بزنید."
                            } else {
                                "Please allow app installs in settings, then tap Install Update again."
                            }
                        }
                    },
                    onClose = { isAboutSheetOpen = false }
                )
            }
        }

        if (state.isAccountSheetOpen) {
            ModalBottomSheet(
                onDismissRequest = { viewModel.openAccountSheet(false) },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = colors.surface,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
            ) {
                AccountAndBackupSheetContent(
                    uiLanguage = state.uiLanguage,
                    account = state.signedInAccount,
                    driveBackupEnabled = state.driveBackupEnabled,
                    includeApiKeysInBackup = state.includeApiKeysInBackup,
                    hasPendingCloudSync = state.hasPendingCloudSync,
                    lastDriveSyncAtMs = state.lastDriveSyncAtMs,
                    syncState = state.driveSyncState,
                    syncProgress = state.driveSyncProgress,
                    onSignInClick = {
                        viewModel.buildGoogleSignInIntent()?.let { intent ->
                            googleSignInLauncher.launch(intent)
                        }
                    },
                    onSignOutClick = viewModel::signOutGoogle,
                    onToggleDriveBackup = viewModel::setDriveBackupEnabled,
                    onToggleIncludeApiKeys = viewModel::setIncludeApiKeysInBackup,
                    onSyncNowClick = viewModel::syncToDriveNow,
                    onCheckRestoreClick = viewModel::checkDriveForRestore,
                    onImportBundleClick = {
                        importBundleLauncher.launch(arrayOf("*/*"))
                    },
                    onClose = { viewModel.openAccountSheet(false) }
                )
            }
        }

        state.driveConflictPrompt?.let { prompt ->
            DriveConflictResolutionDialog(
                prompt = prompt,
                uiLanguage = state.uiLanguage,
                onChooseMode = viewModel::resolveDriveConflict,
                onDismiss = viewModel::dismissDriveConflict
            )
        }

        state.sharingStory?.let { storyToShare ->
            ShareStoryDialog(
                story = storyToShare,
                allVoices = state.voices,
                isSignedIn = state.signedInAccount != null,
                uiLanguage = state.uiLanguage,
                onShareAsFile = { chosenVoices ->
                    viewModel.exportStoryForShare(storyToShare, chosenVoices) { bundleResult ->
                        runCatching {
                            val shareIntent = SomniaShareManager.createShareIntent(context, bundleResult, state.uiLanguage)
                            context.startActivity(Intent.createChooser(shareIntent, storyToShare.title))
                        }
                    }
                },
                onShareViaDriveLink = { chosenVoices ->
                    viewModel.exportStoryForShare(storyToShare, chosenVoices) { bundleResult ->
                        viewModel.shareBundleViaDriveLink(bundleResult) { url ->
                            runCatching {
                                val textIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, storyToShare.title)
                                    putExtra(Intent.EXTRA_TEXT, "${storyToShare.title}\n$url")
                                }
                                context.startActivity(Intent.createChooser(textIntent, storyToShare.title))
                            }
                        }
                    }
                },
                onDismiss = { viewModel.openShareStory(null) }
            )
        }

        state.sharingVoice?.let { voiceToShare ->
            ShareVoiceDialog(
                voice = voiceToShare,
                isSignedIn = state.signedInAccount != null,
                uiLanguage = state.uiLanguage,
                onShareAsFile = {
                    viewModel.exportVoiceForShare(voiceToShare) { bundleResult ->
                        runCatching {
                            val shareIntent = SomniaShareManager.createShareIntent(context, bundleResult, state.uiLanguage)
                            context.startActivity(Intent.createChooser(shareIntent, voiceToShare.displayName(state.uiLanguage)))
                        }
                    }
                },
                onShareViaDriveLink = {
                    viewModel.exportVoiceForShare(voiceToShare) { bundleResult ->
                        viewModel.shareBundleViaDriveLink(bundleResult) { url ->
                            runCatching {
                                val vName = voiceToShare.displayName(state.uiLanguage)
                                val textIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, vName)
                                    putExtra(Intent.EXTRA_TEXT, "$vName\n$url")
                                }
                                context.startActivity(Intent.createChooser(textIntent, vName))
                            }
                        }
                    }
                },
                onDismiss = { viewModel.openShareVoice(null) }
            )
        }
    }
}

@Composable
private fun SomniaHeader(
    currentTab: SomniaTab,
    uiLanguage: StoryLanguage,
    themeMode: ThemeMode,
    isSignedIn: Boolean = false,
    hasPendingCloudSync: Boolean = false,
    hasAppUpdate: Boolean = false,
    onOpenAccountSheet: () -> Unit = {},
    onOpenAboutSheet: () -> Unit = {},
    onToggleLanguage: () -> Unit,
    onCycleTheme: () -> Unit
) {
    val colors = LocalSomniaColors.current
    val isFa = uiLanguage == StoryLanguage.FA

    val title = when (currentTab) {
        SomniaTab.STORIES -> if (isFa) "قصه‌ها" else "Stories"
        SomniaTab.PLAYLISTS -> if (isFa) "مجموعه‌ها" else "Playlists"
        SomniaTab.VOICES -> if (isFa) "صداها" else "Voices"
    }
    val subtitle = when (currentTab) {
        SomniaTab.STORIES -> if (isFa) "قصه‌های شبانه با صدای خانواده" else "Bedtime stories in family voices"
        SomniaTab.PLAYLISTS -> if (isFa) "برای هر قصه، صدای دلخواه را انتخاب کنید" else "Tap a voice pill to assign a narrator per story"
        SomniaTab.VOICES -> if (isFa) "نمونه صداهای ضبط‌شده برای شبیه‌سازی" else "Recorded voice samples for OmniVoice cloning"
    }
    val themeLabel = when (themeMode) {
        ThemeMode.SYSTEM -> if (isFa) "تم: سیستم" else "Theme: System"
        ThemeMode.DARK -> if (isFa) "تم: شب" else "Theme: Night"
        ThemeMode.LIGHT -> if (isFa) "تم: کاغذ" else "Theme: Paper"
    }
    val langLabel = if (isFa) "EN" else "فارسی"

    Column(modifier = Modifier.padding(top = 24.dp, bottom = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .border(
                            1.dp,
                            if (isSignedIn) colors.accent else colors.divider,
                            CircleShape
                        )
                        .clickable(onClick = onOpenAccountSheet),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when {
                            isSignedIn && hasPendingCloudSync -> Icons.Outlined.CloudOff
                            isSignedIn -> Icons.Outlined.CloudDone
                            else -> Icons.Outlined.Person
                        },
                        contentDescription = if (isFa) "حساب گوگل و پشتیبان‌گیری" else "Account & Backup",
                        tint = if (isSignedIn) colors.accent else colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .border(
                            1.dp,
                            if (hasAppUpdate) colors.accent else colors.divider,
                            CircleShape
                        )
                        .clickable(onClick = onOpenAboutSheet),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = if (isFa) "درباره و به‌روزرسانی" else "About & Updates",
                        tint = if (hasAppUpdate) colors.accent else colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    if (hasAppUpdate) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(5.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(colors.accent)
                        )
                    }
                }
                QuietPillButton(text = themeLabel, onClick = onCycleTheme)
                QuietPillButton(text = langLabel, onClick = onToggleLanguage)
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary
        )
    }
}

@Composable
private fun StoriesScreen(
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaylistsScreen(
    playlists: List<Playlist>,
    storiesById: Map<String, Story>,
    voices: List<VoiceProfile>,
    uiLanguage: StoryLanguage,
    resolveVoiceName: (String) -> String,
    onPlayPlaylist: (Playlist) -> Unit,
    onPlayEntry: (Playlist, Int) -> Unit,
    onSelectEntryVoice: (String, Int, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onNewPlaylistClick: () -> Unit
) {
    val colors = LocalSomniaColors.current
    val isFa = uiLanguage == StoryLanguage.FA
    var pickerTarget by remember { mutableStateOf<Triple<String, Int, String>?>(null) }
    var pendingPlaylistVoiceChange by remember { mutableStateOf<Triple<String, Int, String>?>(null) }
    var playlistPendingDeletion by remember { mutableStateOf<Playlist?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(modifier = Modifier.weight(1f)) {
            items(playlists, key = { it.id }) { playlist ->
                Column(modifier = Modifier.padding(vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = playlist.displayTitle(uiLanguage),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            QuietPillButton(
                                text = if (isFa) "پخش همه" else "Play all",
                                onClick = { onPlayPlaylist(playlist) }
                            )
                            if (playlists.size > 1) {
                                QuietPillButton(
                                    text = if (isFa) "حذف" else "Delete",
                                    onClick = { playlistPendingDeletion = playlist }
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = colors.divider, thickness = 1.dp)

                    playlist.entries.forEachIndexed { index, entry ->
                        val story = storiesById[entry.storyId] ?: return@forEachIndexed
                        val voiceName = resolveVoiceName(entry.voiceId)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPlayEntry(playlist, index) }
                                .padding(vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = story.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                val mins = story.durationMinutes.toLocalizedDigits(uiLanguage)
                                Text(
                                    text = if (isFa) "$mins دقیقه" else "$mins min",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            QuietPillButton(
                                text = voiceName,
                                onClick = { pickerTarget = Triple(playlist.id, index, entry.voiceId) }
                            )
                        }
                        HorizontalDivider(color = colors.divider, thickness = 1.dp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        QuietActionRow(
            label = if (isFa) "ساخت مجموعه جدید" else "New playlist",
            onClick = onNewPlaylistClick
        )
        Spacer(modifier = Modifier.height(12.dp))
    }

    val activeTarget = pickerTarget
    if (activeTarget != null) {
        val targetPlaylist = playlists.find { it.id == activeTarget.first }
        val targetStoryId = targetPlaylist?.entries?.getOrNull(activeTarget.second)?.storyId
        val targetStory = storiesById[targetStoryId]
        val availableVoices = if (targetStory != null) {
            voices.filter { it.id in targetStory.enabledVoiceIds }.ifEmpty { voices }
        } else {
            voices
        }
        ModalBottomSheet(
            onDismissRequest = { pickerTarget = null },
            containerColor = colors.surface,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            VoicePickerSheet(
                voices = availableVoices,
                selectedVoiceId = activeTarget.third,
                uiLanguage = uiLanguage,
                onSelectVoice = { chosenId ->
                    pickerTarget = null
                    if (chosenId != activeTarget.third) {
                        pendingPlaylistVoiceChange = Triple(activeTarget.first, activeTarget.second, chosenId)
                    }
                }
            )
        }
    }

    val confirmChange = pendingPlaylistVoiceChange
    if (confirmChange != null) {
        val chosenVoiceName = resolveVoiceName(confirmChange.third)
        SomniaConfirmDialog(
            title = if (isFa) "تغییر صدای قصه در مجموعه؟" else "Change story voice in playlist?",
            message = if (isFa) {
                "صدای این قصه در مجموعه به «$chosenVoiceName» تغییر کند؟"
            } else {
                "Change the narrator voice for this playlist entry to \"$chosenVoiceName\"?"
            },
            confirmLabel = if (isFa) "بله، تغییر کند" else "Yes, change",
            cancelLabel = if (isFa) "انصراف" else "Cancel",
            onConfirm = {
                onSelectEntryVoice(confirmChange.first, confirmChange.second, confirmChange.third)
                pendingPlaylistVoiceChange = null
            },
            onDismiss = { pendingPlaylistVoiceChange = null }
        )
    }

    val targetDeletePlaylist = playlistPendingDeletion
    if (targetDeletePlaylist != null) {
        val plTitle = targetDeletePlaylist.displayTitle(uiLanguage)
        SomniaConfirmDialog(
            title = if (isFa) "حذف مجموعه؟" else "Delete playlist?",
            message = if (isFa) {
                "آیا از حذف مجموعه «$plTitle» مطمئن هستید؟"
            } else {
                "Are you sure you want to delete the playlist \"$plTitle\"?"
            },
            confirmLabel = if (isFa) "بله، حذف شود" else "Yes, delete",
            cancelLabel = if (isFa) "انصراف" else "Cancel",
            onConfirm = {
                playlistPendingDeletion = null
                onDeletePlaylist(targetDeletePlaylist.id)
            },
            onDismiss = { playlistPendingDeletion = null }
        )
    }
}

@Composable
private fun VoicesScreen(
    voices: List<VoiceProfile>,
    uiLanguage: StoryLanguage,
    raaviServerUrl: String,
    onSaveRaaviServerUrl: (String) -> Unit,
    raaviTimeoutSeconds: Int = 300,
    onSaveRaaviTimeoutSeconds: (Int) -> Unit = {},
    onTestRaaviServer: (String, (Boolean, String) -> Unit) -> Unit,
    cillaModelStatus: CillaModelStatus = CillaModelStatus(),
    cillaModelBundleUrl: String = "",
    onImportCillaModelZip: (Uri, (Boolean, String) -> Unit) -> Unit = { _, _ -> },
    onDownloadCillaModelBundle: (String, (Boolean, String) -> Unit) -> Unit = { _, _ -> },
    onToggleSample: (String, (Boolean) -> Unit) -> Unit,
    onEditVoice: (VoiceProfile) -> Unit,
    onShareVoice: (VoiceProfile) -> Unit = {},
    onDeleteVoice: (String) -> Unit,
    onRecordNewVoice: () -> Unit
) {
    val colors = LocalSomniaColors.current
    val isFa = uiLanguage == StoryLanguage.FA
    var voicePendingDeletion by remember { mutableStateOf<VoiceProfile?>(null) }
    var playingVoiceId by remember { mutableStateOf<String?>(null) }
    var showServerConfig by remember { mutableStateOf(false) }
    var showCillaConfig by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        HorizontalDivider(color = colors.divider, thickness = 1.dp)
        LazyColumn(modifier = Modifier.weight(1f)) {
            items(voices, key = { it.id }) { voice ->
                val secs = voice.sampleSeconds.toLocalizedDigits(uiLanguage)
                val optionalMoodNames = voice.recordedOptionalMoods.joinToString(if (isFa) "، " else ", ") {
                    it.displayName(uiLanguage)
                }
                val baseStatus = if (voice.isReady) {
                    if (isFa) "آماده ($secs ثانیه نمونه)" else "Ready (${secs}s sample)"
                } else {
                    if (isFa) "نیاز به ضبط نمونه" else "Needs recording"
                }
                val status = if (optionalMoodNames.isNotEmpty()) {
                    if (isFa) "$baseStatus  •  حالت‌ها: $optionalMoodNames"
                    else "$baseStatus  •  Moods: $optionalMoodNames"
                } else {
                    baseStatus
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEditVoice(voice) }
                        .padding(vertical = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = voice.displayName(uiLanguage),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = status,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (voice.sampleFilePath != null) {
                            val isSamplePlaying = playingVoiceId == voice.id
                            SamplePlayPauseButton(
                                isPlaying = isSamplePlaying,
                                onClick = {
                                    onToggleSample(voice.sampleFilePath) { active ->
                                        playingVoiceId = if (active) voice.id else null
                                    }
                                }
                            )
                        }
                        IconButton(
                            onClick = { onShareVoice(voice) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = if (isFa) "اشتراک‌گذاری صدا" else "Share voice",
                                tint = colors.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        QuietPillButton(
                            text = if (isFa) "ویرایش" else "Edit",
                            onClick = { onEditVoice(voice) }
                        )
                        if (voices.size > 1) {
                            QuietPillButton(
                                text = if (isFa) "حذف" else "Delete",
                                onClick = { voicePendingDeletion = voice }
                            )
                        }
                        if (voice.isReady) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(colors.accent)
                            )
                        }
                    }
                }
                HorizontalDivider(color = colors.divider, thickness = 1.dp)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                QuietActionRow(
                    label = if (isFa) "ضبط صدای جدید" else "Record new voice",
                    icon = Icons.Outlined.Add,
                    onClick = onRecordNewVoice
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                QuietActionRow(
                    label = if (showServerConfig) {
                        if (isFa) "بستن سرور راوی" else "Hide server"
                    } else {
                        if (isFa) "سرور اختصاصی راوی" else "Raavi server"
                    },
                    icon = Icons.Outlined.GraphicEq,
                    onClick = { showServerConfig = !showServerConfig }
                )
            }
        }

        if (showServerConfig) {
            Spacer(modifier = Modifier.height(10.dp))
            RaaviServerConfigBox(
                serverUrl = raaviServerUrl,
                onServerUrlChange = onSaveRaaviServerUrl,
                timeoutSeconds = raaviTimeoutSeconds,
                onTimeoutSecondsChange = onSaveRaaviTimeoutSeconds,
                onTestConnection = onTestRaaviServer,
                uiLanguage = uiLanguage
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        QuietActionRow(
            label = if (showCillaConfig) {
                if (isFa) "بستن تنظیمات سیلا مینی" else "Hide Cilla-Mini local"
            } else {
                val badge = if (cillaModelStatus.isReady) {
                    if (isFa) " ✓ آماده" else " ✓ Ready"
                } else ""
                (if (isFa) "مدل آفلاین سیلا مینی (Cilla-Mini)" else "Cilla-Mini Local Model") + badge
            },
            icon = Icons.Outlined.AutoAwesome,
            onClick = { showCillaConfig = !showCillaConfig }
        )
        if (showCillaConfig) {
            Spacer(modifier = Modifier.height(10.dp))
            CillaMiniConfigBox(
                status = cillaModelStatus,
                bundleUrl = cillaModelBundleUrl,
                onImportZip = onImportCillaModelZip,
                onDownloadBundle = onDownloadCillaModelBundle,
                uiLanguage = uiLanguage
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
    }

    val targetDelete = voicePendingDeletion
    if (targetDelete != null) {
        val vName = targetDelete.displayName(uiLanguage)
        SomniaConfirmDialog(
            title = if (isFa) "حذف صدا؟" else "Delete voice?",
            message = if (isFa) {
                "آیا از حذف «$vName» و تمام نمونه‌های ضبط‌شده آن مطمئن هستید؟"
            } else {
                "Are you sure you want to delete \"$vName\" and all of its recorded samples?"
            },
            confirmLabel = if (isFa) "بله، حذف شود" else "Yes, delete",
            cancelLabel = if (isFa) "انصراف" else "Cancel",
            onConfirm = {
                voicePendingDeletion = null
                onDeleteVoice(targetDelete.id)
            },
            onDismiss = { voicePendingDeletion = null }
        )
    }
}

@Composable
private fun MiniPlayerBar(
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
private fun NowPlayingSheet(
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
private fun AddStorySheet(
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

@Composable
private fun VoicePickerSheet(
    voices: List<VoiceProfile>,
    selectedVoiceId: String,
    uiLanguage: StoryLanguage,
    defaultVoiceId: String? = null,
    onSetAsDefault: ((String) -> Unit)? = null,
    onSelectVoice: (String) -> Unit
) {
    val colors = LocalSomniaColors.current
    val isFa = uiLanguage == StoryLanguage.FA

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 12.dp)
    ) {
        Text(
            text = if (isFa) "انتخاب صدا" else "Choose a voice",
            style = MaterialTheme.typography.titleLarge,
            color = colors.textPrimary
        )
        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = colors.divider, thickness = 1.dp)

        voices.forEach { voice ->
            val isSelected = voice.id == selectedVoiceId
            val isDefault = defaultVoiceId != null && voice.id == defaultVoiceId
            val secs = voice.sampleSeconds.toLocalizedDigits(uiLanguage)
            val subtitle = if (voice.isReady) {
                if (isFa) "آماده ($secs ثانیه نمونه)" else "Ready (${secs}s sample)"
            } else {
                if (isFa) "نیاز به ضبط نمونه" else "Needs recording"
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectVoice(voice.id) }
                    .padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = voice.displayName(uiLanguage),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isSelected) colors.accent else colors.textPrimary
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
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onSetAsDefault != null && !isDefault) {
                        QuietPillButton(
                            text = if (isFa) "تنظیم پیش‌فرض" else "Make default",
                            onClick = { onSetAsDefault(voice.id) }
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) colors.accent else colors.divider)
                    )
                }
            }
            HorizontalDivider(color = colors.divider, thickness = 1.dp)
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun RecordVoiceSheet(
    uiLanguage: StoryLanguage,
    editingVoice: VoiceProfile?,
    canDelete: Boolean,
    selectedVoiceEngine: VoiceEngine,
    storage: SomniaStorage?,
    voiceRecorder: VoiceRecorderController?,
    raaviServerUrl: String = SomniaCloudGenerator.DEFAULT_RAAVI_SERVER_URL,
    onSaveRaaviServerUrl: (String) -> Unit = {},
    raaviTimeoutSeconds: Int = 300,
    onSaveRaaviTimeoutSeconds: (Int) -> Unit = {},
    onTestRaaviServer: ((String, (Boolean, String) -> Unit) -> Unit)? = null,
    cillaModelStatus: CillaModelStatus = CillaModelStatus(),
    cillaModelBundleUrl: String = "",
    onImportCillaModelZip: ((Uri, (Boolean, String) -> Unit) -> Unit)? = null,
    onDownloadCillaModelBundle: ((String, (Boolean, String) -> Unit) -> Unit)? = null,
    onDismiss: () -> Unit,
    onSaveVoice: (String?, String, String, String?, Int, Map<VoiceMood, String>, VoiceEngine, String, Map<VoiceMood, String>) -> Unit,
    onDeleteVoice: (String) -> Unit
) {
    val colors = LocalSomniaColors.current
    val isFa = uiLanguage == StoryLanguage.FA
    var name by remember(editingVoice?.id) {
        mutableStateOf(editingVoice?.displayName(uiLanguage) ?: "")
    }
    var selectedMood by remember { mutableStateOf(VoiceMood.CALM) }
    var voiceEngine by remember(selectedVoiceEngine) { mutableStateOf(selectedVoiceEngine) }
    var raaviUrlDraft by remember(raaviServerUrl) { mutableStateOf(raaviServerUrl) }
    var isRecording by remember { mutableStateOf(false) }
    var isPreviewPlaying by remember(selectedMood) { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var recordedFilePath by remember(editingVoice?.id) {
        mutableStateOf(editingVoice?.sampleFilePath)
    }
    var recordedDurationSec by remember(editingVoice?.id) {
        mutableIntStateOf(editingVoice?.sampleSeconds ?: 10)
    }
    var moodSamples by remember(editingVoice?.id) {
        mutableStateOf(editingVoice?.moodSamples ?: emptyMap())
    }
    var customMoodScripts by remember(editingVoice?.id) {
        mutableStateOf(editingVoice?.customMoodScripts ?: emptyMap())
    }
    var geminiVoiceId by remember(editingVoice?.id) {
        mutableStateOf(editingVoice?.geminiVoiceId ?: "")
    }
    var confirmDeleteVoice by remember { mutableStateOf(false) }
    var confirmSaveEdit by remember { mutableStateOf(false) }
    var moodPendingClear by remember { mutableStateOf<VoiceMood?>(null) }
    val draftId = remember(editingVoice?.id) {
        editingVoice?.id ?: "voice_${System.currentTimeMillis()}"
    }

    val startMicRecording = {
        val fileKey = if (selectedMood == VoiceMood.CALM) draftId else "${draftId}_${selectedMood.key}"
        val outFile = storage?.newVoiceFile(fileKey)
        if (outFile != null && voiceRecorder?.startRecording(outFile) == true) {
            isRecording = true
            recordingSeconds = 0
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startMicRecording()
    }

    val importAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null && storage != null) {
            val fileKey = if (selectedMood == VoiceMood.CALM) draftId else "${draftId}_${selectedMood.key}"
            val copied = storage.copyImportedVoiceUri(uri, fileKey)
            if (copied != null) {
                if (selectedMood == VoiceMood.CALM) {
                    recordedFilePath = copied.first.absolutePath
                    recordedDurationSec = copied.second
                } else {
                    moodSamples = moodSamples + (selectedMood to copied.first.absolutePath)
                }
            }
        }
    }

    LaunchedEffect(isRecording) {
        while (isRecording) {
            delay(1000L)
            recordingSeconds += 1
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            voiceRecorder?.stopRecording()
            voiceRecorder?.stopPreview()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Text(
            text = if (editingVoice != null) {
                if (isFa) "ویرایش صدا و حالت‌های احساسی" else "Edit voice & mood clips"
            } else {
                if (isFa) "ضبط یا انتخاب نمونه صدا (حدود ۳۰ ثانیه)" else "Record or import voice sample (~30s)"
            },
            style = MaterialTheme.typography.titleLarge,
            color = colors.textPrimary
        )
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(if (isFa) "نام صدا (مثلاً صدای بابا)" else "Voice name (e.g. Dad's Voice)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = if (isFa) {
                "حالت صدا (اصلی + حالت‌های اختیاری هیجان‌زده، مرموز و خواب‌آلود):"
            } else {
                "Voice mood (Main + optional Excited, Mysterious & Sleepy clips):"
            },
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary
        )
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VoiceMood.entries.forEach { mood ->
                val isSelected = mood == selectedMood
                val hasClip = if (mood == VoiceMood.CALM) {
                    recordedFilePath != null
                } else {
                    !moodSamples[mood].isNullOrEmpty()
                }
                val label = buildString {
                    append(mood.displayName(uiLanguage))
                    if (hasClip) append(" •")
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .border(
                            width = 1.dp,
                            color = if (isSelected) colors.accent else colors.divider,
                            shape = RoundedCornerShape(20.dp)
                        )
                        .background(
                            if (isSelected) colors.accent.copy(alpha = 0.18f)
                            else colors.background.copy(alpha = 0.45f)
                        )
                        .clickable {
                            if (isRecording) {
                                voiceRecorder?.stopRecording()
                                isRecording = false
                            }
                            voiceRecorder?.stopPreview()
                            isPreviewPlaying = false
                            selectedMood = mood
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) colors.accent else colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        val defaultScript = selectedMood.script(uiLanguage)
        val currentScript = customMoodScripts[selectedMood] ?: defaultScript
        val isCustomized = customMoodScripts[selectedMood] != null && customMoodScripts[selectedMood] != defaultScript

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (selectedMood == VoiceMood.CALM) {
                        if (isFa) "متن نمونه برای خواندن (قابل ویرایش):" else "Sample script to read (editable):"
                    } else {
                        val mName = selectedMood.displayName(uiLanguage)
                        if (isFa) "متن حالت «$mName» (قابل ویرایش):" else "\"$mName\" mood script (editable):"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary
                )
                Text(
                    text = if (isFa) {
                        "این متن را هنگام ضبط بخوانید یا متن دلخواه خود را بنویسید"
                    } else {
                        "Read aloud while recording or customize with your own text"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }
            if (isCustomized) {
                Spacer(modifier = Modifier.width(8.dp))
                QuietPillButton(
                    text = if (isFa) "بازنشانی متن" else "Reset script",
                    onClick = {
                        customMoodScripts = customMoodScripts - selectedMood
                    }
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = currentScript,
            onValueChange = { newText ->
                customMoodScripts = customMoodScripts + (selectedMood to newText)
            },
            modifier = Modifier.fillMaxWidth(),
            minLines = 4,
            maxLines = 8,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                lineHeight = 30.sp,
                color = colors.textPrimary
            )
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isFa) {
                    "✨ می‌توانید متن، اعراب یا جملات را ویرایش کرده یا متن قصه دیگری بنویسید."
                } else {
                    "✨ You can edit words, diacritics, or paste custom text before recording."
                },
                style = MaterialTheme.typography.labelSmall,
                color = colors.accent,
                modifier = Modifier.weight(1f)
            )
            if (isCustomized) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isFa) "ویرایش‌شده ✏️" else "Edited ✏️",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accent
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val recLabel = if (isRecording) {
                val secStr = recordingSeconds.toLocalizedDigits(uiLanguage)
                if (isFa) "توقف ضبط ($secStr ثانیه)" else "Stop (${secStr}s)"
            } else {
                if (isFa) "شروع ضبط با میکروفون" else "Record with mic"
            }

            QuietPillButton(
                text = recLabel,
                onClick = {
                    if (isRecording) {
                        val res = voiceRecorder?.stopRecording()
                        isRecording = false
                        if (res != null) {
                            if (selectedMood == VoiceMood.CALM) {
                                recordedFilePath = res.first.absolutePath
                                recordedDurationSec = res.second
                            } else {
                                moodSamples = moodSamples + (selectedMood to res.first.absolutePath)
                            }
                        }
                    } else {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            )

            QuietPillButton(
                text = if (isFa) "انتخاب فایل صوتی" else "Import audio file",
                onClick = { importAudioLauncher.launch("audio/*") }
            )
        }

        val currentPath = if (selectedMood == VoiceMood.CALM) {
            recordedFilePath
        } else {
            moodSamples[selectedMood]
        }
        if (currentPath != null) {
            Spacer(modifier = Modifier.height(12.dp))
            val durStr = recordedDurationSec.toLocalizedDigits(uiLanguage)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (selectedMood == VoiceMood.CALM) {
                        if (isFa) "نمونه اصلی آماده است ($durStr ثانیه)" else "Main sample ready (${durStr}s)"
                    } else {
                        val mName = selectedMood.displayName(uiLanguage)
                        if (isFa) "نمونه «$mName» آماده است" else "$mName sample ready"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.accent
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SamplePlayPauseButton(
                        isPlaying = isPreviewPlaying,
                        onClick = {
                            voiceRecorder?.togglePreview(currentPath) { active ->
                                isPreviewPlaying = active
                            }
                        }
                    )
                    if (selectedMood != VoiceMood.CALM) {
                        QuietPillButton(
                            text = if (isFa) "پاک کردن" else "Clear",
                            onClick = {
                                voiceRecorder?.stopPreview()
                                isPreviewPlaying = false
                                moodPendingClear = selectedMood
                            }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isFa) "موتور ساخت صدای قصه‌ها:" else "Story generation engine:",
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

        if (voiceEngine == VoiceEngine.GEMINI_FLASH_TTS) {
            Spacer(modifier = Modifier.height(10.dp))
            GeminiVoiceReplicationGuide(
                voiceId = geminiVoiceId,
                onVoiceIdChange = { geminiVoiceId = it },
                uiLanguage = uiLanguage
            )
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

        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (editingVoice != null && canDelete) {
                TextButton(onClick = { confirmDeleteVoice = true }) {
                    Text(if (isFa) "حذف صدا" else "Delete voice", color = colors.textSecondary)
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
                    text = if (isFa) "ذخیره صدا" else "Save voice",
                    onClick = {
                        if (editingVoice != null) {
                            confirmSaveEdit = true
                        } else {
                            onSaveVoice(
                                null,
                                name,
                                name,
                                recordedFilePath,
                                recordedDurationSec,
                                moodSamples,
                                voiceEngine,
                                geminiVoiceId,
                                customMoodScripts
                            )
                        }
                    }
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }

    if (confirmDeleteVoice && editingVoice != null) {
        val vName = editingVoice.displayName(uiLanguage)
        SomniaConfirmDialog(
            title = if (isFa) "حذف صدا؟" else "Delete voice?",
            message = if (isFa) {
                "آیا از حذف «$vName» و تمام نمونه‌های ضبط‌شده آن مطمئن هستید؟"
            } else {
                "Are you sure you want to delete \"$vName\" and all of its recorded samples?"
            },
            confirmLabel = if (isFa) "بله، حذف شود" else "Yes, delete",
            cancelLabel = if (isFa) "انصراف" else "Cancel",
            onConfirm = {
                confirmDeleteVoice = false
                onDeleteVoice(editingVoice.id)
            },
            onDismiss = { confirmDeleteVoice = false }
        )
    }

    if (confirmSaveEdit && editingVoice != null) {
        val vName = name.ifBlank { editingVoice.displayName(uiLanguage) }
        SomniaConfirmDialog(
            title = if (isFa) "ذخیره تغییرات صدا؟" else "Save voice changes?",
            message = if (isFa) {
                "تغییرات انجام‌شده روی «$vName» ذخیره شود؟"
            } else {
                "Apply and save your changes to \"$vName\"?"
            },
            confirmLabel = if (isFa) "بله، ذخیره شود" else "Yes, save",
            cancelLabel = if (isFa) "انصراف" else "Cancel",
            onConfirm = {
                confirmSaveEdit = false
                onSaveVoice(
                    editingVoice.id,
                    name,
                    name,
                    recordedFilePath,
                    recordedDurationSec,
                    moodSamples,
                    voiceEngine,
                    geminiVoiceId,
                    customMoodScripts
                )
            },
            onDismiss = { confirmSaveEdit = false }
        )
    }

    val clearMoodTarget = moodPendingClear
    if (clearMoodTarget != null) {
        val mName = clearMoodTarget.displayName(uiLanguage)
        SomniaConfirmDialog(
            title = if (isFa) "پاک کردن نمونه حالت؟" else "Remove mood clip?",
            message = if (isFa) {
                "آیا نمونه ضبط‌شده برای حالت «$mName» پاک شود؟"
            } else {
                "Remove the recorded clip for \"$mName\" mood?"
            },
            confirmLabel = if (isFa) "بله، پاک شود" else "Yes, remove",
            cancelLabel = if (isFa) "انصراف" else "Cancel",
            onConfirm = {
                moodSamples = moodSamples - clearMoodTarget
                moodPendingClear = null
            },
            onDismiss = { moodPendingClear = null }
        )
    }
}

@Composable
private fun SomniaConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    cancelLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalSomniaColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        },
        confirmButton = {
            QuietPillButton(
                text = confirmLabel,
                onClick = onConfirm
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = cancelLabel,
                    color = colors.textSecondary
                )
            }
        }
    )
}

@Composable
private fun NewPlaylistSheet(
    uiLanguage: StoryLanguage,
    stories: List<Story>,
    defaultVoiceId: String,
    onDismiss: () -> Unit,
    onSave: (String, List<String>, String) -> Unit
) {
    val colors = LocalSomniaColors.current
    val isFa = uiLanguage == StoryLanguage.FA
    var title by remember { mutableStateOf("") }
    var selectedStoryIds by remember { mutableStateOf(stories.map { it.id }.toSet()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Text(
            text = if (isFa) "ساخت مجموعه جدید" else "New playlist",
            style = MaterialTheme.typography.titleLarge,
            color = colors.textPrimary
        )
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(if (isFa) "نام مجموعه" else "Playlist title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = if (isFa) "قصه‌های این مجموعه:" else "Stories in this playlist:",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary
        )
        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = colors.divider, thickness = 1.dp)

        stories.forEach { story ->
            val isSelected = story.id in selectedStoryIds
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        selectedStoryIds = if (isSelected && selectedStoryIds.size > 1) {
                            selectedStoryIds - story.id
                        } else {
                            selectedStoryIds + story.id
                        }
                    }
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = story.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isSelected) colors.textPrimary else colors.textSecondary,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) colors.accent else colors.divider)
                )
            }
            HorizontalDivider(color = colors.divider, thickness = 1.dp)
        }

        Spacer(modifier = Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = onDismiss) {
                Text(if (isFa) "انصراف" else "Cancel", color = colors.textSecondary)
            }
            Spacer(modifier = Modifier.width(8.dp))
            QuietPillButton(
                text = if (isFa) "ذخیره مجموعه" else "Save playlist",
                onClick = {
                    val ordered = stories.map { it.id }.filter { it in selectedStoryIds }
                    onSave(title, ordered, defaultVoiceId)
                }
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun SomniaBottomBar(
    currentTab: SomniaTab,
    uiLanguage: StoryLanguage,
    onSelectTab: (SomniaTab) -> Unit
) {
    val colors = LocalSomniaColors.current
    val isFa = uiLanguage == StoryLanguage.FA

    NavigationBar(
        containerColor = colors.background,
        tonalElevation = 0.dp
    ) {
        val itemColors = NavigationBarItemDefaults.colors(
            selectedIconColor = colors.accent,
            selectedTextColor = colors.accent,
            unselectedIconColor = colors.textSecondary,
            unselectedTextColor = colors.textSecondary,
            indicatorColor = colors.surface
        )

        NavigationBarItem(
            selected = currentTab == SomniaTab.STORIES,
            onClick = { onSelectTab(SomniaTab.STORIES) },
            icon = { Icon(Icons.Outlined.Book, contentDescription = null) },
            label = { Text(if (isFa) "قصه‌ها" else "Stories") },
            colors = itemColors
        )
        NavigationBarItem(
            selected = currentTab == SomniaTab.PLAYLISTS,
            onClick = { onSelectTab(SomniaTab.PLAYLISTS) },
            icon = { Icon(Icons.AutoMirrored.Outlined.QueueMusic, contentDescription = null) },
            label = { Text(if (isFa) "مجموعه‌ها" else "Playlists") },
            colors = itemColors
        )
        NavigationBarItem(
            selected = currentTab == SomniaTab.VOICES,
            onClick = { onSelectTab(SomniaTab.VOICES) },
            icon = { Icon(Icons.Outlined.MicNone, contentDescription = null) },
            label = { Text(if (isFa) "صداها" else "Voices") },
            colors = itemColors
        )
    }
}

@Composable
private fun SamplePlayPauseButton(
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalSomniaColors.current
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(if (isPlaying) colors.accent else colors.background.copy(alpha = 0.55f))
            .border(
                width = 1.dp,
                color = if (isPlaying) colors.accent else colors.divider,
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
            contentDescription = if (isPlaying) "Pause sample" else "Play sample",
            tint = if (isPlaying) colors.onAccent else colors.accent,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun QuietPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalSomniaColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .border(1.dp, colors.divider, RoundedCornerShape(24.dp))
            .background(colors.background.copy(alpha = 0.45f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QuietActionRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Outlined.Add,
    onClick: () -> Unit
) {
    val colors = LocalSomniaColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, colors.divider, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary
        )
    }
}

@Composable
private fun GeminiApiKeyInputWithGuide(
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
private fun GeminiVoiceReplicationGuide(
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
private fun RaaviServerConfigBox(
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
private fun CillaMiniConfigBox(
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

@Composable
private fun FullScreenStorybookDialog(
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
