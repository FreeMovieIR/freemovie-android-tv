package ir.freemovie.tv.tv

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.tvprovider.media.tv.Channel
import androidx.tvprovider.media.tv.ChannelLogoUtils
import androidx.tvprovider.media.tv.PreviewProgram
import androidx.tvprovider.media.tv.TvContractCompat
import ir.freemovie.tv.MainActivity
import ir.freemovie.tv.R
import ir.freemovie.tv.core.model.Title
import ir.freemovie.tv.core.model.TitleType
import ir.freemovie.tv.core.network.NetworkConfig
import ir.freemovie.tv.data.HomeCatalog

/**
 * Pure priority ordering helpers for Android TV Home Screen channels.
 * Separated from Android framework calls so it can be unit-tested on JVM.
 */
object TvChannelsPlanner {
    const val MAX_FEATURED_ITEMS = 15
    const val MAX_SERIES_ITEMS = 12
    const val LANDSCAPE_IMAGE_SIZE = "w780"

    /**
     * Interleaves newest now-playing releases with trending movies & series
     * so the TV Home Screen row always leads with fresh, high-interest titles.
     */
    fun buildPriorityFeed(
        nowPlaying: List<Title>,
        trendingMovies: List<Title>,
        trendingTv: List<Title>,
        maxItems: Int = MAX_FEATURED_ITEMS,
    ): List<Title> {
        val result = ArrayList<Title>(maxItems)
        val seen = HashSet<String>()
        val maxLen = maxOf(nowPlaying.size, trendingMovies.size, trendingTv.size)
        for (i in 0 until maxLen) {
            listOfNotNull(
                nowPlaying.getOrNull(i),
                trendingMovies.getOrNull(i),
                trendingTv.getOrNull(i),
            ).forEach { title ->
                if (result.size < maxItems && seen.add(title.key)) {
                    result.add(title)
                }
            }
            if (result.size >= maxItems) break
        }
        return result
    }

    fun buildDetailDeepLink(title: Title): String =
        "freemovie://detail/${title.type.name.lowercase()}/${title.tmdbId}"

    fun priorityWeight(index: Int, total: Int): Int =
        ((total - index).coerceAtLeast(1)) * 10

    /**
     * Prefers TMDB landscape backdrop artwork (`w780`, 16:9) for Android TV
     * Home Screen cards, falling back to poster artwork only when absent.
     */
    fun resolveArtworkUrl(title: Title, imageConfig: NetworkConfig): String? =
        imageConfig.backdropUrl(title.backdropPath, LANDSCAPE_IMAGE_SIZE)
            ?.takeIf { it.isNotBlank() }
            ?: imageConfig.posterUrl(title.posterPath)?.takeIf { it.isNotBlank() }
}

/**
 * Publishes FreeMovie TV Home Screen Preview Channels (Android TV "widgets")
 * with high-priority ordering for newest & trending movies and series.
 * Strictly guarded for API 26+ per project constitution (minSdk 23).
 */
object TvChannelsHelper {
    private const val PREFS_NAME = "freemovie_tv_channels"
    private const val KEY_FEATURED_CHANNEL_ID = "featured_channel_id"
    private const val KEY_SERIES_CHANNEL_ID = "series_channel_id"

    private const val CHANNEL_INTERNAL_FEATURED = "freemovie_featured_trending"
    private const val CHANNEL_INTERNAL_SERIES = "freemovie_trending_series"

    fun publishCatalog(
        context: Context,
        catalog: HomeCatalog,
        imageConfig: NetworkConfig,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        if (catalog.isEmpty) return

        val featuredItems = TvChannelsPlanner.buildPriorityFeed(
            nowPlaying = catalog.nowPlaying,
            trendingMovies = catalog.trendingMovies,
            trendingTv = catalog.trendingTv,
            maxItems = TvChannelsPlanner.MAX_FEATURED_ITEMS,
        )
        if (featuredItems.isNotEmpty()) {
            val featuredId = ensureChannel(
                context = context,
                prefKey = KEY_FEATURED_CHANNEL_ID,
                internalProviderId = CHANNEL_INTERNAL_FEATURED,
                displayName = context.getString(R.string.tv_channel_featured_title),
                description = context.getString(R.string.tv_channel_featured_desc),
                makeDefaultBrowsable = true,
            )
            if (featuredId > 0L) {
                replaceChannelPrograms(context, featuredId, featuredItems, imageConfig)
            }
        }

        val seriesItems = catalog.trendingTv
            .distinctBy { it.key }
            .take(TvChannelsPlanner.MAX_SERIES_ITEMS)
        if (seriesItems.isNotEmpty()) {
            val seriesId = ensureChannel(
                context = context,
                prefKey = KEY_SERIES_CHANNEL_ID,
                internalProviderId = CHANNEL_INTERNAL_SERIES,
                displayName = context.getString(R.string.tv_channel_series_title),
                description = context.getString(R.string.tv_channel_series_desc),
                makeDefaultBrowsable = true,
            )
            if (seriesId > 0L) {
                replaceChannelPrograms(context, seriesId, seriesItems, imageConfig)
            }
        }
    }

    private fun ensureChannel(
        context: Context,
        prefKey: String,
        internalProviderId: String,
        displayName: String,
        description: String,
        makeDefaultBrowsable: Boolean,
    ): Long {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return -1L
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedId = prefs.getLong(prefKey, -1L)
        if (savedId > 0L && channelExists(context, savedId)) {
            return savedId
        }

        // Fallback: lookup by internalProviderId to avoid duplicates
        findChannelByInternalId(context, internalProviderId)?.let { existingId ->
            prefs.edit().putLong(prefKey, existingId).apply()
            return existingId
        }

        return runCatching {
            val appIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val channel = Channel.Builder()
                .setType(TvContractCompat.Channels.TYPE_PREVIEW)
                .setDisplayName(displayName)
                .setDescription(description)
                .setInternalProviderId(internalProviderId)
                .setAppLinkIntent(appIntent)
                .build()

            val uri = context.contentResolver.insert(
                TvContractCompat.Channels.CONTENT_URI,
                channel.toContentValues(),
            ) ?: return -1L
            val channelId = ContentUris.parseId(uri)
            prefs.edit().putLong(prefKey, channelId).apply()

            runCatching {
                val logo = BitmapFactory.decodeResource(context.resources, R.mipmap.ic_launcher)
                if (logo != null) {
                    ChannelLogoUtils.storeChannelLogo(context, channelId, logo)
                }
            }

            if (makeDefaultBrowsable) {
                runCatching {
                    TvContractCompat.requestChannelBrowsable(context, channelId)
                }
            }
            channelId
        }.getOrDefault(-1L)
    }

    private fun replaceChannelPrograms(
        context: Context,
        channelId: Long,
        items: List<Title>,
        imageConfig: NetworkConfig,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            context.contentResolver.delete(
                TvContractCompat.buildPreviewProgramsUriForChannel(channelId),
                null,
                null,
            )
        }

        val total = items.size
        items.forEachIndexed { index, title ->
            runCatching {
                val intent = Intent(context, MainActivity::class.java).apply {
                    data = Uri.parse(TvChannelsPlanner.buildDetailDeepLink(title))
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val builder = PreviewProgram.Builder()
                    .setChannelId(channelId)
                    .setType(
                        if (title.type == TitleType.TV) {
                            TvContractCompat.PreviewPrograms.TYPE_TV_SERIES
                        } else {
                            TvContractCompat.PreviewPrograms.TYPE_MOVIE
                        },
                    )
                    .setTitle(title.title)
                    .setDescription(title.overview.orEmpty())
                    .setWeight(TvChannelsPlanner.priorityWeight(index, total))
                    .setPosterArtAspectRatio(TvContractCompat.PreviewPrograms.ASPECT_RATIO_16_9)
                    .setInternalProviderId(title.key)
                    .setIntent(intent)

                title.year?.let { year ->
                    builder.setReleaseDate(year.toString())
                }
                title.rating?.takeIf { it > 0.0 }?.let { rating ->
                    builder.setReviewRatingStyle(TvContractCompat.PreviewPrograms.REVIEW_RATING_STYLE_PERCENTAGE)
                    builder.setReviewRating("${(rating * 10).toInt().coerceIn(0, 100)}%")
                }
                title.genres.firstOrNull()?.let { genre ->
                    builder.setGenre(genre)
                }

                val artworkUrl = TvChannelsPlanner.resolveArtworkUrl(title, imageConfig)
                if (!artworkUrl.isNullOrBlank()) {
                    builder.setPosterArtUri(Uri.parse(artworkUrl))
                }

                context.contentResolver.insert(
                    TvContractCompat.PreviewPrograms.CONTENT_URI,
                    builder.build().toContentValues(),
                )
            }
        }
    }

    private fun channelExists(context: Context, channelId: Long): Boolean = runCatching {
        context.contentResolver.query(
            TvContractCompat.buildChannelUri(channelId),
            arrayOf(TvContractCompat.Channels._ID),
            null,
            null,
            null,
        )?.use { cursor -> cursor.moveToFirst() } ?: false
    }.getOrDefault(false)

    private fun findChannelByInternalId(context: Context, internalId: String): Long? = runCatching {
        val projection = arrayOf(
            TvContractCompat.Channels._ID,
            TvContractCompat.Channels.COLUMN_INTERNAL_PROVIDER_ID,
        )
        context.contentResolver.query(
            TvContractCompat.Channels.CONTENT_URI,
            projection,
            null,
            null,
            null,
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                if (cursor.getString(1) == internalId) {
                    return cursor.getLong(0)
                }
            }
        }
        null
    }.getOrNull()
}
