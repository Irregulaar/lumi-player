package com.lumi.player.ui.vm

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.player.LumiApplication
import com.lumi.player.data.AppLanguage
import com.lumi.player.data.VisualizerStyle
import com.lumi.player.data.audio.LoudnessAnalyzer
import com.lumi.player.data.db.ArtistProfileEntity
import com.lumi.player.data.db.PlaylistEntity
import com.lumi.player.data.db.PlaylistTrackEntity
import com.lumi.player.data.db.SongTagEntity
import com.lumi.player.data.db.TagEntity
import com.lumi.player.data.media.MediaStoreRepository
import com.lumi.player.data.repo.LoudnessRepository
import com.lumi.player.data.stats.ListeningEvent
import com.lumi.player.data.yt.YoutubeEngine
import com.lumi.player.ui.theme.LumiThemePreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as LumiApplication
    private val context = application.applicationContext

    val engine = YoutubeEngine.state

    private val _loudnessScanProgress = MutableStateFlow<String?>(null)
    /** Non-null while a loudness scan runs, e.g. "3/120 · Título". */
    val loudnessScanProgress: StateFlow<String?> = _loudnessScanProgress

    private var loudnessScanJob: Job? = null

    /**
     * Analyses every local non-video track and persists its gain
     * (trackKey -> (lufs, gainDb)) in batches while reporting progress.
     * No-op when a scan is already running; safe to cancel at any time.
     */
    fun startLoudnessScan() {
        if (loudnessScanJob?.isActive == true) return
        loudnessScanJob = viewModelScope.launch {
            try {
                val tracks = runCatching {
                    MediaStoreRepository.scan(context).tracks.filter { !it.isVideo }
                }.getOrNull().orEmpty()
                if (tracks.isEmpty()) return@launch

                val analyzer = LoudnessAnalyzer()
                val repository = app.container.loudness
                val pending = LinkedHashMap<String, Pair<Double, Double>>()
                var index = 0
                for (track in tracks) {
                    ensureActive()
                    index++
                    _loudnessScanProgress.value = "$index/${tracks.size} · ${track.displayTitle}"

                    val lufs = analyzer.analyze(context, Uri.parse(track.uri))
                    if (lufs != null && lufs.isFinite()) {
                        pending[track.key] = lufs to LoudnessRepository.gainFor(lufs)
                    }
                    // Flush every ~10 tracks so cancelling keeps partial results.
                    if (pending.size >= 10) {
                        repository.putGains(pending.toMap())
                        pending.clear()
                    }
                }
                if (pending.isNotEmpty()) repository.putGains(pending.toMap())
            } finally {
                _loudnessScanProgress.value = null
            }
        }
    }

    /** Cancels a running loudness scan; already-persisted batches are kept. */
    fun stopLoudnessScan() {
        loudnessScanJob?.cancel()
        _loudnessScanProgress.value = null
    }

    fun updateEngine() {
        viewModelScope.launch { YoutubeEngine.update(context) }
    }

    fun clearStats(onDone: (() -> Unit)? = null) {
        viewModelScope.launch {
            runCatching { app.container.stats.clear() }
            onDone?.invoke()
        }
    }

    suspend fun backupJson(): String = withContext(Dispatchers.IO) {
        val settings = app.container.settings
        val root = JSONObject()
        root.put("app", "Lumi")
        root.put("version", 1)
        val st = JSONObject()
            .put("theme", settings.theme.state.value.name)
            .put("language", settings.language.state.value.name)
            .put("autoTheme", settings.autoTheme.state.value)
            .put("minDurationMs", settings.minDurationMs.state.value)
            .put("maxDurationMs", settings.maxDurationMs.state.value)
            .put("strictMetadata", settings.strictMetadata.state.value)
            .put("hideMessaging", settings.hideMessaging.state.value)
            .put("showVideos", settings.showVideos.state.value)
            .put("showMiniPlayer", settings.showMiniPlayer.state.value)
            .put("showNavLabels", settings.showNavLabels.state.value)
            .put("continueListening", settings.continueListening.state.value)
            .put("crossfadeMs", settings.crossfadeMs.state.value)
            .put("onlyWifiDownloads", settings.onlyWifiDownloads.state.value)
            .put("reduceAnimations", settings.reduceAnimations.state.value)
            .put("visualizerEnabled", settings.visualizerEnabled.state.value)
            .put("visualizerStyle", settings.visualizerStyle.state.value.name)
            .put("visualizerSensitivity", settings.visualizerSensitivity.state.value.toDouble())
            .put("excludedFolders", JSONArray(settings.excludedFolders.state.value.toList()))
        root.put("settings", st)
        root.put("favorites", JSONArray(app.container.favorites.favoriteKeys.first().toList()))
        val statsArray = JSONArray()
        app.container.stats.events.first().forEach { event ->
            statsArray.put(
                JSONObject()
                    .put("trackKey", event.trackKey)
                    .put("title", event.title)
                    .put("artist", event.artist)
                    .put("isVideo", event.isVideo)
                    .put("playedAt", event.playedAt)
                    .put("listenedMs", event.listenedMs)
                    .put("durationMs", event.durationMs),
            )
        }
        root.put("stats", statsArray)
        backupCollections(root)
        root.toString(2)
    }

    /** Appends the artist / tag / playlist collections to [root] (additive keys). */
    private suspend fun backupCollections(root: JSONObject) {
        val collections = app.container.collections
        val now = System.currentTimeMillis()

        val tagsArray = JSONArray()
        collections.tags.first().forEach { tag ->
            tagsArray.put(
                JSONObject()
                    .put("id", tag.id)
                    .put("name", tag.name)
                    .put("color", tag.color)
                    .put("createdAt", tag.createdAt)
                    .put("updatedAt", tag.updatedAt),
            )
        }
        root.put("tags", tagsArray)

        val songTagsArray = JSONArray()
        collections.taggings.first().forEach { (trackKey, tagIds) ->
            tagIds.forEach { tagId ->
                songTagsArray.put(
                    JSONObject()
                        .put("trackKey", trackKey)
                        .put("tagId", tagId)
                        .put("addedAt", now),
                )
            }
        }
        root.put("songTags", songTagsArray)

        val playlistsArray = JSONArray()
        collections.playlists.first().forEach { playlist ->
            playlistsArray.put(
                JSONObject()
                    .put("id", playlist.id)
                    .put("name", playlist.name)
                    .put("description", playlist.description)
                    .put("color", playlist.color)
                    .put("imageUri", playlist.imageUri ?: JSONObject.NULL)
                    .put("createdAt", playlist.createdAt)
                    .put("updatedAt", playlist.updatedAt),
            )
        }
        root.put("playlists", playlistsArray)

        val playlistTracksArray = JSONArray()
        collections.playlistTracks.first().forEach { (playlistId, trackKeys) ->
            trackKeys.forEachIndexed { position, trackKey ->
                playlistTracksArray.put(
                    JSONObject()
                        .put("playlistId", playlistId)
                        .put("trackKey", trackKey)
                        .put("position", position)
                        .put("addedAt", now),
                )
            }
        }
        root.put("playlistTracks", playlistTracksArray)

        val artistsArray = JSONArray()
        collections.artistProfiles.first().values.forEach { artist ->
            artistsArray.put(
                JSONObject()
                    .put("artistKey", artist.artistKey)
                    .put("displayName", artist.displayName)
                    .put("imageUri", artist.imageUri ?: JSONObject.NULL)
                    .put("updatedAt", artist.updatedAt),
            )
        }
        root.put("artistProfiles", artistsArray)
    }

    /** Restores the optional artist / tag / playlist arrays; missing keys are a no-op. */
    private suspend fun restoreCollections(root: JSONObject) {
        val collections = app.container.collections

        val tagsArray = root.optJSONArray("tags")
        val songTagsArray = root.optJSONArray("songTags")
        if (tagsArray != null || songTagsArray != null) {
            val tags = buildList {
                if (tagsArray != null) {
                    for (i in 0 until tagsArray.length()) {
                        val obj = tagsArray.optJSONObject(i) ?: continue
                        val id = obj.optString("id")
                        if (id.isBlank()) continue
                        add(
                            TagEntity(
                                id = id,
                                name = obj.optString("name"),
                                color = obj.optLong("color"),
                                createdAt = obj.optLong("createdAt"),
                                updatedAt = obj.optLong("updatedAt"),
                            ),
                        )
                    }
                }
            }
            val assignments = buildList {
                if (songTagsArray != null) {
                    for (i in 0 until songTagsArray.length()) {
                        val obj = songTagsArray.optJSONObject(i) ?: continue
                        val trackKey = obj.optString("trackKey")
                        val tagId = obj.optString("tagId")
                        if (trackKey.isBlank() || tagId.isBlank()) continue
                        add(
                            SongTagEntity(
                                trackKey = trackKey,
                                tagId = tagId,
                                addedAt = obj.optLong("addedAt"),
                            ),
                        )
                    }
                }
            }
            collections.restoreTags(tags, assignments)
        }

        val playlistsArray = root.optJSONArray("playlists")
        val playlistTracksArray = root.optJSONArray("playlistTracks")
        if (playlistsArray != null || playlistTracksArray != null) {
            val playlists = buildList {
                if (playlistsArray != null) {
                    for (i in 0 until playlistsArray.length()) {
                        val obj = playlistsArray.optJSONObject(i) ?: continue
                        val id = obj.optString("id")
                        if (id.isBlank()) continue
                        add(
                            PlaylistEntity(
                                id = id,
                                name = obj.optString("name"),
                                description = obj.optString("description"),
                                color = obj.optLong("color"),
                                imageUri = obj.stringOrNull("imageUri"),
                                createdAt = obj.optLong("createdAt"),
                                updatedAt = obj.optLong("updatedAt"),
                            ),
                        )
                    }
                }
            }
            val tracks = buildList {
                if (playlistTracksArray != null) {
                    for (i in 0 until playlistTracksArray.length()) {
                        val obj = playlistTracksArray.optJSONObject(i) ?: continue
                        val playlistId = obj.optString("playlistId")
                        val trackKey = obj.optString("trackKey")
                        if (playlistId.isBlank() || trackKey.isBlank()) continue
                        add(
                            PlaylistTrackEntity(
                                playlistId = playlistId,
                                trackKey = trackKey,
                                position = obj.optInt("position", size),
                                addedAt = obj.optLong("addedAt"),
                            ),
                        )
                    }
                }
            }
            collections.restorePlaylists(playlists, tracks)
        }

        root.optJSONArray("artistProfiles")?.let { artists ->
            val profiles = buildList {
                for (i in 0 until artists.length()) {
                    val obj = artists.optJSONObject(i) ?: continue
                    val key = obj.optString("artistKey")
                    if (key.isBlank()) continue
                    add(
                        ArtistProfileEntity(
                            artistKey = key,
                            displayName = obj.optString("displayName"),
                            imageUri = obj.stringOrNull("imageUri"),
                            updatedAt = obj.optLong("updatedAt"),
                        ),
                    )
                }
            }
            collections.restoreArtistProfiles(profiles)
        }
    }

    /** Reads a nullable JSON string, treating [JSONObject.NULL] as null. */
    private fun JSONObject.stringOrNull(key: String): String? =
        if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }

    suspend fun restoreBackupJson(text: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject(text)
            val settings = app.container.settings
            val st = root.optJSONObject("settings")
            if (st != null) {
                if (st.has("theme")) settings.theme.set(LumiThemePreset.fromName(st.optString("theme")))
                if (st.has("language")) settings.language.set(AppLanguage.fromName(st.optString("language")))
                if (st.has("autoTheme")) settings.autoTheme.set(st.optBoolean("autoTheme"))
                if (st.has("minDurationMs")) settings.minDurationMs.set(st.optLong("minDurationMs"))
                if (st.has("maxDurationMs")) settings.maxDurationMs.set(st.optLong("maxDurationMs"))
                if (st.has("strictMetadata")) settings.strictMetadata.set(st.optBoolean("strictMetadata"))
                if (st.has("hideMessaging")) settings.hideMessaging.set(st.optBoolean("hideMessaging"))
                if (st.has("showVideos")) settings.showVideos.set(st.optBoolean("showVideos"))
                if (st.has("showMiniPlayer")) settings.showMiniPlayer.set(st.optBoolean("showMiniPlayer"))
                if (st.has("showNavLabels")) settings.showNavLabels.set(st.optBoolean("showNavLabels"))
                if (st.has("continueListening")) settings.continueListening.set(st.optBoolean("continueListening"))
                if (st.has("crossfadeMs")) settings.crossfadeMs.set(st.optLong("crossfadeMs"))
                if (st.has("onlyWifiDownloads")) settings.onlyWifiDownloads.set(st.optBoolean("onlyWifiDownloads"))
                if (st.has("reduceAnimations")) settings.reduceAnimations.set(st.optBoolean("reduceAnimations"))
                if (st.has("visualizerEnabled")) settings.visualizerEnabled.set(st.optBoolean("visualizerEnabled"))
                if (st.has("visualizerStyle")) {
                    settings.visualizerStyle.set(
                        runCatching { VisualizerStyle.valueOf(st.optString("visualizerStyle")) }
                            .getOrDefault(VisualizerStyle.BARS),
                    )
                }
                if (st.has("visualizerSensitivity")) {
                    settings.visualizerSensitivity.set(st.optDouble("visualizerSensitivity", 1.0).toFloat())
                }
                st.optJSONArray("excludedFolders")?.let { folders ->
                    val values = buildSet {
                        for (i in 0 until folders.length()) add(folders.optString(i))
                    }
                    settings.excludedFolders.set(values)
                }
            }
            root.optJSONArray("favorites")?.let { favorites ->
                val keys = buildList {
                    for (i in 0 until favorites.length()) add(favorites.optString(i))
                }
                app.container.favorites.restore(keys)
            }
            root.optJSONArray("stats")?.let { stats ->
                val events = buildList {
                    for (i in 0 until stats.length()) {
                        val obj = stats.optJSONObject(i) ?: continue
                        add(
                            ListeningEvent(
                                trackKey = obj.optString("trackKey"),
                                title = obj.optString("title"),
                                artist = obj.optString("artist"),
                                isVideo = obj.optBoolean("isVideo"),
                                playedAt = obj.optLong("playedAt"),
                                listenedMs = obj.optLong("listenedMs"),
                                durationMs = obj.optLong("durationMs"),
                            ),
                        )
                    }
                }
                app.container.stats.restore(events)
            }
            restoreCollections(root)
            true
        }.getOrDefault(false)
    }

    fun clearFavorites(onDone: (() -> Unit)? = null) {
        viewModelScope.launch {
            runCatching { app.container.favorites.clear() }
            onDone?.invoke()
        }
    }
}
