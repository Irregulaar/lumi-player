package com.lumi.player.data.media

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.lumi.player.data.model.DownloadKind
import java.io.File

data class SavedMedia(
    val uri: String,
    val path: String?,
)

object MediaSaver {
    fun save(
        context: Context,
        source: File,
        title: String,
        artist: String,
        kind: DownloadKind,
        durationMs: Long,
    ): SavedMedia {
        val mime = mimeFor(source.extension)
        return if (Build.VERSION.SDK_INT >= 29) {
            runCatching {
                saveToMediaStore(context, source, mime, title, artist, kind, durationMs)
            }.getOrElse {
                saveToAppStorage(context, source, kind)
            }
        } else {
            saveToAppStorage(context, source, kind)
        }
    }

    private fun saveToMediaStore(
        context: Context,
        source: File,
        mime: String,
        title: String,
        artist: String,
        kind: DownloadKind,
        durationMs: Long,
    ): SavedMedia {
        val isAudio = kind == DownloadKind.AUDIO
        val collection = if (isAudio) {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }
        val folder = if (isAudio) {
            "${Environment.DIRECTORY_MUSIC}/Lumi"
        } else {
            "${Environment.DIRECTORY_MOVIES}/Lumi"
        }

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, source.name)
            put(MediaStore.MediaColumns.TITLE, title)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, folder)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
            put(MediaStore.MediaColumns.DATE_ADDED, System.currentTimeMillis() / 1000L)
            if (isAudio) {
                put(MediaStore.Audio.Media.ARTIST, artist)
            } else if (durationMs > 0L) {
                put(MediaStore.Video.Media.DURATION, durationMs)
            }
        }

        val resolver = context.contentResolver
        val uri = resolver.insert(collection, values)
            ?: error("No se pudo crear el archivo en la galería")
        try {
            resolver.openOutputStream(uri)?.use { output ->
                source.inputStream().use { input -> input.copyTo(output, 128 * 1024) }
            } ?: error("No se pudo abrir el archivo de destino")
            val complete = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            resolver.update(uri, complete, null, null)
            return SavedMedia(uri = uri.toString(), path = null)
        } catch (error: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw error
        }
    }

    private fun saveToAppStorage(
        context: Context,
        source: File,
        kind: DownloadKind,
    ): SavedMedia {
        val baseDir = context.getExternalFilesDir(
            if (kind == DownloadKind.AUDIO) {
                Environment.DIRECTORY_MUSIC
            } else {
                Environment.DIRECTORY_MOVIES
            },
        ) ?: context.filesDir
        val directory = File(baseDir, "Lumi").apply { mkdirs() }
        val target = uniqueFile(directory, source.name)
        source.copyTo(target, overwrite = false)
        return SavedMedia(uri = Uri.fromFile(target).toString(), path = target.absolutePath)
    }

    private fun uniqueFile(directory: File, name: String): File {
        var candidate = File(directory, name)
        if (!candidate.exists()) return candidate
        val base = name.substringBeforeLast('.', name)
        val extension = name.substringAfterLast('.', "")
        var index = 2
        while (candidate.exists()) {
            val suffix = if (extension.isBlank()) "" else ".$extension"
            candidate = File(directory, "$base ($index)$suffix")
            index++
        }
        return candidate
    }

    fun mimeFor(extension: String): String = when (extension.lowercase()) {
        "mp3" -> "audio/mpeg"
        "m4a", "aac" -> "audio/mp4"
        "mp4" -> "video/mp4"
        "webm" -> "video/webm"
        "mkv" -> "video/x-matroska"
        "opus" -> "audio/opus"
        "flac" -> "audio/flac"
        "wav" -> "audio/wav"
        "ogg" -> "audio/ogg"
        else -> "application/octet-stream"
    }

    fun deleteSaved(context: Context, uri: String?, path: String?) {
        if (!uri.isNullOrBlank() && uri.startsWith("content://")) {
            runCatching { context.contentResolver.delete(Uri.parse(uri), null, null) }
        }
        path?.let { runCatching { File(it).delete() } }
        if (!uri.isNullOrBlank() && uri.startsWith("file://")) {
            runCatching { File(Uri.parse(uri).path.orEmpty()).delete() }
        }
    }
}
