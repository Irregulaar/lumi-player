package com.lumi.player.ui.vm

import android.app.Application
import android.content.ComponentName
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.lumi.player.LumiApplication
import com.lumi.player.data.model.Track
import com.lumi.player.playback.PlaybackService
import com.lumi.player.playback.toMediaItem
import com.lumi.player.playback.toTrack
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Modo del temporizador de apagado: por minutos o por cantidad de canciones. */
enum class SleepMode { MINUTES, SONGS }

data class PlayerUiState(
    val ready: Boolean = false,
    val current: Track? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    val speed: Float = 1f,
    val sleepTimerEndsAtMs: Long = 0L,
    val sleepMode: SleepMode = SleepMode.MINUTES,
    val sleepSongsRemaining: Int = 0,
    val error: String? = null,
) {
    val isVideo: Boolean
        get() = current?.isVideo == true
}

class PlayerViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as LumiApplication
    private val context = application.applicationContext
    private val controllerFuture = MediaController.Builder(
        context,
        SessionToken(context, ComponentName(context, PlaybackService::class.java)),
    ).buildAsync()

    private var controller: MediaController? = null
    private var lastSavedKey: String? = null
    private var restoredLast = false
    private var sleepJob: Job? = null
    private val pendingActions = mutableListOf<(MediaController) -> Unit>()

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    val controllerOrNull: MediaController?
        get() = controller

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            refresh()
        }

        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            refresh(buildQueue = true)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                val snapshot = _state.value
                // Cuenta la canción actual: al pasar a la siguiente se descuenta una.
                if (snapshot.sleepMode == SleepMode.SONGS && snapshot.sleepSongsRemaining > 0) {
                    val left = snapshot.sleepSongsRemaining - 1
                    if (left <= 0) {
                        controller?.pause()
                        _state.update {
                            it.copy(
                                sleepMode = SleepMode.MINUTES,
                                sleepSongsRemaining = 0,
                            )
                        }
                    } else {
                        _state.update { it.copy(sleepSongsRemaining = left) }
                    }
                }
            }
            refresh()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            refresh()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            refresh()
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            refresh()
        }

        override fun onPlayerError(error: PlaybackException) {
            _state.update {
                it.copy(error = error.message ?: "No se pudo reproducir este archivo.")
            }
        }
    }

    init {
        controllerFuture.addListener(
            {
                val connected = runCatching { controllerFuture.get() }.getOrNull()
                if (connected == null) {
                    _state.update {
                        it.copy(error = "No se pudo iniciar el reproductor.")
                    }
                    return@addListener
                }
                controller = connected
                connected.addListener(listener)
                pendingActions.toList().forEach { action -> runCatching { action(connected) } }
                pendingActions.clear()
                restoreLastIfNeeded(connected)
                refresh(buildQueue = true)
                startTicker()
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    private fun withController(action: (MediaController) -> Unit) {
        val connected = controller
        if (connected != null) {
            action(connected)
        } else {
            pendingActions += action
        }
    }

    fun playTracks(tracks: List<Track>, startIndex: Int, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        withController { player ->
            val index = startIndex.coerceIn(0, tracks.lastIndex)
            player.shuffleModeEnabled = shuffle
            player.setMediaItems(
                tracks.map { it.toMediaItem() },
                index,
                0L,
            )
            player.prepare()
            player.play()
        }
    }

    fun playSingle(track: Track) = playTracks(listOf(track), 0)

    fun togglePlayPause() {
        withController { player ->
            when {
                player.isPlaying -> player.pause()
                player.playbackState == Player.STATE_ENDED -> {
                    player.seekTo(0L)
                    player.play()
                }
                player.mediaItemCount > 0 -> {
                    if (player.playbackState == Player.STATE_IDLE) player.prepare()
                    player.play()
                }
            }
        }
    }

    fun next() {
        withController { player ->
            when {
                player.hasNextMediaItem() -> player.seekToNextMediaItem()
                player.repeatMode == Player.REPEAT_MODE_ALL && player.mediaItemCount > 0 -> {
                    player.seekTo(0, 0L)
                    player.play()
                }
            }
        }
    }

    fun previous() {
        withController { player ->
            if (player.currentPosition > 4_000L) {
                player.seekTo(0L)
            } else if (player.hasPreviousMediaItem()) {
                player.seekToPreviousMediaItem()
            } else if (player.mediaItemCount > 0) {
                player.seekTo(0L)
            }
        }
    }

    fun seekTo(positionMs: Long) {
        withController { it.seekTo(positionMs.coerceAtLeast(0L)) }
    }

    fun seekToQueueIndex(index: Int) {
        withController { player ->
            if (index in 0 until player.mediaItemCount) {
                player.seekTo(index, 0L)
                player.play()
            }
        }
    }

    fun toggleShuffle() {
        withController { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    }

    fun cycleRepeat() {
        withController { player ->
            player.repeatMode = when (player.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    fun toggleFavorite(track: Track) {
        viewModelScope.launch {
            runCatching { app.container.favorites.toggle(track.key) }
        }
    }

    fun setSpeed(speed: Float) {
        val target = speed.coerceIn(0.5f, 2f)
        withController { player ->
            player.setPlaybackParameters(PlaybackParameters(target))
        }
        _state.update { it.copy(speed = target) }
    }

    fun setSleepTimer(minutes: Int) {
        val endsAt = System.currentTimeMillis() + minutes.coerceAtLeast(1) * 60_000L
        _state.update {
            it.copy(
                sleepTimerEndsAtMs = endsAt,
                sleepMode = SleepMode.MINUTES,
                sleepSongsRemaining = 0,
            )
        }
        if (timerEfficientEffective()) {
            startSleepEnforcementJob()
        } else {
            sleepJob?.cancel()
            sleepJob = null
        }
    }

    fun setSleepTimerSongs(count: Int) {
        _state.update {
            it.copy(
                sleepTimerEndsAtMs = 0L,
                sleepMode = SleepMode.SONGS,
                sleepSongsRemaining = count.coerceAtLeast(1),
            )
        }
        sleepJob?.cancel()
        sleepJob = null
    }

    fun cancelSleepTimer() {
        sleepJob?.cancel()
        sleepJob = null
        _state.update {
            it.copy(
                sleepTimerEndsAtMs = 0L,
                sleepMode = SleepMode.MINUTES,
                sleepSongsRemaining = 0,
            )
        }
    }

    private fun restoreLastIfNeeded(player: MediaController) {
        if (restoredLast) return
        restoredLast = true
        val settings = app.container.settings
        if (!settings.continueListening.state.value) return
        if (player.mediaItemCount > 0) return
        val jsonText = settings.lastQueueJson.state.value
        if (jsonText.isBlank()) return
        runCatching {
            val array = JSONArray(jsonText)
            if (array.length() == 0) return
            val tracks = buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    add(
                        Track(
                            key = obj.optString("key"),
                            uri = obj.optString("uri"),
                            title = obj.optString("title"),
                            artist = obj.optString("artist"),
                            album = if (obj.isNull("album")) null else obj.optString("album").ifBlank { null },
                            durationMs = obj.optLong("durationMs"),
                            isVideo = obj.optBoolean("isVideo"),
                            artworkUri = if (obj.isNull("artworkUri")) null else obj.optString("artworkUri").ifBlank { null },
                            dateAddedSec = obj.optLong("dateAddedSec"),
                            sizeBytes = obj.optLong("sizeBytes"),
                            source = runCatching {
                                com.lumi.player.data.model.TrackSource.valueOf(obj.optString("source", "LOCAL"))
                            }.getOrDefault(com.lumi.player.data.model.TrackSource.LOCAL),
                            downloadId = if (obj.isNull("downloadId")) null else obj.optString("downloadId").ifBlank { null },
                        ),
                    )
                }
            }
            if (tracks.isEmpty()) return
            val index = settings.lastQueueIndex.state.value.toInt().coerceIn(0, tracks.lastIndex)
            val position = settings.lastPositionMs.state.value.coerceAtLeast(0L)
            player.setMediaItems(tracks.map { it.toMediaItem() }, index, position)
            player.prepare()
        }
    }

    private fun saveLastQueue(queue: List<Track>, index: Int, positionMs: Long) {
        val settings = app.container.settings
        if (!settings.continueListening.state.value) return
        val current = queue.getOrNull(index) ?: return
        if (current.key == lastSavedKey) return
        lastSavedKey = current.key
        runCatching {
            val array = JSONArray()
            queue.forEach { track ->
                array.put(
                    JSONObject()
                        .put("key", track.key)
                        .put("uri", track.uri)
                        .put("title", track.title)
                        .put("artist", track.artist)
                        .put("album", track.album ?: JSONObject.NULL)
                        .put("durationMs", track.durationMs)
                        .put("isVideo", track.isVideo)
                        .put("artworkUri", track.artworkUri ?: JSONObject.NULL)
                        .put("dateAddedSec", track.dateAddedSec)
                        .put("sizeBytes", track.sizeBytes)
                        .put("source", track.source.name)
                        .put("downloadId", track.downloadId ?: JSONObject.NULL),
                )
            }
            settings.lastQueueJson.set(array.toString())
            settings.lastQueueIndex.set(index.toLong())
            settings.lastPositionMs.set(positionMs)
        }
    }

    fun consumeError() {
        _state.update { it.copy(error = null) }
    }

    private fun refresh(buildQueue: Boolean = false) {
        val player = controller ?: return
        val current = player.currentMediaItem?.toTrack()
        val duration = when {
            player.duration > 0L && player.duration != C.TIME_UNSET -> player.duration
            current != null -> current.durationMs
            else -> 0L
        }
        val queue = if (buildQueue) {
            (0 until player.mediaItemCount).mapNotNull { index ->
                player.getMediaItemAt(index).toTrack()
            }
        } else {
            _state.value.queue
        }

        if (queue.isNotEmpty() && current != null && player.currentMediaItemIndex in queue.indices) {
            saveLastQueue(queue, player.currentMediaItemIndex, player.currentPosition)
        }

        _state.update {
            it.copy(
                ready = true,
                current = current,
                isPlaying = player.isPlaying,
                isBuffering = player.playbackState == Player.STATE_BUFFERING,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = duration,
                shuffle = player.shuffleModeEnabled,
                repeatMode = player.repeatMode,
                queue = queue,
                currentIndex = player.currentMediaItemIndex,
                hasNext = player.hasNextMediaItem(),
                hasPrevious = player.hasPreviousMediaItem(),
                speed = player.playbackParameters.speed,
            )
        }
    }

    /** Ahorro de batería del temporizador: maestro + subopción. */
    private fun timerEfficientEffective(): Boolean {
        val settings = app.container.settings
        return settings.batterySaver.state.value && settings.batteryTimerEfficient.state.value
    }

    /**
     * Con el modo eficiente activo el temporizador se cumple con un único Job
     * que duerme hasta [PlayerUiState.sleepTimerEndsAtMs]. Se cancela al
     * cancelar o reemplazar el temporizador.
     */
    private fun startSleepEnforcementJob() {
        sleepJob?.cancel()
        val endsAt = _state.value.sleepTimerEndsAtMs
        if (endsAt <= 0L) {
            sleepJob = null
            return
        }
        sleepJob = viewModelScope.launch {
            delay((endsAt - System.currentTimeMillis()).coerceAtLeast(0L))
            // Solo apaga si el temporizador sigue siendo el mismo (no fue reemplazado).
            if (_state.value.sleepTimerEndsAtMs == endsAt) {
                controller?.pause()
                _state.update { it.copy(sleepTimerEndsAtMs = 0L) }
            }
        }
    }

    private fun startTicker() {
        viewModelScope.launch {
            while (isActive) {
                val efficient = timerEfficientEffective()
                delay(if (efficient) 2_000L else 500L)
                val player = controller ?: continue
                if (efficient) {
                    // El apagado lo maneja el Job dedicado; el ticker solo
                    // actualiza la posición a un ritmo menor (2 s).
                    if (_state.value.sleepTimerEndsAtMs > 0L &&
                        sleepJob?.isActive != true
                    ) {
                        startSleepEnforcementJob()
                    }
                } else {
                    // Comportamiento original: el ticker aplica el temporizador.
                    sleepJob?.cancel()
                    sleepJob = null
                    val sleepEndsAt = _state.value.sleepTimerEndsAtMs
                    if (sleepEndsAt > 0L && System.currentTimeMillis() >= sleepEndsAt) {
                        if (player.isPlaying) player.pause()
                        _state.update { it.copy(sleepTimerEndsAtMs = 0L) }
                        continue
                    }
                }
                if (!player.isPlaying) continue
                val duration = when {
                    player.duration > 0L && player.duration != C.TIME_UNSET -> player.duration
                    else -> _state.value.durationMs
                }
                _state.update {
                    it.copy(
                        positionMs = player.currentPosition.coerceAtLeast(0L),
                        durationMs = duration,
                    )
                }
            }
        }
    }

    override fun onCleared() {
        controller?.removeListener(listener)
        controller = null
        MediaController.releaseFuture(controllerFuture)
        super.onCleared()
    }
}
