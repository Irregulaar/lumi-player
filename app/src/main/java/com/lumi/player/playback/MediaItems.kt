package com.lumi.player.playback

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.MediaMetadata
import com.lumi.player.data.model.Track
import com.lumi.player.data.model.TrackSource

const val EXTRA_IS_VIDEO = "lumi.is_video"
const val EXTRA_SOURCE = "lumi.source"
const val EXTRA_DOWNLOAD_ID = "lumi.download_id"
const val EXTRA_DATE_ADDED = "lumi.date_added"
const val EXTRA_TRACK_KEY = "lumi.track_key"

@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
fun Track.toMediaItem(): MediaItem {
    val extras = Bundle().apply {
        putBoolean(EXTRA_IS_VIDEO, isVideo)
        putString(EXTRA_SOURCE, source.name)
        putString(EXTRA_DOWNLOAD_ID, downloadId)
        putLong(EXTRA_DATE_ADDED, dateAddedSec)
        putString(EXTRA_TRACK_KEY, key)
    }
    val metadata = MediaMetadata.Builder()
        .setTitle(displayTitle)
        .setArtist(displayArtist)
        .setAlbumTitle(album)
        .setDurationMs(durationMs)
        .setIsBrowsable(false)
        .setIsPlayable(true)
        .setExtras(extras)
        .apply {
            artworkUri?.takeIf { it.isNotBlank() }?.let { setArtworkUri(Uri.parse(it)) }
        }
        .build()

    return MediaItem.Builder()
        .setMediaId(key)
        .setUri(uri)
        .setMediaMetadata(metadata)
        .build()
}

@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
fun MediaItem.toTrack(): Track? {
    val config = localConfiguration ?: return null
    val metadata = mediaMetadata
    val extras = metadata.extras
    val key = extras?.getString(EXTRA_TRACK_KEY)?.takeIf { it.isNotBlank() }
        ?: mediaId.takeIf { it.isNotBlank() }
        ?: config.uri.toString()

    return Track(
        key = key,
        uri = config.uri.toString(),
        title = metadata.title?.toString().orEmpty().ifBlank { "Sin título" },
        artist = metadata.artist?.toString().orEmpty().ifBlank { "Artista desconocido" },
        album = metadata.albumTitle?.toString(),
        durationMs = metadata.durationMs?.takeIf { it > 0L } ?: 0L,
        isVideo = extras?.getBoolean(EXTRA_IS_VIDEO, false) ?: false,
        artworkUri = metadata.artworkUri?.toString(),
        dateAddedSec = extras?.getLong(EXTRA_DATE_ADDED, 0L) ?: 0L,
        sizeBytes = 0L,
        source = runCatching {
            TrackSource.valueOf(extras?.getString(EXTRA_SOURCE) ?: TrackSource.LOCAL.name)
        }.getOrDefault(TrackSource.LOCAL),
        downloadId = extras?.getString(EXTRA_DOWNLOAD_ID),
    )
}
