package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.server.LocalProviderServerManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "glassstream_settings")

data class AppSettings(
    val activeProfileId: String = "default_main",
    val remoteApiBaseUrl: String = LocalProviderServerManager.activeBaseUrl,
    val remoteApiAuth: String = "",
    val accentIndex: Int = 0,
    val glassIntensity: Float = 0.85f,
    val reduceTransparency: Boolean = false,
    val reduceMotion: Boolean = false,
    val languageCode: String = "en",
    val defaultPlaybackSpeed: Float = 1.0f,
    val autoPlayNext: Boolean = true,
    val wifiOnlyDownloads: Boolean = true,
    val subtitleFontSizeSp: Float = 18f,
    val subtitleColorHex: Long = 0xFFFFFFFF,
    val subtitleBgOpacity: Float = 0.55f,
    val preferredProvidersCsv: String = "",
    val notificationExplainerShown: Boolean = false
) {
    val effectiveTmdbApiKey: String
        get() = BuildConfig.TMDB_API_KEY
            .takeUnless { it.isBlank() || it == "MY_TMDB_API_KEY" }
            .orEmpty()
}

class SettingsStore(private val context: Context) {
    private object Keys {
        val ACTIVE_PROFILE_ID = stringPreferencesKey("active_profile_id")
        val ACCENT_INDEX = intPreferencesKey("accent_index")
        val GLASS_INTENSITY = floatPreferencesKey("glass_intensity")
        val REDUCE_TRANSPARENCY = booleanPreferencesKey("reduce_transparency")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val DEFAULT_SPEED = floatPreferencesKey("default_speed")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next")
        val WIFI_ONLY_DOWNLOADS = booleanPreferencesKey("wifi_only_downloads")
        val SUB_FONT_SIZE = floatPreferencesKey("sub_font_size")
        val SUB_BG_OPACITY = floatPreferencesKey("sub_bg_opacity")
        val PREFERRED_PROVIDERS = stringPreferencesKey("preferred_providers")
        val NOTIF_EXPLAINED = booleanPreferencesKey("notif_explained")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val localBaseUrl = LocalProviderServerManager.activeBaseUrl

        AppSettings(
            activeProfileId = prefs[Keys.ACTIVE_PROFILE_ID] ?: "default_main",
            remoteApiBaseUrl = localBaseUrl,
            remoteApiAuth = "",
            accentIndex = prefs[Keys.ACCENT_INDEX] ?: 0,
            glassIntensity = prefs[Keys.GLASS_INTENSITY] ?: 0.85f,
            reduceTransparency = prefs[Keys.REDUCE_TRANSPARENCY] ?: false,
            reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "en",
            defaultPlaybackSpeed = prefs[Keys.DEFAULT_SPEED] ?: 1.0f,
            autoPlayNext = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
            wifiOnlyDownloads = prefs[Keys.WIFI_ONLY_DOWNLOADS] ?: true,
            subtitleFontSizeSp = prefs[Keys.SUB_FONT_SIZE] ?: 18f,
            subtitleBgOpacity = prefs[Keys.SUB_BG_OPACITY] ?: 0.55f,
            preferredProvidersCsv = prefs[Keys.PREFERRED_PROVIDERS] ?: "",
            notificationExplainerShown = prefs[Keys.NOTIF_EXPLAINED] ?: false
        )
    }

    suspend fun setActiveProfile(profileId: String) {
        context.settingsDataStore.edit { it[Keys.ACTIVE_PROFILE_ID] = profileId }
    }

    suspend fun updateAppearance(
        accentIndex: Int,
        glassIntensity: Float,
        reduceTransparency: Boolean,
        reduceMotion: Boolean
    ) {
        context.settingsDataStore.edit {
            it[Keys.ACCENT_INDEX] = accentIndex
            it[Keys.GLASS_INTENSITY] = glassIntensity
            it[Keys.REDUCE_TRANSPARENCY] = reduceTransparency
            it[Keys.REDUCE_MOTION] = reduceMotion
        }
    }

    suspend fun setLanguage(code: String) {
        context.settingsDataStore.edit { it[Keys.LANGUAGE_CODE] = code }
    }

    suspend fun updatePlaybackDefaults(
        speed: Float,
        autoPlayNext: Boolean,
        wifiOnly: Boolean,
        subFontSize: Float,
        subBgOpacity: Float
    ) {
        context.settingsDataStore.edit {
            it[Keys.DEFAULT_SPEED] = speed
            it[Keys.AUTO_PLAY_NEXT] = autoPlayNext
            it[Keys.WIFI_ONLY_DOWNLOADS] = wifiOnly
            it[Keys.SUB_FONT_SIZE] = subFontSize
            it[Keys.SUB_BG_OPACITY] = subBgOpacity
        }
    }

    suspend fun setPreferredProviders(csv: String) {
        context.settingsDataStore.edit { it[Keys.PREFERRED_PROVIDERS] = csv }
    }

    suspend fun markNotificationExplained() {
        context.settingsDataStore.edit { it[Keys.NOTIF_EXPLAINED] = true }
    }
}
