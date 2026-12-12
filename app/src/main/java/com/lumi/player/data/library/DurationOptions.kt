package com.lumi.player.data.library

data class DurationOption(val label: String, val ms: Long)

/** Presets de duración mínima de la biblioteca (filtrado de audios cortos). */
val DURATION_OPTIONS = listOf(
    DurationOption("Sin límite", 0L),
    DurationOption("30 s", 30_000L),
    DurationOption("1 min", 60_000L),
    DurationOption("2 min", 120_000L),
    DurationOption("5 min", 300_000L),
)

data class MaxDurationOption(val label: String, val ms: Long)

/** Presets de duración máxima (para descartar mezclas largas/podcasts). */
val MAX_DURATION_OPTIONS = listOf(
    MaxDurationOption("Sin límite", 0L),
    MaxDurationOption("15 min", 15 * 60_000L),
    MaxDurationOption("30 min", 30 * 60_000L),
    MaxDurationOption("60 min", 60 * 60_000L),
)
