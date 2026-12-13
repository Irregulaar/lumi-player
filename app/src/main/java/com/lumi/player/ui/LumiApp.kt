package com.lumi.player.ui

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lumi.player.LumiApplication
import com.lumi.player.data.MediaPermissions
import com.lumi.player.data.db.DownloadEntity
import com.lumi.player.data.model.DownloadStatus
import com.lumi.player.data.model.Track
import com.lumi.player.data.update.UpdateChecker
import com.lumi.player.data.update.UpdateDownloader
import com.lumi.player.data.update.UpdateInfo
import com.lumi.player.data.update.UpdateInstaller
import com.lumi.player.ui.i18n.tr
import com.lumi.player.ui.components.LumiBackground
import com.lumi.player.ui.components.LumiBottomBar
import com.lumi.player.ui.components.LumiMotion
import com.lumi.player.ui.components.MiniPlayer
import com.lumi.player.ui.components.TabSpec
import com.lumi.player.ui.onboarding.OnboardingModal
import com.lumi.player.ui.screens.DownloadsScreen
import com.lumi.player.ui.screens.DuplicatesScreen
import com.lumi.player.ui.screens.LibraryScreen
import com.lumi.player.ui.screens.MoreScreen
import com.lumi.player.ui.screens.PlayerScreen
import com.lumi.player.ui.screens.SearchScreen
import com.lumi.player.ui.screens.TimerScreen
import com.lumi.player.ui.screens.SettingsScreen
import com.lumi.player.ui.screens.StatsScreen
import com.lumi.player.ui.theme.LumiMuted
import com.lumi.player.ui.theme.LumiSurface
import com.lumi.player.ui.theme.LumiText
import com.lumi.player.ui.vm.DownloadsViewModel
import com.lumi.player.ui.vm.LibraryViewModel
import com.lumi.player.ui.vm.PlayerViewModel
import com.lumi.player.ui.vm.SearchViewModel
import com.lumi.player.ui.vm.SettingsViewModel
import com.lumi.player.ui.vm.StatsViewModel
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class AppTab(val id: String, val label: String) {
    MUSIC("music", "Música"),
    YOUTUBE("youtube", "YouTube"),
    MORE("more", "Más"),
}

private enum class AppOverlay { NONE, PLAYER, SETTINGS, STATS, DOWNLOADS, TIMER, DUPLICATES }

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
    val sleepFadeOut by settings.sleepFadeOut.state.collectAsStateWithLifecycle()
    val cleanStats by settings.cleanStats.state.collectAsStateWithLifecycle()
    val loudnessProgress by settingsVm.loudnessScanProgress.collectAsStateWithLifecycle()
    val stats by statsVm.state.collectAsStateWithLifecycle()
    val engine by searchVm.engine.collectAsStateWithLifecycle()

    val onboardingDone by settings.onboardingDone.state.collectAsStateWithLifecycle()
    val showMiniPlayer by settings.showMiniPlayer.state.collectAsStateWithLifecycle()
    val showNavLabels by settings.showNavLabels.state.collectAsStateWithLifecycle()
    val onlyWifiDownloads by settings.onlyWifiDownloads.state.collectAsStateWithLifecycle()
    val lastUpdateCheckAtMs by settings.lastUpdateCheckAtMs.state.collectAsStateWithLifecycle()
    val dismissedUpdateCode by settings.dismissedUpdateCode.state.collectAsStateWithLifecycle()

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

    // --- Actualizaciones dentro de la app -----------------------------------
    // Comprobación silenciosa al abrir (máximo una vez cada 20 h), diálogo con
    // las notas de la versión, descarga con el DownloadManager del sistema y
    // verificación SHA-256 antes de lanzar el instalador de Android.
    val currentVersionCode = remember(context) { appVersionCode(context) }

    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var updateDialogOpen by remember { mutableStateOf(false) }
    // Un incremento de este token fuerza una comprobación manual: ignora el
    // límite de 20 h y el «Más tarde». El orquestador lo conecta al botón
    // «Buscar actualizaciones» de Ajustes mediante `onCheckForUpdates`.
    var updateForceToken by remember { mutableIntStateOf(0) }
    var pendingDownloadId by remember { mutableStateOf(-1L) }
    var pendingSha by remember { mutableStateOf("") }
    val updateScope = rememberCoroutineScope()

    // El receptor de descargas no es composable: los textos se resuelven aquí.
    val installPermissionMsg = tr(
        "Permitir instalar desde esta app para completar la actualización",
    )
    val shaMismatchMsg = tr("El archivo descargado no coincide con la versión publicada")
    val downloadFailedMsg = tr("No se pudo iniciar la descarga")
    val updateCheckFailedMsg = tr("No se pudo buscar actualizaciones. Revisá tu conexión.")
    val upToDateMsg = tr("Ya estás en la última versión")

    LaunchedEffect(updateForceToken) {
        val manual = updateForceToken > 0
        if (!manual) {
            val last = lastUpdateCheckAtMs
            val now = System.currentTimeMillis()
            if (last > 0L && now - last < UPDATE_CHECK_INTERVAL_MS) {
                return@LaunchedEffect
            }
            if (onlyWifiDownloads && !isOnWifi(context)) return@LaunchedEffect
        }
        val info = UpdateChecker.fetchLatest()
        if (info == null) {
            if (manual) {
                Toast.makeText(
                    context,
                    updateCheckFailedMsg,
                    Toast.LENGTH_SHORT,
                ).show()
            }
            return@LaunchedEffect
        }
        settings.lastUpdateCheckAtMs.set(System.currentTimeMillis())
        if (!UpdateChecker.isNewer(info, currentVersionCode)) {
            if (manual) {
                Toast.makeText(
                    context,
                    upToDateMsg,
                    Toast.LENGTH_SHORT,
                ).show()
            }
            return@LaunchedEffect
        }
        if (!manual && info.versionCode == dismissedUpdateCode) return@LaunchedEffect
        updateInfo = info
        updateDialogOpen = true
    }

    DisposableEffect(pendingDownloadId) {
        val downloadId = pendingDownloadId
        if (downloadId < 0L) return@DisposableEffect onDispose { }
        val expectedSha = pendingSha
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context?, intent: Intent?) {
                if (intent?.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
                val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
                if (id != downloadId) return
                pendingDownloadId = -1L
                updateScope.launch {
                    handleUpdateDownload(
                        context = context,
                        downloadId = downloadId,
                        expectedSha = expectedSha,
                        installPermissionMsg = installPermissionMsg,
                        shaMismatchMsg = shaMismatchMsg,
                    )
                }
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
            // EXPORTED a propósito: ACTION_DOWNLOAD_COMPLETE lo emite el
            // DownloadManager del sistema (otra app privilegiada) y con
            // NOT_EXPORTED no se entrega. Es inofensivo: filtramos por id y
            // verificamos SHA-256 antes de instalar nada.
            ContextCompat.RECEIVER_EXPORTED,
        )
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    val update = updateInfo
    if (update != null && updateDialogOpen) {
        // Si el teléfono está por debajo del mínimo soportado, la actualización
        // es obligatoria: sin «Más tarde» ni cierre por toque fuera.
        val forced = currentVersionCode < update.minVersionCode
        // «Más tarde»: recuerda esta versión para no volver a preguntar. Si la
        // actualización es obligatoria no hay botón de descarte.
        val dismissLater: (@Composable () -> Unit)? = if (forced) {
            null
        } else {
            {
                TextButton(
                    onClick = {
                        settings.dismissedUpdateCode.set(update.versionCode)
                        updateInfo = null
                        updateDialogOpen = false
                    },
                ) {
                    Text(tr("Más tarde"), color = LumiMuted)
                }
            }
        }
        AlertDialog(
            onDismissRequest = {
                if (!forced) {
                    settings.dismissedUpdateCode.set(update.versionCode)
                    updateInfo = null
                    updateDialogOpen = false
                }
            },
            containerColor = LumiSurface,
            titleContentColor = LumiText,
            textContentColor = LumiMuted,
            title = {
                Text("${tr("Nueva versión disponible")} · ${update.versionName}")
            },
            text = {
                val notes = clipUpdateNotes(update.notes)
                Text(
                    if (notes.isBlank()) {
                        tr("Hay una versión más reciente de Lumi lista para instalar.")
                    } else {
                        notes
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val picked = UpdateChecker.pickApk(update)
                        if (picked != null) {
                            runCatching { UpdateDownloader.enqueue(context, picked.first) }
                                .onSuccess { id ->
                                    pendingDownloadId = id
                                    pendingSha = picked.second
                                }
                                .onFailure {
                                    Toast.makeText(
                                        context,
                                        downloadFailedMsg,
                                        Toast.LENGTH_LONG,
                                    ).show()
                                }
                        } else {
                            Toast.makeText(context, downloadFailedMsg, Toast.LENGTH_LONG)
                                .show()
                        }
                        updateDialogOpen = false
                    },
                ) {
                    Text(tr("Descargar ahora"))
                }
            },
            dismissButton = dismissLater,
        )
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
                onOpenDuplicates = { overlay = AppOverlay.DUPLICATES },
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
                sleepFadeOut = sleepFadeOut,
                onToggleSleepFade = { settings.sleepFadeOut.set(it) },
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
                onAnalyzeLoudness = settingsVm::startLoudnessScan,
                loudnessScanProgress = loudnessProgress,
                onCheckForUpdates = { updateForceToken++ },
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
                cleanStats = cleanStats,
                onToggleCleanStats = { settings.cleanStats.set(it) },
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

        AnimatedVisibility(
            visible = overlay == AppOverlay.DUPLICATES,
            enter = overlayEnter,
            exit = overlayExit,
        ) {
            DuplicatesScreen(
                tracks = library.allTracks,
                onBack = { overlay = AppOverlay.NONE },
                onDeleted = { libraryVm.refresh() },
            )
        }

        if (!onboardingDone) {
            OnboardingModal(settings = settings)
        }
    }
}

/** Comprobación automática de actualizaciones: como mucho una cada 20 h. */
private const val UPDATE_CHECK_INTERVAL_MS = 20L * 60L * 60L * 1000L

/** versionCode instalado (0 si el PackageManager no responde). */
private fun appVersionCode(context: Context): Long = runCatching {
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    PackageInfoCompat.getLongVersionCode(info)
}.getOrDefault(0L)

private fun isOnWifi(context: Context): Boolean = runCatching {
    val manager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val caps = manager.getNetworkCapabilities(manager.activeNetwork)
    caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
}.getOrDefault(false)

/** Notas de la versión recortadas para que el diálogo no crezca sin límite. */
private fun clipUpdateNotes(raw: String): String {
    val trimmed = raw.trim()
    return if (trimmed.length <= 600) trimmed else trimmed.take(600).trimEnd() + "…"
}

/**
 * Al terminar la descarga comprueba que el APK es el publicado (SHA-256) y
 * lanza el instalador; si falta el permiso del sistema abre la pantalla para
 * concederlo.
 */
private suspend fun handleUpdateDownload(
    context: Context,
    downloadId: Long,
    expectedSha: String,
    installPermissionMsg: String,
    shaMismatchMsg: String,
) {
    runCatching {
        val manager =
            context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val cursor = manager.query(DownloadManager.Query().setFilterById(downloadId))
            ?: return@runCatching
        cursor.use { row ->
            if (!row.moveToFirst()) return@runCatching
            val statusIndex = row.getColumnIndex(DownloadManager.COLUMN_STATUS)
            val status = if (statusIndex >= 0) row.getInt(statusIndex) else -1
            if (status != DownloadManager.STATUS_SUCCESSFUL) return@runCatching

            val contentUri = manager.getUriForDownloadedFile(downloadId)
                ?: return@runCatching
            val localIndex = row.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)
            val localPath = if (localIndex >= 0) {
                row.getString(localIndex)?.let { Uri.parse(it).path }
            } else {
                null
            }
            val file = localPath?.let(::File) ?: return@runCatching
            if (!file.exists()) return@runCatching

            val actual = withContext(Dispatchers.IO) { UpdateDownloader.sha256Of(file) }
            if (expectedSha.isNotBlank() && actual.equals(expectedSha, ignoreCase = true)) {
                if (UpdateInstaller.canInstall(context)) {
                    context.startActivity(UpdateInstaller.installIntent(context, contentUri))
                } else {
                    Toast.makeText(context, installPermissionMsg, Toast.LENGTH_LONG).show()
                    context.startActivity(UpdateInstaller.installPermissionIntent(context))
                }
            } else {
                runCatching { file.delete() }
                Toast.makeText(context, shaMismatchMsg, Toast.LENGTH_LONG).show()
            }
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
