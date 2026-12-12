package com.lumi.player.data.library

/**
 * Heurísticas para descartar audios que no son música (notas de voz, audios de
 * mensajería, capturas, grabaciones de llamada...). Funciones puras: se testean
 * en la JVM.
 */
private val messagingTitlePatterns = listOf(
    "whatsapp",
    "telegram",
    "nota de voz",
    "voice message",
    "voice memo",
    "img-",
    "img_",
    "vid-",
    "vid_",
    "screenshot",
    "grabación de",
    "grabacion de",
    "llamada",
    "call recording",
    "signal-",
    "viber",
    ".statuses",
)

private val messagingPathPatterns = listOf(
    "/whatsapp/",
    "/telegram/",
    "/status",
    "/recordings/",
    "/call/",
    "/viber/",
    "/signal/",
)

fun isLikelyMessaging(title: String, path: String?): Boolean {
    val normalizedTitle = title.lowercase()
    if (messagingTitlePatterns.any { normalizedTitle.contains(it) }) return true
    val normalizedPath = path?.lowercase() ?: return false
    return messagingPathPatterns.any { normalizedPath.contains(it) }
}

/** true si trae álbum y artista reales (no "Artista desconocido"). */
fun hasCompleteMetadata(album: String?, artist: String?): Boolean {
    if (album.isNullOrBlank()) return false
    val normalizedArtist = artist?.trim().orEmpty()
    if (normalizedArtist.isEmpty()) return false
    if (normalizedArtist.equals("artista desconocido", ignoreCase = true)) return false
    if (normalizedArtist.equals("unknown artist", ignoreCase = true)) return false
    return true
}

/** La carpeta propia de Lumi (descargas) nunca se filtra con estas reglas. */
fun isLumiFolder(path: String?): Boolean = path?.contains("/Lumi/") == true
