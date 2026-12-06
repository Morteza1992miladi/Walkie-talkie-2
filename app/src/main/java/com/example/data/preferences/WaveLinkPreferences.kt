package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.crypto.WaveLinkCrypto
import com.example.data.model.AudioSettings
import com.example.data.model.CallHistoryEntry
import com.example.data.model.CameraSettings
import com.example.data.model.LanguageCode
import com.example.data.model.SavedSession
import com.example.data.model.ThemeConfig
import com.example.data.model.TrustedContact
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore by preferencesDataStore(name = "wavelink_prefs")

data class StoredAppState(
    val radarId: String,
    val language: LanguageCode,
    val themeConfig: ThemeConfig,
    val deviceName: String,
    val avatarBase64: String?,
    val audioSettings: AudioSettings,
    val cameraSettings: CameraSettings,
    val customServerUrl: String,
    val customStatuses: List<String>,
    val trustedContacts: List<TrustedContact>,
    val callHistory: List<CallHistoryEntry>,
    val savedSession: SavedSession
)

class WaveLinkPreferences(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val RADAR_ID = stringPreferencesKey("wavelink_radar_id")
        val LANGUAGE = stringPreferencesKey("wavelink_lang")
        val THEME_CONFIG = stringPreferencesKey("wavelink_theme_config")
        val DEVICE_NAME = stringPreferencesKey("wavelink_device_name")
        val AVATAR_B64 = stringPreferencesKey("wavelink_avatar")
        val AUDIO_SETTINGS = stringPreferencesKey("wavelink_audio")
        val CAMERA_SETTINGS = stringPreferencesKey("wavelink_camera")
        val SERVER_URL = stringPreferencesKey("wavelink_server_url")
        val CUSTOM_STATUSES = stringPreferencesKey("wavelink_custom_statuses")
        val TRUSTED_CONTACTS = stringPreferencesKey("wavelink_trusted_contacts")
        val CALL_HISTORY = stringPreferencesKey("wavelink_call_history")
        val SAVED_SESSION = stringPreferencesKey("wavelink_saved_session")
    }

    val stateFlow: Flow<StoredAppState> = context.dataStore.data.map { prefs ->
        val radarId = prefs[Keys.RADAR_ID] ?: WaveLinkCrypto.shortTag()
        StoredAppState(
            radarId = radarId,
            language = LanguageCode.fromCode(prefs[Keys.LANGUAGE]),
            themeConfig = prefs[Keys.THEME_CONFIG]?.let {
                runCatching { json.decodeFromString<ThemeConfig>(it) }.getOrNull()
            } ?: ThemeConfig(),
            deviceName = prefs[Keys.DEVICE_NAME] ?: "دکل ۱ - تکنسین",
            avatarBase64 = prefs[Keys.AVATAR_B64],
            audioSettings = prefs[Keys.AUDIO_SETTINGS]?.let {
                runCatching { json.decodeFromString<AudioSettings>(it) }.getOrNull()
            } ?: AudioSettings(),
            cameraSettings = prefs[Keys.CAMERA_SETTINGS]?.let {
                runCatching { json.decodeFromString<CameraSettings>(it) }.getOrNull()
            } ?: CameraSettings(),
            customServerUrl = prefs[Keys.SERVER_URL] ?: "",
            customStatuses = prefs[Keys.CUSTOM_STATUSES]?.let {
                runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
            } ?: emptyList(),
            trustedContacts = prefs[Keys.TRUSTED_CONTACTS]?.let {
                runCatching { json.decodeFromString<List<TrustedContact>>(it) }.getOrNull()
            } ?: emptyList(),
            callHistory = prefs[Keys.CALL_HISTORY]?.let {
                runCatching { json.decodeFromString<List<CallHistoryEntry>>(it) }.getOrNull()
            } ?: emptyList(),
            savedSession = prefs[Keys.SAVED_SESSION]?.let {
                runCatching { json.decodeFromString<SavedSession>(it) }.getOrNull()
            } ?: SavedSession()
        )
    }

    suspend fun ensureRadarId(): String {
        val current = context.dataStore.data.first()[Keys.RADAR_ID]
        if (!current.isNullOrBlank()) return current
        val generated = WaveLinkCrypto.shortTag()
        context.dataStore.edit { it[Keys.RADAR_ID] = generated }
        return generated
    }

    suspend fun setLanguage(lang: LanguageCode) {
        context.dataStore.edit { it[Keys.LANGUAGE] = lang.code }
    }

    suspend fun setThemeConfig(config: ThemeConfig) {
        context.dataStore.edit { it[Keys.THEME_CONFIG] = json.encodeToString(config) }
    }

    suspend fun setDeviceName(name: String) {
        context.dataStore.edit { it[Keys.DEVICE_NAME] = name }
    }

    suspend fun setAvatarBase64(b64: String?) {
        context.dataStore.edit { prefs ->
            if (b64.isNullOrBlank()) prefs.remove(Keys.AVATAR_B64)
            else prefs[Keys.AVATAR_B64] = b64
        }
    }

    suspend fun setAudioSettings(settings: AudioSettings) {
        context.dataStore.edit { it[Keys.AUDIO_SETTINGS] = json.encodeToString(settings) }
    }

    suspend fun setCameraSettings(settings: CameraSettings) {
        context.dataStore.edit { it[Keys.CAMERA_SETTINGS] = json.encodeToString(settings) }
    }

    suspend fun setCustomServerUrl(url: String) {
        context.dataStore.edit { it[Keys.SERVER_URL] = url.trim().trimEnd('/') }
    }

    suspend fun setCustomStatuses(list: List<String>) {
        context.dataStore.edit { it[Keys.CUSTOM_STATUSES] = json.encodeToString(list) }
    }

    suspend fun setTrustedContacts(list: List<TrustedContact>) {
        context.dataStore.edit { it[Keys.TRUSTED_CONTACTS] = json.encodeToString(list) }
    }

    suspend fun setCallHistory(list: List<CallHistoryEntry>) {
        context.dataStore.edit { it[Keys.CALL_HISTORY] = json.encodeToString(list.take(60)) }
    }

    suspend fun setSavedSession(session: SavedSession) {
        context.dataStore.edit { it[Keys.SAVED_SESSION] = json.encodeToString(session) }
    }
}
