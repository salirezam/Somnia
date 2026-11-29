package com.salirezam.somnia.ui.playlists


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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaylistsScreen(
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
internal fun NewPlaylistSheet(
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

