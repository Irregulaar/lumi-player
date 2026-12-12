package com.lumi.player.data.media

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.lumi.player.data.MediaPermissions
import com.lumi.player.data.library.buildLibrarySelection
import com.lumi.player.data.library.hasCompleteMetadata
import com.lumi.player.data.library.isLikelyMessaging
import com.lumi.player.data.library.isLumiFolder
import com.lumi.player.data.model.Track
import com.lumi.player.data.model.TrackSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LibraryScanResult(
    val tracks: List<Track>,
    val error: String? = null,
)

object MediaStoreRepository {
    private const val ALBUM_ART_BASE = "content://media/external/audio/albumart"

    suspend fun scan(
        context: Context,
        minDurationMs: Long = 0L,
        excludedFolders: Set<String> = emptySet(),
        maxDurationMs: Long = 0L,
        strictMetadata: Boolean = false,
        hideMessaging: Boolean = true,
    ): LibraryScanResult = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<Track>()
        val errors = mutableListOf<String>()

        if (MediaPermissions.hasAudioPermission(context)) {
            runCatching {
                queryAudio(
                    context,
                    minDurationMs,
                    excludedFolders,
                    maxDurationMs,
                    strictMetadata,
                    hideMessaging,
                )
            }
                .onSuccess { tracks += it }
                .onFailure { errors += it.message ?: "No se pudo leer el audio" }
        }

        if (MediaPermissions.hasVideoPermission(context)) {
            runCatching {
                queryVideo(
                    context,
                    minDurationMs,
                    excludedFolders,
                    maxDurationMs,
                    strictMetadata,
                    hideMessaging,
                )
            }
                .onSuccess { tracks += it }
                .onFailure { errors += it.message ?: "No se pudo leer el video" }
        }

        val unique = tracks
            .filter { it.uri.isNotBlank() }
            .distinctBy { it.uri }
            .sortedByDescending { it.dateAddedSec }

        LibraryScanResult(
            tracks = unique,
            error = errors.distinct().joinToString(". ").ifBlank { null },
        )
    }

    private fun queryAudio(
        context: Context,
        minDurationMs: Long,
        excludedFolders: Set<String>,
        maxDurationMs: Long,
        strictMetadata: Boolean,
        hideMessaging: Boolean,
    ): List<Track> {
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DATA,
        )
        // D: el fallback que acepta MP3/MP4 sin marcar como música solo aplica
        // a la carpeta propia de Lumi (descargas); así los audios de mensajería
        // del sistema no entran por la puerta trasera.
        val baseClause = "(${MediaStore.Audio.Media.IS_MUSIC} != 0 OR " +
            "((${MediaStore.Audio.Media.MIME_TYPE} = 'audio/mpeg' OR " +
            "${MediaStore.Audio.Media.MIME_TYPE} = 'audio/mp4') AND " +
            "${MediaStore.Audio.Media.DATA} LIKE '%/Lumi/%')) AND " +
            "${MediaStore.Audio.Media.DURATION} > 0"
        val selection = buildLibrarySelection(
            baseClause = baseClause,
            minDurationMs = minDurationMs,
            excludedFolders = excludedFolders,
            maxDurationMs = maxDurationMs,
            durationColumn = MediaStore.Audio.Media.DURATION,
            pathColumn = MediaStore.Audio.Media.DATA,
        )

        val result = mutableListOf<Track>()
        context.contentResolver.query(
            collection,
            projection,
            selection.clause,
            selection.args.toTypedArray(),
            "${MediaStore.Audio.Media.DATE_ADDED} DESC",
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val data = cursor.getString(dataCol).orEmpty()
                val uri = ContentUris.withAppendedId(collection, id)
                val displayName = cursor.getString(nameCol).orEmpty()
                val title = cursor.getString(titleCol)
                    ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                    ?: displayName.substringBeforeLast('.').ifBlank { "Sin título" }
                val artist = cursor.getString(artistCol)
                    ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                    ?: "Artista desconocido"
                val album = cursor.getString(albumCol)?.takeIf { it.isNotBlank() && it != "<unknown>" }
                val albumId = cursor.getLong(albumIdCol)
                val artwork = if (albumId > 0L) {
                    Uri.parse(ALBUM_ART_BASE).buildUpon().appendPath(albumId.toString()).build().toString()
                } else {
                    null
                }

                // A+C: descarta notas de voz / audios de mensajería y, en modo
                // estricto, archivos sin álbum ni artista reales. La carpeta
                // propia de Lumi (descargas) nunca se filtra.
                if (!isLumiFolder(data)) {
                    if (hideMessaging && isLikelyMessaging(title, data)) continue
                    if (strictMetadata && !hasCompleteMetadata(album, artist)) continue
                }

                result += Track(
                    key = uri.toString(),
                    uri = uri.toString(),
                    title = title,
                    artist = artist,
                    album = album,
                    durationMs = cursor.getLong(durationCol),
                    isVideo = false,
                    artworkUri = artwork,
                    dateAddedSec = cursor.getLong(dateCol),
                    sizeBytes = cursor.getLong(sizeCol),
                    source = TrackSource.LOCAL,
                )
            }
        }
        return result
    }

    private fun queryVideo(
        context: Context,
        minDurationMs: Long,
        excludedFolders: Set<String>,
        maxDurationMs: Long,
        strictMetadata: Boolean,
        hideMessaging: Boolean,
    ): List<Track> {
        val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.DATA,
        )
        val selection = buildLibrarySelection(
            baseClause = "${MediaStore.Video.Media.DURATION} > 0",
            minDurationMs = minDurationMs,
            excludedFolders = excludedFolders,
            maxDurationMs = maxDurationMs,
            durationColumn = MediaStore.Video.Media.DURATION,
            pathColumn = MediaStore.Video.Media.DATA,
        )

        val result = mutableListOf<Track>()
        context.contentResolver.query(
            collection,
            projection,
            selection.clause,
            selection.args.toTypedArray(),
            "${MediaStore.Video.Media.DATE_ADDED} DESC",
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
            val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATA)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val data = cursor.getString(dataCol).orEmpty()
                val uri = ContentUris.withAppendedId(collection, id)
                val displayName = cursor.getString(nameCol).orEmpty()
                val title = cursor.getString(titleCol)
                    ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                    ?: displayName.substringBeforeLast('.').ifBlank { "Video" }
                if (!isLumiFolder(data) && hideMessaging && isLikelyMessaging(title, data)) {
                    continue
                }

                // Los videos locales no traen álbum/artista: en modo estricto se
                // consideran grabaciones personales y no música.
                if (!isLumiFolder(data) && strictMetadata) {
                    continue
                }

                result += Track(
                    key = uri.toString(),
                    uri = uri.toString(),
                    title = title,
                    artist = "Artista desconocido",
                    album = null,
                    durationMs = cursor.getLong(durationCol),
                    isVideo = true,
                    artworkUri = null,
                    dateAddedSec = cursor.getLong(dateCol),
                    sizeBytes = cursor.getLong(sizeCol),
                    source = TrackSource.LOCAL,
                )
            }
        }
        return result
    }
}
