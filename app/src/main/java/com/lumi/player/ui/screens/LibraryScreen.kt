package com.lumi.player.ui.screens

import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumi.player.data.db.ArtistProfileEntity
import com.lumi.player.data.db.PlaylistEntity
import com.lumi.player.data.db.TagEntity
import com.lumi.player.data.model.Track
import com.lumi.player.data.model.TrackSort
import com.lumi.player.data.model.TrackTypeFilter
import com.lumi.player.ui.components.EmptyState
import com.lumi.player.ui.components.LumiCard
import com.lumi.player.ui.components.LumiFilterChip
import com.lumi.player.ui.components.LumiPrimaryButton
import com.lumi.player.ui.components.LumiSearchField
import com.lumi.player.ui.components.MonoLabel
import com.lumi.player.ui.components.RoundIconButton
import com.lumi.player.ui.components.ScreenTitle
import com.lumi.player.ui.components.TrackRow
import com.lumi.player.ui.i18n.tr
import com.lumi.player.ui.theme.LumiBorderSoft
import com.lumi.player.ui.theme.LumiInk
import com.lumi.player.ui.theme.LumiMuted
import com.lumi.player.ui.theme.LumiMutedDim
import com.lumi.player.ui.theme.LumiPink
import com.lumi.player.ui.theme.LumiSurface
import com.lumi.player.ui.theme.LumiSurfaceHigh
import com.lumi.player.ui.theme.LumiText
import com.lumi.player.ui.vm.LibraryUiState
import com.lumi.player.ui.vm.PlayerUiState
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

internal enum class LibrarySubTab(val label: String) {
    SONGS("Canciones"),
    ARTISTS("Artista"),
    TAGS("Etiquetas"),
    PLAYLISTS("Listas"),
    FAVORITES("Favoritos"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    library: LibraryUiState,
    player: PlayerUiState,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSearch: () -> Unit,
    onSetQuery: (String) -> Unit,
    onSetType: (TrackTypeFilter) -> Unit,
    onSetSort: (TrackSort) -> Unit,
    onClearFilters: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onPlayTrackInQueue: (Track, List<Track>) -> Unit = { track, _ -> onPlayTrack(track) },
    onToggleFavorite: (Track) -> Unit,
    songsListState: LazyListState? = null,
    favoritesListState: LazyListState? = null,
    artistsGridState: LazyGridState? = null,
    tagsGridState: LazyGridState? = null,
    playlistsGridState: LazyGridState? = null,
    modifier: Modifier = Modifier,
) {
    var showFilters by remember { mutableStateOf(false) }
    var subTab by rememberSaveable { mutableStateOf(LibrarySubTab.SONGS) }
    var selectedKeys by rememberSaveable(
        stateSaver = listSaver<Set<String>, String>(
            save = { it.toList() },
            restore = { it.toSet() },
        ),
    ) { mutableStateOf(emptySet<String>()) }
    var openArtist by rememberSaveable { mutableStateOf<String?>(null) }
    var openTag by rememberSaveable { mutableStateOf<String?>(null) }
    var openPlaylist by rememberSaveable { mutableStateOf<String?>(null) }
    var showCreateTag by remember { mutableStateOf(false) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var pickTagForSelection by remember { mutableStateOf(false) }
    var pickPlaylistForSelection by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showDetails by remember { mutableStateOf(false) }

    // Posición de scroll por lista. El estado se recibe desde LumiApp para
    // sobrevivir el cambio de pestaña principal y la apertura del reproductor
    // (LumiApp permanece compuesto). Si no se pasa, se crea localmente como
    // fallback (p. ej. previews/tests).
    val songsState = songsListState
        ?: rememberSaveable(key = "library-songs-scroll", saver = LazyListState.Saver) {
            LazyListState()
        }
    val favoritesState = favoritesListState
        ?: rememberSaveable(key = "library-favorites-scroll", saver = LazyListState.Saver) {
            LazyListState()
        }
    val artistsState = artistsGridState
        ?: rememberSaveable(key = "library-artists-scroll", saver = LazyGridState.Saver) {
            LazyGridState()
        }
    val tagsState = tagsGridState
        ?: rememberSaveable(key = "library-tags-scroll", saver = LazyGridState.Saver) {
            LazyGridState()
        }
    val playlistsState = playlistsGridState
        ?: rememberSaveable(key = "library-playlists-scroll", saver = LazyGridState.Saver) {
            LazyGridState()
        }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val collections = rememberCollectionsRepository()

    // Hoisted: tr() is @Composable and cannot be called from requestDelete()'s body.
    val deleteUnsupportedMsg = tr("Tu versión de Android no permite borrar desde la app")
    val deleteFailedMsg = tr("No se pudo borrar")

    val tagsFlow = collections?.tags ?: emptyFlow<List<TagEntity>>()
    val taggingsFlow = collections?.taggings ?: emptyFlow<Map<String, Set<String>>>()
    val artistProfilesFlow = collections?.artistProfiles ?: emptyFlow<Map<String, ArtistProfileEntity>>()
    val playlistsFlow = collections?.playlists ?: emptyFlow<List<PlaylistEntity>>()
    val playlistTracksFlow = collections?.playlistTracks ?: emptyFlow<Map<String, List<String>>>()

    val tags by tagsFlow.collectAsState(initial = emptyList())
    val taggings by taggingsFlow.collectAsState(initial = emptyMap())
    val artistProfiles by artistProfilesFlow.collectAsState(initial = emptyMap())
    val playlists by playlistsFlow.collectAsState(initial = emptyList())
    val playlistTracks by playlistTracksFlow.collectAsState(initial = emptyMap())

    val current = player.current
    val allTracks = library.allTracks
    val allByKey = remember(allTracks) { allTracks.associateBy { it.key } }
    val favoriteTracks = remember(allTracks, library.favoriteKeys) {
        allTracks.filter { it.key in library.favoriteKeys }
    }
    val unknownArtistLabel = tr("Artista desconocido")
    val groupsByArtist = remember(allTracks, unknownArtistLabel) {
        artistGroups(allTracks, unknownArtistLabel)
    }

    val activeArtist = openArtist?.let { key -> groupsByArtist.firstOrNull { it.key == key } }
    val activeTag = openTag?.let { id -> tags.firstOrNull { it.id == id } }
    val activePlaylist = openPlaylist?.let { id -> playlists.firstOrNull { it.id == id } }

    val selectedTracks = selectedKeys.mapNotNull { allByKey[it] }
    val visibleSelectionKeys: Set<String> = when (subTab) {
        LibrarySubTab.SONGS -> library.tracks.map { it.key }.toSet()
        LibrarySubTab.FAVORITES -> favoriteTracks.map { it.key }.toSet()
        else -> emptySet()
    }

    val sortLabel = when (library.filters.sort) {
        TrackSort.RECENT -> tr("Recientes")
        TrackSort.TITLE -> tr("Título")
        TrackSort.ARTIST -> tr("Artista")
        TrackSort.DURATION -> tr("Duración")
    }

    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) {
        selectedKeys = emptySet()
        onRefresh()
    }

    fun requestDelete(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            Toast.makeText(
                context,
                deleteUnsupportedMsg,
                Toast.LENGTH_SHORT,
            ).show()
            return
        }
        try {
            val uris = tracks.map { Uri.parse(it.uri) }
            val request = MediaStore.createDeleteRequest(context.contentResolver, uris)
            deleteLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
        } catch (_: Exception) {
            Toast.makeText(context, deleteFailedMsg, Toast.LENGTH_SHORT).show()
        }
    }

    val toggleSelection: (Track) -> Unit = { track ->
        selectedKeys = if (track.key in selectedKeys) {
            selectedKeys - track.key
        } else {
            selectedKeys + track.key
        }
    }

    fun closeDetails() {
        openArtist = null
        openTag = null
        openPlaylist = null
    }

    BackHandler(
        enabled = openArtist != null || openTag != null || openPlaylist != null || selectedKeys.isNotEmpty(),
    ) {
        when {
            openArtist != null -> openArtist = null
            openTag != null -> openTag = null
            openPlaylist != null -> openPlaylist = null
            else -> selectedKeys = emptySet()
        }
    }

    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            LibraryHeader(
                library = library,
                sortLabel = sortLabel,
                onRefresh = onRefresh,
                onShowFilters = { showFilters = true },
                onRequestPermission = onRequestPermission,
                onOpenAppSettings = onOpenAppSettings,
                onSetQuery = onSetQuery,
                onSetType = onSetType,
                onOpenSearch = onOpenSearch,
                onClearFilters = onClearFilters,
            )
            LibrarySubTabs(
                selected = subTab,
                onSelect = { tab ->
                    subTab = tab
                    selectedKeys = emptySet()
                    closeDetails()
                },
            )
            if (selectedKeys.isNotEmpty() &&
                (subTab == LibrarySubTab.SONGS || subTab == LibrarySubTab.FAVORITES)
            ) {
                TrackSelectionBar(
                    count = selectedKeys.size,
                    onClear = { selectedKeys = emptySet() },
                    onFavorite = {
                        val keys = selectedKeys
                        selectedTracks
                            .filter { it.key !in library.favoriteKeys && it.key in keys }
                            .forEach(onToggleFavorite)
                        selectedKeys = emptySet()
                    },
                    onAssignTag = { pickTagForSelection = true },
                    onAddToPlaylist = { pickPlaylistForSelection = true },
                    onSelectAll = { selectedKeys = visibleSelectionKeys },
                    onDeselectAll = { selectedKeys = emptySet() },
                    onDelete = { showDeleteConfirm = true },
                    onDetails = { showDetails = true },
                )
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (subTab) {
                    LibrarySubTab.SONGS -> LibraryTrackList(
                        tracks = library.tracks,
                        state = songsState,
                        currentKey = current?.key,
                        isPlaying = player.isPlaying,
                        favoriteKeys = library.favoriteKeys,
                        selection = selectedKeys,
                        selectionMode = selectedKeys.isNotEmpty(),
                        onPlayTrack = onPlayTrackInQueue,
                        onToggleFavorite = onToggleFavorite,
                        onToggleSelect = toggleSelection,
                        empty = {
                            EmptyLibraryState(
                                hasPermission = library.hasPermission,
                                hasQuery = library.filters.query.isNotBlank() ||
                                    library.filters.type != TrackTypeFilter.ALL,
                                onRequestPermission = onRequestPermission,
                                onOpenSearch = onOpenSearch,
                                onClearFilters = onClearFilters,
                            )
                        },
                    )

                    LibrarySubTab.FAVORITES -> LibraryTrackList(
                        tracks = favoriteTracks,
                        state = favoritesState,
                        currentKey = current?.key,
                        isPlaying = player.isPlaying,
                        favoriteKeys = library.favoriteKeys,
                        selection = selectedKeys,
                        selectionMode = selectedKeys.isNotEmpty(),
                        onPlayTrack = onPlayTrackInQueue,
                        onToggleFavorite = onToggleFavorite,
                        onToggleSelect = toggleSelection,
                        empty = {
                            EmptyState(
                                icon = Icons.Rounded.FavoriteBorder,
                                title = tr("Sin favoritos todavía"),
                                text = tr("Marcá canciones con el corazón y van a aparecer acá."),
                            )
                        },
                    )

                    LibrarySubTab.ARTISTS -> {
                        val group = activeArtist
                        if (group != null) {
                            ArtistDetailScreen(
                                artistKey = group.key,
                                displayName = artistProfiles[group.key]?.displayName ?: group.name,
                                imageUri = artistProfiles[group.key]?.imageUri
                                    ?: group.tracks.firstOrNull()?.artworkUri,
                                tracks = group.tracks,
                                collections = collections,
                                currentKey = current?.key,
                                isPlaying = player.isPlaying,
                                favoriteKeys = library.favoriteKeys,
                                onBack = { openArtist = null },
                                onPlayTrack = onPlayTrackInQueue,
                                onToggleFavorite = onToggleFavorite,
                            )
                        } else {
                            ArtistGrid(
                                groups = groupsByArtist,
                                profiles = artistProfiles,
                                state = artistsState,
                                onOpen = { openArtist = it.key },
                            )
                        }
                    }

                    LibrarySubTab.TAGS -> {
                        val tag = activeTag
                        if (tag != null) {
                            TagDetailScreen(
                                tag = tag,
                                tracks = allTracks.filter { tag.id in (taggings[it.key] ?: emptySet()) },
                                currentKey = current?.key,
                                isPlaying = player.isPlaying,
                                favoriteKeys = library.favoriteKeys,
                                onBack = { openTag = null },
                                onPlayTrack = onPlayTrackInQueue,
                                onToggleFavorite = onToggleFavorite,
                                onDeleteTag = {
                                    scope.launch {
                                        try {
                                            collections?.deleteTag(tag.id)
                                        } catch (_: Exception) {
                                            // Ignore; the tag stays.
                                        }
                                    }
                                    openTag = null
                                },
                            )
                        } else {
                            TagGrid(
                                tags = tags,
                                taggings = taggings,
                                knownKeys = allByKey.keys,
                                state = tagsState,
                                onOpen = { openTag = it.id },
                            )
                        }
                    }

                    LibrarySubTab.PLAYLISTS -> {
                        val playlist = activePlaylist
                        if (playlist != null) {
                            PlaylistDetailScreen(
                                playlist = playlist,
                                tracks = playlistTracks[playlist.id]
                                    .orEmpty()
                                    .mapNotNull { allByKey[it] },
                                collections = collections,
                                currentKey = current?.key,
                                isPlaying = player.isPlaying,
                                favoriteKeys = library.favoriteKeys,
                                onBack = { openPlaylist = null },
                                onPlayTrack = onPlayTrackInQueue,
                                onToggleFavorite = onToggleFavorite,
                                onDeletePlaylist = {
                                    scope.launch {
                                        try {
                                            collections?.deletePlaylist(playlist.id)
                                        } catch (_: Exception) {
                                            // Ignore; the playlist stays.
                                        }
                                    }
                                    openPlaylist = null
                                },
                            )
                        } else {
                            PlaylistGrid(
                                playlists = playlists,
                                playlistTracks = playlistTracks,
                                knownKeys = allByKey.keys,
                                state = playlistsState,
                                onOpen = { openPlaylist = it.id },
                            )
                        }
                    }
                }
            }
        }

        val showFab = (subTab == LibrarySubTab.TAGS && activeTag == null) ||
            (subTab == LibrarySubTab.PLAYLISTS && activePlaylist == null)
        if (showFab) {
            RoundIconButton(
                icon = Icons.Rounded.Add,
                contentDescription = if (subTab == LibrarySubTab.TAGS) {
                    tr("Nueva etiqueta")
                } else {
                    tr("Nueva lista")
                },
                onClick = {
                    if (subTab == LibrarySubTab.TAGS) {
                        showCreateTag = true
                    } else {
                        showCreatePlaylist = true
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 24.dp),
                tint = LumiInk,
                background = LumiPink,
            )
        }
    }

    if (showFilters) {
        ModalBottomSheet(
            onDismissRequest = { showFilters = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LumiSurface,
            contentColor = LumiText,
            dragHandle = null,
        ) {
            FiltersSheet(
                type = library.filters.type,
                sort = library.filters.sort,
                onType = onSetType,
                onSort = onSetSort,
                onDismiss = { showFilters = false },
                onClear = {
                    onClearFilters()
                    showFilters = false
                },
            )
        }
    }

    if (showCreateTag) {
        CreateTagDialog(
            onCreate = { name, color ->
                scope.launch {
                    try {
                        collections?.createTag(name, color)
                    } catch (_: Exception) {
                        // Ignore; the gallery simply stays unchanged.
                    }
                }
                showCreateTag = false
            },
            onDismiss = { showCreateTag = false },
        )
    }

    if (showCreatePlaylist) {
        CreatePlaylistDialog(
            onCreate = { name, description, color, imageUri ->
                scope.launch {
                    try {
                        collections?.createPlaylist(name, description, color, imageUri)
                    } catch (_: Exception) {
                        // Ignore; the gallery simply stays unchanged.
                    }
                }
                showCreatePlaylist = false
            },
            onDismiss = { showCreatePlaylist = false },
        )
    }

    if (pickTagForSelection) {
        val keys = selectedKeys
        TagPickerDialog(
            tags = tags,
            count = keys.size,
            onAssign = { tagId ->
                scope.launch {
                    try {
                        collections?.assignTags(keys, tagId)
                    } catch (_: Exception) {
                        // Ignore.
                    }
                }
                pickTagForSelection = false
                selectedKeys = emptySet()
            },
            onDismiss = { pickTagForSelection = false },
        )
    }

    if (pickPlaylistForSelection) {
        val keys = selectedKeys
        PlaylistPickerDialog(
            playlists = playlists,
            count = keys.size,
            onAddTo = { playlistId ->
                scope.launch {
                    try {
                        collections?.addToPlaylist(playlistId, keys)
                    } catch (_: Exception) {
                        // Ignore.
                    }
                }
                pickPlaylistForSelection = false
                selectedKeys = emptySet()
            },
            onCreateAndAdd = { name ->
                scope.launch {
                    try {
                        val repo = collections ?: return@launch
                        val id = repo.createPlaylist(
                            name = name,
                            description = "",
                            color = LibraryColorPresets.first(),
                            imageUri = null,
                        )
                        repo.addToPlaylist(id, keys)
                    } catch (_: Exception) {
                        // Ignore.
                    }
                }
                pickPlaylistForSelection = false
                selectedKeys = emptySet()
            },
            onDismiss = { pickPlaylistForSelection = false },
        )
    }

    if (showDeleteConfirm) {
        LibraryConfirmDialog(
            title = tr("¿Borrar canciones?"),
            text = tr("Se eliminarán %d archivos de tu teléfono. Esta acción no se puede deshacer.").format(selectedTracks.size),
            confirmLabel = tr("Borrar"),
            onConfirm = {
                showDeleteConfirm = false
                requestDelete(selectedTracks)
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }

    val detailTrack = selectedTracks.singleOrNull()
    if (showDetails && detailTrack != null) {
        LibraryTrackDetailsDialog(track = detailTrack, onDismiss = { showDetails = false })
    }
}

@Composable
private fun LibraryHeader(
    library: LibraryUiState,
    sortLabel: String,
    onRefresh: () -> Unit,
    onShowFilters: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onSetQuery: (String) -> Unit,
    onSetType: (TrackTypeFilter) -> Unit,
    onOpenSearch: () -> Unit,
    onClearFilters: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        ScreenTitle(
            eyebrow = tr("Biblioteca"),
            title = tr("Tu música"),
            subtitle = buildString {
                append("${library.counts.total} ${tr("archivos")} · ")
                append("${library.counts.audio} ${tr("audio")} · ${library.counts.video} ${tr("videos")}")
                val minLabel = library.minDurationLabel
                if (minLabel != null && minLabel != tr("Sin límite")) {
                    append(" · ≥ $minLabel")
                }
            },
            actions = {
                RoundIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = tr("Volver a escanear"),
                    onClick = onRefresh,
                    tint = if (library.isScanning) LumiMutedDim else LumiMuted,
                )
                Spacer(Modifier.width(8.dp))
                RoundIconButton(
                    icon = Icons.Rounded.Tune,
                    contentDescription = tr("Filtros"),
                    onClick = onShowFilters,
                    tint = LumiPink,
                    background = LumiPink.copy(alpha = 0.13f),
                )
            },
        )
        Spacer(Modifier.height(18.dp))
        LumiSearchField(
            value = library.filters.query,
            onValueChange = onSetQuery,
            placeholder = tr("Buscar por título, artista o álbum"),
            onSearch = {},
            trailingIcon = if (library.filters.query.isBlank()) null else Icons.Rounded.Close,
            onTrailingClick = { onSetQuery("") },
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(tr("Todo"), library.filters.type == TrackTypeFilter.ALL) {
                onSetType(TrackTypeFilter.ALL)
            }
            FilterChip(tr("Canciones"), library.filters.type == TrackTypeFilter.AUDIO) {
                onSetType(TrackTypeFilter.AUDIO)
            }
            FilterChip(tr("Videos"), library.filters.type == TrackTypeFilter.VIDEO) {
                onSetType(TrackTypeFilter.VIDEO)
            }
            FilterChip(tr("Favoritos"), library.filters.type == TrackTypeFilter.FAVORITES) {
                onSetType(TrackTypeFilter.FAVORITES)
            }
            FilterChip(tr("Descargas"), library.filters.type == TrackTypeFilter.DOWNLOADS) {
                onSetType(TrackTypeFilter.DOWNLOADS)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonoLabel(text = "${library.tracks.size} ${tr("resultados")}")
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onShowFilters)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = tr("Ordenar") + ": $sortLabel",
                    style = MaterialTheme.typography.labelMedium,
                    color = LumiMuted,
                    maxLines = 1,
                )
            }
        }
        if (library.isScanning) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape),
                color = LumiPink,
                trackColor = LumiBorderSoft,
            )
        }
        if (!library.hasPermission) {
            Spacer(Modifier.height(12.dp))
            PermissionCard(
                onRequestPermission = onRequestPermission,
                onOpenAppSettings = onOpenAppSettings,
            )
        }
        if (library.scanError != null) {
            Spacer(Modifier.height(12.dp))
            LibraryErrorCard(library.scanError)
        }
    }
}

@Composable
private fun LibrarySubTabs(
    selected: LibrarySubTab,
    onSelect: (LibrarySubTab) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LibrarySubTab.entries.forEach { tab ->
            FilterChip(tr(tab.label), selected == tab) { onSelect(tab) }
        }
    }
}

@Composable
private fun LibraryTrackList(
    tracks: List<Track>,
    state: LazyListState,
    currentKey: String?,
    isPlaying: Boolean,
    favoriteKeys: Set<String>,
    selection: Set<String>,
    selectionMode: Boolean,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onToggleSelect: (Track) -> Unit,
    empty: @Composable () -> Unit,
) {
    // Índice A-Z: se calcula sobre la lista tal como se muestra (mismo orden
    // que el LazyColumn), guardando el primer índice de cada letra.
    val sections = remember(tracks) { alphabetSections(tracks) }
    val showIndexBar = tracks.size >= 24 && sections.size >= 3

    // Letra activa: sección que contiene el primer ítem visible.
    val activeLetter by remember(state, sections) {
        derivedStateOf {
            val firstVisible = state.firstVisibleItemIndex
            sections.lastOrNull { it.firstIndex <= firstVisible }?.key
        }
    }
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = state,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = if (showIndexBar) 36.dp else 20.dp,
                top = 8.dp,
                bottom = 30.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (tracks.isEmpty()) {
                item { empty() }
            } else {
                items(tracks, key = { it.key }) { track ->
                    Box(Modifier.animateItem()) {
                        TrackRow(
                            track = track,
                            isCurrent = currentKey == track.key,
                            isPlaying = isPlaying,
                            isFavorite = track.key in favoriteKeys,
                            selected = track.key in selection,
                            onClick = {
                                if (selectionMode) onToggleSelect(track) else onPlayTrack(track, tracks)
                            },
                            onLongClick = { onToggleSelect(track) },
                            onToggleFavorite = { onToggleFavorite(track) },
                        )
                    }
                }
            }
        }

        // Barra A-Z: último hijo => queda por encima de la lista y sólo
        // intercepta gestos dentro de su propia área (28dp + 4dp de margen).
        if (showIndexBar) {
            BoxWithConstraints(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(start = 0.dp, top = 12.dp, end = 4.dp, bottom = 12.dp),
            ) {
                AlphabetIndexBar(
                    sections = sections,
                    activeKey = activeLetter,
                    maxBarHeight = maxHeight,
                    onScrub = { index -> scope.launch { state.scrollToItem(index) } },
                    onTap = { index -> scope.launch { state.animateScrollToItem(index) } },
                )
            }
        }
    }
}

/** Sección del índice A-Z: letra visible y primer ítem que le corresponde. */
private data class AlphabetSection(val key: Char, val firstIndex: Int)

/** Letra de índice de un título: primera letra en mayúscula o '#' si no es A-Z. */
private fun alphabetKeyOf(title: String): Char {
    val first = title.trim().firstOrNull()?.uppercaseChar() ?: return '#'
    return if (first in 'A'..'Z') first else '#'
}

/**
 * Construye las secciones en el orden en que aparecen los ítems de la lista
 * mostrada, conservando el primer índice de cada letra.
 */
private fun alphabetSections(tracks: List<Track>): List<AlphabetSection> {
    val firstIndexByKey = LinkedHashMap<Char, Int>()
    tracks.forEachIndexed { index, track ->
        val key = alphabetKeyOf(track.title)
        if (!firstIndexByKey.containsKey(key)) {
            firstIndexByKey[key] = index
        }
    }
    return firstIndexByKey.map { (key, index) -> AlphabetSection(key, index) }
}

@Composable
private fun AlphabetIndexBar(
    sections: List<AlphabetSection>,
    activeKey: Char?,
    maxBarHeight: Dp,
    onScrub: (Int) -> Unit,
    onTap: (Int) -> Unit,
) {
    val count = sections.size.coerceAtLeast(1)
    // Cada letra ocupa como máximo 15dp; si la pantalla es baja, se reparte.
    val slotHeight = (maxBarHeight / count.toFloat()).coerceIn(6.dp, 15.dp)
    val currentOnScrub by rememberUpdatedState(onScrub)
    val currentOnTap by rememberUpdatedState(onTap)

    Column(
        modifier = Modifier
            .width(28.dp)
            .height(slotHeight * count)
            .clip(RoundedCornerShape(12.dp))
            .background(LumiSurface.copy(alpha = 0.55f))
            .pointerInput(sections) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val barHeight = size.height.toFloat().coerceAtLeast(1f)
                    fun indexAt(y: Float): Int =
                        ((y / barHeight) * count).toInt().coerceIn(0, count - 1)

                    var dragged = false
                    var lastScrubbed = -1
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        if (!dragged &&
                            (change.position - down.position).getDistance() >
                            viewConfiguration.touchSlop
                        ) {
                            dragged = true
                        }
                        if (dragged) {
                            val index = indexAt(change.position.y)
                            if (index != lastScrubbed) {
                                lastScrubbed = index
                                currentOnScrub(sections[index].firstIndex)
                            }
                            change.consume()
                        }
                    }
                    // Toque sin arrastre: desplazamiento animado (suave).
                    if (!dragged) {
                        currentOnTap(sections[indexAt(down.position.y)].firstIndex)
                    }
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        sections.forEach { section ->
            val active = section.key == activeKey
            Box(
                modifier = Modifier.height(slotHeight),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = section.key.toString(),
                    fontSize = 10.sp,
                    lineHeight = 10.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (active) LumiPink else LumiMuted,
                )
            }
        }
    }
}

@Composable
private fun FilterChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    LumiFilterChip(text = text, selected = selected, onClick = onClick)
}

@Composable
private fun PermissionCard(
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    LumiCard {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(LumiPink.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        tint = LumiPink,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    MonoLabel(text = tr("Acceso"))
                    Text(
                        text = tr("Conectá tu biblioteca"),
                        style = MaterialTheme.typography.titleMedium,
                        color = LumiText,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = tr("Lumi necesita leer tus archivos de audio y video para poder reproducirlos. No se sube nada a internet."),
                style = MaterialTheme.typography.bodySmall,
                color = LumiMuted,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                LumiPrimaryButton(
                    text = tr("Permitir acceso"),
                    onClick = onRequestPermission,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .height(50.dp)
                        .clip(RoundedCornerShape(17.dp))
                        .background(LumiSurfaceHigh.copy(alpha = 0.55f))
                        .clickable(onClick = onOpenAppSettings)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tr("Ajustes"),
                        style = MaterialTheme.typography.labelMedium,
                        color = LumiMuted,
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryErrorCard(message: String) {
    LumiCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(LumiPink),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = LumiMuted,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun EmptyLibraryState(
    hasPermission: Boolean,
    hasQuery: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSearch: () -> Unit,
    onClearFilters: () -> Unit,
) {
    when {
        !hasPermission -> EmptyState(
            icon = Icons.Rounded.FolderOpen,
            title = tr("Sin acceso a tus archivos"),
            text = tr("Habilitá el permiso de audio y video para ver tu música en Lumi."),
            actionLabel = tr("Permitir acceso"),
            onAction = onRequestPermission,
        )
        hasQuery -> EmptyState(
            icon = Icons.Rounded.SearchOff,
            title = tr("Nada por acá"),
            text = tr("Probá con otra búsqueda o quitá los filtros activos."),
            actionLabel = tr("Limpiar filtros"),
            onAction = onClearFilters,
        )
        else -> EmptyState(
            icon = Icons.Rounded.FolderOpen,
            title = tr("Tu biblioteca está vacía"),
            text = tr("Descargá música desde YouTube o agregá archivos MP3 y MP4 a tu teléfono."),
            actionLabel = tr("Explorar YouTube"),
            onAction = onOpenSearch,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FiltersSheet(
    type: TrackTypeFilter,
    sort: TrackSort,
    onType: (TrackTypeFilter) -> Unit,
    onSort: (TrackSort) -> Unit,
    onDismiss: () -> Unit,
    onClear: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 22.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                MonoLabel(text = tr("Filtros"), color = LumiPink)
                Text(
                    text = tr("Ordenar tu biblioteca"),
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
        Spacer(Modifier.height(20.dp))
        MonoLabel(text = tr("Tipo"))
        Spacer(Modifier.height(8.dp))
        TypeRow(tr("Todo"), type == TrackTypeFilter.ALL) { onType(TrackTypeFilter.ALL) }
        TypeRow(tr("Canciones"), type == TrackTypeFilter.AUDIO) { onType(TrackTypeFilter.AUDIO) }
        TypeRow(tr("Videos"), type == TrackTypeFilter.VIDEO) { onType(TrackTypeFilter.VIDEO) }
        TypeRow(tr("Favoritos"), type == TrackTypeFilter.FAVORITES) { onType(TrackTypeFilter.FAVORITES) }
        TypeRow(tr("Descargas"), type == TrackTypeFilter.DOWNLOADS) { onType(TrackTypeFilter.DOWNLOADS) }
        Spacer(Modifier.height(18.dp))
        MonoLabel(text = tr("Ordenar por"))
        Spacer(Modifier.height(8.dp))
        SortRow(tr("Recientes"), sort == TrackSort.RECENT) { onSort(TrackSort.RECENT) }
        SortRow(tr("Título"), sort == TrackSort.TITLE) { onSort(TrackSort.TITLE) }
        SortRow(tr("Artista"), sort == TrackSort.ARTIST) { onSort(TrackSort.ARTIST) }
        SortRow(tr("Duración"), sort == TrackSort.DURATION) { onSort(TrackSort.DURATION) }
        Spacer(Modifier.height(22.dp))
        LumiPrimaryButton(
            text = tr("Listo"),
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(15.dp))
                .clickable(onClick = onClear)
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = tr("Limpiar filtros"),
                style = MaterialTheme.typography.labelMedium,
                color = LumiMuted,
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun TypeRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) LumiPink else LumiText,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = LumiPink, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun SortRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) LumiPink else LumiText,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = LumiPink, modifier = Modifier.size(18.dp))
        }
    }
}
