package com.lumi.player.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.roundToInt

/**
 * Etapa de ganancia (normalización de volumen) para el [androidx.media3.exoplayer.audio.AudioSink].
 *
 * `Player.volume` de ExoPlayer solo admite `0f..1f`, así que no puede realzar una pista baja:
 * aquí escalamos las muestras PCM16 antes del `AudioTrack` y el volumen del player queda
 * libre para los fundidos (crossfade, sesión larga, temporizador).
 *
 * - Con [gainFactor] = 1f el buffer se copia byte a byte (passthrough transparente).
 * - El factor se lee una vez por buffer ([gainFactor] es `@Volatile`: lo escribe el hilo del
 *   servicio y lo lee el hilo de audio).
 * - Solo se acepta `ENCODING_PCM_16BIT`. Cualquier otro encoding devuelve [AudioFormat.NOT_SET]
 *   en [onConfigure], lo que para [androidx.media3.common.audio.AudioProcessingPipeline] significa
 *   "procesador inactivo": el audio pasa sin tocar y el sink no falla.
 *
 * El sink por defecto inserta [androidx.media3.common.audio.ToInt16PcmAudioProcessor] antes de
 * los procesadores de usuario, así que en la práctica este procesador siempre recibe PCM16.
 */
@OptIn(UnstableApi::class)
class GainAudioProcessor : BaseAudioProcessor() {

    /**
     * Ganancia lineal aplicada muestra a muestra. `1f` = sin cambios. Se acota a
     * [MIN_GAIN_FACTOR]..[MAX_GAIN_FACTOR] (≈ -12 dB .. +10 dB) y un valor inválido (NaN/Inf)
     * vuelve a `1f` para no amplificar basura.
     */
    @Volatile
    var gainFactor: Float = 1f
        set(value) {
            field = if (value.isFinite()) value.coerceIn(MIN_GAIN_FACTOR, MAX_GAIN_FACTOR) else 1f
        }

    /**
     * Devuelve el mismo formato si es PCM16 y [AudioFormat.NOT_SET] en cualquier otro caso.
     * [BaseAudioProcessor.isActive] queda en `true` tras esta configuración, y el pipeline
     * aplica el flush pendiente.
     */
    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat =
        if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) {
            // Mismo formato de salida que de entrada: solo cambia la amplitud.
            AudioFormat(
                inputAudioFormat.sampleRate,
                inputAudioFormat.channelCount,
                C.ENCODING_PCM_16BIT,
            )
        } else {
            AudioFormat.NOT_SET
        }

    /**
     * Escala las muestras PCM16 del buffer. Consume todo el buffer (no hay buffering interno:
     * la salida es del mismo tamaño que la entrada), de modo que el pipeline siempre avanza.
     *
     * El contrato de [androidx.media3.common.audio.AudioProcessor.queueInput] garantiza un
     * `ByteBuffer` directo en orden nativo, por eso `getShort`/`putShort` son correctos.
     */
    override fun queueInput(inputBuffer: ByteBuffer) {
        val totalBytes = inputBuffer.remaining()
        if (totalBytes <= 0) return

        val start = inputBuffer.position()
        // Muestras completas de 16 bits; si queda un byte suelto se copia tal cual.
        val sampleBytes = totalBytes - (totalBytes % 2)
        val gain = gainFactor
        val output = replaceOutputBuffer(totalBytes)

        if (gain == 1f) {
            // Passthrough bit a bit (sin el redondeo de la rama con ganancia).
            val source = inputBuffer.duplicate()
            source.limit(start + sampleBytes)
            output.put(source)
        } else {
            for (i in 0 until sampleBytes / 2) {
                val sample = inputBuffer.getShort(start + i * 2).toInt()
                // Acotamos a rango Int16 para que una ganancia alta sature en vez de
                // envolverse (wrap) y producir distorsión dura.
                val scaled = (sample * gain).roundToInt().coerceIn(MIN_PCM16, MAX_PCM16)
                output.putShort(scaled.toShort())
            }
        }

        if (sampleBytes < totalBytes) {
            // Byte suelto final (solo con buffers desalineados): se conserva para no
            // perder datos ni desincronizar el flujo.
            output.put(inputBuffer.get(start + sampleBytes))
        }

        inputBuffer.position(start + totalBytes)
        output.flip()
    }

    // onFlush/onReset heredados limpian la salida pendiente; el factor NO se reinicia:
    // el servicio lo fija por pista y un seek/flush no debe cambiar la normalización.

    private companion object {
        const val MIN_PCM16 = -32768
        const val MAX_PCM16 = 32767

        /** ≈ -12 dB. */
        const val MIN_GAIN_FACTOR = 0.25f

        /** ≈ +10 dB. */
        const val MAX_GAIN_FACTOR = 3.2f
    }
}
