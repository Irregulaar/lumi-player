package com.lumi.player.data.model

data class QualityOption(
    val kind: DownloadKind,
    val quality: String,
    val title: String,
    val subtitle: String,
    val iconHint: String,
)

object DownloadQualities {
    const val MP3 = "MP3"
    const val VIDEO_1080 = "1080p"
    const val VIDEO_720 = "720p"
    const val VIDEO_480 = "480p"

    val options = listOf(
        QualityOption(
            kind = DownloadKind.AUDIO,
            quality = MP3,
            title = "Audio · MP3",
            subtitle = "Mejor audio disponible · convertido a MP3",
            iconHint = "audio",
        ),
        QualityOption(
            kind = DownloadKind.VIDEO,
            quality = VIDEO_1080,
            title = "Video · 1080p",
            subtitle = "MP4 H.264 + AAC · se ve en el reproductor",
            iconHint = "video",
        ),
        QualityOption(
            kind = DownloadKind.VIDEO,
            quality = VIDEO_720,
            title = "Video · 720p",
            subtitle = "Más liviano · ideal para datos móviles",
            iconHint = "video",
        ),
        QualityOption(
            kind = DownloadKind.VIDEO,
            quality = VIDEO_480,
            title = "Video · 480p",
            subtitle = "Máxima compatibilidad y menor peso",
            iconHint = "video",
        ),
    )

    fun heightFor(quality: String): Int = when (quality) {
        VIDEO_1080 -> 1080
        VIDEO_720 -> 720
        VIDEO_480 -> 480
        else -> 720
    }

    fun label(kind: DownloadKind, quality: String): String =
        if (kind == DownloadKind.AUDIO) "MP3" else quality
}

fun audioFormatSelector(): String =
    "ba[acodec^=mp3]/ba[ext=m4a]/ba/b"

fun videoFormatSelector(maxHeight: Int): String =
    "bv*[height<=$maxHeight][vcodec^=avc1]+ba[ext=m4a]/b[height<=$maxHeight][ext=mp4]/bv*[height<=$maxHeight]+ba/b[height<=$maxHeight]/b"

/**
 * Selector de audio genérico: acepta cualquier pista descargable, sin preferir
 * códec ni contenedor. Se usa como último recurso cuando los selectores
 * principales no encuentran formato con ningún cliente de YouTube.
 */
fun genericAudioFormatSelector(): String =
    "best[ext=m4a]/best"

/**
 * Selector de video genérico: el mejor formato disponible sin filtros de
 * altura ni códec. Se usa como último recurso tras agotar los selectores
 * principales y los clientes alternativos.
 */
fun genericVideoFormatSelector(): String =
    "best"
