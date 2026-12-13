package com.lumi.player.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.MapColumn
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<FavoriteEntity>>

    @Query("SELECT COUNT(*) FROM favorites")
    fun observeCount(): Flow<Int>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE trackKey = :trackKey)")
    suspend fun isFavorite(trackKey: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun add(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE trackKey = :trackKey")
    suspend fun remove(trackKey: String)

    @Query("DELETE FROM favorites")
    suspend fun clear()
}

@Dao
interface PlayEventDao {
    @Query("SELECT * FROM play_events ORDER BY playedAt DESC")
    fun observeAll(): Flow<List<PlayEventEntity>>

    @Insert
    suspend fun insert(event: PlayEventEntity): Long

    @Query("UPDATE play_events SET listenedMs = :listenedMs WHERE id = :id")
    suspend fun updateListened(id: Long, listenedMs: Long)

    @Query("DELETE FROM play_events")
    suspend fun clear()
}

@Dao
interface TrackGainDao {
    @Query("SELECT * FROM track_gains")
    fun observeAll(): Flow<List<TrackGainEntity>>

    /** Maps trackKey -> gainDb for every analysed track. */
    @Query("SELECT trackKey, gainDb FROM track_gains")
    suspend fun getAllMap(): Map<
        @MapColumn(columnName = "trackKey") String,
        @MapColumn(columnName = "gainDb") Double,
        >

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putAll(entries: List<TrackGainEntity>)

    @Query("DELETE FROM track_gains")
    suspend fun clear()
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE status = 'COMPLETED' ORDER BY updatedAt DESC")
    fun observeCompleted(): Flow<List<DownloadEntity>>

    @Query("SELECT COUNT(*) FROM downloads WHERE status = 'COMPLETED'")
    fun observeCompletedCount(): Flow<Int>

    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE status = 'QUEUED' ORDER BY createdAt ASC LIMIT 1")
    suspend fun nextQueued(): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE status = 'QUEUED' ORDER BY createdAt ASC")
    suspend fun queuedNow(): List<DownloadEntity>

    @Query("SELECT COUNT(*) FROM downloads WHERE status IN ('QUEUED', 'DOWNLOADING', 'PROCESSING')")
    suspend fun countUnfinished(): Int

    @Query("UPDATE downloads SET status = 'QUEUED', progress = 0, updatedAt = :now WHERE status IN ('DOWNLOADING', 'PROCESSING')")
    suspend fun resetStale(now: Long)

    @Query("UPDATE downloads SET status = 'DOWNLOADING', progress = 0, error = NULL, updatedAt = :now WHERE id = :id AND status = 'QUEUED'")
    suspend fun claim(id: String, now: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: DownloadEntity)

    @Query("UPDATE downloads SET status = :status, progress = :progress, etaSeconds = :etaSeconds, error = :error, updatedAt = :now WHERE id = :id AND status != 'PAUSED'")
    suspend fun updateState(
        id: String,
        status: String,
        progress: Int,
        etaSeconds: Long,
        error: String?,
        now: Long,
    )

    @Query("UPDATE downloads SET status = :status, progress = :progress, etaSeconds = :etaSeconds, updatedAt = :now WHERE id = :id AND status != 'PAUSED'")
    suspend fun updateProgress(
        id: String,
        status: String,
        progress: Int,
        etaSeconds: Long,
        now: Long,
    )

    @Query("UPDATE downloads SET status = 'COMPLETED', progress = 100, etaSeconds = 0, savedUri = :savedUri, savedPath = :savedPath, artworkPath = :artworkPath, error = NULL, updatedAt = :now WHERE id = :id")
    suspend fun markCompleted(
        id: String,
        savedUri: String,
        savedPath: String?,
        artworkPath: String?,
        now: Long,
    )

    @Query("UPDATE downloads SET status = 'FAILED', error = :error, updatedAt = :now WHERE id = :id AND status NOT IN ('CANCELED', 'PAUSED')")
    suspend fun markFailed(id: String, error: String, now: Long)

    @Query("UPDATE downloads SET status = 'CANCELED', updatedAt = :now WHERE id = :id AND status IN ('QUEUED', 'DOWNLOADING', 'PROCESSING', 'PAUSED')")
    suspend fun cancel(id: String, now: Long): Int

    @Query("UPDATE downloads SET status = 'QUEUED', progress = 0, etaSeconds = 0, error = NULL, updatedAt = :now WHERE id = :id AND status IN ('FAILED', 'CANCELED')")
    suspend fun requeue(id: String, now: Long): Int

    @Query("UPDATE downloads SET status = 'PAUSED', updatedAt = :now WHERE id = :id AND status IN ('QUEUED', 'DOWNLOADING', 'PROCESSING')")
    suspend fun markPaused(id: String, now: Long): Int

    @Query("UPDATE downloads SET status = 'QUEUED', progress = 0, etaSeconds = 0, error = NULL, updatedAt = :now WHERE id = :id AND status = 'PAUSED'")
    suspend fun resumePaused(id: String, now: Long): Int

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM downloads WHERE status IN ('COMPLETED', 'FAILED', 'CANCELED')")
    suspend fun clearFinished()

    @Query("SELECT * FROM downloads WHERE status = 'COMPLETED'")
    suspend fun completedNow(): List<DownloadEntity>
}

@Dao
interface ArtistProfileDao {
    @Query("SELECT * FROM artist_profiles")
    fun observeAll(): Flow<List<ArtistProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: ArtistProfileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(profiles: List<ArtistProfileEntity>)

    @Query("DELETE FROM artist_profiles")
    suspend fun clear()
}

@Dao
interface TagDao {
    @Query("SELECT * FROM tags ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<TagEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(tag: TagEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tags: List<TagEntity>)

    @Query("DELETE FROM tags WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM tags")
    suspend fun clear()
}

@Dao
interface SongTagDao {
    @Query("SELECT * FROM song_tags ORDER BY addedAt ASC")
    fun observeAll(): Flow<List<SongTagEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rows: List<SongTagEntity>)

    @Query("DELETE FROM song_tags WHERE tagId = :tagId AND trackKey IN (:trackKeys)")
    suspend fun unassign(trackKeys: List<String>, tagId: String)

    @Query("DELETE FROM song_tags WHERE tagId = :tagId")
    suspend fun deleteForTag(tagId: String)

    @Query("DELETE FROM song_tags")
    suspend fun clear()
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): PlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(playlist: PlaylistEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(playlists: List<PlaylistEntity>)

    @Query("UPDATE playlists SET updatedAt = :now WHERE id = :id")
    suspend fun touch(id: String, now: Long)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM playlists")
    suspend fun clear()
}

@Dao
interface PlaylistTrackDao {
    @Query("SELECT * FROM playlist_tracks ORDER BY playlistId ASC, position ASC")
    fun observeAll(): Flow<List<PlaylistTrackEntity>>

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY position ASC")
    suspend fun rowsNow(playlistId: String): List<PlaylistTrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rows: List<PlaylistTrackEntity>)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackKey IN (:trackKeys)")
    suspend fun remove(playlistId: String, trackKeys: List<String>)

    @Query("UPDATE playlist_tracks SET position = :position WHERE playlistId = :playlistId AND trackKey = :trackKey")
    suspend fun updatePosition(playlistId: String, trackKey: String, position: Int)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun deleteForPlaylist(playlistId: String)

    @Query("DELETE FROM playlist_tracks")
    suspend fun clear()
}
