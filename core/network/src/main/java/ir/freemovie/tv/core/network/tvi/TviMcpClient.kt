package ir.freemovie.tv.core.network.tvi

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

sealed class TviMcpResult<out T> {
    data class Success<T>(val data: T) : TviMcpResult<T>()
    data class Error(
        val message: String,
        val code: Int? = null,
        val isUnauthorized: Boolean = false,
    ) : TviMcpResult<Nothing>()
}

data class TviServerInfo(
    val name: String,
    val version: String,
    val instructions: String = "",
)

data class TviToolResponse(
    val rawText: String,
    val isError: Boolean = false,
    val payload: JsonElement? = null,
)

class TviMcpClient(
    private val httpClient: OkHttpClient,
    private val endpointUrl: String = DEFAULT_ENDPOINT_URL,
    private val json: Json = defaultJson,
) {
    private val requestId = AtomicInteger(1)

    suspend fun initialize(): TviMcpResult<TviServerInfo> {
        val params = buildJsonObject {
            put("protocolVersion", PROTOCOL_VERSION)
            put("capabilities", buildJsonObject {})
            put("clientInfo", buildJsonObject {
                put("name", CLIENT_NAME)
                put("version", CLIENT_VERSION)
            })
        }
        return when (val res = rpcCall(method = "initialize", params = params, token = null)) {
            is TviMcpResult.Error -> res
            is TviMcpResult.Success -> {
                val obj = res.data as? JsonObject
                val serverInfo = obj?.get("serverInfo")?.jsonObject
                TviMcpResult.Success(
                    TviServerInfo(
                        name = serverInfo?.get("name")?.jsonPrimitive?.contentOrNull ?: "tvi-platform-mcp",
                        version = serverInfo?.get("version")?.jsonPrimitive?.contentOrNull ?: "",
                        instructions = obj?.get("instructions")?.jsonPrimitive?.contentOrNull ?: "",
                    )
                )
            }
        }
    }

    suspend fun callTool(
        token: String,
        name: String,
        arguments: JsonObject = buildJsonObject {},
    ): TviMcpResult<TviToolResponse> {
        val cleanToken = token.trim()
        if (cleanToken.isEmpty()) {
            return TviMcpResult.Error(
                message = "توکن TVI وارد نشده است.",
                isUnauthorized = true,
            )
        }
        val params = buildJsonObject {
            put("name", name)
            put("arguments", arguments)
        }
        return when (val res = rpcCall(method = "tools/call", params = params, token = cleanToken)) {
            is TviMcpResult.Error -> res
            is TviMcpResult.Success -> {
                val obj = res.data as? JsonObject
                val isError = obj?.get("isError")?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() ?: false
                val content = obj?.get("content") as? JsonArray
                val text = content
                    ?.mapNotNull { (it as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull }
                    ?.joinToString("\n")
                    .orEmpty()
                val parsedPayload = try {
                    if (text.trimStart().startsWith("{") || text.trimStart().startsWith("[")) {
                        json.parseToJsonElement(text)
                    } else {
                        null
                    }
                } catch (_: Exception) {
                    null
                }
                if (isError) {
                    TviMcpResult.Error(message = text.ifBlank { "خطا در اجرای ابزار TVI" })
                } else {
                    TviMcpResult.Success(
                        TviToolResponse(
                            rawText = text,
                            isError = false,
                            payload = parsedPayload,
                        )
                    )
                }
            }
        }
    }

    suspend fun getMyWatchlist(token: String): TviMcpResult<TviToolResponse> =
        callTool(token = token, name = "get_my_watchlist")

    suspend fun getFavorites(token: String): TviMcpResult<TviToolResponse> =
        callTool(token = token, name = "get_favorites")

    suspend fun toggleFavorite(
        token: String,
        query: String? = null,
        showId: Int? = null,
        action: String = "toggle",
    ): TviMcpResult<TviToolResponse> {
        val args = buildJsonObject {
            put("action", action)
            if (showId != null) put("show_id", showId)
            if (!query.isNullOrBlank()) put("query", query.trim())
        }
        return callTool(token = token, name = "toggle_favorite", arguments = args)
    }

    suspend fun markMovieStatus(
        token: String,
        status: String,
        query: String? = null,
        movieId: Int? = null,
        year: Int? = null,
        rating: Int? = null,
    ): TviMcpResult<TviToolResponse> {
        val args = buildJsonObject {
            put("status", status)
            if (movieId != null) put("movie_id", movieId)
            if (!query.isNullOrBlank()) put("query", query.trim())
            if (year != null) put("year", year)
            if (rating != null) put("rating", rating.coerceIn(1, 5))
        }
        return callTool(token = token, name = "mark_movie_status", arguments = args)
    }

    suspend fun markSeriesWatched(
        token: String,
        query: String? = null,
        showId: Int? = null,
        seasons: List<Int>? = null,
        subscribe: Boolean = true,
    ): TviMcpResult<TviToolResponse> {
        val args = buildJsonObject {
            put("subscribe", subscribe)
            if (showId != null) put("show_id", showId)
            if (!query.isNullOrBlank()) put("query", query.trim())
            if (!seasons.isNullOrEmpty()) {
                put("seasons", buildJsonArray { seasons.forEach { add(JsonPrimitive(it)) } })
            }
        }
        return callTool(token = token, name = "mark_series_watched", arguments = args)
    }

    suspend fun unmarkSeriesWatched(
        token: String,
        query: String? = null,
        showId: Int? = null,
        seasons: List<Int>? = null,
    ): TviMcpResult<TviToolResponse> {
        val args = buildJsonObject {
            if (showId != null) put("show_id", showId)
            if (!query.isNullOrBlank()) put("query", query.trim())
            if (!seasons.isNullOrEmpty()) {
                put("seasons", buildJsonArray { seasons.forEach { add(JsonPrimitive(it)) } })
            }
        }
        return callTool(token = token, name = "unmark_series_watched", arguments = args)
    }

    private suspend fun rpcCall(
        method: String,
        params: JsonObject,
        token: String?,
    ): TviMcpResult<JsonElement?> = withContext(Dispatchers.IO) {
        val bodyJson = buildJsonObject {
            put("jsonrpc", "2.0")
            put("id", requestId.getAndIncrement())
            put("method", method)
            put("params", params)
        }.toString()

        val requestBuilder = Request.Builder()
            .url(endpointUrl)
            .header("Content-Type", "application/json")
            .header("Accept", "application/json, text/event-stream")
            .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))

        if (!token.isNullOrBlank()) {
            requestBuilder.header("Authorization", "Bearer $token")
        }

        try {
            httpClient.newCall(requestBuilder.build()).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (response.code == 401) {
                    val msg = extractRpcErrorMessage(rawBody) ?: "توکن TVI نامعتبر است یا منقضی شده."
                    return@withContext TviMcpResult.Error(
                        message = msg,
                        code = 401,
                        isUnauthorized = true,
                    )
                }
                if (!response.isSuccessful) {
                    val msg = extractRpcErrorMessage(rawBody) ?: "خطای سرور TVI (${response.code})"
                    return@withContext TviMcpResult.Error(message = msg, code = response.code)
                }
                val parsed = json.parseToJsonElement(rawBody).jsonObject
                val errorObj = parsed["error"] as? JsonObject
                if (errorObj != null) {
                    val code = errorObj["code"]?.jsonPrimitive?.intOrNull
                    val msg = errorObj["message"]?.jsonPrimitive?.contentOrNull ?: "خطای پروتکل MCP"
                    return@withContext TviMcpResult.Error(
                        message = msg,
                        code = code,
                        isUnauthorized = code == -32001 || code == 401,
                    )
                }
                TviMcpResult.Success(parsed["result"])
            }
        } catch (e: IOException) {
            TviMcpResult.Error(message = "خطا در اتصال به tvi.ir")
        } catch (e: Exception) {
            TviMcpResult.Error(message = e.message ?: "پاسخ نامعتبر از سرور TVI")
        }
    }

    private fun extractRpcErrorMessage(rawBody: String): String? {
        return try {
            val obj = json.parseToJsonElement(rawBody).jsonObject
            (obj["error"] as? JsonObject)?.get("message")?.jsonPrimitive?.contentOrNull
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        const val DEFAULT_ENDPOINT_URL = "https://tvi.ir/api/v1/mcp"
        const val PROTOCOL_VERSION = "2025-03-26"
        const val CLIENT_NAME = "freemovie"
        const val CLIENT_VERSION = "1.0.0"

        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val defaultJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }
    }
}
