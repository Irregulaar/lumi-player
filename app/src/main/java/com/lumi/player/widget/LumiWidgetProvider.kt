package com.lumi.player.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil.ImageLoader
import coil.request.ImageRequest
import com.lumi.player.LumiApplication
import com.lumi.player.MainActivity
import com.lumi.player.R
import com.lumi.player.playback.PlaybackService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Estado compartido por los tres widgets (pequeño, mediano y grande).
 * Vive en un singleton en proceso y se espeja en SharedPreferences para que,
 * si el launcher recrea el widget con el proceso muerto, arranque con la
 * última canción conocida.
 */
internal object WidgetState {
    private const val PREFS_NAME = "lumi_widget_state"
    private const val KEY_TITLE = "last_title"
    private const val KEY_ARTIST = "last_artist"
    private const val KEY_PLAYING = "last_playing"
    private const val KEY_ARTWORK = "last_artwork_uri"

    private val loaded = AtomicBoolean(false)

    @Volatile
    var title: String = "Lumi"

    @Volatile
    var artist: String = "Tu reproductor"

    @Volatile
    var playing: Boolean = false

    @Volatile
    var artworkUri: String? = null

    /** Carga el último estado guardado la primera vez en este proceso. */
    @Synchronized
    fun ensureLoaded(context: Context) {
        if (loaded.get()) return
        runCatching {
            val prefs = context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            title = prefs.getString(KEY_TITLE, title)?.takeIf { it.isNotBlank() } ?: title
            artist = prefs.getString(KEY_ARTIST, artist)?.takeIf { it.isNotBlank() } ?: artist
            playing = prefs.getBoolean(KEY_PLAYING, playing)
            artworkUri = prefs.getString(KEY_ARTWORK, artworkUri)?.takeIf { it.isNotBlank() }
        }
        loaded.set(true)
    }

    fun persist(context: Context) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_TITLE, title)
                .putString(KEY_ARTIST, artist)
                .putBoolean(KEY_PLAYING, playing)
                .putString(KEY_ARTWORK, artworkUri)
                .apply()
        }
    }

    /**
     * Actualiza el estado, lo persiste y repinta los tres tipos de widget.
     * [artworkUri] es la carátula del MediaItem actual (o null si no hay).
     */
    fun push(
        context: Context,
        title: String?,
        artist: String?,
        playing: Boolean,
        artworkUri: String? = null,
    ) {
        ensureLoaded(context)
        this.title = title?.takeIf { it.isNotBlank() } ?: "Lumi"
        this.artist = artist?.takeIf { it.isNotBlank() } ?: "Tu reproductor"
        this.playing = playing
        this.artworkUri = artworkUri?.takeIf { it.isNotBlank() }
        loaded.set(true)
        WidgetRenderer.updateAll(context)
    }
}

private enum class WidgetControl { PLAYPAUSE, NEXT, PREV, SHUFFLE }

private data class WidgetSpec(
    val layoutRes: Int,
    val showPrev: Boolean,
    val showShuffle: Boolean,
) {
    companion object {
        fun of(providerClass: Class<*>): WidgetSpec = when (providerClass) {
            LumiWidgetSmallProvider::class.java ->
                WidgetSpec(R.layout.widget_lumi_small, showPrev = false, showShuffle = false)

            LumiWidgetLargeProvider::class.java ->
                WidgetSpec(R.layout.widget_lumi_large, showPrev = true, showShuffle = true)

            else ->
                WidgetSpec(R.layout.widget_lumi, showPrev = true, showShuffle = false)
        }
    }
}

/**
 * Construye y aplica los RemoteViews de los tres widgets. La carátula se
 * carga con Coil de forma asíncrona y se cachea en memoria por URI para no
 * recargarla en cada cambio de estado.
 */
internal object WidgetRenderer {
    private const val ARTWORK_TIMEOUT_MS = 5_000L
    private const val ARTWORK_SIZE_PX = 512
    private const val REMOTE_VIEWS_ARTWORK_PX = 256

    private val providers: List<Class<*>> = listOf(
        LumiWidgetSmallProvider::class.java,
        LumiWidgetProvider::class.java,
        LumiWidgetLargeProvider::class.java,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var cachedUri: String? = null

    @Volatile
    private var cachedBitmap: Bitmap? = null

    @Volatile
    private var loadingUri: String? = null

    @Volatile
    private var loader: ImageLoader? = null

    /** Repinta los tres tipos de widget con el estado actual. */
    fun updateAll(context: Context) {
        val app = context.applicationContext
        WidgetState.ensureLoaded(app)
        WidgetState.persist(app)

        val uri = WidgetState.artworkUri
        val bitmap = if (uri != null && uri == cachedUri) cachedBitmap else null
        renderEveryProvider(app, bitmap)

        when {
            uri == null -> {
                cachedUri = null
                cachedBitmap = null
            }

            uri != cachedUri -> loadArtwork(app, uri)
        }
    }

    /**
     * Repinta únicamente los ids de un proveedor concreto (onUpdate).
     * Si la carátula todavía no está en caché se dispara su carga y, al
     * terminar, se repintan los tres tipos.
     */
    fun updateIds(
        context: Context,
        manager: AppWidgetManager,
        providerClass: Class<*>,
        appWidgetIds: IntArray,
    ) {
        val app = context.applicationContext
        WidgetState.ensureLoaded(app)

        val uri = WidgetState.artworkUri
        val bitmap = if (uri != null && uri == cachedUri) cachedBitmap else null
        updateIdsInternal(app, manager, providerClass, appWidgetIds, bitmap)

        when {
            uri == null -> {
                cachedUri = null
                cachedBitmap = null
            }

            uri != cachedUri -> loadArtwork(app, uri)
        }
    }

    private fun renderEveryProvider(context: Context, bitmap: Bitmap?) {
        val manager = AppWidgetManager.getInstance(context)
        providers.forEach { providerClass ->
            val ids = runCatching {
                manager.getAppWidgetIds(ComponentName(context, providerClass))
            }.getOrDefault(IntArray(0))
            if (ids.isNotEmpty()) {
                updateIdsInternal(context, manager, providerClass, ids, bitmap)
            }
        }
    }

    private fun updateIdsInternal(
        context: Context,
        manager: AppWidgetManager,
        providerClass: Class<*>,
        appWidgetIds: IntArray,
        bitmap: Bitmap?,
    ) {
        val spec = WidgetSpec.of(providerClass)
        appWidgetIds.forEach { appWidgetId ->
            runCatching {
                manager.updateAppWidget(
                    appWidgetId,
                    buildViews(context, spec, providerClass, bitmap),
                )
            }
        }
    }

    private fun buildViews(
        context: Context,
        spec: WidgetSpec,
        providerClass: Class<*>,
        bitmap: Bitmap?,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, spec.layoutRes)

        views.setTextViewText(R.id.widget_title, WidgetState.title)
        views.setTextViewText(R.id.widget_artist, WidgetState.artist)

        if (bitmap != null) {
            views.setImageViewBitmap(R.id.widget_artwork, bitmap)
        } else {
            views.setImageViewResource(R.id.widget_artwork, R.mipmap.ic_launcher)
        }

        views.setImageViewResource(
            R.id.widget_btn_playpause,
            if (WidgetState.playing) android.R.drawable.ic_media_pause
            else android.R.drawable.ic_media_play,
        )
        views.setOnClickPendingIntent(
            R.id.widget_btn_playpause,
            broadcastIntent(context, providerClass, BaseLumiWidgetProvider.ACTION_PLAYPAUSE),
        )

        if (spec.showPrev) {
            views.setImageViewResource(
                R.id.widget_btn_prev,
                android.R.drawable.ic_media_previous,
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_prev,
                broadcastIntent(context, providerClass, BaseLumiWidgetProvider.ACTION_PREV),
            )
        }

        views.setImageViewResource(R.id.widget_btn_next, android.R.drawable.ic_media_next)
        views.setOnClickPendingIntent(
            R.id.widget_btn_next,
            broadcastIntent(context, providerClass, BaseLumiWidgetProvider.ACTION_NEXT),
        )

        if (spec.showShuffle) {
            views.setImageViewResource(R.id.widget_btn_shuffle, R.drawable.ic_widget_shuffle)
            views.setOnClickPendingIntent(
                R.id.widget_btn_shuffle,
                broadcastIntent(context, providerClass, BaseLumiWidgetProvider.ACTION_SHUFFLE),
            )
        }

        views.setOnClickPendingIntent(R.id.widget_root, openAppIntent(context))
        return views
    }

    private fun openAppIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun broadcastIntent(
        context: Context,
        providerClass: Class<*>,
        action: String,
    ): PendingIntent {
        val intent = Intent(context, providerClass).setAction(action)
        return PendingIntent.getBroadcast(
            context,
            action.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun loadArtwork(context: Context, uri: String) {
        if (loadingUri == uri) return
        loadingUri = uri
        scope.launch {
            var bitmap: Bitmap? = null
            runCatching {
                val imageLoader = imageLoader(context) ?: return@runCatching
                val request = ImageRequest.Builder(context)
                    .data(uri)
                    .size(ARTWORK_SIZE_PX)
                    .allowHardware(false)
                    .build()
                val drawable = withTimeoutOrNull(ARTWORK_TIMEOUT_MS) {
                    imageLoader.execute(request).drawable
                }
                // RemoteViews viaja por Binder: un bitmap enorme puede rebasar
                // el límite de transacción. Cargamos a 512 y lo dejamos en 256.
                bitmap = drawable?.toBitmap()?.let { scaleForRemoteViews(it) }
            }
            // Solo publicamos el resultado si sigue siendo la carátula actual.
            if (WidgetState.artworkUri == uri) {
                cachedUri = uri
                cachedBitmap = bitmap
                loadingUri = null
                renderEveryProvider(context, bitmap)
            } else if (loadingUri == uri) {
                loadingUri = null
            }
        }
    }

    private fun scaleForRemoteViews(source: Bitmap): Bitmap {
        val largest = maxOf(source.width, source.height)
        if (largest <= REMOTE_VIEWS_ARTWORK_PX) return source
        val scale = REMOTE_VIEWS_ARTWORK_PX.toFloat() / largest.toFloat()
        val width = (source.width * scale).toInt().coerceAtLeast(1)
        val height = (source.height * scale).toInt().coerceAtLeast(1)
        return runCatching {
            Bitmap.createScaledBitmap(source, width, height, true)
        }.getOrDefault(source)
    }

    private fun imageLoader(context: Context): ImageLoader? {
        loader?.let { return it }
        val app = context.applicationContext as? LumiApplication ?: return null
        return synchronized(this) {
            loader ?: app.newImageLoader().also { loader = it }
        }
    }
}

/**
 * Base común de los tres widgets. Gestiona las acciones de reproducción vía
 * MediaController (patrón goAsync + timeout) y delega el dibujado al renderer.
 */
abstract class BaseLumiWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        WidgetState.ensureLoaded(context)
        WidgetRenderer.updateIds(context, appWidgetManager, this::class.java, appWidgetIds)
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        runCatching { WidgetRenderer.updateAll(context) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_PLAYPAUSE -> control(context, WidgetControl.PLAYPAUSE)
            ACTION_NEXT -> control(context, WidgetControl.NEXT)
            ACTION_PREV -> control(context, WidgetControl.PREV)
            ACTION_SHUFFLE -> control(context, WidgetControl.SHUFFLE)
            else -> super.onReceive(context, intent)
        }
    }

    private fun control(context: Context, action: WidgetControl) {
        val pending = goAsync()
        val finished = AtomicBoolean(false)
        val handler = Handler(Looper.getMainLooper())
        val finish: () -> Unit = {
            if (finished.compareAndSet(false, true)) {
                runCatching { handler.removeCallbacksAndMessages(null) }
                runCatching { pending.finish() }
            }
        }
        // Red de seguridad: si el servicio no responde a tiempo (o el
        // MediaController nunca conecta) cerramos el broadcast igual.
        handler.postDelayed({ finish() }, CONTROL_TIMEOUT_MS)

        val app = context.applicationContext
        val future = MediaController.Builder(
            app,
            SessionToken(app, ComponentName(app, PlaybackService::class.java)),
        ).buildAsync()
        future.addListener(
            {
                runCatching {
                    val controller = future.get()
                    when (action) {
                        WidgetControl.PLAYPAUSE ->
                            if (controller.isPlaying) controller.pause() else controller.play()

                        WidgetControl.NEXT -> controller.seekToNextMediaItem()
                        WidgetControl.PREV -> controller.seekToPreviousMediaItem()
                        WidgetControl.SHUFFLE ->
                            controller.shuffleModeEnabled = !controller.shuffleModeEnabled
                    }
                }
                runCatching { MediaController.releaseFuture(future) }
                finish()
            },
            ContextCompat.getMainExecutor(app),
        )
    }

    companion object {
        const val ACTION_PLAYPAUSE = "com.lumi.player.widget.TOGGLE"
        const val ACTION_NEXT = "com.lumi.player.widget.NEXT"
        const val ACTION_PREV = "com.lumi.player.widget.PREV"
        const val ACTION_SHUFFLE = "com.lumi.player.widget.SHUFFLE"

        private const val CONTROL_TIMEOUT_MS = 8_000L
    }
}

/** Widget mediano (el histórico): carátula, título/artista y prev/play/next. */
class LumiWidgetProvider : BaseLumiWidgetProvider() {
    companion object {
        fun pushState(
            context: Context,
            title: String?,
            artist: String?,
            playing: Boolean,
            artworkUri: String? = null,
        ) {
            WidgetState.push(context, title, artist, playing, artworkUri)
        }

        val lastTitle: String get() = WidgetState.title

        val lastArtist: String get() = WidgetState.artist

        val lastArtworkUri: String? get() = WidgetState.artworkUri
    }
}

/** Widget pequeño: una línea, play/pausa y siguiente. */
class LumiWidgetSmallProvider : BaseLumiWidgetProvider()

/** Widget grande: carátula tipo banner y controles completos con aleatorio. */
class LumiWidgetLargeProvider : BaseLumiWidgetProvider()
