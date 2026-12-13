package com.lumi.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lumi.player.ui.i18n.tr
import com.lumi.player.ui.components.LumiCard
import com.lumi.player.ui.components.LumiFilterChip
import com.lumi.player.ui.components.LumiGhostButton
import com.lumi.player.ui.components.MonoLabel
import com.lumi.player.ui.components.RoundIconButton
import com.lumi.player.ui.screens.settings.SettingSwitch
import com.lumi.player.ui.theme.LumiBorderSoft
import com.lumi.player.ui.theme.LumiMuted
import com.lumi.player.ui.theme.LumiPink
import com.lumi.player.ui.theme.LumiSurfaceHigh
import com.lumi.player.ui.theme.LumiText
import com.lumi.player.ui.vm.SleepMode
import com.lumi.player.util.formatDuration
import kotlinx.coroutines.delay

private val timerOptions = listOf(5, 10, 15, 30, 45, 60, 90)
private val timerSongOptions = listOf(1, 3, 5, 10, 15, 25, 50)

@Composable
fun TimerScreen(
    sleepEndsAtMs: Long,
    onSetTimer: (Int) -> Unit,
    onCancelTimer: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    sleepMode: SleepMode = SleepMode.MINUTES,
    sleepSongsRemaining: Int = 0,
    onSetTimerSongs: (Int) -> Unit = {},
    sleepFadeOut: Boolean = true,
    onToggleSleepFade: (Boolean) -> Unit = {},
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L)
            nowMs = System.currentTimeMillis()
        }
    }
    val remainingMs = if (sleepEndsAtMs > nowMs) sleepEndsAtMs - nowMs else 0L
    val minutesActive = sleepMode == SleepMode.MINUTES && remainingMs > 0L
    val songsActive = sleepMode == SleepMode.SONGS && sleepSongsRemaining > 0
    val active = minutesActive || songsActive
    val songsWord = tr("Canciones").lowercase()
    var tab by remember(sleepMode) { mutableStateOf(sleepMode) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(
                icon = Icons.Rounded.ArrowBack,
                contentDescription = tr("Volver"),
                onClick = onBack,
            )
            Spacer(Modifier.width(12.dp))
            Column {
                MonoLabel(text = tr("Apagado automático"), color = LumiPink)
                Text(
                    text = tr("Temporizador"),
                    style = MaterialTheme.typography.headlineMedium,
                    color = LumiText,
                )
            }
        }
        Spacer(Modifier.height(22.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SleepMode.entries.forEach { mode ->
                Box(Modifier.weight(1f)) {
                    LumiFilterChip(
                        text = if (mode == SleepMode.MINUTES) tr("Minutos") else tr("Canciones"),
                        selected = tab == mode,
                        onClick = { tab = mode },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        LumiCard(glow = active) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(LumiPink.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = LumiPink,
                        modifier = Modifier.size(30.dp),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = when {
                        songsActive -> "${tr("Quedan")} $sleepSongsRemaining $songsWord"
                        minutesActive -> formatDuration(remainingMs)
                        else -> tr("Sin temporizador")
                    },
                    style = MaterialTheme.typography.displaySmall,
                    color = LumiText,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = when {
                        songsActive -> tr("La música se pausa cuando terminan las canciones.")
                        minutesActive -> tr("La música se pausa cuando llegue a cero.")
                        tab == SleepMode.MINUTES -> tr("Elegí en cuántos minutos querés que se pause.")
                        else -> tr("Elegí cuántas canciones suenan antes de pausar.")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = LumiMuted,
                    textAlign = TextAlign.Center,
                )
                if (active) {
                    Spacer(Modifier.height(16.dp))
                    LumiGhostButton(
                        text = tr("Cancelar temporizador"),
                        onClick = onCancelTimer,
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        LumiCard {
            SettingSwitch(
                title = "Apagar con fundido",
                subtitle = "Baja el volumen suavemente los últimos 30 segundos en vez de cortar de golpe.",
                checked = sleepFadeOut,
                onChange = onToggleSleepFade,
            )
        }

        Spacer(Modifier.height(24.dp))
        MonoLabel(
            text = if (tab == SleepMode.MINUTES) tr("Pausar en…") else tr("Pausar después de…"),
            color = LumiPink,
        )
        Spacer(Modifier.height(10.dp))
        if (tab == SleepMode.MINUTES) {
            TimerChipGrid(
                options = timerOptions.map { minutes ->
                    Pair<String, () -> Unit>("$minutes ${tr("min")}") { onSetTimer(minutes) }
                },
                columns = 3,
            )
        } else {
            TimerChipGrid(
                options = timerSongOptions.map { count ->
                    Pair<String, () -> Unit>("$count $songsWord") { onSetTimerSongs(count) }
                },
                columns = 2,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = tr("El temporizador sigue corriendo aunque cambies de pantalla."),
            style = MaterialTheme.typography.bodySmall,
            color = LumiMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun TimerChipGrid(
    options: List<Pair<String, () -> Unit>>,
    columns: Int,
) {
    options.chunked(columns).forEach { row ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            row.forEach { (label, action) ->
                Box(Modifier.weight(1f)) {
                    LumiFilterChip(
                        text = label,
                        selected = false,
                        onClick = action,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            if (row.size < columns) {
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

