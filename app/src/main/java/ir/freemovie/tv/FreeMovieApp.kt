package ir.freemovie.tv

import android.app.Application
import ir.freemovie.tv.di.appModule
import ir.freemovie.tv.tv.TvChannelRefreshWorker
import ir.freemovie.tv.update.AppUpdateManager
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class FreeMovieApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@FreeMovieApp)
            modules(appModule)
        }
        if (!BuildConfig.IS_MOBILE) {
            TvChannelRefreshWorker.schedulePeriodic(this)
            TvChannelRefreshWorker.enqueueOneTime(this)
        }
        get<AppUpdateManager>().checkInBackground(force = false)
    }
}
