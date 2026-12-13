package com.lumi.player.data.stats

import java.util.Calendar
import java.util.TimeZone

enum class StatsPeriod(val label: String, val days: Int?) {
    WEEK("7 días", 7),
    MONTH("30 días", 30),
    ALL("Todo", null),
}

data class ListeningEvent(
    val id: Long = 0,
    val trackKey: String,
    val title: String,
    val artist: String,
    val isVideo: Boolean,
    val playedAt: Long,
    val listenedMs: Long,
    val durationMs: Long,
)

data class TrackStat(
    val trackKey: String,
    val title: String,
    val artist: String,
    val isVideo: Boolean,
    val listenedMs: Long,
    val plays: Int,
)

data class ArtistStat(
    val artist: String,
    val listenedMs: Long,
    val plays: Int,
)

data class DayBar(
    val label: String,
    val listenedMs: Long,
    val startOfDay: Long,
)

data class StatsSummary(
    val totalListenedMs: Long,
    val totalPlays: Int,
    val uniqueTracks: Int,
    val favoritesCount: Int,
    val activeDays: Int,
    val topTracks: List<TrackStat>,
    val topArtists: List<ArtistStat>,
    val daily: List<DayBar>,
)

const val MIN_COUNTED_PLAY_MS = 3_000L

/**
 * Con "estadísticas limpias" activadas se ignoran las escuchas por debajo de
 * este umbral en todos los agregados: canciones y artistas top, totales,
 * conteos y el gráfico diario. 20 s descarta skips accidentales sin borrar
 * escuchas reales cortas.
 */
const val CLEAN_MIN_LISTEN_MS = 20_000L

fun calculateStats(
    events: List<ListeningEvent>,
    favoritesCount: Int,
    nowMs: Long,
    period: StatsPeriod,
    timeZone: TimeZone = TimeZone.getDefault(),
    cleanStats: Boolean = true,
): StatsSummary {
    val cutoff = period.days?.let { days -> nowMs - days * 24L * 60L * 60L * 1000L } ?: Long.MIN_VALUE
    val minListenMs = if (cleanStats) CLEAN_MIN_LISTEN_MS else MIN_COUNTED_PLAY_MS
    val counted = events.filter { it.listenedMs >= minListenMs }
    val inPeriod = counted.filter { it.playedAt >= cutoff }

    val totalListened = inPeriod.sumOf { it.listenedMs }
    val totalPlays = inPeriod.size

    val byTrack = inPeriod.groupBy { it.trackKey }.map { (key, group) ->
        val first = group.first()
        TrackStat(
            trackKey = key,
            title = first.title,
            artist = first.artist,
            isVideo = first.isVideo,
            listenedMs = group.sumOf { it.listenedMs },
            plays = group.size,
        )
    }.sortedByDescending { it.listenedMs }

    val byArtist = inPeriod.groupBy { it.artist.ifBlank { "Artista desconocido" } }
        .map { (artist, group) ->
            ArtistStat(
                artist = artist,
                listenedMs = group.sumOf { it.listenedMs },
                plays = group.size,
            )
        }
        .sortedByDescending { it.listenedMs }

    val activeDays = inPeriod.map { dayStart(it.playedAt, timeZone) }.distinct().size

    return StatsSummary(
        totalListenedMs = totalListened,
        totalPlays = totalPlays,
        uniqueTracks = inPeriod.map { it.trackKey }.distinct().size,
        favoritesCount = favoritesCount,
        activeDays = activeDays,
        topTracks = byTrack.take(5),
        topArtists = byArtist.take(5),
        daily = dailyBars(counted, nowMs, timeZone),
    )
}

private fun dailyBars(
    events: List<ListeningEvent>,
    nowMs: Long,
    timeZone: TimeZone,
): List<DayBar> {
    val todayStart = dayStart(nowMs, timeZone)
    val labels = arrayOf("D", "L", "M", "M", "J", "V", "S")
    val calendar = Calendar.getInstance(timeZone).apply { timeInMillis = todayStart }
    val start = calendar.clone() as Calendar
    start.add(Calendar.DAY_OF_YEAR, -6)

    val bars = mutableListOf<DayBar>()
    repeat(7) { index ->
        val dayCalendar = start.clone() as Calendar
        dayCalendar.add(Calendar.DAY_OF_YEAR, index)
        val dayStartMs = dayCalendar.timeInMillis
        val dayEndMs = dayStartMs + 24L * 60L * 60L * 1000L
        val listened = events
            .filter { it.playedAt in dayStartMs until dayEndMs }
            .sumOf { it.listenedMs }
        val labelIndex = dayCalendar.get(Calendar.DAY_OF_WEEK) - 1
        bars += DayBar(
            label = labels[labelIndex.coerceIn(0, labels.lastIndex)],
            listenedMs = listened,
            startOfDay = dayStartMs,
        )
    }
    return bars
}

private fun dayStart(epochMs: Long, timeZone: TimeZone): Long {
    val calendar = Calendar.getInstance(timeZone).apply { timeInMillis = epochMs }
    calendar.set(Calendar.HOUR_OF_DAY, 0)
    calendar.set(Calendar.MINUTE, 0)
    calendar.set(Calendar.SECOND, 0)
    calendar.set(Calendar.MILLISECOND, 0)
    return calendar.timeInMillis
}
