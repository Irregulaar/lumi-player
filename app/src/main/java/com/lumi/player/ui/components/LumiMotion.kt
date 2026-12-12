package com.lumi.player.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Interruptor global de las animaciones en bucle (glow del orbe, barras de "sonando").
 * En el teléfono queda siempre activado; las capturas JVM (Robolectric + Roborazzi)
 * lo desactivan para que el reloj de frames pueda quedar en reposo y la captura termine.
 *
 * Es estado de snapshot de Compose (no un simple `var`): así la UI se recompone al
 * cambiar el ajuste "reducir animaciones" en lugar de quedarse con un valor leído
 * una sola vez. Se puede escribir desde cualquier hilo/coroutine sin riesgo.
 *
 * También decide si hay transición de pantalla en [com.lumi.player.ui.LumiApp]:
 * con [enabled] la pestaña entra deslizando y fundiéndose; sin él el cambio es
 * totalmente instantáneo (ninguna animación, ni siquiera un fundido).
 */
object LumiMotion {
    var enabled by mutableStateOf(true)

    // --- Pestañas principales (transición de una sola página en LumiApp) ---

    /**
     * Duración del deslizamiento + fundido de entrada de la pestaña.
     * Solo se compone la pestaña destino, nunca la saliente.
     */
    const val TAB_ENTER_MS = 420

    // --- Overlays a pantalla completa: PLAYER / TIMER / SETTINGS / STATS / DOWNLOADS ---

    /** Fundido de entrada; el deslizamiento y la escala usan spring. */
    const val OVERLAY_FADE_IN_MS = 360

    /** Salida: deslizamiento hacia abajo it / 3 + escala 0.97. */
    const val OVERLAY_EXIT_MS = 420

    /** Fundido de salida, antes de que termine el deslizamiento. */
    const val OVERLAY_FADE_OUT_MS = 280

    // --- Mini-reproductor ---

    /** Entrada: deslizamiento desde abajo + fundido + escala 0.97 -> 1. */
    const val MINI_PLAYER_ENTER_MS = 480

    /** Salida: deslizamiento hacia abajo + fundido + escala 1 -> 0.97. */
    const val MINI_PLAYER_EXIT_MS = 400
}
