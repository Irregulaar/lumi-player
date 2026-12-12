package com.lumi.player.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.lumi.player.data.db.ArtistProfileEntity
import com.lumi.player.data.db.PlaylistEntity
import com.lumi.player.data.db.TagEntity
import com.lumi.player.data.model.Track
import com.lumi.player.data.repo.CollectionsRepository
import com.lumi.player.ui.components.EmptyState
import com.lumi.player.ui.components.LumiGhostButton
import com.lumi.player.ui.components.LumiPrimaryButton
import com.lumi.player.ui.components.MonoLabel
import com.lumi.player.ui.components.RoundIconButton
import com.lumi.player.ui.components.TrackRow
import com.lumi.player.ui.i18n.tr
import com.lumi.player.ui.theme.LumiBorderSoft
import com.lumi.player.ui.theme.LumiDanger
import com.lumi.player.ui.theme.LumiInk
import com.lumi.player.ui.theme.LumiMuted
import com.lumi.player.ui.theme.LumiMutedDim
import com.lumi.player.ui.theme.LumiPink
import com.lumi.player.ui.theme.LumiSurface
import com.lumi.player.ui.theme.LumiSurfaceHigh
import com.lumi.player.ui.theme.LumiSurfaceSoft
import com.lumi.player.ui.theme.LumiText
import com.lumi.player.util.formatBytes
import com.lumi.player.util.formatDuration
import com.lumi.player.util.formatPlayDate
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// Shared helpers
// ---------------------------------------------------------------------------

internal data class ArtistGroup(
    val key: String,
    val name: String,
    val tracks: List<Track>,
)

/** Groups tracks by normalized artist name, alphabetically by display name. */
internal fun artistGroups(
    tracks: List<Track>,
    unknownLabel: String,
): List<ArtistGroup> =
    tracks.groupBy { CollectionsRepository.artistKey(it.displayArtist) }
        .map { (key, list) ->
            val ordered = list.sortedBy { it.displayTitle.lowercase() }
            ArtistGroup(
                key = key,
                name = ordered.firstOrNull()?.displayArtist ?: unknownLabel,
                tracks = ordered,
            )
        }
        .sortedBy { it.name.lowercase() }

/** Palette used by tags and playlists. Stored as ARGB longs in Room. */
internal val LibraryColorPresets: List<Long> = listOf(
    0xFFF8A8C8L, // rosa
    0xFFCBB8FFL, // lavanda
    0xFFA9DCC3L, // menta
    0xFFFFC9A3L, // durazno
    0xFFA8D8FFL, // cielo
    0xFFFFE29AL, // amarillo
    0xFFFF9A9AL, // coral
    0xFFBCA8B2L, // gris
)

/**
 * Resolves the collections repository from the application container. Returns
 * null in tests/previews or before the container is initialized, so every
 * caller can degrade to an empty collection.
 */
@Composable
internal fun rememberCollectionsRepository(): CollectionsRepository? {
    val context = LocalContext.current.applicationContext
    return remember(context) {
        try {
            (context as? com.lumi.player.LumiApplication)?.container?.collections
        } catch (_: Exception) {
            null
        }
    }
}

// ---------------------------------------------------------------------------
// Selection bar
// ---------------------------------------------------------------------------

@Composable
internal fun TrackSelectionBar(
    count: Int,
    onClear: () -> Unit,
    onFavorite: () -> Unit,
    onAssignTag: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit,
    onDelete: () -> Unit,
    onDetails: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(LumiPink.copy(alpha = 0.12f))
            .padding(start = 14.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "$count ${tr("seleccionadas")}",
            style = MaterialTheme.typography.titleSmall,
            color = LumiText,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onClear, modifier = Modifier.size(40.dp)) {
            Icon(
                Icons.Rounded.Close,
                contentDescription = tr("Cerrar"),
                tint = LumiMuted,
                modifier = Modifier.size(18.dp),
            )
        }
        Box {
            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.Rounded.MoreVert,
                    contentDescription = tr("Más opciones"),
                    tint = LumiText,
                    modifier = Modifier.size(20.dp),
                )
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                containerColor = LumiSurface,
            ) {
                SelectionMenuItem(tr("Marcar favorito"), Icons.Rounded.FavoriteBorder) {
                    menuOpen = false
                    onFavorite()
                }
                SelectionMenuItem(tr("Agregar etiqueta…"), Icons.Rounded.Label) {
                    menuOpen = false
                    onAssignTag()
                }
                SelectionMenuItem(tr("Añadir a playlist…"), Icons.Rounded.QueueMusic) {
                    menuOpen = false
                    onAddToPlaylist()
                }
                SelectionMenuItem(tr("Seleccionar todo"), Icons.Rounded.DoneAll) {
                    menuOpen = false
                    onSelectAll()
                }
                SelectionMenuItem(tr("Desmarcar todo"), Icons.Rounded.Close) {
                    menuOpen = false
                    onDeselectAll()
                }
                if (count == 1) {
                    SelectionMenuItem(tr("Detalles"), Icons.Rounded.Info) {
                        menuOpen = false
                        onDetails()
                    }
                }
                SelectionMenuItem(tr("Borrar"), Icons.Rounded.Delete) {
                    menuOpen = false
                    onDelete()
                }
            }
        }
    }
}

@Composable
private fun SelectionMenuItem(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(label, color = LumiText) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = LumiMuted) },
        onClick = onClick,
    )
}

// ---------------------------------------------------------------------------
// Shared building blocks
// ---------------------------------------------------------------------------

@Composable
private fun CollectionImage(
    model: Any?,
    icon: ImageVector,
    modifier: Modifier,
    corner: Dp = 22.dp,
    contentDescription: String? = null,
) {
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(listOf(LumiSurfaceHigh, LumiSurfaceSoft, LumiSurface)),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = LumiPink.copy(alpha = 0.45f),
            modifier = Modifier.size(38.dp),
        )
        if (model != null) {
            AsyncImage(
                model = model,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
internal fun DetailTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundIconButton(
            icon = Icons.Rounded.ArrowBack,
            contentDescription = tr("Volver"),
            onClick = onBack,
        )
        Spacer(Modifier.width(10.dp))
        MonoLabel(text = title)
    }
}

@Composable
private fun DetailActionRow(text: String, icon: ImageVector, danger: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (danger) LumiDanger else LumiMuted,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (danger) LumiDanger else LumiText,
        )
    }
}

// ---------------------------------------------------------------------------
// Artist grid + detail
// ---------------------------------------------------------------------------

@Composable
internal fun ArtistGrid(
    groups: List<ArtistGroup>,
    profiles: Map<String, ArtistProfileEntity>,
    state: LazyGridState,
    onOpen: (ArtistGroup) -> Unit,
) {
    if (groups.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyState(
                icon = Icons.Rounded.MusicNote,
                title = tr("Todavía no hay artistas"),
                text = tr("Cuando escanees tu música, cada artista aparece acá con su foto."),
            )
        }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        state = state,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 110.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        gridItems(groups, key = { it.key }) { group ->
            val profile = profiles[group.key]
            Box(Modifier.animateItem()) {
                ArtistCard(
                    name = profile?.displayName ?: group.name,
                    imageModel = profile?.imageUri ?: group.tracks.firstOrNull()?.artworkUri,
                    count = group.tracks.size,
                    onClick = { onOpen(group) },
                )
            }
        }
    }
}

@Composable
private fun ArtistCard(
    name: String,
    imageModel: String?,
    count: Int,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(bottom = 2.dp),
    ) {
        CollectionImage(
            model = imageModel,
            icon = Icons.Rounded.MusicNote,
            contentDescription = name,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.titleMedium,
            color = LumiText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Text(
            text = "$count ${tr("canciones")}",
            style = MaterialTheme.typography.labelSmall,
            color = LumiMuted,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
internal fun ArtistDetailScreen(
    artistKey: String,
    displayName: String,
    imageUri: String?,
    tracks: List<Track>,
    collections: CollectionsRepository?,
    currentKey: String?,
    isPlaying: Boolean,
    favoriteKeys: Set<String>,
    onBack: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleFavorite: (Track) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberSaveable(
        key = "detail-artist-$artistKey",
        saver = LazyListState.Saver,
    ) { LazyListState() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            } catch (_: Exception) {
                // Some providers do not offer a persistable grant; use it anyway.
            }
            scope.launch {
                try {
                    collections?.setArtistImage(artistKey, displayName, uri.toString())
                } catch (_: Exception) {
                    // Ignore storage errors; the flow simply keeps the old image.
                }
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        DetailTopBar(tr("Artista"), onBack)
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CollectionImage(
                        model = imageUri,
                        icon = Icons.Rounded.MusicNote,
                        contentDescription = displayName,
                        modifier = Modifier
                            .size(160.dp)
                            .clickable { picker.launch(arrayOf("image/*")) },
                        corner = 28.dp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = LumiText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    MonoLabel(text = "${tracks.size} ${tr("canciones")}")
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LumiPrimaryButton(
                            text = tr("Reproducir"),
                            onClick = { tracks.firstOrNull()?.let { onPlayTrack(it, tracks) } },
                            icon = Icons.Rounded.PlayArrow,
                            enabled = tracks.isNotEmpty(),
                            modifier = Modifier.weight(1f),
                        )
                        LumiGhostButton(
                            text = tr("Cambiar foto"),
                            icon = Icons.Rounded.Image,
                            onClick = { picker.launch(arrayOf("image/*")) },
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                }
            }
            if (tracks.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.MusicNote,
                        title = tr("Sin canciones"),
                        text = tr("Este artista no tiene canciones en tu biblioteca."),
                    )
                }
            } else {
                items(tracks, key = { it.key }) { track ->
                    Box(Modifier.animateItem()) {
                        TrackRow(
                            track = track,
                            isCurrent = currentKey == track.key,
                            isPlaying = isPlaying,
                            isFavorite = track.key in favoriteKeys,
                            onClick = { onPlayTrack(track, tracks) },
                            onToggleFavorite = { onToggleFavorite(track) },
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Tag grid + detail
// ---------------------------------------------------------------------------

@Composable
internal fun TagGrid(
    tags: List<TagEntity>,
    taggings: Map<String, Set<String>>,
    knownKeys: Set<String>,
    state: LazyGridState,
    onOpen: (TagEntity) -> Unit,
) {
    if (tags.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyState(
                icon = Icons.Rounded.Label,
                title = tr("Todavía no creaste etiquetas"),
                text = tr("Usá el botón + para crear una etiqueta con nombre y color."),
            )
        }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        state = state,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 110.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        gridItems(tags, key = { it.id }) { tag ->
            Box(Modifier.animateItem()) {
                TagCard(
                    tag = tag,
                    count = taggings.count { (key, ids) -> key in knownKeys && tag.id in ids },
                    onClick = { onOpen(tag) },
                )
            }
        }
    }
}

@Composable
private fun TagCard(tag: TagEntity, count: Int, onClick: () -> Unit) {
    val color = Color(tag.color)
    Column(Modifier.clip(RoundedCornerShape(22.dp)).clickable(onClick = onClick)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.7f)
                .clip(RoundedCornerShape(22.dp))
                .background(color.copy(alpha = 0.16f))
                .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
                .padding(14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(color),
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    text = tag.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = LumiText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "$count ${tr("canciones")}",
            style = MaterialTheme.typography.labelSmall,
            color = LumiMuted,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
internal fun TagDetailScreen(
    tag: TagEntity,
    tracks: List<Track>,
    currentKey: String?,
    isPlaying: Boolean,
    favoriteKeys: Set<String>,
    onBack: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onDeleteTag: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    val color = Color(tag.color)
    val listState = rememberSaveable(
        key = "detail-tag-${tag.id}",
        saver = LazyListState.Saver,
    ) { LazyListState() }
    Column(Modifier.fillMaxSize()) {
        DetailTopBar(tr("Etiqueta"), onBack)
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(74.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(color.copy(alpha = 0.2f))
                            .border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(24.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(color),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = tag.name,
                            style = MaterialTheme.typography.headlineSmall,
                            color = LumiText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        MonoLabel(text = "${tracks.size} ${tr("canciones")}")
                    }
                }
                Spacer(Modifier.height(14.dp))
                LumiPrimaryButton(
                    text = tr("Reproducir"),
                    onClick = { tracks.firstOrNull()?.let { onPlayTrack(it, tracks) } },
                    icon = Icons.Rounded.PlayArrow,
                    enabled = tracks.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                DetailActionRow(
                    text = tr("Borrar etiqueta"),
                    icon = Icons.Rounded.Delete,
                    danger = true,
                    onClick = { confirmDelete = true },
                )
                Spacer(Modifier.height(6.dp))
            }
            if (tracks.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.Label,
                        title = tr("Etiqueta vacía"),
                        text = tr("Seleccioná canciones en la pestaña Canciones y agregales esta etiqueta."),
                    )
                }
            } else {
                items(tracks, key = { it.key }) { track ->
                    Box(Modifier.animateItem()) {
                        TrackRow(
                            track = track,
                            isCurrent = currentKey == track.key,
                            isPlaying = isPlaying,
                            isFavorite = track.key in favoriteKeys,
                            onClick = { onPlayTrack(track, tracks) },
                            onToggleFavorite = { onToggleFavorite(track) },
                        )
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        LibraryConfirmDialog(
            title = tr("¿Borrar etiqueta?"),
            text = tr("Se quitará «%s» de todas las canciones. Las canciones no se borran.").format(tag.name),
            confirmLabel = tr("Borrar"),
            onConfirm = {
                confirmDelete = false
                onDeleteTag()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

// ---------------------------------------------------------------------------
// Playlist grid + detail
// ---------------------------------------------------------------------------

@Composable
internal fun PlaylistGrid(
    playlists: List<PlaylistEntity>,
    playlistTracks: Map<String, List<String>>,
    knownKeys: Set<String>,
    state: LazyGridState,
    onOpen: (PlaylistEntity) -> Unit,
) {
    if (playlists.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyState(
                icon = Icons.Rounded.QueueMusic,
                title = tr("Todavía no hay listas"),
                text = tr("Usá el botón + para crear una lista con nombre, descripción y color."),
            )
        }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        state = state,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 110.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        gridItems(playlists, key = { it.id }) { playlist ->
            Box(Modifier.animateItem()) {
                PlaylistCard(
                    playlist = playlist,
                    count = playlistTracks[playlist.id].orEmpty().count { it in knownKeys },
                    onClick = { onOpen(playlist) },
                )
            }
        }
    }
}

@Composable
private fun PlaylistCard(playlist: PlaylistEntity, count: Int, onClick: () -> Unit) {
    val color = Color(playlist.color)
    Column(Modifier.clip(RoundedCornerShape(22.dp)).clickable(onClick = onClick)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.6f)
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(color.copy(alpha = 0.55f), LumiInk.copy(alpha = 0.9f)),
                    ),
                ),
        ) {
            Icon(
                Icons.Rounded.QueueMusic,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.35f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(38.dp),
            )
            val image = playlist.imageUri
            if (image != null) {
                AsyncImage(
                    model = image,
                    contentDescription = playlist.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)),
                        ),
                    ),
            )
            Column(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp),
            ) {
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$count ${tr("canciones")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.8f),
                )
            }
        }
        if (playlist.description.isNotBlank()) {
            Spacer(Modifier.height(5.dp))
            Text(
                text = playlist.description,
                style = MaterialTheme.typography.bodySmall,
                color = LumiMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
internal fun PlaylistDetailScreen(
    playlist: PlaylistEntity,
    tracks: List<Track>,
    collections: CollectionsRepository?,
    currentKey: String?,
    isPlaying: Boolean,
    favoriteKeys: Set<String>,
    onBack: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onDeletePlaylist: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var confirmDelete by remember { mutableStateOf(false) }
    var removeTarget by remember { mutableStateOf<Track?>(null) }
    val color = Color(playlist.color)
    val image = playlist.imageUri
    val listState = rememberSaveable(
        key = "detail-playlist-${playlist.id}",
        saver = LazyListState.Saver,
    ) { LazyListState() }

    val density = LocalDensity.current
    val rowSpacingPx = with(density) { 4.dp.toPx() }
    val fallbackRowPx = with(density) { 56.dp.toPx() }

    // Local display copy: rows are swapped live while dragging the handle and
    // the new order is persisted to the repo on drag end.
    val displayTracks = remember(playlist.id) {
        mutableStateListOf<Track>().apply { addAll(tracks) }
    }
    var draggingIndex by remember(playlist.id) { mutableStateOf(-1) }
    var dragOffsetY by remember(playlist.id) { mutableFloatStateOf(0f) }
    var rowHeightPx by remember(playlist.id) { mutableFloatStateOf(0f) }

    // Follow the repository order unless a drag is in progress (so the drag
    // result is not clobbered by a stale emission).
    LaunchedEffect(playlist.id, tracks) {
        if (draggingIndex == -1) {
            displayTracks.clear()
            displayTracks.addAll(tracks)
        }
    }

    fun dragStep(dy: Float) {
        if (draggingIndex !in displayTracks.indices) return
        val step = if (rowHeightPx > 0f) rowHeightPx + rowSpacingPx else fallbackRowPx + rowSpacingPx
        if (step <= 0f) return
        dragOffsetY += dy
        while (abs(dragOffsetY) >= step) {
            val from = draggingIndex
            if (from !in displayTracks.indices) break
            val forward = dragOffsetY > 0f
            val to = if (forward) from + 1 else from - 1
            if (to !in displayTracks.indices) {
                // Hit the end of the list: keep the row on the last slot.
                dragOffsetY = if (forward) step else -step
                break
            }
            displayTracks.add(to, displayTracks.removeAt(from))
            draggingIndex = to
            dragOffsetY -= if (forward) step else -step
        }
    }

    fun finishDrag() {
        if (draggingIndex == -1) return
        val ordered = displayTracks.map { it.key }
        val changed = ordered != tracks.map { it.key }
        draggingIndex = -1
        dragOffsetY = 0f
        if (!changed) return
        scope.launch {
            try {
                collections?.reorderPlaylist(playlist.id, ordered)
            } catch (_: Exception) {
                // Ignore; the playlist keeps its persisted order.
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        DetailTopBar(tr("Lista"), onBack)
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(color.copy(alpha = 0.6f), LumiInk.copy(alpha = 0.9f)),
                            ),
                        ),
                ) {
                    Icon(
                        Icons.Rounded.QueueMusic,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.3f),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(52.dp),
                    )
                    if (image != null) {
                        AsyncImage(
                            model = image,
                            contentDescription = playlist.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f)),
                                ),
                            ),
                    )
                    Column(
                        Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp),
                    ) {
                        Text(
                            text = playlist.name,
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (playlist.description.isNotBlank()) {
                            Text(
                                text = playlist.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.82f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = "${tracks.size} ${tr("canciones")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.75f),
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                LumiPrimaryButton(
                    text = tr("Reproducir"),
                    onClick = { tracks.firstOrNull()?.let { onPlayTrack(it, tracks) } },
                    icon = Icons.Rounded.PlayArrow,
                    enabled = tracks.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                DetailActionRow(
                    text = tr("Borrar lista"),
                    icon = Icons.Rounded.Delete,
                    danger = true,
                    onClick = { confirmDelete = true },
                )
                Spacer(Modifier.height(6.dp))
            }
            if (tracks.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.QueueMusic,
                        title = tr("Lista vacía"),
                        text = tr("Seleccioná canciones y agregalas a esta lista."),
                    )
                }
            } else {
                itemsIndexed(displayTracks, key = { _, item -> item.key }) { index, track ->
                    val dragging = draggingIndex != -1 && index == draggingIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            // The dragged row gets a raw offset (no placement
                            // animation) so it follows the finger; every other
                            // row animates into its new slot for a tidy settle.
                            .then(if (dragging) Modifier.zIndex(1f) else Modifier.animateItem())
                            .offset {
                                IntOffset(0, if (dragging) dragOffsetY.roundToInt() else 0)
                            }
                            .onGloballyPositioned { coordinates ->
                                val height = coordinates.size.height.toFloat()
                                if (height > 0f && height != rowHeightPx) rowHeightPx = height
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f)) {
                            TrackRow(
                                track = track,
                                isCurrent = currentKey == track.key,
                                isPlaying = isPlaying,
                                isFavorite = track.key in favoriteKeys,
                                onClick = { onPlayTrack(track, tracks) },
                                onToggleFavorite = { onToggleFavorite(track) },
                                onLongClick = {
                                    if (collections != null) removeTarget = track
                                },
                            )
                        }
                        ReorderHandle(
                            active = dragging,
                            onDragStart = {
                                draggingIndex = index
                                dragOffsetY = 0f
                            },
                            onDrag = { dy -> dragStep(dy) },
                            onDragEnd = { finishDrag() },
                            onDragCancel = {
                                draggingIndex = -1
                                dragOffsetY = 0f
                                // Discard the unsaved local order.
                                displayTracks.clear()
                                displayTracks.addAll(tracks)
                            },
                        )
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        LibraryConfirmDialog(
            title = tr("¿Borrar lista?"),
            text = tr("Se eliminará «%s» y su orden de canciones. Las canciones no se borran.").format(playlist.name),
            confirmLabel = tr("Borrar"),
            onConfirm = {
                confirmDelete = false
                onDeletePlaylist()
            },
            onDismiss = { confirmDelete = false },
        )
    }

    val target = removeTarget
    if (target != null) {
        LibraryConfirmDialog(
            title = tr("¿Quitar de la lista?"),
            text = tr("«%s» seguirá en tu biblioteca.").format(target.displayTitle),
            confirmLabel = tr("Quitar"),
            onConfirm = {
                removeTarget = null
                scope.launch {
                    try {
                        collections?.removeFromPlaylist(playlist.id, listOf(target.key))
                    } catch (_: Exception) {
                        // Ignore; the row stays if the DB write failed.
                    }
                }
            },
            onDismiss = { removeTarget = null },
        )
    }
}

/**
 * Trailing-edge drag affordance used by the playlist detail rows. Drag only
 * starts from here so tap (play) and long-press (remove) on the row keep their
 * existing behavior.
 */
@Composable
private fun ReorderHandle(
    active: Boolean,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
) {
    val currentDragStart by rememberUpdatedState(onDragStart)
    val currentDrag by rememberUpdatedState(onDrag)
    val currentDragEnd by rememberUpdatedState(onDragEnd)
    val currentDragCancel by rememberUpdatedState(onDragCancel)
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(if (active) LumiPink.copy(alpha = 0.16f) else Color.Transparent)
            .pointerInput(Unit) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { currentDragStart() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        currentDrag(dragAmount.y)
                    },
                    onDragEnd = { currentDragEnd() },
                    onDragCancel = { currentDragCancel() },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.DragHandle,
            contentDescription = tr("Reordenar"),
            tint = if (active) LumiPink else LumiMutedDim,
            modifier = Modifier.size(20.dp),
        )
    }
}

// ---------------------------------------------------------------------------
// Dialogs
// ---------------------------------------------------------------------------

@Composable
internal fun CreateTagDialog(
    onCreate: (name: String, color: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var color by remember { mutableStateOf(LibraryColorPresets.first()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LumiSurface,
        titleContentColor = LumiText,
        textContentColor = LumiMuted,
        title = { Text(tr("Nueva etiqueta")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                LumiDialogField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = tr("Nombre de la etiqueta"),
                    singleLine = true,
                )
                Spacer(Modifier.height(16.dp))
                MonoLabel(text = tr("Color"))
                Spacer(Modifier.height(8.dp))
                ColorDots(selected = color, onSelect = { color = it })
            }
        },
        confirmButton = {
            TextButton(onClick = { onCreate(name, color) }) {
                Text(tr("Crear"), color = LumiPink)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Cancelar"), color = LumiMuted)
            }
        },
    )
}

@Composable
internal fun CreatePlaylistDialog(
    onCreate: (name: String, description: String, color: Long, imageUri: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var color by remember { mutableStateOf(LibraryColorPresets.first()) }
    var imageUri by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            } catch (_: Exception) {
                // Best effort only.
            }
            imageUri = uri.toString()
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LumiSurface,
        titleContentColor = LumiText,
        textContentColor = LumiMuted,
        title = { Text(tr("Nueva lista")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                LumiDialogField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = tr("Nombre de la lista"),
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                LumiDialogField(
                    value = description,
                    onValueChange = { description = it },
                    placeholder = tr("Descripción (opcional)"),
                    singleLine = true,
                )
                Spacer(Modifier.height(16.dp))
                MonoLabel(text = tr("Color"))
                Spacer(Modifier.height(8.dp))
                ColorDots(selected = color, onSelect = { color = it })
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CollectionImage(
                        model = imageUri,
                        icon = Icons.Rounded.QueueMusic,
                        modifier = Modifier.size(56.dp),
                        corner = 16.dp,
                    )
                    Spacer(Modifier.width(12.dp))
                    TextButton(onClick = { picker.launch(arrayOf("image/*")) }) {
                        Text(tr("Elegir imagen"), color = LumiPink)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onCreate(name, description, color, imageUri) }) {
                Text(tr("Crear"), color = LumiPink)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Cancelar"), color = LumiMuted)
            }
        },
    )
}

@Composable
internal fun TagPickerDialog(
    tags: List<TagEntity>,
    count: Int,
    onAssign: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LumiSurface,
        titleContentColor = LumiText,
        textContentColor = LumiMuted,
        title = { Text("${tr("Etiquetar")} $count ${tr("canciones")}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (tags.isEmpty()) {
                    Text(
                        text = tr("Todavía no creaste etiquetas"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LumiMuted,
                    )
                } else {
                    tags.forEach { tag ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onAssign(tag.id) }
                                .padding(horizontal = 8.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(Color(tag.color)),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = tag.name,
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
            TextButton(onClick = onDismiss) {
                Text(tr("Cerrar"), color = LumiMuted)
            }
        },
    )
}

@Composable
internal fun PlaylistPickerDialog(
    playlists: List<PlaylistEntity>,
    count: Int,
    onAddTo: (String) -> Unit,
    onCreateAndAdd: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LumiSurface,
        titleContentColor = LumiText,
        textContentColor = LumiMuted,
        title = { Text("${tr("Añadir")} $count ${tr("canciones")}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (playlists.isEmpty()) {
                    Text(
                        text = tr("Todavía no hay listas"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LumiMuted,
                    )
                } else {
                    playlists.forEach { playlist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onAddTo(playlist.id) }
                                .padding(horizontal = 8.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier
                                    .size(14.dp)
                                    .clip(RoundedCornerShape(4.dp))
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
                Spacer(Modifier.height(14.dp))
                MonoLabel(text = tr("Nueva lista"))
                Spacer(Modifier.height(8.dp))
                LumiDialogField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = tr("Nombre de la lista"),
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = { onCreateAndAdd(newName) },
                    enabled = newName.isNotBlank(),
                ) {
                    Text(
                        text = tr("Crear y añadir"),
                        color = if (newName.isNotBlank()) LumiPink else LumiMutedDim,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Cerrar"), color = LumiMuted)
            }
        },
    )
}

@Composable
internal fun LibraryTrackDetailsDialog(track: Track, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LumiSurface,
        titleContentColor = LumiText,
        textContentColor = LumiMuted,
        title = {
            Text(
                text = track.displayTitle,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                DetailRow(tr("Artista"), track.displayArtist)
                DetailRow(tr("Álbum"), track.album?.takeIf { it.isNotBlank() } ?: "—")
                DetailRow(tr("Duración"), formatDuration(track.durationMs))
                DetailRow(tr("Tamaño"), formatBytes(track.sizeBytes))
                DetailRow(tr("Agregada"), formatPlayDate(track.dateAddedSec * 1000L).ifBlank { "—" })
                DetailRow(tr("Tipo"), if (track.isVideo) tr("Video") else tr("Audio"))
                DetailRow(tr("Archivo"), track.uri)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Cerrar"), color = LumiMuted)
            }
        },
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LumiMutedDim,
            modifier = Modifier.width(86.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = LumiText,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
internal fun LibraryConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LumiSurface,
        titleContentColor = LumiText,
        textContentColor = LumiMuted,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmLabel, color = LumiDanger)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Cancelar"), color = LumiMuted)
            }
        },
    )
}

@Composable
private fun LumiDialogField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    singleLine: Boolean = true,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyMedium,
                color = LumiMutedDim,
            )
        },
        singleLine = singleLine,
        shape = RoundedCornerShape(16.dp),
        textStyle = MaterialTheme.typography.bodyMedium,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = LumiSurfaceHigh.copy(alpha = 0.55f),
            unfocusedContainerColor = LumiSurfaceHigh.copy(alpha = 0.55f),
            disabledContainerColor = LumiSurfaceHigh,
            focusedIndicatorColor = LumiPink.copy(alpha = 0.55f),
            unfocusedIndicatorColor = LumiBorderSoft,
            focusedTextColor = LumiText,
            unfocusedTextColor = LumiText,
            cursorColor = LumiPink,
        ),
    )
}

@Composable
private fun ColorDots(selected: Long, onSelect: (Long) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LibraryColorPresets.chunked(4).forEach { rowColors ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                rowColors.forEach { value ->
                    val isSelected = value == selected
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(value))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) LumiText else Color.White.copy(alpha = 0.25f),
                                shape = CircleShape,
                            )
                            .clickable { onSelect(value) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = null,
                                tint = LumiInk,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
