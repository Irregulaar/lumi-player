package com.lumi.player.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/**
 * Paleta dinámica de Lumi.
 *
 * - [LumiInk] es tinta SIEMPRE oscura (texto sobre acentos, chips sobre carátulas).
 *   Por eso no cambia con el tema.
 * - El resto de los colores (fondos, superficies, textos, acentos) se lee del
 *   preset activo vía getters: al cambiar el tema, toda la UI que los lee se
 *   recomponen automáticamente.
 */
val LumiInk = Color(0xFF1A1418)
val LumiInkDeep = Color(0xFF150F13)

private data class Palette(
    val isLight: Boolean,
    val bg: Color,
    val bgDeep: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val surfaceSoft: Color,
    val border: Color,
    val borderSoft: Color,
    val text: Color,
    val muted: Color,
    val mutedDim: Color,
    val danger: Color,
    val lavender: Color,
    val mint: Color,
    val pink: Color,
    val pinkStrong: Color,
    val pinkSoft: Color,
    val pinkDeep: Color,
)

private val darkPalette = Palette(
    isLight = false,
    bg = Color(0xFF1A1418),
    bgDeep = Color(0xFF150F13),
    surface = Color(0xFF261D22),
    surfaceHigh = Color(0xFF30242B),
    surfaceSoft = Color(0xFF3A2B33),
    border = Color(0xFF45343C),
    borderSoft = Color(0xFF372931),
    text = Color(0xFFF8EFF3),
    muted = Color(0xFFBCA8B2),
    mutedDim = Color(0xFF8A7480),
    danger = Color(0xFFFF9A9A),
    lavender = Color(0xFFCBB8FF),
    mint = Color(0xFFA9DCC3),
    pink = Color(0xFFF8A8C8),
    pinkStrong = Color(0xFFFF8DBB),
    pinkSoft = Color(0xFFFFD3E3),
    pinkDeep = Color(0xFFE77EA8),
)

private val lightPalette = Palette(
    isLight = true,
    bg = Color(0xFFF7F3F6),
    bgDeep = Color(0xFFECE3EA),
    surface = Color(0xFFFFFFFF),
    surfaceHigh = Color(0xFFF1E9EF),
    surfaceSoft = Color(0xFFE9DFE7),
    border = Color(0xFFE2D4DE),
    borderSoft = Color(0xFFECE1E9),
    text = Color(0xFF2B2127),
    muted = Color(0xFF6B5964),
    mutedDim = Color(0xFF93818C),
    danger = Color(0xFFD34B4B),
    lavender = Color(0xFF7C5CE6),
    mint = Color(0xFF2FA75F),
    pink = Color(0xFFD96FA3),
    pinkStrong = Color(0xFFC2568C),
    pinkSoft = Color(0xFFFFE3EF),
    pinkDeep = Color(0xFF9E3D6B),
)

private fun blend(a: Color, b: Color, t: Float): Color = Color(
        red = a.red + (b.red - a.red) * t,
        green = a.green + (b.green - a.green) * t,
        blue = a.blue + (b.blue - a.blue) * t,
        alpha = 1f,
    )

private fun paletteFor(preset: LumiThemePreset): Palette {
    val base = if (preset.isLight) lightPalette else darkPalette
    val hue = preset.hue
    if (preset.isLight) {
        return base.copy(
            bg = blend(base.bg, hue, 0.55f),
            bgDeep = blend(base.bgDeep, hue, 0.7f),
            surface = blend(base.surface, hue, 0.40f),
            surfaceHigh = blend(base.surfaceHigh, hue, 0.55f),
            surfaceSoft = blend(base.surfaceSoft, hue, 0.6f),
            border = blend(base.border, hue, 0.5f),
            borderSoft = blend(base.borderSoft, hue, 0.5f),
            muted = blend(base.muted, hue, 0.15f),
            mutedDim = blend(base.mutedDim, hue, 0.15f),
            pink = preset.accent,
            pinkStrong = preset.accentStrong,
            pinkSoft = preset.accentSoft,
            pinkDeep = preset.accentDeep,
        )
    }
    return base.copy(
        bg = blend(base.bg, hue, 0.65f),
        bgDeep = blend(base.bgDeep, hue, 0.8f),
        surface = blend(base.surface, hue, 0.75f),
        surfaceHigh = blend(base.surfaceHigh, hue, 0.8f),
        surfaceSoft = blend(base.surfaceSoft, hue, 0.8f),
        border = blend(base.border, hue, 0.7f),
        borderSoft = blend(base.borderSoft, hue, 0.7f),
        // Los textos secundarios se aclaran hacia el acento suave para que
        // sigan leyéndose sobre fondos tintados (antes quedaban oscuros).
        muted = blend(base.muted, preset.accentSoft, 0.28f),
        mutedDim = blend(base.mutedDim, preset.accentSoft, 0.42f),
        text = blend(base.text, preset.accentSoft, 0.12f),
        pink = preset.accent,
        pinkStrong = preset.accentStrong,
        pinkSoft = preset.accentSoft,
        pinkDeep = preset.accentDeep,
    )
}

private var palette by mutableStateOf(paletteFor(LumiThemePreset.ROSADO))

/** Cambia el tema activo (persistirlo es responsabilidad de SettingsStore). */
fun setLumiPalette(preset: LumiThemePreset) {
    palette = paletteFor(preset)
}

/** true cuando el tema activo es claro (para iconos de barra de estado/nav). */
val LumiIsLight: Boolean
    get() = palette.isLight

// Fondos (se usan como "background" de la app)
val LumiBg: Color get() = palette.bg
val LumiBgDeep: Color get() = palette.bgDeep

// Superficies y bordes
val LumiSurface: Color get() = palette.surface
val LumiSurfaceHigh: Color get() = palette.surfaceHigh
val LumiSurfaceSoft: Color get() = palette.surfaceSoft
val LumiBorder: Color get() = palette.border
val LumiBorderSoft: Color get() = palette.borderSoft

// Textos
val LumiText: Color get() = palette.text
val LumiMuted: Color get() = palette.muted
val LumiMutedDim: Color get() = palette.mutedDim

// Acentos
val LumiPink: Color get() = palette.pink
val LumiPinkStrong: Color get() = palette.pinkStrong
val LumiPinkSoft: Color get() = palette.pinkSoft
val LumiPinkDeep: Color get() = palette.pinkDeep
val LumiLavender: Color get() = palette.lavender
val LumiMint: Color get() = palette.mint
val LumiDanger: Color get() = palette.danger

/** Colores del preset, para previsualizar temas en la configuración. */
data class PalettePreview(
    val bg: Color,
    val bgDeep: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val accentSoft: Color,
    val accentDeep: Color,
)

fun palettePreview(preset: LumiThemePreset): PalettePreview {
    val p = paletteFor(preset)
    return PalettePreview(
        bg = p.bg,
        bgDeep = p.bgDeep,
        surface = p.surface,
        surfaceHigh = p.surfaceHigh,
        text = p.text,
        muted = p.muted,
        accent = p.pink,
        accentSoft = p.pinkSoft,
        accentDeep = p.pinkDeep,
    )
}
