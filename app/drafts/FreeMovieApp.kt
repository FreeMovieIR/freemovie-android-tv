package ir.freemovie.tv

import android.app.Application
import ir.freemovie.tv.di.appModule
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class FreeMovieApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@FreeMovieApp)
            modules(appModule)
        }
    }
}
