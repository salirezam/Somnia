package com.salirezam.somnia.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.salirezam.somnia.data.SecretStore
import com.salirezam.somnia.data.StoredSecrets
import com.salirezam.somnia.model.CoverEngine
import com.salirezam.somnia.model.StoryLanguage
import com.salirezam.somnia.model.VoiceEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Pure domain representation of persisted user settings and encrypted API credentials.
 * Intentionally has zero dependencies on the `ui` package.
 */
data class AppSettings(
    val uiLanguage: StoryLanguage = StoryLanguage.FA,
    val themeModeName: String = "DARK",
    val activeStoryId: String = "story_1",
    val activeVoiceId: String = "voice_dad",
    val selectedVoiceEngine: VoiceEngine = VoiceEngine.OMNIVOICE,
    val selectedCoverEngine: CoverEngine = CoverEngine.SOMNIA_CARTOON,
    val geminiApiKey: String = "",
    val raaviServerUrl: String = "",
    val raaviTimeoutSeconds: Int = 300,
    val cillaModelBundleUrl: String = "",
    val cloudflareAccountId: String = "",
    val cloudflareApiToken: String = "",
    val driveBackupEnabled: Boolean = false,
    val includeApiKeysInBackup: Boolean = false,
    val hasPendingCloudSync: Boolean = false,
    val lastDriveSyncAtMs: Long = 0L
)

interface SettingsRepository {
    fun observeSettings(): Flow<AppSettings>
    suspend fun getSettings(): AppSettings
    suspend fun updateSettings(settings: AppSettings)
}

private val Context.somniaPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "somnia_settings"
)

class DataStoreSettingsRepository(
    private val context: Context,
    private val secretStore: SecretStore
) : SettingsRepository {

    override fun observeSettings(): Flow<AppSettings> =
        context.somniaPreferencesDataStore.data.map { prefs ->
            val secrets = secretStore.load()
            prefsToSettings(prefs, secrets)
        }

    override suspend fun getSettings(): AppSettings = withContext(Dispatchers.IO) {
        val prefs = context.somniaPreferencesDataStore.data.first()
        val secrets = secretStore.load()
        prefsToSettings(prefs, secrets)
    }

    override suspend fun updateSettings(settings: AppSettings) = withContext(Dispatchers.IO) {
        secretStore.save(
            StoredSecrets(
                geminiApiKey = settings.geminiApiKey,
                cloudflareAccountId = settings.cloudflareAccountId,
                cloudflareApiToken = settings.cloudflareApiToken
            )
        )
        context.somniaPreferencesDataStore.edit { prefs ->
            prefs[KEY_UI_LANGUAGE] = settings.uiLanguage.name
            prefs[KEY_THEME_MODE] = settings.themeModeName
            prefs[KEY_ACTIVE_STORY_ID] = settings.activeStoryId
            prefs[KEY_ACTIVE_VOICE_ID] = settings.activeVoiceId
            prefs[KEY_VOICE_ENGINE] = settings.selectedVoiceEngine.key
            prefs[KEY_COVER_ENGINE] = settings.selectedCoverEngine.key
            prefs[KEY_RAAVI_URL] = settings.raaviServerUrl
            prefs[KEY_RAAVI_TIMEOUT] = settings.raaviTimeoutSeconds.coerceIn(10, 3600)
            prefs[KEY_CILLA_BUNDLE_URL] = settings.cillaModelBundleUrl
            prefs[KEY_DRIVE_BACKUP_ENABLED] = settings.driveBackupEnabled
            prefs[KEY_INCLUDE_API_KEYS] = settings.includeApiKeysInBackup
            prefs[KEY_PENDING_CLOUD_SYNC] = settings.hasPendingCloudSync
            prefs[KEY_LAST_DRIVE_SYNC_MS] = settings.lastDriveSyncAtMs
        }
        Unit
    }

    private fun prefsToSettings(prefs: Preferences, secrets: StoredSecrets): AppSettings {
        val uiLang = runCatching {
            StoryLanguage.valueOf(prefs[KEY_UI_LANGUAGE] ?: StoryLanguage.FA.name)
        }.getOrDefault(StoryLanguage.FA)
        return AppSettings(
            uiLanguage = uiLang,
            themeModeName = prefs[KEY_THEME_MODE] ?: "DARK",
            activeStoryId = prefs[KEY_ACTIVE_STORY_ID] ?: "story_1",
            activeVoiceId = prefs[KEY_ACTIVE_VOICE_ID] ?: "voice_dad",
            selectedVoiceEngine = VoiceEngine.fromKey(prefs[KEY_VOICE_ENGINE] ?: VoiceEngine.OMNIVOICE.key),
            selectedCoverEngine = CoverEngine.fromKey(prefs[KEY_COVER_ENGINE] ?: CoverEngine.SOMNIA_CARTOON.key),
            geminiApiKey = secrets.geminiApiKey,
            raaviServerUrl = prefs[KEY_RAAVI_URL] ?: "",
            raaviTimeoutSeconds = (prefs[KEY_RAAVI_TIMEOUT] ?: 300).coerceIn(10, 3600),
            cillaModelBundleUrl = prefs[KEY_CILLA_BUNDLE_URL] ?: "",
            cloudflareAccountId = secrets.cloudflareAccountId,
            cloudflareApiToken = secrets.cloudflareApiToken,
            driveBackupEnabled = prefs[KEY_DRIVE_BACKUP_ENABLED] ?: false,
            includeApiKeysInBackup = prefs[KEY_INCLUDE_API_KEYS] ?: false,
            hasPendingCloudSync = prefs[KEY_PENDING_CLOUD_SYNC] ?: false,
            lastDriveSyncAtMs = prefs[KEY_LAST_DRIVE_SYNC_MS] ?: 0L
        )
    }

    companion object {
        private val KEY_UI_LANGUAGE = stringPreferencesKey("ui_language")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_ACTIVE_STORY_ID = stringPreferencesKey("active_story_id")
        private val KEY_ACTIVE_VOICE_ID = stringPreferencesKey("active_voice_id")
        private val KEY_VOICE_ENGINE = stringPreferencesKey("selected_voice_engine")
        private val KEY_COVER_ENGINE = stringPreferencesKey("selected_cover_engine")
        private val KEY_RAAVI_URL = stringPreferencesKey("raavi_server_url")
        private val KEY_RAAVI_TIMEOUT = intPreferencesKey("raavi_timeout_seconds")
        private val KEY_CILLA_BUNDLE_URL = stringPreferencesKey("cilla_model_bundle_url")
        private val KEY_DRIVE_BACKUP_ENABLED = booleanPreferencesKey("drive_backup_enabled")
        private val KEY_INCLUDE_API_KEYS = booleanPreferencesKey("include_api_keys_in_backup")
        private val KEY_PENDING_CLOUD_SYNC = booleanPreferencesKey("has_pending_cloud_sync")
        private val KEY_LAST_DRIVE_SYNC_MS = longPreferencesKey("last_drive_sync_at_ms")
    }
}
