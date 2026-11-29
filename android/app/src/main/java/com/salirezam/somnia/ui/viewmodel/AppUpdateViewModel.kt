package com.salirezam.somnia.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.salirezam.somnia.update.AppUpdateInfo
import com.salirezam.somnia.update.AppUpdateManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class AppUpdateUiState(
    val availableUpdate: AppUpdateInfo? = null,
    val isCheckingUpdate: Boolean = false,
    val updateStatusMessage: String? = null,
    val isDownloadingUpdate: Boolean = false,
    val downloadProgress: Float = 0f,
    val downloadedApk: File? = null
)

/**
 * Dedicated ViewModel owning in-app update checks and APK downloads so downloads survive
 * configuration changes (screen rotation) instead of living in ephemeral `rememberCoroutineScope`.
 */
class AppUpdateViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(AppUpdateUiState())
    val uiState: StateFlow<AppUpdateUiState> = _uiState.asStateFlow()

    fun checkForUpdate(currentVersionName: String, isFa: Boolean, silent: Boolean = false) {
        if (_uiState.value.isCheckingUpdate) return
        _uiState.update {
            it.copy(
                isCheckingUpdate = true,
                updateStatusMessage = if (silent) it.updateStatusMessage else null
            )
        }
        viewModelScope.launch {
            val res = AppUpdateManager.checkForUpdate(currentVersionName)
            res.onSuccess { info ->
                _uiState.update { cur ->
                    cur.copy(
                        isCheckingUpdate = false,
                        availableUpdate = info,
                        updateStatusMessage = when {
                            info != null -> cur.updateStatusMessage
                            silent -> cur.updateStatusMessage
                            isFa -> "شما آخرین نسخه (v$currentVersionName) را دارید."
                            else -> "You're already on the latest version (v$currentVersionName)."
                        }
                    )
                }
            }.onFailure { err ->
                _uiState.update { cur ->
                    cur.copy(
                        isCheckingUpdate = false,
                        updateStatusMessage = if (silent) cur.updateStatusMessage else {
                            if (isFa) "خطا در بررسی نسخه جدید: ${err.localizedMessage ?: "اتصال ناموفق"}"
                            else "Could not check for updates: ${err.localizedMessage ?: "Network error"}"
                        }
                    )
                }
            }
        }
    }

    fun downloadAndInstall(context: Context, info: AppUpdateInfo, isFa: Boolean) {
        if (_uiState.value.isDownloadingUpdate) return
        val appCtx = context.applicationContext
        _uiState.update {
            it.copy(
                isDownloadingUpdate = true,
                downloadProgress = 0f,
                updateStatusMessage = null
            )
        }
        viewModelScope.launch {
            val res = AppUpdateManager.downloadUpdateApk(appCtx, info) { dl, total ->
                if (total > 0L) {
                    val progress = (dl.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    _uiState.update { it.copy(downloadProgress = progress) }
                }
            }
            res.onSuccess { apkFile ->
                val launched = AppUpdateManager.launchApkInstaller(appCtx, apkFile)
                val msg = if (launched) {
                    if (isFa) "نصب‌کننده اندروید باز شد." else "Android installer opened."
                } else {
                    if (isFa) {
                        "لطفاً اجازه «نصب از منابع ناشناس» را برای سومنیا فعال کنید و سپس دوباره روی «نصب نسخه جدید» بزنید."
                    } else {
                        "Please allow 'Install unknown apps' for Somnia, then tap 'Install Update' again."
                    }
                }
                _uiState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        downloadProgress = 1f,
                        downloadedApk = apkFile,
                        updateStatusMessage = msg
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        downloadProgress = 0f,
                        updateStatusMessage = if (isFa) {
                            "خطا در دانلود نسخه جدید: ${err.localizedMessage ?: "نامشخص"}"
                        } else {
                            "Download failed: ${err.localizedMessage ?: "Unknown error"}"
                        }
                    )
                }
            }
        }
    }

    fun installDownloadedApk(context: Context, apkFile: File, isFa: Boolean) {
        val launched = AppUpdateManager.launchApkInstaller(context.applicationContext, apkFile)
        if (!launched) {
            _uiState.update {
                it.copy(
                    updateStatusMessage = if (isFa) {
                        "لطفاً اجازه نصب برنامه را فعال کرده و دوباره بزنید."
                    } else {
                        "Please allow app installs in settings, then tap Install Update again."
                    }
                )
            }
        }
    }
}
