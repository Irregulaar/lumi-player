package com.lumi.player.data.yt

import com.lumi.player.data.model.YtResult
import com.lumi.player.data.model.YtResultType
import org.json.JSONObject

object YoutubeSearchParser {
    private val ID_REGEX = Regex("[A-Za-z0-9_-]{6,}")
    private val CHANNEL_URL_REGEX = Regex(
        "^https?://(?:[A-Za-z0-9-]+\\.)?youtube\\.com/(?:channel/|c/|user/|@)([^/?#]+)",
    )
    private val PLAYLIST_URL_REGEX = Regex("[?&]list=([A-Za-z0-9_-]{6,})")
    private val WATCH_URL_REGEX = Regex("[?&]v=([A-Za-z0-9_-]{6,})")

    fun parse(rawJson: String): List<YtResult> {
        val json = normalizeJson(rawJson)
        if (json.isBlank()) return emptyList()
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return emptyList()
        val entries = root.optJSONArray("entries")
        if (entries == null) {
            val single = parseEntry(root)
            return listOfNotNull(single)
        }

        return buildList {
            for (index in 0 until entries.length()) {
                val entry = entries.optJSONObject(index) ?: continue
                parseEntry(entry)?.let(::add)
            }
        }
    }

    private fun parseEntry(entry: JSONObject): YtResult? {
        val liveStatus = entry.optString("live_status")
        if (liveStatus == "is_live" || liveStatus == "is_upcoming") return null

        // Los resultados de las pestañas de búsqueda (--flat-playlist) llegan como
        // "_type": "url" + "ie_key": "YoutubeTab", así que el tipo se deduce de la URL.
        val webpage = webUrl(entry)
        val kind = classify(entry, webpage)

        val id = when (kind) {
            YtResultType.CHANNEL -> entry.optString("channel_id")
                .ifBlank { entry.optString("id") }
                .ifBlank { webpage?.let(::channelIdFromUrl).orEmpty() }

            YtResultType.PLAYLIST -> entry.optString("id")
                .ifBlank { entry.optString("playlist_id") }
                .ifBlank { webpage?.let(::playlistIdFromUrl).orEmpty() }

            else -> entry.optString("id")
                .ifBlank { webpage?.let(::videoIdFromUrl).orEmpty() }
        }
        // Sin id válido no se puede construir una descarga: se descarta la entrada.
        // Así ningún resultado llega a la UI con videoId en blanco (clave duplicada).
        if (!id.matches(ID_REGEX)) return null

        val title = entry.optString("title")
            .ifBlank { if (kind == YtResultType.CHANNEL) entry.optString("uploader") else "" }
            .ifBlank { return null }

        // Para canales, uploader guarda el handle (@nombre) cuando yt-dlp lo expone;
        // el nombre visible sigue siendo title.
        val channelHandle = entry.optString("uploader_id").takeIf { it.startsWith("@") }
        val uploader = if (kind == YtResultType.CHANNEL) {
            channelHandle
                ?: entry.optString("uploader")
                    .ifBlank { entry.optString("channel") }
                    .ifBlank { "YouTube" }
        } else {
            entry.optString("uploader")
                .ifBlank { entry.optString("channel") }
                .ifBlank { "YouTube" }
        }
        val duration = if (kind == YtResultType.PLAYLIST || kind == YtResultType.CHANNEL) {
            0L
        } else {
            entry.optLong("duration", 0L).coerceAtLeast(0L)
        }
        val type = kind ?: if (duration in 1L..60L) YtResultType.SHORT else YtResultType.VIDEO
        // YtResult no tiene campos dedicados para cantidad de videos de una lista ni
        // cantidad de suscriptores de un canal; se reutiliza viewCount según el tipo.
        val viewCount = when (type) {
            YtResultType.CHANNEL -> firstCount(
                entry,
                "channel_follower_count",
                "subscriber_count",
                "follower_count",
            )

            YtResultType.PLAYLIST -> firstCount(
                entry,
                "playlist_count",
                "n_entries",
                "entry_count",
            )

            else -> firstCount(entry, "view_count")
        }
        val thumbnail = bestThumbnail(entry)
            ?: entry.optString("thumbnail").takeIf { it.isNotBlank() }
            ?: if (type == YtResultType.VIDEO || type == YtResultType.SHORT) {
                "https://i.ytimg.com/vi/$id/hqdefault.jpg"
            } else {
                null
            }

        return YtResult(
            videoId = id,
            title = title,
            uploader = uploader,
            durationSec = duration,
            thumbnailUrl = thumbnail,
            viewCount = viewCount,
            type = type,
            urlAction = webpage,
        )
    }

    private fun classify(entry: JSONObject, webpage: String?): YtResultType? {
        val ieKey = entry.optString("ie_key")
        if (ieKey == "YoutubeChannel" || ieKey == "YoutubeUser") return YtResultType.CHANNEL
        if (ieKey == "YoutubePlaylist" || entry.optString("_type") == "playlist") {
            return YtResultType.PLAYLIST
        }
        val url = webpage ?: return null
        if (url.contains("youtube.com/playlist") && PLAYLIST_URL_REGEX.containsMatchIn(url)) {
            return YtResultType.PLAYLIST
        }
        if (!url.contains("watch") && CHANNEL_URL_REGEX.containsMatchIn(url)) {
            return YtResultType.CHANNEL
        }
        return null
    }

    private fun firstCount(entry: JSONObject, vararg keys: String): Long? =
        keys.firstNotNullOfOrNull { key ->
            if (entry.has(key) && !entry.isNull(key)) {
                entry.optLong(key).takeIf { it >= 0L }
            } else {
                null
            }
        }

    private fun channelIdFromUrl(url: String): String? =
        CHANNEL_URL_REGEX.find(url)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }

    private fun playlistIdFromUrl(url: String): String? =
        PLAYLIST_URL_REGEX.find(url)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }

    private fun videoIdFromUrl(url: String): String? =
        WATCH_URL_REGEX.find(url)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }

    private fun webUrl(entry: JSONObject): String? {
        val webpageUrl = entry.optString("webpage_url")
        if (webpageUrl.startsWith("https://") || webpageUrl.startsWith("http://")) return webpageUrl
        val url = entry.optString("url")
        return url.takeIf { it.startsWith("https://") || it.startsWith("http://") }
    }

    private fun bestThumbnail(entry: JSONObject): String? {
        val thumbnails = entry.optJSONArray("thumbnails") ?: return null
        var bestUrl: String? = null
        var bestWidth = -1
        for (index in 0 until thumbnails.length()) {
            val thumb = thumbnails.optJSONObject(index) ?: continue
            val rawUrl = thumb.optString("url")
            if (rawUrl.isBlank()) continue
            val url = rawUrl
            val width = thumb.optInt("width", 0)
            if (width >= bestWidth) {
                bestWidth = width
                bestUrl = url
            }
        }
        return bestUrl
    }

    private fun normalizeJson(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.startsWith("{")) return trimmed
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start < 0 || end <= start) return ""
        return trimmed.substring(start, end + 1)
    }
}
