package com.lumi.player.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Presets visuales de Lumi. Cada preset define el acento; la base (fondos/textos)
 * es clara para "Claro" y oscura para el resto. "Rosado" es el tema original.
 */
enum class LumiThemePreset(
    val label: String,
    val isLight: Boolean,
    val accent: Color,
    val accentStrong: Color,
    val accentSoft: Color,
    val accentDeep: Color,
    /** Tinte del tema: tiñe fondo, superficies, textos secundarios y bordes. */
    val hue: Color,
) {
OSCURO(
        label = "Oscuro",
        isLight = false,
        accent = Color(0xFFEDEDEF),
        accentStrong = Color(0xFFFFFFFF),
        accentSoft = Color(0xFFF4F4F6),
        accentDeep = Color(0xFF8E8EA3),
        hue = Color(0xFF3F3F46),
    ),
    CLARO(
        label = "Claro",
        isLight = true,
        accent = Color(0xFFC2185B),
        accentStrong = Color(0xFFAD1457),
        accentSoft = Color(0xFFFCE4EC),
        accentDeep = Color(0xFF880E4F),
        hue = Color(0xFFF4F4F5),
    ),
    ROSADO(
        label = "Rosado",
        isLight = false,
        accent = Color(0xFFF8A8C8),
        accentStrong = Color(0xFFFF8DBB),
        accentSoft = Color(0xFFFFD3E3),
        accentDeep = Color(0xFFE77EA8),
        hue = Color(0xFF57313E),
    ),
    MORADO(
        label = "Morado",
        isLight = false,
        accent = Color(0xFFB79CFF),
        accentStrong = Color(0xFF9C7CFF),
        accentSoft = Color(0xFFE4DAFF),
        accentDeep = Color(0xFF7C5CE6),
        hue = Color(0xFF43307A),
    ),
    AZUL(
        label = "Azul",
        isLight = false,
        accent = Color(0xFF7CC0FF),
        accentStrong = Color(0xFF57AAFF),
        accentSoft = Color(0xFFD6ECFF),
        accentDeep = Color(0xFF2F86E0),
        hue = Color(0xFF25476E),
    ),
    ROJO(
        label = "Rojo",
        isLight = false,
        accent = Color(0xFFFF8A80),
        accentStrong = Color(0xFFFF6259),
        accentSoft = Color(0xFFFFDAD6),
        accentDeep = Color(0xFFE0453B),
        hue = Color(0xFF6E2A24),
    ),
    AMARILLO(
        label = "Amarillo",
        isLight = false,
        accent = Color(0xFFFFD166),
        accentStrong = Color(0xFFFFC233),
        accentSoft = Color(0xFFFFEFC8),
        accentDeep = Color(0xFFE0A100),
        hue = Color(0xFF6E5518),
    ),
    VERDE(
        label = "Verde",
        isLight = false,
        accent = Color(0xFF86E0A3),
        accentStrong = Color(0xFF5FD186),
        accentSoft = Color(0xFFD7F5E1),
        accentDeep = Color(0xFF2FA75F),
        hue = Color(0xFF22563A),
    );

    companion object {
        fun fromName(name: String?): LumiThemePreset =
            entries.firstOrNull { it.name == name } ?: ROSADO
    }
}
