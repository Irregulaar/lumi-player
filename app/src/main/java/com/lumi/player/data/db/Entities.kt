package com.lumi.player.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.lumi.player.data.model.DownloadKind
import com.lumi.player.data.model.DownloadStatus
import com.lumi.player.data.stats.ListeningEvent

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val trackKey: String,
    val addedAt: Long,
)

@Entity(
    tableName = "play_events",
    indices = [Index("playedAt")],
)
data class PlayEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trackKey: String,
    val title: String,
    val artist: String,
    val isVideo: Boolean,
    val playedAt: Long,
    val listenedMs: Long,
    val durationMs: Long,
)

fun PlayEventEntity.toListeningEvent(): ListeningEvent = ListeningEvent(
    id = id,
    trackKey = trackKey,
    title = title,
    artist = artist,
    isVideo = isVideo,
    playedAt = playedAt,
    listenedMs = listenedMs,
    durationMs = durationMs,
)

@Entity(tableName = "artist_profiles")
data class ArtistProfileEntity(
    @PrimaryKey val artistKey: String,
    val displayName: String,
    val imageUri: String? = null,
    val updatedAt: Long,
)

@Entity(tableName = "tags")
data class TagEntity(
    @PrimaryKey val id: String,
    val name: String,
    val color: Long,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "song_tags",
    primaryKeys = ["trackKey", "tagId"],
    indices = [Index("tagId")],
)
data class SongTagEntity(
    val trackKey: String,
    val tagId: String,
    val addedAt: Long,
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    val color: Long,
    val imageUri: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackKey"],
    indices = [Index(value = ["playlistId", "position"])],
)
data class PlaylistTrackEntity(
    val playlistId: String,
    val trackKey: String,
    val position: Int,
    val addedAt: Long,
)

@Entity(tableName = "track_gains")
data class TrackGainEntity(
    @PrimaryKey val trackKey: String,
    val gainDb: Double,
    val loudnessLufs: Double,
    val updatedAt: Long,
)

@Entity(
    tableName = "downloads",
    indices = [Index("status"), Index("createdAt")],
)
data class DownloadEntity(
    @PrimaryKey val id: String,
    val videoId: String,
    val url: String,
    val title: String,
    val uploader: String,
    val durationSec: Long,
    val thumbnailUrl: String?,
    val kind: DownloadKind,
    val quality: String,
    val status: DownloadStatus,
    val progress: Int = 0,
    val etaSeconds: Long = 0,
    val savedUri: String? = null,
    val savedPath: String? = null,
    val artworkPath: String? = null,
    val error: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
)
