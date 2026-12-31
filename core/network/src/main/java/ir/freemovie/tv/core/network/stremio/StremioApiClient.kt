package ir.freemovie.tv.core.network.stremio

import ir.freemovie.tv.core.model.StremioLibraryItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class StremioLoginSession(
    val authKey: String,
    val email: String,
)

class StremioApiClient(
    private val httpClient: OkHttpClient,
    private val baseUrl: String = DEFAULT_API_BASE_URL,
    private val json: Json = defaultJson,
) {
    suspend fun login(email: String, password: String): StremioResult<StremioLoginSession> =
        withContext(Dispatchers.IO) {
            val cleanEmail = email.trim()
            if (cleanEmail.isEmpty() || password.isEmpty()) {
                return@withContext StremioResult.Error("ایمیل و رمز عبور Stremio را وارد کنید.")
            }
            val payload = buildJsonObject {
                put("type", "Login")
                put("email", cleanEmail)
                put("password", password)
                put("facebook", false)
            }.toString()

            when (val res = post("login", payload)) {
                is StremioResult.Error -> res
                is StremioResult.Success -> {
                    val resultObj = res.data["result"] as? JsonObject
                    val authKey = resultObj?.get("authKey")?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    val userEmail = (resultObj?.get("user") as? JsonObject)
                        ?.get("email")?.jsonPrimitive?.contentOrNull
                        ?.takeIf { it.isNotBlank() } ?: cleanEmail
                    if (authKey.isEmpty()) {
                        StremioResult.Error("ورود به Stremio ناموفق بود؛ authKey دریافت نشد.", isUnauthorized = true)
                    } else {
                        StremioResult.Success(StremioLoginSession(authKey = authKey, email = userEmail))
                    }
                }
            }
        }

    suspend fun getLibrary(authKey: String): StremioResult<List<StremioLibraryItem>> =
        withContext(Dispatchers.IO) {
            val cleanKey = authKey.trim()
            if (cleanKey.isEmpty()) {
                return@withContext StremioResult.Error("کلید اتصال Stremio تنظیم نشده است.", isUnauthorized = true)
            }
            val payload = buildJsonObject {
                put("authKey", cleanKey)
                put("collection", "libraryItem")
                put("ids", buildJsonArray {})
                put("all", true)
            }.toString()

            when (val res = post("datastoreGet", payload)) {
                is StremioResult.Error -> res
                is StremioResult.Success -> {
                    val arr = res.data["result"] as? JsonArray ?: return@withContext StremioResult.Success(emptyList())
                    val items = arr.mapNotNull { elem ->
                        val o = elem as? JsonObject ?: return@mapNotNull null
                        val id = o["_id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        val name = o["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        val type = o["type"]?.jsonPrimitive?.contentOrNull ?: "movie"
                        StremioLibraryItem(
                            id = id,
                            name = name,
                            type = type,
                            poster = o["poster"]?.jsonPrimitive?.contentOrNull,
                            year = o["year"]?.jsonPrimitive?.contentOrNull,
                            removed = o["removed"]?.jsonPrimitive?.booleanOrNull ?: false,
                            temp = o["temp"]?.jsonPrimitive?.booleanOrNull ?: false,
                            ctime = o["_ctime"]?.jsonPrimitive?.contentOrNull,
                            mtime = o["_mtime"]?.jsonPrimitive?.contentOrNull,
                        )
                    }.filter { !it.removed }
                    StremioResult.Success(items)
                }
            }
        }

    suspend fun putLibraryItem(authKey: String, item: StremioLibraryItem): StremioResult<Boolean> =
        withContext(Dispatchers.IO) {
            val cleanKey = authKey.trim()
            if (cleanKey.isEmpty()) {
                return@withContext StremioResult.Error("کلید اتصال Stremio تنظیم نشده است.", isUnauthorized = true)
            }
            val nowIso = currentIsoUtc()
            val payload = buildJsonObject {
                put("authKey", cleanKey)
                put("collection", "libraryItem")
                put("changes", buildJsonArray {
                    add(
                        buildJsonObject {
                            put("_id", item.id)
                            put("name", item.name)
                            put("type", StremioAddonClient.normalizeType(item.type))
                            item.poster?.let { put("poster", it) }
                            item.year?.let { put("year", it) }
                            put("removed", item.removed)
                            put("temp", item.temp)
                            put("_ctime", item.ctime ?: nowIso)
                            put("_mtime", nowIso)
                        }
                    )
                })
            }.toString()

            when (val res = post("datastorePut", payload)) {
                is StremioResult.Error -> res
                is StremioResult.Success -> StremioResult.Success(true)
            }
        }

    private fun post(endpoint: String, bodyJson: String): StremioResult<JsonObject> {
        val url = "${baseUrl.trimEnd('/')}/$endpoint"
        val request = Request.Builder()
            .url(url)
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        return try {
            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (response.code == 401 || response.code == 403) {
                    return StremioResult.Error("کلید یا اطلاعات ورود Stremio نامعتبر است.", response.code, isUnauthorized = true)
                }
                if (!response.isSuccessful) {
                    return StremioResult.Error("خطای سرور Stremio (${response.code})", response.code)
                }
                val parsed = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
                    ?: return StremioResult.Error("پاسخ سرور Stremio نامعتبر است.")
                val errorObj = parsed["error"] as? JsonObject
                if (errorObj != null) {
                    val msg = errorObj["message"]?.jsonPrimitive?.contentOrNull ?: "خطای API استریمیو"
                    val code = errorObj["code"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
                    return StremioResult.Error(msg, code, isUnauthorized = code == 1 || code == 2 || code == 401)
                }
                StremioResult.Success(parsed)
            }
        } catch (_: IOException) {
            StremioResult.Error("خطا در اتصال به api.strem.io")
        }
    }

    private fun currentIsoUtc(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }

    companion object {
        const val DEFAULT_API_BASE_URL = "https://api.strem.io/api"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val defaultJson = Json { ignoreUnknownKeys = true }
    }
}
