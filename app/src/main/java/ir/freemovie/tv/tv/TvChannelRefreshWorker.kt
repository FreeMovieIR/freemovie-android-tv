package ir.freemovie.tv.tv

import android.content.Context
import android.os.Build
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ir.freemovie.tv.core.network.AppResult
import ir.freemovie.tv.data.CatalogRepository
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.concurrent.TimeUnit

/**
 * Keeps the Android TV Home Screen Preview Channels fresh with
 * newest & trending movies and series.
 */
class TvChannelRefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params), KoinComponent {

    private val catalogRepository: CatalogRepository by inject()

    override suspend fun doWork(): Result {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return Result.success()
        return when (val res = catalogRepository.loadHomeCatalog(forceRefresh = false)) {
            is AppResult.Success -> {
                TvChannelsHelper.publishCatalog(
                    context = applicationContext,
                    catalog = res.data,
                    imageConfig = catalogRepository.config,
                )
                Result.success()
            }
            is AppResult.Failure -> Result.retry()
        }
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "fm_tv_channels_periodic_refresh"
        private const val ONE_TIME_WORK_NAME = "fm_tv_channels_sync_now"

        fun schedulePeriodic(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<TvChannelRefreshWorker>(6, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }

        fun enqueueOneTime(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<TvChannelRefreshWorker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                ONE_TIME_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }
    }
}
