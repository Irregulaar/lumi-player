package com.lumi.player.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.media3.session.MediaController
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.lumi.player.data.model.Track
import com.lumi.player.ui.i18n.tr
import com.lumi.player.ui.components.Artwork
import com.lumi.player.ui.components.InlineSpinner
import com.lumi.player.ui.components.LumiMotion
import com.lumi.player.ui.components.MonoLabel
import com.lumi.player.ui.components.RoundIconButton
import com.lumi.player.ui.theme.LumiBgDeep
import com.lumi.player.ui.theme.LumiMuted
import com.lumi.player.ui.theme.LumiMutedDim
import com.lumi.player.ui.theme.LumiPink
import com.lumi.player.ui.theme.LumiText
import com.lumi.player.util.formatDuration
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

@Composable
internal fun PlayerArtworkCarousel(
    tracks: List<Track>,
    currentIndex: Int,
    onSeekQueue: (Int) -> Unit,
    controller: MediaController?,
    onEnterFullscreen: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val initialPage = currentIndex.coerceIn(0, tracks.lastIndex.coerceAtLeast(0))
    val pagerState = rememberPagerState(
        initialPage = initialPage,
        pageCount = { tracks.size },
    )

    LaunchedEffect(currentIndex, tracks.size) {
        if (tracks.isNotEmpty()) {
            val targetPage = currentIndex.coerceIn(0, tracks.lastIndex)
            if (pagerState.currentPage != targetPage || pagerState.currentPageOffsetFraction != 0f) {
                pagerState.animateScrollToPage(targetPage)
            }
        }
    }

    LaunchedEffect(pagerState.settledPage) {
        val selectedPage = pagerState.settledPage
        if (
            currentIndex in tracks.indices &&
            selectedPage in tracks.indices &&
            selectedPage != currentIndex
        ) {
            onSeekQueue(selectedPage)
        }
    }

    BoxWithConstraints(modifier = modifier) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .height(maxWidth - 40.dp),
            contentPadding = PaddingValues(horizontal = 20.dp),
            pageSpacing = 12.dp,
        ) { page ->
            val track = tracks[page]
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .graphicsLayer {
                        val distance = abs(
                            (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction,
                        ).coerceIn(0f, 1f)
                        val scale = 1f - (distance * 0.055f)
                        scaleX = scale
                        scaleY = scale
                        alpha = 1f - (distance * 0.32f)
                    }
                    .shadow(
                        elevation = 34.dp,
                        shape = RoundedCornerShape(30.dp),
                        ambientColor = LumiPink.copy(alpha = 0.26f),
                        spotColor = LumiPink.copy(alpha = 0.38f),
                    )
                    .clip(RoundedCornerShape(30.dp)),
            ) {
                if (page == currentIndex && track.isVideo) {
                    GestureVideoSurface(
                        controller = controller,
                        onFullscreen = onEnterFullscreen,
                    )
                } else if (page == currentIndex) {
                    GestureAudioSurface(track = track, controller = controller)
                } else {
                    Artwork(
                        track = track,
                        modifier = Modifier.fillMaxSize(),
                        corner = 30.dp,
                        showVideoBadge = false,
                    )
                }
            }
        }
    }
}

@Composable
internal fun GestureVideoSurface(
    controller: MediaController?,
    modifier: Modifier = Modifier.fillMaxSize(),
    onFullscreen: (() -> Unit)? = null,
) {
    var hintText by remember(controller) { mutableStateOf("") }
    var hintVisible by remember(controller) { mutableStateOf(false) }
    var hintVersion by remember(controller) { mutableStateOf(0L) }

    LaunchedEffect(hintVersion) {
        if (!hintVisible) return@LaunchedEffect
        delay(700)
        hintVisible = false
    }

    Box(modifier) {
        VideoSurface(
            controller = controller,
            modifier = Modifier.fillMaxSize(),
        )
        if (controller != null) {
            val activeController = controller
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(activeController) {
                        detectTapGestures(
                            onDoubleTap = { offset ->
                                val delta = seekDoubleTapDelta(offset.x, size.width.toFloat())
                                if (delta != 0L) {
                                    seekBy(activeController, delta)
                                    hintText = if (delta < 0L) "-10s" else "+10s"
                                    hintVisible = true
                                    hintVersion++
                                }
                            },
                            onTap = {
                                if (activeController.isPlaying) {
                                    activeController.pause()
                                } else {
                                    activeController.play()
                                }
                            },
                        )
                    },
            )
        }
        SeekHintOverlay(text = hintText, visible = hintVisible)
        if (onFullscreen != null) {
            FullscreenVideoButton(
                onClick = onFullscreen,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
            )
        }
    }
}

/**
 * Doble toque para audio: mismo comportamiento que el video (+/- 10 s).
 * Se apoya en el carrusel/pager, que sigue manejando el deslizamiento horizontal.
 */
@Composable
internal fun GestureAudioSurface(
    track: Track,
    controller: MediaController?,
    modifier: Modifier = Modifier,
) {
    var hintText by remember(track.key) { mutableStateOf("") }
    var hintVisible by remember(track.key) { mutableStateOf(false) }
    var hintVersion by remember(track.key) { mutableStateOf(0L) }

    LaunchedEffect(hintVersion) {
        if (!hintVisible) return@LaunchedEffect
        delay(700)
        hintVisible = false
    }

    Box(modifier) {
        Artwork(
            track = track,
            modifier = Modifier.fillMaxSize(),
            corner = 30.dp,
            showVideoBadge = false,
        )
        if (controller != null) {
            val activeController = controller
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(activeController, track.key) {
                        detectTapGestures(
                            onDoubleTap = { offset ->
                                val delta = seekDoubleTapDelta(offset.x, size.width.toFloat())
                                if (delta != 0L) {
                                    seekBy(activeController, delta)
                                    hintText = if (delta < 0L) "-10s" else "+10s"
                                    hintVisible = true
                                    hintVersion++
                                }
                            },
                        )
                    },
            )
        }
        SeekHintOverlay(text = hintText, visible = hintVisible)
    }
}

private const val DoubleTapSeekMs = 10_000L

private fun seekDoubleTapDelta(x: Float, width: Float): Long = when {
    x < width / 3f -> -DoubleTapSeekMs
    x > width * 2f / 3f -> DoubleTapSeekMs
    else -> 0L
}

private fun seekBy(controller: MediaController, deltaMs: Long) {
    val total = controller.duration
    val target = controller.currentPosition + deltaMs
    val clamped = if (total > 0L) target.coerceIn(0L, total) else target.coerceAtLeast(0L)
    controller.seekTo(clamped)
}

@Composable
private fun SeekHintOverlay(text: String, visible: Boolean) {
    AnimatedVisibility(
        visible = visible,
        modifier = Modifier.fillMaxSize(),
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = text,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(LumiBgDeep.copy(alpha = 0.78f))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                style = MaterialTheme.typography.titleMedium,
                color = LumiText,
            )
        }
    }
}

/** Botón cuadrado mínimo que se dibuja sobre la esquina del video. */
@Composable
private fun FullscreenVideoButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(LumiBgDeep.copy(alpha = 0.62f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Fullscreen,
            contentDescription = tr("Pantalla completa"),
            tint = LumiText,
            modifier = Modifier.size(21.dp),
        )
    }
}

@Composable
private fun FullscreenControlButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    size: Dp = 46.dp,
    iconSize: Dp = 24.dp,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.42f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * Reproductor de video a pantalla completa (estilo YouTube): video a pantalla
 * completa, toque para mostrar/ocultar controles (auto-ocultos a los 3 s) y
 * doble toque para +/- 10 s. La reproducción sigue usando los callbacks del
 * reproductor existente.
 */
@Composable
internal fun FullscreenVideoPlayer(
    title: String,
    subtitle: String,
    controller: MediaController?,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    hasNext: Boolean,
    hasPrevious: Boolean,
    onSeek: (Long) -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var controlsVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableStateOf(0) }
    var dragging by remember { mutableStateOf<Float?>(null) }
    var hintText by remember { mutableStateOf("") }
    var hintVisible by remember { mutableStateOf(false) }
    var hintVersion by remember { mutableStateOf(0L) }

    val poke: () -> Unit = { interactionTick++ }

    LaunchedEffect(controlsVisible, interactionTick) {
        if (!controlsVisible) return@LaunchedEffect
        delay(3_000)
        controlsVisible = false
    }

    LaunchedEffect(hintVersion) {
        if (!hintVisible) return@LaunchedEffect
        delay(700)
        hintVisible = false
    }

    val seekRelative: (Long) -> Unit = { delta ->
        val total = controller?.duration?.takeIf { it > 0L } ?: durationMs
        val base = controller?.currentPosition ?: positionMs
        val raw = base + delta
        val target = if (total > 0L) raw.coerceIn(0L, total) else raw.coerceAtLeast(0L)
        onSeek(target)
        hintText = if (delta < 0L) "-10s" else "+10s"
        hintVisible = true
        hintVersion++
        interactionTick++
    }

    val hasDuration = durationMs > 0L
    val duration = if (hasDuration) durationMs else 1L
    val fraction = (dragging ?: (positionMs.toFloat() / duration.toFloat())).coerceIn(0f, 1f)
    val shownPosition = ((dragging ?: fraction) * duration).toLong()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        VideoSurface(
            controller = controller,
            modifier = Modifier.fillMaxSize(),
        )

        // Capa de gestos: un toque alterna los controles y el doble toque salta
        // +/- 10 s igual que en la superficie de video normal.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(controller) {
                    detectTapGestures(
                        onTap = {
                            controlsVisible = !controlsVisible
                            interactionTick++
                        },
                        onDoubleTap = { offset ->
                            val delta = seekDoubleTapDelta(offset.x, size.width.toFloat())
                            if (delta != 0L) {
                                seekRelative(delta)
                            }
                        },
                    )
                },
        )

        SeekHintOverlay(text = hintText, visible = hintVisible)

        AnimatedVisibility(
            visible = controlsVisible,
            modifier = Modifier.fillMaxSize(),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.55f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.72f),
                            ),
                        ),
                    ),
            ) {
                // Fila superior: salir de pantalla completa + título.
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .safeDrawingPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RoundIconButton(
                        icon = Icons.Rounded.FullscreenExit,
                        contentDescription = tr("Salir de pantalla completa"),
                        onClick = onExit,
                        tint = Color.White,
                        background = Color.Black.copy(alpha = 0.45f),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Botón central de play/pausa.
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable {
                            onTogglePlay()
                            poke()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) tr("Pausar") else tr("Reproducir"),
                        tint = Color.White,
                        modifier = Modifier.size(36.dp),
                    )
                }

                // Controles inferiores: barra de progreso, tiempos y transporte.
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .safeDrawingPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Slider(
                        value = fraction,
                        onValueChange = {
                            dragging = it
                            poke()
                        },
                        onValueChangeFinished = {
                            val targetFraction = (dragging ?: fraction).coerceIn(0f, 1f)
                            onSeek((targetFraction * duration).toLong())
                            dragging = null
                            poke()
                        },
                        enabled = hasDuration,
                        colors = SliderDefaults.colors(
                            thumbColor = LumiPink,
                            activeTrackColor = LumiPink,
                            inactiveTrackColor = Color.White.copy(alpha = 0.32f),
                            disabledThumbColor = Color.White.copy(alpha = 0.4f),
                            disabledActiveTrackColor = Color.White.copy(alpha = 0.2f),
                            disabledInactiveTrackColor = Color.White.copy(alpha = 0.16f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(Modifier.fillMaxWidth()) {
                        Text(
                            text = formatDuration(shownPosition),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = formatDuration(if (hasDuration) durationMs else 0L),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (hasPrevious) {
                            FullscreenControlButton(
                                icon = Icons.Rounded.SkipPrevious,
                                contentDescription = tr("Anterior"),
                                onClick = {
                                    onPrevious()
                                    poke()
                                },
                            )
                            Spacer(Modifier.width(12.dp))
                        }
                        FullscreenControlButton(
                            icon = Icons.Rounded.Replay10,
                            contentDescription = tr("Retroceder 10 segundos"),
                            onClick = { seekRelative(-DoubleTapSeekMs) },
                        )
                        Spacer(Modifier.width(12.dp))
                        FullscreenControlButton(
                            icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) tr("Pausar") else tr("Reproducir"),
                            onClick = {
                                onTogglePlay()
                                poke()
                            },
                            size = 54.dp,
                            iconSize = 28.dp,
                        )
                        Spacer(Modifier.width(12.dp))
                        FullscreenControlButton(
                            icon = Icons.Rounded.Forward10,
                            contentDescription = tr("Avanzar 10 segundos"),
                            onClick = { seekRelative(DoubleTapSeekMs) },
                        )
                        if (hasNext) {
                            Spacer(Modifier.width(12.dp))
                            FullscreenControlButton(
                                icon = Icons.Rounded.SkipNext,
                                contentDescription = tr("Siguiente"),
                                onClick = {
                                    onNext()
                                    poke()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class LyricLine(
    val timeMs: Long,
    val text: String,
)

private data class LyricsPayload(
    val synced: List<LyricLine>,
    val plain: String,
    val instrumental: Boolean,
)

private val LrcTimestamp = Regex("""\[(\d+):(\d{2})(?:\.(\d{1,3}))?\]""")

@Composable
internal fun LyricsSheet(
    track: Track,
    positionMs: Long,
    onSeek: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val baseQuery = remember(track.key) { lyricsQueryFor(track) }
    var loading by remember(track.key) { mutableStateOf(true) }
    var content by remember(track.key) { mutableStateOf<LyricsPayload?>(null) }
    var retryToken by remember(track.key) { mutableStateOf(0) }
    var manualOverride by remember(track.key) { mutableStateOf(false) }
    var manualOpen by remember(track.key) { mutableStateOf(false) }
    var manualTitle by remember(track.key) { mutableStateOf(baseQuery.title) }
    var manualArtist by remember(track.key) { mutableStateOf(baseQuery.artist) }
    var manualLoading by remember(track.key) { mutableStateOf(false) }
    var manualResult by remember(track.key) { mutableStateOf<ManualSearchResult?>(null) }
    var manualError by remember(track.key) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val retry: () -> Unit = {
        LyricsCache.clear(track.key)
        manualOverride = false
        retryToken++
    }

    LaunchedEffect(track.key, retryToken) {
        loading = true
        content = null
        try {
            val cached = LyricsCache.read(track.key)
            val fetched: LyricsPayload? = when (cached) {
                is LyricsCacheRead.Hit -> cached.payload
                is LyricsCacheRead.Miss -> null
                is LyricsCacheRead.Absent -> withContext(Dispatchers.IO) { fetchLyrics(track) }
            }
            // Una búsqueda manual elegida mientras cargaba la automática manda.
            if (!manualOverride) {
                if (cached is LyricsCacheRead.Absent) LyricsCache.store(track.key, fetched)
                content = fetched
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            if (!manualOverride) content = null
        }
        loading = false
    }

    // Resultado manual: pisa el automático y queda cacheado para esta canción.
    val applyManualPayload: (LyricsPayload) -> Unit = { payload ->
        LyricsCache.store(track.key, payload)
        manualOverride = true
        content = payload
        loading = false
        manualOpen = false
        manualResult = null
        manualError = false
    }

    val runManualSearch: () -> Unit = {
        manualLoading = true
        manualError = false
        manualResult = null
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    manualLyricsSearch(manualTitle, manualArtist, track)
                }
                when (result) {
                    is ManualSearchResult.Exact -> applyManualPayload(result.payload)
                    else -> manualResult = result
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                manualError = true
            } finally {
                manualLoading = false
            }
        }
    }

    val pickCandidate: (ManualLyricsCandidate) -> Unit = { candidate ->
        manualLoading = true
        manualError = false
        scope.launch {
            try {
                val payload = withContext(Dispatchers.IO) {
                    resolveManualCandidate(candidate)
                }
                if (payload == null) {
                    manualError = true
                } else {
                    applyManualPayload(payload)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                manualError = true
            } finally {
                manualLoading = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                MonoLabel(text = tr("Letra"), color = LumiPink)
                Text(
                    text = track.displayTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = LumiText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            RoundIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = "Cerrar letra",
                onClick = onDismiss,
            )
        }
        Spacer(Modifier.height(12.dp))

        LyricsPillButton(
            text = tr("Buscar manualmente"),
            icon = Icons.Rounded.Search,
            active = manualOpen,
            onClick = {
                manualOpen = !manualOpen
                if (manualOpen) {
                    manualError = false
                    manualResult = null
                }
            },
        )
        Spacer(Modifier.height(12.dp))

        if (manualOpen) {
            ManualLyricsSearchPanel(
                title = manualTitle,
                artist = manualArtist,
                onTitleChange = { manualTitle = it },
                onArtistChange = { manualArtist = it },
                loading = manualLoading,
                error = manualError,
                result = manualResult,
                onSearch = runManualSearch,
                onPick = pickCandidate,
            )
        } else {
            val lyrics = content
            when {
                loading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        InlineSpinner()
                        Spacer(Modifier.width(9.dp))
                        Text(
                            text = tr("Buscando letra…"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = LumiMuted,
                        )
                    }
                }

                lyrics == null -> LyricsMissing(onRetry = retry)

                lyrics.synced.isNotEmpty() -> SyncedLyricsList(
                    lines = lyrics.synced,
                    positionMs = positionMs,
                    onSeek = onSeek,
                )

                lyrics.instrumental -> LyricsMessage(tr("Pista instrumental"))

                lyrics.plain.isNotBlank() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 460.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Text(
                            text = lyrics.plain,
                            modifier = Modifier.padding(bottom = 12.dp),
                            style = MaterialTheme.typography.bodyLarge,
                            color = LumiText,
                        )
                    }
                }

                else -> LyricsMissing(onRetry = retry)
            }
        }
    }
}

/** Botón tipo píldora reutilizado por la búsqueda manual de letras. */
@Composable
private fun LyricsPillButton(
    text: String,
    icon: ImageVector? = null,
    active: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val tint = if (enabled) LumiPink else LumiMutedDim
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                LumiPink.copy(
                    alpha = when {
                        !enabled -> 0.05f
                        active -> 0.22f
                        else -> 0.12f
                    },
                ),
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = tint,
        )
    }
}

@Composable
private fun ManualLyricsSearchPanel(
    title: String,
    artist: String,
    onTitleChange: (String) -> Unit,
    onArtistChange: (String) -> Unit,
    loading: Boolean,
    error: Boolean,
    result: ManualSearchResult?,
    onSearch: () -> Unit,
    onPick: (ManualLyricsCandidate) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = title,
            onValueChange = onTitleChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text(tr("Título")) },
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = artist,
            onValueChange = onArtistChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text(tr("Artista")) },
        )
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            LyricsPillButton(
                text = tr("Buscar"),
                icon = Icons.Rounded.Search,
                enabled = title.isNotBlank() && !loading,
                onClick = onSearch,
            )
            if (loading) {
                Spacer(Modifier.width(10.dp))
                InlineSpinner()
            }
        }
        when {
            error -> ManualLyricsNotice(
                tr("No se pudo cargar la letra. Revisá tu conexión o probá otra versión."),
            )

            result is ManualSearchResult.Empty -> ManualLyricsNotice(
                tr("Sin resultados para esa búsqueda"),
            )

            result is ManualSearchResult.Candidates -> {
                Spacer(Modifier.height(6.dp))
                ManualLyricsCandidateList(items = result.items, onPick = onPick)
            }
        }
    }
}

@Composable
private fun ManualLyricsNotice(text: String) {
    Text(
        text = text,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp),
        style = MaterialTheme.typography.bodySmall,
        color = LumiMutedDim,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun ManualLyricsCandidateList(
    items: List<ManualLyricsCandidate>,
    onPick: (ManualLyricsCandidate) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 280.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
    ) {
        itemsIndexed(
            items = items,
            key = { index, candidate ->
                "$index-${candidate.title}-${candidate.durationSec ?: -1L}"
            },
        ) { _, candidate ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onPick(candidate) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = candidate.title,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LumiText,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (candidate.hasSyncedLyrics) {
                            tr("Sincronizada")
                        } else {
                            tr("Plana")
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (candidate.hasSyncedLyrics) {
                                    LumiPink.copy(alpha = 0.14f)
                                } else {
                                    LumiMuted.copy(alpha = 0.14f)
                                },
                            )
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (candidate.hasSyncedLyrics) LumiPink else LumiMuted,
                    )
                }
                val meta = listOfNotNull(
                    candidate.artist.takeIf { it.isNotBlank() },
                    candidate.album?.takeIf { it.isNotBlank() },
                    candidate.durationSec?.takeIf { it > 0L }
                        ?.let { formatDuration(it * 1_000L) },
                ).joinToString(" · ")
                if (meta.isNotEmpty()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = LumiMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun SyncedLyricsList(
    lines: List<LyricLine>,
    positionMs: Long,
    onSeek: (Long) -> Unit,
) {
    val listState = rememberLazyListState()
    val currentLineIndex = lines.indexOfLast { it.timeMs <= positionMs }

    LaunchedEffect(currentLineIndex) {
        if (currentLineIndex >= 0) {
            listState.animateScrollToItem(currentLineIndex)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 460.dp),
        state = listState,
        contentPadding = PaddingValues(bottom = 12.dp),
    ) {
        itemsIndexed(
            items = lines,
            key = { index, line -> "$index-${line.timeMs}" },
        ) { index, line ->
            val current = index == currentLineIndex
            Text(
                text = line.text,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (current) LumiPink.copy(alpha = 0.10f) else Color.Transparent,
                    )
                    .clickable { onSeek(line.timeMs) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                style = MaterialTheme.typography.bodyLarge,
                color = if (current) LumiPink else LumiMuted,
                fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
            )
        }
    }
}

@Composable
private fun LyricsMessage(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 120.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(24.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = LumiMutedDim,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun LyricsMissing(onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 140.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = tr("No encontramos la letra sincronizada para esta canción."),
            modifier = Modifier.padding(horizontal = 24.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = LumiMutedDim,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(LumiPink.copy(alpha = 0.12f))
                .clickable(onClick = onRetry)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                tint = LumiPink,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = tr("Buscar de nuevo"),
                style = MaterialTheme.typography.labelMedium,
                color = LumiPink,
            )
        }
    }
}

private sealed interface LyricsCacheRead {
    class Hit(val payload: LyricsPayload) : LyricsCacheRead
    object Miss : LyricsCacheRead
    object Absent : LyricsCacheRead
}

/**
 * Caché en memoria por canción: los aciertos quedan para toda la sesión y los
 * fallos vencen a los 10 minutos (o se descartan al tocar "Buscar de nuevo").
 */
private object LyricsCache {
    private const val MissTtlMs = 10 * 60 * 1000L

    private class Entry(val payload: LyricsPayload?, val storedAtMs: Long)

    private val entries = HashMap<String, Entry>()

    @Synchronized
    fun read(key: String, now: Long = System.currentTimeMillis()): LyricsCacheRead {
        val entry = entries[key] ?: return LyricsCacheRead.Absent
        val payload = entry.payload
            ?: return if (now - entry.storedAtMs <= MissTtlMs) {
                LyricsCacheRead.Miss
            } else {
                LyricsCacheRead.Absent
            }
        return LyricsCacheRead.Hit(payload)
    }

    @Synchronized
    fun store(key: String, payload: LyricsPayload?) {
        entries[key] = Entry(payload, System.currentTimeMillis())
    }

    @Synchronized
    fun clear(key: String) {
        entries.remove(key)
    }
}

private const val LyricsUserAgent = "Lumi/1.3 (Android)"
private const val LyricsTimeoutMs = 10_000

private val FeatPattern = Regex(
    "(?i)\\s*(?:[(\\[]\\s*)?\\b(?:feat|ft|featuring)\\.?\\s+[^)\\]]*?(?:[)\\]]|(?=\\s*[-–—]|$))",
)
private val BracketedGroup = Regex("[\\[(]([^)\\]]*)[)\\]]")
private val LyricsTagKeywords = listOf(
    "official", "oficial", "video", "audio", "lyric", "lyrics", "letra", "remaster",
    "4k", "8k", "hd", "hq", "mv", "m/v", "visualizer", "visualiser", "live", "en vivo",
    "subtitulad", "explicit", "clean", "color coded", "clip",
)
private val TrailingSuffix = Regex(
    "(?i)\\s*[-–—]\\s*(?:lyrics?|letra|video oficial|official (?:music )?video|" +
        "official audio|audio oficial|audio|remaster(?:ed)?(?:\\s*\\d{4})?|en vivo|live|" +
        "visualizer)\\s*$",
)
private val ArtistTopicSuffix = Regex("(?i)\\s*[-–—]\\s*topic\\s*$")
private val ArtistVevoSuffix = Regex("(?i)\\s*vevo\\s*$")
private val TitleSeparator = Regex("\\s+[-–—]\\s+")
private val SpacesPattern = Regex("\\s+")
private val EdgeJunkPattern = Regex("^[\\s\\-–—|·]+|[\\s\\-–—|·]+$")
private val NonWordPattern = Regex("[^a-z0-9]+")
private val DiacriticsPattern = Regex("\\p{M}+")
private val ParolesHeader = Regex("(?i)^paroles de la chanson[^\\n]*\\n")

private val UnknownArtists = setOf(
    "",
    "artista desconocido",
    "artista desconocida",
    "desconocido",
    "desconocida",
    "unknown",
    "unknown artist",
    "various artists",
    "va",
    "sin artista",
)

private data class LyricsQuery(
    val title: String,
    val artist: String,
    val album: String?,
    val durationSec: Long?,
)

private data class LyricsCandidate(
    val payload: LyricsPayload,
    val score: Double,
)

/** Fila elegible de la búsqueda manual (puede no traer la letra en el payload). */
private data class ManualLyricsCandidate(
    val title: String,
    val artist: String,
    val album: String?,
    val durationSec: Long?,
    val hasSyncedLyrics: Boolean,
    val payload: LyricsPayload?,
)

private sealed interface ManualSearchResult {
    class Exact(val payload: LyricsPayload) : ManualSearchResult
    class Candidates(val items: List<ManualLyricsCandidate>) : ManualSearchResult
    object Empty : ManualSearchResult
    object Error : ManualSearchResult
}

private fun encodeParam(value: String): String = URLEncoder.encode(value, "UTF-8")

private fun encodePathSegment(value: String): String =
    URLEncoder.encode(value, "UTF-8").replace("+", "%20")

private fun httpGetText(url: String): String? {
    val connection = try {
        URL(url).openConnection() as HttpURLConnection
    } catch (_: Throwable) {
        return null
    }
    return try {
        connection.requestMethod = "GET"
        connection.connectTimeout = LyricsTimeoutMs
        connection.readTimeout = LyricsTimeoutMs
        connection.setRequestProperty("User-Agent", LyricsUserAgent)
        connection.setRequestProperty("Accept", "application/json")
        if (connection.responseCode !in 200..299) {
            null
        } else {
            connection.inputStream.bufferedReader().use { it.readText() }
        }
    } catch (_: Throwable) {
        null
    } finally {
        runCatching { connection.disconnect() }
    }
}

private fun cleanTitle(raw: String): String {
    if (raw.isBlank()) return ""
    var text = FeatPattern.replace(raw.trim(), " ")
    text = BracketedGroup.replace(text) { match ->
        val inner = match.groupValues[1].lowercase()
        if (LyricsTagKeywords.any { inner.contains(it) }) " " else match.value
    }
    var previous = ""
    while (previous != text) {
        previous = text
        text = TrailingSuffix.replace(text, " ")
    }
    text = SpacesPattern.replace(text, " ")
    return text.replace(EdgeJunkPattern, "").trim()
}

private fun cleanArtist(raw: String): String {
    var text = ArtistTopicSuffix.replace(raw.trim(), "")
    text = ArtistVevoSuffix.replace(text, "")
    return SpacesPattern.replace(text, " ").trim()
}

private fun lyricsQueryFor(track: Track): LyricsQuery {
    // Usamos los valores crudos: displayTitle/displayArtist rellenan con
    // "Sin título"/"Artista desconocido", que sólo ensucian la búsqueda.
    var title = track.title.trim()
    var artist = track.artist.trim()
    if (artist.isBlank()) artist = track.displayArtist
    if (cleanArtist(artist).lowercase() in UnknownArtists) {
        val separator = TitleSeparator.find(title)
        if (separator != null) {
            val left = title.substring(0, separator.range.first).trim()
            val right = title.substring(separator.range.last + 1).trim()
            if (left.isNotEmpty() && right.isNotEmpty()) {
                artist = left
                title = right
            }
        }
    }
    val normalizedTitle = cleanTitle(title).ifBlank { title.trim() }
    return LyricsQuery(
        title = normalizedTitle,
        artist = cleanArtist(artist),
        album = track.album?.trim()?.takeIf { it.isNotEmpty() },
        durationSec = (track.durationMs / 1_000L).takeIf { it > 0L },
    )
}

private fun lyricTokens(value: String): List<String> {
    if (value.isBlank()) return emptyList()
    val folded = Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace(DiacriticsPattern, "")
        .lowercase()
    return folded.split(NonWordPattern).filter { it.isNotEmpty() }
}

private fun tokenScore(a: List<String>, b: List<String>): Double {
    if (a.isEmpty() || b.isEmpty()) return 0.0
    if (a == b) return 1.0
    val setA = a.toSet()
    val setB = b.toSet()
    val intersection = setA.intersect(setB).size.toDouble()
    var score = intersection / maxOf(setA.size, setB.size).toDouble()
    if (setA.containsAll(setB) || setB.containsAll(setA)) score = score.coerceAtLeast(0.85)
    return score
}

private fun payloadFromJson(json: JSONObject): LyricsPayload? {
    val synced = parseSyncedLyrics(json.optString("syncedLyrics"))
    val plain = json.optString("plainLyrics").trim()
    val instrumental = json.optBoolean("instrumental", false)
    if (synced.isEmpty() && plain.isEmpty() && !instrumental) return null
    return LyricsPayload(synced = synced, plain = plain, instrumental = instrumental)
}

/** Puntuación compartida por la búsqueda automática y la manual. */
private fun lyricsRelevanceScore(
    query: LyricsQuery,
    json: JSONObject,
    hasSyncedLyrics: Boolean,
): Double {
    val titleScore = tokenScore(lyricTokens(query.title), lyricTokens(json.optString("trackName")))
    val artistScore = if (query.artist.isBlank()) {
        0.6
    } else {
        tokenScore(lyricTokens(query.artist), lyricTokens(json.optString("artistName")))
    }
    var score = titleScore * 0.55 + artistScore * 0.25
    if (hasSyncedLyrics) score += 0.12
    val candidateDuration = json.optDouble("duration", Double.NaN)
    val duration = if (candidateDuration.isNaN()) null else candidateDuration.toLong()
    val queryDuration = query.durationSec
    if (queryDuration != null && duration != null && duration > 0L) {
        val diff = abs(queryDuration - duration)
        score += when {
            diff <= 2L -> 0.30
            diff <= 5L -> 0.10
            diff > 10L -> -0.35
            else -> 0.0
        }
    }
    val album = query.album
    if (album != null) {
        score += tokenScore(lyricTokens(album), lyricTokens(json.optString("albumName"))) * 0.05
    }
    return score
}

private fun scoreCandidate(query: LyricsQuery, json: JSONObject): LyricsCandidate? {
    val payload = payloadFromJson(json) ?: return null
    val titleScore = tokenScore(lyricTokens(query.title), lyricTokens(json.optString("trackName")))
    if (titleScore < 0.45) return null
    return LyricsCandidate(
        payload = payload,
        score = lyricsRelevanceScore(query, json, payload.synced.isNotEmpty()),
    )
}

private fun lrclibGet(
    query: LyricsQuery,
    includeAlbum: Boolean,
    includeDuration: Boolean,
): LyricsPayload? {
    val params = buildList {
        add("track_name=" + encodeParam(query.title))
        if (query.artist.isNotBlank()) add("artist_name=" + encodeParam(query.artist))
        if (includeAlbum) query.album?.let { add("album_name=" + encodeParam(it)) }
        if (includeDuration) query.durationSec?.let { add("duration=$it") }
    }
    val body = httpGetText("https://lrclib.net/api/get?" + params.joinToString("&")) ?: return null
    val json = runCatching { JSONObject(body) }.getOrNull() ?: return null
    return payloadFromJson(json)
}

private fun lrclibSearch(query: LyricsQuery, includeArtist: Boolean): LyricsPayload? {
    val params = buildList {
        add("track_name=" + encodeParam(query.title))
        if (includeArtist && query.artist.isNotBlank()) {
            add("artist_name=" + encodeParam(query.artist))
        }
    }
    val body = httpGetText("https://lrclib.net/api/search?" + params.joinToString("&")) ?: return null
    val array = runCatching { JSONArray(body) }.getOrNull() ?: return null
    var best: LyricsCandidate? = null
    for (index in 0 until array.length()) {
        val json = array.optJSONObject(index) ?: continue
        val candidate = scoreCandidate(query, json) ?: continue
        val current = best
        if (current == null || candidate.score > current.score) best = candidate
    }
    return best?.takeIf { it.score >= 0.5 }?.payload
}

private fun lyricsOvhGet(query: LyricsQuery): LyricsPayload? {
    if (query.title.isBlank() || query.artist.isBlank()) return null
    val url = "https://api.lyrics.ovh/v1/" +
        encodePathSegment(query.artist) + "/" + encodePathSegment(query.title)
    val body = httpGetText(url) ?: return null
    val json = runCatching { JSONObject(body) }.getOrNull() ?: return null
    val text = json.optString("lyrics")
        .replace("\r\n", "\n")
        .replace(ParolesHeader, "")
        .trim()
    if (text.isEmpty()) return null
    return LyricsPayload(synced = emptyList(), plain = text, instrumental = false)
}

private fun fetchLyrics(track: Track): LyricsPayload? {
    val query = lyricsQueryFor(track)
    if (query.title.isBlank()) return null
    // (a) coincidencia exacta con álbum y duración, si los conocemos.
    lrclibGet(query, includeAlbum = true, includeDuration = true)?.let { return it }
    // (b) coincidencia exacta sólo con duración.
    if (query.durationSec != null) {
        lrclibGet(query, includeAlbum = false, includeDuration = true)?.let { return it }
    }
    // (b2) coincidencia exacta sin duración: la duración local puede no coincidir
    // con la que tiene LRCLIB (intro/outro, distinta versión del archivo).
    lrclibGet(query, includeAlbum = false, includeDuration = false)?.let { return it }
    // (c) búsqueda por título + artista, con puntuación de candidatos.
    lrclibSearch(query, includeArtist = true)?.let { return it }
    // (d) búsqueda sólo por título, con la misma puntuación.
    lrclibSearch(query, includeArtist = false)?.let { return it }
    // (e) último recurso: letra sin sincronizar.
    lyricsOvhGet(query)?.let { return it }
    return null
}

/** Query manual: usa exactamente lo que escribió la persona (sólo limpia ruido). */
private fun manualQueryFor(titleInput: String, artistInput: String, track: Track): LyricsQuery? {
    var title = titleInput.trim()
    if (title.isBlank()) return null
    var artist = artistInput.trim()
    // Si no cargó artista y pegó "Artista - Título", separamos como en la auto.
    if (artist.isBlank()) {
        val separator = TitleSeparator.find(title)
        if (separator != null) {
            val left = title.substring(0, separator.range.first).trim()
            val right = title.substring(separator.range.last + 1).trim()
            if (left.isNotEmpty() && right.isNotEmpty()) {
                artist = left
                title = right
            }
        }
    }
    return LyricsQuery(
        title = cleanTitle(title).ifBlank { title },
        artist = cleanArtist(artist),
        album = null,
        durationSec = (track.durationMs / 1_000L).takeIf { it > 0L },
    )
}

private fun manualCandidatesFromJson(
    query: LyricsQuery,
    array: JSONArray,
): List<ManualLyricsCandidate> {
    val scored = mutableListOf<Pair<ManualLyricsCandidate, Double>>()
    for (index in 0 until array.length()) {
        val json = array.optJSONObject(index) ?: continue
        val trackName = json.optString("trackName").trim()
        if (trackName.isBlank()) continue
        val artistName = json.optString("artistName").trim()
        val albumName = json.optString("albumName").trim()
        val durationValue = json.optDouble("duration", Double.NaN)
        val durationSec = if (durationValue.isNaN()) {
            null
        } else {
            durationValue.toLong().takeIf { it > 0L }
        }
        val payload = payloadFromJson(json)
        val hasSyncedLyrics = payload?.synced?.isNotEmpty() == true
        val candidate = ManualLyricsCandidate(
            title = trackName,
            artist = artistName,
            album = albumName.takeIf { it.isNotEmpty() },
            durationSec = durationSec,
            hasSyncedLyrics = hasSyncedLyrics,
            payload = payload,
        )
        scored += candidate to lyricsRelevanceScore(query, json, hasSyncedLyrics)
    }
    // La elección manual manda: mostramos las mejores aunque queden bajo el
    // umbral que usa la búsqueda automática.
    return scored
        .sortedByDescending { it.second }
        .take(10)
        .map { it.first }
}

private fun manualLyricsSearch(
    titleInput: String,
    artistInput: String,
    track: Track,
): ManualSearchResult {
    val query = manualQueryFor(titleInput, artistInput, track) ?: return ManualSearchResult.Empty
    // (a) exacta con los valores escritos (álbum vacío, duración de la canción).
    lrclibGet(query, includeAlbum = false, includeDuration = query.durationSec != null)
        ?.let { return ManualSearchResult.Exact(it) }
    // (b) lista de candidatos para que la persona elija la versión correcta.
    val params = buildList {
        add("track_name=" + encodeParam(query.title))
        if (query.artist.isNotBlank()) add("artist_name=" + encodeParam(query.artist))
    }
    val body = httpGetText("https://lrclib.net/api/search?" + params.joinToString("&"))
        ?: return ManualSearchResult.Error
    val array = runCatching { JSONArray(body) }.getOrNull() ?: return ManualSearchResult.Error
    val items = manualCandidatesFromJson(query, array)
    return if (items.isEmpty()) ManualSearchResult.Empty else ManualSearchResult.Candidates(items)
}

/** Algunos resultados de /search vienen sin letra: se completa vía /api/get. */
private fun resolveManualCandidate(candidate: ManualLyricsCandidate): LyricsPayload? {
    candidate.payload?.let { return it }
    val params = buildList {
        add("track_name=" + encodeParam(candidate.title))
        if (candidate.artist.isNotBlank()) add("artist_name=" + encodeParam(candidate.artist))
        candidate.durationSec?.takeIf { it > 0L }?.let { add("duration=$it") }
    }
    val body = httpGetText("https://lrclib.net/api/get?" + params.joinToString("&")) ?: return null
    val json = runCatching { JSONObject(body) }.getOrNull() ?: return null
    return payloadFromJson(json)
}

private fun parseSyncedLyrics(raw: String): List<LyricLine> {
    val lines = mutableListOf<LyricLine>()
    raw.lineSequence().forEach { rawLine ->
        val timestamps = LrcTimestamp.findAll(rawLine).toList()
        if (timestamps.isNotEmpty()) {
            val text = rawLine.substring(timestamps.last().range.last + 1).trim()
            if (text.isNotEmpty()) {
                for (timestamp in timestamps) {
                    val minutes = timestamp.groupValues[1].toLongOrNull() ?: continue
                    val seconds = timestamp.groupValues[2].toLongOrNull() ?: continue
                    val fraction = timestamp.groupValues[3]
                        .padEnd(3, '0')
                        .take(3)
                        .toLongOrNull() ?: 0L
                    lines += LyricLine(
                        timeMs = minutes * 60_000L + seconds * 1_000L + fraction,
                        text = text,
                    )
                }
            }
        }
    }
    return lines.sortedBy(LyricLine::timeMs)
}

internal suspend fun coverTint(context: Context, uriString: String): Color? {
    return try {
        val request = ImageRequest.Builder(context)
            .data(uriString)
            .size(48)
            .allowHardware(false)
            .build()
        val result = context.imageLoader.execute(request)
        val drawable = (result as? SuccessResult)?.drawable ?: return null
        val source = (drawable as? BitmapDrawable)?.bitmap
            ?: drawable.toBitmap(width = 48, height = 48, config = Bitmap.Config.ARGB_8888)
        val sampled = Bitmap.createScaledBitmap(source, 32, 32, true)
        try {
            var count = 0
            var redSum = 0L
            var greenSum = 0L
            var blueSum = 0L
            for (y in 0 until sampled.height) {
                for (x in 0 until sampled.width) {
                    val pixel = sampled.getPixel(x, y)
                    val alpha = (pixel ushr 24) and 0xFF
                    if (alpha < 200) continue
                    val red = (pixel shr 16) and 0xFF
                    val green = (pixel shr 8) and 0xFF
                    val blue = pixel and 0xFF
                    val nearlyBlack = red < 28 && green < 28 && blue < 28
                    val nearlyWhite = red > 242 && green > 242 && blue > 242
                    if (nearlyBlack || nearlyWhite) continue
                    redSum += red
                    greenSum += green
                    blueSum += blue
                    count++
                }
            }
            if (count == 0) {
                null
            } else {
                Color(
                    red = redSum.toFloat() / count / 255f,
                    green = greenSum.toFloat() / count / 255f,
                    blue = blueSum.toFloat() / count / 255f,
                    alpha = 1f,
                )
            }
        } finally {
            if (sampled !== source) sampled.recycle()
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Throwable) {
        null
    }
}

@Composable
internal fun MarqueeTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    var overflowed by remember(text) { mutableStateOf(false) }
    val marqueeEnabled = LumiMotion.enabled && overflowed
    val marqueeModifier = if (marqueeEnabled) {
        Modifier
            .basicMarquee(iterations = Int.MAX_VALUE)
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = Brush.horizontalGradient(
                        0f to Color.Transparent,
                        0.06f to Color.Black,
                        0.94f to Color.Black,
                        1f to Color.Transparent,
                        startX = 0f,
                        endX = size.width,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            }
    } else {
        Modifier
    }

    Text(
        text = text,
        modifier = modifier.then(marqueeModifier),
        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.SemiBold),
        color = LumiText,
        textAlign = TextAlign.Center,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        onTextLayout = { layout ->
            if (layout.hasVisualOverflow && !overflowed) {
                overflowed = true
            }
        },
    )
}
