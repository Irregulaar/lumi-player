package com.lumi.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.lumi.player.data.db.DownloadEntity
import com.lumi.player.data.model.DownloadKind
import com.lumi.player.data.model.DownloadStatus
import com.lumi.player.data.yt.EnginePhase
import com.lumi.player.data.yt.EngineState
import com.lumi.player.ui.i18n.tr
import com.lumi.player.ui.components.EmptyState
import com.lumi.player.ui.components.InlineSpinner
import com.lumi.player.ui.components.LumiCard
import com.lumi.player.ui.components.LumiPrimaryButton
import com.lumi.player.ui.components.MonoLabel
import com.lumi.player.ui.components.RoundIconButton
import com.lumi.player.ui.components.ScreenTitle
import com.lumi.player.ui.components.SectionHeader
import com.lumi.player.ui.theme.LumiDanger
import com.lumi.player.ui.theme.LumiInk
import com.lumi.player.ui.theme.LumiMint
import com.lumi.player.ui.theme.LumiMuted
import com.lumi.player.ui.theme.LumiMutedDim
import com.lumi.player.ui.theme.LumiPink
import com.lumi.player.ui.theme.LumiSurfaceHigh
import com.lumi.player.ui.theme.LumiText
import com.lumi.player.util.formatEta
import com.lumi.player.util.formatShortDate
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    downloads: List<DownloadEntity>,
    engine: EngineState,
    onUpdateEngine: () -> Unit,
    onCancel: (String) -> Unit,
    onRetry: (String) -> Unit,
    onDelete: (String) -> Unit,
    paused: Boolean = false,
    onPauseAll: () -> Unit = {},
    onResumeAll: () -> Unit = {},
    onStopAll: () -> Unit = {},
    onRetryAllFailed: () -> Unit = {},
    onDeleteAllFailed: () -> Unit = {},
    onPlayEntity: (DownloadEntity) -> Unit,
    onOpenSearch: () -> Unit,
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val active = downloads.filter {
        it.status == DownloadStatus.QUEUED ||
            it.status == DownloadStatus.DOWNLOADING ||
            it.status == DownloadStatus.PROCESSING ||
            it.status == DownloadStatus.PAUSED
    }
    val running = active.filter { it.status != DownloadStatus.PAUSED }
    val pausedItems = active.filter { it.status == DownloadStatus.PAUSED }
    val completed = downloads.filter { it.status == DownloadStatus.COMPLETED }
    val failed = downloads.filter {
        it.status == DownloadStatus.FAILED || it.status == DownloadStatus.CANCELED
    }
    var deleteTarget by remember { mutableStateOf<DownloadEntity?>(null) }
    var confirmStopAll by remember { mutableStateOf(false) }
    var confirmDeleteAllFailed by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundIconButton(
                    icon = Icons.Rounded.ArrowBack,
                    contentDescription = tr("Volver"),
                    onClick = onBack,
                )
            }
            Spacer(Modifier.height(6.dp))
            ScreenTitle(
                eyebrow = tr("Descargas"),
                title = tr("Tu música nueva"),
                subtitle = tr("Archivos guardados en Música/Lumi o Videos/Lumi."),
                actions = {
                    if (engine.phase == EnginePhase.READY) {
                        RoundIconButton(
                            icon = Icons.Rounded.SystemUpdateAlt,
                            contentDescription = tr("Actualizar motor"),
                            onClick = onUpdateEngine,
                            tint = LumiPink,
                            background = LumiPink.copy(alpha = 0.13f),
                        )
                    }
                },
            )
            Spacer(Modifier.height(16.dp))
            EngineRow(engine = engine, onUpdate = onUpdateEngine)
            Spacer(Modifier.height(10.dp))
            Text(
                text = tr("Descargá solo contenido propio o con permiso. El uso de YouTube está sujeto a sus términos."),
                style = MaterialTheme.typography.labelSmall,
                color = LumiMutedDim,
            )
            Spacer(Modifier.height(20.dp))
        }

        if (active.isNotEmpty()) {
            item {
                SectionHeader(label = tr("En curso") + " · ${active.size}")
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (active.isNotEmpty()) {
                        BulkActionPill(
                            text = tr("Detener todo"),
                            icon = Icons.Rounded.Stop,
                            tint = LumiDanger,
                            onClick = { confirmStopAll = true },
                        )
                    }
                    if (running.isNotEmpty() && !paused) {
                        BulkActionPill(
                            text = tr("Pausar todo"),
                            icon = Icons.Rounded.Pause,
                            tint = LumiText,
                            onClick = onPauseAll,
                        )
                    }
                    if (paused || pausedItems.isNotEmpty()) {
                        BulkActionPill(
                            text = tr("Reanudar todo"),
                            icon = Icons.Rounded.PlayArrow,
                            tint = LumiMint,
                            onClick = onResumeAll,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            items(active, key = { "active-${it.id}" }) { entity ->
                ActiveDownloadCard(
                    entity = entity,
                    onCancel = { onCancel(entity.id) },
                )
            }
            item { Spacer(Modifier.height(16.dp)) }
        }

        if (failed.isNotEmpty()) {
            item {
                SectionHeader(label = tr("Con problemas"))
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BulkActionPill(
                        text = tr("Reintentar todo"),
                        icon = Icons.Rounded.Refresh,
                        tint = LumiPink,
                        onClick = onRetryAllFailed,
                    )
                    BulkActionPill(
                        text = tr("Borrar todo"),
                        icon = Icons.Rounded.Delete,
                        tint = LumiDanger,
                        onClick = { confirmDeleteAllFailed = true },
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
            items(failed, key = { "failed-${it.id}" }) { entity ->
                FailedDownloadCard(
                    entity = entity,
                    onRetry = { onRetry(entity.id) },
                    onDelete = { deleteTarget = entity },
                )
            }
            item { Spacer(Modifier.height(16.dp)) }
        }

        if (completed.isNotEmpty()) {
            item {
                SectionHeader(label = tr("Listas") + " · ${completed.size}")
                Spacer(Modifier.height(8.dp))
            }
            items(completed, key = { "done-${it.id}" }) { entity ->
                CompletedDownloadCard(
                    entity = entity,
                    onPlay = { onPlayEntity(entity) },
                    onDelete = { deleteTarget = entity },
                )
            }
        }

        if (active.isEmpty() && completed.isEmpty() && failed.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Rounded.Download,
                    title = tr("Todavía no descargaste nada"),
                    text = tr("Buscá una canción o un video en YouTube y elegí el formato. Lumi lo guarda por vos."),
                    actionLabel = tr("Buscar en YouTube"),
                    onAction = onOpenSearch,
                    actionIcon = Icons.Rounded.PlayArrow,
                )
            }
        }
    }

    val target = deleteTarget
    if (target != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = com.lumi.player.ui.theme.LumiSurface,
            titleContentColor = LumiText,
            textContentColor = LumiMuted,
            title = { Text(tr("¿Borrar descarga?")) },
            text = {
                Text(
                    tr("Se eliminará «%s» del teléfono y de la biblioteca de Lumi.").format(target.title),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(target.id)
                        deleteTarget = null
                    },
                ) {
                    Text(tr("Borrar"), color = LumiDanger)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(tr("Cancelar"), color = LumiMuted)
                }
            },
        )
    }

    if (confirmStopAll) {
        AlertDialog(
            onDismissRequest = { confirmStopAll = false },
            containerColor = com.lumi.player.ui.theme.LumiSurface,
            titleContentColor = LumiText,
            textContentColor = LumiMuted,
            title = { Text(tr("¿Detener todas las descargas?")) },
            text = {
                Text(
                    tr("Se cancelan las descargas en curso y las pausadas. Van a quedar en «Con problemas» para reintentarlas cuando quieras."),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmStopAll = false
                        onStopAll()
                    },
                ) {
                    Text(tr("Detener todo"), color = LumiDanger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmStopAll = false }) {
                    Text(tr("Cancelar"), color = LumiMuted)
                }
            },
        )
    }

    if (confirmDeleteAllFailed) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAllFailed = false },
            containerColor = com.lumi.player.ui.theme.LumiSurface,
            titleContentColor = LumiText,
            textContentColor = LumiMuted,
            title = { Text(tr("¿Borrar las descargas con problemas?")) },
            text = {
                Text(
                    tr("Se eliminarán %d descargas de la lista y del teléfono. Esta acción no se puede deshacer.")
                        .format(failed.size),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDeleteAllFailed = false
                        onDeleteAllFailed()
                    },
                ) {
                    Text(tr("Borrar todo"), color = LumiDanger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteAllFailed = false }) {
                    Text(tr("Cancelar"), color = LumiMuted)
                }
            },
        )
    }
}

/** Acción masiva compacta (detener / pausar / reanudar / reintentar / borrar todo). */
@Composable
private fun BulkActionPill(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    tint: androidx.compose.ui.graphics.Color = LumiMuted,
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(LumiSurfaceHigh)
            .clickable(onClick = onClick)
            .padding(start = 11.dp, end = 13.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
        )
    }
}

@Composable
private fun EngineRow(engine: EngineState, onUpdate: () -> Unit) {
    LumiCard(contentPadding = PaddingValues(13.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val color = when (engine.phase) {
                EnginePhase.READY -> LumiMint
                EnginePhase.ERROR -> LumiPink
                else -> LumiMutedDim
            }
            Box(Modifier.size(7.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = when (engine.phase) {
                        EnginePhase.READY -> tr("Motor de descargas listo")
                        EnginePhase.PREPARING -> tr("Preparando motor…")
                        EnginePhase.UPDATING -> tr("Actualizando yt-dlp…")
                        EnginePhase.ERROR -> tr("Motor con problemas")
                        EnginePhase.IDLE -> tr("Motor de descargas")
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = LumiText,
                )
                Text(
                    text = engine.version?.let { "yt-dlp $it" }
                        ?: engine.message.orEmpty().takeIf { it.isNotBlank() } ?: tr("Se prepara al descargar."),
                    style = MaterialTheme.typography.labelSmall,
                    color = LumiMutedDim,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            when (engine.phase) {
                EnginePhase.PREPARING, EnginePhase.UPDATING -> InlineSpinner(Modifier.padding(6.dp))
                EnginePhase.READY -> IconButton(onClick = onUpdate, modifier = Modifier.size(34.dp)) {
                    Icon(
                        Icons.Rounded.SystemUpdateAlt,
                        contentDescription = tr("Actualizar motor"),
                        tint = LumiMuted,
                        modifier = Modifier.size(17.dp),
                    )
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun ActiveDownloadCard(entity: DownloadEntity, onCancel: () -> Unit) {
    val processing = entity.status == DownloadStatus.PROCESSING
    val queued = entity.status == DownloadStatus.QUEUED
    val pausedStatus = entity.status == DownloadStatus.PAUSED
    val text = when {
        pausedStatus -> tr("Pausada")
        queued -> tr("En cola")
        processing -> if (entity.kind == DownloadKind.AUDIO) tr("Convirtiendo a MP3…") else tr("Uniendo video…")
        else -> buildString {
            append(tr("Descargando") + " ${entity.progress}%")
            val eta = formatEta(entity.etaSeconds)
            if (eta.isNotBlank()) append(" · $eta")
        }
    }
    LumiCard(contentPadding = PaddingValues(13.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DownloadThumbnail(entity, Modifier.size(50.dp))
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = entity.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = LumiText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (entity.kind == DownloadKind.AUDIO) "MP3" else entity.quality,
                        style = MaterialTheme.typography.labelSmall,
                        color = LumiPink,
                    )
                    if (pausedStatus) {
                        Icon(
                            Icons.Rounded.Pause,
                            contentDescription = null,
                            tint = LumiMutedDim,
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .size(12.dp),
                        )
                        Text(
                            text = "  $text",
                            style = MaterialTheme.typography.labelSmall,
                            color = LumiMutedDim,
                        )
                    } else {
                        Text(
                            text = "  ·  $text",
                            style = MaterialTheme.typography.labelSmall,
                            color = LumiMutedDim,
                        )
                    }
                }
            }
            IconButton(onClick = onCancel, modifier = Modifier.size(36.dp)) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = tr("Cancelar descarga"),
                    tint = LumiMuted,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = {
                when {
                    pausedStatus -> (entity.progress / 100f).coerceIn(0f, 1f)
                    queued || processing -> 0.04f
                    else -> (entity.progress / 100f).coerceIn(0.02f, 1f)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape),
            color = if (pausedStatus) LumiMutedDim else LumiPink,
            trackColor = LumiSurfaceHigh,
        )
    }
}

@Composable
private fun FailedDownloadCard(
    entity: DownloadEntity,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
) {
    LumiCard(contentPadding = PaddingValues(13.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(LumiDanger.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = LumiDanger,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = entity.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = LumiText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = entity.error ?: if (entity.status == DownloadStatus.CANCELED) {
                        tr("Cancelada")
                    } else {
                        tr("No se pudo completar")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = LumiMutedDim,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onRetry, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.Refresh, contentDescription = tr("Reintentar"), tint = LumiPink, modifier = Modifier.size(19.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.Delete, contentDescription = tr("Eliminar"), tint = LumiMutedDim, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun CompletedDownloadCard(
    entity: DownloadEntity,
    onPlay: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onPlay)
            .padding(horizontal = 4.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DownloadThumbnail(entity, Modifier.size(54.dp))
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = entity.title,
                style = MaterialTheme.typography.titleSmall,
                color = LumiText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (entity.kind == DownloadKind.AUDIO) "MP3" else entity.quality,
                    style = MaterialTheme.typography.labelSmall,
                    color = LumiPink,
                )
                Text(
                    text = "  ·  ${formatShortDate(entity.updatedAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = LumiMutedDim,
                )
            }
        }
        IconButton(onClick = onPlay, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = tr("Reproducir"), tint = LumiPink, modifier = Modifier.size(22.dp))
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Rounded.Delete, contentDescription = tr("Eliminar"), tint = LumiMutedDim, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun DownloadThumbnail(entity: DownloadEntity, modifier: Modifier = Modifier) {
    val model = entity.artworkPath?.let { File(it) } ?: entity.thumbnailUrl
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(LumiSurfaceHigh),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (entity.kind == DownloadKind.AUDIO) {
                Icons.Rounded.PlayArrow
            } else {
                Icons.Rounded.Download
            },
            contentDescription = null,
            tint = LumiPink.copy(alpha = 0.5f),
            modifier = Modifier.size(20.dp),
        )
        if (model != null) {
            AsyncImage(
                model = model,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
