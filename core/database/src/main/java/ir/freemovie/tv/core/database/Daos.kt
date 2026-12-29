package ir.freemovie.tv.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CacheDao {
    @Query("SELECT * FROM cache WHERE `key` = :key LIMIT 1")
    suspend fun get(key: String): CacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entity: CacheEntity)

    @Query("DELETE FROM cache WHERE expires_at < :now")
    suspend fun purgeExpired(now: Long)

    @Query("DELETE FROM cache WHERE `key` = :key")
    suspend fun delete(key: String)
}

@Dao
interface TitleDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(titles: List<TitleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(title: TitleEntity)

    @Query("SELECT * FROM title WHERE tmdb_id = :tmdbId LIMIT 1")
    suspend fun getById(tmdbId: Int): TitleEntity?

    @Query("SELECT * FROM title ORDER BY updated_at DESC LIMIT :limit")
    suspend fun getRecent(limit: Int = 60): List<TitleEntity>
}

@Dao
interface DownloadLinkDao {
    @Query("SELECT * FROM download_link WHERE tmdb_id = :tmdbId AND type = :type ORDER BY fetched_at DESC")
    suspend fun getForTitle(tmdbId: Int, type: String): List<DownloadLinkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(links: List<DownloadLinkEntity>)

    @Query("DELETE FROM download_link WHERE tmdb_id = :tmdbId AND type = :type")
    suspend fun deleteForTitle(tmdbId: Int, type: String)
}

@Dao
interface WatchProgressDao {
    @Query("SELECT * FROM watch_progress ORDER BY updated_at DESC")
    fun observeAll(): Flow<List<WatchProgressEntity>>

    @Query("SELECT * FROM watch_progress ORDER BY updated_at DESC LIMIT :limit")
    fun observeRecent(limit: Int = 20): Flow<List<WatchProgressEntity>>

    @Query("SELECT * FROM watch_progress WHERE title_id = :titleId LIMIT 1")
    suspend fun get(titleId: String): WatchProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WatchProgressEntity)

    @Query("DELETE FROM watch_progress WHERE title_id = :titleId")
    suspend fun delete(titleId: String)
}

@Dao
interface MyListDao {
    @Query("SELECT * FROM my_list ORDER BY added_at DESC")
    fun observeAll(): Flow<List<MyListEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM my_list WHERE title_id = :titleId)")
    fun observeContains(titleId: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun add(entity: MyListEntity)

    @Query("DELETE FROM my_list WHERE title_id = :titleId")
    suspend fun remove(titleId: String)
}

@Dao
interface DownloadTaskDao {
    @Query("SELECT * FROM download_task ORDER BY created_at DESC")
    fun observeAll(): Flow<List<DownloadTaskEntity>>

    @Query("SELECT * FROM download_task WHERE id = :id LIMIT 1")
    suspend fun get(id: String): DownloadTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: DownloadTaskEntity)

    @Query("UPDATE download_task SET state = :state, progress = :progress, saved_bytes = :savedBytes, total_bytes = :totalBytes, local_path = :localPath WHERE id = :id")
    suspend fun updateProgress(
        id: String,
        state: String,
        progress: Int,
        savedBytes: Long,
        totalBytes: Long?,
        localPath: String?,
    )

    @Query("DELETE FROM download_task WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface SearchHistoryDao {
    @Query("SELECT * FROM search_history ORDER BY used_at DESC LIMIT :limit")
    fun observeRecent(limit: Int = 20): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SearchHistoryEntity)

    @Query("DELETE FROM search_history")
    suspend fun clear()
}
