package com.lumi.player.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.lumi.player.data.model.Track
import com.lumi.player.ui.theme.JetBrainsMono
import com.lumi.player.ui.theme.LumiBorder
import com.lumi.player.ui.theme.LumiBorderSoft
import com.lumi.player.ui.i18n.tr
import com.lumi.player.R
import com.lumi.player.ui.theme.LumiBg
import com.lumi.player.ui.theme.LumiInk
import com.lumi.player.ui.theme.LumiBgDeep
import com.lumi.player.ui.theme.LumiLavender
import com.lumi.player.ui.theme.LumiMint
import com.lumi.player.ui.theme.LumiMuted
import com.lumi.player.ui.theme.LumiMutedDim
import com.lumi.player.ui.theme.LumiPink
import com.lumi.player.ui.theme.LumiPinkDeep
import com.lumi.player.ui.theme.LumiPinkSoft
import com.lumi.player.ui.theme.LumiSurface
import com.lumi.player.ui.theme.LumiSurfaceHigh
import com.lumi.player.ui.theme.LumiSurfaceSoft
import com.lumi.player.ui.theme.LumiText
import com.lumi.player.util.formatDuration

@Composable
fun LumiBackground(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(LumiBgDeep, LumiBg, LumiBg),
                startY = 0f,
                endY = size.height,
            ),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(LumiPink.copy(alpha = 0.15f), Color.Transparent),
                center = Offset(size.width * 0.95f, size.height * 0.02f),
                radius = size.width * 0.9f,
            ),
            radius = size.width * 0.9f,
            center = Offset(size.width * 0.95f, size.height * 0.02f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(LumiLavender.copy(alpha = 0.08f), Color.Transparent),
                center = Offset(size.width * 0.02f, size.height * 0.38f),
                radius = size.width * 0.7f,
            ),
            radius = size.width * 0.7f,
            center = Offset(size.width * 0.02f, size.height * 0.38f),
        )
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, LumiBgDeep.copy(alpha = 0.8f)),
                startY = size.height * 0.65f,
                endY = size.height,
            ),
        )
    }
}

@Composable
fun BrandMark(size: Dp = 42.dp) {
    val shape = RoundedCornerShape(size * 0.32f)
    Box(
        modifier = Modifier
            .size(size)
            .shadow(
                14.dp,
                shape,
                ambientColor = LumiPink.copy(alpha = 0.5f),
                spotColor = LumiPink.copy(alpha = 0.6f),
            )
            .clip(shape)
            .background(LumiInk),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.mipmap.ic_launcher_foreground),
            contentDescription = "Lumi",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
fun BrandHeader(
    status: String,
    statusColor: Color,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrandMark()
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Lumi",
                style = MaterialTheme.typography.headlineSmall,
                color = LumiText,
            )
            MonoLabel(text = tr("música · descargas"), color = LumiMutedDim)
        }
        StatusPill(text = status, color = statusColor)
        Spacer(Modifier.width(4.dp))
        IconButton(onClick = onSettings) {
            Icon(Icons.Rounded.Settings, contentDescription = tr("Ajustes"), tint = LumiMuted)
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = LumiSurfaceHigh.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, LumiBorderSoft),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = text.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = LumiText,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun MonoLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = LumiMutedDim,
) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = color,
        modifier = modifier,
    )
}

@Composable
fun LumiCard(
    modifier: Modifier = Modifier,
    glow: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(26.dp)
    Surface(
        modifier = if (glow) {
            modifier.shadow(
                elevation = 26.dp,
                shape = shape,
                ambientColor = LumiPink.copy(alpha = 0.18f),
                spotColor = LumiPink.copy(alpha = 0.22f),
            )
        } else {
            modifier
        },
        shape = shape,
        color = LumiSurface.copy(alpha = 0.88f),
        border = BorderStroke(
            1.dp,
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.10f),
                    LumiBorderSoft.copy(alpha = 0.55f),
                    LumiBorder.copy(alpha = 0.4f),
                ),
            ),
        ),
    ) {
        Box(modifier = Modifier.padding(contentPadding)) {
            content()
        }
    }
}

@Composable
fun SectionHeader(
    label: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MonoLabel(text = label, modifier = Modifier.weight(1f))
        if (actionText != null && onAction != null) {
            Text(
                text = actionText,
                style = MaterialTheme.typography.labelMedium,
                color = LumiPink,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

/** Táctil con escala notoria al presionar + vibración corta (sin ripple). */
@Composable
fun Modifier.pressable(
    pressedScale: Float = 0.92f,
    onClick: () -> Unit,
): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(pressed) {
        if (pressed) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "pressScale",
    )
    return this
        .scale(scale)
        .clickable(
            interactionSource = interaction,
            indication = null,
            onClick = onClick,
        )
}

@Composable
fun GlowOrb(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
) {
    val pulse: Float = if (LumiMotion.enabled) {
        val transition = rememberInfiniteTransition(label = "orb")
        transition.animateFloat(
            initialValue = 0.6f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2400),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "pulse",
        ).value
    } else {
        1f
    }
    val orbPx = with(androidx.compose.ui.platform.LocalDensity.current) { size.toPx() }

    Box(
        modifier = modifier.size(size * 1.65f),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = orbPx * 0.78f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(LumiPink.copy(alpha = 0.16f * pulse), Color.Transparent),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
            drawCircle(
                color = LumiPink.copy(alpha = 0.07f + 0.04f * pulse),
                radius = orbPx * 0.62f,
                center = center,
            )
        }
        Box(
            modifier = Modifier
                .size(size)
                .shadow(
                    elevation = 30.dp,
                    shape = CircleShape,
                    ambientColor = LumiPink.copy(alpha = 0.65f),
                    spotColor = LumiPink.copy(alpha = 0.8f),
                )
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(LumiPinkSoft, LumiPink, LumiPinkDeep),
                    ),
                )
                .pressable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = LumiInk,
                modifier = Modifier.size(size * 0.42f),
            )
        }
    }
}

@Composable
fun LumiPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(
                if (enabled) {
                    Brush.linearGradient(listOf(LumiPinkSoft, LumiPink, LumiPinkDeep))
                } else {
                    Brush.linearGradient(listOf(LumiSurfaceHigh, LumiSurfaceSoft))
                },
            )
            .pressable(onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = LumiInk, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (enabled) LumiInk else LumiMuted,
        )
    }
}

@Composable
fun LumiGhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    Row(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(15.dp))
            .border(1.dp, LumiBorder, RoundedCornerShape(15.dp))
            .background(LumiSurfaceHigh.copy(alpha = 0.5f))
            .pressable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = LumiMuted, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = LumiText,
        )
    }
}

@Composable
fun ModePill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .height(70.dp)
            .clip(shape)
            .background(if (selected) LumiPink else LumiSurfaceHigh.copy(alpha = 0.55f))
            .border(1.dp, if (selected) Color.Transparent else LumiBorderSoft, shape)
            .pressable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) LumiInk else LumiMuted,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMono,
                fontSize = 9.sp,
            ),
            color = if (selected) LumiInk else LumiMuted,
            maxLines = 1,
        )
    }
}

@Composable
fun LumiFilterChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = CircleShape
    Surface(
        modifier = modifier
            .clip(shape)
            .pressable(onClick = onClick),
        shape = shape,
        color = if (selected) LumiPink else LumiSurfaceHigh.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, if (selected) Color.Transparent else LumiBorderSoft),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) LumiInk else LumiMuted,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            maxLines = 1,
        )
    }
}

@Composable
fun Artwork(
    track: Track,
    modifier: Modifier = Modifier,
    corner: Dp = 18.dp,
    showVideoBadge: Boolean = true,
) {
    val shape = RoundedCornerShape(corner)
    val model = track.artworkUri?.takeIf { it.isNotBlank() }
        ?: if (track.isVideo) track.uri else null
    BoxWithConstraints(
        modifier = modifier
            .clip(shape)
            .background(artworkGradient(track)),
    ) {
        val iconSize = (maxWidth * 0.3f).coerceAtLeast(22.dp)
        Icon(
            imageVector = if (track.isVideo) Icons.Rounded.Movie else Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.45f),
            modifier = Modifier
                .align(Alignment.Center)
                .size(iconSize),
        )
        if (model != null) {
            AsyncImage(
                model = model,
                contentDescription = track.displayTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (showVideoBadge && track.isVideo) {
            // En miniaturas chicas (filas de54dp) solo entra el ícono; en carátulas
            // grandes se muestra la etiqueta en una sola línea.
            val compact = maxWidth < 96.dp
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(if (compact) 4.dp else 7.dp)
                    .clip(CircleShape)
                    .background(LumiInk.copy(alpha = 0.72f))
                    .padding(horizontal = if (compact) 4.dp else 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = tr("Video"),
                    tint = LumiPink,
                    modifier = Modifier.size(if (compact) 10.dp else 11.dp),
                )
                if (!compact) {
                    Spacer(Modifier.width(2.dp))
                    Text(
                        "VIDEO",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.sp),
                        color = LumiText,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

private fun artworkGradient(track: Track): Brush {
    val palettes = listOf(
        listOf(LumiPinkDeep.copy(alpha = 0.55f), LumiSurfaceHigh, LumiInk),
        listOf(LumiLavender.copy(alpha = 0.35f), LumiSurfaceHigh, LumiInk),
        listOf(LumiMint.copy(alpha = 0.3f), LumiSurfaceHigh, LumiInk),
    )
    val palette = palettes[(track.key.hashCode() and Int.MAX_VALUE) % palettes.size]
    return Brush.linearGradient(
        colors = palette,
        start = Offset.Zero,
        end = Offset(600f, 600f),
    )
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun TrackRow(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) LumiPink.copy(alpha = 0.16f) else Color.Transparent)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 6.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(54.dp)) {
            Artwork(
                track = track,
                modifier = Modifier.fillMaxSize(),
                corner = 15.dp,
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(15.dp))
                        .background(LumiInk.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = tr("Seleccionada"),
                        tint = LumiPink,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.displayTitle,
                style = MaterialTheme.typography.titleMedium,
                color = if (isCurrent) LumiPink else LumiText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = track.displayArtist,
                    style = MaterialTheme.typography.bodySmall,
                    color = LumiMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Text(
                    text = "  ·  ${formatDuration(track.durationMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = LumiMutedDim,
                    maxLines = 1,
                )
            }
        }
        if (isCurrent && isPlaying) {
            PlayingBars()
            Spacer(Modifier.width(6.dp))
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(LumiPink),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = tr("Seleccionada"),
                    tint = LumiInk,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else {
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.size(38.dp),
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isFavorite) tr("Quitar de favoritos") else tr("Agregar a favoritos"),
                    tint = if (isFavorite) LumiPink else LumiMutedDim,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

@Composable
fun PlayingBars(modifier: Modifier = Modifier) {
    val transition = if (LumiMotion.enabled) {
        rememberInfiniteTransition(label = "bars")
    } else {
        null
    }
    val heights = listOf(0.5f, 1f, 0.7f)
    Row(
        modifier = modifier.height(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        heights.forEachIndexed { index, base ->
            val animated = if (transition != null) {
                transition.animateFloat(
                    initialValue = base * 0.35f,
                    targetValue = base,
                    animationSpec = infiniteRepeatable(
                        animation = tween(420 + index * 130),
                        repeatMode = RepeatMode.Reverse,
                    ),
                    label = "bar$index",
                ).value
            } else {
                base
            }
            Box(
                Modifier
                    .width(3.dp)
                    .height((16 * animated).dp)
                    .clip(CircleShape)
                    .background(LumiPink),
            )
        }
    }
}

@Composable
fun MiniPlayer(
    track: Track,
    isPlaying: Boolean,
    progress: Float,
    onOpen: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .background(LumiSurface.copy(alpha = 0.98f))
            .border(
                1.dp,
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.1f), LumiBorderSoft)),
                RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            )
            .clickable(onClick = onOpen),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(LumiBorderSoft),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .height(2.dp)
                    .background(LumiPink),
            )
        }
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Artwork(track, Modifier.size(44.dp), corner = 13.dp)
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(if (isPlaying) LumiMint else LumiMutedDim),
                    )
                    Spacer(Modifier.width(6.dp))
                    MonoLabel(
                        text = if (isPlaying) "playing" else "paused",
                        color = LumiMutedDim,
                    )
                }
                Text(
                    text = track.displayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = LumiText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onTogglePlay, modifier = Modifier.size(40.dp)) {
                Icon(
                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) tr("Pausar") else tr("Reproducir"),
                    tint = LumiPink,
                    modifier = Modifier.size(26.dp),
                )
            }
            IconButton(onClick = onNext, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.Rounded.SkipNext,
                    contentDescription = tr("Siguiente"),
                    tint = LumiMuted,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@Composable
fun LumiBottomBar(
    tabs: List<TabSpec>,
    selectedTab: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    showLabels: Boolean = true,
) {
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = LumiSurface.copy(alpha = 0.97f),
        border = BorderStroke(
            1.dp,
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f), LumiBorderSoft)),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 9.dp, bottom = 8.dp + bottomInset)
                .padding(horizontal = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Bounce-settle compartido por el pill y el icono de la barra.
            val navSpring = remember {
                spring<Color>(
                    dampingRatio = 0.75f,
                    stiffness = Spring.StiffnessMediumLow,
                )
            }
            val navScaleSpring = remember {
                spring<Float>(
                    dampingRatio = 0.75f,
                    stiffness = Spring.StiffnessMediumLow,
                )
            }
            tabs.forEach { tab ->
                val selected = tab.id == selectedTab
                val containerColor by animateColorAsState(
                    targetValue = if (selected) LumiPink else Color.Transparent,
                    animationSpec = navSpring,
                    label = "navContainer",
                )
                val iconTint by animateColorAsState(
                    targetValue = if (selected) LumiInk else LumiMuted,
                    animationSpec = tween(220),
                    label = "navIcon",
                )
                val labelColor by animateColorAsState(
                    targetValue = if (selected) LumiText else LumiMuted,
                    animationSpec = tween(220),
                    label = "navLabel",
                )
                val pillScale by animateFloatAsState(
                    targetValue = if (selected) 1f else 0.94f,
                    animationSpec = navScaleSpring,
                    label = "navPillScale",
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (selected) 1.06f else 1f,
                    animationSpec = navScaleSpring,
                    label = "navIconScale",
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .pressable { onSelect(tab.id) }
                        .padding(vertical = 3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (showLabels) 40.dp else 44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(containerColor)
                            .scale(pillScale),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = iconTint,
                            modifier = Modifier
                                .size(23.dp)
                                .scale(iconScale),
                        )
                    }
                    if (showLabels) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = tr(tab.label),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 11.sp,
                                letterSpacing = 0.2.sp,
                            ),
                            color = labelColor,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

data class TabSpec(
    val id: String,
    val label: String,
    val icon: ImageVector,
)

@Composable
fun ScreenTitle(
    eyebrow: String,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            MonoLabel(text = eyebrow, color = LumiPink)
            Spacer(Modifier.height(3.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.displaySmall,
                color = LumiText,
            )
            if (subtitle != null) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = LumiMuted,
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            actions()
        }
    }
}

@Composable
fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LumiMuted,
    background: Color = LumiSurfaceHigh.copy(alpha = 0.6f),
) {
    Box(
        modifier = modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(background)
            .border(1.dp, LumiBorderSoft, CircleShape)
            .pressable(pressedScale = 0.88f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    actionIcon: ImageVector? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 34.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(74.dp)
                .clip(CircleShape)
                .background(LumiSurfaceHigh.copy(alpha = 0.65f))
                .border(1.dp, LumiBorderSoft, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = LumiPink, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = LumiText,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = LumiMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 290.dp),
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(18.dp))
            LumiPrimaryButton(
                text = actionLabel,
                onClick = onAction,
                icon = actionIcon,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LumiSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    trailingIcon: ImageVector? = Icons.Rounded.Search,
    onTrailingClick: (() -> Unit)? = null,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyMedium,
                color = LumiMutedDim,
            )
        },
        leadingIcon = {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = LumiMutedDim, modifier = Modifier.size(20.dp))
        },
        trailingIcon = {
            if (trailingIcon != null) {
                IconButton(
                    onClick = {
                        keyboard?.hide()
                        if (onTrailingClick != null) onTrailingClick() else onSearch()
                    },
                ) {
                    Icon(trailingIcon, contentDescription = tr("Acción"), tint = LumiPink, modifier = Modifier.size(20.dp))
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        textStyle = MaterialTheme.typography.bodyMedium,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(
            onSearch = {
                keyboard?.hide()
                onSearch()
            },
        ),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = LumiSurface.copy(alpha = 0.9f),
            unfocusedContainerColor = LumiSurface.copy(alpha = 0.9f),
            disabledContainerColor = LumiSurface,
            focusedIndicatorColor = LumiPink.copy(alpha = 0.55f),
            unfocusedIndicatorColor = LumiBorderSoft,
            focusedTextColor = LumiText,
            unfocusedTextColor = LumiText,
            cursorColor = LumiPink,
        ),
    )
}

@Composable
fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Color = LumiPink,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(LumiSurfaceHigh.copy(alpha = 0.5f))
            .border(1.dp, LumiBorderSoft, RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(5.dp).clip(CircleShape).background(accent))
            Spacer(Modifier.width(6.dp))
            MonoLabel(text = label)
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = LumiText,
            maxLines = 1,
        )
    }
}

@Composable
fun InlineSpinner(modifier: Modifier = Modifier, color: Color = LumiPink) {
    CircularProgressIndicator(
        modifier = modifier.size(20.dp),
        color = color,
        strokeWidth = 2.dp,
    )
}
