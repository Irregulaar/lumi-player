package com.lumi.player.data.library

data class LibrarySelection(
    val clause: String,
    val args: List<String>,
)

/**
 * Construye la cláusula SQL común de escaneo de biblioteca:
 * duración mínima + carpetas excluidas (ej. WhatsApp, Telegram, Grabaciones).
 * Función pura para poder testearla en la JVM.
 */
fun buildLibrarySelection(
    baseClause: String,
    minDurationMs: Long,
    excludedFolders: Set<String>,
    maxDurationMs: Long = 0L,
    durationColumn: String = "duration",
    pathColumn: String = "data",
): LibrarySelection {
    val args = mutableListOf<String>()
    var clause = baseClause

    if (minDurationMs > 0) {
        clause += " AND $durationColumn >= ?"
        args += minDurationMs.toString()
    }

    if (maxDurationMs > 0) {
        clause += " AND $durationColumn <= ?"
        args += maxDurationMs.toString()
    }

    excludedFolders
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .sorted()
        .forEach { folder ->
            clause += " AND $pathColumn NOT LIKE ?"
            args += "%/$folder/%"
        }

    return LibrarySelection(clause = clause, args = args)
}
