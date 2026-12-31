package ir.freemovie.tv.di

import ir.freemovie.tv.BuildConfig
import ir.freemovie.tv.core.database.CacheStore
import ir.freemovie.tv.core.database.FreeMovieDatabase
import ir.freemovie.tv.core.datastore.UserPreferencesRepository
import ir.freemovie.tv.core.network.NetworkConfig
import ir.freemovie.tv.core.network.NetworkFactory
import ir.freemovie.tv.core.network.stremio.StremioAddonClient
import ir.freemovie.tv.core.network.stremio.StremioApiClient
import ir.freemovie.tv.core.network.tvi.TviMcpClient
import ir.freemovie.tv.data.CatalogRepository
import ir.freemovie.tv.data.DownloadRepository
import ir.freemovie.tv.remote.RemoteManager
import ir.freemovie.tv.remote.TvConnectManager
import ir.freemovie.tv.stremio.StremioManager
import ir.freemovie.tv.tvi.TviSyncManager
import ir.freemovie.tv.ui.cinephile.PassportViewModel
import ir.freemovie.tv.ui.cinephile.RouletteViewModel
import ir.freemovie.tv.ui.detail.DetailViewModel
import ir.freemovie.tv.ui.home.HomeViewModel
import ir.freemovie.tv.ui.search.SearchViewModel
import ir.freemovie.tv.update.AppUpdateManager
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    single {
        NetworkConfig(
            tmdbApiKey = BuildConfig.TMDB_API_KEY,
            tmdbProxyBaseUrl = BuildConfig.TMDB_PROXY_BASE_URL,
            tmdbImageProxyBaseUrl = BuildConfig.TMDB_IMAGE_PROXY_URL,
            directLinksBaseUrl = BuildConfig.DIRECT_LINKS_BASE_URL,
            directLinksApiKey = BuildConfig.DIRECT_LINKS_API_KEY,
        )
    }
    single { NetworkFactory.createOkHttpClient() }
    single { NetworkFactory.createTmdbApi(get(), get()) }
    single { NetworkFactory.createDirectLinksApi(get(), get()) }
    single { TviMcpClient(get()) }
    single { StremioAddonClient(get()) }
    single { StremioApiClient(get()) }

    single { FreeMovieDatabase.create(androidContext()) }
    single { get<FreeMovieDatabase>().cacheDao() }
    single { get<FreeMovieDatabase>().titleDao() }
    single { get<FreeMovieDatabase>().downloadLinkDao() }
    single { get<FreeMovieDatabase>().watchProgressDao() }
    single { get<FreeMovieDatabase>().myListDao() }
    single { get<FreeMovieDatabase>().downloadTaskDao() }
    single { get<FreeMovieDatabase>().searchHistoryDao() }
    single { CacheStore(get()) }

    single { UserPreferencesRepository(androidContext()) }
    single { CatalogRepository(get(), get(), get(), get(), get(), get(), get()) }
    single { DownloadRepository(androidContext(), get()) }
    single { RemoteManager(androidContext(), get(), get(), get(), get()) }
    single { TvConnectManager(androidContext(), get(), get(), get()) }
    single { AppUpdateManager(androidContext(), get(), get()) }
    single { TviSyncManager(get(), get()) }
    single { StremioManager(get(), get(), get()) }

    viewModel { HomeViewModel(get(), get()) }
    viewModel { SearchViewModel(get(), get()) }
    viewModel { RouletteViewModel(get(), get()) }
    viewModel { PassportViewModel(get(), get(), get()) }
    viewModel { (type: String, tmdbId: Int) -> DetailViewModel(type, tmdbId, get(), get(), get(), get()) }
}
