package com.lumi.player.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lumi.player.LumiApplication
import com.lumi.player.data.MediaPermissions
import com.lumi.player.data.db.DownloadEntity
import com.lumi.player.data.model.DownloadStatus
import com.lumi.player.data.model.Track
import com.lumi.player.ui.i18n.tr
import com.lumi.player.ui.components.LumiBackground
import com.lumi.player.ui.components.LumiBottomBar
import com.lumi.player.ui.components.LumiMotion
import com.lumi.player.ui.components.MiniPlayer
import com.lumi.player.ui.components.TabSpec
import com.lumi.player.ui.onboarding.OnboardingModal
import com.lumi.player.ui.screens.DownloadsScreen
import com.lumi.player.ui.screens.LibraryScreen
import com.lumi.player.ui.screens.MoreScreen
import com.lumi.player.ui.screens.PlayerScreen
import com.lumi.player.ui.screens.SearchScreen
import com.lumi.player.ui.screens.TimerScreen
import com.lumi.player.ui.screens.SettingsScreen
import com.lumi.player.ui.screens.StatsScreen
import com.lumi.player.ui.vm.DownloadsViewModel
import com.lumi.player.ui.vm.LibraryViewModel
import com.lumi.player.ui.vm.PlayerViewModel
import com.lumi.player.ui.vm.SearchViewModel
import com.lumi.player.ui.vm.SettingsViewModel
import com.lumi.player.ui.vm.StatsViewModel

private enum class AppTab(val id: String, val label: String) {
    MUSIC("music", "Música"),
    YOUTUBE("youtube", "YouTube"),
    MORE("more", "Más"),
}

private enum class AppOverlay { NONE, PLAYER, SETTINGS, STATS, DOWNLOADS, TIMER }

@Composable
fun LumiApp() {
    val context = LocalContext.current
    val settings = (context.applicationContext as LumiApplication).container.settings

    val libraryVm: LibraryViewModel = viewModel()
    val playerVm: PlayerViewModel = viewModel()
    val searchVm: SearchViewModel = viewModel()
    val downloadsVm: DownloadsViewModel = viewModel()
    val statsVm: StatsViewModel = viewModel()
    val settingsVm: SettingsViewModel = viewModel()

    val library by libraryVm.uiState.collectAsStateWithLifecycle()
    val player by playerVm.state.collectAsStateWithLifecycle()
    val search by searchVm.state.collectAsStateWithLifecycle()
    val downloads by downloadsVm.downloads.collectAsStateWithLifecycle()
    val downloadsPaused by downloadsVm.paused.collectAsStateWithLifecycle()
    val stats by statsVm.state.collectAsStateWithLifecycle()
    val engine by searchVm.engine.collectAsStateWithLifecycle()

    val onboardingDone by settings.onboardingDone.state.collectAsStateWithLifecycle()
    val showMiniPlayer by settings.showMiniPlayer.state.collectAsStateWithLifecycle()
    val showNavLabels by settings.showNavLabels.state.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableStateOf(AppTab.MUSIC) }
    var overlay by rememberSaveable { mutableStateOf(AppOverlay.NONE) }

    // Scroll de la biblioteca elevado aquí (por encima de AnimatedContent y de
    // la AnimatedVisibility del overlay) para que sobreviva al cambiar de
    // pestaña principal y al abrir/cerrar el reproductor.
    val librarySongsScroll = rememberSaveable(
        key = "lumi-library-songs-scroll",
        saver = LazyListState.Saver,
    ) { LazyListState() }
    val libraryFavoritesScroll = rememberSaveable(
        key = "lumi-library-favorites-scroll",
        saver = LazyListState.Saver,
    ) { LazyListState() }
    val libraryArtistsScroll = rememberSaveable(
        key = "lumi-library-artists-scroll",
        saver = LazyGridState.Saver,
    ) { LazyGridState() }
    val libraryTagsScroll = rememberSaveable(
        key = "lumi-library-tags-scroll",
        saver = LazyGridState.Saver,
    ) { LazyGridState() }
    val libraryPlaylistsScroll = rememberSaveable(
        key = "lumi-library-playlists-scroll",
        saver = LazyGridState.Saver,
    ) { LazyGridState() }

    // Movimiento: LumiMotion.enabled es estado de snapshot, así que este valor
    // se reevalúa al cambiar el ajuste. Si "animaciones suaves" está apagado no
    // hay transición de ningún tipo: todo cambia de forma totalmente instantánea.
    val motionOn = LumiMotion.enabled

    // Etiquetas de la barra inferior traducidas (i18n); el enum guarda el literal ES.
    val musicLabel = tr(AppTab.MUSIC.label)
    val youtubeLabel = tr(AppTab.YOUTUBE.label)
    val moreLabel = tr(AppTab.MORE.label)
    val tabs = listOf(
        TabSpec(AppTab.MUSIC.id, musicLabel, Icons.Rounded.LibraryMusic),
        TabSpec(AppTab.YOUTUBE.id, youtubeLabel, Icons.Rounded.SmartDisplay),
        TabSpec(AppTab.MORE.id, moreLabel, Icons.Rounded.MoreHoriz),
    )

    // Overlays a pantalla completa: entrada con rebote suave (spring), salida
    // deslizando hacia abajo con tween. Con "animaciones suaves" apagado no hay
    // transición: el overlay aparece y desaparece de golpe.
    val overlayEnter = if (motionOn) {
        slideInVertically(
            animationSpec = spring(
                dampingRatio = 0.92f,
                stiffness = Spring.StiffnessLow,
            ),
        ) { it / 2 } +
            fadeIn(tween(LumiMotion.OVERLAY_FADE_IN_MS)) +
            scaleIn(
                animationSpec = spring(
                    dampingRatio = 0.92f,
                    stiffness = Spring.StiffnessLow,
                ),
                initialScale = 0.95f,
            )
    } else {
        EnterTransition.None
    }
    val overlayExit = if (motionOn) {
        slideOutVertically(
            animationSpec = tween(
                LumiMotion.OVERLAY_EXIT_MS,
                easing = FastOutSlowInEasing,
            ),
        ) { it / 3 } +
            fadeOut(tween(LumiMotion.OVERLAY_FADE_OUT_MS)) +
            scaleOut(
                animationSpec = tween(
                    LumiMotion.OVERLAY_EXIT_MS,
                    easing = FastOutSlowInEasing,
                ),
                targetScale = 0.97f,
            )
    } else {
        ExitTransition.None
    }

    // Mini-reproductor y barra inferior: mismo criterio que los overlays.
    val miniPlayerEnter = if (motionOn) {
        slideInVertically(
            tween(
                LumiMotion.MINI_PLAYER_ENTER_MS,
                easing = FastOutSlowInEasing,
            ),
        ) { it } +
            fadeIn(tween(LumiMotion.MINI_PLAYER_ENTER_MS)) +
            scaleIn(
                animationSpec = tween(
                    LumiMotion.MINI_PLAYER_ENTER_MS,
                    easing = FastOutSlowInEasing,
                ),
                initialScale = 0.97f,
            )
    } else {
        EnterTransition.None
    }
    val miniPlayerExit = if (motionOn) {
        slideOutVertically(
            tween(LumiMotion.MINI_PLAYER_EXIT_MS),
        ) { it } +
            fadeOut(tween(LumiMotion.MINI_PLAYER_EXIT_MS)) +
            scaleOut(
                animationSpec = tween(LumiMotion.MINI_PLAYER_EXIT_MS),
                targetScale = 0.97f,
            )
    } else {
        ExitTransition.None
    }

    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        libraryVm.refresh()
    }

    val requestPermissions: () -> Unit = {
        mediaPermissionLauncher.launch(MediaPermissions.requiredPermissions())
    }

    val openAppSettings: () -> Unit = {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun playList(list: List<Track>, track: Track) {
        if (list.isEmpty()) return
        val index = list.indexOfFirst { it.key == track.key }.coerceAtLeast(0)
        playerVm.playTracks(list, index)
        if (track.isVideo && settings.autoOpenPlayerOnVideo.state.value) {
            overlay = AppOverlay.PLAYER
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        libraryVm.refreshPermissionsOnResume()
    }

    BackHandler(enabled = overlay != AppOverlay.NONE) {
        overlay = AppOverlay.NONE
    }
    BackHandler(enabled = overlay == AppOverlay.NONE && tab != AppTab.MUSIC) {
        tab = AppTab.MUSIC
    }

    // --- Transición de pestañas: una sola página ----------------------------
    // Se compone SOLO la pestaña destino. Componer saliente + entrante a la vez
    // (ambas son pantallas pesadas con listas perezosas) dejaba el reloj de
    // fotogramas sin margen en el teléfono: se percibía el retraso del cambio,
    // pero ningún fotograma intermedio, es decir, un corte seco.
    //
    // Con una única página siempre hay fotograma disponible: la nueva pestaña
    // entra deslizándose desde el lado del gesto y fundiéndose desde el fondo.
    // La transformación se aplica en `graphicsLayer` (fase de dibujo), así que
    // la animación no exige recomponer la pantalla en cada frame.
    //
    // Estado mínimo:
    //  - lastTab: pestaña ya mostrada, solo para saber el sentido del gesto.
    //  - tabDirection: +1 avanzar (entra desde la derecha), -1 retroceder.
    //  - tabProgress: 0 -> 1; en reposo vale 1 (identidad).
    // Con "animaciones suaves" apagado no se anima nada: cambio instantáneo.
    var firstLaunch by remember { mutableStateOf(true) }
    var lastTab by remember { mutableStateOf(tab) }
    val tabDirection = remember(tab) {
        if (tab.ordinal >= lastTab.ordinal) 1 else -1
    }
    val tabProgress = remember(tab) {
        // Arranca asentada en la primera composición (capturas seguras) y en
        // modo reducido; en un cambio real arranca en 0 y se anima hasta 1.
        Animatable(if (motionOn && !firstLaunch) 0f else 1f)
    }

    LaunchedEffect(Unit) {
        // A partir de aquí, cualquier cambio de pestaña ya puede animar (aunque
        // la pestaña restaurada al abrir la app no sea la primera del orden).
        firstLaunch = false
    }

    LaunchedEffect(tab) {
        if (tab == lastTab) return@LaunchedEffect
        lastTab = tab
        if (!LumiMotion.enabled) {
            tabProgress.snapTo(1f)
            return@LaunchedEffect
        }
        tabProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = LumiMotion.TAB_ENTER_MS,
                easing = FastOutSlowInEasing,
            ),
        )
    }

    // Apagar "animaciones suaves" a mitad de una transición la corta en seco.
    LaunchedEffect(motionOn) {
        if (!motionOn) tabProgress.snapTo(1f)
    }

    // Contenido de cada pestaña. Solo se llama con la pestaña destino: la
    // saliente no se compone nunca (era la causa de que la animación no
    // llegara a dibujarse en el teléfono).
    @Composable
    fun TabPage(which: AppTab) {
        when (which) {
            AppTab.MUSIC -> LibraryScreen(
                library = library,
                player = player,
                onRequestPermission = requestPermissions,
                onOpenAppSettings = openAppSettings,
                onRefresh = libraryVm::refresh,
                onOpenSearch = { tab = AppTab.YOUTUBE },
                onSetQuery = libraryVm::setQuery,
                onSetType = libraryVm::setType,
                onSetSort = libraryVm::setSort,
                onClearFilters = libraryVm::clearFilters,
                onPlayTrack = { track -> playList(library.tracks, track) },
                onPlayTrackInQueue = { track, queue -> playList(queue, track) },
                onToggleFavorite = libraryVm::toggleFavorite,
                songsListState = librarySongsScroll,
                favoritesListState = libraryFavoritesScroll,
                artistsGridState = libraryArtistsScroll,
                tagsGridState = libraryTagsScroll,
                playlistsGridState = libraryPlaylistsScroll,
            )

            AppTab.YOUTUBE -> SearchScreen(
                search = search,
                engine = engine,
                onPrepareEngine = searchVm::prepareEngine,
                onUpdateEngine = searchVm::updateEngine,
                onQueryChange = searchVm::setQuery,
                onSearch = searchVm::search,
                onClearResults = searchVm::clearResults,
                onDownload = { result, option ->
                    searchVm.enqueue(result, option) {
                        overlay = AppOverlay.DOWNLOADS
                    }
                },
                onOpenDownloads = { overlay = AppOverlay.DOWNLOADS },
                onClearRecentSearches = searchVm::clearRecentSearches,
            )

            AppTab.MORE -> MoreScreen(
                onOpenStats = { overlay = AppOverlay.STATS },
                onOpenDownloads = { overlay = AppOverlay.DOWNLOADS },
                onOpenSettings = { overlay = AppOverlay.SETTINGS },
                onOpenTimer = { overlay = AppOverlay.TIMER },
            )
        }
    }

    Box(Modifier.fillMaxSize()) {
        LumiBackground()

        AnimatedVisibility(
            visible = overlay == AppOverlay.NONE,
            enter = if (motionOn) fadeIn(tween(160)) else EnterTransition.None,
            exit = if (motionOn) fadeOut(tween(120)) else ExitTransition.None,
        ) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    Column {
                        val current = player.current
                        AnimatedVisibility(
                            visible = showMiniPlayer && current != null,
                            enter = miniPlayerEnter,
                            exit = miniPlayerExit,
                        ) {
                            current?.let { track ->
                                MiniPlayer(
                                    track = track,
                                    isPlaying = player.isPlaying,
                                    progress = if (player.durationMs > 0L) {
                                        (player.positionMs.toFloat() / player.durationMs)
                                            .coerceIn(0f, 1f)
                                    } else {
                                        0f
                                    },
                                    onOpen = { overlay = AppOverlay.PLAYER },
                                    onTogglePlay = playerVm::togglePlayPause,
                                    onNext = playerVm::next,
                                )
                            }
                        }
                        LumiBottomBar(
                            tabs = tabs,
                            selectedTab = tab.id,
                            showLabels = showNavLabels,
                            onSelect = { id ->
                                tab = AppTab.entries.first { it.id == id }
                            },
                        )
                    }
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    // Una sola página: nunca se compone la pestaña saliente.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                if (motionOn) {
                                    val p = tabProgress.value
                                    // Deslizamiento horizontal ~18 % del ancho:
                                    // claramente visible, sin llegar a saltar.
                                    translationX =
                                        tabDirection * (1f - p) * size.width * 0.18f
                                    alpha = p
                                    val s = 0.98f + 0.02f * p
                                    scaleX = s
                                    scaleY = s
                                } else {
                                    // Instantáneo: sin transformación alguna.
                                    translationX = 0f
                                    alpha = 1f
                                    scaleX = 1f
                                    scaleY = 1f
                                }
                            },
                    ) {
                        TabPage(tab)
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = overlay == AppOverlay.PLAYER,
            enter = overlayEnter,
            exit = overlayExit,
        ) {
            PlayerScreen(
                state = player,
                controller = playerVm.controllerOrNull,
                favoriteKeys = library.favoriteKeys,
                onClose = { overlay = AppOverlay.NONE },
                onTogglePlay = playerVm::togglePlayPause,
                onNext = playerVm::next,
                onPrevious = playerVm::previous,
                onSeek = playerVm::seekTo,
                onToggleFavorite = playerVm::toggleFavorite,
                onToggleShuffle = playerVm::toggleShuffle,
                onCycleRepeat = playerVm::cycleRepeat,
                onSeekQueue = playerVm::seekToQueueIndex,
            )
        }

        AnimatedVisibility(
            visible = overlay == AppOverlay.TIMER,
            enter = overlayEnter,
            exit = overlayExit,
        ) {
            TimerScreen(
                sleepEndsAtMs = player.sleepTimerEndsAtMs,
                onSetTimer = playerVm::setSleepTimer,
                onCancelTimer = playerVm::cancelSleepTimer,
                onBack = { overlay = AppOverlay.NONE },
                sleepMode = player.sleepMode,
                sleepSongsRemaining = player.sleepSongsRemaining,
                onSetTimerSongs = playerVm::setSleepTimerSongs,
            )
        }

        AnimatedVisibility(
            visible = overlay == AppOverlay.SETTINGS,
            enter = overlayEnter,
            exit = overlayExit,
        ) {
            SettingsScreen(
                library = library,
                engine = engine,
                settings = settings,
                player = player,
                onBack = { overlay = AppOverlay.NONE },
                onRequestPermission = requestPermissions,
                onOpenAppSettings = openAppSettings,
                onRefreshLibrary = libraryVm::refresh,
                onUpdateEngine = settingsVm::updateEngine,
                onClearStats = { settingsVm.clearStats() },
                onClearFavorites = { settingsVm.clearFavorites() },
                onSetSpeed = playerVm::setSpeed,
                backupJsonProvider = { settingsVm.backupJson() },
                restoreBackupJson = { text -> settingsVm.restoreBackupJson(text) },
            )
        }

        AnimatedVisibility(
            visible = overlay == AppOverlay.STATS,
            enter = overlayEnter,
            exit = overlayExit,
        ) {
            StatsScreen(
                stats = stats,
                onSetPeriod = statsVm::setPeriod,
                onExportCsv = statsVm::exportCsv,
                onBack = { overlay = AppOverlay.NONE },
            )
        }

        AnimatedVisibility(
            visible = overlay == AppOverlay.DOWNLOADS,
            enter = overlayEnter,
            exit = overlayExit,
        ) {
            DownloadsScreen(
                downloads = downloads,
                engine = engine,
                onUpdateEngine = downloadsVm::updateEngine,
                onCancel = downloadsVm::cancel,
                onRetry = downloadsVm::retry,
                onDelete = { id ->
                    downloadsVm.delete(id) { libraryVm.refresh() }
                },
                onPlayEntity = { entity ->
                    playDownload(entity, downloads, downloadsVm) { list, track ->
                        playerVm.playTracks(
                            list,
                            list.indexOfFirst { it.key == track.key }
                                .coerceAtLeast(0),
                        )
                        if (track.isVideo &&
                            settings.autoOpenPlayerOnVideo.state.value
                        ) {
                            overlay = AppOverlay.PLAYER
                        }
                    }
                },
                onOpenSearch = {
                    overlay = AppOverlay.NONE
                    tab = AppTab.YOUTUBE
                },
                onBack = { overlay = AppOverlay.NONE },
                paused = downloadsPaused,
                onPauseAll = downloadsVm::pauseAll,
                onResumeAll = downloadsVm::resumeAll,
                onStopAll = downloadsVm::stopAll,
                onRetryAllFailed = downloadsVm::retryAllFailed,
                onDeleteAllFailed = {
                    downloadsVm.deleteAllFailed { libraryVm.refresh() }
                },
            )
        }

        if (!onboardingDone) {
            OnboardingModal(settings = settings)
        }
    }
}

private fun playDownload(
    entity: DownloadEntity,
    downloads: List<DownloadEntity>,
    viewModel: DownloadsViewModel,
    play: (List<Track>, Track) -> Unit,
) {
    if (entity.status != DownloadStatus.COMPLETED) return
    val track = viewModel.trackFor(entity) ?: return
    val queue = downloads
        .filter { it.status == DownloadStatus.COMPLETED }
        .mapNotNull { viewModel.trackFor(it) }
        .ifEmpty { listOf(track) }
    play(queue, track)
}
