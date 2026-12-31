package ir.freemovie.tv.stremio

import ir.freemovie.tv.core.datastore.UserPreferencesRepository
import ir.freemovie.tv.core.model.StremioAddon
import ir.freemovie.tv.core.model.StremioLibraryItem
import ir.freemovie.tv.core.model.StremioStream
import ir.freemovie.tv.core.model.StremioSubtitle
import ir.freemovie.tv.core.model.Title
import ir.freemovie.tv.core.model.TitleType
import ir.freemovie.tv.core.network.stremio.StremioAddonClient
import ir.freemovie.tv.core.network.stremio.StremioApiClient
import ir.freemovie.tv.core.network.stremio.StremioResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

data class StremioUiState(
    val isBusy: Boolean = false,
    val addons: List<StremioAddon> = emptyList(),
    val statusMessage: String? = null,
    val isError: Boolean = false,
    val isAccountConnected: Boolean = false,
    val accountEmail: String = "",
    val libraryCount: Int? = null,
    val lastSyncAtMs: Long = 0L,
)

class StremioManager(
    private val addonClient: StremioAddonClient,
    private val apiClient: StremioApiClient,
    private val prefsRepository: UserPreferencesRepository,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val addonsSerializer = ListSerializer(StremioAddon.serializer())

    private val _state = MutableStateFlow(StremioUiState())
    val state: StateFlow<StremioUiState> = _state.asStateFlow()

    suspend fun hydrate() {
        val prefs = prefsRepository.preferences.first()
        val addons = decodeAddons(prefs.stremioAddonsJson)
        _state.update {
            it.copy(
                addons = addons,
                isAccountConnected = prefs.stremioConnected && prefs.stremioAuthKey.isNotBlank(),
                accountEmail = prefs.stremioEmail,
                lastSyncAtMs = prefs.stremioLastSyncAtMs,
            )
        }
    }

    suspend fun addAddon(rawManifestUrl: String): Boolean {
        _state.update { it.copy(isBusy = true, statusMessage = null, isError = false) }
        return when (val res = addonClient.fetchManifest(rawManifestUrl)) {
            is StremioResult.Error -> {
                _state.update { it.copy(isBusy = false, statusMessage = res.message, isError = true) }
                false
            }
            is StremioResult.Success -> {
                val addon = res.data
                val prefs = prefsRepository.preferences.first()
                val current = decodeAddons(prefs.stremioAddonsJson).toMutableList()
                current.removeAll { it.id == addon.id || it.manifestUrl == addon.manifestUrl }
                current.add(addon)
                saveAddons(current)
                _state.update {
                    it.copy(
                        isBusy = false,
                        addons = current,
                        statusMessage = "افزونه «${addon.name}» با موفقیت اضافه شد.",
                        isError = false,
                    )
                }
                true
            }
        }
    }

    suspend fun toggleAddon(addonId: String) {
        val prefs = prefsRepository.preferences.first()
        val updated = decodeAddons(prefs.stremioAddonsJson).map {
            if (it.id == addonId) it.copy(enabled = !it.enabled) else it
        }
        saveAddons(updated)
        _state.update { it.copy(addons = updated) }
    }

    suspend fun removeAddon(addonId: String) {
        val prefs = prefsRepository.preferences.first()
        val updated = decodeAddons(prefs.stremioAddonsJson).filterNot { it.id == addonId }
        saveAddons(updated)
        _state.update {
            it.copy(
                addons = updated,
                statusMessage = "افزونه حذف شد.",
                isError = false,
            )
        }
    }

    suspend fun fetchStreamsForTitle(title: Title): List<StremioStream> {
        val imdbId = title.imdbId?.takeIf { it.startsWith("tt") } ?: return emptyList()
        val prefs = prefsRepository.preferences.first()
        val enabledAddons = decodeAddons(prefs.stremioAddonsJson).filter {
            it.enabled && (it.resources.isEmpty() || "stream" in it.resources)
        }
        val stremioType = if (title.type == TitleType.TV) "series" else "movie"
        val results = mutableListOf<StremioStream>()
        for (addon in enabledAddons) {
            val res = addonClient.fetchStreams(addon, stremioType, imdbId)
            if (res is StremioResult.Success) {
                results.addAll(res.data)
            }
        }
        return results
    }

    suspend fun fetchSubtitlesForTitle(title: Title): List<StremioSubtitle> {
        val imdbId = title.imdbId?.takeIf { it.startsWith("tt") } ?: return emptyList()
        val prefs = prefsRepository.preferences.first()
        val enabledAddons = decodeAddons(prefs.stremioAddonsJson).filter {
            it.enabled && (it.resources.isEmpty() || "subtitles" in it.resources)
        }
        val stremioType = if (title.type == TitleType.TV) "series" else "movie"
        val results = mutableListOf<StremioSubtitle>()
        for (addon in enabledAddons) {
            val res = addonClient.fetchSubtitles(addon, stremioType, imdbId)
            if (res is StremioResult.Success) {
                results.addAll(res.data)
            }
        }
        return results
    }

    suspend fun loginWithPassword(email: String, password: String): Boolean {
        _state.update { it.copy(isBusy = true, statusMessage = null, isError = false) }
        return when (val res = apiClient.login(email, password)) {
            is StremioResult.Error -> {
                _state.update { it.copy(isBusy = false, statusMessage = res.message, isError = true) }
                false
            }
            is StremioResult.Success -> {
                connectWithAuthKey(res.data.authKey, res.data.email)
            }
        }
    }

    suspend fun connectWithAuthKey(rawKey: String, email: String = ""): Boolean {
        val cleanKey = rawKey.trim()
        if (cleanKey.isEmpty()) {
            _state.update {
                it.copy(isBusy = false, statusMessage = "کلید authKey استریمیو را وارد کنید.", isError = true)
            }
            return false
        }
        _state.update { it.copy(isBusy = true, statusMessage = null, isError = false) }
        return when (val libRes = apiClient.getLibrary(cleanKey)) {
            is StremioResult.Error -> {
                prefsRepository.setStremioAccount(cleanKey, email, connected = false)
                _state.update {
                    it.copy(
                        isBusy = false,
                        isAccountConnected = false,
                        statusMessage = libRes.message,
                        isError = true,
                    )
                }
                false
            }
            is StremioResult.Success -> {
                val now = System.currentTimeMillis()
                prefsRepository.setStremioAccount(cleanKey, email, connected = true, lastSyncAtMs = now)
                _state.update {
                    it.copy(
                        isBusy = false,
                        isAccountConnected = true,
                        accountEmail = email,
                        libraryCount = libRes.data.size,
                        lastSyncAtMs = now,
                        statusMessage = "اتصال به حساب Stremio با موفقیت برقرار شد.",
                        isError = false,
                    )
                }
                true
            }
        }
    }

    suspend fun syncLibrary(): Boolean {
        val prefs = prefsRepository.preferences.first()
        if (prefs.stremioAuthKey.isBlank()) {
            _state.update { it.copy(statusMessage = "ابتدا به حساب Stremio متصل شوید.", isError = true) }
            return false
        }
        return connectWithAuthKey(prefs.stremioAuthKey, prefs.stremioEmail)
    }

    suspend fun addToLibrary(title: Title, posterUrl: String?): StremioResult<String> {
        val prefs = prefsRepository.preferences.first()
        val authKey = prefs.stremioAuthKey.trim()
        if (authKey.isEmpty()) {
            return StremioResult.Error("ابتدا در تنظیمات به حساب Stremio متصل شوید.", isUnauthorized = true)
        }
        val id = title.imdbId?.takeIf { it.startsWith("tt") } ?: "fm:${title.tmdbId}"
        val item = StremioLibraryItem(
            id = id,
            name = title.titleEn ?: title.title,
            type = if (title.type == TitleType.TV) "series" else "movie",
            poster = posterUrl,
            year = title.year?.toString(),
            removed = false,
        )
        return when (val res = apiClient.putLibraryItem(authKey, item)) {
            is StremioResult.Error -> res
            is StremioResult.Success -> StremioResult.Success("به کتابخانه Stremio اضافه شد.")
        }
    }

    suspend fun disconnectAccount() {
        prefsRepository.clearStremioAccount()
        _state.update {
            it.copy(
                isAccountConnected = false,
                accountEmail = "",
                libraryCount = null,
                lastSyncAtMs = 0L,
                statusMessage = "اتصال به حساب Stremio قطع شد.",
                isError = false,
            )
        }
    }

    private fun decodeAddons(raw: String): List<StremioAddon> =
        runCatching { json.decodeFromString(addonsSerializer, raw) }.getOrDefault(emptyList())

    private suspend fun saveAddons(addons: List<StremioAddon>) {
        prefsRepository.setStremioAddonsJson(json.encodeToString(addonsSerializer, addons))
    }
}
