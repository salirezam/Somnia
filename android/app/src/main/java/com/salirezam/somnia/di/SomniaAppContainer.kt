package com.salirezam.somnia.di

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.salirezam.somnia.cloud.DriveBackupEngine
import com.salirezam.somnia.cloud.GoogleAuthManager
import com.salirezam.somnia.data.SomniaStorage
import com.salirezam.somnia.network.SomniaCloudGenerator
import com.salirezam.somnia.share.SomniaShareManager
import com.salirezam.somnia.ui.SomniaViewModel

/**
 * Lightweight manual Dependency Injection container providing app-scoped repositories,
 * cloud/local engines, and a [ViewModelProvider.Factory] for constructor-injected ViewModels.
 */
class SomniaAppContainer(context: Context) {
    private val appContext = context.applicationContext

    val storage: SomniaStorage by lazy { SomniaStorage(appContext) }
    val cloudGenerator: SomniaCloudGenerator by lazy { SomniaCloudGenerator() }
    val googleAuthManager: GoogleAuthManager by lazy { GoogleAuthManager(appContext) }
    val driveBackupEngine: DriveBackupEngine by lazy { DriveBackupEngine() }
    val shareManager: SomniaShareManager by lazy { SomniaShareManager() }

    fun isNetworkAvailable(): Boolean {
        val cm = appContext.getSystemService(ConnectivityManager::class.java) ?: return false
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun somniaViewModelFactory(): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(SomniaViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return SomniaViewModel(cloudGenerator = cloudGenerator).apply {
                attachStorage(storage)
                attachCloudServices(
                    authManager = googleAuthManager,
                    backupEngine = driveBackupEngine,
                    somniaShareManager = shareManager,
                    networkAvailableProvider = ::isNetworkAvailable
                )
            } as T
        }
    }
}
