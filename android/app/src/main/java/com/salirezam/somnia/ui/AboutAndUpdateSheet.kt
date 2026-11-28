package com.salirezam.somnia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.salirezam.somnia.BuildConfig
import com.salirezam.somnia.model.StoryLanguage
import com.salirezam.somnia.model.toLocalizedDigits
import com.salirezam.somnia.ui.theme.LocalSomniaColors
import com.salirezam.somnia.update.AppUpdateInfo
import com.salirezam.somnia.update.AppUpdateManager
import java.io.File

@Composable
fun AboutAndUpdateSheet(
    uiLanguage: StoryLanguage,
    availableUpdate: AppUpdateInfo?,
    isCheckingUpdate: Boolean,
    isDownloadingUpdate: Boolean,
    downloadProgress: Float,
    downloadedApkFile: File?,
    updateStatusMessage: String?,
    onCheckForUpdate: () -> Unit,
    onDownloadAndInstall: (AppUpdateInfo) -> Unit,
    onInstallDownloadedApk: (File) -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalSomniaColors.current
    val isFa = uiLanguage == StoryLanguage.FA
    val uriHandler = LocalUriHandler.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(24.dp)
                )
                Column {
                    Text(
                        text = if (isFa) "درباره سومنیا 🌙" else "About Somnia 🌙",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (isFa) {
                            "نسخه ${BuildConfig.VERSION_NAME}"
                        } else {
                            "Version ${BuildConfig.VERSION_NAME}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }
        }

        Text(
            text = if (isFa) {
                "اپلیکیشن قصه‌های شبانه خانوادگی با شبیه‌سازی صدا، تصویرسازی هر پاراگراف، همگام‌سازی زنده متن و پخش کاملاً آفلاین."
            } else {
                "Family bedtime-story app with zero-shot voice cloning, paragraph illustrations, live synced highlighting, and offline playback."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary
        )

        // Author, GitHub Repo, and License cards
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.background.copy(alpha = 0.55f))
                .border(1.dp, colors.divider, RoundedCornerShape(14.dp))
        ) {
            AboutLinkRow(
                icon = Icons.Outlined.Person,
                label = if (isFa) "نویسنده و توسعه‌دهنده" else "Author",
                value = if (isFa) "${AppUpdateManager.AUTHOR_NAME_FA} (@${AppUpdateManager.GITHUB_OWNER})"
                else "${AppUpdateManager.AUTHOR_NAME_EN} (@${AppUpdateManager.GITHUB_OWNER})",
                onClick = { runCatching { uriHandler.openUri(AppUpdateManager.AUTHOR_GITHUB_URL) } }
            )
            HorizontalDivider(color = colors.divider, thickness = 0.5.dp)
            AboutLinkRow(
                icon = Icons.Outlined.Code,
                label = if (isFa) "مخزن گیت‌هاب (GitHub)" else "GitHub Repository",
                value = "github.com/${AppUpdateManager.GITHUB_OWNER}/${AppUpdateManager.GITHUB_REPO}",
                onClick = { runCatching { uriHandler.openUri(AppUpdateManager.GITHUB_REPO_URL) } }
            )
            HorizontalDivider(color = colors.divider, thickness = 0.5.dp)
            AboutLinkRow(
                icon = Icons.Outlined.VerifiedUser,
                label = if (isFa) "مجوز (License)" else "License",
                value = "PolyForm Noncommercial 1.0.0",
                onClick = { runCatching { uriHandler.openUri(AppUpdateManager.LICENSE_URL) } }
            )
        }

        // Auto-Update Section
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.background.copy(alpha = 0.55f))
                .border(
                    width = 1.dp,
                    color = if (availableUpdate != null) colors.accent else colors.divider,
                    shape = RoundedCornerShape(14.dp)
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.SystemUpdate,
                    contentDescription = null,
                    tint = if (availableUpdate != null) colors.accent else colors.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = if (isFa) "به‌روزرسانی خودکار برنامه" else "App Updates",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Medium
                )
            }

            if (availableUpdate != null) {
                val sizeMb = if (availableUpdate.apkSizeBytes > 0L) {
                    String.format("%.1f MB", availableUpdate.apkSizeBytes / 1_048_576f)
                } else ""
                Text(
                    text = if (isFa) {
                        "نسخه جدید v${availableUpdate.versionName} آماده دانلود است" +
                            if (sizeMb.isNotEmpty()) " ($sizeMb)" else ""
                    } else {
                        "New version v${availableUpdate.versionName} is available" +
                            if (sizeMb.isNotEmpty()) " ($sizeMb)" else ""
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.accent,
                    fontWeight = FontWeight.Medium
                )
            } else {
                Text(
                    text = updateStatusMessage ?: if (isFa) {
                        "نسخه نصب‌شده: v${BuildConfig.VERSION_NAME} — به‌طور خودکار از GitHub Releases بررسی می‌شود."
                    } else {
                        "Installed: v${BuildConfig.VERSION_NAME} — automatically checks GitHub Releases."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }

            if (availableUpdate != null && updateStatusMessage != null) {
                Text(
                    text = updateStatusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }

            if (isDownloadingUpdate) {
                val pct = (downloadProgress * 100f).toInt().coerceIn(0, 100)
                LinearProgressIndicator(
                    progress = { downloadProgress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = colors.accent,
                    trackColor = colors.divider
                )
                Text(
                    text = if (isFa) {
                        "در حال دانلود نسخه جدید... ${pct.toLocalizedDigits(uiLanguage)}٪"
                    } else {
                        "Downloading update... $pct%"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when {
                    downloadedApkFile != null && downloadedApkFile.exists() -> {
                        Button(
                            onClick = { onInstallDownloadedApk(downloadedApkFile) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SystemUpdate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(if (isFa) "نصب نسخه جدید" else "Install Update")
                        }
                    }
                    availableUpdate != null -> {
                        Button(
                            onClick = { onDownloadAndInstall(availableUpdate) },
                            enabled = !isDownloadingUpdate,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                if (isDownloadingUpdate) {
                                    if (isFa) "در حال دانلود..." else "Downloading..."
                                } else {
                                    if (isFa) "دانلود و نصب v${availableUpdate.versionName}" else "Download & Install v${availableUpdate.versionName}"
                                }
                            )
                        }
                    }
                    else -> {
                        OutlinedButton(
                            onClick = onCheckForUpdate,
                            enabled = !isCheckingUpdate,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (isCheckingUpdate) {
                                    if (isFa) "در حال بررسی..." else "Checking..."
                                } else {
                                    if (isFa) "بررسی نسخه جدید" else "Check for Updates"
                                },
                                color = colors.textPrimary
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun AboutLinkRow(
    icon: ImageVector,
    label: String,
    value: String,
    onClick: () -> Unit
) {
    val colors = LocalSomniaColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary
                )
            }
        }
        Icon(
            imageVector = Icons.Outlined.OpenInNew,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(16.dp)
        )
    }
}
