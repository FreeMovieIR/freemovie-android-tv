package ir.freemovie.tv.tvi

import ir.freemovie.tv.core.datastore.UserPreferencesRepository
import ir.freemovie.tv.core.network.tvi.TviMcpClient
import ir.freemovie.tv.core.network.tvi.TviMcpResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

data class TviUiState(
    val isBusy: Boolean = false,
    val isConnected: Boolean = false,
    val lastSyncAtMs: Long = 0L,
    val statusMessage: String? = null,
    val isError: Boolean = false,
    val watchlistCount: Int? = null,
    val favoritesCount: Int? = null,
    val serverVersion: String? = null,
)

class TviSyncManager(
    private val client: TviMcpClient,
    private val prefsRepository: UserPreferencesRepository,
) {
    private val _state = MutableStateFlow(TviUiState())
    val state: StateFlow<TviUiState> = _state.asStateFlow()

    suspend fun connectAndTest(rawToken: String): Boolean {
        val token = rawToken.trim()
        if (token.isEmpty()) {
            _state.update {
                it.copy(
                    isBusy = false,
                    isConnected = false,
                    statusMessage = "لطفاً توکن TVI خود را وارد کنید.",
                    isError = true,
                )
            }
            return false
        }

        _state.update { it.copy(isBusy = true, statusMessage = null, isError = false) }
        val initResult = client.initialize()
        val version = (initResult as? TviMcpResult.Success)?.data?.version

        when (val watchRes = client.getMyWatchlist(token)) {
            is TviMcpResult.Error -> {
                prefsRepository.setTviConnectionState(connected = false)
                _state.update {
                    it.copy(
                        isBusy = false,
                        isConnected = false,
                        statusMessage = watchRes.message,
                        isError = true,
                    )
                }
                return false
            }
            is TviMcpResult.Success -> {
                val now = System.currentTimeMillis()
                prefsRepository.setTviMcpToken(token)
                prefsRepository.setTviConnectionState(connected = true, lastSyncAtMs = now)
                val favCount = fetchFavoritesCount(token)
                val watchCount = extractCollectionCount(watchRes.data.payload, "watchlist", "movies", "shows", "items")
                _state.update {
                    it.copy(
                        isBusy = false,
                        isConnected = true,
                        lastSyncAtMs = now,
                        watchlistCount = watchCount,
                        favoritesCount = favCount,
                        serverVersion = version,
                        statusMessage = "اتصال به TVI با موفقیت برقرار شد.",
                        isError = false,
                    )
                }
                return true
            }
        }
    }

    suspend fun disconnect() {
        prefsRepository.clearTviConnection()
        _state.value = TviUiState(statusMessage = "اتصال به TVI قطع شد.")
    }

    suspend fun syncNow(): Boolean {
        val token = prefsRepository.preferences.first().tviMcpToken.trim()
        if (token.isEmpty()) {
            _state.update {
                it.copy(
                    isConnected = false,
                    statusMessage = "ابتدا توکن TVI را در تنظیمات وارد کنید.",
                    isError = true,
                )
            }
            return false
        }
        return connectAndTest(token)
    }

    suspend fun toggleFavorite(titleQuery: String, action: String = "toggle"): TviMcpResult<String> {
        val token = prefsRepository.preferences.first().tviMcpToken.trim()
        if (token.isEmpty()) return TviMcpResult.Error("توکن TVI تنظیم نشده است.", isUnauthorized = true)
        return when (val res = client.toggleFavorite(token = token, query = titleQuery, action = action)) {
            is TviMcpResult.Error -> res
            is TviMcpResult.Success -> TviMcpResult.Success(
                when (action) {
                    "add" -> "به علاقه‌مندی‌های TVI اضافه شد."
                    "remove" -> "از علاقه‌مندی‌های TVI حذف شد."
                    else -> "وضعیت علاقه‌مندی در TVI به‌روزرسانی شد."
                }
            )
        }
    }

    suspend fun markMovieStatus(
        titleQuery: String,
        status: String,
        year: Int? = null,
        rating: Int? = null,
    ): TviMcpResult<String> {
        val token = prefsRepository.preferences.first().tviMcpToken.trim()
        if (token.isEmpty()) return TviMcpResult.Error("توکن TVI تنظیم نشده است.", isUnauthorized = true)
        return when (val res = client.markMovieStatus(token, status, query = titleQuery, year = year, rating = rating)) {
            is TviMcpResult.Error -> res
            is TviMcpResult.Success -> TviMcpResult.Success(
                when (status) {
                    "watched" -> "در TVI به‌عنوان دیده‌شده ثبت شد."
                    "watchlist" -> "به واچ‌لیست TVI اضافه شد."
                    "remove" -> "از کتابخانه TVI حذف شد."
                    else -> "در TVI ذخیره شد."
                }
            )
        }
    }

    suspend fun markSeriesWatched(titleQuery: String, subscribe: Boolean = true): TviMcpResult<String> {
        val token = prefsRepository.preferences.first().tviMcpToken.trim()
        if (token.isEmpty()) return TviMcpResult.Error("توکن TVI تنظیم نشده است.", isUnauthorized = true)
        return when (val res = client.markSeriesWatched(token, query = titleQuery, subscribe = subscribe)) {
            is TviMcpResult.Error -> res
            is TviMcpResult.Success -> TviMcpResult.Success("سریال در TVI به‌عنوان دیده‌شده ثبت شد.")
        }
    }

    suspend fun unmarkSeriesWatched(titleQuery: String): TviMcpResult<String> {
        val token = prefsRepository.preferences.first().tviMcpToken.trim()
        if (token.isEmpty()) return TviMcpResult.Error("توکن TVI تنظیم نشده است.", isUnauthorized = true)
        return when (val res = client.unmarkSeriesWatched(token, query = titleQuery)) {
            is TviMcpResult.Error -> res
            is TviMcpResult.Success -> TviMcpResult.Success("وضعیت تماشای سریال در TVI لغو شد.")
        }
    }

    private suspend fun fetchFavoritesCount(token: String): Int? {
        return when (val favRes = client.getFavorites(token)) {
            is TviMcpResult.Success -> extractCollectionCount(favRes.data.payload, "items", "favorites", "shows")
            is TviMcpResult.Error -> null
        }
    }

    private fun extractCollectionCount(payload: Any?, vararg keys: String): Int? {
        val obj = payload as? JsonObject ?: return null
        for (key in keys) {
            val value = obj[key]
            if (value is JsonArray) return value.size
            if (value is JsonObject && value["items"] is JsonArray) {
                return (value["items"] as JsonArray).size
            }
        }
        val nested = obj["data"] as? JsonObject
        if (nested != null) {
            for (key in keys) {
                val value = nested[key]
                if (value is JsonArray) return value.size
            }
        }
        return obj["total"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
    }
}
