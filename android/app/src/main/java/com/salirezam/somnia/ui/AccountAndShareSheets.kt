package com.salirezam.somnia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.salirezam.somnia.model.DriveConflictPrompt
import com.salirezam.somnia.model.DriveRestoreMode
import com.salirezam.somnia.model.DriveSyncProgress
import com.salirezam.somnia.model.DriveSyncState
import com.salirezam.somnia.model.GoogleAccountInfo
import com.salirezam.somnia.model.Story
import com.salirezam.somnia.model.StoryLanguage
import com.salirezam.somnia.model.VoiceProfile
import com.salirezam.somnia.model.toLocalizedDigits
import com.salirezam.somnia.ui.theme.LocalSomniaColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AccountAndBackupSheetContent(
    uiLanguage: StoryLanguage,
    account: GoogleAccountInfo?,
    driveBackupEnabled: Boolean,
    includeApiKeysInBackup: Boolean,
    hasPendingCloudSync: Boolean,
    lastDriveSyncAtMs: Long,
    syncState: DriveSyncState,
    syncProgress: DriveSyncProgress?,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onToggleDriveBackup: (Boolean) -> Unit,
    onToggleIncludeApiKeys: (Boolean) -> Unit,
    onSyncNowClick: () -> Unit,
    onCheckRestoreClick: () -> Unit,
    onImportBundleClick: () -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalSomniaColors.current
    val isFa = uiLanguage == StoryLanguage.FA
    val isBusy = syncState == DriveSyncState.SYNCING ||
        syncState == DriveSyncState.RESTORING ||
        syncState == DriveSyncState.CHECKING

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Text(
            text = if (isFa) "حساب گوگل، پشتیبان‌گیری و اشتراک‌گذاری" else "Google Account, Backup & Sharing",
            style = MaterialTheme.typography.titleLarge,
            color = colors.textPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (isFa) {
                "ورود به حساب گوگل کاملاً اختیاری است. با فعال کردن پشتیبان‌گیری Google Drive، تمام قصه‌ها، صداهای ضبط‌شده و تصاویر شما ذخیره می‌شوند و در صورت نبود اینترنت، تغییرات پس از اتصال مجدد به‌طور خودکار همگام می‌شوند."
            } else {
                "Signing in with Google is completely optional. With Google Drive backup enabled, all stories, voices, audio, and illustrations stay backed up — offline edits sync automatically once internet returns."
            },
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
            color = colors.textSecondary
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Account Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.background.copy(alpha = 0.6f))
                .border(1.dp, colors.divider, RoundedCornerShape(16.dp))
                .padding(14.dp)
        ) {
            if (account == null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(colors.accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Person,
                                contentDescription = null,
                                tint = colors.accent
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = if (isFa) "حالت آفلاین (بدون حساب)" else "Offline Mode (No Account)",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary
                            )
                            Text(
                                text = if (isFa) "داده‌ها فقط روی این گوشی ذخیره می‌شوند" else "Data is stored only on this phone",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.accent)
                        .clickable(enabled = !isBusy, onClick = onSignInClick)
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isFa) "ورود با حساب گوگل (Gmail)" else "Sign in with Google (Gmail)",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onAccent
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(colors.accent.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (hasPendingCloudSync) Icons.Outlined.CloudOff else Icons.Outlined.CloudDone,
                                contentDescription = null,
                                tint = colors.accent
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = account.displayName.ifBlank { account.email },
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = account.email,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    TextButton(onClick = onSignOutClick, enabled = !isBusy) {
                        Text(
                            text = if (isFa) "خروج" else "Sign out",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = colors.divider)
                Spacer(modifier = Modifier.height(10.dp))

                // Explicit Drive Backup Consent Switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isFa) "پشتیبان‌گیری خودکار در Google Drive" else "Auto-backup to Google Drive",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = if (isFa) "ذخیره خودکار هر تغییر در فضای خصوصی برنامه در Drive" else "Automatically syncs changes to private app storage in your Drive",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                    Switch(
                        checked = driveBackupEnabled,
                        onCheckedChange = onToggleDriveBackup,
                        enabled = !isBusy,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.onAccent,
                            checkedTrackColor = colors.accent
                        )
                    )
                }

                if (driveBackupEnabled) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isFa) "شامل کلیدهای API در پشتیبان شخصی" else "Include API keys in personal backup",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        Switch(
                            checked = includeApiKeysInBackup,
                            onCheckedChange = onToggleIncludeApiKeys,
                            enabled = !isBusy,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = colors.onAccent,
                                checkedTrackColor = colors.accent
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val statusText = when {
                        syncState == DriveSyncState.SYNCING ->
                            if (isFa) "در حال پشتیبان‌گیری در Google Drive..." else "Backing up to Google Drive..."
                        syncState == DriveSyncState.RESTORING ->
                            if (isFa) "در حال بازیابی از Google Drive..." else "Restoring from Google Drive..."
                        syncState == DriveSyncState.CHECKING ->
                            if (isFa) "در حال بررسی همگام‌سازی..." else "Checking Drive sync status..."
                        hasPendingCloudSync || syncState == DriveSyncState.PENDING_OFFLINE ->
                            if (isFa) "تغییرات جدید در صف (همگام‌سازی خودکار هنگام اتصال اینترنت)" else "Changes queued offline (will sync automatically when online)"
                        lastDriveSyncAtMs > 0L -> {
                            val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                            val ts = fmt.format(Date(lastDriveSyncAtMs))
                            if (isFa) "آخرین همگام‌سازی: $ts" else "Last synced: $ts"
                        }
                        else ->
                            if (isFa) "هنوز پشتیبان‌گیری انجام نشده است" else "Not backed up yet"
                    }

                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasPendingCloudSync) colors.accent else colors.textSecondary
                    )

                    if (isBusy) {
                        Spacer(modifier = Modifier.height(8.dp))
                        val prog = syncProgress
                        if (prog != null && prog.total > 0) {
                            LinearProgressIndicator(
                                progress = { (prog.completed.toFloat() / prog.total.toFloat()).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = colors.accent,
                                trackColor = colors.divider
                            )
                            if (prog.label.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${prog.label} (${prog.completed}/${prog.total})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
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

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.accent.copy(alpha = if (isBusy) 0.4f else 1f))
                                .clickable(enabled = !isBusy, onClick = onSyncNowClick)
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isFa) "همگام‌سازی اکنون" else "Backup Now",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onAccent
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, colors.accent, RoundedCornerShape(12.dp))
                                .clickable(enabled = !isBusy, onClick = onCheckRestoreClick)
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isFa) "بازیابی از Drive" else "Restore from Drive",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accent
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Import Shared Story / Voice Card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.background.copy(alpha = 0.6f))
                .border(1.dp, colors.divider, RoundedCornerShape(14.dp))
                .clickable(onClick = onImportBundleClick)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.FileOpen,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isFa) "وارد کردن قصه یا صدای اشتراکی" else "Import Shared Story or Voice",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary
                )
                Text(
                    text = if (isFa) "انتخاب فایل .somniastory یا .somniavoice دریافتی از خانواده" else "Pick a .somniastory or .somniavoice file shared with you",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        TextButton(
            onClick = onClose,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text(
                text = if (isFa) "بستن" else "Close",
                color = colors.textSecondary
            )
        }
    }
}

@Composable
fun DriveConflictResolutionDialog(
    prompt: DriveConflictPrompt,
    uiLanguage: StoryLanguage,
    onChooseMode: (DriveRestoreMode) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalSomniaColors.current
    val isFa = uiLanguage == StoryLanguage.FA
    val storiesStr = prompt.remoteStoryCount.toLocalizedDigits(uiLanguage)
    val voicesStr = prompt.remoteVoiceCount.toLocalizedDigits(uiLanguage)
    val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    val updatedStr = if (prompt.remoteUpdatedAtMs > 0L) fmt.format(Date(prompt.remoteUpdatedAtMs)) else ""

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                text = if (isFa) "پشتیبان Google Drive پیدا شد" else "Google Drive Backup Found",
                color = colors.textPrimary
            )
        },
        text = {
            Column {
                Text(
                    text = if (isFa) {
                        "در Google Drive شما $storiesStr قصه و $voicesStr صدا ذخیره شده است" +
                            (if (updatedStr.isNotEmpty()) " (آخرین تغییر: $updatedStr)" else "") +
                            ". چگونه می‌خواهید داده‌ها را بازیابی کنید؟"
                    } else {
                        "Your Google Drive backup has $storiesStr stories and $voicesStr voices" +
                            (if (updatedStr.isNotEmpty()) " (updated $updatedStr)" else "") +
                            ". How would you like to restore?"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.accent)
                        .clickable { onChooseMode(DriveRestoreMode.MERGE) }
                        .padding(vertical = 11.dp, horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isFa) "ادغام با داده‌های گوشی (پیشنهادی)" else "Merge with Local Data (Recommended)",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, colors.divider, RoundedCornerShape(12.dp))
                        .clickable { onChooseMode(DriveRestoreMode.REPLACE_LOCAL) }
                        .padding(vertical = 10.dp, horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isFa) "جایگزینی کامل داده‌های گوشی با Drive" else "Replace Local Data with Drive",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textPrimary
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = if (isFa) "فعلاً نه" else "Not now",
                    color = colors.textSecondary
                )
            }
        }
    )
}

@Composable
fun ShareStoryDialog(
    story: Story,
    allVoices: List<VoiceProfile>,
    isSignedIn: Boolean,
    uiLanguage: StoryLanguage,
    onShareAsFile: (List<VoiceProfile>) -> Unit,
    onShareViaDriveLink: (List<VoiceProfile>) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalSomniaColors.current
    val isFa = uiLanguage == StoryLanguage.FA
    val initialSelected = remember(story.id) {
        val withAudio = story.audioPathsByVoice.keys.filter { k ->
            allVoices.any { it.id == k }
        }
        (if (withAudio.isNotEmpty()) withAudio else story.enabledVoiceIds)
            .ifEmpty { listOf(story.defaultVoiceId) }
            .toSet()
    }
    var selectedIds by remember(story.id) { mutableStateOf(initialSelected) }
    val chosenVoices = allVoices.filter { it.id in selectedIds }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                text = if (isFa) "اشتراک‌گذاری قصه" else "Share Story",
                color = colors.textPrimary
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = story.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.accent
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isFa) {
                        "انتخاب کنید کدام صداها همراه قصه و تصاویرش ارسال شوند:"
                    } else {
                        "Choose which voice(s) to include with this story and its illustrations:"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))

                allVoices.forEach { voice ->
                    val checked = voice.id in selectedIds
                    val hasStoryAudio = story.audioPathsByVoice[voice.id]?.let { java.io.File(it).exists() } == true
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                selectedIds = if (checked) selectedIds - voice.id else selectedIds + voice.id
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = {
                                selectedIds = if (it) selectedIds + voice.id else selectedIds - voice.id
                            },
                            colors = CheckboxDefaults.colors(checkedColor = colors.accent)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = voice.displayName(uiLanguage),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary
                            )
                            if (hasStoryAudio) {
                                Text(
                                    text = if (isFa) "شامل فایل صوتی ساخته‌شده این قصه" else "Includes generated narration audio",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.accent
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.accent)
                        .clickable { onShareAsFile(chosenVoices) }
                        .padding(vertical = 11.dp, horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = null,
                            tint = colors.onAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isFa) "ارسال فایل قصه (.somniastory)" else "Share Story File (.somniastory)",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onAccent
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                var confirmPublicDriveStory by remember { mutableStateOf(false) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, if (isSignedIn) colors.accent else colors.divider, RoundedCornerShape(12.dp))
                        .clickable {
                            if (isSignedIn) confirmPublicDriveStory = true
                            else onShareViaDriveLink(chosenVoices)
                        }
                        .padding(vertical = 10.dp, horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Link,
                            contentDescription = null,
                            tint = if (isSignedIn) colors.accent else colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isFa) {
                                if (isSignedIn) "ارسال با لینک Google Drive" else "ارسال با لینک Drive (نیاز به ورود)"
                            } else {
                                if (isSignedIn) "Share via Google Drive Link" else "Share via Drive Link (Sign in first)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSignedIn) colors.accent else colors.textSecondary
                        )
                    }
                }
                if (confirmPublicDriveStory) {
                    AlertDialog(
                        onDismissRequest = { confirmPublicDriveStory = false },
                        containerColor = colors.surface,
                        title = {
                            Text(
                                text = if (isFa) "هشدار حریم خصوصی لینک عمومی" else "Public Drive Link Warning",
                                color = colors.textPrimary
                            )
                        },
                        text = {
                            Text(
                                text = if (isFa) {
                                    "با ساخت لینک Google Drive، هر کسی که این لینک را داشته باشد می‌تواند فایل قصه و صداهای ضبط‌شده همراه آن را دانلود کند. ادامه می‌دهید؟"
                                } else {
                                    "Anyone with this Google Drive link will be able to download this story and any bundled voice recordings. Continue?"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                confirmPublicDriveStory = false
                                onShareViaDriveLink(chosenVoices)
                            }) {
                                Text(if (isFa) "بله، لینک ساخته شود" else "Create Public Link", color = colors.accent)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { confirmPublicDriveStory = false }) {
                                Text(if (isFa) "انصراف" else "Cancel", color = colors.textSecondary)
                            }
                        }
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = if (isFa) "انصراف" else "Cancel",
                    color = colors.textSecondary
                )
            }
        }
    )
}

@Composable
fun ShareVoiceDialog(
    voice: VoiceProfile,
    isSignedIn: Boolean,
    uiLanguage: StoryLanguage,
    onShareAsFile: () -> Unit,
    onShareViaDriveLink: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalSomniaColors.current
    val isFa = uiLanguage == StoryLanguage.FA

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                text = if (isFa) "اشتراک‌گذاری صدا" else "Share Voice",
                color = colors.textPrimary
            )
        },
        text = {
            Column {
                Text(
                    text = voice.displayName(uiLanguage),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.accent
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isFa) {
                        "این صدا را می‌توانید برای اعضای خانواده (مثلاً همسرتان) بفرستید تا در برنامه سومنیا برای قصه‌های خود استفاده کنند."
                    } else {
                        "Share this voice profile with family so they can import it into Somnia and use your voice for any bedtime story."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.accent)
                        .clickable(onClick = onShareAsFile)
                        .padding(vertical = 11.dp, horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = null,
                            tint = colors.onAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isFa) "ارسال فایل صدا (.somniavoice)" else "Share Voice File (.somniavoice)",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onAccent
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                var confirmPublicDriveVoice by remember { mutableStateOf(false) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, if (isSignedIn) colors.accent else colors.divider, RoundedCornerShape(12.dp))
                        .clickable {
                            if (isSignedIn) confirmPublicDriveVoice = true
                            else onShareViaDriveLink()
                        }
                        .padding(vertical = 10.dp, horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.CloudUpload,
                            contentDescription = null,
                            tint = if (isSignedIn) colors.accent else colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isFa) {
                                if (isSignedIn) "ارسال با لینک Google Drive" else "ارسال با لینک Drive (نیاز به ورود)"
                            } else {
                                if (isSignedIn) "Share via Google Drive Link" else "Share via Drive Link (Sign in first)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSignedIn) colors.accent else colors.textSecondary
                        )
                    }
                }
                if (confirmPublicDriveVoice) {
                    AlertDialog(
                        onDismissRequest = { confirmPublicDriveVoice = false },
                        containerColor = colors.surface,
                        title = {
                            Text(
                                text = if (isFa) "هشدار حریم خصوصی لینک عمومی" else "Public Drive Link Warning",
                                color = colors.textPrimary
                            )
                        },
                        text = {
                            Text(
                                text = if (isFa) {
                                    "با ساخت لینک Google Drive، هر کسی که این لینک را داشته باشد می‌تواند نمونه صدای ضبط‌شده شما را دانلود کند. ادامه می‌دهید؟"
                                } else {
                                    "Anyone with this Google Drive link will be able to download the voice recordings in this file. Continue?"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                confirmPublicDriveVoice = false
                                onShareViaDriveLink()
                            }) {
                                Text(if (isFa) "بله، لینک ساخته شود" else "Create Public Link", color = colors.accent)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { confirmPublicDriveVoice = false }) {
                                Text(if (isFa) "انصراف" else "Cancel", color = colors.textSecondary)
                            }
                        }
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = if (isFa) "انصراف" else "Cancel",
                    color = colors.textSecondary
                )
            }
        }
    )
}
