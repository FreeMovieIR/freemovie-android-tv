package ir.freemovie.tv.data

import android.content.Context
import android.os.StatFs
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ir.freemovie.tv.core.database.DownloadTaskDao
import ir.freemovie.tv.core.database.DownloadTaskEntity
import ir.freemovie.tv.core.model.DownloadState
import ir.freemovie.tv.core.model.DownloadTask
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.io.File
import java.io.FileOutputStream

class DownloadRepository(
    private val context: Context,
    private val downloadTaskDao: DownloadTaskDao,
) {
    val tasks: Flow<List<DownloadTask>> = downloadTaskDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    fun hasEnoughStorage(requiredBytes: Long = MIN_FREE_BYTES): Boolean {
        val dir = context.getExternalFilesDir(null) ?: context.filesDir
        val stat = StatFs(dir.path)
        return stat.availableBytes >= requiredBytes
    }

    suspend fun enqueueDownload(
        titleId: String,
        quality: String,
        url: String,
        seasonNumber: Int? = null,
        episodeNumber: Int? = null,
    ): Boolean {
        if (!hasEnoughStorage()) return false
        val safeId = DownloadWorker.sanitizeTaskId(
            "${titleId}_${quality}_${seasonNumber ?: 0}_${episodeNumber ?: 0}",
        )
        val entity = DownloadTaskEntity(
            id = safeId,
            titleId = titleId,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
            quality = quality,
            url = url,
            localPath = null,
            state = DownloadState.QUEUED.name,
            progress = 0,
            totalBytes = null,
            savedBytes = 0,
            createdAt = System.currentTimeMillis(),
        )
        downloadTaskDao.upsert(entity)
        val work = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(Data.Builder().putString(DownloadWorker.KEY_TASK_ID, safeId).build())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(safeId, ExistingWorkPolicy.KEEP, work)
        return true
    }

    suspend fun pauseDownload(taskId: String) {
        WorkManager.getInstance(context).cancelUniqueWork(taskId)
        val existing = downloadTaskDao.get(taskId) ?: return
        downloadTaskDao.updateProgress(
            id = taskId,
            state = DownloadState.PAUSED.name,
            progress = existing.progress,
            savedBytes = existing.savedBytes,
            totalBytes = existing.totalBytes,
            localPath = existing.localPath,
        )
    }

    suspend fun resumeDownload(taskId: String) {
        val existing = downloadTaskDao.get(taskId) ?: return
        downloadTaskDao.updateProgress(
            id = taskId,
            state = DownloadState.QUEUED.name,
            progress = existing.progress,
            savedBytes = existing.savedBytes,
            totalBytes = existing.totalBytes,
            localPath = existing.localPath,
        )
        val work = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(Data.Builder().putString(DownloadWorker.KEY_TASK_ID, taskId).build())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(taskId, ExistingWorkPolicy.REPLACE, work)
    }

    suspend fun deleteDownload(taskId: String) {
        WorkManager.getInstance(context).cancelUniqueWork(taskId)
        val existing = downloadTaskDao.get(taskId)
        existing?.localPath?.let { path ->
            runCatching { File(path).delete() }
        }
        downloadTaskDao.delete(taskId)
    }

    companion object {
        const val MIN_FREE_BYTES: Long = 200L * 1024L * 1024L
    }
}

class DownloadWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params), KoinComponent {
    private val downloadTaskDao: DownloadTaskDao by inject()
    private val okHttpClient: OkHttpClient by inject()

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val taskId = inputData.getString(KEY_TASK_ID) ?: return@withContext Result.failure()
        val task = downloadTaskDao.get(taskId) ?: return@withContext Result.failure()

        val targetDir = File(applicationContext.getExternalFilesDir(null) ?: applicationContext.filesDir, "downloads")
        if (!targetDir.exists()) targetDir.mkdirs()
        val safeFileName = "${sanitizeTaskId(taskId)}${resolveExtension(task.url)}"
        val outFile = File(targetDir, safeFileName)
        if (!outFile.canonicalPath.startsWith(targetDir.canonicalPath + File.separator)) {
            downloadTaskDao.updateProgress(
                taskId, DownloadState.FAILED.name, task.progress, 0L, task.totalBytes, null,
            )
            return@withContext Result.failure()
        }

        val existingBytes = if (outFile.exists()) outFile.length() else 0L
        val requestBuilder = Request.Builder().url(task.url)
        if (existingBytes > 0L) {
            requestBuilder.header("Range", "bytes=$existingBytes-")
        }

        try {
            okHttpClient.newCall(requestBuilder.build()).execute().use { response ->
                if (response.code == 416 && existingBytes > 0L) {
                    downloadTaskDao.updateProgress(
                        taskId, DownloadState.DONE.name, 100, existingBytes, existingBytes, outFile.absolutePath,
                    )
                    return@withContext Result.success()
                }
                if (!response.isSuccessful) {
                    downloadTaskDao.updateProgress(
                        taskId, DownloadState.FAILED.name, task.progress, existingBytes, task.totalBytes, outFile.absolutePath,
                    )
                    return@withContext Result.failure()
                }
                val body = response.body
                if (body == null) {
                    downloadTaskDao.updateProgress(
                        taskId, DownloadState.FAILED.name, task.progress, existingBytes, task.totalBytes, outFile.absolutePath,
                    )
                    return@withContext Result.failure()
                }
                val contentLength = body.contentLength()
                val append = response.code == 206
                val total = if (append && contentLength > 0) existingBytes + contentLength else contentLength.takeIf { it > 0 }
                var saved = if (append) existingBytes else 0L
                var lastReported = -1
                FileOutputStream(outFile, append).use { fos ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            if (isStopped) {
                                val pct = if (total != null && total > 0) ((saved * 100) / total).toInt().coerceIn(0, 100) else 0
                                downloadTaskDao.updateProgress(taskId, DownloadState.PAUSED.name, pct, saved, total, outFile.absolutePath)
                                return@withContext Result.success()
                            }
                            val read = input.read(buffer)
                            if (read == -1) break
                            fos.write(buffer, 0, read)
                            saved += read
                            val pct = if (total != null && total > 0) ((saved * 100) / total).toInt().coerceIn(0, 99) else 0
                            if (pct != lastReported && (pct % 2 == 0 || lastReported < 0)) {
                                lastReported = pct
                                downloadTaskDao.updateProgress(taskId, DownloadState.RUNNING.name, pct, saved, total, outFile.absolutePath)
                            }
                        }
                    }
                }
                downloadTaskDao.updateProgress(taskId, DownloadState.DONE.name, 100, saved, total ?: saved, outFile.absolutePath)
                Result.success()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            downloadTaskDao.updateProgress(taskId, DownloadState.FAILED.name, task.progress, outFile.length(), task.totalBytes, outFile.absolutePath)
            Result.failure()
        }
    }

    companion object {
        const val KEY_TASK_ID = "task_id"
        private val SAFE_ID_REGEX = Regex("[^A-Za-z0-9._-]")
        private val ALLOWED_EXTENSIONS = setOf(".mp4", ".mkv", ".webm", ".m4v", ".mov", ".avi", ".ts")

        fun sanitizeTaskId(raw: String): String =
            raw.replace(SAFE_ID_REGEX, "_")
                .replace("..", "_")
                .trim('_')
                .ifBlank { "download" }
                .take(120)

        fun resolveExtension(url: String): String {
            val cleanPath = url.substringBefore('?').substringBefore('#').lowercase()
            val dotIdx = cleanPath.lastIndexOf('.')
            if (dotIdx == -1 || dotIdx < cleanPath.lastIndexOf('/')) return ".mp4"
            val ext = cleanPath.substring(dotIdx)
            return if (ext in ALLOWED_EXTENSIONS) ext else ".mp4"
        }
    }
}
