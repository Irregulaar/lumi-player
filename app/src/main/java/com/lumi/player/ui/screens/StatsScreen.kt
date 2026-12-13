package com.lumi.player.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumi.player.data.stats.StatsPeriod
import com.lumi.player.data.stats.StatsSummary
import com.lumi.player.ui.i18n.tr
import com.lumi.player.ui.components.EmptyState
import com.lumi.player.ui.components.LumiCard
import com.lumi.player.ui.components.LumiFilterChip
import com.lumi.player.ui.components.MonoLabel
import com.lumi.player.ui.components.RoundIconButton
import com.lumi.player.ui.components.ScreenTitle
import com.lumi.player.ui.components.SectionHeader
import com.lumi.player.ui.components.StatTile
import com.lumi.player.ui.screens.settings.SettingSwitch
import com.lumi.player.ui.theme.LumiBorderSoft
import com.lumi.player.ui.theme.LumiLavender
import com.lumi.player.ui.theme.LumiMint
import com.lumi.player.ui.theme.LumiMuted
import com.lumi.player.ui.theme.LumiMutedDim
import com.lumi.player.ui.theme.LumiPink
import com.lumi.player.ui.theme.LumiPinkDeep
import com.lumi.player.ui.theme.LumiSurfaceHigh
import com.lumi.player.ui.theme.LumiText
import com.lumi.player.ui.vm.StatsUiState
import com.lumi.player.util.formatListeningTime

@Composable
fun StatsScreen(
    stats: StatsUiState,
    onSetPeriod: (StatsPeriod) -> Unit,
    onExportCsv: () -> Unit = {},
    onBack: () -> Unit = {},
    cleanStats: Boolean = true,
    onToggleCleanStats: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val summary = stats.summary
    val hasData = stats.hasAnyData

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 30.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundIconButton(
                    icon = Icons.Rounded.ArrowBack,
                    contentDescription = tr("Volver"),
                    onClick = onBack,
                )
            }
            Spacer(Modifier.height(6.dp))
            ScreenTitle(
                eyebrow = tr("Estadísticas"),
                title = tr("Tu ritmo"),
                subtitle = tr("Cada canción deja una huella."),
                actions = {
                    RoundIconButton(
                        icon = Icons.Rounded.Share,
                        contentDescription = tr("Exportar CSV"),
                        onClick = onExportCsv,
                        tint = LumiPink,
                        background = LumiPink.copy(alpha = 0.13f),
                    )
                },
            )
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatsPeriod.entries.forEach { period ->
                    LumiFilterChip(
                        text = tr(period.label),
                        selected = stats.period == period,
                        onClick = { onSetPeriod(period) },
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        item {
            LumiCard {
                SettingSwitch(
                    title = "Ignorar escuchas cortas",
                    subtitle = "No cuenta canciones escuchadas menos de 20 segundos (skips accidentales).",
                    checked = cleanStats,
                    onChange = onToggleCleanStats,
                )
            }
            Spacer(Modifier.height(16.dp))
        }

        if (!hasData) {
            item {
                EmptyState(
                    icon = Icons.Rounded.BarChart,
                    title = tr("Todavía sin estadísticas"),
                    text = tr("Reproducí algo durante unos segundos y tu actividad va a aparecer acá."),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = tr("Las escuchas muy cortas (skips) no cuentan en las estadísticas."),
                    style = MaterialTheme.typography.labelSmall,
                    color = LumiMutedDim,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            return@LazyColumn
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                StatTile(
                    label = tr("Tiempo"),
                    value = formatListeningTime(summary.totalListenedMs),
                    modifier = Modifier.weight(1.2f),
                    accent = LumiPink,
                )
                StatTile(
                    label = tr("Reproducciones"),
                    value = summary.totalPlays.toString(),
                    modifier = Modifier.weight(1f),
                    accent = LumiMint,
                )
            }
            Spacer(Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                StatTile(
                    label = tr("Tracks únicos"),
                    value = summary.uniqueTracks.toString(),
                    modifier = Modifier.weight(1f),
                    accent = LumiLavender,
                )
                StatTile(
                    label = tr("Días activos"),
                    value = summary.activeDays.toString(),
                    modifier = Modifier.weight(1f),
                    accent = LumiPink,
                )
            }
            Spacer(Modifier.height(16.dp))
            WeeklyChart(summary = summary)
            Spacer(Modifier.height(20.dp))
        }

        item {
            SectionHeader(label = tr("Top canciones"))
            Spacer(Modifier.height(8.dp))
        }
        itemsIndexed(summary.topTracks, key = { _, track -> "track-${track.trackKey}" }) { index, track ->
            TopTrackRow(
                rank = index + 1,
                title = track.title,
                artist = track.artist,
                listenedMs = track.listenedMs,
                plays = track.plays,
            )
        }
        if (summary.topTracks.isEmpty()) {
            item { EmptyHint("Escuchá algunas canciones para armar tu top.") }
        }

        item {
            Spacer(Modifier.height(18.dp))
            SectionHeader(label = tr("Top artistas"))
            Spacer(Modifier.height(8.dp))
        }
        items(summary.topArtists, key = { "artist-${it.artist}" }) { artist ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .padding(horizontal = 10.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(LumiSurfaceHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Person,
                        contentDescription = null,
                        tint = LumiPink,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = artist.artist,
                        style = MaterialTheme.typography.titleSmall,
                        color = LumiText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${artist.plays} ${tr("reproducciones")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = LumiMutedDim,
                    )
                }
                Text(
                    text = formatListeningTime(artist.listenedMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = LumiMuted,
                )
            }
        }
        if (summary.topArtists.isEmpty()) {
            item { EmptyHint("Todavía no hay artistas en este período.") }
        }

        item {
            Spacer(Modifier.height(24.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Rounded.Headphones,
                    contentDescription = null,
                    tint = LumiMutedDim,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = tr("Las escuchas muy cortas (skips) no cuentan en las estadísticas."),
                    style = MaterialTheme.typography.labelSmall,
                    color = LumiMutedDim,
                )
            }
        }
    }
}

@Composable
private fun WeeklyChart(summary: StatsSummary) {
    val daily = summary.daily
    val max = daily.maxOfOrNull { it.listenedMs } ?: 0L
    val total = daily.sumOf { it.listenedMs }
    LumiCard {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    MonoLabel(text = tr("Últimos 7 días"), color = LumiPink)
                    Text(
                        text = formatListeningTime(total),
                        style = MaterialTheme.typography.headlineMedium,
                        color = LumiText,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(LumiPink.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.BarChart,
                        contentDescription = null,
                        tint = LumiPink,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                daily.forEachIndexed { index, day ->
                    val fraction = if (max <= 0L) 0.02f else {
                        (day.listenedMs.toFloat() / max.toFloat()).coerceIn(0.02f, 1f)
                    }
                    val animated by animateFloatAsState(
                        targetValue = fraction,
                        label = "bar-$index",
                    )
                    val isToday = index == daily.lastIndex
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .height(108.dp)
                                .width(24.dp),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(animated)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (isToday) {
                                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                                listOf(LumiPink, LumiPinkDeep),
                                            )
                                        } else {
                                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                                listOf(
                                                    LumiPink.copy(alpha = 0.55f),
                                                    LumiPink.copy(alpha = 0.18f),
                                                ),
                                            )
                                        },
                                    ),
                            )
                        }
                        Spacer(Modifier.height(7.dp))
                        Text(
                            text = day.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isToday) LumiPink else LumiMutedDim,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopTrackRow(
    rank: Int,
    title: String,
    artist: String,
    listenedMs: Long,
    plays: Int,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = rank.toString().padStart(2, '0'),
            style = MaterialTheme.typography.labelMedium,
            color = if (rank == 1) LumiPink else LumiMutedDim,
            modifier = Modifier.width(26.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = LumiText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "$artist · $plays ${tr("reproducciones")}",
                style = MaterialTheme.typography.labelSmall,
                color = LumiMutedDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = formatListeningTime(listenedMs),
            style = MaterialTheme.typography.labelMedium,
            color = LumiMuted,
        )
    }
}

@Composable
private fun EmptyHint(text: String) {
    Text(
        text = tr(text),
        style = MaterialTheme.typography.bodySmall,
        color = LumiMutedDim,
        modifier = Modifier.padding(vertical = 10.dp, horizontal = 10.dp),
    )
}
