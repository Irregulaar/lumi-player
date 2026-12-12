package com.lumi.player.util

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {
    @Test
    fun duration_formatsMinutesAndHours() {
        assertEquals("0:00", formatDuration(0L))
        assertEquals("--:--", formatDuration(null))
        assertEquals("0:07", formatDuration(7_000L))
        assertEquals("1:05", formatDuration(65_000L))
        assertEquals("1:01:01", formatDuration(3_661_000L))
        assertEquals("0:00", formatDuration(-1L))
    }

    @Test
    fun listeningTime_usesCompactUnits() {
        assertEquals("0 min", formatListeningTime(0L))
        assertEquals("1 min", formatListeningTime(60_000L))
        assertEquals("1 h 0 min", formatListeningTime(3_600_000L))
        assertEquals("2 h 5 min", formatListeningTime(7_500_000L))
        assertEquals("1d 1h", formatListeningTime(90_000_000L))
    }

    @Test
    fun eta_formatsSecondsAndMinutes() {
        assertEquals("", formatEta(0L))
        assertEquals("9s", formatEta(9L))
        assertEquals("1:05", formatEta(65L))
    }

    @Test
    fun bytes_formatsReadableValues() {
        assertEquals("—", formatBytes(0L))
        assertEquals("1 KB", formatBytes(1_024L))
        assertEquals("1.0 MB", formatBytes(1_048_576L))
    }
}
