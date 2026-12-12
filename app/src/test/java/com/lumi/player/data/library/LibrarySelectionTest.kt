package com.lumi.player.data.library

import org.junit.Assert.assertEquals
import org.junit.Test

class LibrarySelectionTest {
    @Test
    fun `sin filtros devuelve la clausula base`() {
        val result = buildLibrarySelection("DURATION > 0", 0L, emptySet())
        assertEquals("DURATION > 0", result.clause)
        assertEquals(emptyList<String>(), result.args)
    }

    @Test
    fun `aplica duracion minima`() {
        val result = buildLibrarySelection("DURATION > 0", 120_000L, emptySet())
        assertEquals("DURATION > 0 AND duration >= ?", result.clause)
        assertEquals(listOf("120000"), result.args)
    }

    @Test
    fun `excluye carpetas por ruta`() {
        val result = buildLibrarySelection(
            baseClause = "DURATION > 0",
            minDurationMs = 0L,
            excludedFolders = setOf("WhatsApp", "Telegram"),
        )
        assertEquals(
            "DURATION > 0 AND data NOT LIKE ? AND data NOT LIKE ?",
            result.clause,
        )
        assertEquals(listOf("%/Telegram/%", "%/WhatsApp/%"), result.args)
    }

    @Test
    fun `combina duracion y carpetas ignorando vacias`() {
        val result = buildLibrarySelection(
            baseClause = "base",
            minDurationMs = 60_000L,
            excludedFolders = setOf("WhatsApp", "  ", "Recordings"),
        )
        assertEquals(
            "base AND duration >= ? AND data NOT LIKE ? AND data NOT LIKE ?",
            result.clause,
        )
        assertEquals(
            listOf("60000", "%/Recordings/%", "%/WhatsApp/%"),
            result.args,
        )
    }
}
