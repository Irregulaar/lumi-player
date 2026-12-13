package com.lumi.player.playback

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.lumi.player.LumiApplication
import com.lumi.player.MainActivity
import com.lumi.player.widget.LumiWidgetProvider
import kotlin.math.pow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private var recorder: PlaybackRecorder? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var crossfadeMs: Long = 0L

    @Volatile
    private var transitionAtMs: Long = 0L

    // ---- Normalización de volumen -----------------------------------------
    // Ganancia (dB) por pista, calculada fuera del servicio. Se cachea en
    // memoria; el volumen real lo aplica `gainProcessor` dentro del AudioSink
    // (player.volume solo admite 0..1 y no puede realzar pistas bajas).
    @Volatile
    private var gainsMap: Map<String, Double> = emptyMap()

    /** Etapa de ganancia PCM insertada en el AudioSink del player. */
    private var gainProcessor: GainAudioProcessor? = null

    // ---- Ahorro de batería -------------------------------------------------
    // Audio "limpio" en segundo plano: se desactivan EQ/skip-silence mientras
    // la pantalla está apagada (solo en runtime; se restaura al encender).
    @Volatile
    private var cleanAudioBackground = false
    private var eqEnabledBeforeBackground: Boolean? = null
    private var skipSilenceBeforeBackground: Boolean? = null

    // Sesión larga: fundido de 20 s y pausa tras N minutos sin actividad.
    @Volatile
    private var isSessionFading = false
    private var fadeAnimator: ValueAnimator? = null

    @Volatile
    private var lastActivityMs: Long = 0L

    private val mainHandler = Handler(Looper.getMainLooper())

    private val settings get() = (application as LumiApplication).container.settings

    private val powerManager: PowerManager
        get() = getSystemService(Context.POWER_SERVICE) as PowerManager

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> handleScreenOff()
                Intent.ACTION_SCREEN_ON -> handleScreenOn()
                AudioManager.ACTION_AUDIO_BECOMING_NOISY -> handleBecomingNoisy()
            }
        }
    }

    private val sessionCheckRunnable = object : Runnable {
        override fun run() {
            runCatching { maybeStartLongSessionFade() }
            mainHandler.postDelayed(this, 60_000L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val exoPlayer = ExoPlayer.Builder(this)
            .setRenderersFactory(createRenderersFactory())
            .build()
            .apply {
                setAudioAttributes(audioAttributes, true)
                setHandleAudioBecomingNoisy(true)
                setWakeMode(C.WAKE_MODE_LOCAL)
            }

        // Sesión REAL del player: ExoPlayer la asigna y avisa el cambio.
        // El ecualizador/visualizador se enganchan a ese id (antes se usaba
        // uno generado a mano, que en varios equipos nunca era la sesión de
        // salida y por eso los efectos "no hacían nada").
        exoPlayer.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                AudioFx.attach(this@PlaybackService, audioSessionId)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                transitionAtMs = android.os.SystemClock.elapsedRealtime()
                runCatching { applyGainForCurrentItem() }
                updateWidget()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                // Tras buffering (o reconfigurar el pipeline) se re-sincroniza el
                // factor de ganancia con la pista actual.
                if (playbackState == Player.STATE_READY) {
                    runCatching { applyGainForCurrentItem() }
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                markActivity()
                updateWidget()
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) {
                // Un salto automático de pista no es "tocar nada": no debe
                // reiniciar el temporizador de la sesión larga.
                if (reason != Player.DISCONTINUITY_REASON_AUTO_TRANSITION) {
                    markActivity()
                }
            }

            private fun updateWidget() {
                runCatching {
                    val item = exoPlayer.currentMediaItem
                    val metadata = item?.mediaMetadata
                    // Preferimos la carátula declarada por el MediaItem; si no
                    // existe, Coil intenta extraer el arte embebido del archivo.
                    val artworkUri = metadata?.artworkUri?.toString()
                        ?: item?.localConfiguration?.uri?.toString()
                    LumiWidgetProvider.pushState(
                        this@PlaybackService,
                        metadata?.title?.toString(),
                        metadata?.artist?.toString(),
                        exoPlayer.isPlaying,
                        artworkUri = artworkUri,
                    )
                }
            }
        })
        runCatching { AudioFx.attach(this, exoPlayer.audioSessionId) }

        player = exoPlayer
        val app = application as LumiApplication
        recorder = PlaybackRecorder(exoPlayer, app.container.stats, scope).also { it.start() }

        // Crossfade (fundido): baja el volumen al final de la pista y lo sube
        // al inicio de la siguiente, según el ajuste (0 = desactivado).
        crossfadeMs = app.container.settings.crossfadeMs.state.value
        scope.launch {
            app.container.settings.crossfadeMs.state.collect { crossfadeMs = it }
        }
        // Normalización de volumen: caché de ganancias + re-aplicar al cambiar
        // el ajuste maestro (apagarlo en caliente devuelve 0 dB al instante).
        scope.launch {
            app.container.loudness.gains
                .flowOn(Dispatchers.IO)
                .collect { gains ->
                    gainsMap = gains
                    runCatching { applyGainForCurrentItem() }
                }
        }
        scope.launch {
            app.container.settings.volumeNormalization.state.collect {
                runCatching { applyGainForCurrentItem() }
            }
        }
        scope.launch {
            while (isActive) {
                delay(150L)
                val p = player ?: continue
                // El fundido de "sesión larga" controla el volumen: no lo pisa.
                if (isSessionFading) continue
                // Con audio limpio en segundo plano el crossfade se considera
                // desactivado (además deja el volumen a 1f).
                val cf = if (cleanAudioBackground) 0L else crossfadeMs
                if (cf <= 0L) {
                    if (p.volume != 1f) p.volume = 1f
                    continue
                }
                if (!p.isPlaying) continue
                val duration = p.duration
                if (duration <= 0L || duration == C.TIME_UNSET) continue
                var vol = 1f
                val sinceTransition = android.os.SystemClock.elapsedRealtime() - transitionAtMs
                if (transitionAtMs > 0L && sinceTransition in 0..cf) {
                    vol = (sinceTransition.toFloat() / cf.toFloat()).coerceIn(0f, 1f)
                }
                val remaining = duration - p.currentPosition
                if (remaining in 0..cf) {
                    val fadeOut = (remaining.toFloat() / cf.toFloat()).coerceIn(0f, 1f)
                    if (fadeOut < vol) vol = fadeOut
                }
                if (kotlin.math.abs(p.volume - vol) > 0.02f) p.volume = vol
            }
        }

        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        mediaSession = MediaSession.Builder(this, exoPlayer)
            .setSessionActivity(sessionActivity)
            .setCallback(object : MediaSession.Callback {
                override fun onMediaButtonEvent(
                    mediaSession: MediaSession,
                    controllerInfo: MediaSession.ControllerInfo,
                    intent: Intent,
                ): Boolean {
                    // Un mando (play/pausa/siguiente…) cuenta como actividad.
                    markActivity()
                    // false = que la sesión aplique el comportamiento por defecto.
                    return false
                }
            })
            .build()

        lastActivityMs = android.os.SystemClock.elapsedRealtime()
        runCatching {
            ContextCompat.registerReceiver(
                this,
                batteryReceiver,
                IntentFilter().apply {
                    addAction(Intent.ACTION_SCREEN_OFF)
                    addAction(Intent.ACTION_SCREEN_ON)
                    addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
                },
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
        mainHandler.postDelayed(sessionCheckRunnable, 60_000L)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    /**
     * Factoría de renderers con un [DefaultAudioSink] propio cuyo pipeline incluye
     * [GainAudioProcessor] (la etapa de normalización). Se replican exactamente los
     * flags que usa [DefaultRenderersFactory] por defecto para no cambiar el resto
     * del comportamiento de audio (float output, playback params, decodificadores).
     */
    private fun createRenderersFactory(): DefaultRenderersFactory {
        val processor = GainAudioProcessor()
        gainProcessor = processor
        return object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink = DefaultAudioSink.Builder(context)
                .setAudioProcessors(arrayOf<AudioProcessor>(processor))
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .build()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Los intents de mando de MediaSessionService también pasan por aquí.
        markActivity()
        return super.onStartCommand(intent, flags, startId)
    }

    // ---- Normalización de volumen -----------------------------------------

    /**
     * Calcula la ganancia de la pista actual y la aplica a [GainAudioProcessor].
     *
     * La clave es la MISMA que usa el resto de la app para una pista
     * (`MediaItem.toTrack().key`: extra `lumi.track_key`, luego `mediaId`,
     * luego la uri). Es la que usa [PlaybackRecorder] para estadísticas, así
     * que las ganancias del contenedor `loudness` casan con ella.
     *
     * `player.volume` queda solo para los fundidos: la normalización va en la
     * etapa PCM del AudioSink, que sí puede realzar por encima de 0 dB.
     * Ajuste apagado (o sin entrada para la pista) = 1f = passthrough.
     */
    private fun applyGainForCurrentItem() {
        runCatching {
            val p = player ?: return
            val key = p.currentMediaItem?.toTrack()?.key
            val enabled = settings.volumeNormalization.state.value
            val gainDb = if (enabled && key != null) gainsMap[key] ?: 0.0 else 0.0
            // 0 dB -> 1f (passthrough bit a bit), sin importar el estado del ajuste.
            val factor = 10.0.pow(gainDb / 20.0).toFloat().coerceIn(0.25f, 3.2f)
            gainProcessor?.gainFactor = if (enabled) factor else 1f
        }
    }

    // ---- Ahorro de batería -------------------------------------------------

    /**
     * Registra actividad del usuario. Si hay un fundido de "sesión larga" en
     * curso lo cancela y devuelve el volumen a 1f.
     */
    private fun markActivity() {
        lastActivityMs = android.os.SystemClock.elapsedRealtime()
        fadeAnimator?.let { animator ->
            fadeAnimator = null
            isSessionFading = false
            runCatching { animator.cancel() }
            runCatching { player?.volume = 1f }
        }
    }

    private fun handleScreenOff() {
        // Audio limpio: apaga EQ y skip-silence solo en runtime.
        runCatching {
            val s = settings
            if (s.batterySaver.state.value && s.batteryCleanAudio.state.value) {
                cleanAudioBackground = true
                eqEnabledBeforeBackground = AudioFx.state.value.enabled
                AudioFx.setEnabled(false)
                player?.let { p ->
                    skipSilenceBeforeBackground = p.skipSilenceEnabled
                    p.skipSilenceEnabled = false
                }
            }
        }
        // Video solo-audio: desactiva la pista de vídeo del item actual.
        runCatching {
            val s = settings
            val p = player ?: return@runCatching
            val currentIsVideo = p.currentMediaItem?.toTrack()?.isVideo == true
            if (s.batterySaver.state.value && s.batteryVideoAudioOnly.state.value && currentIsVideo) {
                p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
                    .build()
            }
        }
    }

    private fun handleScreenOn() {
        // Restaura EQ y skip-silence tal como estaban antes de apagar pantalla.
        runCatching {
            if (cleanAudioBackground) {
                cleanAudioBackground = false
                eqEnabledBeforeBackground?.let { AudioFx.setEnabled(it) }
                eqEnabledBeforeBackground = null
                skipSilenceBeforeBackground?.let { player?.skipSilenceEnabled = it }
                skipSilenceBeforeBackground = null
            }
        }
        // Vuelve a permitir la pista de vídeo (sin tocar otros tipos).
        runCatching {
            val p = player ?: return@runCatching
            p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
                .build()
        }
        markActivity()
    }

    private fun handleBecomingNoisy() {
        runCatching {
            val s = settings
            val p = player ?: return@runCatching
            if (s.batterySaver.state.value && s.batteryHeadphonePause.state.value && p.isPlaying) {
                p.pause()
            }
        }
    }

    /** Comprueba cada minuto si toca el fundido de "sesión larga". */
    private fun maybeStartLongSessionFade() {
        if (isSessionFading) return
        val s = settings
        if (!s.batterySaver.state.value || !s.batteryLongSession.state.value) return
        if (powerManager.isInteractive) return
        val p = player ?: return
        if (!p.isPlaying) return
        val minutes = s.batteryLongSessionMinutes.state.value
        if (minutes <= 0L) return
        val elapsed = android.os.SystemClock.elapsedRealtime() - lastActivityMs
        if (lastActivityMs > 0L && elapsed >= minutes * 60_000L) {
            startLongSessionFade(p)
        }
    }

    private fun startLongSessionFade(p: ExoPlayer) {
        if (isSessionFading) return
        isSessionFading = true
        val animator = ValueAnimator.ofFloat(1f, 0f).apply { duration = 20_000L }
        animator.addUpdateListener { anim ->
            val volume = anim.animatedValue as Float
            runCatching { p.volume = volume }
        }
        var cancelled = false
        animator.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationCancel(animation: Animator) {
                cancelled = true
            }

            override fun onAnimationEnd(animation: Animator) {
                // Limpiar antes de pausar: onIsPlayingChanged volverá a llamar
                // a markActivity() y no debe encontrarse un fade en curso.
                fadeAnimator = null
                isSessionFading = false
                if (!cancelled) {
                    runCatching { p.pause() }
                    runCatching { p.volume = 1f }
                    lastActivityMs = android.os.SystemClock.elapsedRealtime()
                }
            }
        })
        fadeAnimator = animator
        animator.start()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (player?.playWhenReady != true) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        // El widget no debe quedar mostrando "reproduciendo" cuando el
        // servicio muere con la app fuera de pantalla.
        try {
            if (player != null) {
                LumiWidgetProvider.pushState(
                    this,
                    LumiWidgetProvider.lastTitle,
                    LumiWidgetProvider.lastArtist,
                    playing = false,
                    artworkUri = LumiWidgetProvider.lastArtworkUri,
                )
            }
        } catch (_: Throwable) {
            // Un fallo del widget nunca debe romper el cierre del servicio.
        }
        recorder?.finish()
        recorder = null
        runCatching { unregisterReceiver(batteryReceiver) }
        mainHandler.removeCallbacks(sessionCheckRunnable)
        fadeAnimator?.let { runCatching { it.cancel() } }
        fadeAnimator = null
        isSessionFading = false
        mediaSession?.release()
        mediaSession = null
        player?.release()
        player = null
        AudioFx.release()
        // Do not cancel the scope here: the recorder may still be flushing the
        // final listened milliseconds to Room. The scope becomes idle afterwards.
        super.onDestroy()
    }
}
