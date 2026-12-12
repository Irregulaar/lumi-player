package com.lumi.player.ui.screens

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import coil.compose.AsyncImage
import com.lumi.player.data.model.DownloadQualities
import com.lumi.player.data.model.QualityOption
import com.lumi.player.data.model.YtResult
import com.lumi.player.data.model.YtResultType
import com.lumi.player.data.yt.EnginePhase
import com.lumi.player.data.yt.EngineState
import com.lumi.player.ui.i18n.tr
import com.lumi.player.ui.components.EmptyState
import com.lumi.player.ui.components.GlowOrb
import com.lumi.player.ui.components.InlineSpinner
import com.lumi.player.ui.components.LumiCard
import com.lumi.player.ui.components.LumiFilterChip
import com.lumi.player.ui.components.LumiSearchField
import com.lumi.player.ui.components.MonoLabel
import com.lumi.player.ui.components.RoundIconButton
import com.lumi.player.ui.components.ScreenTitle
import com.lumi.player.ui.components.SectionHeader
import com.lumi.player.ui.theme.LumiBorderSoft
import com.lumi.player.ui.theme.LumiInk
import com.lumi.player.ui.theme.LumiMint
import com.lumi.player.ui.theme.LumiMuted
import com.lumi.player.ui.theme.LumiMutedDim
import com.lumi.player.ui.theme.LumiPink
import com.lumi.player.ui.theme.LumiSurface
import com.lumi.player.ui.theme.LumiSurfaceHigh
import com.lumi.player.ui.theme.LumiText
import com.lumi.player.ui.vm.SearchUiState
import com.lumi.player.ui.vm.SearchViewModel
import com.lumi.player.util.formatDuration
import kotlinx.coroutines.flow.distinctUntilChanged
import java.util.Locale

private val suggestedSearches = listOf(
    "lofi chill",
    "rock argentino",
    "AURORA",
    "jazz cafe",
    "cuarteto",
    "electronic",
)

private enum class SearchFilter(val label: String) {
    ALL("Todo"),
    VIDEOS("Videos"),
    PLAYLISTS("Listas"),
}

// Google, TikTok, Facebook e Instagram no se incluyen: sus inicios de sesión y
// barreras de términos de uso impiden consultar esos sitios de forma viable desde la app.
@Composable
private fun SearchFilterTabs(
    selected: SearchFilter,
    onSelect: (SearchFilter) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SearchFilter.values().forEach { filter ->
            LumiFilterChip(
                text = tr(filter.label),
                selected = filter == selected,
                onClick = { onSelect(filter) },
            )
        }
    }
}

private fun formatViews(
    viewCount: Long?,
    viewsLabel: String,
    thousandsLabel: String,
): String {
    val views = viewCount ?: return ""
    if (views < 0L) return ""
    return when {
        views >= 1_000_000_000L -> "${compactViews(views / 1_000_000_000.0)} $thousandsLabel M $viewsLabel"
        views >= 1_000_000L -> "${compactViews(views / 1_000_000.0)}M $viewsLabel"
        views >= 1_000L -> "${compactViews(views / 1_000.0)} $thousandsLabel $viewsLabel"
        else -> "$views $viewsLabel"
    }
}

private fun compactViews(value: Double): String {
    if (value >= 100.0) return value.toInt().toString()
    return String.format(Locale("es", "AR"), "%.1f", value).removeSuffix(",0")
}

private fun shortsInsertionIndex(results: List<YtResult>): Int {
    var videoCount = 0
    for (index in results.indices) {
        if (results[index].type == YtResultType.VIDEO) {
            videoCount++
            if (videoCount == 4) return index + 1
        }
    }
    return results.size
}

private fun resultKey(index: Int, result: YtResult): String =
    "${result.type.name}:${result.videoId}:$index"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    search: SearchUiState,
    engine: EngineState,
    onPrepareEngine: () -> Unit,
    onUpdateEngine: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onClearResults: () -> Unit,
    onDownload: (YtResult, QualityOption) -> Unit,
    onOpenDownloads: () -> Unit = {},
    onClearRecentSearches: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    // La pantalla sigue recibiendo el estado como parámetro; el explorador de listas
    // necesita el ViewModel para dumpFlat + encolado. Se recupera el mismo VM
    // Activity-scoped que crea LumiApp; si no hay owner/aplicación (previews o
    // capturas sin Activity) se degrada a no-op.
    val viewModelOwner = LocalViewModelStoreOwner.current
    val application = LocalContext.current.applicationContext as? Application
    val searchViewModel: SearchViewModel? = remember(viewModelOwner, application) {
        if (viewModelOwner != null && application != null) {
            runCatching {
                ViewModelProvider(
                    viewModelOwner,
                    ViewModelProvider.AndroidViewModelFactory.getInstance(application),
                )[SearchViewModel::class.java]
            }.getOrNull()
        } else {
            null
        }
    }
    var selectedResult by remember { mutableStateOf<YtResult?>(null) }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var selectedFilter by remember { mutableStateOf(SearchFilter.ALL) }
    val context = LocalContext.current
    val listState = rememberLazyListState()

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        pendingAction?.invoke()
        pendingAction = null
    }

    fun withNotifications(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            pendingAction = action
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            action()
        }
    }

    fun startDownload(result: YtResult, option: QualityOption) {
        selectedResult = null
        withNotifications { onDownload(result, option) }
    }

    fun startEntriesDownload(entries: List<YtResult>, option: QualityOption) {
        val vm = searchViewModel ?: return
        if (entries.isEmpty()) return
        withNotifications {
            vm.enqueueEntries(entries, option) { onOpenDownloads() }
        }
    }

    LaunchedEffect(Unit) {
        onPrepareEngine()
    }

    // Las listas se extraen recién al tocar su chip (y quedan cacheadas por
    // consulta). Al terminar una búsqueda se reintenta por si el chip ya estaba activo.
    LaunchedEffect(selectedFilter, search.query, search.isSearching) {
        if (!search.hasSearched || search.isSearching) return@LaunchedEffect
        when (selectedFilter) {
            SearchFilter.PLAYLISTS -> searchViewModel?.ensurePlaylistsTab()
            SearchFilter.ALL, SearchFilter.VIDEOS -> Unit
        }
    }

    // Scroll infinito de videos: al acercarse al final de la lista se pide la
    // siguiente página. Listas queda fuera: cada tab es de una sola página.
    val videoTabsActive = selectedFilter == SearchFilter.ALL || selectedFilter == SearchFilter.VIDEOS
    LaunchedEffect(
        listState,
        videoTabsActive,
        search.isSearching,
        search.loadingMoreVideos,
        search.hasMoreVideos,
        search.results.size,
    ) {
        if (!videoTabsActive) return@LaunchedEffect
        val canLoadMore = search.hasMoreVideos && !search.loadingMoreVideos && !search.isSearching
        snapshotFlow {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible to info.totalItemsCount
        }
            .distinctUntilChanged()
            .collect { (lastVisible, total) ->
                if (canLoadMore && total > 0 && lastVisible >= total - 4) {
                    searchViewModel?.loadMoreVideos()
                }
            }
    }

    val browsingPlaylist = search.browsingPlaylist
    if (browsingPlaylist != null) {
        BackHandler { searchViewModel?.closePlaylist() }
        PlaylistBrowser(
            playlist = browsingPlaylist,
            entries = search.playlistEntries,
            loading = search.playlistLoading,
            error = search.playlistError,
            notice = search.error,
            onBack = { searchViewModel?.closePlaylist() },
            onRetry = { searchViewModel?.retryPlaylist() },
            onDownloadEntries = { entries, option -> startEntriesDownload(entries, option) },
            modifier = modifier,
        )
        return
    }

    // Tabs estrictas: "Todo" y "Videos" comparten la búsqueda de videos (con el
    // carrusel de shorts), y listas viven solo en su propio chip. Nunca
    // se mezclan tipos entre vistas.
    val allResults = search.results
        .filter { it.videoId.isNotBlank() }
        .distinctBy { it.type to it.videoId }
    val primaryResults = allResults.filter { it.type != YtResultType.SHORT }
    val shortResults = allResults.filter { it.type == YtResultType.SHORT }
    val shortsIndex = shortsInsertionIndex(primaryResults)
    val filteredResults = when (selectedFilter) {
        SearchFilter.ALL -> allResults
        SearchFilter.VIDEOS -> allResults.filter { it.type == YtResultType.VIDEO }
        SearchFilter.PLAYLISTS -> search.tabPlaylists
    }
    val tabLoading = when (selectedFilter) {
        SearchFilter.PLAYLISTS -> search.loadingPlaylists
        SearchFilter.ALL, SearchFilter.VIDEOS -> false
    } && filteredResults.isEmpty()
    // El estado vacío global solo aplica cuando la vista actual no tiene nada
    // propio que mostrar; en listas, tras una búsqueda mandan sus propios
    // estados de carga / "Sin listas".
    val viewIsEmpty = allResults.isEmpty() && !tabLoading && when (selectedFilter) {
        SearchFilter.ALL, SearchFilter.VIDEOS -> true
        SearchFilter.PLAYLISTS -> !search.hasSearched
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 30.dp),
    ) {
        item {
            ScreenTitle(
                eyebrow = "YouTube",
                title = tr("Buscar y descargar"),
                subtitle = tr("Audio MP3 o video MP4, directo a tu biblioteca."),
                actions = {
                    RoundIconButton(
                        icon = Icons.Rounded.Download,
                        contentDescription = tr("Descargas"),
                        onClick = onOpenDownloads,
                        tint = LumiPink,
                        background = LumiPink.copy(alpha = 0.13f),
                    )
                    if (engine.phase == EnginePhase.READY) {
                        Spacer(Modifier.width(8.dp))
                        RoundIconButton(
                            icon = Icons.Rounded.SystemUpdateAlt,
                            contentDescription = tr("Actualizar motor"),
                            onClick = onUpdateEngine,
                            tint = LumiPink,
                            background = LumiPink.copy(alpha = 0.13f),
                        )
                    }
                },
            )
            Spacer(Modifier.height(18.dp))
            LumiSearchField(
                value = search.query,
                onValueChange = onQueryChange,
                placeholder = tr("Buscá una canción, artista o video"),
                onSearch = onSearch,
                trailingIcon = if (search.query.isBlank()) Icons.Rounded.Search else Icons.Rounded.Close,
                onTrailingClick = {
                    if (search.query.isBlank()) onSearch() else {
                        onQueryChange("")
                        onClearResults()
                    }
                },
            )
            Spacer(Modifier.height(10.dp))
            SearchFilterTabs(
                selected = selectedFilter,
                onSelect = { selectedFilter = it },
            )
            Spacer(Modifier.height(12.dp))
            LegalNote()
            Spacer(Modifier.height(12.dp))
            EngineCard(
                engine = engine,
                onPrepare = onPrepareEngine,
                onUpdate = onUpdateEngine,
            )
            if (search.error != null) {
                Spacer(Modifier.height(12.dp))
                SearchErrorCard(search.error, onRetry = onSearch)
            }
            if (search.isSearching) {
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InlineSpinner()
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = tr("Buscando en YouTube…"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LumiMuted,
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
        }

        if (viewIsEmpty) {
            if (!search.isSearching) {
                item {
                    if (search.hasSearched) {
                        EmptyState(
                            icon = Icons.Rounded.Search,
                            title = tr("Sin resultados"),
                            text = tr("Probá con otras palabras o revisá tu conexión."),
                        )
                    } else {
                        SearchLanding(
                            recentSearches = search.recentSearches,
                            onClearRecentSearches = onClearRecentSearches,
                            onSuggestion = { suggestion ->
                                onQueryChange(suggestion)
                                onSearch()
                            },
                            onSearch = {
                                if (search.query.isBlank()) {
                                    onQueryChange("lofi chill")
                                }
                                onSearch()
                            },
                        )
                    }
                }
            }
        } else {
            item {
                MonoLabel(text = tr("Resultados") + " · ${filteredResults.size}")
                Spacer(Modifier.height(4.dp))
            }

            if (tabLoading) {
                item {
                    TabLoadingRow(label = tr("Cargando lista…"))
                }
            } else if (selectedFilter != SearchFilter.ALL && filteredResults.isEmpty()) {
                item {
                    EmptyState(
                        icon = when (selectedFilter) {
                            SearchFilter.VIDEOS -> Icons.Rounded.SmartDisplay
                            SearchFilter.PLAYLISTS -> Icons.Rounded.List
                            SearchFilter.ALL -> Icons.Rounded.Search
                        },
                        title = when (selectedFilter) {
                            SearchFilter.VIDEOS -> tr("Sin videos")
                            SearchFilter.PLAYLISTS -> tr("Sin listas")
                            SearchFilter.ALL -> tr("Sin resultados")
                        },
                        text = tr("No aparecen resultados de este tipo en la búsqueda actual."),
                    )
                }
            } else if (selectedFilter == SearchFilter.ALL) {
                itemsIndexed(
                    primaryResults.take(shortsIndex),
                    key = ::resultKey,
                ) { _, result ->
                    SearchResultItem(
                        result = result,
                        onOpenVideo = { selectedResult = result },
                        onOpenPlaylist = { searchViewModel?.openPlaylist(result) },
                    )
                }
                if (shortResults.isNotEmpty()) {
                    item {
                        ShortsSection(
                            results = shortResults,
                            onOpen = { selectedResult = it },
                        )
                    }
                }
                itemsIndexed(
                    primaryResults.drop(shortsIndex),
                    key = ::resultKey,
                ) { _, result ->
                    SearchResultItem(
                        result = result,
                        onOpenVideo = { selectedResult = result },
                        onOpenPlaylist = { searchViewModel?.openPlaylist(result) },
                    )
                }
            } else {
                itemsIndexed(filteredResults, key = ::resultKey) { _, result ->
                    SearchResultItem(
                        result = result,
                        onOpenVideo = { selectedResult = result },
                        onOpenPlaylist = { searchViewModel?.openPlaylist(result) },
                    )
                }
            }
            // Pie de paginación: solo en las vistas de videos.
            if (videoTabsActive && search.loadingMoreVideos) {
                item(key = "loading-more") {
                    TabLoadingRow(label = tr("Cargando videos…"))
                }
            }
        }
    }

    val result = selectedResult
    if (result != null) {
        ModalBottomSheet(
            onDismissRequest = { selectedResult = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = com.lumi.player.ui.theme.LumiSurface,
            contentColor = LumiText,
            dragHandle = null,
        ) {
            QualitySheet(
                result = result,
                onDismiss = { selectedResult = null },
                onSelect = { option ->
                    startDownload(result, option)
                },
            )
        }
    }
}

@Composable
private fun LegalNote() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.Rounded.Lock,
            contentDescription = null,
            tint = LumiMutedDim,
            modifier = Modifier.size(12.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = tr("Descargá solo contenido propio o con permiso. YouTube tiene sus propios términos."),
            style = MaterialTheme.typography.labelSmall,
            color = LumiMutedDim,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun EngineCard(
    engine: EngineState,
    onPrepare: () -> Unit,
    onUpdate: () -> Unit,
) {
    LumiCard(contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val color = when (engine.phase) {
                EnginePhase.READY -> LumiMint
                EnginePhase.ERROR -> LumiPink
                else -> LumiMutedDim
            }
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = when (engine.phase) {
                        EnginePhase.IDLE -> tr("Motor de descargas")
                        EnginePhase.PREPARING -> tr("Preparando motor…")
                        EnginePhase.UPDATING -> tr("Actualizando yt-dlp…")
                        EnginePhase.READY -> tr("Motor listo")
                        EnginePhase.ERROR -> tr("El motor necesita atención")
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = LumiText,
                )
                Text(
                    text = engine.version?.let { "yt-dlp $it" }
                        ?: (engine.message ?: tr("Se prepara solo la primera vez.")),
                    style = MaterialTheme.typography.labelSmall,
                    color = LumiMutedDim,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            when (engine.phase) {
                EnginePhase.PREPARING, EnginePhase.UPDATING -> InlineSpinner(Modifier.padding(8.dp))
                EnginePhase.ERROR -> Text(
                    text = tr("Reintentar"),
                    style = MaterialTheme.typography.labelMedium,
                    color = LumiPink,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onPrepare)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                )
                EnginePhase.READY -> IconButton(onClick = onUpdate, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Rounded.SystemUpdateAlt,
                        contentDescription = tr("Actualizar motor"),
                        tint = LumiMuted,
                        modifier = Modifier.size(18.dp),
                    )
                }
                EnginePhase.IDLE -> Text(
                    text = tr("Preparar"),
                    style = MaterialTheme.typography.labelMedium,
                    color = LumiPink,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onPrepare)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                )
            }
        }
        if (engine.phase == EnginePhase.ERROR && engine.message != null) {
            Spacer(Modifier.height(8.dp))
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

@Composable
private fun SearchErrorCard(message: String, onRetry: () -> Unit) {
    LumiCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.Search,
                contentDescription = null,
                tint = LumiPink,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = LumiMuted,
                modifier = Modifier.weight(1f),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = tr("Reintentar"),
                style = MaterialTheme.typography.labelMedium,
                color = LumiPink,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onRetry)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun TabLoadingRow(label: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 20.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InlineSpinner()
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = LumiMuted,
        )
    }
}

@Composable
private fun SearchLanding(
    recentSearches: List<String>,
    onClearRecentSearches: () -> Unit,
    onSuggestion: (String) -> Unit,
    onSearch: () -> Unit,
) {
    LumiCard(glow = true, contentPadding = PaddingValues(0.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            GlowOrb(
                icon = Icons.Rounded.Search,
                contentDescription = tr("Buscar"),
                onClick = onSearch,
                size = 78.dp,
            )
            Text(
                text = tr("¿Qué querés escuchar?"),
                style = MaterialTheme.typography.headlineMedium,
                color = LumiText,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = tr("Buscá en YouTube y elegí audio o video."),
                style = MaterialTheme.typography.bodySmall,
                color = LumiMuted,
            )
            Spacer(Modifier.height(16.dp))
            if (recentSearches.isNotEmpty()) {
                SectionHeader(
                    label = tr("Recientes"),
                    actionText = tr("Borrar"),
                    onAction = onClearRecentSearches,
                    modifier = Modifier.padding(horizontal = 18.dp),
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    recentSearches.forEach { query ->
                        RecentSearchChip(
                            query = query,
                            onClick = { onSuggestion(query) },
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                suggestedSearches.forEach { suggestion ->
                    LumiFilterChip(
                        text = suggestion,
                        selected = false,
                        onClick = { onSuggestion(suggestion) },
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentSearchChip(
    query: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(LumiSurfaceHigh.copy(alpha = 0.55f))
            .border(1.dp, LumiBorderSoft, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Rounded.History,
            contentDescription = null,
            tint = LumiMutedDim,
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = query,
            style = MaterialTheme.typography.labelMedium,
            color = LumiMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 180.dp),
        )
    }
}

@Composable
private fun SearchResultItem(
    result: YtResult,
    onOpenVideo: () -> Unit,
    onOpenPlaylist: () -> Unit,
) {
    when (result.type) {
        YtResultType.PLAYLIST -> PlaylistResultRow(
            result = result,
            onOpenPlaylist = onOpenPlaylist,
        )
        // Los canales ya no se buscan ni se muestran: el nodo existe porque el
        // parser conserva el tipo, pero este `when` debe seguir siendo exhaustivo.
        YtResultType.CHANNEL -> Unit
        YtResultType.VIDEO, YtResultType.SHORT -> SearchResultRow(
            result = result,
            onOpen = onOpenVideo,
        )
    }
}

@Composable
private fun SearchResultRow(
    result: YtResult,
    onOpen: () -> Unit,
) {
    val duration = result.durationSec.takeIf { it > 0L }?.let {
        formatDuration(it * 1000L)
    }
    val views = formatViews(
        result.viewCount,
        viewsLabel = tr("visualizaciones"),
        thousandsLabel = tr("mil"),
    ).takeIf { it.isNotBlank() }
    val meta = listOfNotNull(duration, views).joinToString(tr(" · "))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(124.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(14.dp))
                .background(LumiSurfaceHigh),
        ) {
            Icon(
                Icons.Rounded.SmartDisplay,
                contentDescription = null,
                tint = LumiMutedDim,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(24.dp),
            )
            AsyncImage(
                model = result.thumbnailUrl?.takeIf { it.isNotBlank() },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (result.durationSec > 0) {
                Text(
                    text = formatDuration(result.durationSec * 1000L),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                    color = LumiText,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .clip(CircleShape)
                        .background(LumiInk.copy(alpha = 0.8f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = result.title,
                style = MaterialTheme.typography.titleSmall,
                color = LumiText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = result.uploader,
                style = MaterialTheme.typography.labelSmall,
                color = LumiMutedDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (meta.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = LumiMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(LumiPink.copy(alpha = 0.13f))
                .clickable(onClick = onOpen),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.Download,
                contentDescription = tr("Descargar"),
                tint = LumiPink,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
private fun ShortsSection(
    results: List<YtResult>,
    onOpen: (YtResult) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 10.dp),
    ) {
        SectionHeader(
            label = tr("Shorts") + " · ${results.size}",
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Spacer(Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(results, key = { index, result -> "short:${result.videoId}:$index" }) { _, result ->
                ShortResultCard(
                    result = result,
                    onOpen = { onOpen(result) },
                )
            }
        }
    }
}

@Composable
private fun ShortResultCard(
    result: YtResult,
    onOpen: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(110.dp)
            .height(160.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(LumiSurfaceHigh.copy(alpha = 0.48f))
            .clickable(onClick = onOpen),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp)
                .background(LumiSurfaceHigh),
        ) {
            Icon(
                Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = LumiMutedDim,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(28.dp),
            )
            AsyncImage(
                model = result.thumbnailUrl?.takeIf { it.isNotBlank() },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(LumiInk.copy(alpha = 0.82f))
                    .clickable(onClick = onOpen),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Download,
                    contentDescription = tr("Descargar short"),
                    tint = LumiPink,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        Text(
            text = result.title,
            style = MaterialTheme.typography.labelSmall,
            color = LumiText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun PlaylistResultRow(
    result: YtResult,
    onOpenPlaylist: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(LumiSurfaceHigh.copy(alpha = 0.34f))
            .clickable(onClick = onOpenPlaylist)
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(13.dp))
                    .background(LumiSurfaceHigh),
            ) {
                Icon(
                    Icons.Rounded.List,
                    contentDescription = null,
                    tint = LumiMutedDim,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(22.dp),
                )
                AsyncImage(
                    model = result.thumbnailUrl?.takeIf { it.isNotBlank() },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(LumiInk.copy(alpha = 0.82f))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                ) {
                    Icon(
                        Icons.Rounded.List,
                        contentDescription = null,
                        tint = LumiText,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = result.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = LumiText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = result.uploader,
                    style = MaterialTheme.typography.labelSmall,
                    color = LumiMutedDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val videoCount = result.viewCount?.takeIf { it > 0L }
                if (videoCount != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "$videoCount ${tr("videos")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = LumiMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = tr("Ver lista"),
            style = MaterialTheme.typography.labelMedium,
            color = LumiInk,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(13.dp))
                .background(LumiPink)
                .clickable(onClick = onOpenPlaylist)
                .padding(horizontal = 8.dp, vertical = 11.dp),
        )
    }
}

@Composable
private fun QualitySheet(
    result: YtResult,
    onDismiss: () -> Unit,
    onSelect: (QualityOption) -> Unit,
    downloadLabel: String = tr("Descargar"),
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(88.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(LumiSurfaceHigh),
            ) {
                AsyncImage(
                    model = result.thumbnailUrl?.takeIf { it.isNotBlank() },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                MonoLabel(text = downloadLabel, color = LumiPink)
                Text(
                    text = result.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = LumiText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = result.uploader,
                    style = MaterialTheme.typography.labelSmall,
                    color = LumiMutedDim,
                    maxLines = 1,
                )
            }
            RoundIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = tr("Cerrar"),
                onClick = onDismiss,
            )
        }
        Spacer(Modifier.height(18.dp))
        DownloadQualities.options.forEach { option ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(LumiSurfaceHigh.copy(alpha = 0.42f))
                    .clickable { onSelect(option) }
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(LumiPink.copy(alpha = 0.13f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (option.iconHint == "audio") Icons.Rounded.Download else Icons.Rounded.SmartDisplay,
                        contentDescription = null,
                        tint = LumiPink,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = option.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = LumiText,
                    )
                    Text(
                        text = option.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = LumiMutedDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    Icons.Rounded.Download,
                    contentDescription = null,
                    tint = LumiMuted,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.height(4.dp))
        LegalNote()
        Spacer(Modifier.height(10.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaylistBrowser(
    playlist: YtResult,
    entries: List<YtResult>,
    loading: Boolean,
    error: String?,
    notice: String? = null,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onDownloadEntries: (List<YtResult>, QualityOption) -> Unit,
    modifier: Modifier = Modifier,
) {
    // La selección vive solo mientras se explora la lista: al volver se descarta.
    var selectedIds by remember(playlist.videoId) { mutableStateOf<Set<String>>(emptySet()) }
    var optionTargets by remember { mutableStateOf<List<YtResult>?>(null) }
    val selectedEntries = entries.filter { it.videoId in selectedIds }
    val allSelected = entries.isNotEmpty() && selectedEntries.size == entries.size
    val countLabel = entries.size.takeIf { it > 0 }
        ?: playlist.viewCount?.toInt()?.takeIf { it > 0 }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundIconButton(
                icon = Icons.Rounded.ArrowBack,
                contentDescription = tr("Volver"),
                onClick = onBack,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                MonoLabel(text = tr("Lista"), color = LumiPink)
                Text(
                    text = playlist.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = LumiText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(112.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(LumiSurfaceHigh),
            ) {
                Icon(
                    Icons.Rounded.List,
                    contentDescription = null,
                    tint = LumiMutedDim,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(24.dp),
                )
                AsyncImage(
                    model = playlist.thumbnailUrl?.takeIf { it.isNotBlank() },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = playlist.uploader,
                    style = MaterialTheme.typography.labelSmall,
                    color = LumiMutedDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = when {
                        loading -> tr("Cargando lista…")
                        countLabel != null -> "$countLabel ${tr("videos")}"
                        else -> tr("Lista de reproducción")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = LumiMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        when {
            loading -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InlineSpinner()
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = tr("Cargando videos…"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LumiMuted,
                    )
                }
                Spacer(Modifier.weight(1f))
            }

            error != null -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    SearchErrorCard(message = error, onRetry = onRetry)
                }
            }

            entries.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyState(
                        icon = Icons.Rounded.List,
                        title = tr("Lista vacía"),
                        text = tr("No encontramos videos disponibles en esta lista."),
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 4.dp,
                        bottom = 12.dp,
                    ),
                ) {
                    itemsIndexed(entries, key = { index, entry -> "${entry.videoId}:$index" }) { _, entry ->
                        PlaylistEntryRow(
                            result = entry,
                            selected = entry.videoId in selectedIds,
                            onToggle = {
                                selectedIds = if (entry.videoId in selectedIds) {
                                    selectedIds - entry.videoId
                                } else {
                                    selectedIds + entry.videoId
                                }
                            },
                        )
                    }
                }
            }
        }
        if (!loading && entries.isNotEmpty() && notice != null) {
            Text(
                text = notice,
                style = MaterialTheme.typography.labelSmall,
                color = LumiPink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            )
        }
        if (!loading && entries.isNotEmpty()) {
            PlaylistBottomBar(
                allSelected = allSelected,
                selectedCount = selectedEntries.size,
                onToggleAll = {
                    selectedIds = if (allSelected) {
                        emptySet()
                    } else {
                        entries.map { it.videoId }.toSet()
                    }
                },
                onDownloadSelected = {
                    if (selectedEntries.isNotEmpty()) optionTargets = selectedEntries
                },
                onDownloadAll = {
                    selectedIds = entries.map { it.videoId }.toSet()
                    optionTargets = entries
                },
            )
        }
    }

    // Reutiliza el selector de calidad de las descargas individuales: la primera
    // entrada sirve de encabezado y la opción elegida se aplica a toda la selección.
    val targets = optionTargets
    if (targets != null && targets.isNotEmpty()) {
        ModalBottomSheet(
            onDismissRequest = { optionTargets = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LumiSurface,
            contentColor = LumiText,
            dragHandle = null,
        ) {
            QualitySheet(
                result = targets.first(),
                downloadLabel = if (targets.size > 1) {
                    tr("Descargar") + " · ${targets.size}"
                } else {
                    tr("Descargar")
                },
                onDismiss = { optionTargets = null },
                onSelect = { option ->
                    optionTargets = null
                    selectedIds = emptySet()
                    onDownloadEntries(targets, option)
                },
            )
        }
    }
}

@Composable
private fun PlaylistBottomBar(
    allSelected: Boolean,
    selectedCount: Int,
    onToggleAll: () -> Unit,
    onDownloadSelected: () -> Unit,
    onDownloadAll: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(LumiSurfaceHigh.copy(alpha = 0.35f))
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = tr(if (allSelected) "Deseleccionar todo" else "Seleccionar todo"),
                style = MaterialTheme.typography.labelMedium,
                color = LumiMuted,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onToggleAll)
                    .padding(vertical = 6.dp),
            )
            Text(
                text = tr("Descargar todo"),
                style = MaterialTheme.typography.labelMedium,
                color = LumiPink,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onDownloadAll)
                    .padding(vertical = 6.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        val enabled = selectedCount > 0
        Text(
            text = tr("Descargar seleccionados") + " ($selectedCount)",
            style = MaterialTheme.typography.titleSmall,
            color = if (enabled) LumiInk else LumiMutedDim,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(if (enabled) LumiPink else LumiSurfaceHigh)
                .clickable(enabled = enabled, onClick = onDownloadSelected)
                .padding(vertical = 14.dp),
        )
    }
}

@Composable
private fun PlaylistEntryRow(
    result: YtResult,
    selected: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onToggle)
            .padding(vertical = 6.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(86.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(11.dp))
                .background(LumiSurfaceHigh),
        ) {
            AsyncImage(
                model = result.thumbnailUrl?.takeIf { it.isNotBlank() },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (result.durationSec > 0) {
                Text(
                    text = formatDuration(result.durationSec * 1000L),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                    color = LumiText,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(LumiInk.copy(alpha = 0.8f))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = result.title,
                style = MaterialTheme.typography.titleSmall,
                color = LumiText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val uploader = result.uploader.takeIf { it.isNotBlank() && it != "YouTube" }
            val duration = result.durationSec.takeIf { it > 0L }?.let {
                formatDuration(it * 1000L)
            }
            val meta = listOfNotNull(uploader, duration).joinToString(tr(" · "))
            if (meta.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = LumiMutedDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(if (selected) LumiPink else LumiSurfaceHigh.copy(alpha = 0.5f))
                .border(1.dp, if (selected) LumiPink else LumiBorderSoft, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = LumiInk,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}
