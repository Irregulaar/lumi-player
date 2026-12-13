package com.lumi.player.data.stats

import java.time.Instant
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StatsCalculatorTest {
    private val utc = TimeZone.getTimeZone("UTC")
    private val now = Instant.parse("2026-06-15T12:00:00Z").toEpochMilli()

    @Test
    fun totals_ignoreShortSkips() {
        val events = listOf(
            event("a", "Song A", "Artist 1", 120_000, now - 3_600_000, 180_000),
            event("b", "Song B", "Artist 2", 10_000, now - 7_200_000, 30_000),
            event("c", "Song C", "Artist 1", 2_000, now - 10_800_000, 90_000),
        )

        val summary = calculateStats(
            events,
            favoritesCount = 2,
            nowMs = now,
            period = StatsPeriod.WEEK,
            timeZone = utc,
            cleanStats = false,
        )

        assertEquals(130_000, summary.totalListenedMs)
        assertEquals(2, summary.totalPlays)
        assertEquals(2, summary.uniqueTracks)
        assertEquals(2, summary.favoritesCount)
        assertEquals(1, summary.activeDays)
        assertEquals("Song A", summary.topTracks.first().title)
        assertEquals("Artist 1", summary.topArtists.first().artist)
    }

    @Test
    fun period_excludesOldEventsOnWeekButKeepsOnAll() {
        val events = listOf(
            event("old", "Old song", "Someone", 60_000, now - 12L * 24 * 60 * 60 * 1000, 120_000),
            event("new", "New song", "Someone", 30_000, now - 60_000, 90_000),
        )

        val week = calculateStats(events, 0, now, StatsPeriod.WEEK, utc)
        val all = calculateStats(events, 0, now, StatsPeriod.ALL, utc)

        assertEquals(1, week.totalPlays)
        assertEquals(2, all.totalPlays)
        assertEquals(30_000, week.totalListenedMs)
        assertEquals(90_000, all.totalListenedMs)
    }

    @Test
    fun dailyChart_alwaysHasSevenBuckets() {
        val events = listOf(event("a", "Song", "Artist", 10_000, now, 90_000))
        val summary = calculateStats(events, 0, now, StatsPeriod.WEEK, utc, cleanStats = false)

        assertEquals(7, summary.daily.size)
        assertTrue(summary.daily.last().listenedMs >= 10_000)
    }

    @Test
    fun cleanStats_excludesShortListensFromEveryAggregate() {
        val events = listOf(
            event("long", "Long song", "Artist 1", 90_000, now - 3_600_000, 180_000),
            event("skip", "Skipped song", "Artist 2", 12_000, now - 7_200_000, 240_000),
        )

        val summary = calculateStats(events, 0, now, StatsPeriod.WEEK, utc, cleanStats = true)

        assertEquals(90_000, summary.totalListenedMs)
        assertEquals(1, summary.totalPlays)
        assertEquals(1, summary.uniqueTracks)
        assertEquals(1, summary.activeDays)
        assertEquals(listOf("Long song"), summary.topTracks.map { it.title })
        assertEquals(listOf("Artist 1"), summary.topArtists.map { it.artist })
        // El gráfico diario tampoco suma la escucha corta.
        assertEquals(0, summary.daily.dropLast(1).sumOf { it.listenedMs })
    }

    @Test
    fun cleanStatsOff_keepsShortListensThatPassMinimumPlay() {
        val events = listOf(
            event("long", "Long song", "Artist 1", 90_000, now - 3_600_000, 180_000),
            event("short", "Short song", "Artist 2", 12_000, now - 7_200_000, 240_000),
            event("skip", "Skipped song", "Artist 3", 2_000, now - 10_800_000, 90_000),
        )

        val summary = calculateStats(events, 0, now, StatsPeriod.WEEK, utc, cleanStats = false)

        assertEquals(102_000, summary.totalListenedMs)
        assertEquals(2, summary.totalPlays)
        assertEquals(2, summary.uniqueTracks)
        assertEquals(listOf("Long song", "Short song"), summary.topTracks.map { it.title })
        assertEquals(listOf("Artist 1", "Artist 2"), summary.topArtists.map { it.artist })
    }

    @Test
    fun cleanStatsThreshold_countsExactlyTwentySeconds() {
        val events = listOf(
            event("just-below", "Just below", "Artist", 19_999, now - 60_000, 200_000),
            event("exact", "Exact twenty", "Artist", 20_000, now - 120_000, 200_000),
        )

        val summary = calculateStats(events, 0, now, StatsPeriod.WEEK, utc, cleanStats = true)

        assertEquals(20_000, summary.totalListenedMs)
        assertEquals(1, summary.totalPlays)
        assertEquals(listOf("Exact twenty"), summary.topTracks.map { it.title })
    }

    private fun event(
        key: String,
        title: String,
        artist: String,
        listenedMs: Long,
        playedAt: Long,
        durationMs: Long,
    ) = ListeningEvent(
        trackKey = key,
        title = title,
        artist = artist,
        isVideo = false,
        playedAt = playedAt,
        listenedMs = listenedMs,
        durationMs = durationMs,
    )
}
