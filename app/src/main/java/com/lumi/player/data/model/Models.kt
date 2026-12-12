package com.lumi.player.data.model

enum class TrackSource { LOCAL, DOWNLOAD }

data class Track(
    val key: String,
    val uri: String,
    val title: String,
    val artist: String,
    val album: String?,
    val durationMs: Long,
    val isVideo: Boolean,
    val artworkUri: String?,
    val dateAddedSec: Long,
    val sizeBytes: Long,
    val source: TrackSource = TrackSource.LOCAL,
    val downloadId: String? = null,
) {
    val displayTitle: String
        get() = title.ifBlank { "Sin título" }

    val displayArtist: String
        get() = artist.ifBlank { "Artista desconocido" }

    val isDownload: Boolean
        get() = source == TrackSource.DOWNLOAD
}

enum class TrackTypeFilter { ALL, AUDIO, VIDEO, FAVORITES, DOWNLOADS }

enum class TrackSort { RECENT, TITLE, ARTIST, DURATION }

data class LibraryFilters(
    val query: String = "",
    val type: TrackTypeFilter = TrackTypeFilter.ALL,
    val sort: TrackSort = TrackSort.RECENT,
)

enum class DownloadKind { AUDIO, VIDEO }

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    PROCESSING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELED,
}

data class DownloadRequest(
    val videoId: String,
    val title: String,
    val uploader: String,
    val durationSec: Long,
    val thumbnailUrl: String?,
    val kind: DownloadKind,
    val quality: String,
) {
    val url: String
        get() = "https://www.youtube.com/watch?v=$videoId"
}

enum class YtResultType { VIDEO, SHORT, PLAYLIST, CHANNEL }

data class YtResult(
    val videoId: String,
    val title: String,
    val uploader: String,
    val durationSec: Long,
    val thumbnailUrl: String?,
    val viewCount: Long? = null,
    val type: YtResultType = YtResultType.VIDEO,
    val urlAction: String? = null,
) {
    val url: String
        get() = urlAction?.takeIf { it.isNotBlank() } ?: when (type) {
            YtResultType.PLAYLIST -> "https://www.youtube.com/playlist?list=$videoId"
            YtResultType.CHANNEL -> "https://www.youtube.com/channel/$videoId"
            YtResultType.VIDEO, YtResultType.SHORT -> "https://www.youtube.com/watch?v=$videoId"
        }
}
