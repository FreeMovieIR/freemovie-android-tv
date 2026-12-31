package ir.freemovie.tv.remote

import kotlinx.serialization.Serializable

@Serializable
data class RemoteHealthResponse(
    val ok: Boolean = true,
    val name: String = "FreeMovie TV",
    val version: String = "2",
    val pairRequired: Boolean = true,
)

@Serializable
data class RemotePairRequest(
    val pin: String = "",
    val deviceName: String = "",
)

@Serializable
data class RemotePairResponse(
    val ok: Boolean,
    val token: String = "",
    val tvName: String = "FreeMovie TV",
    val version: String = "2",
    val error: String = "",
)

@Serializable
data class RemoteErrorResponse(
    val ok: Boolean = false,
    val error: String,
)

@Serializable
data class RemoteOkResponse(
    val ok: Boolean = true,
    val message: String = "",
)

@Serializable
data class RemoteDpadRequest(
    val key: String = "",
)

@Serializable
data class RemoteNavigateRequest(
    val route: String = "",
)

@Serializable
data class RemoteTextRequest(
    val text: String = "",
    val submit: Boolean = false,
    val keyAction: String? = null, // "backspace" | "clear" | "enter"
)

@Serializable
data class RemoteSubtitleUploadRequest(
    val name: String = "subtitle.srt",
    val content: String = "",
    val slot: String = "primary", // "primary" | "secondary"
)

@Serializable
data class RemotePlaybackRequest(
    val action: String = "",
    val valueMs: Long? = null,
    val valueFloat: Float? = null,
    val valueInt: Int? = null,
    val valueStr: String? = null,
    val subSizeSp: Int? = null,
    val subColor: String? = null,
    val subBg: String? = null,
    val subMargin: Int? = null,
)

@Serializable
data class RemoteCastRequest(
    val type: String = "movie",
    val tmdbId: Int = 0,
    val title: String = "",
    val url: String = "",
    val season: Int? = null,
    val episode: Int? = null,
    val startPositionMs: Long = 0L,
)

@Serializable
data class RemoteBookmarkDto(
    val id: String,
    val positionMs: Long,
    val label: String,
)

@Serializable
data class RemoteTrackDto(
    val id: String,
    val label: String,
    val language: String? = null,
    val selected: Boolean = false,
)

@Serializable
data class RemoteQualityDto(
    val quality: String,
    val url: String,
    val selected: Boolean = false,
)

@Serializable
data class RemoteXrayDto(
    val overview: String = "",
    val director: String = "",
    val cast: List<String> = emptyList(),
    val year: Int? = null,
    val rating: Double? = null,
)

@Serializable
data class RemoteSubStyleDto(
    val sizeSp: Int = 22,
    val color: String = "white",
    val background: String = "semi",
    val bottomMarginPercent: Int = 8,
)

@Serializable
data class RemoteQueueItemDto(
    val id: String,
    val type: String = "movie",
    val tmdbId: Int = 0,
    val title: String = "",
    val url: String = "",
    val season: Int? = null,
    val episode: Int? = null,
    val posterUrl: String? = null,
)

@Serializable
data class RemoteQueueResponse(
    val ok: Boolean = true,
    val items: List<RemoteQueueItemDto> = emptyList(),
)

@Serializable
data class RemoteQueueModifyRequest(
    val action: String = "add", // "add" | "remove" | "clear" | "play_next"
    val id: String = "",
    val item: RemoteQueueItemDto? = null,
)

@Serializable
data class RemoteNowPlaying(
    val active: Boolean = false,
    val titleId: String = "",
    val title: String = "",
    val url: String = "",
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1.0f,
    val subtitlesEnabled: Boolean = false,
    val subtitleDelayMs: Long = 0L,
    val aspectMode: String = "fit",
    val season: Int? = null,
    val episode: Int? = null,
    val hasPrevEpisode: Boolean = false,
    val hasNextEpisode: Boolean = false,
    val bookmarks: List<RemoteBookmarkDto> = emptyList(),
    val audioTracks: List<RemoteTrackDto> = emptyList(),
    val qualities: List<RemoteQualityDto> = emptyList(),
    val subStyle: RemoteSubStyleDto = RemoteSubStyleDto(),
    val xray: RemoteXrayDto = RemoteXrayDto(),
    val externalSubName: String? = null,
)

@Serializable
data class RemoteStateResponse(
    val ok: Boolean = true,
    val tvName: String = "FreeMovie TV",
    val route: String = "home",
    val volume: Int = 0,
    val maxVolume: Int = 15,
    val isMuted: Boolean = false,
    val nowPlaying: RemoteNowPlaying = RemoteNowPlaying(),
    val queue: List<RemoteQueueItemDto> = emptyList(),
    val appVersion: String = "0.1.0",
)

@Serializable
data class RemoteTitleDto(
    val tmdbId: Int,
    val type: String,
    val title: String,
    val titleEn: String? = null,
    val year: Int? = null,
    val rating: Double? = null,
    val overview: String? = null,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
)

@Serializable
data class RemoteCatalogResponse(
    val ok: Boolean = true,
    val items: List<RemoteTitleDto> = emptyList(),
    val error: String = "",
)

@Serializable
data class RemoteLinkDto(
    val quality: String,
    val hint: String = "",
    val size: String? = null,
    val url: String,
)

@Serializable
data class RemoteEpisodeDto(
    val number: Int,
    val title: String = "",
    val links: List<RemoteLinkDto> = emptyList(),
)

@Serializable
data class RemoteSeasonDto(
    val number: Int,
    val episodes: List<RemoteEpisodeDto> = emptyList(),
)

@Serializable
data class RemoteLinksResponse(
    val ok: Boolean = true,
    val tmdbId: Int,
    val type: String,
    val title: String = "",
    val links: List<RemoteLinkDto> = emptyList(),
    val seasons: List<RemoteSeasonDto> = emptyList(),
    val error: String = "",
)

@Serializable
data class RemoteSyncProgressDto(
    val titleId: String,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val positionSeconds: Long = 0L,
    val durationSeconds: Long = 0L,
    val updatedAt: Long = 0L,
)

@Serializable
data class RemoteSyncMyListDto(
    val titleId: String,
    val addedAt: Long = 0L,
)

@Serializable
data class RemoteSyncTitleDto(
    val tmdbId: Int,
    val type: String = "movie",
    val title: String,
    val titleEn: String? = null,
    val year: Int? = null,
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val overview: String? = null,
    val rating: Double? = null,
    val genresCsv: String = "",
    val updatedAt: Long = 0L,
)

@Serializable
data class RemoteSyncSnapshotResponse(
    val ok: Boolean = true,
    val progress: List<RemoteSyncProgressDto> = emptyList(),
    val myList: List<RemoteSyncMyListDto> = emptyList(),
    val titles: List<RemoteSyncTitleDto> = emptyList(),
    val syncedAtMs: Long = 0L,
    val error: String = "",
)

@Serializable
data class RemoteSyncMergeRequest(
    val progress: List<RemoteSyncProgressDto> = emptyList(),
    val myList: List<RemoteSyncMyListDto> = emptyList(),
    val titles: List<RemoteSyncTitleDto> = emptyList(),
)

@Serializable
data class RemoteTvAppDto(
    val packageName: String,
    val label: String,
    val category: String = "other",
)

@Serializable
data class RemoteAppsResponse(
    val ok: Boolean = true,
    val apps: List<RemoteTvAppDto> = emptyList(),
    val error: String = "",
)

@Serializable
data class RemoteAppLaunchRequest(
    val packageName: String = "",
    val deepLink: String = "",
)
