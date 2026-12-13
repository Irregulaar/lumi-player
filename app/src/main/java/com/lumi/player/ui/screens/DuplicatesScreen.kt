package com.lumi.player.ui.screens

import android.app.Activity
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CopyAll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumi.player.data.library.DuplicateFinder
import com.lumi.player.data.library.DuplicateGroup
import com.lumi.player.data.model.Track
import com.lumi.player.ui.components.Artwork
import com.lumi.player.ui.components.EmptyState
import com.lumi.player.ui.components.LumiPrimaryButton
import com.lumi.player.ui.components.RoundIconButton
import com.lumi.player.ui.components.ScreenTitle
import com.lumi.player.ui.i18n.tr
import com.lumi.player.ui.theme.LumiInk
import com.lumi.player.ui.theme.LumiMuted
import com.lumi.player.ui.theme.LumiMutedDim
import com.lumi.player.ui.theme.LumiPink
import com.lumi.player.ui.theme.LumiSurface
import com.lumi.player.ui.theme.LumiText
import com.lumi.player.util.formatBytes
import com.lumi.player.util.formatDuration

/**
 * Pantalla de limpieza: agrupa las canciones repetidas de la biblioteca y
 * ofrece borrar los archivos sobrantes con el diálogo de sistema de MediaStore.
 *
 * Cada grupo deja premarcadas todas las copias menos la primera (la de mayor
 * tamaño), así borrar lo repetido requiere un solo toque.
 */
@Composable
fun DuplicatesScreen(
    tracks: List<Track>,
    onBack: () -> Unit,
    onDeleted: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val groups = remember(tracks) { DuplicateFinder.find(tracks) }

    // Premarca todas las copias salvo la primera de cada grupo (la mejor).
    val defaultSelection = remember(groups) {
        groups.flatMap { group -> group.tracks.drop(1) }.map { it.key }.toSet()
    }
    var selectedKeys by remember(groups) { mutableStateOf(defaultSelection) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var pendingUris by remember { mutableStateOf<List<String>>(emptyList()) }

    // Hoisted: tr() es @Composable y no se puede llamar dentro de requestDelete().
    val deleteUnsupportedMsg = tr("Tu versión de Android no permite borrar desde la app")
    val deleteFailedMsg = tr("No se pudo borrar")

    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val requested = pendingUris
        pendingUris = emptyList()
        if (result.resultCode == Activity.RESULT_OK && requested.isNotEmpty()) {
            selectedKeys = emptySet()
            onDeleted(requested)
        }
    }

    fun requestDelete(toDelete: List<Track>) {
        if (toDelete.isEmpty()) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            Toast.makeText(context, deleteUnsupportedMsg, Toast.LENGTH_SHORT).show()
            return
        }
        try {
            pendingUris = toDelete.map { it.uri }
            val uris = toDelete.map { Uri.parse(it.uri) }
            val request = MediaStore.createDeleteRequest(context.contentResolver, uris)
            deleteLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
        } catch (_: Exception) {
            pendingUris = emptyList()
            Toast.makeText(context, deleteFailedMsg, Toast.LENGTH_SHORT).show()
        }
    }

    val selectedTracks = remember(groups, selectedKeys) {
        groups.flatMap { it.tracks }.filter { it.key in selectedKeys }
    }
    val totalCopies = groups.sumOf { it.tracks.size }
    val summary = if (groups.isEmpty()) {
        tr("Todo limpio por acá")
    } else {
        "${groups.size} ${tr("grupos")} · $totalCopies ${tr("archivos")}"
    }
    val confirmText = tr(
        "Se eliminarán %d archivos de tu teléfono. Esta acción no se puede deshacer.",
    ).format(selectedTracks.size)

    Box(modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                RoundIconButton(
                    icon = Icons.Rounded.ArrowBack,
                    contentDescription = tr("Volver"),
                    onClick = onBack,
                )
                Spacer(Modifier.height(10.dp))
                ScreenTitle(
                    eyebrow = tr("Biblioteca"),
                    title = tr("Duplicados"),
                    subtitle = summary,
                )
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 4.dp,
                    bottom = if (groups.isEmpty()) 30.dp else 110.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (groups.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Rounded.CopyAll,
                            title = tr("No se encontraron duplicados"),
                            text = tr(
                                "Tu biblioteca no tiene canciones repetidas. Si agregás música nueva, volvé a revisar.",
                            ),
                        )
                    }
                } else {
                    groups.forEachIndexed { index, group ->
                        item(key = "group-$index") {
                            DuplicateGroupHeader(group)
                        }
                        items(group.tracks, key = { "track-$index-${it.key}" }) { track ->
                            DuplicateTrackRow(
                                track = track,
                                checked = track.key in selectedKeys,
                                onToggle = {
                                    selectedKeys = if (track.key in selectedKeys) {
                                        selectedKeys - track.key
                                    } else {
                                        selectedKeys + track.key
                                    }
                                },
                            )
                        }
                        item(key = "gap-$index") {
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
            }
        }

        if (groups.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(LumiSurface.copy(alpha = 0.97f))
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                LumiPrimaryButton(
                    text = "${tr("Borrar seleccionados")} (${selectedTracks.size})",
                    onClick = { showDeleteConfirm = true },
                    enabled = selectedTracks.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (showDeleteConfirm) {
        LibraryConfirmDialog(
            title = tr("¿Borrar archivos duplicados?"),
            text = confirmText,
            confirmLabel = tr("Borrar"),
            onConfirm = {
                showDeleteConfirm = false
                requestDelete(selectedTracks)
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }
}

@Composable
private fun DuplicateGroupHeader(group: DuplicateGroup) {
    val lead = group.tracks.first()
    val totalBytes = group.tracks.sumOf { it.sizeBytes }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 2.dp),
    ) {
        Text(
            text = lead.displayTitle,
            style = MaterialTheme.typography.titleMedium,
            color = LumiText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = buildString {
                append(lead.displayArtist)
                append(" · ")
                append("${group.tracks.size} ${tr("copias")}")
                if (totalBytes > 0L) {
                    append(" · ")
                    append(formatBytes(totalBytes))
                }
            },
            style = MaterialTheme.typography.bodySmall,
            color = LumiMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DuplicateTrackRow(
    track: Track,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (checked) LumiPink.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(onClick = onToggle)
            .padding(horizontal = 6.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(
            track = track,
            modifier = Modifier.size(46.dp),
            corner = 13.dp,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.displayTitle,
                style = MaterialTheme.typography.titleSmall,
                color = LumiText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle(track),
                style = MaterialTheme.typography.bodySmall,
                color = LumiMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Checkbox(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = CheckboxDefaults.colors(
                checkedColor = LumiPink,
                checkmarkColor = LumiInk,
                uncheckedColor = LumiMutedDim,
            ),
        )
    }
}

/** "Artista · 3:21 · 4,2 MB · Carpeta" a partir del track y de su uri. */
private fun subtitle(track: Track): String = buildString {
    append(track.displayArtist)
    append(" · ")
    append(formatDuration(track.durationMs))
    if (track.sizeBytes > 0L) {
        append(" · ")
        append(formatBytes(track.sizeBytes))
    }
    val folder = folderHint(track.uri)
    if (folder.isNotBlank()) {
        append(" · ")
        append(folder)
    }
}

/**
 * Carpeta de origen, mejor esfuerzo: penúltimo segmento de la ruta. Con uri de
 * MediaStore ("content://media/external/audio/media/123") cae en el segmento
 * contenedor; con rutas reales devuelve la carpeta del archivo.
 */
private fun folderHint(uri: String): String {
    val path = uri
        .substringBefore('?')
        .trimEnd('/')
        .substringBeforeLast('/', missingDelimiterValue = "")
    if (path.isBlank()) return ""
    val segment = path.substringAfterLast('/')
    return runCatching { Uri.decode(segment) }.getOrDefault(segment).trim()
}
