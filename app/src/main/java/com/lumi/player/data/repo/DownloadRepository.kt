package com.lumi.player.data.repo

import android.content.Context
import android.net.Uri
import com.lumi.player.data.db.DownloadDao
import com.lumi.player.data.db.DownloadEntity
import com.lumi.player.data.download.DownloadRuntime
import com.lumi.player.data.download.DownloadScheduler
import com.lumi.player.data.media.MediaSaver
import com.lumi.player.data.model.DownloadKind
import com.lumi.player.data.model.DownloadRequest
import com.lumi.player.data.model.DownloadStatus
import com.lumi.player.data.model.Track
import com.lumi.player.data.model.TrackSource
import java.io.File
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class DownloadRepository(
    private val context: Context,
    private val dao: DownloadDao,
    private val onlyWifi: () -> Boolean = { false },
    private val paused: () -> Boolean = { false },
    private val setPaused: (Boolean) -> Unit = {},
    private val batteryCare: () -> Boolean = { false },
) {
    val downloads: Flow<List<DownloadEntity>> = dao.observeAll()
    val completedCount: Flow<Int> = dao.observeCompletedCount()

    val completedTracks: Flow<List<Track>> = dao.observeCompleted().map { rows ->
        rows.mapNotNull(::toTrack)
    }

    private val activeStatuses = setOf(
        DownloadStatus.QUEUED,
        DownloadStatus.DOWNLOADING,
        DownloadStatus.PROCESSING,
    )

    suspend fun enqueue(request: DownloadRequest): String {
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        // With the queue paused the item waits in PAUSED (visible in "En curso")
        // instead of QUEUED, so nothing starts until the user resumes.
        val startPaused = paused()
        dao.insert(
            DownloadEntity(
                id = id,
                videoId = request.videoId,
                url = request.url,
                title = request.title,
                uploader = request.uploader,
                durationSec = request.durationSec,
                thumbnailUrl = request.thumbnailUrl,
                kind = request.kind,
                quality = request.quality,
                status = if (startPaused) DownloadStatus.PAUSED else DownloadStatus.QUEUED,
                createdAt = now,
                updatedAt = now,
            ),
        )
        if (!startPaused) {
            DownloadScheduler.start(context, onlyWifi(), batteryCare())
        }
        return id
    }

    suspend fun cancel(id: String) {
        dao.cancel(id, System.currentTimeMillis())
        DownloadRuntime.cancel(id)
    }

    suspend fun retry(id: String) {
        if (dao.requeue(id, System.currentTimeMillis()) > 0) {
            DownloadScheduler.start(context, onlyWifi(), batteryCare())
        }
    }

    suspend fun delete(id: String) {
        val item = dao.getById(id) ?: return
        if (item.status == DownloadStatus.QUEUED ||
            item.status == DownloadStatus.DOWNLOADING ||
            item.status == DownloadStatus.PROCESSING
        ) {
            cancel(id)
            return
        }
        MediaSaver.deleteSaved(context, item.savedUri, item.savedPath)
        item.artworkPath?.let { path -> runCatching { File(path).delete() } }
        stagingDir(id).deleteRecursively()
        dao.delete(id)
    }

    suspend fun resumeUnfinished() {
        if (paused()) return
        if (dao.countUnfinished() > 0) {
            DownloadScheduler.start(context, onlyWifi(), batteryCare())
        }
    }

    /**
     * Pausa global: recuerda la bandera y congela toda la cola. Lo que estaba
     * en curso se aborta (yt-dlp ya no puede reanudar un archivo a medias) y
     * queda como PAUSED para reagendarse desde cero con [resumeAll].
     */
    suspend fun pauseAll() {
        setPaused(true)
        val now = System.currentTimeMillis()
        snapshot()
            .filter { it.status in activeStatuses }
            .forEach { item ->
                if (dao.markPaused(item.id, now) > 0) DownloadRuntime.cancel(item.id)
            }
    }

    suspend fun resumeAll() {
        setPaused(false)
        val now = System.currentTimeMillis()
        val resumed = snapshot()
            .filter { it.status == DownloadStatus.PAUSED }
            .count { dao.resumePaused(it.id, now) > 0 }
        if (resumed > 0 || dao.countUnfinished() > 0) {
            DownloadScheduler.start(context, onlyWifi(), batteryCare())
        }
    }

    /**
     * Detiene todo: cancela lo activo y lo pausado. Las filas quedan CANCELED
     * (visibles en "Con problemas" para reintentar) y la bandera de pausa se
     * apaga, así una descarga nueva vuelve a arrancar sola.
     */
    suspend fun stopAll() {
        setPaused(false)
        snapshot()
            .filter { it.status in activeStatuses || it.status == DownloadStatus.PAUSED }
            .forEach { item -> cancel(item.id) }
    }

    suspend fun retryAllFailed() {
        snapshot()
            .filter { it.status == DownloadStatus.FAILED || it.status == DownloadStatus.CANCELED }
            .forEach { item -> retry(item.id) }
    }

    suspend fun deleteAllFailed() {
        snapshot()
            .filter { it.status == DownloadStatus.FAILED || it.status == DownloadStatus.CANCELED }
            .forEach { item -> delete(item.id) }
    }

    private suspend fun snapshot(): List<DownloadEntity> = dao.observeAll().first()

    fun toTrack(entity: DownloadEntity): Track? {
        val path = entity.savedPath
        if (entity.savedUri.isNullOrBlank() && path.isNullOrBlank()) return null
        if (path != null && !File(path).exists() &&
            (entity.savedUri.isNullOrBlank() || entity.savedUri.startsWith("file://"))
        ) {
            return null
        }

        val uri = entity.savedUri ?: Uri.fromFile(File(path!!)).toString()
        val artwork = entity.artworkPath
            ?.takeIf { File(it).exists() }
            ?.let { Uri.fromFile(File(it)).toString() }
            ?: entity.thumbnailUrl

        return Track(
            key = uri,
            uri = uri,
            title = entity.title,
            artist = entity.uploader.ifBlank { "YouTube" },
            album = "Descargas de YouTube",
            durationMs = entity.durationSec * 1000L,
            isVideo = entity.kind == DownloadKind.VIDEO,
            artworkUri = artwork,
            dateAddedSec = entity.updatedAt / 1000L,
            sizeBytes = 0L,
            source = TrackSource.DOWNLOAD,
            downloadId = entity.id,
        )
    }

    private fun stagingDir(id: String): File {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        return File(base, "staging/$id")
    }
}
