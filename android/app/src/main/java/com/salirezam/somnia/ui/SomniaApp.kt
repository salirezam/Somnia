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
import com.salirezam.somnia.ui.viewmodel.AppUpdateViewModel
import kotlinx.coroutines.delay
import com.salirezam.somnia.ui.*
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.salirezam.somnia.ui.i18n.LocalizedContextProvider
import com.salirezam.somnia.ui.components.*
import com.salirezam.somnia.ui.stories.*
import com.salirezam.somnia.ui.playlists.*
import com.salirezam.somnia.ui.voices.*
import com.salirezam.somnia.ui.player.*
import com.salirezam.somnia.ui.settings.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SomniaApp(
    viewModel: SomniaViewModel,
    updateViewModel: AppUpdateViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
    storage: SomniaStorage? = null,
    voiceRecorder: VoiceRecorderController? = null
) {
    val state by viewModel.state.collectAsState()
    val updateState by updateViewModel.uiState.collectAsState()
    val isRtl = state.uiLanguage == StoryLanguage.FA

    SomniaTheme(
        themeMode = state.themeMode,
        isRtl = isRtl
    ) {
        LocalizedContextProvider(language = state.uiLanguage) {
        val navController = rememberNavController()
        LaunchedEffect(state.currentTab) {
            val targetRoute = state.currentTab.name
            if (navController.currentDestination?.route != targetRoute) {
                navController.navigate(targetRoute) {
                    popUpTo(navController.graph.startDestinationId) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }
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

        var isAboutSheetOpen by remember { mutableStateOf(false) }
        var isUpdateBannerDismissed by remember { mutableStateOf(false) }
        val availableUpdate = updateState.availableUpdate

        LaunchedEffect(Unit) {
            updateViewModel.checkForUpdate(
                currentVersionName = BuildConfig.VERSION_NAME,
                isFa = state.uiLanguage == StoryLanguage.FA,
                silent = true
            )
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
            return@LocalizedContextProvider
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

                NavHost(
                    navController = navController,
                    startDestination = SomniaTab.STORIES.name,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(SomniaTab.STORIES.name) {
                        StoriesScreen(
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
                    }
                    composable(SomniaTab.PLAYLISTS.name) {
                        PlaylistsScreen(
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
                    }
                    composable(SomniaTab.VOICES.name) {
                        VoicesScreen(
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
                    availableUpdate = updateState.availableUpdate,
                    isCheckingUpdate = updateState.isCheckingUpdate,
                    isDownloadingUpdate = updateState.isDownloadingUpdate,
                    downloadProgress = updateState.downloadProgress,
                    downloadedApkFile = updateState.downloadedApk,
                    updateStatusMessage = updateState.updateStatusMessage,
                    onCheckForUpdate = {
                        updateViewModel.checkForUpdate(
                            currentVersionName = BuildConfig.VERSION_NAME,
                            isFa = state.uiLanguage == StoryLanguage.FA,
                            silent = false
                        )
                    },
                    onDownloadAndInstall = { info ->
                        updateViewModel.downloadAndInstall(
                            context = context,
                            info = info,
                            isFa = state.uiLanguage == StoryLanguage.FA
                        )
                    },
                    onInstallDownloadedApk = { apkFile ->
                        updateViewModel.installDownloadedApk(
                            context = context,
                            apkFile = apkFile,
                            isFa = state.uiLanguage == StoryLanguage.FA
                        )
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
}

