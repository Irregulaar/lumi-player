package com.lumi.player.ui.vm

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.player.LumiApplication
import com.lumi.player.data.stats.StatsPeriod
import com.lumi.player.data.stats.StatsSummary
import com.lumi.player.data.stats.calculateStats
import com.lumi.player.util.formatPlayDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class StatsUiState(
    val period: StatsPeriod = StatsPeriod.WEEK,
    val summary: StatsSummary = StatsSummary(
        totalListenedMs = 0L,
        totalPlays = 0,
        uniqueTracks = 0,
        favoritesCount = 0,
        activeDays = 0,
        topTracks = emptyList(),
        topArtists = emptyList(),
        daily = emptyList(),
    ),
    val hasAnyData: Boolean = false,
)

class StatsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as LumiApplication
    private val statsRepository = app.container.stats
    private val _period = MutableStateFlow(StatsPeriod.WEEK)

    val state: StateFlow<StatsUiState> = combine(
        statsRepository.events,
        app.container.favorites.count,
        _period,
        app.container.settings.cleanStats.state,
    ) { events, favorites, period, clean ->
        StatsUiState(
            period = period,
            summary = calculateStats(
                events = events,
                favoritesCount = favorites,
                nowMs = System.currentTimeMillis(),
                period = period,
                cleanStats = clean,
            ),
            hasAnyData = events.any { it.listenedMs >= if (clean) 20_000L else 3_000L },
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000L),
        StatsUiState(),
    )

    fun setPeriod(period: StatsPeriod) {
        _period.value = period
    }

    fun exportCsv() {
        viewModelScope.launch {
            val events = runCatching { statsRepository.events.first() }.getOrDefault(emptyList())
            fun esc(value: String): String = "\"" + value.replace("\"", "\"\"") + "\""
            val csv = buildString {
                appendLine("fecha;titulo;artista;es_video;escuchado_seg;duracion_seg")
                events.forEach { event ->
                    appendLine(
                        listOf(
                            formatPlayDate(event.playedAt),
                            event.title,
                            event.artist,
                            if (event.isVideo) "1" else "0",
                            (event.listenedMs / 1000L).toString(),
                            (event.durationMs / 1000L).toString(),
                        ).joinToString(";") { esc(it) },
                    )
                }
            }
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_SUBJECT, "Lumi - estadísticas")
                putExtra(Intent.EXTRA_TEXT, csv)
            }
            val chooser = Intent.createChooser(sendIntent, "Exportar estadísticas CSV")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { getApplication<Application>().startActivity(chooser) }
        }
    }

    fun clearStats() {
        viewModelScope.launch {
            runCatching { statsRepository.clear() }
        }
    }
}
