package ir.freemovie.tv.remote

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class TvHttpResult<T>(
    val ok: Boolean,
    val statusCode: Int,
    val data: T? = null,
    val error: String = "",
)

class TvConnectClient {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun baseUrl(host: String, port: Int): String = normalizeBaseUrl(host, port)

    fun health(host: String, port: Int): TvHttpResult<RemoteHealthResponse> =
        get("${baseUrl(host, port)}/api/v1/health", token = null) { json.decodeFromString(it) }

    fun pair(host: String, port: Int, pin: String, deviceName: String): TvHttpResult<RemotePairResponse> {
        val payload = json.encodeToString(RemotePairRequest(pin = pin.trim(), deviceName = deviceName))
        return post("${baseUrl(host, port)}/api/v1/pair", payload, token = null) {
            json.decodeFromString(it)
        }
    }

    fun fetchState(host: String, port: Int, token: String): TvHttpResult<RemoteStateResponse> =
        get("${baseUrl(host, port)}/api/v1/state", token = token) { json.decodeFromString(it) }

    fun sendDpad(host: String, port: Int, token: String, key: String): TvHttpResult<RemoteOkResponse> =
        post("${baseUrl(host, port)}/api/v1/dpad", json.encodeToString(RemoteDpadRequest(key = key)), token) {
            json.decodeFromString(it)
        }

    fun navigate(host: String, port: Int, token: String, route: String): TvHttpResult<RemoteOkResponse> =
        post("${baseUrl(host, port)}/api/v1/navigate", json.encodeToString(RemoteNavigateRequest(route = route)), token) {
            json.decodeFromString(it)
        }

    fun sendText(
        host: String,
        port: Int,
        token: String,
        text: String,
        submit: Boolean = false,
        keyAction: String? = null,
    ): TvHttpResult<RemoteOkResponse> =
        post(
            "${baseUrl(host, port)}/api/v1/text",
            json.encodeToString(RemoteTextRequest(text = text, submit = submit, keyAction = keyAction)),
            token,
        ) { json.decodeFromString(it) }

    fun sendPlayback(
        host: String,
        port: Int,
        token: String,
        request: RemotePlaybackRequest,
    ): TvHttpResult<RemoteOkResponse> =
        post("${baseUrl(host, port)}/api/v1/playback", json.encodeToString(request), token) {
            json.decodeFromString(it)
        }

    fun cast(
        host: String,
        port: Int,
        token: String,
        request: RemoteCastRequest,
    ): TvHttpResult<RemoteOkResponse> =
        post("${baseUrl(host, port)}/api/v1/cast", json.encodeToString(request), token) {
            json.decodeFromString(it)
        }

    fun modifyQueue(
        host: String,
        port: Int,
        token: String,
        request: RemoteQueueModifyRequest,
    ): TvHttpResult<RemoteQueueResponse> =
        post("${baseUrl(host, port)}/api/v1/queue", json.encodeToString(request), token) {
            json.decodeFromString(it)
        }

    fun syncMerge(
        host: String,
        port: Int,
        token: String,
        request: RemoteSyncMergeRequest,
    ): TvHttpResult<RemoteSyncSnapshotResponse> =
        post("${baseUrl(host, port)}/api/v1/sync/merge", json.encodeToString(request), token, readTimeoutMs = 10_000) {
            json.decodeFromString(it)
        }

    private fun <T> get(
        urlStr: String,
        token: String?,
        readTimeoutMs: Int = 4_000,
        decode: (String) -> T,
    ): TvHttpResult<T> = execute("GET", urlStr, null, token, readTimeoutMs, decode)

    private fun <T> post(
        urlStr: String,
        body: String,
        token: String?,
        readTimeoutMs: Int = 5_000,
        decode: (String) -> T,
    ): TvHttpResult<T> = execute("POST", urlStr, body, token, readTimeoutMs, decode)

    private fun <T> execute(
        method: String,
        urlStr: String,
        body: String?,
        token: String?,
        readTimeoutMs: Int,
        decode: (String) -> T,
    ): TvHttpResult<T> {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 3_500
                readTimeout = readTimeoutMs
                useCaches = false
                setRequestProperty("Accept", "application/json")
                if (!token.isNullOrBlank()) {
                    setRequestProperty("X-FM-Token", token)
                }
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    val bytes = body.toByteArray(Charsets.UTF_8)
                    setFixedLengthStreamingMode(bytes.size)
                    outputStream.use { it.write(bytes) }
                }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() } }.orEmpty()
            if (code in 200..299) {
                val parsed = runCatching { decode(text) }.getOrNull()
                if (parsed != null) {
                    TvHttpResult(ok = true, statusCode = code, data = parsed)
                } else {
                    TvHttpResult(ok = false, statusCode = code, error = "invalid_response")
                }
            } else {
                val err = runCatching { json.decodeFromString<RemoteErrorResponse>(text).error }.getOrNull()
                    ?: runCatching { json.decodeFromString<RemotePairResponse>(text).error }.getOrNull()
                    ?: "http_$code"
                TvHttpResult(ok = false, statusCode = code, error = err)
            }
        } catch (_: Exception) {
            TvHttpResult(ok = false, statusCode = 0, error = "network_error")
        } finally {
            conn?.disconnect()
        }
    }

    companion object {
        fun normalizeBaseUrl(host: String, port: Int): String {
            val cleanHost = host.trim()
                .removePrefix("http://")
                .removePrefix("https://")
                .substringBefore("/")
                .substringBefore(":")
            val safePort = port.takeIf { it in 1..65535 } ?: RemoteServer.DEFAULT_PORT
            return "http://$cleanHost:$safePort"
        }

        fun parseHostAndPort(rawInput: String, defaultPort: Int = RemoteServer.DEFAULT_PORT): Pair<String, Int>? {
            val cleaned = rawInput.trim()
                .removePrefix("http://")
                .removePrefix("https://")
                .substringBefore("/")
                .trim()
            if (cleaned.isEmpty()) return null
            val parts = cleaned.split(":")
            val host = parts[0].trim()
            if (host.isEmpty()) return null
            val port = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..65535 } ?: defaultPort
            return host to port
        }
    }
}
