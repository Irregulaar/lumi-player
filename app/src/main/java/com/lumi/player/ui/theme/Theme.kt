package com.lumi.player.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LumiColorScheme = darkColorScheme(
    primary = LumiPink,
    onPrimary = LumiInk,
    primaryContainer = LumiPinkSoft,
    onPrimaryContainer = LumiInk,
    secondary = LumiLavender,
    onSecondary = LumiInk,
    secondaryContainer = LumiSurfaceHigh,
    onSecondaryContainer = LumiText,
    tertiary = LumiMint,
    onTertiary = LumiInk,
    background = LumiBg,
    onBackground = LumiText,
    surface = LumiSurface,
    onSurface = LumiText,
    surfaceVariant = LumiSurfaceHigh,
    onSurfaceVariant = LumiMuted,
    outline = LumiBorder,
    outlineVariant = LumiBorderSoft,
    error = LumiDanger,
    onError = LumiInk,
    scrim = LumiBgDeep,
)

private val LumiShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun LumiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LumiColorScheme,
        typography = LumiTypography,
        shapes = LumiShapes,
        content = content,
    )
}
