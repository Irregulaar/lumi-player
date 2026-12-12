package com.lumi.player.data.repo

import com.lumi.player.data.db.ArtistProfileDao
import com.lumi.player.data.db.ArtistProfileEntity
import com.lumi.player.data.db.PlaylistDao
import com.lumi.player.data.db.PlaylistEntity
import com.lumi.player.data.db.PlaylistTrackDao
import com.lumi.player.data.db.PlaylistTrackEntity
import com.lumi.player.data.db.SongTagDao
import com.lumi.player.data.db.SongTagEntity
import com.lumi.player.data.db.TagDao
import com.lumi.player.data.db.TagEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

/**
 * Single entry point for the "collections" side of the library: artist profiles,
 * tags (with per-track tagging) and user playlists.
 *
 * Track identity is always the [com.lumi.player.data.model.Track] key
 * (`uri.toString()`); artist identity is the lowercased-trimmed artist name
 * ([artistKey]).
 */
class CollectionsRepository(
    private val artistProfileDao: ArtistProfileDao,
    private val tagDao: TagDao,
    private val songTagDao: SongTagDao,
    private val playlistDao: PlaylistDao,
    private val playlistTrackDao: PlaylistTrackDao,
) {
    // ---------------------------------------------------------------- artists

    /** All artist profiles keyed by [ArtistProfileEntity.artistKey]. */
    val artistProfiles: Flow<Map<String, ArtistProfileEntity>> =
        artistProfileDao.observeAll().map { rows ->
            rows.associateBy { it.artistKey }
        }

    /**
     * Creates or updates the profile for an artist. [artistKey] is normalized
     * with [artistKey]; [imageUri] may be null to clear a previously set image.
     */
    suspend fun setArtistImage(artistKey: String, displayName: String, imageUri: String?) {
        val key = CollectionsRepository.artistKey(artistKey)
        if (key.isEmpty()) return
        val name = displayName.trim().ifEmpty { artistKey.trim() }
        artistProfileDao.upsert(
            ArtistProfileEntity(
                artistKey = key,
                displayName = name,
                imageUri = imageUri?.takeIf { it.isNotBlank() },
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    // ------------------------------------------------------------------- tags

    /** All user tags, oldest first. */
    val tags: Flow<List<TagEntity>> = tagDao.observeAll()

    /** Map of trackKey -> ids of the tags assigned to that track. */
    val taggings: Flow<Map<String, Set<String>>> =
        songTagDao.observeAll().map { rows ->
            val result = LinkedHashMap<String, MutableSet<String>>()
            rows.forEach { row ->
                result.getOrPut(row.trackKey) { LinkedHashSet() }.add(row.tagId)
            }
            result
        }

    /** Creates a tag and returns its generated id. */
    suspend fun createTag(name: String, color: Long): String {
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        tagDao.upsert(
            TagEntity(
                id = id,
                name = name.trim().ifEmpty { "Tag" },
                color = color,
                createdAt = now,
                updatedAt = now,
            ),
        )
        return id
    }

    /** Deletes a tag and every assignment of it. */
    suspend fun deleteTag(id: String) {
        songTagDao.deleteForTag(id)
        tagDao.delete(id)
    }

    /** Assigns [tagId] to every track in [trackKeys]. Re-assigning is a no-op. */
    suspend fun assignTags(trackKeys: Collection<String>, tagId: String) {
        val keys = trackKeys.distinct().filter { it.isNotBlank() }
        if (keys.isEmpty()) return
        val now = System.currentTimeMillis()
        songTagDao.insertAll(
            keys.map { key -> SongTagEntity(trackKey = key, tagId = tagId, addedAt = now) },
        )
    }

    /** Removes [tagId] from every track in [trackKeys]. */
    suspend fun unassignTag(trackKeys: Collection<String>, tagId: String) {
        val keys = trackKeys.distinct().filter { it.isNotBlank() }
        if (keys.isEmpty()) return
        songTagDao.unassign(keys, tagId)
    }

    // -------------------------------------------------------------- playlists

    /** All playlists, oldest first. */
    val playlists: Flow<List<PlaylistEntity>> = playlistDao.observeAll()

    /** Map of playlistId -> ordered trackKeys. */
    val playlistTracks: Flow<Map<String, List<String>>> =
        playlistTrackDao.observeAll().map { rows ->
            val result = LinkedHashMap<String, MutableList<String>>()
            rows.forEach { row ->
                result.getOrPut(row.playlistId) { ArrayList() }.add(row.trackKey)
            }
            result
        }

    /** Creates a playlist and returns its generated id. */
    suspend fun createPlaylist(
        name: String,
        description: String,
        color: Long,
        imageUri: String?,
    ): String {
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        playlistDao.upsert(
            PlaylistEntity(
                id = id,
                name = name.trim().ifEmpty { "Playlist" },
                description = description.trim(),
                color = color,
                imageUri = imageUri?.takeIf { it.isNotBlank() },
                createdAt = now,
                updatedAt = now,
            ),
        )
        return id
    }

    /**
     * Full overwrite of a playlist's editable fields; `createdAt` is preserved.
     * Pass the current [imageUri] (or null to clear it).
     */
    suspend fun updatePlaylist(
        id: String,
        name: String,
        description: String,
        color: Long,
        imageUri: String?,
    ) {
        val existing = playlistDao.getById(id) ?: return
        val now = System.currentTimeMillis()
        playlistDao.upsert(
            existing.copy(
                name = name.trim().ifEmpty { existing.name },
                description = description.trim(),
                color = color,
                imageUri = imageUri?.takeIf { it.isNotBlank() },
                updatedAt = now,
            ),
        )
    }

    /** Deletes a playlist together with its track list. */
    suspend fun deletePlaylist(id: String) {
        playlistTrackDao.deleteForPlaylist(id)
        playlistDao.delete(id)
    }

    /**
     * Appends [trackKeys] to the playlist in the given order, skipping tracks
     * already present. No-op for an unknown playlist.
     */
    suspend fun addToPlaylist(playlistId: String, trackKeys: Collection<String>) {
        val existing = playlistTrackDao.rowsNow(playlistId)
        val alreadyThere = existing.mapTo(HashSet(existing.size)) { it.trackKey }
        var nextPosition = (existing.maxOfOrNull { it.position } ?: -1) + 1
        val now = System.currentTimeMillis()
        val newRows = ArrayList<PlaylistTrackEntity>()
        trackKeys.forEach { key ->
            if (key.isBlank()) return@forEach
            if (!alreadyThere.add(key)) return@forEach
            newRows += PlaylistTrackEntity(
                playlistId = playlistId,
                trackKey = key,
                position = nextPosition++,
                addedAt = now,
            )
        }
        if (newRows.isEmpty()) return
        playlistTrackDao.insertAll(newRows)
        playlistDao.touch(playlistId, now)
    }

    /** Removes [trackKeys] from the playlist. No-op for unknown tracks. */
    suspend fun removeFromPlaylist(playlistId: String, trackKeys: Collection<String>) {
        val keys = trackKeys.distinct().filter { it.isNotBlank() }
        if (keys.isEmpty()) return
        playlistTrackDao.remove(playlistId, keys)
        playlistDao.touch(playlistId, System.currentTimeMillis())
    }

    /**
     * Rewrites the playlist order to match [orderedTrackKeys]: the resulting
     * `position` column is contiguous `0..n-1`.
     *
     * Duplicates and keys that are not currently in the playlist are ignored;
     * tracks that exist in the playlist but are missing from the list are kept
     * afterwards in their previous relative order so no row is lost. No-op for
     * an unknown or empty playlist.
     */
    suspend fun reorderPlaylist(playlistId: String, orderedTrackKeys: List<String>) {
        val existing = playlistTrackDao.rowsNow(playlistId)
        if (existing.isEmpty()) return
        val currentPosition = existing.associate { it.trackKey to it.position }
        val seen = HashSet<String>(existing.size)
        val finalOrder = ArrayList<String>(existing.size)
        orderedTrackKeys.forEach { key ->
            if (key.isBlank()) return@forEach
            if (key !in currentPosition) return@forEach
            if (!seen.add(key)) return@forEach
            finalOrder += key
        }
        // Append anything the caller did not mention so every row keeps a slot.
        existing.forEach { row ->
            if (seen.add(row.trackKey)) finalOrder += row.trackKey
        }
        var changed = false
        finalOrder.forEachIndexed { index, key ->
            if (currentPosition[key] != index) {
                playlistTrackDao.updatePosition(playlistId, key, index)
                changed = true
            }
        }
        if (changed) playlistDao.touch(playlistId, System.currentTimeMillis())
    }

    // ---------------------------------------------------------------- restore

    /** Replaces all artist profiles (backup restore). */
    suspend fun restoreArtistProfiles(profiles: List<ArtistProfileEntity>) {
        artistProfileDao.clear()
        if (profiles.isNotEmpty()) artistProfileDao.upsertAll(profiles)
    }

    /** Replaces all tags and tag assignments (backup restore). */
    suspend fun restoreTags(tags: List<TagEntity>, assignments: List<SongTagEntity>) {
        tagDao.clear()
        songTagDao.clear()
        if (tags.isNotEmpty()) tagDao.upsertAll(tags)
        if (assignments.isNotEmpty()) songTagDao.insertAll(assignments)
    }

    /** Replaces all playlists and their tracks (backup restore). */
    suspend fun restorePlaylists(
        playlists: List<PlaylistEntity>,
        tracks: List<PlaylistTrackEntity>,
    ) {
        playlistDao.clear()
        playlistTrackDao.clear()
        if (playlists.isNotEmpty()) playlistDao.upsertAll(playlists)
        if (tracks.isNotEmpty()) playlistTrackDao.insertAll(tracks)
    }

    companion object {
        /** Canonical artist identity: trimmed and lowercased. */
        fun artistKey(name: String): String = name.trim().lowercase()
    }
}
