package com.lumi.player.ui.vm

import android.app.Application
import android.content.ComponentName
import android.os.SystemClock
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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
    private var fadeJob: Job? = null
    private val pendingActions = mutableListOf<(MediaController) -> Unit>()

    /**
     * Serializa todos los comandos de transporte lanzados con [withController].
     * El [Mutex] de kotlinx es FIFO, así que los toques rápidos se aplican en
     * orden y nunca se solapan sobre el controlador.
     */
    private val transportMutex = Mutex()

    /**
     * Bloqueo anti-spam de next/previous: hasta este uptime (y mientras haya un
     * salto en vuelo) los toques de salto se ignoran por completo. Evita emitir
     * un segundo seek sobre una transición que todavía no ha aterrizado.
     */
    private var skipLockoutUntilMs = 0L

    /** Índice pedido por el salto en vuelo (-1 = ninguno). */
    private var inFlightSkipTarget = -1

    /** uptime en que se emitió el salto en vuelo, para el timeout de seguridad. */
    private var inFlightSkipAtMs = 0L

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
            // El salto en vuelo llegó a su destino: se libera el bloqueo.
            onSkipLanded(controller?.currentMediaItemIndex ?: -1)
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                val snapshot = _state.value
                // Cuenta la canción actual: al pasar a la siguiente se descuenta una.
                if (snapshot.sleepMode == SleepMode.SONGS && snapshot.sleepSongsRemaining > 0) {
                    val left = snapshot.sleepSongsRemaining - 1
                    if (left <= 0) {
                        // Fin del temporizador por canciones: fundido o pausa directa.
                        stopForSleep(controller)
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
            // Segundo punto de aterrizaje: si la pista nueva ya está lista, el
            // salto terminó aunque la transición se haya perdido.
            if (playbackState == Player.STATE_READY) {
                onSkipLanded(controller?.currentMediaItemIndex ?: -1)
            }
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
                pendingActions.toList().forEach { action -> enqueueTransport(action) }
                pendingActions.clear()
                restoreLastIfNeeded(connected)
                refresh(buildQueue = true)
                startTicker()
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    /**
     * Ejecuta comandos de transporte en serie sobre el [MediaController].
     *
     * Antes cada comando se enviaba directo al controlador; con toques rápidos
     * en next/previous el controlador todavía reportaba el estado anterior
     * (transición/buffering en curso) y los seeks acababan descartados o
     * aplicados a un índice equivocado. Ahora todo pasa por [transportMutex].
     */
    private fun withController(action: (MediaController) -> Unit) {
        if (controller != null) {
            enqueueTransport(action)
        } else {
            pendingActions += action
        }
    }

    /**
     * Encola [action] en el hilo principal. Con el [Mutex] libre la acción se
     * ejecuta de forma inmediata (no se difiere), así que no añade latencia al
     * toque; si hay otra en curso, espera su turno en orden FIFO.
     */
    private fun enqueueTransport(action: (MediaController) -> Unit) {
        viewModelScope.launch(Dispatchers.Main.immediate) {
            transportMutex.withLock {
                val player = controller ?: return@withLock
                runCatching { action(player) }
            }
        }
    }

    fun playTracks(tracks: List<Track>, startIndex: Int, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        cancelSleepFade()
        withController { player ->
            resetSkipGuards()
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
        cancelSleepFade()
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
        cancelSleepFade()
        withController { player -> moveByOne(player, forward = true) }
    }

    fun previous() {
        cancelSleepFade()
        withController { player -> moveByOne(player, forward = false) }
    }

    /**
     * Salto de una pista con bloqueo anti-spam.
     *
     * Antes cada toque recalculaba el destino a partir de un índice del
     * controlador que aún no reflejaba el salto anterior (o de una cadena de
     * índices deseados que podía quedar por delante o por detrás del índice
     * real). Dos toques rápidos emitían dos seeks distintos y, alternando
     * next/previous, la cola iba y volvía sin parar: el título parpadeaba y la
     * reproducción nunca arrancaba. Ahora, mientras un salto sigue en vuelo, el
     * toque se descarta entero: jamás se emite un segundo seek sobre una
     * transición en curso.
     */
    private fun moveByOne(player: MediaController, forward: Boolean) {
        val count = player.mediaItemCount
        if (count <= 0) {
            resetSkipGuards()
            return
        }
        val now = SystemClock.uptimeMillis()
        if (skipBlocked(player, now)) return

        // "Anterior" con la canción ya avanzada la reinicia en lugar de saltar.
        // El reinicio también bloquea el spam para que no alterne reinicio/salto.
        if (!forward && player.currentPosition > PREVIOUS_RESTART_MS) {
            player.seekTo(0L)
            lockSkip(now, RESTART_LOCKOUT_MS)
            return
        }

        // Mismas fuentes que antes: ExoPlayer resuelve shuffle, repeat-all
        // (vuelta al inicio) y repeat-one (devuelve el índice actual).
        val target = if (forward) {
            player.nextMediaItemIndex
        } else {
            val previousIndex = player.previousMediaItemIndex
            if (previousIndex == C.INDEX_UNSET) 0 else previousIndex
        }
        if (target < 0 || target >= count) return

        // repeat-one o cola de una sola pista: el "salto" es un reinicio, que no
        // dispara transición de pista. Se trata como tal para no dejar el
        // bloqueo pendiente esperando un aterrizaje que nunca llega.
        if (target == player.currentMediaItemIndex) {
            player.seekTo(0L)
            lockSkip(now, RESTART_LOCKOUT_MS)
            return
        }

        player.seekTo(target, 0L)
        inFlightSkipTarget = target
        inFlightSkipAtMs = now
        skipLockoutUntilMs = now + SKIP_LOCKOUT_MS
    }

    /**
     * true si el último salto todavía no debe repetirse. Se apoya en dos
     * señales: la ventana mínima [SKIP_LOCKOUT_MS] y el aterrizaje del índice
     * pedido (o su caducidad a los [SKIP_FLIGHT_TIMEOUT_MS]).
     */
    private fun skipBlocked(player: MediaController, now: Long): Boolean {
        if (inFlightSkipTarget >= 0) {
            val landed = player.currentMediaItemIndex == inFlightSkipTarget
            val expired = now - inFlightSkipAtMs > SKIP_FLIGHT_TIMEOUT_MS
            if (landed || expired) {
                clearSkipFlight()
            } else {
                return true
            }
        }
        return now < skipLockoutUntilMs
    }

    /** El salto en vuelo llegó a [index]: se libera para el próximo toque. */
    private fun onSkipLanded(index: Int) {
        if (inFlightSkipTarget >= 0 && index == inFlightSkipTarget) {
            clearSkipFlight()
        }
    }

    /** Bloqueo sin salto pendiente (reinicio de la pista actual). */
    private fun lockSkip(now: Long, durationMs: Long) {
        inFlightSkipTarget = -1
        inFlightSkipAtMs = 0L
        skipLockoutUntilMs = now + durationMs
    }

    private fun clearSkipFlight() {
        inFlightSkipTarget = -1
        inFlightSkipAtMs = 0L
    }

    private fun resetSkipGuards() {
        clearSkipFlight()
        skipLockoutUntilMs = 0L
    }

    fun seekTo(positionMs: Long) {
        cancelSleepFade()
        withController { it.seekTo(positionMs.coerceAtLeast(0L)) }
    }

    fun seekToQueueIndex(index: Int) {
        cancelSleepFade()
        withController { player ->
            if (index in 0 until player.mediaItemCount) {
                resetSkipGuards()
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
        cancelSleepFade()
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
        cancelSleepFade()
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
        cancelSleepFade()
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

    /** Fundido de apagado activado en ajustes (por defecto sí). */
    private fun sleepFadeOutEffective(): Boolean =
        runCatching { app.container.settings.sleepFadeOut.state.value }.getOrDefault(true)

    /**
     * Apagado del temporizador (minutos o canciones). Con el fundido activo
     * baja el volumen durante [SLEEP_FADE_MS] y pausa al final; si no, pausa
     * de inmediato como siempre.
     */
    private fun stopForSleep(player: MediaController?) {
        if (player == null) return
        // Ya hay un fundido en curso: no lo cortamos ni pausamos de golpe.
        if (fadeJob != null) return
        val playing = runCatching { player.isPlaying }.getOrDefault(false)
        if (!playing || !sleepFadeOutEffective()) {
            runCatching { player.pause() }
            return
        }
        startSleepFadeOut(player)
    }

    /**
     * Fundido de apagado: 30 s en pasos de 500 ms bajando el volumen desde el
     * valor actual. Al terminar pausa y restaura el volumen a 1f.
     */
    private fun startSleepFadeOut(player: MediaController) {
        val startVolume = runCatching { player.volume }.getOrDefault(1f).coerceIn(0f, 1f)
        val steps = (SLEEP_FADE_MS / SLEEP_FADE_STEP_MS).toInt().coerceAtLeast(1)
        val job = viewModelScope.launch(Dispatchers.Main.immediate) {
            try {
                for (step in 1..steps) {
                    delay(SLEEP_FADE_STEP_MS)
                    val progress = step.toFloat() / steps
                    val target = (startVolume * (1f - progress)).coerceIn(0f, 1f)
                    val current = controller
                    if (current != null) runCatching { current.volume = target }
                }
                val current = controller
                if (current != null) runCatching { current.pause() }
            } finally {
                // También al cancelar: el volumen vuelve a la normalidad.
                val current = controller
                if (current != null) runCatching { current.volume = 1f }
            }
        }
        fadeJob = job
        job.invokeOnCompletion { if (fadeJob === job) fadeJob = null }
    }

    /**
     * Cualquier toque de transporte cancela el fundido y devuelve el volumen.
     * Las transiciones automáticas de canción no lo llaman: el fundido sigue.
     */
    private fun cancelSleepFade() {
        val job = fadeJob ?: return
        fadeJob = null
        job.cancel()
        val current = controller ?: return
        runCatching { current.volume = 1f }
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
                stopForSleep(controller)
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
                        stopForSleep(player)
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
        fadeJob?.cancel()
        fadeJob = null
        controller?.removeListener(listener)
        controller = null
        MediaController.releaseFuture(controllerFuture)
        super.onCleared()
    }

    private companion object {
        /** Ventana mínima en la que un segundo salto se ignora. */
        const val SKIP_LOCKOUT_MS = 300L

        /** Máximo que un salto puede quedar "en vuelo" antes de liberarse. */
        const val SKIP_FLIGHT_TIMEOUT_MS = 1_200L

        /** Bloqueo tras reiniciar la canción (previous o repeat-one). */
        const val RESTART_LOCKOUT_MS = 400L

        /** Posición a partir de la cual "anterior" reinicia la canción. */
        const val PREVIOUS_RESTART_MS = 4_000L

        /** Duración total del fundido de apagado del temporizador. */
        const val SLEEP_FADE_MS = 30_000L

        /** Paso del fundido: el volumen se recalcula cada 500 ms. */
        const val SLEEP_FADE_STEP_MS = 500L
    }
}
