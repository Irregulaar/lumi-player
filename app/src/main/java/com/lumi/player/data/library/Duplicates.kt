package com.lumi.player.data.library

import com.lumi.player.data.model.Track

/** Un conjunto de pistas que apuntan a la misma canción (posibles copias). */
data class DuplicateGroup(
    val key: String,
    val tracks: List<Track>,
)

/**
 * Buscador de duplicados de la biblioteca. Lógica pura (se testea en la JVM).
 *
 * Agrupa por `título normalizado | artista normalizado | bucket de duración`
 * y descarta los grupos de una sola pista. Las pistas dentro de un grupo se
 * ordenan por tamaño descendente: la primera es la "mejor" copia (se conserva
 * premarcada en la UI).
 */
object DuplicateFinder {
    /** Dos copias de la misma canción pueden diferir hasta 2 s de duración. */
    private const val DURATION_TOLERANCE_MS = 2_000L

    private val bracketTags = Regex("""[\(\[\{][^\)\]\}]*[\)\]\}]""")
    private val noiseTags = Regex(
        """\b(feat|ft|featuring|remaster|remastered|live|en\s+vivo|version|edit)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val spaces = Regex("""\s+""")

    fun find(tracks: List<Track>): List<DuplicateGroup> {
        if (tracks.size < 2) return emptyList()

        val groups = mutableListOf<DuplicateGroup>()
        val bySong = tracks
            .filter { it.title.isNotBlank() }
            .groupBy { "${normalize(it.title)}|${normalize(it.artist)}" }

        for ((base, items) in bySong) {
            // Ordenar por duración y encadenar copias dentro de la tolerancia.
            val sorted = items.sortedBy { it.durationMs }
            var chain = mutableListOf<Track>()

            fun flush() {
                if (chain.size >= 2) {
                    val bucket = Math.round(chain.first().durationMs / 1000.0)
                    groups += DuplicateGroup(
                        key = "$base|$bucket",
                        tracks = chain.sortedWith(
                            compareByDescending<Track> { it.sizeBytes }
                                .thenBy { it.title.lowercase() }
                                .thenBy { it.key },
                        ),
                    )
                }
                chain = mutableListOf()
            }

            for (track in sorted) {
                if (chain.isEmpty()) {
                    chain = mutableListOf(track)
                    continue
                }
                if (track.durationMs - chain.first().durationMs <= DURATION_TOLERANCE_MS) {
                    chain.add(track)
                } else {
                    flush()
                    chain = mutableListOf(track)
                }
            }
            flush()
        }

        return groups.sortedWith(
            compareByDescending<DuplicateGroup> { it.tracks.size }
                .thenBy { normalize(it.tracks.first().title) }
                .thenBy { it.key },
        )
    }

    /**
     * Minúsculas, sin espacios sobrantes y sin etiquetas entre corchetes que no
     * aportan identidad a la canción: "(feat. …)", "[Remastered 2011]", "(Live)".
     */
    private fun normalize(raw: String?): String {
        val value = raw.orEmpty().lowercase().trim()
        if (value.isEmpty()) return ""
        val stripped = bracketTags.replace(value) { match ->
            if (noiseTags.containsMatchIn(match.value)) " " else match.value
        }
        return spaces.replace(stripped, " ").trim()
    }
}
