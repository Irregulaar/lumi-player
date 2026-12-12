package com.lumi.player.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumi.player.data.AppLanguage
import com.lumi.player.data.MediaPermissions
import com.lumi.player.data.library.DURATION_OPTIONS
import com.lumi.player.data.SettingsStore
import com.lumi.player.ui.i18n.tr
import com.lumi.player.ui.components.LumiBackground
import com.lumi.player.ui.components.LumiPrimaryButton
import com.lumi.player.ui.components.MonoLabel
import com.lumi.player.ui.theme.LumiBorder
import com.lumi.player.ui.theme.LumiBorderSoft
import com.lumi.player.ui.theme.LumiMint
import com.lumi.player.ui.theme.LumiMuted
import com.lumi.player.ui.theme.LumiMutedDim
import com.lumi.player.ui.theme.LumiPink
import com.lumi.player.ui.theme.LumiSurface
import com.lumi.player.ui.theme.LumiSurfaceHigh
import com.lumi.player.ui.theme.LumiText
import com.lumi.player.ui.theme.LumiThemePreset
import com.lumi.player.ui.theme.palettePreview

/**
 * Modal de primera vez: tema, duración mínima de la biblioteca, animaciones y permisos.
 */
@Composable
fun OnboardingModal(
    settings: SettingsStore,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val theme by settings.theme.state.collectAsStateWithLifecycle()
    val language by settings.language.state.collectAsStateWithLifecycle()
    val minDuration by settings.minDurationMs.state.collectAsStateWithLifecycle()
    val strictMetadata by settings.strictMetadata.state.collectAsStateWithLifecycle()
    val reduceAnimations by settings.reduceAnimations.state.collectAsStateWithLifecycle()

    var mediaGranted by remember {
        mutableStateOf(MediaPermissions.hasAnyPermission(context))
    }
    var notificationsGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < 33 ||
                androidx.core.content.ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED,
        )
    }

    val mediaLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        mediaGranted = MediaPermissions.hasAnyPermission(context)
    }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        notificationsGranted = true
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LumiSurface),
    ) {
        LumiBackground()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 16.dp),
        ) {
            // ---- encabezado -------------------------------------------------
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(com.lumi.player.ui.theme.LumiInk),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(com.lumi.player.R.mipmap.ic_launcher_foreground),
                        contentDescription = "Lumi",
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    MonoLabel(text = tr("Bienvenido a"), color = LumiMutedDim)
                    Text(
                        text = "Lumi",
                        style = MaterialTheme.typography.headlineMedium,
                        color = LumiText,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = tr("Configurá lo principal en un minuto. Podés cambiar todo después en Ajustes."),
                style = MaterialTheme.typography.bodyMedium,
                color = LumiMuted,
            )

            // ---- tema --------------------------------------------------------
            Spacer(Modifier.height(24.dp))
            SectionTitle(tr("1 · Tema visual"), tr("Elegí el color de la app"))
            Spacer(Modifier.height(10.dp))
            LumiThemePreset.entries.chunked(2).forEach { rowPresets ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rowPresets.forEach { preset ->
                        ThemeTile(
                            preset = preset,
                            selected = theme == preset,
                            onClick = { settings.theme.set(preset) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (rowPresets.size == 1) Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
            }

            // ---- idioma ------------------------------------------------------
            Spacer(Modifier.height(18.dp))
            MonoLabel(text = tr("Idioma"), color = LumiMuted)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppLanguage.entries.forEach { option ->
                    FilterChipLike(
                        text = option.nativeLabel,
                        selected = language == option,
                        onClick = { settings.language.set(option) },
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = tr("La app cambia al idioma elegido al instante."),
                style = MaterialTheme.typography.labelSmall,
                color = LumiMutedDim,
            )

            // ---- duración mínima -------------------------------------------
            Spacer(Modifier.height(12.dp))
            SectionTitle(
                tr("2 · Biblioteca"),
                tr("Ignora audios cortos: notas de voz, videos sueltos, etc."),
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DURATION_OPTIONS.forEach { option ->
                    FilterChipLike(
                        text = tr(option.label),
                        selected = minDuration == option.ms,
                        onClick = { settings.minDurationMs.set(option.ms) },
                    )
                }
            }

            // ---- metadatos completos -----------------------------------------
            Spacer(Modifier.height(16.dp))
            LumiOptionRow(
                title = tr("Exigir metadatos completos"),
                subtitle = tr("Recomendado: mostrá solo música de verdad"),
            ) {
                Switch(
                    checked = strictMetadata,
                    onCheckedChange = { settings.strictMetadata.set(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = com.lumi.player.ui.theme.LumiInk,
                        checkedTrackColor = LumiPink,
                        uncheckedThumbColor = LumiMuted,
                        uncheckedTrackColor = LumiSurfaceHigh,
                    ),
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = tr(
                    "Oculta notas de voz, audios de WhatsApp o Telegram y videos sueltos " +
                        "que no tienen un artista ni un álbum reales. Sin esta opción, esos " +
                        "archivos aparecen mezclados con tu música en la biblioteca.",
                ),
                style = MaterialTheme.typography.bodySmall,
                color = LumiMutedDim,
            )

            // ---- animaciones -------------------------------------------------
            Spacer(Modifier.height(20.dp))
            SectionTitle(tr("3 · Movimiento"), tr("Transiciones y efectos suaves"))
            Spacer(Modifier.height(6.dp))
            LumiOptionRow(
                title = tr("Animaciones suaves"),
                subtitle = tr("Desactivá todo el movimiento si lo preferís"),
            ) {
                Switch(
                    checked = !reduceAnimations,
                    onCheckedChange = { settings.reduceAnimations.set(!it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = com.lumi.player.ui.theme.LumiInk,
                        checkedTrackColor = LumiPink,
                        uncheckedThumbColor = LumiMuted,
                        uncheckedTrackColor = LumiSurfaceHigh,
                    ),
                )
            }

            // ---- permisos -----------------------------------------------------
            Spacer(Modifier.height(20.dp))
            SectionTitle(tr("4 · Permisos"), tr("Necesarios para reproducir tu música"))
            Spacer(Modifier.height(6.dp))
            PermissionRow(
                icon = Icons.Rounded.FolderOpen,
                title = tr("Archivos de audio y video"),
                granted = mediaGranted,
                actionLabel = if (mediaGranted) tr("Otorgado") else tr("Permitir"),
                onAction = {
                    mediaLauncher.launch(MediaPermissions.requiredPermissions())
                },
            )
            PermissionRow(
                icon = Icons.Rounded.Notifications,
                title = tr("Notificaciones"),
                granted = notificationsGranted,
                actionLabel = if (notificationsGranted) tr("Otorgado") else tr("Permitir"),
                onAction = {
                    if (Build.VERSION.SDK_INT >= 33) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
                show = Build.VERSION.SDK_INT >= 33,
            )

            Spacer(Modifier.height(26.dp))
            LumiPrimaryButton(
                text = tr("Empezar"),
                onClick = { settings.finishOnboarding() },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    MonoLabel(text = title, color = LumiPink)
    Spacer(Modifier.height(3.dp))
    Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = LumiMutedDim,
    )
}

@Composable
private fun ThemeTile(
    preset: LumiThemePreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val preview = palettePreview(preset)
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = modifier
                        .clip(shape)
            .background(preview.surface)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) preview.accent else preview.bgDeep,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(preview.accent),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = preview.accent,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = tr(preset.label),
                style = MaterialTheme.typography.titleSmall,
                color = preview.text,
                maxLines = 1,
            )
            Text(
                text = if (preset.isLight) tr("Tema claro") else tr("Tema oscuro"),
                style = MaterialTheme.typography.labelSmall,
                color = preview.muted,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun FilterChipLike(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = CircleShape
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) LumiPink else LumiSurfaceHigh)
            .border(
                width = 1.dp,
                color = if (selected) Color.Transparent else LumiBorderSoft,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 9.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) com.lumi.player.ui.theme.LumiInk else LumiMuted,
        )
    }
}

@Composable
private fun LumiOptionRow(
    title: String,
    subtitle: String,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(LumiSurfaceHigh.copy(alpha = 0.45f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = LumiText,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = LumiMutedDim,
            )
        }
        trailing()
    }
}

@Composable
private fun PermissionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
    show: Boolean = true,
) {
    if (!show) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(LumiSurfaceHigh.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (granted) LumiMint else LumiMuted,
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(Modifier.width(11.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = LumiText,
            modifier = Modifier.weight(1f),
        )
        if (granted) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = LumiMint,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = tr("Listo"),
                    style = MaterialTheme.typography.labelMedium,
                    color = LumiMint,
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(LumiPink.copy(alpha = 0.16f))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 13.dp, vertical = 8.dp),
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = LumiPink,
                )
            }
        }
    }
}
