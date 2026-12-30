package ir.freemovie.tv

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ir.freemovie.tv.core.designsystem.theme.FmColors
import ir.freemovie.tv.core.designsystem.theme.FmTheme
import ir.freemovie.tv.core.designsystem.theme.LocalCompactLayout
import ir.freemovie.tv.remote.ParsedQrPair
import ir.freemovie.tv.remote.RemoteCommandBus
import ir.freemovie.tv.remote.RemoteManager
import ir.freemovie.tv.remote.RemoteQrHelper
import ir.freemovie.tv.remote.RemoteUiEvent
import ir.freemovie.tv.remote.TvConnectManager
import ir.freemovie.tv.ui.cinephile.PassportScreen
import ir.freemovie.tv.ui.cinephile.PassportViewModel
import ir.freemovie.tv.ui.cinephile.RouletteScreen
import ir.freemovie.tv.ui.cinephile.RouletteViewModel
import ir.freemovie.tv.ui.connect.TvConnectScreen
import ir.freemovie.tv.ui.detail.DetailScreen
import ir.freemovie.tv.ui.detail.DetailViewModel
import ir.freemovie.tv.ui.downloads.DownloadsScreen
import ir.freemovie.tv.ui.home.HomeScreen
import ir.freemovie.tv.ui.home.HomeViewModel
import ir.freemovie.tv.ui.library.LibraryScreen
import ir.freemovie.tv.ui.mobile.MobileBottomBar
import ir.freemovie.tv.ui.player.PlayerScreen
import ir.freemovie.tv.ui.remote.RemoteIntroScreen
import ir.freemovie.tv.ui.search.SearchScreen
import ir.freemovie.tv.ui.search.SearchViewModel
import ir.freemovie.tv.ui.settings.SettingsScreen
import org.koin.android.ext.android.inject
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import java.io.File

class MainActivity : ComponentActivity() {
    private val pendingDeepLink = mutableStateOf<Pair<String, Int>?>(null)
    private val pendingPairLink = mutableStateOf<ParsedQrPair?>(null)
    private val remoteManager: RemoteManager by inject()
    private val tvConnectManager: TvConnectManager by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingDeepLink.value = parseDetailDeepLink(intent)
        if (BuildConfig.IS_MOBILE) {
            pendingPairLink.value = parsePairDeepLink(intent)
        }
        if (!BuildConfig.IS_MOBILE) {
            remoteManager.startIfEnabled()
        }
        setContent {
            FmTheme {
                FreeMovieNavHost(
                    deepLinkTarget = pendingDeepLink.value,
                    onDeepLinkConsumed = { pendingDeepLink.value = null },
                    pairLinkTarget = pendingPairLink.value,
                    onPairLinkConsumed = { target ->
                        pendingPairLink.value = null
                        tvConnectManager.pair(target.host, target.port, target.pin)
                    },
                    onDispatchRemoteKey = { key -> dispatchRemoteKey(key) },
                )
            }
        }
    }

    private fun dispatchRemoteKey(key: String) {
        val keyCode = when (key) {
            "up" -> KeyEvent.KEYCODE_DPAD_UP
            "down" -> KeyEvent.KEYCODE_DPAD_DOWN
            "left" -> KeyEvent.KEYCODE_DPAD_LEFT
            "right" -> KeyEvent.KEYCODE_DPAD_RIGHT
            "ok" -> KeyEvent.KEYCODE_DPAD_CENTER
            "back" -> KeyEvent.KEYCODE_BACK
            "menu" -> KeyEvent.KEYCODE_MENU
            else -> return
        }
        val now = SystemClock.uptimeMillis()
        runOnUiThread {
            if (keyCode == KeyEvent.KEYCODE_BACK) {
                onBackPressedDispatcher.onBackPressed()
            } else {
                window.decorView.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
                window.decorView.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseDetailDeepLink(intent)?.let { pendingDeepLink.value = it }
        if (BuildConfig.IS_MOBILE) {
            parsePairDeepLink(intent)?.let { pendingPairLink.value = it }
        }
    }

    private fun parsePairDeepLink(intent: Intent?): ParsedQrPair? {
        val raw = intent?.data?.toString() ?: return null
        return RemoteQrHelper.parsePairUri(raw)
    }

    private fun parseDetailDeepLink(intent: Intent?): Pair<String, Int>? {
        val data = intent?.data ?: return null
        if (data.scheme != "freemovie" || data.host != "detail") return null
        val segments = data.pathSegments
        val type = segments.getOrNull(0)?.lowercase() ?: return null
        if (type != "movie" && type != "tv") return null
        val tmdbId = segments.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 } ?: return null
        return type to tmdbId
    }
}

private object Routes {
    const val HOME = "home"
    const val ROULETTE = "roulette"
    const val PASSPORT = "passport"
    const val SEARCH = "search"
    const val LIBRARY = "library"
    const val DOWNLOADS = "downloads"
    const val SETTINGS = "settings"
    const val REMOTE_INTRO = "remote_intro"
    const val TV_CONNECT = "tv_connect"
    const val DETAIL = "detail/{type}/{tmdbId}"
    const val PLAYER = "player?titleId={titleId}&title={title}&url={url}&season={season}&episode={episode}&startPosMs={startPosMs}"

    fun detail(type: String, tmdbId: Int) = "detail/$type/$tmdbId"
    fun player(
        titleId: String,
        title: String,
        url: String,
        season: Int? = null,
        episode: Int? = null,
        startPositionMs: Long = 0L,
    ): String {
        val encTitle = Uri.encode(title)
        val encUrl = Uri.encode(url)
        val encId = Uri.encode(titleId)
        return "player?titleId=$encId&title=$encTitle&url=$encUrl&season=${season ?: -1}&episode=${episode ?: -1}&startPosMs=${startPositionMs.coerceAtLeast(0L)}"
    }
}

@Composable
private fun FreeMovieNavHost(
    deepLinkTarget: Pair<String, Int>? = null,
    onDeepLinkConsumed: () -> Unit = {},
    pairLinkTarget: ParsedQrPair? = null,
    onPairLinkConsumed: (ParsedQrPair) -> Unit = {},
    onDispatchRemoteKey: (String) -> Unit = {},
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val rawRoute = backStackEntry?.destination?.route.orEmpty()
    val cleanRoute = when {
        rawRoute.startsWith("player") -> "player"
        rawRoute.startsWith("detail") -> "detail"
        rawRoute.isBlank() -> "home"
        else -> rawRoute
    }

    LaunchedEffect(cleanRoute) {
        if (!BuildConfig.IS_MOBILE) {
            RemoteCommandBus.updateRoute(cleanRoute)
            if (cleanRoute != "player") {
                RemoteCommandBus.clearNowPlaying()
            }
        }
    }

    if (!BuildConfig.IS_MOBILE) {
        LaunchedEffect(navController) {
            RemoteCommandBus.events.collect { event ->
                when (event) {
                    is RemoteUiEvent.Dpad -> {
                        if (event.key == "home") {
                            navController.navigate(Routes.HOME) {
                                popUpTo(Routes.HOME) { inclusive = false }
                                launchSingleTop = true
                            }
                        } else {
                            onDispatchRemoteKey(event.key)
                        }
                    }
                    is RemoteUiEvent.Navigate -> {
                        val target = when (event.route) {
                            "home" -> Routes.HOME
                            "search" -> Routes.SEARCH
                            "library" -> Routes.LIBRARY
                            "downloads" -> Routes.DOWNLOADS
                            "settings" -> Routes.SETTINGS
                            "remote", "remote_intro" -> Routes.REMOTE_INTRO
                            "roulette" -> Routes.ROULETTE
                            "passport" -> Routes.PASSPORT
                            else -> null
                        }
                        if (target != null) {
                            navController.navigate(target) { launchSingleTop = true }
                        }
                    }
                    is RemoteUiEvent.TextInput -> {
                        if (navController.currentDestination?.route != Routes.SEARCH) {
                            navController.navigate(Routes.SEARCH) { launchSingleTop = true }
                        }
                    }
                    is RemoteUiEvent.Cast -> {
                        val req = event.request
                        if (req.url.isNotBlank() && (req.url.startsWith("http://") || req.url.startsWith("https://"))) {
                            val safeType = if (req.type.equals("tv", ignoreCase = true)) "tv" else "movie"
                            val titleId = if (req.tmdbId > 0) "$safeType:${req.tmdbId}" else "remote:${req.url.hashCode()}"
                            navController.navigate(
                                Routes.player(
                                    titleId = titleId,
                                    title = req.title.ifBlank { "فیری مووی" },
                                    url = req.url,
                                    season = req.season,
                                    episode = req.episode,
                                    startPositionMs = req.startPositionMs,
                                ),
                            )
                        } else if (req.tmdbId > 0) {
                            val safeType = if (req.type.equals("tv", ignoreCase = true)) "tv" else "movie"
                            navController.navigate(Routes.detail(safeType, req.tmdbId)) {
                                launchSingleTop = true
                            }
                        }
                    }
                    is RemoteUiEvent.Playback,
                    is RemoteUiEvent.SubtitleUpload,
                    -> Unit
                }
            }
        }
    }

    LaunchedEffect(deepLinkTarget) {
        deepLinkTarget?.let { (type, tmdbId) ->
            navController.navigate(Routes.detail(type, tmdbId)) {
                launchSingleTop = true
            }
            onDeepLinkConsumed()
        }
    }

    LaunchedEffect(pairLinkTarget) {
        pairLinkTarget?.let { target ->
            onPairLinkConsumed(target)
            navController.navigate(Routes.TV_CONNECT) {
                launchSingleTop = true
            }
        }
    }

    val showMobileBottomBar = BuildConfig.IS_MOBILE && cleanRoute in setOf(
        Routes.HOME,
        Routes.SEARCH,
        Routes.LIBRARY,
        Routes.DOWNLOADS,
        Routes.SETTINGS,
    )

    val rootModifier = Modifier
        .fillMaxSize()
        .background(FmColors.Background)
        .let { m ->
            if (BuildConfig.IS_MOBILE && cleanRoute != "player") {
                val withTop = m.statusBarsPadding()
                if (showMobileBottomBar) withTop else withTop.navigationBarsPadding()
            } else {
                m
            }
        }

    CompositionLocalProvider(LocalCompactLayout provides BuildConfig.IS_MOBILE) {
    Column(modifier = rootModifier) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            val vm: HomeViewModel = koinViewModel()
            HomeScreen(
                viewModel = vm,
                onTitleClick = { title ->
                    navController.navigate(Routes.detail(title.type.name.lowercase(), title.tmdbId))
                },
                onNavigateSearch = { navController.navigate(Routes.SEARCH) },
                onNavigateLibrary = { navController.navigate(Routes.LIBRARY) },
                onNavigateDownloads = { navController.navigate(Routes.DOWNLOADS) },
                onNavigateSettings = { navController.navigate(Routes.SETTINGS) },
                onNavigateRoulette = { navController.navigate(Routes.ROULETTE) },
                onNavigatePassport = { navController.navigate(Routes.PASSPORT) },
                onNavigateTvConnect = { navController.navigate(Routes.TV_CONNECT) },
            )
        }

        composable(Routes.ROULETTE) {
            val vm: RouletteViewModel = koinViewModel()
            RouletteScreen(
                viewModel = vm,
                onTitleClick = { title ->
                    navController.navigate(Routes.detail(title.type.name.lowercase(), title.tmdbId))
                },
            )
        }

        composable(Routes.PASSPORT) {
            val vm: PassportViewModel = koinViewModel()
            PassportScreen(viewModel = vm)
        }

        composable(
            route = Routes.DETAIL,
            arguments = listOf(
                navArgument("type") { type = NavType.StringType },
                navArgument("tmdbId") { type = NavType.IntType },
            ),
        ) { entry ->
            val type = entry.arguments?.getString("type") ?: "movie"
            val tmdbId = entry.arguments?.getInt("tmdbId") ?: 0
            val vm: DetailViewModel = koinViewModel(parameters = { parametersOf(type, tmdbId) })
            DetailScreen(
                viewModel = vm,
                onPlay = { titleId, title, url, season, episode ->
                    navController.navigate(Routes.player(titleId, title, url, season, episode))
                },
                onTitleClick = { title ->
                    navController.navigate(Routes.detail(title.type.name.lowercase(), title.tmdbId))
                },
            )
        }

        composable(
            route = Routes.PLAYER,
            arguments = listOf(
                navArgument("titleId") { type = NavType.StringType; defaultValue = "" },
                navArgument("title") { type = NavType.StringType; defaultValue = "" },
                navArgument("url") { type = NavType.StringType; defaultValue = "" },
                navArgument("season") { type = NavType.IntType; defaultValue = -1 },
                navArgument("episode") { type = NavType.IntType; defaultValue = -1 },
                navArgument("startPosMs") { type = NavType.LongType; defaultValue = 0L },
            ),
        ) { entry ->
            val titleId = entry.arguments?.getString("titleId").orEmpty()
            val title = entry.arguments?.getString("title").orEmpty()
            val url = entry.arguments?.getString("url").orEmpty()
            val season = entry.arguments?.getInt("season")?.takeIf { it > 0 }
            val episode = entry.arguments?.getInt("episode")?.takeIf { it > 0 }
            val startPosMs = entry.arguments?.getLong("startPosMs")?.coerceAtLeast(0L) ?: 0L
            PlayerScreen(
                titleId = titleId,
                title = title,
                url = url,
                seasonNumber = season,
                episodeNumber = episode,
                startPositionMs = startPosMs,
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.SEARCH) {
            val vm: SearchViewModel = koinViewModel()
            SearchScreen(
                viewModel = vm,
                onTitleClick = { title ->
                    navController.navigate(Routes.detail(title.type.name.lowercase(), title.tmdbId))
                },
            )
        }

        composable(Routes.LIBRARY) {
            LibraryScreen(
                onTitleClick = { title ->
                    navController.navigate(Routes.detail(title.type.name.lowercase(), title.tmdbId))
                },
            )
        }

        composable(Routes.DOWNLOADS) {
            DownloadsScreen(
                onPlayLocal = { titleId, localPath, season, episode ->
                    val fileUri = Uri.fromFile(File(localPath)).toString()
                    navController.navigate(Routes.player(titleId, titleId, fileUri, season, episode))
                },
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                onOpenRemoteIntro = { navController.navigate(Routes.REMOTE_INTRO) },
                onOpenTvConnect = { navController.navigate(Routes.TV_CONNECT) },
            )
        }

        composable(Routes.TV_CONNECT) {
            TvConnectScreen(
                onBack = { navController.popBackStack() },
                onPullToPhone = { titleId, title, url, season, episode, positionMs ->
                    navController.navigate(
                        Routes.player(
                            titleId = titleId,
                            title = title,
                            url = url,
                            season = season,
                            episode = episode,
                            startPositionMs = positionMs,
                        ),
                    )
                },
            )
        }

        composable(Routes.REMOTE_INTRO) {
            RemoteIntroScreen(
                onBack = { navController.popBackStack() },
            )
        }
            }
        }
        if (showMobileBottomBar) {
            MobileBottomBar(
                currentRoute = cleanRoute,
                onSelectTab = { route ->
                    if (route != cleanRoute) {
                        navController.navigate(route) {
                            popUpTo(Routes.HOME) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
            )
        }
    }
    }
}
