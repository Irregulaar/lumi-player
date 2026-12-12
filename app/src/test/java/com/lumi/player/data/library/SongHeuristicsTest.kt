package com.lumi.player.data.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SongHeuristicsTest {
    @Test
    fun `detecta audios de mensajeria por titulo`() {
        assertTrue(isLikelyMessaging("WhatsApp Audio 2026", null))
        assertTrue(isLikelyMessaging("Nota de voz (3:12)", null))
        assertTrue(isLikelyMessaging("IMG-20261211-WA0003", null))
        assertTrue(isLikelyMessaging("Screenshot_2026-12-11-10-30-00", null))
        assertTrue(isLikelyMessaging("Telegram (12)", null))
        assertTrue(isLikelyMessaging("Call recording - 2026/12/11", null))
    }

    @Test
    fun `no marca canciones normales`() {
        assertFalse(isLikelyMessaging("Estrella fugaz", null))
        assertFalse(isLikelyMessaging("AURORA - Runaway", null))
        assertFalse(isLikelyMessaging("Noche rosa", null))
        assertFalse(isLikelyMessaging("Status Quo - Down Down", null))
    }

    @Test
    fun `detecta por ruta de carpeta`() {
        assertTrue(
            isLikelyMessaging(
                "audio",
                "/storage/emulated/0/WhatsApp/Media/WhatsApp Audio/notes.opus",
            ),
        )
        assertTrue(
            isLikelyMessaging(
                "clip",
                "/storage/emulated/0/Android/data/com.whatsapp/status/clip.mp4",
            ),
        )
        assertFalse(
            isLikelyMessaging(
                "Estrella fugaz",
                "/storage/emulated/0/Music/Lumi/Estrella fugaz.mp3",
            ),
        )
    }

    @Test
    fun `metadatos completos exige album y artista reales`() {
        assertTrue(hasCompleteMetadata("Lumi Sessions", "Los Nubes"))
        assertFalse(hasCompleteMetadata(null, "Los Nubes"))
        assertFalse(hasCompleteMetadata("   ", "Los Nubes"))
        assertFalse(hasCompleteMetadata("Album", null))
        assertFalse(hasCompleteMetadata("Album", "Artista desconocido"))
        assertFalse(hasCompleteMetadata("Album", "unknown artist"))
    }

    @Test
    fun `la carpeta Lumi nunca se filtra`() {
        assertTrue(isLumiFolder("/storage/emulated/0/Music/Lumi/song.mp3"))
        assertFalse(isLumiFolder("/storage/emulated/0/Music/otra/song.mp3"))
        assertFalse(isLumiFolder(null))
    }

    @Test
    fun `maxima duracion se agrega a la clausula`() {
        val result = buildLibrarySelection(
            baseClause = "base",
            minDurationMs = 60_000L,
            excludedFolders = emptySet(),
            maxDurationMs = 900_000L,
        )
        assertEquals(
            "base AND duration >= ? AND duration <= ?",
            result.clause,
        )
        assertEquals(listOf("60000", "900000"), result.args)
    }
}
