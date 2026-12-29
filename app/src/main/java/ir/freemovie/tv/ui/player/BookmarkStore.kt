package ir.freemovie.tv.ui.player

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

@Serializable
data class PlayerBookmark(
    val id: String,
    val positionMs: Long,
    val label: String,
    val createdAt: Long,
)

/**
 * Lightweight SharedPreferences-backed bookmark store keyed by titleId (+ episode).
 * Keeps zero Room schema migrations required.
 */
class BookmarkStore(context: Context) {
    private val prefs = context.getSharedPreferences("freemovie_player_bookmarks", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val listSerializer = ListSerializer(PlayerBookmark.serializer())

    fun keyFor(titleId: String, season: Int?, episode: Int?): String = when {
        season != null && episode != null -> "$titleId:s${season}e$episode"
        else -> titleId
    }

    fun getAll(key: String): List<PlayerBookmark> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return runCatching { json.decodeFromString(listSerializer, raw) }
            .getOrDefault(emptyList())
            .sortedBy { it.positionMs }
    }

    fun add(key: String, positionMs: Long, label: String): List<PlayerBookmark> {
        val current = getAll(key).toMutableList()
        val safePos = positionMs.coerceAtLeast(0L)
        if (current.any { kotlin.math.abs(it.positionMs - safePos) < 2_000L }) {
            return current
        }
        val now = System.currentTimeMillis()
        current.add(
            PlayerBookmark(
                id = "bm_$now",
                positionMs = safePos,
                label = label,
                createdAt = now,
            ),
        )
        val sorted = current.sortedBy { it.positionMs }
        prefs.edit().putString(key, json.encodeToString(listSerializer, sorted)).apply()
        return sorted
    }

    fun remove(key: String, id: String): List<PlayerBookmark> {
        val updated = getAll(key).filterNot { it.id == id }
        prefs.edit().putString(key, json.encodeToString(listSerializer, updated)).apply()
        return updated
    }
}
