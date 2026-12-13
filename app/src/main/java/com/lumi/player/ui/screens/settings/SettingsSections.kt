package com.lumi.player.ui.screens.settings

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.SettingsApplications
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumi.player.BuildConfig
import com.lumi.player.data.AppLanguage
import com.lumi.player.data.SettingsStore
import com.lumi.player.data.VisualizerStyle
import com.lumi.player.data.library.DURATION_OPTIONS
import com.lumi.player.data.library.MAX_DURATION_OPTIONS
import com.lumi.player.data.yt.EnginePhase
import com.lumi.player.data.yt.EngineState
import com.lumi.player.playback.AudioFx
import com.lumi.player.ui.components.InlineSpinner
import com.lumi.player.ui.components.LumiCard
import com.lumi.player.ui.i18n.tr
import com.lumi.player.ui.components.LumiFilterChip
import com.lumi.player.ui.components.LumiGhostButton
import com.lumi.player.ui.components.LumiSearchField
import com.lumi.player.ui.components.MonoLabel
import com.lumi.player.ui.components.RoundIconButton
import com.lumi.player.ui.theme.LumiBorder
import com.lumi.player.ui.theme.LumiBorderSoft
import com.lumi.player.ui.theme.LumiDanger
import com.lumi.player.ui.theme.LumiInk
import com.lumi.player.ui.theme.LumiMint
import com.lumi.player.ui.theme.LumiMuted
import com.lumi.player.ui.theme.LumiMutedDim
import com.lumi.player.ui.theme.LumiPink
import com.lumi.player.ui.theme.LumiSurfaceHigh
import com.lumi.player.ui.theme.LumiText
import com.lumi.player.ui.theme.LumiThemePreset
import com.lumi.player.ui.theme.palettePreview
import com.lumi.player.ui.vm.LibraryUiState
import com.lumi.player.ui.vm.PlayerUiState
import com.lumi.player.util.formatMaxDuration
import com.lumi.player.util.formatMinDuration
import kotlin.math.abs
import kotlin.math.roundToInt

enum class SettingsSection(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
) {
    APPEARANCE("Aspecto & visual", "Temas, colores, animaciones", Icons.Rounded.Palette),
    VISUALIZER("Visualizador", "Estilo, tipo & personalización", Icons.Rounded.GraphicEq),
    AUDIO("Audio", "Ecualizador y velocidad", Icons.Rounded.VolumeUp),
    INTERFACE("Interfaz de usuario", "Biblioteca, mini reproductor, barra", Icons.Rounded.Tune),
    PLAYER("Reproductor completo", "Personalizá la pantalla de reproducción", Icons.Rounded.SmartDisplay),
    BATTERY("Ahorro de batería", "Pantalla apagada, sesión larga y descargas", Icons.Rounded.BatterySaver),
    FILES("Archivos & Carpetas", "Duración mínima y carpetas excluidas", Icons.Rounded.Folder),
    ADVANCED("Configuración avanzada", "Motor, permisos, datos y acerca de", Icons.Rounded.SettingsApplications),
}

// ---------------------------------------------------------------------------
// Scaffold común de secciones
// ---------------------------------------------------------------------------
@Composable
fun SectionScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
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
            Text(
                text = tr(title),
                style = MaterialTheme.typography.headlineMedium,
                color = LumiText,
            )
        }
        Spacer(Modifier.height(18.dp))
        content()
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
fun SettingSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = tr(title),
                style = MaterialTheme.typography.titleSmall,
                color = LumiText,
            )
            Text(
                text = tr(subtitle),
                style = MaterialTheme.typography.labelSmall,
                color = LumiMutedDim,
            )
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = LumiInk,
                checkedTrackColor = LumiPink,
                uncheckedThumbColor = LumiMuted,
                uncheckedTrackColor = LumiSurfaceHigh,
            ),
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    MonoLabel(text = tr(text), color = LumiPink)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun SectionNote(text: String) {
    Text(
        text = tr(text),
        style = MaterialTheme.typography.bodySmall,
        color = LumiMutedDim,
    )
    Spacer(Modifier.height(12.dp))
}

// ---------------------------------------------------------------------------
//1 · Aspecto & visual
// ---------------------------------------------------------------------------
@Composable
fun AppearanceSection(settings: SettingsStore, onBack: () -> Unit) {
    val theme by settings.theme.state.collectAsStateWithLifecycle()
    val reduceAnimations by settings.reduceAnimations.state.collectAsStateWithLifecycle()
    val language by settings.language.state.collectAsStateWithLifecycle()
    val autoTheme by settings.autoTheme.state.collectAsStateWithLifecycle()
    val activityContext = LocalContext.current

    SectionScaffold(title = "Aspecto & visual", onBack = onBack) {
        SectionLabel("Tema")
        LumiThemePreset.entries.chunked(2).forEach { rowPresets ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowPresets.forEach { preset ->
                    ThemePreviewTile(
                        preset = preset,
                        selected = theme == preset,
                        onClick = { settings.theme.set(preset) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (rowPresets.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
        }
        SectionNote("El tema se aplica al instante en toda la app.")
        SettingSwitch(
            title = "Tema automático día/noche",
            subtitle = "Claro de día, oscuro de noche",
            checked = autoTheme,
            onChange = { settings.autoTheme.set(it) },
        )

        Spacer(Modifier.height(14.dp))
        SectionLabel("Idioma")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppLanguage.entries.forEach { option ->
                LumiFilterChip(
                    text = option.nativeLabel,
                    selected = language == option,
                    onClick = {
                        settings.language.set(option)
                        (activityContext as? Activity)?.recreate()
                    },
                )
            }
        }
        SectionNote("La app se reinicia en el idioma elegido.")

        SectionLabel("Movimiento")
        SettingSwitch(
            title = "Animaciones suaves",
            subtitle = "Transiciones, glow y barras animadas",
            checked = !reduceAnimations,
            onChange = { settings.reduceAnimations.set(!it) },
        )
        SectionNote("Desactivá todo el movimiento si te resulta pesado.")
    }
}

@Composable
private fun ThemePreviewTile(
    preset: LumiThemePreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val preview = palettePreview(preset)
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = modifier
                        .clip(shape)
            .background(preview.surface)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) preview.accent else preview.bgDeep,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(preview.accent),
        )
        Spacer(Modifier.width(9.dp))
        Text(
            text = tr(preset.label),
            style = MaterialTheme.typography.titleSmall,
            color = preview.text,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                Icons.Rounded.Palette,
                contentDescription = tr("Seleccionado"),
                tint = preview.accent,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

// ---------------------------------------------------------------------------
//2 · Visualizador
// ---------------------------------------------------------------------------
@Composable
fun VisualizerSection(settings: SettingsStore, onBack: () -> Unit) {
    val context = LocalContext.current
    val enabled by settings.visualizerEnabled.state.collectAsStateWithLifecycle()
    val style by settings.visualizerStyle.state.collectAsStateWithLifecycle()
    val sensitivity by settings.visualizerSensitivity.state.collectAsStateWithLifecycle()

    // En muchos equipos Android exige RECORD_AUDIO para visualizar audio.
    // No se graba nada: es solo el permiso del sistema.
    var micGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        micGranted = granted
    }

    SectionScaffold(title = "Visualizador", onBack = onBack) {
        SettingSwitch(
            title = "Mostrar visualizador",
            subtitle = "Onda de audio en vivo del reproductor",
            checked = enabled,
            onChange = { settings.visualizerEnabled.set(it) },
        )
        SectionLabel("Estilo")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            VisualizerStyle.entries.forEach { option ->
                LumiFilterChip(
                    text = option.label,
                    selected = style == option,
                    onClick = { settings.visualizerStyle.set(option) },
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        SectionLabel("Sensibilidad")
        Slider(
            value = sensitivity,
            onValueChange = { settings.visualizerSensitivity.set(it) },
            valueRange = 0.5f..2.5f,
            colors = SliderDefaults.colors(
                thumbColor = LumiPink,
                activeTrackColor = LumiPink,
                inactiveTrackColor = LumiBorderSoft,
            ),
        )
        Spacer(Modifier.height(14.dp))
        if (enabled) {
            LumiCard(contentPadding = PaddingValues(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(LumiSurfaceHigh.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Mic,
                            contentDescription = null,
                            tint = if (micGranted) LumiMint else LumiPink,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = tr("Micrófono (solo para la onda)"),
                            style = MaterialTheme.typography.titleSmall,
                            color = LumiText,
                        )
                        Text(
                            text = tr("Android lo pide para visualizar audio. No se graba nada."),
                            style = MaterialTheme.typography.labelSmall,
                            color = LumiMutedDim,
                        )
                    }
                    if (micGranted) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = tr("Concedido"),
                            tint = LumiMint,
                            modifier = Modifier.size(17.dp),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(LumiPink.copy(alpha = 0.16f))
                                .clickable {
                                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                                .padding(horizontal = 13.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = tr("Permitir"),
                                style = MaterialTheme.typography.labelMedium,
                                color = LumiPink,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        SectionLabel("Vista previa")
        VisualizerPreview(settings, micGranted)
        Spacer(Modifier.height(10.dp))
        SectionNote(
            "Funciona mientras suena algo. Si tu dispositivo no lo permite, " +
                "aparecerá un aviso y el resto de la app sigue igual.",
        )
    }
}

@Composable
private fun VisualizerPreview(settings: SettingsStore, micGranted: Boolean) {
    val enabled by settings.visualizerEnabled.state.collectAsStateWithLifecycle()
    val style by settings.visualizerStyle.state.collectAsStateWithLifecycle()
    val sensitivity by settings.visualizerSensitivity.state.collectAsStateWithLifecycle()
    val sessionId by AudioFx.sessionId.collectAsStateWithLifecycle()

    val wave = remember { mutableStateOf<ByteArray?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    // Hoisted because tr() is @Composable and cannot run inside DisposableEffect.
    val missingMicPermissionMsg = tr("Falta el permiso de micrófono")
    val deviceUnavailableMsg = tr("No disponible en este dispositivo")

    DisposableEffect(sessionId, enabled, micGranted) {
        var visualizer: Visualizer? = null
        error = null
        if (enabled && sessionId > 0) {
            //1) intentamos con la sesión del reproductor;2) fallback al mix global
            // (sesión0), que es el que suele exigir permiso de micrófono.
            val targets = intArrayOf(sessionId, 0)
            for (target in targets) {
                try {
                    visualizer = Visualizer(target).apply {
                        setDataCaptureListener(
                            object : Visualizer.OnDataCaptureListener {
                                override fun onWaveFormDataCapture(
                                    v: Visualizer,
                                    waveform: ByteArray,
                                    samplingRate: Int,
                                ) {
                                    wave.value = waveform.copyOf()
                                }

                                override fun onFftDataCapture(
                                    v: Visualizer,
                                    fft: ByteArray,
                                    samplingRate: Int,
                                ) = Unit
                            },
                            (Visualizer.getMaxCaptureRate() / 2).coerceAtLeast(8_000),
                            false,
                            true,
                        )
                        scalingMode = Visualizer.SCALING_MODE_NORMALIZED
                        this.enabled = true
                    }
                    error = null
                    break
                } catch (t: Throwable) {
                    runCatching { visualizer?.release() }
                    visualizer = null
                }
            }
            if (visualizer == null) {
                error = if (!micGranted) {
                    missingMicPermissionMsg
                } else {
                    deviceUnavailableMsg
                }
            }
        }
        onDispose {
            runCatching {
                visualizer?.enabled = false
                visualizer?.release()
            }
            wave.value = null
        }
    }

    val currentStyle = style
    val amp = sensitivity
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(130.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(LumiSurfaceHigh.copy(alpha = 0.5f))
            .border(1.dp, LumiBorderSoft, RoundedCornerShape(22.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val data = wave.value
            val pink = LumiPink
            if (data == null || data.isEmpty()) {
                drawLine(
                    color = pink.copy(alpha = 0.35f),
                    start = Offset(16.dp.toPx(), size.height / 2),
                    end = Offset(size.width - 16.dp.toPx(), size.height / 2),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                return@Canvas
            }
            when (currentStyle) {
                VisualizerStyle.BARS -> {
                    val bars = 42
                    val step = (data.size / bars).coerceAtLeast(1)
                    repeat(bars) { i ->
                        var sum = 0
                        for (j in 0 until step) {
                            val idx = (i * step + j).coerceAtMost(data.lastIndex)
                            sum += (data[idx].toInt() and 0xFF) - 128
                        }
                        val normalized = (sum / step.toFloat()) / 128f * amp
                        val barHeight = (size.height / 2f) *
                            abs(normalized).coerceIn(0.03f, 1f)
                        val x = size.width * (i + 0.5f) / bars
                        drawRoundRect(
                            color = pink,
                            topLeft = Offset(x - 3.dp.toPx(), size.height / 2f - barHeight),
                            size = Size(6.dp.toPx(), barHeight * 2f),
                            cornerRadius = CornerRadius(3.dp.toPx()),
                        )
                    }
                }
                VisualizerStyle.WAVE -> {
                    val path = Path()
                    val usable = size.width - 32.dp.toPx()
                    data.forEachIndexed { i, byte ->
                        val x = 16.dp.toPx() + usable * i / (data.size - 1).coerceAtLeast(1)
                        val normalized = ((byte.toInt() and 0xFF) - 128) / 128f * amp
                        val y = size.height / 2f +
                            normalized * (size.height / 2f - 4.dp.toPx())
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        color = pink,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
                VisualizerStyle.DOTS -> {
                    val points = 34
                    val step = (data.size / points).coerceAtLeast(1)
                    repeat(points) { i ->
                        val idx = (i * step).coerceAtMost(data.lastIndex)
                        val normalized = ((data[idx].toInt() and 0xFF) - 128) / 128f * amp
                        val y = size.height / 2f +
                            normalized * (size.height / 2f - 8.dp.toPx())
                        val x = 16.dp.toPx() +
                            (size.width - 32.dp.toPx()) * i / (points - 1)
                        drawCircle(
                            color = pink,
                            radius = 4.dp.toPx(),
                            center = Offset(x, y),
                        )
                    }
                }
            }
        }
        val status = error
            ?: if (sessionId <= 0) tr("Reproduce algo para ver la vista previa") else null
        if (status != null) {
            Text(
                text = status,
                style = MaterialTheme.typography.labelMedium,
                color = LumiMuted,
            )
        }
    }
}

// ---------------------------------------------------------------------------
//3 · Audio
// ---------------------------------------------------------------------------
@Composable
fun AudioSection(
    settings: SettingsStore,
    player: PlayerUiState,
    onBack: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    loudnessScanProgress: String? = null,
    onAnalyzeLoudness: () -> Unit = {},
) {
    val eq by AudioFx.state.collectAsStateWithLifecycle()
    val crossfadeMs by settings.crossfadeMs.state.collectAsStateWithLifecycle()
    val volumeNormalization by settings.volumeNormalization.state.collectAsStateWithLifecycle()

    SectionScaffold(title = "Audio", onBack = onBack) {
        SectionLabel("Velocidad de reproducción")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { speed ->
                LumiFilterChip(
                    text = "${speed}x",
                    selected = abs(player.speed - speed) < 0.01f,
                    onClick = { onSetSpeed(speed) },
                )
            }
        }
        SectionNote("Aplica a todas las pistas hasta que cambies el reproductor.")

        SectionLabel("Fundido entre pistas (crossfade)")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                0L to tr("Sin fundido"),
                3_000L to "3 s",
                6_000L to "6 s",
                12_000L to "12 s",
            ).forEach { (ms, label) ->
                LumiFilterChip(
                    text = label,
                    selected = crossfadeMs == ms,
                    onClick = { settings.crossfadeMs.set(ms) },
                )
            }
        }
        SectionNote("Fundido de salida/entrada entre canciones. 0 = desactivado.")

        SectionLabel("Volumen")
        SettingSwitch(
            title = "Normalizar volumen",
            subtitle = "Iguala el volumen entre canciones según el análisis de tu biblioteca. " +
                "Requiere analizar primero.",
            checked = volumeNormalization,
            onChange = { settings.volumeNormalization.set(it) },
        )
        LumiGhostButton(
            text = tr("Analizar biblioteca"),
            onClick = { if (loudnessScanProgress == null) onAnalyzeLoudness() },
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (loudnessScanProgress == null) 1f else 0.5f),
        )
        loudnessScanProgress?.let { progress ->
            Spacer(Modifier.height(8.dp))
            Text(
                text = progress,
                style = MaterialTheme.typography.labelSmall,
                color = LumiMuted,
            )
        }
        Spacer(Modifier.height(14.dp))

        SectionLabel("Ecualizador")
        if (!eq.available) {
            SectionNote(eq.message ?: "No disponible en este dispositivo.")
        } else {
            SettingSwitch(
                title = "Ecualizador activo",
                subtitle = "${eq.bands.size} ${tr("bandas · efecto en vivo")}",
                checked = eq.enabled,
                onChange = { AudioFx.setEnabled(it) },
            )
            if (eq.presets.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(eq.presets) { preset ->
                        LumiFilterChip(
                            text = preset,
                            selected = eq.selectedPreset == preset,
                            onClick = { AudioFx.applyPreset(preset) },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LumiGhostButton(
                    text = tr("Plano"),
                    onClick = { AudioFx.reset() },
                )
                LumiGhostButton(
                    text = if (eq.enabled) tr("Apagar") else tr("Encender"),
                    onClick = { AudioFx.setEnabled(!eq.enabled) },
                )
            }
            SectionNote("Los cambios se aplican al instante a la música.")
        }
    }
}

// ---------------------------------------------------------------------------
//4 · Interfaz de usuario
// ---------------------------------------------------------------------------
@Composable
fun InterfaceSection(settings: SettingsStore, onBack: () -> Unit) {
    val showVideos by settings.showVideos.state.collectAsStateWithLifecycle()
    val showMiniPlayer by settings.showMiniPlayer.state.collectAsStateWithLifecycle()
    val showNavLabels by settings.showNavLabels.state.collectAsStateWithLifecycle()
    val continueListening by settings.continueListening.state.collectAsStateWithLifecycle()
    val textScale by settings.textScale.state.collectAsStateWithLifecycle()

    SectionScaffold(title = "Interfaz de usuario", onBack = onBack) {
        SectionLabel("Tamaño del texto")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                1.0f to "Normal",
                1.15f to "Grande",
                1.3f to "Muy grande",
            ).forEach { (scale, label) ->
                LumiFilterChip(
                    text = tr(label),
                    selected = abs(textScale - scale) < 0.01f,
                    onClick = { settings.textScale.set(scale) },
                )
            }
        }
        SectionNote("Aplica a toda la app al instante.")

        SectionLabel("Biblioteca")
        SettingSwitch(
            title = "Mostrar videos",
            subtitle = "Incluye MP4 y otros videos en Música",
            checked = showVideos,
            onChange = { settings.showVideos.set(it) },
        )
        SettingSwitch(
            title = "Continuar escuchando",
            subtitle = "Al abrir la app, retoma la última pista (pausada)",
            checked = continueListening,
            onChange = { settings.continueListening.set(it) },
        )
        SectionLabel("Navegación")
        SettingSwitch(
            title = "Mini reproductor",
            subtitle = "Barra compacta arriba de la navegación",
            checked = showMiniPlayer,
            onChange = { settings.showMiniPlayer.set(it) },
        )
        SettingSwitch(
            title = "Etiquetas en la barra",
            subtitle = "Nombres debajo de cada ícono",
            checked = showNavLabels,
            onChange = { settings.showNavLabels.set(it) },
        )
        SectionNote("Los cambios se aplican al instante.")
    }
}

// ---------------------------------------------------------------------------
//5 · Reproductor completo
// ---------------------------------------------------------------------------
@Composable
fun PlayerOptionsSection(settings: SettingsStore, onBack: () -> Unit) {
    val autoOpen by settings.autoOpenPlayerOnVideo.state.collectAsStateWithLifecycle()
    val keepScreenOn by settings.keepScreenOnVideo.state.collectAsStateWithLifecycle()
    val remainingTime by settings.showRemainingTime.state.collectAsStateWithLifecycle()
    val carousel by settings.carouselEnabled.state.collectAsStateWithLifecycle()
    val marquee by settings.marqueeEnabled.state.collectAsStateWithLifecycle()
    val dynamicBg by settings.dynamicPlayerBackground.state.collectAsStateWithLifecycle()

    SectionScaffold(title = "Reproductor completo", onBack = onBack) {
        SectionLabel("Comportamiento")
        SettingSwitch(
            title = "Abrir reproductor con video",
            subtitle = "Al tocar un MP4 se muestra el video",
            checked = autoOpen,
            onChange = { settings.autoOpenPlayerOnVideo.set(it) },
        )
        SettingSwitch(
            title = "Pantalla encendida con video",
            subtitle = "Evita que se apague mientras ves un video",
            checked = keepScreenOn,
            onChange = { settings.keepScreenOnVideo.set(it) },
        )
        SectionLabel("Pantalla de reproducción")
        SettingSwitch(
            title = "Carrusel de carátulas",
            subtitle = "Deslizá para cambiar de pista",
            checked = carousel,
            onChange = { settings.carouselEnabled.set(it) },
        )
        SettingSwitch(
            title = "Título desplazante",
            subtitle = "Los nombres largos se deslizan con fundido",
            checked = marquee,
            onChange = { settings.marqueeEnabled.set(it) },
        )
        SettingSwitch(
            title = "Fondo dinámico",
            subtitle = "Carátula difuminada detrás del reproductor",
            checked = dynamicBg,
            onChange = { settings.dynamicPlayerBackground.set(it) },
        )
        SettingSwitch(
            title = "Tiempo restante",
            subtitle = "Mostrar cuenta regresiva en vez de transcurrido",
            checked = remainingTime,
            onChange = { settings.showRemainingTime.set(it) },
        )
    }
}

// ---------------------------------------------------------------------------
//6 · Ahorro de batería
// ---------------------------------------------------------------------------
@Composable
fun BatterySection(settings: SettingsStore, onBack: () -> Unit) {
    val saver by settings.batterySaver.state.collectAsStateWithLifecycle()
    val visualizerOnlyOnScreen by settings.batteryVisualizer.state.collectAsStateWithLifecycle()
    val cleanAudio by settings.batteryCleanAudio.state.collectAsStateWithLifecycle()
    val videoAudioOnly by settings.batteryVideoAudioOnly.state.collectAsStateWithLifecycle()
    val timerEfficient by settings.batteryTimerEfficient.state.collectAsStateWithLifecycle()
    val downloadCare by settings.batteryDownloadCare.state.collectAsStateWithLifecycle()
    val headphonePause by settings.batteryHeadphonePause.state.collectAsStateWithLifecycle()
    val longSession by settings.batteryLongSession.state.collectAsStateWithLifecycle()
    val longSessionMinutes by settings.batteryLongSessionMinutes.state.collectAsStateWithLifecycle()

    SectionScaffold(title = "Ahorro de batería", onBack = onBack) {
        SettingSwitch(
            title = "Ahorro de batería",
            subtitle = "Reduce el consumo con la pantalla apagada. Cada optimización se puede " +
                "apagar por separado abajo.",
            checked = saver,
            onChange = { settings.batterySaver.set(it) },
        )
        SectionNote(
            "Con la pantalla apagada apaga el visualizador y los efectos que impiden el modo " +
                "de bajo consumo, deja los videos como solo-audio, usa una alarma para el " +
                "temporizador y cuida las descargas con batería baja. Nada cambia cómo suena " +
                "tu música.",
        )

        AnimatedVisibility(visible = saver) {
            Column {
                SectionLabel("Optimizaciones")
                SettingSwitch(
                    title = "Visualizador solo en pantalla",
                    subtitle = "Apaga la captura del visualizador con la pantalla apagada o " +
                        "fuera del reproductor. La onda no se ve, pero deja de gastar batería.",
                    checked = visualizerOnlyOnScreen,
                    onChange = { settings.batteryVisualizer.set(it) },
                )
                SettingSwitch(
                    title = "Audio limpio en segundo plano",
                    subtitle = "Con la pantalla apagada desactivá el ecualizador, el fundido " +
                        "entre canciones y el salto de silencios para permitir el modo de bajo " +
                        "consumo del teléfono. Al encender la pantalla vuelve todo.",
                    checked = cleanAudio,
                    onChange = { settings.batteryCleanAudio.set(it) },
                )
                SettingSwitch(
                    title = "Video solo-audio al bloquear",
                    subtitle = "Si un video sigue sonando con la pantalla apagada, deja de " +
                        "mostrar la imagen y reproduce solo el audio.",
                    checked = videoAudioOnly,
                    onChange = { settings.batteryVideoAudioOnly.set(it) },
                )
                SettingSwitch(
                    title = "Temporizador eficiente",
                    subtitle = "El apagado programado usa una sola alarma en vez de revisar " +
                        "cada 500 ms. La barra de progreso puede actualizarse un poco más lento.",
                    checked = timerEfficient,
                    onChange = { settings.batteryTimerEfficient.set(it) },
                )
                SettingSwitch(
                    title = "Cuidado de descargas",
                    subtitle = "Con batería baja y sin cargar no descarga y prueba menos " +
                        "estrategias de descarga.",
                    checked = downloadCare,
                    onChange = { settings.batteryDownloadCare.set(it) },
                )
                SettingSwitch(
                    title = "Pausa al desconectar auriculares",
                    subtitle = "Pausa la reproducción si se desconectan los auriculares o el " +
                        "Bluetooth.",
                    checked = headphonePause,
                    onChange = { settings.batteryHeadphonePause.set(it) },
                )

                SectionLabel("Sesión larga")
                SettingSwitch(
                    title = "Sesión larga sin actividad",
                    subtitle = "Si pasa el tiempo elegido sin tocar el teléfono y con la " +
                        "pantalla apagada, baja el volumen suavemente y pausa. Viene apagada: " +
                        "activála solo si querés este límite.",
                    checked = longSession,
                    onChange = { settings.batteryLongSession.set(it) },
                )
                AnimatedVisibility(visible = longSession) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                60L to "1 h",
                                120L to "2 h",
                                180L to "3 h",
                                240L to "4 h",
                                360L to "6 h",
                            ).forEach { (minutes, label) ->
                                LumiFilterChip(
                                    text = tr(label),
                                    selected = longSessionMinutes == minutes,
                                    onClick = { settings.batteryLongSessionMinutes.set(minutes) },
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
                SectionNote(
                    "Las pausas por inactividad cuentan solo con la pantalla apagada: si estás " +
                        "usando el teléfono no se activan.",
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
//7 · Archivos & Carpetas
// ---------------------------------------------------------------------------
private fun folderColor(name: String): Color {
    val palette = listOf(
        Color(0xFFF8A8C8), Color(0xFFB79CFF), Color(0xFF7CC0FF),
        Color(0xFFFF8A80), Color(0xFFFFD166), Color(0xFF86E0A3),
    )
    val index = (name.hashCode() and Int.MAX_VALUE) % palette.size
    return palette[index]
}

private val folderPresets = listOf(
    "WhatsApp",
    "Telegram",
    "Recordings",
    "Screenshots",
    "Download",
)

@Composable
fun FilesSection(
    settings: SettingsStore,
    library: LibraryUiState,
    onBack: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onRefreshLibrary: () -> Unit,
) {
    val minDuration by settings.minDurationMs.state.collectAsStateWithLifecycle()
    val maxDuration by settings.maxDurationMs.state.collectAsStateWithLifecycle()
    val excluded by settings.excludedFolders.state.collectAsStateWithLifecycle()
    val strictMetadata by settings.strictMetadata.state.collectAsStateWithLifecycle()
    val hideMessaging by settings.hideMessaging.state.collectAsStateWithLifecycle()
    var newFolder by remember { mutableStateOf("") }

    SectionScaffold(title = "Archivos & Carpetas", onBack = onBack) {
        SectionLabel(tr("Duración mínima"))
        SectionNote(
            "Se ignoran audios/videos más cortos: notas de voz, tonos, clips sueltos.",
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DURATION_OPTIONS.forEach { option ->
                LumiFilterChip(
                    text = tr(option.label),
                    selected = minDuration == option.ms,
                    onClick = { settings.minDurationMs.set(option.ms) },
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        MonoLabel(
            text = "${tr("Actual")}: ${formatMinDuration(minDuration)}",
            color = LumiMuted,
        )

        Spacer(Modifier.height(16.dp))
        SectionLabel(tr("Duración máxima"))
        SectionNote("Útil para descartar mezclas largas o programas completos.")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MAX_DURATION_OPTIONS.forEach { option ->
                LumiFilterChip(
                    text = tr(option.label),
                    selected = maxDuration == option.ms,
                    onClick = { settings.maxDurationMs.set(option.ms) },
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        MonoLabel(
            text = "${tr("Actual")}: ${formatMaxDuration(maxDuration)}",
            color = LumiMuted,
        )

        Spacer(Modifier.height(18.dp))
        SectionLabel(tr("Filtros de canciones"))
        SettingSwitch(
            title = tr("Ocultar notas de voz y mensajería"),
            subtitle = "Detectado por nombre y ruta (WhatsApp, Telegram, capturas...)",
            checked = hideMessaging,
            onChange = { settings.hideMessaging.set(it) },
        )
        SettingSwitch(
            title = tr("Exigir metadatos completos"),
            subtitle = tr("Solo archivos con álbum y artista reales"),
            checked = strictMetadata,
            onChange = { settings.strictMetadata.set(it) },
        )
        SectionNote("Tus descargas de Lumi nunca se ocultan con estos filtros.")

        Spacer(Modifier.height(18.dp))
        SectionLabel(tr("Carpetas excluidas"))
        SectionNote(
            "Los archivos bajo /Carpeta/ se ignoran al escanear la biblioteca.",
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            (folderPresets + excluded.sorted()).distinct().forEach { folder ->
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (folder in excluded) folderColor(folder)
                            else LumiSurfaceHigh.copy(alpha = 0.55f),
                        )
                        .border(
                            width = 1.dp,
                            color = if (folder in excluded) folderColor(folder)
                            else LumiBorderSoft,
                            shape = CircleShape,
                        )
                        .clickable {
                            val next =
                                if (folder in excluded) excluded - folder else excluded + folder
                            settings.excludedFolders.set(next)
                        }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = folder,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (folder in excluded) com.lumi.player.ui.theme.LumiInk
                        else LumiMuted,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        SectionNote(
            "No se abre el explorador: escribí el nombre exacto de la carpeta " +
                "(ej.: DCIM) y tocá Agregar. Lumi oculta todo lo que esté dentro de /Carpeta/.",
        )
        LumiSearchField(
            value = newFolder,
            onValueChange = { newFolder = it },
            placeholder = tr("Escribí el nombre de la carpeta…"),
            onSearch = {
                val folder = newFolder.trim()
                if (folder.isNotEmpty()) {
                    settings.excludedFolders.set(excluded + folder)
                    newFolder = ""
                }
            },
            trailingIcon = Icons.Rounded.Add,
        )
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(LumiPink.copy(alpha = 0.16f))
                .border(1.dp, LumiPink.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                .clickable(enabled = newFolder.isNotBlank()) {
                    val folder = newFolder.trim()
                    if (folder.isNotEmpty()) {
                        settings.excludedFolders.set(excluded + folder)
                        newFolder = ""
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = tr("Agregar carpeta a la exclusión"),
                style = MaterialTheme.typography.labelMedium,
                color = LumiPink,
            )
        }
        SectionNote("Por ejemplo: “DCIM” o “Grabaciones”. No distingue mayúsculas.")

        Spacer(Modifier.height(18.dp))
        SectionLabel(tr("Biblioteca"))
        LumiCard {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (library.hasPermission) LumiMint else LumiPink),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (library.hasPermission) {
                            "${tr("Permisos concedidos")} · ${library.counts.total} ${tr("archivos")}"
                        } else {
                            tr("Sin permiso de archivos")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = LumiMuted,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!library.hasPermission) {
                        LumiGhostButton(
                            text = tr("Permitir"),
                            onClick = onRequestPermission,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        LumiGhostButton(
                            text = tr("Escanear ahora"),
                            onClick = onRefreshLibrary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    LumiGhostButton(
                        text = tr("Ajustes"),
                        onClick = onOpenAppSettings,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        SectionNote(
            "Descargas: Música/Lumi (audio) y Videos/Lumi (video).",
        )
    }
}

// ---------------------------------------------------------------------------
//8 · Configuración avanzada
// ---------------------------------------------------------------------------
@Composable
fun AdvancedSection(
    settings: SettingsStore,
    library: LibraryUiState,
    engine: EngineState,
    onBack: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onUpdateEngine: () -> Unit,
    onClearStats: () -> Unit,
    onClearFavorites: () -> Unit,
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
) {
    val onlyWifi by settings.onlyWifiDownloads.state.collectAsStateWithLifecycle()
    var confirmStats by remember { mutableStateOf(false) }
    var confirmFavorites by remember { mutableStateOf(false) }

    SectionScaffold(title = "Configuración avanzada", onBack = onBack) {
        SectionLabel(tr("Motor de descargas"))
        LumiCard {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                when (engine.phase) {
                                    EnginePhase.READY -> LumiMint
                                    EnginePhase.ERROR -> LumiDanger
                                    else -> LumiMutedDim
                                },
                            ),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when (engine.phase) {
                            EnginePhase.READY -> tr("Listo")
                            EnginePhase.PREPARING -> tr("Preparando")
                            EnginePhase.UPDATING -> tr("Actualizando")
                            EnginePhase.ERROR -> tr("Con problemas")
                            EnginePhase.IDLE -> tr("Sin iniciar")
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = LumiText,
                        modifier = Modifier.weight(1f),
                    )
                    if (engine.isBusy) {
                        InlineSpinner(Modifier.padding(4.dp))
                    } else {
                        Text(
                            text = tr("Actualizar"),
                            style = MaterialTheme.typography.labelMedium,
                            color = LumiPink,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onUpdateEngine)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                        )
                    }
                }
                if (engine.version != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "yt-dlp ${engine.version}",
                        style = MaterialTheme.typography.labelSmall,
                        color = LumiMutedDim,
                    )
                }
                if (engine.message != null && engine.phase != EnginePhase.READY) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = engine.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = LumiMuted,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        SectionLabel(tr("Actualizaciones"))
        LumiCard {
            Column {
                LumiGhostButton(
                    text = tr("Buscar actualizaciones"),
                    onClick = onCheckForUpdates,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                SectionNote("Revisa si hay una versión nueva de Lumi y te avisa para descargarla.")
            }
        }

        Spacer(Modifier.height(16.dp))
        SectionLabel(tr("Descargas"))
        SettingSwitch(
            title = tr("Descargar solo por WiFi"),
            subtitle = tr("Espera una red no medida para descargar"),
            checked = onlyWifi,
            onChange = { settings.onlyWifiDownloads.set(it) },
        )

        SectionLabel(tr("Permisos"))
        LumiCard {
            Column {
                PermissionStatusRow(
                    label = tr("Audio y video"),
                    granted = library.permissions.any,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!library.hasPermission) {
                        LumiGhostButton(
                            text = tr("Permitir"),
                            onClick = onRequestPermission,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    LumiGhostButton(
                        text = tr("Ajustes del sistema"),
                        onClick = onOpenAppSettings,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        SectionLabel(tr("Datos"))
        LumiCard {
            Column {
                DangerRow(
                    title = tr("Borrar estadísticas"),
                    subtitle = "Historial de reproducción",
                    onClick = { confirmStats = true },
                )
                Spacer(Modifier.height(6.dp))
                DangerRow(
                    title = tr("Borrar favoritos"),
                    subtitle = "Todos los corazones",
                    onClick = { confirmFavorites = true },
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LumiGhostButton(
                        text = tr("Exportar copia"),
                        onClick = onExportBackup,
                        modifier = Modifier.weight(1f),
                    )
                    LumiGhostButton(
                        text = tr("Importar copia"),
                        onClick = onImportBackup,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(6.dp))
                SectionNote("La copia guarda ajustes, favoritos y estadísticas en un JSON.")
            }
        }

        Spacer(Modifier.height(16.dp))
        SectionLabel(tr("Acerca de"))
        LumiCard {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Info,
                        contentDescription = null,
                        tint = LumiPink,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Lumi v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.titleSmall,
                        color = LumiText,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = tr("Reproductor local con descargas de YouTube. ") +
                        tr("Descargá solo contenido propio o con permiso. ") +
                        tr("Incluye yt-dlp, Python y FFmpeg (software libre)."),
                    style = MaterialTheme.typography.bodySmall,
                    color = LumiMuted,
                )
            }
        }
    }

    if (confirmStats) {
        SectionConfirmDialog(
            title = "¿Borrar estadísticas?",
            text = "Se eliminará todo el historial de reproducción.",
            onConfirm = {
                onClearStats()
                confirmStats = false
            },
            onDismiss = { confirmStats = false },
        )
    }
    if (confirmFavorites) {
        SectionConfirmDialog(
            title = "¿Borrar favoritos?",
            text = "Se quitarán todos los corazones de tu biblioteca.",
            onConfirm = {
                onClearFavorites()
                confirmFavorites = false
            },
            onDismiss = { confirmFavorites = false },
        )
    }
}

@Composable
private fun PermissionStatusRow(label: String, granted: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (granted) LumiMint else LumiPink),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = LumiMuted,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = if (granted) tr("Concedido") else tr("Pendiente"),
            style = MaterialTheme.typography.labelSmall,
            color = if (granted) LumiMint else LumiPink,
        )
    }
}

@Composable
private fun DangerRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Rounded.DeleteSweep,
            contentDescription = null,
            tint = LumiDanger,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = tr(title),
                style = MaterialTheme.typography.titleSmall,
                color = LumiText,
            )
            Text(
                text = tr(subtitle),
                style = MaterialTheme.typography.labelSmall,
                color = LumiMutedDim,
            )
        }
    }
}

@Composable
private fun SectionConfirmDialog(
    title: String,
    text: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = com.lumi.player.ui.theme.LumiSurface,
        titleContentColor = LumiText,
        textContentColor = LumiMuted,
        title = { Text(tr(title)) },
        text = { Text(tr(text)) },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = onConfirm) {
                Text(tr("Confirmar"), color = LumiDanger)
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) {
                Text(tr("Cancelar"), color = LumiMuted)
            }
        },
    )
}
