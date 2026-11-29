package com.salirezam.somnia.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.salirezam.somnia.cloud.DriveBackupEngine
import com.salirezam.somnia.cloud.GoogleAuthManager
import com.salirezam.somnia.cloud.RemoteCheckResult
import com.salirezam.somnia.data.SomniaStorage
import com.salirezam.somnia.data.preferences.AppSettings
import com.salirezam.somnia.data.repository.SomniaSnapshot
import com.salirezam.somnia.local.CillaModelStatus
import com.salirezam.somnia.local.LocalCillaMiniEngine
import com.salirezam.somnia.local.LocalPersianEzafeEngine
import com.salirezam.somnia.local.LocalPersianG2pDiacritizer
import com.salirezam.somnia.model.CoverEngine
import com.salirezam.somnia.model.DriveConflictPrompt
import com.salirezam.somnia.model.DriveRestoreMode
import com.salirezam.somnia.model.DriveSyncProgress
import com.salirezam.somnia.model.DriveSyncState
import com.salirezam.somnia.model.GoogleAccountInfo
import com.salirezam.somnia.model.IllustrationMotif
import com.salirezam.somnia.model.Playlist
import com.salirezam.somnia.model.PlaylistEntry
import com.salirezam.somnia.model.ShareBundleResult
import com.salirezam.somnia.model.Story
import com.salirezam.somnia.model.StoryIllustration
import com.salirezam.somnia.model.StoryLanguage
import com.salirezam.somnia.model.VoiceEngine
import com.salirezam.somnia.model.VoiceMood
import com.salirezam.somnia.model.VoiceProfile
import com.salirezam.somnia.model.buildStoryIllustrationPrompt
import com.salirezam.somnia.model.buildStoryScenes
import com.salirezam.somnia.network.CancellationToken
import com.salirezam.somnia.network.CoverArtRequest
import com.salirezam.somnia.network.PersianVocalizer
import com.salirezam.somnia.network.SomniaCloudGenerator
import com.salirezam.somnia.network.TtsRequest
import com.salirezam.somnia.share.SomniaShareManager
import com.salirezam.somnia.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class SomniaTab {
    STORIES,
    PLAYLISTS,
    VOICES
}

data class GenerationProgress(
    val completed: Int = 0,
    val total: Int = 0,
    val isCover: Boolean = false
)

data class SomniaUiState(
    val uiLanguage: StoryLanguage = StoryLanguage.FA,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val currentTab: SomniaTab = SomniaTab.STORIES,
    val stories: List<Story> = initialStories(),
    val voices: List<VoiceProfile> = initialVoices(),
    val playlists: List<Playlist> = initialPlaylists(),
    val activeStoryId: String = "story_bunny",
    val activeVoiceId: String = "voice_dad",
    val activePlaylistId: String? = null,
    val activePlaylistIndex: Int = 0,
    val isPlaying: Boolean = false,
    val elapsedSeconds: Int = 0,
    val elapsedMs: Long = 0L,
    val playbackDurationSeconds: Int = 0,
    val userSeekTargetSeconds: Int? = null,
    val sleepTimerMinutes: Int? = 20,
    val sleepTimerRemainingSeconds: Int? = 20 * 60,
    val selectedVoiceEngine: VoiceEngine = VoiceEngine.OMNIVOICE,
    val selectedCoverEngine: CoverEngine = CoverEngine.SOMNIA_CARTOON,
    val geminiApiKey: String = "",
    val raaviServerUrl: String = "",
    val raaviTimeoutSeconds: Int = 300,
    val cillaModelBundleUrl: String = "",
    val cillaModelStatus: CillaModelStatus = CillaModelStatus(),
    val cloudflareAccountId: String = "",
    val cloudflareApiToken: String = "",
    val isVocalizingText: Boolean = false,
    val lastGenerationMessage: String? = null,
    val generatingStoryIds: Set<String> = emptySet(),
    val generationProgressByStory: Map<String, GenerationProgress> = emptyMap(),
    val editingStory: Story? = null,
    val editingVoice: VoiceProfile? = null,
    val isPlayerSheetOpen: Boolean = false,
    val isAddStoryOpen: Boolean = false,
    val isRecordVoiceOpen: Boolean = false,
    val isNewPlaylistOpen: Boolean = false,
    val signedInAccount: GoogleAccountInfo? = null,
    val driveBackupEnabled: Boolean = false,
    val includeApiKeysInBackup: Boolean = false,
    val hasPendingCloudSync: Boolean = false,
    val lastDriveSyncAtMs: Long = 0L,
    val driveSyncState: DriveSyncState = DriveSyncState.IDLE,
    val driveSyncProgress: DriveSyncProgress? = null,
    val driveConflictPrompt: DriveConflictPrompt? = null,
    val isAccountSheetOpen: Boolean = false,
    val sharingStory: Story? = null,
    val sharingVoice: VoiceProfile? = null,
    val pendingIncomingBundle: SomniaShareManager.BundleImportPreview? = null
) {
    val activeStory: Story?
        get() = stories.find { it.id == activeStoryId } ?: stories.firstOrNull()

    val effectiveTotalSeconds: Int
        get() = if (playbackDurationSeconds > 0) {
            playbackDurationSeconds
        } else {
            ((activeStory?.durationMinutes ?: 2) * 60).coerceAtLeast(30)
        }

    val playbackVolume: Float
        get() {
            val rem = sleepTimerRemainingSeconds ?: return 1f
            return if (rem in 1..10) rem / 10f else 1f
        }

    fun voiceById(id: String): VoiceProfile =
        voices.find { it.id == id } ?: voices.first()
}

class SomniaViewModel : ViewModel() {
    private val _state = MutableStateFlow(SomniaUiState())
    val state: StateFlow<SomniaUiState> = _state.asStateFlow()
    private var storage: SomniaStorage? = null
    private val cloudGenerator = SomniaCloudGenerator()
    private var localCillaEngine: LocalCillaMiniEngine? = null
    private var localEzafeEngine: LocalPersianEzafeEngine? = null
    private var localG2pDiacritizer: LocalPersianG2pDiacritizer? = null
    private var googleAuthManager: GoogleAuthManager? = null
    private var driveBackupEngine: DriveBackupEngine? = null
    private var shareManager: SomniaShareManager? = null
    private var isNetworkAvailableProvider: () -> Boolean = { true }
    private var debouncedSyncJob: Job? = null
    private var isSuppressingAutoSync = false
    private val activeGenerationJobs = java.util.concurrent.ConcurrentHashMap<String, Pair<Job, CancellationToken>>()

    fun attachCloudServices(
        authManager: GoogleAuthManager,
        backupEngine: DriveBackupEngine,
        somniaShareManager: SomniaShareManager,
        networkAvailableProvider: () -> Boolean
    ) {
        googleAuthManager = authManager
        driveBackupEngine = backupEngine
        shareManager = somniaShareManager
        isNetworkAvailableProvider = networkAvailableProvider
        val account = authManager.getSignedInAccount()
        _state.update { it.copy(signedInAccount = account) }
        if (account != null && _state.value.driveBackupEnabled) {
            if (_state.value.hasPendingCloudSync) {
                onNetworkAvailable()
            } else if (networkAvailableProvider()) {
                checkDriveSyncSilently()
            }
        }
    }

    fun buildGoogleSignInIntent(): Intent? = googleAuthManager?.buildSignInIntent(includeDriveFileScope = true)

    fun attachStorage(somniaStorage: SomniaStorage) {
        if (storage != null) return
        storage = somniaStorage
        // Initialize on-device Cilla-Mini ONNX engine and unpack bundled assets if present
        somniaStorage.copyCillaModelsFromAssetsIfPresent()
        val cillaEngine = LocalCillaMiniEngine(
            modelsDir = somniaStorage.cillaModelsDir,
            voiceCacheDir = somniaStorage.cillaVoiceCacheDir
        )
        localCillaEngine = cillaEngine
        val modelsRoot = somniaStorage.cillaModelsDir.parentFile ?: somniaStorage.cillaModelsDir
        localEzafeEngine = LocalPersianEzafeEngine(modelsRootDir = modelsRoot)
        localG2pDiacritizer = LocalPersianG2pDiacritizer(modelsRootDir = modelsRoot)
        _state.update { it.copy(cillaModelStatus = cillaEngine.inspectStatus()) }

        // Load persisted Room + DataStore state asynchronously (running one-time legacy JSON migration if needed)
        viewModelScope.launch {
            val loadedSnapshot = somniaStorage.migrateAndLoadSnapshot(::builtInStoryDefaultText)
            if (loadedSnapshot != null) {
                val currentAccount = _state.value.signedInAccount
                val currentCillaStatus = _state.value.cillaModelStatus
                _state.value = loadedSnapshot.toUiState(SomniaUiState()).copy(
                    signedInAccount = currentAccount,
                    cillaModelStatus = currentCillaStatus
                )
            } else {
                // First launch: seed Room + DataStore with default stories, voices, and playlists
                somniaStorage.persistSnapshot(_state.value.toSnapshot())
            }
            // Ensure every story has all 4 scenes and generate all missing scene covers first
            for (story in _state.value.stories) {
                val needsSceneRebuild = story.scenes.size < 4
                val missingCovers = needsSceneRebuild || story.scenes.any { sc ->
                    sc.localImagePath == null || !File(sc.localImagePath).exists()
                }
                if (missingCovers) {
                    generateSceneCoversInternal(
                        somniaStorage = somniaStorage,
                        storyId = story.id,
                        forceRegenerate = needsSceneRebuild,
                        variationSeed = 0,
                        engine = CoverEngine.SOMNIA_CARTOON
                    )
                }
            }
            // After all scene covers are ready, generate any missing default story audio
            for (story in _state.value.stories) {
                val missingDefaultAudio = story.audioPathForVoice(story.defaultVoiceId)?.let { !File(it).exists() } ?: true
                if (missingDefaultAudio) {
                    generateStoryAssets(story.id)
                }
            }
        }
    }

    private fun persistStateAsync(snapshotState: SomniaUiState) {
        val somniaStorage = storage ?: return
        val snapshot = snapshotState.toSnapshot()
        viewModelScope.launch(Dispatchers.IO) {
            somniaStorage.persistSnapshot(snapshot)
        }
    }

    private fun updateAndPersist(
        triggerCloudSync: Boolean = true,
        transform: (SomniaUiState) -> SomniaUiState
    ) {
        var latestState: SomniaUiState? = null
        _state.update { current ->
            val updated = transform(current)
            latestState = updated
            updated
        }
        latestState?.let { persistStateAsync(it) }
        if (triggerCloudSync && !isSuppressingAutoSync) {
            scheduleAutoDriveBackup()
        }
    }

    private fun scheduleAutoDriveBackup() {
        val st = _state.value
        if (!st.driveBackupEnabled || st.signedInAccount == null) return
        if (!isNetworkAvailableProvider()) {
            var latestState: SomniaUiState? = null
            _state.update { cur ->
                val next = cur.copy(
                    hasPendingCloudSync = true,
                    driveSyncState = DriveSyncState.PENDING_OFFLINE
                )
                latestState = next
                next
            }
            latestState?.let { persistStateAsync(it) }
            return
        }
        debouncedSyncJob?.cancel()
        debouncedSyncJob = viewModelScope.launch {
            delay(3000L)
            performDriveBackup(showUserMessage = false)
        }
    }

    fun onNetworkAvailable() {
        val st = _state.value
        if (st.signedInAccount != null && st.driveBackupEnabled && st.hasPendingCloudSync) {
            debouncedSyncJob?.cancel()
            debouncedSyncJob = viewModelScope.launch {
                delay(1500L)
                performDriveBackup(showUserMessage = false)
            }
        }
    }

    fun selectTab(tab: SomniaTab) {
        _state.update { it.copy(currentTab = tab) }
    }

    fun toggleLanguage() {
        updateAndPersist { current ->
            val next = if (current.uiLanguage == StoryLanguage.FA) StoryLanguage.EN else StoryLanguage.FA
            current.copy(uiLanguage = next)
        }
    }

    fun cycleThemeMode() {
        updateAndPersist { current ->
            val next = when (current.themeMode) {
                ThemeMode.SYSTEM -> ThemeMode.DARK
                ThemeMode.DARK -> ThemeMode.LIGHT
                ThemeMode.LIGHT -> ThemeMode.SYSTEM
            }
            current.copy(themeMode = next)
        }
    }

    fun playStory(
        story: Story,
        voiceId: String = story.defaultVoiceId,
        openSheet: Boolean = true,
        playlistId: String? = null,
        playlistIndex: Int = 0
    ) {
        val isSameStory = _state.value.activeStoryId == story.id && _state.value.activeVoiceId == voiceId
        updateAndPersist { current ->
            current.copy(
                activeStoryId = story.id,
                activeVoiceId = voiceId,
                activePlaylistId = playlistId,
                activePlaylistIndex = playlistIndex,
                isPlaying = true,
                elapsedSeconds = if (isSameStory) current.elapsedSeconds else 0,
                elapsedMs = if (isSameStory) current.elapsedMs else 0L,
                playbackDurationSeconds = if (isSameStory) current.playbackDurationSeconds else 0,
                userSeekTargetSeconds = null,
                isPlayerSheetOpen = openSheet
            )
        }
        val currentAudioPath = story.audioPathsByVoice[voiceId]
        if (storage != null && (currentAudioPath == null || !File(currentAudioPath).exists())) {
            regenerateStoryVoice(story.id, listOf(voiceId))
        }
    }

    fun playPlaylist(playlist: Playlist, startIndex: Int = 0) {
        val entry = playlist.entries.getOrNull(startIndex) ?: return
        val story = _state.value.stories.find { it.id == entry.storyId } ?: return
        playStory(
            story = story,
            voiceId = entry.voiceId,
            openSheet = true,
            playlistId = playlist.id,
            playlistIndex = startIndex
        )
    }

    fun onStoryPlaybackFinished() {
        val current = _state.value
        val plId = current.activePlaylistId
        if (plId != null) {
            val playlist = current.playlists.find { it.id == plId }
            val nextIndex = current.activePlaylistIndex + 1
            val nextEntry = playlist?.entries?.getOrNull(nextIndex)
            val nextStory = current.stories.find { it.id == nextEntry?.storyId }
            if (nextEntry != null && nextStory != null) {
                playStory(
                    story = nextStory,
                    voiceId = nextEntry.voiceId,
                    openSheet = current.isPlayerSheetOpen,
                    playlistId = plId,
                    playlistIndex = nextIndex
                )
                return
            }
        }
        _state.update { it.copy(isPlaying = false, elapsedSeconds = 0, elapsedMs = 0L) }
    }

    fun togglePlayPause() {
        _state.update { current ->
            val nextPlaying = !current.isPlaying
            val resetTimer = if (nextPlaying && current.sleepTimerMinutes != null &&
                (current.sleepTimerRemainingSeconds == null || current.sleepTimerRemainingSeconds <= 0)
            ) {
                current.sleepTimerMinutes * 60
            } else {
                current.sleepTimerRemainingSeconds
            }
            current.copy(isPlaying = nextPlaying, sleepTimerRemainingSeconds = resetTimer)
        }
    }

    fun setPlaybackDurationSeconds(seconds: Int) {
        if (seconds <= 0) return
        _state.update { it.copy(playbackDurationSeconds = seconds) }
    }

    fun consumeUserSeek() {
        _state.update { it.copy(userSeekTargetSeconds = null) }
    }

    fun updatePlaybackPositionMs(currentPositionMs: Long, totalDurationMs: Long) {
        _state.update { current ->
            if (!current.isPlaying) return@update current
            val nextTotalSec = if (totalDurationMs > 0L) {
                (totalDurationMs / 1000L).toInt().coerceAtLeast(1)
            } else {
                current.effectiveTotalSeconds
            }
            val safeMs = currentPositionMs.coerceIn(0L, nextTotalSec.toLong() * 1000L)
            val safeSec = (safeMs / 1000L).toInt().coerceIn(0, nextTotalSec)
            current.copy(
                elapsedMs = safeMs,
                elapsedSeconds = safeSec,
                playbackDurationSeconds = if (totalDurationMs > 0L) nextTotalSec else current.playbackDurationSeconds
            )
        }
    }

    fun tickPlaybackSecond(currentPositionSec: Int? = null, totalDurationSec: Int? = null) {
        _state.update { current ->
            if (!current.isPlaying) return@update current
            val nextTotal = if (totalDurationSec != null && totalDurationSec > 0) {
                totalDurationSec
            } else {
                current.effectiveTotalSeconds
            }
            val nextElapsed = currentPositionSec?.coerceIn(0, nextTotal)
                ?: (current.elapsedSeconds + 1).coerceAtMost(nextTotal)
            val nextElapsedMs = if (currentPositionSec != null) {
                if (current.elapsedMs / 1000L == nextElapsed.toLong()) current.elapsedMs else nextElapsed.toLong() * 1000L
            } else {
                nextElapsed.toLong() * 1000L
            }

            val rem = current.sleepTimerRemainingSeconds
            if (rem != null) {
                if (rem <= 1) {
                    return@update current.copy(
                        isPlaying = false,
                        elapsedSeconds = nextElapsed,
                        elapsedMs = nextElapsedMs,
                        playbackDurationSeconds = if (totalDurationSec != null && totalDurationSec > 0) totalDurationSec else current.playbackDurationSeconds,
                        sleepTimerRemainingSeconds = 0
                    )
                }
                return@update current.copy(
                    elapsedSeconds = nextElapsed,
                    elapsedMs = nextElapsedMs,
                    playbackDurationSeconds = if (totalDurationSec != null && totalDurationSec > 0) totalDurationSec else current.playbackDurationSeconds,
                    sleepTimerRemainingSeconds = rem - 1
                )
            }
            current.copy(
                elapsedSeconds = nextElapsed,
                elapsedMs = nextElapsedMs,
                playbackDurationSeconds = if (totalDurationSec != null && totalDurationSec > 0) totalDurationSec else current.playbackDurationSeconds
            )
        }
    }

    fun seekBySeconds(deltaSeconds: Int) {
        _state.update { current ->
            val totalSeconds = current.effectiveTotalSeconds
            val next = (current.elapsedSeconds + deltaSeconds).coerceIn(0, totalSeconds)
            current.copy(
                elapsedSeconds = next,
                elapsedMs = next.toLong() * 1000L,
                userSeekTargetSeconds = next
            )
        }
    }

    fun seekToFraction(fraction: Float) {
        _state.update { current ->
            val totalSeconds = current.effectiveTotalSeconds
            val next = kotlin.math.round(totalSeconds * fraction).toInt().coerceIn(0, totalSeconds)
            current.copy(
                elapsedSeconds = next,
                elapsedMs = next.toLong() * 1000L,
                userSeekTargetSeconds = next
            )
        }
    }

    fun cycleSleepTimer() {
        val options = listOf(null, 15, 20, 30, 45)
        _state.update { current ->
            val index = options.indexOf(current.sleepTimerMinutes)
            val next = options[(index + 1) % options.size]
            current.copy(
                sleepTimerMinutes = next,
                sleepTimerRemainingSeconds = next?.times(60)
            )
        }
    }

    fun selectActiveVoice(voiceId: String) {
        updateAndPersist { current ->
            if (current.voices.none { it.id == voiceId }) current
            else current.copy(activeVoiceId = voiceId)
        }
        val activeStory = _state.value.activeStory
        if (storage != null && activeStory != null) {
            val audioPath = activeStory.audioPathsByVoice[voiceId]
            if (audioPath == null || !File(audioPath).exists()) {
                regenerateStoryVoice(activeStory.id, listOf(voiceId))
            }
        }
    }

    fun setPlaylistEntryVoice(playlistId: String, entryIndex: Int, voiceId: String) {
        updateAndPersist { current ->
            if (current.voices.none { it.id == voiceId }) return@updateAndPersist current
            val updatedPlaylists = current.playlists.map { pl ->
                if (pl.id != playlistId) return@map pl
                val updatedEntries = pl.entries.mapIndexed { idx, entry ->
                    if (idx == entryIndex) entry.copy(voiceId = voiceId) else entry
                }
                pl.copy(entries = updatedEntries)
            }
            current.copy(playlists = updatedPlaylists)
        }
    }

    fun openPlayerSheet(open: Boolean) {
        _state.update { it.copy(isPlayerSheetOpen = open) }
    }

    fun openAddStory(open: Boolean) {
        _state.update { it.copy(isAddStoryOpen = open, editingStory = null) }
    }

    fun openEditStory(story: Story) {
        _state.update { it.copy(isAddStoryOpen = true, editingStory = story) }
    }

    fun openRecordVoice(open: Boolean) {
        _state.update { it.copy(isRecordVoiceOpen = open, editingVoice = null) }
    }

    fun openEditVoice(voice: VoiceProfile) {
        _state.update { it.copy(isRecordVoiceOpen = true, editingVoice = voice) }
    }

    fun openNewPlaylist(open: Boolean) {
        _state.update { it.copy(isNewPlaylistOpen = open) }
    }

    fun selectVoiceEngine(engine: VoiceEngine) {
        updateAndPersist { it.copy(selectedVoiceEngine = engine) }
    }

    fun selectCoverEngine(engine: CoverEngine) {
        updateAndPersist { it.copy(selectedCoverEngine = engine) }
    }

    fun clearGenerationMessage() {
        _state.update { it.copy(lastGenerationMessage = null) }
    }

    fun addStory(
        title: String,
        text: String,
        language: StoryLanguage,
        enabledVoiceIds: List<String> = _state.value.voices.map { it.id },
        voiceEngine: VoiceEngine = _state.value.selectedVoiceEngine,
        coverEngine: CoverEngine = _state.value.selectedCoverEngine,
        defaultVoiceId: String? = null
    ) {
        saveStory(
            existingId = null,
            title = title,
            text = text,
            language = language,
            enabledVoiceIds = enabledVoiceIds,
            voiceEngine = voiceEngine,
            coverEngine = coverEngine,
            regenerateAssetsOnEdit = true,
            defaultVoiceId = defaultVoiceId
        )
    }

    fun saveStory(
        existingId: String?,
        title: String,
        text: String,
        language: StoryLanguage,
        enabledVoiceIds: List<String> = _state.value.voices.map { it.id },
        voiceEngine: VoiceEngine = _state.value.selectedVoiceEngine,
        coverEngine: CoverEngine = _state.value.selectedCoverEngine,
        regenerateAssetsOnEdit: Boolean = true,
        defaultVoiceId: String? = null
    ) {
        val cleanTitle = title.trim()
        val cleanText = text.trim()
        if (cleanTitle.isEmpty() || cleanText.isEmpty()) return

        val wordCount = cleanText.split(Regex("\\s+")).size
        val estimatedMinutes = (wordCount / 110).coerceAtLeast(3)
        val finalVoices = enabledVoiceIds.ifEmpty { _state.value.voices.map { it.id } }

        val existingStory = existingId?.let { id -> _state.value.stories.find { it.id == id } }
        if (existingStory != null) {
            val textChanged = existingStory.text != cleanText
            val motif = existingStory.illustration.motif
            val existingCoverPaths = existingStory.scenes.associate { sc -> sc.index to sc.localImagePath }
            val updatedScenes = buildStoryScenes(cleanTitle, cleanText, motif).map { sc ->
                sc.copy(localImagePath = existingCoverPaths[sc.index])
            }
            val resolvedDefaultVoice = defaultVoiceId?.takeIf { it in finalVoices }
                ?: existingStory.defaultVoiceId.takeIf { it in finalVoices }
                ?: finalVoices.firstOrNull()
                ?: "voice_dad"
            val updatedStory = existingStory.copy(
                title = cleanTitle,
                text = cleanText,
                language = language,
                durationMinutes = estimatedMinutes,
                enabledVoiceIds = finalVoices,
                defaultVoiceId = resolvedDefaultVoice,
                scenes = updatedScenes
            )
            updateAndPersist { current ->
                current.copy(
                    stories = current.stories.map { s -> if (s.id == existingStory.id) updatedStory else s },
                    selectedVoiceEngine = voiceEngine,
                    selectedCoverEngine = coverEngine,
                    isAddStoryOpen = false,
                    editingStory = null
                )
            }
            if (storage != null && regenerateAssetsOnEdit && textChanged) {
                regenerateStoryVoice(
                    storyId = existingStory.id,
                    targetVoiceIds = listOf(_state.value.activeVoiceId),
                    engine = voiceEngine
                )
            }
            return
        }

        val motifs = IllustrationMotif.entries
        val motif = motifs[_state.value.stories.size % motifs.size]
        val scenes = buildStoryScenes(cleanTitle, cleanText, motif)

        val resolvedDefaultVoice = defaultVoiceId?.takeIf { it in finalVoices }
            ?: finalVoices.firstOrNull()
            ?: "voice_dad"
        val newStory = Story(
            id = "story_${System.currentTimeMillis()}",
            title = cleanTitle,
            text = cleanText,
            language = language,
            durationMinutes = estimatedMinutes,
            enabledVoiceIds = finalVoices,
            defaultVoiceId = resolvedDefaultVoice,
            isAudioReady = false,
            illustration = StoryIllustration(
                prompt = scenes.first().prompt,
                motif = motif
            ),
            scenes = scenes
        )
        updateAndPersist { current ->
            current.copy(
                stories = listOf(newStory) + current.stories,
                selectedVoiceEngine = voiceEngine,
                selectedCoverEngine = coverEngine,
                isAddStoryOpen = false,
                editingStory = null
            )
        }
        if (storage != null) {
            generateStoryAssets(newStory.id, voiceEngine = voiceEngine, coverEngine = coverEngine)
        }
    }

    fun setStoryDefaultVoice(storyId: String, voiceId: String) {
        updateAndPersist { current ->
            val updatedStories = current.stories.map { s ->
                if (s.id == storyId) {
                    val updatedVoices = if (s.enabledVoiceIds.contains(voiceId)) {
                        s.enabledVoiceIds
                    } else {
                        s.enabledVoiceIds + voiceId
                    }
                    s.copy(
                        defaultVoiceId = voiceId,
                        enabledVoiceIds = updatedVoices
                    )
                } else {
                    s
                }
            }
            val isCurrentActive = current.activeStoryId == storyId
            current.copy(
                stories = updatedStories,
                activeVoiceId = if (isCurrentActive) voiceId else current.activeVoiceId
            )
        }
    }

    fun deleteStory(storyId: String) {
        updateAndPersist { current ->
            if (current.stories.size <= 1) return@updateAndPersist current
            val removed = current.stories.find { it.id == storyId }
            val remainingStories = current.stories.filterNot { it.id == storyId }
            if (remainingStories.isEmpty()) return@updateAndPersist current

            removed?.audioPathsByVoice?.values?.forEach { path ->
                runCatching { File(path).delete() }
            }
            removed?.scenes?.forEach { scene ->
                scene.localImagePath?.let { path -> runCatching { File(path).delete() } }
            }
            removed?.illustration?.localImagePath?.let { path ->
                runCatching { File(path).delete() }
            }

            val fallbackStoryId = remainingStories.first().id
            val updatedPlaylists = current.playlists.map { pl ->
                val filteredEntries = pl.entries.filterNot { it.storyId == storyId }
                pl.copy(
                    entries = filteredEntries.ifEmpty {
                        listOf(PlaylistEntry(storyId = fallbackStoryId, voiceId = current.activeVoiceId))
                    }
                )
            }
            val wasActive = current.activeStoryId == storyId
            current.copy(
                stories = remainingStories,
                playlists = updatedPlaylists,
                activeStoryId = if (wasActive) fallbackStoryId else current.activeStoryId,
                isPlaying = if (wasActive) false else current.isPlaying,
                elapsedSeconds = if (wasActive) 0 else current.elapsedSeconds,
                elapsedMs = if (wasActive) 0L else current.elapsedMs,
                isPlayerSheetOpen = if (wasActive) false else current.isPlayerSheetOpen,
                isAddStoryOpen = false,
                editingStory = null
            )
        }
    }

    fun saveVoiceProfile(
        existingId: String?,
        nameFa: String,
        nameEn: String,
        sampleFilePath: String? = null,
        sampleSeconds: Int = 10,
        moodSamples: Map<VoiceMood, String> = emptyMap(),
        engine: VoiceEngine = _state.value.selectedVoiceEngine,
        geminiVoiceId: String = "",
        customMoodScripts: Map<VoiceMood, String> = emptyMap()
    ) {
        val cleanFa = nameFa.trim().ifEmpty { nameEn.trim() }
        val cleanEn = nameEn.trim().ifEmpty { cleanFa }
        if (cleanFa.isEmpty()) return

        val savedVoiceId = existingId ?: "voice_${System.currentTimeMillis()}"
        val isNewVoice = existingId == null

        updateAndPersist { current ->
            val updatedVoices = if (existingId != null && current.voices.any { it.id == existingId }) {
                current.voices.map { existing ->
                    if (existing.id != existingId) existing
                    else existing.copy(
                        nameFa = cleanFa,
                        nameEn = cleanEn,
                        sampleSeconds = sampleSeconds.coerceAtLeast(1),
                        isReady = true,
                        sampleFilePath = sampleFilePath ?: existing.sampleFilePath,
                        moodSamples = moodSamples.ifEmpty { existing.moodSamples },
                        geminiVoiceId = geminiVoiceId.ifEmpty { existing.geminiVoiceId },
                        customMoodScripts = if (customMoodScripts.isNotEmpty()) customMoodScripts else existing.customMoodScripts
                    )
                }
            } else {
                val newVoice = VoiceProfile(
                    id = savedVoiceId,
                    nameFa = cleanFa,
                    nameEn = cleanEn,
                    sampleSeconds = sampleSeconds.coerceAtLeast(1),
                    isReady = true,
                    sampleFilePath = sampleFilePath,
                    moodSamples = moodSamples,
                    geminiVoiceId = geminiVoiceId,
                    customMoodScripts = customMoodScripts
                )
                current.voices + newVoice
            }

            val updatedStories = if (isNewVoice) {
                current.stories.map { st ->
                    if (savedVoiceId in st.enabledVoiceIds) st
                    else st.copy(enabledVoiceIds = st.enabledVoiceIds + savedVoiceId)
                }
            } else {
                current.stories
            }

            current.copy(
                voices = updatedVoices,
                stories = updatedStories,
                selectedVoiceEngine = engine,
                isRecordVoiceOpen = false,
                editingVoice = null
            )
        }

        // Automatically generate story audio for this newly recorded/edited voice across all stories
        if (storage != null) {
            generateVoiceAcrossAllStories(savedVoiceId, engine)
        }
    }

    private fun generateVoiceAcrossAllStories(voiceId: String, engine: VoiceEngine) {
        val somniaStorage = storage ?: return
        val storyIds = _state.value.stories
            .filter { voiceId in it.enabledVoiceIds }
            .map { it.id }

        viewModelScope.launch {
            var successCount = 0
            for (storyId in storyIds) {
                _state.update { it.copy(generatingStoryIds = it.generatingStoryIds + storyId) }
                val cancelToken = CancellationToken()
                activeGenerationJobs[storyId] = Pair(coroutineContext.job, cancelToken)
                try {
                    val ok = generateStoryVoicesInternal(
                        somniaStorage = somniaStorage,
                        storyId = storyId,
                        forceRegenerate = true,
                        targetVoiceIds = listOf(voiceId),
                        engine = engine,
                        cancellationToken = cancelToken
                    ).isSuccess
                    if (ok) successCount += 1
                } finally {
                    activeGenerationJobs.remove(storyId)
                    _state.update { it.copy(generatingStoryIds = it.generatingStoryIds - storyId) }
                }
            }
            val isFa = _state.value.uiLanguage == StoryLanguage.FA
            val engineName = engine.displayName(_state.value.uiLanguage)
            val msg = if (successCount > 0) {
                if (isFa) "ساخت صدا با «$engineName» برای $successCount قصه انجام شد."
                else "Generated audio with \"$engineName\" for $successCount stories."
            } else {
                if (isFa) "موتور «$engineName» پاسخ نداد؛ لطفاً موتور دیگری (مثل Google TTS) را انتخاب کنید."
                else "Engine \"$engineName\" did not respond; please try another engine (e.g. Google TTS)."
            }
            _state.update { it.copy(lastGenerationMessage = msg) }
        }
    }

    fun addVoiceProfile(
        nameFa: String,
        nameEn: String,
        sampleFilePath: String? = null,
        sampleSeconds: Int = 10,
        moodSamples: Map<VoiceMood, String> = emptyMap(),
        engine: VoiceEngine = _state.value.selectedVoiceEngine,
        customMoodScripts: Map<VoiceMood, String> = emptyMap()
    ) {
        saveVoiceProfile(
            existingId = null,
            nameFa = nameFa,
            nameEn = nameEn,
            sampleFilePath = sampleFilePath,
            sampleSeconds = sampleSeconds,
            moodSamples = moodSamples,
            engine = engine,
            customMoodScripts = customMoodScripts
        )
    }

    fun deleteVoiceProfile(voiceId: String) {
        updateAndPersist { current ->
            if (current.voices.size <= 1) return@updateAndPersist current
            val removed = current.voices.find { it.id == voiceId }
            val remainingVoices = current.voices.filterNot { it.id == voiceId }
            if (remainingVoices.isEmpty()) return@updateAndPersist current
            val fallbackId = remainingVoices.first().id

            removed?.sampleFilePath?.let { path ->
                runCatching { File(path).delete() }
            }
            removed?.moodSamples?.values?.forEach { path ->
                runCatching { File(path).delete() }
            }

            val updatedStories = current.stories.map { story ->
                val filtered = story.enabledVoiceIds.filterNot { it == voiceId }
                val remainingVoiceIds = filtered.ifEmpty { listOf(fallbackId) }
                val nextDefaultVoiceId = if (story.defaultVoiceId == voiceId) {
                    remainingVoiceIds.first()
                } else {
                    story.defaultVoiceId
                }
                story.copy(
                    enabledVoiceIds = remainingVoiceIds,
                    defaultVoiceId = nextDefaultVoiceId,
                    audioPathsByVoice = story.audioPathsByVoice - voiceId
                )
            }
            val updatedPlaylists = current.playlists.map { pl ->
                pl.copy(
                    entries = pl.entries.map { entry ->
                        if (entry.voiceId == voiceId) entry.copy(voiceId = fallbackId) else entry
                    }
                )
            }
            val nextActiveVoice = if (current.activeVoiceId == voiceId) fallbackId else current.activeVoiceId

            current.copy(
                voices = remainingVoices,
                stories = updatedStories,
                playlists = updatedPlaylists,
                activeVoiceId = nextActiveVoice,
                isRecordVoiceOpen = false,
                editingVoice = null
            )
        }
    }

    fun regenerateStoryCovers(
        storyId: String,
        engine: CoverEngine = _state.value.selectedCoverEngine,
        geminiApiKeyOverride: String = "",
        cloudflareAccountIdOverride: String = "",
        cloudflareApiTokenOverride: String = ""
    ) {
        val somniaStorage = storage ?: return
        if (geminiApiKeyOverride.isNotBlank()) {
            setGeminiApiKey(geminiApiKeyOverride)
        }
        if (cloudflareAccountIdOverride.isNotBlank() || cloudflareApiTokenOverride.isNotBlank()) {
            setCloudflareCredentials(
                accountId = cloudflareAccountIdOverride.ifBlank { _state.value.cloudflareAccountId },
                apiToken = cloudflareApiTokenOverride.ifBlank { _state.value.cloudflareApiToken }
            )
        }
        updateAndPersist {
            it.copy(
                selectedCoverEngine = engine,
                lastGenerationMessage = null,
                generatingStoryIds = it.generatingStoryIds + storyId
            )
        }

        viewModelScope.launch {
            try {
                val variationSeed = (System.currentTimeMillis() and 0x7fff).toInt()
                val coverRes = generateSceneCoversInternal(
                    somniaStorage = somniaStorage,
                    storyId = storyId,
                    forceRegenerate = true,
                    variationSeed = variationSeed,
                    engine = engine
                )
                val generatedCount = coverRes.getOrDefault(0)
                val detail = coverRes.exceptionOrNull()?.message
                val isFa = _state.value.uiLanguage == StoryLanguage.FA
                val engineName = engine.displayName(_state.value.uiLanguage)
                val msg = if (generatedCount > 0) {
                    if (isFa) "هر $generatedCount تصویر صحنه‌های قصه با «$engineName» ساخته شد."
                    else "Generated all $generatedCount scene illustrations with \"$engineName\"."
                } else if (engine == CoverEngine.GEMINI_IMAGE && _state.value.geminiApiKey.isBlank()) {
                    if (isFa) "برای استفاده از تصویرساز Gemini لطفاً کلید API جمینای را وارد کنید."
                    else "Please enter your Gemini API key to use Google Gemini Image."
                } else if (engine == CoverEngine.CLOUDFLARE_FLUX &&
                    (_state.value.cloudflareAccountId.isBlank() || _state.value.cloudflareApiToken.isBlank())
                ) {
                    if (isFa) "لطفاً Account ID و API Token کلودفلر را وارد کنید."
                    else "Please enter both your Cloudflare Account ID and Workers AI API Token."
                } else {
                    if (isFa) {
                        val suffix = if (!detail.isNullOrBlank()) " ($detail)" else ""
                        "موتور «$engineName» خطا داد یا سهمیه تمام شده است$suffix"
                    } else {
                        val suffix = if (!detail.isNullOrBlank()) " ($detail)" else ""
                        "Engine \"$engineName\" failed or hit quota$suffix"
                    }
                }
                _state.update { it.copy(lastGenerationMessage = msg) }
            } finally {
                _state.update {
                    it.copy(
                        generatingStoryIds = it.generatingStoryIds - storyId,
                        generationProgressByStory = it.generationProgressByStory - storyId
                    )
                }
            }
        }
    }

    fun regenerateStoryVoice(
        storyId: String,
        targetVoiceIds: List<String> = emptyList(),
        engine: VoiceEngine = _state.value.selectedVoiceEngine
    ) {
        val somniaStorage = storage ?: return
        if (storyId in _state.value.generatingStoryIds) return
        updateAndPersist {
            it.copy(
                selectedVoiceEngine = engine,
                lastGenerationMessage = null,
                generatingStoryIds = it.generatingStoryIds + storyId
            )
        }

        val cancelToken = CancellationToken()
        val job = viewModelScope.launch {
            try {
                val voiceRes = generateStoryVoicesInternal(
                    somniaStorage = somniaStorage,
                    storyId = storyId,
                    forceRegenerate = true,
                    targetVoiceIds = targetVoiceIds,
                    engine = engine,
                    cancellationToken = cancelToken
                )
                if (cancelToken.isCancelled) return@launch
                val ok = voiceRes.isSuccess
                val isFa = _state.value.uiLanguage == StoryLanguage.FA
                val engineName = engine.displayName(_state.value.uiLanguage)
                val detail = voiceRes.exceptionOrNull()?.message
                val msg = if (ok) {
                    if (isFa) "صدای قصه با موتور «$engineName» ساخته شد."
                    else "Story audio generated with \"$engineName\"."
                } else if (!detail.isNullOrBlank()) {
                    if (isFa) "خطای «$engineName»: $detail"
                    else "\"$engineName\" failed: $detail"
                } else {
                    if (isFa) "موتور «$engineName» پاسخ نداد (احتمالاً محدودیت GPU ابری)؛ موتور دیگری را امتحان کنید."
                    else "Engine \"$engineName\" did not respond (cloud quota/network); please try another engine."
                }
                _state.update { it.copy(lastGenerationMessage = msg) }
            } finally {
                activeGenerationJobs.remove(storyId)
                _state.update {
                    it.copy(
                        generatingStoryIds = it.generatingStoryIds - storyId,
                        generationProgressByStory = it.generationProgressByStory - storyId
                    )
                }
            }
        }
        activeGenerationJobs[storyId] = Pair(job, cancelToken)
    }

    fun cancelStoryGeneration(storyId: String) {
        val pair = activeGenerationJobs.remove(storyId)
        pair?.second?.cancel()
        pair?.first?.cancel()
        val isFa = _state.value.uiLanguage == StoryLanguage.FA
        val msg = if (isFa) "عملیات ساخت صدا لغو شد." else "Story voice generation cancelled."
        _state.update {
            it.copy(
                generatingStoryIds = it.generatingStoryIds - storyId,
                generationProgressByStory = it.generationProgressByStory - storyId,
                lastGenerationMessage = msg
            )
        }
    }

    fun setGeminiApiKey(key: String) {
        val trimmed = key.trim()
        updateAndPersist { it.copy(geminiApiKey = trimmed) }
    }

    fun setCloudflareCredentials(accountId: String, apiToken: String) {
        updateAndPersist {
            it.copy(
                cloudflareAccountId = accountId.trim(),
                cloudflareApiToken = apiToken.trim()
            )
        }
    }

    fun setRaaviServerUrl(url: String) {
        val clean = SomniaCloudGenerator.normalizeRaaviUrl(url)
        updateAndPersist { it.copy(raaviServerUrl = clean) }
    }

    fun setRaaviTimeoutSeconds(seconds: Int) {
        val safeSeconds = seconds.coerceIn(10, 3600)
        updateAndPersist { it.copy(raaviTimeoutSeconds = safeSeconds) }
    }

    fun setCillaModelBundleUrl(url: String) {
        updateAndPersist { it.copy(cillaModelBundleUrl = url.trim()) }
    }

    fun refreshCillaModelStatus() {
        val status = localCillaEngine?.inspectStatus() ?: return
        _state.update { it.copy(cillaModelStatus = status) }
    }

    fun importCillaModelZip(uri: Uri, onResult: (Boolean, String) -> Unit) {
        val somniaStorage = storage
        val engine = localCillaEngine
        if (somniaStorage == null || engine == null) {
            onResult(false, "Storage not ready")
            return
        }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val res = somniaStorage.importCillaModelZip(uri, engine)
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                res.fold(
                    onSuccess = { status ->
                        _state.update { it.copy(cillaModelStatus = status) }
                        val isFa = _state.value.uiLanguage == StoryLanguage.FA
                        val mb = String.format("%.1f", status.totalMegabytes)
                        val msg = if (isFa) {
                            "مدل Cilla-Mini با موفقیت نصب شد ($mb مگابایت)"
                        } else {
                            "Cilla-Mini ONNX bundle installed ($mb MB)"
                        }
                        onResult(true, msg)
                    },
                    onFailure = { err ->
                        val isFa = _state.value.uiLanguage == StoryLanguage.FA
                        val detail = err.localizedMessage ?: err.javaClass.simpleName
                        val msg = if (isFa) "خطا در نصب فایل مدل: $detail" else "Import failed: $detail"
                        onResult(false, msg)
                    }
                )
            }
        }
    }

    fun downloadCillaModelBundle(url: String, onResult: (Boolean, String) -> Unit) {
        val engine = localCillaEngine
        if (engine == null) {
            onResult(false, "Local engine not ready")
            return
        }
        setCillaModelBundleUrl(url)
        viewModelScope.launch {
            val res = engine.downloadAndExtractBundle(url)
            res.fold(
                onSuccess = { status ->
                    _state.update { it.copy(cillaModelStatus = status) }
                    val isFa = _state.value.uiLanguage == StoryLanguage.FA
                    val mb = String.format("%.1f", status.totalMegabytes)
                    val msg = if (isFa) {
                        "مدل Cilla-Mini دانلود و نصب شد ($mb مگابایت)"
                    } else {
                        "Cilla-Mini ONNX bundle downloaded ($mb MB)"
                    }
                    onResult(true, msg)
                },
                onFailure = { err ->
                    val isFa = _state.value.uiLanguage == StoryLanguage.FA
                    val detail = err.localizedMessage ?: err.javaClass.simpleName
                    val msg = if (isFa) "خطا در دانلود مدل: $detail" else "Download failed: $detail"
                    onResult(false, msg)
                }
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        localCillaEngine?.close()
    }

    fun testRaaviServer(url: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val res = cloudGenerator.testRaaviServer(url)
            res.fold(
                onSuccess = { count ->
                    val isFa = _state.value.uiLanguage == StoryLanguage.FA
                    val msg = if (isFa) {
                        "اتصال با سرور راوی برقرار شد ($count گوینده در سرور)"
                    } else {
                        "Connected to Raavi server ($count voices available)"
                    }
                    onResult(true, msg)
                },
                onFailure = { err ->
                    val isFa = _state.value.uiLanguage == StoryLanguage.FA
                    val detail = err.localizedMessage ?: err.javaClass.simpleName
                    val msg = if (isFa) {
                        "عدم برقراری ارتباط: $detail"
                    } else {
                        "Connection failed: $detail"
                    }
                    onResult(false, msg)
                }
            )
        }
    }

    fun vocalizeStoryText(
        storyId: String,
        geminiApiKey: String = _state.value.geminiApiKey,
        alsoRegenerateVoice: Boolean = false,
        voiceEngine: VoiceEngine = _state.value.selectedVoiceEngine
    ) {
        val somniaStorage = storage ?: return
        val story = _state.value.stories.find { it.id == storyId } ?: return
        if (storyId in _state.value.generatingStoryIds) return

        updateAndPersist {
            it.copy(
                geminiApiKey = geminiApiKey.trim(),
                selectedVoiceEngine = voiceEngine,
                isVocalizingText = true,
                lastGenerationMessage = null,
                generatingStoryIds = it.generatingStoryIds + storyId
            )
        }

        val cancelToken = CancellationToken()
        val job = viewModelScope.launch {
            try {
                val isFa = _state.value.uiLanguage == StoryLanguage.FA
                val g2pEngine = localG2pDiacritizer
                val vocalized = if (g2pEngine != null) {
                    g2pEngine.diacritizeText(story.text) { status ->
                        val statusMsg = when (status) {
                            "downloading_g2p" ->
                                if (isFa) "در حال دانلود مدل فارسی Persian-G2P-Tiny (حدود ۹ مگابایت، فقط یک بار)..."
                                else "Downloading Persian-G2P-Tiny model (~9 MB, one-time)..."
                            "running_g2p" ->
                                if (isFa) "در حال اعراب‌گذاری دقیق فارسی (َ ِ ُ ّ و کسره اضافه)..."
                                else "Applying Persian diacritics (َ ِ ُ ّ + Ezafe) on-device..."
                            else -> null
                        }
                        if (statusMsg != null) {
                            _state.update { it.copy(lastGenerationMessage = statusMsg) }
                        }
                    }
                } else {
                    null
                }
                if (cancelToken.isCancelled) return@launch
                if (vocalized.isNullOrBlank()) {
                    _state.update {
                        it.copy(
                            lastGenerationMessage = if (isFa) {
                                "دانلود یا اجرای مدل فارسی Persian-G2P-Tiny ناموفق بود. برای دانلود یک‌باره (۹ مگابایت) اتصال اینترنت را بررسی کنید."
                            } else {
                                "Could not download or run Persian-G2P-Tiny model. Check internet for the one-time ~9 MB download."
                            }
                        )
                    }
                    return@launch
                }
                updateStoryById(storyId) { s ->
                    val existingCoverPaths = s.scenes.associate { sc -> sc.index to sc.localImagePath }
                    val updatedScenes = buildStoryScenes(s.title, vocalized, s.illustration.motif).map { sc ->
                        sc.copy(localImagePath = existingCoverPaths[sc.index])
                    }
                    s.copy(
                        text = vocalized,
                        scenes = updatedScenes
                    )
                }

                if (alsoRegenerateVoice) {
                    val ok = generateStoryVoicesInternal(
                        somniaStorage = somniaStorage,
                        storyId = storyId,
                        forceRegenerate = true,
                        targetVoiceIds = listOf(_state.value.activeVoiceId),
                        engine = voiceEngine,
                        cancellationToken = cancelToken
                    ).isSuccess
                    if (cancelToken.isCancelled) return@launch
                    val engineName = voiceEngine.displayName(_state.value.uiLanguage)
                    val msg = if (ok) {
                        if (isFa) "اعراب‌گذاری کامل فارسی با مدل Persian-G2P-Tiny انجام شد و صدای قصه با «$engineName» بازسازی شد."
                        else "Full Persian diacritics applied via Persian-G2P-Tiny and audio regenerated with \"$engineName\"."
                    } else {
                        if (isFa) "اعراب‌گذاری کامل فارسی انجام شد، اما موتور «$engineName» پاسخ نداد."
                        else "Full Persian diacritics applied via Persian-G2P-Tiny, but voice engine \"$engineName\" did not respond."
                    }
                    _state.update { it.copy(lastGenerationMessage = msg) }
                } else {
                    val msg = if (isFa) {
                        "اعراب‌گذاری کامل فارسی (َ ِ ُ ّ و کسره اضافه) با مدل آفلاین Persian-G2P-Tiny انجام شد."
                    } else {
                        "Full Persian diacritics (َ ِ ُ ّ + Ezafe) applied with offline Persian-G2P-Tiny model."
                    }
                    _state.update { it.copy(lastGenerationMessage = msg) }
                }
            } finally {
                activeGenerationJobs.remove(storyId)
                _state.update {
                    it.copy(
                        isVocalizingText = false,
                        generatingStoryIds = it.generatingStoryIds - storyId
                    )
                }
            }
        }
        activeGenerationJobs[storyId] = Pair(job, cancelToken)
    }

    fun vocalizeDraftText(
        rawText: String,
        geminiApiKey: String = _state.value.geminiApiKey,
        onResult: (String) -> Unit
    ) {
        if (rawText.isBlank() || _state.value.isVocalizingText) return
        updateAndPersist {
            it.copy(
                geminiApiKey = geminiApiKey.trim(),
                isVocalizingText = true
            )
        }
        viewModelScope.launch {
            try {
                val g2pEngine = localG2pDiacritizer
                val vocalized = g2pEngine?.diacritizeText(rawText)
                if (!vocalized.isNullOrBlank()) {
                    onResult(vocalized)
                } else {
                    val isFa = _state.value.uiLanguage == StoryLanguage.FA
                    _state.update {
                        it.copy(
                            lastGenerationMessage = if (isFa) {
                                "دانلود مدل فارسی Persian-G2P-Tiny (۹ مگابایت، یک‌باره) ناموفق بود. اتصال اینترنت را بررسی کنید."
                            } else {
                                "Could not download Persian-G2P-Tiny model (~9 MB one-time). Check your internet connection."
                            }
                        )
                    }
                }
            } finally {
                _state.update { it.copy(isVocalizingText = false) }
            }
        }
    }

    fun stripStoryDiacritics(storyId: String) {
        val story = _state.value.stories.find { it.id == storyId } ?: return
        val stripped = PersianVocalizer.stripDiacritics(story.text)
        updateStoryById(storyId) { s ->
            val existingCoverPaths = s.scenes.associate { sc -> sc.index to sc.localImagePath }
            val updatedScenes = buildStoryScenes(s.title, stripped, s.illustration.motif).map { sc ->
                sc.copy(localImagePath = existingCoverPaths[sc.index])
            }
            s.copy(
                text = stripped,
                scenes = updatedScenes
            )
        }
        val isFa = _state.value.uiLanguage == StoryLanguage.FA
        _state.update {
            it.copy(
                lastGenerationMessage = if (isFa) {
                    "اعراب‌ها از متن قصه حذف شدند."
                } else {
                    "Diacritics removed from story text."
                }
            )
        }
    }

    fun generateStoryAssets(
        storyId: String,
        voiceEngine: VoiceEngine = _state.value.selectedVoiceEngine,
        coverEngine: CoverEngine = _state.value.selectedCoverEngine
    ) {
        val somniaStorage = storage ?: return
        if (storyId in _state.value.generatingStoryIds) return
        _state.update { it.copy(generatingStoryIds = it.generatingStoryIds + storyId) }

        val cancelToken = CancellationToken()
        val job = viewModelScope.launch {
            try {
                if (cancelToken.isCancelled) return@launch
                generateSceneCoversInternal(
                    somniaStorage = somniaStorage,
                    storyId = storyId,
                    forceRegenerate = false,
                    variationSeed = 0,
                    engine = coverEngine
                )
                if (cancelToken.isCancelled) return@launch
                generateStoryVoicesInternal(
                    somniaStorage = somniaStorage,
                    storyId = storyId,
                    forceRegenerate = false,
                    engine = voiceEngine,
                    cancellationToken = cancelToken
                )
            } finally {
                activeGenerationJobs.remove(storyId)
                _state.update { it.copy(generatingStoryIds = it.generatingStoryIds - storyId) }
            }
        }
        activeGenerationJobs[storyId] = Pair(job, cancelToken)
    }

    private suspend fun generateStoryVoicesInternal(
        somniaStorage: SomniaStorage,
        storyId: String,
        forceRegenerate: Boolean,
        targetVoiceIds: List<String> = emptyList(),
        engine: VoiceEngine = _state.value.selectedVoiceEngine,
        cancellationToken: CancellationToken? = null
    ): Result<Unit> {
        if (cancellationToken?.isCancelled == true) return Result.failure(IllegalStateException("Cancelled"))
        val latestStory = _state.value.stories.find { it.id == storyId }
            ?: return Result.failure(IllegalArgumentException("Story not found"))
        val voicesMap = _state.value.voices.associateBy { it.id }
        val refText = if (latestStory.language == StoryLanguage.FA) {
            SomniaCloudGenerator.DEFAULT_REF_TEXT_FA
        } else {
            SomniaCloudGenerator.DEFAULT_REF_TEXT_EN
        }

        val voiceIdsToSynthesize = targetVoiceIds.ifEmpty { latestStory.enabledVoiceIds }
        var anySuccess = false
        var lastError: Throwable? = null

        for (voiceId in voiceIdsToSynthesize) {
            if (cancellationToken?.isCancelled == true) return Result.failure(IllegalStateException("Cancelled"))
            val existingPath = latestStory.audioPathsByVoice[voiceId]
            if (!forceRegenerate && existingPath != null && File(existingPath).exists()) {
                anySuccess = true
                continue
            }

            val voiceProfile = voicesMap[voiceId]
            val customCalmScript = voiceProfile?.customMoodScripts?.get(VoiceMood.CALM)?.takeIf { it.isNotBlank() }
            val activeRefText = customCalmScript ?: refText
            val sampleFile = voiceProfile?.sampleFilePath?.let { File(it) }?.takeIf { it.exists() }
            val stamp = if (forceRegenerate) "_${System.currentTimeMillis() and 0xffff}" else ""
            val ext = if (engine == VoiceEngine.GOOGLE_TTS) "mp3" else "wav"
            val destAudio = File(somniaStorage.audioDir, "${latestStory.id}_${voiceId}${stamp}.$ext")
            val isFemale = voiceId.contains("mom") || voiceId.contains("grandma") ||
                voiceProfile?.nameFa?.contains("مامان") == true ||
                voiceProfile?.nameFa?.contains("مادر") == true

            val audioRes = cloudGenerator.generateStoryAudioResult(
                TtsRequest(
                    storyText = latestStory.text,
                    language = latestStory.language,
                    voiceSampleFile = sampleFile,
                    refText = activeRefText,
                    destAudioFile = destAudio,
                    isFemaleVoice = isFemale,
                    engine = engine,
                    geminiApiKey = _state.value.geminiApiKey,
                    geminiVoiceId = voiceProfile?.geminiVoiceId ?: "",
                    raaviServerUrl = _state.value.raaviServerUrl,
                    raaviTimeoutSeconds = _state.value.raaviTimeoutSeconds,
                    localCillaEngine = localCillaEngine,
                    cancellationToken = cancellationToken,
                    onProgress = { completed, total ->
                        _state.update { cur ->
                            cur.copy(
                                generationProgressByStory = cur.generationProgressByStory +
                                    (storyId to GenerationProgress(completed = completed, total = total, isCover = false))
                            )
                        }
                    }
                )
            )
            if (cancellationToken?.isCancelled == true) return Result.failure(IllegalStateException("Cancelled"))
            if (audioRes.isSuccess) {
                anySuccess = true
                if (forceRegenerate && existingPath != null && existingPath != destAudio.absolutePath) {
                    runCatching { File(existingPath).delete() }
                }
                updateStoryById(storyId) { s ->
                    val updatedMap = s.audioPathsByVoice + (voiceId to destAudio.absolutePath)
                    val updatedEnabled = if (voiceId in s.enabledVoiceIds) {
                        s.enabledVoiceIds
                    } else {
                        s.enabledVoiceIds + voiceId
                    }
                    s.copy(
                        enabledVoiceIds = updatedEnabled,
                        audioPathsByVoice = updatedMap,
                        isAudioReady = true
                    )
                }
            } else {
                lastError = audioRes.exceptionOrNull() ?: lastError
            }
        }
        return if (anySuccess) Result.success(Unit)
        else Result.failure(lastError ?: IllegalStateException("TTS synthesis failed"))
    }

    private suspend fun generateSceneCoversInternal(
        somniaStorage: SomniaStorage,
        storyId: String,
        forceRegenerate: Boolean,
        variationSeed: Int,
        engine: CoverEngine = _state.value.selectedCoverEngine
    ): Result<Int> {
        val story = _state.value.stories.find { it.id == storyId }
            ?: return Result.failure(IllegalArgumentException("Story not found"))
        val scenesToProcess = if (!forceRegenerate && story.scenes.isNotEmpty()) {
            story.scenes
        } else {
            buildStoryScenes(story.title, story.text, story.illustration.motif).also { rebuilt ->
                updateStoryById(storyId) { s -> s.copy(scenes = rebuilt) }
            }
        }
        val stamp = if (forceRegenerate) "_v$variationSeed" else ""
        val allExist = !forceRegenerate && scenesToProcess.all { sc ->
            val p = sc.localImagePath
            p != null && File(p).exists() && File(p).length() > 512L
        }
        if (allExist) return Result.success(scenesToProcess.size)

        val destFiles = scenesToProcess.map { scene ->
            File(somniaStorage.coversDir, "cover_${story.id}_s${scene.index}$stamp.jpg")
        }
        val coverRes = cloudGenerator.generateAllSceneCoversResult(
            CoverArtRequest(
                scenes = scenesToProcess,
                destFiles = destFiles,
                baseMotif = story.illustration.motif,
                variationSeed = variationSeed,
                engine = engine,
                storyTitle = story.title,
                storyText = story.text,
                geminiApiKey = _state.value.geminiApiKey,
                cloudflareAccountId = _state.value.cloudflareAccountId,
                cloudflareApiToken = _state.value.cloudflareApiToken,
                onProgress = { completed, total ->
                    _state.update { cur ->
                        cur.copy(
                            generationProgressByStory = cur.generationProgressByStory +
                                (storyId to GenerationProgress(completed = completed, total = total, isCover = true))
                        )
                    }
                }
            )
        )
        val successCount = coverRes.getOrNull()?.count ?: 0
        if (successCount > 0) {
            updateStoryById(storyId) { s ->
                val baseScenes = if (s.scenes.size == scenesToProcess.size) s.scenes else scenesToProcess
                val updatedScenes = baseScenes.mapIndexed { idx, sc ->
                    val destFile = destFiles.getOrNull(idx)
                    if (destFile != null && destFile.exists() && destFile.length() > 512L) {
                        sc.copy(localImagePath = destFile.absolutePath)
                    } else {
                        sc
                    }
                }
                val firstCover = updatedScenes.firstOrNull()?.localImagePath ?: s.illustration.localImagePath
                s.copy(
                    illustration = s.illustration.copy(localImagePath = firstCover),
                    scenes = updatedScenes
                )
            }
            return Result.success(successCount)
        }
        return Result.failure(coverRes.exceptionOrNull() ?: IllegalStateException("Cover generation failed"))
    }

    private fun updateStoryById(storyId: String, transform: (Story) -> Story) {
        updateAndPersist { current ->
            current.copy(
                stories = current.stories.map { s -> if (s.id == storyId) transform(s) else s }
            )
        }
    }

    fun addPlaylist(title: String, storyIds: List<String>, defaultVoiceId: String) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty() || storyIds.isEmpty()) return
        val storiesById = _state.value.stories.associateBy { it.id }
        val entries = storyIds.mapNotNull { id ->
            val st = storiesById[id] ?: return@mapNotNull null
            val vId = if (defaultVoiceId in st.enabledVoiceIds) defaultVoiceId else st.defaultVoiceId
            PlaylistEntry(storyId = id, voiceId = vId)
        }
        if (entries.isEmpty()) return
        val newPlaylist = Playlist(
            id = "playlist_${System.currentTimeMillis()}",
            titleFa = cleanTitle,
            titleEn = cleanTitle,
            entries = entries
        )
        updateAndPersist { current ->
            current.copy(
                playlists = listOf(newPlaylist) + current.playlists,
                isNewPlaylistOpen = false
            )
        }
    }

    fun deletePlaylist(playlistId: String) {
        updateAndPersist { current ->
            if (current.playlists.size <= 1) return@updateAndPersist current
            val remaining = current.playlists.filterNot { it.id == playlistId }
            if (remaining.isEmpty()) return@updateAndPersist current
            current.copy(
                playlists = remaining,
                activePlaylistId = if (current.activePlaylistId == playlistId) null else current.activePlaylistId
            )
        }
    }

    // -------------------------------------------------------------------------
    // Google Account, Drive Backup/Restore & Family Sharing
    // -------------------------------------------------------------------------

    fun openAccountSheet(open: Boolean) {
        _state.update { it.copy(isAccountSheetOpen = open) }
    }

    fun openShareStory(story: Story?) {
        _state.update { it.copy(sharingStory = story) }
    }

    fun openShareVoice(voice: VoiceProfile?) {
        _state.update { it.copy(sharingVoice = voice) }
    }

    fun dismissDriveConflict() {
        _state.update { it.copy(driveConflictPrompt = null) }
    }

    fun handleGoogleSignInResult(data: Intent?) {
        val auth = googleAuthManager ?: return
        val res = auth.handleSignInResult(data)
        val isFa = _state.value.uiLanguage == StoryLanguage.FA
        res.onSuccess { account ->
            _state.update {
                it.copy(
                    signedInAccount = account,
                    lastGenerationMessage = if (isFa) {
                        "با حساب ${account.email} وارد شدید."
                    } else {
                        "Signed in as ${account.email}."
                    }
                )
            }
            checkDriveSyncSilently()
        }.onFailure { err ->
            _state.update {
                it.copy(
                    lastGenerationMessage = err.message ?: if (isFa) "ورود به حساب گوگل ناموفق بود." else "Google Sign-In failed."
                )
            }
        }
    }

    fun signOutGoogle() {
        val auth = googleAuthManager ?: return
        debouncedSyncJob?.cancel()
        viewModelScope.launch {
            auth.signOut()
            updateAndPersist(triggerCloudSync = false) {
                it.copy(
                    signedInAccount = null,
                    driveBackupEnabled = false,
                    hasPendingCloudSync = false,
                    driveSyncState = DriveSyncState.IDLE,
                    driveSyncProgress = null,
                    driveConflictPrompt = null
                )
            }
        }
    }

    fun setDriveBackupEnabled(enabled: Boolean) {
        updateAndPersist(triggerCloudSync = false) {
            it.copy(
                driveBackupEnabled = enabled,
                hasPendingCloudSync = if (enabled) it.hasPendingCloudSync else false,
                driveSyncState = if (enabled) it.driveSyncState else DriveSyncState.IDLE
            )
        }
        if (enabled && _state.value.signedInAccount != null) {
            checkDriveSyncSilently(backupIfEmpty = true)
        }
    }

    fun setIncludeApiKeysInBackup(include: Boolean) {
        updateAndPersist { it.copy(includeApiKeysInBackup = include) }
    }

    fun syncToDriveNow() {
        viewModelScope.launch {
            performDriveBackup(showUserMessage = true)
        }
    }

    fun checkDriveForRestore() {
        viewModelScope.launch {
            val auth = googleAuthManager ?: return@launch
            val engine = driveBackupEngine ?: return@launch
            val somniaStorage = storage ?: return@launch
            val isFa = _state.value.uiLanguage == StoryLanguage.FA
            if (!isNetworkAvailableProvider()) {
                _state.update {
                    it.copy(
                        lastGenerationMessage = if (isFa) "اتصال اینترنت برقرار نیست." else "No internet connection."
                    )
                }
                return@launch
            }
            _state.update { it.copy(driveSyncState = DriveSyncState.CHECKING) }
            val tokenRes = auth.getAccessToken(includeDriveFileScope = true)
            val token = tokenRes.getOrElse { err ->
                _state.update {
                    it.copy(
                        driveSyncState = DriveSyncState.ERROR,
                        lastGenerationMessage = err.message
                    )
                }
                return@launch
            }
            val rawState = somniaStorage.exportStateJson()
            val checkRes = engine.checkRemoteStatus(
                accessToken = token,
                filesDir = somniaStorage.filesDir,
                rawStateJson = rawState,
                includeApiKeys = _state.value.includeApiKeysInBackup
            )
            checkRes.onSuccess { check ->
                _state.update { it.copy(driveSyncState = DriveSyncState.IDLE) }
                when (check.status) {
                    RemoteCheckResult.NO_REMOTE_BACKUP -> {
                        _state.update {
                            it.copy(
                                lastGenerationMessage = if (isFa) "هنوز پشتیبانی در Google Drive ذخیره نشده است." else "No backup found in Google Drive yet."
                            )
                        }
                    }
                    RemoteCheckResult.IN_SYNC -> {
                        _state.update {
                            it.copy(
                                lastGenerationMessage = if (isFa) "همه داده‌ها با Google Drive همگام هستند." else "Everything is already in sync with Google Drive."
                            )
                        }
                    }
                    RemoteCheckResult.DIFFERS -> {
                        _state.update { it.copy(driveConflictPrompt = check.conflictPrompt) }
                    }
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        driveSyncState = DriveSyncState.ERROR,
                        lastGenerationMessage = err.message
                    )
                }
            }
        }
    }

    private fun checkDriveSyncSilently(backupIfEmpty: Boolean = false) {
        viewModelScope.launch {
            val auth = googleAuthManager ?: return@launch
            val engine = driveBackupEngine ?: return@launch
            val somniaStorage = storage ?: return@launch
            if (!isNetworkAvailableProvider()) {
                if (backupIfEmpty) {
                    updateAndPersist(triggerCloudSync = false) {
                        it.copy(hasPendingCloudSync = true, driveSyncState = DriveSyncState.PENDING_OFFLINE)
                    }
                }
                return@launch
            }
            _state.update { it.copy(driveSyncState = DriveSyncState.CHECKING) }
            val token = auth.getAccessToken(includeDriveFileScope = true).getOrNull()
            if (token == null) {
                _state.update { it.copy(driveSyncState = DriveSyncState.IDLE) }
                return@launch
            }
            val rawState = somniaStorage.exportStateJson()
            val checkRes = engine.checkRemoteStatus(
                accessToken = token,
                filesDir = somniaStorage.filesDir,
                rawStateJson = rawState,
                includeApiKeys = _state.value.includeApiKeysInBackup
            )
            checkRes.onSuccess { check ->
                _state.update { it.copy(driveSyncState = DriveSyncState.IDLE) }
                when (check.status) {
                    RemoteCheckResult.IN_SYNC -> {
                        // Everything is in sync: do not show any prompt
                        updateAndPersist(triggerCloudSync = false) {
                            it.copy(hasPendingCloudSync = false)
                        }
                    }
                    RemoteCheckResult.DIFFERS -> {
                        _state.update { it.copy(driveConflictPrompt = check.conflictPrompt) }
                    }
                    RemoteCheckResult.NO_REMOTE_BACKUP -> {
                        if (backupIfEmpty || _state.value.driveBackupEnabled) {
                            performDriveBackup(showUserMessage = false)
                        }
                    }
                }
            }.onFailure {
                _state.update { it.copy(driveSyncState = DriveSyncState.IDLE) }
            }
        }
    }

    private suspend fun performDriveBackup(showUserMessage: Boolean) {
        val auth = googleAuthManager ?: return
        val engine = driveBackupEngine ?: return
        val somniaStorage = storage ?: return
        val isFa = _state.value.uiLanguage == StoryLanguage.FA

        if (!isNetworkAvailableProvider()) {
            updateAndPersist(triggerCloudSync = false) {
                it.copy(
                    hasPendingCloudSync = true,
                    driveSyncState = DriveSyncState.PENDING_OFFLINE,
                    lastGenerationMessage = if (showUserMessage) {
                        if (isFa) "اینترنت در دسترس نیست؛ تغییرات پس از اتصال خودکار همگام می‌شوند."
                        else "Offline — changes are saved locally and will sync automatically when online."
                    } else it.lastGenerationMessage
                )
            }
            return
        }

        _state.update {
            it.copy(
                driveSyncState = DriveSyncState.SYNCING,
                driveSyncProgress = DriveSyncProgress(0, 1, if (isFa) "آماده‌سازی..." else "Preparing...")
            )
        }
        val tokenRes = auth.getAccessToken(includeDriveFileScope = true)
        val token = tokenRes.getOrElse { err ->
            updateAndPersist(triggerCloudSync = false) {
                it.copy(
                    hasPendingCloudSync = true,
                    driveSyncState = DriveSyncState.ERROR,
                    driveSyncProgress = null,
                    lastGenerationMessage = if (showUserMessage) err.message else it.lastGenerationMessage
                )
            }
            return
        }

        somniaStorage.persistSnapshot(_state.value.toSnapshot())
        val rawState = somniaStorage.exportStateJson()
        val result = engine.backupToDrive(
            accessToken = token,
            filesDir = somniaStorage.filesDir,
            rawStateJson = rawState,
            includeApiKeys = _state.value.includeApiKeysInBackup,
            onProgress = { prog ->
                _state.update { it.copy(driveSyncProgress = prog) }
            }
        )
        result.onSuccess {
            val now = System.currentTimeMillis()
            updateAndPersist(triggerCloudSync = false) {
                it.copy(
                    hasPendingCloudSync = false,
                    lastDriveSyncAtMs = now,
                    driveSyncState = DriveSyncState.IDLE,
                    driveSyncProgress = null,
                    lastGenerationMessage = if (showUserMessage) {
                        if (isFa) "پشتیبان‌گیری در Google Drive با موفقیت انجام شد."
                        else "Google Drive backup complete."
                    } else it.lastGenerationMessage
                )
            }
        }.onFailure { err ->
            val offlineLike = !isNetworkAvailableProvider()
            updateAndPersist(triggerCloudSync = false) {
                it.copy(
                    hasPendingCloudSync = true,
                    driveSyncState = if (offlineLike) DriveSyncState.PENDING_OFFLINE else DriveSyncState.ERROR,
                    driveSyncProgress = null,
                    lastGenerationMessage = if (showUserMessage) {
                        err.message ?: if (isFa) "خطا در پشتیبان‌گیری Drive" else "Drive backup failed"
                    } else it.lastGenerationMessage
                )
            }
        }
    }

    fun resolveDriveConflict(mode: DriveRestoreMode) {
        val auth = googleAuthManager ?: return
        val engine = driveBackupEngine ?: return
        val somniaStorage = storage ?: return
        val isFa = _state.value.uiLanguage == StoryLanguage.FA
        _state.update {
            it.copy(
                driveConflictPrompt = null,
                driveSyncState = DriveSyncState.RESTORING,
                driveSyncProgress = DriveSyncProgress(0, 1, if (isFa) "دریافت از Drive..." else "Restoring...")
            )
        }
        viewModelScope.launch {
            val tokenRes = auth.getAccessToken(includeDriveFileScope = true)
            val token = tokenRes.getOrElse { err ->
                _state.update {
                    it.copy(
                        driveSyncState = DriveSyncState.ERROR,
                        driveSyncProgress = null,
                        lastGenerationMessage = err.message
                    )
                }
                return@launch
            }
            val localRaw = somniaStorage.exportStateJson()
            val res = engine.restoreFromDrive(
                accessToken = token,
                filesDir = somniaStorage.filesDir,
                localStateJson = localRaw,
                mode = mode,
                onProgress = { prog ->
                    _state.update { it.copy(driveSyncProgress = prog) }
                }
            )
            res.onSuccess { restored ->
                isSuppressingAutoSync = true
                try {
                    val reloadedSnapshot = somniaStorage.importStateJson(
                        rawJson = restored.mergedStateJson,
                        builtInStoryTextProvider = ::builtInStoryDefaultText
                    )
                    if (reloadedSnapshot != null) {
                        val reloaded = reloadedSnapshot.toUiState(SomniaUiState())
                        val account = _state.value.signedInAccount
                        val backupOn = _state.value.driveBackupEnabled
                        val mergedUi = reloaded.copy(
                            signedInAccount = account,
                            driveBackupEnabled = backupOn,
                            hasPendingCloudSync = (mode == DriveRestoreMode.MERGE),
                            lastDriveSyncAtMs = System.currentTimeMillis(),
                            driveSyncState = DriveSyncState.IDLE,
                            driveSyncProgress = null,
                            cillaModelStatus = localCillaEngine?.inspectStatus() ?: reloaded.cillaModelStatus,
                            lastGenerationMessage = if (isFa) {
                                if (mode == DriveRestoreMode.MERGE) "داده‌های Google Drive با گوشی ادغام شد."
                                else "داده‌های گوشی با پشتیبان Google Drive جایگزین شد."
                            } else {
                                if (mode == DriveRestoreMode.MERGE) "Merged Google Drive backup with local data."
                                else "Restored local data from Google Drive."
                            }
                        )
                        _state.value = mergedUi
                        somniaStorage.persistSnapshot(mergedUi.toSnapshot())
                    }
                } finally {
                    isSuppressingAutoSync = false
                }
                if (mode == DriveRestoreMode.MERGE && _state.value.driveBackupEnabled) {
                    scheduleAutoDriveBackup()
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        driveSyncState = DriveSyncState.ERROR,
                        driveSyncProgress = null,
                        lastGenerationMessage = err.message ?: if (isFa) "بازیابی از Drive ناموفق بود." else "Drive restore failed."
                    )
                }
            }
        }
    }

    fun exportVoiceForShare(
        voice: VoiceProfile,
        onReady: (ShareBundleResult) -> Unit
    ) {
        val mgr = shareManager ?: return
        val somniaStorage = storage ?: return
        val isFa = _state.value.uiLanguage == StoryLanguage.FA
        _state.update { it.copy(sharingVoice = null) }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching { mgr.exportVoiceBundle(voice, somniaStorage.sharedCacheDir) }
            }
            res.onSuccess { onReady(it) }.onFailure { err ->
                _state.update {
                    it.copy(
                        lastGenerationMessage = err.message ?: if (isFa) "خطا در آماده‌سازی فایل صدا" else "Failed to export voice bundle"
                    )
                }
            }
        }
    }

    fun exportStoryForShare(
        story: Story,
        chosenVoices: List<VoiceProfile>,
        onReady: (ShareBundleResult) -> Unit
    ) {
        val mgr = shareManager ?: return
        val somniaStorage = storage ?: return
        val isFa = _state.value.uiLanguage == StoryLanguage.FA
        _state.update { it.copy(sharingStory = null) }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching { mgr.exportStoryBundle(story, chosenVoices, somniaStorage.sharedCacheDir) }
            }
            res.onSuccess { onReady(it) }.onFailure { err ->
                _state.update {
                    it.copy(
                        lastGenerationMessage = err.message ?: if (isFa) "خطا در آماده‌سازی فایل قصه" else "Failed to export story bundle"
                    )
                }
            }
        }
    }

    fun shareBundleViaDriveLink(
        bundleResult: ShareBundleResult,
        onShareLinkReady: (String) -> Unit
    ) {
        val auth = googleAuthManager ?: return
        val engine = driveBackupEngine ?: return
        val isFa = _state.value.uiLanguage == StoryLanguage.FA
        if (_state.value.signedInAccount == null) {
            _state.update {
                it.copy(
                    isAccountSheetOpen = true,
                    lastGenerationMessage = if (isFa) "برای ارسال لینک Google Drive ابتدا وارد حساب گوگل شوید." else "Sign in with Google first to share via Drive link."
                )
            }
            return
        }
        viewModelScope.launch {
            _state.update {
                it.copy(
                    driveSyncState = DriveSyncState.SYNCING,
                    lastGenerationMessage = if (isFa) "در حال بارگذاری فایل در Google Drive..." else "Uploading bundle to Google Drive..."
                )
            }
            val tokenRes = auth.getAccessToken(includeDriveFileScope = true)
            val token = tokenRes.getOrElse { err ->
                _state.update { it.copy(driveSyncState = DriveSyncState.IDLE, lastGenerationMessage = err.message) }
                return@launch
            }
            val linkRes = engine.uploadShareableBundle(token, bundleResult.file)
            linkRes.onSuccess { url ->
                _state.update { it.copy(driveSyncState = DriveSyncState.IDLE, lastGenerationMessage = null) }
                onShareLinkReady(url)
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        driveSyncState = DriveSyncState.IDLE,
                        lastGenerationMessage = err.message ?: if (isFa) "خطا در بارگذاری لینک Drive" else "Drive link upload failed"
                    )
                }
            }
        }
    }

    fun stageIncomingBundleForConfirmation(context: Context, uri: Uri) {
        if (!uri.scheme.equals("content", ignoreCase = true)) return
        val mgr = shareManager ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching { mgr.peekBundleFromUri(context, uri) }
            }
            res.onSuccess { preview ->
                _state.update { it.copy(pendingIncomingBundle = preview) }
            }.onFailure { err ->
                val isFa = _state.value.uiLanguage == StoryLanguage.FA
                _state.update {
                    it.copy(
                        lastGenerationMessage = err.message ?: if (isFa) {
                            "فایل اشتراکی معتبر نیست."
                        } else {
                            "Invalid shared Somnia bundle."
                        }
                    )
                }
            }
        }
    }

    fun dismissPendingBundleImport() {
        _state.update { it.copy(pendingIncomingBundle = null) }
    }

    fun confirmPendingBundleImport(context: Context) {
        val pending = _state.value.pendingIncomingBundle ?: return
        _state.update { it.copy(pendingIncomingBundle = null) }
        importSharedBundleFromUri(context, pending.uri)
    }

    fun importSharedBundleFromUri(context: Context, uri: Uri) {
        val mgr = shareManager ?: return
        val somniaStorage = storage ?: return
        val isFa = _state.value.uiLanguage == StoryLanguage.FA
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    mgr.importBundleFromUri(
                        context = context,
                        uri = uri,
                        targetFilesDir = somniaStorage.filesDir,
                        existingVoiceIds = _state.value.voices.map { it.id }.toSet(),
                        existingStoryIds = _state.value.stories.map { it.id }.toSet()
                    )
                }
            }
            res.onSuccess { imported ->
                updateAndPersist { current ->
                    val mergedVoices = current.voices + imported.importedVoices.filter { nv ->
                        current.voices.none { it.id == nv.id }
                    }
                    val mergedStories = if (imported.importedStory != null) {
                        listOf(imported.importedStory) + current.stories
                    } else {
                        current.stories
                    }
                    current.copy(
                        voices = mergedVoices,
                        stories = mergedStories,
                        activeStoryId = imported.importedStory?.id ?: current.activeStoryId,
                        isAccountSheetOpen = false,
                        lastGenerationMessage = if (isFa) imported.summaryFa else imported.summaryEn
                    )
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        lastGenerationMessage = err.message ?: if (isFa) "فایل انتخاب‌شده معتبر نیست." else "Invalid shared Somnia file."
                    )
                }
            }
        }
    }
}

private fun initialVoices(): List<VoiceProfile> = listOf(
    VoiceProfile(
        id = "voice_dad",
        nameFa = "صدای بابا",
        nameEn = "Dad's Voice",
        sampleSeconds = 12,
        isReady = true
    ),
    VoiceProfile(
        id = "voice_mom",
        nameFa = "صدای مامان",
        nameEn = "Mom's Voice",
        sampleSeconds = 11,
        isReady = true
    ),
    VoiceProfile(
        id = "voice_grandma",
        nameFa = "صدای مادربزرگ",
        nameEn = "Grandma's Voice",
        sampleSeconds = 10,
        isReady = false
    )
)

private fun createInitialStory(
    id: String,
    title: String,
    text: String,
    language: StoryLanguage,
    durationMinutes: Int,
    enabledVoiceIds: List<String>,
    isAudioReady: Boolean,
    motif: IllustrationMotif
): Story {
    val scenes = buildStoryScenes(title, text, motif)
    return Story(
        id = id,
        title = title,
        text = text,
        language = language,
        durationMinutes = durationMinutes,
        enabledVoiceIds = enabledVoiceIds,
        isAudioReady = isAudioReady,
        illustration = StoryIllustration(
            prompt = scenes.first().prompt,
            motif = motif
        ),
        scenes = scenes
    )
}

fun builtInStoryDefaultText(storyId: String): String? = when (storyId) {
    "story_bunny" -> PersianVocalizer.vocalizeWithGooglePhoneticsAndLexicon(
        "یکی بود، یکی نبود، زیر گنبد کبود، در جنگلی سبز و آرام خرگوش کوچولویی به اسم پنبه زندگی می‌کرد. پنبه گوش‌های دراز و نرم داشت و هر روز عصر وقتی خورشید پشت تپه‌های مخملی غروب می‌کرد، کنار جویبار می‌نشست و به صدای آرام آب گوش می‌داد.\n" +
            "یک شب که آسمان پر از ستاره‌های درخشان شده بود، پنبه دید یک ستاره‌ی نقره‌ای بالای درخت بلوط کهنسال چشمک می‌زند. او با کنجکاوی و شادی از تپه‌ی خزه‌پوش بالا رفت تا به ستاره نزدیک‌تر شود و نور گرم و مهربانش را از نزدیک ببیند.\n" +
            "ناگهان از لابه‌لای شاخه‌های تاریک، صدای خش‌خش نرمی آمد و چند کرم شب‌تاب طلایی دور پنبه شروع به رقصیدن کردند. کرم‌های شب‌تاب راه لانه را مثل فانوس‌های کوچک برایش روشن کردند و گفتند که ستاره‌ی نقره‌ای هر شب مراقب خواب همه‌ی بچه‌های جنگل است.\n" +
            "پنبه با دلی آرام به لانه‌ی گرم و نرمش برگشت و پتوی برگی‌اش را روی خودش کشید. او آرزوهای قشنگش را آهسته در گوش نسیم شبانه زمزمه کرد، چشم‌هایش را بست و با لبخندی شیرین به خوابی عمیق و آرام فرو رفت."
    )

    "story_bear" -> PersianVocalizer.vocalizeWithGooglePhoneticsAndLexicon(
        "در دامنه‌ی کوهستان برفی، خرس قهوه‌ای کوچکی به اسم فندق در کلبه‌ی چوبی و گرمش زندگی می‌کرد. هر شب وقتی مادرش چراغ نفتی را کم‌نور می‌کرد، فندق شال‌گردن پشمی‌اش را دور گردنش می‌پیچید و از پشت پنجره به ماه گرد و طلایی نگاه می‌کرد.\n" +
            "امشب یک ابر پنبه‌ای و سفید درست جلوی پنجره‌ی اتاق فندق پایین آمد و آرام ایستاد. فندق با خوشحالی روی ابر نرم پرید و ابر مثل یک قایق آرام در دریای سرمه‌ای آسمان به سمت ماه حرکت کرد.\n" +
            "در میانه‌ی راه، ستاره‌های کوچک دور ابر جمع شدند و با صدای بلورین و آرام برای فندق قصه گفتند. نسیم شبانه بوی کاج و عسل می‌داد و تمام آسمان پر از نور ملایم و طلایی شده بود.\n" +
            "وقتی ابر دوباره فندق را به تخت‌خواب گرمش برگرداند، پلک‌های خرس کوچولو سنگین شده بود. او خمیازه‌ی نرمی کشید، سرش را روی بالش پر گذاشت و تا صبح خواب سفرهای قشنگ به آسمان را دید."
    )

    "story_lullaby" -> PersianVocalizer.vocalizeWithGooglePhoneticsAndLexicon(
        "وقتی چراغ‌های خانه‌ها یکی‌یکی خاموش می‌شوند و سکوت شیرین شب همه‌جا را پر می‌کند، جنگل قدیمی بیدار می‌شود تا لالایی شبانه‌اش را بخواند. برگ‌های درخت بید با وزش نسیم خنک به هم می‌خورند و آهنگی ملایم و آرام می‌سازند.\n" +
            "بر فراز بلندترین شاخه‌ی درخت بید، جغد دانا و مهربانی با پرهای نقره‌ای نشسته است. او فانوس کوچکش را روشن می‌کند تا هیچ پرنده و سنجاب کوچولویی از تاریکی شب نترسد.\n" +
            "جغد مهربان آرام‌ترین لالایی جنگل را آغاز می‌کند؛ صدایی گرم و دل‌نشین که از میان درختان می‌گذرد و به اتاق همه‌ی بچه‌ها می‌رسد. با هر نت از این لالایی، گل‌های شب‌بو عطر خوشی در هوا پخش می‌کنند و ستاره‌ها نورشان را ملایم‌تر می‌کنند.\n" +
            "حالا دیگر تمام جوجه‌ها و سنجاب‌های جنگل در لانه‌هایشان چشم‌هایشان را بسته‌اند. وقت خواب است عزیزم؛ چشم‌های قشنگت را ببند و بگذار لالایی شبانه تو را به دنیای رویاهای شیرین ببرد."
    )

    "story_cotton_en" ->
        "Once upon a time, in a quiet emerald forest surrounded by misty hills, there lived a little white bunny named Cotton. Every evening when the golden sun dipped below the horizon, the forest grew peaceful and still.\n" +
            "One starry night, Cotton hopped along the soft mossy path to visit the old willow tree by the silver brook. Along the way, friendly golden fireflies drifted out from the ferns, lighting up the twilight like tiny floating lanterns.\n" +
            "Near the hollow of the willow tree, a gentle breeze rustled the leaves in a soft, rhythmic hush. Wise Old Owl looked down with a warm smile and told Cotton that the crescent moon was watching over every cozy burrow tonight.\n" +
            "Feeling safe and sleepy, Cotton returned to his warm nest of soft clover andautumn leaves. He curled his fluffy paws under his chin, closed his eyes, and drifted into the sweetest bedtime dreams."

    else -> null
}

private fun initialStories(): List<Story> {
    val allVoices = listOf("voice_dad", "voice_mom", "voice_grandma")
    return listOf(
        createInitialStory(
            id = "story_bunny",
            title = "خرگوش کوچولو و ستاره نقره‌ای",
            text = builtInStoryDefaultText("story_bunny")!!,
            language = StoryLanguage.FA,
            durationMinutes = 15,
            enabledVoiceIds = allVoices,
            isAudioReady = true,
            motif = IllustrationMotif.SLEEPING_FOX
        ),
        createInitialStory(
            id = "story_bear",
            title = "سفر خرس خواب‌آلود به ماه",
            text = builtInStoryDefaultText("story_bear")!!,
            language = StoryLanguage.FA,
            durationMinutes = 20,
            enabledVoiceIds = listOf("voice_mom", "voice_dad"),
            isAudioReady = true,
            motif = IllustrationMotif.MOON_BEAR
        ),
        createInitialStory(
            id = "story_lullaby",
            title = "افسانه لالایی شبانه",
            text = builtInStoryDefaultText("story_lullaby")!!,
            language = StoryLanguage.FA,
            durationMinutes = 12,
            enabledVoiceIds = allVoices,
            isAudioReady = false,
            motif = IllustrationMotif.STARLIGHT_OWL
        ),
        createInitialStory(
            id = "story_cotton_en",
            title = "Cotton and the Quiet Forest",
            text = builtInStoryDefaultText("story_cotton_en")!!,
            language = StoryLanguage.EN,
            durationMinutes = 10,
            enabledVoiceIds = allVoices,
            isAudioReady = true,
            motif = IllustrationMotif.SILVER_BUNNY
        )
    )
}

private fun initialPlaylists(): List<Playlist> = listOf(
    Playlist(
        id = "playlist_bedtime",
        titleFa = "لالایی‌های امشب",
        titleEn = "Tonight's Bedtime",
        entries = listOf(
            PlaylistEntry(storyId = "story_bunny", voiceId = "voice_dad"),
            PlaylistEntry(storyId = "story_bear", voiceId = "voice_mom"),
            PlaylistEntry(storyId = "story_cotton_en", voiceId = "voice_dad")
        )
    ),
    Playlist(
        id = "playlist_short",
        titleFa = "قصه‌های کوتاه خواب",
        titleEn = "Short Nap Stories",
        entries = listOf(
            PlaylistEntry(storyId = "story_lullaby", voiceId = "voice_dad"),
            PlaylistEntry(storyId = "story_cotton_en", voiceId = "voice_mom")
        )
    )
)

private fun SomniaUiState.toSnapshot(): SomniaSnapshot = SomniaSnapshot(
    settings = AppSettings(
        uiLanguage = uiLanguage,
        themeModeName = themeMode.name,
        activeStoryId = activeStoryId,
        activeVoiceId = activeVoiceId,
        selectedVoiceEngine = selectedVoiceEngine,
        selectedCoverEngine = selectedCoverEngine,
        geminiApiKey = geminiApiKey,
        raaviServerUrl = raaviServerUrl,
        raaviTimeoutSeconds = raaviTimeoutSeconds,
        cillaModelBundleUrl = cillaModelBundleUrl,
        cloudflareAccountId = cloudflareAccountId,
        cloudflareApiToken = cloudflareApiToken,
        driveBackupEnabled = driveBackupEnabled,
        includeApiKeysInBackup = includeApiKeysInBackup,
        hasPendingCloudSync = hasPendingCloudSync,
        lastDriveSyncAtMs = lastDriveSyncAtMs
    ),
    voices = voices,
    stories = stories,
    playlists = playlists
)

private fun SomniaSnapshot.toUiState(defaultState: SomniaUiState = SomniaUiState()): SomniaUiState {
    val resolvedTheme = runCatching { ThemeMode.valueOf(settings.themeModeName) }
        .getOrDefault(ThemeMode.DARK)
    return defaultState.copy(
        uiLanguage = settings.uiLanguage,
        themeMode = resolvedTheme,
        voices = voices.ifEmpty { defaultState.voices },
        stories = stories.ifEmpty { defaultState.stories },
        playlists = playlists.ifEmpty { defaultState.playlists },
        activeStoryId = settings.activeStoryId.ifBlank { defaultState.activeStoryId },
        activeVoiceId = settings.activeVoiceId.ifBlank { defaultState.activeVoiceId },
        selectedVoiceEngine = settings.selectedVoiceEngine,
        selectedCoverEngine = settings.selectedCoverEngine,
        geminiApiKey = settings.geminiApiKey,
        raaviServerUrl = settings.raaviServerUrl,
        raaviTimeoutSeconds = settings.raaviTimeoutSeconds,
        cillaModelBundleUrl = settings.cillaModelBundleUrl,
        cloudflareAccountId = settings.cloudflareAccountId,
        cloudflareApiToken = settings.cloudflareApiToken,
        driveBackupEnabled = settings.driveBackupEnabled,
        includeApiKeysInBackup = settings.includeApiKeysInBackup,
        hasPendingCloudSync = settings.hasPendingCloudSync,
        lastDriveSyncAtMs = settings.lastDriveSyncAtMs
    )
}
