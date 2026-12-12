package com.lumi.player.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatDuration(ms: Long?): String {
    val value = ms ?: return "--:--"
    if (value <= 0L) return "0:00"
    val totalSeconds = value / 1000L
    val seconds = totalSeconds % 60L
    val minutes = (totalSeconds / 60L) % 60L
    val hours = totalSeconds / 3600L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

fun formatListeningTime(ms: Long): String {
    if (ms < 60_000L) return "0 min"
    val totalMinutes = ms / 60_000L
    val days = totalMinutes / (60L * 24L)
    val hours = (totalMinutes / 60L) % 24L
    val minutes = totalMinutes % 60L
    return when {
        days > 0L -> "${days}d ${hours}h"
        hours > 0L -> "${hours} h ${minutes} min"
        else -> "${minutes} min"
    }
}

fun formatEta(seconds: Long): String {
    if (seconds <= 0L) return ""
    val minutes = seconds / 60L
    val secs = seconds % 60L
    return if (minutes > 0L) {
        String.format(Locale.US, "%d:%02d", minutes, secs)
    } else {
        "${secs}s"
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "—"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.1f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        else -> String.format(Locale.US, "%.0f KB", kb)
    }
}

fun formatShortDate(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    return SimpleDateFormat("d MMM", Locale("es", "AR")).format(Date(epochMs))
}

fun formatPlayDate(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    return SimpleDateFormat("d MMM · HH:mm", Locale("es", "AR")).format(Date(epochMs))
}

/** Etiqueta de configuración: "Sin límite", "2 min", ... */
fun formatMinDuration(ms: Long): String = when {
    ms <= 0L -> "Sin límite"
    ms < 60_000L -> "${ms / 1000L} s"
    else -> "${ms / 60_000L} min"
}

/** Etiqueta de configuración para duración máxima: "Sin límite", "30 min", ... */
fun formatMaxDuration(ms: Long): String = when {
    ms <= 0L -> "Sin límite"
    else -> "${ms / 60_000L} min"
}
