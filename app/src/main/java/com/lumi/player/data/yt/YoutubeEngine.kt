package com.lumi.player.data.yt

import android.content.Context
import com.lumi.player.data.model.YtResult
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class EnginePhase { IDLE, PREPARING, READY, UPDATING, ERROR }

data class EngineState(
    val phase: EnginePhase = EnginePhase.IDLE,
    val version: String? = null,
    val message: String? = null,
    val lastUpdatedAt: Long = 0L,
) {
    val isBusy: Boolean
        get() = phase == EnginePhase.PREPARING || phase == EnginePhase.UPDATING
}

object YoutubeEngine {
    private const val PREFS = "lumi_engine"
    private const val KEY_LAST_UPDATE = "last_update"

    private val initMutex = Mutex()
    private val _state = MutableStateFlow(EngineState())
    val state: StateFlow<EngineState> = _state.asStateFlow()

    @Volatile
    private var initialized = false

    suspend fun ensureReady(context: Context): Boolean = withContext(Dispatchers.IO) {
        if (initialized) return@withContext true
        _state.value = _state.value.copy(
            phase = EnginePhase.PREPARING,
            message = "Preparando el motor de descargas…",
        )
        initMutex.withLock {
            if (initialized) return@withLock true
            try {
                YoutubeDL.getInstance().init(context.applicationContext)
                FFmpeg.getInstance().init(context.applicationContext)
                initialized = true
                val version = readVersion(context)
                _state.value = EngineState(
                    phase = EnginePhase.READY,
                    version = version ?: "incluido",
                    lastUpdatedAt = readLastUpdate(context),
                )
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _state.value = EngineState(
                    phase = EnginePhase.ERROR,
                    message = cleanError(e.message ?: "No se pudo preparar el motor de descargas"),
                )
                false
            }
        }
    }

    suspend fun search(
        context: Context,
        query: String,
        limit: Int = 14,
    ): Result<List<YtResult>> = withContext(Dispatchers.IO) {
        if (!ensureReady(context)) {
            return@withContext Result.failure(
                IllegalStateException(_state.value.message ?: "El motor no está listo."),
            )
        }
        val cleanQuery = query.trim().replace("\n", " ").take(200)
        if (cleanQuery.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Escribí algo para buscar."))
        }

        try {
            val request = YoutubeDLRequest("ytsearch$limit:$cleanQuery").apply {
                addOption("--flat-playlist")
                addOption("--dump-single-json")
                addOption("--skip-download")
                addOption("--no-warnings")
                addOption("--socket-timeout", "20")
                addOption("--retries", "2")
            }
            val processId = "search-${System.nanoTime()}"
            val response = YoutubeDL.getInstance().execute(request, processId)
            if (response.exitCode != 0) {
                return@withContext Result.failure(
                    IllegalStateException(cleanError(response.err).ifBlank { "YouTube no respondió." }),
                )
            }
            val results = YoutubeSearchParser.parse(response.out)
            if (results.isEmpty()) {
                Result.failure(IllegalStateException("No encontramos resultados para esa búsqueda."))
            } else {
                Result.success(results)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    suspend fun dumpFlat(context: Context, url: String): Result<String> = withContext(Dispatchers.IO) {
        if (!ensureReady(context)) {
            return@withContext Result.failure(
                IllegalStateException(_state.value.message ?: "El motor no está listo."),
            )
        }
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("La lista no tiene una URL válida."))
        }

        try {
            val request = YoutubeDLRequest(cleanUrl).apply {
                addOption("--flat-playlist")
                addOption("--dump-single-json")
                addOption("--skip-download")
                addOption("--no-warnings")
                addOption("--socket-timeout", "20")
                addOption("--retries", "2")
            }
            val processId = "flat-${System.nanoTime()}"
            val response = YoutubeDL.getInstance().execute(request, processId)
            if (response.exitCode != 0) {
                Result.failure(
                    IllegalStateException(cleanError(response.err).ifBlank { "YouTube no respondió." }),
                )
            } else {
                Result.success(response.out)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    suspend fun update(context: Context): Result<String> = withContext(Dispatchers.IO) {
        if (!ensureReady(context)) {
            return@withContext Result.failure(
                IllegalStateException(_state.value.message ?: "El motor no está listo."),
            )
        }
        _state.value = _state.value.copy(
            phase = EnginePhase.UPDATING,
            message = "Buscando la última versión de yt-dlp…",
        )
        try {
            val status = YoutubeDL.getInstance().updateYoutubeDL(context, YoutubeDL.UpdateChannel.STABLE)
            val version = readVersion(context) ?: "actualizado"
            val now = System.currentTimeMillis()
            context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_LAST_UPDATE, now)
                .apply()
            _state.value = EngineState(
                phase = EnginePhase.READY,
                version = version,
                message = if (status == YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE) {
                    "Ya tenías la última versión."
                } else {
                    "Motor actualizado."
                },
                lastUpdatedAt = now,
            )
            Result.success(version)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            // An update failure must not break the bundled engine.
            val version = readVersion(context)
            _state.value = EngineState(
                phase = EnginePhase.READY,
                version = version ?: "incluido",
                message = "No se pudo actualizar: ${cleanError(e.message.orEmpty())}",
                lastUpdatedAt = readLastUpdate(context),
            )
            Result.failure(e)
        }
    }

    fun currentVersion(context: Context): String? = runCatching {
        YoutubeDL.getInstance().versionName(context.applicationContext)
            ?: YoutubeDL.getInstance().version(context.applicationContext)
    }.getOrNull()

    private fun readVersion(context: Context): String? = runCatching {
        YoutubeDL.getInstance().version(context.applicationContext)
            ?: YoutubeDL.getInstance().versionName(context.applicationContext)
    }.getOrNull()

    private fun readLastUpdate(context: Context): Long =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_UPDATE, 0L)

    fun cleanError(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val withoutAnsi = raw.replace(Regex("\u001B\\[[;\\d]*m"), "")
        val lines = withoutAnsi.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("[download]") }
        val last = lines.takeLast(2).joinToString(" ")
        return last.replace("ERROR:", "").trim().take(280)
    }
}
