package com.lumi.player.data.library

import com.lumi.player.data.model.LibraryFilters
import com.lumi.player.data.model.Track
import com.lumi.player.data.model.TrackSort
import com.lumi.player.data.model.TrackTypeFilter

fun applyLibraryFilters(
    tracks: List<Track>,
    filters: LibraryFilters,
    favoriteKeys: Set<String>,
): List<Track> {
    val query = filters.query.trim().lowercase()
    val filtered = tracks.filter { track ->
        val matchesQuery = query.isEmpty() ||
            track.title.lowercase().contains(query) ||
            track.artist.lowercase().contains(query) ||
            track.album.orEmpty().lowercase().contains(query)

        if (!matchesQuery) return@filter false

        when (filters.type) {
            TrackTypeFilter.ALL -> true
            TrackTypeFilter.AUDIO -> !track.isVideo
            TrackTypeFilter.VIDEO -> track.isVideo
            TrackTypeFilter.FAVORITES -> track.key in favoriteKeys
            TrackTypeFilter.DOWNLOADS -> track.isDownload
        }
    }

    return when (filters.sort) {
        TrackSort.RECENT -> filtered.sortedWith(
            compareByDescending<Track> { it.dateAddedSec }.thenBy { it.title.lowercase() },
        )
        TrackSort.TITLE -> filtered.sortedBy { it.title.lowercase() }
        TrackSort.ARTIST -> filtered.sortedWith(
            compareBy<Track> { it.artist.lowercase() }.thenBy { it.title.lowercase() },
        )
        TrackSort.DURATION -> filtered.sortedByDescending { it.durationMs }
    }
}
