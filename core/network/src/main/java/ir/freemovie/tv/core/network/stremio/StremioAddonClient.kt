package ir.freemovie.tv.core.network.stremio

import ir.freemovie.tv.core.model.StremioAddon
import ir.freemovie.tv.core.model.StremioStream
import ir.freemovie.tv.core.model.StremioSubtitle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

sealed class StremioResult<out T> {
    data class Success<T>(val data: T) : StremioResult<T>()
    data class Error(
        val message: String,
        val code: Int? = null,
        val isUnauthorized: Boolean = false,
    ) : StremioResult<Nothing>()
}

class StremioAddonClient(
    private val httpClient: OkHttpClient,
    private val json: Json = defaultJson,
) {
    suspend fun fetchManifest(rawUrl: String): StremioResult<StremioAddon> = withContext(Dispatchers.IO) {
        val manifestUrl = normalizeManifestUrl(rawUrl)
            ?: return@withContext StremioResult.Error("آدرس manifest.json نامعتبر است. فقط http://، https:// یا stremio:// پشتیبانی می‌شود.")

        val request = Request.Builder()
            .url(manifestUrl)
            .header("Accept", "application/json")
            .get()
            .build()

        try {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext StremioResult.Error("خطا در دریافت manifest افزونه (${response.code})", response.code)
                }
                val obj = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
                    ?: return@withContext StremioResult.Error("پاسخ manifest افزونه JSON معتبر نیست.")
                val id = obj["id"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                val name = obj["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (id.isEmpty() || name.isEmpty()) {
                    return@withContext StremioResult.Error("فیلد id یا name در manifest افزونه یافت نشد.")
                }
                val version = obj["version"]?.jsonPrimitive?.contentOrNull ?: "1.0.0"
                val description = obj["description"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val resources = parseResources(obj["resources"] as? JsonArray)
                val types = parseStringList(obj["types"] as? JsonArray)
                val baseUrl = manifestUrl.removeSuffix("/manifest.json").trimEnd('/')

                StremioResult.Success(
                    StremioAddon(
                        id = id,
                        name = name,
                        version = version,
                        description = description,
                        manifestUrl = manifestUrl,
                        baseUrl = baseUrl,
                        resources = resources,
                        types = types,
                        enabled = true,
                    )
                )
            }
        } catch (e: IOException) {
            StremioResult.Error("خطا در اتصال به افزونه Stremio: ${e.message ?: "network error"}")
        } catch (e: IllegalArgumentException) {
            StremioResult.Error("آدرس افزونه نامعتبر است.")
        }
    }

    suspend fun fetchStreams(
        addon: StremioAddon,
        type: String,
        id: String,
    ): StremioResult<List<StremioStream>> = withContext(Dispatchers.IO) {
        val stremioType = normalizeType(type)
        val cleanId = id.trim()
        if (cleanId.isEmpty()) return@withContext StremioResult.Success(emptyList())
        val url = "${addon.baseUrl.trimEnd('/')}/stream/$stremioType/$cleanId.json"
        val request = Request.Builder().url(url).header("Accept", "application/json").get().build()
        try {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext StremioResult.Error("خطا در دریافت استریم از ${addon.name} (${response.code})", response.code)
                }
                val obj = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
                    ?: return@withContext StremioResult.Error("پاسخ استریم نامعتبر است.")
                val arr = obj["streams"] as? JsonArray ?: return@withContext StremioResult.Success(emptyList())
                val streams = arr.mapNotNull { elem ->
                    val s = elem as? JsonObject ?: return@mapNotNull null
                    val streamUrl = s["url"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                    val infoHash = s["infoHash"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                    val externalUrl = s["externalUrl"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                    if (streamUrl == null && infoHash == null && externalUrl == null) return@mapNotNull null
                    StremioStream(
                        url = streamUrl,
                        infoHash = infoHash,
                        externalUrl = externalUrl,
                        name = s["name"]?.jsonPrimitive?.contentOrNull,
                        title = s["title"]?.jsonPrimitive?.contentOrNull,
                        description = s["description"]?.jsonPrimitive?.contentOrNull,
                        addonName = addon.name,
                    )
                }
                StremioResult.Success(streams)
            }
        } catch (_: IOException) {
            StremioResult.Error("خطا در اتصال به افزونه ${addon.name}")
        } catch (_: IllegalArgumentException) {
            StremioResult.Error("آدرس استریم افزونه نامعتبر است.")
        }
    }

    suspend fun fetchSubtitles(
        addon: StremioAddon,
        type: String,
        id: String,
    ): StremioResult<List<StremioSubtitle>> = withContext(Dispatchers.IO) {
        val stremioType = normalizeType(type)
        val cleanId = id.trim()
        if (cleanId.isEmpty()) return@withContext StremioResult.Success(emptyList())
        val url = "${addon.baseUrl.trimEnd('/')}/subtitles/$stremioType/$cleanId.json"
        val request = Request.Builder().url(url).header("Accept", "application/json").get().build()
        try {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext StremioResult.Error("خطا در دریافت زیرنویس از ${addon.name} (${response.code})", response.code)
                }
                val obj = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
                    ?: return@withContext StremioResult.Error("پاسخ زیرنویس نامعتبر است.")
                val arr = obj["subtitles"] as? JsonArray ?: return@withContext StremioResult.Success(emptyList())
                val subs = arr.mapNotNull { elem ->
                    val s = elem as? JsonObject ?: return@mapNotNull null
                    val subUrl = s["url"]?.jsonPrimitive?.contentOrNull?.takeIf {
                        it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
                    } ?: return@mapNotNull null
                    StremioSubtitle(
                        id = s["id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        url = subUrl,
                        lang = s["lang"]?.jsonPrimitive?.contentOrNull ?: "und",
                        addonName = addon.name,
                    )
                }
                StremioResult.Success(subs)
            }
        } catch (_: IOException) {
            StremioResult.Error("خطا در اتصال به افزونه ${addon.name}")
        } catch (_: IllegalArgumentException) {
            StremioResult.Error("آدرس زیرنویس افزونه نامعتبر است.")
        }
    }

    private fun parseResources(arr: JsonArray?): List<String> {
        if (arr == null) return emptyList()
        return arr.mapNotNull { elem ->
            when (elem) {
                is JsonPrimitive -> elem.contentOrNull
                is JsonObject -> elem["name"]?.jsonPrimitive?.contentOrNull
                else -> null
            }?.trim()?.takeIf { it.isNotEmpty() }
        }.distinct()
    }

    private fun parseStringList(arr: JsonArray?): List<String> {
        if (arr == null) return emptyList()
        return arr.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { s -> s.isNotEmpty() } }
            .distinct()
    }

    companion object {
        private val defaultJson = Json { ignoreUnknownKeys = true }

        fun normalizeType(type: String): String = when (type.trim().lowercase()) {
            "tv", "series", "show" -> "series"
            else -> "movie"
        }

        fun normalizeManifestUrl(raw: String): String? {
            var trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            if (trimmed.startsWith("stremio://", ignoreCase = true)) {
                trimmed = "https://" + trimmed.substring("stremio://".length)
            }
            if (!trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("https://", ignoreCase = true)) {
                return null
            }
            val withoutQuery = trimmed.substringBefore("?").trimEnd('/')
            return if (withoutQuery.endsWith("/manifest.json", ignoreCase = true)) {
                trimmed
            } else {
                "$withoutQuery/manifest.json"
            }
        }
    }
}
