package ir.freemovie.tv.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CacheEntity::class,
        TitleEntity::class,
        DownloadLinkEntity::class,
        WatchProgressEntity::class,
        MyListEntity::class,
        DownloadTaskEntity::class,
        SearchHistoryEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class FreeMovieDatabase : RoomDatabase() {
    abstract fun cacheDao(): CacheDao
    abstract fun titleDao(): TitleDao
    abstract fun downloadLinkDao(): DownloadLinkDao
    abstract fun watchProgressDao(): WatchProgressDao
    abstract fun myListDao(): MyListDao
    abstract fun downloadTaskDao(): DownloadTaskDao
    abstract fun searchHistoryDao(): SearchHistoryDao

    companion object {
        @Volatile
        private var instance: FreeMovieDatabase? = null

        fun create(context: Context): FreeMovieDatabase = getInstance(context)

        fun getInstance(context: Context): FreeMovieDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FreeMovieDatabase::class.java,
                    "freemovie_tv.db",
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { instance = it }
            }
    }
}

object CacheTtl {
    const val CATALOG_MS: Long = 60L * 60L * 1000L       // 1 hour
    const val DETAIL_MS: Long = 30L * 60L * 1000L        // 30 min
    const val SEARCH_MS: Long = 6L * 60L * 60L * 1000L   // 6 hours
}

class CacheStore(
    private val dao: CacheDao,
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
) {
    suspend fun getFresh(key: String): String? {
        val entry = dao.get(key) ?: return null
        return entry.json.takeIf { entry.expiresAt > nowProvider() }
    }

    suspend fun getAllowStale(key: String): String? = dao.get(key)?.json

    suspend fun put(key: String, json: String, ttlMs: Long) {
        val now = nowProvider()
        dao.put(CacheEntity(key = key, json = json, expiresAt = now + ttlMs))
    }

    suspend fun purgeExpired() {
        dao.purgeExpired(nowProvider())
    }

    suspend fun delete(key: String) {
        dao.delete(key)
    }
}
