package ir.freemovie.tv.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

object PreferredQuality {
    const val Q1080P = "1080p"
    const val Q720P = "720p"
    const val Q480P = "480p"
    const val AUTO = "auto"
    const val DEFAULT = Q1080P

    val OPTIONS: List<String> = listOf(Q1080P, Q720P, Q480P, AUTO)

    fun normalize(raw: String?): String {
        val candidate = raw?.trim()?.lowercase()
        return if (candidate in OPTIONS) candidate!! else DEFAULT
    }
}

object MetadataLanguage {
    const val EN = "en-US"
    const val FA = "fa-IR"
    const val DEFAULT = EN

    val OPTIONS: List<String> = listOf(EN, FA)

    fun normalize(raw: String?): String {
        val candidate = raw?.trim()
        return if (candidate in OPTIONS) candidate!! else DEFAULT
    }
}

data class UserPreferences(
    val language: String = "fa",
    val metadataLanguage: String = MetadataLanguage.DEFAULT,
    val preferredQuality: String = PreferredQuality.DEFAULT,
    val autoPlayNext: Boolean = true,
    val subtitleEnabled: Boolean = true,
    val subtitleLanguage: String = "fa",
    val audioLanguage: String = "fa",
    val subtitleSizeSp: Int = 22,
    val subtitleBackground: String = "semi",
    val subtitleColor: String = "white",
    val subtitleBottomMarginPercent: Int = 8,
    val subtitleDelayMs: Int = 0,
    val audioBoostDb: Int = 0,
    val downloadOnWifiOnly: Boolean = false,
    val lastUpdateCheckAtMs: Long = 0L,
    val lastUpdateDismissedAtMs: Long = 0L,
    val cachedUpdateTag: String = "",
    val cachedUpdateUrl: String = "",
    val cachedUpdateNotes: String = "",
    val tviMcpToken: String = "",
    val tviMcpConnected: Boolean = false,
    val tviMcpLastSyncAtMs: Long = 0L,
    val stremioServerEnabled: Boolean = true,
    val stremioAddonsJson: String = "[]",
    val stremioAuthKey: String = "",
    val stremioEmail: String = "",
    val stremioConnected: Boolean = false,
    val stremioLastSyncAtMs: Long = 0L,
)

private val Context.fmDataStore: DataStore<Preferences> by preferencesDataStore(name = "freemovie_prefs")

class UserPreferencesRepository(private val dataStore: DataStore<Preferences>) {
    constructor(context: Context) : this(context.fmDataStore)

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val METADATA_LANGUAGE = stringPreferencesKey("metadataLanguage")
        val PREFERRED_QUALITY = stringPreferencesKey("preferredQuality")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("autoPlayNext")
        val SUBTITLE_ENABLED = booleanPreferencesKey("subtitleEnabled")
        val SUBTITLE_LANGUAGE = stringPreferencesKey("subtitleLanguage")
        val AUDIO_LANGUAGE = stringPreferencesKey("audioLanguage")
        val SUBTITLE_SIZE_SP = intPreferencesKey("subtitleSizeSp")
        val SUBTITLE_BACKGROUND = stringPreferencesKey("subtitleBackground")
        val SUBTITLE_COLOR = stringPreferencesKey("subtitleColor")
        val SUBTITLE_BOTTOM_MARGIN = intPreferencesKey("subtitleBottomMarginPercent")
        val SUBTITLE_DELAY_MS = intPreferencesKey("subtitleDelayMs")
        val AUDIO_BOOST_DB = intPreferencesKey("audioBoostDb")
        val DOWNLOAD_ON_WIFI_ONLY = booleanPreferencesKey("downloadOnWifiOnly")
        val LAST_UPDATE_CHECK_AT_MS = longPreferencesKey("lastUpdateCheckAtMs")
        val LAST_UPDATE_DISMISSED_AT_MS = longPreferencesKey("lastUpdateDismissedAtMs")
        val CACHED_UPDATE_TAG = stringPreferencesKey("cachedUpdateTag")
        val CACHED_UPDATE_URL = stringPreferencesKey("cachedUpdateUrl")
        val CACHED_UPDATE_NOTES = stringPreferencesKey("cachedUpdateNotes")
        val TVI_MCP_TOKEN = stringPreferencesKey("tviMcpToken")
        val TVI_MCP_CONNECTED = booleanPreferencesKey("tviMcpConnected")
        val TVI_MCP_LAST_SYNC_AT_MS = longPreferencesKey("tviMcpLastSyncAtMs")
        val STREMIO_SERVER_ENABLED = booleanPreferencesKey("stremioServerEnabled")
        val STREMIO_ADDONS_JSON = stringPreferencesKey("stremioAddonsJson")
        val STREMIO_AUTH_KEY = stringPreferencesKey("stremioAuthKey")
        val STREMIO_EMAIL = stringPreferencesKey("stremioEmail")
        val STREMIO_CONNECTED = booleanPreferencesKey("stremioConnected")
        val STREMIO_LAST_SYNC_AT_MS = longPreferencesKey("stremioLastSyncAtMs")
    }

    val preferences: Flow<UserPreferences> = dataStore.data.map { prefs ->
        UserPreferences(
            language = prefs[Keys.LANGUAGE] ?: "fa",
            metadataLanguage = MetadataLanguage.normalize(prefs[Keys.METADATA_LANGUAGE]),
            preferredQuality = PreferredQuality.normalize(prefs[Keys.PREFERRED_QUALITY]),
            autoPlayNext = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
            subtitleEnabled = prefs[Keys.SUBTITLE_ENABLED] ?: true,
            subtitleLanguage = prefs[Keys.SUBTITLE_LANGUAGE] ?: "fa",
            audioLanguage = prefs[Keys.AUDIO_LANGUAGE] ?: "fa",
            subtitleSizeSp = prefs[Keys.SUBTITLE_SIZE_SP] ?: 22,
            subtitleBackground = prefs[Keys.SUBTITLE_BACKGROUND] ?: "semi",
            subtitleColor = prefs[Keys.SUBTITLE_COLOR] ?: "white",
            subtitleBottomMarginPercent = prefs[Keys.SUBTITLE_BOTTOM_MARGIN] ?: 8,
            subtitleDelayMs = prefs[Keys.SUBTITLE_DELAY_MS] ?: 0,
            audioBoostDb = prefs[Keys.AUDIO_BOOST_DB] ?: 0,
            downloadOnWifiOnly = prefs[Keys.DOWNLOAD_ON_WIFI_ONLY] ?: false,
            lastUpdateCheckAtMs = prefs[Keys.LAST_UPDATE_CHECK_AT_MS] ?: 0L,
            lastUpdateDismissedAtMs = prefs[Keys.LAST_UPDATE_DISMISSED_AT_MS] ?: 0L,
            cachedUpdateTag = prefs[Keys.CACHED_UPDATE_TAG] ?: "",
            cachedUpdateUrl = prefs[Keys.CACHED_UPDATE_URL] ?: "",
            cachedUpdateNotes = prefs[Keys.CACHED_UPDATE_NOTES] ?: "",
            tviMcpToken = prefs[Keys.TVI_MCP_TOKEN] ?: "",
            tviMcpConnected = prefs[Keys.TVI_MCP_CONNECTED] ?: false,
            tviMcpLastSyncAtMs = prefs[Keys.TVI_MCP_LAST_SYNC_AT_MS] ?: 0L,
            stremioServerEnabled = prefs[Keys.STREMIO_SERVER_ENABLED] ?: true,
            stremioAddonsJson = prefs[Keys.STREMIO_ADDONS_JSON] ?: "[]",
            stremioAuthKey = prefs[Keys.STREMIO_AUTH_KEY] ?: "",
            stremioEmail = prefs[Keys.STREMIO_EMAIL] ?: "",
            stremioConnected = prefs[Keys.STREMIO_CONNECTED] ?: false,
            stremioLastSyncAtMs = prefs[Keys.STREMIO_LAST_SYNC_AT_MS] ?: 0L,
        )
    }

    suspend fun setLanguage(language: String) {
        dataStore.edit { it[Keys.LANGUAGE] = language }
    }

    suspend fun setMetadataLanguage(language: String) {
        dataStore.edit { it[Keys.METADATA_LANGUAGE] = MetadataLanguage.normalize(language) }
    }

    suspend fun setPreferredQuality(quality: String) {
        dataStore.edit { it[Keys.PREFERRED_QUALITY] = PreferredQuality.normalize(quality) }
    }

    suspend fun setAutoPlayNext(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_PLAY_NEXT] = enabled }
    }

    suspend fun setSubtitleEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.SUBTITLE_ENABLED] = enabled }
    }

    suspend fun setSubtitleLanguage(language: String) {
        dataStore.edit { it[Keys.SUBTITLE_LANGUAGE] = language }
    }

    suspend fun setSubtitleSizeSp(sizeSp: Int) {
        dataStore.edit { it[Keys.SUBTITLE_SIZE_SP] = sizeSp.coerceIn(16, 36) }
    }

    suspend fun setSubtitleBackground(background: String) {
        dataStore.edit { it[Keys.SUBTITLE_BACKGROUND] = background }
    }

    suspend fun setSubtitleColor(color: String) {
        dataStore.edit { it[Keys.SUBTITLE_COLOR] = color }
    }

    suspend fun setAudioLanguage(language: String) {
        dataStore.edit { it[Keys.AUDIO_LANGUAGE] = language }
    }

    suspend fun setSubtitleBottomMarginPercent(percent: Int) {
        dataStore.edit { it[Keys.SUBTITLE_BOTTOM_MARGIN] = percent.coerceIn(4, 32) }
    }

    suspend fun setSubtitleDelayMs(delayMs: Int) {
        dataStore.edit { it[Keys.SUBTITLE_DELAY_MS] = delayMs.coerceIn(-10_000, 10_000) }
    }

    suspend fun setAudioBoostDb(db: Int) {
        dataStore.edit { it[Keys.AUDIO_BOOST_DB] = db.coerceIn(0, 12) }
    }

    suspend fun setDownloadOnWifiOnly(wifiOnly: Boolean) {
        dataStore.edit { it[Keys.DOWNLOAD_ON_WIFI_ONLY] = wifiOnly }
    }

    suspend fun saveUpdateCheckResult(
        checkedAtMs: Long,
        tag: String,
        url: String,
        notes: String = "",
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.LAST_UPDATE_CHECK_AT_MS] = checkedAtMs
            prefs[Keys.CACHED_UPDATE_TAG] = tag
            prefs[Keys.CACHED_UPDATE_URL] = url
            prefs[Keys.CACHED_UPDATE_NOTES] = notes
        }
    }

    suspend fun snoozeUpdatePrompt(dismissedAtMs: Long) {
        dataStore.edit { it[Keys.LAST_UPDATE_DISMISSED_AT_MS] = dismissedAtMs }
    }

    suspend fun setTviMcpToken(token: String) {
        val trimmed = token.trim()
        dataStore.edit { prefs ->
            prefs[Keys.TVI_MCP_TOKEN] = trimmed
            if (trimmed.isEmpty()) {
                prefs[Keys.TVI_MCP_CONNECTED] = false
                prefs[Keys.TVI_MCP_LAST_SYNC_AT_MS] = 0L
            }
        }
    }

    suspend fun setTviConnectionState(connected: Boolean, lastSyncAtMs: Long? = null) {
        dataStore.edit { prefs ->
            prefs[Keys.TVI_MCP_CONNECTED] = connected
            if (lastSyncAtMs != null) {
                prefs[Keys.TVI_MCP_LAST_SYNC_AT_MS] = lastSyncAtMs
            }
        }
    }

    suspend fun clearTviConnection() {
        dataStore.edit { prefs ->
            prefs[Keys.TVI_MCP_TOKEN] = ""
            prefs[Keys.TVI_MCP_CONNECTED] = false
            prefs[Keys.TVI_MCP_LAST_SYNC_AT_MS] = 0L
        }
    }

    suspend fun setStremioServerEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.STREMIO_SERVER_ENABLED] = enabled }
    }

    suspend fun setStremioAddonsJson(json: String) {
        dataStore.edit { it[Keys.STREMIO_ADDONS_JSON] = json }
    }

    suspend fun setStremioAccount(
        authKey: String,
        email: String,
        connected: Boolean,
        lastSyncAtMs: Long? = null,
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.STREMIO_AUTH_KEY] = authKey.trim()
            prefs[Keys.STREMIO_EMAIL] = email.trim()
            prefs[Keys.STREMIO_CONNECTED] = connected
            if (lastSyncAtMs != null) {
                prefs[Keys.STREMIO_LAST_SYNC_AT_MS] = lastSyncAtMs
            }
        }
    }

    suspend fun clearStremioAccount() {
        dataStore.edit { prefs ->
            prefs[Keys.STREMIO_AUTH_KEY] = ""
            prefs[Keys.STREMIO_EMAIL] = ""
            prefs[Keys.STREMIO_CONNECTED] = false
            prefs[Keys.STREMIO_LAST_SYNC_AT_MS] = 0L
        }
    }
}
