package com.lumi.player.ui.screens

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import android.os.PowerManager
import android.os.SystemClock
import android.view.WindowManager

import android.view.LayoutInflater
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.lumi.player.LumiApplication
import com.lumi.player.data.SettingsStore
import com.lumi.player.data.VisualizerStyle
import com.lumi.player.data.db.PlaylistEntity
import com.lumi.player.data.db.TagEntity
import com.lumi.player.data.model.Track
import com.lumi.player.data.repo.CollectionsRepository
import com.lumi.player.playback.AudioFx
import com.lumi.player.ui.i18n.tr
import com.lumi.player.ui.components.Artwork
import com.lumi.player.ui.components.MonoLabel
import com.lumi.player.ui.components.PlayingBars
import com.lumi.player.ui.components.RoundIconButton
import com.lumi.player.ui.theme.LumiBorderSoft
import com.lumi.player.ui.theme.LumiBg
import com.lumi.player.ui.theme.LumiBgDeep
import com.lumi.player.ui.theme.LumiInk
import com.lumi.player.ui.theme.LumiInkDeep
import com.lumi.player.ui.theme.LumiMuted
import com.lumi.player.ui.theme.LumiMutedDim
import com.lumi.player.ui.theme.LumiPink
import com.lumi.player.ui.theme.LumiPinkDeep
import com.lumi.player.ui.theme.LumiPinkSoft
import com.lumi.player.ui.theme.LumiSurface
import com.lumi.player.ui.theme.LumiSurfaceHigh
import com.lumi.player.ui.theme.LumiText
import com.lumi.player.ui.vm.PlayerUiState
import com.lumi.player.util.formatBytes
import com.lumi.player.util.formatDuration
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    state: PlayerUiState,
    controller: MediaController?,
    favoriteKeys: Set<String>,
    onClose: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSeekQueue: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showQueue by remember { mutableStateOf(false) }
    var showEq by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showPlaylistPicker by remember { mutableStateOf(false) }
    var showTagPicker by remember { mutableStateOf(false) }
    var showDetails by remember { mutableStateOf(false) }
    var dragging by remember(state.current?.key) { mutableStateOf<Float?>(null) }
    var fullscreenVideo by rememberSaveable { mutableStateOf(false) }
    val current = state.current
    val eq = AudioFx.state.collectAsStateWithLifecycle().value

    // Opciones de "Ajustes → Reproductor completo"
    val playerContext = LocalContext.current
    val appSettings = (playerContext.applicationContext as LumiApplication)
        .container.settings
    // Colecciones (listas/etiquetas). En pruebas/JVM puede no existir el container.
    val collections: CollectionsRepository? = remember(playerContext) {
        runCatching {
            (playerContext.applicationContext as? LumiApplication)?.container?.collections
        }.getOrNull()
    }
    val carouselOn by appSettings.carouselEnabled.state.collectAsStateWithLifecycle()
    val marqueeOn by appSettings.marqueeEnabled.state.collectAsStateWithLifecycle()
    val dynamicBgOn by appSettings.dynamicPlayerBackground.state.collectAsStateWithLifecycle()
    val remainingOn by appSettings.showRemainingTime.state.collectAsStateWithLifecycle()
    val keepScreenOn by appSettings.keepScreenOnVideo.state.collectAsStateWithLifecycle()

    var dominantCoverColor by remember(current?.key) { mutableStateOf<Color?>(null) }
    // Si cambia (o desaparece) el track, los diálogos del menú dejan de aplicar.
    LaunchedEffect(current?.key) {
        showPlaylistPicker = false
        showTagPicker = false
        showDetails = false
    }
    LaunchedEffect(current?.key, current?.artworkUri, dynamicBgOn) {
        dominantCoverColor = null
        val artworkUri = current?.artworkUri
        if (dynamicBgOn && artworkUri != null) {
            dominantCoverColor = coverTint(playerContext, artworkUri)
        }
    }

    DisposableEffect(keepScreenOn && state.isVideo) {
        val window = (playerContext as? Activity)?.window
        if (keepScreenOn && state.isVideo) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Un track de audio (o sin track) no puede quedarse en pantalla completa.
    LaunchedEffect(state.isVideo) {
        if (!state.isVideo) fullscreenVideo = false
    }

    // Pantalla completa: giro a horizontal y ocultado de barras del sistema.
    DisposableEffect(fullscreenVideo) {
        if (!fullscreenVideo) return@DisposableEffect onDispose {}
        val activity = playerContext as? Activity
        val window = activity?.window
        val insetsController = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        runCatching {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        runCatching {
            insetsController?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController?.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            // Durante un cambio de configuración la nueva composición vuelve a
            // aplicar el modo; restaurar aquí causaría un giro intermedio.
            if (activity?.isChangingConfigurations != true) {
                runCatching {
                    activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
                runCatching { insetsController?.show(WindowInsetsCompat.Type.systemBars()) }
            }
        }
    }

    if (fullscreenVideo) {
        BackHandler { fullscreenVideo = false }
        FullscreenVideoPlayer(
            title = current?.displayTitle.orEmpty(),
            subtitle = current?.displayArtist.orEmpty(),
            controller = controller,
            isPlaying = state.isPlaying,
            positionMs = state.positionMs,
            durationMs = state.durationMs,
            hasNext = state.hasNext,
            hasPrevious = state.hasPrevious,
            onSeek = onSeek,
            onTogglePlay = onTogglePlay,
            onNext = onNext,
            onPrevious = onPrevious,
            onExit = { fullscreenVideo = false },
            modifier = modifier.fillMaxSize(),
        )
        return
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val compact = maxHeight < 740.dp
        val artworkWidthFraction = if (compact) 0.92f else 1f
        val contentHorizontalPadding = if (maxWidth < 348.dp) 8.dp else 22.dp

        if (current != null) {
            val backgroundModel = current.artworkUri
            if (dynamicBgOn && backgroundModel != null && !state.isVideo) {
                AsyncImage(
                    model = backgroundModel,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(60.dp)
                        .then(Modifier.background(Color.Transparent)),
                    alpha = 0.30f,
                )
            }
        }
        val scrimColors = dominantCoverColor?.let { tint ->
            listOf(
                tint.copy(alpha = 0.45f),
                LumiBg.copy(alpha = 0.88f),
                LumiBgDeep,
            )
        } ?: listOf(
            LumiBg.copy(alpha = 0.42f),
            LumiBg.copy(alpha = 0.90f),
            LumiBgDeep,
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(colors = scrimColors)),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = contentHorizontalPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            ) {
                RoundIconButton(
                    icon = Icons.Rounded.ExpandMore,
                    contentDescription = tr("Cerrar reproductor"),
                    onClick = onClose,
                    modifier = Modifier.align(Alignment.CenterStart),
                )
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    MonoLabel(
                        text = when {
                            state.isPlaying -> tr("Reproduciendo")
                            current != null -> tr("En pausa")
                            else -> "Lumi player"
                        },
                        color = LumiPink,
                    )
                    Text(
                        text = if (state.isVideo) "VIDEO" else "AUDIO",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                        color = LumiMutedDim,
                    )
                }
                Row(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RoundIconButton(
                        icon = Icons.Rounded.QueueMusic,
                        contentDescription = tr("Cola"),
                        onClick = { showQueue = true },
                    )
                    Spacer(Modifier.width(8.dp))
                    Box {
                        val isFav = current != null && current.key in favoriteKeys
                        RoundIconButton(
                            icon = Icons.Rounded.MoreVert,
                            contentDescription = tr("Más opciones"),
                            onClick = { showMenu = true },
                        )
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (isFav) tr("Quitar de favoritos") else tr("Agregar a favoritos"),
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (isFav) {
                                            Icons.Rounded.Favorite
                                        } else {
                                            Icons.Rounded.FavoriteBorder
                                        },
                                        contentDescription = null,
                                        tint = if (isFav) LumiPink else LumiMuted,
                                    )
                                },
                                enabled = current != null,
                                onClick = {
                                    showMenu = false
                                    current?.let(onToggleFavorite)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(tr("Añadir a playlist…")) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.PlaylistAdd, null, tint = LumiMuted)
                                },
                                enabled = current != null && collections != null,
                                onClick = {
                                    showMenu = false
                                    showPlaylistPicker = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(tr("Añadir etiqueta…")) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Tag, null, tint = LumiMuted)
                                },
                                enabled = current != null && collections != null,
                                onClick = {
                                    showMenu = false
                                    showTagPicker = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(tr("Ver detalles")) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Info, null, tint = LumiMuted)
                                },
                                enabled = current != null,
                                onClick = {
                                    showMenu = false
                                    showDetails = true
                                },
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(if (compact) 12.dp else 20.dp))

            if (current == null) {
                Spacer(Modifier.height(if (compact) 24.dp else 40.dp))
                Text(
                    text = tr("Nada en reproducción"),
                    style = MaterialTheme.typography.headlineMedium,
                    color = LumiMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                if (carouselOn) {
                    PlayerArtworkCarousel(
                        tracks = state.queue.ifEmpty { listOf(current) },
                        currentIndex = state.currentIndex,
                        onSeekQueue = onSeekQueue,
                        controller = controller,
                        onEnterFullscreen = if (state.isVideo) {
                            ({ fullscreenVideo = true })
                        } else {
                            null
                        },
                        modifier = Modifier.fillMaxWidth(artworkWidthFraction),
                    )
                } else if (state.isVideo) {
                    // Carrusel desactivado: el video igual debe verse (y mantener
                    // el doble toque para +/- 10 s).
                    GestureVideoSurface(
                        controller = controller,
                        onFullscreen = { fullscreenVideo = true },
                        modifier = Modifier
                            .fillMaxWidth(artworkWidthFraction)
                            .aspectRatio(1f)
                            .shadow(
                                elevation = 34.dp,
                                shape = RoundedCornerShape(30.dp),
                                ambientColor = LumiPink.copy(alpha = 0.26f),
                                spotColor = LumiPink.copy(alpha = 0.38f),
                            )
                            .clip(RoundedCornerShape(30.dp)),
                    )
                } else {
                    GestureAudioSurface(
                        track = current,
                        controller = controller,
                        modifier = Modifier
                            .fillMaxWidth(artworkWidthFraction)
                            .aspectRatio(1f),
                    )
                }

                Spacer(Modifier.height(if (compact) 12.dp else 20.dp))
                if (marqueeOn) {
                    MarqueeTitle(
                        text = current.displayTitle,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Text(
                        text = current.displayTitle,
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.headlineLarge
                            .copy(fontWeight = FontWeight.SemiBold),
                        color = LumiText,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = current.displayArtist,
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LumiMuted,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(Modifier.height(if (compact) 8.dp else 14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PillAction(
                        icon = Icons.Rounded.GraphicEq,
                        label = tr("Ecualizador"),
                        onClick = { showEq = true },
                        modifier = Modifier.weight(1.2f),
                    )
                    Spacer(Modifier.width(6.dp))
                    PillAction(
                        icon = Icons.Rounded.QueueMusic,
                        label = tr("Cola") + " · ${state.queue.size}",
                        onClick = { showQueue = true },
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(6.dp))
                    PillAction(
                        icon = Icons.Rounded.FormatQuote,
                        label = tr("Letra"),
                        onClick = { showLyrics = true },
                        modifier = Modifier.weight(0.85f),
                    )
                    Spacer(Modifier.width(8.dp))
                    RoundIconButton(
                        icon = if (current.key in favoriteKeys) {
                            Icons.Rounded.Favorite
                        } else {
                            Icons.Rounded.FavoriteBorder
                        },
                        contentDescription = tr("Favorito"),
                        onClick = { onToggleFavorite(current) },
                        tint = if (current.key in favoriteKeys) LumiPink else LumiMuted,
                        background = if (current.key in favoriteKeys) {
                            LumiPink.copy(alpha = 0.14f)
                        } else {
                            LumiSurfaceHigh.copy(alpha = 0.55f)
                        },
                    )
                }

                Spacer(Modifier.height(if (compact) 4.dp else 8.dp))
                val duration = state.durationMs.coerceAtLeast(1L)
                val fraction = (dragging ?: (state.positionMs.toFloat() / duration.toFloat()))
                    .coerceIn(0f, 1f)
                Spacer(Modifier.height(8.dp))
                Slider(
                    value = fraction,
                    onValueChange = { dragging = it },
                    onValueChangeFinished = {
                        val target = ((dragging ?: fraction) * duration).toLong()
                        dragging = null
                        onSeek(target)
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = LumiPink,
                        activeTrackColor = LumiPink,
                        inactiveTrackColor = LumiBorderSoft,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth()) {
                    Text(
                        text = formatDuration(((dragging ?: fraction) * duration).toLong()),
                        style = MaterialTheme.typography.labelSmall,
                        color = LumiMuted,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = if (remainingOn) {
                            val elapsed = ((dragging ?: fraction) * duration).toLong()
                            "-" + formatDuration((duration - elapsed).coerceAtLeast(0L))
                        } else {
                            formatDuration(state.durationMs)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = LumiMutedDim,
                    )
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayerIconButton(
                        icon = Icons.Rounded.Shuffle,
                        contentDescription = tr("Aleatorio"),
                        active = state.shuffle,
                        onClick = onToggleShuffle,
                    )
                    PlayerIconButton(
                        icon = Icons.Rounded.SkipPrevious,
                        contentDescription = tr("Anterior"),
                        size = 42.dp,
                        onClick = onPrevious,
                    )
                    PlayButton(
                        isPlaying = state.isPlaying,
                        onClick = onTogglePlay,
                    )
                    PlayerIconButton(
                        icon = Icons.Rounded.SkipNext,
                        contentDescription = tr("Siguiente"),
                        size = 42.dp,
                        onClick = onNext,
                    )
                    PlayerIconButton(
                        icon = when (state.repeatMode) {
                            Player.REPEAT_MODE_ONE -> Icons.Rounded.RepeatOne
                            else -> Icons.Rounded.Repeat
                        },
                        contentDescription = tr("Repetir"),
                        active = state.repeatMode != Player.REPEAT_MODE_OFF,
                        onClick = onCycleRepeat,
                    )
                }

                PlayerVisualizer(settings = appSettings)

                if (state.currentIndex in state.queue.indices) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "${state.currentIndex + 1} ${tr("de")} ${state.queue.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = LumiMutedDim,
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (showQueue) {
        ModalBottomSheet(
            onDismissRequest = { showQueue = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LumiSurface,
            contentColor = LumiText,
            dragHandle = null,
        ) {
            QueueSheet(
                state = state,
                controller = controller,
                onDismiss = { showQueue = false },
                onSeek = { index ->
                    onSeekQueue(index)
                    showQueue = false
                },
            )
        }
    }

    if (showEq) {
        ModalBottomSheet(
            onDismissRequest = { showEq = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LumiSurface,
            contentColor = LumiText,
            dragHandle = null,
        ) {
            EqualizerSheet(
                eq = eq,
                onDismiss = { showEq = false },
            )
        }
    }

    if (showLyrics && current != null) {
        ModalBottomSheet(
            onDismissRequest = { showLyrics = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LumiSurface,
            contentColor = LumiText,
            dragHandle = null,
        ) {
            LyricsSheet(
                track = current,
                positionMs = state.positionMs,
                onSeek = onSeek,
                onDismiss = { showLyrics = false },
            )
        }
    }

    val track = current
    if (showPlaylistPicker && track != null && collections != null) {
        AddToPlaylistDialog(
            track = track,
            collections = collections,
            onDismiss = { showPlaylistPicker = false },
        )
    }
    if (showTagPicker && track != null && collections != null) {
        AddTagDialog(
            track = track,
            collections = collections,
            onDismiss = { showTagPicker = false },
        )
    }
    if (showDetails && track != null) {
        TrackDetailsDialog(
            track = track,
            onDismiss = { showDetails = false },
        )
    }
}

@Composable
private fun AddToPlaylistDialog(
    track: Track,
    collections: CollectionsRepository,
    onDismiss: () -> Unit,
) {
    val playlists by remember(collections) { collections.playlists }
        .collectAsState(emptyList<PlaylistEntity>())
    val scope = rememberCoroutineScope()
    var creating by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LumiSurface,
        titleContentColor = LumiText,
        textContentColor = LumiMuted,
        title = { Text(tr("Añadir a playlist")) },
        text = {
            if (creating) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text(tr("Nombre de la lista")) },
                )
            } else if (playlists.isEmpty()) {
                Text(
                    text = tr("Todavía no tenés listas. Creá una nueva."),
                    style = MaterialTheme.typography.bodySmall,
                    color = LumiMuted,
                )
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                    items(playlists, key = { it.id }) { playlist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    scope.launch {
                                        runCatching {
                                            collections.addToPlaylist(playlist.id, listOf(track.key))
                                        }
                                        onDismiss()
                                    }
                                }
                                .padding(horizontal = 4.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(playlist.color)),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = playlist.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = LumiText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (creating) {
                        val newName = name
                        scope.launch {
                            runCatching {
                                val id = collections.createPlaylist(newName, "", 0xFF888888L, null)
                                collections.addToPlaylist(id, listOf(track.key))
                            }
                            onDismiss()
                        }
                    } else {
                        creating = true
                    }
                },
            ) {
                Text(if (creating) tr("Crear") else tr("Nueva lista"), color = LumiPink)
            }
        },
        dismissButton = {
            TextButton(onClick = { if (creating) creating = false else onDismiss() }) {
                Text(if (creating) tr("Volver") else tr("Cancelar"), color = LumiMuted)
            }
        },
    )
}

@Composable
private fun AddTagDialog(
    track: Track,
    collections: CollectionsRepository,
    onDismiss: () -> Unit,
) {
    val tags by remember(collections) { collections.tags }
        .collectAsState(emptyList<TagEntity>())
    val taggings by remember(collections) { collections.taggings }
        .collectAsState(emptyMap<String, Set<String>>())
    val assigned = taggings[track.key].orEmpty()
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LumiSurface,
        titleContentColor = LumiText,
        textContentColor = LumiMuted,
        title = { Text(tr("Añadir etiqueta")) },
        text = {
            if (tags.isEmpty()) {
                Text(
                    text = tr("No hay etiquetas todavía. Creá una desde Biblioteca."),
                    style = MaterialTheme.typography.bodySmall,
                    color = LumiMuted,
                )
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                    items(tags, key = { it.id }) { tag ->
                        val checked = tag.id in assigned
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    scope.launch {
                                        runCatching {
                                            if (checked) {
                                                collections.unassignTag(listOf(track.key), tag.id)
                                            } else {
                                                collections.assignTags(listOf(track.key), tag.id)
                                            }
                                        }
                                    }
                                }
                                .padding(horizontal = 4.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(tag.color)),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = tag.name,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                                color = LumiText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (checked) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = LumiPink,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Listo"), color = LumiPink)
            }
        },
    )
}

@Composable
private fun TrackDetailsDialog(
    track: Track,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LumiSurface,
        titleContentColor = LumiText,
        textContentColor = LumiMuted,
        title = { Text(tr("Detalles")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailLine(tr("Título"), track.displayTitle)
                DetailLine(tr("Artista"), track.displayArtist)
                DetailLine(tr("Álbum"), track.album?.takeIf { it.isNotBlank() } ?: "—")
                DetailLine(tr("Duración"), formatDuration(track.durationMs))
                DetailLine(tr("Tamaño"), formatBytes(track.sizeBytes))
                DetailLine(
                    tr("Tipo"),
                    when {
                        track.isVideo -> tr("Video")
                        track.isDownload -> tr("Descarga")
                        else -> tr("Audio")
                    },
                )
                Column {
                    Text(
                        text = tr("Ubicación"),
                        style = MaterialTheme.typography.labelSmall,
                        color = LumiMutedDim,
                    )
                    Text(
                        text = track.uri,
                        style = MaterialTheme.typography.labelSmall,
                        color = LumiMuted,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Cerrar"), color = LumiPink)
            }
        },
    )
}

@Composable
private fun DetailLine(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LumiMutedDim,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = LumiText,
        )
    }
}

@Composable
private fun PlayerVisualizer(settings: SettingsStore) {
    val settingsEnabled by settings.visualizerEnabled.state.collectAsStateWithLifecycle()
    val style by settings.visualizerStyle.state.collectAsStateWithLifecycle()
    val sensitivity by settings.visualizerSensitivity.state.collectAsStateWithLifecycle()
    val sessionId by AudioFx.sessionId.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val batterySaver by settings.batterySaver.state.collectAsStateWithLifecycle()
    val batteryVisualizer by settings.batteryVisualizer.state.collectAsStateWithLifecycle()
    val saverVisualizer = batterySaver && batteryVisualizer
    val powerManager = remember(context) {
        context.getSystemService(Context.POWER_SERVICE) as PowerManager
    }
    var micGranted by remember(context) {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        micGranted = granted
    }

    val wave = remember { mutableStateOf<ByteArray?>(null) }
    var unavailable by remember { mutableStateOf(false) }

    DisposableEffect(settingsEnabled, sessionId, micGranted, saverVisualizer) {
        var visualizer: Visualizer? = null
        var receiver: BroadcastReceiver? = null
        // Instantáneas llanas para poder capturarlas desde funciones locales y
        // desde el receptor sin depender de propiedades delegadas.
        val enabled = settingsEnabled
        val mic = micGranted
        val sid = sessionId
        unavailable = false
        wave.value = null

        fun releaseCapture() {
            runCatching {
                visualizer?.enabled = false
                visualizer?.release()
            }
            visualizer = null
            wave.value = null
        }

        fun attachCapture() {
            if (!enabled || visualizer != null) return
            val targets = if (mic) {
                intArrayOf(0, sid)
            } else {
                intArrayOf(sid)
            }
            var lastWaveAt = 0L
            for (target in targets) {
                if (target < 0) continue
                var candidate: Visualizer? = null
                try {
                    val created = Visualizer(target)
                    candidate = created
                    created.setCaptureSize(Visualizer.getCaptureSizeRange().last())
                    created.setDataCaptureListener(
                        object : Visualizer.OnDataCaptureListener {
                            override fun onWaveFormDataCapture(
                                v: Visualizer,
                                waveform: ByteArray,
                                samplingRate: Int,
                            ) {
                                if (saverVisualizer) {
                                    // Ahorro de batería: limita el refresco de la
                                    // onda a ~5 Hz para reducir CPU sin rediseñar.
                                    val now = SystemClock.elapsedRealtime()
                                    if (now - lastWaveAt < 200L) return
                                    lastWaveAt = now
                                }
                                wave.value = waveform.copyOf()
                            }

                            override fun onFftDataCapture(
                                v: Visualizer,
                                fft: ByteArray,
                                samplingRate: Int,
                            ) = Unit
                        },
                        (Visualizer.getMaxCaptureRate() / 2).coerceAtLeast(8_000),
                        true,
                        false,
                    )
                    created.scalingMode = Visualizer.SCALING_MODE_NORMALIZED
                    created.enabled = true
                    visualizer = created
                    unavailable = false
                    break
                } catch (_: Throwable) {
                    runCatching { candidate?.release() }
                    visualizer = null
                }
            }
            if (visualizer == null) {
                unavailable = true
            }
        }

        if (saverVisualizer) {
            // Ahorro de batería: no se captura con la pantalla apagada; al
            // encenderla se vuelve a enganchar si el efecto sigue compuesto.
            if (powerManager.isInteractive) attachCapture()
            val screenReceiver = object : BroadcastReceiver() {
                override fun onReceive(receiverContext: Context?, intent: Intent?) {
                    when (intent?.action) {
                        Intent.ACTION_SCREEN_OFF -> releaseCapture()
                        Intent.ACTION_SCREEN_ON -> if (enabled) attachCapture()
                    }
                }
            }
            receiver = screenReceiver
            ContextCompat.registerReceiver(
                context,
                screenReceiver,
                IntentFilter().apply {
                    addAction(Intent.ACTION_SCREEN_OFF)
                    addAction(Intent.ACTION_SCREEN_ON)
                },
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        } else {
            attachCapture()
        }

        onDispose {
            receiver?.let { runCatching { context.unregisterReceiver(it) } }
            releaseCapture()
        }
    }

    if (!settingsEnabled) {
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = LumiMutedDim,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = tr("Onda apagada · activarla en Ajustes → Visualizador"),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = LumiMutedDim,
                maxLines = 1,
            )
        }
        return
    }

    val currentStyle = style
    val amp = sensitivity
    Spacer(Modifier.height(10.dp))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(LumiSurfaceHigh.copy(alpha = 0.45f))
            .border(1.dp, LumiBorderSoft, RoundedCornerShape(18.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 16.dp),
        ) {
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
        if (!micGranted) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(LumiPink.copy(alpha = 0.16f))
                        .clickable { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                        .padding(horizontal = 13.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = LumiPink,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = tr("Activar onda"),
                        style = MaterialTheme.typography.labelMedium,
                        color = LumiPink,
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = tr("Solo para visualizar audio · no se graba nada"),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = LumiMutedDim,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
        Text(
            text = when {
                wave.value != null -> tr("EN VIVO")
                unavailable -> tr("NO DISPONIBLE")
                else -> tr("ESPERANDO AUDIO…")
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 4.dp),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
            color = if (wave.value != null) LumiPink else LumiMutedDim,
        )
    }
}

@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
@Composable
internal fun VideoSurface(controller: MediaController?, modifier: Modifier = Modifier) {
    if (controller == null) {
        Box(
            modifier = modifier.background(LumiSurfaceHigh),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = tr("Conectando video…"),
                style = MaterialTheme.typography.labelMedium,
                color = LumiMuted,
            )
        }
        return
    }
    AndroidView(
        factory = { context ->
            LayoutInflater.from(context)
                .inflate(com.lumi.player.R.layout.view_video_surface, null) as PlayerView
        },
        update = { view ->
            view.player = controller
        },
        modifier = modifier,
    )
}

@Composable
private fun PlayButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(88.dp)
            .shadow(
                elevation = 24.dp,
                shape = CircleShape,
                ambientColor = LumiPink.copy(alpha = 0.7f),
                spotColor = LumiPink.copy(alpha = 0.8f),
            )
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(LumiPinkSoft, LumiPink, LumiPinkDeep),
                ),
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = if (isPlaying) tr("Pausar") else tr("Reproducir"),
            tint = LumiInk,
            modifier = Modifier.size(40.dp),
        )
    }
}

@Composable
private fun PlayerIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    active: Boolean = false,
    size: androidx.compose.ui.unit.Dp = 28.dp,
) {
    Box(
        modifier = Modifier
            .size(54.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) LumiPink else LumiMuted,
            modifier = Modifier.size(size),
        )
    }
}

@Composable
private fun PillAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(LumiSurfaceHigh.copy(alpha = 0.55f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = LumiPink, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(7.dp))
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelMedium,
            color = LumiText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val QueueRowHeight = 62.dp

private data class QueueEntry(val id: Long, val track: Track)

@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
@Composable
private fun QueueSheet(
    state: PlayerUiState,
    controller: MediaController?,
    onDismiss: () -> Unit,
    onSeek: (Int) -> Unit,
) {
    val density = LocalDensity.current
    val rowHeightPx = with(density) { QueueRowHeight.toPx() }
    var nextEntryId by remember { mutableStateOf(state.queue.size.toLong()) }
    val entries = remember {
        mutableStateListOf<QueueEntry>().apply {
            state.queue.forEachIndexed { index, track ->
                add(QueueEntry(index.toLong(), track))
            }
        }
    }
    var dragActive by remember { mutableStateOf(false) }
    var dragAnchor by remember { mutableStateOf(-1) }
    var dragFrom by remember { mutableStateOf(-1) }
    var dragAccum by remember { mutableStateOf(0f) }

    LaunchedEffect(state.queue) {
        if (dragActive) return@LaunchedEffect
        val sameOrder = entries.size == state.queue.size &&
            state.queue.indices.all { entries[it].track.key == state.queue[it].key }
        if (!sameOrder) {
            entries.clear()
            state.queue.forEach { track -> entries += QueueEntry(nextEntryId++, track) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                MonoLabel(text = tr("Cola"), color = LumiPink)
                Text(
                    text = tr("A continuación"),
                    style = MaterialTheme.typography.headlineMedium,
                    color = LumiText,
                )
            }
            RoundIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = tr("Cerrar"),
                onClick = onDismiss,
            )
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(modifier = Modifier.heightIn(max = 460.dp)) {
            itemsIndexed(entries, key = { _, entry -> entry.id }) { index, entry ->
                val track = entry.track
                QueueRow(
                    track = track,
                    isCurrent = track.key == state.current?.key,
                    isPlaying = state.isPlaying,
                    onClick = { onSeek(index) },
                    onDragStart = {
                        dragActive = true
                        dragAnchor = index
                        dragFrom = index
                        dragAccum = 0f
                    },
                    onDragDelta = { deltaY ->
                        if (dragAnchor >= 0) {
                            dragAccum += deltaY
                            while (dragAccum >= rowHeightPx && dragFrom < entries.lastIndex) {
                                entries.add(dragFrom + 1, entries.removeAt(dragFrom))
                                dragFrom += 1
                                dragAccum -= rowHeightPx
                            }
                            while (dragAccum <= -rowHeightPx && dragFrom > 0) {
                                entries.add(dragFrom - 1, entries.removeAt(dragFrom))
                                dragFrom -= 1
                                dragAccum += rowHeightPx
                            }
                        }
                    },
                    onDragEnd = {
                        val from = dragAnchor
                        val to = dragFrom
                        dragActive = false
                        dragAnchor = -1
                        dragFrom = -1
                        dragAccum = 0f
                        if (from >= 0 && to >= 0 && from != to) {
                            runCatching { controller?.moveMediaItem(from, to) }
                        }
                    },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

@Composable
private fun QueueRow(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onDragStart: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(QueueRowHeight)
            .clip(RoundedCornerShape(16.dp))
            .background(if (isCurrent) LumiPink.copy(alpha = 0.08f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(track, Modifier.size(46.dp), corner = 13.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = track.displayTitle,
                style = MaterialTheme.typography.titleSmall,
                color = if (isCurrent) LumiPink else LumiText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.displayArtist,
                style = MaterialTheme.typography.labelSmall,
                color = LumiMutedDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isCurrent && isPlaying) {
            PlayingBars()
        } else {
            Text(
                text = formatDuration(track.durationMs),
                style = MaterialTheme.typography.labelSmall,
                color = LumiMutedDim,
            )
        }
        Spacer(Modifier.width(2.dp))
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .pointerInput(track.key) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { onDragStart() },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            onDragDelta(dragAmount.y)
                        },
                        onDragEnd = { onDragEnd() },
                        onDragCancel = { onDragEnd() },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.DragHandle,
                contentDescription = tr("Reordenar"),
                tint = LumiMutedDim,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun EqualizerSheet(
    eq: com.lumi.player.playback.EqState,
    onDismiss: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 560.dp),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 20.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    MonoLabel(text = tr("Filtros de audio"), color = LumiPink)
                    Text(
                        text = tr("Ecualizador"),
                        style = MaterialTheme.typography.headlineMedium,
                        color = LumiText,
                    )
                }
                RoundIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = tr("Cerrar"),
                    onClick = onDismiss,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(LumiSurfaceHigh.copy(alpha = 0.4f))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (eq.available) tr("Activar ecualizador") else tr("No disponible"),
                        style = MaterialTheme.typography.titleSmall,
                        color = LumiText,
                    )
                    Text(
                        text = eq.message ?: tr("El efecto se aplica en vivo."),
                        style = MaterialTheme.typography.labelSmall,
                        color = LumiMutedDim,
                    )
                }
                Switch(
                    checked = eq.enabled,
                    onCheckedChange = AudioFx::setEnabled,
                    enabled = eq.available,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = LumiInk,
                        checkedTrackColor = LumiPink,
                        uncheckedThumbColor = LumiMuted,
                        uncheckedTrackColor = LumiSurfaceHigh,
                    ),
                )
            }
            if (eq.available && eq.presets.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                MonoLabel(text = tr("Presets"))
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(eq.presets) { preset ->
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (eq.selectedPreset == preset) LumiPink else LumiSurfaceHigh.copy(alpha = 0.55f),
                                )
                                .clickable { AudioFx.applyPreset(preset) }
                                .padding(horizontal = 13.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (eq.selectedPreset == preset) LumiInk else LumiMuted,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        if (eq.available) {
            items(eq.bands, key = { "band-${it.index}" }) { band ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = band.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = LumiMuted,
                            modifier = Modifier.width(62.dp),
                        )
                        val minLevel = band.minMb.toFloat()
                        val maxLevel = band.maxMb.toFloat().coerceAtLeast(minLevel + 1f)
                        Slider(
                            value = band.levelMb.toFloat().coerceIn(minLevel, maxLevel),
                            onValueChange = { AudioFx.setBand(band.index, it.roundToInt()) },
                            valueRange = minLevel..maxLevel,
                            colors = SliderDefaults.colors(
                                thumbColor = LumiPink,
                                activeTrackColor = LumiPink.copy(alpha = 0.7f),
                                inactiveTrackColor = LumiBorderSoft,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = String.format(Locale.US, "%+.1f", band.levelDb),
                            style = MaterialTheme.typography.labelSmall,
                            color = LumiMutedDim,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(42.dp),
                        )
                    }
                }
            }
            item {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(15.dp))
                        .background(LumiSurfaceHigh.copy(alpha = 0.4f))
                        .clickable { AudioFx.reset() }
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = tr("Restablecer"),
                        style = MaterialTheme.typography.labelMedium,
                        color = LumiMuted,
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
        } else {
            item {
                Text(
                    text = tr("Tu dispositivo no expone un ecualizador compatible. El resto del reproductor funciona igual."),
                    style = MaterialTheme.typography.bodySmall,
                    color = LumiMutedDim,
                )
            }
        }
    }
}
