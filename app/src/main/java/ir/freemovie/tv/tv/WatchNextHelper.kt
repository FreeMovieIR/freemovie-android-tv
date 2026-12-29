package ir.freemovie.tv.tv

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.tvprovider.media.tv.TvContractCompat
import androidx.tvprovider.media.tv.WatchNextProgram
import ir.freemovie.tv.MainActivity
import ir.freemovie.tv.core.model.Title
import ir.freemovie.tv.core.model.WatchProgress

/**
 * Publishes Continue Watching items to the Android TV home launcher.
 * Strictly guarded for API 26+ per project constitution (minSdk 23).
 */
object WatchNextHelper {
    fun publish(
        context: Context,
        title: Title,
        progress: WatchProgress,
        posterUrl: String?,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            val intent = Intent(context, MainActivity::class.java).apply {
                data = Uri.parse("freemovie://detail/${title.type.name.lowercase()}/${title.tmdbId}")
            }
            val builder = WatchNextProgram.Builder()
                .setType(
                    if (title.type.name == "TV") {
                        TvContractCompat.WatchNextPrograms.TYPE_TV_EPISODE
                    } else {
                        TvContractCompat.WatchNextPrograms.TYPE_MOVIE
                    },
                )
                .setWatchNextType(TvContractCompat.WatchNextPrograms.WATCH_NEXT_TYPE_CONTINUE)
                .setTitle(title.title)
                .setDescription(title.overview ?: "")
                .setLastEngagementTimeUtcMillis(progress.updatedAt)
                .setLastPlaybackPositionMillis((progress.clampedPositionSeconds * 1000L).toInt())
                .setDurationMillis((progress.durationSeconds * 1000L).toInt())
                .setPosterArtAspectRatio(TvContractCompat.WatchNextPrograms.ASPECT_RATIO_16_9)
                .setInternalProviderId(title.key)
                .setIntent(intent)

            if (!posterUrl.isNullOrBlank()) {
                builder.setPosterArtUri(Uri.parse(posterUrl))
            }
            context.contentResolver.insert(
                TvContractCompat.WatchNextPrograms.CONTENT_URI,
                builder.build().toContentValues(),
            )
        }
    }
}
