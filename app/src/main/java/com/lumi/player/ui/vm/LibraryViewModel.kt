package com.lumi.player.ui.vm

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.player.LumiApplication
import com.lumi.player.data.MediaPermissions
import com.lumi.player.data.library.applyLibraryFilters
import com.lumi.player.data.media.MediaStoreRepository
import com.lumi.player.data.model.LibraryFilters
import com.lumi.player.data.model.Track
import com.lumi.player.data.model.TrackSort
import com.lumi.player.data.model.TrackTypeFilter
import com.lumi.player.util.formatMinDuration
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PermissionSnapshot(
    val audio: Boolean = false,
    val video: Boolean = false,
) {
    val any: Boolean
        get() = audio || video
}

data class LibraryCounts(
    val total: Int = 0,
    val audio: Int = 0,
    val video: Int = 0,
    val downloads: Int = 0,
    val favorites: Int = 0,
)

data class LibraryUiState(
    val minDurationLabel: String? = null,
    val allTracks: List<Track> = emptyList(),
    val tracks: List<Track> = emptyList(),
    val filters: LibraryFilters = LibraryFilters(),
    val favoriteKeys: Set<String> = emptySet(),
    val isScanning: Boolean = false,
    val scanError: String? = null,
    val lastScanAt: Long = 0L,
    val permissions: PermissionSnapshot = PermissionSnapshot(),
    val counts: LibraryCounts = LibraryCounts(),
) {
    val recentTracks: List<Track>
        get() = allTracks.sortedByDescending { it.dateAddedSec }.take(8)

    val hasPermission: Boolean
        get() = permissions.any
}

private data class ScanState(
    val scanning: Boolean = false,
    val error: String? = null,
    val lastScanAt: Long = 0L,
)

private data class FilterPrefs(
    val min: Long,
    val max: Long,
    val folders: Set<String>,
    val strict: Boolean,
    val hideMessaging: Boolean,
)

class LibraryViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as LumiApplication
    private val container = app.container
    private val settings = container.settings
    private val context = application.applicationContext

    private val _scanned = MutableStateFlow<List<Track>>(emptyList())
    private val _filters = MutableStateFlow(LibraryFilters())
    private val _scan = MutableStateFlow(ScanState())
    private val _permissions = MutableStateFlow(readPermissions())
    private var scanJob: Job? = null

    private val mergedTracks = combine(
        _scanned,
        container.downloads.completedTracks,
        settings.showVideos.state,
    ) { scanned, downloads, showVideos ->
        val merged = mergeTracks(scanned, downloads)
        if (showVideos) merged else merged.filterNot { it.isVideo }
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        mergedTracks,
        _filters,
        container.favorites.favoriteKeys,
        _scan,
        _permissions,
    ) { all, filters, favorites, scan, permissions ->
        val filtered = applyLibraryFilters(all, filters, favorites)
        LibraryUiState(
            minDurationLabel = formatMinDuration(settings.minDurationMs.state.value),
            allTracks = all,
            tracks = filtered,
            filters = filters,
            favoriteKeys = favorites,
            isScanning = scan.scanning,
            scanError = scan.error,
            lastScanAt = scan.lastScanAt,
            permissions = permissions,
            counts = LibraryCounts(
                total = all.size,
                audio = all.count { !it.isVideo },
                video = all.count { it.isVideo },
                downloads = all.count { it.isDownload },
                favorites = all.count { it.key in favorites },
            ),
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000L),
        LibraryUiState(permissions = _permissions.value),
    )

    init {
        refresh()
        viewModelScope.launch {
            combine(
                settings.minDurationMs.state,
                settings.maxDurationMs.state,
                settings.excludedFolders.state,
                settings.strictMetadata.state,
                settings.hideMessaging.state,
            ) { min, max, folders, strict, hide ->
                FilterPrefs(min, max, folders, strict, hide)
            }
                .distinctUntilChanged()
                .drop(1)
                .collect { refresh() }
        }
    }

    fun refresh() {
        val permissions = readPermissions()
        _permissions.value = permissions
        scanJob?.cancel()

        if (!permissions.any) {
            _scanned.value = emptyList()
            _scan.value = ScanState(
                scanning = false,
                error = null,
                lastScanAt = System.currentTimeMillis(),
            )
            return
        }

        scanJob = viewModelScope.launch {
            _scan.update { it.copy(scanning = true, error = null) }
            val result = MediaStoreRepository.scan(
                context = context,
                minDurationMs = settings.minDurationMs.state.value,
                excludedFolders = settings.excludedFolders.state.value,
                maxDurationMs = settings.maxDurationMs.state.value,
                strictMetadata = settings.strictMetadata.state.value,
                hideMessaging = settings.hideMessaging.state.value,
            )
            _scanned.value = result.tracks
            _scan.value = ScanState(
                scanning = false,
                error = result.error,
                lastScanAt = System.currentTimeMillis(),
            )
        }
    }

    fun refreshPermissionsOnResume() {
        val current = readPermissions()
        if (current != _permissions.value) {
            refresh()
        }
    }

    fun setQuery(query: String) {
        _filters.update { it.copy(query = query) }
    }

    fun setType(type: TrackTypeFilter) {
        _filters.update { it.copy(type = type) }
    }

    fun setSort(sort: TrackSort) {
        _filters.update { it.copy(sort = sort) }
    }

    fun clearFilters() {
        _filters.value = LibraryFilters()
    }

    fun toggleFavorite(track: Track) {
        viewModelScope.launch {
            runCatching { container.favorites.toggle(track.key) }
        }
    }

    private fun readPermissions(): PermissionSnapshot = PermissionSnapshot(
        audio = MediaPermissions.hasAudioPermission(context),
        video = MediaPermissions.hasVideoPermission(context),
    )

    private fun mergeTracks(scanned: List<Track>, downloads: List<Track>): List<Track> {
        if (downloads.isEmpty()) return scanned
        val byUri = LinkedHashMap<String, Track>(scanned.size + downloads.size)
        scanned.forEach { byUri[it.uri] = it }
        downloads.forEach { download ->
            val existing = byUri[download.uri]
            byUri[download.uri] = download.copy(
                durationMs = existing?.durationMs?.takeIf { it > 0L } ?: download.durationMs,
                sizeBytes = existing?.sizeBytes ?: 0L,
                artworkUri = download.artworkUri ?: existing?.artworkUri,
                dateAddedSec = maxOf(download.dateAddedSec, existing?.dateAddedSec ?: 0L),
            )
        }
        return byUri.values.toList()
    }
}
