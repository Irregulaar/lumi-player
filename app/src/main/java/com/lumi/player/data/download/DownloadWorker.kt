package com.lumi.player.data.download

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.BatteryManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.lumi.player.LumiApplication
import com.lumi.player.LumiNotifications
import com.lumi.player.MainActivity
import com.lumi.player.R
import com.lumi.player.data.db.DownloadEntity
import com.lumi.player.data.media.MediaSaver
import com.lumi.player.data.model.DownloadKind
import com.lumi.player.data.model.DownloadStatus
import com.lumi.player.data.model.audioFormatSelector
import com.lumi.player.data.model.genericAudioFormatSelector
import com.lumi.player.data.model.genericVideoFormatSelector
import com.lumi.player.data.model.videoFormatSelector
import com.lumi.player.data.yt.EnginePhase
import com.lumi.player.data.yt.YoutubeEngine
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

class DownloadWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    /**
     * Una combinación de cliente de YouTube y selector de formatos. El orden de
     * [strategies] es el orden en que se agotan los intentos: se prueban todos
     * antes de mostrarle un error al usuario.
     */
    private data class DownloadStrategy(
        val playerClient: String? = null,
        val genericFormats: Boolean = false,
        /** Solo se ejecuta si el motor se actualizó durante esta descarga (hubo 403). */
        val requiresEngineUpdate: Boolean = false,
    )

    private val strategies = listOf(
        // 1. Clientes por defecto de yt-dlp + selector principal.
        DownloadStrategy(),
        // 2. Cliente Android: suele esquivar el bot-check de la web.
        DownloadStrategy(playerClient = "android"),
        // 3. Cliente Android sin SDK: variante más liviana del anterior.
        DownloadStrategy(playerClient = "android_sdkless"),
        // 4. Clientes por defecto + selector genérico (cualquier formato sirve).
        DownloadStrategy(genericFormats = true),
        // 5. Cliente web + selector genérico.
        DownloadStrategy(playerClient = "web", genericFormats = true),
        // 6. Repetir el intento 1 solo si el motor cambió: si no hubo 403,
        //    sería una copia exacta y no vale la pena gastarlo.
        DownloadStrategy(requiresEngineUpdate = true),
    )

    override suspend fun doWork(): Result {
        val app = applicationContext as? LumiApplication ?: return Result.failure()
        val dao = app.container.database.downloadDao()
        val context = applicationContext
        // Pausa global: si está activa no se reclama nada y el worker termina
        // en silencio (los elementos ya quedaron/entran como PAUSED).
        val paused = { app.container.settings.downloadsPaused.state.value }

        runCatching {
            setForeground(createForegroundInfo("Preparando descargas…", 0, true))
        }

        dao.resetStale(System.currentTimeMillis())

        if (paused()) return Result.success()

        val engineReady = YoutubeEngine.ensureReady(context)
        if (!engineReady) {
            val message = YoutubeEngine.state.value.message
                ?: "No se pudo preparar el motor de descargas."
            val now = System.currentTimeMillis()
            dao.queuedNow().forEach { item ->
                dao.markFailed(item.id, message, now)
            }
            showProgressNotification("Lumi no pudo descargar", message, 0, false)
            return Result.success()
        }

        // Avoid racing a manual yt-dlp update: wait until it finishes.
        var updateWait = 0
        while (YoutubeEngine.state.value.phase == EnginePhase.UPDATING && updateWait < 60) {
            delay(1_000L)
            updateWait++
        }

        while (currentCoroutineContext().isActive) {
            // La pausa se evalúa antes de cada reclamo: lo que ya está en curso
            // se abortó desde el repositorio y ahora queda como PAUSED.
            if (paused()) break
            val entity = dao.nextQueued()
            if (entity == null) {
                // Small grace period: a new download may be enqueued while this worker
                // is finishing, and WorkManager's KEEP policy will have ignored it.
                delay(500)
                if (paused()) break
                if (dao.nextQueued() == null) break
                continue
            }
            if (dao.claim(entity.id, System.currentTimeMillis()) == 0) continue
            try {
                process(entity, dao)
            } finally {
                DownloadRuntime.unregister(entity.id)
            }
        }
        return Result.success()
    }

    private suspend fun process(
        entity: DownloadEntity,
        dao: com.lumi.player.data.db.DownloadDao,
    ) = withContext(Dispatchers.IO) {
        val context = applicationContext
        // Ahorro de batería: con batería baja y sin cargar se recorta la matriz
        // de estrategias a las dos más directas y no se actualiza el motor.
        val appSettings = (context.applicationContext as? LumiApplication)?.container?.settings
        val saverCare = appSettings != null &&
            appSettings.batterySaver.state.value &&
            appSettings.batteryDownloadCare.state.value
        val batteryLow = saverCare && isBatteryLow()
        val activeStrategies = if (batteryLow) {
            listOf(strategies[0], strategies[2])
        } else {
            strategies
        }
        val staging = stagingDir(entity.id)
        staging.deleteRecursively()
        staging.mkdirs()

        // Estado compartido con el mensaje final: cuántas estrategias se
        // gastaron y si hubo que actualizar el motor por un 403.
        var strategiesTried = 0
        var strategiesExhausted = false
        var engineUpdated = false
        var saw403 = false

        var engineProcessId: String? = null
        try {
            dao.updateState(
                id = entity.id,
                status = DownloadStatus.DOWNLOADING.name,
                progress = 0,
                etaSeconds = 0,
                error = null,
                now = System.currentTimeMillis(),
            )
            setForeground(createForegroundInfo(entity.title, 0, true))

            var lastMillis = 0L
            var processing = false

            val callback: (Float, Long, String) -> Unit = { progress, eta, line ->
                val now = System.currentTimeMillis()
                processing = processing || isProcessingLine(line)
                val pct = progress.takeIf { it >= 0f }?.toInt()?.coerceIn(0, 100) ?: 0
                if (pct >= 100) {
                    processing = true
                }
                if (now - lastMillis > 600L || pct >= 100) {
                    lastMillis = now
                    runBlocking {
                        runCatching {
                            dao.updateProgress(
                                id = entity.id,
                                status = if (processing) {
                                    DownloadStatus.PROCESSING.name
                                } else {
                                    DownloadStatus.DOWNLOADING.name
                                },
                                progress = pct,
                                etaSeconds = eta.coerceAtLeast(0L),
                                now = now,
                            )
                        }
                    }
                    val text = when {
                        processing -> if (entity.kind == DownloadKind.AUDIO) {
                            "Convirtiendo a MP3…"
                        } else {
                            "Uniendo audio y video…"
                        }
                        pct > 0 -> "$pct% · ${entity.quality}"
                        else -> "Conectando con YouTube…"
                    }
                    showProgressNotification(entity.title, text, pct, processing)
                }
            }

            // Matriz exhaustiva de estrategias: solo se le muestra un error al
            // usuario cuando se agotaron todas las combinaciones posibles.
            // Cada intento limpia el staging y vuelve a registrar el proceso.
            var downloaded = false
            var lastError: Throwable? = null
            for ((index, strategy) in activeStrategies.withIndex()) {
                if (strategy.requiresEngineUpdate && !engineUpdated) {
                    // Nunca hubo un 403, así que este intento sería idéntico
                    // al primero: se saltea para no repetir la misma descarga.
                    break
                }
                strategiesTried = index + 1
                staging.deleteRecursively()
                staging.mkdirs()
                processing = false
                lastMillis = 0L
                val request = buildRequest(
                    entity = entity,
                    staging = staging,
                    playerClient = strategy.playerClient,
                    genericFormats = strategy.genericFormats,
                )
                engineProcessId = "lumi-${entity.id}"
                DownloadRuntime.register(entity.id, engineProcessId!!)
                // La pausa global pudo llegar mientras se preparaba el intento:
                // se aborta antes de lanzar yt-dlp (la fila ya es PAUSED).
                if (dao.getById(entity.id)?.status == DownloadStatus.PAUSED) {
                    handleCanceled(entity, dao)
                    return@withContext
                }
                if (index > 0) {
                    showProgressNotification(
                        entity.title,
                        "Probando… (intento ${index + 1} de ${activeStrategies.size})",
                        0,
                        true,
                    )
                }
                try {
                    YoutubeDL.getInstance().execute(request, engineProcessId, callback)
                    downloaded = true
                    break
                } catch (canceled: YoutubeDL.CanceledException) {
                    // Cancelar aborta la matriz completa: nunca se reintenta.
                    handleCanceled(entity, dao)
                    return@withContext
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    lastError = e
                    DownloadRuntime.unregister(entity.id)
                    val rawMessage = e.message.orEmpty()
                    val forbidden = rawMessage.contains("403") ||
                        rawMessage.contains("Forbidden", ignoreCase = true)
                    if (forbidden) {
                        saw403 = true
                        // El motor se actualiza exactamente una vez, en el
                        // primer 403 de esta descarga. Con ahorro de batería y
                        // batería baja se omite (evita gasto de red) y solo se
                        // prueban las dos estrategias recortadas.
                        if (!engineUpdated && !batteryLow) {
                            engineUpdated = true
                            showProgressNotification(
                                entity.title,
                                "YouTube dio 403 · actualizando el motor…",
                                0,
                                true,
                            )
                            runCatching { YoutubeEngine.update(context) }
                        }
                    } else if (index == 0 && isFormatError(rawMessage)) {
                        showProgressNotification(
                            entity.title,
                            "Buscando otro formato disponible…",
                            0,
                            true,
                        )
                    }
                    // Cualquier otro error (red, formato, video privado) no
                    // corta la matriz: se sigue con la próxima estrategia y
                    // solo queda el error si todas fallan.
                } finally {
                    DownloadRuntime.unregister(entity.id)
                }
            }
            if (!downloaded) {
                // Se agotaron todas las estrategias ejecutables (la 6 se
                // saltea si no hubo 403, pero su equivalente ya falló).
                strategiesExhausted = true
                throw lastError ?: IllegalStateException("No se pudo descargar el archivo")
            }

            val latest = dao.getById(entity.id)
            if (latest?.status == DownloadStatus.CANCELED ||
                latest?.status == DownloadStatus.PAUSED
            ) {
                handleCanceled(entity, dao)
                return@withContext
            }

            showProgressNotification(
                entity.title,
                if (entity.kind == DownloadKind.AUDIO) "Convirtiendo a MP3…" else "Preparando archivo…",
                100,
                true,
            )
            dao.updateProgress(
                id = entity.id,
                status = DownloadStatus.PROCESSING.name,
                progress = 100,
                etaSeconds = 0,
                now = System.currentTimeMillis(),
            )

            val mediaFile = findOutputFile(staging, entity.kind)
                ?: error("La descarga terminó pero no se encontró el archivo.")
            val artwork = copyArtwork(entity, staging, context)

            val saved = MediaSaver.save(
                context = context,
                source = mediaFile,
                title = entity.title,
                artist = entity.uploader,
                kind = entity.kind,
                durationMs = entity.durationSec * 1000L,
            )

            dao.markCompleted(
                id = entity.id,
                savedUri = saved.uri,
                savedPath = saved.path,
                artworkPath = artwork,
                now = System.currentTimeMillis(),
            )
            showProgressNotification(entity.title, "Descarga completa", 100, false, ongoing = false)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            val message = failureMessage(
                e = e,
                strategiesTried = strategiesTried,
                strategiesExhausted = strategiesExhausted,
                engineUpdated = engineUpdated,
                saw403 = saw403,
            )
            val latest = runCatching { dao.getById(entity.id) }.getOrNull()
            if (latest?.status == DownloadStatus.CANCELED ||
                latest?.status == DownloadStatus.PAUSED
            ) {
                handleCanceled(entity, dao)
            } else {
                dao.markFailed(entity.id, message, System.currentTimeMillis())
                showProgressNotification(entity.title, message, 0, false, ongoing = false)
            }
        } finally {
            engineProcessId?.let { DownloadRuntime.unregister(entity.id) }
            staging.deleteRecursively()
        }
    }

    private fun buildRequest(
        entity: DownloadEntity,
        staging: File,
        playerClient: String? = null,
        genericFormats: Boolean = false,
    ): YoutubeDLRequest {
        val request = YoutubeDLRequest(entity.url)
        if (playerClient != null) {
            // Algunos clientes (android, android_sdkless, web) esquivan el
            // bot-check y el 403 de la web según el estado de YouTube.
            request.addOption("--extractor-args", "youtube:player_client=$playerClient")
        }
        request.addOption("--no-playlist")
        request.addOption("--no-mtime")
        request.addOption("--socket-timeout", "30")
        request.addOption("--retries", "3")
        request.addOption("--fragment-retries", "5")
        request.addOption(
            "-o",
            File(staging, "%(title).100s [%(id)s].%(ext)s").absolutePath,
        )

        if (entity.kind == DownloadKind.AUDIO) {
            request.addOption(
                "-f",
                if (genericFormats) genericAudioFormatSelector() else audioFormatSelector(),
            )
            request.addOption("-x")
            request.addOption("--audio-format", "mp3")
            request.addOption("--audio-quality", "0")
            request.addOption("--embed-metadata")
            request.addOption("--embed-thumbnail")
            request.addOption("--convert-thumbnails", "jpg")
        } else {
            val height = when (entity.quality) {
                "1080p" -> 1080
                "480p" -> 480
                else -> 720
            }
            request.addOption(
                "-f",
                if (genericFormats) genericVideoFormatSelector() else videoFormatSelector(height),
            )
            request.addOption("--merge-output-format", "mp4")
        }
        return request
    }

    /**
     * Lectura "sticky" del estado de batería: ACTION_BATTERY_CHANGED permite
     * obtener el último broadcast sin registrar un receptor propio.
     */
    private fun isBatteryLow(): Boolean {
        val status = runCatching {
            applicationContext.registerReceiver(
                null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            )
        }.getOrNull() ?: return false
        val level = status.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = status.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level < 0 || scale <= 0) return false
        val pct = level * 100 / scale
        val batteryStatus = status.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = batteryStatus == BatteryManager.BATTERY_STATUS_CHARGING ||
            batteryStatus == BatteryManager.BATTERY_STATUS_FULL
        return !charging && pct < 30
    }

    private fun isFormatError(message: String): Boolean {
        val markers = arrayOf(
            "Requested format is not available",
            "No video formats found",
            "format not available",
        )
        return markers.any { message.contains(it, ignoreCase = true) }
    }

    /**
     * Mensaje final para el usuario. Solo se llega acá cuando la matriz de
     * estrategias se agotó (o se salteó el último intento porque no hubo 403),
     * así que siempre se le explica qué se probó y qué puede hacer.
     */
    private fun failureMessage(
        e: Throwable,
        strategiesTried: Int,
        strategiesExhausted: Boolean,
        engineUpdated: Boolean,
        saw403: Boolean,
    ): String {
        val raw = e.message.orEmpty()
        val triedAll = if (strategiesExhausted) {
            " Ya probamos todas las estrategias disponibles ($strategiesTried intentos): " +
                "clientes por defecto, Android, Android sin SDK, cliente web y selectores " +
                "de formato alternativos" +
                (if (engineUpdated) ", y también actualizamos el motor." else ".")
        } else {
            ""
        }
        return when {
            raw.contains("403") || raw.contains("Forbidden", ignoreCase = true) ->
                "YouTube bloqueó esta descarga (403 Forbidden).$triedAll " +
                    "Suele ser un bloqueo temporal de YouTube: esperá unos minutos y volvé " +
                    "a intentarlo, o actualizá el motor desde Ajustes → Motor de descargas."
            isFormatError(raw) ->
                "Ningún cliente de YouTube ofreció un formato descargable para este video." +
                    triedAll +
                    " Probá con otra calidad (por ejemplo 480p) o con otra canción."
            isNetworkError(raw) ->
                "No se pudo conectar con YouTube.$triedAll " +
                    "Revisá tu conexión a internet (Wi-Fi o datos móviles) y volvé a intentarlo."
            isUnavailableError(raw) ->
                "Este video ya no está disponible: puede ser privado, eliminado o estar " +
                    "restringido por su autor.$triedAll"
            isRestrictedError(raw) ->
                "YouTube pide iniciar sesión, verificar la edad o aceptar cookies para este " +
                    "video; es contenido restringido y no se puede descargar desde la app.$triedAll"
            else -> {
                val cleaned = YoutubeEngine.cleanError(e.message).trim().trimEnd('.')
                if (cleaned.isNotBlank()) {
                    "No se pudo descargar: $cleaned.$triedAll"
                } else {
                    "No se pudo descargar el archivo.$triedAll" +
                        (if (saw403) " YouTube devolvió 403 en algún intento." else "") +
                        " Probá de nuevo o actualizá el motor desde Ajustes."
                }
            }
        }
    }

    private fun isNetworkError(message: String): Boolean {
        val markers = arrayOf(
            "UnknownHost",
            "Unresolved",
            "name resolution",
            "timed out",
            "timeout",
            "Connection",
            "Network is unreachable",
            "Unable to download webpage",
            "SSL",
        )
        return markers.any { message.contains(it, ignoreCase = true) }
    }

    private fun isUnavailableError(message: String): Boolean {
        val markers = arrayOf(
            "Video unavailable",
            "This video is unavailable",
            "Private video",
            "video is private",
            "has been removed",
            "has been terminated",
            "not available in your country",
            "blocked it in your country",
        )
        return markers.any { message.contains(it, ignoreCase = true) }
    }

    private fun isRestrictedError(message: String): Boolean {
        val markers = arrayOf(
            "Sign in to confirm",
            "confirm your age",
            "age-restricted",
            "inappropriate for some users",
            "requires authentication",
            "login required",
            "cookies",
        )
        return markers.any { message.contains(it, ignoreCase = true) }
    }

    private fun isProcessingLine(line: String): Boolean {
        val markers = arrayOf(
            "[ExtractAudio]",
            "[Merger]",
            "[Metadata]",
            "[EmbedThumbnail]",
            "[ThumbnailsConvertor]",
            "[FixupM4a]",
            "[VideoRemuxer]",
            "[VideoConvertor]",
        )
        return markers.any { line.contains(it) }
    }

    private fun findOutputFile(staging: File, kind: DownloadKind): File? {
        val files = staging.walkTopDown()
            .filter { it.isFile }
            .filter { it.length() > 0L }
            .toList()
        val preferred = if (kind == DownloadKind.AUDIO) {
            listOf("mp3", "m4a", "aac", "opus", "flac", "wav", "ogg")
        } else {
            listOf("mp4", "webm", "mkv")
        }
        return preferred.firstNotNullOfOrNull { extension ->
            files.filter { it.extension.equals(extension, ignoreCase = true) }
                .maxByOrNull { it.length() }
        }
    }

    private fun copyArtwork(entity: DownloadEntity, staging: File, context: Context): String? {
        val artDir = File(context.filesDir, "artwork").apply { mkdirs() }
        val sidecar = staging.walkTopDown()
            .filter { it.isFile }
            .filter { it.extension.lowercase() in setOf("jpg", "jpeg", "png", "webp") }
            .maxByOrNull { it.length() }

        if (sidecar != null) {
            val extension = sidecar.extension.lowercase().ifBlank { "jpg" }
            val target = File(artDir, "${entity.id}.$extension")
            runCatching { sidecar.copyTo(target, overwrite = true) }
            if (target.exists()) return target.absolutePath
        }

        val thumbUrl = entity.thumbnailUrl ?: return null
        val extension = "jpg"
        val target = File(artDir, "${entity.id}.$extension")
        return runCatching {
            val connection = URL(thumbUrl).openConnection().apply {
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("User-Agent", "Lumi/1.0")
            }
            connection.getInputStream().use { input ->
                target.outputStream().use { output ->
                    input.copyTo(output, 64 * 1024)
                }
            }
            target.absolutePath
        }.getOrNull()
    }

    private suspend fun handleCanceled(
        entity: DownloadEntity,
        dao: com.lumi.player.data.db.DownloadDao,
    ) {
        val latest = runCatching { dao.getById(entity.id) }.getOrNull()
        when (latest?.status) {
            // Pausa global: la fila ya es PAUSED y no debe convertirse en
            // CANCELED (se reanuda desde el menú de descargas).
            DownloadStatus.PAUSED ->
                showProgressNotification(entity.title, "Descarga pausada", 0, false, ongoing = false)
            DownloadStatus.CANCELED ->
                showProgressNotification(entity.title, "Descarga cancelada", 0, false, ongoing = false)
            else -> {
                dao.cancel(entity.id, System.currentTimeMillis())
                showProgressNotification(entity.title, "Descarga cancelada", 0, false, ongoing = false)
            }
        }
    }

    private fun createForegroundInfo(
        text: String,
        progress: Int,
        indeterminate: Boolean,
    ): ForegroundInfo {
        val notification = buildNotification(
            title = "Lumi",
            text = text,
            progress = progress,
            indeterminate = indeterminate,
            ongoing = true,
        )
        return if (Build.VERSION.SDK_INT >= 29) {
            ForegroundInfo(
                LumiNotifications.DOWNLOAD_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            ForegroundInfo(LumiNotifications.DOWNLOAD_NOTIFICATION_ID, notification)
        }
    }

    private fun showProgressNotification(
        title: String,
        text: String,
        progress: Int,
        indeterminate: Boolean,
        ongoing: Boolean = true,
    ) {
        // POST_NOTIFICATIONS is optional: without it the download still runs, the
        // system just keeps the foreground notification out of the drawer.
        val canNotify = Build.VERSION.SDK_INT >= 33 ||
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        if (!canNotify) return

        val notification = buildNotification(title, text, progress, indeterminate, ongoing)
        NotificationManagerCompat.from(applicationContext)
            .notify(LumiNotifications.DOWNLOAD_NOTIFICATION_ID, notification)
    }

    private fun buildNotification(
        title: String,
        text: String,
        progress: Int,
        indeterminate: Boolean,
        ongoing: Boolean,
    ): Notification {
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(applicationContext, LumiNotifications.CHANNEL_DOWNLOADS)
            .setSmallIcon(R.drawable.ic_stat_lumi)
            .setContentTitle(title.take(60))
            .setContentText(text.take(100))
            .setContentIntent(pendingIntent)
            .setOngoing(ongoing)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setProgress(100, progress, indeterminate)
            .build()
    }

    private fun stagingDir(id: String): File {
        val base = applicationContext.getExternalFilesDir(null) ?: applicationContext.filesDir
        return File(base, "staging/$id")
    }
}
