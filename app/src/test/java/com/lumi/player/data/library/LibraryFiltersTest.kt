package com.lumi.player.data.library

import com.lumi.player.data.model.LibraryFilters
import com.lumi.player.data.model.Track
import com.lumi.player.data.model.TrackSort
import com.lumi.player.data.model.TrackSource
import com.lumi.player.data.model.TrackTypeFilter
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryFiltersTest {
    private val tracks = listOf(
        track(
            key = "a",
            title = "Zeta",
            artist = "Aurora",
            isVideo = false,
            date = 10,
            duration = 200_000,
        ),
        track(
            key = "b",
            title = "Alpha",
            artist = "Bomba",
            isVideo = true,
            date = 30,
            duration = 90_000,
            source = TrackSource.DOWNLOAD,
        ),
        track(
            key = "c",
            title = "Beta",
            artist = "Aurora",
            isVideo = false,
            date = 20,
            duration = 300_000,
        ),
    )

    @Test
    fun query_matchesTitleArtistAndAlbum() {
        val result = applyLibraryFilters(
            tracks,
            LibraryFilters(query = "aurora"),
            emptySet(),
        )
        assertEquals(listOf("c", "a"), result.map { it.key })
    }

    @Test
    fun type_filtersVideoAndFavorites() {
        val videos = applyLibraryFilters(
            tracks,
            LibraryFilters(type = TrackTypeFilter.VIDEO),
            emptySet(),
        )
        assertEquals(listOf("b"), videos.map { it.key })

        val favorites = applyLibraryFilters(
            tracks,
            LibraryFilters(type = TrackTypeFilter.FAVORITES),
            setOf("a", "c"),
        )
        assertEquals(setOf("a", "c"), favorites.map { it.key }.toSet())
    }

    @Test
    fun downloadedFilter_onlyDownloaded() {
        val downloads = applyLibraryFilters(
            tracks,
            LibraryFilters(type = TrackTypeFilter.DOWNLOADS),
            emptySet(),
        )
        assertEquals(listOf("b"), downloads.map { it.key })
    }

    @Test
    fun sorting_titleArtistDurationAndRecent() {
        assertEquals(
            listOf("b", "c", "a"),
            applyLibraryFilters(tracks, LibraryFilters(sort = TrackSort.TITLE), emptySet())
                .map { it.key },
        )
        assertEquals(
            listOf("c", "a", "b"),
            applyLibraryFilters(tracks, LibraryFilters(sort = TrackSort.ARTIST), emptySet())
                .map { it.key },
        )
        assertEquals(
            listOf("c", "a", "b"),
            applyLibraryFilters(tracks, LibraryFilters(sort = TrackSort.DURATION), emptySet())
                .map { it.key },
        )
        assertEquals(
            listOf("b", "c", "a"),
            applyLibraryFilters(tracks, LibraryFilters(sort = TrackSort.RECENT), emptySet())
                .map { it.key },
        )
    }

    private fun track(
        key: String,
        title: String,
        artist: String,
        isVideo: Boolean,
        date: Long,
        duration: Long,
        source: TrackSource = TrackSource.LOCAL,
    ) = Track(
        key = key,
        uri = "content://$key",
        title = title,
        artist = artist,
        album = null,
        durationMs = duration,
        isVideo = isVideo,
        artworkUri = null,
        dateAddedSec = date,
        sizeBytes = 0L,
        source = source,
    )
}
