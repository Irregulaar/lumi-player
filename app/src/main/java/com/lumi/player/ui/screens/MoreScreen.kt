package com.lumi.player.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CopyAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumi.player.ui.i18n.tr
import com.lumi.player.widget.LumiWidgetProvider
import com.lumi.player.ui.components.ScreenTitle
import com.lumi.player.ui.theme.LumiMuted
import com.lumi.player.ui.theme.LumiMutedDim
import com.lumi.player.ui.theme.LumiPink
import com.lumi.player.ui.theme.LumiSurfaceHigh
import com.lumi.player.ui.theme.LumiText

private data class MoreCategory(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val onClick: (() -> Unit)?,
)

@Composable
fun MoreScreen(
    onOpenStats: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTimer: (() -> Unit)? = null,
    onOpenWidgets: (() -> Unit)? = null,
    onOpenDuplicates: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val widgetsSubtitle = tr("Control rápido en tu pantalla de inicio")
    val widgetsFallback = tr("Mantén presionada la pantalla de inicio, elige «Widgets» y añade Lumi")
    // Si nadie inyecta onOpenWidgets, ofrecemos el pin nativo del widget.
    val widgetsAction: () -> Unit = onOpenWidgets ?: {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val provider = ComponentName(appContext, LumiWidgetProvider::class.java)
        val requested = runCatching {
            if (manager.isRequestPinAppWidgetSupported) {
                manager.requestPinAppWidget(provider, null, null)
            } else {
                false
            }
        }.getOrDefault(false)
        if (!requested) {
            Toast.makeText(context, widgetsFallback, Toast.LENGTH_LONG).show()
        }
    }

    val categories = listOf(
        MoreCategory(
            title = tr("Estadísticas"),
            subtitle = tr("Tiempo escuchado, tops y gráficos"),
            icon = Icons.Rounded.BarChart,
            onClick = onOpenStats,
        ),
        MoreCategory(
            title = tr("Descargas"),
            subtitle = tr("Cola de descargas de YouTube"),
            icon = Icons.Rounded.Download,
            onClick = onOpenDownloads,
        ),
        MoreCategory(
            title = tr("Duplicados"),
            subtitle = tr("Encontrá canciones repetidas en tu biblioteca"),
            icon = Icons.Rounded.CopyAll,
            onClick = onOpenDuplicates,
        ),
        MoreCategory(
            title = tr("Temporizador"),
            subtitle = if (onOpenTimer == null) tr("Próximamente") else tr("Apagado cronometrado"),
            icon = Icons.Rounded.Timer,
            onClick = onOpenTimer,
        ),
        MoreCategory(
            title = tr("Widgets"),
            subtitle = widgetsSubtitle,
            icon = Icons.Rounded.Widgets,
            onClick = widgetsAction,
        ),
        MoreCategory(
            title = tr("Ajustes"),
            subtitle = tr("Tema, idioma, archivos y más"),
            icon = Icons.Rounded.Settings,
            onClick = onOpenSettings,
        ),
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 30.dp),
    ) {
        item {
            ScreenTitle(
                eyebrow = tr("Menú"),
                title = tr("Más"),
                subtitle = tr("Todo lo demás vive acá"),
            )
            Spacer(Modifier.size(18.dp))
        }

        items(categories) { category ->
            MoreCategoryRow(category = category)
            Spacer(Modifier.size(4.dp))
        }

        item {
            Spacer(Modifier.size(16.dp))
            Text(
                text = tr("Lumi · reproductor local + descargas"),
                style = MaterialTheme.typography.labelSmall,
                color = LumiMutedDim,
            )
        }
    }
}

@Composable
private fun MoreCategoryRow(category: MoreCategory) {
    val onClick = category.onClick
    val enabled = onClick != null

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(LumiSurfaceHigh.copy(alpha = 0.4f))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(LumiPink.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                category.icon,
                contentDescription = null,
                tint = if (enabled) LumiPink else LumiMutedDim,
                modifier = Modifier.size(21.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = category.title,
                style = MaterialTheme.typography.titleLarge,
                color = if (enabled) LumiText else LumiMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = category.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (enabled) LumiMuted else LumiMutedDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (enabled) {
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = LumiMutedDim,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
