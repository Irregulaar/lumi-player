package com.lumi.player.ui.vm

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.player.LumiApplication
import com.lumi.player.data.model.DownloadKind
import com.lumi.player.data.model.DownloadQualities
import com.lumi.player.data.model.DownloadRequest
import com.lumi.player.data.model.QualityOption
import com.lumi.player.data.model.YtResult
import com.lumi.player.data.model.YtResultType
import com.lumi.player.data.yt.YoutubeEngine
import com.lumi.player.data.yt.YoutubeSearchParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.net.URLEncoder

private const val RECENT_SEARCHES_PREFS = "lumi_recent_searches"
private const val RECENT_SEARCHES_KEY = "list"
private const val MAX_RECENT_SEARCHES = 8

// Paginación de videos: yt-dlp consulta "ytsearch<N>:<query>", así que cada
// "página" implica pedir un set más grande y quedarse con lo nuevo.
private const val INITIAL_VIDEO_COUNT = 14
private const val VIDEO_PAGE_STEP = 15
private const val MAX_VIDEO_COUNT = 150

// Códigos protobuf (base64) del parámetro "sp" de youtube.com/results.
// EgIQAw== -> tipo 3 (listas).
private const val PLAYLIST_SEARCH_SP = "EgIQAw%3D%3D"

data class SearchUiState(
    val query: String = "",
    val results: List<YtResult> = emptyList(),
    val isSearching: Boolean = false,
    // Scroll infinito de videos: hasMoreVideos indica si vale la pena pedir más
    // y loadingMoreVideos evita disparos repetidos mientras corre el fetch.
    val loadingMoreVideos: Boolean = false,
    val hasMoreVideos: Boolean = false,
    val error: String? = null,
    val hasSearched: Boolean = false,
    val recentSearches: List<String> = emptyList(),
    // Pestañas perezosas: las listas se extraen solo al tocar su chip.
    val tabPlaylists: List<YtResult> = emptyList(),
    val loadingPlaylists: Boolean = false,
    // Consulta a la que pertenece la pestaña cacheada ("" = sin cache).
    val loadedQuery: String = "",
    val playlistsLoaded: Boolean = false,
    // Explorador de listas: browsingPlaylist != null abre la vista de detalle.
    val browsingPlaylist: YtResult? = null,
    val playlistEntries: List<YtResult> = emptyList(),
    val playlistLoading: Boolean = false,
    val playlistError: String? = null,
)

class SearchViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as LumiApplication
    private val context = application.applicationContext
    private val recentSearchesPreferences =
        context.getSharedPreferences(RECENT_SEARCHES_PREFS, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    // Generación de búsqueda: descarta extracciones de pestañas que quedaron
    // en vuelo cuando el user disparó una búsqueda nueva.
    private var tabsGeneration = 0

    // Cantidad de resultados de video pedidos a yt-dlp en la consulta actual.
    // Se reinicia en cada [search] y crece de a VIDEO_PAGE_STEP al paginar.
    private var requestedVideoCount = INITIAL_VIDEO_COUNT

    val engine = YoutubeEngine.state

    init {
        _state.update { it.copy(recentSearches = loadRecentSearches()) }
    }

    private fun loadRecentSearches(): List<String> {
        val stored = recentSearchesPreferences.getString(RECENT_SEARCHES_KEY, null)
            ?: return emptyList()
        return runCatching {
            val json = JSONArray(stored)
            val searches = mutableListOf<String>()
            for (index in 0 until json.length()) {
                val query = json.optString(index).trim()
                if (query.isNotEmpty() && searches.none { it.equals(query, ignoreCase = true) }) {
                    searches += query
                }
            }
            searches.take(MAX_RECENT_SEARCHES)
        }.getOrDefault(emptyList())
    }

    private fun persistRecentSearches(searches: List<String>) {
        val json = JSONArray()
        searches.forEach { json.put(it) }
        recentSearchesPreferences.edit()
            .putString(RECENT_SEARCHES_KEY, json.toString())
            .apply()
    }

    fun prepareEngine() {
        viewModelScope.launch {
            YoutubeEngine.ensureReady(context)
        }
    }

    fun setQuery(query: String) {
        _state.update { it.copy(query = query) }
    }

    fun search() {
        val query = _state.value.query.trim()
        if (query.isEmpty() || _state.value.isSearching) return
        if (engine.value.isBusy) {
            _state.update {
                it.copy(error = "Esperá a que termine el motor y volvé a intentar.")
            }
            return
        }
        // Búsqueda nueva: invalida las listas cacheadas de la consulta anterior.
        tabsGeneration++
        // Y reinicia la paginación de videos: el primer set es el de siempre.
        requestedVideoCount = INITIAL_VIDEO_COUNT
        _state.update {
            it.copy(
                tabPlaylists = emptyList(),
                loadingPlaylists = false,
                loadingMoreVideos = false,
                hasMoreVideos = false,
                playlistsLoaded = false,
                loadedQuery = "",
            )
        }
        viewModelScope.launch {
            _state.update { it.copy(isSearching = true, error = null, hasSearched = true) }
            val videoOutcome = YoutubeEngine.search(context, query, requestedVideoCount)
            // ytsearch solo devuelve videos. Las listas viven en una pestaña
            // aparte de youtube.com/results y ahora se extraen al tocar su chip
            // (ensurePlaylistsTab), no en cada búsqueda.
            val items = videoOutcome.getOrNull().orEmpty()
                .filter { it.type == YtResultType.VIDEO || it.type == YtResultType.SHORT }
                .filter { it.videoId.isNotBlank() }
                .distinctBy { it.type to it.videoId }

            if (items.isEmpty()) {
                val message = videoOutcome.exceptionOrNull()?.let {
                    YoutubeEngine.cleanError(it.message).ifBlank {
                        "No se pudo buscar. Revisá tu conexión."
                    }
                } ?: "No encontramos resultados para esa búsqueda."
                _state.update {
                    it.copy(isSearching = false, error = message, hasMoreVideos = false)
                }
                return@launch
            }

            val updatedRecentSearches = (listOf(query) + _state.value.recentSearches.filterNot {
                it.equals(query, ignoreCase = true)
            }).take(MAX_RECENT_SEARCHES)
            persistRecentSearches(updatedRecentSearches)
            _state.update {
                it.copy(
                    results = items,
                    isSearching = false,
                    error = null,
                    recentSearches = updatedRecentSearches,
                    loadingMoreVideos = false,
                    // Si yt-dlp devolvió menos de lo pedido ya no hay más páginas.
                    hasMoreVideos = items.size >= requestedVideoCount &&
                        requestedVideoCount < MAX_VIDEO_COUNT,
                )
            }
        }
    }

    /**
     * Pide el siguiente bloque de videos para la consulta actual (scroll infinito).
     * yt-dlp no pagina búsquedas: se vuelve a correr "ytsearch<N>" con un N más
     * grande y se agregan solo los resultados que todavía no estaban.
     */
    fun loadMoreVideos() {
        val snapshot = _state.value
        val query = snapshot.query.trim()
        if (query.isEmpty() || !snapshot.hasSearched) return
        if (snapshot.isSearching || snapshot.loadingMoreVideos) return
        if (!snapshot.hasMoreVideos) return
        // Motor ocupado (preparando/actualizando): no se quema la página, se
        // reintenta en el próximo scroll.
        if (engine.value.isBusy) return

        val newTotal = minOf(requestedVideoCount + VIDEO_PAGE_STEP, MAX_VIDEO_COUNT)
        if (newTotal <= requestedVideoCount) {
            _state.update { it.copy(hasMoreVideos = false) }
            return
        }
        val generation = tabsGeneration
        _state.update { it.copy(loadingMoreVideos = true) }
        viewModelScope.launch {
            val outcome = YoutubeEngine.search(context, query, newTotal)
            // Una búsqueda nueva o un clear descartan esta página en vuelo.
            if (generation != tabsGeneration) return@launch
            val current = _state.value
            if (current.query.trim() != query || current.isSearching) {
                _state.update { it.copy(loadingMoreVideos = false) }
                return@launch
            }
            val fetched = outcome.getOrNull().orEmpty()
                .filter { it.type == YtResultType.VIDEO || it.type == YtResultType.SHORT }
                .filter { it.videoId.isNotBlank() }
                .distinctBy { it.type to it.videoId }
            if (fetched.isEmpty()) {
                // Fallo: se corta el scroll infinito en silencio y queda la lista actual.
                _state.update { it.copy(loadingMoreVideos = false, hasMoreVideos = false) }
                return@launch
            }
            // distinctBy conserva la primera aparición: el orden existente manda.
            val merged = (current.results + fetched).distinctBy { it.type to it.videoId }
            val grew = merged.size > current.results.size
            if (fetched.size < newTotal || !grew) {
                _state.update {
                    it.copy(
                        loadingMoreVideos = false,
                        hasMoreVideos = false,
                        results = merged,
                    )
                }
            } else {
                requestedVideoCount = newTotal
                _state.update {
                    it.copy(
                        loadingMoreVideos = false,
                        hasMoreVideos = newTotal < MAX_VIDEO_COUNT,
                        results = merged,
                    )
                }
            }
        }
    }

    /**
     * Carga las listas de la búsqueda actual solo cuando el user toca el chip.
     * Se cachea por consulta: alternar chips no vuelve a correr yt-dlp; una
     * búsqueda nueva limpia el cache desde [search].
     */
    fun ensurePlaylistsTab() {
        val snapshot = _state.value
        val query = snapshot.query.trim()
        if (query.isEmpty() || snapshot.loadingPlaylists) return
        if (snapshot.loadedQuery == query && snapshot.playlistsLoaded) return
        val generation = tabsGeneration
        val freshQuery = snapshot.loadedQuery != query
        _state.update {
            it.copy(
                loadingPlaylists = true,
                // Si la consulta cambió, lo cacheado de la anterior ya no sirve.
                tabPlaylists = if (freshQuery) emptyList() else it.tabPlaylists,
                playlistsLoaded = if (freshQuery) false else it.playlistsLoaded,
                loadedQuery = query,
            )
        }
        viewModelScope.launch {
            val outcome = fetchTab(query, PLAYLIST_SEARCH_SP, YtResultType.PLAYLIST)
            if (generation != tabsGeneration) return@launch
            _state.update {
                if (it.query.trim() != query) {
                    it.copy(loadingPlaylists = false)
                } else {
                    it.copy(
                        loadingPlaylists = false,
                        tabPlaylists = outcome.getOrDefault(emptyList()),
                        // Un fallo deja la lista vacía y reintentable (chip de nuevo).
                        playlistsLoaded = outcome.isSuccess,
                        loadedQuery = query,
                    )
                }
            }
        }
    }

    private suspend fun fetchTab(
        query: String,
        sp: String,
        type: YtResultType,
    ): Result<List<YtResult>> {
        val encodedQuery = runCatching { URLEncoder.encode(query, "UTF-8") }.getOrElse {
            return Result.failure(it)
        }
        val url = "https://www.youtube.com/results?search_query=$encodedQuery&sp=$sp"
        val rawJson = YoutubeEngine.dumpFlat(context, url).getOrElse {
            return Result.failure(it)
        }
        val items = YoutubeSearchParser.parse(rawJson)
            .filter { it.type == type && it.videoId.isNotBlank() }
            .distinctBy { it.type to it.videoId }
        return Result.success(items)
    }

    fun retrySearch() = search()

    fun updateEngine() {
        viewModelScope.launch {
            YoutubeEngine.update(context)
        }
    }

    fun clearResults() {
        // Se descarta también el cache de pestañas y cualquier extracción en vuelo.
        tabsGeneration++
        requestedVideoCount = INITIAL_VIDEO_COUNT
        _state.update {
            it.copy(
                results = emptyList(),
                error = null,
                hasSearched = false,
                loadingMoreVideos = false,
                hasMoreVideos = false,
                tabPlaylists = emptyList(),
                loadingPlaylists = false,
                playlistsLoaded = false,
                loadedQuery = "",
            )
        }
    }

    fun clearRecentSearches() {
        recentSearchesPreferences.edit().remove(RECENT_SEARCHES_KEY).apply()
        _state.update { it.copy(recentSearches = emptyList()) }
    }

    fun enqueue(result: YtResult, option: QualityOption, onQueued: () -> Unit = {}) {
        if (result.type == YtResultType.PLAYLIST) {
            enqueuePlaylist(result.url, onQueued)
            return
        }
        viewModelScope.launch {
            val success = runCatching {
                app.container.downloads.enqueue(
                    DownloadRequest(
                        videoId = result.videoId,
                        title = result.title,
                        uploader = result.uploader,
                        durationSec = result.durationSec,
                        thumbnailUrl = result.thumbnailUrl,
                        kind = option.kind,
                        quality = option.quality,
                    ),
                )
            }.isSuccess
            if (success) {
                onQueued()
            } else {
                _state.update {
                    it.copy(error = "No se pudo iniciar la descarga. Intentá de nuevo.")
                }
            }
        }
    }

    fun enqueuePlaylist(url: String, onQueued: () -> Unit) {
        viewModelScope.launch {
            val dumped = YoutubeEngine.dumpFlat(context, url)
            val rawJson = dumped.getOrElse { error ->
                _state.update {
                    it.copy(
                        error = YoutubeEngine.cleanError(error.message).ifBlank {
                            "No se pudo abrir la lista. Intentá de nuevo."
                        },
                    )
                }
                return@launch
            }
            val entries = YoutubeSearchParser.parse(rawJson).filter {
                it.type == YtResultType.VIDEO || it.type == YtResultType.SHORT
            }
            if (entries.isEmpty()) {
                _state.update { it.copy(error = "La lista no tiene videos disponibles para descargar.") }
                return@launch
            }

            var queued = 0
            for (entry in entries) {
                val success = runCatching {
                    app.container.downloads.enqueue(
                        DownloadRequest(
                            videoId = entry.videoId,
                            title = entry.title,
                            uploader = entry.uploader,
                            durationSec = entry.durationSec,
                            thumbnailUrl = entry.thumbnailUrl,
                            kind = DownloadKind.AUDIO,
                            quality = DownloadQualities.MP3,
                        ),
                    )
                }.isSuccess
                if (success) queued++
            }

            if (queued == 0) {
                _state.update {
                    it.copy(error = "No se pudieron agregar los videos de la lista. Intentá de nuevo.")
                }
            } else {
                if (queued < entries.size) {
                    _state.update {
                        it.copy(error = "Se agregaron $queued de ${entries.size} videos de la lista.")
                    }
                }
                onQueued()
            }
        }
    }

    /**
     * Abre una lista para navegarla dentro de la app. No descarga nada: el user
     * elige qué videos ve y luego los descarga desde la vista de detalle.
     */
    fun openPlaylist(result: YtResult) {
        val url = result.url.takeIf { it.startsWith("http") }
            ?: "https://www.youtube.com/playlist?list=${result.videoId}"
        val requestedId = result.videoId
        _state.update {
            it.copy(
                browsingPlaylist = result,
                playlistEntries = emptyList(),
                playlistLoading = true,
                playlistError = null,
                // Los errores de descarga de la lista se muestran como aviso interno.
                error = null,
            )
        }
        viewModelScope.launch {
            val dumped = YoutubeEngine.dumpFlat(context, url)
            val rawJson = dumped.getOrElse { error ->
                if (_state.value.browsingPlaylist?.videoId == requestedId) {
                    _state.update {
                        it.copy(
                            playlistLoading = false,
                            playlistError = YoutubeEngine.cleanError(error.message).ifBlank {
                                "No se pudo abrir la lista. Intentá de nuevo."
                            },
                        )
                    }
                }
                return@launch
            }
            // Si el user cerró o abrió otra lista mientras se descargaba, se descarta.
            if (_state.value.browsingPlaylist?.videoId != requestedId) return@launch
            // dumpFlat usa --flat-playlist: las entradas llegan como videos planos.
            val entries = YoutubeSearchParser.parse(rawJson)
                .filter {
                    (it.type == YtResultType.VIDEO || it.type == YtResultType.SHORT) &&
                        it.durationSec >= 0L
                }
                .filter { it.videoId.isNotBlank() }
                .distinctBy { it.videoId }
            if (entries.isEmpty()) {
                _state.update {
                    it.copy(
                        playlistLoading = false,
                        playlistError = "La lista no tiene videos disponibles.",
                    )
                }
            } else {
                _state.update {
                    it.copy(
                        playlistLoading = false,
                        playlistEntries = entries,
                        playlistError = null,
                    )
                }
            }
        }
    }

    fun retryPlaylist() {
        _state.value.browsingPlaylist?.let(::openPlaylist)
    }

    fun closePlaylist() {
        _state.update {
            it.copy(
                browsingPlaylist = null,
                playlistEntries = emptyList(),
                playlistLoading = false,
                playlistError = null,
            )
        }
    }

    /**
     * Encola los videos elegidos del explorador de listas con la misma calidad.
     * onQueued recibe la cantidad que realmente se pudo agregar.
     */
    fun enqueueEntries(
        entries: List<YtResult>,
        option: QualityOption,
        onQueued: (Int) -> Unit = {},
    ) {
        val videos = entries.filter {
            it.type == YtResultType.VIDEO || it.type == YtResultType.SHORT
        }
        if (videos.isEmpty()) return
        viewModelScope.launch {
            var queued = 0
            for (entry in videos) {
                val success = runCatching {
                    app.container.downloads.enqueue(
                        DownloadRequest(
                            videoId = entry.videoId,
                            title = entry.title,
                            uploader = entry.uploader,
                            durationSec = entry.durationSec,
                            thumbnailUrl = entry.thumbnailUrl,
                            kind = option.kind,
                            quality = option.quality,
                        ),
                    )
                }.isSuccess
                if (success) queued++
            }
            if (queued == 0) {
                _state.update {
                    it.copy(error = "No se pudieron iniciar las descargas. Intentá de nuevo.")
                }
            } else {
                if (queued < videos.size) {
                    _state.update {
                        it.copy(error = "Se agregaron $queued de ${videos.size} videos.")
                    }
                }
                onQueued(queued)
            }
        }
    }
}
