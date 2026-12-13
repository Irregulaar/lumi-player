package com.lumi.player.data.library

import com.lumi.player.data.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DuplicatesTest {

    private fun track(
        key: String,
        title: String,
        artist: String = "Los Nubes",
        durationMs: Long = 180_000L,
        sizeBytes: Long = 1_000_000L,
        uri: String = "content://media/external/audio/media/$key",
    ) = Track(
        key = key,
        uri = uri,
        title = title,
        artist = artist,
        album = null,
        durationMs = durationMs,
        isVideo = false,
        artworkUri = null,
        dateAddedSec = 0L,
        sizeBytes = sizeBytes,
    )

    @Test
    fun `agrupa la misma cancion con etiquetas y mayusculas distintas`() {
        val tracks = listOf(
            track("a", "Estrella Fugaz (feat. Sol)"),
            track("b", "estrella fugaz [Remastered 2011]"),
            track("c", "ESTRELLA   FUGAZ (Live)"),
        )

        val groups = DuplicateFinder.find(tracks)

        assertEquals(1, groups.size)
        assertEquals(3, groups.first().tracks.size)
        assertEquals(
            setOf("a", "b", "c"),
            groups.first().tracks.map { it.key }.toSet(),
        )
    }

    @Test
    fun `no agrupa si la duracion difiere mas de dos segundos`() {
        val tracks = listOf(
            track("a", "Noche rosa", durationMs = 180_000L),
            track("b", "Noche rosa", durationMs = 183_000L),
        )

        assertTrue(DuplicateFinder.find(tracks).isEmpty())
    }

    @Test
    fun `agrupa diferencias de duracion dentro de la tolerancia`() {
        val tracks = listOf(
            track("a", "Noche rosa", durationMs = 180_000L),
            track("b", "Noche rosa", durationMs = 181_500L),
        )

        val groups = DuplicateFinder.find(tracks)

        assertEquals(1, groups.size)
        assertEquals(2, groups.first().tracks.size)
    }

    @Test
    fun `descarta canciones sin copias`() {
        val tracks = listOf(
            track("a", "Noche rosa"),
            track("b", "Otra canción"),
            track("c", "Una más", durationMs = 200_000L),
        )

        assertTrue(DuplicateFinder.find(tracks).isEmpty())
    }

    @Test
    fun `no agrupa si el artista es distinto`() {
        val tracks = listOf(
            track("a", "Noche rosa", artist = "Los Nubes"),
            track("b", "Noche rosa", artist = "Aurora"),
        )

        assertTrue(DuplicateFinder.find(tracks).isEmpty())
    }

    @Test
    fun `ordena grupos por tamano y deja la copia mas grande primero`() {
        val tracks = listOf(
            track("a1", "Noche rosa", sizeBytes = 1_000_000L),
            track("a2", "Noche rosa", sizeBytes = 3_000_000L),
            track("b1", "Aurora boreal", durationMs = 200_000L),
            track("b2", "Aurora boreal", durationMs = 200_500L),
            track("b3", "Aurora boreal", durationMs = 201_000L),
        )

        val groups = DuplicateFinder.find(tracks)

        assertEquals(2, groups.size)
        assertEquals(3, groups[0].tracks.size)
        assertEquals(2, groups[1].tracks.size)
        assertEquals("a2", groups[1].tracks.first().key)
    }
}
