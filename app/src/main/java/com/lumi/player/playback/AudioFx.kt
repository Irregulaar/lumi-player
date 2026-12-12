package com.lumi.player.playback

import android.content.Context
import android.content.SharedPreferences
import android.media.audiofx.Equalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class EqBand(
    val index: Int,
    val label: String,
    val minMb: Int,
    val maxMb: Int,
    val levelMb: Int,
) {
    val levelDb: Float
        get() = levelMb / 100f
}

data class EqState(
    val available: Boolean = false,
    val enabled: Boolean = false,
    val bands: List<EqBand> = emptyList(),
    val presets: List<String> = emptyList(),
    val selectedPreset: String? = null,
    val message: String? = null,
)

object AudioFx {
    private const val PREFS = "lumi_eq"
    private var equalizer: Equalizer? = null
    private var attachedSession: Int = -1
    private var prefs: SharedPreferences? = null
    private val _state = MutableStateFlow(EqState())
    val state: StateFlow<EqState> = _state.asStateFlow()

    /** Id de sesión de audio del reproductor (-1 si todavía no está reproduciendo). */
    private val _sessionId = MutableStateFlow(-1)
    val sessionId: StateFlow<Int> = _sessionId.asStateFlow()

    fun attach(context: Context, audioSessionId: Int) {
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (audioSessionId <= 0) {
            releaseEffect()
            _sessionId.value = -1
            _state.value = EqState(
                available = false,
                message = "El ecualizador no está disponible en este dispositivo.",
            )
            return
        }
        if (audioSessionId == attachedSession && equalizer != null) {
            _sessionId.value = audioSessionId
            return
        }
        releaseEffect()
        _sessionId.value = audioSessionId
        runCatching {
            val eq = Equalizer(0, audioSessionId)
            val range = eq.bandLevelRange
            val bands = (0 until eq.numberOfBands.toInt()).map { index ->
                EqBand(
                    index = index,
                    label = frequencyLabel(eq.getCenterFreq(index.toShort())),
                    minMb = range[0].toInt(),
                    maxMb = range[1].toInt(),
                    levelMb = eq.getBandLevel(index.toShort()).toInt(),
                )
            }
            val presets = (0 until eq.numberOfPresets.toInt()).map {
                eq.getPresetName(it.toShort())
            }
            equalizer = eq
            attachedSession = audioSessionId
            val enabled = prefs?.getBoolean("enabled", false) ?: false
            val storedLevels = prefs?.getString("levels", null)
            if (storedLevels != null) {
                val levels = storedLevels.split(',').mapNotNull { it.toIntOrNull() }
                bands.forEach { band ->
                    levels.getOrNull(band.index)?.let { level ->
                        eq.setBandLevel(band.index.toShort(), level.toShort())
                    }
                }
            }
            eq.enabled = enabled
            _state.value = EqState(
                available = true,
                enabled = enabled,
                bands = readBands(eq),
                presets = presets,
                selectedPreset = prefs?.getString("preset", null),
            )
        }.onFailure {
            _state.value = EqState(
                available = false,
                message = "El ecualizador no está disponible en este dispositivo.",
            )
        }
    }

    fun setEnabled(enabled: Boolean) {
        val eq = equalizer ?: return
        runCatching { eq.enabled = enabled }
        prefs?.edit()?.putBoolean("enabled", enabled)?.apply()
        _state.value = _state.value.copy(enabled = enabled)
    }

    fun setBand(index: Int, levelMb: Int) {
        val eq = equalizer ?: return
        runCatching { eq.setBandLevel(index.toShort(), levelMb.toShort()) }
        _state.value = _state.value.copy(
            bands = readBands(eq),
            selectedPreset = null,
        )
        persist()
    }

    fun applyPreset(name: String) {
        val eq = equalizer ?: return
        val index = _state.value.presets.indexOf(name)
        if (index < 0) return
        runCatching { eq.usePreset(index.toShort()) }
        _state.value = _state.value.copy(
            bands = readBands(eq),
            selectedPreset = name,
        )
        prefs?.edit()?.putString("preset", name)?.apply()
        persist()
    }

    fun reset() {
        val eq = equalizer ?: return
        runCatching {
            _state.value.bands.forEach { band ->
                eq.setBandLevel(band.index.toShort(), 0)
            }
        }
        _state.value = _state.value.copy(
            bands = readBands(eq),
            selectedPreset = null,
        )
        prefs?.edit()?.remove("preset")?.apply()
        persist()
    }

    fun release() {
        releaseEffect()
        _sessionId.value = -1
        _state.value = EqState()
    }

    private fun releaseEffect() {
        runCatching { equalizer?.release() }
        equalizer = null
        attachedSession = -1
    }

    private fun readBands(eq: Equalizer): List<EqBand> {
        val range = eq.bandLevelRange
        return (0 until eq.numberOfBands.toInt()).map { index ->
            EqBand(
                index = index,
                label = frequencyLabel(eq.getCenterFreq(index.toShort())),
                minMb = range[0].toInt(),
                maxMb = range[1].toInt(),
                levelMb = eq.getBandLevel(index.toShort()).toInt(),
            )
        }
    }

    private fun persist() {
        val levels = _state.value.bands.joinToString(",") { it.levelMb.toString() }
        prefs?.edit()
            ?.putString("levels", levels)
            ?.putBoolean("enabled", _state.value.enabled)
            ?.apply()
    }

    private fun frequencyLabel(milliHertz: Int): String {
        val hz = milliHertz / 1000
        return if (hz >= 1000) {
            String.format(Locale.US, "%.1f kHz", hz / 1000f)
        } else {
            "$hz Hz"
        }
    }
}
