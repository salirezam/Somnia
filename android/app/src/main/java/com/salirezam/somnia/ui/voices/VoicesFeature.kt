package com.salirezam.somnia.ui.voices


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
internal fun VoicesScreen(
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
internal fun VoicePickerSheet(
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
internal fun RecordVoiceSheet(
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

